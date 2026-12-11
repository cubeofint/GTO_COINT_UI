// Photonic Loom 9x9x9 - GeckoLib model builder.
(function () {
  Project.texture_width = 1024;
  Project.texture_height = 1024;
  Texture.all.forEach(t => { t.uv_width = 1024; t.uv_height = 1024; });

  Cube.all.slice().forEach(c => c.remove());
  Group.all.slice().forEach(g => g.remove());

  const TEX = Texture.all[0].uuid;
  const T = {
    dark: [0, 0, 128, 128], mid: [128, 0, 256, 128], light: [256, 0, 384, 128],
    gold: [384, 0, 512, 128], cyan: [512, 0, 640, 128], glass: [640, 0, 768, 128],
    crystal: [768, 0, 896, 128], vent: [896, 0, 1024, 128],
  };

  const gRoot = new Group({ name: 'root' }).init();
  const gBase = new Group({ name: 'base' }).init();
  const gCtrl = new Group({ name: 'controller' }).init();
  const gTL = new Group({ name: 'tower_left' }).init();
  const gTR = new Group({ name: 'tower_right' }).init();
  const gBridge = new Group({ name: 'bridge' }).init();
  const gCore = new Group({ name: 'weave_core' }).init();
  const gGlowW = new Group({ name: 'glow_weave' }).init();
  const gLasL = new Group({ name: 'glow_laser_left' }).init();
  const gLasR = new Group({ name: 'glow_laser_right' }).init();
  const gGF = new Group({ name: 'glass_front' }).init();
  const gGSL = new Group({ name: 'glass_side_left' }).init();
  const gGSR = new Group({ name: 'glass_side_right' }).init();
  [gBase, gCtrl, gTL, gTR, gBridge, gGF, gGSL, gGSR].forEach(g => g.addTo(gRoot));
  [gCore, gGlowW, gLasL, gLasR].forEach(g => g.addTo(gRoot));

  function setUV(c, uvF, uvS) {
    c.box_uv = false;
    const f = c.faces;
    f.south.uv = uvF; f.north.uv = uvF;
    f.east.uv = uvS; f.west.uv = uvS; f.up.uv = uvS; f.down.uv = uvS;
    for (const k of ['north', 'east', 'south', 'west', 'up', 'down']) f[k].texture = TEX;
  }
  function box(g, n, x0, x1, y0, y1, z0, z1, tF, tS) {
    const c = new Cube({ name: n, from: [x0, y0, z0], to: [x1, y1, z1] });
    c.init(); if (g) c.addTo(g); setUV(c, tF, tS); return c;
  }

  // ---------------- base
  box(gBase, 'platform', -72, 72, -8, 8, -136, 8, T.dark, T.mid);
  box(gBase, 'platform_top', -70, 70, 8, 9.5, -134, 6, T.mid, T.mid);
  // gold trim
  box(gBase, 'trim_front', -72, 72, 8, 12, 4, 8, T.gold, T.gold);
  box(gBase, 'trim_back', -72, 72, 8, 12, -136, -132, T.gold, T.gold);
  box(gBase, 'trim_left', -72, -68, 8, 12, -136, 8, T.gold, T.gold);
  box(gBase, 'trim_right', 68, 72, 8, 12, -136, 8, T.gold, T.gold);
  // corner posts
  for (const sx of [-1, 1]) for (const sz of [-1, 1]) {
    const x = sx * 64, z = sz < 0 ? -128 : 0;
    box(gBase, 'post_' + sx + '_' + sz, x - 6, x + 6, 8, 40, z - 6, z + 6, T.mid, T.dark);
    box(gBase, 'post_cap_' + sx + '_' + sz, x - 8, x + 8, 40, 44, z - 8, z + 8, T.gold, T.gold);
  }
  // vents on the platform
  for (const sx of [-1, 1]) box(gBase, 'vent_' + sx, sx * 36, sx * 52, 9.5, 10.5, -20, 0, T.vent, T.vent);

  // ---------------- controller (origin, screen +Z)
  box(gCtrl, 'console_body', -8, 8, -8, 8, -8, 8, T.dark, T.mid);
  box(gCtrl, 'console_top', -9, 9, 8, 12, -9, 6, T.mid, T.dark);
  box(gCtrl, 'screen', -6, 6, 12, 14, 2, 6, T.cyan, T.cyan);
  box(gCtrl, 'screen_frame', -8, 8, 11, 15, 0, 2, T.dark, T.dark);

  // ---------------- towers
  function tower(g, s) {
    const x0 = s < 0 ? -64 : 32, x1 = s < 0 ? -32 : 64;
    const inner = s < 0 ? x1 : x0;
    box(g, 'body', x0, x1, 8, 120, -112, -48, T.mid, T.dark);
    box(g, 'base_ring', x0 - 2, x1 + 2, 8, 20, -114, -46, T.dark, T.mid);
    box(g, 'top_ring', x0 - 2, x1 + 2, 108, 120, -114, -46, T.dark, T.mid);
    // vertical glow veins on the inner side
    for (let k = 0; k < 3; k++) {
      const z = -100 + k * 18;
      box(g, 'vein_' + k, inner - s * 2.5, inner, 24, 104, z, z + 6, T.cyan, T.cyan);
    }
    // gold bolts
    for (let k = 0; k < 4; k++) box(g, 'bolt_' + k, inner - 2, inner + 2, 32 + k * 22, 36 + k * 22, -60, -56, T.gold, T.gold);
    // cable bundle on the outer face
    box(g, 'cable', s < 0 ? x0 - 6 : x1, s < 0 ? x0 : x1 + 6, 70, 108, -100, -60, T.vent, T.dark);
  }
  tower(gTL, -1);
  tower(gTR, 1);

  // ---------------- bridge + emitters
  box(gBridge, 'beam', -64, 64, 112, 126, -96, -64, T.mid, T.dark);
  box(gBridge, 'beam_top', -66, 66, 126, 130, -98, -62, T.dark, T.mid);
  for (const s of [-1, 1]) {
    box(gBridge, 'emitter_' + s, s * 20 - 7, s * 20 + 7, 104, 112, -88, -74, T.mid, T.dark);
    box(gBridge, 'lens_' + s, s * 20 - 4, s * 20 + 4, 100, 104, -84, -78, T.cyan, T.cyan);
  }

  // ---------------- chamber body + glass
  box(gRoot, 'chamber_frame_l', -34, -30, 20, 92, -114, -46, T.dark, T.mid);
  box(gRoot, 'chamber_frame_r', 30, 34, 20, 92, -114, -46, T.dark, T.mid);
  box(gRoot, 'chamber_top', -34, 34, 88, 96, -114, -46, T.dark, T.mid);
  box(gRoot, 'chamber_bottom', -34, 34, 16, 24, -114, -46, T.dark, T.mid);
  box(gRoot, 'chamber_back', -34, 34, 20, 92, -118, -112, T.dark, T.dark);

  // glass panes
  box(gGF, 'pane', -30, 30, 24, 88, -50, -46, T.glass, T.glass);
  box(gGSL, 'pane', -32, -28, 24, 88, -112, -48, T.glass, T.glass);
  box(gGSR, 'pane', 28, 32, 24, 88, -112, -48, T.glass, T.glass);

  // ---------------- weave core + glow
  const core = new Cube({ name: 'crystal', from: [-14, 42, -94], to: [14, 70, -66] });
  core.init(); core.addTo(gCore); setUV(core, T.crystal, T.crystal);
  gCore.origin = [0, 56, -80];
  gGlowW.origin = [0, 56, -80];
  for (let k = 0; k < 4; k++) {
    const a = k * 90;
    const c = new Cube({
      name: 'halo_' + k, from: [-3, 50, -83], to: [3, 62, -77],
      origin: [0, 56, -80], rotation: [0, a, 0],
    });
    c.init(); c.addTo(gGlowW); setUV(c, T.crystal, T.crystal);
  }
  box(gGlowW, 'halo_base', -20, 20, 22, 26, -100, -60, T.cyan, T.cyan);

  // laser beams (thin emissive boxes from the bridge down to the core)
  gLasL.origin = [-20, 104, -80];
  gLasR.origin = [20, 104, -80];
  for (const [g, s] of [[gLasL, -1], [gLasR, 1]]) {
    const c = new Cube({
      name: 'beam', from: [s * 20 - 2, 60, -82], to: [s * 20 + 2, 104, -78],
      origin: [s * 20, 104, -80],
    });
    c.init(); c.addTo(g); setUV(c, T.cyan, T.cyan);
  }

  Canvas.updateAll();
  return JSON.stringify({ cubes: Cube.all.length, groups: Group.all.length });
})();
