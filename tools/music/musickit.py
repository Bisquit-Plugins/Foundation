"""A small synthesizer for the mod's soundtrack. Each track is one script in this directory that builds a `Mix`,
places instrument notes on its buses and calls `finish`, which writes sounds/music/<name>.ogg.

Times are in beats of the mix's tempo unless a name says seconds. Instruments return mono sample arrays. A `Bus`
groups the notes of one part and processes them together: a swept low-pass filter, chorus, ducking under `Mix.pump`
hits, and sends to the shared hall reverb and ping-pong delay. A bus with `dry=0` feeds only the reverb, which is
how a part gets a shimmer an octave above it.
"""
import re
from collections.abc import Callable
from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path

import numpy as np
import soundfile
from scipy import signal

SR = 44100
ROOT = Path(__file__).resolve().parents[2]
MUSIC = ROOT / "src/main/resources/assets/foundation/sounds/music"

_STEPS = {"C": -9, "D": -7, "E": -5, "F": -4, "G": -2, "A": 0, "B": 2}

type Note = str | float
type Curve = Callable[[np.ndarray], np.ndarray]


def hz(note: Note) -> float:
    """`"A4"`, `"F#3"` or `"Bb2"` as a frequency; a number passes through."""
    if not isinstance(note, str):
        return note
    letter, accidental, octave = re.fullmatch(r"([A-G])([#b]?)(-?\d)", note).groups()
    semis = _STEPS[letter] + {"#": 1, "b": -1, "": 0}[accidental] + 12 * (int(octave) - 4)
    return 440.0 * 2 ** (semis / 12)


def within(note: Note, low: Note) -> float:
    """The note moved by octaves into the octave starting at `low`."""
    f, floor = hz(note), hz(low)
    while f < floor:
        f *= 2
    while f >= floor * 2:
        f /= 2
    return f


def ramp(*points: tuple[float, float]) -> Curve:
    """A cutoff curve through (seconds, hz) points, interpolated on a log scale."""
    times = [p[0] for p in points]
    logs = np.log([p[1] for p in points])
    return lambda t: np.exp(np.interp(t, times, logs))


def wave(low: float, high: float, period: float, phase=0.0) -> Curve:
    """A cutoff curve rocking between two frequencies."""
    return lambda t: low * (high / low) ** (0.5 - 0.5 * np.cos(2 * np.pi * t / period + phase))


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


def pad(note, seconds, attack=2.0, release=2.5, bright=12.0, voices=3, detune=8.0, rng=None):
    """Detuned saws that drift a little in pitch. Bright by default: the bus filter is what darkens them."""
    rng = rng or np.random.default_rng()
    f = hz(note)
    t = _t(seconds)
    out = np.zeros_like(t)
    for v in range(voices):
        cents = detune * (v - (voices - 1) / 2)
        drift = 1 + 0.0015 * np.sin(2 * np.pi * rng.uniform(0.05, 0.15) * t + rng.uniform(0, 6))
        out += _harmonics(_phase(f * 2 ** (cents / 1200) * drift, len(t)), f, 1.0, bright, 6500, rng)
    return out / voices * envelope(seconds, attack, release) * 0.5


@lru_cache(maxsize=None)
def pluck(note: Note, seconds=1.0, tone=10.0, decay=6.0, fade=3.0) -> np.ndarray:
    """A sequencer synth note: two slightly detuned saws behind a low-pass that snaps shut. Cached, since
    arpeggios repeat the same few notes; the returned array is read-only."""
    f = hz(note)
    t = _t(seconds)
    cutoff = f * (1.2 + tone * np.exp(-t * decay))
    out = np.zeros_like(t)
    for detune in (1.0, 1.0045):
        for k in range(1, int(9000 / f) + 1):
            out += np.sin(2 * np.pi * k * f * detune * t + k) / k / np.sqrt(1 + (k * f / cutoff) ** 4)
    out *= np.exp(-t * fade) * envelope(seconds, 0.002, 0.05) * 0.3
    out.setflags(write=False)
    return out


def sub(note, seconds, attack=0.02, release=0.3, drive=1.6):
    """A sine bass, softly saturated so it reads on small speakers."""
    t = _t(seconds)
    return np.tanh(drive * np.sin(2 * np.pi * hz(note) * t)) / np.tanh(drive) * envelope(seconds, attack, release) * 0.5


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


def felt(note, seconds, velocity=0.6, ring=1.0, rng=None):
    """A soft upright piano with the felt down. Every partial is a pair of strings a fraction of a cent apart, so a
    held note shimmers, and it decays in two stages: a quick drop, then a long aftersound. `velocity` darkens the
    tone as well as quieting it. The note sounds for `seconds` and the array runs on while the damper falls."""
    rng = rng or np.random.default_rng()
    f = hz(note)
    total = seconds + 0.5
    t = _t(total)
    stiffness = max(0.00035 * (f / 262) ** 1.1, 0.0001)
    hammer = 500 + 2200 * velocity
    second_string = 2 ** (rng.uniform(0.4, 1.1) / 1200)
    out = np.zeros_like(t)
    levels = 0.0
    for k in range(1, 28):
        fk = k * f * np.sqrt(1 + stiffness * k * k)
        if fk > 7000:
            break
        level = abs(np.sin(k * np.pi * 0.13)) * k ** -(2.6 - 0.8 * velocity) / (1 + (fk / hammer) ** 2)
        slow = ring * 2.4 * (fk / 262) ** -0.55
        decay = 0.65 * np.exp(-t * 4 / slow) + 0.35 * np.exp(-t / slow)
        out += level * decay * (np.sin(2 * np.pi * fk * t) + 0.35 * np.sin(2 * np.pi * fk * second_string * t))
        levels += level
    out /= levels
    out += noise(total, 150, 1500, rng) * np.exp(-t * 60) * 0.05
    damper = np.where(t < seconds, 1.0, np.exp(-(t - seconds) * 10))
    return out * damper * np.clip(t / 0.006, 0, 1) * velocity * 0.35


@lru_cache(maxsize=None)
def string(note: Note, seconds=7.0, damping=0.5, sustain=7.0) -> np.ndarray:
    """A plucked nylon string: a burst of noise circling a delay line that loses its highs on every pass
    (Karplus-Strong). `sustain` is the seconds the fundamental takes to die away. Cached and read-only."""
    f = hz(note)
    smooth = damping * min(1.0, 262 / f) ** 1.2
    n = int(SR / f - smooth)
    fraction = SR / f - smooth - n
    loss = 10 ** (-3 / (f * sustain))
    loop = np.zeros(n + 3)
    loop[0] = 1
    loop[n:] -= loss * np.convolve([1 - smooth, smooth], [1 - fraction, fraction])
    burst = signal.sosfilt(signal.butter(1, 2200, fs=SR, output="sos"), np.random.default_rng(int(f * 10)).standard_normal(n))
    burst -= np.roll(burst, int(n * 0.18)) * 0.9
    excitation = np.zeros(int(seconds * SR))
    excitation[:n] = burst - burst.mean()
    out = signal.lfilter([1], loop, excitation)
    out *= envelope(seconds, 0.001, 0.3) * 0.4 / np.max(np.abs(out))
    out.setflags(write=False)
    return out


_VOWELS = {"oo": ((320, 1.0, 90), (800, 0.25, 110), (2500, 0.04, 200)),
           "ah": ((700, 1.0, 120), (1150, 0.55, 130), (2700, 0.12, 200))}


def choir(note, seconds, attack=3.0, release=4.0, vowel="oo", voices=5, rng=None):
    """A few singers holding one note. Each has their own tuning, vibrato and vocal tract; the vowel's formants
    (centre hz, level, width) shape the harmonics, and the first formant follows notes sung above it."""
    rng = rng or np.random.default_rng()
    f = hz(note)
    t = _t(seconds)
    out = np.zeros_like(t)
    for _ in range(voices):
        own = f * 2 ** (rng.normal(0, 6) / 1200)
        vibrato = rng.uniform(0.002, 0.005) * np.clip((t - rng.uniform(0.5, 2)) / 2, 0, 1) * np.sin(
            2 * np.pi * rng.uniform(4.6, 5.8) * t + rng.uniform(0, 6))
        wander = 0.003 * np.sin(2 * np.pi * rng.uniform(0.07, 0.3) * t + rng.uniform(0, 6))
        phase = _phase(own * (1 + vibrato + wander), len(t))
        tract = rng.uniform(0.94, 1.06)
        voice = np.zeros_like(t)
        power = 0.0
        for k in range(1, int(5000 / f) + 1):
            level = sum(gain / (1 + ((k * own - max(centre * tract, own if i == 0 else 0)) / width) ** 2)
                        for i, (centre, gain, width) in enumerate(_VOWELS[vowel])) / k
            voice += level * np.sin(k * phase + rng.uniform(0, 6))
            power += level ** 2 / 2
        breathing = 1 + 0.12 * np.sin(2 * np.pi * rng.uniform(0.1, 0.25) * t + rng.uniform(0, 6))
        out += voice * breathing / np.sqrt(power)
    breath = noise(seconds, 900, 2800, rng) * 0.005
    return (out / np.sqrt(voices) * 0.2 + breath) * envelope(seconds, attack, release)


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


def thump(seconds=0.6, start=110.0, end=45.0, velocity=1.0):
    """A soft, round kick whose pitch falls quickly."""
    t = _t(seconds)
    freq = end + (start - end) * np.exp(-t * 30)
    return np.sin(_phase(freq, len(t))) * np.exp(-t * 7) * np.clip(t / 0.003, 0, 1) * velocity * 0.8


def noise(seconds, low, high, rng, order=2):
    band = signal.butter(order, [low, high], "bandpass", fs=SR, output="sos")
    return signal.sosfilt(band, rng.standard_normal(int(seconds * SR)))


def swell(seconds, low, high, rng, period=9.0):
    """Wind: band-limited noise whose level wanders slowly."""
    t = _t(seconds)
    wander = 0.55 + 0.45 * np.sin(2 * np.pi * t / period + rng.uniform(0, 6)) * np.sin(2 * np.pi * t / (period * 2.7))
    return noise(seconds, low, high, rng) * wander * envelope(seconds, 3, 4) * 0.5


@dataclass
class Bus:
    reverb: float = 0.3
    delay: float = 0.0
    dry: float = 1.0
    cutoff: Curve | None = None
    resonance: float = 0.7
    chorus: bool = False
    duck: float = 0.0


def _lowpass(x: np.ndarray, cutoff: np.ndarray, q: float, block=256) -> np.ndarray:
    """A 24 dB low-pass whose cutoff follows a per-sample curve, updated every block."""
    out = np.empty_like(x)
    state = np.zeros((2, 2, 2))
    for start in range(0, x.shape[1], block):
        w = 2 * np.pi * min(cutoff[start], SR * 0.45) / SR
        seg = x[:, start:start + block]
        for stage, stage_q in enumerate((0.7071, q)):
            alpha = np.sin(w) / (2 * stage_q)
            b = np.array([1 - np.cos(w), 2 * (1 - np.cos(w)), 1 - np.cos(w)]) / 2
            a = np.array([1 + alpha, -2 * np.cos(w), 1 - alpha])
            seg, state[stage] = signal.lfilter(b, a, seg, axis=1, zi=state[stage])
        out[:, start:start + block] = seg
    return out


def _modulated_delay(x: np.ndarray, seconds: np.ndarray) -> np.ndarray:
    idx = np.arange(x.shape[-1])
    return np.interp(idx - seconds * SR, idx, x)


def _chorus(x: np.ndarray) -> np.ndarray:
    t = np.arange(x.shape[1]) / SR
    out = x * 0.8
    for ch in range(2):
        for phase in (0.0, 2.1):
            out[ch] += 0.45 * _modulated_delay(x[ch], 0.013 + 0.004 * np.sin(2 * np.pi * 0.21 * t + phase + 1.3 * ch))
    return out


def _wobble(x: np.ndarray) -> np.ndarray:
    """Tape wow and flutter: the whole mix bends very slightly in pitch."""
    t = np.arange(x.shape[1]) / SR
    lag = 0.003 + 0.0005 * np.sin(2 * np.pi * 0.37 * t) + 0.00006 * np.sin(2 * np.pi * 5.7 * t)
    return np.stack([_modulated_delay(ch, lag) for ch in x])


class Mix:
    """A stereo mix at a fixed tempo. Notes go onto named buses; `main` always exists."""

    def __init__(self, bars: float, bpm: float, meter=4, seed=1, hall=6.0, echo=0.75, **buses: Bus):
        self.bpm, self.meter = bpm, meter
        self.rng = np.random.default_rng(seed)
        self.hall, self.echo = hall, echo
        self.length = int(self.seconds(bars * meter) * SR) + 14 * SR
        self.buses = {"main": Bus(), **buses}
        self.audio = {name: np.zeros((2, self.length)) for name in self.buses}
        self.pumps: list[float] = []

    def seconds(self, beats: float) -> float:
        return beats * 60 / self.bpm

    def bar(self, bars: float) -> float:
        return bars * self.meter

    def add(self, sound: np.ndarray, at: float, bus="main", pan=0.0, gain=1.0, jitter=0.0):
        """Places `sound` at beat `at`. `pan` runs from -1 (left) to 1 (right); `jitter` is seconds of random
        timing slop."""
        offset = self.rng.uniform(-jitter, jitter) if jitter else 0.0
        start = max(int((self.seconds(at) + offset) * SR), 0)
        end = min(start + len(sound), self.length)
        piece = sound[: end - start] * gain
        angle = (pan + 1) * np.pi / 4
        self.audio[bus][0, start:end] += piece * np.cos(angle)
        self.audio[bus][1, start:end] += piece * np.sin(angle)

    def pump(self, at: float):
        """Ducks every bus with `duck` set, as a kick at beat `at` would through a sidechain compressor."""
        self.pumps.append(self.seconds(at))

    def _ducking(self, depth: float) -> np.ndarray:
        curve = np.ones(self.length)
        hit = _t(0.6)
        shape = 1 - depth * np.clip(hit / 0.004, 0, 1) * np.exp(-hit / 0.16)
        for at in self.pumps:
            s = int(at * SR)
            e = min(s + len(shape), self.length)
            curve[s:e] = np.minimum(curve[s:e], shape[: e - s])
        return curve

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
        """Processes the buses, renders the sends, trims trailing silence, levels and writes sounds/music/<name>.ogg."""
        t = np.arange(self.length) / SR
        dry, wet, delay = (np.zeros((2, self.length)) for _ in range(3))
        for key, bus in self.buses.items():
            x = self.audio[key]
            if not x.any():
                continue
            if bus.cutoff:
                x = _lowpass(x, bus.cutoff(t), bus.resonance)
            if bus.chorus:
                x = _chorus(x)
            if bus.duck and self.pumps:
                x = x * self._ducking(bus.duck)
            dry += x * bus.dry
            wet += x * bus.reverb
            delay += x * bus.delay
        echo = self._echo(delay)
        mix = _wobble(dry + echo + self._reverb(wet + echo * 0.6))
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
