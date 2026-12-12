"""Los efectos del juego: la Taquilla, las compras, el remonte y los avisos. Mono, 44,1 kHz.

Todos en do mayor, como la música, y con sus mismos instrumentos (el pluck, la campana FM y el
colchón de supersierras), para que suenen de la misma familia. Cada uno se lleva a su sonoridad,
medida como el máximo momentáneo (ventana de 400 ms) porque son cortos, con el pico verdadero por
debajo de −1 dBTP.

Desde la raíz del repo:
    python3 tools/sound/effects.py              # escribe app/src/main/res/raw/sfx_*.ogg
    python3 tools/sound/effects.py --wav DIR    # y además un WAV de cada uno, para escucharlo
    python3 tools/sound/effects.py --out DIR    # los .ogg en otra carpeta, para probar
    python3 tools/sound/effects.py --check      # solo mide los de la app (sale con error si alguno falla)
"""
import argparse
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import synth as S  # noqa: E402
from synth import SR, hz  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
RAW = os.path.join(ROOT, "app", "src", "main", "res", "raw")

# Calidad de Vorbis de los efectos (de 0 a 10): con 3, los 19 caben en unos 150 KB.
QUALITY = 3


# ------------------------------------------------------------------------------- piezas

def samples(seconds):
    return int(round(seconds * SR))


def silence(seconds):
    return np.zeros(samples(seconds))


def place(out, x, at, gain=1.0):
    """Suma x en out a partir del segundo [at]; lo que no cabe se pierde."""
    i = samples(at)
    if i >= len(out):
        return
    j = min(len(out), i + len(x))
    out[i:j] += gain * x[: j - i]


def add(*parts):
    """Suma sonidos de distinto largo: cada parte es el sonido o (sonido, volumen)."""
    parts = [p if isinstance(p, tuple) else (p, 1.0) for p in parts]
    out = np.zeros(max(len(x) for x, _ in parts))
    for x, g in parts:
        out[: len(x)] += g * x
    return out


def noise(seconds, seed):
    return np.random.default_rng(seed).standard_normal(samples(seconds))


def room(x, wet=0.2, seconds=1.2, bright=6000.0):
    """Un poco de sala, como la reverb de la música: alarga las colas sin emborronar el golpe."""
    ir = S.reverb_ir(seconds=seconds, predelay=0.012, bright=bright, seed=5)
    send = S.fft_filter(np.stack([x, x], axis=1), S.hp_gain(250.0, 2))
    rev = S.convolve(send, ir).mean(axis=1)
    y = np.zeros(len(rev))
    y[: len(x)] += x
    return y + wet * rev


def trim(x, floor_db=-45.0, fade=0.1):
    """Corta la cola cuando se queda [floor_db] por debajo de lo más fuerte (en ventanas de 20 ms),
    con un fundido: ahí ya no se oye, y el efecto acaba antes de que la música vuelva a subir."""
    w = samples(0.02)
    n = len(x) // w
    rms = np.sqrt((x[: n * w].reshape(n, w) ** 2).mean(axis=1))
    loud = np.nonzero(rms > rms.max() * 10 ** (floor_db / 20))[0]
    end = min(len(x), (loud[-1] + 1) * w if len(loud) else len(x))
    return S.end_fade(x[:end].copy(), fade)


def mallet(m, decay=0.25, bright=0.5, length=None, seed=0):
    """Mazo de madera (tipo marimba): el tono, sus parciales de madera que se apagan antes y un
    golpe muy corto."""
    length = length or decay * 5
    n = samples(length)
    t = np.arange(n) / SR
    f = hz(m)
    x = np.sin(2 * np.pi * f * t) * np.exp(-t / decay)
    x += bright * 0.45 * np.sin(2 * np.pi * 3.93 * f * t) * np.exp(-t / (decay * 0.22))
    x += bright * 0.12 * np.sin(2 * np.pi * 9.2 * f * t) * np.exp(-t / (decay * 0.08))
    click = S.norm(S.fft_filter(np.random.default_rng(seed).standard_normal(n), S.bp_gain(2500.0, 1.0)))
    x += bright * 0.12 * click * np.exp(-t / 0.002)
    return S.end_fade(x * np.clip(t / 0.0015, 0.0, 1.0), 0.01)


def pluck(m, decay=0.22, dark=900.0, bright=3800.0, shape="saw"):
    return S.pluck_note(m, decay=decay, fdecay=0.07, dark=dark, bright=bright, shape=shape, length=decay * 5)


def bell(m, tau=0.5, index=0.9, ratio=3.5, length=None):
    return S.fm_bell(m, length=length or tau * 4, ratio=ratio, index=index, itau=0.12, tau=tau)


def glass(m, tau=0.6):
    """Cristal: una campana FM más pura, con un brillo dos octavas arriba."""
    x = S.fm_bell(m, length=tau * 4, ratio=5.0, index=0.6, itau=0.08, tau=tau)
    n = len(x)
    t = np.arange(n) / SR
    return x + 0.18 * np.sin(2 * np.pi * 4 * hz(m) * t) * np.exp(-t / (tau * 0.3))


def pad(notes, dur, attack=0.12, release=0.45, dark=800.0, bright=4200.0, open_=0.6):
    """Colchón de supersierras que se abre al entrar (mono)."""
    out = None
    for m in notes:
        x = S.supersaw(m, dur, voices=5, spread=18.0, dark=dark, bright=bright,
                       w=lambda t: 0.15 + open_ * np.clip(t / 0.5, 0.0, 1.0), attack=attack, release=release)
        x = x.mean(axis=1)
        out = x if out is None else out[: len(x)] + x[: len(out)]
    return out / np.sqrt(len(notes))


def riser(seconds, f0=500.0, f1=7000.0, seed=0):
    """Subida: ruido que se abre de grave a agudo y crece."""
    n = samples(seconds)
    x = S.sweep(noise(seconds + 0.05, seed), lambda u: f0 * (f1 / f0) ** u, 1.4)[:n]
    u = np.arange(n) / n
    return S.norm(x) * u ** 1.6


def wind(seconds, seed=0):
    """Un soplo de viento: ruido grave que sube y baja despacio."""
    n = samples(seconds)
    x = S.sweep(noise(seconds + 0.05, seed), lambda u: 450.0 + 650.0 * np.sin(np.pi * u), 0.8)[:n]
    t = np.arange(n) / SR
    return S.norm(x) * np.sin(np.pi * np.clip(t / seconds, 0, 1)) ** 2


def clonc(seed=0):
    """El «clonc» del mecanismo de un remonte: un golpe de madera grave y un tintineo de metal."""
    n = samples(0.35)
    t = np.arange(n) / SR
    f = 150.0 + 70.0 * np.exp(-t / 0.01)
    body = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / 0.06)
    knock = S.norm(S.fft_filter(noise(0.35, seed), S.bp_gain(900.0, 1.2))) * np.exp(-t / 0.012)
    ping = (0.2 * np.sin(2 * np.pi * 1320.0 * t) * np.exp(-t / 0.05)
            + 0.1 * np.sin(2 * np.pi * 2110.0 * t) * np.exp(-t / 0.03))
    x = body + 0.45 * knock + ping
    return S.end_fade(x * np.clip(t / 0.001, 0, 1), 0.02)


def crash(seconds=1.4, seed=0):
    """Platillo suave: ruido agudo que se apaga."""
    n = samples(seconds)
    t = np.arange(n) / SR
    x = S.fft_filter(noise(seconds, seed), lambda f: S.hp_gain(3500.0, 2)(f) * S.lp_gain(11000.0, 1)(f))
    return S.norm(x) * np.exp(-t / (seconds * 0.3)) * np.clip(t / 0.002, 0, 1)


# ------------------------------------------------------------------------------- los efectos
# Notas (MIDI): do4 60, mi4 64, sol4 67, do5 72, mi5 76, sol5 79, la5 81, do6 84, mi6 88,
# sol6 91, la6 93, do7 96. La escala pentatónica de do (do, re, mi, sol, la) no choca con
# ningún acorde de la música.

def tap(variant):
    """La Taquilla: un toque de mazo corto, do y sol alternos (un tictac suave, no una melodía)."""
    m = (84, 79, 84, 79)[variant]
    x = mallet(m, decay=(0.075, 0.085, 0.07, 0.08)[variant], bright=(0.55, 0.5, 0.42, 0.6)[variant],
               length=0.3, seed=variant)
    x = add(x, (pluck(m, decay=0.06, dark=1200.0, bright=3000.0), 0.22))
    return room(x, wet=0.08, seconds=0.5)


def two_notes(voice, a=72, b=79, gap=0.085, total=0.9):
    """Comprar: dos notas que suben una quinta (do y sol)."""
    out = silence(total)
    place(out, voice(a), 0.0, 0.8)
    place(out, voice(b), gap, 1.0)
    return out


def buy_flow():
    """Afluencia: pluck con una campana suave encima."""
    return room(two_notes(lambda m: add(pluck(m), (bell(m + 12, tau=0.3), 0.3))), wet=0.18)


def buy_slopes():
    """Pistas: campana y un roce de esquís por debajo."""
    out = two_notes(lambda m: add(bell(m, tau=0.4, index=1.0), (pluck(m), 0.3)))
    sw = S.swish(dur=0.34, f_lo=1400.0, f_hi=4200.0, seed=3).mean(axis=1)
    place(out, sw, 0.0, 0.12)
    return room(out, wet=0.2)


def buy_services():
    """Servicios: mazo de madera, más cálido."""
    return room(two_notes(lambda m: mallet(m, decay=0.2, bright=0.7, length=0.8)), wet=0.16)


def buy_upgrades():
    """Mejoras: pluck cuadrado, más de máquina."""
    return room(two_notes(lambda m: add(pluck(m, shape="square", dark=1000.0, bright=3200.0),
                                        (bell(m + 12, tau=0.25), 0.2))), wet=0.18)


def buy_perk():
    """Una ventaja con Cristales: las dos notas en cristal, una octava más arriba."""
    return room(two_notes(lambda m: glass(m, tau=0.45), a=84, b=91, total=1.2), wet=0.25)


def lift():
    """Mejorar un remonte: el «clonc» del mecanismo y un arpegio que sube."""
    out = silence(1.0)
    place(out, clonc(), 0.0, 0.7)
    for k, m in enumerate((72, 76, 79, 84)):
        place(out, add(pluck(m, decay=0.2), (bell(m + 12, tau=0.35), 0.4)), 0.07 + 0.065 * k, 0.55 + 0.12 * k)
    return room(out, wet=0.22)


def milestone():
    """Hito ×2: un brillo rápido arriba (do, mi, sol y do), sin llegar a chillar en el altavoz."""
    out = silence(0.8)
    for k, m in enumerate((84, 88, 91, 96)):
        place(out, bell(m, tau=0.2, index=0.5), 0.04 * k, 0.6 + 0.1 * k)
    n = len(out)
    t = np.arange(n) / SR
    sh = S.fft_filter(noise(0.8, 4), lambda f: S.hp_gain(7000.0, 2)(f) * S.lp_gain(12000.0, 1)(f))
    out += 0.015 * S.norm(sh) * np.exp(-t / 0.12)
    return room(out, wet=0.25)


def reward():
    """El premio de un anuncio (Turbo, doblar lo ganado): una subida rápida que acaba en brillo."""
    out = silence(1.3)
    place(out, riser(0.5, seed=6), 0.0, 0.35)
    n = samples(0.5)
    t = np.arange(n) / SR
    f = hz(60) * 2 ** (t / 0.5)
    glide = S.osc(S.table(66, "saw", 2500.0), f, n) * np.clip(t / 0.05, 0, 1) * (0.4 + 0.6 * t / 0.5)
    place(out, S.fft_filter(glide, S.lp_gain(3000.0, 1)), 0.0, 0.25)
    for k, m in enumerate((84, 88, 91, 96)):
        place(out, bell(m, tau=0.35, index=0.8), 0.48 + 0.03 * k, 0.5)
    place(out, pluck(72, decay=0.3) + pluck(79, decay=0.3), 0.48, 0.45)
    return room(out, wet=0.25)


def snow():
    """Nevada: copos que caen (campanas de arriba abajo, a ritmo irregular) y un soplo de viento."""
    rng = np.random.default_rng(8)
    out = silence(2.0)
    at = 0.02
    for k, m in enumerate((96, 93, 91, 88, 86, 84, 81, 79)):
        place(out, bell(m, tau=0.32, index=0.5), at, 0.55 * 0.92 ** k)
        at += rng.uniform(0.09, 0.17)
    place(out, wind(1.8, seed=9), 0.05, 0.18)
    return room(out, wet=0.3, seconds=1.6)


def achievement():
    """Logro: arpegio hasta la octava y un acorde que florece."""
    out = silence(2.0)
    for k, m in enumerate((72, 76, 79, 84)):
        place(out, add(pluck(m, decay=0.25), (bell(m, tau=0.4), 0.5)), 0.075 * k, 0.6 + 0.1 * k)
    place(out, pad((60, 64, 67, 71, 74), 1.1), 0.30, 0.5)
    place(out, bell(88, tau=0.7), 0.30, 0.45)
    place(out, bell(96, tau=0.45, index=0.6), 0.34, 0.2)
    return room(out, wet=0.28, seconds=1.5)


def cadence(chords, phrase, total, landing=None, wet=0.3):
    """Acordes (inicio, duración, notas) con una frase de campana y pluck (inicio, nota, volumen)."""
    out = silence(total)
    for t0, dur, notes in chords:
        place(out, pad(notes, dur, attack=0.03, release=0.5), t0, 0.55)
        place(out, S.bass(notes[0] - 12, dur, drive=0.6), t0, 0.15)
    for t0, m, v in phrase:
        place(out, add(pluck(m, decay=0.3), (bell(m, tau=0.5), 0.6)), t0, v)
    if landing is not None:
        place(out, S.kick(seed=1) * 0.5, landing, 0.6)
        place(out, crash(seed=2), landing, 0.1)
    return room(out, wet=wet, seconds=1.6)


def zone():
    """Zona nueva: fa y do (una cadencia de dos acordes) con una frase corta."""
    return cadence([(0.0, 0.42, (53, 57, 60, 65)), (0.42, 1.2, (48, 55, 60, 64, 67))],
                   [(0.0, 81, 0.7), (0.21, 79, 0.7), (0.42, 84, 0.9)], total=2.0)


def season():
    """Temporada nueva: re menor, sol y do (como la zona, un poco más grande) y un golpe al llegar."""
    chords = [(0.0, 0.3, (50, 57, 60, 65)), (0.3, 0.3, (43, 55, 59, 62, 67)), (0.6, 1.0, (48, 55, 60, 64, 67, 72))]
    phrase = [(0.0, 77, 0.6), (0.15, 81, 0.6), (0.3, 79, 0.65), (0.45, 83, 0.65), (0.6, 84, 0.85), (0.68, 88, 0.7),
              (0.76, 91, 0.7)]
    return cadence(chords, phrase, total=2.0, landing=0.6)


def station():
    """Estación nueva, la más grande: una subida, un golpe con el acorde entero y una cascada."""
    out = silence(2.0)
    place(out, riser(0.45, seed=12), 0.0, 0.3)
    cascade = [(0.45 + 0.06 * k, m, 0.75) for k, m in enumerate((79, 84, 88, 91, 96))]
    big = cadence([(0.45, 1.05, (48, 55, 60, 64, 67, 72, 76))], cascade, total=2.0, landing=0.45, wet=0.0)
    out += big[: len(out)]
    return room(out, wet=0.32, seconds=1.8)


def offline():
    """Resumen al volver: un acorde suave de bienvenida."""
    out = silence(1.5)
    place(out, pad((60, 64, 67, 71, 74), 0.9, attack=0.3, release=0.5, open_=0.4), 0.0, 0.5)
    place(out, bell(79, tau=0.5), 0.12, 0.5)
    place(out, bell(84, tau=0.6), 0.36, 0.55)
    return room(out, wet=0.3, seconds=1.4)


def offer():
    """Oferta del día: una campanilla suave, dos notas."""
    out = silence(1.0)
    place(out, bell(91, tau=0.35, index=0.6), 0.0, 0.6)
    place(out, bell(96, tau=0.4, index=0.6), 0.14, 0.7)
    return room(out, wet=0.25)


# Archivo, función y sonoridad (máximo momentáneo, LUFS). La Taquilla es lo que más suena: lo
# más suave. Los avisos grandes, lo más alto (la música va a −23 LUFS integrados).
EFFECTS = [
    ("sfx_tap_1", lambda: tap(0), -24.0),
    ("sfx_tap_2", lambda: tap(1), -24.0),
    ("sfx_tap_3", lambda: tap(2), -24.0),
    ("sfx_tap_4", lambda: tap(3), -24.0),
    ("sfx_buy_flow", buy_flow, -20.0),
    ("sfx_buy_slopes", buy_slopes, -20.0),
    ("sfx_buy_services", buy_services, -20.0),
    ("sfx_buy_upgrades", buy_upgrades, -20.0),
    ("sfx_buy_perk", buy_perk, -20.0),
    ("sfx_lift", lift, -18.0),
    ("sfx_milestone", milestone, -21.0),
    ("sfx_reward", reward, -18.0),
    ("sfx_offer", offer, -20.0),
    ("sfx_snow", snow, -18.0),
    ("sfx_achievement", achievement, -16.0),
    ("sfx_zone", zone, -16.0),
    ("sfx_season", season, -16.0),
    ("sfx_station", station, -16.0),
    ("sfx_offline", offline, -18.0),
]


def render(fn, target):
    """Genera un efecto, sin graves que el altavoz del móvil no da (así la sonoridad medida es
    la que se oye), sin la cola que ya no se oye, y a su sonoridad."""
    S.reset(41)
    x = S.fft_filter(fn(), S.hp_gain(120.0, 2))
    return S.normalize(trim(x), target, key="Mmax", ceiling=-1.5)


# Lo que se da por bueno al medir: la sonoridad, a medio LU de la buscada, y el pico verdadero.
TOLERANCE_LU = 0.5
MAX_TP = -1.0


def check(folder):
    """Mide los .ogg de [folder] con ebur128, sin generarlos: True si todos cumplen."""
    ok = True
    for name, _, target in EFFECTS:
        x = S.decode(os.path.join(folder, name + ".ogg"), channels=1)[:, 0]
        m = S.measure(x)
        good = abs(m["Mmax"] - target) <= TOLERANCE_LU and m["TP"] <= MAX_TP
        ok &= good
        print(f"{name:18s} Mmax {m['Mmax']:6.1f} (buscada {target:5.1f})  TP {m['TP']:6.1f}  "
              f"{len(x) / SR:4.2f} s  {'bien' if good else 'MAL'}")
    return ok


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--wav", help="carpeta donde dejar también un WAV de cada efecto")
    ap.add_argument("--only", help="solo este efecto (nombre del archivo, sin extensión)")
    ap.add_argument("--out", default=RAW, help="carpeta de los .ogg (por defecto, res/raw de la app)")
    ap.add_argument("--check", action="store_true", help="solo medir los .ogg que ya hay en --out")
    args = ap.parse_args()
    if args.check:
        sys.exit(0 if check(args.out) else 1)
    os.makedirs(args.out, exist_ok=True)
    if args.wav:
        os.makedirs(args.wav, exist_ok=True)
    report = {}
    for name, fn, target in EFFECTS:
        if args.only and name != args.only:
            continue
        x = render(fn, target)
        path = os.path.join(args.out, name + ".ogg")
        size = S.encode(x, path, quality=QUALITY, mono=True)
        m = S.measure(S.decode(path, channels=1)[:, 0])
        report[name] = {"target": target, "Mmax": round(m["Mmax"], 1), "TP": round(m["TP"], 1),
                        "seconds": round(len(x) / SR, 2), "KB": round(size / 1024, 1)}
        if args.wav:
            S.write_wav(os.path.join(args.wav, name + ".wav"), x)
        print(f"{name:18s} {report[name]}")
    total = sum(r["KB"] for r in report.values())
    print(f"total {total:.0f} KB")
    if args.wav:
        with open(os.path.join(args.wav, "effects.json"), "w") as fh:
            json.dump(report, fh, indent=1)


if __name__ == "__main__":
    main()
