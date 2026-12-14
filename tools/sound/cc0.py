"""Los sonidos del juego, sacados de originales con licencia CC0 (dominio público).

La música es un bucle de 40 compases (80 s) de una canción de dance pop, cortado para que empalme
consigo mismo. Los efectos salen de paquetes de sonidos para juegos: fichas, monedas, metal y
jingles de pizzicato. La ficha de cada original (dirección, página de la licencia y huella
sha256) está en sources.json, al lado; el resumen, en docs/audio.md, apartado 19.

El script baja los originales de archive.org a una caché y comprueba su huella. Después recorta,
pasa los jingles al tono de la canción (do mayor) y lo baja todo [TONO] semitonos, quita los
graves que el altavoz del móvil no da, iguala el volumen y codifica en Ogg Vorbis para
app/src/main/res/raw. Solo usa numpy y ffmpeg. Los mismos originales dan siempre los mismos
archivos.

Desde la raíz del repo:
    python3 tools/sound/cc0.py                 # baja lo que falte y escribe res/raw
    python3 tools/sound/cc0.py --check         # solo mide los archivos de la app (error si alguno falla)
    python3 tools/sound/cc0.py --out DIR       # los .ogg en otra carpeta, para probar
    python3 tools/sound/cc0.py --wav DIR       # y además un WAV de cada uno, para escucharlo
    python3 tools/sound/cc0.py --listen x.ogg  # tres vueltas del bucle a −18 LUFS, para oír el empalme
    python3 tools/sound/cc0.py --cache DIR     # dónde guardar los originales (~/.cache/skiapp-sound)
"""
import argparse
import hashlib
import json
import os
import re
import struct
import subprocess
import sys
import tempfile
import time
import urllib.request

import numpy as np

SR = 44100
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
RAW = os.path.join(ROOT, "app", "src", "main", "res", "raw")
SOURCES = os.path.join(HERE, "sources.json")
CACHE = os.path.join(os.path.expanduser("~"), ".cache", "skiapp-sound")
CC0 = "https://creativecommons.org/publicdomain/zero/1.0/"

# ------------------------------------------------------------------------------- el tono

# Todo suena 4 semitonos más grave que la canción original: de do mayor a la♭ mayor. La música
# conserva el tempo (rubberband de ffmpeg); los efectos se bajan como un disco más lento, así que
# duran un 26 % más. Los jingles siguen en el tono de la música.
TONO = -4
STRETCH = 2 ** (-TONO / 12)

# ------------------------------------------------------------------------------- la música

# 40 compases de 4 tiempos a 120 ppm (80 s justos), desde el compás que empieza en el segundo
# 61,5276 de la canción. Es el par (inicio, final) cuyos alrededores más se parecen, buscado entre
# todos los compases: ritmo, bandas de frecuencia y acordes.
MUSIC = {
    "original": "cancion",
    "bpm": 120.0,
    "inicio": 61.5276,
    "compases": 40,
    # El último tiempo se funde con el tiempo de antes del inicio: al dar la vuelta, la canción
    # sigue como seguía.
    "fundido": 0.5,
    # Tiene muchos graves (de 40 a 200 Hz, 4 a 7 dB por encima de los medios): se rebajan 4 dB por
    # debajo de 150 Hz, para que de fondo no retumbe con auriculares.
    "graves_db": -4.0,
    # Por el altavoz de un móvil (400 Hz–9 kHz) suena casi tan fuerte como la música de antes
    # (−26,4), así que los efectos quedan igual de claros sobre ella. Con auriculares, unos −20,5
    # LUFS: 2,5 dB más que antes.
    "lufs_movil": -27.0,
    "calidad": 3,
}
LOOP = int(round(MUSIC["compases"] * 4 * 60.0 / MUSIC["bpm"] * SR))
BEAT = 60.0 / MUSIC["bpm"]

# ------------------------------------------------------------------------------- los efectos


def layer(original, at=0.0, st=0, db=0.0, until=None):
    """Una capa: [original] desde su primer golpe, [st] semitonos más alta o más baja (cambia
    también la duración), a [db] de volumen y puesta en el segundo [at] del efecto. [until]:
    dónde cortarla, en segundos desde su primer golpe. Todo, antes de bajar [TONO]: con él, [at] y
    [until] se alargan como el sonido."""
    return {"original": original, "at": at, "st": st, "db": db, "until": until}


# Archivo de res/raw, sonoridad (el máximo momentáneo, en LUFS), capas y paso bajo (Hz o None).
# Los jingles se pasan al tono de la canción original: los que van en mi♭, 3 semitonos (a do);
# los que van en re, 2. Luego todo baja [TONO]: las notas de los comentarios ya son las que suenan,
# en la♭. La Taquilla es lo que más suena: lo más suave. Los avisos grandes, lo más alto.
EFFECTS = [
    # La Taquilla: tres choques de fichas y el primero dos semitonos más bajo; van rotando. Un
    # golpe de 5 ms se oye más de lo que mide la ventana de 400 ms: van 2 dB más bajos que el
    # toque de antes (−24), con la punta cerca de −1,5 dBTP.
    ("sfx_tap_1", -26.0, [layer("fichas_1")], 6000.0),
    ("sfx_tap_2", -26.0, [layer("fichas_2")], 6000.0),
    ("sfx_tap_3", -26.0, [layer("fichas_3")], 6000.0),
    ("sfx_tap_4", -26.0, [layer("fichas_1", st=-2)], 6000.0),
    # Comprar: monedas (y un clic de metal para las mejoras, que son máquinas).
    ("sfx_buy_flow", -20.0, [layer("monedas_2")], None),
    ("sfx_buy_slopes", -20.0, [layer("monedas_1", until=0.45)], None),
    ("sfx_buy_services", -20.0, [layer("monedas_2", st=-3)], None),
    ("sfx_buy_upgrades", -20.0, [layer("clic_metal")], None),
    # Una ventaja con Cristales: mi♭ y la♭.
    ("sfx_buy_perk", -20.0, [layer("pizz_00", st=-3)], None),
    # Mejorar un remonte: el pestillo y la♭, si♭, do y re♭, que suben como el remonte.
    ("sfx_lift", -18.0, [layer("pestillo", db=-3.0), layer("pizz_10", at=0.12, st=-2)], None),
    # Hito ×2: la♭ y si♭, corto.
    ("sfx_milestone", -21.0, [layer("pizz_08", st=-2)], None),
    # El premio de un anuncio: la escala de tonos enteros que sube (suena a magia).
    ("sfx_reward", -18.0, [layer("pizz_02")], None),
    # Oferta del día: si♭ y la♭, un aviso suave.
    ("sfx_offer", -20.0, [layer("pizz_09", st=-2)], None),
    # Nevada: la escala de tonos enteros que baja, como los copos.
    ("sfx_snow", -18.0, [layer("pizz_01")], None),
    # Logro: la♭, mi♭ y la♭ grave, un final.
    ("sfx_achievement", -16.0, [layer("pizz_16", st=-3)], None),
    # Zona nueva: la♭, si♭, do y re♭, y luego mi♭ y la♭.
    ("sfx_zone", -16.0, [layer("pizz_10", st=-2), layer("pizz_00", at=0.52, st=-3)], None),
    # Temporada nueva: la♭, si♭, mi♭, re♭ y re♭, y luego mi♭ y la♭.
    ("sfx_season", -16.0, [layer("pizz_15"), layer("pizz_00", at=0.70, st=-3)], None),
    # Estación nueva, la más grande: la escala que sube y el final de la♭, mi♭ y la♭ grave.
    ("sfx_station", -16.0, [layer("pizz_02"), layer("pizz_16", at=0.70, st=-3)], None),
    # Resumen al volver: re♭, do, si♭ y la♭, que se posa.
    ("sfx_offline", -18.0, [layer("pizz_11", st=-2)], None),
]

# Calidad de Vorbis de los efectos (de 0 a 10). Con menos de 6, un golpe de fichas sale hasta
# 1 dB más bajo o más alto que el original, según cómo caiga; con 6, igual. Ocupan unos 190 KB.
EFFECT_QUALITY = 6

# Lo que se da por bueno al medir: la sonoridad, a medio LU de la buscada, y el pico verdadero.
TOLERANCE_LU = 0.5
MAX_TP = -1.0

# ------------------------------------------------------------------------------- filtros


def fft_filter(x, gain_fn, pad=4096):
    """Filtra x multiplicando su espectro por gain_fn(f), en fase cero."""
    x = np.asarray(x, dtype=float)
    n = x.shape[0] + pad
    nfft = 1 << (n - 1).bit_length()
    g = gain_fn(np.fft.rfftfreq(nfft, 1.0 / SR))
    if x.ndim == 1:
        return np.fft.irfft(np.fft.rfft(x, nfft) * g, nfft)[: x.shape[0]]
    out = np.empty_like(x)
    for c in range(x.shape[1]):
        out[:, c] = np.fft.irfft(np.fft.rfft(x[:, c], nfft) * g, nfft)[: x.shape[0]]
    return out


def lp_gain(fc, order=2):
    return lambda f: 1.0 / np.sqrt(1.0 + (f / fc) ** (2 * order))


def hp_gain(fc, order=2):
    return lambda f: 1.0 / np.sqrt(1.0 + (fc / np.maximum(f, 1e-3)) ** (2 * order))


def shelf_gain(db, fc=150.0, order=2):
    """Baja (o sube) [db] lo que queda por debajo de [fc], con una transición suave."""
    g = 10 ** (db / 20)
    return lambda f: g + (1 - g) * hp_gain(fc, order)(f)


def phone_gain(f):
    """Lo que da el altavoz de un móvil, más o menos: de 400 Hz a 9 kHz."""
    return hp_gain(400.0, 4)(f) * lp_gain(9000.0, 1)(f)


# ------------------------------------------------------------------------------- archivos


def write_wav(path, x):
    """WAV en float32 (ffmpeg lo lee tal cual)."""
    x = np.asarray(x, dtype=np.float32)
    if x.ndim == 1:
        x = x[:, None]
    ch = x.shape[1]
    data = x.tobytes()
    with open(path, "wb") as fh:
        fh.write(b"RIFF")
        fh.write(struct.pack("<I", 36 + len(data) + 14))
        fh.write(b"WAVE")
        fh.write(b"fmt ")
        fh.write(struct.pack("<IHHIIHH", 18, 3, ch, SR, SR * 4 * ch, 4 * ch, 32))
        fh.write(struct.pack("<H", 0))
        fh.write(b"fact")
        fh.write(struct.pack("<II", 4, x.shape[0]))
        fh.write(b"data")
        fh.write(struct.pack("<I", len(data)))
        fh.write(data)


def _ffmpeg(args):
    return subprocess.run(["ffmpeg", "-hide_banner", "-nostats"] + args, capture_output=True, text=True,
                          check=False)


def decode(path, channels=2, semitones=0, keep_tempo=False):
    """Lee un archivo de sonido con ffmpeg: array float (n, channels) a SR Hz. Con [semitones],
    más agudo o más grave (y más corto o más largo), como un disco a otra velocidad; con
    [keep_tempo], con rubberband, que cambia el tono sin cambiar la duración."""
    args = ["ffmpeg", "-hide_banner", "-loglevel", "error", "-i", path]
    if semitones and keep_tempo:
        args += ["-af", f"aresample={SR},rubberband=pitch={2 ** (semitones / 12):.6f}:channels=together:"
                        "pitchq=quality"]
    elif semitones:
        rate = int(round(SR * 2 ** (semitones / 12)))
        args += ["-af", f"aresample={SR},asetrate={rate},aresample={SR}"]
    args += ["-f", "f32le", "-ac", str(channels), "-ar", str(SR), "-"]
    r = subprocess.run(args, capture_output=True, check=True)
    return np.frombuffer(r.stdout, dtype=np.float32).astype(float).reshape(-1, channels)


def encode(x, path, quality, mono=False):
    """Ogg Vorbis con ffmpeg. Sin metadatos ni número de serie al azar: el mismo sonido da
    siempre el mismo archivo."""
    fd, wav = tempfile.mkstemp(suffix=".wav")
    os.close(fd)
    try:
        write_wav(wav, x)
        args = ["-loglevel", "error", "-y", "-i", wav, "-map_metadata", "-1", "-fflags", "+bitexact",
                "-flags:a", "+bitexact"]
        if mono:
            args += ["-ac", "1"]
        args += ["-c:a", "libvorbis", "-q:a", str(quality), path]
        r = _ffmpeg(args)
        if r.returncode != 0:
            raise RuntimeError(r.stderr)
    finally:
        os.remove(wav)
    return os.path.getsize(path)


# ------------------------------------------------------------------------------- medidas


def measure_file(path):
    """Con ebur128 de ffmpeg: integrada I (LUFS), máximo momentáneo Mmax (ventana de 400 ms),
    LRA (LU) y pico verdadero TP (dBTP)."""
    r = _ffmpeg(["-i", path, "-filter_complex", "ebur128=peak=true:framelog=info", "-f", "null", "-"])
    err = r.stderr
    m_vals = [float(v) for v in re.findall(r"M:\s*(-?[\d.]+)", err)]
    summary = err[err.rfind("Summary:"):]
    i = float(re.search(r"I:\s*(-?[\d.]+) LUFS", summary).group(1))
    lra = float(re.search(r"LRA:\s*(-?[\d.]+) LU", summary).group(1))
    tp = re.search(r"Peak:\s*(-?[\d.]+|-inf) dBFS", summary)
    tp = float(tp.group(1)) if tp and tp.group(1) != "-inf" else -120.0
    return {"I": i, "Mmax": max(m_vals) if m_vals else -120.0, "LRA": lra, "TP": tp}


def measure(x):
    """Mide un array. Un sonido mono suena por los dos altavoces: se mide como estéreo con los
    dos canales iguales. Se rellena medio segundo para la ventana de 400 ms."""
    x = np.asarray(x, dtype=float)
    if x.ndim == 1:
        x = np.stack([x, x], axis=1)
    x = np.concatenate([x, np.zeros((int(round(0.5 * SR)), x.shape[1]))])
    fd, path = tempfile.mkstemp(suffix=".wav")
    os.close(fd)
    try:
        write_wav(path, x)
        return measure_file(path)
    finally:
        os.remove(path)


def ceiling(y, limit=-1.5):
    """Si el pico verdadero pasa de [limit] dBTP, un limitador suave (tanh) recorta lo que sobra."""
    if measure(y)["TP"] <= limit:
        return y
    lim = 10 ** (limit / 20)
    return np.tanh(y / lim) * lim


def normalize(x, target, key="Mmax", limit=-1.5):
    """Lleva x a [target] en [key] (I o Mmax) sin que el pico verdadero pase de [limit] dBTP. A un
    golpe muy corto (una ficha) el limitador le recorta la punta, unas veces seguidas si hace
    falta; con eso pierde 1 o 2 dB de un golpe de 5 ms, que no se nota."""
    y = x * 10 ** ((target - measure(x)[key]) / 20)
    for _ in range(6):
        if measure(y)["TP"] <= limit:
            break
        y = ceiling(y, limit)
        y = y * 10 ** ((target - measure(y)[key]) / 20)
    tp = measure(y)["TP"]
    return y * 10 ** ((limit - tp) / 20) if tp > limit else y


# ------------------------------------------------------------------------------- originales


def load_sources():
    with open(SOURCES, encoding="utf-8") as fh:
        return json.load(fh)


def fetch(key, sources, cache):
    """La ruta del original [key] en la caché: lo baja si falta y comprueba su huella sha256."""
    src = sources["originales"][key]
    lic = sources["licencias"][src["licencia"]]
    if lic["licencia"] != CC0:
        raise SystemExit(f"{key}: su licencia no es CC0")
    ext = os.path.splitext(src["url"])[1]
    path = os.path.join(cache, key + ext)
    if not (os.path.exists(path) and sha256(path) == src["sha256"]):
        os.makedirs(cache, exist_ok=True)
        print(f"bajando {key}…", file=sys.stderr)
        for attempt in range(4):
            try:
                with urllib.request.urlopen(src["url"], timeout=120) as r:
                    data = r.read()
                break
            except OSError as e:
                if attempt == 3:
                    raise SystemExit(f"{key}: no se pudo bajar ({e})")
                time.sleep(2 ** (attempt + 1))
        if hashlib.sha256(data).hexdigest() != src["sha256"]:
            raise SystemExit(f"{key}: la huella sha256 no coincide; el original ha cambiado")
        with open(path, "wb") as fh:
            fh.write(data)
    return path


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


# ------------------------------------------------------------------------------- montaje


def samples(seconds):
    return int(round(seconds * SR))


def end_fade(x, seconds):
    k = min(len(x), samples(seconds))
    x[len(x) - k:] *= np.linspace(1.0, 0.0, k)
    return x


def from_first_hit(x, floor_db=-40.0, lead=0.003):
    """Quita el silencio del principio, dejando [lead] segundos antes del primer golpe: el efecto
    suena en cuanto se toca."""
    loud = np.nonzero(np.abs(x) > np.max(np.abs(x)) * 10 ** (floor_db / 20))[0]
    return x[max(0, loud[0] - samples(lead)):] if len(loud) else x


def trim_tail(x, floor_db=-45.0, fade=0.1):
    """Corta la cola cuando se queda [floor_db] por debajo de lo más fuerte (en ventanas de 20 ms),
    con un fundido: ahí ya no se oye, y el efecto acaba antes de que la música vuelva a subir."""
    w = samples(0.02)
    n = len(x) // w
    rms = np.sqrt((x[: n * w].reshape(n, w) ** 2).mean(axis=1))
    loud = np.nonzero(rms > rms.max() * 10 ** (floor_db / 20))[0]
    end = min(len(x), (loud[-1] + 1) * w if len(loud) else len(x))
    return end_fade(x[:end].copy(), fade)


def effect(layers, lowpass, sources, cache):
    """Monta las capas de un efecto, en mono, sin graves por debajo de 120 Hz."""
    parts = []
    for ly in layers:
        x = from_first_hit(decode(fetch(ly["original"], sources, cache), 1, ly["st"] + TONO)[:, 0])
        if ly["until"] is not None:
            x = end_fade(x[: samples(ly["until"] * STRETCH)].copy(), 0.03)
        parts.append((samples(ly["at"] * STRETCH), x * 10 ** (ly["db"] / 20)))
    out = np.zeros(max(i + len(x) for i, x in parts))
    for i, x in parts:
        out[i:i + len(x)] += x
    out = fft_filter(out, hp_gain(120.0, 2))
    if lowpass:
        out = fft_filter(out, lp_gain(lowpass, 2))
    return trim_tail(out)


def music(sources, cache):
    """El bucle, estéreo, a su volumen. El tono y los graves se bajan en la canción entera, antes
    de cortarla: así ni rubberband ni el filtro ven un borde y el empalme queda igual de limpio."""
    x = decode(fetch(MUSIC["original"], sources, cache), 2, TONO, keep_tempo=True)
    x = fft_filter(x, shelf_gain(MUSIC["graves_db"]))
    s, f = samples(MUSIC["inicio"]), samples(MUSIC["fundido"])
    y = x[s:s + LOOP].copy()
    w = (0.5 - 0.5 * np.cos(np.pi * (np.arange(f) + 0.5) / f))[:, None]
    y[LOOP - f:] = x[s + LOOP - f:s + LOOP] * (1 - w) + x[s - f:s] * w
    y = y * 10 ** ((MUSIC["lufs_movil"] - measure(fft_filter(y, phone_gain))["I"]) / 20)
    return ceiling(y)


def encode_effect(x, path, target):
    """Codifica un efecto y lo mide ya codificado: si se aleja de [target] o el pico pasa de
    −1,2 dBTP, corrige el volumen y vuelve a codificar (unas veces). Devuelve el sonido, los bytes
    y la medida."""
    for _ in range(4):
        size = encode(x, path, EFFECT_QUALITY, mono=True)
        m = measure(decode(path, channels=1)[:, 0])
        err, over = target - m["Mmax"], m["TP"] - (MAX_TP - 0.2)
        if abs(err) <= 0.2 and over <= 0:
            break
        x = x * 10 ** ((min(err, -over) if over > 0 else err) / 20)
    return x, size, m


# ------------------------------------------------------------------------------- comprobaciones


def seam_report(path):
    """Si el empalme del bucle se nota: se compara con los otros 39 inicios de compás (en todos
    entra un golpe) por el salto entre muestras, el cambio de espectro en 10 ms y los agudos en
    2 ms (un clic). Los filtros y el códec reparten un golpe en unas muestras: se toma el máximo
    en ±1 ms."""
    x = decode(path)
    tiled = np.concatenate([x, x, x])
    m = tiled.mean(axis=1)
    jump = np.max(np.abs(np.diff(tiled, axis=0)), axis=1)
    bar = 4 * BEAT
    starts = [LOOP + samples(k * bar) for k in range(1, MUSIC["compases"])]
    seam = 2 * LOOP
    r = samples(0.001)

    def pct(v, ref):
        return round(float(np.mean(np.asarray(ref) < v) * 100), 1)

    def peak(v, i):
        return float(np.max(v[i - r:i + r]))

    jw, jb = peak(jump, seam), [peak(jump, i) for i in starts]
    hop = samples(0.01)
    win = np.hanning(hop)

    def flux(i):
        a = np.abs(np.fft.rfft(m[i - hop:i] * win))
        b = np.abs(np.fft.rfft(m[i:i + hop] * win))
        return float(np.sum(np.maximum(b - a, 0.0)))

    fs, fb = flux(seam), [flux(i) for i in starts]
    hf = fft_filter(m, hp_gain(10000.0, 4))
    w = samples(0.002)
    e = np.convolve(hf ** 2, np.ones(w) / w, mode="same")
    es, eb = peak(e, seam), [peak(e, i) for i in starts]
    n2 = 2 * SR
    return {"muestras": len(x), "esperadas": LOOP,
            "salto_percentil_entre_compases": pct(jw, jb),
            "espectro_percentil_entre_compases": pct(fs, fb),
            "agudos_db_sobre_mediana_compases": round(10 * np.log10(es / np.median(eb)), 1),
            "I_2s_antes_y_despues": [measure(tiled[seam - n2:seam])["I"], measure(tiled[seam:seam + n2])["I"]]}


def check(folder):
    """Mide los .ogg de [folder] sin generarlos: True si todos cumplen."""
    ok = True
    for name, target, _, _ in EFFECTS:
        x = decode(os.path.join(folder, name + ".ogg"), channels=1)[:, 0]
        m = measure(x)
        good = abs(m["Mmax"] - target) <= TOLERANCE_LU and m["TP"] <= MAX_TP
        ok &= good
        print(f"{name:18s} Mmax {m['Mmax']:6.1f} (buscada {target:5.1f})  TP {m['TP']:6.1f}  "
              f"{len(x) / SR:4.2f} s  {'bien' if good else 'MAL'}")
    path = os.path.join(folder, "music_loop.ogg")
    m = measure_file(path)
    phone = measure(fft_filter(decode(path), phone_gain))["I"]
    seam = seam_report(path)
    checks = {
        "longitud justa": seam["muestras"] == seam["esperadas"],
        f"{MUSIC['lufs_movil']} LUFS por el móvil": abs(phone - MUSIC["lufs_movil"]) <= TOLERANCE_LU,
        "pico ≤ −1 dBTP": m["TP"] <= MAX_TP,
        "salto como un compás": seam["salto_percentil_entre_compases"] <= 95.0,
        "espectro como un compás": seam["espectro_percentil_entre_compases"] <= 95.0,
        "sin clic": seam["agudos_db_sobre_mediana_compases"] <= 3.0,
    }
    print(json.dumps({"música": {"I": m["I"], "I_movil": phone, "TP": m["TP"], "LRA": m["LRA"]},
                      "empalme": seam}, ensure_ascii=False))
    for k, v in checks.items():
        print(f"música, {k}: {'bien' if v else 'MAL'}")
    return ok and all(checks.values())


# ------------------------------------------------------------------------------- main


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--out", default=RAW, help="carpeta de los .ogg (por defecto, res/raw de la app)")
    ap.add_argument("--wav", help="carpeta donde dejar también un WAV de cada uno")
    ap.add_argument("--check", action="store_true", help="solo medir los .ogg que ya hay en --out")
    ap.add_argument("--listen", help="tres vueltas del bucle a −18 LUFS, en este .ogg")
    ap.add_argument("--cache", default=CACHE, help="carpeta de los originales bajados")
    a = ap.parse_args()
    if a.check:
        sys.exit(0 if check(a.out) else 1)
    sources = load_sources()
    # Todos los originales antes de escribir nada: si uno ha cambiado, se para con la app intacta.
    for key in sources["originales"]:
        fetch(key, sources, a.cache)
    os.makedirs(a.out, exist_ok=True)
    if a.wav:
        os.makedirs(a.wav, exist_ok=True)
    report = {}
    for name, target, layers, lowpass in EFFECTS:
        path = os.path.join(a.out, name + ".ogg")
        x, size, m = encode_effect(normalize(effect(layers, lowpass, sources, a.cache), target), path, target)
        report[name] = {"Mmax": m["Mmax"], "buscada": target, "TP": m["TP"], "s": round(len(x) / SR, 2),
                        "KB": round(size / 1024, 1)}
        if a.wav:
            write_wav(os.path.join(a.wav, name + ".wav"), x)
        print(f"{name:18s} {report[name]}")
    y = music(sources, a.cache)
    path = os.path.join(a.out, "music_loop.ogg")
    size = encode(y, path, MUSIC["calidad"])
    if a.wav:
        write_wav(os.path.join(a.wav, "music_loop.wav"), y)
    m = measure_file(path)
    print(f"music_loop         I {m['I']} LUFS, TP {m['TP']}, LRA {m['LRA']}, {LOOP} muestras "
          f"({LOOP / SR:.2f} s), {size / 1024:.0f} KB")
    print(f"efectos {sum(r['KB'] for r in report.values()):.0f} KB")
    if a.listen:
        x = decode(path)
        encode(normalize(np.concatenate([x, x, x]), -18.0, key="I"), a.listen, 5)


if __name__ == "__main__":
    main()
