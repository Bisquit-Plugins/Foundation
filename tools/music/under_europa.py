# /// script
# dependencies = ["numpy", "scipy", "soundfile"]
# ///
"""Europa: E Lydian under the ice shelf. Glass bells turn over slow chords while the ice groans far below."""
import numpy as np

from musickit import SR, Mix, bell, glide, hz, keys, noise, pad

EMAJ9 = ["E2", "B2", "G#3", "D#4", "F#4"]
F_SHARP_OVER_E = ["E2", "F#3", "A#3", "C#4"]
CSM9 = ["C#2", "G#2", "E3", "B3", "D#4"]
AMAJ7_SHARP11 = ["A1", "E2", "C#3", "G#3", "D#4"]
B6SUS = ["B1", "F#2", "E3", "G#3", "C#4"]
GSM7 = ["G#1", "D#2", "F#3", "B3"]
SHELF = [EMAJ9, F_SHARP_OVER_E, CSM9, AMAJ7_SHARP11]
CURRENT = [AMAJ7_SHARP11, B6SUS, GSM7, F_SHARP_OVER_E]

DRIFT = [(0, 1.5, "C#5"), (1.5, 0.5, "D#5"), (2, 4, "E5"), (6, 2, "G#4"), (8, 1.5, "F#5"), (9.5, 0.5, "E5"),
         (10, 2, "C#5"), (12, 4, "B4"), (16, 2, "D#5"), (18, 2, "B4"), (20, 4, "F#4"), (24, 2, "A#4"),
         (26, 2, "C#5"), (28, 4, "G#4")]
SURFACE = [(0, 2, "B4"), (2, 2, "D#5"), (4, 4, "F#5"), (8, 3, "A#4"), (11, 1, "C#5"), (12, 4, "G#4"),
           (16, 1.5, "G#4"), (17.5, 0.5, "B4"), (18, 6, "D#5"), (24, 2, "C#5"), (26, 2, "G#4"), (28, 4, "D#5")]
ARPEGGIO = [0, 2, 1, 3, 2, 4, 3, 1]

mix = Mix(bars=50, bpm=66, seed=11, hall=6.5, echo=1.5)
rng = mix.rng


def upper(chord, low=hz("E5")):
    """The chord's pitch classes laid out in the octave above `low`."""
    tones = []
    for note in chord:
        f = hz(note)
        while f < low:
            f *= 2
        while f >= low * 2:
            f /= 2
        tones.append(f)
    return sorted(set(round(f, 2) for f in tones))


def chords(start_bar, progression, gain=0.32, bars_each=2):
    for i, chord in enumerate(progression):
        at = mix.bar(start_bar + bars_each * i)
        for j, note in enumerate(chord):
            weight = min((hz(note) / 200) ** 0.5, 1.0)
            mix.add(pad(note, mix.seconds(mix.bar(bars_each)) + 3.5, attack=3.0, release=4.0, bright=2.2, voices=4,
                        detune=9, rng=rng),
                    at, pan=(j / max(len(chord) - 1, 1) - 0.5) * 1.2, gain=gain * weight, reverb=0.55)


def bells(start_bar, progression, per_bar, gain=0.9, octave=1.0):
    step = 4 / per_bar
    for i, chord in enumerate(progression):
        tones = upper(chord)
        for k in range(int(per_bar * 2)):
            f = tones[ARPEGGIO[(k + i) % len(ARPEGGIO)] % len(tones)] * octave
            velocity = 0.35 + 0.25 * rng.random()
            mix.add(bell(f, 4.0, ratio=3.01, index=1.4, decay=1.1, velocity=velocity),
                    mix.bar(start_bar + 2 * i) + k * step, pan=0.7 if k % 2 else -0.7, gain=gain, reverb=0.6,
                    delay=0.35, jitter=0.01)


def bass(start_bar, progression, gain=0.5):
    for i, chord in enumerate(progression):
        mix.add(keys(hz(chord[0]) * 2, mix.seconds(7.5), velocity=0.45, ring=4.0, rng=rng), mix.bar(start_bar + 2 * i),
                gain=gain, reverb=0.3)


def melody(start_bar, notes, gain=1.0):
    for at, beats, note in notes:
        mix.add(keys(note, mix.seconds(beats) + 0.3, velocity=0.6, ring=3.0, rng=rng), mix.bar(start_bar) + at,
                pan=0.1, gain=gain, reverb=0.55, delay=0.2, jitter=0.012)
        mix.add(bell(hz(note) * 2, 3.0, ratio=4.0, index=0.8, decay=1.4, velocity=0.18), mix.bar(start_bar) + at,
                pan=-0.3, reverb=0.7)


def groan(bar, start, end, seconds=9.0, gain=0.4):
    mix.add(glide(start, end, seconds, attack=2.5, release=3.5), mix.bar(bar), pan=rng.uniform(-0.4, 0.4), gain=gain,
            reverb=0.7)


def crack(at, pan):
    snap = noise(0.25, 1500, 9000, rng) * np.exp(-np.arange(int(0.25 * SR)) / 900)
    mix.add(snap, at, pan=pan, gain=0.35, reverb=0.9, delay=0.4)


total = mix.bar(50)
mix.add(noise(mix.seconds(total), 180, 900, rng) * 0.03, 0, pan=-0.4, reverb=0.6)
mix.add(noise(mix.seconds(total), 180, 900, rng) * 0.03, 0, pan=0.4, reverb=0.6)

mix.add(pad("E2", mix.seconds(mix.bar(4)) + 4, attack=6, release=4, bright=2, voices=4, rng=rng), 0, gain=0.4)
mix.add(pad("B2", mix.seconds(mix.bar(4)) + 4, attack=7, release=4, bright=2, voices=4, rng=rng), 0, pan=-0.4, gain=0.3)
mix.add(pad("F#3", mix.seconds(mix.bar(4)) + 4, attack=8, release=4, bright=2, voices=4, rng=rng), 0, pan=0.4, gain=0.25)
groan(1, "E1", "D#1", gain=0.35)

chords(4, SHELF)
bells(4, SHELF, per_bar=2)
crack(mix.bar(9) + 1, -0.6)

chords(12, SHELF)
bells(12, SHELF, per_bar=4, gain=0.75)
bass(12, SHELF)
groan(17, "B1", "A1", gain=0.3)

chords(20, CURRENT, gain=0.36)
bass(20, CURRENT)
melody(20, DRIFT)
bells(20, CURRENT, per_bar=1, gain=0.6, octave=2.0)
crack(mix.bar(25) + 2.5, 0.7)

chords(28, SHELF)
bass(28, SHELF)
melody(28, SURFACE)
bells(28, SHELF, per_bar=4, gain=0.5, octave=2.0)

chords(36, CURRENT, gain=0.3)
bells(36, CURRENT, per_bar=1, gain=0.8)
groan(37, "G#1", "E1", seconds=12, gain=0.35)
crack(mix.bar(41), -0.3)

for j, note in enumerate(EMAJ9):
    mix.add(pad(note, mix.seconds(mix.bar(6)), attack=3, release=12, bright=2, voices=4, rng=rng), mix.bar(44),
            pan=(j / 4 - 0.5) * 1.2, gain=0.42 * min((hz(note) / 200) ** 0.5, 1.0), reverb=0.6)
for k, note in enumerate(["B5", "G#5", "F#5", "D#5", "E5"]):
    mix.add(bell(note, 6.0, ratio=3.01, index=1.2, decay=0.7, velocity=0.45 - 0.05 * k), mix.bar(44) + 3 * k,
            pan=0.6 if k % 2 else -0.6, reverb=0.7, delay=0.4)

mix.finish("under_europa")
