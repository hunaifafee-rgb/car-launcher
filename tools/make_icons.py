from PIL import Image, ImageDraw
from pathlib import Path

src = Path("/cursor/stores/user/grok-bot/agents/28bd1dc5-20ae-4625-9005-3378b82337bc/assets/786f5fad378cbf357f016b16f4fb3d1efe360cbf5d225fb9292f1ebcbbbc0388.jpg")
res = Path("/workspace/car-launcher/app/src/main/res")
master = Image.open(src).convert("RGBA")

densities = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}

def rounded_mask(size, radius_ratio, circle=False):
    scale = 4
    big = size * scale
    mask = Image.new("L", (big, big), 0)
    draw = ImageDraw.Draw(mask)
    if circle:
        draw.ellipse((0, 0, big - 1, big - 1), fill=255)
    else:
        r = int(round(big * radius_ratio))
        draw.rounded_rectangle((0, 0, big - 1, big - 1), radius=r, fill=255)
    return mask.resize((size, size), Image.Resampling.LANCZOS)

for name, size in densities.items():
    folder = res / f"mipmap-{name}"
    folder.mkdir(parents=True, exist_ok=True)
    base = master.resize((size, size), Image.Resampling.LANCZOS)

    square = base.copy()
    square.putalpha(rounded_mask(size, 0.22, circle=False))
    square.save(folder / "ic_launcher.png", optimize=True)

    rnd = base.copy()
    rnd.putalpha(rounded_mask(size, 0.5, circle=True))
    rnd.save(folder / "ic_launcher_round.png", optimize=True)

nodpi = res / "drawable-nodpi"
nodpi.mkdir(parents=True, exist_ok=True)
adaptive = master.resize((432, 432), Image.Resampling.LANCZOS).convert("RGB")
adaptive.save(nodpi / "ic_launcher_adaptive_full.png", optimize=True)

print("generated")
for p in sorted(res.rglob("ic_launcher*.png")):
    im = Image.open(p)
    print(p.relative_to(res), im.size, im.mode, p.stat().st_size)
