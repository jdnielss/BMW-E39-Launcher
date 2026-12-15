#!/usr/bin/env python3
"""Render the E39 Motorsport boot animation into an Android bootanimation.zip.

    pip install pillow
    python3 tools/make_bootanimation.py --size 1024x600 --fps 30 --out bootanimation.zip

Same sequence as the in-app splash: three M stripes slide in, the M appears, the name
and a tricolor line draw in. part0 plays once, part1 holds the last frame until boot ends.
"""
import argparse
import os
import sys
import zipfile
from io import BytesIO

from PIL import Image, ImageDraw, ImageFont

# Artwork coordinates live in the reference's 978x380 space, like Cluster.kt's MLogo.
STRIPES = [
    ((0x2A, 0x65, 0xAD), [(202, 30), (328, 30), (153, 330), (28, 330)]),
    ((0x16, 0x3B, 0x74), [(328, 30), (452, 30), (278, 330), (153, 330)]),
    ((0xD0, 0x3D, 0x2A), [(452, 30), (577, 30), (403, 330), (278, 330)]),
]
LETTER = [(577, 30), (692, 30), (692, 152), (765, 30), (877, 30), (877, 330), (771, 330),
          (771, 207), (700, 330), (600, 330), (600, 207), (528, 330), (403, 330)]
GRADIENT = [(0x2A, 0x65, 0xAD), (0x16, 0x3B, 0x74), (0xD0, 0x3D, 0x2A)]
FONTS = [
    "/System/Library/Fonts/Supplemental/Arial Bold Italic.ttf",
    "/usr/share/fonts/truetype/dejavu/DejaVuSans-BoldOblique.ttf",
    "C:/Windows/Fonts/arialbi.ttf",
]
TITLE = "E39 MOTORSPORT"
HOLD_MS = 200  # still frame after the last element finishes


def ease(p):
    """Android's FastOutSlowIn: cubic-bezier(0.4, 0, 0.2, 1)."""
    p = min(1.0, max(0.0, p))
    lo, hi = 0.0, 1.0
    for _ in range(40):
        s = (lo + hi) / 2
        x = 3 * (1 - s) ** 2 * s * 0.4 + 3 * (1 - s) * s ** 2 * 0.2 + s ** 3
        lo, hi = (s, hi) if x < p else (lo, s)
    s = (lo + hi) / 2
    return 3 * (1 - s) * s ** 2 + s ** 3


def prog(t, delay, dur):
    return ease((t - delay) / dur)


def load_font(path, px):
    for candidate in ([path] if path else []) + FONTS:
        if candidate and os.path.exists(candidate):
            return ImageFont.truetype(candidate, px)
    print("warning: no bold italic font found, using Pillow's default", file=sys.stderr)
    return ImageFont.load_default(px)


def render(t, w, h, font_path, ss=2):
    u = h / 600 * ss  # layout is designed for 1024x600; everything scales with height
    k = 96 * u / 300
    logo_w, logo_h = (877 - 28) * k, 300 * k
    block = (96 + 28 + 26 + 14 + 3) * u
    left, top = (w * ss - logo_w) / 2, (h * ss - block) / 2
    layer = Image.new("RGBA", (w * ss, h * ss), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)

    def poly(color, p, slide, pts):
        d.polygon([(left + (x - 28) * k - slide, top + (y - 30) * k) for x, y in pts], fill=color + (round(255 * p),))

    for i, (color, pts) in enumerate(STRIPES):
        p = prog(t, i * 130, 380)
        poly(color, p, (1 - p) * 60 * k, pts)
    p = prog(t, 480, 300)
    poly((255, 255, 255), p, (1 - p) * 30 * k, LETTER)

    p = prog(t, 850, 450)
    font = load_font(font_path, round(22 * u))
    spacing = 6 * u
    widths = [d.textlength(c, font=font) for c in TITLE]
    x = (w * ss - (sum(widths) + spacing * (len(TITLE) - 1))) / 2
    y = top + (96 + 28) * u
    for c, cw in zip(TITLE, widths):
        d.text((x, y), c, font=font, fill=(255, 255, 255, round(255 * p)))
        x += cw + spacing
    line_w = round(logo_w * p)
    line_top = top + (96 + 28 + 26 + 14) * u
    for i in range(line_w):  # gradient spans the drawn width, like the app's Brush
        f = i / max(1, line_w - 1) * (len(GRADIENT) - 1)
        a, b = GRADIENT[min(int(f), 1)], GRADIENT[min(int(f) + 1, 2)]
        c = tuple(round(a[j] + (b[j] - a[j]) * (f - int(f))) for j in range(3))
        d.line([(left + i, line_top), (left + i, line_top + 3 * u)], fill=c + (255,))

    frame = Image.alpha_composite(Image.new("RGBA", layer.size, (0, 0, 0, 255)), layer)
    return frame.convert("RGB").resize((w, h), Image.LANCZOS)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--size", default="1024x600", help="WIDTHxHEIGHT of the head unit screen")
    ap.add_argument("--fps", type=int, default=30)
    ap.add_argument("--out", default="bootanimation.zip")
    ap.add_argument("--font", help="TTF to use for the title (bold italic looks best)")
    ap.add_argument("--frames-dir", help="also write the frames as PNGs here (for units that want an image sequence)")
    args = ap.parse_args()
    w, h = (int(v) for v in args.size.lower().split("x"))

    end_ms = 850 + 450 + HOLD_MS
    n = round(end_ms / 1000 * args.fps)
    frames = [render(i * 1000 / args.fps, w, h, args.font) for i in range(n)]
    final = render(end_ms, w, h, args.font)

    def png(img):
        buf = BytesIO()
        img.save(buf, "PNG", optimize=True)
        return buf.getvalue()

    # Android requires the entries to be stored, not deflated.
    with zipfile.ZipFile(args.out, "w", zipfile.ZIP_STORED) as z:
        z.writestr("desc.txt", f"{w} {h} {args.fps}\np 1 0 part0\np 0 0 part1\n")
        for i, f in enumerate(frames):
            z.writestr(f"part0/{i:04d}.png", png(f))
        z.writestr("part1/0000.png", png(final))
    if args.frames_dir:
        os.makedirs(args.frames_dir, exist_ok=True)
        for i, f in enumerate(frames + [final]):
            f.save(os.path.join(args.frames_dir, f"{i:04d}.png"))
    print(f"{args.out}: {w}x{h} @ {args.fps} fps, {n} frames + 1 loop frame, {os.path.getsize(args.out) / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
