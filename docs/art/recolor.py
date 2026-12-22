"""Builds the Red Thread icon: vanilla Minecraft's string item texture, recolored red with its
shading kept, then scaled up with nearest-neighbor.

The texture is Mojang's and is not stored in this repo; it is read from your own game jar.

    uv run --with pillow python docs/art/recolor.py \
        ~/.gradle/caches/fabric-loom/26.4.1/minecraft-client.jar \
        src/main/resources/assets/redthread/icon.png 128
"""
import io
import sys
import zipfile

from PIL import Image

TEXTURE = "assets/minecraft/textures/item/string.png"


def load(path):
    if path.endswith(".jar"):
        with zipfile.ZipFile(path) as jar:
            return Image.open(io.BytesIO(jar.read(TEXTURE))).convert("RGBA")
    return Image.open(path).convert("RGBA")


def recolor(src):
    out = Image.new("RGBA", src.size)
    for y in range(src.height):
        for x in range(src.width):
            r, g, b, a = src.getpixel((x, y))
            if a == 0:
                continue
            light = (r + g + b) / 3 / 255
            # Light pixels become bright red and dark ones deep red, so the shading survives.
            out.putpixel((x, y), (int(110 + 145 * light), int(10 + 40 * light), int(20 + 40 * light), a))
    return out


if __name__ == "__main__":
    source, target, size = sys.argv[1], sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else 128
    recolor(load(source)).resize((size, size), Image.NEAREST).save(target)
