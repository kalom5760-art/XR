#!/usr/bin/env python3
"""从品牌母版生成 XR 各平台 App 图标。母版：assets/branding/app_icon.png (2048x2048)"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
MASTER = ROOT / "assets" / "branding" / "app_icon.png"
ANDROID = ROOT / "assets" / "android"
IOS = ROOT / "assets" / "ios" / "AppIcon.appiconset"


def save_png(src: Image.Image, out: Path, size: int):
    out.parent.mkdir(parents=True, exist_ok=True)
    img = src.resize((size, size), Image.LANCZOS) if src.size != (size, size) else src
    img.save(out, "PNG", optimize=True)
    print(f"  {out.relative_to(ROOT)}  {size}x{size}")


def main():
    master = Image.open(MASTER).convert("RGBA")
    print(f"母版: {MASTER.name} {master.size}")

    # Android 传统 launcher icon（mdpi 基准 48dp）
    android_densities = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }
    print("Android launcher icons:")
    for folder, size in android_densities.items():
        save_png(master, ANDROID / folder / "ic_launcher.png", size)
        save_png(master, ANDROID / folder / "ic_launcher_round.png", size)

    # Android adaptive icon 前景（108dp，安全区 66dp 居中 → 母版缩放留边）
    fg_size = 432
    fg = master.resize((int(fg_size * 0.62), int(fg_size * 0.62)), Image.LANCZOS)
    fg_canvas = Image.new("RGBA", (fg_size, fg_size), (255, 255, 255, 0))
    off = (fg_size - fg.width) // 2
    fg_canvas.alpha_composite(fg, (off, off))
    (ANDROID / "mipmap-xxxhdpi").mkdir(parents=True, exist_ok=True)
    fg_canvas.save(ANDROID / "mipmap-xxxhdpi" / "ic_launcher_foreground.png", "PNG", optimize=True)
    print(f"  assets/android/mipmap-xxxhdpi/ic_launcher_foreground.png  {fg_size}x{fg_size}")

    # iOS AppIcon：通用 iOS + iPad + iPhone 全套
    ios_sizes = [
        ("Icon-20@2x.png", 40), ("Icon-20@3x.png", 60),
        ("Icon-29@2x.png", 58), ("Icon-29@3x.png", 87),
        ("Icon-40@2x.png", 80), ("Icon-40@3x.png", 120),
        ("Icon-60@2x.png", 120), ("Icon-60@3x.png", 180),
        ("Icon-76@2x.png", 152), ("Icon-83.5@2x.png", 167),
        ("Icon-1024.png", 1024),
    ]
    print("iOS AppIcon:")
    for name, size in ios_sizes:
        save_png(master, IOS / name, size)

    # Contents.json
    entries = []

    def entry(idiom, size, scale, filename=None):
        d = {"idiom": idiom, "size": size, "scale": scale}
        if filename:
            d["filename"] = filename
        entries.append(d)

    entry("20", "20x20", "2x", "Icon-20@2x.png")
    entry("20", "20x20", "3x", "Icon-20@3x.png")
    entry("29", "29x29", "2x", "Icon-29@2x.png")
    entry("29", "29x29", "3x", "Icon-29@3x.png")
    entry("40", "40x40", "2x", "Icon-40@2x.png")
    entry("40", "40x40", "3x", "Icon-40@3x.png")
    entry("60", "60x60", "2x", "Icon-60@2x.png")
    entry("60", "60x60", "3x", "Icon-60@3x.png")
    entry("76", "76x76", "2x", "Icon-76@2x.png")
    entry("83.5", "83.5x83.5", "2x", "Icon-83.5@2x.png")
    entry("universal", "1024x1024", "1x", "Icon-1024.png")
    import json
    contents = {"images": entries, "info": {"author": "xcode", "version": 1}}
    (IOS / "Contents.json").write_text(json.dumps(contents, indent=2) + "\n", encoding="utf-8")
    print(f"  {IOS.relative_to(ROOT)}/Contents.json")


if __name__ == "__main__":
    main()
