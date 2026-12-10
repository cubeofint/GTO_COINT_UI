import io
import re

P = (r'D:\prism\instances\GregTech.Odyssey-0.5.6-beta_Admiralovv\minecraft'
     r'\config\coint_ui\structure_export.txt')
raw = io.open(P, encoding='utf-8').read().splitlines()

size = mn = None
legend = {}
start = legend_start = None
facing = 'north'
for i, line in enumerate(raw):
    if line.startswith('size='):
        size = [int(v) for v in line.split('=')[1].split(',')]
    elif line.startswith('min='):
        mn = [int(v) for v in line.split('=')[1].split(',')]
    elif line.startswith('player_facing='):
        facing = line.split('=')[1]
    elif line.startswith('legend:'):
        legend_start = i
    elif line.startswith('layers'):
        start = i + 1
        break

for line in raw[legend_start + 1:start - 1]:
    m = re.match(r"\s*'(.)' = (.*)", line)
    if m:
        legend[m.group(1)] = m.group(2)

sx, sy, sz = size
layers = {}
i = start
while i < len(raw):
    if raw[i].startswith('y='):
        y = int(raw[i].split('=')[1])
        layers[y] = raw[i + 1:i + 1 + sz]
        i += 1 + sz
    else:
        i += 1

ctrl_char = next(ch for ch, b in legend.items() if 'stargate_controller[' in b)
ctrl = None
for y, rows in layers.items():
    for z, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == ctrl_char:
                ctrl = (mn[0] + x, y, mn[2] + z)
print('controller', ctrl, 'facing', facing)

AX = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}
fx, fz = AX[facing]
# LEFT = counter-clockwise of facing
lx, lz = -fz, fx

cells = []
for y, rows in layers.items():
    for z, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == ' ' or ch == ctrl_char:
                continue
            wx, wz = mn[0] + x, mn[2] + z
            dx, dz = wx - ctrl[0], wz - ctrl[2]
            f = dx * fx + dz * fz      # along facing  -> char axis
            l = dx * lx + dz * lz      # along LEFT    -> aisle axis
            u = y - ctrl[1]            # up            -> string axis
            cells.append((f, u, l, legend[ch].split('[')[0]))

fs = [c[0] for c in cells]; us = [c[1] for c in cells]; ls = [c[2] for c in cells]
minF, maxF = min(fs), max(fs)
minU, maxU = min(us), max(us)
minL, maxL = min(ls), max(ls)
print('f', minF, maxF, 'u', minU, maxU, 'l', minL, maxL)

symbols = {'gtocore:photonium_frame': 'A',
           'coint_blocks:stargate_casing': 'B',
           'gtocore:space_elevator_support': 'C'}

grid = {}
for f, u, l, block in cells:
    a = f - minF          # char  (FRONT)
    b = u - minU          # string(UP)
    c = l - minL          # aisle (LEFT)
    grid[(c, b, a)] = symbols.get(block, '?')

aisles = []
for c in range(maxL - minL + 1):
    strings = []
    for b in range(maxU - minU + 1):
        strings.append(''.join(grid.get((c, b, a), ' ') for a in range(maxF - minF + 1)))
    aisles.append(strings)

out = ['    public static final String[][] GATE_PATTERN = {']
for a in aisles:
    out.append('            {')
    for s in a:
        out.append('                    "%s",' % s)
    out.append('            },')
out.append('    };')
io.open(r'C:\Users\alexs\AppData\Local\Temp\opencode\pattern_fr.txt', 'w',
        encoding='utf-8').write('\n'.join(out))
print('aisles', len(aisles), 'strings', len(aisles[0]), 'chars', len(aisles[0][0]))

p = r'src/main/java/com/coint/blocks/stargate/StargateRegistration.java'
s = io.open(p, encoding='utf-8').read()
s = re.sub(r'    public static final String\[\]\[\] GATE_PATTERN = \{.*?\n    \};',
           '\n'.join(out), s, flags=re.S)
s = s.replace('RelativeDirection.LEFT, RelativeDirection.UP, RelativeDirection.FRONT',
              'RelativeDirection.FRONT, RelativeDirection.UP, RelativeDirection.LEFT')
io.open(p, 'w', encoding='utf-8', newline='\n').write(s)
print('registration updated to FRONT/UP/LEFT')
