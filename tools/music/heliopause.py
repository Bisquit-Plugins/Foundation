# /// script
# dependencies = ["numpy", "scipy", "soundfile"]
# ///
"""The edge of the solar system: a quiet A minor piano piece over solar wind, with a lost probe's beacon pinging
somewhere far off."""
from musickit import Mix, bell, hz, keys, pad, swell

CHORDS = {
    "Am": ["A2", "E3", "A3", "C4", "E4"], "F": ["F2", "C3", "F3", "A3", "C4"], "C": ["C3", "G3", "C4", "E4", "G4"],
    "G": ["G2", "D3", "G3", "B3", "D4"], "Esus": ["E2", "B2", "E3", "A3", "B3"], "E": ["E2", "B2", "E3", "G#3", "B3"],
    "Fmaj7": ["F2", "C3", "E3", "A3", "C4"], "Em7": ["E2", "B2", "D3", "G3", "B3"],
    "Dm9": ["D2", "A2", "E3", "F3", "C4"], "G6": ["G2", "D3", "E3", "B3", "D4"], "Gsus": ["G2", "D3", "G3", "C4", "D4"],
}
# (chord, beats): one bar each unless split.
HOME = [("Am", 4), ("F", 4), ("C", 4), ("G", 4), ("Am", 4), ("F", 4), ("C", 4), ("Esus", 2), ("E", 2)]
AWAY = [("Fmaj7", 4), ("Em7", 4), ("Dm9", 4), ("G6", 4), ("Fmaj7", 4), ("Em7", 4), ("Dm9", 4), ("Gsus", 2), ("C", 2)]
CODA = [("F", 4), ("G", 4), ("Am", 8)]

HOME_TUNE = [(0, 1, "E5"), (1, 1, "D5"), (2, 2, "C5"), (4, 1.5, "A4"), (5.5, 0.5, "C5"), (6, 2, "E5"),
             (8, 1, "G4"), (9, 1, "C5"), (10, 2, "E5"), (12, 3, "D5"), (15, 1, "B4"), (16, 1, "C5"), (17, 1, "B4"),
             (18, 2, "A4"), (20, 1, "C5"), (21, 1, "F5"), (22, 2, "E5"), (24, 1.5, "G5"), (25.5, 0.5, "E5"),
             (26, 2, "C5"), (28, 2, "B4"), (30, 2, "G#4")]
AWAY_TUNE = [(0, 2, "A5"), (2, 1, "G5"), (3, 1, "E5"), (4, 3, "G5"), (7, 1, "D5"), (8, 2, "F5"), (10, 1, "E5"),
             (11, 1, "C5"), (12, 4, "D5"), (16, 1, "C5"), (17, 1, "E5"), (18, 2, "A5"), (20, 1.5, "B5"),
             (21.5, 0.5, "A5"), (22, 2, "G5"), (24, 1, "F5"), (25, 1, "E5"), (26, 1, "D5"), (27, 1, "A4"),
             (28, 2, "D5"), (30, 2, "C5")]
# Eighth-note left hand: indexes into the chord, low to high and back.
ROLL = [0, 1, 2, 3, 4, 3, 2, 1]

mix = Mix(bars=64, bpm=76, seed=23, hall=5.0, echo=0.75)
rng = mix.rng


def timeline(start_bar, progression):
    at = mix.bar(start_bar)
    for name, beats in progression:
        yield at, CHORDS[name], beats
        at += beats


def left_hand(start_bar, progression, rolled=True, gain=0.55):
    for at, chord, beats in timeline(start_bar, progression):
        if rolled:
            for k in range(int(beats * 2)):
                note = chord[ROLL[k % len(ROLL)]]
                velocity = (0.5 if k % 4 == 0 else 0.36) + 0.06 * rng.random()
                mix.add(keys(note, mix.seconds(2.0), velocity=velocity, ring=2.2, rng=rng), at + k / 2,
                        pan=-0.35 + 0.15 * ROLL[k % len(ROLL)], gain=gain, reverb=0.4, jitter=0.008)
        else:
            for j, note in enumerate(chord[:3]):
                mix.add(keys(note, mix.seconds(beats), velocity=0.42, ring=3.5, rng=rng), at + 0.03 * j,
                        pan=-0.3 + 0.2 * j, gain=gain, reverb=0.45)


def right_hand(start_bar, notes, gain=0.8, sparkle=0.0):
    for at, beats, note in notes:
        velocity = 0.62 + 0.08 * rng.random()
        mix.add(keys(note, mix.seconds(beats) + 0.2, velocity=velocity, ring=3.0, rng=rng), mix.bar(start_bar) + at,
                pan=0.2, gain=gain, reverb=0.5, delay=0.12, jitter=0.01)
        if sparkle:
            mix.add(bell(hz(note) * 2, 3.5, ratio=3.01, index=1.0, decay=1.2, velocity=0.4), mix.bar(start_bar) + at,
                    pan=0.5, gain=sparkle, reverb=0.7, delay=0.3)


def strings(start_bar, progression, gain=0.28):
    for at, chord, beats in timeline(start_bar, progression):
        for j, note in enumerate(chord[1:]):
            mix.add(pad(note, mix.seconds(beats) + 2.5, attack=1.5, release=2.5, bright=3.0, rng=rng), at,
                    pan=(j / 3 - 0.5) * 1.3, gain=gain * min((hz(note) / 200) ** 0.5, 1.0), reverb=0.6)


def bass(start_bar, progression, gain=0.5):
    for at, chord, beats in timeline(start_bar, progression):
        mix.add(keys(hz(chord[0]) / 2, mix.seconds(beats), velocity=0.5, ring=4.0, rng=rng), at, gain=gain, reverb=0.2)


def beacon(bar, pan):
    """Short-short-long, like a far probe still calling home."""
    for offset, length in ((0, 0.08), (0.5, 0.08), (1.0, 0.35)):
        mix.add(bell("A6", length + 0.6, ratio=1.0, index=0.3, decay=4.0, velocity=0.3), mix.bar(bar) + offset,
                pan=pan, gain=0.6, reverb=0.8, delay=0.5)


total = mix.bar(64)
mix.add(swell(mix.seconds(total), 300, 2500, rng, period=11), 0, pan=-0.5, gain=0.09, reverb=0.5)
mix.add(swell(mix.seconds(total), 300, 2500, rng, period=13), 0, pan=0.5, gain=0.09, reverb=0.5)

strings(0, [("Am", 4), ("F", 4), ("C", 4), ("G", 4)], gain=0.3)
beacon(1, 0.7)

left_hand(4, HOME, rolled=False)
strings(4, HOME, gain=0.2)

left_hand(12, HOME)
right_hand(12, HOME_TUNE)
beacon(18, -0.7)

left_hand(20, AWAY)
right_hand(20, AWAY_TUNE)
strings(20, AWAY, gain=0.22)
bass(20, AWAY)

left_hand(28, HOME)
right_hand(28, HOME_TUNE, sparkle=0.5)
strings(28, HOME, gain=0.2)
bass(28, HOME)

strings(36, [(name, 8) for name, _ in AWAY[:4]], gain=0.3)
right_hand(36, [(4, 4, "E5"), (12, 4, "D5"), (20, 2, "C5"), (22, 2, "B4"), (24, 8, "A4")], gain=0.6)
beacon(39, 0.4)
beacon(42, -0.5)

left_hand(44, AWAY)
right_hand(44, AWAY_TUNE, sparkle=0.35)
strings(44, AWAY, gain=0.24)
bass(44, AWAY)

left_hand(52, HOME)
right_hand(52, HOME_TUNE)
strings(52, HOME, gain=0.22)
bass(52, HOME)

left_hand(60, CODA[:2])
strings(60, CODA, gain=0.26)
right_hand(60, [(0, 2, "C5"), (2, 2, "A4"), (4, 2, "B4"), (6, 2, "D5"), (8, 8, "E5")], gain=0.7)
mix.add(keys("A2", mix.seconds(8), velocity=0.5, ring=5.0, rng=rng), mix.bar(62), gain=0.6, reverb=0.5)
mix.add(keys("E3", mix.seconds(8), velocity=0.4, ring=5.0, rng=rng), mix.bar(62) + 0.05, gain=0.5, reverb=0.5)
mix.add(keys("C4", mix.seconds(8), velocity=0.4, ring=5.0, rng=rng), mix.bar(62) + 0.1, gain=0.5, reverb=0.5)
beacon(63, 0.6)

mix.finish("heliopause")
