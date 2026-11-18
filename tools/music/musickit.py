"""A small additive synthesizer for the mod's soundtrack. Each track is one script in this directory that builds a
`Mix`, places instrument notes on it and calls `finish`, which writes sounds/music/<name>.ogg.

Times are in beats of the mix's tempo unless a name says seconds. Instruments return mono sample arrays; `Mix.add`
pans them into the stereo mix and sends part of them to the shared hall reverb and the ping-pong delay.
"""
import re
from pathlib import Path

import numpy as np
import soundfile
from scipy import signal

SR = 44100
ROOT = Path(__file__).resolve().parents[2]
MUSIC = ROOT / "src/main/resources/assets/foundation/sounds/music"

_STEPS = {"C": -9, "D": -7, "E": -5, "F": -4, "G": -2, "A": 0, "B": 2}


def hz(note: str | float) -> float:
    """`"A4"`, `"F#3"` or `"Bb2"` as a frequency; a number passes through."""
    if not isinstance(note, str):
        return note
    letter, accidental, octave = re.fullmatch(r"([A-G])([#b]?)(-?\d)", note).groups()
    semis = _STEPS[letter] + {"#": 1, "b": -1, "": 0}[accidental] + 12 * (int(octave) - 4)
    return 440.0 * 2 ** (semis / 12)


def _t(seconds: float) -> np.ndarray:
    return np.arange(int(seconds * SR)) / SR


def envelope(seconds: float, attack: float, release: float) -> np.ndarray:
    """Raised-cosine attack, flat hold, raised-cosine release."""
    n = int(seconds * SR)
    a = min(int(attack * SR), n)
    r = min(int(release * SR), n - a)
    e = np.ones(n)
    e[:a] = 0.5 - 0.5 * np.cos(np.linspace(0, np.pi, a))
    if r:
        e[n - r:] = 0.5 + 0.5 * np.cos(np.linspace(0, np.pi, r))
    return e


def _phase(freq: np.ndarray | float, n: int) -> np.ndarray:
    if np.isscalar(freq):
        return 2 * np.pi * freq * np.arange(n) / SR
    return 2 * np.pi * np.cumsum(freq) / SR


def _harmonics(phase: np.ndarray, f: float, rolloff: float, bright: float, fmax: float, rng) -> np.ndarray:
    out = np.zeros_like(phase)
    for k in range(1, int(fmax / f) + 1):
        out += np.sin(k * phase + rng.uniform(0, 2 * np.pi)) * k ** -rolloff * np.exp(-(k - 1) / bright)
    return out


def pad(note, seconds, attack=2.0, release=2.5, bright=4.0, voices=3, detune=7.0, rng=None):
    """A slow string-machine chord voice: detuned saws with a soft top."""
    rng = rng or np.random.default_rng()
    f = hz(note)
    t = _t(seconds)
    out = np.zeros_like(t)
    for v in range(voices):
        cents = detune * (v - (voices - 1) / 2)
        drift = 1 + 0.0015 * np.sin(2 * np.pi * rng.uniform(0.05, 0.15) * t + rng.uniform(0, 6))
        fv = f * 2 ** (cents / 1200) * drift
        out += _harmonics(_phase(fv, len(t)), f, 1.0, bright, 7000, rng)
    return out / voices * envelope(seconds, attack, release) * 0.5


def lead(note, seconds, attack=0.25, release=0.8, bright=3.0, vibrato=0.004, rng=None):
    """A breathy horn or flute line voice with a delayed vibrato."""
    rng = rng or np.random.default_rng()
    f = hz(note)
    t = _t(seconds)
    depth = vibrato * np.clip((t - 0.4) / 0.8, 0, 1)
    freq = f * (1 + depth * np.sin(2 * np.pi * 5.1 * t))
    tone = _harmonics(_phase(freq, len(t)), f, 1.4, bright, 6000, rng)
    breath = signal.sosfilt(signal.butter(2, [f * 1.5, min(f * 6, 15000)], "bandpass", fs=SR, output="sos"),
                            rng.standard_normal(len(t))) * 0.06
    return (tone + breath) * envelope(seconds, attack, release) * 0.45


def keys(note, seconds, velocity=0.7, ring=2.5, rng=None):
    """A felt piano note: inharmonic partials that die faster the higher they are. The note sounds for `seconds`
    and then damps over a short release, so the returned array is a little longer than `seconds`."""
    rng = rng or np.random.default_rng()
    f = hz(note)
    total = seconds + 0.35
    t = _t(total)
    out = np.zeros_like(t)
    for k in range(1, 14):
        fk = k * f * np.sqrt(1 + 0.0004 * k * k)
        if fk > 12000:
            break
        decay = (1.0 / ring) * (1 + 0.55 * (k - 1)) * (f / 262) ** 0.35
        out += np.sin(2 * np.pi * fk * t + rng.uniform(0, 6)) * k ** -(2.2 - velocity) * np.exp(-decay * t)
    hammer = signal.sosfilt(signal.butter(2, min(f * 8, 9000), fs=SR, output="sos"), rng.standard_normal(len(t)))
    out += hammer * np.exp(-t * 90) * 0.15 * velocity
    damp = np.ones_like(t)
    tail = t >= seconds
    damp[tail] = np.exp(-(t[tail] - seconds) * 14)
    attack = np.clip(t / 0.004, 0, 1)
    return out * damp * attack * velocity * 0.4


def bell(note, seconds, ratio=3.5, index=2.0, decay=1.2, velocity=0.6):
    """An FM bell; a low `ratio` near 1.4 gives a metallic groan instead."""
    f = hz(note)
    t = _t(seconds)
    mod = index * np.exp(-t * decay * 1.6) * np.sin(2 * np.pi * f * ratio * t)
    tone = np.sin(2 * np.pi * f * t + mod) + 0.25 * np.sin(2 * np.pi * f * 2.76 * t) * np.exp(-t * decay * 2.5)
    return tone * np.exp(-t * decay) * envelope(seconds, 0.003, min(0.3, seconds / 3)) * velocity * 0.4


def drone(note, seconds, attack=4.0, release=5.0, beat=0.15):
    """Two near-unison sines and a little second harmonic, slowly beating."""
    f = hz(note)
    t = _t(seconds)
    tone = (np.sin(2 * np.pi * f * t) + np.sin(2 * np.pi * (f + beat) * t)
            + 0.3 * np.sin(2 * np.pi * 2 * f * t + 1) + 0.08 * np.sin(2 * np.pi * 3 * f * t))
    return tone * envelope(seconds, attack, release) * 0.3


def glide(start, end, seconds, attack=1.5, release=2.5):
    """A sine sweeping exponentially from one pitch to another, with a faint rough overtone."""
    t = _t(seconds)
    freq = hz(start) * (hz(end) / hz(start)) ** (t / seconds)
    phase = _phase(freq, len(t))
    tone = np.sin(phase) + 0.2 * np.sin(2 * phase + 0.7 * np.sin(0.5 * phase))
    return tone * envelope(seconds, attack, release) * 0.5


def thump(seconds=0.9, start=62.0, end=38.0, velocity=1.0):
    """A soft low drum hit whose pitch falls quickly."""
    t = _t(seconds)
    freq = end + (start - end) * np.exp(-t * 18)
    return np.sin(_phase(freq, len(t))) * np.exp(-t * 6) * np.clip(t / 0.005, 0, 1) * velocity * 0.8


def noise(seconds, low, high, rng, order=2):
    band = signal.butter(order, [low, high], "bandpass", fs=SR, output="sos")
    return signal.sosfilt(band, rng.standard_normal(int(seconds * SR)))


def swell(seconds, low, high, rng, period=9.0):
    """Wind: band-limited noise whose level wanders slowly."""
    t = _t(seconds)
    wander = 0.55 + 0.45 * np.sin(2 * np.pi * t / period + rng.uniform(0, 6)) * np.sin(2 * np.pi * t / (period * 2.7))
    return noise(seconds, low, high, rng) * wander * envelope(seconds, 3, 4) * 0.5


def thunder(rng, seconds=6.0):
    """A distant roll: low noise with a rumbling, decaying level."""
    t = _t(seconds)
    rumble = np.abs(signal.sosfilt(signal.butter(1, 6, fs=SR, output="sos"), rng.standard_normal(len(t)))) * 30
    body = signal.sosfilt(signal.butter(3, 220, fs=SR, output="sos"), rng.standard_normal(len(t)))
    return body * rumble * np.exp(-t * 0.8) * np.clip(t / 0.3, 0, 1) * 0.9


class Mix:
    """A stereo mix at a fixed tempo with a hall reverb send and a ping-pong delay send."""

    def __init__(self, bars: float, bpm: float, meter=4, seed=1, hall=4.5, echo=0.75):
        self.bpm, self.meter = bpm, meter
        self.rng = np.random.default_rng(seed)
        self.hall, self.echo = hall, echo
        n = int(self.seconds(bars * meter) * SR) + 12 * SR
        self.dry = np.zeros((2, n))
        self.wet = np.zeros((2, n))
        self.delay = np.zeros((2, n))

    def seconds(self, beats: float) -> float:
        return beats * 60 / self.bpm

    def bar(self, bars: float) -> float:
        return bars * self.meter

    def add(self, sound: np.ndarray, at: float, pan=0.0, gain=1.0, reverb=0.3, delay=0.0, jitter=0.0):
        """Places `sound` at beat `at`. `pan` runs from -1 (left) to 1 (right); `jitter` is seconds of random
        timing slop."""
        start = int((self.seconds(at) + self.rng.uniform(-jitter, jitter)) * SR) if jitter else int(self.seconds(at) * SR)
        start = max(start, 0)
        end = min(start + len(sound), self.dry.shape[1])
        piece = sound[: end - start] * gain
        angle = (pan + 1) * np.pi / 4
        for ch, g in enumerate((np.cos(angle), np.sin(angle))):
            self.dry[ch, start:end] += piece * g
            self.wet[ch, start:end] += piece * g * reverb
            self.delay[ch, start:end] += piece * g * delay

    def _reverb(self, x: np.ndarray) -> np.ndarray:
        t = _t(self.hall)
        out = np.empty_like(x)
        for ch in range(2):
            raw = self.rng.standard_normal(len(t))
            dark = signal.sosfilt(signal.butter(2, 2500, fs=SR, output="sos"), raw)
            ir = dark * np.exp(-6.9 * t / self.hall) + (raw - dark) * np.exp(-6.9 * t / (self.hall * 0.35))
            ir *= np.clip(t / 0.03, 0, 1)
            ir[: int(0.02 * SR)] = 0
            ir /= np.sqrt(np.sum(ir ** 2))
            out[ch] = signal.oaconvolve(x[ch], ir)[: x.shape[1]]
        return out

    def _echo(self, x: np.ndarray) -> np.ndarray:
        step = int(self.seconds(self.echo) * SR)
        tone = signal.butter(1, [300, 5000], "bandpass", fs=SR, output="sos")
        out = np.zeros_like(x)
        tap = x.mean(axis=0)
        for k in range(1, 7):
            tap = signal.sosfilt(tone, tap) * 0.55
            out[k % 2, k * step:] += tap[: x.shape[1] - k * step]
        return out

    def finish(self, name: str, rms_db=-22.0, fade_in=1.5, fade_out=8.0):
        """Renders the sends, trims trailing silence, levels and writes sounds/music/<name>.ogg."""
        echo = self._echo(self.delay)
        mix = self.dry + echo + self._reverb(self.wet + echo * 0.6)
        mix = signal.sosfilt(signal.butter(2, 28, "highpass", fs=SR, output="sos"), mix, axis=1)
        loud = np.flatnonzero(np.max(np.abs(mix), axis=0) > 1e-4 * np.max(np.abs(mix)))
        mix = mix[:, : loud[-1] + 1]
        mix *= 10 ** (rms_db / 20) / np.sqrt(np.mean(mix ** 2))
        mix = np.tanh(mix * 1.2) / 1.2
        peak = np.max(np.abs(mix))
        if peak > 0.7:
            mix *= 0.7 / peak
        n = mix.shape[1]
        mix[:, : int(fade_in * SR)] *= np.linspace(0, 1, int(fade_in * SR))
        mix[:, n - int(fade_out * SR):] *= np.linspace(1, 0, int(fade_out * SR)) ** 2
        path = MUSIC / f"{name}.ogg"
        with soundfile.SoundFile(path, "w", SR, 2, format="OGG", subtype="VORBIS", compression_level=0.7) as out:
            for block in np.array_split(mix.T.astype(np.float32), n // 8192 + 1):
                out.write(block)
        print(f"{path.relative_to(ROOT)}: {n / SR:.1f} s, peak {20 * np.log10(np.max(np.abs(mix))):.1f} dBFS")
