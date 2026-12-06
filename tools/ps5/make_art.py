"""Builds the PS5 theme's art pack: app/src/main/assets/ps5/art/<package>/{tile.png, logo.png, bg.jpg, desc.txt}.

For each app pinned below:
  tile.png  the app's own icon, from its Google Play listing
  logo.png  its wordmark from Wikimedia Commons, recoloured where it would vanish on a dark backdrop
  bg.jpg    a backdrop in the brand's colours: its mark as a huge cropped supergraphic, lit from the upper
            right and kept dark on the left and bottom, where the home's text and tiles sit
  desc.txt  one line about it, under the logo

Apps without a Commons wordmark get no logo.png, and the home sets their name in its place.
Usage: make_art.py <download cache dir> [package ...]   (all apps when none are named)
"""
import os
import re
import sys
import time
import urllib.parse
import urllib.request

import numpy as np
from PIL import Image, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "app/src/main/assets/ps5/art")
UA = {"User-Agent": "game-console-home-art-tool/1.0"}
W, H = 1920, 1080
# the home draws tiles at up to 168 px and logos in a 720 x 190 box, in a 1080p layout; a little over for 4K
TILE, LOGO_W, LOGO_H = 336, 1080, 285


def app(pkg, desc, logo=None, logo_mode="keep", mark="icon", accents=None, mark_size=1500):
    """logo_mode: keep, lift (dark greys turn white) or white. mark: what the supergraphic is cut from:
    icon (whatever differs from the icon's background), light (the icon's white glyph) or logo."""
    return dict(pkg=pkg, desc=desc, logo=logo, logo_mode=logo_mode, mark=mark, accents=accents, mark_size=mark_size)


APPS = [
    app("air.com.vudu.air.DownloaderTablet", "Rent or buy new movies, and watch the ones you own.",
        "Fandango at Home logo (horizontal).svg", "white"),
    app("com.amazon.amazonvideo.livingroom", "Movies, series and live sport with Prime.",
        "Prime Video logo (2024).svg", "white", "light", mark_size=2600),
    app("com.apple.atve.sony.appletv", "Apple Originals, plus the channels you subscribe to.",
        "Apple TV logo.svg", "white", "light", ["#8a8f9c", "#5b6170", "#b0b4be"]),
    app("com.cbs.ott", "Live TV, sport, and Paramount's films and series.",
        "Paramount Plus.svg", "white", "light"),
    app("com.disney.disneyplus", "Disney, Pixar, Marvel, Star Wars and National Geographic.",
        "Disney+ 2024.svg", "white", "logo", ["#1a8f9e", "#0d3c63", "#29c4c9"], 1900),
    app("com.espn.score_center", "Live games, scores and highlights.", "ESPN wordmark.svg"),
    app("com.google.android.music", "Songs, albums, playlists and music videos.",
        "YouTube Music 2024.svg", "lift"),
    app("com.google.android.play.games", "Your Android games, achievements and friends."),
    app("com.google.android.videos", "Your movies and shows, and where to watch them.",
        "Google TV logo.svg", "lift", accents=["#3d6fe0", "#e8453c", "#f9bb2d"]),
    app("com.google.android.youtube.tv", "Videos, channels and live streams.", "YouTube Logo 2017.svg", "lift"),
    app("com.hulu.livingroomplus", "Current episodes, Hulu Originals and live TV.", "Hulu logo (2018).svg", mark_size=2900),
    app("com.moviesanywhere.goo", "Your digital movies from every store, in one library.", mark="light"),
    app("com.nbaimd.gametime.nba2011", "Live games and highlights from around the league.",
        "National Basketball Association logo 2017-present.svg", accents=["#1d428a", "#c8102e", "#3a6bd1"]),
    app("com.nbcsports.apps.tv", "Live sport and coverage from NBC.", "NBC Sports 2023.svg"),
    app("com.peacocktv.peacockandroid", "NBC shows, movies, live sport and news.",
        "NBCUniversal Peacock Logo (2026).svg", "lift", "light", ["#6a3fd1", "#1f8bea", "#f2a20c"]),
    app("com.playstation.remoteplay.tv", "Play your PlayStation from another screen.", mark="light"),
    app("com.wbd.stream", "HBO, Warner Bros. films, and more.", "HBO Max 2025.svg", "lift", "light",
        ["#2b3fd6", "#5a2fc2", "#1b6fe0"]),
    app("com.collegehumor.chdropout", "Comedy series, from Dimension 20 to Game Changer.", mark="icon"),
    app("io.klebo.iphoto", "Your photos, on the big screen."),
    app("org.videolan.vlc", "Plays your own videos and music, in any format.", mark_size=1050),
]


# ---------------------------------------------------------------- downloading

def fetch(url, path):
    for attempt in range(5):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
                data = r.read()
            with open(path, "wb") as f:
                f.write(data)
            time.sleep(2)
            return
        except urllib.error.HTTPError as e:
            if e.code != 429 or attempt == 4:
                raise
            time.sleep(15 * (attempt + 1))


def icon_path(cache, pkg):
    path = os.path.join(cache, "icons", pkg + ".png")
    if not os.path.exists(path):
        page = urllib.request.urlopen(urllib.request.Request(
            "https://play.google.com/store/apps/details?hl=en_US&id=" + pkg, headers=UA), timeout=60).read().decode()
        url = re.search(r'<meta property="og:image" content="([^"]+)"', page).group(1)
        fetch(re.sub(r"=s\d+.*$", "", url) + "=s512", path)
    return path


def logo_path(cache, pkg, name):
    path = os.path.join(cache, "logos", pkg + ".png")
    if not os.path.exists(path):
        fetch("https://commons.wikimedia.org/wiki/Special:FilePath/" + urllib.parse.quote(name) + "?width=1280", path)
    return path


# ---------------------------------------------------------------- making

def logo(src, mode):
    im = np.asarray(Image.open(src).convert("RGBA")).astype(float)
    rgb = im[..., :3]
    if mode == "white":
        rgb[:] = 255
    elif mode == "lift":
        neutral = (rgb.max(-1) - rgb.min(-1)) < 40
        rgb[neutral & (rgb.mean(-1) < 160)] = 255
    out = Image.fromarray(im.astype(np.uint8))
    out = out.crop(out.getbbox())
    out.thumbnail((LOGO_W, LOGO_H), Image.LANCZOS)
    return out


def hex_rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], float)


def kmeans(a, k):
    c = a[np.random.default_rng(1).choice(len(a), k, replace=False)]
    for _ in range(20):
        lab = ((a[:, None] - c[None]) ** 2).sum(-1).argmin(1)
        c = np.array([a[lab == i].mean(0) if (lab == i).any() else c[i] for i in range(k)])
    return c, np.bincount(lab, minlength=k)


def accents(icon):
    """The icon's vivid colours, most used first."""
    c, n = kmeans(np.asarray(icon.resize((64, 64))).reshape(-1, 3).astype(float), 5)
    sat = c.max(1) - c.min(1)
    vivid = [c[i] for i in np.argsort(-(n * (sat + 15))) if sat[i] > 45]
    return vivid or [np.array([140, 140, 150.0])]


def shape(src, mode):
    """The mark, as RGBA cut out of its source and cropped to it."""
    im = np.asarray(src.convert("RGBA").resize((1024, round(1024 * src.height / src.width)), Image.LANCZOS)).astype(float)
    if mode == "light":
        a = np.clip((im[..., :3].min(-1) - 170) / 50, 0, 1)
    elif mode == "logo":
        a = np.ones(im.shape[:2])
    else:
        edge = np.concatenate([im[:24].reshape(-1, 4), im[-24:].reshape(-1, 4),
                               im[:, :24].reshape(-1, 4), im[:, -24:].reshape(-1, 4)])
        bg = np.median(edge[:, :3], 0)
        a = np.clip((np.sqrt(((im[..., :3] - bg) ** 2).sum(-1)) - 40) / 60, 0, 1)
    im[..., 3] *= a
    m = Image.fromarray(im.astype(np.uint8))
    return m.crop(m.getbbox())


def backdrop(mark, colours, size):
    key = colours[0]
    y, x = np.mgrid[0:H, 0:W].astype(float)
    img = np.ones((H, W, 3)) * (key * 0.10 + 6)
    # broad light from the upper right in the key colour, the others lower right and top centre
    for cx, cy, r, f, c in [(1500, 300, 900, 0.42, key), (1900, 1000, 700, 0.30, colours[1 % len(colours)]),
                            (900, -100, 600, 0.18, colours[2 % len(colours)])]:
        img += np.exp(-((x - cx) ** 2 + (y - cy) ** 2) / (r * r))[..., None] * c * f
    s = size / max(mark.size)
    mm = mark.resize((round(mark.width * s), round(mark.height * s)), Image.LANCZOS)
    layer = Image.new("RGBA", (W, H))
    layer.paste(mm, (W - round(mm.width * 0.78), round(H * 0.47 - mm.height / 2)), mm)
    la = np.asarray(layer, float)
    a = la[..., 3:] / 255
    light = np.clip(1.15 - 0.55 * np.hypot(x - 1350, y - 250) / 1200, 0.35, 1)[..., None]
    img = img * (1 - a * 0.3) + (la[..., :3] * 0.5 + key * 0.5) * a * 0.3 * light
    img += key * np.asarray(layer.getchannel("A").filter(ImageFilter.GaussianBlur(40)), float)[..., None] / 255 * 0.1
    vignette = np.clip(1 - 0.45 * ((x - 1500) / 1500) ** 2 - 0.45 * ((y - 420) / 850) ** 2, 0.3, 1)[..., None]
    img = img * vignette + np.random.default_rng(2).normal(0, 2.5, img.shape)  # grain, against banding
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))


def build(cache, a):
    pkg = a["pkg"]
    out = os.path.join(OUT, pkg)
    os.makedirs(out, exist_ok=True)
    icon = Image.open(icon_path(cache, pkg)).convert("RGB")
    icon.resize((TILE, TILE), Image.LANCZOS).save(os.path.join(out, "tile.png"), optimize=True)
    logo_src = logo_path(cache, pkg, a["logo"]) if a["logo"] else None
    if logo_src:
        logo(logo_src, a["logo_mode"]).save(os.path.join(out, "logo.png"), optimize=True)
    mark = shape(Image.open(logo_src) if a["mark"] == "logo" else icon, a["mark"])
    colours = [hex_rgb(h) for h in a["accents"]] if a["accents"] else accents(icon)
    backdrop(mark, colours, a["mark_size"]).save(os.path.join(out, "bg.jpg"), quality=86, optimize=True)
    with open(os.path.join(out, "desc.txt"), "w") as f:
        f.write(a["desc"] + "\n")
    print("made", pkg)


def main(cache, only):
    for d in ("icons", "logos"):
        os.makedirs(os.path.join(cache, d), exist_ok=True)
    for a in APPS:
        if not only or a["pkg"] in only:
            build(cache, a)


if __name__ == "__main__":
    main(sys.argv[1], set(sys.argv[2:]))
