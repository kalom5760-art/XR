from PIL import Image, ImageChops
im = Image.open(r"D:\Users\59507\Desktop\项目\XR\assets\branding\app_icon.png").convert("RGBA")
# 背景是白色不透明；找与白色差异明显的像素边界
w, h = im.size
px = im.load()
minx, miny, maxx, maxy = w, h, 0, 0
for y in range(0, h, 2):
    for x in range(0, w, 2):
        r, g, b, a = px[x, y]
        # 非白（R 黑、橙、青）且非接近白
        if a > 30 and (r < 235 or g < 235 or b < 235):
            minx = min(minx, x); maxx = max(maxx, x)
            miny = min(miny, y); maxy = max(maxy, y)
print(f"size={w}x{h}")
print(f"content bbox=({minx},{miny})-({maxx},{maxy}) w={maxx-minx} h={maxy-miny}")
print(f"ratio w={(maxx-minx)/w:.3f} h={(maxy-miny)/h:.3f}")
