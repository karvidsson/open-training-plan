// The first five illustrations, ported from the Pencil drafts.
const FT = (R) => R.Wd.ft / 2;

export default {
  push_up: {
    view: "side",
    muscles: { primary: ["chest", "triceps"], secondary: ["front_delts", "abs"] },
    draw(R) {
      const FL = 262;
      R.floor(FL);
      // Rotate the whole body about the hands until the toes touch the floor.
      const rot = (p, d) => ({ ...p, torso: p.torso + d, head: p.head + d, n: { arm: p.n.arm, leg: p.n.leg.map((a) => a + d) } });
      const fit = (p) => R.solve((d) => rot(p, d), (J) => J.ton[1] - J.wrn[1], 5 * R.S, -25, 25);
      const A = fit({ torso: 71, head: 74, n: { arm: [180, 180, 95], leg: [251, 251, 168] }, pin: ["wrn", 270, FL - 6] });
      const B = fit({ torso: 84, head: 86, n: { arm: [272, 180, 95], leg: [264, 264, 160] }, pin: ["wrn", 560, FL - 6] });
      R.fig(A); const J2 = R.fig(B);
      const ax = J2.sho[0] + 6;
      R.arrow([[ax, J2.sho[1] - 80], [ax, J2.sho[1] - 40]]);
    },
  },

  pallof_press: {
    view: "side",
    muscles: { primary: ["abs", "obliques"], secondary: ["front_delts", "glutes"] },
    draw(R) {
      const FL = 300, C = R.C;
      R.floor(FL);
      const base = { torso: 1, head: 3 };
      const A = { ...base, n: { arm: [198, 60, 80], leg: [170, 188, 90] }, pin: ["ann", 190, FL - FT(R)] };
      const B = { ...base, n: { arm: [97, 95, 92], leg: [170, 188, 90] }, pin: ["ann", 470, FL - FT(R)] };
      // The cable tower stands beside the person (behind in this view), so the line pulls sideways.
      const tower = (J) => { const cx = J.hip[0] - 4; R.eq.tower(cx, 28, FL + 2, 30); R.eq.pulley([cx, J.wrn[1]]); R.eq.cable([cx, J.wrn[1]], J.hnn); };
      const handle = (J) => R.rect(J.hnn[0] - 4, J.hnn[1] - 12, 8, 24, { r: 3, fill: C.eq });
      R.fig(A, tower, handle); const J2 = R.fig(B, tower, handle);
      const ay = J2.hnn[1] - 34;
      R.arrow([[J2.sho[0] + 30, ay], [J2.hnn[0] + 2, ay]]);
    },
  },

  "squat.back.barbell": {
    view: "side",
    muscles: { primary: ["quads", "glutes"], secondary: ["abs", "lower_back"] },
    draw(R) {
      const FL = 300;
      R.floor(FL);
      const bar = (J) => { const bk = R.dv(R.ang(J.hip, J.sho) - 90); return [J.sho[0] + bk[0] * R.Wd.torso * 0.45, J.sho[1] + bk[1] * R.Wd.torso * 0.45 - 4]; };
      const arm = { armTo: (J) => { const b = bar(J); return [b[0] + 4, b[1] + 2]; }, bend: -1, handA: 30, armScale: 0.62 };
      // Lean the torso until the bar sits over mid-foot.
      const over = (p, x) => R.solve((t) => ({ ...p, torso: t, head: t * 0.3 }), (J) => bar(J)[0], x, -10, 70);
      const A = over({ n: { leg: [180, 180, 90], ...arm }, pin: ["ann", 190, FL - FT(R)] }, 190 - 2);
      const B = over({ n: { leg: [84, 200, 90], ...arm }, pin: ["ann", 480, FL - FT(R)] }, 480 + R.L.ft * 0.3);
      const plate = (J) => R.eq.plate(bar(J), 25);
      const J1 = R.fig(A, plate), J2 = R.fig(B, plate);
      const ax = J2.sho[0] + 80;
      R.arrow([[ax, J1.sho[1] - 10], [ax, J2.sho[1] + 4]]);
    },
  },

  "row.dumbbell.single_arm": {
    view: "side",
    muscles: { primary: ["lats", "upper_back"], secondary: ["biceps", "rear_delts"] },
    draw(R) {
      const FL = 300, Wd = R.Wd;
      R.floor(FL);
      const base = (x, arm) => ({ n: { leg: [163, 186, 90], arm }, f: { leg: [180, 270, 215], arm: [180, 180, 180] }, pin: ["ton", x, FL - Wd.ft / 2] });
      // Lean forward until the far hand rests on the bench (same height as the far knee).
      const lean = (p) => R.solve((t) => ({ ...p, torso: t, head: t + 15 }), (J) => J.hnf[1] + Wd.hand / 2 - (J.knf[1] + Wd.sh / 2), 0, 40, 110);
      const A = lean(base(150, [180, 180, 180])), B = lean(base(450, [290, 176, 180]));
      const bench = (J) => { const top = J.knf[1] + Wd.sh / 2 - 8; R.eq.bench(J.anf[0] - 40, top, J.hnf[0] + 70 - J.anf[0], 14, false); R.line([J.anf[0] - 22, top + 14], [J.anf[0] - 22, FL + 2], 8, R.C.eq3); R.line([J.hnf[0] + 18, top + 14], [J.hnf[0] + 18, FL + 2], 8, R.C.eq3); };
      const db = (J) => R.eq.dumbbellEnd(R.mv(J.wrn, [0, 1], 9), 14);
      const J1 = R.fig(A, bench, db), J2 = R.fig(B, bench, db);
      const ax = J2.wrn[0] + 34;
      R.arrow([[ax, J1.wrn[1] + 16], [ax, J2.wrn[1] + 2]]);
    },
  },

  "skater_hop.lateral": {
    view: "front",
    muscles: { primary: ["glutes", "quads"], secondary: ["calves", "abs"] },
    draw(R) {
      const FL = 300, C = R.C, Wd = R.Wd;
      R.floor(FL);
      const core = (R.muscles || []).filter((m) => m.seg === "torso");
      const oneLeg = (R.muscles || []).filter((m) => !m.seg.endsWith("f"));
      const A = { front: true, torso: -7, head: -4, n: { leg: [176, 184, 250], ls: 0.82, arm: [205, 195, 195] }, f: { leg: [197, 240, 250], ls: 0.9, arm: [192, 212, 215] }, pin: ["ann", 118, FL - Wd.ft / 2], muscles: oneLeg };
      const B = { front: true, torso: 12, head: 8, n: { leg: [208, 196, 250], ls: 0.9, arm: [170, 158, 160], armScale: 0.9 }, f: { leg: [170, 176, 110], ls: 0.88, arm: [128, 118, 115], armScale: 0.9 }, farColor: C.near, pin: ["anf", 360, FL - 30], muscles: core };
      const Cp = { front: true, torso: 0, head: 0, n: { leg: [196, 170, 250], ls: 0.8, arm: [204, 150, 140], armScale: 0.85 }, f: { leg: [164, 190, 110], ls: 0.8, arm: [156, 210, 220], armScale: 0.85 }, farColor: C.near, pin: ["ann", 515, FL - Wd.ft / 2] };
      R.fig(A); R.fig(B); R.fig(Cp);
      R.arrow([[130, 52], [330, -6], [520, 52]], { dash: [2, 10] });
    },
  },
};
