# /// script
# requires-python = ">=3.12"
# dependencies = ["numpy", "scipy", "soundfile"]
# ///
"""The edge of the solar system: a retro-futurist A minor drive. A sixteenth-note sequence slowly opens up, a soft
kick sets the pads breathing, and a chorused lead sings long lines over the top."""
import numpy as np

from musickit import SR, Bus, Mix, hz, keys, lead, noise, pad, pluck, ramp, sub, swell, thump, wave, within

CHORDS = {
    "Am9": ["A2", "E3", "G3", "B3", "C4"], "Fmaj7": ["F2", "C3", "E3", "A3", "C4"],
    "Cmaj7": ["C3", "G3", "B3", "E4", "G4"], "Em7": ["E2", "B2", "D3", "G3", "B3"],
    "Dm9": ["D2", "A2", "E3", "F3", "C4"], "Esus": ["E2", "B2", "E3", "A3", "B3"], "E": ["E2", "B2", "E3", "G#3", "B3"],
}
# (chord, beats); each part of the form plays its progression twice.
DRIFT = [("Am9", 8), ("Fmaj7", 8), ("Cmaj7", 8), ("Em7", 8)]
FALL = [("Dm9", 8), ("Am9", 8), ("Fmaj7", 8), ("Esus", 4), ("E", 4)]
# (start bar, progression, layers)
FORM = [(0, DRIFT, {"pad"}), (16, DRIFT, {"pad", "seq"}), (32, DRIFT, {"pad", "seq", "bass", "kick"}),
        (48, DRIFT, {"pad", "seq", "bass", "kick", "lead"}), (64, FALL, {"pad", "piano"}),
        (80, FALL, {"pad", "seq", "bass", "kick", "lead"}), (96, DRIFT, {"pad", "seq", "bass", "kick", "lead"}),
        (112, DRIFT[:2], {"pad", "seq"})]
SEQUENCE = [0, 2, 4, 2, 1, 3, 4, 3, 0, 2, 4, 5, 4, 3, 1, 2]
DRIFT_LINE = [(0, 6, "E5"), (6, 2, "D5"), (8, 8, "C5"), (16, 6, "G5"), (22, 2, "E5"), (24, 8, "B4"),
              (32, 6, "C5"), (38, 2, "B4"), (40, 8, "A4"), (48, 4, "G4"), (52, 4, "B4"), (56, 8, "E5")]
FALL_LINE = [(0, 4, "F5"), (4, 4, "E5"), (8, 8, "C5"), (16, 6, "E5"), (22, 2, "C5"), (24, 4, "B4"), (28, 4, "G#4"),
             (32, 4, "A4"), (36, 4, "C5"), (40, 8, "E5"), (48, 6, "A5"), (54, 2, "G5"), (56, 4, "A4"), (60, 4, "G#4")]
HAT = np.exp(-np.arange(int(0.06 * SR)) / 250)
BARS = 120

mix = Mix(
    bars=BARS, bpm=100, seed=23, hall=6.0, echo=0.75,
    pad=Bus(reverb=0.5, chorus=True, duck=0.45, cutoff=wave(900, 3200, 37)),
    shimmer=Bus(dry=0.0, reverb=1.0),
    seq=Bus(reverb=0.25, delay=0.3, resonance=3.2, duck=0.3,
            cutoff=lambda t: ramp((38, 300), (110, 1600), (150, 900), (200, 3800), (288, 500))(t) * wave(0.75, 1.35, 9.6)(t)),
    bass=Bus(reverb=0.03, duck=0.55, resonance=1.3, cutoff=ramp((0, 700), (1, 700))),
    drums=Bus(reverb=0.12),
    lead=Bus(reverb=0.45, delay=0.25, chorus=True, cutoff=ramp((0, 3500), (1, 3500))),
    piano=Bus(reverb=0.6, delay=0.25),
    air=Bus(reverb=0.5),
)
rng = mix.rng
beats = mix.bar(BARS)

mix.add(swell(mix.seconds(beats), 500, 5000, rng, period=11), 0, "air", pan=-0.6, gain=0.1)
mix.add(swell(mix.seconds(beats), 500, 5000, rng, period=14), 0, "air", pan=0.6, gain=0.1)

for bar, progression, layers in FORM:
    at = mix.bar(bar)
    for name, length in progression * 2:
        chord = CHORDS[name]
        if "pad" in layers:
            for j, note in enumerate(chord[1:]):
                seconds = mix.seconds(length) + 3
                mix.add(pad(note, seconds, attack=1.5, release=3, voices=3, detune=10, rng=rng), at, "pad",
                        pan=(j / 3 - 0.5) * 1.5, gain=0.3)
                mix.add(pad(hz(note) * 2, seconds, attack=2, release=4, bright=2.5, rng=rng), at, "shimmer",
                        pan=0.9 if j % 2 else -0.9, gain=0.12)
        if "seq" in layers:
            tones = sorted(within(note, "A3") for note in chord) + [within(chord[0], "A4")]
            for k in range(length * 4):
                accent = 1.0 if k % 4 == 0 else 0.6 + 0.2 * rng.random()
                mix.add(pluck(tones[SEQUENCE[k % 16] % len(tones)], 0.9, tone=9.0, decay=9.0, fade=4.0),
                        at + k / 4, "seq", pan=0.3 if k % 2 else -0.3, gain=0.45 * accent)
        if "bass" in layers:
            root = within(chord[0], "A1")
            for k in range(length * 2):
                mix.add(sub(root if k % 8 != 7 else root * 2, mix.seconds(0.45), release=0.08), at + k / 2, "bass",
                        gain=0.55)
                mix.add(pluck(root * 2, 0.3, tone=3.0, decay=14.0), at + k / 2, "bass", gain=0.3)
        if "kick" in layers:
            for k in range(length):
                mix.add(thump(velocity=0.9 if k % 2 == 0 else 0.7), at + k, "drums", gain=0.5)
                mix.pump(at + k)
                hat = noise(0.06, 7000, 14000, rng) * HAT
                mix.add(hat, at + k + 0.5, "drums", pan=0.25, gain=0.12 + 0.05 * rng.random())
        if "piano" in layers:
            for n, note in enumerate(chord[1:4]):
                mix.add(keys(within(note, "E4"), mix.seconds(length), velocity=0.5, ring=4.0, rng=rng),
                        at + 1.5 * n + float(rng.choice([0, 0.5])), "piano", pan=0.3 - 0.3 * n, gain=0.8, jitter=0.01)
        at += length

for bar, line in ((48, DRIFT_LINE), (80, FALL_LINE), (96, DRIFT_LINE)):
    for at, length, note in line:
        seconds = mix.seconds(length) + 0.6
        mix.add(lead(note, seconds, attack=0.12, release=1.2, bright=6.0, vibrato=0.005, rng=rng), mix.bar(bar) + at,
                "lead", pan=0.1, gain=0.55)
        mix.add(lead(hz(note) * 1.003, seconds, attack=0.12, release=1.2, bright=6.0, vibrato=0.004, rng=rng),
                mix.bar(bar) + at, "lead", pan=-0.3, gain=0.3)

mix.finish("heliopause")
