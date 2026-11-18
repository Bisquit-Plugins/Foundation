# /// script
# requires-python = ">=3.12"
# dependencies = ["numpy", "scipy", "soundfile"]
# ///
"""Mars at dusk, when the sky around the sun turns blue. One plucked string picks out a slow E minor tune over bowed
drones and wind, a choir lifts it through C Lydian, and a second string joins it for the reprise."""
from musickit import Bus, Mix, choir, hz, pad, ramp, string, sub, swell, wave, within

EM9 = (["E2", "B2", "G3", "D4", "F#4"], ["G4", "B4"])
# (beat, beats, (bowed notes from the root up, choir notes))
THEME_HARMONY = [(0, 16, EM9), (16, 8, (["G2", "D3", "B3", "E4"], ["G4", "B4"])),
                 (24, 8, (["A2", "E3", "B3", "E4"], ["E4", "A4"])), (32, 16, EM9),
                 (48, 8, (["C3", "G3", "B3", "E4"], ["E4", "G4"])), (56, 8, (["B2", "F#3", "A3", "D4"], ["F#4", "A4"]))]
REPRISE_HARMONY = THEME_HARMONY[:-1] + [(56, 8, (["D3", "A3", "E4", "F#4"], ["F#4", "A4"]))]
RISE_HARMONY = [(0, 16, (["C3", "G3", "B3", "E4", "F#4"], ["G4", "B4"])),
                (16, 16, (["D3", "A3", "B3", "E4", "F#4"], ["F#4", "A4"])), (32, 16, EM9),
                (48, 8, (["B2", "F#3", "A3", "D4"], ["F#4", "A4"])), (56, 8, (["B2", "F#3", "A3", "E4"], ["F#4", "B4"]))]
# (beat, note, velocity); notes in the second and third octave are the thumb on the bass strings.
THEME = [
    (0, "E2", .6), (1, "B3", .45), (1.5, "E4", .5), (2, "F#4", .7),
    (4, "E3", .4), (5, "G4", .65), (6, "F#4", .5), (6.5, "E4", .55),
    (8, "E2", .6), (9, "B3", .45), (9.5, "E4", .5), (10, "G4", .6), (11, "B4", .75),
    (14, "A4", .6), (15, "G4", .5), (15.5, "F#4", .5),
    (16, "G2", .6), (16, "G4", .65), (17, "B4", .6), (18, "D5", .75),
    (20, "D3", .4), (21, "B4", .55), (22, "G4", .5), (23, "E4", .6),
    (24, "A2", .6), (25, "E4", .45), (25.5, "A4", .5), (26, "B4", .7),
    (28, "E3", .4), (29, "C#5", .7), (31, "B4", .5), (31.5, "A4", .55),
    (32, "E2", .6), (33, "B3", .45), (33.5, "E4", .5), (34, "F#4", .6), (35, "G4", .5), (35.5, "A4", .55),
    (36, "E3", .4), (36, "B4", .75), (39, "D5", .6), (40, "E2", .6), (40, "E5", .8), (42, "D5", .6), (43, "B4", .55),
    (44, "E3", .4), (44, "A4", .55), (45, "G4", .5), (46, "F#4", .65),
    (48, "C3", .6), (49, "G3", .45), (49.5, "E4", .5), (50, "G4", .6), (51, "B4", .75),
    (52, "C3", .4), (53, "A4", .55), (54, "G4", .6),
    (56, "B2", .6), (57, "D5", .7), (58, "B4", .55), (59, "A4", .5), (60, "B2", .4), (60, "F#4", .65),
]
REPRISE = [pluck for pluck in THEME if pluck[0] < 56] + [
    (56, "D3", .6), (57, "A4", .5), (58, "D5", .6), (59, "E5", .75), (60, "D3", .4), (62, "F#4", .5)]
SECOND = [(2, "D4"), (11, "G4"), (18, "B4"), (29, "A4"), (36, "G4"), (40, "B4"), (51, "G4"), (59, "B4")]
RISE = [
    (0, "C3", .6), (1, "E4", .45), (1.5, "G4", .5), (2, "B4", .6), (3, "F#5", .75), (6, "E5", .6),
    (8, "C3", .4), (9, "G4", .45), (9.5, "B4", .5), (10, "E5", .65), (11, "D5", .55), (12, "B4", .65),
    (16, "D3", .6), (17, "F#4", .45), (17.5, "A4", .5), (18, "B4", .6), (19, "E5", .75), (22, "D5", .6),
    (24, "D3", .4), (25, "A4", .45), (25.5, "B4", .5), (26, "D5", .6), (27, "F#5", .7), (28, "E5", .7),
    (32, "E2", .6), (33, "G5", .8), (35, "F#5", .6), (36, "D5", .65), (38, "B4", .6),
    (40, "E3", .4), (41, "E5", .6), (42, "D5", .55), (43, "B4", .55), (44, "G4", .65),
    (48, "B2", .6), (49, "F#4", .5), (50, "A4", .55), (51, "B4", .65), (53, "D5", .6), (54, "C#5", .65),
    (56, "B2", .4), (57, "E4", .5), (58, "F#4", .55), (59, "B4", .7),
]
INTRO = [(8, "B4", .4), (14, "E5", .35), (20, "B3", .45), (20.15, "E4", .4), (20.3, "B4", .45), (27, "F#4", .5),
         (30, "E4", .4)]
OUTRO = [(0, "E2", .6), (0, "B4", .65), (4, "E3", .4), (5, "B3", .45), (5.5, "E4", .5), (6, "F#4", .65),
         (12, "E2", .5), (13, "B3", .4), (13.5, "E4", .45), (14, "G4", .55), (15, "F#4", .6),
         (24, "E2", .5), (25, "B3", .4), (26, "F#4", .5), (28, "B4", .55), (36, "E3", .35), (37, "B4", .35),
         (37.2, "E5", .4)]
ESUS2 = (["E2", "B2", "E3", "F#3", "B3"], [])
THEME_AT, RISE_AT, REPRISE_AT, OUTRO_AT, END = 32, 96, 160, 224, 272

mix = Mix(
    bars=END / 4, bpm=60, seed=17, hall=9.0, echo=0.75,
    strings=Bus(reverb=0.5, delay=0.22, cutoff=ramp((0, 2400), (1, 2400))),
    bow=Bus(reverb=0.6, chorus=True,
            cutoff=lambda t: ramp((0, 350), (32, 650), (96, 800), (120, 1400), (160, 1000), (190, 1400), (224, 800),
                                  (272, 350))(t) * wave(0.85, 1.2, 27)(t)),
    shimmer=Bus(dry=0.0, reverb=1.0, cutoff=ramp((0, 2200), (1, 2200))),
    choir=Bus(reverb=0.7, chorus=True),
    low=Bus(reverb=0.08),
    wind=Bus(reverb=0.4, cutoff=wave(400, 1400, 37)),
)
rng = mix.rng


def plucks(at, notes, pan=-0.15, gain=2.0):
    for beat, note, velocity in notes:
        thumb = hz(note) < 200
        mix.add(string(note, sustain=7.0 if thumb else 4.0), at + beat, "strings", pan=0.1 if thumb else pan,
                gain=gain * velocity * rng.uniform(0.9, 1.1), jitter=0.015)


def harmony(at, chords, bow, voices=0.0, bass=0.0, shimmer=0.0):
    for beat, beats, (notes, sung) in chords:
        seconds = mix.seconds(beats) + 5
        for j, note in enumerate(notes):
            mix.add(pad(note, seconds, attack=3.5, release=5.5, voices=4, detune=9, rng=rng), at + beat, "bow",
                    pan=(j / 4 - 0.5) * 1.4, gain=bow)
            if shimmer and j >= 2:
                mix.add(pad(hz(note) * 2, seconds, attack=5, release=6, bright=2.5, rng=rng), at + beat, "shimmer",
                        pan=0.8 if j % 2 else -0.8, gain=shimmer)
        if voices:
            for j, note in enumerate(sung):
                mix.add(choir(note, seconds, attack=3.5, release=5, rng=rng), at + beat, "choir",
                        pan=0.5 if j else -0.5, gain=voices)
        if bass:
            mix.add(sub(within(notes[0], "C2"), mix.seconds(beats) + 1, attack=1.5, release=3, drive=1.2), at + beat,
                    "low", gain=bass)


mix.add(swell(mix.seconds(END), 150, 2000, rng, period=13), 0, "wind", pan=-0.6, gain=0.15)
mix.add(swell(mix.seconds(END), 150, 2000, rng, period=17), 0, "wind", pan=0.6, gain=0.15)

harmony(0, [(0, 32, ESUS2)], bow=0.08)
plucks(0, INTRO)

harmony(THEME_AT, THEME_HARMONY, bow=0.06)
plucks(THEME_AT, THEME)

harmony(RISE_AT, RISE_HARMONY, bow=0.06, voices=0.1, bass=0.07, shimmer=0.06)
plucks(RISE_AT, RISE)

harmony(REPRISE_AT, REPRISE_HARMONY, bow=0.06, voices=0.07, bass=0.07, shimmer=0.06)
plucks(REPRISE_AT, REPRISE)
plucks(REPRISE_AT, [(beat + 0.03, note, 0.45) for beat, note in SECOND], pan=0.45)

harmony(OUTRO_AT, [(0, 24, (["E2", "B2", "G3", "B3", "F#4"], [])), (24, 24, ESUS2)], bow=0.08)
plucks(OUTRO_AT, OUTRO)

mix.finish("blue_sunset", rms_db=-23.0)
