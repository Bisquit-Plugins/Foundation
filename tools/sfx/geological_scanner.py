# /// script
# requires-python = ">=3.12"
# dependencies = ["numpy", "soundfile"]
# ///
"""The geological scanner's three results, written to sounds/item/geological_scanner: a sonar ping whose echo comes back
when the scan found something, two dull knocks on rock when it found nothing, and three low beeps when the battery is
too low to scan."""
from pathlib import Path

import numpy as np
import soundfile

SR = 44100
OUT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/foundation/sounds/item/geological_scanner"
rng = np.random.default_rng(11)


def times(seconds):
    return np.arange(int(SR * seconds)) / SR


def fade(x, attack, release):
    envelope = np.ones(len(x))
    a, r = max(1, int(attack * SR)), max(1, int(release * SR))
    envelope[:a] = np.linspace(0, 1, a)
    envelope[-r:] *= np.linspace(1, 0, r)
    return x * envelope


def lowpass(x, width):
    return np.convolve(x, np.ones(width) / width, "same")


def mix(*parts):
    y = np.zeros(max(int(start * SR) + len(x) for start, x in parts))
    for start, x in parts:
        s = int(start * SR)
        y[s:s + len(x)] += x
    return y


def room(x, wet):
    """A small stone room: a few damped early reflections."""
    y = np.concatenate([x, np.zeros(int(SR * 0.5))])
    for i, delay in enumerate((0.023, 0.041, 0.067, 0.097, 0.131)):
        s = int(delay * SR)
        y[s:] += wet * 0.5 ** i * lowpass(y[:-s], 8)
    return y


def modal(f0, ratios, decays, amps, seconds, strike):
    """A struck object: decaying partials at the given frequency ratios, started by a short noise burst."""
    t = times(seconds)
    y = sum(a * np.sin(2 * np.pi * f0 * r * t + rng.random() * 6) * np.exp(-t * k) for r, k, a in zip(ratios, decays, amps))
    n = int(strike * SR)
    y[:n] += rng.standard_normal(n) * np.linspace(1, 0, n) * 0.5
    return fade(y, 0.0005, 0.02)


def found():
    def ping(gain, width):
        return gain * lowpass(modal(1500, [1, 2.01], [11, 20], [1, 0.25], 0.5, 0.0005), width)
    return room(mix((0, ping(1, 1)), (0.33, ping(0.45, 4)), (0.52, ping(0.2, 8))), 0.25)


def nothing():
    def rock(f0):
        return modal(f0, [1, 1.47, 2.09, 2.56, 3.9], [38, 55, 70, 90, 140], [1, 0.6, 0.4, 0.3, 0.15], 0.35, 0.002)
    return room(mix((0, rock(310)), (0.17, 0.7 * rock(290))), 0.15)


def empty():
    t = times(0.11)
    beep = np.tanh(4 * np.sin(2 * np.pi * 330 * t)) * np.clip(np.minimum(t / 0.003, (0.11 - t) / 0.02), 0, 1)
    return mix((0, beep), (0.17, beep), (0.34, beep))


def write(name, x, peak):
    loud = np.flatnonzero(np.abs(x) > 1e-4 * np.max(np.abs(x)))
    x = x[: loud[-1] + 1]
    OUT.mkdir(parents=True, exist_ok=True)
    soundfile.write(OUT / f"{name}.ogg", x / np.max(np.abs(x)) * peak, SR, format="OGG", subtype="VORBIS")


write("found", found(), 0.8)
write("nothing", nothing(), 0.8)
write("empty", empty(), 0.5)
