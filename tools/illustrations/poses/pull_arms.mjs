// Pull and arm exercises: rows, pull-ups, pulldowns, face pulls, shrugs, curls, triceps.
const FT = (R) => R.Wd.ft / 2;
const STAND = [180, 180, 90];

// Where a bar or handle sits in the hand.
const grip = (R, J, s = "n") => R.lerp(J["wr" + s], J["hn" + s], 0.45);
const armOf = (a) => (Array.isArray(a) ? { arm: a } : a);
const faAng = (R, J, s = "n") => R.ang(J["el" + s], J["wr" + s]);

// Standing figure pinned at the near ankle.
const standing = (R, x, FL, arm, o = {}) => ({
  torso: o.torso ?? 0, head: o.head ?? (o.torso ?? 0) * 0.6,
  n: { leg: o.leg || STAND, ...armOf(arm) }, ...(o.f ? { f: o.f } : {}),
  pin: ["ann", x, FL - FT(R)],
});

// Curved arrow along a circle around c, from angle a0 to a1.
const arc = (R, c, r, a0, a1, o) => {
  const h = (Math.abs(a1 - a0) / 2) * (Math.PI / 180), cr = 2 * r - r * Math.cos(h);
  R.arrow([R.add(c, a0, r), R.add(c, (a0 + a1) / 2, cr), R.add(c, a1, r)], o);
};

// Implements: plate end-on for barbell/ez-bar, dumbbell end-on, dumbbell side-on (neutral grip).
const load = (R, kind) => (J) => {
  const g = grip(R, J);
  if (kind === "barbell") R.eq.plate(g, 25);
  else if (kind === "ez") R.eq.plate(g, 21);
  else if (kind === "db") R.eq.dumbbellEnd(g, 12);
  else if (kind === "hammer") R.eq.dumbbell(g, faAng(R, J) + 90, 34);
  else if (kind === "handle") R.circle(g, 6, { fill: R.C.eq });
};

// Cable tower with a pulley at height y, standing at x.
const tower = (R, x, FL, y) => { R.eq.tower(x, 26, FL + 2, 26); R.eq.pulley([x, y]); };

// Standing curl: arms hang, then the forearms come up. kind picks the load.
const standCurl = (kind, o = {}) => ({
  view: "side",
  draw(R) {
    const FL = 300;
    R.floor(FL);
    const A = standing(R, 200, FL, [178, 178, 178]);
    const B = standing(R, 470, FL, [174, 28, 22]);
    const front = (kind === "barbell" || kind === "ez") ? load(R, kind) : null;
    const post = front ? null : load(R, kind);
    R.fig(A, null, post, front); const J2 = R.fig(B, null, post, front);
    arc(R, J2.eln, R.L.fa + 34, 150, 60);
  },
});


// A padded surface (bench top, machine pad) from a to b at any angle.
const pad = (R, a, b, w = 16) => { R.line(a, b, w + 6, R.C.eq3, { cap: "butt" }); R.line(a, b, w, R.C.eq2, { cap: "butt" }); };
const post = (R, a, b, w = 7) => R.line(a, b, w, R.C.eq3);
// Point on the torso, t along hip->shoulder, pushed to the front (k > 0) or back of the body.
const onTorso = (R, J, t, k) => { const p = R.lerp(J.hip, J.sho, t), n = R.dv(R.ang(J.hip, J.sho) + 90); return R.mv(p, n, k * R.Wd.torso / 2); };

// Hip hinge: lean the torso to `torso` and bend the knees until the shoulders sit `shoX` ahead of the ankle.
const hinge = (R, x, FL, torso, arm, shoX = 38, o = {}) =>
  R.solve((k) => standing(R, x, FL, arm, { torso, head: torso * 0.8, leg: [180 - k, 180 + k * 0.1, 90], ...o }), (J) => J.sho[0], x + shoX, 0, 60);

// Seated figure: hips on a seat at height `seat` (px above the floor), thighs level, shins down.
const seated = (R, x, FL, arm, o = {}) => {
  const p = { torso: o.torso ?? 0, head: o.head ?? (o.torso ?? 0) * 0.6, n: { leg: o.leg || [90, 180, 90], ...armOf(arm) }, pin: ["ann", x, FL - FT(R)] };
  return p;
};
const seatTop = (R, J) => J.hip[1] + R.Wd.th / 2;
const seatBox = (R, J, FL, x0, x1) => R.eq.box(x0, seatTop(R, J), x1 - x0, FL + 2 - seatTop(R, J));

// Barbell row / T-bar row body: hinged, arms hang, then the bar comes to the lower ribs.
const rowPoses = (R, FL, xs, torso, tgt) => [
  hinge(R, xs[0], FL, torso, [180, 180, 180]),
  hinge(R, xs[1], FL, torso, { armTo: (J) => onTorso(R, J, tgt, 1.6), bend: 1 }),
];

// Pull-up bar: horizontal bar at the grip, hung from two ceiling brackets. Neutral grip: a handle below it.
const PB_DROP = 12;
const pullBar = (R, g, neutral = false) => {
  const C = R.C, y = neutral ? g[1] - PB_DROP : g[1], x0 = g[0] - 60, x1 = g[0] + 60;
  R.line([x0, 0], [x0, y], 5, C.eq3); R.line([x1, 0], [x1, y], 5, C.eq3);
  R.eq.pullupBar([x0 - 6, y], [x1 + 6, y]);
  if (neutral) { R.line([g[0] - 13, y], [g[0] - 13, g[1]], 4, C.eq); R.line([g[0] + 13, y], [g[0] + 13, g[1]], 4, C.eq); R.line([g[0] - 15, g[1]], [g[0] + 15, g[1]], 6, C.eq); }
};
// Hanging figures are drawn at 0.82 scale so a dead hang and a chin-over-bar both fit the frame.
const scaled = (R, k, fn) => {
  const L0 = { ...R.L }, W0 = { ...R.Wd };
  for (const key in R.L) R.L[key] *= k;
  for (const key in R.Wd) R.Wd[key] *= k;
  try { return fn(); } finally { Object.assign(R.L, L0); Object.assign(R.Wd, W0); }
};
// Hanging figure pinned at the near hand on the bar at (x, by): body vertical, knees soft, feet crossed behind.
const hang = (R, x, by, arm, o = {}) => ({
  torso: o.torso ?? -4, head: o.head ?? -8,
  n: { leg: o.leg || [176, 206, 215], arm }, f: { leg: o.legf || o.leg || [180, 200, 220], arm },
  pin: ["hnn", x, by],
});
// Dead hang: arms straight, head tipped back a little so it shows behind the arm.
const PU_HANG = [5, 5, 5];
// Top position: chin over the bar, elbows down and back (chin-up: elbows down by the ribs).
const PU_TOP = { pull: [192, 14, 5], band: [192, 14, 5], chin: [178, 8, 2], neutral: [186, 11, 4] };

const pullUp = (variant) => ({
  view: "side",
  draw(R) {
    const by = 58, nt = variant === "neutral";
    const bar = (J) => pullBar(R, grip(R, J), nt);
    const band = variant === "band" ? (J) => R.eq.cable(grip(R, J), [J.ann[0], J.ann[1] + R.Wd.ft / 2], true) : null;
    const [J1, J2] = scaled(R, 0.8, () => [
      R.fig(hang(R, 220, by + (nt ? PB_DROP : 0), PU_HANG, { torso: -1, head: -16, leg: [174, 218, 225], legf: [178, 212, 230] }), bar, null, band),
      R.fig(hang(R, 450, by + (nt ? PB_DROP : 0), PU_TOP[variant], { torso: -10, head: -4 }), bar, null, band),
    ]);
    const ax = J2.sho[0] + 80;
    R.arrow([[ax, J1.sho[1] + 10], [ax, J2.sho[1] + 6]]);
  },
});

// Lat pulldown machine: column behind the seat, beam over the head, pulley above the hands.
const pulldownMachine = (R, J, FL, px) => {
  const C = R.C, cx = J.hip[0] - 62, top = 24;
  R.eq.tower(cx, top - 6, FL + 2, 22);
  R.line([cx, top], [px, top], 8, C.eq3);
  R.eq.pulley([px, top + 6]);
  R.eq.cable([px, top + 6], grip(R, J));
  seatBox(R, J, FL, J.hip[0] - 34, J.hip[0] + 34);
  // Thigh pad just above the knee.
  const k = J.knn, py = k[1] - R.Wd.th / 2 - 9;
  R.rect(k[0] - 22, py - 7, 30, 14, { r: 6, fill: C.eq2, stroke: C.eq3, width: 3 });
};
const pulldown = (close) => ({
  view: "side",
  draw(R) {
    const FL = 300;
    R.floor(FL);
    const mk = (x, torso, arm) => seated(R, x, FL, arm, { torso, head: torso * 0.4 });
    const A = mk(200, -6, { armTo: (J) => [J.sho[0] + 16, J.sho[1] - 84], bend: 1, handA: 2 });
    const B = mk(470, -14, { armTo: (J) => onTorso(R, J, 0.86, 1.5), bend: 1, handA: 15 });
    let px = null;
    const mach = (J) => { px = px ?? grip(R, J)[0] - J.ann[0]; pulldownMachine(R, J, FL, J.ann[0] + px); };
    const handle = (J) => {
      const g = grip(R, J);
      if (close) R.poly([[g[0] - 9, g[1] + 4], [g[0] + 9, g[1] + 4], [g[0], g[1] - 14]], { stroke: R.C.eq, width: 4 });
      else R.circle(g, 6, { fill: R.C.eq });
    };
    const J1 = R.fig(A, mach, handle), J2 = R.fig(B, mach, handle);
    const ax = J2.sho[0] + 64;
    R.arrow([[ax, J1.wrn[1] + 10], [ax, J2.wrn[1] - 10]]);
  },
});

// Seated machine with a chest pad: seat box, upright pad against the chest, base rail.
const chestPadMachine = (R, J, FL) => {
  seatBox(R, J, FL, J.hip[0] - 34, J.hip[0] + 30);
  const a = onTorso(R, J, 0.42, 1.75), b = onTorso(R, J, 0.92, 1.75);
  post(R, [a[0] + 6, a[1]], [a[0] + 6, FL + 2], 7);
  pad(R, a, b, 14);
};

// Front-view standing figure (feet slightly apart, toes out).
const frontStand = (R, x, FL, n, f, o = {}) => ({
  front: true, torso: 0, head: 0, farColor: R.C.near,
  n: { leg: [184, 180, 250], ls: o.ls, ...armOf(n) }, f: { leg: [176, 180, 110], ls: o.ls, ...armOf(f) },
  pin: ["ann", x, FL - FT(R)],
});

// Lying on the back along a flat bench, head to the left, knees bent, feet on the floor.
const supine = (R, x, FL, arm) => ({ torso: 270, head: 270, n: { leg: [104, 168, 85], ...armOf(arm) }, pin: ["ann", x, FL - FT(R)] });
const flatBench = (R, J, FL, x0, x1) => {
  const top = J.hip[1] + R.Wd.torso / 2;
  R.eq.box(x0, top, x1 - x0, 14);
  post(R, [x0 + 16, top + 14], [x0 + 16, FL + 2], 8); post(R, [x1 - 16, top + 14], [x1 - 16, FL + 2], 8);
};

export default {
  "curl.biceps.barbell": standCurl("barbell"),
  "curl.biceps.ez_bar": standCurl("ez"),
  "curl.reverse": standCurl("ez"),
  "curl.biceps.dumbbell": standCurl("db"),
  "curl.hammer": standCurl("hammer"),

  shrug: {
    view: "side",
    draw(R) {
      const FL = 300, L = R.L;
      R.floor(FL);
      const bar = load(R, "barbell");
      R.fig(standing(R, 210, FL, [180, 180, 180]), null, null, bar);
      // Shoulders up: lengthen the torso and shorten the neck so the head stays put.
      const d = 11; L.torso += d; L.neck -= d;
      const J2 = R.fig(standing(R, 450, FL, [180, 180, 180]), null, null, bar);
      L.torso -= d; L.neck += d;
      const ax = J2.sho[0] + 62;
      R.arrow([[ax, J2.sho[1] + 26], [ax, J2.sho[1] - 14]]);
    },
  },

  "row.upright": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const bar = load(R, "barbell");
      R.fig(standing(R, 200, FL, [180, 180, 180]), null, null, bar);
      // Elbows lead out and up (foreshortened in side view), hands just in front of the chest.
      const B = standing(R, 460, FL, { arm: [72, 205, 190], armScale: 0.6 });
      const J2 = R.fig(B, null, null, bar);
      const ax = J2.sho[0] + 70;
      R.arrow([[ax, J2.hip[1] + 10], [ax, J2.sho[1] + 6]]);
    },
  },

  "curl.biceps.cable": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const cab = (J) => { const tx = J.ann[0] + 105, py = FL - 22; tower(R, tx, FL, py); R.eq.cable([tx, py], grip(R, J)); };
      const h = load(R, "handle");
      R.fig(standing(R, 170, FL, [178, 172, 172]), cab, h);
      const J2 = R.fig(standing(R, 440, FL, [172, 30, 24]), cab, h);
      arc(R, J2.eln, R.L.fa + 30, 155, 65);
    },
  },

  "pushdown.triceps": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const cab = (J) => { const tx = J.ann[0] + 100, py = 44; tower(R, tx, FL, py); R.eq.cable([tx, py], grip(R, J)); };
      const h = load(R, "handle");
      R.fig(standing(R, 170, FL, [176, 58, 58], { torso: 8 }), cab, h);
      const J2 = R.fig(standing(R, 440, FL, [176, 176, 176], { torso: 8 }), cab, h);
      arc(R, J2.eln, R.L.fa + 30, 60, 150);
    },
  },
  "row.barbell": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const [A, B] = rowPoses(R, FL, [190, 460], 62, 0.5);
      const bar = load(R, "barbell");
      const J1 = R.fig(A, null, null, bar), J2 = R.fig(B, null, null, bar);
      const ax = J2.wrn[0] + 50;
      R.arrow([[ax, J1.wrn[1] + 4], [ax, J2.wrn[1] - 4]]);
    },
  },

  "row.t_bar": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const [A, B] = rowPoses(R, FL, [210, 480], 62, 0.62);
      // Landmine: pivot on the floor behind the lifter, bar between the legs, plates past the handle.
      const lm = (J) => {
        const piv = [J.ann[0] - 150, FL - 4], g = grip(R, J), a = R.ang(piv, g), end = R.add(g, a, 26);
        R.circle(piv, 7, { fill: C.eq3 });
        R.line(piv, end, 6, C.eq);
        const pc = R.add(g, a, 16);
        R.line(R.add(pc, a + 90, 30), R.add(pc, a - 90, 30), 10, C.eq3, { cap: "butt" });
        R.line(R.add(pc, a + 90, 30), R.add(pc, a - 90, 30), 5, C.eq2, { cap: "butt" });
      };
      const J1 = R.fig(A, lm), J2 = R.fig(B, lm);
      const ax = J2.wrn[0] + 62;
      R.arrow([[ax, J1.wrn[1] - 6], [ax, J2.wrn[1] - 12]]);
    },
  },

  "fly.rear_delt.dumbbell": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = hinge(R, 200, FL, 74, [182, 182, 182], 40);
      // Arms out to the sides: seen from the side they point at the viewer, so they look short.
      const B = hinge(R, 470, FL, 74, { arm: [182, 182, 182], armScale: 0.3 }, 40);
      const db = load(R, "db");
      const J1 = R.fig(A, null, db), J2 = R.fig(B, null, db);
      const ax = J2.sho[0] + 40;
      R.arrow([[ax, J1.wrn[1]], [ax, J2.wrn[1] - 8]]);
    },
  },

  "kickback.triceps": {
    view: "side",
    draw(R) {
      const FL = 300, Wd = R.Wd;
      R.floor(FL);
      const base = (x, arm) => ({ n: { leg: [163, 186, 90], arm }, f: { leg: [180, 270, 215], arm: [180, 180, 180] }, pin: ["ton", x, FL - Wd.ft / 2] });
      const lean = (p) => R.solve((t) => ({ ...p, torso: t, head: t + 15 }), (J) => J.hnf[1] + Wd.hand / 2 - (J.knf[1] + Wd.sh / 2), 0, 40, 110);
      const A = lean(base(150, [255, 180, 180])), B = lean(base(440, [255, 255, 255]));
      const bench = (J) => { const top = J.knf[1] + Wd.sh / 2 - 8; R.eq.bench(J.anf[0] - 40, top, J.hnf[0] + 70 - J.anf[0], 14, false); R.line([J.anf[0] - 22, top + 14], [J.anf[0] - 22, FL + 2], 8, R.C.eq3); R.line([J.hnf[0] + 18, top + 14], [J.hnf[0] + 18, FL + 2], 8, R.C.eq3); };
      const db = load(R, "db");
      R.fig(A, bench, db); const J2 = R.fig(B, bench, db);
      arc(R, J2.eln, R.L.fa + 40, 168, 255);
    },
  },

  "row.chest_supported": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const mk = (x, arm) => ({ torso: 45, head: 55, n: { leg: [205, 200, 105], ...armOf(arm) }, pin: ["ann", x, FL - FT(R)] });
      const A = mk(150, [180, 180, 180]), B = mk(420, { armTo: (J) => onTorso(R, J, 0.55, 1.2), bend: 1 });
      // Incline bench under the chest: pad along the front of the torso, seat at the hips.
      const bench = (J) => {
        const a = onTorso(R, J, -0.05, 1.9), b = onTorso(R, J, 0.78, 1.9);
        pad(R, a, b, 16);
        const mid = R.lerp(a, b, 0.25);
        post(R, mid, [mid[0], FL + 2]); post(R, [a[0] - 30, FL + 2], [b[0] + 20, FL + 2], 7);
      };
      const db = load(R, "db");
      const J1 = R.fig(A, bench, db), J2 = R.fig(B, bench, db);
      const ax = J2.sho[0] + 46;
      R.arrow([[ax, J1.wrn[1] + 6], [ax, J2.wrn[1] - 4]]);
    },
  },

  "row.inverted": {
    view: "side",
    draw(R) {
      const FL = 290, C = R.C, by = FL - 138;
      R.floor(FL);
      // Hang from the bar by the hands; rotate the straight body about the hands until the heels touch.
      const rot = (p, d) => ({ ...p, torso: p.torso + d, head: p.head + d, n: { arm: p.n.arm, leg: p.n.leg.map((a, i) => (i < 2 ? a + d : a)) } });
      const fit = (p) => R.solve((d) => rot(p, d), (J) => J.ann[1], FL - 9, -30, 30);
      const A = fit({ torso: 285, head: 285, n: { arm: [356, 356, 356], leg: [105, 105, 20] }, pin: ["hnn", 140, by] });
      const B = fit({ torso: 278, head: 278, n: { arm: [150, 352, 352], leg: [98, 98, 15] }, pin: ["hnn", 450, by] });
      // Rack: horizontal bar on two posts at about hip height.
      const rack = (J) => { const g = grip(R, J); post(R, [g[0] - 60, g[1] - 8], [g[0] - 60, FL + 2], 8); post(R, [g[0] + 60, g[1] - 8], [g[0] + 60, FL + 2], 8); R.eq.pullupBar([g[0] - 68, g[1]], [g[0] + 68, g[1]]); };
      const J1 = R.fig(A, rack), J2 = R.fig(B, rack);
      const ax = J2.sho[0] - 40;
      R.arrow([[ax, J1.sho[1] + 6], [ax, J2.sho[1] - 6]]);
    },
  },

  "row.cable.seated": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C, hy = FL - 46;
      R.floor(FL);
      const mk = (x, torso, arm) => ({ torso, head: torso * 0.5, n: { leg: [78, 110, 12], ...armOf(arm) }, pin: ["hip", x, hy] });
      const A = mk(80, 14, { armTo: (J) => [J.sho[0] + 90, J.sho[1] + 34], bend: 1 });
      const B = mk(350, 0, { armTo: (J) => onTorso(R, J, 0.38, 1.4), bend: 1 });
      const mach = (J) => {
        R.eq.box(J.hip[0] - 40, hy + R.Wd.th / 2, 64, FL + 2 - hy - R.Wd.th / 2);
        const fx = J.ann[0] + 14; R.eq.box(fx, FL - 52, 14, 54);
        const tx = fx + 40, py = J1y ?? grip(R, J)[1];
        tower(R, tx, FL, py); R.eq.cable([tx, py], grip(R, J));
      };
      let J1y = null;
      const h = load(R, "handle");
      const J1 = R.fig(A, mach, h); J1y = grip(R, J1)[1];
      const J2 = R.fig(B, mach, h);
      const ay = J2.wrn[1] - 30;
      R.arrow([[J2.wrn[0] + 80, ay], [J2.wrn[0] + 24, ay]]);
    },
  },
  pull_up: pullUp("pull"),
  chin_up: pullUp("chin"),
  "pull_up.neutral_grip": pullUp("neutral"),
  "pull_up.assisted": pullUp("band"),

  "pull_up.negative": {
    view: "side",
    draw(R) {
      const FL = 304, by = 62;
      R.floor(FL);
      const bar = (J) => pullBar(R, grip(R, J));
      // Box to step up from, under the first figure's feet.
      const box = (J) => { const t = J.ann[1] + R.Wd.ft / 2 + 2; R.eq.box(J.ann[0] - 50, t, 100, FL + 2 - t); bar(J); };
      const [J1, J2] = scaled(R, 0.82, () => [
        R.fig(hang(R, 210, by, PU_TOP.pull, { torso: -10, head: -4, leg: [172, 192, 110], legf: [176, 190, 110] }), box),
        R.fig(hang(R, 450, by, [184, 352, 356], { torso: -6, head: -6, leg: [174, 218, 225], legf: [178, 212, 230] }), bar),
      ]);
      const ax = J2.sho[0] + 80;
      R.arrow([[ax, J1.sho[1] - 10], [ax, J2.sho[1] + 40]], { dash: [10, 9] });
    },
  },

  lat_pulldown: pulldown(false),
  "lat_pulldown.close_grip": pulldown(true),

  "pulldown.straight_arm": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const cab = (J) => { const tx = J.ann[0] + 150, py = 40; tower(R, tx, FL, py); R.eq.cable([tx, py], grip(R, J)); };
      const h = load(R, "handle");
      const A = hinge(R, 160, FL, 22, [42, 42, 42], 16), B = hinge(R, 430, FL, 22, [166, 166, 166], 16);
      R.fig(A, cab, h); const J2 = R.fig(B, cab, h);
      arc(R, J2.sho, R.L.ua + R.L.fa + 22, 62, 150);
    },
  },

  "lat_pulldown.single_arm": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const mk = (x, arm, head = 0) => ({ torso: 0, head, n: { leg: [180, 270, 255], ...armOf(arm) }, f: { leg: [180, 270, 255], arm: [178, 178, 178] }, pin: ["knn", x, FL - R.Wd.sh / 2] });
      const A = mk(200, [16, 16, 16], -6), B = mk(450, { armTo: (J) => [J.sho[0] + 18, J.sho[1] - 4], bend: 1, handA: 10 });
      let px = null;
      const cab = (J) => { const g = grip(R, J); px = px ?? g[0] - J.knn[0] + 6; const pp = [J.knn[0] + px, 30]; R.line([pp[0] - 60, 24], [pp[0] + 30, 24], 8, R.C.eq3); R.eq.pulley(pp); R.eq.cable(pp, g); };
      const h = load(R, "handle");
      const J1 = R.fig(A, cab, h), J2 = R.fig(B, cab, h);
      const ax = J2.sho[0] + 60;
      R.arrow([[ax, J1.wrn[1] + 6], [ax, J2.wrn[1]]]);
    },
  },
  "row.machine": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const A = seated(R, 190, FL, [96, 94, 90], { torso: 6 });
      const B = seated(R, 460, FL, { armTo: (J) => onTorso(R, J, 0.62, 1.4), bend: 1, handA: 90 }, { torso: 0 });
      let pv = null;
      const mach = (J) => {
        chestPadMachine(R, J, FL);
        pv = pv ?? grip(R, J)[0] - J.ann[0] - 26;
        const p0 = [J.ann[0] + pv, FL - 8];
        R.line([p0[0] - 30, FL + 1], [p0[0] + 30, FL + 1], 7, C.eq3);
        R.line(p0, grip(R, J), 7, C.eq3); R.circle(p0, 6, { fill: C.eq3 });
      };
      const h = (J) => R.eq.handle(grip(R, J), 0);
      const J1 = R.fig(A, mach, h), J2 = R.fig(B, mach, h);
      const ay = J2.sho[1] - 40;
      R.arrow([[J2.wrn[0] + 70, ay], [J2.wrn[0] + 6, ay]]);
    },
  },

  "fly.rear_delt.machine": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const A = seated(R, 190, FL, [88, 88, 88], { torso: 6 });
      // Arms swept out and back: short in side view, pointing behind the shoulder.
      const B = seated(R, 480, FL, { arm: [272, 272, 272], armScale: 0.5 }, { torso: 6 });
      const mach = (J) => {
        chestPadMachine(R, J, FL);
        const pv = [J.sho[0] + 6, 30];
        R.line([pv[0] - 24, 24], [pv[0] + 24, 24], 8, C.eq3);
        R.line(pv, grip(R, J), 6, C.eq3); R.circle(pv, 6, { fill: C.eq3 });
      };
      const h = (J) => R.eq.handle(grip(R, J), 0);
      const J1 = R.fig(A, mach, h), J2 = R.fig(B, mach, h);
      const ay = J2.sho[1] - 52;
      R.arrow([[J2.sho[0] + 20, ay], [J2.sho[0] - 50, ay]]);
    },
  },

  "fly.rear_delt.cable": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const A = standing(R, 160, FL, [90, 90, 90]);
      const B = standing(R, 430, FL, { arm: [272, 272, 272], armScale: 0.5 });
      const cab = (J) => { const tx = J.ann[0] + 150, py = J.sho[1] + 4; tower(R, tx, FL, py); R.eq.cable([tx, py], grip(R, J)); };
      const h = load(R, "handle");
      R.fig(A, cab, h); const J2 = R.fig(B, cab, h);
      const ay = J2.sho[1] - 62;
      R.arrow([[J2.sho[0] + 40, ay], [J2.sho[0] - 30, ay]]);
    },
  },

  face_pull: {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const A = standing(R, 160, FL, { armTo: (J) => [J.sho[0] + 86, J.sho[1] - 18], bend: 1, handA: 80 });
      // Hands to the face, elbows high and wide: the upper arm points out (short), forearm up.
      const B = standing(R, 420, FL, { arm: [262, 22, 15], armScale: 0.62 });
      const cab = (J) => { const tx = J.ann[0] + 150, py = J.sho[1] - 24; tower(R, tx, FL, py); R.eq.cable([tx, py], grip(R, J)); };
      const rope = (J) => { const g = grip(R, J); R.line([g[0] - 2, g[1] - 9], [g[0] + 2, g[1] + 9], 6, C.eq); };
      R.fig(A, cab, rope); const J2 = R.fig(B, cab, rope);
      const ay = J2.sho[1] - 52;
      R.arrow([[J2.sho[0] + 86, ay], [J2.sho[0] + 26, ay]]);
    },
  },

  "external_rotation.cable": {
    view: "front",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      // Front view: the working arm is on the left of the figure; the cable comes across the body.
      const A = frontStand(R, 170, FL, [180, 92, 92], [180, 180, 180]);
      const B = frontStand(R, 420, FL, [180, 268, 268], [180, 180, 180]);
      const cab = (J) => { const tx = J.sho[0] + 120, py = grip(R, J)[1]; tower(R, tx, FL, py); R.eq.cable([tx, py], grip(R, J)); };
      const h = (J) => R.eq.handle(grip(R, J), 0);
      R.fig(A, null, (J) => { cab(J); h(J); }); const J2 = R.fig(B, null, (J) => { cab(J); h(J); });
      arc(R, J2.eln, R.L.fa + 18, 30, -88);
    },
  },

  "raise.ytw": {
    view: "front",
    draw(R) {
      const FL = 300, L = R.L, C = R.C;
      R.floor(FL);
      // Seen from behind, lying face down on an incline bench: torso and legs foreshortened.
      const t0 = L.torso; L.torso = t0 * 0.75;
      const o = { ls: 0.72 };
      const Y = frontStand(R, 118, FL, { arm: [325, 325, 325], armScale: 0.8 }, { arm: [35, 35, 35], armScale: 0.8 }, o);
      const T = frontStand(R, 332, FL, { arm: [270, 270, 270], armScale: 0.8 }, { arm: [90, 90, 90], armScale: 0.8 }, o);
      const W = frontStand(R, 546, FL, { arm: [232, 318, 318], armScale: 0.8 }, { arm: [128, 42, 42], armScale: 0.8 }, o);
      const bench = (J) => {
        const w = R.Wd.torso * 1.6 + 26;
        R.rect(J.hip[0] - w / 2, J.sho[1] - 8, w, J.hip[1] - J.sho[1] + 26, { r: 6, fill: C.eq2, stroke: C.eq3, width: 3 });
        post(R, [J.hip[0], J.hip[1] + 18], [J.hip[0], FL + 2], 8);
      };
      const dbs = (J) => { R.eq.dumbbellEnd(grip(R, J), 9); R.eq.dumbbellEnd(grip(R, J, "f"), 9); };
      const J1 = R.fig(Y, bench, dbs); R.fig(T, bench, dbs); const J3 = R.fig(W, bench, dbs);
      L.torso = t0;
      R.arrow([[J1.hd[0] + 40, 44], [332, 14], [J3.hd[0] - 40, 44]], { dash: [2, 10] });
    },
  },
  "pullover.dumbbell": {
    view: "side",
    draw(R) {
      const FL = 282;
      R.floor(FL);
      const A = supine(R, 330, FL, [0, 0, 0]), B = supine(R, 612, FL, [284, 274, 274]);
      const bench = (J) => flatBench(R, J, FL, J.hd[0] - 24, J.hip[0] + 24);
      const db = (J) => R.eq.dumbbell(R.add(grip(R, J), faAng(R, J), 8), faAng(R, J), 34);
      R.fig(A, bench, db); const J2 = R.fig(B, bench, db);
      arc(R, J2.sho, R.L.ua + R.L.fa + 30, 355, 285);
    },
  },

  "extension.triceps.lying": {
    view: "side",
    draw(R) {
      const FL = 282;
      R.floor(FL);
      const A = supine(R, 300, FL, [2, 2, 2]), B = supine(R, 590, FL, [344, 244, 244]);
      const bench = (J) => flatBench(R, J, FL, J.hd[0] - 24, J.hip[0] + 24);
      const bar = load(R, "ez");
      R.fig(A, bench, null, bar); const J2 = R.fig(B, bench, null, bar);
      arc(R, J2.eln, R.L.fa + 30, 360, 252);
    },
  },

  "curl.biceps.incline": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const mk = (x, arm) => seated(R, x, FL, arm, { torso: 326, head: 340 });
      const A = mk(240, [180, 180, 180]), B = mk(510, [180, 28, 22]);
      const bench = (J) => {
        const a = onTorso(R, J, -0.12, -1.9), b = onTorso(R, J, 1.12, -1.9);
        pad(R, a, b, 16);
        seatBox(R, J, FL, J.hip[0] - 40, J.hip[0] + 34);
        post(R, R.lerp(a, b, 0.5), [R.lerp(a, b, 0.5)[0] - 22, FL + 2], 7);
      };
      const db = load(R, "db");
      R.fig(A, bench, db); const J2 = R.fig(B, bench, db);
      arc(R, J2.eln, R.L.fa + 24, 150, 64);
    },
  },

  "curl.biceps.preacher": {
    view: "side",
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const mk = (x, fa) => seated(R, x, FL, [138, fa, fa], { torso: 12 });
      const A = mk(180, 158), B = mk(450, 22);
      // Sloped pad under the upper arms, on a pedestal.
      const bench = (J) => {
        const n = R.dv(R.ang(J.sho, J.eln) + 90), k = R.Wd.ua / 2 + 11;
        const a = R.mv(R.lerp(J.sho, J.eln, 0.15), n, k), b = R.mv(R.lerp(J.sho, J.eln, 1.08), n, k);
        post(R, R.lerp(a, b, 0.4), [R.lerp(a, b, 0.4)[0], FL + 2], 8);
        pad(R, a, b, 14);
        seatBox(R, J, FL, J.hip[0] - 34, J.hip[0] + 30);
      };
      const bar = load(R, "ez");
      R.fig(A, null, bar, bench); const J2 = R.fig(B, null, bar, bench);
      arc(R, J2.eln, R.L.fa + 32, 150, 40);
    },
  },

  "curl.biceps.concentration": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const mk = (x, fa) => seated(R, x, FL, [166, fa, fa], { torso: 38, head: 50 });
      const A = mk(190, 182), B = mk(460, 352);
      const seat = (J) => seatBox(R, J, FL, J.hip[0] - 40, J.hip[0] + 30);
      const db = load(R, "db");
      R.fig(A, seat, db); const J2 = R.fig(B, seat, db);
      arc(R, J2.eln, R.L.fa + 30, 172, 20);
    },
  },

  "extension.triceps.overhead.dumbbell": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      // Upper arms angled a little forward of the head so the face stays visible.
      const mk = (x, arm) => seated(R, x, FL, arm, { torso: -6, head: -8 });
      const A = mk(220, [20, 20, 20]), B = mk(480, [22, 200, 200]);
      const seat = (J) => seatBox(R, J, FL, J.hip[0] - 36, J.hip[0] + 30);
      const db = (J) => R.eq.dumbbell(R.add(grip(R, J), faAng(R, J), 12), faAng(R, J), 42);
      R.fig(A, seat, db); const J2 = R.fig(B, seat, db);
      arc(R, J2.eln, R.L.fa + 28, 200, 15);
    },
  },

  "extension.triceps.overhead.cable": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      // Staggered stance, leaning forward, facing away from the tower.
      const mk = (x, arm) => ({ torso: 34, head: 28, n: { leg: [160, 188, 90], ...armOf(arm) }, f: { leg: [204, 214, 135], arm: undefined }, pin: ["ann", x, FL - FT(R)] });
      const A = mk(220, [40, 244, 244]), B = mk(500, [48, 48, 48]);
      A.f = { ...A.f, arm: A.n.arm }; B.f = { ...B.f, arm: B.n.arm };
      const cab = (J) => { const tx = J.ann[0] - 150, py = J.sho[1] + 10; tower(R, tx, FL, py); R.eq.cable([tx, py], grip(R, J)); };
      const rope = (J) => { const g = grip(R, J); R.line([g[0] - 2, g[1] - 9], [g[0] + 2, g[1] + 9], 6, R.C.eq); };
      R.fig(A, cab, rope); const J2 = R.fig(B, cab, rope);
      arc(R, J2.eln, R.L.fa + 26, 230, 40);
    },
  },

  "curl.wrist": {
    view: "side",
    draw(R) {
      const FL = 300;
      R.floor(FL);
      // Forearm resting along the thigh, palm up; only the hand moves.
      const mk = (x, ha) => R.solve((u) => seated(R, x, FL, [u, 90, ha], { torso: 46, head: 60 }), (J) => J.eln[1] - J.hip[1], -19, 140, 200);
      const A = mk(210, 150), B = mk(470, 40);
      const seat = (J) => seatBox(R, J, FL, J.hip[0] - 40, J.hip[0] + 30);
      const db = (J) => R.eq.dumbbellEnd(R.lerp(J.wrn, J.hnn, 0.7), 11);
      R.fig(A, seat, db); const J2 = R.fig(B, seat, db);
      arc(R, J2.wrn, 40, 150, 40);
    },
  },
};
