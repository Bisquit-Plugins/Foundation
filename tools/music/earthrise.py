# /// script
# requires-python = ">=3.12"
# dependencies = ["numpy", "scipy", "soundfile"]
# ///
"""The Moon: Earth coming up over the rim. A felt piano in D flat major plays a slow tune over a falling bass, a
choir answers it from far off, and the tune returns in octaves as the pads open."""
import numpy as np

from musickit import Bus, Mix, bell, choir, drone, felt, hz, pad, ramp, swell, wave

# (bass, pad notes, left hand on beats 0 1 2 4 5 6); each chord lasts two bars, and the last one resolves halfway.
TUNE_CHORDS = [
    ("Db3", ["Ab3", "Db4", "Eb4", "F4"], ["Db3", "Ab3", "Eb4", "Db3", "Ab3", "Db4"]),
    ("C3", ["Ab3", "C4", "Eb4"], ["C3", "Ab3", "Eb4", "C3", "Ab3", "C4"]),
    ("Bb2", ["Ab3", "Db4", "F4"], ["Bb2", "F3", "Db4", "Bb2", "Ab3", "Db4"]),
    ("Ab2", ["Ab3", "C4", "Eb4"], ["Ab2", "F3", "C4", "Ab2", "Eb3", "C4"]),
    ("Gb2", ["Bb3", "Db4", "F4"], ["Gb2", "Db3", "Bb3", "Gb2", "F3", "Bb3"]),
    ("F2", ["Ab3", "Db4", "F4"], ["F2", "Db3", "Ab3", "F2", "Db3", "F3"]),
    ("Eb2", ["Gb3", "Bb3", "Db4", "F4"], ["Eb2", "Bb2", "Gb3", "Eb2", "Db3", "F3"]),
    ("Ab2", ["Ab3", "Eb4"], ["Ab2", "Eb3", "Db4", "Ab2", "Eb3", "C4"]),
]
# (beat, beats, note)
TUNE = [
    (1, 1, "F4"), (2, 1, "Ab4"), (3, 3.5, "Eb5"), (6.5, 1.5, "Db5"),
    (8, 4.5, "C5"), (13, 1, "Ab4"), (14, 1, "C5"), (15, 1, "Eb5"),
    (16, 4.5, "F5"), (21, 1, "Eb5"), (22, 2, "Db5"),
    (24, 5, "C5"), (30, 2, "Ab4"),
    (33, 1, "Bb4"), (34, 1, "Db5"), (35, 3.5, "F5"), (38.5, 1.5, "Eb5"),
    (40, 4.5, "Db5"), (45, 1, "Ab4"), (46, 1, "Db5"), (47, 1, "F5"),
    (48, 4.5, "Gb5"), (53, 1, "F5"), (54, 2, "Eb5"),
    (56, 4, "Db5"), (60, 4, "C5"),
]
# (beats, bass, choir notes, left hand)
ANSWER_CHORDS = [
    (16, "Gb2", ["Bb3", "Db4", "F4", "Ab4"], [(0, "Gb2"), (1, "Db3"), (2, "Bb3"), (8, "Gb2"), (9, "Db3")]),
    (16, "Bb2", ["Bb3", "Db4", "Eb4", "Ab4"], [(0, "Bb2"), (1, "F3"), (2, "Db4"), (8, "Bb2"), (9, "F3")]),
    (8, "Gb2", ["Bb3", "Db4", "F4"], [(0, "Gb2"), (1, "Db3"), (2, "Bb3")]),
    (8, "Ab2", ["Ab3", "C4", "F4"], [(0, "Ab2"), (1, "Eb3"), (2, "C4")]),
    (8, "Bb2", ["Ab3", "Db4", "F4"], [(0, "Bb2"), (1, "F3"), (2, "Db4")]),
    (8, "Ab2", ["Ab3", "Db4", "Eb4"], [(0, "Ab2"), (1, "Eb3"), (2, "Db4")]),
]
ANSWER = [
    (2, 1, "Ab5"), (3, 1, "F5"), (4, 5, "Db5"), (10, 1, "Bb5"), (11, 1, "Ab5"), (12, 4, "F5"),
    (18, 1, "Ab5"), (19, 1, "F5"), (20, 5, "Eb5"), (26, 1, "C6"), (27, 1, "Ab5"), (28, 4, "F5"),
    (32, 1, "Bb5"), (33, 1, "Ab5"), (34, 1, "F5"), (35, 4, "Db5"), (40, 2, "C5"), (42, 2, "Eb5"), (44, 4, "F5"),
    (48, 3, "Db5"), (51, 1, "Eb5"), (52, 4, "F5"), (56, 2, "Eb5"), (58, 2, "Db5"), (60, 3, "Eb5"),
]
INTRO = [(5, 3, "Ab5"), (8.5, 4, "Eb5"), (14, 3, "F5"), (19, 3, "C6"), (22.5, 3, "Bb5"), (27, 4, "F5")]
OUTRO = [(0, 7, "F5"), (9, 1, "F4"), (10, 1, "Ab4"), (11, 6, "Eb5"), (19, 2, "Ab4"), (21, 5, "Ab5"), (27, 5, "Eb5")]
OUTRO_LEFT = [(0, "Db2"), (0.15, "Ab2"), (0.3, "F3"), (8, "Db3"), (16, "Db2"), (16.2, "Ab2"), (26, "Db3"), (26.2, "Ab3"),
              (26.4, "Eb4")]
STARS = ["Ab5", "Bb5", "Db6", "Eb6", "F6", "Ab6"]
INTRO_AT, TUNE_AT, ANSWER_AT, RETURN_AT, OUTRO_AT, END = 0, 32, 96, 160, 224, 256

mix = Mix(
    bars=END / 4, bpm=58, seed=5, hall=8.0, echo=1.5,
    piano=Bus(reverb=0.45, delay=0.08),
    pad=Bus(reverb=0.6, chorus=True,
            cutoff=lambda t: ramp((0, 450), (33, 800), (160, 900), (172, 1500), (232, 1200), (270, 500))(t)
            * wave(0.85, 1.2, 31)(t)),
    shimmer=Bus(dry=0.0, reverb=1.0, cutoff=ramp((0, 2200), (1, 2200))),
    choir=Bus(reverb=0.7, chorus=True),
    stars=Bus(reverb=0.7, delay=0.5, cutoff=ramp((0, 4000), (1, 4000))),
    low=Bus(reverb=0.1),
    air=Bus(reverb=0.5),
)
rng = mix.rng


def piano(at, beats, note, velocity):
    f = hz(note)
    mix.add(felt(f, mix.seconds(beats + 0.5), velocity * rng.uniform(0.9, 1.1), ring=1.3, rng=rng), at, "piano",
            pan=float(np.clip(np.log2(f / 330) * 0.25, -0.5, 0.5)), jitter=0.012)


def line(at, notes, octaves=False):
    """A right-hand phrase list: long notes are leaned on, pickups are lighter."""
    for beat, beats, note in notes:
        velocity = 0.55 + 0.05 * min(beats, 4)
        piano(at + beat, beats, note, velocity)
        if octaves and beats >= 3:
            piano(at + beat + 0.02, beats, hz(note) * 2, velocity * 0.55)


def bed(at, beats, bass, notes, gain, shimmer=0.0):
    seconds = mix.seconds(beats) + 4
    for j, note in enumerate([bass, *notes]):
        mix.add(pad(note, seconds, attack=3, release=5, voices=4, detune=9, rng=rng), at, "pad",
                pan=(j / len(notes) - 0.5) * 1.4, gain=gain)
        if shimmer and j:
            mix.add(pad(hz(note) * 2, seconds, attack=5, release=6, bright=2.5, rng=rng), at, "shimmer",
                    pan=0.8 if j % 2 else -0.8, gain=shimmer)


def stars(at, beats, density):
    for beat in np.arange(at, at + beats, 0.5):
        if rng.random() < density:
            mix.add(bell(rng.choice(STARS), 4.0, ratio=3.01, index=0.8, decay=1.1, velocity=rng.uniform(0.12, 0.25)),
                    beat, "stars", pan=rng.uniform(-0.9, 0.9), gain=0.45, jitter=0.02)


def tune(at, returning):
    line(at, TUNE, octaves=returning)
    for i, (bass, notes, left) in enumerate(TUNE_CHORDS):
        start = at + 8 * i
        bed(start, 8, bass, notes, gain=0.08 if returning else 0.07, shimmer=0.07 if returning else 0.0)
        for beat, note in zip((0, 1, 2, 4, 5, 6), left):
            held = 8 - beat if i < 7 else 4 - beat % 4
            piano(start + beat, held, note, 0.42 if beat == 0 else 0.34)
        if returning:
            mix.add(drone(bass, mix.seconds(8) + 2, attack=1.5, release=3), start, "low", gain=0.08)
            piano(start + 3, 2, left[1], 0.28)
            piano(start + 7, 2, left[4], 0.28)
            for note in notes[-2:]:
                mix.add(choir(note, mix.seconds(8) + 3, attack=3, release=4, rng=rng), start, "choir",
                        pan=rng.uniform(-0.5, 0.5), gain=0.08)


mix.add(swell(mix.seconds(END), 300, 2500, rng, period=19), 0, "air", pan=-0.6, gain=0.06)
mix.add(swell(mix.seconds(END), 300, 2500, rng, period=23), 0, "air", pan=0.6, gain=0.06)

bed(INTRO_AT, 16, "Db3", ["Ab3", "C4", "Eb4", "F4"], gain=0.1)
bed(INTRO_AT + 16, 16, "Gb2", ["Bb3", "C4", "F4"], gain=0.1)
line(INTRO_AT, INTRO)
stars(INTRO_AT + 4, 26, 0.12)

tune(TUNE_AT, returning=False)

at = ANSWER_AT
for beats, bass, notes, left in ANSWER_CHORDS:
    bed(at, beats, bass, notes[:2], gain=0.07)
    for j, note in enumerate(notes):
        mix.add(choir(note, mix.seconds(beats) + 4, attack=3.5, release=5, rng=rng), at, "choir",
                pan=(j / 3 - 0.5) * 1.2, gain=0.1)
    for beat, note in left:
        piano(at + beat, 8, note, 0.36)
    at += beats
line(ANSWER_AT, ANSWER)
stars(ANSWER_AT, 60, 0.07)

tune(RETURN_AT, returning=True)

bed(OUTRO_AT, 32, "Db3", ["Ab3", "C4", "Eb4", "F4"], gain=0.1, shimmer=0.08)
mix.add(drone("Db3", mix.seconds(30), attack=1.5, release=12), OUTRO_AT, "low", gain=0.1)
line(OUTRO_AT, OUTRO)
for beat, note in OUTRO_LEFT:
    piano(OUTRO_AT + beat, 10, note, 0.36)
stars(OUTRO_AT + 6, 24, 0.12)

mix.finish("earthrise", rms_db=-23.0)
