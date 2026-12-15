#!/usr/bin/env python3
"""从品牌母版生成 XR 的 Android App 图标。

母版 assets/branding/app_icon.png 中 R 主体只占画布约 43%。
本脚本裁出主体，按较小占比重新铺到画布（约 44%），再生成各密度 launcher 图标。
"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
MASTER = ROOT / "assets" / "branding" / "app_icon.png"
ANDROID = ROOT / "assets" / "android"


def content_bbox(im: Image.Image):
    """找出非白主体的边界框。"""
    w, h = im.size
    px = im.load()
    minx, miny, maxx, maxy = w, h, 0, 0
    for y in range(0, h, 2):
        for x in range(0, w, 2):
            r, g, b, a = px[x, y]
            if a > 30 and (r < 235 or g < 235 or b < 235):
                minx = min(minx, x); maxx = max(maxx, x)
                miny = min(miny, y); maxy = max(maxy, y)
    return minx, miny, maxx, maxy


def enlarged_master(im: Image.Image, fill_ratio: float = 0.44, pad_ratio: float = 0.06) -> Image.Image:
    """裁出主体，按 fill_ratio 放大铺到原尺寸白底画布，保留 pad_ratio 安全边距。"""
    w, h = im.size
    bx0, by0, bx1, by1 = content_bbox(im)
    crop = im.crop((bx0, by0, bx1, by1))
    cw, ch = crop.size

    # 目标尺寸：原画布的 fill_ratio（约为此前 86% 的一半）
    target = int(w * fill_ratio)
    scale = min(target / cw, target / ch)
    nw, nh = int(cw * scale), int(ch * scale)
    crop = crop.resize((nw, nh), Image.LANCZOS)

    canvas = Image.new("RGBA", (w, h), (255, 255, 255, 255))
    ox, oy = (w - nw) // 2, (h - nh) // 2
    if im.mode == "RGBA":
        canvas.alpha_composite(crop, (ox, oy))
    else:
        canvas.paste(crop, (ox, oy))
    return canvas.convert("RGB")


def save_png(src: Image.Image, out: Path, size: int):
    out.parent.mkdir(parents=True, exist_ok=True)
    img = src.resize((size, size), Image.LANCZOS) if src.size != (size, size) else src
    img.save(out, "PNG", optimize=True)
    print(f"  {out.relative_to(ROOT)}  {size}x{size}")


def main():
    master = Image.open(MASTER).convert("RGBA")
    w, h = master.size
    bx = content_bbox(master)
    print(f"母版 {w}x{h}；主体 bbox={bx} 占比 {((bx[2]-bx[0])/w):.0%}x{((bx[3]-bx[1])/h):.0%}")
    big = enlarged_master(master)
    bx2 = content_bbox(big.convert("RGBA"))
    print(f"调整后主体占比 {((bx2[2]-bx2[0])/w):.0%}x{((bx2[3]-bx2[1])/h):.0%}")

    # 保存放大后的母版供复用
    (ROOT / "assets" / "branding" / "app_icon_enlarged.png").parent.mkdir(parents=True, exist_ok=True)
    big.save(ROOT / "assets" / "branding" / "app_icon_enlarged.png", "PNG", optimize=True)

    densities = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }
    print("Android launcher icons:")
    for folder, size in densities.items():
        save_png(big, ANDROID / folder / "ic_launcher.png", size)
        save_png(big, ANDROID / folder / "ic_launcher_round.png", size)

    # adaptive 前景：主体放进安全区，避免前景过大
    fg_size = 432
    inner = int(fg_size * 0.42)
    fg = big.resize((inner, inner), Image.LANCZOS)
    fg_canvas = Image.new("RGBA", (fg_size, fg_size), (255, 255, 255, 0))
    off = (fg_size - inner) // 2
    fg_canvas.paste(fg, (off, off))
    (ANDROID / "mipmap-xxxhdpi").mkdir(parents=True, exist_ok=True)
    fg_canvas.save(ANDROID / "mipmap-xxxhdpi" / "ic_launcher_foreground.png", "PNG", optimize=True)
    print(f"  adaptive foreground {fg_size}x{fg_size}, inner {inner}x{inner}")


if __name__ == "__main__":
    main()
