// Leg exercises: squats, lunges, step-ups, leg machines, calves.
const FT = (R) => R.Wd.ft / 2;
const flat = (R, x, FL) => [x, FL - FT(R)];
// Ankle for a foot whose toe rests at (tx, ty) with foot angle a.
const onToe = (R, tx, ty, a) => R.mv([tx, ty], R.dv(a), -R.L.ft);
const HANG = [180, 180, 180];

// Rough centre of mass (x) of a figure, with an optional extra load point.
const com = (J, load, lw = 0.3) => {
  const segs = [[J.hip, J.sho, 0.5], [J.hd, J.hd, 0.08], [J.hipn, J.knn, 0.1], [J.hipf, J.knf, 0.1], [J.knn, J.ann, 0.05], [J.knf, J.anf, 0.05], [J.shon, J.wrn, 0.05], [J.shof, J.wrf, 0.05]];
  let x = 0, w = 0;
  for (const [a, b, k] of segs) { x += ((a[0] + b[0]) / 2) * k; w += k; }
  if (load) { x += load[0] * lw; w += lw; }
  return x / w;
};
// Lean the torso (head follows) until the centre of mass sits over x.
const balance = (R, p, x, lo = -30, hi = 75, load, hk = 0.4) =>
  R.solve((t) => ({ ...p, torso: t, head: t * hk }), (J) => com(J, load && load(J)), x, lo, hi);

// Pose from a hip position and ankle targets: legs by IK, knee forward.
const legsTo = (R, hip, o) => {
  const side = (m) => {
    if (!m || !m.ank) return m;
    const [a, b] = R.ik(hip, m.ank, R.L.th, R.L.sh, m.bend ?? -1);
    return { ...m, leg: [a, b, m.ft ?? 90] };
  };
  return { ...o, n: side(o.n), f: side(o.f), pin: ["hip", hip[0], hip[1]] };
};

// Barbell positions relative to the torso.
const backBar = (R, J) => { const bk = R.dv(R.ang(J.hip, J.sho) - 90); return [J.sho[0] + bk[0] * R.Wd.torso * 0.45, J.sho[1] + bk[1] * R.Wd.torso * 0.45 - 4]; };
const frontBar = (R, J) => { const fw = R.dv(R.ang(J.hip, J.sho) + 90); return [J.sho[0] + fw[0] * R.Wd.torso * 0.62, J.sho[1] + fw[1] * R.Wd.torso * 0.62 + 2]; };
const backArm = (R) => ({ armTo: (J) => { const b = backBar(R, J); return [b[0] + 4, b[1] + 2]; }, bend: -1, handA: 30, armScale: 0.62 });

// Dumbbells hanging in both hands (end-on).
const dbs = (R) => ({
  pre: (J) => R.eq.dumbbellEnd(R.mv(R.mv(J.wrf, [-6 * R.S, -4 * R.S], 1), [0, 1], 9), 14),
  post: (J) => R.eq.dumbbellEnd(R.mv(J.wrn, [0, 1], 9), 14),
});
const figDb = (R, p, extraPre, extraPost) => {
  const d = dbs(R);
  return R.fig(p, (J) => { if (extraPre) extraPre(J); d.pre(J); }, (J) => { d.post(J); if (extraPost) extraPost(J); });
};

// Hand-drawn arm (for foreshortened holds the rig's equal-length arm can't show). Hide the rig arm with armScale ~0.
const NOARM = { arm: [180, 180, 180], armScale: 0.01 };
const drawArm = (R, sho, el, wr, hn, far) => {
  const o = far ? [-6 * R.S, -4 * R.S] : [0, 0], m = (p) => [p[0] + o[0], p[1] + o[1]];
  const segs = [[sho, el, R.Wd.ua], [el, wr, R.Wd.fa], [wr, hn, R.Wd.hand]].map(([a, b, w]) => [m(a), m(b), w]);
  if (!far) segs.forEach(([a, b, w]) => R.line(a, b, w + 5, R.C.bg));
  segs.forEach(([a, b, w]) => R.line(a, b, w, far ? R.C.far : R.C.near));
};
// Front-rack arm: elbow forward, short (foreshortened) forearm up to the bar.
const rackArm = (R, J, bar, far) => {
  const t = R.ang(J.hip, J.sho), el = R.add(J.sho, t + 100, R.L.ua * 0.72), wr = [bar[0] + 4, bar[1] + 5];
  drawArm(R, J.sho, el, wr, R.add(wr, t - 15, R.L.hand * 0.8), far);
};
// Vertical dumbbell held at the chest (goblet).
const gobletBell = (R, c) => {
  R.line([c[0], c[1] - 20], [c[0], c[1] + 20], 6, R.C.eq);
  R.rect(c[0] - 13, c[1] - 24, 26, 11, { r: 3, fill: R.C.eq });
  R.rect(c[0] - 13, c[1] + 13, 26, 11, { r: 3, fill: R.C.eq });
};

// --- front view ---
const mir = (leg) => [360 - leg[0], 360 - leg[1], 360 - leg[2]];
// Point one leg (side s) from its hip straight at a target ankle, foreshortening it to fit.
const reachLeg = (R, p, s, target, bend = 8, ft) => {
  const J = R.joints(p), hip = J["hip" + s], a = R.ang(hip, target), d = Math.hypot(target[0] - hip[0], target[1] - hip[1]);
  const k = s === "n" ? 1 : -1, ls = d / ((R.L.th + R.L.sh) * Math.cos((bend * Math.PI) / 180));
  return { ...p, [s]: { ...p[s], leg: [a + k * bend, a - k * bend, ft ?? (s === "n" ? 250 : 110)], ls } };
};
// Hands together in front of the chest.
const clasp = (R, k = 1) => (k < 0 ? { arm: [192, 58, 20] } : { arm: [168, 302, 340] });

// --- split stance (side view) ---
// o: {hx, front: "n"|"f", fa: front ankle, ba: back ankle, bft: back foot angle, knee: back-knee y (bottom) or null (top), torso}
const split = (R, o) => {
  const fr = o.front || "n", bk = fr === "n" ? "f" : "n";
  const arms = { arm: HANG };
  const make = (hy) => legsTo(R, [o.hx, hy], { torso: o.torso ?? 0, head: o.torso ?? 0, [fr]: { ank: o.fa, ...arms }, [bk]: { ank: o.ba, ft: o.bft ?? 125, ...arms } });
  if (o.knee != null) return R.solve(make, (J) => J["kn" + bk][1], o.knee, o.fa[1] - 200, o.fa[1] - 40);
  // Top: front leg nearly straight.
  const d = (R.L.th + R.L.sh) * 0.985, dx = o.fa[0] - o.hx;
  return make(o.fa[1] - Math.sqrt(d * d - dx * dx));
};
const standing = (R, x, FL, arm = HANG, y) => ({ torso: 0, head: 0, n: { leg: [180, 180, 90], arm }, pin: ["ann", x, y ?? FL - FT(R)] });

// Padded bar along a line (machine pads, back rests).
const pad = (R, a, b, w = 14) => { R.line(a, b, w + 6, R.C.eq3); R.line(a, b, w, R.C.eq2); };
const pivot = (R, c) => R.circle(c, 6, { fill: R.C.eq2, stroke: R.C.eq, width: 3 });

export default {
  "squat.front.barbell": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const bar = (J) => frontBar(R, J);
      const over = (p, x) => R.solve((t) => ({ ...p, torso: t, head: t * 0.3 }), (J) => bar(J)[0], x, -10, 60);
      const A = { torso: 0, head: 0, n: { leg: [180, 180, 90], ...NOARM }, pin: ["ann", 190, FL - FT(R)] };
      const B = over({ n: { leg: [88, 207, 90], ...NOARM }, pin: ["ann", 470, FL - FT(R)] }, 470 + R.L.ft * 0.35);
      const pre = (J) => { R.eq.plate(bar(J), 25); rackArm(R, J, bar(J), true); };
      const post = (J) => rackArm(R, J, bar(J));
      const J1 = R.fig(A, pre, post), J2 = R.fig(B, pre, post);
      const ax = J2.sho[0] + 105;
      R.arrow([[ax, J1.sho[1] - 10], [ax, J2.sho[1] + 4]]);
    },
  },

  "squat.goblet": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const bell = (J) => { const fw = R.dv(R.ang(J.hip, J.sho) + 90); return R.mv(R.mv(J.sho, fw, R.Wd.torso / 2 + 13), [0, 1], 30); };
      const arm = { armTo: (J) => { const b = bell(J); return [b[0] - 4, b[1] + 6]; }, bend: 1, handA: 10, armScale: 0.8 };
      const A = balance(R, { n: { leg: [180, 180, 90], ...arm }, pin: ["ann", 190, FL - FT(R)] }, 190 + 10, -10, 60, bell);
      const B = balance(R, { n: { leg: [86, 208, 90], ...arm }, pin: ["ann", 470, FL - FT(R)] }, 470 + 10, -10, 60, bell);
      const db = (J) => gobletBell(R, bell(J));
      const J1 = R.fig(A, null, null, db), J2 = R.fig(B, null, null, db);
      const ax = J2.sho[0] + 95;
      R.arrow([[ax, J1.sho[1] - 10], [ax, J2.sho[1] + 4]]);
    },
  },

  "squat.box": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const arm = backArm(R);
      const bar = (J) => backBar(R, J);
      const over = (p, x) => R.solve((t) => ({ ...p, torso: t, head: t * 0.3 }), (J) => bar(J)[0], x, -10, 70);
      const A = over({ n: { leg: [180, 180, 90], ...arm }, pin: ["ann", 200, FL - FT(R)] }, 200 - 2);
      const B = over({ n: { leg: [90, 192, 90], ...arm }, pin: ["ann", 490, FL - FT(R)] }, 490 + R.L.ft * 0.3);
      const JB = R.joints(B);
      const top = JB.hip[1] + R.Wd.th / 2, bw = 66;
      const box = (x) => R.eq.box(x - bw / 2, top, bw, FL + 3 - top);
      box(JB.hip[0] - 18 - 290); box(JB.hip[0] - 18);
      const plate = (J) => R.eq.plate(bar(J), 25);
      const J1 = R.fig(A, plate), J2 = R.fig(B, plate);
      const ax = J2.sho[0] + 95;
      R.arrow([[ax, J1.sho[1] - 10], [ax, J2.sho[1] + 4]]);
    },
  },

  "squat.bodyweight": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const arm = { arm: [90, 90, 90] };
      const A = { torso: 0, head: 0, n: { leg: [180, 180, 90], ...arm }, pin: ["ann", 180, FL - FT(R)] };
      const B = balance(R, { n: { leg: [84, 205, 90], ...arm }, pin: ["ann", 460, FL - FT(R)] }, 460 + 10, -10, 60);
      const J1 = R.fig(A), J2 = R.fig(B);
      const ax = J2.sho[0] + 125;
      R.arrow([[ax, J1.sho[1] - 10], [ax, J2.sho[1] + 4]]);
    },
  },

  "squat.smith_machine": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const arm = backArm(R);
      const bar = (J) => backBar(R, J);
      const over = (p, x) => R.solve((t) => ({ ...p, torso: t, head: t * 0.3 }), (J) => bar(J)[0], x, -10, 70);
      const xs = [190, 470];
      const A = over({ n: { leg: [180, 180, 90], ...arm }, pin: ["ann", xs[0], FL - FT(R)] }, xs[0] - 16);
      const B = over({ n: { leg: [80, 198, 90], ...arm }, pin: ["ann", xs[1], FL - FT(R)] }, xs[1] - 16);
      for (const x of xs) { R.rect(x - 16 - 5, 24, 10, FL + 3 - 24, { r: 3, fill: R.C.eq2, stroke: R.C.eq3, width: 3 }); }
      const plate = (J) => R.eq.plate(bar(J), 22);
      const J1 = R.fig(A, plate), J2 = R.fig(B, plate);
      const ax = J2.sho[0] + 95;
      R.arrow([[ax, J1.sho[1] - 10], [ax, J2.sho[1] + 4]]);
    },
  },

  "squat.wall_sit": {
    view: "side",
    draw(R) {
      const FL = 282;
      R.floor(FL);
      const wx = 262;
      R.rect(wx - 16, 24, 16, FL + 3 - 24, { r: 3, fill: R.C.eq2, stroke: R.C.eq3, width: 3 });
      const ax = wx + R.Wd.torso / 2 + 2 + R.L.th;
      R.fig({ torso: 0, head: 0, n: { leg: [90, 180, 90], arm: [172, 120, 110] }, pin: ["ann", ax, FL - FT(R)] });
    },
  },

  "squat.sissy": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const post = (J) => R.line([J.hnn[0] + 2, 120], [J.hnn[0] + 2, FL + 2], 8, R.C.eq3);
      const gy = 172;
      // Start: tall, holding a post at the side.
      const x1 = 180;
      const A = { torso: 0, head: 0, n: { leg: [180, 180, 90], armTo: (J) => [J.sho[0] + 38, gy], bend: 1, handA: 175 }, pin: ["ann", x1, FL - FT(R)] };
      // End: on the toes, knees forward, knees-to-head in one line.
      const x2 = 455, ft = 122, th = 132;
      const tip = [x2 + 34, FL - FT(R)], ank = onToe(R, tip[0], tip[1], ft);
      const B = { torso: th + 180, head: th + 190, n: { leg: [th, 236, ft], armTo: (J) => [J.sho[0] + 64, gy + 22], bend: 1, handA: 175 }, pin: ["ann", ank[0], ank[1]] };
      const J1 = R.fig(A, post), J2 = R.fig(B, post);
      R.arrow([[J2.knn[0] + 36, J2.knn[1] - 70], [J2.knn[0] + 66, J2.knn[1] - 26]]);
    },
  },

  "squat.pistol": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const arm = { arm: [90, 90, 90] };
      const A = balance(R, { n: { leg: [180, 180, 90], ...arm }, f: { leg: [148, 148, 70], arm: [90, 90, 90] }, pin: ["ann", 160, FL - FT(R)] }, 160 + 10, -10, 60);
      const B = balance(R, { n: { leg: [66, 218, 90], ...arm }, f: { leg: [84, 86, 60], arm: [90, 90, 90] }, pin: ["ann", 430, FL - FT(R)] }, 430 + 12, -10, 75);
      const J1 = R.fig(A), J2 = R.fig(B);
      const ax = J2.ann[0] - 70;
      R.arrow([[ax, J1.hip[1] - 10], [ax, J2.hip[1] - 50]]);
    },
  },

  "squat.skater": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = balance(R, { n: { leg: [180, 180, 90], arm: [175, 175, 175] }, f: { leg: [192, 282, 220], arm: [185, 185, 185] }, pin: ["ann", 170, FL - FT(R)] }, 170 + 10, -10, 60);
      // Bottom: back knee just above the floor.
      const make = (fth) => ({ torso: 52, head: 30, n: { leg: [100, 206, 90], arm: [100, 96, 96] }, f: { leg: [fth, 282, 225], arm: [96, 96, 96] }, pin: ["ann", 470, FL - FT(R)] });
      const B = R.solve(make, (J) => J.knf[1], FL - 22, 150, 240);
      const J1 = R.fig(A), J2 = R.fig(B);
      R.arrow([[J2.knf[0] - 8, J2.knf[1] - 100], [J2.knf[0] - 8, J2.knf[1] - 40]]);
    },
  },

  "squat.sumo": {
    view: "front",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const arms = (p) => ({ ...p, n: { ...p.n, arm: [171, 176, 180] }, f: { ...p.f, arm: [189, 184, 180] } });
      const A = arms({ front: true, farArmFront: true, torso: 0, head: 0, n: { leg: [204, 186, 245] }, f: { leg: mir([204, 186, 245]) }, pin: ["ann", 150, FL - FT(R)] });
      const B = arms({ front: true, farArmFront: true, torso: 0, head: 0, n: { leg: [238, 184, 245] }, f: { leg: mir([238, 184, 245]) }, pin: ["ann", 400, FL - FT(R)] });
      const bell = (J) => gobletBell(R, [(J.hnn[0] + J.hnf[0]) / 2, (J.hnn[1] + J.hnf[1]) / 2 + 20]);
      const J1 = R.fig(A, null, bell), J2 = R.fig(B, null, bell);
      const ax = J2.anf[0] + 60;
      R.arrow([[ax, J2.hip[1] - 100], [ax, J2.hip[1] - 30]]);
    },
  },

  "squat.cossack": {
    view: "front",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = { front: true, farArmFront: true, torso: 0, head: 0, n: { leg: [214, 212, 245], ...clasp(R, -1) }, f: { leg: mir([214, 212, 245]), ...clasp(R, 1) }, pin: ["ann", 110, FL - FT(R)] };
      const J1 = R.joints(A);
      // Shift into the right hip; left leg straight, toes up.
      let B = { front: true, farArmFront: true, torso: 6, head: 2, n: { leg: [240, 240, 0], ...clasp(R, -1) }, f: { leg: [100, 178, 110], ...clasp(R, 1) }, pin: ["anf", 520, FL - FT(R)] };
      B = reachLeg(R, B, "n", [520 - (J1.anf[0] - J1.ann[0]), FL - FT(R) - 4], 0, 20);
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.knf[0] + 14, J2.hip[1] - 90], [J2.knf[0] + 34, J2.hip[1] - 40]]);
    },
  },

  "lunge.lateral": {
    view: "front",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = { front: true, farArmFront: true, torso: 0, head: 0, n: { leg: [184, 181, 245], ...clasp(R, -1) }, f: { leg: mir([184, 181, 245]), ...clasp(R, 1) }, pin: ["ann", 150, FL - FT(R)] };
      let B = { front: true, farArmFront: true, torso: 8, head: 3, n: { leg: [240, 240, 245], ...clasp(R, -1) }, f: { leg: [128, 180, 110], ...clasp(R, 1) }, pin: ["anf", 520, FL - FT(R)] };
      B = reachLeg(R, B, "n", [520 - 190, FL - FT(R)], 0, 245);
      R.fig(A); const J2 = R.fig(B);
      R.arrow([[J2.hip[0] - 20, FL - 30], [J2.anf[0] - 22, FL - 30]]);
    },
  },

  "lunge.curtsy": {
    view: "front",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = { front: true, farArmFront: true, torso: 0, head: 0, n: { leg: [182, 180, 245], ...clasp(R, -1) }, f: { leg: mir([182, 180, 245]), ...clasp(R, 1) }, pin: ["ann", 180, FL - FT(R)] };
      // Right leg steps behind and across; left knee bends toward the viewer (shorter).
      let B = { front: true, farArmFront: true, torso: -4, head: 0, n: { leg: [192, 174, 245], ls: 0.72, ...clasp(R, -1) }, f: { leg: [200, 200, 180], ...clasp(R, 1) }, pin: ["ann", 470, FL - FT(R)] };
      B = reachLeg(R, B, "f", [470 - 62, FL - FT(R) - 10], 22, 200);
      const J1 = R.fig(A), J2 = R.fig(B);
      R.arrow([[J2.hip[0] + 64, FL - 60], [J2.hip[0] + 40, FL - 4], [J2.anf[0] - 4, FL - 40]], { dash: [2, 10] });
    },
  },

  "step_up.lateral": {
    view: "front",
    draw(R) {
      const FL = 304, sh = 30;
      R.floor(FL);
      const step = (x) => R.eq.box(x - 40, FL + 3 - sh, 80, sh);
      // Start: left foot on the step, right foot on the floor.
      let A = { front: true, farArmFront: true, torso: -6, head: -2, n: { leg: [190, 186, 245], ls: 0.92, ...clasp(R, -1) }, f: { leg: [176, 178, 110], ls: 0.92, ...clasp(R, 1) }, pin: ["anf", 205, FL - FT(R)] };
      A = reachLeg(R, A, "n", [140, FL - sh - FT(R)], 10);
      const B = { front: true, farArmFront: true, torso: 0, head: 0, n: { leg: [180, 180, 245], ls: 0.92, ...clasp(R, -1) }, f: { leg: [172, 186, 110], ls: 0.8, ...clasp(R, 1) }, pin: ["ann", 420, FL - sh - FT(R)] };
      const J1 = R.joints(A), J2 = R.joints(B);
      step(J1.ann[0] + 4); step(J2.ann[0] + 4);
      R.fig(A); R.fig(B);
      const ax = J2.anf[0] + 70;
      R.arrow([[ax, J1.hip[1] + 10], [ax, J2.hip[1] + 10]]);
    },
  },

  "hip_adduction.machine": {
    view: "front",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const seatY = 214;
      const machine = (x) => {
        R.rect(x - 50, seatY - 120, 100, 118, { r: 10, fill: C.eq2, stroke: C.eq3, width: 3 });
        R.line([x, seatY + 14], [x, FL + 2], 10, C.eq3);
        R.line([x - 70, FL + 2], [x + 70, FL + 2], 8, C.eq3);
        R.rect(x - 64, seatY, 128, 16, { r: 6, fill: C.eq2, stroke: C.eq3, width: 3 });
      };
      const arms = { n: { arm: [196, 182, 180] }, f: { arm: [164, 178, 180] } };
      const fig = (x, th) => ({ front: true, farArmFront: true, torso: 0, head: 0, n: { leg: [th, 182, 245], ls: 0.62, ...arms.n }, f: { leg: mir([th, 182, 245]), ls: 0.62, ...arms.f }, pin: ["hip", x, seatY - 8] });
      const pad = (J, s, k) => R.rect(J["kn" + s][0] + k * (R.Wd.th / 2 + 4) - 5, J["kn" + s][1] - 16, 10, 32, { r: 4, fill: C.eq2, stroke: C.eq, width: 3 });
      const pads = (J) => { pad(J, "n", 1); pad(J, "f", -1); };
      machine(170); machine(470);
      R.fig(fig(170, 252), null, pads); const J2 = R.fig(fig(470, 196), null, pads);
      const y = J2.knn[1] - 34;
      R.arrow([[J2.knn[0] - 62, y], [J2.knn[0] - 22, y]]);
      R.arrow([[J2.knf[0] + 62, y], [J2.knf[0] + 22, y]]);
    },
  },

  split_squat: {
    view: "side",
    draw(R) {
      const FL = 300, ay = FL - FT(R);
      R.floor(FL);
      const at = (hx, knee) => split(R, { hx, fa: [hx + 70, ay], ba: onToe(R, hx - 78, ay, 125), knee });
      const J1 = figDb(R, at(170)), J2 = figDb(R, at(450, FL - 22));
      const ax = J2.hip[0] + 130;
      R.arrow([[ax, J1.hip[1] - 30], [ax, J2.hip[1] - 30]]);
    },
  },

  "split_squat.bulgarian": {
    view: "side",
    draw(R) {
      const FL = 300, ay = FL - FT(R), bh = 52;
      R.floor(FL);
      const bench = (hx) => R.eq.bench(hx - 150, FL - bh - 16 + 3, 84, 16, false);
      const benchLegs = (hx) => { R.line([hx - 138, FL - bh + 3], [hx - 138, FL + 2], 7, R.C.eq3); R.line([hx - 78, FL - bh + 3], [hx - 78, FL + 2], 7, R.C.eq3); };
      const at = (hx, knee) => split(R, { hx, torso: 8, fa: [hx + 72, ay], ba: [hx - 92, FL - bh - 16 + 3 - FT(R) + 2], bft: 262, knee });
      for (const hx of [190, 480]) { benchLegs(hx); bench(hx); }
      const J1 = figDb(R, at(190)), J2 = figDb(R, at(480, FL - 26));
      const ax = J2.hip[0] + 125;
      R.arrow([[ax, J1.hip[1] - 30], [ax, J2.hip[1] - 30]]);
    },
  },

  "lunge.forward": {
    view: "side",
    draw(R) {
      const FL = 300, ay = FL - FT(R);
      R.floor(FL);
      const J1 = figDb(R, standing(R, 150, FL));
      const hx = 430, B = split(R, { hx, fa: [hx + 74, ay], ba: onToe(R, hx - 78, ay, 125), knee: FL - 22 });
      const J2 = figDb(R, B);
      R.arrow([[J2.knn[0] - 4, J2.knn[1] - 52], [J2.knn[0] + 50, J2.knn[1] - 52]]);
    },
  },

  "lunge.reverse": {
    view: "side",
    draw(R) {
      const FL = 300, ay = FL - FT(R);
      R.floor(FL);
      const J1 = figDb(R, standing(R, 190, FL));
      const hx = 470, B = split(R, { hx, fa: [hx + 74, ay], ba: onToe(R, hx - 80, ay, 125), knee: FL - 22 });
      const J2 = figDb(R, B);
      const y = J2.hip[1] - 40;
      R.arrow([[J2.hip[0] - 36, y], [J2.anf[0] - 30, y]]);
    },
  },

  "lunge.reverse.deficit": {
    view: "side",
    draw(R) {
      const FL = 300, sh = 20, ay = FL - FT(R);
      R.floor(FL);
      const step = (x) => R.eq.box(x - 40, FL + 3 - sh, 80, sh);
      const A = standing(R, 190, FL, HANG, ay - sh);
      const hx = 470, B = split(R, { hx, torso: 6, fa: [hx + 72, ay - sh], ba: onToe(R, hx - 84, ay, 125), knee: FL - 19 });
      step(190 + 6); step(hx + 72 + 6);
      const J1 = figDb(R, A), J2 = figDb(R, B);
      const y = J2.hip[1] - 40;
      R.arrow([[J2.hip[0] - 36, y], [J2.anf[0] - 30, y]]);
    },
  },

  "lunge.walking": {
    view: "side",
    draw(R) {
      const FL = 300, ay = FL - FT(R);
      R.floor(FL);
      const at = (hx, front) => split(R, { hx, front, fa: [hx + 74, ay], ba: onToe(R, hx - 78, ay, 125), knee: FL - 22 });
      const J1 = figDb(R, at(160, "n")), J2 = figDb(R, at(450, "f"));
      R.arrow([[J1.hip[0] + 10, J1.hd[1] - 4], [(J1.hip[0] + J2.hip[0]) / 2 + 10, J1.hd[1] - 50], [J2.hip[0] - 10, J2.hd[1] - 4]], { dash: [2, 10] });
    },
  },

  step_up: {
    view: "side",
    draw(R) {
      const FL = 312, bh = 36, ay = FL - FT(R), ls = 0.95;
      R.floor(FL);
      const box = (x) => R.eq.box(x - 46, FL + 3 - bh, 92, bh);
      // Start: near foot on the box, far foot on the floor behind (leg nearly straight).
      const hx1 = 170, top = ay - bh, fa = onToe(R, hx1 - 46, ay, 115);
      const d = (R.L.th + R.L.sh) * ls * 0.99, hy = fa[1] - Math.sqrt(d * d - (hx1 - fa[0]) ** 2);
      const ik = (t) => { const [a, b] = R.ik([hx1, hy], t, R.L.th * ls, R.L.sh * ls, -1); return [a, b]; };
      const A = { torso: 10, head: 6, n: { leg: [...ik([hx1 + 58, top]), 90], ls, arm: HANG }, f: { leg: [...ik(fa), 115], ls, arm: HANG }, pin: ["hip", hx1, hy] };
      const B = { torso: 0, head: 0, n: { leg: [180, 180, 90], ls, arm: HANG }, pin: ["ann", 470, top] };
      box(hx1 + 58 + 10); box(470 + 10);
      const J1 = figDb(R, A), J2 = figDb(R, B);
      const ax = J2.hip[0] + 90;
      R.arrow([[ax, J1.hip[1] + 20], [ax, J2.hip[1] + 20]]);
    },
  },

  "squat.hack": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C, T = -28, ls = 0.95;
      R.floor(FL);
      const L = (R.L.th + R.L.sh) * ls;
      const make = (hip0, s) => {
        const hip = R.add(hip0, T + 180, s), ank = R.add(hip0, 168, L * 0.97);
        const [a, b] = R.ik(hip, ank, R.L.th * ls, R.L.sh * ls, -1);
        return { torso: T, head: T + 14, n: { leg: [a, b, 72], ls, armTo: (J) => R.add(R.add(J.hip, T + 90, 18), T, 12), bend: -1, handA: 170 }, pin: ["hip", hip[0], hip[1]] };
      };
      const sled = (hip0) => {
        const ank = R.add(hip0, 168, L * 0.97), bk = (p, k) => R.add(p, T - 90, k);
        // Rail behind the pad, foot plate under the feet, base on the floor.
        const r0 = bk(R.add(hip0, T + 180, 130), 26), r1 = bk(R.add(hip0, T, 120), 26);
        R.line(r0, r1, 8, C.eq3);
        const pl = R.add(ank, 162, FT(R) + 2);
        R.line(R.add(pl, 72, -24), R.add(pl, 72, 34), 8, C.eq);
        R.line([pl[0] - 30, FL + 2], [pl[0] + 40, FL + 2], 8, C.eq3);
        R.line(R.add(pl, 162, 4), [pl[0] + 6, FL + 2], 8, C.eq3);
      };
      const back = (J) => { const bk = (p) => R.add(p, T - 90, R.Wd.torso / 2 + 9); pad(R, bk(R.add(J.hip, T, -4)), bk(R.add(J.sho, T, 6)), 12); pad(R, R.add(J.sho, T, 14), R.add(R.add(J.sho, T, 14), T + 90, 10), 12); };
      const h1 = [180, 172], h2 = [450, 172];
      sled(h1); sled(h2);
      const J1 = R.fig(make(h1, 0), back), J2 = R.fig(make(h2, 62), back);
      R.arrow([R.add(J2.sho, T + 90, 50), R.add(R.add(J2.sho, T + 90, 50), T + 180, 60)]);
    },
  },

  leg_press: {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C, T = -64, RA = 45;
      R.floor(FL);
      const make = (hip, d) => {
        const ank = R.add(hip, RA, d), [a, b] = R.ik(hip, ank, R.L.th, R.L.sh, -1);
        return { torso: T, head: T + 30, n: { leg: [a, b, RA - 90 + 12], arm: [170, 120, 120] }, pin: ["hip", hip[0], hip[1]] };
      };
      const seat = (hip) => {
        const bk = (p, k) => R.add(p, T - 90, k);
        pad(R, bk(R.add(hip, T, -6), R.Wd.torso / 2 + 9), bk(R.add(hip, T, 90), R.Wd.torso / 2 + 9), 14);
        pad(R, [hip[0] - 24, hip[1] + R.Wd.th / 2 + 9], [hip[0] + 26, hip[1] + R.Wd.th / 2 + 9], 12);
        R.line([hip[0] - 2, hip[1] + 30], [hip[0] - 2, FL + 2], 10, C.eq3);
        R.line([hip[0] - 50, FL + 2], [hip[0] + 150, FL + 2], 8, C.eq3);
        // Rail under the sled.
        R.line(R.add([hip[0] + 30, hip[1] + 40], RA, 0), R.add([hip[0] + 30, hip[1] + 40], RA, 170), 8, C.eq3);
      };
      const plate = (J) => { const c = R.add(J.ann, RA, FT(R) + 4), hip = J.hip, P0 = [hip[0] + 30, hip[1] + 40], v = R.dv(RA), t = (c[0] - P0[0]) * v[0] + (c[1] - P0[1]) * v[1]; R.line(R.add(c, RA - 90, 20), R.add(c, RA + 90, 30), 9, C.eq); R.line(R.add(c, RA + 90, 30), [P0[0] + v[0] * t, P0[1] + v[1] * t], 7, C.eq3); };
      const h1 = [150, 222], h2 = [420, 222];
      seat(h1); seat(h2);
      const J1 = R.fig(make(h1, 72), plate), J2 = R.fig(make(h2, (R.L.th + R.L.sh) * 0.96), plate);
      const a0 = R.add(J2.knn, RA - 90, 34);
      R.arrow([a0, R.add(a0, RA, 50)]);
    },
  },

  leg_extension: {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const make = (x, sh) => ({ torso: -6, head: 0, n: { leg: [92, sh, sh - 90 + 10], arm: [172, 160, 160] }, pin: ["hip", x, 208] });
      const chair = (J) => {
        pad(R, [J.hip[0] - 26, J.hip[1] + R.Wd.th / 2 + 9], [J.knn[0] - 10, J.knn[1] + R.Wd.th / 2 + 9], 12);
        pad(R, R.add(J.hip, 270 - 6, R.Wd.torso / 2 + 10), R.add(R.add(J.hip, 270 - 6, R.Wd.torso / 2 + 10), -6, 86), 14);
        R.line([J.hip[0] + 4, J.hip[1] + 30], [J.hip[0] + 4, FL + 2], 10, C.eq3);
        R.line([J.hip[0] - 50, FL + 2], [J.hip[0] + 60, FL + 2], 8, C.eq3);
      };
      const lever = (J) => {
        const sa = R.ang(J.knn, J.ann), roll = R.add(J.ann, sa - 90, R.Wd.sh / 2 + 9);
        R.line(J.knn, R.add(roll, sa, 4), 6, C.eq);
        pivot(R, J.knn);
        R.circle(roll, 10, { fill: C.eq2, stroke: C.eq3, width: 3 });
      };
      const A = make(190, 180), B = make(440, 92);
      R.fig(A, chair, lever); const J2 = R.fig(B, chair, lever);
      const k = J2.knn;
      R.arrow([[k[0] + 30, k[1] + 72], [k[0] + 92, k[1] + 66], [k[0] + 100, k[1] + 30]]);
    },
  },

  "calf_raise.standing": {
    view: "side",
    draw(R) {
      const FL = 304, C = R.C, bh = 22, top = FL - bh;
      R.floor(FL);
      const make = (tx, ft) => ({ torso: 0, head: 0, n: { leg: [180, 180, ft], ls: 0.96, armTo: (J) => [J.sho[0] + 14, J.sho[1] - 10], bend: 1, handA: 0, armScale: 0.8 }, pin: ["ton", tx, top - FT(R) + 3] });
      const machine = (J) => {
        const tx = J.hip[0] - 52;
        R.eq.tower(tx, 30, FL + 2, 18);
        R.line([tx, J.sho[1] - 14], [J.sho[0] + 18, J.sho[1] - 14], 7, C.eq);
        pad(R, [J.sho[0] - 10, J.sho[1] - 8], [J.sho[0] + 8, J.sho[1] - 8], 10);
      };
      const block = (tx) => R.eq.box(tx - 14, top + 3, 64, bh);
      block(220); block(490);
      const J1 = R.fig(make(220, 66), machine), J2 = R.fig(make(490, 128), machine);
      const ax = J2.ton[0] + 70;
      R.arrow([[ax, J1.hip[1] + 20], [ax, J2.hip[1] - 20]]);
    },
  },

  "calf_raise.seated": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C, bh = 20, top = FL - bh, ty = top - FT(R) + 3;
      R.floor(FL);
      const make = (tx, ft) => {
        const a0 = onToe(R, tx, ty, 66), hip = [a0[0] - R.L.th, a0[1] - R.L.sh];
        const [a, b] = R.ik(hip, onToe(R, tx, ty, ft), R.L.th, R.L.sh, -1);
        return { torso: 0, head: 0, n: { leg: [a, b, ft], armTo: (J) => [J.knn[0] - 30, J.knn[1] - R.Wd.th / 2 - 14], bend: 1, handA: 100, armScale: 0.9 }, pin: ["hip", hip[0], hip[1]] };
      };
      const seat = (tx) => {
        const a0 = onToe(R, tx, ty, 66), hip = [a0[0] - R.L.th, a0[1] - R.L.sh];
        R.eq.box(hip[0] - 34, hip[1] + R.Wd.th / 2 + 2, 62, FL + 3 - hip[1] - R.Wd.th / 2 - 2);
        R.eq.box(tx - 14, top + 3, 50, bh);
      };
      const kneePad = (J) => {
        const p = [J.knn[0] - 14, J.knn[1] - R.Wd.th / 2 - 9], col = J.ton[0] + 42;
        R.line([col, FL + 2], [col, p[1] - 2], 10, C.eq3);
        R.line([col, p[1] - 2], [p[0], p[1] - 2], 7, C.eq);
        pad(R, [p[0] - 14, p[1]], [p[0] + 18, p[1]], 10);
      };
      seat(190); seat(460);
      const J1 = R.fig(make(190, 66), null, kneePad), J2 = R.fig(make(460, 126), null, kneePad);
      const ax = J2.ton[0] + 76;
      R.arrow([[ax, J1.knn[1] + 10], [ax, J2.knn[1] - 30]]);
    },
  },

  "calf_raise.single_leg": {
    view: "side",
    draw(R) {
      const FL = 304, C = R.C, bh = 22, top = FL - bh;
      R.floor(FL);
      const make = (tx, ft) => ({ torso: 0, head: 0, n: { leg: [180, 180, ft], ls: 0.96, armTo: (J) => [tx + 48, J.sho[1] + 18], bend: 1, handA: 70 }, f: { leg: [186, 262, 215], ls: 0.96, arm: HANG }, pin: ["ton", tx, top - FT(R) + 3] });
      const wall = (tx) => R.rect(tx + 56, 24, 16, FL + 3 - 24, { r: 3, fill: C.eq2, stroke: C.eq3, width: 3 });
      const step = (tx) => R.eq.box(tx - 14, top + 3, 50, bh);
      for (const tx of [200, 480]) { wall(tx); step(tx); }
      const J1 = R.fig(make(200, 66)), J2 = R.fig(make(480, 128));
      const ax = J2.hip[0] - 70;
      R.arrow([[ax, J1.hip[1] + 20], [ax, J2.hip[1] - 20]]);
    },
  },

  tibialis_raise: {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C, T = -14, LA = 166;
      R.floor(FL);
      const make = (x, ft) => ({ torso: T, head: T + 10, n: { leg: [LA, LA, ft], arm: [182, 178, 178] }, pin: ["ann", x, FL - FT(R)] });
      const wall = (p) => { const J = R.joints(p), bx = R.add(J.sho, T - 90, R.Wd.torso / 2)[0]; R.rect(bx - 16, 24, 16, FL + 3 - 24, { r: 3, fill: C.eq2, stroke: C.eq3, width: 3 }); };
      const A = make(250, 96), B = make(530, 40);
      wall(A); wall(B);
      R.fig(A); const J2 = R.fig(B);
      const a = J2.ann, r = R.L.ft + 14;
      R.arrow([R.add(a, 92, r), R.add(a, 66, r + 14), R.add(a, 42, r)]);
    },
  },
};
