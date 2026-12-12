"""Síntesis de los sonidos del juego, solo con numpy (y ffmpeg para medir y codificar).

Filtros por FFT, osciladores de tabla sin aliasing, los instrumentos de la música (pluck,
campana FM, supersierra, bajo), una batería suave, cascabeles, el giro de esquís, la mezcla por
buses (volumen, filtro, compresión lateral con el bombo, reverb y eco) y las medidas de
sonoridad (ebur128 de ffmpeg).

Todo trabaja en float64, mono (n,) o estéreo (n, 2), a SR Hz. El azar sale de RNG: reset() lo
vuelve a sembrar, así que cada vez sale el mismo archivo.
"""
import os
import re
import struct
import subprocess
import tempfile

import numpy as np

SR = 44100
RNG = np.random.default_rng(31)
_TAB = {}
_MEMO = {}
_KIT = {}


def reset(seed=31):
    """Vuelve a sembrar el azar y olvida las variantes guardadas (para repetir el mismo archivo)."""
    global RNG
    RNG = np.random.default_rng(seed)
    _MEMO.clear()
    _KIT.clear()


# ------------------------------------------------------------------------------- filtros

def fft_filter(x, gain_fn, pad=4096):
    """Filtra x multiplicando su espectro por gain_fn(f), en fase cero. Rellena con ceros para
    que la cola del filtro no dé la vuelta."""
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


def bp_gain(fc, q):
    """Campana en escala logarítmica, de ancho ~ fc/q."""
    def g(f):
        r = np.log2(np.maximum(f, 1e-3) / fc)
        bw = 1.0 / q
        return np.exp(-0.5 * (r / (bw * 0.85)) ** 2)
    return g


def fade(x, fin=0.0, fout=0.0):
    """Fundido de entrada y de salida (coseno), en segundos."""
    x = np.array(x, dtype=float)
    n = x.shape[0]
    if fin > 0:
        k = min(n, int(round(fin * SR)))
        w = 0.5 - 0.5 * np.cos(np.pi * np.arange(k) / k)
        x[:k] = (x[:k].T * w).T
    if fout > 0:
        k = min(n, int(round(fout * SR)))
        w = 0.5 + 0.5 * np.cos(np.pi * np.arange(k) / k)
        x[n - k:] = (x[n - k:].T * w).T
    return x


def reverb_ir(seconds=2.2, predelay=0.012, bright=5000.0, seed=7):
    """Respuesta al impulso estéreo sintética: ruido que decae, más oscuro con el tiempo."""
    rng = np.random.default_rng(seed)
    n = int(round(seconds * SR))
    t = np.arange(n) / SR
    ir = np.zeros((n, 2))
    bands = [(150, 1.15), (500, 1.0), (1500, 0.8), (4000, 0.55), (9000, 0.3)]
    for c in range(2):
        nz = rng.standard_normal(n)
        acc = np.zeros(n)
        prev = 0.0
        for fc, k in bands:
            seg = fft_filter(nz, lambda f, lo=prev, hi=fc: ((f >= lo) & (f < hi)).astype(float))
            acc += seg * np.exp(-t / (seconds * k / 6.9))
            prev = fc
        ir[:, c] = fft_filter(acc, lp_gain(bright, 1))
    ir *= np.clip(t / 0.03, 0, 1)[:, None]
    pd = int(round(predelay * SR))
    ir = np.concatenate([np.zeros((pd, 2)), ir])[:n]
    ir /= np.sqrt(np.sum(ir ** 2, axis=0, keepdims=True)) + 1e-12
    return ir


def convolve(x, ir):
    """Convolución por FFT de x (estéreo) con ir (estéreo); la salida incluye la cola."""
    n = x.shape[0]
    m = n + ir.shape[0]
    nfft = 1 << (m - 1).bit_length()
    out = np.empty((m, 2))
    for c in range(2):
        out[:, c] = np.fft.irfft(np.fft.rfft(x[:, c], nfft) * np.fft.rfft(ir[:, c], nfft), nfft)[:m]
    return out


# ------------------------------------------------------------------------------- osciladores

def hz(m):
    """Frecuencia de la nota MIDI m."""
    return float(440.0 * 2.0 ** ((float(m) - 69.0) / 12.0))


N_TAB = 8192


def table(m, shape="saw", fc=3000.0, order=2):
    """Una vuelta de onda con los armónicos de la nota m que caben bajo 15 kHz, ya pasados por un
    paso bajo suave en fc (así no hay aliasing). Se guardan para no repetir el cálculo."""
    key = (round(float(m) * 4), shape, round(fc), order)
    tab = _TAB.get(key)
    if tab is None:
        f0 = hz(m)
        kmax = int(min(N_TAB // 2 - 1, 15000.0 // f0))
        k = np.arange(1, kmax + 1, dtype=float)
        if shape == "saw":
            a = 1.0 / k
        elif shape == "square":
            a = np.where(k % 2 == 1, 1.0 / k, 0.0)
        else:
            raise ValueError(shape)
        a = a / np.sqrt(1.0 + (k * f0 / fc) ** (2 * order))
        spec = np.zeros(N_TAB // 2 + 1, dtype=complex)
        spec[1:kmax + 1] = -0.5j * N_TAB * a
        tab = np.fft.irfft(spec, N_TAB)
        _TAB[key] = tab
    return tab


def osc(tab, f, n, ph0=0.0):
    """Lee la tabla a la frecuencia f (número o array de n valores), con interpolación lineal."""
    if np.ndim(f) == 0:
        ph = ph0 + np.arange(n) * (float(f) / SR)
    else:
        ph = ph0 + np.concatenate(([0.0], np.cumsum(f[: n - 1]))) / SR
    x = (ph % 1.0) * N_TAB
    i0 = x.astype(np.int64) % N_TAB
    fr = x - np.floor(x)
    i1 = (i0 + 1) % N_TAB
    return tab[i0] + (tab[i1] - tab[i0]) * fr


def env(n, attack, off, release, decay=0.0, sustain=1.0):
    """Ataque (coseno), caída opcional hasta sustain y, desde off segundos, cierre hasta cero."""
    t = np.arange(n) / SR
    if decay > 0:
        e = sustain + (1.0 - sustain) * np.exp(-np.maximum(t - attack, 0.0) / decay)
    else:
        e = np.ones(n)
    ka = min(n, max(1, int(attack * SR)))
    e[:ka] *= 0.5 - 0.5 * np.cos(np.pi * np.arange(ka) / ka)
    k0 = int(off * SR)
    if k0 < n:
        dt = t[k0:] - t[k0]
        e[k0:] = e[k0] * np.exp(-dt / (release / 4.0)) * np.clip(1.0 - dt / release, 0.0, 1.0)
    return e


def end_fade(x, seconds=0.01):
    """Cierra el final de un sonido en [seconds], para que no acabe de golpe."""
    k = min(len(x), int(seconds * SR))
    x[len(x) - k:] *= np.linspace(1.0, 0.0, k)[:, None] if x.ndim == 2 else np.linspace(1.0, 0.0, k)
    return x


def norm(x):
    """Pico a 1."""
    return x / (np.max(np.abs(x)) + 1e-12)


def memo(fn, *args, k=3, **kw):
    """Guarda k versiones de un sonido (con fases distintas) y devuelve una al azar."""
    key = (fn.__name__, args, tuple(sorted(kw.items())))
    vs = _MEMO.get(key)
    if vs is None:
        vs = [fn(*args, **kw) for _ in range(k)]
        _MEMO[key] = vs
    return vs[int(RNG.integers(len(vs)))]


# ------------------------------------------------------------------------------- instrumentos

def pluck_note(m, decay=0.35, fdecay=0.10, dark=800.0, bright=3600.0, shape="saw", detune=6.0,
               length=None, attack=0.002):
    """Pluck: dos osciladores un poco desafinados; el filtro se cierra deprisa y el volumen cae."""
    length = length or min(2.5, decay * 6)
    n = int(length * SR)
    t = np.arange(n) / SR
    w = np.exp(-t / fdecay)
    tab_d, tab_b = table(m, shape, dark), table(m, shape, bright)
    x = np.zeros(n)
    for d in (-detune, detune):
        f = hz(m) * 2 ** (d / 1200.0)
        ph0 = RNG.uniform()
        a = osc(tab_d, f, n, ph0)
        b = osc(tab_b, f, n, ph0)
        x += a + (b - a) * w
    e = np.exp(-t / decay) * np.clip(t / attack, 0.0, 1.0)
    return end_fade(x * e / 2.0)


def fm_bell(m, length=3.0, ratio=3.5, index=1.2, itau=0.30, tau=1.2, body=0.4, gate=None):
    """Campana FM suave: el brillo del golpe se apaga pronto y queda un tono casi puro. Desde gate
    (s) se apaga más deprisa."""
    n = int(length * SR)
    t = np.arange(n) / SR
    f = hz(m)
    ph = RNG.uniform(0, 2 * np.pi)
    idx = index * np.exp(-t / itau) + 0.06
    x = np.sin(2 * np.pi * f * t + ph + idx * np.sin(2 * np.pi * ratio * f * t))
    x += body * np.sin(2 * np.pi * f * t + ph)
    e = np.exp(-t / tau) * np.clip(t / 0.003, 0.0, 1.0)
    if gate is not None and gate < length:
        k0 = int(gate * SR)
        e[k0:] *= np.exp(-(t[k0:] - t[k0]) / 0.25)
    return end_fade(x * e / (1.0 + body))


def supersaw(m, dur, t0=0.0, voices=7, spread=22.0, dark=900.0, bright=5500.0, w=0.5, attack=0.004,
             release=0.18, decay=0.0, sustain=1.0, width=0.85, side=0.55):
    """Supersierra: varias sierras desafinadas abiertas en estéreo. El filtro es un fundido entre
    una versión oscura y otra brillante; w (0–1) puede ser una función del tiempo de la pieza
    (t0 + t), para que el colchón se abra y se cierre despacio."""
    n = int((dur + release) * SR)
    t = np.arange(n) / SR
    ww = w(t0 + t) if callable(w) else np.full(n, float(w))
    tab_d, tab_b = table(m, "saw", dark), table(m, "saw", bright)
    out = np.zeros((n, 2))
    for d in np.linspace(-1.0, 1.0, voices):
        f = hz(m) * 2 ** (d * spread / 1200.0)
        ph0 = RNG.uniform()
        a = osc(tab_d, f, n, ph0)
        b = osc(tab_b, f, n, ph0)
        x = (a + (b - a) * ww) * (1.0 if abs(d) < 1e-9 else side)
        th = (d * width + 1) * np.pi / 4
        out[:, 0] += x * np.cos(th)
        out[:, 1] += x * np.sin(th)
    e = env(n, attack, dur, release, decay=decay, sustain=sustain) / (1.0 + side * (voices - 1)) * 1.6
    return out * e[:, None]


def bass(m, dur, drive=0.9, lp=1100.0, release=0.04, decay=0.25, sustain=0.75):
    """Bajo: seno grave y sierra filtrada (el altavoz del móvil no da el grave, pero sí los
    armónicos)."""
    n = int((dur + release) * SR)
    t = np.arange(n) / SR
    f = hz(m)
    x = np.sin(2 * np.pi * f * t) + drive * osc(table(m, "saw", lp, 2), f, n, 0.0)
    x = np.tanh(1.3 * x) / np.tanh(1.3)
    e = env(n, 0.003, dur, release, decay=decay, sustain=sustain)
    return x * e / (1.0 + 0.5 * drive)


# ------------------------------------------------------------------------------- batería

def kick(f_hi=380.0, f_lo=50.0, ptau=0.012, tau=0.26, click=0.6, cfc=1800.0, knock=0.7, kf=380.0,
         ktau=0.035, drive=2.2, length=0.5, seed=0):
    """Bombo: seno que cae deprisa de f_hi a f_lo, un golpe seco («knock») y un clic. El golpe y
    el clic son lo que se oye del bombo en el altavoz de un móvil, que no da el grave."""
    rng = np.random.default_rng(seed)
    n = int(length * SR)
    t = np.arange(n) / SR
    f = f_lo + (f_hi - f_lo) * np.exp(-t / ptau)
    ph = 2 * np.pi * np.cumsum(f) / SR
    body = np.sin(ph) * np.exp(-t / tau) + 0.22 * np.sin(2 * ph) * np.exp(-t / (tau * 0.45))
    nz = norm(fft_filter(rng.standard_normal(n), bp_gain(cfc, 0.8)))
    x = body + click * nz * np.exp(-t / 0.006) + knock * np.sin(2 * np.pi * kf * t) * np.exp(-t / ktau)
    x *= np.clip(t / 0.0006, 0.0, 1.0)
    x = np.tanh(drive * norm(x)) / np.tanh(drive)
    return end_fade(norm(x), 0.04)


def clap(fc=1500.0, q=0.9, tau=0.12, seed=0):
    """Palmas: tres golpes de ruido muy seguidos y una cola corta."""
    rng = np.random.default_rng(seed)
    n = int(0.45 * SR)
    t = np.arange(n) / SR
    nz = fft_filter(rng.standard_normal(n), bp_gain(fc, q))
    e = np.zeros(n)
    for k, d in enumerate((0.0, 0.010 + rng.uniform(-0.001, 0.001), 0.021 + rng.uniform(-0.001, 0.001))):
        dt = t - d
        e += np.where(dt >= 0, np.exp(-np.maximum(dt, 0) / 0.0045) * np.clip(dt / 0.0006, 0, 1), 0.0) * (
            0.75 if k < 2 else 1.0)
    dt = t - 0.024
    e += np.where(dt >= 0, 0.5 * np.exp(-np.maximum(dt, 0) / tau) * np.clip(dt / 0.003, 0, 1), 0.0)
    x = nz * e
    return end_fade(x / np.max(np.abs(x)), 0.05)


HAT_F = (205.3, 304.4, 369.6, 522.7, 540.0, 800.0)


def hat(open_=False, seed=0, tone=0.35, hp=7200.0, lp=12500.0):
    """Charles cerrado o abierto: ruido y unos parciales metálicos, solo agudo."""
    rng = np.random.default_rng(seed)
    n = int((0.42 if open_ else 0.10) * SR)
    t = np.arange(n) / SR
    metal = np.zeros(n)
    for f in HAT_F:
        m = 69 + 12 * np.log2(f * 1.6 / 440.0)
        metal += osc(table(m, "square", 20000.0, 1), f * 1.6, n, rng.uniform())
    x = (1 - tone) * rng.standard_normal(n) + tone * metal / 3.0
    x = fft_filter(x, lambda fr: hp_gain(hp, 2)(fr) * lp_gain(lp, 1)(fr))
    tau = 0.10 if open_ else 0.022
    x = x * np.exp(-t / tau) * np.clip(t / 0.0008, 0, 1)
    return end_fade(x / np.max(np.abs(x)), 0.02)


def shaker(seed=0):
    """Shaker: un soplo de ruido agudo."""
    rng = np.random.default_rng(seed)
    n = int(0.14 * SR)
    t = np.arange(n) / SR
    x = fft_filter(rng.standard_normal(n), lambda fr: bp_gain(6200.0, 1.1)(fr) * lp_gain(11000.0, 2)(fr))
    e = np.clip(t / 0.012, 0, 1) ** 2 * np.exp(-np.maximum(t - 0.012, 0) / 0.03)
    return end_fade(x * e / np.max(np.abs(x * e)), 0.02)


def kit(name, **kw):
    """Seis variantes de cada golpe (ruido distinto), para que no suene siempre idéntico."""
    key = (name, tuple(sorted(kw.items())))
    if key not in _KIT:
        fn = {"kick": kick, "clap": clap, "hat": hat, "ohat": lambda **k: hat(open_=True, **k),
              "shaker": shaker}[name]
        _KIT[key] = [fn(seed=s, **kw) for s in range(6)]
    vs = _KIT[key]
    return vs[int(RNG.integers(len(vs)))]


# Cascabeles: cada uno suena con unos parciales que no son armónicos (por eso suena a metal):
# (múltiplo de la frecuencia base, volumen, caída en s).
JINGLE_PARTIALS = ((1.0, 0.62, 0.07), (1.52, 0.15, 0.04), (2.06, 0.7, 0.05), (2.64, 0.85, 0.05), (3.42, 0.8, 0.04),
                   (4.03, 1.25, 0.035), (4.39, 1.3, 0.03))


def jingle(seed=0, bells=4, f0=2460.0, strikes=4, length=0.32):
    """Una sacudida de cascabeles: [bells] cascabeles parecidos (base ~f0 Hz). La bolita de cada
    uno da un golpe a los 12–26 ms y rebota [strikes] veces, cada vez más flojo, durante unos
    150 ms. Cada golpe, sus parciales metálicos (de 2,5 a 11 kHz) y un roce de ruido. Mono."""
    rng = np.random.default_rng(seed)
    n = int(length * SR)
    t = np.arange(n) / SR
    x = np.zeros(n)
    rattle = np.zeros(n)
    for _ in range(bells):
        fb = f0 * rng.uniform(0.95, 1.05)
        on, amp = rng.uniform(0.012, 0.026), 1.0
        for _ in range(strikes):
            dt = t - on
            tt = np.maximum(dt, 0.0)
            hit = np.zeros(n)
            for ratio, a, tau in JINGLE_PARTIALS:
                f = fb * ratio * (1.0 + rng.normal(0.0, 0.004))
                hit += a * rng.uniform(0.7, 1.0) * np.sin(2 * np.pi * f * tt + rng.uniform(0, 2 * np.pi)) * np.exp(
                    -tt / (tau * rng.uniform(0.8, 1.2)))
            x += np.where(dt >= 0, amp * hit * np.clip(tt / 0.0003, 0, 1), 0.0)
            rattle += np.where(dt >= 0, amp * np.exp(-tt / 0.008), 0.0)
            on += rng.uniform(0.025, 0.045)
            amp *= rng.uniform(0.5, 0.65)
    rattle /= np.max(rattle) + 1e-12
    hi = norm(fft_filter(rng.standard_normal(n), hp_gain(9000.0, 2)))
    lo = norm(fft_filter(rng.standard_normal(n), hp_gain(2500.0, 2)))
    x = norm(x) + (1.0 * hi + 0.2 * lo) * rattle
    return end_fade(norm(x), 0.03)


# ------------------------------------------------------------------------------- efectos de esquí

def sweep(noise, fc_of_u, q, frame=1024, hop=256):
    """Filtro paso banda que cambia con el tiempo (por bloques solapados). fc_of_u(u), u de 0 a 1."""
    n = len(noise) - frame
    win = np.hanning(frame)
    f = np.fft.rfftfreq(frame, 1.0 / SR)
    out = np.zeros(len(noise))
    acc = np.zeros(len(noise))
    for s in range(0, n, hop):
        g = bp_gain(fc_of_u(s / max(1, n)), q)(f)
        y = np.fft.irfft(np.fft.rfft(noise[s:s + frame] * win) * g, frame) * win
        out[s:s + frame] += y
        acc[s:s + frame] += win ** 2
    return out[:n] / np.maximum(acc[:n], 1e-3)


def swish(dur=0.8, f_lo=700.0, f_hi=2800.0, q=1.1, grain=0.55, pan=(-0.6, 0.6), seed=0):
    """Giro de esquís: el roce sube de tono y vuelve a bajar, con el grano de la nieve, y cruza
    de un lado al otro. Estéreo, pico 1."""
    rng = np.random.default_rng(seed)
    n = int(dur * SR)
    x = sweep(rng.standard_normal(n + 1024), lambda u: f_lo * (f_hi / f_lo) ** np.sin(np.pi * u), q)[:n]
    t = np.arange(n) / SR
    e = np.sin(np.pi * np.clip(t / dur, 0.0, 1.0)) ** 1.6
    gr = fft_filter(rng.standard_normal(n), lp_gain(55.0, 2))
    gr = np.clip(1.0 + grain * gr / (np.std(gr) + 1e-9), 0.15, 2.2)
    y = x * e * gr
    y /= np.max(np.abs(y)) + 1e-12
    p = np.linspace(pan[0], pan[1], n)
    th = (p + 1) * np.pi / 4
    return np.stack([y * np.cos(th), y * np.sin(th)], axis=1)


# ------------------------------------------------------------------------------- mezcla

class Mix:
    """Buses estéreo de [n] muestras. [origin]: la muestra del instante 0 (lo de antes es margen)."""

    def __init__(self, n, origin=0):
        self.n = n
        self.origin = origin
        self.bus = {}

    def add(self, name, x, at, gain=1.0, pan=0.0):
        """Suma x (mono con pan, o estéreo) al bus [name] en el segundo [at]."""
        b = self.bus.get(name)
        if b is None:
            b = self.bus[name] = np.zeros((self.n, 2))
        i = self.origin + max(0, int(round(at * SR)))
        if i >= self.n:
            return
        j = min(self.n, i + len(x))
        if x.ndim == 1:
            th = (pan + 1) * np.pi / 4
            b[i:j, 0] += x[: j - i] * gain * np.cos(th)
            b[i:j, 1] += x[: j - i] * gain * np.sin(th)
        else:
            b[i:j] += x[: j - i] * gain


def duck_env(n, starts, depth, attack=0.008, tau=0.15):
    """Compresión lateral: el volumen baja un momento con cada bombo y vuelve solo. [starts]: las
    muestras donde empieza cada bajada (pueden ser negativas: una que empezó antes)."""
    g = np.ones(n)
    k = int((attack + 6 * tau) * SR)
    t = np.arange(k) / SR
    shape = np.where(t < attack, 0.5 - 0.5 * np.cos(np.pi * t / attack), np.exp(-(t - attack) / tau))
    curve = 1.0 - depth * shape
    for i in starts:
        if i >= n or i + k <= 0:
            continue
        a = max(0, -i)
        j = min(n, i + k)
        g[i + a:j] = np.minimum(g[i + a:j], curve[a: j - i])
    return g


def pingpong(x, delay, fb=0.4, taps=7, lp=2600.0, hp=250.0):
    """Eco que salta de un lado al otro (solo la parte mojada)."""
    m = x.mean(axis=1)
    m = fft_filter(m, lambda f: lp_gain(lp, 1)(f) * hp_gain(hp, 1)(f))
    d = int(round(delay * SR))
    out = np.zeros((len(m) + d * taps, 2))
    for k in range(1, taps + 1):
        out[k * d:k * d + len(m), (k - 1) % 2] += m * fb ** (k - 1)
    return out


def process(mix, plan, duck_starts=(), duck_tau=0.15, rev_s=2.2, rev_hp=250.0, dly_s=0.5, dly_fb=0.4,
            dly_lp=2600.0, master_lp=12000.0, master_hp=32.0):
    """Mezcla los buses con su volumen, filtro, compresión lateral, reverb y eco.
    plan = {bus: {"db", "hp", "lp", "duck", "rev", "dly"}}. Devuelve la mezcla y cada bus ya
    tratado (sin reverb ni eco), para medirlo."""
    n = mix.n
    dry = np.zeros((n, 2))
    rsend = np.zeros((n, 2))
    dsend = np.zeros((n, 2))
    parts = {}
    for name, b in mix.bus.items():
        p = plan.get(name, {})
        x = b * 10 ** (p.get("db", 0.0) / 20)
        hp, lp = p.get("hp", 0.0), p.get("lp", 0.0)
        if hp or lp:
            def g(f, hp=hp, lp=lp):
                out = np.ones_like(f)
                if hp:
                    out = out * hp_gain(hp, 2)(f)
                if lp:
                    out = out * lp_gain(lp, 1)(f)
                return out
            x = fft_filter(x, g)
        if p.get("duck"):
            x = x * duck_env(n, duck_starts, p["duck"], tau=duck_tau)[:, None]
        dry += x
        if p.get("rev"):
            rsend += x * p["rev"]
        if p.get("dly"):
            dsend += x * p["dly"]
        parts[name] = x
    out = dry
    if rsend.any():
        ir = reverb_ir(seconds=rev_s, predelay=0.02, bright=5000.0, seed=11)
        rsend = fft_filter(rsend, hp_gain(rev_hp, 2))
        out = out + convolve(rsend, ir)[:n]
    if dsend.any():
        out = out + pingpong(dsend, dly_s, dly_fb, lp=dly_lp)[:n]
    out = fft_filter(out, lambda f: hp_gain(master_hp, 2)(f) * lp_gain(master_lp, 1)(f))
    return out, parts


def bands(x):
    """Energía por bandas, en dB respecto a 300–3000 Hz."""
    m = x.mean(axis=1) if x.ndim == 2 else x
    nfft = 16384
    w = np.hanning(nfft)
    acc = np.zeros(nfft // 2 + 1)
    for i in range(0, len(m) - nfft, nfft // 2):
        acc += np.abs(np.fft.rfft(m[i:i + nfft] * w)) ** 2
    f = np.fft.rfftfreq(nfft, 1 / SR)

    def e(lo, hi):
        return acc[(f >= lo) & (f < hi)].sum()

    ref = e(300, 3000)
    return {k: round(10 * np.log10(e(lo, hi) / ref + 1e-20), 1)
            for k, (lo, hi) in (("40-100", (40, 100)), ("100-300", (100, 300)),
                                ("3k-8k", (3000, 8000)), ("8k-16k", (8000, 16000)))}


# ------------------------------------------------------------------------------- medidas y archivos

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
    return subprocess.run(["ffmpeg", "-hide_banner", "-nostats"] + args, capture_output=True, text=True, check=False)


def measure_file(path):
    """Con ebur128 de ffmpeg: integrada I (LUFS), máximo momentáneo Mmax (ventana de 400 ms),
    LRA (LU), pico verdadero TP (dBTP) y la sonoridad a corto plazo S de cada 0,1 s."""
    r = _ffmpeg(["-i", path, "-filter_complex", "ebur128=peak=true:framelog=info", "-f", "null", "-"])
    err = r.stderr
    m_vals = [float(v) for v in re.findall(r"M:\s*(-?[\d.]+)", err)]
    rows = [(float(t), float(s)) for t, s in re.findall(r"t:\s*([\d.]+)\s+TARGET:.*?S:\s*(-?[\d.]+)", err)]
    summary = err[err.rfind("Summary:"):]
    i = float(re.search(r"I:\s*(-?[\d.]+) LUFS", summary).group(1))
    lra = float(re.search(r"LRA:\s*(-?[\d.]+) LU", summary).group(1))
    tp = re.search(r"Peak:\s*(-?[\d.]+|-inf) dBFS", summary)
    tp = float(tp.group(1)) if tp and tp.group(1) != "-inf" else -120.0
    return {"I": i, "Mmax": max(m_vals) if m_vals else -120.0, "LRA": lra, "TP": tp, "S": rows}


def measure(x):
    """Mide un array (mono o estéreo). Un sonido mono suena por los dos altavoces: se mide como
    estéreo con los dos canales iguales. Se rellena medio segundo para la ventana de 400 ms."""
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


def normalize(x, target, key="I", ceiling=-1.5):
    """Lleva x a [target] en [key] (I o Mmax) sin que el pico verdadero pase de [ceiling] dBTP;
    si hace falta, un limitador suave (tanh) recorta lo que sobra."""
    m = measure(x)
    y = x * 10 ** ((target - m[key]) / 20)
    m2 = measure(y)
    if m2["TP"] > ceiling:
        lim = 10 ** (ceiling / 20)
        y = np.tanh(y / lim) * lim
        m3 = measure(y)
        y = y * 10 ** ((target - m3[key]) / 20)
        m3 = measure(y)
        if m3["TP"] > ceiling:
            y = y * 10 ** ((ceiling - m3["TP"]) / 20)
    return y


def encode(x, path, quality=0, mono=False):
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


def decode(path, channels=2):
    """Lee un archivo de sonido con ffmpeg: array float (n, channels) a SR Hz."""
    r = subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-i", path, "-f", "f32le", "-ac",
                        str(channels), "-ar", str(SR), "-"], capture_output=True, check=True)
    return np.frombuffer(r.stdout, dtype=np.float32).astype(float).reshape(-1, channels)
