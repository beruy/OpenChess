#!/usr/bin/env python3
"""
Synthesises the board sounds in app/src/main/res/raw (no recordings needed):
  snd_move, snd_move2, snd_move3  a wooden piece set down on a wooden board (three takes)
  snd_capture    a piece knocked aside, then the capturing piece set down
  snd_check      a piece set down with a small bell
  snd_end        a short chime at the end of a game
Run from the project folder: python3 tools/make_sounds.py   (needs numpy)
"""
import os
import wave

import numpy as np

SR = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res", "raw")
rng = np.random.default_rng(7)


def t_axis(seconds):
    return np.arange(int(SR * seconds)) / SR


def bandpass_noise(n, lo, hi):
    spec = np.fft.rfft(rng.standard_normal(n))
    f = np.fft.rfftfreq(n, 1 / SR)
    spec[(f < lo) | (f > hi)] = 0
    out = np.fft.irfft(spec, n)
    return out / (np.max(np.abs(out)) + 1e-9)


def clack(jitter=0.0, strength=1.0, dur=0.18, brightness=1.0):
    """Modal model of a felt-less wooden piece hitting a hardwood board."""
    t = t_axis(dur)
    modes = [(430, 0.55, 42), (1120, 1.0, 70), (1760, 0.7, 95), (2580, 0.45 * brightness, 130), (3480, 0.28 * brightness, 170)]
    s = np.zeros_like(t)
    for f, a, d in modes:
        f *= 1 + jitter * rng.uniform(-1, 1)
        s += a * np.sin(2 * np.pi * f * t + rng.uniform(0, 2 * np.pi)) * np.exp(-d * t)
    # Board thump and the click of first contact.
    s += 0.45 * np.sin(2 * np.pi * 115 * t) * np.exp(-32 * t)
    click = bandpass_noise(len(t), 1800, 7000) * np.exp(-t * 900)
    s += 0.9 * click
    # 1.5 ms attack so it does not pop.
    attack = np.minimum(1, t / 0.0015)
    return strength * s * attack


def mix(parts, dur):
    out = np.zeros(int(SR * dur))
    for offset, sig in parts:
        i = int(SR * offset)
        n = min(len(sig), len(out) - i)
        out[i:i + n] += sig[:n]
    return out


def save(name, sig, peak=0.85):
    sig = sig / (np.max(np.abs(sig)) + 1e-9) * peak
    fade = np.minimum(1, (len(sig) - np.arange(len(sig))) / (SR * 0.01))
    data = (sig * fade * 32767).astype(np.int16)
    with wave.open(os.path.join(OUT, name + ".wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(data.tobytes())


def bell(f0, dur):
    t = t_axis(dur)
    return sum(a * np.sin(2 * np.pi * f0 * r * t) * np.exp(-d * t)
               for r, a, d in [(1, 1, 6), (2.76, 0.35, 11), (5.4, 0.15, 18)])


def main():
    os.makedirs(OUT, exist_ok=True)
    for i, name in enumerate(["snd_move", "snd_move2", "snd_move3"]):
        save(name, clack(jitter=0.05, brightness=0.9 + 0.1 * i))
    knocked = clack(jitter=0.08, strength=0.55, dur=0.15, brightness=1.3)
    slide = bandpass_noise(int(SR * 0.05), 900, 4000) * np.exp(-t_axis(0.05) * 60) * 0.12
    save("snd_capture", mix([(0, knocked), (0.012, slide), (0.06, clack(jitter=0.04, strength=1.0))], 0.26))
    save("snd_check", mix([(0, clack(jitter=0.04)), (0.07, 0.22 * bell(1318.5, 0.6))], 0.7))
    save("snd_end", mix([(0, 0.3 * bell(523.25, 0.9)), (0.13, 0.3 * bell(659.25, 0.9)), (0.26, 0.3 * bell(783.99, 1.0))], 1.3), peak=0.7)
    print("done")


if __name__ == "__main__":
    main()
