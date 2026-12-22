"""Builds the README banner and the GitHub social preview from a real in-game screenshot, the icon,
and Pixelify Sans (SIL Open Font License, https://github.com/google/fonts/tree/main/ofl/pixelifysans).

    uv run --with pillow python docs/art/banner.py docs/art/fonts/PixelifySans.ttf docs/art
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
SCREENSHOT = ROOT / "docs/screenshots/cave-trail.png"
ICON = ROOT / "src/main/resources/assets/redthread/icon.png"
TITLE = "Red Thread"
TAGLINE_COLOR = (255, 154, 154, 255)
SHADE = (8, 6, 10)


def font(path, size, weight):
    f = ImageFont.truetype(str(path), size)
    f.set_variation_by_name(weight)
    return f


def shade(width, height, scale):
    """Dark on the left for the text, fading out before the trail; also darkens the bottom-left edge."""
    layer = Image.new("RGBA", (width, height))
    px = layer.load()
    bottom = round(90 * scale)
    for x in range(width):
        t = x / width
        side = 250 if t < 0.36 else int(250 * max(0.0, 1 - (t - 0.36) / 0.26))
        for y in range(height):
            low = int(200 * (y - (height - bottom)) / bottom) if y > height - bottom and t < 0.56 else 0
            px[x, y] = (*SHADE, max(side, low))
    return layer


def build(font_path, width, height, crop, scale, tagline, width_cap, out):
    """crop is (left, top, width) in screenshot pixels; the height follows the output's aspect ratio."""
    shot = Image.open(SCREENSHOT).convert("RGB")
    left, top, crop_w = crop
    crop_h = round(crop_w * height / width)
    bg = shot.crop((left, top, left + crop_w, top + crop_h)).resize((width, height), Image.LANCZOS).convert("RGBA")
    bg = Image.alpha_composite(bg, shade(width, height, scale))

    icon_size = round(128 * scale) // 16 * 16
    icon = Image.open(ICON).convert("RGBA").resize((icon_size, icon_size), Image.NEAREST)
    margin = round(56 * scale)
    title_font = font(font_path, round(92 * scale), "Bold")
    tag_font = font(font_path, round(30 * scale), "Medium")

    draw = ImageDraw.Draw(bg)
    title_box = draw.textbbox((0, 0), TITLE, font=title_font)
    tag_boxes = [draw.textbbox((0, 0), line, font=tag_font) for line in tagline]
    text_x = margin + icon_size + round(28 * scale)
    if text_x + max(b[2] for b in [title_box, *tag_boxes]) > width * width_cap:
        return build(font_path, width, height, crop, scale * 0.95, tagline, width_cap, out)

    gap = round(18 * scale)
    line_gap = round(8 * scale)
    tag_h = tag_font.size
    block_h = (title_box[3] - title_box[1]) + gap + len(tagline) * tag_h + (len(tagline) - 1) * line_gap
    # Slightly below centre, clear of the trail running across the upper middle.
    text_y = (height - block_h) // 2 + round(10 * scale)

    bg.alpha_composite(icon, (margin, text_y + (block_h - icon_size) // 2))
    shadow = round(4 * scale)
    tx, ty = text_x - title_box[0], text_y - title_box[1]
    draw.text((tx + shadow, ty + shadow), TITLE, font=title_font, fill=(0, 0, 0, 200))
    draw.text((tx, ty), TITLE, font=title_font, fill=(255, 255, 255, 255))
    y = text_y + (title_box[3] - title_box[1]) + gap
    for line, box in zip(tagline, tag_boxes):
        draw.text((text_x + shadow // 2, y - box[1] + shadow // 2), line, font=tag_font, fill=(0, 0, 0, 200))
        draw.text((text_x, y - box[1]), line, font=tag_font, fill=TAGLINE_COLOR)
        y += tag_h + line_gap
    bg.convert("RGB").save(out)


if __name__ == "__main__":
    font_path, out_dir = Path(sys.argv[1]), Path(sys.argv[2])
    # The trail and its labels sit right of centre in the screenshot; keep them clear of the text.
    build(font_path, 1280, 400, (0, 315, 1300), 1.0,
          ["Unlimited breadcrumbs for Minecraft 26.4.1"], 0.6, out_dir / "banner.png")
    build(font_path, 1280, 640, (0, 230, 1100), 1.15,
          ["Unlimited breadcrumbs", "for Minecraft 26.4.1"], 0.61, out_dir / "social-preview.png")
