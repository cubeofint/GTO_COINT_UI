import io
import re
import sys

path = sys.argv[1] if len(sys.argv) > 1 else r"docs/design/pattern_java.txt"
s = io.open(path, encoding="utf-8").read()
rows = re.findall(r'^ {16}"([ A-Z]{9})",?$', s, re.M)
print("rows:", len(rows), "lens:", sorted(set(len(r) for r in rows)))
aisles = re.split(r"\{\s*// aisle z=", s)[1:]
print("aisles:", len(aisles))
bad = []
for i, a in enumerate(aisles):
    n = len(re.findall(r'^ {16}"[ A-Z]{9}",?$', a, re.M))
    if n != 9:
        bad.append((i, n))
print("aisles with != 9 rows:", bad)
print("K occurrences:", s.count("K"))
# check chars per aisle against the pattern module
sys.path.insert(0, "src/tools/photonic_loom_gt")
import pattern

ok = True
for z in range(9):
    got = re.findall(r'^ {16}"([ A-Z]{9})",?$', aisles[z], re.M)
    want = [pattern.LAYERS[y][z].replace(".", " ") for y in range(9)]
    if got != want:
        ok = False
        print("MISMATCH aisle", z, got, want)
print("matches generator:", ok)
