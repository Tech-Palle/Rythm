"""Generate local WAV test tones for the Rythm emulator.

Rythm's MediaStoreMusicRepository filters out tracks shorter than 30 seconds
(MIN_DURATION_MS = 30_000L), so every generated file must be >= 30 s.
"""
import math
import os
import struct
import sys
import wave

DEFAULT_OUT = os.path.join(os.environ.get("TEMP", "/tmp"), "opencode", "test_songs")
SONGS = [
    ("01 - Midnight Drive.wav", 220, 36),
    ("02 - Neon Rain.wav", 262, 38),
    ("03 - Golden Hour.wav", 330, 35),
    ("04 - Afterglow.wav", 196, 40),
    ("05 - City Lights.wav", 294, 37),
    ("06 - Slow Burn.wav", 247, 42),
]


def main(out: str) -> None:
    os.makedirs(out, exist_ok=True)
    rate = 22050
    for name, freq, duration in SONGS:
        path = os.path.join(out, name)
        with wave.open(path, "w") as wav:
            wav.setnchannels(1)
            wav.setsampwidth(2)
            wav.setframerate(rate)
            for i in range(rate * duration):
                v = int(16000 * math.sin(2 * math.pi * freq * i / rate) * (1 - i / (rate * duration)))
                wav.writeframes(struct.pack("<h", v))
        print(f"{name}: {duration}s, {os.path.getsize(path) / 1048576:.2f} MB")
    print(f"output: {out}")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else DEFAULT_OUT)
