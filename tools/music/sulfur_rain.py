# /// script
# requires-python = ">=3.12"
# dependencies = ["numpy", "scipy", "soundfile"]
# ///
"""Venus: dark, slow D Phrygian. A low pulse grows out of the haze, the pads open up as the pressure builds, and a
lone horn holds long notes over it."""
from musickit import Bus, Mix, drone, hz, lead, pad, pluck, ramp, sub, swell, wave, within

DM = ["D2", "A2", "E3", "F3", "A3"]
BBMAJ7 = ["Bb1", "F2", "D3", "A3", "E4"]
GM9 = ["G1", "D2", "Bb2", "F3", "A3"]
EB_LYDIAN = ["Eb2", "Bb2", "G3", "D4", "A4"]
ASUS = ["A1", "E2", "A2", "D3", "E3"]
# (start bar, bars, chord)
FORM = [(0, 16, DM), (16, 8, BBMAJ7), (24, 8, GM9), (32, 8, EB_LYDIAN), (40, 8, DM), (48, 4, BBMAJ7), (52, 4, ASUS),
        (56, 8, DM)]
PULSE = [0, 2, 1, 3, 0, 2, 4, 3]
HORN = [(24, 4, "A3"), (28, 2, "Bb3"), (30, 2, "A3"), (40, 3, "F4"), (43, 1, "E4"), (44, 4, "D4"), (48, 2, "D4"),
        (50, 2, "C4"), (52, 4, "A3")]
BARS = 64

mix = Mix(
    bars=BARS, bpm=60, seed=7, hall=8.0, echo=0.75,
    pad=Bus(reverb=0.55, chorus=True,
            cutoff=lambda t: ramp((0, 450), (60, 1200), (150, 4200), (215, 2400), (256, 600))(t) * wave(0.8, 1.25, 23)(t)),
    shimmer=Bus(dry=0.0, reverb=1.0),
    pulse=Bus(reverb=0.3, delay=0.4, resonance=2.8,
              cutoff=lambda t: ramp((40, 600), (140, 3600), (200, 1600), (240, 700))(t) * wave(0.7, 1.4, 16)(t)),
    horn=Bus(reverb=0.55, delay=0.12, cutoff=ramp((0, 2800), (1, 2800))),
    low=Bus(reverb=0.08),
    air=Bus(reverb=0.5),
)
rng = mix.rng
beats = mix.bar(BARS)

mix.add(drone("D1", mix.seconds(beats), attack=10, release=12, beat=0.08), 0, "low", gain=0.25)
mix.add(swell(mix.seconds(beats), 120, 1100, rng, period=17), 0, "air", pan=-0.5, gain=0.35)
mix.add(swell(mix.seconds(beats), 120, 1100, rng, period=21), 0, "air", pan=0.5, gain=0.35)

for bar, bars, chord in FORM:
    seconds = mix.seconds(mix.bar(bars)) + 4
    for j, note in enumerate(chord):
        weight = min((hz(note) / 200) ** 0.5, 1.0)
        mix.add(pad(note, seconds, attack=4, release=5, voices=4, detune=10, rng=rng), mix.bar(bar), "pad",
                pan=(j / 4 - 0.5) * 1.4, gain=0.42 * weight)
        if j >= 2:
            mix.add(pad(hz(note) * 2, seconds, attack=6, release=6, bright=3, rng=rng), mix.bar(bar), "shimmer",
                    pan=0.8 if j % 2 else -0.8, gain=0.25)
    if bar >= 8:
        root = hz(chord[0])
        mix.add(sub(root if root < 60 else root / 2, seconds - 2, attack=3, release=3), mix.bar(bar), "low", gain=0.4)

for bar, bars, chord in FORM:
    if not 10 <= bar < 60:
        continue
    tones = sorted(within(note, "D3") for note in chord)
    for k in range(int(mix.bar(bars) * 2)):
        if rng.random() < 0.12:
            continue
        accent = 1.0 if k % 2 == 0 else 0.65
        mix.add(pluck(tones[PULSE[k % 8] % len(tones)], 1.4, tone=6.0, decay=5.0, fade=2.5), mix.bar(bar) + k / 2,
                "pulse", pan=-0.25 if k % 4 < 2 else 0.25, gain=0.8 * accent)

for bar, bars, note in HORN:
    seconds = mix.seconds(mix.bar(bars)) + 1.5
    mix.add(lead(note, seconds, attack=1.8, release=2.5, bright=3.0, vibrato=0.003, rng=rng), mix.bar(bar), "horn",
            pan=0.15, gain=0.6)
    mix.add(lead(hz(note) / 2, seconds, attack=2.0, release=2.5, bright=2.5, vibrato=0.002, rng=rng), mix.bar(bar),
            "horn", pan=-0.2, gain=0.3)

mix.finish("sulfur_rain")
