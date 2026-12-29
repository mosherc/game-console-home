#!/usr/bin/env python3
"""
Builds the Nintendo 64 (Super Mario 64) theme's 3D models, collision binary, and audio assets.
- Copies and strips Nostalgia64 GLB models (keeping only the animations used by Mario and Toad).
- Bakes Peach's Castle 1F collision triangles from n64decomp/sm64 into assets/n64/castle_col.bin.
- Fetches SM64 music and sound effects from Archive.org and converts them with macOS afconvert.
"""
import json
import math
import os
import re
import shutil
import struct
import subprocess
import urllib.parse
import urllib.request
import wave

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "n64")
RAW_DIR = os.path.join(ROOT, "app", "src", "main", "res", "raw")
CACHE_DIR = os.environ.get("N64_CACHE", os.path.expanduser("~/Desktop/xmb-refs/n64"))

os.makedirs(ASSETS_DIR, exist_ok=True)
os.makedirs(RAW_DIR, exist_ok=True)
os.makedirs(CACHE_DIR, exist_ok=True)


def fetch(url, dest):
    if os.path.exists(dest) and os.path.getsize(dest) > 0:
        return dest
    print(f"Downloading {url} -> {os.path.basename(dest)}")
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(req, timeout=60) as r, open(dest, "wb") as f:
        shutil.copyfileobj(r, f)
    return dest


def strip_glb_animations(src_path, dst_path, keep_substrings):
    """
    Rebuilds a GLB keeping only animations whose names match keep_substrings,
    repacking only referenced bufferViews and accessors so the output GLB is tiny.
    """
    with open(src_path, "rb") as f:
        data = f.read()
    magic, ver, _ = struct.unpack_from("<III", data, 0)
    assert magic == 0x46546C67
    clen, ctype = struct.unpack_from("<II", data, 12)
    assert ctype == 0x4E4F534A
    j = json.loads(data[20 : 20 + clen].decode("utf-8"))
    bin_off = 20 + clen + 8
    bin_data = data[bin_off:]

    # Filter animations
    kept_anims = []
    for sub, short_name in keep_substrings:
        for a in j.get("animations", []):
            if sub.lower() in a.get("name", "").lower():
                a_copy = json.loads(json.dumps(a))
                a_copy["name"] = short_name
                kept_anims.append(a_copy)
                break
    j["animations"] = kept_anims

    # Collect all referenced accessor indices and image bufferView indices
    used_accessors = set()
    for m in j.get("meshes", []):
        for p in m.get("primitives", []):
            if "indices" in p:
                used_accessors.add(p["indices"])
            for acc in p.get("attributes", {}).values():
                used_accessors.add(acc)
    for sk in j.get("skins", []):
        if "inverseBindMatrices" in sk:
            used_accessors.add(sk["inverseBindMatrices"])
    for a in j.get("animations", []):
        for s in a.get("samplers", []):
            used_accessors.add(s["input"])
            used_accessors.add(s["output"])

    old_accessors = j.get("accessors", [])
    old_bvs = j.get("bufferViews", [])
    old_images = j.get("images", [])

    used_bvs = set()
    for ai in used_accessors:
        if "bufferView" in old_accessors[ai]:
            used_bvs.add(old_accessors[ai]["bufferView"])
    for img in old_images:
        if "bufferView" in img:
            used_bvs.add(img["bufferView"])

    # Remap bufferViews and rebuild binary buffer
    bv_map = {}
    new_bvs = []
    new_bin = bytearray()
    for old_i in sorted(used_bvs):
        bv = dict(old_bvs[old_i])
        off = bv.get("byteOffset", 0)
        length = bv["byteLength"]
        # 4-byte align
        while len(new_bin) % 4 != 0:
            new_bin.append(0)
        bv["byteOffset"] = len(new_bin)
        bv["buffer"] = 0
        new_bin.extend(bin_data[off : off + length])
        bv_map[old_i] = len(new_bvs)
        new_bvs.append(bv)

    while len(new_bin) % 4 != 0:
        new_bin.append(0)

    # Remap accessors
    acc_map = {}
    new_accessors = []
    for old_i in sorted(used_accessors):
        acc = dict(old_accessors[old_i])
        if "bufferView" in acc:
            acc["bufferView"] = bv_map[acc["bufferView"]]
        acc_map[old_i] = len(new_accessors)
        new_accessors.append(acc)

    # Patch references
    for m in j.get("meshes", []):
        for p in m.get("primitives", []):
            if "indices" in p:
                p["indices"] = acc_map[p["indices"]]
            for k in list(p.get("attributes", {}).keys()):
                p["attributes"][k] = acc_map[p["attributes"][k]]
    for sk in j.get("skins", []):
        if "inverseBindMatrices" in sk:
            sk["inverseBindMatrices"] = acc_map[sk["inverseBindMatrices"]]
    for a in j.get("animations", []):
        for s in a.get("samplers", []):
            s["input"] = acc_map[s["input"]]
            s["output"] = acc_map[s["output"]]
    for img in old_images:
        if "bufferView" in img:
            img["bufferView"] = bv_map[img["bufferView"]]

    j["accessors"] = new_accessors
    j["bufferViews"] = new_bvs
    j["buffers"] = [{"byteLength": len(new_bin)}]

    json_bytes = json.dumps(j, separators=(",", ":")).encode("utf-8")
    while len(json_bytes) % 4 != 0:
        json_bytes += b" "

    total_len = 12 + 8 + len(json_bytes) + 8 + len(new_bin)
    with open(dst_path, "wb") as f:
        f.write(struct.pack("<III", 0x46546C67, 2, total_len))
        f.write(struct.pack("<II", len(json_bytes), 0x4E4F534A))
        f.write(json_bytes)
        f.write(struct.pack("<II", len(new_bin), 0x004E4942))
        f.write(new_bin)

    print(
        f"Stripped {os.path.basename(src_path)} ({os.path.getsize(src_path)//1024} KB)"
        f" -> {os.path.basename(dst_path)} ({os.path.getsize(dst_path)//1024} KB,"
        f" anims={[a['name'] for a in kept_anims]})"
    )


def build_models():
    # Mario: keep only the 9 animations needed for exploration and jumping into paintings
    mario_anims = [
        ("195 - Idle head left", "idle_left"),
        ("196 - Idle head right", "idle_right"),
        ("197 - Idle head center", "idle_center"),
        ("72 - Walking", "walk"),
        ("114/115 - Running", "run"),
        ("77/78 - Single jump", "jump1"),
        ("80 - Double jump rise", "jump2"),
        ("193 - Triple jump", "jump3"),
        ("86/87 - General fall", "fall"),
        ("136/137 - Dive", "dive"),
        ("205 - Star dance", "star"),
    ]
    strip_glb_animations(
        os.path.join(CACHE_DIR, "mario.glb"),
        os.path.join(ASSETS_DIR, "mario.glb"),
        mario_anims,
    )

    toad_anims = [
        ("4 - Standing (West)", "stand"),
        ("6 - Waving Both Arms (West)", "wave"),
    ]
    strip_glb_animations(
        os.path.join(CACHE_DIR, "toad.glb"),
        os.path.join(ASSETS_DIR, "toad.glb"),
        toad_anims,
    )

    copies = [
        ("castle-interior.glb", "castle_lobby.glb"),
        ("castle-interior-roomchunk-castle-geo-000fd0.glb", "castle_room_bob.glb"),
        ("castle-interior-roomchunk-castle-geo-001088.glb", "castle_room_ccm.glb"),
        ("castle-interior-roomchunk-castle-geo-001000.glb", "castle_room_wf.glb"),
        ("castle-interior-roomchunk-castle-geo-000fa8.glb", "castle_room_pss.glb"),
        ("castle-interior-roomchunk-castle-geo-000f70.glb", "castle_room_hall.glb"),
        ("castle-interior-roomchunk-castle-geo-000f88.glb", "castle_room_bowser.glb"),
        ("castle-door-star.glb", "castle_door.glb"),
        ("star.glb", "star.glb"),
        ("3d-logo.glb", "sm64_logo.glb"),
    ]
    for src, dst in copies:
        s = os.path.join(CACHE_DIR, src)
        d = os.path.join(ASSETS_DIR, dst)
        shutil.copyfile(s, d)
        print(f"Copied {dst} ({os.path.getsize(d)//1024} KB)")


def build_collision():
    col_src = os.path.join(CACHE_DIR, "area1_collision.inc.c")
    if not os.path.exists(col_src):
        fetch(
            "https://raw.githubusercontent.com/n64decomp/sm64/master/levels/castle_inside/areas/1/collision.inc.c",
            col_src,
        )
    txt = open(col_src).read()
    verts = [
        tuple(int(x.strip()) / 100.0 for x in m.split(","))
        for m in re.findall(r"COL_VERTEX\(([^)]+)\)", txt)
    ]
    tris = [
        tuple(int(x.strip()) for x in m.split(","))
        for m in re.findall(r"COL_TRI\(([^)]+)\)", txt)
    ]

    floors = []
    walls = []
    for a, b, c in tris:
        v0, v1, v2 = verts[a], verts[b], verts[c]
        # Keep triangles across the entire loaded castle (lobby + all 6 connected rooms)
        ys = (v0[1], v1[1], v2[1])
        xs = (v0[0], v1[0], v2[0])
        zs = (v0[2], v1[2], v2[2])
        if max(ys) < -11.5 or min(xs) > 22.5 or max(xs) < -76.0:
            continue
        if max(zs) < -64.0 or min(zs) > 22.0:
            continue
        ux, uy, uz = v1[0] - v0[0], v1[1] - v0[1], v1[2] - v0[2]
        vx, vy, vz = v2[0] - v0[0], v2[1] - v0[1], v2[2] - v0[2]
        nx = uy * vz - uz * vy
        ny = uz * vx - ux * vz
        nz = ux * vy - uy * vx
        length = math.sqrt(nx * nx + ny * ny + nz * nz)
        if length < 1e-5:
            continue
        ny /= length
        if ny > 0.5:
            floors.append((v0, v1, v2))
        elif abs(ny) < 0.35:
            # Skip individual 0.26-unit stair step risers (keep real walls & 1.02-tall railings)
            if max(ys) - min(ys) >= 0.65:
                walls.append((v0, v1, v2))

    # Close Bowser's Trapdoor pit in castle_room_bowser at Y = 7.17 so Mario walks across it cleanly
    td0 = (-59.83, 7.17, -42.87)
    td1 = (-55.48, 7.17, -38.53)
    td2 = (-50.42, 7.17, -43.59)
    td3 = (-54.76, 7.17, -47.94)
    floors.append((td0, td1, td2))
    floors.append((td0, td2, td3))

    # Add blocker walls ONLY behind the 5 closed Star Doors (every other doorway opens into a real loaded 3D room):
    # 1) Front entrance Star Door (Z = 15.2, X in [-14, -6])
    # 2) East Gallery JRB Star Door (X = 10.2, Z in [-4.5, 0.5])
    # 3) Upper stairs 2F Center Star Door (Z = -10.4, X in [-12.5, -8.0], Y in [5, 11])
    # 4) Courtyard far-end exit door at the back of castle_room_hall (Z = -51.1, X in [-14, -6])
    # 5) Basement Key Door at the bottom of castle_room_hall stairs (Z = 8.9, X in [-13.5, -7.0], Y in [-11.5, -7.0])
    def add_quad_wall(p0, p1, y0, y1):
        v0 = (p0[0], y0, p0[1])
        v1 = (p1[0], y0, p1[1])
        v2 = (p1[0], y1, p1[1])
        v3 = (p0[0], y1, p0[1])
        # Emit both windings so closed-door blockers stop Mario from either side
        walls.append((v0, v1, v2))
        walls.append((v0, v2, v3))
        walls.append((v0, v2, v1))
        walls.append((v0, v3, v2))

    add_quad_wall((-14.0, 15.2), (-6.0, 15.2), -1.0, 9.0)
    add_quad_wall((10.2, -4.5), (10.2, 0.5), 1.5, 9.0)
    add_quad_wall((-12.5, -10.4), (-8.0, -10.4), 4.8, 11.0)
    add_quad_wall((-15.0, -51.1), (-5.0, -51.1), -2.5, 4.0)
    add_quad_wall((-13.5, 8.9), (-7.0, 8.9), -11.5, -7.0)

    out_path = os.path.join(ASSETS_DIR, "castle_col.bin")
    with open(out_path, "wb") as f:
        f.write(struct.pack("<II", len(floors), len(walls)))
        for v0, v1, v2 in floors:
            f.write(struct.pack("<9f", *v0, *v1, *v2))
        for v0, v1, v2 in walls:
            f.write(struct.pack("<9f", *v0, *v1, *v2))
    print(
        f"Baked castle_col.bin: {len(floors)} floors, {len(walls)} walls ({os.path.getsize(out_path)//1024} KB)"
    )


def convert_audio(src, dst, is_m4a=False):
    if is_m4a:
        cmd = ["afconvert", "-f", "m4af", "-d", "aac", "-b", "128000", src, dst]
    else:
        cmd = ["afconvert", "-f", "WAVE", "-d", "LEI16@44100", "-c", "1", src, dst]
    subprocess.run(cmd, check=True)


def write_wav(path, samples, rate=44100):
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(rate)
        data = bytearray()
        for s in samples:
            v = max(-32767, min(32767, int(s * 32767)))
            data.extend(struct.pack("<h", v))
        w.writeframes(bytes(data))


def synth_chimes():
    """Crisp N64/SM64-inspired chimes for UI menu navigation and boot spin-in."""
    rate = 44100

    # N64 logo spin-in chime: warm bright FM shimmer arpeggio (C5-E5-G5-C6) with airy swoosh
    dur = 1.45
    n = int(rate * dur)
    buf = [0.0] * n
    notes = [(0.04, 523.25, 0.55), (0.14, 659.25, 0.55), (0.24, 783.99, 0.65), (0.36, 1046.50, 0.95)]
    for t0, freq, ndur in notes:
        i0 = int(t0 * rate)
        il = int(ndur * rate)
        for k in range(il):
            if i0 + k >= n:
                break
            t = k / rate
            env = math.sin(min(1.0, t / 0.015) * math.pi * 0.5) * math.exp(-t * 4.2)
            # Bell-like N64 synth harmonic
            val = (
                0.65 * math.sin(2 * math.pi * freq * t)
                + 0.25 * math.sin(2 * math.pi * freq * 2.0 * t) * math.exp(-t * 6.0)
                + 0.10 * math.sin(2 * math.pi * freq * 3.0 * t) * math.exp(-t * 10.0)
            )
            buf[i0 + k] += val * env * 0.26
    write_wav(os.path.join(RAW_DIR, "n64_boot.wav"), buf, rate)

    # Cursor tick (crisp high wooden/marimba pip)
    n = int(rate * 0.07)
    buf = [
        0.35 * math.sin(2 * math.pi * (880 + 220 * (i / n)) * (i / rate)) * math.exp(-(i / rate) * 55)
        for i in range(n)
    ]
    write_wav(os.path.join(RAW_DIR, "n64_cursor.wav"), buf, rate)

    # Confirm / Coin-like bright two-tone ding (B5 -> E6)
    n = int(rate * 0.34)
    buf = []
    for i in range(n):
        t = i / rate
        f = 987.77 if t < 0.075 else 1318.51
        lt = t if t < 0.075 else (t - 0.075)
        env = math.exp(-lt * 11.0)
        s = (0.75 * math.sin(2 * math.pi * f * t) + 0.25 * math.sin(2 * math.pi * f * 2 * t)) * env * 0.38
        buf.append(s)
    write_wav(os.path.join(RAW_DIR, "n64_select.wav"), buf, rate)

    # Pause open/close chime (classic SM64 pause two-note chime: G5 -> C6)
    n = int(rate * 0.28)
    buf = []
    for i in range(n):
        t = i / rate
        f = 783.99 if t < 0.065 else 1046.50
        lt = t if t < 0.065 else (t - 0.065)
        env = math.exp(-lt * 12.0)
        s = (0.7 * math.sin(2 * math.pi * f * t) + 0.3 * math.sin(2 * math.pi * f * 2 * t)) * env * 0.34
        buf.append(s)
    write_wav(os.path.join(RAW_DIR, "n64_pause.wav"), buf, rate)

    # Back / cancel (soft descending two-note E5 -> C5)
    n = int(rate * 0.18)
    buf = []
    for i in range(n):
        t = i / rate
        f = 659.25 if t < 0.055 else 523.25
        lt = t if t < 0.055 else (t - 0.055)
        env = math.exp(-lt * 16.0)
        buf.append(0.32 * math.sin(2 * math.pi * f * t) * env)
    write_wav(os.path.join(RAW_DIR, "n64_back.wav"), buf, rate)
    print("Synthesized N64 UI & boot chimes")


def build_audio():
    sfx_base = "https://archive.org/download/sm64-pc-hq-sounds-master/sm64-pc-hq-sounds-master.zip/"
    sfx_list = [
        ("sm64-pc-hq-sounds-master/HQ Sounds/Actors/Mario/Menus/It's-a me, Mario!.aiff", "n64_its_a_me.wav"),
        ("sm64-pc-hq-sounds-master/HQ Sounds/Actors/Mario/Menus/Let's-a go!.aiff", "n64_lets_a_go.wav"),
        ("sm64-pc-hq-sounds-master/HQ Sounds/Actors/Mario/Menus/Hello!.aiff", "n64_hello.wav"),
        ("sm64-pc-hq-sounds-master/HQ Sounds/Actors/Mario/Yah! 1.aiff", "n64_jump1.wav"),
        ("sm64-pc-hq-sounds-master/HQ Sounds/Actors/Mario/Wah!.aiff", "n64_jump2.wav"),
        ("sm64-pc-hq-sounds-master/HQ Sounds/Actors/Mario/Yahoo!.aiff", "n64_jump3.wav"),
        ("sm64-pc-hq-sounds-master/HQ Sounds/Transitions/Painting Enter.aiff", "n64_painting_enter.wav"),
        ("sm64-pc-hq-sounds-master/HQ Sounds/Transitions/Painting Exit.aiff", "n64_painting_exit.wav"),
        ("sm64-pc-hq-sounds-master/HQ Sounds/Actors/Mario/Menus/Press Start to Play.aiff", "n64_press_start.wav"),
        ("sm64-pc-hq-sounds-master/HQ Sounds/Actors/Mario/Boing!.aiff", "n64_boing.wav"),
        ("sm64-pc-hq-sounds-master/HQ Sounds/Movement/Footsteps/Stone.aiff", "n64_step.wav"),
        ("sm64-pc-hq-sounds-master/HQ Sounds/UI/Camera Mode.aiff", "n64_camera.wav"),
    ]
    for zip_path, out_name in sfx_list:
        url = sfx_base + urllib.parse.quote(zip_path)
        cached = os.path.join(CACHE_DIR, out_name.replace(".wav", ".aiff"))
        fetch(url, cached)
        out_path = os.path.join(RAW_DIR, out_name)
        convert_audio(cached, out_path, is_m4a=False)
        print(f"Converted {out_name} ({os.path.getsize(out_path)//1024} KB)")

    # BGM: Inside the Castle Walls
    bgm_url = (
        "https://archive.org/download/gs_nintendo-super-mario-64-original-soundtrack/"
        + urllib.parse.quote("07 Inside the Castle Walls.mp3")
    )
    bgm_cache = os.path.join(CACHE_DIR, "inside_castle.mp3")
    fetch(bgm_url, bgm_cache)
    bgm_out = os.path.join(RAW_DIR, "n64_bgm_castle.m4a")
    convert_audio(bgm_cache, bgm_out, is_m4a=True)
    print(f"Converted n64_bgm_castle.m4a ({os.path.getsize(bgm_out)//1024} KB)")

    # BGM: Title Theme (for interactive Mario Head screen)
    title_url = (
        "https://archive.org/download/gs_nintendo-super-mario-64-original-soundtrack/"
        + urllib.parse.quote("02 Title Theme.mp3")
    )
    title_cache = os.path.join(CACHE_DIR, "title_theme.mp3")
    fetch(title_url, title_cache)
    title_out = os.path.join(RAW_DIR, "n64_bgm_title.m4a")
    convert_audio(title_cache, title_out, is_m4a=True)
    print(f"Converted n64_bgm_title.m4a ({os.path.getsize(title_out)//1024} KB)")

    synth_chimes()


def build_mario_head():
    """Bakes the canonical SM64 Goddard 3D Mario Head mesh with smooth normals into assets/n64/mario_head.bin."""
    base_url = "https://raw.githubusercontent.com/n64decomp/sm64/master/src/goddard/dynlists/"
    for fname in ["dynlist_mario_face.c", "dynlists_mario_eyes.c", "dynlists_mario_eyebrows_mustache.c"]:
        fetch(base_url + fname, os.path.join(CACHE_DIR, fname))

    def parse_shape(txt, vtx_name, face_name):
        m = re.search(rf"{vtx_name}\[\]\[3\]\s*=\s*\{{(.*?)\}};", txt, re.S)
        verts = [
            (float(a), float(b), float(c))
            for a, b, c in re.findall(r"\{\s*(-?\d+)\s*,\s*(-?\d+)\s*,\s*(-?\d+)\s*\}", m.group(1))
        ]
        m2 = re.search(rf"{face_name}\[\]\[4\]\s*=\s*\{{(.*?)\}};", txt, re.S)
        faces = [
            (int(mt), int(a), int(b), int(c))
            for mt, a, b, c in re.findall(r"\{\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\}", m2.group(1))
        ]
        return verts, faces

    def rx_row(deg):
        c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
        return ((1, 0, 0), (0, c, s), (0, -s, c))

    def ry_row(deg):
        c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
        return ((c, 0, -s), (0, 1, 0), (s, 0, c))

    def rz_row(deg):
        c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
        return ((c, s, 0), (-s, c, 0), (0, 0, 1))

    def mm(A, B):
        return tuple(tuple(sum(A[i][k] * B[k][j] for k in range(3)) for j in range(3)) for i in range(3))

    def rv(v, M):
        return (
            v[0] * M[0][0] + v[1] * M[1][0] + v[2] * M[2][0],
            v[0] * M[0][1] + v[1] * M[1][1] + v[2] * M[2][1],
            v[0] * M[0][2] + v[1] * M[1][2] + v[2] * M[2][2],
        )

    def gd_rot(rx, ry, rz):
        return mm(mm(rx_row(rx), ry_row(ry)), rz_row(rz))

    face_txt = open(os.path.join(CACHE_DIR, "dynlist_mario_face.c")).read()
    eyes_txt = open(os.path.join(CACHE_DIR, "dynlists_mario_eyes.c")).read()
    ebm_txt = open(os.path.join(CACHE_DIR, "dynlists_mario_eyebrows_mustache.c")).read()

    face_mats = {
        0: (0.97, 0.97, 0.99),
        1: (0.95, 0.72, 0.52),
        2: (0.40, 0.16, 0.07),
        3: (0.97, 0.97, 0.99),
        4: (0.97, 0.97, 0.99),
        5: (0.40, 0.16, 0.07),
        6: (0.60, 0.09, 0.07),
        7: (0.92, 0.10, 0.08),
    }
    eye_mats = {
        0: (0.06, 0.34, 0.96),
        1: (0.18, 0.65, 1.00),
        2: (0.04, 0.04, 0.06),
        3: (1.00, 1.00, 1.00),
    }
    dark_mats = {0: (0.18, 0.10, 0.05)}

    out_verts = []  # (x, y, z, nx, ny, nz, r, g, b, partId)
    out_tris = []   # (i0, i1, i2)

    SCALE = 1.0 / 480.0
    CY = 160.0

    def add_part(verts, faces, mats, part_id, R=None, off=(0.0, 0.0, 0.0)):
        tv = []
        for v in verts:
            p = rv(v, R) if R else v
            tv.append(((p[0] + off[0]) * SCALE, (p[1] + off[1] - CY) * SCALE, (p[2] + off[2]) * SCALE))

        # Accumulate smooth vertex normals per vertex
        vn = [[0.0, 0.0, 0.0] for _ in tv]
        for mt, a, b, c in faces:
            v0, v1, v2 = tv[a], tv[b], tv[c]
            ux, uy, uz = v1[0] - v0[0], v1[1] - v0[1], v1[2] - v0[2]
            vx, vy, vz = v2[0] - v0[0], v2[1] - v0[1], v2[2] - v0[2]
            nx = uy * vz - uz * vy
            ny = uz * vx - ux * vz
            nz = ux * vy - uy * vx
            for idx in (a, b, c):
                vn[idx][0] += nx
                vn[idx][1] += ny
                vn[idx][2] += nz
        for n in vn:
            l = math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]) + 1e-6
            n[0] /= l
            n[1] /= l
            n[2] /= l

        # Split vertices by (origIdx, matId) so material boundaries stay crisp while shading stays smooth
        vmap = {}
        for mt, a, b, c in faces:
            col = mats.get(mt, (0.8, 0.8, 0.8))
            tri = []
            for idx in (a, b, c):
                key = (idx, mt)
                if key not in vmap:
                    vmap[key] = len(out_verts)
                    p = tv[idx]
                    n = vn[idx]
                    out_verts.append((p[0], p[1], p[2], n[0], n[1], n[2], col[0], col[1], col[2], float(part_id)))
                tri.append(vmap[key])
            out_tris.append(tuple(tri))

    fv, ff = parse_shape(face_txt, "mario_Face_VtxData", "mario_Face_FaceData")
    add_part(fv, ff, face_mats, 0)

    R_re = mm(gd_rot(184.483, -178.885, 82.485), gd_rot(90, 180, 0))
    rev, ref = parse_shape(eyes_txt, "verts_mario_eye_right", "facedata_mario_eye_right")
    add_part(rev, ref, eye_mats, 1, R_re, (29.7, 192.4, -3.0))

    R_le = mm(gd_rot(-6.873, 0.206, -97.461), gd_rot(-90, 0, 0))
    lev, lef = parse_shape(eyes_txt, "verts_mario_eye_left", "facedata_mario_eye_left")
    add_part(lev, lef, eye_mats, 2, R_le, (-29.0, 192.3, -2.0))

    rbv, rbf = parse_shape(ebm_txt, "verts_mario_eyebrow_right", "facedata_mario_eyebrow_right")
    add_part(rbv, rbf, dark_mats, 3, None, (20.8, 0.0, -8.5))
    lbv, lbf = parse_shape(ebm_txt, "verts_mario_eyebrow_left", "facedata_mario_eyebrow_left")
    add_part(lbv, lbf, dark_mats, 3, None, (-18.5, 0.0, -1.0))
    mv2, mf2 = parse_shape(ebm_txt, "verts_mario_mustache", "facedata_mario_mustache")
    add_part(mv2, mf2, dark_mats, 3, gd_rot(0.02, -0.002, 0.04), (0.0, 0.0, 0.0))

    out_path = os.path.join(ASSETS_DIR, "mario_head.bin")
    with open(out_path, "wb") as f:
        f.write(struct.pack("<II", len(out_verts), len(out_tris)))
        for v in out_verts:
            f.write(struct.pack("<10f", *v))
        for a, b, c in out_tris:
            f.write(struct.pack("<HHH", a, b, c))
    print(f"Baked mario_head.bin: {len(out_verts)} verts, {len(out_tris)} tris ({os.path.getsize(out_path)//1024} KB)")


if __name__ == "__main__":
    build_models()
    build_collision()
    build_mario_head()
    build_audio()
    print("All N64 assets ready!")
