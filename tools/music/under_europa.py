# /// script
# requires-python = ">=3.12"
# dependencies = ["numpy", "scipy", "soundfile"]
# ///
"""Europa: bright, still E Lydian under the ice. Wide chorused pads with a shimmer above them, glass bells that
wander between chord tones and never repeat, and a few piano notes falling through."""
from musickit import Bus, Mix, bell, glide, hz, keys, pad, ramp, sub, swell, wave, within

EMAJ9 = ["E2", "B2", "G#3", "D#4", "F#4"]
F_SHARP_OVER_E = ["E2", "F#3", "A#3", "C#4", "E4"]
CSM9 = ["C#2", "G#2", "E3", "B3", "D#4"]
AMAJ7_SHARP11 = ["A1", "E2", "C#3", "G#3", "D#4"]
B6SUS = ["B1", "F#2", "E3", "G#3", "C#4"]
GSM7 = ["G#1", "D#2", "F#3", "B3", "D#4"]
# (start bar, bars, chord, bell notes per beat, piano gestures)
FORM = [(0, 8, EMAJ9, 0.0, False), (8, 8, F_SHARP_OVER_E, 0.25, False), (16, 8, CSM9, 0.5, True),
        (24, 8, AMAJ7_SHARP11, 0.5, True), (32, 8, EMAJ9, 0.75, False), (40, 8, B6SUS, 0.5, True),
        (48, 4, GSM7, 0.35, True), (52, 4, F_SHARP_OVER_E, 0.35, False), (56, 8, EMAJ9, 0.2, False)]
BARS = 64

mix = Mix(
    bars=BARS, bpm=70, seed=11, hall=9.0, echo=1.5,
    pad=Bus(reverb=0.6, chorus=True, cutoff=lambda t: wave(1200, 4500, 41)(t) * ramp((0, 0.5), (40, 1), (219, 0.7))(t)),
    shimmer=Bus(dry=0.0, reverb=1.0),
    bells=Bus(reverb=0.6, delay=0.45),
    piano=Bus(reverb=0.55, delay=0.2),
    low=Bus(reverb=0.15),
    air=Bus(reverb=0.6, cutoff=wave(900, 3000, 29)),
)
rng = mix.rng
beats = mix.bar(BARS)

mix.add(swell(mix.seconds(beats), 400, 6000, rng, period=13), 0, "air", pan=-0.6, gain=0.12)
mix.add(swell(mix.seconds(beats), 400, 6000, rng, period=17), 0, "air", pan=0.6, gain=0.12)

for bar, bars, chord, density, gestures in FORM:
    at = mix.bar(bar)
    seconds = mix.seconds(mix.bar(bars)) + 5
    for j, note in enumerate(chord):
        weight = min((hz(note) / 200) ** 0.5, 1.0)
        mix.add(pad(note, seconds, attack=5, release=6, voices=4, detune=12, rng=rng), at, "pad",
                pan=(j / 4 - 0.5) * 1.6, gain=0.34 * weight)
        if j >= 2:
            mix.add(pad(hz(note) * 2, seconds, attack=7, release=7, bright=2.5, rng=rng), at, "shimmer",
                    pan=0.9 if j % 2 else -0.9, gain=0.2)
    if bar >= 8:
        mix.add(sub(within(chord[0], "E1"), seconds - 3, attack=3, release=4, drive=1.2), at, "low", gain=0.35)

    tones = sorted({round(within(note, "E5"), 2) for note in chord} | {round(within(note, "E6"), 2) for note in chord})
    i = int(rng.integers(len(tones)))
    for beat in range(int(mix.bar(bars))):
        if rng.random() >= density:
            continue
        i = min(max(i + int(rng.choice([-2, -1, -1, 1, 1, 2])), 0), len(tones) - 1)
        mix.add(bell(tones[i], 5.0, ratio=3.01, index=1.3, decay=0.9, velocity=0.3 + 0.25 * rng.random()),
                at + beat + rng.choice([0.0, 0.5]), "bells", pan=rng.uniform(-0.8, 0.8), gain=0.9, jitter=0.01)

    if gestures:
        middle = sorted(within(note, "G#4") for note in chord)
        for g in range(bars // 4):
            start = at + mix.bar(4 * g) + float(rng.choice([0, 1, 2]))
            for n, f in enumerate(rng.choice(middle, size=int(rng.integers(2, 4)), replace=False)):
                mix.add(keys(f, mix.seconds(3), velocity=0.5 + 0.1 * rng.random(), ring=3.5, rng=rng),
                        start + 1.5 * n, "piano", pan=0.2, gain=0.9, jitter=0.015)

for bar, start, end, seconds in ((6, "E1", "D#1", 12), (30, "B1", "A1", 12), (50, "G#1", "E1", 14)):
    mix.add(glide(start, end, seconds, attack=4, release=5), mix.bar(bar), "low", pan=rng.uniform(-0.3, 0.3), gain=0.3)

mix.finish("under_europa")
