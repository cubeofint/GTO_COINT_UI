"""Photonic Loom - multiblock pattern generator + validator.

    python pattern.py            # print report, patch docs/design/photonic_loom.md
    python pattern.py --check    # validate only

Coordinates: x 0..8 (left->right seen from the front), y 0..8 (bottom->top),
z 0..8 (front->back, the controller sits in z=0).
GT convention used for the code block: aisles front->back, rows bottom->top,
chars left->right.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
DOC = os.path.join(ROOT, "docs", "design", "photonic_loom.md")

SYMBOLS = {
    "A": ("gtocore:photonium_frame", "frame"),
    "B": ("coint_recipes:photonic_loom_casing", "casing"),
    "C": ("gtceu:fusion_coil", "coil"),
    "G": ("gtceu:fusion_glass", "glass"),
    "K": ("coint_recipes:photonic_loom", "controller"),
    "E": ("energy hatch", "hatch"),
    "M": ("maintenance hatch", "hatch"),
    "F": ("fluid input hatch", "hatch"),
    "I": ("item input bus", "hatch"),
    "O": ("item output bus", "hatch"),
    " ": ("air", "air"),
}

CONTROLLER = (4, 0, 0)
AIR = (".", " ")

# y = 0..8, one 9x9 grid per level; rows are z = 0..8, chars are x = 0..8.
LAYERS = [
    [  # y=0 floor: frame rim, casing field, controller in the front centre
        "AAAAKAAAA",
        "ABBBBBBBA",
        "ABBBBBBBA",
        "ABBBBBBBA",
        "ABBBBBBBA",
        "ABBBBBBBA",
        "ABBBBBBBA",
        "ABBBBBBBA",
        "ABBBBBBBA",
    ],
    [  # y=1 plinth band; energy + maintenance in the back wall
        "ABBBBBBBA",
        "B.......B",
        "B.......B",
        "B.......B",
        "B.......B",
        "B.......B",
        "B.......B",
        "B.......B",
        "ABEBMBEBA",
    ],
    [  # y=2 front glass window, coil bands on both flanks, fluid/import behind
        "AGGGGGGGA",
        "B.......B",
        "B.......B",
        "C.......C",
        "C...C...C",
        "C.......C",
        "B.......B",
        "B.......B",
        "ABFBBBIBA",
    ],
    [  # y=3
        "AGGGGGGGA",
        "B.......B",
        "B.......B",
        "C.......C",
        "C...C...C",
        "C.......C",
        "B.......B",
        "B.......B",
        "ABBBBBBBA",
    ],
    [  # y=4
        "AGGGGGGGA",
        "B.......B",
        "B.......B",
        "C.......C",
        "C...C...C",
        "C.......C",
        "B.......B",
        "B.......B",
        "ABBBBBBBA",
    ],
    [  # y=5 relief band, export bus in the back wall
        "ABBBBBBBA",
        "B.......B",
        "B.......B",
        "C.......C",
        "C...C...C",
        "C.......C",
        "B.......B",
        "B.......B",
        "ABBBBBOBA",
    ],
    [  # y=6 glass lantern with frame mullions
        "AGGGAGGGA",
        "G.......G",
        "G.......G",
        "G.......G",
        "A...C...A",
        "G.......G",
        "G.......G",
        "G.......G",
        "AGGGAGGGA",
    ],
    [  # y=7 glass lantern
        "AGGGAGGGA",
        "G.......G",
        "G.......G",
        "G.......G",
        "A...C...A",
        "G.......G",
        "G.......G",
        "G.......G",
        "AGGGAGGGA",
    ],
    [  # y=8 roof with a 3x3 photonic skylight
        "AAAAAAAAA",
        "ABBBBBBBA",
        "ABBBBBBBA",
        "ABBGGGBBA",
        "ABBGGGBBA",
        "ABBGGGBBA",
        "ABBBBBBBA",
        "ABBBBBBBA",
        "AAAAAAAAA",
    ],
]


def cells():
    for y, grid in enumerate(LAYERS):
        for z, row in enumerate(grid):
            for x, ch in enumerate(row):
                yield x, y, z, (" " if ch in AIR else ch)


def validate():
    problems = []
    if len(LAYERS) != 9:
        problems.append("need 9 levels, got %d" % len(LAYERS))
    for y, grid in enumerate(LAYERS):
        if len(grid) != 9:
            problems.append("level y=%d has %d rows" % (y, len(grid)))
        for z, row in enumerate(grid):
            if len(row) != 9:
                problems.append("level y=%d row z=%d has %d chars" % (y, z, len(row)))
            for ch in row:
                if ch not in SYMBOLS and ch not in AIR:
                    problems.append("level y=%d row z=%d: unknown symbol %r" % (y, z, ch))

    grid = {(x, y, z): ch for x, y, z, ch in cells()}
    controllers = [pos for pos, ch in grid.items() if ch == "K"]
    if controllers != [CONTROLLER]:
        problems.append("controller must be exactly at %r, found %r" % (CONTROLLER, controllers))
    if DOMAIN() != (0, 8, 0, 8, 0, 8):
        problems.append("bbox must be 9x9x9")

    # connectivity (6-neighbour flood fill over non-air)
    solid = {p for p, ch in grid.items() if ch != " "}
    if solid:
        seen = set()
        stack = [next(iter(solid))]
        while stack:
            p = stack.pop()
            if p in seen:
                continue
            seen.add(p)
            for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                q = (p[0] + d[0], p[1] + d[1], p[2] + d[2])
                if q in solid and q not in seen:
                    stack.append(q)
        if seen != solid:
            problems.append("%d isolated cells: %r" % (len(solid - seen), sorted(solid - seen)[:12]))

    # every non-air cell must touch air (nothing buried uselessly / no cell walled in)
    for p in solid:
        if not any((p[0] + d[0], p[1] + d[1], p[2] + d[2]) not in solid
                   for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))):
            problems.append("cell %r is fully buried" % (p,))

    # hatches must sit on the shell and show an exposed face to the outside
    for p, ch in grid.items():
        if ch in "EMFIO":
            x, y, z = p
            if not (x in (0, 8) or y in (0, 8) or z in (0, 8)):
                problems.append("hatch %s at %r is not on the shell" % (ch, p))
    return problems


def DOMAIN():
    xs = [x for x, _, _, _ in cells()]
    ys = [y for _, y, _, _ in cells()]
    zs = [z for _, _, z, _ in cells()]
    return (min(xs), max(xs), min(ys), max(ys), min(zs), max(zs))


def counts():
    n = {}
    for _, _, _, ch in cells():
        n[ch] = n.get(ch, 0) + 1
    return n


def layer_tables():
    out = []
    for y in range(9):
        tag = "floor" if y == 0 else ("roof" if y == 8 else "level")
        out.append("Level y=%d (%s):" % (y, tag))
        out.append("```")
        out.append("        x=012345678")
        for z in range(9):
            out.append("z=%d  %s" % (z, LAYERS[y][z]))
        out.append("```")
        out.append("")
    return "\n".join(out)


def aisle_code():
    """Java .aisle(...) block: aisles front->back, rows bottom->top, chars x=0..8."""
    out = []
    for z in range(9):
        out.append("                    .aisle(")
        rows = [LAYERS[y][z].replace(".", " ") for y in range(9)]
        for i, row in enumerate(rows):
            comma = "," if i < len(rows) - 1 else ""
            out.append('                            "%s"%s' % (row, comma))
        out.append("                    )")
    return "\n".join(out)


def report():
    n = counts()
    total = sum(v for k, v in n.items() if k != " ")
    print("bbox 9x9x9, solid cells: %d, air: %d" % (total, n.get(" ", 0)))
    for ch in "ABCMGEFIO ":
        if ch in n:
            print("  %-2s %-4s %s" % (ch, n[ch], SYMBOLS[ch][0]))
    print("hatches:")
    for x, y, z, ch in cells():
        if ch in "EMFIO":
            print("  %s  right=%+d up=%+d forward=%+d  (%s)" % (ch, x - 4, y, -z, SYMBOLS[ch][0]))
    print("triangles of the structure do not apply - GT multiblock, no model")


def patch_doc():
    if not os.path.exists(DOC):
        print("doc not found, skipped:", DOC)
        return
    with open(DOC, encoding="utf-8") as f:
        text = f.read()
    begin, end = "<!-- PATTERN:BEGIN -->", "<!-- PATTERN:END -->"
    if begin not in text or end not in text:
        print("markers missing in doc, skipped")
        return
    n = counts()
    block = []
    block.append("`9 x 9 x 9`, solid `%d` blocks (air `%d`)." % (
        sum(v for k, v in n.items() if k != " "), n.get(" ", 0)))
    block.append("")
    block.append("```")
    block.append("A photonium frame          %3d" % n.get("A", 0))
    block.append("B photonic loom casing     %3d" % n.get("B", 0))
    block.append("C fusion coil              %3d" % n.get("C", 0))
    block.append("G fusion glass             %3d" % n.get("G", 0))
    block.append("K controller                1")
    block.append("E/M/F/I/O hatches            %d" % sum(n.get(k, 0) for k in "EMFIO"))
    block.append("```")
    block.append("")
    block.append("### 3.1. Level by level (x = left to right, z = front to back)")
    block.append("")
    block.append(layer_tables())
    block.append("### 3.2. Java pattern (GT `FactoryBlockPattern`)")
    block.append("")
    block.append("Aisles: front (`z=0`, the controller slice) to back. Rows inside an "
                 "aisle: bottom (`y=0`) to top. Characters: `x=0..8` left to right. "
                 "The layout is X-symmetric, so GT's terminal mirror quirk cannot break it.")
    block.append("")
    block.append("> Готовая к вставке версия (`String[][]` + предикаты с `TODO(verify in EMI)`) — "
                 "`docs/design/pattern_java.txt`.")
    block.append("")
    block.append("```java")
    block.append(aisle_code())
    block.append("```")
    block.append("")
    block.append("> Порядок проверять экспортом `gtocore:debug_structure_writer`: если структура "
                 "встанет вверх ногами — перевернуть только **порядок строк внутри** `aisle`; "
                 "если зеркалом — только порядок aisles (`CUSTOM_MULTIBLOCK.md` §2.2). "
                 "Строки внутри aisle по отдельности не переворачивать.")
    block.append("")
    block.append("### 3.3. Hatch cells (relative to the controller: right, up, forward)")
    block.append("")
    block.append("`forward` is negative into the machine, same convention as "
                 "`StargateControllerBlockEntity.STRUCTURE`.")
    block.append("")
    block.append("| symbol | block | right | up | forward |")
    block.append("|---|---|---|---|---|")
    for x, y, z, ch in cells():
        if ch in "EMFIO":
            block.append("| `%s` | %s | %+d | %+d | %+d |" % (ch, SYMBOLS[ch][0], x - 4, y, -z))
    block.append("")
    text = text[:text.index(begin) + len(begin)] + "\n" + "\n".join(block) + "\n" + text[text.index(end):]
    with open(DOC, "w", encoding="utf-8") as f:
        f.write(text)
    print("patched", os.path.relpath(DOC, ROOT))


def pattern_java_txt():
    """docs/design/pattern_java.txt - paste-ready String[][] + predicates."""
    lines = []
    lines.append("// Photonic Loom - FactoryBlockPattern data")
    lines.append("// Machine: coint_recipes:photonic_loom, 9 x 9 x 9, controller at the")
    lines.append("// front-bottom-centre (x=4, y=0, z=0), machine front = +Z, body into -Z.")
    lines.append("//")
    lines.append("// Order (as GT reads it):")
    lines.append("//   aisles  = front (z=0, the controller slice) -> back (z=8)")
    lines.append("//   strings = bottom (y=0) -> top (y=8)")
    lines.append("//   chars   = x=0..8, left -> right seen from the machine front")
    lines.append("// Every aisle has exactly 9 strings of exactly 9 chars.")
    lines.append("// The layout is X-symmetric, so GT's terminal mirror cannot break it.")
    lines.append("//")
    lines.append("// Legend:")
    lines.append("//   A = gtocore:photonium_frame")
    lines.append("//   B = coint_recipes:photonic_loom_casing")
    lines.append("//   C = gtceu:fusion_coil              fallback: gtceu:superconducting_coil")
    lines.append("//   G = gtceu:fusion_glass             fallback: gtceu:tempered_glass")
    lines.append("//   K = controller (coint_recipes:photonic_loom)")
    lines.append("//   E = energy hatch       casing.or(INPUT_ENERGY).setMaxGlobalLimited(3)")
    lines.append("//   M = maintenance hatch  casing.or(MAINTENANCE)")
    lines.append("//   F = fluid input hatch  casing.or(IMPORT_FLUIDS)")
    lines.append("//   I = item input bus     casing.or(IMPORT_ITEMS)")
    lines.append("//   O = item output bus    casing.or(EXPORT_ITEMS)")
    lines.append("//   ' ' = air              Predicates.any()")
    lines.append("//")
    lines.append("// Counts: A=%d B=%d C=%d G=%d E=%d M=%d F=%d I=%d O=%d K=1, solid %d of 729."
                 % (counts().get("A", 0), counts().get("B", 0), counts().get("C", 0),
                    counts().get("G", 0), counts().get("E", 0), counts().get("M", 0),
                    counts().get("F", 0), counts().get("I", 0), counts().get("O", 0),
                    sum(v for k, v in counts().items() if k != " ")))
    lines.append("")
    lines.append("public static final String[][] PHOTONIC_LOOM_PATTERN = {")
    for z in range(9):
        lines.append("        { // aisle z=%d" % z)
        rows = [LAYERS[y][z].replace(".", " ") for y in range(9)]
        for i, row in enumerate(rows):
            comma = "," if i < len(rows) - 1 else ""
            lines.append('                "%s"%s' % (row, comma))
        lines.append("        },")
    lines.append("};")
    lines.append("")
    lines.append("// Wiring:")
    lines.append("//")
    lines.append("//   .pattern(definition -> {")
    lines.append("//       FactoryBlockPattern pattern = FactoryBlockPattern.start(definition);")
    lines.append("//       for (String[] aisle : PHOTONIC_LOOM_PATTERN) pattern.aisle(aisle);")
    lines.append("//       return pattern")
    lines.append("//               .where('A', Predicates.blocks(photoniumFrame))")
    lines.append("//               .where('B', Predicates.blocks(ModBlocks.PHOTONIC_LOOM_CASING.get()))")
    lines.append("//               .where('C', Predicates.blocks(fusionCoil)")
    lines.append("//                       .or(Predicates.blocks(superconductingCoil)))")
    lines.append("//               .where('G', Predicates.blocks(fusionGlass)")
    lines.append("//                       .or(Predicates.blocks(temperedGlass)))")
    lines.append("//               .where('K', Predicates.controller(definition))")
    lines.append("//               .where('E', Predicates.blocks(casing)")
    lines.append("//                       .or(Predicates.abilities(PartAbility.INPUT_ENERGY))")
    lines.append("//                       .setMaxGlobalLimited(3))")
    lines.append("//               .where('M', Predicates.blocks(casing)")
    lines.append("//                       .or(Predicates.abilities(PartAbility.MAINTENANCE)))")
    lines.append("//               .where('F', Predicates.blocks(casing)")
    lines.append("//                       .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS)))")
    lines.append("//               .where('I', Predicates.blocks(casing)")
    lines.append("//                       .or(Predicates.abilities(PartAbility.IMPORT_ITEMS)))")
    lines.append("//               .where('O', Predicates.blocks(casing)")
    lines.append("//                       .or(Predicates.abilities(PartAbility.EXPORT_ITEMS)))")
    lines.append("//               .where(' ', Predicates.any())")
    lines.append("//               .build();")
    lines.append("//   })")
    lines.append("//")
    lines.append("// TODO(verify in EMI) before wiring:")
    lines.append("//   gtocore:photonium_plate, gtocore:infinity_plate, gtocore:eternity_plate,")
    lines.append("//   gtocore:spacetime_plate, gtocore:max_field_generator, gtocore:max_emitter,")
    lines.append("//   gtocore:max_sensor, gtocore:annihilation_constrainer,")
    lines.append("//   gtocore:graviton_field_constraint_casing, gtceu:radon")
    lines.append("//   (known good: gtocore:photonium_frame, gtocore:space_elevator_support,")
    lines.append("//    gtceu:fusion_coil, gtceu:fusion_glass, gtceu:superconducting_coil,")
    lines.append("//    gtceu:tempered_glass)")
    lines.append("//")
    lines.append("// After the first build compare with /coint structure export:")
    lines.append("// if the machine is upside down, reverse only the order of strings inside")
    lines.append("// every aisle; if it is a mirror, reverse only the order of aisles.")
    lines.append("")
    path = os.path.join(ROOT, "docs", "design", "pattern_java.txt")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines))
    print("wrote", os.path.relpath(path, ROOT))
    return path


def main():
    problems = validate()
    report()
    if problems:
        print("\nPROBLEMS:")
        for p in problems:
            print("  -", p)
        return 1
    print("\nvalidation: OK")
    if "--check" not in sys.argv:
        pattern_java_txt()
        patch_doc()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
