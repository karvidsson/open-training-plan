// Core, carry and power exercises.
// Conventions: prone figures face right (torso ~90), supine figures lie head-left (torso ~270),
// so the rig's "front" side (muscles) faces the floor or the ceiling correctly.
const FT = (R) => R.Wd.ft / 2;
const SH = 5.2; // far limbs are drawn this much higher (and 7.8 left) than their joints
const ST = [180, 180, 90]; // standing leg
const str = (a) => [a, a, a];

// Rotate a whole pose (torso, head, legs) by d degrees.
const rot = (p, d) => ({
  ...p, torso: p.torso + d, head: (p.head ?? p.torso) + d,
  n: { ...p.n, leg: p.n.leg.map((a) => a + d) },
  ...(p.f ? { f: { ...p.f, leg: p.f.leg.map((a) => a + d) } } : {}),
});
// Rotate until the near toe touches the floor.
const toesDown = (R, p, FL, lo = -30, hi = 30) => R.solve((d) => rot(p, d), (J) => J.ton[1], FL - 2, lo, hi);

// Kettlebell with its handle at h, bell hanging in direction a (180 = down).
function kb(R, h, a = 180, r = 13) {
  const u = R.dv(a), p = R.dv(a + 90), at = (x, y) => [h[0] + p[0] * x + u[0] * y, h[1] + p[1] * x + u[1] * y];
  const l = at(8, 9), c = at(0, -10), rr = at(-8, 9), f = (q) => q[0].toFixed(1) + " " + q[1].toFixed(1);
  R.path(`M${f(l)}Q${f(c)} ${f(rr)}`, { stroke: R.C.eq, width: 5 });
  R.circle(at(0, r + 7), r, { fill: R.C.eq2, stroke: R.C.eq, width: 4 });
}
// Hand grip point (between wrist and hand tip).
const grip = (R, J, s = "n") => R.lerp(J["wr" + s], J["hn" + s], 0.55);
const farGrip = (R, J) => { const g = grip(R, J, "f"); return [g[0] - 7.8, g[1] - SH]; };

// Forearm plank, prone, elbow pinned on the floor at x.
function forearmPlank(R, FL, x, ua = 180, extra = {}) {
  const p = { torso: 86, head: 90, pin: ["eln", x, FL - R.Wd.fa / 2], ...extra, n: { leg: [266, 266, 176], arm: [ua, 90, 92] } };
  return toesDown(R, p, FL - (extra.lift || 0));
}
// High plank on hands, wrist pinned at x.
function highPlank(R, FL, x, extra = {}) {
  const p = { torso: 76, head: 80, pin: ["wrn", x, FL - 6], ...extra, n: { leg: [256, 256, 168], arm: [180, 180, 95], ...extra.n } };
  if (extra.f) p.f = { leg: p.n.leg, ...extra.f };
  return toesDown(R, p, FL);
}
// Ab wheel, centred at c.
const wheel = (R, c, r = 15) => { R.circle(c, r, { fill: R.C.eq2, stroke: R.C.eq, width: 5 }); R.circle(c, 4, { fill: R.C.eq }); };
// Elliptical "circling" arrow around c.
function circArrow(R, c, rx, ry) {
  const pt = (a) => [c[0] + rx * Math.cos(a), c[1] + ry * Math.sin(a)], pts = [];
  for (let a = 0.3; a <= 2 * Math.PI - 0.25; a += 0.15) pts.push(pt(a));
  R.path("M" + pts.map((q) => q[0].toFixed(1) + " " + q[1].toFixed(1)).join("L"), { stroke: R.C.arrow, width: 4 });
  R.head(pts[pts.length - 1], pts[pts.length - 3]);
}
// Pull-up bar across the frame.
const BAR = 16;
const pullBar = (R) => { R.eq.pullupBar([40, BAR], [624, BAR]); };
const hang = (R, x, o) => ({ torso: 0, head: -16, ...o, n: { arm: [14, 14, 6], ...o.n }, pin: ["wrn", x, BAR + 8] });
// Front view standing figure, both sides in the near colour. o.n / o.f merge into the limbs.
const front = (R, x, FL, o = {}) => ({
  front: true, torso: 0, head: 0, farColor: R.C.near, pin: ["ann", x, FL - FT(R)], ...o,
  n: { leg: [184, 180, 250], arm: [188, 180, 180], ...o.n }, f: { leg: [176, 180, 110], arm: [172, 180, 180], ...o.f },
});
// Both hands to one point p(J) (front view grip).
const hands = (p, bn = 1, bf = -1) => ({ n: { armTo: p, bend: bn }, f: { armTo: p, bend: bf } });
const mergeLimbs = (a, b) => ({ ...a, ...b, n: { ...a.n, ...b.n }, f: { ...a.f, ...b.f } });
const cableHandle = (R, c) => R.rect(c[0] - 5, c[1] - 9, 10, 18, { r: 3, fill: R.C.eq });
// Supine figure (head left), hip pinned on the floor.
const supine = (R, FL, x, o) => ({ torso: 270, ...o, pin: o.pin || ["hip", x, FL - R.Wd.torso / 2] });

// Woodchop with a cable tower on the left: high-to-low (pulley high) or low-to-high.
function woodchop(R, high) {
  const FL = 300;
  R.floor(FL);
  const py = high ? 40 : FL - 34;
  const tower = (J) => { const cx = J.hip[0] - 140; R.eq.tower(cx, 28, FL + 2, 30); R.eq.pulley([cx, py]); R.eq.cable([cx, py], grip(R, J)); };
  const handle = (J) => cableHandle(R, grip(R, J));
  const upL = (J) => [J.sho[0] - 64, J.sho[1] - 44], lowL = (J) => [J.hip[0] - 52, J.hip[1] + 52];
  const upR = (J) => [J.sho[0] + 62, J.sho[1] - 52], lowR = (J) => [J.hip[0] + 56, J.hip[1] + 26];
  const s = high ? [upL, lowR] : [lowL, upR];
  const A = front(R, 210, FL, { torso: high ? -8 : -12, head: -4, n: { leg: [188, 180, 250], armTo: s[0], bend: -1 }, f: { leg: [170, 182, 110], armTo: s[0], bend: -1 } });
  const B = front(R, 470, FL, { torso: high ? 8 : 6, head: 4, n: { leg: [192, 184, 220], armTo: s[1], bend: high ? -1 : 1 }, f: { leg: [174, 180, 110], armTo: s[1], bend: high ? -1 : 1 } });
  R.fig(A, tower, handle); const J2 = R.fig(B, tower, handle);
  const g = grip(R, J2);
  R.arrow(high ? [[J2.sho[0] + 30, J2.sho[1] - 70], [g[0] + 46, g[1] - 4]] : [[g[0] + 40, J2.hip[1] + 60], [g[0] + 40, g[1] + 6]]);
}

// Walking side-view figure for carries: near leg forward, far leg pushing off. o merges into the pose.
function walker(R, x, FL, o = {}) {
  const base = (s) => ({ torso: 0, head: 0, ...o, n: { leg: [162, 172, 74], arm: [180, 180, 180], ...o.n }, f: { arm: [178, 178, 178], ...o.f, leg: [o.f?.leg?.[0] ?? 196, s, s - 95] }, pin: ["ann", x, FL - FT(R)] });
  return R.solve(base, (J) => J.tof[1], FL - 2, 200, 260);
}
// Carry: one walking figure with a forward arrow. draw(J) callbacks: pre (behind), post (in front), mid.
function carry(R, o, pre, post, mid, FL = 300) {
  R.floor(FL);
  const J = R.fig(walker(R, 290, FL, o), pre, post, mid);
  R.arrow([[J.hip[0] + 110, J.hip[1] - 10], [J.hip[0] + 200, J.hip[1] - 10]]);
}
const dbSide = (R, c) => R.eq.dumbbell(c, 90, 44);
// Athletic dip (counter-movement): hips back, arms swung back.
const dip = (R, x, y, o = {}) => ({ torso: 42, head: 30, ...o, n: { leg: [124, 206, 90], arm: [236, 228, 228], ...o.n }, f: { leg: [124, 206, 90], arm: [228, 220, 220], ...o.f }, pin: ["ann", x, y - FT(R)] });
// Extended in the air, arms overhead, toes pointed.
const flight = (R, x, y, o = {}) => ({ torso: 4, head: 4, ...o, n: { leg: [184, 182, 150], arm: str(16), ...o.n }, f: { leg: [178, 186, 150], arm: str(8), ...o.f }, pin: ["ann", x, y - FT(R)] });
// Soft landing, arms forward.
const land = (R, x, y, o = {}) => ({ torso: 34, head: 22, ...o, n: { leg: [128, 204, 90], arm: [118, 96, 96], ...o.n }, f: { leg: [128, 204, 90], arm: [112, 90, 90], ...o.f }, pin: ["ann", x, y - FT(R)] });

// Shorter limbs for overhead lockouts, so the weight fits the frame (applied to every figure in that image).
const K = 0.92;
const sc = (p, k = K) => ({ ...p, n: { ...p.n, ls: k, armScale: k }, f: { ...(p.f || p.n), ls: k, armScale: k } });
const PR = 24; // barbell plate radius (end-on)
const plateAt = (R, c) => R.eq.plate(c, PR);
const ballAt = (R, c, r = 17) => R.eq.ball(c, r);
// Front rack: elbows high and forward, hands at the bar on the front of the shoulders.
const rackBar = (R, J) => { const t = R.ang(J.hip, J.sho); return R.add(R.add(J.sho, t + 90, 20), t, 8); };
const rackArm = (R) => ({ armTo: (J) => R.add(rackBar(R, J), 180, 4), bend: 1, handA: 330 });
// Floor pull start: thigh chosen so the bar sits over mid-foot; torso so straight arms reach the bar.
function floorStart(R, x, FL, th, k = 1) {
  return R.solve((t) => sc({ torso: t, head: t - 25, n: { leg: [th, 206, 90], arm: str(180) }, f: { leg: [th, 206, 90], arm: str(178) }, pin: ["ann", x, FL - FT(R)] }, k), (J) => grip(R, J)[1], FL - PR, 20, 85);
}
// Kettlebell hike: hinged, bell back between the legs.
const hike = (R, x, FL, k = 1, f = null) => sc({ torso: 66, head: 52, n: { leg: [146, 196, 90], arm: str(204) }, f: f || { leg: [146, 196, 90], arm: str(200) }, pin: ["ann", x, FL - FT(R)] }, k);

export default {
  plank: {
    view: "side",
    draw(R) {
      const FL = 236;
      R.floor(FL);
      R.fig(forearmPlank(R, FL, 420));
    },
  },

  "plank.side": {
    view: "front",
    draw(R) {
      const FL = 250, Wd = R.Wd;
      R.floor(FL);
      // Lower (far) forearm on the floor, upper (near) arm to the ceiling; feet stacked.
      const make = (t) => {
        const base = { front: true, torso: t, head: t + 4, farColor: R.C.near, f: { leg: [t + 180, t + 180, t + 100], arm: [180, 90, 90] }, n: { leg: [t + 180, t + 180, t + 100], arm: [5, 2, 0] }, pin: ["elf", 415, FL - Wd.fa / 2] };
        return R.solve((d) => ({ ...base, n: { ...base.n, leg: [t + 180 + d, t + 180 + d, t + 100] } }), (J) => J.ann[1] - J.anf[1], -Wd.sh * 0.95, -15, 15);
      };
      R.fig(R.solve(make, (J) => J.anf[1] + Wd.sh / 2, FL, 60, 89));
    },
  },

  "plank.copenhagen": {
    view: "front",
    draw(R) {
      const FL = 270, Wd = R.Wd, top = FL - 62;
      R.floor(FL);
      // Top (near) leg on the bench, bottom (far) leg hangs under it; forearm on the floor.
      const make = (t) => ({ front: true, torso: t, head: t + 4, farColor: R.C.near,
        f: { leg: [t + 180, 238, 160], ls: 0.92, arm: [180, 90, 90] }, n: { leg: [t + 180, t + 180, t + 100], arm: [5, 2, 0] }, pin: ["elf", 450, FL - Wd.fa / 2] });
      const P = R.solve(make, (J) => J.ann[1] + Wd.sh / 2, top, 70, 110);
      const J0 = R.joints(P);
      R.eq.bench(J0.ann[0] - 70, top, 110, 16);
      R.fig(P);
    },
  },

  "plank.shoulder_tap": {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      const A = highPlank(R, FL, 250);
      // Near hand taps the far shoulder; the far hand holds the floor.
      const B = highPlank(R, FL, 560, { f: { arm: [180, 180, 95] }, n: { armTo: (J) => R.add(J.sho, 160, 8), bend: 1, handA: 300 }, pin: ["wrf", 560, FL - 6 + SH] });
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.hd[0] + 30, FL - 12], [J2.hd[0] + 30, J2.sho[1] + 4]]);
    },
  },

  dead_bug: {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      const A = supine(R, FL, 220, { n: { leg: [0, 90, 10], arm: str(2) }, f: { leg: [0, 90, 10], arm: str(2) } });
      const B = supine(R, FL, 500, { n: { leg: [86, 86, 10], arm: str(2) }, f: { leg: [0, 90, 10], arm: [272, 272, 272] } });
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.anf[0] + 6, J2.anf[1] - 26], [J2.ton[0] + 4, J2.anf[1] - 26], [J2.ton[0] + 12, J2.ton[1] - 26]]);
    },
  },

  bird_dog: {
    view: "side",
    draw(R) {
      const FL = 270, Wd = R.Wd;
      R.floor(FL);
      const quad = (x, n, f) => R.solve((t) => ({ torso: t, head: t + 6, n: { leg: [180, 270, 270], arm: [180, 180, 92], ...n }, f: { leg: [180, 270, 270], arm: [180, 180, 92], ...f }, pin: ["wrn", x, FL - 7] }), (J) => J.knf[1] + Wd.sh / 2, FL, 60, 100);
      const A = quad(225, {}, {});
      const B = quad(535, { leg: [272, 272, 272] }, { arm: str(82) });
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.knf[0] - 40, FL - 12], [J2.ann[0] - 10, FL - 14], [J2.ann[0] - 4, J2.ann[1] + 24]]);
    },
  },

  hollow_hold: {
    view: "side",
    draw(R) {
      const FL = 232;
      R.floor(FL);
      R.fig(supine(R, FL, 360, { torso: 284, head: 292, n: { leg: [72, 72, 30], arm: str(284) } }));
    },
  },

  "bear_crawl.hold": {
    view: "side",
    draw(R) {
      const FL = 270, Wd = R.Wd;
      R.floor(FL);
      // Knees an inch off the floor, toes tucked.
      const legs = (t) => R.solve((s) => ({ torso: t, head: t + 6, n: { leg: [178, s, s - 80], arm: [180, 180, 92] }, pin: ["wrn", 390, FL - 7] }), (J) => J.ton[1], FL - 2, 220, 290);
      R.fig(R.solve(legs, (J) => J.knn[1] + Wd.sh / 2, FL - 9, 60, 100));
    },
  },

  body_saw: {
    view: "side",
    draw(R) {
      const FL = 262, C = R.C;
      R.floor(FL);
      const slider = (J) => R.rect(J.ton[0] - 12, FL - 3, 24, 8, { r: 3, fill: C.eq3 });
      const A = forearmPlank(R, FL, 255, 180, { lift: 3 }), B = forearmPlank(R, FL, 588, 142, { lift: 3 });
      R.fig(A, null, slider); const J2 = R.fig(B, null, slider);
      R.arrow([[J2.hip[0] - 10, J2.hip[1] - 40], [J2.hip[0] - 70, J2.hip[1] - 40]]);
    },
  },

  "rollout.ab_wheel": {
    view: "side",
    draw(R) {
      const FL = 262, Wd = R.Wd, r = 15;
      R.floor(FL);
      // Knees pinned; straight arms swing until the hands reach the wheel axle on the floor.
      const kneel = (x, th, t) => R.solve((a) => ({ torso: t, head: t + 8, n: { leg: [th, 270, 270], arm: str(a) }, pin: ["knn", x, FL - Wd.sh / 2] }), (J) => grip(R, J)[1], FL - r, 90, 200);
      const A = kneel(122, 172, 62), B = kneel(355, 250, 78);
      const w = (J) => wheel(R, grip(R, J), r);
      R.fig(A, null, w); const J2 = R.fig(B, null, w);
      R.arrow([[J2.sho[0] + 10, J2.hd[1] - 40], [J2.sho[0] + 90, J2.hd[1] - 40]]);
    },
  },

  "rollout.stability_ball": {
    view: "side",
    draw(R) {
      const FL = 270, Wd = R.Wd, r = 34;
      R.floor(FL);
      // Forearms rest on top of the ball; the ball sits on the floor.
      const mid = (J) => R.lerp(J.eln, J.wrn, 0.4);
      const kneel = (x, th, ua, lo, hi) => R.solve((t) => ({ torso: t, head: t + 8, n: { leg: [th, 270, 270], arm: [ua, 92, 92] }, pin: ["knn", x, FL - Wd.sh / 2] }), (J) => mid(J)[1], FL - 2 * r - Wd.fa / 2, lo, hi);
      const A = kneel(116, 175, 160, 20, 80), B = kneel(380, 236, 72, 40, 100);
      const ball = (J) => R.eq.ball([mid(J)[0], FL - r], r);
      R.fig(A, ball); const J2 = R.fig(B, ball);
      R.arrow([[J2.hd[0] + 10, J2.hd[1] - 60], [J2.hd[0] + 90, J2.hd[1] - 60]]);
    },
  },

  stir_the_pot: {
    view: "side",
    draw(R) {
      const FL = 280, Wd = R.Wd, r = 38;
      R.floor(FL);
      const P = toesDown(R, { torso: 76, head: 80, n: { leg: [256, 256, 168], arm: [180, 92, 92] }, pin: ["eln", 400, FL - 2 * r - Wd.fa / 2] }, FL);
      const J0 = R.joints(P), bx = R.lerp(J0.eln, J0.wrn, 0.4)[0];
      R.fig(P, () => R.eq.ball([bx, FL - r], r));
      circArrow(R, [bx + r + 52, FL - r - 10], 30, 11);
    },
  },

  "knee_raise.hanging": {
    view: "side",
    draw(R) {
      pullBar(R);
      const A = hang(R, 220, { n: { leg: [172, 236, 170] } });
      const B = hang(R, 440, { torso: 352, head: 356, n: { leg: [76, 182, 150] } });
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.knn[0] + 26, J2.knn[1] + 96], [J2.knn[0] + 50, J2.knn[1] + 30], [J2.knn[0] + 22, J2.knn[1] - 14]]);
    },
  },

  "leg_raise.hanging": {
    view: "side",
    draw(R) {
      pullBar(R);
      const A = hang(R, 200, { n: { leg: [146, 146, 136] } });
      const B = hang(R, 390, { torso: 344, head: 352, n: { leg: [86, 86, 70] } });
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.ann[0] - 30, J2.hip[1] + 110], [J2.ann[0] + 10, J2.hip[1] + 100], [J2.ton[0] + 6, J2.ton[1] + 30]]);
    },
  },

  "leg_raise.lying": {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      const arms = { arm: [92, 92, 92] };
      const A = supine(R, FL, 170, { n: { leg: [86, 86, 40], ...arms } });
      const B = supine(R, FL, 470, { n: { leg: [2, 2, 320], ...arms } });
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.hip[0] + 140, FL - 40], [J2.hip[0] + 130, J2.ann[1] + 10], [J2.hip[0] + 50, J2.ann[1] - 10]]);
    },
  },

  "crunch.reverse": {
    view: "side",
    draw(R) {
      const FL = 262, Wd = R.Wd;
      R.floor(FL);
      const arms = { arm: [92, 92, 92] };
      const A = supine(R, FL, 190, { n: { leg: [0, 90, 10], ...arms } });
      const B = supine(R, FL, 0, { torso: 252, head: 268, n: { leg: [318, 48, 330], ...arms }, pin: ["sho", 400, FL - Wd.torso / 2] });
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.ann[0] + 50, J2.ann[1] + 20], [J2.ann[0] + 50, J2.ann[1] - 40], [J2.ann[0] + 6, J2.ann[1] - 50]]);
    },
  },

  crunch: {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      const make = (x, t) => R.solve((th) => supine(R, FL, x, { torso: t, head: t + (t === 270 ? 0 : 14), n: { leg: [th, th + 112, 90], armTo: (J) => R.add(R.lerp(J.nk, J.hd, 0.7), t - 90, 10), bend: 1, handA: t + 160 } }), (J) => J.ann[1], FL - FT(R), 20, 80);
      const A = make(190, 270), B = make(470, 302);
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.hd[0] - 50, J2.hd[1] + 10], [J2.hd[0] - 54, J2.hd[1] - 50], [J2.hd[0] - 6, J2.hd[1] - 60]]);
    },
  },

  sit_up: {
    view: "side",
    draw(R) {
      const FL = 270;
      R.floor(FL);
      const make = (x, t) => R.solve((th) => supine(R, FL, x, { torso: t, head: t + (t === 270 ? 0 : 10), n: { leg: [th, th + 112, 90], armTo: (J) => R.add(R.lerp(J.hip, J.sho, 0.86), t + 90, 14), bend: 1, handA: t + 200 } }), (J) => J.ann[1], FL - FT(R), 20, 80);
      const A = make(170, 270), B = make(480, 14);
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.hd[0] - 100, J2.hip[1] - 20], [J2.hd[0] - 100, J2.hd[1] - 20], [J2.hd[0] - 30, J2.hd[1] - 30]]);
    },
  },

  v_up: {
    view: "side",
    draw(R) {
      const FL = 262;
      R.floor(FL);
      const A = supine(R, FL, 205, { n: { leg: [92, 92, 30], arm: str(272) } });
      const B = supine(R, FL, 505, { torso: 318, head: 330, n: { leg: [44, 44, 20], arm: str(46) } });
      R.fig(A); const J2 = R.fig(B);
      // Torso and legs rise together.
      R.arrow([[J2.hip[0] - 120, FL - 20], [J2.hip[0] - 128, J2.hip[1] - 80], [J2.hip[0] - 92, J2.hip[1] - 112]]);
      R.arrow([[J2.hip[0] + 130, FL - 20], [J2.hip[0] + 138, J2.hip[1] - 80], [J2.hip[0] + 102, J2.hip[1] - 112]]);
    },
  },

  russian_twist: {
    view: "side",
    draw(R) {
      const FL = 270;
      R.floor(FL);
      // Seated V, leaning back, feet just off the floor; hands clasped in front turn side to side.
      const g = (J) => R.add(R.add(J.sho, 90, 46), 180, 40);
      const P = { torso: 334, head: 350, n: { leg: [54, 122, 40], armTo: g, bend: -1 }, f: { leg: [58, 126, 44], armTo: g, bend: -1 }, pin: ["hip", 300, FL - 16] };
      const J = R.fig(P);
      const c = grip(R, J);
      R.arrow([[c[0] - 50, c[1] - 20], [c[0], c[1] - 66], [c[0] + 50, c[1] - 20]], { both: true });
    },
  },

  "cable.rotation.press": {
    view: "front",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      // Tower on the left; the handle starts at the chest and is pressed out away from it.
      const tower = (J) => { const cx = J.hip[0] - 125; R.eq.tower(cx, 28, FL + 2, 30); R.eq.pulley([cx, J.sho[1] + 24]); R.eq.cable([cx, J.sho[1] + 24], grip(R, J)); };
      const handle = (J) => cableHandle(R, grip(R, J));
      const A = front(R, 200, FL, { torso: -3, head: -2, n: { leg: [186, 180, 250] } });
      const B = front(R, 460, FL, { torso: 3, head: 4, n: { leg: [190, 182, 220] } });
      R.fig(mergeLimbs(A, hands((J) => [J.sho[0] - 12, J.sho[1] + 34], -1, 1)), tower, handle);
      const J2 = R.fig(mergeLimbs(B, hands((J) => [J.sho[0] + 78, J.sho[1] + 22], -1, -1)), tower, handle);
      R.arrow([[J2.sho[0] + 30, J2.sho[1] - 50], [J2.sho[0] + 100, J2.sho[1] - 50]]);
    },
  },

  "woodchop.cable": { view: "front", draw: (R) => woodchop(R, true) },
  "woodchop.cable.low_to_high": { view: "front", draw: (R) => woodchop(R, false) },

  "landmine.rotation": {
    view: "front",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      // The anchor sits on the floor in front of the lifter, so the bar comes toward the viewer.
      const bar = (J) => { const a = [J.hip[0], FL - 4], g = grip(R, J), end = R.add(g, R.ang(a, g), 10); R.rect(a[0] - 14, FL - 12, 28, 14, { r: 3, fill: C.eq2, stroke: C.eq3, width: 3 }); R.line(a, end, 9, C.eq); };
      const up = (J) => [J.hip[0] + 4, J.sho[1] - 58], side = (J) => [J.hip[0] + 58, J.hip[1] + 4];
      const A = front(R, 200, FL, { n: { leg: [188, 180, 250], armTo: up, bend: -1 }, f: { leg: [172, 180, 110], armTo: up, bend: 1 } });
      const B = front(R, 460, FL, { torso: 6, head: 4, n: { leg: [190, 180, 250], armTo: side, bend: -1 }, f: { leg: [174, 182, 130], armTo: side, bend: -1 } });
      R.fig(A, null, bar); const J2 = R.fig(B, null, bar);
      R.arrow([[J2.hip[0] + 40, J2.sho[1] - 70], [J2.hip[0] + 110, J2.sho[1] - 20], [J2.hip[0] + 100, J2.hip[1] - 20]]);
    },
  },

  "deadlift.suitcase": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const bell = (J) => kb(R, grip(R, J));
      // Bottom: torso lean solved so the bell rests on the floor beside the foot.
      const A = R.solve((t) => ({ torso: t, head: t * 0.5, n: { leg: [100, 206, 90], arm: [180, 180, 180] }, f: { leg: [100, 206, 90], arm: [176, 176, 176] }, pin: ["ann", 220, FL - FT(R)] }), (J) => grip(R, J)[1], FL - 35, 0, 60);
      const B = { torso: 0, head: 0, n: { leg: ST, arm: [180, 180, 180] }, f: { leg: ST, arm: [176, 176, 176] }, pin: ["ann", 450, FL - FT(R)] };
      R.fig(A, null, bell); const J2 = R.fig(B, null, bell);
      const ax = grip(R, J2)[0] + 50;
      R.arrow([[ax, FL - 30], [ax, grip(R, J2)[1] + 10]]);
    },
  },

  side_bend: {
    view: "front",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const db = (J) => R.eq.dumbbellEnd(grip(R, J), 12);
      const A = front(R, 200, FL, { torso: -16, head: -20, n: { arm: [186, 184, 182] }, f: { arm: [166, 176, 176] } });
      const B = front(R, 460, FL, { torso: 14, head: 18, n: { arm: [196, 186, 182] }, f: { arm: [170, 172, 172] } });
      R.fig(A, null, db); const J2 = R.fig(B, null, db);
      R.arrow([[J2.hd[0] - 70, J2.hd[1] + 6], [J2.hd[0] - 30, J2.hd[1] - 40], [J2.hd[0] + 26, J2.hd[1] - 30]]);
    },
  },

  "crunch.cable": {
    view: "side",
    draw(R) {
      const FL = 290, Wd = R.Wd;
      R.floor(FL);
      // Kneeling facing the stack, rope held by the head; the cable runs up to a high pulley.
      const rope = (J) => R.add(R.lerp(J.nk, J.hd, 0.6), R.ang(J.sho, J.hd) + 90, 12);
      const kneel = (x, th, t, hd) => ({ torso: t, head: hd, n: { leg: [th, 270, 270], armTo: rope, bend: 1, handA: t + 200 }, pin: ["knn", x, FL - Wd.sh / 2] });
      const tower = (J) => { const cx = J.knn[0] + 150; R.eq.tower(cx, 28, FL + 2, 30); R.eq.pulley([cx - 8, 44]); R.eq.cable([cx - 8, 44], grip(R, J)); };
      const A = kneel(120, 180, 8, 10), B = kneel(405, 174, 100, 125);
      R.fig(A, tower); const J2 = R.fig(B, tower);
      R.arrow([[J2.hip[0] + 20, J2.hip[1] - 70], [J2.hd[0] + 30, J2.hip[1] - 70], [J2.hd[0] + 40, J2.hd[1] - 30]]);
    },
  },

  farmer_carry: {
    view: "side",
    draw(R) {
      carry(R, {}, (J) => dbSide(R, farGrip(R, J)), (J) => dbSide(R, grip(R, J)));
    },
  },

  "carry.suitcase": {
    view: "side",
    draw(R) {
      carry(R, { f: { arm: [170, 164, 164] } }, null, (J) => dbSide(R, grip(R, J)));
    },
  },

  "carry.overhead": {
    view: "side",
    draw(R) {
      // Long stride and slightly shorter limbs so the locked-out arm fits the frame.
      // The far arm holds the bell, so the head stays visible in front of it.
      carry(R, { n: { leg: [150, 166, 74], ls: 0.95, arm: [184, 176, 176], armScale: 0.95 }, f: { leg: [204, 0, 0], ls: 0.95, arm: [6, 6, 6], armScale: 0.95 } }, (J) => kb(R, farGrip(R, J), 196), null, null, 316);
    },
  },

  "carry.front_rack": {
    view: "side",
    draw(R) {
      const rack = { arm: [168, 26, 36] };
      carry(R, { n: rack, f: rack }, (J) => { const g = farGrip(R, J); kb(R, g, 214); }, (J) => kb(R, grip(R, J), 214));
    },
  },

  "carry.bear_hug.sandbag": {
    view: "side",
    draw(R) {
      const C = R.C;
      const bag = (J) => { const c = R.add(R.add(J.sho, 180, 34), 90, 34); R.rect(c[0] - 26, c[1] - 30, 52, 62, { r: 18, fill: C.eq2, stroke: C.eq3, width: 4 }); R.line([c[0] - 14, c[1] - 30], [c[0] + 14, c[1] - 30], 5, C.eq3); };
      const hug = { arm: [140, 62, 40] };
      carry(R, { torso: -3, n: hug, f: { arm: [136, 58, 40] } }, null, null, bag);
    },
  },

  box_jump: {
    view: "side",
    draw(R) {
      const FL = 312, top = FL - 76;
      R.floor(FL);
      R.eq.box(390, top, 150, FL - top + 2);
      R.fig(dip(R, 170, FL)); R.fig(land(R, 460, top));
      R.arrow([[230, 90], [350, 0], [450, 72]], { dash: [2, 10] });
    },
  },

  "jump.broad": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      R.fig(dip(R, 100, FL));
      R.fig(flight(R, 300, FL - 40, { torso: 34, head: 40, n: { leg: [196, 222, 160], arm: str(92) }, f: { leg: [204, 236, 170], arm: str(84) } }));
      R.fig(land(R, 530, FL, { n: { leg: [128, 204, 90], arm: [140, 116, 116] }, f: { leg: [128, 204, 90], arm: [134, 110, 110] } }));
      R.arrow([[150, 110], [320, 0], [510, 110]], { dash: [2, 10] });
    },
  },

  "jump.squat": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = dip(R, 230, FL, { torso: 30, n: { leg: [112, 214, 90], arm: [228, 222, 222] }, f: { leg: [112, 214, 90], arm: [220, 214, 214] } });
      R.fig(A); const J2 = R.fig(flight(R, 450, FL - 24, { n: { leg: [184, 182, 150], arm: [196, 200, 200] }, f: { leg: [178, 186, 150], arm: [204, 208, 208] } }));
      R.arrow([[J2.hip[0] + 80, J2.hip[1] + 60], [J2.hip[0] + 80, J2.hip[1] - 20]]);
    },
  },

  "jump.squat.loaded": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const hold = { arm: [182, 180, 180] }, holdF = { arm: [178, 176, 176] };
      const pre = (J) => dbSide(R, farGrip(R, J)), post = (J) => dbSide(R, grip(R, J));
      R.fig(dip(R, 230, FL, { torso: 30, n: { leg: [112, 214, 90], ...hold }, f: { leg: [112, 214, 90], ...holdF } }), pre, post);
      const J2 = R.fig(flight(R, 450, FL - 24, { n: { leg: [184, 182, 150], ...hold }, f: { leg: [178, 186, 150], ...holdF } }), pre, post);
      R.arrow([[J2.hip[0] + 80, J2.hip[1] + 60], [J2.hip[0] + 80, J2.hip[1] - 20]]);
    },
  },

  "jump.depth": {
    view: "side",
    draw(R) {
      const FL = 314, top = FL - 46;
      R.floor(FL);
      R.eq.box(26, top, 120, FL - top + 2);
      // Step off the low box, land, rebound straight up.
      R.fig({ torso: 6, head: 6, n: { leg: [150, 176, 110], arm: [192, 180, 180] }, f: { leg: [172, 192, 90], arm: [184, 176, 176] }, pin: ["anf", 108, top - FT(R)] });
      R.fig(land(R, 310, FL, { torso: 40, n: { leg: [120, 208, 90], arm: [230, 224, 224] }, f: { leg: [120, 208, 90], arm: [222, 216, 216] } }));
      R.fig(flight(R, 530, FL - 22, { n: { leg: [184, 182, 150], arm: [110, 90, 90] }, f: { leg: [178, 186, 150], arm: [104, 84, 84] } }));
      R.arrow([[170, 110], [262, 90], [296, 150]], { dash: [2, 10] });
      R.arrow([[396, 170], [450, 110], [486, 90]], { dash: [2, 10] });
    },
  },

  "hop.single_leg": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const tuck = { leg: [148, 258, 210] };
      R.fig(dip(R, 160, FL, { torso: 34, n: { leg: [138, 204, 90], arm: [230, 224, 224] }, f: tuck }));
      R.fig(land(R, 470, FL, { n: { leg: [138, 202, 90], arm: [116, 96, 96] }, f: tuck }));
      R.arrow([[220, 110], [340, 0], [450, 100]], { dash: [2, 10] });
    },
  },

  "jump.tuck": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      R.fig(dip(R, 210, FL));
      const J2 = R.fig({ torso: 6, head: 10, n: { leg: [62, 184, 140], arm: [130, 72, 72] }, f: { leg: [68, 190, 140], arm: [124, 66, 66] }, pin: ["ann", 450, FL - 74] });
      R.arrow([[J2.hip[0] + 110, J2.hip[1] + 60], [J2.hip[0] + 110, J2.hip[1] - 30]]);
    },
  },

  "kettlebell.swing": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = hike(R, 200, FL), B = { torso: -2, head: 0, n: { leg: ST, arm: str(90) }, f: { leg: ST, arm: str(88) }, pin: ["ann", 440, FL - FT(R)] };
      R.fig(A, null, (J) => kb(R, grip(R, J), 204));
      const J2 = R.fig(B, null, (J) => kb(R, grip(R, J), 90));
      const g = grip(R, J2);
      R.arrow([[g[0] + 30, g[1] + 120], [g[0] + 70, g[1] + 70], [g[0] + 60, g[1] + 36]]);
    },
  },

  "kettlebell.clean": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = hike(R, 200, FL, 1, { leg: [146, 196, 90], arm: str(196) });
      const B = { torso: 0, head: 0, n: { leg: ST, arm: [168, 24, 36] }, f: { leg: ST, arm: [190, 186, 186] }, pin: ["ann", 440, FL - FT(R)] };
      R.fig(A, null, (J) => kb(R, grip(R, J), 204));
      const J2 = R.fig(B, null, (J) => kb(R, grip(R, J), 206));
      R.arrow([[J2.sho[0] + 70, J2.hip[1] + 40], [J2.sho[0] + 70, J2.sho[1] + 10]]);
    },
  },

  "kettlebell.snatch": {
    view: "side",
    draw(R) {
      const FL = 316;
      R.floor(FL);
      const A = hike(R, 200, FL, K, { leg: [146, 196, 90], arm: str(196) });
      const B = sc({ torso: 0, head: 8, n: { leg: ST, arm: str(354) }, f: { leg: ST, arm: [188, 184, 184] }, pin: ["ann", 440, FL - FT(R)] });
      R.fig(A, null, (J) => kb(R, grip(R, J), 204));
      const J2 = R.fig(B, null, (J) => kb(R, grip(R, J), 196));
      R.arrow([[J2.sho[0] + 60, J2.hip[1] + 40], [J2.sho[0] + 60, J2.sho[1] - 50]]);
    },
  },

  "snatch.dumbbell": {
    view: "side",
    draw(R) {
      const FL = 316;
      R.floor(FL);
      const A = R.solve((t) => sc({ torso: t, head: t - 20, n: { leg: [112, 206, 90], arm: str(180) }, f: { leg: [112, 206, 90], arm: str(176) }, pin: ["ann", 200, FL - FT(R)] }), (J) => grip(R, J)[1], FL - 13, 20, 85);
      const B = sc({ torso: 0, head: 8, n: { leg: ST, arm: str(354) }, f: { leg: ST, arm: [188, 184, 184] }, pin: ["ann", 440, FL - FT(R)] });
      const db = (J) => R.eq.dumbbellEnd(grip(R, J), 13);
      R.fig(A, null, db); const J2 = R.fig(B, null, db);
      R.arrow([[J2.sho[0] + 60, J2.hip[1] + 40], [J2.sho[0] + 60, J2.sho[1] - 50]]);
    },
  },

  "clean.power.barbell": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = floorStart(R, 190, FL, 118);
      const B = { torso: 10, head: 6, n: { leg: [150, 204, 90], ...rackArm(R) }, f: { leg: [150, 204, 90], ...rackArm(R) }, pin: ["ann", 450, FL - FT(R)] };
      R.fig(A, (J) => plateAt(R, grip(R, J)));
      const J2 = R.fig(B, (J) => plateAt(R, rackBar(R, J)));
      R.arrow([[J2.sho[0] + 80, FL - 40], [J2.sho[0] + 80, J2.sho[1]]]);
    },
  },

  "clean.hang.barbell": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = { torso: 30, head: 14, n: { leg: [166, 196, 90], arm: str(180) }, f: { leg: [166, 196, 90], arm: str(178) }, pin: ["ann", 190, FL - FT(R)] };
      const B = { torso: 10, head: 6, n: { leg: [150, 204, 90], ...rackArm(R) }, f: { leg: [150, 204, 90], ...rackArm(R) }, pin: ["ann", 450, FL - FT(R)] };
      R.fig(A, (J) => plateAt(R, grip(R, J)));
      const J2 = R.fig(B, (J) => plateAt(R, rackBar(R, J)));
      R.arrow([[J2.sho[0] + 80, J2.hip[1] + 30], [J2.sho[0] + 80, J2.sho[1]]]);
    },
  },

  "clean_and_jerk.barbell": {
    view: "side",
    draw(R) {
      const FL = 316;
      R.floor(FL);
      const A = floorStart(R, 110, FL, 118, K);
      const B = sc({ torso: 10, head: 6, n: { leg: [150, 204, 90], ...rackArm(R) }, f: { leg: [150, 204, 90], ...rackArm(R) }, pin: ["ann", 320, FL - FT(R)] });
      // Split jerk: front foot forward, back knee soft, toes down; bar locked out over the head.
      const C = R.solve((s) => sc({ torso: 0, head: 10, n: { leg: [140, 180, 90], arm: str(356) }, f: { leg: [212, s, s - 70], arm: str(352) }, pin: ["ann", 560, FL - FT(R)] }), (J) => J.tof[1], FL - 2, 200, 280);
      R.fig(A, (J) => plateAt(R, grip(R, J)));
      R.fig(B, (J) => plateAt(R, rackBar(R, J)));
      R.fig(C, (J) => plateAt(R, grip(R, J)));
      R.arrow([[200, 100], [250, 40], [290, 90]], { dash: [2, 10] });
      R.arrow([[400, 90], [440, 20], [490, 40]], { dash: [2, 10] });
    },
  },

  "snatch.barbell": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = floorStart(R, 190, FL, 108);
      // Overhead squat catch: torso lean solved so the bar sits over mid-foot.
      const B = R.solve((t) => ({ torso: t, head: t - 10, n: { leg: [74, 208, 90], arm: str(t - 32) }, f: { leg: [74, 208, 90], arm: str(t - 36) }, pin: ["ann", 450, FL - FT(R)] }), (J) => grip(R, J)[0], 458, 0, 60);
      R.fig(A, (J) => plateAt(R, grip(R, J)));
      const J2 = R.fig(B, (J) => plateAt(R, grip(R, J)));
      R.arrow([[J2.sho[0] + 100, FL - 40], [J2.sho[0] + 100, grip(R, J2)[1] + 10]]);
    },
  },

  push_press: {
    view: "side",
    draw(R) {
      const FL = 318;
      R.floor(FL);
      const A = sc({ torso: 4, head: 2, n: { leg: [160, 198, 90], ...rackArm(R) }, f: { leg: [160, 198, 90], ...rackArm(R) }, pin: ["ann", 220, FL - FT(R)] }, 0.88);
      const B = sc({ torso: 0, head: 10, n: { leg: ST, arm: str(356) }, f: { leg: ST, arm: str(352) }, pin: ["ann", 450, FL - FT(R)] }, 0.88);
      R.fig(A, (J) => plateAt(R, rackBar(R, J)));
      const J2 = R.fig(B, (J) => plateAt(R, grip(R, J)));
      R.arrow([[J2.sho[0] + 70, J2.sho[1] + 10], [J2.sho[0] + 70, J2.sho[1] - 60]]);
    },
  },

  "med_ball.slam": {
    view: "side",
    draw(R) {
      const FL = 316;
      R.floor(FL);
      // Up on the toes with the ball overhead, then hinge and slam it in front of the feet.
      const A = sc({ torso: -4, head: 4, n: { leg: [180, 180, 120], arm: str(28) }, f: { leg: [180, 180, 120], arm: str(24) }, pin: ["ton", 200, FL - 3] }, 0.88);
      const B = R.solve((t) => sc({ torso: t, head: t - 20, n: { leg: [140, 200, 90], arm: str(150) }, f: { leg: [140, 200, 90], arm: str(146) }, pin: ["ann", 420, FL - FT(R)] }), (J) => J.hnn[1], FL - 40, 30, 100);
      R.fig(A, null, (J) => ballAt(R, R.add(J.hnn, 22, 8)));
      const J2 = R.fig(B);
      const bc = [J2.hnn[0] + 26, FL - 17];
      ballAt(R, bc);
      R.arrow([[bc[0] + 40, J2.sho[1] - 10], [bc[0] + 40, FL - 34]]);
    },
  },

  "med_ball.rotational_throw": {
    view: "front",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      R.rect(604, 30, 22, FL - 28, { r: 3, fill: C.eq2, stroke: C.eq3, width: 3 });
      // Side-on to the wall: ball loaded at the far hip, then thrown across the body into the wall.
      const hip = (J) => [J.hip[0] - 50, J.hip[1] - 4], out = (J) => [J.sho[0] + 76, J.sho[1] + 26];
      const A = front(R, 170, FL, { torso: -8, head: -4, n: { leg: [190, 182, 250], armTo: hip, bend: 1 }, f: { leg: [172, 180, 110], armTo: hip, bend: 1 } });
      const B = front(R, 420, FL, { torso: 6, head: 4, n: { leg: [192, 186, 220], armTo: out, bend: -1 }, f: { leg: [174, 180, 110], armTo: out, bend: -1 } });
      R.fig(A, null, (J) => ballAt(R, grip(R, J)));
      const J2 = R.fig(B);
      const g = grip(R, J2), bc = [g[0] + 46, g[1] - 4];
      ballAt(R, bc);
      R.arrow([[bc[0] + 24, bc[1] - 30], [596, bc[1] - 30]]);
    },
  },

  "med_ball.chest_pass": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const chest = (J) => R.add(R.add(J.sho, 180, 22), 90, 30);
      const A = { torso: 8, head: 4, n: { leg: [164, 196, 90], armTo: chest, bend: -1 }, f: { leg: [176, 190, 90], armTo: chest, bend: -1 }, pin: ["ann", 180, FL - FT(R)] };
      const B = R.solve((s) => ({ torso: 10, head: 8, n: { leg: [150, 176, 90], arm: str(94) }, f: { leg: [204, s, s - 80], arm: str(92) }, pin: ["ann", 440, FL - FT(R)] }), (J) => J.tof[1], FL - 2, 200, 280);
      R.fig(A, null, (J) => ballAt(R, R.add(grip(R, J), 90, 12)));
      const J2 = R.fig(B);
      const bc = R.add(grip(R, J2), 90, 40);
      ballAt(R, bc);
      R.arrow([[bc[0] + 30, bc[1] - 34], [bc[0] + 90, bc[1] - 34]]);
    },
  },

  "med_ball.overhead_throw": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      // Ball behind the head, then step and whip it forward.
      const A = { torso: -6, head: 4, n: { leg: [174, 182, 90], arm: [344, 250, 250] }, f: { leg: [186, 196, 90], arm: [340, 246, 246] }, pin: ["ann", 180, FL - FT(R)] };
      const B = R.solve((s) => ({ torso: 22, head: 22, n: { leg: [150, 176, 90], arm: str(70) }, f: { leg: [204, s, s - 80], arm: str(66) }, pin: ["ann", 420, FL - FT(R)] }), (J) => J.tof[1], FL - 2, 200, 280);
      R.fig(A, (J) => ballAt(R, R.add(grip(R, J), 200, 8)));
      const J2 = R.fig(B);
      const bc = R.add(grip(R, J2), 70, 40);
      ballAt(R, bc);
      R.arrow([[bc[0] - 30, bc[1] - 40], [bc[0] + 30, bc[1] - 50], [bc[0] + 80, bc[1] - 20]]);
    },
  },
};
