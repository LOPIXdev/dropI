"""Derive transparent DropI brand variants from the supplied logo.

Run from the repository root:  python brand/build_brand_assets.py
The original JPEG is never modified. Alpha is recovered by unmixing each pixel
against the flat ivory background and the known ink colour, so antialiasing and
the interior negative space of the mark are preserved. The lighter central node is
handled in its own region because it is a second ink colour.
"""
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent
SRC = ROOT / 'source' / 'dropi-logo-original.jpeg'
OUT = ROOT / 'variants'
OUT.mkdir(exist_ok=True)

BG = np.array([246.0, 245.0, 240.0])      # sampled flat paper colour of the source
INK = np.array([28.0, 55.0, 36.0])        # outer ring / wordmark ink  (#1C3724)
NODE = np.array([58.0, 94.0, 68.0])       # central node               (#3A5E44)
NODE_CENTER = (1023, 951)                 # x, y in the 2048 px source
NODE_RADIUS = 50

# Brand colours used for monochrome variants and icons.
FOREST = (25, 56, 36)
IVORY = (245, 243, 235)

px = np.asarray(Image.open(SRC).convert('RGB')).astype(np.float64)
h, w, _ = px.shape

def coverage(model):
    d = BG - model
    t = ((BG - px) @ d) / (d @ d)
    return np.clip(t, 0, 1)

a_ink = coverage(INK)
a_node = coverage(NODE)
yy, xx = np.mgrid[0:h, 0:w]
in_node = (xx - NODE_CENTER[0]) ** 2 + (yy - NODE_CENTER[1]) ** 2 <= (NODE_RADIUS + 3) ** 2
alpha = np.where(in_node, a_node, a_ink)
# Remove JPEG ringing without eroding real antialiasing: snap only pixels whose
# whole 5x5 neighbourhood agrees (solid ink interior or empty paper), keep edge pixels.
def neighbourhood(a, fn, r=2):
    padded = np.pad(a, r, mode='edge')
    stack = [padded[dy:dy + a.shape[0], dx:dx + a.shape[1]] for dy in range(2 * r + 1) for dx in range(2 * r + 1)]
    return fn(np.stack(stack), axis=0)

lo = neighbourhood(alpha, np.min)
hi = neighbourhood(alpha, np.max)
alpha = np.where(hi < 0.5, 0.0, alpha)
alpha = np.where(lo > 0.85, 1.0, alpha)
alpha = np.where(alpha < 0.02, 0.0, alpha)
inner = (xx - NODE_CENTER[0]) ** 2 + (yy - NODE_CENTER[1]) ** 2 <= (NODE_RADIUS - 2) ** 2
alpha = np.where(inner, 1.0, alpha)

safe = np.maximum(alpha, 1e-6)[..., None]
colour = np.clip((px - BG * (1 - alpha[..., None])) / safe, 0, 255)
colour = np.where(in_node[..., None], colour, INK)
colour = np.where((alpha[..., None] == 0), INK, colour)
rgba = np.dstack([colour, alpha * 255]).round().astype(np.uint8)
full = Image.fromarray(rgba, 'RGBA')

def crop(box, pad):
    x0, y0, x1, y1 = box
    return full.crop((x0 - pad, y0 - pad, x1 + pad, y1 + pad))

mark = crop((714, 380, 1333, 1289), 24)
wordmark = crop((597, 1366, 1450, 1688), 24)
logo = crop((597, 380, 1450, 1894), 40)

def mono(img, rgb):
    a = np.asarray(img)[..., 3]
    out = np.zeros((*a.shape, 4), np.uint8)
    out[..., :3] = rgb
    out[..., 3] = a
    return Image.fromarray(out, 'RGBA')

def fit_height(img, height):
    return img.resize((round(img.width * height / img.height), height), Image.LANCZOS)

def fit_width(img, width):
    return img.resize((width, round(img.height * width / img.width)), Image.LANCZOS)

def lockup(m, wm):
    mh = 480
    m = fit_height(m, mh)
    # Cap-height of the "D" is ~72 % of the trimmed wordmark; match it to ~40 % of the mark.
    wm = fit_height(wm, round(mh * 0.58))
    gap = round(mh * 0.1)
    canvas = Image.new('RGBA', (m.width + gap + wm.width, mh), (0, 0, 0, 0))
    canvas.alpha_composite(m, (0, 0))
    canvas.alpha_composite(wm, (m.width + gap, (mh - wm.height) // 2))
    return canvas

def save(img, name):
    img.save(OUT / name, optimize=True)
    print(f'{name:36s} {img.width}x{img.height}')

# Full-resolution masters.
save(logo, 'dropi-logo-full.png')
save(mark, 'dropi-mark.png')
save(wordmark, 'dropi-wordmark.png')
save(lockup(mark, wordmark), 'dropi-lockup-horizontal.png')
# Monochrome variants for dark and light backgrounds.
for tag, rgb in (('forest', FOREST), ('ivory', IVORY)):
    save(mono(mark, rgb), f'dropi-mark-{tag}.png')
    save(mono(wordmark, rgb), f'dropi-wordmark-{tag}.png')
    save(mono(lockup(mark, wordmark), rgb), f'dropi-lockup-{tag}.png')

# Web delivery sizes (kept small; these are cached by the offline shell).
WEB = ROOT.parent / 'web' / 'public'
fit_height(mark, 320).save(WEB / 'dropi-mark.png', optimize=True)
fit_height(lockup(mark, wordmark), 120).save(WEB / 'dropi-lockup.png', optimize=True)
fit_height(mono(lockup(mark, wordmark), IVORY), 120).save(WEB / 'dropi-lockup-ivory.png', optimize=True)

# App icons: ivory teardrop on deep forest, full bleed. The maskable icon keeps the
# mark inside the central 60 % safe zone; "any" icons let the mark be larger.
def icon(size, mark_ratio, bg=FOREST, fg=IVORY):
    canvas = Image.new('RGBA', (size, size), bg + (255,))
    m = mono(mark, fg)
    m = fit_height(m, round(size * mark_ratio))
    canvas.alpha_composite(m, ((size - m.width) // 2, (size - m.height) // 2 - round(size * 0.005)))
    return canvas

for name, size, ratio in (('icon-512.png', 512, 0.66), ('icon-192.png', 192, 0.66), ('icon-maskable-512.png', 512, 0.5),
                          ('apple-touch-icon.png', 180, 0.62)):
    icon(size, ratio).convert('RGB').save(WEB / name, optimize=True)
    print('web/public/' + name)
# Tiny favicons: the mark alone on transparent so it sits on any tab colour.
for size in (32, 48):
    fit_height(mark, size).save(WEB / f'favicon-{size}.png', optimize=True)
    print(f'web/public/favicon-{size}.png')
# Master icon for native launchers.
icon(1024, 0.62).convert('RGB').save(OUT / 'dropi-app-icon-1024.png', optimize=True)
icon(1024, 0.46).convert('RGB').save(OUT / 'dropi-app-icon-maskable-1024.png', optimize=True)
# Foreground-only layer for adaptive launcher icons (transparent, mark within the 66 % safe zone).
fg = Image.new('RGBA', (1024, 1024), (0, 0, 0, 0))
m = fit_height(mono(mark, IVORY), round(1024 * 0.46))
fg.alpha_composite(m, ((1024 - m.width) // 2, (1024 - m.height) // 2))
fg.save(OUT / 'dropi-adaptive-foreground-1024.png', optimize=True)
print('done')

# ---- Native launcher icons and in-app marks (Android phone and Wear OS) ----
ANDROID = ROOT.parent / 'android'
for module in ('mobile', 'wear'):
    res = ANDROID / module / 'src' / 'main' / 'res'
    (res / 'drawable-nodpi').mkdir(parents=True, exist_ok=True)
    (res / 'mipmap-anydpi-v26').mkdir(parents=True, exist_ok=True)
    (res / 'values').mkdir(parents=True, exist_ok=True)
    # Adaptive foreground: 432 px (108 dp @ 4x); the mark sits inside the 66 % safe zone.
    fg = Image.open(OUT / 'dropi-adaptive-foreground-1024.png').resize((432, 432), Image.LANCZOS)
    fg.save(res / 'drawable-nodpi' / 'ic_launcher_foreground.png', optimize=True)
    fit_height(mark, 192).save(res / 'drawable-nodpi' / 'dropi_mark.png', optimize=True)
    fit_height(mono(mark, IVORY), 192).save(res / 'drawable-nodpi' / 'dropi_mark_ivory.png', optimize=True)
    (res / 'values' / 'dropi_colors.xml').write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
        '    <color name="dropi_forest">#FF193824</color>\n'
        '    <color name="dropi_ivory">#FFF5F3EB</color>\n</resources>\n')
    (res / 'mipmap-anydpi-v26' / 'ic_launcher.xml').write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@color/dropi_forest" />\n'
        '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
        '    <monochrome android:drawable="@drawable/ic_launcher_foreground" />\n'
        '</adaptive-icon>\n')
    print('native resources:', module)
