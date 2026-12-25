from PIL import Image, ImageDraw
from pathlib import Path

src = Path("/cursor/stores/user/grok-bot/agents/28bd1dc5-20ae-4625-9005-3378b82337bc/assets/dfd8d1536242e02588ea02781fe2cbc135c003762a6d870356b98c7a2d6d94e3.jpg")
res = Path("/workspace/car-launcher/app/src/main/res")
master = Image.open(src).convert("RGBA")
w, h = master.size

def center_crop(img: Image.Image, keep_ratio: float) -> Image.Image:
    side = int(round(min(img.size) * keep_ratio))
    left = (img.width - side) // 2
    top = (img.height - side) // 2
    return img.crop((left, top, left + side, top + side))

def rounded_mask(size: int, radius_ratio: float, circle: bool = False) -> Image.Image:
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

# Legacy mipmaps: central 74% crop so glowing arc + glass arrow fills ~62% crisply
legacy_master = center_crop(master, 0.74)

densities = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}

for name, size in densities.items():
    folder = res / f"mipmap-{name}"
    folder.mkdir(parents=True, exist_ok=True)
    base = legacy_master.resize((size, size), Image.Resampling.LANCZOS)

    square = base.copy()
    square.putalpha(rounded_mask(size, 0.22, circle=False))
    square.save(folder / "ic_launcher.png", optimize=True)

    rnd = base.copy()
    rnd.putalpha(rounded_mask(size, 0.5, circle=True))
    rnd.save(folder / "ic_launcher_round.png", optimize=True)

# Adaptive icon (108dp canvas, 72dp / 66.7% safe zone):
# Central 86% crop places the glowing arc (~53% of canvas) safely inside circles/squircles/rounded squares
adaptive_master = center_crop(master, 0.86)
nodpi = res / "drawable-nodpi"
nodpi.mkdir(parents=True, exist_ok=True)
adaptive = adaptive_master.resize((432, 432), Image.Resampling.LANCZOS).convert("RGB")
adaptive.save(nodpi / "ic_launcher_adaptive_full.png", optimize=True)

print("generated icons from", src.name)
for p in sorted(res.rglob("ic_launcher*.png")):
    im = Image.open(p)
    print(p.relative_to(res), im.size, im.mode, p.stat().st_size)
