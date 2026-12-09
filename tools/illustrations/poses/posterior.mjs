// Posterior chain: deadlifts, hinges, hip thrusts, bridges, leg curls, abduction, band walks.
const FT = (R) => R.Wd.ft / 2;
const grip = (R, J, s = "n") => R.lerp(J["wr" + s], J["hn" + s], 0.5);

// Standing pose pinned at the near ankle. o: torso, head, leg, arm, f (far side), pin.
const stand = (R, x, FL, o = {}) => ({
  torso: o.torso ?? 0, head: o.head ?? (o.torso ?? 0) * 0.7,
  n: { leg: o.leg || [180, 180, 90], arm: o.arm || [180, 180, 180], ...(o.n || {}) },
  f: o.f, pin: o.pin || ["ann", x, FL - FT(R)], farArmFront: o.farArmFront,
});

// Hinge: arms hang at `arm` angle; the thigh angle is solved so the grip sits at height gy and
// the shin angle so it sits at x = gx (bar over mid-foot).
const reach = (R, mk, gx, gy, s = [178, 222]) =>
  R.solve((sa) => R.solve((t) => mk(t, sa), (J) => grip(R, J)[1], gy, 70, 182), (J) => grip(R, J)[0], gx, s[0], s[1]);

// Barbell pull from the floor (or a rack): start hinge on the left, lockout on the right.
const pull = (R, o) => {
  const FL = 300, x1 = o.x1 ?? 205, x2 = o.x2 ?? 480, mid = R.L.ft * 0.32;
  R.floor(FL);
  const arm = o.arm ?? 184, base = (x) => (t, s) => stand(R, x, FL, { torso: o.torso, head: o.head ?? o.torso * 0.6, leg: [t, s, 90], arm: [arm, arm, arm], ...(o.extra || {}) });
  const A = reach(R, base(x1), x1 + mid, o.barY ?? FL - 31, o.shin);
  const B = stand(R, x2, FL, { torso: -3, head: 0, arm: [181, 181, 181], ...(o.extra || {}) });
  const eqA = (J) => { o.under?.(J); if (!o.front) o.draw(J, grip(R, J)); }, eqB = (J) => { o.under?.(J); if (!o.front) o.draw(J, grip(R, J)); };
  const post = o.front ? (J) => o.draw(J, grip(R, J)) : null;
  const J1 = R.fig(A, eqA, post), J2 = R.fig(B, eqB, post);
  const ax = x2 + (o.ax ?? 62);
  R.arrow([[ax, grip(R, J1)[1] + 6], [ax, grip(R, J2)[1] - 4]]);
  return [J1, J2];
};

// Arc arrow around centre c from angle a0 to a1 at radius r (rig angles).
const arc = (R, c, r, a0, a1) => {
  const am = (a0 + a1) / 2, k = 1 / Math.cos(((a1 - a0) / 2) * Math.PI / 180);
  R.arrow([R.add(c, a0, r), R.add(c, am, r * k), R.add(c, a1, r)]);
};

// Bar resting on the upper back (as in the back squat sample).
const backBar = (R, J) => { const bk = R.dv(R.ang(J.hip, J.sho) - 90); return [J.sho[0] + bk[0] * R.Wd.torso * 0.45, J.sho[1] + bk[1] * R.Wd.torso * 0.45 - 4]; };

// Pad: rounded rectangle centred at c, long side along rig angle a.
const pad = (R, c, a, len, th = 16) => R.rect(c[0] - len / 2, c[1] - th / 2, len, th, { r: th / 2, fill: R.C.eq2, stroke: R.C.eq3, width: 3, rot: [a - 90, c[0], c[1]] });
// Bench top from x0 to x1 at height `top`, legs to the floor.
const benchTop = (R, x0, x1, top, FL, h = 16) => {
  R.line([x0 + 16, top + h], [x0 + 16, FL + 2], 7, R.C.eq3); R.line([x1 - 16, top + h], [x1 - 16, FL + 2], 7, R.C.eq3);
  R.rect(x0, top, x1 - x0, h, { r: 6, fill: R.C.eq2, stroke: R.C.eq3, width: 3 });
};
const frame = (R, a, b, w = 7) => R.line(a, b, w, R.C.eq3);
const roller = (R, c, r = 10) => R.circle(c, r, { fill: R.C.eq2, stroke: R.C.eq3, width: 3 });
// Arms folded across the chest.
const folded = (t) => [t + 172, t + 14, t + 14];

// Supine on a bench (hip thrust) or the floor (bridge): pinned at the shoulder, facing up, feet to
// the right. `t` is the torso angle (270 = flat), `th` the thigh angle; the shin is solved so the
// heel is on the floor.
const supine = (R, x, y, FL, t, th, o = {}) => R.solve((s) => ({
  torso: t, head: o.head ?? t, n: { leg: [th, s, 90], ...(o.n || { arm: [92, 92, 92] }) }, f: o.f, pin: ["sho", x, y],
}), (J) => J.ann[1], FL - FT(R), 95, 200);
// Bar across the hip crease.
const hipBar = (R, J) => R.add(R.lerp(J.hip, J.knn, 0.12), R.ang(J.hip, J.sho) + 90, R.Wd.th / 2 + 4);

// Hip thrust: upper back on a bench, hips from low to level. `eq` draws the load.
const thrust = (R, o = {}) => {
  const FL = 262, top = FL - 58, sy = top - R.Wd.torso / 2 + 3;
  R.floor(FL);
  const xs = [100, 410];
  const bench = (i) => benchTop(R, xs[i] - 70, xs[i] + 12, top, FL);
  const mk = (i, t, th, f) => supine(R, xs[i], sy, FL, t, th, { n: o.arms, head: t + (i ? 22 : 10), f });
  const A = o.lowA ? R.solve((t) => mk(0, t, 42, o.fA), (J) => o.lowA(J), FL, 290, 330) : mk(0, 312, 42, o.fA);
  // Top: shins vertical, thighs level; the torso angle is solved so the heels reach the floor.
  const B = R.solve((t) => ({ torso: t, head: t + 22, n: { leg: [90, 180, 90], ...(o.arms || { arm: [92, 92, 92] }) }, f: o.fB, pin: ["sho", xs[1], sy] }), (J) => J.ann[1], FL - FT(R), 255, 300);
  const JA = R.joints(A), JB = R.joints(B);
  bench(0); bench(1);
  const hook = (h, i) => h && ((J) => h(J, i, JA, JB));
  const J1 = R.fig(A, hook(o.pre, 0), hook(o.post, 0)), J2 = R.fig(B, hook(o.pre, 1), hook(o.post, 1));
  const ax = J2.hip[0] + 8, y0 = J2.hip[1] - (o.lift ?? 26);
  R.arrow([[ax, y0], [ax, y0 - 42]]);
  return [J1, J2];
};

// Glute bridge on the floor.
const bridge = (R, o = {}) => {
  const FL = 250, sy = FL - R.Wd.torso / 2 + 1;
  R.floor(FL);
  const A = o.lowA ? R.solve((t) => supine(R, 70, sy, FL, t, 40, { n: o.arms, head: 270, f: o.fA }), o.lowA, FL, 266, 280)
    : supine(R, 70, sy, FL, 271, 40, { n: o.arms, head: 270, f: o.fA });
  const B = supine(R, 375, sy, FL, 244, 70, { n: o.arms, head: 262, f: o.fB });
  const J1 = R.fig(A, o.pre, o.post), J2 = R.fig(B, o.pre, o.post);
  const ax = J2.hip[0] + 6, y0 = J2.hip[1] - (o.lift ?? 26);
  R.arrow([[ax, y0], [ax, y0 - 42]]);
  return [J1, J2];
};

const plate = (R, r = 31) => (J, g) => R.eq.plate(g, r);

export default {
  "deadlift.conventional": {
    view: "side",
    draw(R) {
      pull(R, { torso: 70, head: 45, arm: 188, draw: plate(R) });
    },
  },

  "deadlift.sumo": {
    view: "side",
    draw(R) {
      // Wide stance: shins near vertical, chest up; the far leg shows well apart from the near one.
      pull(R, { torso: 44, head: 26, shin: [176, 200], draw: plate(R) });
    },
  },

  "deadlift.trap_bar": {
    view: "side",
    draw(R) {
      const trap = (J, g) => {
        // The hexagonal frame seen from slightly above, sleeve end-on in the middle.
        R.rect(g[0] - 66, g[1] - 7, 132, 14, { r: 7, stroke: R.C.eq, width: 5 });
        R.eq.plate([g[0], g[1]], 31);
      };
      pull(R, { torso: 45, head: 30, barY: 300 - 36, shin: [180, 224], ax: 96, draw: trap });
    },
  },

  "deadlift.romanian": {
    view: "side",
    draw(R) {
      const FL = 300, x1 = 190, x2 = 445;
      R.floor(FL);
      const A = stand(R, x1, FL, { torso: -2, head: 0, arm: [181, 181, 181] });
      const mk = (t) => stand(R, x2, FL, { torso: t, head: t * 0.7, leg: [158, 188, 90], arm: [180, 180, 180] });
      const B = R.solve(mk, (J) => grip(R, J)[1], FL - 92, 30, 100);
      const p = (J) => R.eq.plate(grip(R, J), 31);
      R.fig(A, p); const J2 = R.fig(B, p);
      arc(R, J2.hip, R.L.torso + 52, 2, 52);
    },
  },

  "deadlift.stiff_leg": {
    view: "side",
    draw(R) {
      pull(R, { torso: 98, head: 78, arm: 180, shin: [178, 192], x1: 225, x2: 500, draw: plate(R) });
    },
  },

  "deadlift.single_leg": {
    view: "side",
    draw(R) {
      const FL = 300, x1 = 175, x2 = 440;
      R.floor(FL);
      const A = stand(R, x1, FL, { torso: 0, head: 0, f: { leg: [186, 236, 150], arm: [180, 180, 180] } });
      const B = stand(R, x2, FL, { torso: 84, head: 74, leg: [172, 186, 90], arm: [180, 180, 180], f: { leg: [266, 268, 190], arm: [180, 180, 180] } });
      const db = (J) => R.eq.dumbbellEnd(R.mv(J.wrn, [0, 1], 10), 13);
      R.fig(A, null, db); const J2 = R.fig(B, null, db);
      arc(R, J2.hip, R.L.torso + 36, 8, 62);
    },
  },

  "deadlift.kettlebell": {
    view: "side",
    draw(R) {
      const r = 17;
      const kb = (J, g) => R.eq.kettlebell([g[0], g[1] - 2], r);
      pull(R, { torso: 52, head: 36, barY: 300 - 2 * r - 10, shin: [180, 222], front: true, draw: kb });
    },
  },

  "deadlift.rack_pull": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      // Bar on the rack pins just below the knee.
      const rack = (x, y) => {
        R.line([x - 70, 70], [x - 70, FL + 2], 8, C.eq3);
        R.line([x + 78, 70], [x + 78, FL + 2], 8, C.eq3);
        R.line([x - 74, y + 8], [x + 82, y + 8], 7, C.eq3);
      };
      const barY = FL - 86;
      let n = 0;
      pull(R, { torso: 56, head: 38, barY, shin: [176, 196], x1: 190, x2: 450, ax: 120, under: () => rack(n++ ? 450 : 190, barY), draw: plate(R, 28) });
    },
  },

  good_morning: {
    view: "side",
    draw(R) {
      const FL = 300, x1 = 185, x2 = 430;
      R.floor(FL);
      const arm = { armTo: (J) => { const b = backBar(R, J); return [b[0] + 4, b[1] + 2]; }, bend: -1, handA: 30, armScale: 0.62 };
      const A = { torso: 0, head: 0, n: { leg: [180, 180, 90], ...arm }, pin: ["ann", x1, FL - FT(R)] };
      const B = { torso: 82, head: 66, n: { leg: [164, 192, 90], ...arm }, pin: ["ann", x2, FL - FT(R)] };
      const p = (J) => R.eq.plate(backBar(R, J), 25);
      R.fig(A, p); const J2 = R.fig(B, p);
      arc(R, J2.hip, R.L.torso + 40, 6, 62);
    },
  },

  "pull_through.cable": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      // Cable tower behind the lifter, rope from the low pulley through the legs to the hands.
      const tower = (x) => R.eq.tower(x, 40, FL + 2, 26);
      const thighPt = (J, t) => R.lerp(J.hip, J.knn, t);
      const A = { torso: 76, head: 56, n: { leg: [158, 192, 90], armTo: (J) => R.mv(thighPt(J, 0.72), [-4, 4], 1), bend: -1 }, pin: ["ann", 205, FL - FT(R)] };
      const B = { torso: -2, head: 0, n: { leg: [180, 180, 90], armTo: (J) => R.mv(thighPt(J, 0.12), [18, 0], 1), bend: 1 }, pin: ["ann", 500, FL - FT(R)] };
      const cab = (tx) => (J) => { const p = [tx, FL - 22]; R.eq.pulley(p); R.eq.cable(p, grip(R, J)); };
      tower(70); tower(370);
      R.fig(A, null, null, cab(70)); const J2 = R.fig(B, null, null, cab(370));
      arc(R, J2.hip, R.L.torso + 56, 80, 30);
    },
  },

  back_extension: {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const legA = 226;
      // 45° bench: foot plate under the feet, pad at the hip crease, frame to the floor.
      const bench = (J) => {
        const fp = R.add(J.ann, 135, R.Wd.ft * 0.8);
        frame(R, R.add(fp, 225, 26), R.add(fp, 45, 18), 8);
        const pc = R.add(R.add(J.hip, legA, R.L.th * 0.28), legA - 90, R.Wd.th / 2 + 9);
        frame(R, [pc[0] + 6, pc[1]], [pc[0] + 6, FL + 2]);
        frame(R, R.add(fp, 135, 4), [fp[0] + 6, FL + 2]);
        frame(R, [fp[0] - 10, FL + 2], [pc[0] + 30, FL + 2]);
        pad(R, pc, legA + 180, 44, 18);
      };
      const mk = (x, t) => ({ torso: t, head: t, n: { leg: [legA, legA, 136], arm: folded(t) }, pin: ["ann", x, FL - 52] });
      R.fig(mk(105, 150), bench); const J2 = R.fig(mk(370, 45), bench);
      arc(R, J2.hip, R.L.torso + 36, 140, 60);
    },
  },

  reverse_hyper: {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C, top = FL - 132;
      R.floor(FL);
      const hipY = top - R.Wd.torso / 2 + 2;
      const machine = (J) => {
        const x0 = J.hip[0] - 6, x1 = J.sho[0] + 26;
        frame(R, [(x0 + x1) / 2 + 10, top + 10], [(x0 + x1) / 2 + 10, FL + 2], 10);
        frame(R, [x1 - 10, top + 10], [x1 - 10, top + 52]);
        const pv = [J.hip[0] - 20, J.hip[1] + 20];
        frame(R, pv, [x0 + 10, top + 14], 6);
        frame(R, pv, J.ann, 6);
        R.rect(x0, top, x1 - x0, 20, { r: 7, fill: C.eq2, stroke: C.eq3, width: 3 });
      };
      const ankleRoll = (J) => roller(R, J.ann, 9);
      const mk = (x, leg, ft) => ({ torso: 90, head: 96, n: { leg: [leg, leg, ft], arm: [168, 182, 182] }, pin: ["hip", x, hipY] });
      R.fig(mk(130, 182, 120), machine, ankleRoll); const J2 = R.fig(mk(450, 266, 180), machine, ankleRoll);
      arc(R, J2.hip, R.L.th + 34, 205, 255);
    },
  },

  glute_ham_raise: {
    view: "side",
    draw(R) {
      const FL = 305, C = R.C, ky = FL - 92;
      R.floor(FL - 5);
      const ghd = (J) => {
        const pc = [J.knn[0] + 14, J.knn[1] + 30];
        frame(R, [pc[0], pc[1]], [pc[0], FL - 3], 10);
        const fx = J.ann[0] - R.Wd.ft / 2 - 6;
        frame(R, [fx, J.ann[1] - 10], [fx, J.ann[1] + R.L.ft + 4], 8);
        frame(R, [fx, J.ann[1] + R.L.ft], [pc[0], J.ann[1] + R.L.ft + 20], 8);
        R.circle(pc, 22, { fill: C.eq2, stroke: C.eq3, width: 3 });
        roller(R, [J.ann[0] + 6, J.ann[1] - R.Wd.sh / 2 - 9], 9);
      };
      const mk = (x, th, t) => ({ torso: t, head: t, n: { leg: [th, 270, 180], arm: folded(t) }, pin: ["knn", x, ky] });
      R.fig(mk(110, 270, 90), null, ghd); const J2 = R.fig(mk(470, 180, 0), null, ghd);
      arc(R, J2.knn, R.L.th + R.L.torso * 0.95, 82, 34);
    },
  },

  "leg_curl.lying": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C, top = FL - 92;
      R.floor(FL);
      const hipY = top - R.Wd.torso / 2 + 2;
      const machine = (J) => benchTop(R, J.knn[0] + 8, J.sho[0] + 22, top, FL);
      const lever = (J, shin) => { const p = R.add(J.ann, shin + 90, R.Wd.sh / 2 + 10); frame(R, J.knn, p, 6); roller(R, p, 10); };
      const mk = (x, shin) => ({ torso: 90, head: 100, n: { leg: [270, shin, shin + 92], arm: [150, 176, 176] }, pin: ["hip", x, hipY] });
      R.fig(mk(160, 270), machine, (J) => lever(J, 270));
      const J2 = R.fig(mk(460, 28), machine, (J) => lever(J, 28));
      arc(R, J2.knn, R.L.sh + 30, 300, 15);
    },
  },

  "leg_curl.seated": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C, seat = FL - 96;
      R.floor(FL);
      const hipY = seat - R.Wd.th / 2;
      const machine = (J) => {
        frame(R, [J.hip[0] + 8, seat + 10], [J.hip[0] + 8, FL + 2], 10);
        pad(R, R.add(R.add(J.hip, 346, 46), 256, R.Wd.torso / 2 + 9), 346, 82, 16);
        R.rect(J.hip[0] - 26, seat, 62, 16, { r: 6, fill: C.eq2, stroke: C.eq3, width: 3 });
        pad(R, [J.knn[0] - 12, J.knn[1] - R.Wd.th / 2 - 9], 90, 40, 14);
      };
      const lever = (J, shin) => { const p = R.add(J.ann, shin + 90, R.Wd.sh / 2 + 10); frame(R, J.knn, p, 6); roller(R, p, 10); };
      const mk = (x, shin, ft) => ({ torso: -14, head: -6, n: { leg: [90, shin, ft], arm: [178, 120, 120] }, pin: ["hip", x, hipY] });
      R.fig(mk(130, 96, 4), machine, (J) => lever(J, 96));
      const J2 = R.fig(mk(420, 196, 100), machine, (J) => lever(J, 196));
      arc(R, J2.knn, R.L.sh + 30, 110, 175);
    },
  },

  "leg_curl.nordic": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const ky = FL - R.Wd.sh / 2;
      const anchor = (J) => { const c = [J.ann[0] + 2, J.ann[1] - R.Wd.sh / 2 - 10]; frame(R, [c[0] - 14, c[1]], [c[0] - 26, FL + 2], 7); roller(R, c, 10); };
      const A = { torso: 0, head: 0, n: { leg: [180, 270, 268], arm: [172, 40, 40] }, pin: ["knn", 170, ky] };
      const B = { torso: 58, head: 50, n: { leg: [238, 270, 268], arm: [128, 150, 150] }, pin: ["knn", 400, ky] };
      R.fig(A, null, anchor); const J2 = R.fig(B, null, anchor);
      arc(R, J2.knn, R.L.th + R.L.torso + 22, 12, 52);
    },
  },

  "leg_curl.stability_ball": {
    view: "side",
    draw(R) {
      const FL = 270, C = R.C, r = 34;
      R.floor(FL);
      const sy = FL - R.Wd.torso / 2 + 1, heel = FL - 2 * r - R.Wd.sh / 2 + 4;
      const ball = (J) => R.eq.ball([J.ann[0] + 6, FL - r], r);
      const arms = { arm: [94, 92, 92] };
      const A = R.solve((t) => ({ torso: t, head: 270, n: { leg: [t - 180, t - 180, t - 160], ...arms }, pin: ["sho", 72, sy] }), (J) => J.ann[1], heel, 240, 270);
      const B = R.solve((a) => ({ torso: 226, head: 262, n: { leg: [a, 132, 62], ...arms }, pin: ["sho", 380, sy] }), (J) => J.ann[1], heel + 4, 20, 90);
      R.fig(A, null, ball); const J2 = R.fig(B, null, ball);
      R.arrow([[J2.ann[0] + r + 40, FL - r], [J2.ann[0] + r + 0, FL - r]]);
    },
  },

  "hip_thrust.barbell": {
    view: "side",
    draw(R) {
      const r = 26;
      thrust(R, {
        arms: { armTo: (J) => R.mv(hipBar(R, J), [-6, 2], 1), bend: 1 },
        lowA: (J) => hipBar(R, J)[1] + r + 2, pre: (J) => R.eq.plate(hipBar(R, J), r), lift: 56,
      });
    },
  },

  "hip_thrust.single_leg": {
    view: "side",
    draw(R) {
      const onHips = { armTo: (J) => R.add(R.lerp(J.sho, J.hip, 0.9), R.ang(J.hip, J.sho) + 90, 10), bend: 1 };
      thrust(R, {
        arms: onHips,
        fA: { leg: [24, 120, 60], ...onHips }, fB: { leg: [20, 112, 60], ...onHips },
      });
    },
  },

  "hip_thrust.machine": {
    view: "side",
    draw(R) {
      const C = R.C, FL = 300;
      // Hip pad on a lever; the pivot sits under the bench end, the same distance from both pad positions.
      const rel = (J) => { const pc = hipBar(R, J); return [pc[0] - J.sho[0], pc[1]]; };
      const pivot = (J, JA, JB) => [J.sho[0] - 34, (rel(JA)[1] + rel(JB)[1]) / 2 + 8];
      const lever = (J, i, JA, JB) => frame(R, pivot(J, JA, JB), hipBar(R, J), 7);
      const padOn = (J) => pad(R, hipBar(R, J), R.ang(J.hip, J.knn), 46, 18);
      thrust(R, { arms: { armTo: (J) => R.mv(hipBar(R, J), [-12, -4], 1), bend: 1 }, pre: lever, post: padOn, lift: 36 });
    },
  },

  glute_bridge: {
    view: "side",
    draw(R) {
      bridge(R);
    },
  },

  "glute_bridge.barbell": {
    view: "side",
    draw(R) {
      const r = 26;
      bridge(R, {
        arms: { armTo: (J) => R.mv(hipBar(R, J), [-6, 2], 1), bend: 1 },
        lowA: (J) => hipBar(R, J)[1] + r + 2, pre: (J) => R.eq.plate(hipBar(R, J), r), lift: 56,
      });
    },
  },

  "glute_bridge.single_leg": {
    view: "side",
    draw(R) {
      bridge(R, { fA: { leg: [58, 58, 40], arm: [92, 92, 92] }, fB: { leg: [64, 64, 44], arm: [92, 92, 92] } });
    },
  },

  "glute_kickback.cable": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const xs = [140, 440], tx = (i) => xs[i] + 120;
      const mk = (i, leg) => ({ torso: 36, head: 30, n: { leg, armTo: (J) => [tx(i) - 14, J.sho[1] + 26], bend: -1 }, f: { leg: [180, 180, 90], armTo: (J) => [tx(i) - 14, J.sho[1] + 26], bend: -1 }, pin: ["anf", xs[i], FL - FT(R)] });
      const tower = (i) => (J) => { R.eq.tower(tx(i), 40, FL + 2, 24); const p = [tx(i) - 12, FL - 22]; R.eq.pulley(p); R.eq.cable(p, J.ann); };
      R.fig(mk(0, [176, 196, 120]), tower(0), (J) => R.circle(J.ann, 5, { fill: R.C.eq }));
      const J2 = R.fig(mk(1, [238, 256, 200]), tower(1), (J) => R.circle(J.ann, 5, { fill: R.C.eq }));
      arc(R, J2.hip, R.L.th + 24, 192, 236);
    },
  },

  "hip_abduction.machine": {
    view: "front",
    draw(R) {
      const FL = 300, C = R.C, Wd = R.Wd, hy = FL - 92;
      R.floor(FL);
      // Seen from the front, the thighs point at the viewer (short); shins are drawn full length.
      const ls = 0.42, shL = R.L.sh * 0.9;
      const shin = (J, s, a) => { const k = J["kn" + s], an = R.add(k, a, shL); R.line(k, an, Wd.sh, C.near); R.line(an, R.add(an, s === "n" ? 262 : 98, 10), Wd.ft, C.near); };
      const seat = (J) => {
        R.rect(J.hip[0] - 38, J.sho[1] - 14, 76, J.hip[1] - J.sho[1] + 14, { r: 8, fill: C.eq2, stroke: C.eq3, width: 3 });
        frame(R, [J.hip[0], J.hip[1] + 20], [J.hip[0], FL + 2], 10);
        frame(R, [J.hip[0] - 40, FL + 2], [J.hip[0] + 40, FL + 2], 8);
        R.rect(J.hip[0] - 54, J.hip[1] + 4, 108, 16, { r: 6, fill: C.eq2, stroke: C.eq3, width: 3 });
      };
      const pads = (sa) => (J) => {
        shin(J, "n", 180 - sa); shin(J, "f", 180 + sa);
        for (const [s, d] of [["n", -1], ["f", 1]]) {
          const c = [J["kn" + s][0] + d * (Wd.th / 2 + 9), J["kn" + s][1]];
          frame(R, c, [J.hip[0] + d * 14, J.hip[1] + 30], 6);
          pad(R, c, 0, 34, 14);
        }
      };
      const mk = (x, th, sa) => ({ front: true, torso: 0, head: 0, farColor: C.near, n: { leg: [180 + th, 180 - sa, 180], ls, arm: [196, 182, 182] }, f: { leg: [180 - th, 180 + sa, 180], ls, arm: [164, 178, 178] }, pin: ["hip", x, hy] });
      R.fig(mk(180, 14, 0), seat, pads(0));
      const J2 = R.fig(mk(470, 58, 18), seat, pads(18));
      const y = J2.knn[1];
      R.arrow([[J2.knn[0] - 44, y], [J2.knn[0] - 92, y]]);
    },
  },

  "hip_abduction.cable": {
    view: "front",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const xs = [160, 470], tx = (i) => xs[i] + 118;
      const hand = (i) => (J) => [tx(i) - 13, J.shof[1] + 40];
      const mk = (i, leg) => ({ front: true, torso: 0, head: 0, n: { leg, arm: [200, 150, 150] }, f: { leg: [180, 180, 110], armTo: hand(i), bend: -1 }, pin: ["anf", xs[i], FL - FT(R)] });
      const tower = (i) => (J) => { R.eq.tower(tx(i), 36, FL + 2, 24); };
      const cab = (i) => (J) => { const p = [tx(i) - 12, FL - 20]; R.eq.pulley(p); R.eq.cable(p, J.ann); R.circle(J.ann, 6, { fill: C.eq }); };
      R.fig(mk(0, [181, 180, 250]), tower(0), cab(0));
      const J2 = R.fig(mk(1, [216, 212, 240]), tower(1), cab(1));
      arc(R, J2.hipn, R.L.th + R.L.sh - 4, 192, 228);
    },
  },

  clamshell: {
    view: "front",
    draw(R) {
      const FL = 250, C = R.C;
      R.floor(FL);
      // Lying on the side, seen from the front: the top knee opens up toward the ceiling.
      const sy = FL - 30;
      const band = (J) => R.eq.cable(R.lerp(J.hipn, J.knn, 0.82), R.lerp(J.hipf, J.knf, 0.82), true);
      const mk = (x, f) => ({ front: true, torso: 270, head: 270, farArmFront: true, farColor: C.near, n: { leg: [110, 70, 90], ls: 0.7, arm: [270, 270, 270] }, f: { ...f, arm: [96, 96, 96] }, pin: ["sho", x, sy] });
      R.fig(mk(128, { leg: [110, 70, 90], ls: 0.7 }), null, band);
      const J2 = R.fig(mk(424, { leg: [50, 130, 90], ls: 0.85 }), null, band);
      arc(R, J2.hipf, R.L.th * 0.85 + 22, 104, 46);
    },
  },

  "band.lateral_walk": {
    view: "front",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const band = (J) => R.eq.cable(R.add(J.ann, 0, 6), R.add(J.anf, 0, 6), true);
      const hands = { n: (J) => [J.hipn[0] - 10, J.hip[1] - 10], f: (J) => [J.hipf[0] + 10, J.hip[1] - 10] };
      const mk = (x, ln, lf) => ({ front: true, torso: 0, head: 0, n: { leg: ln, ls: 0.86, armTo: hands.n, bend: 1 }, f: { leg: lf, ls: 0.86, armTo: hands.f, bend: -1 }, pin: ["ann", x, FL - FT(R)] });
      R.fig(mk(160, [190, 174, 250], [170, 186, 110]), null, band);
      const J2 = R.fig(mk(400, [194, 176, 250], [150, 166, 110]), null, band);
      R.arrow([[J2.hd[0] + 50, J2.hd[1]], [J2.hd[0] + 110, J2.hd[1]]]);
    },
  },

  "band.monster_walk": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C, off = [-6 * R.S, -4 * R.S];
      R.floor(FL);
      const band = (J) => R.eq.cable(R.add(J.ann, 0, 4), R.add([J.anf[0] + off[0], J.anf[1] + off[1]], 0, 4), true);
      const arm = [168, 96, 96];
      const A = { torso: 24, head: 14, n: { leg: [140, 204, 90], arm }, f: { leg: [146, 206, 90], arm }, pin: ["ann", 190, FL - FT(R)] };
      const B = { torso: 24, head: 14, n: { leg: [118, 180, 90], arm }, f: { leg: [176, 214, 90], arm }, pin: ["anf", 430, FL - FT(R)] };
      R.fig(A, null, null, band); const J2 = R.fig(B, null, null, band);
      R.arrow([[J2.ton[0] + 20, FL - 30], [J2.ton[0] + 70, FL - 30]]);
    },
  },
};
