"""Música de fondo del juego: house suave de esquí, 118 ppm, Do mayor, 40 compases (81,4 s) que
empalman sin corte. Es la versión elegida en la parada 6c (docs/audio.md, apartado 17).

Uso, desde la raíz del repo (necesita numpy y ffmpeg; tarda 2–3 min):
    python3 tools/sound/music.py                # escribe app/src/main/res/raw/music_loop.ogg
    python3 tools/sound/music.py --check        # además mide el bucle, el empalme y los niveles
    python3 tools/sound/music.py --listen x.ogg  # tres vueltas seguidas para escuchar el empalme
    python3 tools/sound/music.py --check-file   # solo mide el archivo de la app, sin generarlo (segundos)
"""
import argparse
import os
import sys
import time

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import synth as S  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
OUT = os.path.join(ROOT, "app", "src", "main", "res", "raw", "music_loop.ogg")
SR = S.SR

# ------------------------------------------------------------------------------- notas y acordes

_NOTE = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}
_DUR = {"w": 4.0, "h": 2.0, "q": 1.0, "e": 0.5}
_QUAL = {"": (0, 4, 7), "maj7": (0, 4, 7, 11), "m7": (0, 3, 7, 10), "sus4": (0, 5, 7)}


def pitch(tok):
    """«C#6» -> nota MIDI."""
    i, acc = 1, 0
    while i < len(tok) and tok[i] in "b#":
        acc += -1 if tok[i] == "b" else 1
        i += 1
    return 12 * (int(tok[i:]) + 1) + _NOTE[tok[0].upper()] + acc


def dur(d):
    base = _DUR[d[0]]
    for c in d[1:]:
        if c == ".":
            base *= 1.5
    return base


def parse(text, bar=4, start=0.0):
    """Melodía en texto («C#6:h. B5:q | ...», «r» es silencio, «|» separa compases): lista de
    (pulso, duración, nota, acento)."""
    t, b0, notes = start, start, []
    for tok in text.split():
        if tok == "|":
            if abs((t - b0) - bar) > 1e-6:
                raise ValueError(f"compás de {t - b0} pulsos antes del pulso {t}")
            b0 = t
            continue
        p, d = tok.split(":")
        dd = dur(d)
        if p != "r":
            notes.append((t, dd, pitch(p), 0))
        t += dd
    return notes


def chord(sym):
    """«Amaj7», «E/G#» -> (raíz, intervalos, bajo), en clases de nota (0–11)."""
    bass = None
    if "/" in sym:
        sym, b = sym.split("/")
        bass = (_NOTE[b[0]] + (-1 if b[1:2] == "b" else 1 if b[1:2] == "#" else 0)) % 12
    root = _NOTE[sym[0]]
    i = 1
    while i < len(sym) and sym[i] in "b#":
        root += -1 if sym[i] == "b" else 1
        i += 1
    root %= 12
    return root, _QUAL[sym[i:]], bass if bass is not None else root


def qual(sym):
    s = sym.split("/")[0]
    i = 1
    while i < len(s) and s[i] in "b#":
        i += 1
    return s[i:]


def bars(text):
    """«A B,C D» -> [["A"], ["B", "C"], ["D"]]: un compás por grupo, partido a partes iguales."""
    return [b.split(",") for b in text.split()]


def segs(text, start):
    """(pulso, duración, acorde) de cada acorde."""
    out, t = [], start
    for chs in bars(text):
        L = 4 / len(chs)
        for sym in chs:
            out.append((t, L, sym))
            t += L
    return out


def runs(text, start):
    """Como segs, pero une compases seguidos con el mismo acorde (el colchón no se corta)."""
    out = []
    for b, L, sym in segs(text, start):
        if out and out[-1][2] == sym and abs(out[-1][0] + out[-1][1] - b) < 1e-9:
            out[-1] = (out[-1][0], out[-1][1] + L, sym)
        else:
            out.append((b, L, sym))
    return out


# Voces de cada acorde (semitonos sobre la raíz): colchón abierto, arpegio y acordes cortos.
PAD_IV = {"maj7": (0, 7, 11, 16), "m7": (0, 7, 10, 15), "": (0, 7, 12, 16), "sus4": (0, 7, 12, 17)}
ARP_IV = {"maj7": (0, 4, 7, 11, 12, 16), "m7": (0, 3, 7, 10, 12, 15), "": (0, 4, 7, 12, 16, 19),
          "sus4": (0, 5, 7, 12, 17, 19)}
STAB_IV = {"maj7": (4, 7, 11, 14), "m7": (3, 7, 10, 14), "": (4, 7, 12, 14), "sus4": (5, 7, 12, 14)}
# Notas de paso que se dan por buenas sobre cada tipo de acorde (para la comprobación).
TENS = {"": {2, 9}, "maj7": {2, 9, 6}, "m7": {2, 5, 9}, "sus4": {2, 9}}


def tones(sym, ivs, lo):
    root = chord(sym)[0]
    r = lo + (root - lo) % 12
    return [r + iv for iv in ivs[qual(sym)]]


def bass_note(sym, lo):
    return lo + ((chord(sym)[2] - lo) % 12)


# ------------------------------------------------------------------------------- la pieza

# Escrita en Mi mayor y bajada 4 semitonos (SHIFT): así quedó la versión elegida, en Do mayor.
# Las melodías y los acordes son propios (parada 4b); no copian nada.
SHIFT = -4
BPM = 118
A = "Amaj7 E/G# F#m7 Bsus4,B Amaj7 E/G# F#m7 Bsus4,B"
B = "C#m7 Amaj7 E B C#m7 Amaj7 E B"
BELL_B = """G#5:h. E5:q | C#6:h B5:h | G#5:w | F#5:h. r:q |
G#5:h. B5:q | C#6:h E6:h | E6:h B5:h | D#6:h. r:q |"""
BELL_A = """C#6:h. B5:q | B5:h G#5:h | A5:h. C#6:q | B5:w |
C#6:h. E6:q | E6:h B5:h | A5:h. G#5:q | F#5:h D#6:h |"""
ARP = (0, 2, 4, 3, 5, 3, 4, 2)
# Las partes del bucle: (nombre, acordes, melodía). La entrada A0 solo lleva una campana lejana.
FORM = (("A0", A, None), ("B1", B, BELL_B), ("A1", A, BELL_A), ("B2", B, BELL_B), ("A2", A, BELL_A))
OFF = (0.5, 1.5, 2.5, 3.5)
KICK = {"f_hi": 330.0, "f_lo": 50.0, "tau": 0.24, "knock": 0.55, "click": 0.4, "drive": 1.9}
SHAKE16 = tuple((0.25 * i, (0.6, 0.35, 1.0, 0.35)[i % 4]) for i in range(16))

SPB = 60.0 / BPM
BEATS = sum(4 * len(bars(ch)) for _, ch, _ in FORM)
LOOP = int(round(BEATS * SPB * SR))  # la vuelta, en muestras: se redondea una vez y vale para todo
PRE = int(round(0.25 * SR))  # margen antes del principio (lo que un filtro adelanta)
TAIL = int(round(6.0 * SR))  # colas que pasan del final: notas, reverb y eco

# Volumen de cada bus respecto a la mezcla (LU) y cómo se trata. Los cascabeles se ajustan solos.
TARGETS = {"kick": -7.0, "bass": -8.0, "clap": -15.0, "hat": -18.5, "shaker": -21.0, "pad": -10.5, "arp": -12.5,
           "stab": -11.5, "lead": -8.3, "lead2": -10.5, "cascabeles": -21.5, "giro": -18.0}
PLAN = {"kick": {}, "bass": {"duck": 0.3}, "clap": {"lp": 8000, "rev": 0.15}, "hat": {}, "shaker": {"lp": 10000},
        "pad": {"hp": 150, "duck": 0.5, "rev": 0.28}, "arp": {"hp": 200, "duck": 0.25, "rev": 0.22, "dly": 0.25},
        "stab": {"hp": 180, "duck": 0.3, "rev": 0.22}, "lead": {"hp": 180, "lp": 5500, "duck": 0.1, "rev": 0.28, "dly": 0.18},
        "lead2": {"hp": 300, "rev": 0.38, "dly": 0.3}, "cascabeles": {"hp": 2000, "lp": 11000}, "giro": {"rev": 0.25}}
FX = {"rev_s": 1.8, "dly_s": 0.75 * SPB, "dly_fb": 0.32, "dly_lp": 3200.0, "duck_tau": 0.14, "master_lp": 13000.0}


def s(beat):
    return beat * SPB


class Piece:
    """Los buses de una vuelta, con margen antes y después, y el azar de la interpretación: cada
    golpe con un volumen un poco distinto y, algunos, un pelín fuera de tiempo."""

    def __init__(self):
        self.mix = S.Mix(PRE + LOOP + TAIL, origin=PRE)
        self.kicks = []
        self.rng = np.random.default_rng(29)
        self.bells = np.random.default_rng(43)
        self.checks = []

    def vh(self, v, sd=0.045):
        """Volumen humano: ±4–5 % al azar."""
        return max(0.05, v * (1.0 + self.rng.normal(0.0, sd)))

    def add(self, bus, x, beat, gain=1.0, pan=0.0, tj=0.003):
        self.mix.add(bus, x, max(0.0, s(beat) + self.rng.normal(0.0, tj)), gain, pan)


def drums(P, t, shaker):
    """Un compás: bombo en cada pulso, palmas en el 2 y el 4, charles abierto a contratiempo y,
    en la segunda mitad, shaker en semicorcheas."""
    for o in (0, 1, 2, 3):
        P.add("kick", S.kit("kick", **KICK), t + o, gain=P.vh(1.0, 0.02), tj=0.0)
        P.kicks.append(s(t + o))
    for o in (1, 3):
        P.add("clap", S.kit("clap"), t + o, gain=P.vh(0.6, 0.04), pan=0.04, tj=0.0)
    for o in OFF:
        P.add("hat", S.kit("ohat"), t + o, gain=P.vh(0.24, 0.05), pan=0.2, tj=0.0)
    for o, a in shaker:
        P.add("shaker", S.kit("shaker"), t + o, gain=P.vh(0.3 * a, 0.1), pan=-0.3, tj=0.0)


def bassline(P, ch, start, vel=0.85, lo=33):
    """Bajo a contratiempo, siempre en la misma octava."""
    for b, L, sym in segs(ch, start):
        r = bass_note(sym, lo)
        r = lo + ((r + SHIFT - lo) % 12)
        for o in OFF:
            if o < L:
                P.add("bass", S.memo(S.bass, r, round(s(0.42), 3), k=1), b + o, gain=P.vh(vel, 0.03), tj=0.0)


def pad(P, ch, start, w, vel=0.5, lo=52):
    """Colchón de supersierra que se abre y se cierra despacio."""
    for b, L, sym in runs(ch, start):
        for i, m in enumerate(tones(sym, PAD_IV, lo)):
            x = S.supersaw(m + SHIFT, s(L) - 0.03, t0=s(b), voices=5, spread=16.0, dark=650.0, bright=4200.0, w=w,
                           attack=0.03, release=0.35, width=0.9)
            P.add("pad", x, b, gain=vel * (0.8 if i == 0 else 1.0), tj=0.0)


def arp(P, ch, start, step, vel, bright, lo=57):
    """Pluck en arpegio (corcheas, o semicorcheas en la segunda mitad), de un lado al otro."""
    kw = {"decay": 0.17, "fdecay": 0.05, "dark": 800.0, "bright": bright, "length": 0.6}
    for b, L, sym in segs(ch, start):
        ns = [m + SHIFT for m in tones(sym, ARP_IV, lo)]
        for i in range(int(round(L / step))):
            on = abs((i * step) % 1.0) < 1e-9
            P.add("arp", S.memo(S.pluck_note, ns[ARP[i % len(ARP)]], **kw), b + i * step,
                  gain=P.vh(vel * (1.0 if on else 0.8)), pan=(-0.35, 0.35)[i % 2], tj=0.0)


def stabs(P, ch, start, vel=0.28, w=0.42, lo=55):
    """Acordes cortos y suaves a contratiempo (segunda mitad)."""
    for b, L, sym in segs(ch, start):
        ts = [m + SHIFT for m in tones(sym, STAB_IV, lo)]
        for o in OFF:
            if o >= L - 1e-9:
                continue
            at = b + o
            v = P.vh(vel, 0.03)
            for j, m in enumerate(ts):
                x = S.supersaw(m, s(0.32), t0=s(at), voices=7, spread=20.0, dark=900.0, bright=6000.0, w=w,
                               attack=0.003, release=0.12, width=0.9)
                P.add("stab", x, at, gain=v * (0.85 if j == 0 else 1.0), tj=0.0)


_JINGLES = {}  # las seis sacudidas, hechas una sola vez


def jingles(P, start, nbars):
    """Cascabeles en corcheas, más fuertes a contratiempo; cada sacudida, una de seis al azar."""
    for k in range(nbars):
        for i in range(8):
            at = s(start + 4 * k + 0.5 * i + P.bells.normal(0.0, 0.002))
            v = (14, 22)[i % 2] + int(P.bells.integers(-2, 3))
            seed = int(P.bells.integers(6))
            if seed not in _JINGLES:
                _JINGLES[seed] = S.jingle(seed=seed)
            P.mix.add("cascabeles", _JINGLES[seed], max(0.0, at), gain=(v / 22.0) ** 2, pan=0.1)


def pluck(m):
    return S.memo(S.pluck_note, m, decay=0.42, fdecay=0.12, dark=1200.0, bright=5200.0, detune=8.0, k=2)


def bell(m, d):
    return S.fm_bell(m, length=max(1.6, s(d) + 1.2), gate=s(d) + 0.2)


def melody(P, name, ch, start, mel):
    """La melodía en pluck (una octava más grave) y en campana."""
    notes = parse(mel, 4, start)
    P.checks.append((name, notes, ch, start))
    for b, d, p, _ in notes:
        P.add("lead", pluck(p - 12 + SHIFT), b, gain=P.vh(0.85, 0.04), tj=0.001)
    for b, d, p, _ in notes:
        P.add("lead2", bell(p + SHIFT, d), b, gain=P.vh(0.6, 0.04), tj=0.001)


def distant_bell(P, name, ch, start):
    """En la entrada, la campana (y el pluck, más bajo) dan solo la primera nota de cada compás
    de la melodía A, en blanca: como una campana lejana del telesilla."""
    notes = parse(BELL_A, 4, 0.0)
    out = []
    for k in range(len(bars(ch))):
        first = [n for n in notes if abs(n[0] - 4 * k) < 1e-9]
        if first:
            out.append((start + 4 * k, min(2.0, first[0][1]), first[0][2], 0))
    P.checks.append((name, out, ch, start))
    for b, d, p, _ in out:
        P.add("lead2", bell(p + SHIFT, d), b, gain=P.vh(0.5, 0.04), tj=0.001)
        P.add("lead", pluck(p - 12 + SHIFT), b, gain=P.vh(0.5, 0.04), tj=0.001)


def arrange(P):
    """Una vuelta entera. Cada parte añade o quita una capa, sin subidas ni golpes, y entre partes
    suena un giro de esquís suave (también al volver a empezar)."""
    wpad = lambda t: 0.30 + 0.08 * np.sin(2 * np.pi * t / s(32))  # noqa: E731  (el colchón respira)
    start = 0
    for k_sw, (name, ch, mel) in enumerate(FORM):
        nb = len(bars(ch))
        rich = name in ("B2", "A2")
        for k in range(nb):
            drums(P, start + 4 * k, SHAKE16 if rich else ())
        bassline(P, ch, start)
        pad(P, ch, start, wpad)
        if rich:
            arp(P, ch, start, 0.25, 0.3, 4400.0)
        else:
            arp(P, ch, start, 0.5, 0.36, 3400.0)
        jingles(P, start, nb)
        if mel:
            melody(P, name, ch, start, mel)
        else:
            distant_bell(P, name, ch, start)
        if rich:
            stabs(P, ch, start)
        if start > 0:
            swish(P, start, k_sw - 1)
        start += 4 * nb
    # El giro que lleva de la última parte a la primera, al dar la vuelta.
    swish(P, start, len(FORM) - 1)


def swish(P, beat, k):
    """Giro de esquís que acaba de cruzar 0,5 s después del principio de la parte."""
    pan = (-0.6, 0.6) if k % 2 else (0.6, -0.6)
    P.add("giro", S.swish(1.1, pan=pan, seed=k), beat - 0.6 / SPB, gain=0.9, tj=0.0)


# ------------------------------------------------------------------------------- el bucle

def fold(x):
    """Da la vuelta a lo que cae fuera: las colas de después del final se suman al principio, y el
    margen de antes del principio, al final. Así el final empalma con el principio como si la
    música no parara nunca."""
    y = x[PRE:PRE + LOOP].copy()
    y[:TAIL] += x[PRE + LOOP:PRE + LOOP + TAIL]
    y[LOOP - PRE:] += x[:PRE]
    return y


def duck_starts(kicks):
    """Muestras donde empieza la bajada de cada bombo, también los de la vuelta anterior y la
    siguiente: las colas de la vuelta se agachan con el bombo igual que el resto."""
    base = [PRE + int(round(t * SR)) for t in kicks]
    return [i + k * LOOP for k in (-1, 0, 1) for i in base]


def mix_loop(P, plan):
    """Mezcla con [plan] y da la vuelta: (bucle, cada bus ya tratado y con la vuelta dada)."""
    out, parts = S.process(P.mix, plan, duck_starts(P.kicks), **FX)
    return fold(out), {k: fold(v) for k, v in parts.items()}


def calibrate(P, plan, rounds=3):
    """Ajusta el volumen de cada bus hasta su objetivo respecto a la mezcla (medido en la vuelta)."""
    for name in TARGETS:
        plan.setdefault(name, {}).setdefault("db", 0.0)
    for r in range(rounds + 1):
        y, parts = mix_loop(P, plan)
        mf = S.measure(y)["I"]
        rel = {k: round(S.measure(x)["I"] - mf, 1) for k, x in parts.items()}
        if r == rounds:
            return y, rel
        for name, tgt in TARGETS.items():
            if name in rel:
                plan[name]["db"] += tgt - rel[name]


def check_notes(checks):
    """Notas largas en tiempo fuerte que no son del acorde ni una tensión habitual: tiene que
    salir cero."""
    bad = []
    for name, notes, ch, start in checks:
        chords = bars(ch)
        for b, d, p, _ in notes:
            rel_b = b - start
            k = int((rel_b + 1e-9) // 4)
            if k >= len(chords) or d < 0.5 or abs(rel_b % 1) > 1e-6:
                continue
            seg = 4 / len(chords[k])
            sym = chords[k][min(len(chords[k]) - 1, int((rel_b - 4 * k + 1e-9) // seg))]
            root, q, _ = chord(sym)
            if p % 12 not in {(root + iv) % 12 for iv in q} and (p - root) % 12 not in TENS[qual(sym)]:
                bad.append(f"{name}: compás {k + 1}, nota {p} sobre {sym}")
    return bad


def build():
    """La vuelta mezclada (sin normalizar), los volúmenes por bus y la pieza."""
    S.reset(31)
    P = Piece()
    arrange(P)
    plan = {k: dict(v) for k, v in PLAN.items()}
    y, rel = calibrate(P, plan)
    return y, rel, plan, P


# ------------------------------------------------------------------------------- comprobaciones

PHONE = lambda f: S.hp_gain(400.0, 4)(f) * S.lp_gain(9000.0, 1)(f)  # noqa: E731  (altavoz de móvil)


def seam_report(path):
    """Mide el archivo ya codificado: longitud exacta y si el empalme se nota. El empalme se
    compara con los otros 39 inicios de compás de la vuelta (en todos entra un bombo): saltos
    entre muestras, cambio de espectro en 10 ms y agudos en 2 ms (un clic). Los filtros y el
    códec reparten el golpe del bombo en unas muestras: se toma el máximo en ±1 ms. Y el volumen
    de los 2 s de antes y de después del empalme, junto al de los otros cambios de parte."""
    x = S.decode(path)
    out = {"muestras": len(x), "esperadas": LOOP}
    tiled = np.concatenate([x, x, x])
    m = tiled.mean(axis=1)
    jump = np.max(np.abs(np.diff(tiled, axis=0)), axis=1)  # jump[i]: de la muestra i a la i+1
    starts = [LOOP + int(round(s(4 * k) * SR)) for k in range(1, int(BEATS / 4))]  # 2.ª vuelta
    seam = 2 * LOOP  # el empalme de la 2.ª vuelta con la 3.ª
    r = int(0.001 * SR)

    def pct(v, ref):
        return round(float(np.mean(np.asarray(ref) < v) * 100), 1)

    def peak(v, i):
        return float(np.max(v[i - r:i + r]))

    js = float(jump[seam - 1])
    jw, jb = peak(jump, seam), [peak(jump, i) for i in starts]
    out["salto"] = {"empalme": round(js, 5), "percentil_todas_las_muestras": pct(js, jump),
                    "max_1ms_empalme": round(jw, 5), "max_1ms_mediana_compases": round(float(np.median(jb)), 5),
                    "max_1ms_max_compases": round(max(jb), 5), "percentil_entre_compases": pct(jw, jb)}
    hop = int(0.01 * SR)
    win = np.hanning(hop)

    def flux(i):
        a = np.abs(np.fft.rfft(m[i - hop:i] * win))
        b = np.abs(np.fft.rfft(m[i:i + hop] * win))
        return float(np.sum(np.maximum(b - a, 0.0)))

    fs, fb = flux(seam), [flux(i) for i in starts]
    out["flujo_10ms"] = {"empalme": round(fs, 3), "mediana_inicios_de_compas": round(float(np.median(fb)), 3),
                         "percentil_entre_compases": pct(fs, fb)}
    hf = S.fft_filter(m, S.hp_gain(10000.0, 4))
    w = int(0.002 * SR)
    e = np.convolve(hf ** 2, np.ones(w) / w, mode="same")
    es, eb = peak(e, seam), [peak(e, i) for i in starts]
    out["agudos_2ms"] = {"empalme_db_sobre_mediana_compases": round(10 * np.log10(es / np.median(eb)), 1),
                         "percentil_entre_compases": pct(es, eb)}
    n2 = 2 * SR
    cuts = {"A2>A0 (empalme)": seam}
    b0 = 0
    for (n_a, ch, _), (n_b, _, _) in zip(FORM, FORM[1:]):
        b0 += 4 * len(bars(ch))
        cuts[f"{n_a}>{n_b}"] = LOOP + int(round(s(b0) * SR))
    out["I_2s_antes_despues"] = {k: [S.measure(tiled[i - n2:i])["I"], S.measure(tiled[i:i + n2])["I"]]
                                 for k, i in cuts.items()}
    return out


def level_report(y, rel, plan, P):
    """Bandas, LRA, volumen por partes, buses y lo que se oye por el altavoz de un móvil, a −18
    LUFS (como las muestras de la parada)."""
    z = S.normalize(y, -18.0, key="I", ceiling=-1.5)
    m = S.measure(z)
    out = {"I": m["I"], "TP": m["TP"], "LRA": m["LRA"], "bandas": S.bands(y), "buses": rel}
    st = np.array(m["S"])
    secs, start = {}, 0
    for name, ch, _ in FORM:
        a, b = s(start) + 3.0, s(start + 4 * len(bars(ch)))
        sel = (st[:, 0] >= a) & (st[:, 0] <= b)
        secs[name] = round(float(10 * np.log10(np.mean(10 ** (st[sel, 1] / 10)))), 1)
        start += 4 * len(bars(ch))
    out["partes"] = secs
    parts = {k: fold(x * 10 ** (plan.get(k, {}).get("db", 0.0) / 20)) for k, x in P.mix.bus.items()}
    dry = sum(parts.values())
    ph = S.measure(S.fft_filter(dry, PHONE))["I"]
    out["movil"] = {"total": round(ph - S.measure(dry)["I"], 1),
                    "buses": {k: round(S.measure(S.fft_filter(x, PHONE))["I"] - ph, 1) for k, x in parts.items()}}
    out["notas_fuera"] = check_notes(P.checks)
    return out


def check_file(path):
    """Mide el archivo ya hecho, sin generarlo: True si la longitud, el volumen, el pico y el
    empalme están bien. El empalme no puede destacar entre los inicios de compás (ni salto, ni
    cambio de espectro, ni clic)."""
    import json
    m = S.measure_file(path)
    seam = seam_report(path)
    print(json.dumps({"archivo": {k: m[k] for k in ("I", "TP", "LRA")}, "empalme": seam}, ensure_ascii=False,
                     indent=1))
    checks = {
        "longitud justa": seam["muestras"] == seam["esperadas"],
        "−23 LUFS": abs(m["I"] + 23.0) <= 0.5,
        "pico ≤ −1 dBTP": m["TP"] <= -1.0,
        "salto como un compás": seam["salto"]["percentil_entre_compases"] <= 95.0,
        "espectro como un compás": seam["flujo_10ms"]["percentil_entre_compases"] <= 95.0,
        "sin clic": seam["agudos_2ms"]["empalme_db_sobre_mediana_compases"] <= 3.0,
    }
    for k, v in checks.items():
        print(f"{k}: {'bien' if v else 'MAL'}")
    return all(checks.values())


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--out", default=OUT)
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--check-file", action="store_true", help="solo medir el archivo de --out, sin generarlo")
    ap.add_argument("--listen", help="tres vueltas del archivo del juego, a −18 LUFS, para escuchar")
    a = ap.parse_args()
    if a.check_file:
        sys.exit(0 if check_file(a.out) else 1)
    t0 = time.time()
    y, rel, plan, P = build()
    bad = check_notes(P.checks)
    if bad:
        raise SystemExit("notas fuera del acorde:\n" + "\n".join(bad))
    game = S.normalize(y, -23.0, key="I", ceiling=-1.5)
    os.makedirs(os.path.dirname(a.out), exist_ok=True)
    size = S.encode(game, a.out, quality=0)
    print(f"{os.path.relpath(a.out, ROOT)}: {size / 1024:.0f} KB, {LOOP} muestras ({LOOP / SR:.2f} s), "
          f"{time.time() - t0:.0f} s")
    if a.listen:
        x = S.decode(a.out)
        S.encode(S.normalize(np.concatenate([x, x, x]), -18.0, key="I", ceiling=-1.5), a.listen, quality=5)
    if a.check:
        import json
        print(json.dumps({"archivo": S.measure(S.decode(a.out)) | {"S": None}, "empalme": seam_report(a.out),
                          "niveles": level_report(y, rel, plan, P),
                          "db": {k: round(v.get("db", 0.0), 1) for k, v in plan.items()}},
                         ensure_ascii=False, indent=1))


if __name__ == "__main__":
    main()
