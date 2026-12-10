"""Converts the generated Minecraft block models into Blockbench .bbmodel projects.

Textures are embedded as data URLs, so each .bbmodel is self-contained: open it in
Blockbench, tweak, and re-export the java model from there.
"""
import base64
import json
import os
import uuid

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "coint_blocks")
OUT = os.path.join(ROOT, "source", "blocks")

MODELS = ["gift_red", "gift_green", "wreath", "christmas_tree",
          "gift_wrap_red", "gift_wrap_green", "gift_wrap_gold", "candy_cane",
          "gingerbread", "knit_sweater", "festive_lights", "frosted_ice",
          "snowman", "snow_globe", "candle", "candy_stick", "bell", "stocking"]


def data_url(path):
    with open(path, "rb") as f:
        return "data:image/png;base64," + base64.b64encode(f.read()).decode("ascii")


def tex_name(ref):
    if ref.startswith("#"):
        ref = ref[1:]
    return ref.split("/")[-1].removesuffix(".png") + ".png"


def face_size(el, face):
    f, t = el["from"], el["to"]
    dx, dy, dz = abs(t[0] - f[0]), abs(t[1] - f[1]), abs(t[2] - f[2])
    if face in ("north", "south"):
        return dx, dy
    if face in ("east", "west"):
        return dz, dy
    return dx, dz


for name in MODELS:
    model = json.load(open(os.path.join(ASSETS, "models", "block", name + ".json"), encoding="utf-8"))
    textures = model["textures"]
    used = []
    for el in model["elements"]:
        for spec in el["faces"].values():
            ref = spec.get("texture", "#particle")
            resolved = textures.get(ref[1:], ref) if ref.startswith("#") else ref
            tname = tex_name(resolved)
            if tname not in used:
                used.append(tname)

    tex_entries = []
    for i, tname in enumerate(used):
        tex_entries.append({
            "path": "",
            "name": tname,
            "folder": "block",
            "namespace": "coint_blocks",
            "id": str(i),
            "particle": i == 0,
            "render_mode": "default",
            "visible": True,
            "mode": "bitmap",
            "saved": False,
            "uuid": str(uuid.uuid4()),
            "relative_path": "",
            "source": data_url(os.path.join(ASSETS, "textures", "block", tname)),
        })

    elements = []
    for el in model["elements"]:
        faces = {}
        for face in ("north", "south", "east", "west", "up", "down"):
            spec = el["faces"].get(face)
            if not spec:
                continue
            w, h = face_size(el, face)
            ref = spec.get("texture", "#particle")
            resolved = textures.get(ref[1:], ref) if ref.startswith("#") else ref
            tname = tex_name(resolved)
            uv = spec.get("uv") or [0, 0, max(1, w), max(1, h)]
            faces[face] = {"uv": uv, "texture": used.index(tname)}
        element = {
            "name": "cube",
            "box_uv": False,
            "rescale": False,
            "locked": False,
            "light_emission": 0,
            "render_order": "default",
            "allow_mirror_modeling": True,
            "from": el["from"],
            "to": el["to"],
            "autouv": 0,
            "color": 0,
            "origin": el.get("rotation", {}).get("origin", [8, 8, 8]),
            "faces": faces,
            "type": "cube",
            "uuid": str(uuid.uuid4()),
        }
        rotation = el.get("rotation")
        if rotation:
            angle = rotation.get("angle", 0)
            axis = rotation.get("axis", "y")
            vec = [0, 0, 0]
            vec[{"x": 0, "y": 1, "z": 2}[axis]] = angle
            element["rotation"] = vec
        elements.append(element)

    outliner = [element["uuid"] for element in elements]
    project = {
        "meta": {
            "format_version": "4.10",
            "model_format": "java_block",
            "box_uv": False,
        },
        "name": name,
        "model_identifier": "",
        "variable_placeholders": "",
        "variable_placeholder_buttons": [],
        "timeline_setups": [],
        "unhandled_root_fields": {},
        "resolution": {"width": 16, "height": 16},
        "elements": elements,
        "outliner": outliner,
        "textures": tex_entries,
        "display": {},
        "animations": [],
        "animation_controllers": [],
    }
    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, name + ".bbmodel")
    with open(path, "w", encoding="utf-8") as f:
        json.dump(project, f, indent=2)
    print(path, len(elements), "elements")
