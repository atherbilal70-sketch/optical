"""Synthesizes the mod's sound effects (no external samples) -> .ogg via ffmpeg."""
import numpy as np, subprocess, sys, os
OUT = sys.argv[1]; SR = 44100
rng = np.random.default_rng(3)
def env(n, a, r):
    e = np.ones(n); A = int(a * SR); R = int(r * SR)
    e[:A] = np.linspace(0, 1, A); e[-R:] *= np.linspace(1, 0, R) ** 2; return e
def lp(x, k):  # one-pole low-pass
    y = np.zeros_like(x); s = 0.0
    for i, v in enumerate(x): s += k * (v - s); y[i] = s
    return y
def hp(x, k): return x - lp(x, k)
def save(name, x):
    x = x / (np.max(np.abs(x)) + 1e-9) * 0.9
    raw = f"/tmp/{name}.raw"; (x * 32767).astype("<i2").tofile(raw)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(SR), "-ac", "1", "-i", raw,
                    "-c:a", "libvorbis", "-q:a", "5", f"{OUT}/{name}.ogg"], check=True); os.remove(raw)
def T(d): return np.arange(int(d * SR)) / SR
# gas burst: pressurised hiss with a valve 'pop'
for i in range(3):
    t = T(0.55); n = rng.standard_normal(len(t))
    x = hp(n, 0.25 + i * 0.05) * env(len(t), 0.01, 0.4)
    x[:800] += np.sin(2 * np.pi * 180 * t[:800]) * np.linspace(1, 0, 800) * 2
    save(f"gas_burst{i+1}", x)
# hook fire: sharp crack + metallic whir of the cable unspooling
for i in range(2):
    t = T(0.45); n = rng.standard_normal(len(t))
    crack = hp(n, 0.6) * np.exp(-t * 60) * 3
    whir = np.sin(2 * np.pi * (900 + 400 * i) * t + 30 * np.sin(2 * np.pi * 37 * t)) * 0.35 * env(len(t), 0.02, 0.3)
    save(f"hook_fire{i+1}", crack + whir + hp(n, 0.4) * 0.2 * np.exp(-t * 6))
# hook anchor: metal bite
t = T(0.3); n = rng.standard_normal(len(t))
save("hook_anchor", (np.sin(2*np.pi*2300*t)*0.5 + np.sin(2*np.pi*3170*t)*0.3) * np.exp(-t*25) + hp(n,0.5)*np.exp(-t*80))
# colossal footstep: sub-bass thump + rumble + debris
for i in range(4):
    t = T(1.4); n = rng.standard_normal(len(t))
    f = 38 + i * 4
    thump = np.sin(2 * np.pi * f * t * (1 - 0.25 * t)) * np.exp(-t * 4.5) * 1.6
    rumble = lp(n, 0.008) * 18 * np.exp(-t * 2.2)
    debris = hp(n, 0.3) * 0.12 * np.exp(-t * 9)
    save(f"colossus_step{i+1}", thump + rumble + debris)
# nape slash: steel through flesh + steam gush
for i in range(2):
    t = T(0.9); n = rng.standard_normal(len(t))
    sweep = hp(n, 0.5) * np.exp(-((t - 0.06) / 0.05) ** 2) * 1.5
    ring = np.sin(2 * np.pi * (2600 + 300 * i) * t) * np.exp(-t * 14) * 0.4
    steam = hp(n, 0.2) * 0.45 * np.clip(t - 0.05, 0, 1) ** 0.3 * np.exp(-t * 2.5)
    save(f"nape_slash{i+1}", sweep + ring + steam)
# colossus groan: deep breathy vocal formants
for i in range(3):
    t = T(2.2); n = rng.standard_normal(len(t))
    f0 = 55 + i * 9 + 6 * np.sin(2 * np.pi * 0.7 * t)
    ph = 2 * np.pi * np.cumsum(f0) / SR
    voice = sum(np.sin(k * ph) / k for k in range(1, 14))
    breath = lp(n, 0.05) * 3
    x = (voice * 0.6 + breath) * env(len(t), 0.35, 0.9)
    save(f"colossus_groan{i+1}", lp(x, 0.12))
# steam release (behemoth / death)
t = T(2.5); n = rng.standard_normal(len(t))
save("steam_burst", hp(n, 0.15) * env(len(t), 0.05, 1.6) + lp(n, 0.02) * 4 * env(len(t), 0.05, 1.0))
# wind rush loop (seamless: crossfade the tail into the head)
t = T(4.0); n = rng.standard_normal(len(t))
gust = 0.6 + 0.4 * np.sin(2 * np.pi * 0.35 * t) * np.sin(2 * np.pi * 0.13 * t + 1)
x = (lp(n, 0.06) * 3 + hp(lp(n, 0.4), 0.1) * 0.5) * gust
f = int(0.5 * SR); x[:f] = x[:f] * np.linspace(0, 1, f) + x[-f:] * np.linspace(1, 0, f); x = x[:-f]
save("wind", x)
print("ok")
