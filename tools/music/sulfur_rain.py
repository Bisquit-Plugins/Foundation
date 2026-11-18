# /// script
# dependencies = ["numpy", "scipy", "soundfile"]
# ///
"""Venus: a slow D Phrygian dirge under acid rain and distant thunder, with a pressure-heavy heartbeat."""
from musickit import Mix, bell, drone, hz, lead, noise, pad, thump, thunder

DM7 = ["D2", "A2", "F3", "A3", "C4"]
EBMAJ7 = ["Eb2", "Bb2", "G3", "D4"]
CM9 = ["C2", "G2", "Eb3", "Bb3", "D4"]
BBMAJ7 = ["Bb1", "F2", "D3", "A3"]
GM9 = ["G1", "D2", "Bb2", "F3", "A3"]
ASUS = ["A1", "E2", "A2", "D3"]
VERSE = [DM7, EBMAJ7, CM9, DM7]
BRIDGE = [BBMAJ7, GM9, EBMAJ7, ASUS]

THEME = [(0, 3, "A3"), (3, 1, "Bb3"), (4, 4, "A3"), (8, 2, "G3"), (10, 2, "Bb3"), (12, 3, "D4"), (15, 1, "C4"),
         (16, 4, "Bb3"), (20, 2, "G3"), (22, 2, "Eb3"), (24, 6, "D3")]
ANSWER = [(0, 2, "F4"), (2, 2, "D4"), (4, 3, "A4"), (7, 1, "G4"), (8, 4, "F4"), (12, 2, "D4"), (14, 2, "Bb3"),
          (16, 3, "G4"), (19, 1, "F4"), (20, 4, "D4"), (24, 2, "Eb4"), (26, 6, "D4")]

mix = Mix(bars=44, bpm=56, seed=7, hall=5.5)
rng = mix.rng


def chords(start_bar, progression, gain=0.5, bright=5.0):
    for i, chord in enumerate(progression):
        at = mix.bar(start_bar + 2 * i)
        for j, note in enumerate(chord):
            pan = -0.5 + j / max(len(chord) - 1, 1)
            weight = min((hz(note) / 200) ** 0.5, 1.0)
            mix.add(pad(note, mix.seconds(8) + 2.5, attack=2.2, release=3.0, bright=bright, rng=rng),
                    at, pan=pan * 0.7, gain=gain * weight, reverb=0.45)


def melody(start_bar, notes, gain=0.7, double=0.45):
    """The horn line an octave up, doubled at the written pitch underneath."""
    for at, beats, note in notes:
        seconds = mix.seconds(beats) + 0.6
        mix.add(lead(hz(note) * 2, seconds, attack=0.35, release=1.0, bright=3.5, rng=rng),
                mix.bar(start_bar) + at, pan=0.15, gain=gain, reverb=0.5, delay=0.15)
        mix.add(lead(note, seconds, attack=0.4, release=1.0, bright=3.0, vibrato=0.0025, rng=rng),
                mix.bar(start_bar) + at, pan=-0.2, gain=gain * double, reverb=0.5)


def heartbeat(start_bar, bars, gain=0.4):
    for b in range(bars * 2):
        at = mix.bar(start_bar) + 2 * b
        mix.add(thump(start=58, end=36), at, gain=gain, reverb=0.15)
        mix.add(thump(start=52, end=34, velocity=0.55), at + 0.4, gain=gain, reverb=0.15)


total = mix.bar(44)
mix.add(drone("D1", mix.seconds(total), attack=8, release=10), 0, gain=0.2, reverb=0.2)
mix.add(drone("A1", mix.seconds(total - mix.bar(4)), attack=10, release=10, beat=0.1), mix.bar(2), gain=0.14, reverb=0.3)

rain = noise(mix.seconds(total), 2500, 9000, rng) * 0.09
crackle = noise(mix.seconds(total), 1200, 6000, rng, order=1) * (rng.random(len(rain)) > 0.9993) * 2.5
mix.add(rain + crackle, 0, pan=-0.2, gain=0.7, reverb=0.4)
mix.add(noise(mix.seconds(total), 2500, 9000, rng) * 0.09, 0, pan=0.3, gain=0.7, reverb=0.4)

for bar in (2, 9, 17, 26, 33, 40):
    mix.add(thunder(rng), mix.bar(bar) + rng.uniform(0, 3), pan=rng.uniform(-0.8, 0.8), gain=0.6, reverb=0.6)

mix.add(pad(DM7[0], mix.seconds(mix.bar(3)) + 2, attack=6, release=3, bright=2.5, rng=rng), mix.bar(3), gain=0.5)
chords(6, VERSE, gain=0.45)
chords(14, VERSE)
melody(14, THEME)
heartbeat(14, 8, gain=0.3)

chords(22, BRIDGE, gain=0.55, bright=3.6)
melody(22, ANSWER, gain=0.5)
for bar, note in ((23, "D2"), (27, "A1"), (29, "Eb2")):
    mix.add(bell(note, 7, ratio=1.41, index=3.0, decay=0.45, velocity=0.5), mix.bar(bar), pan=-0.6, reverb=0.7)
for b in range(16):
    note = ["D5", "A5", "F5", "Eb5", "C5", "Bb4"][int(rng.integers(6))]
    mix.add(bell(note, 3.5, ratio=3.5, index=1.2, decay=1.6, velocity=0.25), mix.bar(22) + 2 * b + rng.uniform(0, 1.5),
            pan=rng.uniform(-0.9, 0.9), reverb=0.6, delay=0.3)

chords(30, VERSE, gain=0.5)
melody(30, THEME[:7], gain=0.45)
melody(30, [(24, 8, "A3")], gain=0.4)
heartbeat(30, 6)

mix.add(pad("D2", mix.seconds(mix.bar(6)), attack=3, release=8, bright=2.2, rng=rng), mix.bar(38), gain=0.55)
mix.add(pad("A2", mix.seconds(mix.bar(6)), attack=3, release=8, bright=2.2, rng=rng), mix.bar(38), pan=-0.3, gain=0.4)
mix.add(pad("F3", mix.seconds(mix.bar(6)), attack=3, release=8, bright=2.2, rng=rng), mix.bar(38), pan=0.3, gain=0.35)
melody(38, [(4, 4, "Eb3"), (8, 10, "D3")], gain=0.35)

mix.finish("sulfur_rain")
