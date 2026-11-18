# /// script
# requires-python = ">=3.12"
# dependencies = ["numpy", "scipy", "soundfile"]
# ///
"""Low orbit: nothing pushing, nothing pulling. Nine sung notes and five small bell figures each come round on
their own period, so they never line up the same way twice, while the ground beneath walks G, E, C, D and home,
recolouring the same notes. Times are in seconds, since the mix runs at 60 beats a minute."""
import numpy as np

from musickit import Bus, Mix, bell, choir, drone, hz, pad, ramp, swell, wave

# (note, period, first entry)
VOICES = [("D4", 21.3, 0), ("A4", 34.1, 3.5), ("B3", 31.3, 6), ("G4", 25.7, 9), ("B4", 29.9, 15), ("G3", 53.1, 20),
          ("D5", 47.9, 24), ("F#4", 43.7, 34), ("E5", 38.3, 45)]
# (period, first entry, [(offset, note)])
FIGURES = [(37.9, 40, [(0, "B4"), (1.6, "A4"), (3.6, "D5")]), (27.1, 75, [(0, "D4"), (2.5, "G4")]),
           (44.3, 62, [(0, "G5"), (1.8, "F#5"), (4.2, "D5")]), (33.7, 95, [(0, "A5")]),
           (51.1, 120, [(0, "E4"), (1.5, "G4"), (3, "B4"), (5.5, "A4")])]
GROUND = [(0, "G2"), (56, "E2"), (108, "C2"), (160, "D2"), (212, "G2")]
STARS = ["B5", "D6", "E6", "G6", "A6"]
LENGTH = 300

mix = Mix(
    bars=LENGTH / 4, bpm=60, seed=29, hall=12.0, echo=1.5,
    choir=Bus(reverb=0.75, chorus=True),
    bells=Bus(reverb=0.6, delay=0.35, cutoff=ramp((0, 2600), (1, 2600))),
    stars=Bus(reverb=0.7, delay=0.5, cutoff=ramp((0, 4000), (1, 4000))),
    bed=Bus(reverb=0.5, chorus=True, cutoff=wave(350, 800, 43)),
    low=Bus(reverb=0.1),
    air=Bus(reverb=0.5, cutoff=wave(600, 2000, 31)),
)
rng = mix.rng

for i, (note, period, first) in enumerate(VOICES):
    pan = (i / (len(VOICES) - 1) - 0.5) * 1.6
    for at in np.arange(first, LENGTH - 20, period):
        mix.add(choir(note, rng.uniform(8, 12), attack=3.5, release=4.5, rng=rng), at, "choir", pan=pan, gain=0.5)

for period, first, figure in FIGURES:
    pan = rng.uniform(-0.6, 0.6)
    for at in np.arange(first, LENGTH - 36, period):
        for offset, note in figure:
            mix.add(bell(note, 6.0, ratio=1.0, index=1.1, decay=0.7, velocity=rng.uniform(0.3, 0.45)), at + offset,
                    "bells", pan=pan, gain=1.25, jitter=0.03)

for (at, root), (until, _) in zip(GROUND, GROUND[1:] + [(LENGTH, None)]):
    seconds = until - at + 8
    mix.add(drone(root, seconds, attack=6, release=9, beat=0.11), at, "low", gain=0.12)
    for j, f in enumerate((hz(root) * 2, hz(root) * 3)):
        mix.add(pad(f, seconds, attack=6, release=9, voices=4, detune=8, rng=rng), at, "bed", pan=0.5 - j, gain=0.14)

for at in np.arange(100, 230, 1.0):
    if rng.random() < 0.09:
        mix.add(bell(rng.choice(STARS), 4.0, ratio=3.01, index=0.8, decay=1.1, velocity=rng.uniform(0.12, 0.25)), at,
                "stars", pan=rng.uniform(-0.9, 0.9), gain=0.45, jitter=0.3)

mix.add(swell(LENGTH, 300, 3000, rng, period=19), 0, "air", pan=-0.6, gain=0.08)
mix.add(swell(LENGTH, 300, 3000, rng, period=23), 0, "air", pan=0.6, gain=0.08)

mix.finish("freefall", rms_db=-23.0, fade_out=12.0)
