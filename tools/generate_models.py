"""
AR Maishiy Texnika — 3D modellar generatori.

Har bir maishiy texnika oddiy geometrik shakllardan (quti, silindr, halqa) real
o'lchamda (metr) yig'iladi va glTF binary (.glb) formatida saqlanadi.
Koordinatalar: Y — yuqoriga, model tagi (pol bilan tegish nuqtasi) Y=0 da,
markazi X=0, Z=0 da. Old tomoni +Z yo'nalishiga qaragan.

Ishlatish:
    pip install trimesh numpy pillow
    python tools/generate_models.py

Natija:
    app/src/main/assets/models/<id>.glb
    app/src/main/assets/thumbnails/<id>.png
"""
import json
import math
import os
import sys

import numpy as np
import trimesh
from trimesh.visual.material import PBRMaterial

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODELS_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "models")
THUMBS_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "thumbnails")


# ---------------------------------------------------------------- materiallar
def mat(name, rgb, metallic=0.0, roughness=0.5, alpha=1.0):
    r, g, b = rgb
    return {
        "name": name,
        "rgba": [r, g, b, alpha],
        "metallic": metallic,
        "roughness": roughness,
    }


WHITE = mat("oq_emal", (0.93, 0.93, 0.92), 0.0, 0.25)
STEEL = mat("zanglamas_po'lat", (0.72, 0.73, 0.75), 0.9, 0.3)
DARK_STEEL = mat("qora_po'lat", (0.22, 0.23, 0.25), 0.8, 0.35)
BLACK = mat("qora_plastik", (0.05, 0.05, 0.06), 0.0, 0.4)
GLASS_DARK = mat("qora_shisha", (0.03, 0.04, 0.06), 0.2, 0.05)
GLASS_BLUE = mat("ko'k_shisha", (0.25, 0.35, 0.45), 0.1, 0.05)
GRAY = mat("kulrang_plastik", (0.45, 0.46, 0.48), 0.0, 0.5)
LIGHT_GRAY = mat("och_kulrang", (0.78, 0.79, 0.80), 0.0, 0.45)
CHROME = mat("xrom", (0.9, 0.9, 0.92), 1.0, 0.12)
RED = mat("qizil", (0.80, 0.10, 0.10), 0.0, 0.35)
BLUE_LED = mat("ko'k_indikator", (0.10, 0.45, 0.95), 0.0, 0.3)
GREEN_LED = mat("yashil_indikator", (0.15, 0.80, 0.35), 0.0, 0.3)
MINT = mat("yalpiz_rang", (0.55, 0.82, 0.75), 0.0, 0.35)
CREAM = mat("krem_rang", (0.95, 0.90, 0.80), 0.0, 0.3)
WOOD = mat("yog'och", (0.55, 0.38, 0.22), 0.0, 0.6)


# ---------------------------------------------------------------- shakllar
class Builder:
    """Bir nechta qismdan iborat modelni yig'uvchi yordamchi sinf."""

    def __init__(self):
        self.parts = []  # (trimesh.Trimesh, material)

    def add(self, mesh, material):
        self.parts.append((mesh, material))
        return mesh

    def box(self, size, center, material):
        m = trimesh.creation.box(extents=size)
        m.apply_translation(center)
        return self.add(m, material)

    def cyl(self, radius, height, center, material, axis="y", sections=40):
        m = trimesh.creation.cylinder(radius=radius, height=height, sections=sections)
        # trimesh silindri Z o'qi bo'ylab yaratiladi
        if axis == "y":
            m.apply_transform(trimesh.transformations.rotation_matrix(-math.pi / 2, [1, 0, 0]))
        elif axis == "x":
            m.apply_transform(trimesh.transformations.rotation_matrix(math.pi / 2, [0, 1, 0]))
        m.apply_translation(center)
        return self.add(m, material)

    def ring(self, r_in, r_out, height, center, material, axis="z", sections=48):
        m = trimesh.creation.annulus(r_min=r_in, r_max=r_out, height=height, sections=sections)
        if axis == "y":
            m.apply_transform(trimesh.transformations.rotation_matrix(-math.pi / 2, [1, 0, 0]))
        elif axis == "x":
            m.apply_transform(trimesh.transformations.rotation_matrix(math.pi / 2, [0, 1, 0]))
        m.apply_translation(center)
        return self.add(m, material)

    def sphere(self, radius, center, material, scale=(1, 1, 1)):
        m = trimesh.creation.icosphere(subdivisions=3, radius=radius)
        m.apply_scale(scale)
        m.apply_translation(center)
        return self.add(m, material)

    def cone(self, radius, height, center, material, axis="y", flip=False):
        m = trimesh.creation.cone(radius=radius, height=height, sections=40)
        if axis == "y":
            m.apply_transform(trimesh.transformations.rotation_matrix(-math.pi / 2, [1, 0, 0]))
        if flip:
            m.apply_transform(trimesh.transformations.rotation_matrix(math.pi, [1, 0, 0]))
        m.apply_translation(center)
        return self.add(m, material)

    def rotated_box(self, size, center, material, angle_deg, axis):
        m = trimesh.creation.box(extents=size)
        m.apply_transform(trimesh.transformations.rotation_matrix(math.radians(angle_deg), axis))
        m.apply_translation(center)
        return self.add(m, material)

    def export(self, path):
        scene = trimesh.Scene()
        cache = {}
        for i, (mesh, m) in enumerate(self.parts):
            key = m["name"]
            if key not in cache:
                cache[key] = PBRMaterial(
                    name=m["name"],
                    baseColorFactor=[int(round(c * 255)) for c in m["rgba"]],
                    metallicFactor=m["metallic"],
                    roughnessFactor=m["roughness"],
                    doubleSided=False,
                )
            # keskin qirralarda (>30°) cho'qqilarni ajratib, silliq/yassi normallar hosil qilamiz
            mesh = trimesh.graph.smooth_shade(mesh.copy(), angle=math.radians(30))
            mesh.visual = trimesh.visual.TextureVisuals(material=cache[key])
            scene.add_geometry(mesh, node_name=f"qism_{i}", geom_name=f"qism_{i}")
        scene.export(path, include_normals=True)

    def bounds(self):
        allv = np.vstack([p[0].vertices for p in self.parts])
        return allv.min(axis=0), allv.max(axis=0)


# ---------------------------------------------------------------- modellar
def fridge():
    b = Builder()
    w, h, d = 0.60, 1.80, 0.65
    b.box((w, h - 0.05, d - 0.04), (0, 0.05 + (h - 0.05) / 2, -0.02), STEEL)
    b.box((w - 0.04, 0.05, d - 0.1), (0, 0.025, -0.02), BLACK)  # oyoqcha/poddon
    # eshiklar (pastki — muzlatkich, yuqori — sovutgich)
    b.box((w, 0.62, 0.04), (0, 0.05 + 0.31, d / 2 - 0.02), STEEL)
    b.box((w, 1.10, 0.04), (0, 0.05 + 0.63 + 0.55, d / 2 - 0.02), STEEL)
    b.box((w, 0.012, 0.042), (0, 0.05 + 0.625, d / 2 - 0.02), DARK_STEEL)  # tirqish
    # tutqichlar
    b.box((0.025, 0.40, 0.04), (w / 2 - 0.06, 0.05 + 0.40, d / 2 + 0.03), CHROME)
    b.box((0.025, 0.60, 0.04), (w / 2 - 0.06, 0.05 + 0.95, d / 2 + 0.03), CHROME)
    # displey
    b.box((0.12, 0.07, 0.005), (-0.12, 1.45, d / 2 + 0.002), GLASS_DARK)
    b.box((0.03, 0.012, 0.003), (-0.12, 1.45, d / 2 + 0.006), BLUE_LED)
    return b


def washing_machine():
    b = Builder()
    w, h, d = 0.60, 0.85, 0.60
    b.box((w, h, d), (0, h / 2, 0), WHITE)
    # boshqaruv paneli
    b.box((w - 0.02, 0.12, 0.01), (0, h - 0.07, d / 2 + 0.004), LIGHT_GRAY)
    b.cyl(0.035, 0.03, (0.18, h - 0.07, d / 2 + 0.02), CHROME, axis="z")
    b.box((0.16, 0.05, 0.006), (-0.05, h - 0.07, d / 2 + 0.01), GLASS_DARK)
    b.box((0.08, 0.04, 0.02), (-0.22, h - 0.07, d / 2 + 0.01), WHITE)  # kukun idishi
    # eshik
    b.ring(0.17, 0.21, 0.04, (0, 0.40, d / 2 + 0.02), CHROME, axis="z")
    b.cyl(0.17, 0.02, (0, 0.40, d / 2 + 0.01), GLASS_BLUE, axis="z")
    b.box((0.04, 0.08, 0.03), (0.20, 0.40, d / 2 + 0.035), GRAY)
    b.box((w - 0.04, 0.03, 0.01), (0, 0.06, d / 2 + 0.004), LIGHT_GRAY)
    return b


def television():
    b = Builder()
    sw, sh, sd = 1.23, 0.71, 0.05  # 55 dyuym
    # tumba
    b.box((1.40, 0.45, 0.40), (0, 0.225, 0), WOOD)
    b.box((1.36, 0.01, 0.005), (0, 0.24, 0.201), BLACK)
    # oyoqcha
    b.box((0.35, 0.015, 0.22), (0, 0.45 + 0.0075, 0), DARK_STEEL)
    b.box((0.06, 0.12, 0.03), (0, 0.45 + 0.07, -0.02), DARK_STEEL)
    # ekran
    y0 = 0.45 + 0.11
    b.box((sw, sh, sd), (0, y0 + sh / 2, 0), BLACK)
    b.box((sw - 0.03, sh - 0.03, 0.004), (0, y0 + sh / 2, sd / 2 + 0.001), GLASS_DARK)
    b.box((0.01, 0.01, 0.003), (0, y0 + 0.007, sd / 2 + 0.002), RED)
    return b


def microwave():
    b = Builder()
    w, h, d = 0.50, 0.30, 0.40
    b.box((w, h, d), (0, h / 2 + 0.01, 0), BLACK)
    for x in (-0.2, 0.2):
        for z in (-0.15, 0.15):
            b.cyl(0.015, 0.01, (x, 0.005, z), GRAY)
    b.box((0.34, 0.22, 0.006), (-0.06, h / 2 + 0.01, d / 2 + 0.002), GLASS_DARK)
    b.box((0.10, 0.26, 0.005), (0.19, h / 2 + 0.01, d / 2 + 0.002), DARK_STEEL)
    b.box((0.07, 0.03, 0.003), (0.19, h - 0.04, d / 2 + 0.006), GREEN_LED)
    for i, y in enumerate((0.14, 0.09)):
        b.cyl(0.018, 0.015, (0.19, y, d / 2 + 0.01), CHROME, axis="z")
    return b


def stove():
    b = Builder()
    w, h, d = 0.60, 0.85, 0.60
    b.box((w, h, d), (0, h / 2, 0), WHITE)
    b.box((w, 0.01, d), (0, h + 0.005, 0), GLASS_DARK)  # shisha-keramik ust
    for x in (-0.14, 0.14):
        for z in (-0.13, 0.12):
            b.ring(0.07, 0.085, 0.002, (x, h + 0.011, z), RED, axis="y")
    # pech eshigi
    b.box((w - 0.04, 0.45, 0.02), (0, 0.36, d / 2 + 0.01), DARK_STEEL)
    b.box((0.40, 0.25, 0.004), (0, 0.36, d / 2 + 0.022), GLASS_DARK)
    b.box((0.46, 0.025, 0.03), (0, 0.61, d / 2 + 0.05), CHROME)
    for x in (-0.17, 0.17):
        b.box((0.02, 0.025, 0.04), (x, 0.61, d / 2 + 0.03), CHROME)
    # murvatlar
    for x in (-0.21, -0.12, 0.12, 0.21):
        b.cyl(0.02, 0.025, (x, 0.76, d / 2 + 0.012), BLACK, axis="z")
    b.box((0.10, 0.035, 0.004), (0, 0.76, d / 2 + 0.002), GLASS_DARK)
    b.box((w - 0.04, 0.08, 0.01), (0, 0.06, d / 2 + 0.004), LIGHT_GRAY)
    return b


def air_conditioner():
    b = Builder()
    w, h, d = 0.50, 1.75, 0.32
    b.box((w, h - 0.06, d), (0, 0.06 + (h - 0.06) / 2, 0), WHITE)
    b.box((w - 0.05, 0.06, d - 0.05), (0, 0.03, 0), LIGHT_GRAY)
    # havo chiqish panjarasi
    b.box((w - 0.08, 0.50, 0.01), (0, 1.35, d / 2 + 0.004), LIGHT_GRAY)
    for i in range(9):
        b.box((w - 0.10, 0.012, 0.02), (0, 1.13 + i * 0.055, d / 2 + 0.01), GRAY)
    # displey
    b.box((0.16, 0.07, 0.004), (0, 0.98, d / 2 + 0.002), GLASS_DARK)
    b.box((0.05, 0.025, 0.003), (0, 0.98, d / 2 + 0.006), BLUE_LED)
    # pastki havo olish panjarasi
    for i in range(6):
        b.box((w - 0.10, 0.008, 0.012), (0, 0.25 + i * 0.05, d / 2 + 0.004), LIGHT_GRAY)
    return b


def dishwasher():
    b = Builder()
    w, h, d = 0.60, 0.85, 0.60
    b.box((w, h, d), (0, h / 2, 0), STEEL)
    b.box((w, 0.10, 0.02), (0, h - 0.05, d / 2 + 0.01), DARK_STEEL)
    for i in range(5):
        b.cyl(0.008, 0.004, (-0.18 + i * 0.05, h - 0.05, d / 2 + 0.021), BLUE_LED, axis="z")
    b.box((0.14, 0.04, 0.004), (0.16, h - 0.05, d / 2 + 0.021), GLASS_DARK)
    b.box((0.40, 0.03, 0.03), (0, h - 0.13, d / 2 + 0.03), CHROME)
    b.box((w - 0.04, 0.08, 0.01), (0, 0.04, d / 2 + 0.004), BLACK)
    return b


def robot_vacuum():
    b = Builder()
    r, h = 0.175, 0.09
    b.cyl(r, h - 0.015, (0, 0.015 + (h - 0.015) / 2, 0), BLACK, sections=64)
    b.cyl(r - 0.01, 0.006, (0, h + 0.003, 0), GLASS_DARK, sections=64)
    b.cyl(0.045, 0.02, (0, h + 0.01, -0.05), GRAY)  # lazer minorasi
    b.box((0.06, 0.004, 0.012), (0, h + 0.008, 0.08), CHROME)
    b.cyl(0.006, 0.003, (0, h + 0.008, 0.11), GREEN_LED)
    b.ring(r - 0.004, r + 0.004, 0.03, (0, 0.05, 0), DARK_STEEL, axis="y", sections=64)  # bamper
    for x in (-0.12, 0.12):
        b.cyl(0.025, 0.02, (x, 0.02, 0.0), GRAY, axis="x")  # g'ildiraklar (ichkarida)
    b.cyl(0.03, 0.006, (0.11, 0.008, 0.1), RED)  # yon cho'tka
    return b


def kettle():
    b = Builder()
    # taglik
    b.cyl(0.095, 0.025, (0, 0.0125, 0), BLACK)
    # korpus
    b.cyl(0.08, 0.20, (0, 0.025 + 0.10, 0), STEEL)
    b.cyl(0.07, 0.015, (0, 0.235, 0), STEEL)
    b.cyl(0.045, 0.02, (0, 0.25, 0), BLACK)  # qopqoq tugmasi
    b.box((0.012, 0.14, 0.03), (0, 0.13, 0.081), GLASS_BLUE)  # suv o'lchagich
    # tutqich
    b.box((0.03, 0.18, 0.03), (-0.13, 0.135, 0), BLACK)
    b.box((0.06, 0.03, 0.03), (-0.10, 0.215, 0), BLACK)
    b.box((0.06, 0.03, 0.03), (-0.10, 0.055, 0), BLACK)
    b.cyl(0.006, 0.004, (-0.13, 0.05, 0.016), RED, axis="z")
    # jo'mrak
    b.rotated_box((0.07, 0.03, 0.04), (0.10, 0.21, 0), STEEL, 35, [0, 0, 1])
    return b


def standing_fan():
    b = Builder()
    b.cyl(0.17, 0.03, (0, 0.015, 0), BLACK, sections=48)
    b.cyl(0.015, 1.05, (0, 0.03 + 0.525, 0), CHROME)
    b.box((0.08, 0.10, 0.12), (0, 1.12, -0.06), WHITE)  # motor korpusi
    b.cyl(0.05, 0.12, (0, 1.20, -0.08), WHITE, axis="z")
    cz = 0.03
    # himoya to'ri
    b.ring(0.21, 0.225, 0.02, (0, 1.20, cz), WHITE, axis="z")
    b.ring(0.21, 0.225, 0.02, (0, 1.20, cz + 0.10), WHITE, axis="z")
    for a in range(0, 360, 30):
        rad = math.radians(a)
        b.box((0.006, 0.006, 0.11), (0.215 * math.cos(rad), 1.20 + 0.215 * math.sin(rad), cz + 0.05), WHITE)
    for a in range(0, 180, 30):
        b.rotated_box((0.43, 0.004, 0.004), (0, 1.20, cz + 0.105), LIGHT_GRAY, a, [0, 0, 1])
    # parraklar
    b.cyl(0.035, 0.04, (0, 1.20, cz + 0.05), BLUE_LED, axis="z")
    for a in (0, 120, 240):
        rad = math.radians(a)
        m = trimesh.creation.box(extents=(0.17, 0.08, 0.008))
        m.apply_transform(trimesh.transformations.rotation_matrix(math.radians(20), [1, 0, 0]))
        m.apply_translation((0.1, 0, 0))
        m.apply_transform(trimesh.transformations.rotation_matrix(rad, [0, 0, 1]))
        m.apply_translation((0, 1.20, cz + 0.05))
        b.add(m, GLASS_BLUE)
    # boshqaruv tugmalari
    for i, c in enumerate((GREEN_LED, BLUE_LED, RED)):
        b.cyl(0.012, 0.012, (-0.06 + i * 0.06, 0.036, 0.09), c)
    return b


def coffee_machine():
    b = Builder()
    w, h, d = 0.24, 0.36, 0.40
    b.box((w, 0.06, d), (0, 0.03, 0), BLACK)  # taglik + tomchi idish
    b.box((w, h - 0.06, 0.20), (0, 0.06 + (h - 0.06) / 2, -0.10), DARK_STEEL)
    b.box((w, 0.09, d), (0, h - 0.045, 0), DARK_STEEL)
    b.box((0.14, 0.006, 0.12), (0, 0.063, 0.10), CHROME)  # panjara
    b.cyl(0.03, 0.03, (0, h - 0.105, 0.10), CHROME)  # kofe chiqargich
    b.cyl(0.035, 0.07, (0, 0.10, 0.10), CREAM)  # chashka
    b.box((0.10, 0.04, 0.004), (0, h - 0.045, d / 2 + 0.002), GLASS_DARK)
    for i in range(3):
        b.cyl(0.008, 0.004, (-0.08 + i * 0.08, h - 0.075, d / 2 + 0.002), BLUE_LED, axis="z")
    b.box((0.18, 0.10, 0.16), (0, h + 0.05, -0.08), GLASS_BLUE)  # don idishi
    return b


def toaster():
    b = Builder()
    w, h, d = 0.28, 0.19, 0.16
    b.box((w, h - 0.01, d), (0, 0.01 + (h - 0.01) / 2, 0), MINT)
    b.box((w - 0.02, 0.01, d - 0.02), (0, 0.005, 0), BLACK)
    for z in (-0.035, 0.035):
        b.box((0.20, 0.004, 0.028), (0, h + 0.001, z), BLACK)
    b.box((0.012, 0.03, 0.025), (w / 2 + 0.006, h - 0.05, 0), CHROME)  # richag
    b.cyl(0.015, 0.012, (w / 2 + 0.005, 0.06, 0.04), CHROME, axis="x")
    b.box((0.2, 0.012, 0.004), (0, 0.03, d / 2 + 0.002), CHROME)
    return b


CATALOG = [
    # id, nomi, kategoriya, tavsif, generator
    ("muzlatgich", "Muzlatgich", "Oshxona", "Ikki kamerali, No Frost, 60x65x180 sm", fridge),
    ("kir_yuvish", "Kir yuvish mashinasi", "Yuvish", "Old tomondan yuklanadigan, 7 kg, 60x60x85 sm", washing_machine),
    ("televizor", "Televizor 55\"", "Elektronika", "55 dyuymli Smart TV tumbasi bilan", television),
    ("mikrotolqinli", "Mikroto'lqinli pech", "Oshxona", "25 litr, 50x40x30 sm", microwave),
    ("elektr_plita", "Elektr plita", "Oshxona", "4 konforkali, duxovkali, 60x60x85 sm", stove),
    ("konditsioner", "Kolonna konditsioner", "Iqlim", "Polga o'rnatiladigan, 24 000 BTU", air_conditioner),
    ("idish_yuvish", "Idish yuvish mashinasi", "Yuvish", "12 komplekt, 60x60x85 sm", dishwasher),
    ("robot_changyutgich", "Robot changyutgich", "Tozalash", "Lazer navigatsiyali, Ø35 sm", robot_vacuum),
    ("choynak", "Elektr choynak", "Kichik texnika", "1,7 litr, zanglamas po'lat", kettle),
    ("ventilyator", "Ventilyator", "Iqlim", "Polda turuvchi, balandligi 1,4 m", standing_fan),
    ("qahva_mashinasi", "Qahva mashinasi", "Kichik texnika", "Espresso, avtomatik", coffee_machine),
    ("toster", "Toster", "Kichik texnika", "2 bo'lakli, retro dizayn", toaster),
]


# ---------------------------------------------------------------- miniatyura
def render_thumbnail(builder, path, size_px=384, ss=3):
    """Oddiy z-bufer rasterizatori: ortografik proyeksiya, Lambert yoritish, 3x SSAA."""
    from PIL import Image

    bg = np.array([0.94, 0.95, 0.97])
    n = size_px * ss
    # kamera: chapdan-oldindan va biroz yuqoridan qaraydi
    yaw, pitch = math.radians(-35), math.radians(22)
    ry = np.array([[math.cos(yaw), 0, math.sin(yaw)], [0, 1, 0], [-math.sin(yaw), 0, math.cos(yaw)]])
    rx = np.array([[1, 0, 0], [0, math.cos(pitch), -math.sin(pitch)], [0, math.sin(pitch), math.cos(pitch)]])
    rot = rx @ ry
    lights = [(np.array([0.5, 0.8, 0.9]), 0.75), (np.array([-0.6, 0.3, 0.4]), 0.25)]
    lights = [(v / np.linalg.norm(v), w) for v, w in lights]

    verts_all = np.vstack([p[0].vertices for p in builder.parts]) @ rot.T
    lo, hi = verts_all[:, :2].min(axis=0), verts_all[:, :2].max(axis=0)
    center = (lo + hi) / 2
    scale = (n * 0.84) / (hi - lo).max()

    color = np.tile(bg, (n, n, 1))
    zbuf = np.full((n, n), -np.inf)
    for mesh, m in builder.parts:
        base = np.array(m["rgba"][:3])
        v = mesh.vertices @ rot.T
        nrm = mesh.face_normals
        sx = (v[:, 0] - center[0]) * scale + n / 2
        sy = n / 2 - (v[:, 1] - center[1]) * scale
        sz = v[:, 2]
        for fi, f in enumerate(mesh.faces):
            nw = nrm[fi]
            if (rot @ nw)[2] <= 0:  # orqa tomon
                continue
            shade = 0.32 + sum(w * max(0.0, float(np.dot(nw, L))) for L, w in lights)
            spec = m["metallic"] * 0.35 * max(0.0, float(np.dot(nw, lights[0][0]))) ** 12
            c = np.clip(base * shade + spec + (1 - m["roughness"]) * 0.04, 0, 1)
            x0, y0, x1, y1, x2, y2 = sx[f[0]], sy[f[0]], sx[f[1]], sy[f[1]], sx[f[2]], sy[f[2]]
            minx, maxx = int(max(0, math.floor(min(x0, x1, x2)))), int(min(n - 1, math.ceil(max(x0, x1, x2))))
            miny, maxy = int(max(0, math.floor(min(y0, y1, y2)))), int(min(n - 1, math.ceil(max(y0, y1, y2))))
            if minx > maxx or miny > maxy:
                continue
            area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
            if abs(area) < 1e-9:
                continue
            gx, gy = np.meshgrid(np.arange(minx, maxx + 1) + 0.5, np.arange(miny, maxy + 1) + 0.5)
            w0 = ((x1 - gx) * (y2 - gy) - (x2 - gx) * (y1 - gy)) / area
            w1 = ((x2 - gx) * (y0 - gy) - (x0 - gx) * (y2 - gy)) / area
            w2 = 1 - w0 - w1
            inside = (w0 >= 0) & (w1 >= 0) & (w2 >= 0)
            if not inside.any():
                continue
            z = w0 * sz[f[0]] + w1 * sz[f[1]] + w2 * sz[f[2]]
            region = zbuf[miny:maxy + 1, minx:maxx + 1]
            upd = inside & (z > region)
            region[upd] = z[upd]
            color[miny:maxy + 1, minx:maxx + 1][upd] = c
    img = Image.fromarray((color * 255).astype(np.uint8)).resize((size_px, size_px), Image.LANCZOS)
    img.save(path)


def main():
    os.makedirs(MODELS_DIR, exist_ok=True)
    os.makedirs(THUMBS_DIR, exist_ok=True)
    meta = []
    for mid, name, cat, desc, gen in CATALOG:
        b = gen()
        b.export(os.path.join(MODELS_DIR, f"{mid}.glb"))
        render_thumbnail(b, os.path.join(THUMBS_DIR, f"{mid}.png"))
        lo, hi = b.bounds()
        size = (hi - lo)
        meta.append({
            "id": mid, "name": name, "category": cat, "description": desc,
            "width_cm": round(float(size[0]) * 100), "height_cm": round(float(size[1]) * 100),
            "depth_cm": round(float(size[2]) * 100),
        })
        print(f"{mid:20s} {size[0]:.2f} x {size[1]:.2f} x {size[2]:.2f} m, qismlar: {len(b.parts)}")
    with open(os.path.join(ROOT, "app", "src", "main", "assets", "catalog.json"), "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, indent=2)


if __name__ == "__main__":
    sys.exit(main())
