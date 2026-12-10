import io
import json
import copy

SRC = r'src\main\resources\assets\coint_blocks\animations\stargate.animation.json'
data = json.load(io.open(SRC, encoding='utf-8'))
anims = data.get('animations', {})
act = anims.get('animation.stargate.activate')
assert act, list(anims)

idle_bones = {}
for bone, channels in act.get('bones', {}).items():
    entry = {}
    for channel in ('rotation', 'position', 'scale'):
        keys = channels.get(channel)
        if not keys or not isinstance(keys, dict):
            continue
        first_time = min(keys, key=lambda t: float(t))
        entry[channel] = {"0.0": copy.deepcopy(keys[first_time])}
    if entry:
        idle_bones[bone] = entry

anims['animation.stargate.idle'] = {
    'loop': True,
    'animation_length': 1.0,
    'bones': idle_bones,
}
io.open(SRC, 'w', encoding='utf-8', newline='\n').write(
    json.dumps(data, ensure_ascii=False, indent=2) + '\n')
print('idle bones:', len(idle_bones), 'animations:', list(anims))
