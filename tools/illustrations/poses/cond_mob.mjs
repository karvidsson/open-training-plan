// Conditioning, mobility and warm-up exercises.
const FT = (R) => R.Wd.ft / 2;

// Leg angles that put the ankle at `an` from a known hip position (bend -1: knee forward/right).
const legTo = (R, hip, an, bend, foot) => { const [a, b] = R.ik(hip, an, R.L.th, R.L.sh, bend); return [a, b, foot]; };
// Joints of a pose without drawing it.
const J0 = (R, p) => R.joints(p);
// Rotate a point about a centre by `deg` (clockwise on screen).
const rot = (c, p, deg) => {
  const r = (deg * Math.PI) / 180, dx = p[0] - c[0], dy = p[1] - c[1];
  return [c[0] + dx * Math.cos(r) - dy * Math.sin(r), c[1] + dx * Math.sin(r) + dy * Math.cos(r)];
};
// Circular arrow around c, from angle a0 to a1 (rig angles, clockwise when a1 > a0).
const arcArrow = (R, c, r, a0, a1) => {
  const pts = [];
  for (let i = 0; i <= 24; i++) pts.push(R.add(c, a0 + ((a1 - a0) * i) / 24, r));
  R.path("M" + pts.map((q) => q[0].toFixed(1) + " " + q[1].toFixed(1)).join("L"), { stroke: R.C.arrow, width: 4 });
  R.head(pts[pts.length - 1], pts[pts.length - 2]);
};
const wall = (R, x, y0, y1, w = 16) => R.rect(x - w / 2, y0, w, y1 - y0, { r: 3, fill: R.C.eq2, stroke: R.C.eq3, width: 3 });
const roller = (R, c, r = 17) => { R.circle(c, r, { fill: R.C.eq2, stroke: R.C.eq3, width: 4 }); R.circle(c, 5, { fill: R.C.eq3 }); };

// --- cardio machines ---
const treadmill = (R, x0, x1, FL, inc = 0) => {
  const C = R.C, piv = [x0, FL - 8], len = x1 - x0;
  const dk = (t, up = 0) => R.add(rot(piv, [x0 + len * t, FL - 8], -inc), -inc, up);
  // deck: thick slab with a light belt line on top
  R.line(dk(0), dk(1), 16, C.eq2);
  R.line(dk(0, 8), dk(1, 8), 3, C.eq3);
  R.line([x0 - 4, FL + 1], [x1 + 4, FL + 1], 6, C.eq3);
  // upright + console + handrail at the front
  const f = dk(1), top = [x1 + 18, FL - 168];
  R.line(f, top, 10, C.eq3);
  R.line([top[0] - 2, top[1]], [top[0] - 40, top[1] + 8], 8, C.eq3);
  R.rect(top[0] - 22, top[1] - 22, 30, 16, { r: 4, fill: C.eq2, stroke: C.eq3, width: 3 });
  return (t) => dk(t, 8); // point on the belt surface
};

// Rotate legs, torso and head of a pose by d degrees (arms untouched).
const tilt = (p, d) => ({ ...p, torso: p.torso + d, head: (p.head ?? p.torso) + d,
  n: { ...p.n, leg: p.n.leg.map((a) => a + d) }, f: p.f ? { ...p.f, leg: p.f.leg.map((a) => a + d) } : undefined });
// Tilt a hand-pinned pose until the toe `key` touches the floor.
const toesDown = (R, p, FL, key = "ton", lo = -40, hi = 40) => R.solve((d) => tilt(p, d), (J) => J[key][1], FL - 5 * R.S, lo, hi);
const sled = (R, x, FL, poles) => {
  const C = R.C;
  R.line([x, FL - 3], [x + 96, FL - 3], 6, C.eq3);
  R.line([x + 96, FL - 3], [x + 108, FL - 14], 6, C.eq3);
  R.line([x + 48, FL - 6], [x + 48, FL - 58], 6, C.eq);
  R.rect(x + 26, FL - 48, 44, 12, { r: 3, fill: C.eq2, stroke: C.eq3, width: 3 });
  R.rect(x + 22, FL - 34, 52, 12, { r: 3, fill: C.eq2, stroke: C.eq3, width: 3 });
  R.rect(x + 18, FL - 20, 60, 13, { r: 3, fill: C.eq2, stroke: C.eq3, width: 3 });
  if (poles) R.line([x + 6, FL - 6], [x - 14, FL - 122], 7, C.eq);
};
const wave = (R, a, b, amp, phase, n = 2.5) => {
  const pts = [];
  for (let i = 0; i <= 60; i++) {
    const t = i / 60, q = R.lerp(a, b, t);
    pts.push([q[0], q[1] + amp * (1 - t) * Math.sin(phase + t * n * 2 * Math.PI)]);
  }
  R.path("M" + pts.map((q) => q[0].toFixed(1) + " " + q[1].toFixed(1)).join("L"), { stroke: R.C.eq, width: 5 });
};

// Replace the straight torso with a curve from hip to shoulder through control point `ctrl`
// (use as the `mid` callback of R.fig). Torso muscles are repainted along the curve.
const curvedTorso = (R, J, ctrl, under) => {
  const C = R.C, W = R.Wd.torso;
  R.line(J.hip, J.sho, W + 4, C.bg);
  if (under) under();
  const q = (t) => [(1 - t) ** 2 * J.hip[0] + 2 * t * (1 - t) * ctrl[0] + t * t * J.sho[0], (1 - t) ** 2 * J.hip[1] + 2 * t * (1 - t) * ctrl[1] + t * t * J.sho[1]];
  const dq = (t) => [2 * (1 - t) * (ctrl[0] - J.hip[0]) + 2 * t * (J.sho[0] - ctrl[0]), 2 * (1 - t) * (ctrl[1] - J.hip[1]) + 2 * t * (J.sho[1] - ctrl[1])];
  const f = (n) => n.toFixed(1);
  R.path(`M${f(J.hip[0])} ${f(J.hip[1])}Q${f(ctrl[0])} ${f(ctrl[1])} ${f(J.sho[0])} ${f(J.sho[1])}`, { stroke: C.near, width: W });
  (R.muscles || []).filter((m) => m.seg === "torso").forEach((m) => {
    const sg = (m.side === "front" ? 1 : m.side === "back" ? -1 : 0) * W * 0.2, pts = [];
    for (let i = 0; i <= 12; i++) {
      const t = m.t[0] + ((m.t[1] - m.t[0]) * i) / 12, p = q(t), d = dq(t), l = Math.hypot(...d);
      pts.push([p[0] - (d[1] / l) * sg, p[1] + (d[0] / l) * sg]);
    }
    R.path("M" + pts.map((p) => f(p[0]) + " " + f(p[1])).join("L"), { stroke: m.level === 1 ? C.m1 : C.m2, width: W * (m.w || 0.5) });
  });
  R.line(J.sho, J.nk, R.Wd.neck, C.near);
  R.circle(J.hd, R.L.head, { fill: C.near });
};
// Midpoint of hip-shoulder pushed sideways by `k` (negative: towards the back when facing right).
const bow = (R, J, k) => { const m = R.lerp(J.hip, J.sho, 0.5), a = R.ang(J.hip, J.sho) - 90; return R.add(m, a, k); };
const mat = (R, x, y, w, h) => R.rect(x, y, w, h, { r: 10, fill: "#1F2226", stroke: R.C.floor, width: 3 });

export default {
  rowing_machine: {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const RAIL = FL - 26, SEAT = RAIL - 10;
      const machine = (xa) => {
        R.line([xa - 205, RAIL], [xa + 10, RAIL], 7, C.eq3);
        R.line([xa - 205, RAIL], [xa - 205, FL + 2], 7, C.eq3);
        R.line([xa + 30, FL - 30], [xa + 30, FL + 2], 7, C.eq3);
        R.line([xa - 2, RAIL], [xa + 14, FL - 66], 6, C.eq3); // foot stretcher
        R.circle([xa + 34, FL - 52], 24, { fill: C.eq2, stroke: C.eq3, width: 4 });
      };
      const seat = (x) => R.rect(x - 22, SEAT - 6, 44, 10, { r: 4, fill: C.eq2, stroke: C.eq3, width: 3 });
      const pose = (xa, hx, torso, handle, bend) => {
        const hip = [hx, SEAT - 14], an = [xa + 2, FL - 48];
        const leg = legTo(R, hip, an, -1, 30);
        return { torso, head: torso * 0.7, n: { leg, armTo: () => handle, bend, handA: null }, pin: ["hip", ...hip] };
      };
      const xa1 = 250, xa2 = 588;
      const A = pose(xa1, xa1 - 84, 30, [xa1 + 8, FL - 96], 1);
      const B0 = pose(xa2, xa2 - 124, -24, [0, 0], 1);
      const Jb = J0(R, B0), bk = R.dv(-24 + 90);
      const B = pose(xa2, xa2 - 124, -24, R.mv(R.lerp(Jb.hip, Jb.sho, 0.62), bk, 24), 1);
      const chain = (xa) => (J) => R.line([xa + 18, FL - 62], J.hnn, 2.5, C.cable);
      machine(xa1); seat(xa1 - 84);
      R.fig(A, chain(xa1), (J) => R.eq.handle(J.hnn));
      machine(xa2); seat(xa2 - 124);
      const J2 = R.fig(B, chain(xa2), (J) => R.eq.handle(J.hnn));
      R.arrow([[J2.hip[0] + 40, FL - 132], [J2.hip[0] - 20, FL - 132]]);
    },
  },

  "bike.stationary": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C, cx = 332, cy = FL - 62, cr = 24;
      R.floor(FL);
      const hip = [cx - 44, FL - 158], bar = [cx + 74, FL - 176];
      // frame
      R.line([cx - 90, FL - 2], [cx + 110, FL - 2], 8, C.eq3);
      R.line([cx - 96, FL - 2], [cx - 30, FL - 118], 8, C.eq3);
      R.line([cx, cy], [hip[0] + 2, FL - 140], 7, C.eq3);
      R.line([cx + 68, FL - 2], [cx + 62, FL - 150], 8, C.eq3);
      R.line([cx + 62, FL - 150], [bar[0], bar[1]], 7, C.eq3);
      R.line([cx, cy], [cx + 64, FL - 112], 7, C.eq3);
      R.circle([cx + 66, FL - 52], 34, { fill: C.eq2, stroke: C.eq3, width: 4 });
      R.circle([cx, cy], 8, { fill: C.eq3 });
      const ped = (a) => R.add([cx, cy], a, cr);
      const an = (a) => R.mv(ped(a), [-1, -0.6], 9);
      const pose = { torso: 42, head: 60, n: { leg: legTo(R, hip, an(110), -1, 110), armTo: () => bar, bend: 1 }, f: { leg: legTo(R, hip, an(290), -1, 110), armTo: () => [bar[0] - 4, bar[1] - 3], bend: 1 }, pin: ["hip", ...hip] };
      const crank = (a, c) => { R.line([cx, cy], ped(a), 5, c); R.line(R.mv(ped(a), [1, 0], -8), R.mv(ped(a), [1, 0], 8), 5, c); };
      R.fig(pose, () => { crank(290, C.eq3); R.rect(hip[0] - 24, FL - 150, 40, 10, { r: 4, fill: C.eq2, stroke: C.eq3, width: 3 }); }, () => { crank(110, C.eq); R.eq.handle(bar, 90); });
      arcArrow(R, [cx, cy], 40, 115, 245);
    },
  },

  ski_erg: {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const tower = (tx) => {
        R.line([tx - 30, FL - 2], [tx + 30, FL - 2], 8, C.eq3);
        R.eq.tower(tx, 34, FL - 2, 20);
        R.eq.pulley([tx - 12, 46]);
      };
      const cord = (tx) => (J) => { R.line([tx - 12, 46], J.hnf, 2.5, C.cable); };
      const cordN = (tx) => (J) => { R.line([tx - 12, 46], J.hnn, 2.5, C.cable); R.eq.handle(J.hnn, 0); };
      const tx1 = 260, tx2 = 600;
      const A = { torso: 2, head: 4, n: { leg: [172, 186, 90], arm: [56, 56, 56] }, f: { leg: [172, 186, 90], arm: [60, 60, 60] }, pin: ["ann", tx1 - 108, FL - FT(R)] };
      const B = { torso: 58, head: 70, n: { leg: [160, 196, 90], arm: [196, 196, 196] }, f: { leg: [160, 196, 90], arm: [200, 200, 200] }, pin: ["ann", tx2 - 150, FL - FT(R)] };
      tower(tx1); R.fig(A, cord(tx1), cordN(tx1));
      tower(tx2); const J2 = R.fig(B, cord(tx2), cordN(tx2));
      R.arrow([[J2.sho[0] + 36, J2.sho[1] - 80], [J2.sho[0] + 50, J2.sho[1] - 20], [J2.hnn[0] + 30, J2.hnn[1] - 6]]);
    },
  },

  run: {
    view: "side",
    draw(R) {
      const FL = 290;
      R.floor(FL);
      const belt = treadmill(R, 150, 470, FL);
      const P = { torso: 10, head: 16, n: { leg: [172, 186, 92], arm: [150, 62, 62] }, f: { leg: [205, 288, 200], arm: [212, 120, 120] }, pin: ["ann", 318, belt(0.52)[1] - FT(R)] };
      R.fig(P);
      R.arrow([[296, FL - 26], [176, FL - 26]]);
    },
  },

  "walk.incline": {
    view: "side",
    draw(R) {
      const FL = 306, inc = 7;
      R.floor(FL);
      const belt = treadmill(R, 130, 460, FL, inc), b0 = belt(0), b1 = belt(1);
      const yAt = (x) => b0[1] + ((b1[1] - b0[1]) * (x - b0[0])) / (b1[0] - b0[0]);
      const an = belt(0.48);
      const P0 = (t) => ({ torso: 12, head: 14, n: { leg: [158, 172, 82 - inc], arm: [152, 120, 120] }, f: { leg: [t, t + 10, 116 - inc], arm: [206, 160, 160] }, pin: ["ann", an[0], an[1] - FT(R) - 2] });
      const P = R.solve(P0, (J) => J.tof[1] - yAt(J.tof[0]), -2, 190, 225);
      R.fig(P);
      const a = belt(0.3), c = belt(0.06);
      R.arrow([[a[0], a[1] - 14], [c[0], c[1] - 14]]);
    },
  },

  stair_climber: {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const x0 = 200, d = 62, h = 36;
      // staircase going up to the right, column and rails at the front
      R.line([x0 + 3 * d + 34, FL + 2], [x0 + 3 * d + 30, FL - 200], 14, C.eq3);
      R.poly([[x0, FL], [x0, FL - h], [x0 + d, FL - h], [x0 + d, FL - 2 * h], [x0 + 2 * d, FL - 2 * h], [x0 + 2 * d, FL - 3 * h], [x0 + 3 * d, FL - 3 * h], [x0 + 3 * d, FL]], { fill: C.eq2, stroke: C.eq3, width: 3 });
      const rail = FL - 178;
      R.line([x0 + 3 * d + 30, rail], [x0 + 2 * d - 30, rail], 8, C.eq3);
      const anF = [x0 + d * 0.45, FL - h - FT(R)], anN = [x0 + d * 1.45, FL - 2 * h - FT(R)];
      const hip = [x0 + d * 0.95, FL - 164];
      const P = { torso: 10, head: 12, n: { leg: legTo(R, hip, anN, -1, 90), armTo: () => [hip[0] + 64, rail - 2], bend: 1 }, f: { leg: legTo(R, hip, anF, -1, 90), armTo: () => [hip[0] + 60, rail - 4], bend: 1 }, pin: ["hip", ...hip] };
      const J = R.fig(P, null, (J) => R.eq.handle(J.hnn, 90));
      R.arrow([[x0 + 2 * d + 10, FL - 3 * h - 26], [x0 + 3 * d - 6, FL - 3 * h - 56]]);
    },
  },

  jump_rope: {
    view: "front",
    draw(R) {
      const FL = 296, C = R.C;
      R.floor(FL);
      const base = (x, y, feet) => ({ front: true, torso: 0, head: 0, n: { leg: [181, 179, feet[0]], arm: [196, 228, 228] }, f: { leg: [179, 181, feet[1]], arm: [164, 132, 132] }, pin: ["ann", x, y] });
      const rope = (apexY) => (J) => {
        const a = J.hnn, b = J.hnf, cy = 2 * apexY - a[1];
        R.path(`M${a[0]} ${a[1]}Q${(a[0] + b[0]) / 2} ${cy} ${b[0]} ${b[1]}`, { stroke: C.eq, width: 3 });
        R.eq.handle(a, 0); R.eq.handle(b, 0);
      };
      const A = base(196, FL - FT(R), [250, 110]);
      const B = base(470, FL - 26, [205, 155]);
      const Ja = J0(R, A), Jb = J0(R, B);
      R.fig(A, rope(Ja.hd[1] - R.L.head - 20));
      R.fig(B, null, rope(FL - 2));
      R.arrow([[Jb.hnf[0] + 50, Jb.hnf[1] + 30], [Jb.hnf[0] + 50, Jb.hnf[1] - 30]]);
    },
  },

  "battle_rope.wave": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const pose = (x, up) => {
        const p0 = { torso: 22, head: 18, n: { leg: [146, 200, 90], arm: [150, 90, 90] }, pin: ["ann", x, FL - FT(R)] };
        const J = J0(R, p0), tgt = up ? [J.sho[0] + 58, J.sho[1] - 4] : [J.hip[0] + 56, J.hip[1] + 6];
        return { ...p0, n: { ...p0.n, armTo: () => tgt, bend: 1, handA: 90 }, f: { leg: [168, 192, 90], armTo: () => [tgt[0] - 3, tgt[1] - 2], bend: 1, handA: 90 } };
      };
      const anchor = (x) => R.rect(x - 12, FL - 22, 24, 22, { r: 4, fill: C.eq2, stroke: C.eq3, width: 3 });
      const draw = (x, ax, up) => {
        anchor(ax);
        const J = R.fig(pose(x, up), (J) => wave(R, J.hnf, [ax, FL - 12], 26, up ? 0 : Math.PI, 2.2), (J) => wave(R, J.hnn, [ax, FL - 12], 26, up ? 0 : Math.PI, 2.2));
        return J;
      };
      const J1 = draw(64, 300, true), J2 = draw(390, 626, false);
      R.arrow([[J1.hnn[0] + 30, J1.hnn[1] - 44], [J1.hnn[0] + 30, J1.hnn[1] + 0]].reverse(), { both: true });
    },
  },

  "sled.push": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const sx = 400, hand = [sx - 14, FL - 122];
      const base = { torso: 64, head: 74, n: { leg: [130, 196, 100], arm: [100, 100, 100] }, f: { leg: [214, 222, 150], arm: [104, 104, 104] }, pin: ["hnn", hand[0] + 2, hand[1]] };
      let P = toesDown(R, base, FL, "tof");
      const J = J0(R, P);
      P = { ...P, n: { ...P.n, leg: legTo(R, J.hip, [J.hip[0] + 42, FL - FT(R)], -1, 100) } };
      R.fig(P, () => sled(R, sx, FL, true));
      R.arrow([[sx + 10, FL - 150], [sx + 90, FL - 150]]);
    },
  },

  "sled.drag": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const sx = 70, an = [380, FL - FT(R)];
      const P0 = (t) => ({ torso: 26, head: 24, n: { leg: [148, 178, 90], arm: [212, 160, 160] }, f: { leg: [t, t + 22, 150], arm: [150, 120, 120] }, pin: ["ann", ...an] });
      const P = R.solve(P0, (J) => J.tof[1], FL - 5 * R.S, 190, 230);
      R.fig(P, (J) => { sled(R, sx, FL, false); R.line([sx + 108, FL - 14], J.hip, 3, C.cable); }, (J) => R.rect(J.hip[0] - 15, J.hip[1] - 6, 30, 12, { r: 4, fill: C.eq2, stroke: C.eq, width: 3 }));
      const J = J0(R, P);
      R.arrow([[J.hd[0] + 40, J.hd[1] + 10], [J.hd[0] + 110, J.hd[1] + 10]]);
    },
  },

  "sled.drag.backward": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const sx = 440, an = [300, FL - FT(R)];
      const P0 = (t) => ({ torso: -4, head: 2, n: { leg: [t, t + 14, 96], armTo: () => [sx + 14, FL - 112], bend: 1 }, f: { leg: [142, 206, 90], armTo: () => [sx + 10, FL - 114], bend: 1 }, pin: ["anf", ...an] });
      const P = R.solve(P0, (J) => J.ton[1], FL - 5 * R.S, 180, 230);
      const strap = (h) => (J) => R.line(J[h], [sx + 24, FL - 22], 3, C.cable);
      R.fig(P, (J) => { sled(R, sx, FL, false); strap("hnf")(J); }, strap("hnn"));
      const J = J0(R, P);
      R.arrow([[J.hd[0] - 40, J.hd[1] + 30], [J.hd[0] - 110, J.hd[1] + 30]]);
    },
  },

  burpee: {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const sq0 = (t) => ({ torso: t, head: t - 10, n: { leg: [72, 206, 90], arm: [172, 172, 100] }, pin: ["ann", 86, FL - FT(R)] });
      const A = R.solve(sq0, (J) => J.hnn[1], FL - 6, 10, 80);
      const B = toesDown(R, { torso: 71, head: 74, n: { arm: [180, 180, 95], leg: [251, 251, 168] }, pin: ["wrn", 420, FL - 6] }, FL);
      const Cp = { torso: 0, head: 0, n: { leg: [174, 188, 140], arm: [62, 62, 62] }, f: { leg: [178, 186, 140], arm: [68, 68, 68] }, pin: ["ann", 516, FL - FT(R) - 12] };
      R.fig(A); R.fig(B); const J3 = R.fig(Cp);
      R.arrow([[J3.ann[0] + 64, FL - 20], [J3.ann[0] + 64, FL - 80]]);
    },
  },

  mountain_climber: {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      const mk = (x, nl, fl, key) => toesDown(R, { torso: 72, head: 76, n: { arm: [180, 180, 95], leg: nl }, f: { arm: [180, 180, 95], leg: fl }, pin: ["wrn", x, FL - 6] }, FL, key);
      const tuck = [106, 248, 170], back = [251, 251, 168];
      const A = mk(282, tuck, back, "tof"), B = mk(590, back, tuck, "ton");
      const J1 = R.fig(A); R.fig(B);
      R.arrow([[J1.hip[0] - 40, J1.hip[1] - 46], [J1.hip[0] + 30, J1.hip[1] - 46]]);
    },
  },

  high_knees: {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const up = [96, 178, 112], sup = [180, 184, 120];
      const A = { torso: 3, head: 5, n: { leg: up, arm: [214, 120, 120] }, f: { leg: sup, arm: [150, 52, 52] }, pin: ["tof", 200, FL - 5 * R.S] };
      const B = { torso: 3, head: 5, n: { leg: sup, arm: [150, 52, 52] }, f: { leg: up, arm: [214, 120, 120] }, pin: ["ton", 470, FL - 5 * R.S] };
      const J1 = R.fig(A); R.fig(B);
      R.arrow([[J1.knn[0] + 34, J1.ann[1] + 10], [J1.knn[0] + 34, J1.knn[1] - 6]]);
    },
  },

  shuttle_run: {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const A = { torso: 26, head: 20, n: { leg: [112, 196, 104], arm: [222, 146, 146] }, f: { leg: [212, 240, 160], arm: [128, 40, 40] }, pin: ["tof", 120, FL - 5 * R.S] };
      const B0 = (t) => ({ torso: 80, head: 70, n: { leg: [98, 196, 90], armTo: () => [552, FL - 8], handA: 110 }, f: { leg: [t, t + 28, 160], arm: [222, 150, 150] }, pin: ["ann", 500, FL - FT(R)] });
      const B = R.solve(B0, (J) => J.tof[1], FL - 5 * R.S, 200, 250);
      R.poly([[558, FL + 2], [566, FL - 20], [574, FL + 2]], { fill: C.eq3 });
      R.fig(A); R.fig(B);
      R.arrow([[150, 40], [520, 40]], { both: true });
    },
  },

  bear_crawl: {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      const mk = (x, flip) => {
        const step = { arm: [164, 168, 100], leg: [146, 258, 196] }, sup = { arm: [180, 180, 95], leg: [166, 264, 196] };
        const n = flip ? step : sup, f = flip ? sup : step;
        const p0 = (t) => ({ torso: 92, head: 102, n: { ...n, leg: [n.leg[0], t, 196] }, f: { ...f, leg: [f.leg[0], t, 196] }, pin: ["hip", x, 0] });
        // Hip height: support hand on the floor; then shin angle: toes on the floor.
        const p1 = (y) => { const p = p0(262); return { ...p, pin: ["hip", x, y] }; };
        const hand = flip ? "wrf" : "wrn";
        const q = R.solve(p1, (J) => J[hand][1], FL - 6, FL - 160, FL - 20);
        return R.solve((t) => ({ ...q, n: { ...q.n, leg: [q.n.leg[0], t, 196] }, f: { ...q.f, leg: [q.f.leg[0], t, 196] } }), (J) => J.tof[1], FL - 5 * R.S, 220, 290);
      };
      R.fig(mk(130, false)); const J2 = R.fig(mk(430, true));
      R.arrow([[J2.sho[0] - 20, J2.hd[1] - 40], [J2.sho[0] + 50, J2.hd[1] - 40]]);
    },
  },

  hip_openers: {
    view: "front",
    draw(R) {
      // Seen from the front and a little above, so the floor is a mat: the leg pointing at the
      // viewer is drawn going down, the shin pointing away goes up.
      mat(R, 28, 150, 608, 150);
      const seat = (x, s) => ({ front: true, torso: 0, head: 0,
        n: s < 0 ? { leg: [214, 94, 100], ls: 0.75, arm: [204, 196, 196] } : { leg: [262, 336, 270], ls: 0.8, arm: [204, 196, 196] },
        f: s < 0 ? { leg: [98, 24, 90], ls: 0.8, arm: [156, 164, 164] } : { leg: [146, 266, 260], ls: 0.75, arm: [156, 164, 164] },
        pin: ["hip", x, 232] });
      R.fig(seat(176, -1)); R.fig(seat(488, 1));
      R.arrow([[196, 96], [332, 40], [468, 96]], { both: true });
    },
  },

  cat_cow: {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      const quad = (x, head) => R.solve((t) => ({ torso: t, head, n: { leg: [180, 270, 270], arm: [180, 180, 95] }, pin: ["knn", x, FL - R.Wd.sh / 2] }), (J) => J.wrn[1], FL - 6, 60, 120);
      R.fig(quad(150, 160), null, null, (J) => curvedTorso(R, J, bow(R, J, 46)));
      const J2 = R.fig(quad(430, 40), null, null, (J) => curvedTorso(R, J, bow(R, J, -30)));
      R.arrow([[296, 70], [384, 70]], { both: true });
    },
  },

  "thoracic_rotation.open_book": {
    view: "side",
    draw(R) {
      // Seen from the front: lying on the side, head left. Knees and arms point at the viewer
      // (drawn short); then the top arm opens up and over.
      const FL = 262;
      R.floor(FL);
      const side = (x, open) => ({ torso: 270, head: open ? 286 : 270,
        n: { leg: [98, 84, 110], ls: 0.8, arm: open ? [4, 4, 4] : [176, 176, 176], armScale: open ? 1 : 0.2 },
        f: { leg: [100, 88, 110], ls: 0.8, arm: [184, 184, 184], armScale: 0.2 }, pin: ["sho", x, FL - R.Wd.torso / 2 - 1] });
      R.fig(side(70, false)); const J2 = R.fig(side(390, true));
      R.arrow([[J2.sho[0] + 34, FL - 40], [J2.sho[0] + 80, J2.sho[1] - 70], [J2.sho[0] + 28, J2.sho[1] - 104]]);
    },
  },

  "thoracic_extension.foam_roller": {
    view: "side",
    draw(R) {
      const FL = 262, rr = 17, top = FL - 2 * rr - R.Wd.torso / 2;
      R.floor(FL);
      const pose = (x, t, hd, bend = -1) => {
        const hip = [x, FL - 15], an = [x + 100, FL - FT(R)];
        return { torso: t, head: hd, n: { leg: legTo(R, hip, an, -1, 90), armTo: (J) => [J.hd[0] + 4, J.hd[1] + 6], bend, handA: null }, pin: ["hip", ...hip] };
      };
      // Rest the torso on the roller (A), then arch over it (B).
      const rx = (x) => x - 54;
      const A = R.solve((t) => pose(170, t, t + 8), (J) => { const k = (J.hip[0] - rx(170)) / (J.hip[0] - J.sho[0]); return R.lerp(J.hip, J.sho, k)[1]; }, top, 280, 330);
      const B = pose(480, 277, 252, 1);
      R.fig(A, () => roller(R, [rx(170), FL - rr], rr));
      const J2 = R.fig(B, null, null, (J) => curvedTorso(R, J, [rx(480) + 4, 2 * top - (J.hip[1] + J.sho[1]) / 2 + 4], () => roller(R, [rx(480), FL - rr], rr)));
      R.arrow([[J2.hd[0] - 6, J2.hd[1] - 62], [J2.hd[0] - 34, J2.hd[1] - 22]]);
    },
  },

  "stretch.couch": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const wx = 150;
      wall(R, wx - 8, 40, FL + 2);
      const P0 = (t) => ({ torso: 2, head: 4, n: { leg: [t, 352, 300], arm: [160, 150, 150] }, f: { leg: [140, 180, 90], arm: [164, 154, 154] }, pin: ["knn", wx + 30, FL - R.Wd.sh / 2] });
      let P = R.solve(P0, (J) => J.hip[0] - (wx + 66), 0, 150, 220);
      const J = J0(R, P);
      P = { ...P, f: { ...P.f, leg: legTo(R, J.hip, [J.hip[0] + 70, FL - FT(R)], -1, 90) } };
      const Jf = J0(R, P);
      P = { ...P, n: { ...P.n, armTo: () => [Jf.knf[0] - 4, Jf.knf[1] - 8], bend: 1 }, f: { ...P.f, armTo: () => [Jf.knf[0] + 2, Jf.knf[1] - 10], bend: 1 } };
      R.fig(P);
    },
  },

  "stretch.hip_flexor.half_kneeling": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const kn = [260, FL - R.Wd.sh / 2];
      const P0 = (t) => ({ torso: -2, head: 0, n: { leg: [t, 270, 270], arm: [180, 150, 150] }, f: { leg: [140, 180, 90], arm: [180, 150, 150] }, pin: ["knn", ...kn] });
      let P = R.solve(P0, (J) => J.hip[0] - (kn[0] + 30), 0, 150, 220);
      const J = J0(R, P);
      P = { ...P, f: { ...P.f, leg: legTo(R, J.hip, [J.hip[0] + 70, FL - FT(R)], -1, 90) } };
      const Jf = J0(R, P);
      P = { ...P, n: { ...P.n, armTo: () => [Jf.knf[0] - 6, Jf.knf[1] - 8], bend: 1 }, f: { ...P.f, armTo: () => [Jf.knf[0], Jf.knf[1] - 10], bend: 1 } };
      const J2 = R.fig(P);
      R.arrow([[J2.hip[0] - 70, J2.hip[1] - 10], [J2.hip[0] - 26, J2.hip[1] - 10]]);
    },
  },

  "stretch.pigeon": {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      // Near leg: front leg, thigh forward on the floor, shin folded across (hidden behind it).
      const leg = { n: [94, 266, 266], f: [262, 270, 268] };
      const A = { torso: 2, head: 4, n: { leg: leg.n, arm: [176, 176, 100] }, f: { leg: leg.f, arm: [184, 184, 100] }, pin: ["hip", 168, FL - 20] };
      const B = { torso: 76, head: 90, n: { leg: leg.n, arm: [132, 94, 94] }, f: { leg: leg.f, arm: [136, 96, 96] }, pin: ["hip", 440, FL - 20] };
      const J1 = R.fig(A); R.fig(B);
      R.arrow([[J1.hd[0] + 40, J1.hd[1] - 6], [J1.hd[0] + 104, J1.hd[1] + 4], [J1.hd[0] + 130, J1.hd[1] + 60]]);
    },
  },

  "stretch.hamstring": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const mk = (x, torso, arms) => {
        const p0 = (t) => ({ torso, head: torso + 6, n: { leg: [t, t, 36], arm: arms }, f: { leg: [184, 196, 90], arm: arms }, pin: ["anf", x, FL - FT(R)] });
        const p = R.solve(p0, (J) => J.ann[1], FL - FT(R) - 2, 120, 175);
        const J = J0(R, p), k = R.lerp(J.hipn, J.knn, 0.72);
        return { ...p, n: { ...p.n, armTo: () => k, bend: 1 }, f: { ...p.f, armTo: () => [k[0] + 2, k[1] - 4], bend: 1 } };
      };
      R.fig(mk(160, 6, [180, 180, 180])); const J2 = R.fig(mk(450, 58, [180, 180, 180]));
      R.arrow([[J2.hd[0] - 34, J2.hd[1] - 70], [J2.hd[0] + 20, J2.hd[1] - 60], [J2.hd[0] + 40, J2.hd[1] - 20]]);
    },
  },

  adductor_rock_back: {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      // Far leg kneels; the near leg is straight out to the side (towards the viewer), so it
      // looks short and lands under the hip.
      const mk = (x, back) => {
        const p0 = (t) => ({ torso: t, head: t + 8, n: { leg: [180, 180, 90], ls: 0.5 }, f: { leg: [180 + back, 270, 270] }, pin: ["knf", x, FL - R.Wd.sh / 2] });
        const p1 = (t) => { const p = p0(t); return { ...p, n: { ...p.n, arm: [180 + back * 0.7, 180 + back * 0.7, 95] }, f: { ...p.f, arm: [182 + back * 0.7, 182 + back * 0.7, 95] } }; };
        const p = R.solve(p1, (J) => J.wrn[1], FL - 6, 50, 120);
        const J = J0(R, p);
        return { ...p, n: { ...p.n, ls: (FL - FT(R) - J.hip[1]) / (R.L.th + R.L.sh) } };
      };
      R.fig(mk(160, 0)); const J2 = R.fig(mk(470, 42));
      R.arrow([[J2.hip[0] + 10, J2.hip[1] - 50], [J2.hip[0] - 60, J2.hip[1] - 50]]);
    },
  },

  "squat.deep_hold": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const p0 = { torso: 34, head: 14, n: { leg: [70, 208, 90] }, f: { leg: [74, 206, 90] }, pin: ["ann", 320, FL - FT(R)] };
      const J = J0(R, { ...p0, n: { ...p0.n, arm: [180, 180, 180] }, f: { ...p0.f, arm: [180, 180, 180] } });
      const tgt = [J.knn[0] + 8, J.sho[1] + 22];
      R.fig({ ...p0, n: { ...p0.n, armTo: () => tgt, bend: 1, handA: 20 }, f: { ...p0.f, armTo: () => [tgt[0] + 2, tgt[1] - 2], bend: 1, handA: 20 } });
    },
  },

  "ankle_dorsiflexion.knee_to_wall": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const mk = (wx, sh) => {
        const an = [wx - 58, FL - FT(R)];
        if (sh == null) sh = 180 + (Math.asin((58 - R.Wd.sh / 2 - 8) / R.L.sh) * 180) / Math.PI;
        const p0 = (t) => ({ torso: 6, head: 8, n: { leg: [t, sh, 90] }, f: { leg: [204, 270, 270] }, pin: ["ann", ...an] });
        const pa = (t) => { const p = p0(t); return { ...p, n: { ...p.n, arm: [90, 90, 90] }, f: { ...p.f, arm: [90, 90, 90] } }; };
        const p = R.solve(pa, (J) => J.knf[1], FL - R.Wd.sh / 2, 60, 140);
        const J = J0(R, p), h = [wx - 12, J.sho[1] + 24];
        return { ...p, n: { ...p.n, armTo: () => h, bend: 1, handA: 0 }, f: { ...p.f, armTo: () => [h[0], h[1] - 4], bend: 1, handA: 0 } };
      };
      const w1 = 280, w2 = 610;
      wall(R, w1, 36, FL + 2); wall(R, w2, 36, FL + 2);
      R.fig(mk(w1, 182)); const J2 = R.fig(mk(w2, null));
      R.arrow([[J2.knn[0] - 50, J2.knn[1] - 58], [J2.knn[0] - 12, J2.knn[1] - 30]]);
    },
  },

  childs_pose: {
    view: "side",
    draw(R) {
      const FL = 250;
      R.floor(FL);
      const p0 = (t) => ({ torso: t, head: t + 10, n: { leg: [104, 270, 270], arm: [96, 92, 92] }, f: { leg: [104, 270, 270], arm: [98, 94, 94] }, pin: ["knn", 300, FL - R.Wd.sh / 2] });
      const P = R.solve(p0, (J) => J.hd[1], FL - R.L.head, 90, 140);
      const J = J0(R, P);
      R.fig({ ...P, n: { ...P.n, armTo: () => [J.hd[0] + 96, FL - 6], handA: 92 }, f: { ...P.f, armTo: () => [J.hd[0] + 92, FL - 8], handA: 92 } });
    },
  },

  downward_dog: {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const p0 = (a) => ({ torso: 136, head: 150, n: { leg: [a, a, 96], arm: [136, 136, 98] }, f: { leg: [a - 3, a - 3, 96], arm: [139, 139, 98] }, pin: ["wrn", 470, FL - 6] });
      const P = R.solve(p0, (J) => J.ann[1], FL - FT(R) - 2, 180, 260);
      R.fig(P);
    },
  },

  "foam_roll.quads": {
    view: "side",
    draw(R) {
      const FL = 262, rr = 17;
      R.floor(FL);
      const mk = (x, k) => {
        const p0 = (a) => ({ torso: 96, head: 100, n: { leg: [a, a + 2, 200], arm: [180, 92, 92] }, f: { leg: [a + 2, a + 4, 200], arm: [182, 94, 94] }, pin: ["eln", x, FL - R.Wd.fa / 2] });
        const at = (J) => R.lerp(J.hip, J.knn, k);
        const p = R.solve(p0, (J) => at(J)[1] + R.Wd.th / 2 + 2 * rr, FL, 240, 290);
        const J = J0(R, p), c = at(J);
        return [p, [c[0], c[1] + R.Wd.th / 2 + rr]];
      };
      const [A, ca] = mk(250, 0.18), [B, cb] = mk(560, 0.85);
      R.fig(A, () => roller(R, ca, rr)); const J2 = R.fig(B, () => roller(R, cb, rr));
      R.arrow([[cb[0] - 30, J2.hip[1] - 50], [cb[0] + 50, J2.hip[1] - 50]]);
    },
  },

  "foam_roll.upper_back": {
    view: "side",
    draw(R) {
      const FL = 262, rr = 17, top = FL - 2 * rr - R.Wd.torso / 2;
      R.floor(FL);
      const mk = (x, k) => {
        // torso horizontal on the roller, hips lifted, feet flat
        const hip = [x, top + 2], an = [x + 100, FL - FT(R)];
        const p = { torso: 272, head: 282, n: { leg: legTo(R, hip, an, -1, 90), arm: [0, 0, 0] }, pin: ["hip", ...hip] };
        const J = J0(R, p), c = R.lerp(J.hip, J.sho, k), chest = R.lerp(J.hip, J.sho, 0.72);
        const arm = { armTo: () => [chest[0], chest[1] - 22], bend: -1, handA: null };
        return [{ ...p, n: { ...p.n, ...arm }, f: { leg: p.n.leg.map((a) => a + 3), ...arm } }, [c[0], FL - rr]];
      };
      const [A, ca] = mk(196, 0.55), [B, cb] = mk(490, 0.85);
      R.fig(A, () => roller(R, ca, rr)); const J2 = R.fig(B, () => roller(R, cb, rr));
      R.arrow([[J2.hip[0] - 90, J2.hip[1] - 70], [J2.hip[0] - 20, J2.hip[1] - 70]]);
    },
  },

  dead_hang: {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C, by = 34;
      R.floor(FL);
      R.line([236, by - 8], [236, FL + 2], 8, C.eq3); R.line([428, by - 8], [428, FL + 2], 8, C.eq3);
      R.eq.pullupBar([228, by], [436, by]);
      // Knees bent so the feet stay clear of the floor.
      const P = { torso: 0, head: 2, n: { leg: [162, 262, 236], arm: [10, 10, 10] }, f: { leg: [168, 268, 236], arm: [12, 12, 12] }, pin: ["hnn", 348, by + 4] };
      R.fig(P);
    },
  },

  thread_the_needle: {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      const legs = { n: { leg: [180, 270, 270] }, f: { leg: [182, 270, 270] } };
      // A: near arm threaded under the chest, shoulder near the floor, far hand supports.
      const A0 = { torso: 112, head: 150, n: { ...legs.n, arm: [226, 268, 268] }, f: { ...legs.f, arm: [180, 180, 95] }, pin: ["knn", 150, FL - R.Wd.sh / 2] };
      const Ja = J0(R, A0);
      const A = { ...A0, f: { ...A0.f, armTo: () => [Ja.shof[0] + 30, FL - 6], bend: -1, handA: 95 } };
      const B = R.solve((t) => ({ torso: t, head: 30, n: { ...legs.n, arm: [358, 358, 358] }, f: { ...legs.f, arm: [180, 180, 95] }, pin: ["knn", 450, FL - R.Wd.sh / 2] }), (J) => J.wrf[1], FL - 6, 60, 120);
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.sho[0] + 40, FL - 30], [J2.sho[0] + 70, J2.sho[1] - 30], [J2.sho[0] + 30, J2.sho[1] - 90]]);
    },
  },

  "stretch.cobra": {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      const legs = { leg: [268, 270, 262] };
      const mk = (x, t, hd, bend) => {
        const p = { torso: t, head: hd, n: { ...legs, arm: [180, 180, 90] }, f: { leg: [270, 272, 262], arm: [180, 180, 90] }, pin: ["hip", x, FL - 15] };
        const J = J0(R, p), h = [J.sho[0] + 8, FL - 6];
        return { ...p, n: { ...p.n, armTo: () => h, bend, handA: 92 }, f: { ...p.f, armTo: () => [h[0], h[1]], bend, handA: 92 } };
      };
      R.fig(mk(172, 86, 96, -1)); const J2 = R.fig(mk(484, 46, 30, -1));
      R.arrow([[J2.sho[0] + 50, FL - 20], [J2.sho[0] + 50, J2.hd[1] - 6]]);
    },
  },

  "stretch.figure_four": {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      const hip = [400, FL - 17];
      // Near leg: thigh pulled up, shin level. Far leg crossed over it, ankle resting on the
      // near knee, so the legs make a "4". Hands hold the near thigh.
      const base = { torso: 270, head: 274, n: { leg: [356, 86, 10] }, pin: ["hip", ...hip] };
      const J = J0(R, { ...base, n: { ...base.n, arm: [0, 0, 0] }, f: { leg: [0, 0, 0], arm: [0, 0, 0] } });
      const th = R.lerp(J.hipn, J.knn, 0.62);
      const grab = { armTo: () => th, bend: 1, handA: null };
      R.fig({ ...base, n: { ...base.n, ...grab }, f: { leg: legTo(R, hip, [J.knn[0] + 14, J.knn[1] - 4], 1, 20), ...grab } });
    },
  },

  "stretch.chest.doorway": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const P = { torso: 14, head: 18, n: { leg: [156, 186, 90], arm: [268, 0, 0] }, f: { leg: [198, 206, 112], arm: [266, 2, 2] }, pin: ["ann", 380, FL - FT(R)] };
      const J = J0(R, P);
      const post = J.eln[0];
      R.rect(post - 9, 28, 18, FL + 2 - 28, { r: 3, fill: C.eq2, stroke: C.eq3, width: 3 });
      R.fig(P);
      R.arrow([[J.sho[0] + 40, J.sho[1] + 20], [J.sho[0] + 100, J.sho[1] + 20]]);
    },
  },

  "band.pull_apart": {
    view: "front",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const stand = (x, arms) => ({ front: true, torso: 0, head: 0, n: { leg: [181, 179, 250], ...arms.n }, f: { leg: [179, 181, 110], ...arms.f }, pin: ["ann", x, FL - FT(R)] });
      const band = (J) => R.eq.cable(J.hnn, J.hnf, true);
      // A: arms straight forward (towards the viewer: short), B: arms out to the sides.
      const A = stand(170, { n: { arm: [176, 176, 176], armScale: 0.4 }, f: { arm: [184, 184, 184], armScale: 0.4 } });
      const B = stand(470, { n: { arm: [270, 270, 270] }, f: { arm: [90, 90, 90] } });
      R.fig(A, null, band); const J2 = R.fig(B, null, band);
      R.arrow([[J2.sho[0] - 30, J2.sho[1] - 46], [J2.sho[0] - 110, J2.sho[1] - 46]]);
      R.arrow([[J2.sho[0] + 30, J2.sho[1] - 46], [J2.sho[0] + 110, J2.sho[1] - 46]]);
    },
  },

  jumping_jack: {
    view: "front",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = { front: true, torso: 0, head: 0, n: { leg: [180, 180, 250], arm: [186, 180, 180] }, f: { leg: [180, 180, 110], arm: [174, 180, 180] }, pin: ["ann", 180, FL - FT(R)] };
      const B = { front: true, torso: 0, head: 0, n: { leg: [204, 200, 250], arm: [310, 316, 316] }, f: { leg: [156, 160, 110], arm: [50, 44, 44] }, pin: ["ann", 432, FL - FT(R)] };
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.shof[0] + 70, J2.shof[1] + 60], [J2.shof[0] + 100, J2.shof[1] + 0], [J2.hnf[0] + 22, J2.hnf[1] + 14]]);
    },
  },

  "stretch.worlds_greatest": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const mk = (x, up) => {
        const an = [x, FL - FT(R)], h = [x - 8, FL - 6];
        const p0 = (t) => ({ torso: 58, head: up ? 20 : 70, n: { leg: [100, 182, 90], arm: [180, 180, 90] }, f: { leg: [t, t + 22, 160], arm: [180, 180, 90] }, pin: ["ann", ...an] });
        const p1 = R.solve(p0, (J) => J.tof[1], FL - 5 * R.S, 200, 250);
        const p2 = R.solve((tt) => ({ ...p1, torso: tt }), (J) => Math.hypot(J.sho[0] - h[0], J.sho[1] - h[1]), R.L.ua + R.L.fa - 2, 40, 100);
        const sup = { armTo: () => h, bend: 1, handA: 90 };
        return { ...p2, n: up ? { ...p2.n, arm: [358, 358, 358] } : { ...p2.n, ...sup }, f: { ...p2.f, armTo: () => [h[0] - 4, h[1]], bend: 1, handA: 90 } };
      };
      R.fig(mk(210, false)); const J2 = R.fig(mk(520, true));
      R.arrow([[J2.sho[0] + 40, J2.sho[1] + 50], [J2.sho[0] + 62, J2.sho[1] - 20], [J2.sho[0] + 26, J2.sho[1] - 80]]);
    },
  },

  shoulder_dislocate: {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const stand = (x, a) => ({ torso: 0, head: 2, n: { leg: [180, 180, 90], arm: [a, a, a] }, f: { leg: [180, 180, 90], arm: [a + 2, a + 2, a + 2] }, pin: ["ann", x, FL - FT(R)] });
      const band = (J) => R.eq.cable(R.mv(J.hnf, [1, 0.67], -4), R.mv(J.hnn, [1, 0.67], 4), true);
      R.fig(stand(190, 156), null, band); const J2 = R.fig(stand(470, 206), null, band);
      arcArrow(R, J2.sho, 68, 64, -64);
    },
  },

  wall_slide: {
    view: "front",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      mat(R, 40, 24, 584, FL - 24);
      const stand = (x, n, f) => ({ front: true, torso: 0, head: 0, n: { leg: [182, 178, 250], arm: n }, f: { leg: [178, 182, 110], arm: f }, pin: ["ann", x, FL - FT(R)] });
      R.fig(stand(190, [246, 356, 356], [114, 4, 4]));
      const J2 = R.fig(stand(470, [312, 312, 312], [48, 48, 48]));
      R.arrow([[J2.hnf[0] + 40, J2.shof[1] + 40], [J2.hnf[0] + 40, J2.hnf[1] + 20]]);
    },
  },

  "push_up.scapular": {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      const mk = (x, k) => toesDown(R, { torso: 76, head: 80, n: { arm: [180, 180, 95], armScale: k, leg: [254, 254, 168] }, pin: ["wrn", x, FL - 6] }, FL);
      R.fig(mk(290, 0.9), null, null, (J) => curvedTorso(R, J, bow(R, J, 10)));
      const J2 = R.fig(mk(600, 1.02), null, null, (J) => curvedTorso(R, J, bow(R, J, -12)));
      const c = R.lerp(J2.hip, J2.sho, 0.72);
      R.arrow([[c[0], c[1] - 24], [c[0], c[1] - 70]]);
    },
  },

  inchworm: {
    view: "side",
    draw(R) {
      const FL = 290;
      R.floor(FL);
      const A = R.solve((t) => ({ torso: t, head: t + 20, n: { leg: [180, 180, 90], arm: [178, 178, 92] }, f: { leg: [182, 182, 90], arm: [182, 182, 92] }, pin: ["ann", 110, FL - FT(R)] }), (J) => J.wrn[1], FL - 6, 90, 175);
      const B = toesDown(R, { torso: 72, head: 76, n: { arm: [180, 180, 95], leg: [252, 252, 168] }, pin: ["wrn", 560, FL - 6] }, FL);
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.wrn[0] - 80, FL - 16], [J2.wrn[0] - 26, FL - 16]]);
    },
  },

  leg_swing: {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const mk = (x, leg) => {
        const p = { torso: 0, head: 2, n: { leg, arm: [200, 170, 170] }, f: { leg: [180, 180, 90], arm: [0, 0, 0] }, pin: ["anf", x, FL - FT(R)] };
        const J = J0(R, p), h = [J.sho[0] + 46, J.hip[1] - 6];
        return [{ ...p, f: { ...p.f, armTo: () => h, bend: 1, handA: 0 } }, h];
      };
      const post = (h) => R.line([h[0] + 8, 70], [h[0] + 8, FL + 2], 10, C.eq3);
      const [A, ha] = mk(180, [214, 228, 150]), [B, hb] = mk(450, [126, 136, 60]);
      R.fig(A, () => post(ha)); const J2 = R.fig(B, () => post(hb));
      R.arrow([[J2.hip[0] - 50, FL - 30], [J2.hip[0] + 10, FL - 4], [J2.ann[0] + 6, J2.ann[1] + 30]]);
    },
  },

  arm_circle: {
    view: "front",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const J = R.fig({ front: true, torso: 0, head: 0, n: { leg: [184, 180, 250], arm: [270, 270, 270] }, f: { leg: [176, 180, 110], arm: [90, 90, 90] }, pin: ["ann", 332, FL - FT(R)] });
      arcArrow(R, R.mv(J.hnn, [1, 0], -4), 30, 20, 300);
      arcArrow(R, R.mv(J.hnf, [1, 0], 4), 30, 340, 60);
    },
  },

  "stretch.quad": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const wx = 420;
      wall(R, wx, 40, FL + 2);
      const p = { torso: 2, head: 4, n: { leg: [194, 344, 268], arm: [0, 0, 0] }, f: { leg: [180, 180, 90], arm: [0, 0, 0] }, pin: ["anf", 320, FL - FT(R)] };
      const J = J0(R, p);
      R.fig({ ...p, n: { ...p.n, armTo: () => R.mv(J.ann, [1, 0], -2), bend: -1, handA: null }, f: { ...p.f, armTo: () => [wx - 12, J.sho[1] + 10], bend: 1, handA: 0 } });
    },
  },
};
