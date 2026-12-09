// Push group: bench presses, push-up variants, dips, flyes, overhead presses, raises.
const FT = (R) => R.Wd.ft / 2;
const mid = (R, J, s = "n") => R.lerp(J["wr" + s], J["hn" + s], 0.5);

// A padded slab (bench pad, seat, back rest) between two points.
const pad = (R, a, b, w = 14) => { R.line(a, b, w + 6, R.C.eq3); R.line(a, b, w, R.C.eq2); };
const post = (R, a, b, w = 7) => R.line(a, b, w, R.C.eq3);

// Leg angles that put the near ankle at `ankle` from a known hip point.
const legTo = (R, hip, ankle, bend, foot = 90) => [...R.ik(hip, ankle, R.L.th, R.L.sh, bend), foot];

// Lying on a flat bench, head to the left (supine), feet planted. hip: [x, y] of the hip joint.
// The bench pad top sits at the back of the torso.
function supine(R, { hip, torso = 270, FL, arm, armTo, bend = 1, handA, f, foot = 90, ankleDx = 72 }) {
  const leg = legTo(R, hip, [hip[0] + ankleDx, FL - FT(R)], -1, foot);
  const n = { leg, ...(armTo ? { armTo, bend, handA } : { arm }) };
  return { torso, head: torso, n, ...(f ? { f: { leg, ...f } } : {}), pin: ["hip", hip[0], hip[1]] };
}

// Flat bench under a supine body: pad from shoulder to past the hip, legs to the floor.
const flatBench = (R, x0, x1, top, FL) => {
  post(R, [x0 + 18, top], [x0 + 18, FL + 2]); post(R, [x1 - 18, top], [x1 - 18, FL + 2]);
  R.rect(x0, top, x1 - x0, 14, { r: 5, fill: R.C.eq2, stroke: R.C.eq3, width: 3 });
};

// Bench-press family. kind: flat | incline | decline | floor | smith. load: barbell | dumbbell | single.
function benchPress(R, { kind = "flat", load = "barbell", close = false }) {
  const { C, Wd, L } = R;
  const tw = Wd.torso / 2;
  const FL = kind === "floor" ? 270 : 298;
  R.floor(FL);
  const torso = { flat: 270, smith: 270, floor: 270, incline: 305, decline: 254 }[kind];
  const bk = R.dv(torso - 90); // towards the bench
  const fw = R.dv(torso + 90); // chest side
  const top = kind === "floor" ? FL + 3 : FL - 66; // pad top under the hips
  const xs = kind === "incline" ? [190, 500] : kind === "floor" ? [170, 490] : [175, 495];
  const figs = [];
  for (const [i, hx] of xs.entries()) {
    const bottom = i === 0;
    let hip = [hx, top - tw];
    if (kind === "decline") hip = [hx, top - tw - 14];
    // Bottom: forearm vertical under the load, elbow dropped `drop` px below the shoulder.
    // Lockout: arm straight up over the shoulder.
    const drop = close ? 14 : { flat: 20, smith: 20, floor: 9, incline: 30, decline: 13 }[kind];
    const ua = R.ang([0, 0], [-Math.sqrt(L.ua * L.ua - drop * drop) * Math.sign(R.dv(torso)[0]), drop]);
    const arm = bottom ? [ua, 0, 0] : [2, 0, 0];
    const p = supine(R, { hip, torso, FL, arm, foot: 90, ankleDx: kind === "incline" ? 40 : 72 });
    if (kind === "decline") {
      // Knees hooked over the high end, shins down behind the roller.
      p.n.leg = [72, 178, 92];
    }
    if (load === "single") {
      // Working (near) arm moves; far arm rests along the side on the bench.
      p.f = { leg: p.n.leg, arm: [torso + 165, torso + 185, torso + 185] };
      if (!bottom) p.f = { leg: p.n.leg, arm: [torso + 165, torso + 185, torso + 185] };
    }
    figs.push(p);
  }
  // Equipment
  const benchDraw = (J) => {
    if (kind === "floor") return;
    if (kind === "flat" || kind === "smith") {
      flatBench(R, J.sho[0] - 26, J.hip[0] + 34, top, FL);
    } else if (kind === "incline") {
      const a = R.mv(J.hip, bk, tw + 7), b = R.mv(J.sho, bk, tw + 7);
      pad(R, R.mv(a, R.dv(torso), -14), R.add(b, torso, 10));
      pad(R, R.mv(a, [1, 0], -6), [J.hip[0] + 46, a[1]]);
      post(R, [J.hip[0], a[1] + 10], [J.hip[0], FL + 2]);
      post(R, R.mv(b, bk, 6), [b[0] + 10, FL + 2]);
      post(R, [J.hip[0] - 40, FL + 2], [J.hip[0] + 40, FL + 2], 6);
    } else if (kind === "decline") {
      const a = R.mv(J.hip, bk, tw + 7), b = R.mv(J.sho, bk, tw + 7);
      pad(R, R.add(a, torso, -22), R.add(b, torso, 12));
      post(R, R.add(b, torso, 2), [R.add(b, torso, 2)[0], FL + 2]);
      post(R, R.add(a, torso, -14), [R.add(a, torso, -14)[0], FL + 2]);
      // Leg hook: a post from the bench end up in front of the shins.
      post(R, [J.knn[0] + 17, J.knn[1] + 16], [J.knn[0] + 17, FL + 2]);
    }
  };
  const rail = (J) => {
    if (kind === "smith") {
      const x = mid(R, J)[0];
      R.rect(x - 5, 22, 10, FL - 20, { r: 4, fill: C.eq2, stroke: C.eq3, width: 3 });
    }
  };
  const loadPre = (J) => {
    if (load === "barbell" || kind === "smith") R.eq.plate(mid(R, J), 27);
  };
  const pre = (J) => { rail(J); benchDraw(J); loadPre(J); };
  const postD = (J) => {
    if (kind === "decline") {
      // Foot roller in front of the ankles, knee roller in front of the shins below the knee.
      const roll = (c) => R.circle(c, 9, { fill: C.eq2, stroke: C.eq3, width: 3 });
      roll([J.ann[0] + 16, J.ann[1] - 4]); R.line([J.ann[0] + 16, J.ann[1] - 4], [J.knn[0] + 17, J.ann[1] - 4], 5, C.eq3);
      roll([J.knn[0] + 17, J.knn[1] + 16]);
    }
    if (load === "dumbbell" || load === "single") R.eq.dumbbellEnd(mid(R, J), 13);
  };
  const J1 = R.fig(figs[0], pre, postD), J2 = R.fig(figs[1], pre, postD);
  const ax = J2.sho[0] + 64;
  R.arrow([[ax, mid(R, J1)[1] + 6], [ax, mid(R, J2)[1] + 10]]);
}


// --- push-up family (after push_up in _samples.mjs) ---
// Rotate the body (not the arms) about the shoulder; arms stay planted on the hands.
const rotBody = (p, d) => ({ ...p, torso: p.torso + d, head: p.head + d, n: { ...p.n, leg: p.n.leg.map((a) => a + d) }, ...(p.f ? { f: { ...p.f, leg: p.f.leg.map((a) => a + d) } } : {}) });
// Solve the body rotation so that fn(J) reaches target (e.g. toes touch a surface).
const fitBody = (R, p, fn, target, lo = -40, hi = 40) => R.solve((d) => rotBody(p, d), fn, target, lo, hi);
const TOP = { torso: 71, head: 74, arm: [180, 180, 95], leg: [251, 251, 168] };
const LOW = { torso: 84, head: 86, arm: [272, 180, 95], leg: [264, 264, 160] };
const plank = (R, b, x, y, over = {}) => ({ torso: b.torso, head: b.head, n: { arm: over.arm || b.arm, leg: over.leg || b.leg }, pin: ["wrn", x, y] });

// Push-up family. hands/feet: height of the surface under the hands/feet (0 = floor).
function pushUp(R, { hands = 0, feet = 0, knees = false, deficit = false, close = false, band = false, FL = 262, xs = [270, 560] }) {
  const { C, Wd } = R;
  R.floor(FL);
  const hy = FL - hands - 6;
  const toeY = FL - feet;
  const make = (b, x, low) => {
    let arm = b.arm;
    if (low && close) arm = [262, 188, 95];
    if (low && deficit) arm = [300, 186, 95];
    if (!low && close) arm = [188, 188, 95];
    let p = plank(R, b, x, hy, { arm });
    if (knees) {
      p.n.leg = [b.torso + 180, b.torso + 180, 168];
      p = fitBody(R, p, (J) => J.knn[1] + Wd.sh / 2, FL + 1);
      // Shins rest on the floor behind the knees, feet lifted a little.
      p.n.leg = [p.n.leg[0], 280, 300];
      return p;
    }
    return fitBody(R, p, (J) => J.ton[1], toeY);
  };
  const A = make(TOP, xs[0], false), B = make(LOW, xs[1], true);
  const surf = (J) => {
    if (hands && !deficit) R.eq.box(J.wrn[0] - 40, FL - hands, 64, hands + 3);
    if (deficit) { R.eq.box(J.wrn[0] - 14, FL - hands, 30, hands + 3); }
    if (feet) R.eq.box(J.ton[0] - 34, FL - feet, 64, feet + 3);
  };
  const bk = (J) => R.mv(R.lerp(J.sho, J.hip, 0.18), R.dv(R.ang(J.hip, J.sho) - 90), Wd.torso / 2 + 3);
  const pre = (J) => { surf(J); if (band) R.eq.cable(R.mv(J.hnf, [0, 0], 1), R.mv(bk(J), [-7.8, -5.2], 1), true); };
  const post = (J) => { if (band) R.eq.cable(J.hnn, bk(J), true); };
  R.fig(A, pre, post);
  const J2 = R.fig(B, pre, post);
  const ax = J2.sho[0] + 6;
  const top = Math.min(J2.hd[1], J2.sho[1]) - 18;
  R.arrow([[ax, top - 40], [ax, top]]);
}

// Arm angles that put the wrist at offset `d` from the shoulder (for hand-pinned poses).
const armOff = (R, d, bend, hand) => [...R.ik([0, 0], d, R.L.ua, R.L.fa, bend), hand];

// Parallel-bar dip: bar seen end-on under the hand, post to the floor.
function dip(R) {
  const { C } = R;
  const FL = 300, BY = 148;
  R.floor(FL);
  // Hands on top of the bars; knees bent, feet crossed behind, off the floor.
  const legs = (t) => ({ leg: [182 + t, 282 + t, 250 + t] });
  const A = { torso: 6, head: 4, n: { arm: [180, 180, 180], ...legs(0) }, f: { arm: [180, 180, 180], leg: [178, 292, 255] }, pin: ["wrn", 225, BY] };
  const B = { torso: 20, head: 14, n: { arm: [272, 180, 180], ...legs(6) }, f: { arm: [272, 180, 180], leg: [192, 300, 262] }, pin: ["wrn", 475, BY] };
  const bar = (J) => [J.hnn[0], J.hnn[1] + 5];
  const pre = (J) => { const b = bar(J); post(R, [b[0], b[1]], [b[0], FL + 2], 8); };
  const grip = (J) => { const b = bar(J); R.line([b[0] - 4, b[1]], [b[0] + 4, b[1]], 12, C.eq); };
  R.fig(A, pre, grip);
  const J2 = R.fig(B, pre, grip);
  const ax = J2.sho[0] + 52;
  R.arrow([[ax, J2.sho[1] - 60], [ax, J2.sho[1] - 16]]);
}

// Bench dip: hands on the bench edge behind, heels on the floor in front.
function benchDip(R) {
  const FL = 300, BT = FL - 76;
  R.floor(FL);
  const mk = (x, low) => {
    const arm = low ? [288, 186, 90] : [190, 190, 90];
    const p = { torso: low ? 4 : 0, head: low ? 4 : 0, n: { arm, leg: [110, 110, 20] }, pin: ["wrn", x, BT - 6] };
    // Legs: hip to the heel on the floor in front, knees slightly bent.
    const J = R.joints(p);
    p.n.leg = legTo(R, J.hip, [J.hip[0] + 118, FL - FT(R) - 2], -1, 20);
    return p;
  };
  const A = mk(140, false), B = mk(430, true);
  const bench = (J) => { const x1 = J.wrn[0] + 6; R.eq.box(x1 - 96, BT, 96, FL - BT + 3); };
  R.fig(A, bench);
  const J2 = R.fig(B, bench);
  const ax = J2.sho[0] + 44;
  R.arrow([[ax, J2.sho[1] - 70], [ax, J2.sho[1] - 20]]);
}

// Pike push-up: hips high, head travels down in front of the hands.
function pike(R) {
  const FL = 290;
  R.floor(FL);
  const mk = (x, low) => {
    const torso = low ? 140 : 140, head = low ? 172 : 170;
    const sho = low ? [24, -40] : [-6, -86];
    const arm = armOff(R, [-sho[0], -sho[1]], low ? 1 : 1, 95);
    const p = { torso, head, n: { arm, leg: [215, 215, 160] }, pin: ["wrn", x, FL - 6] };
    return R.solve((a) => ({ ...p, n: { ...p.n, leg: [a, a, 160] } }), (J) => J.ton[1], FL, 190, 240);
  };
  const A = mk(250, false), B = mk(540, true);
  R.fig(A);
  const J2 = R.fig(B);
  const ax = J2.hd[0] + 34;
  R.arrow([[ax, J2.hd[1] - 70], [ax, J2.hd[1] - 20]]);
}

// Handstand push-up, back to the wall (front of the inverted body faces left).
function hspu(R) {
  const { C } = R;
  const FL = 300;
  // Straight body, heels against the wall; the picture is scaled down to fit (see shrink).
  const mk = (x, low) => {
    const sho = low ? [-12, -40] : [0, -(R.L.ua + R.L.fa) + 1];
    const arm = armOff(R, [-sho[0], -sho[1]], -1, 270);
    return { torso: 179, head: low ? 190 : 180, n: { arm, leg: [1, 1, 330] }, pin: ["wrn", x, FL - 6] };
  };
  const A = mk(215, false), B = mk(455, true);
  const wall = (J) => { const wx = J.ann[0] + R.Wd.sh / 2 + 2; R.rect(wx, J.ton[1] - 12, 16, FL + 2 - (J.ton[1] - 12), { r: 4, fill: C.eq2, stroke: C.eq3, width: 3 }); };
  R.fig(A, wall);
  const J2 = R.fig(B, wall);
  const ax = J2.hd[0] - 50;
  R.arrow([[ax, J2.hd[1] - 80], [ax, J2.hd[1] - 24]]);
  shrink(R, 0.8, FL);
}

// Dumbbell fly on a flat bench: arms open (seen from the side, arms drop beside the bench) -> together over the chest.
function flyDb(R) {
  const FL = 298, top = FL - 66, tw = R.Wd.torso / 2;
  R.floor(FL);
  // Arms wide: out to the side, so drawn short; dumbbells level with the bench, elbows soft.
  const A = supine(R, { hip: [180, top - tw], FL, arm: [215, 150, 150] });
  A.n.armScale = 0.42;
  const B = supine(R, { hip: [490, top - tw], FL, arm: [2, 0, 0] });
  const bench = (J) => flatBench(R, J.sho[0] - 26, J.hip[0] + 34, top, FL);
  const db = (J) => R.eq.dumbbellEnd(mid(R, J), 13);
  R.fig(A, bench, db);
  const J2 = R.fig(B, bench, db);
  const s = mid(R, J2);
  R.arrow([[J2.sho[0] + 46, J2.sho[1] - 6], [J2.sho[0] + 52, s[1] + 10], [s[0] + 20, s[1] + 2]]);
}

// --- standing / seated presses and raises ---
// Scale everything drawn so far (except a floor drawn last) about the floor centre: for standing
// figures with arms overhead, which are taller than the canvas allows.
const shrink = (R, s, FL) => {
  const orig = R.svg, cx = R.W / 2, cy = FL + 5;
  R.svg = () => {
    const str = orig(), a = str.indexOf("/>", str.indexOf("<rect")) + 2, b = str.lastIndexOf("<path");
    return str.slice(0, a) + `<g transform="translate(${cx} ${cy}) scale(${s}) translate(${-cx} ${-cy})">` + str.slice(a, b) + "</g>" + str.slice(b);
  };
  R.floor(FL);
};
// Front view, seated on a bench: thighs come towards the viewer, so they are drawn short.
const seatFront = (R, x, FL, nArm, fArm, sc = 1) => ({
  front: true, torso: 0, head: 0, farColor: R.C.near,
  n: { leg: [198, 180, 250], ls: 0.56, arm: nArm, armScale: sc }, f: { leg: [162, 180, 110], ls: 0.56, arm: fArm, armScale: sc },
  pin: ["ann", x, FL - FT(R)],
});
const benchFront = (R, J, FL) => { R.eq.box(J.hip[0] - 46, J.hip[1] + 6, 92, 14); post(R, [J.hip[0], J.hip[1] + 20], [J.hip[0], FL + 2]); };
const benchSide = (R, J, FL) => { const y = J.hip[1] + R.Wd.th / 2; R.eq.box(J.hip[0] - 34, y, 68, 14); post(R, [J.hip[0] - 20, y + 14], [J.hip[0] - 20, FL + 2]); post(R, [J.hip[0] + 20, y + 14], [J.hip[0] + 20, FL + 2]); };
const STAND = { torso: 0, head: 0 };
const standSide = (R, x, FL, n, extra = {}) => ({ ...STAND, n: { leg: [180, 180, 90], ...n }, pin: ["ann", x, FL - FT(R)], ...extra });
// Front view, standing, both sides drawn in the near colour.
const standFront = (R, x, FL, nArm, fArm, extra = {}) => ({
  front: true, torso: 0, head: 0, farColor: R.C.near,
  n: { leg: [184, 180, 250], ls: 0.9, arm: nArm }, f: { leg: [176, 180, 110], ls: 0.9, arm: fArm },
  pin: ["ann", x, FL - FT(R)], ...extra,
});

function ohpBarbell(R) {
  const FL = 300;
  const A = standSide(R, 220, FL, { arm: [160, 8, 0] }, { head: -6 });
  const B = standSide(R, 470, FL, { arm: [2, 0, 0] });
  const plate = (J) => R.eq.plate(mid(R, J), 26);
  const J1 = R.fig(A, plate), J2 = R.fig(B, plate);
  const ax = J2.sho[0] + 62;
  R.arrow([[ax, mid(R, J1)[1]], [ax, mid(R, J2)[1] + 6]]);
  shrink(R, 0.84, FL);
}

function ohpDumbbellFront(R) {
  const FL = 300;
  R.floor(FL);
  const A = seatFront(R, 180, FL, [262, 2, 2], [98, 358, 358]);
  const B = seatFront(R, 476, FL, [10, 6, 6], [350, 354, 354]);
  const db = (J) => { R.eq.dumbbell(mid(R, J, "n"), 90, 32); R.eq.dumbbell(mid(R, J, "f"), 90, 32); };
  const bench = (J) => benchFront(R, J, FL);
  const J1 = R.fig(A, bench, db), J2 = R.fig(B, bench, db);
  const ax = J2.hd[0] + 92;
  R.arrow([[ax, mid(R, J1, "f")[1]], [ax, mid(R, J2, "f")[1] + 6]]);
}

function arnold(R) {
  const FL = 300;
  R.floor(FL);
  const A = seatSide(R, 250, FL, { arm: [150, 2, 2] });
  const B = seatSide(R, 520, FL, { arm: [2, 0, 0] });
  const db = (J) => R.eq.dumbbellEnd(mid(R, J), 12);
  const bench = (J) => benchSide(R, J, FL);
  const J1 = R.fig(A, bench, db), J2 = R.fig(B, bench, db);
  const s = mid(R, J2);
  // Press with a quarter turn: curved arrow.
  R.arrow([[s[0] + 52, mid(R, J1)[1] + 4], [s[0] + 64, s[1] + 34], [s[0] + 24, s[1] + 4]]);
}

function landmine(R) {
  const { C } = R;
  const FL = 300;
  R.floor(FL);
  const mk = (x, n) => {
    const p = { torso: 10, head: 10, n: { leg: [174, 182, 90], ...n }, pin: ["ann", x, FL - FT(R)] };
    const J = R.joints(p);
    p.f = { leg: legTo(R, J.hip, [J.hip[0] - 46, FL - FT(R) - 8], 1, 120), arm: n.armTo ? undefined : n.arm, ...n };
    p.f.leg = legTo(R, J.hip, [J.hip[0] - 46, FL - FT(R) - 8], 1, 120);
    return p;
  };
  const A = mk(225, { armTo: (J) => [J.sho[0] + 16, J.sho[1] + 2], bend: 1, handA: 40 });
  const B = mk(500, { arm: [72, 72, 72] });
  const anchors = [40, 330];
  let k = 0;
  const bar = (J) => {
    const a = [anchors[k++], FL - 4], h = mid(R, J), ang = R.ang(a, h), e = R.add(h, ang, 20);
    R.eq.box(a[0] - 14, FL - 12, 28, 15);
    R.line(a, e, 6, C.eq);
    R.line(R.add(e, ang + 90, 26), R.add(e, ang - 90, 26), 10, C.eq3);
    R.line(R.add(e, ang + 90, 24), R.add(e, ang - 90, 24), 5, C.eq2);
  };
  R.fig(A, null, null, bar);
  const J2 = R.fig(B, null, null, bar);
  const h = mid(R, J2);
  R.arrow([[h[0] - 60, h[1] + 70], [h[0] - 22, h[1] + 26]]);
}

// Simple seated machine: seat pad, upright back pad, column behind with a lever to the handle.
function seatedMachine(R, J, FL, pivot) {
  const { C, Wd } = R;
  const seatY = J.hip[1] + Wd.th / 2 + 2, bx = J.hip[0] - Wd.torso / 2 - 9;
  R.eq.tower(bx - 30, 24, FL + 2, 18);
  pad(R, [bx, seatY - 4], [bx, J.sho[1] - 30], 14);
  pad(R, [bx + 6, seatY + 4], [J.hip[0] + 48, seatY + 4], 12);
  post(R, [J.hip[0] + 10, seatY + 12], [J.hip[0] + 10, FL + 2]);
  post(R, [J.hip[0] - 30, FL + 2], [J.hip[0] + 50, FL + 2], 6);
  if (pivot) {
    const h = mid(R, J);
    R.line(pivot, h, 7, C.eq3);
    R.circle(pivot, 7, { fill: C.eq2, stroke: C.eq, width: 3 });
  }
}
const seatSide = (R, x, FL, n) => {
  const p = { torso: 0, head: 0, n: { leg: [90, 180, 90], ...n }, pin: ["ann", x, FL - FT(R)] };
  return p;
};

function chestPressMachine(R) {
  const { C } = R;
  const FL = 300;
  R.floor(FL);
  const A = seatSide(R, 230, FL, { armTo: (J) => [J.sho[0] + 26, J.sho[1] + 22], bend: 1, handA: 0 });
  const B = seatSide(R, 520, FL, { arm: [96, 96, 0] });
  const piv = (J) => [J.hip[0] - 40, J.sho[1] - 72];
  const machine = (J) => seatedMachine(R, J, FL, null);
  const lever = (J) => { const h = mid(R, J), p = piv(J); R.line(p, h, 7, C.eq3); R.circle(p, 7, { fill: C.eq2, stroke: C.eq, width: 3 }); R.eq.handle(h, 0); };
  R.fig(A, machine, lever);
  const J2 = R.fig(B, machine, lever);
  const h = mid(R, J2);
  R.arrow([[h[0] - 30, h[1] + 34], [h[0] + 12, h[1] + 34]]);
}

function shoulderPressMachine(R) {
  const { C } = R;
  const FL = 300;
  R.floor(FL);
  const A = seatSide(R, 230, FL, { arm: [166, 4, 0] });
  const B = seatSide(R, 510, FL, { arm: [4, 0, 0] });
  const machine = (J) => seatedMachine(R, J, FL, null);
  const lever = (J) => { const h = mid(R, J), p = [J.hip[0] - 48, J.sho[1] + 6]; R.line(p, h, 7, C.eq3); R.circle(p, 7, { fill: C.eq2, stroke: C.eq, width: 3 }); R.circle(h, 6, { fill: C.eq }); };
  const J1 = R.fig(A, machine, lever);
  const J2 = R.fig(B, machine, lever);
  const ax = J2.sho[0] + 56;
  R.arrow([[ax, mid(R, J1)[1]], [ax, mid(R, J2)[1] + 6]]);
}

function halfKneelingPress(R) {
  const { Wd } = R;
  const FL = 300;
  R.floor(FL);
  const mk = (x, arm) => {
    const p = { torso: 0, head: 0, n: { leg: [180, 270, 215], ...arm }, f: { leg: [90, 180, 90], arm: [182, 178, 178] }, pin: ["knn", x, FL - Wd.sh / 2] };
    const J = R.joints(p);
    p.f.leg = legTo(R, J.hip, [J.hip[0] + 64, FL - FT(R)], -1, 90);
    return p;
  };
  const A = mk(200, { arm: [158, 6, 0] });
  const B = mk(480, { arm: [3, 0, 0] });
  const db = (J) => R.eq.dumbbellEnd(mid(R, J), 12);
  const J1 = R.fig(A, null, db), J2 = R.fig(B, null, db);
  const ax = J2.sho[0] + 50;
  R.arrow([[ax, mid(R, J1)[1]], [ax, mid(R, J2)[1] + 6]]);
}

function lateralRaise(R) {
  const FL = 300;
  R.floor(FL);
  const A = standFront(R, 180, FL, [186, 182, 182], [174, 178, 178]);
  const B = standFront(R, 476, FL, [264, 258, 258], [96, 102, 102]);
  const db = (J) => { R.eq.dumbbellEnd(mid(R, J, "n"), 11); R.eq.dumbbellEnd(mid(R, J, "f"), 11); };
  R.fig(A, null, db);
  const J2 = R.fig(B, null, db);
  const h = mid(R, J2, "f");
  R.arrow([[h[0] - 20, h[1] + 80], [h[0] + 6, h[1] + 52], [h[0] + 6, h[1] + 22]]);
}

function lateralRaiseCable(R) {
  const { C } = R;
  const FL = 300;
  R.floor(FL);
  const A = standFront(R, 160, FL, [168, 160, 160], [140, 160, 160]);
  const B = standFront(R, 460, FL, [266, 262, 262], [140, 160, 160]);
  const tw = (J) => { const x = J.hip[0] + 86; R.eq.tower(x, 30, FL + 2, 22); const p = [x - 6, FL - 22]; R.eq.pulley(p); return p; };
  const pre = (J) => { tw(J); };
  const post = (J) => { const p = [J.hip[0] + 80, FL - 22]; R.eq.cable(p, mid(R, J, "n")); R.eq.handle(mid(R, J, "n"), 90); };
  R.fig(A, pre, post);
  const J2 = R.fig(B, pre, post);
  void C;
  const h = mid(R, J2, "n");
  R.arrow([[h[0] + 22, h[1] + 84], [h[0] - 8, h[1] + 56], [h[0] - 2, h[1] + 24]]);
}

function frontRaise(R) {
  const FL = 300;
  R.floor(FL);
  const A = standSide(R, 210, FL, { arm: [168, 168, 168] });
  const B = standSide(R, 440, FL, { arm: [90, 90, 90] });
  const db = (J) => R.eq.dumbbellEnd(mid(R, J), 12);
  R.fig(A, null, db);
  const J2 = R.fig(B, null, db);
  const h = mid(R, J2);
  R.arrow([[h[0] - 30, h[1] + 86], [h[0] + 14, h[1] + 64], [h[0] + 6, h[1] + 24]]);
}

function flyCable(R) {
  const { C } = R;
  const FL = 300;
  R.floor(FL);
  const towers = [36, 332, 628], PY = 70;
  towers.forEach((x) => R.eq.tower(x, 30, FL + 2, 20));
  const A = standFront(R, 184, FL, [258, 250, 250], [102, 110, 110]);
  const B = standFront(R, 480, FL, [150, 170, 170], [210, 190, 190], { farArmFront: true });
  B.n.armScale = 0.8; B.f.armScale = 0.8;
  const cab = (l, r) => (J) => { R.eq.cable([l + 8, PY], mid(R, J, "n")); R.eq.cable([r - 8, PY], mid(R, J, "f")); R.eq.handle(mid(R, J, "n"), 90); R.eq.handle(mid(R, J, "f"), 90); };
  [towers[0], towers[1], towers[1], towers[2]].forEach((x, i) => R.eq.pulley([x + (i % 2 ? -8 : 8), PY]));
  R.fig(A, null, cab(towers[0], towers[1]));
  const J2 = R.fig(B, null, cab(towers[1], towers[2]));
  void C;
  const h = mid(R, J2, "f");
  R.arrow([[J2.shof[0] + 58, J2.sho[1] + 4], [J2.shof[0] + 62, h[1] + 8], [h[0] + 26, h[1] + 8]]);
}

function pecDeck(R) {
  const { C, Wd } = R;
  const FL = 300;
  R.floor(FL);
  const seat = (x, nArm, fArm, sc) => seatFront(R, x, FL, nArm, fArm, sc);
  const A = seat(170, [270, 0, 0], [90, 0, 0], 1);
  const B = { ...seat(478, [100, 2, 2], [260, 358, 358], 0.45), farArmFront: true };
  const machine = (J) => {
    R.rect(J.hip[0] - 52, J.sho[1] - 36, 104, J.hip[1] - J.sho[1] + 40, { r: 8, fill: C.eq2, stroke: C.eq3, width: 3 });
    benchFront(R, J, FL);
  };
  const pads = (J) => ["n", "f"].forEach((s) => { const a = R.lerp(J["el" + s], J["wr" + s], 0.15), b = J["hn" + s]; pad(R, a, b, 8); });
  void Wd;
  R.fig(A, machine, pads);
  const J2 = R.fig(B, machine, pads);
  const h = J2.hd;
  R.arrow([[h[0] + 96, h[1] + 30], [h[0] + 70, h[1] + 14], [h[0] + 30, h[1] + 40]]);
}

export default {
  "bench_press.barbell": { view: "side", draw: (R) => benchPress(R, { kind: "flat" }) },
  "bench_press.dumbbell": { view: "side", draw: (R) => benchPress(R, { kind: "flat", load: "dumbbell" }) },
  "bench_press.dumbbell.single_arm": { view: "side", draw: (R) => benchPress(R, { kind: "flat", load: "single" }) },
  "bench_press.incline.barbell": { view: "side", draw: (R) => benchPress(R, { kind: "incline" }) },
  "bench_press.incline.dumbbell": { view: "side", draw: (R) => benchPress(R, { kind: "incline", load: "dumbbell" }) },
  "bench_press.decline.barbell": { view: "side", draw: (R) => benchPress(R, { kind: "decline" }) },
  "bench_press.decline.dumbbell": { view: "side", draw: (R) => benchPress(R, { kind: "decline", load: "dumbbell" }) },
  "bench_press.close_grip.barbell": { view: "side", draw: (R) => benchPress(R, { kind: "flat", close: true }) },
  "press.floor": { view: "side", draw: (R) => benchPress(R, { kind: "floor", load: "dumbbell" }) },
  "bench_press.smith": { view: "side", draw: (R) => benchPress(R, { kind: "smith" }) },
  "push_up.incline": { view: "side", draw: (R) => pushUp(R, { hands: 62, FL: 290, xs: [250, 560] }) },
  "push_up.decline": { view: "side", draw: (R) => pushUp(R, { feet: 72, FL: 290, xs: [272, 558] }) },
  "push_up.knee": { view: "side", draw: (R) => pushUp(R, { knees: true, xs: [250, 545] }) },
  "push_up.close_grip": { view: "side", draw: (R) => pushUp(R, { close: true }) },
  "push_up.deficit": { view: "side", draw: (R) => pushUp(R, { hands: 22, deficit: true, FL: 270 }) },
  "push_up.band_resisted": { view: "side", draw: (R) => pushUp(R, { band: true }) },
  dip: { view: "side", draw: dip },
  "dip.bench": { view: "side", draw: benchDip },
  "push_up.pike": { view: "side", draw: pike },
  handstand_push_up: { view: "side", draw: hspu },
  "fly.dumbbell": { view: "side", draw: flyDb },
  "press.overhead.barbell": { view: "side", draw: ohpBarbell },
  "press.overhead.dumbbell": { view: "front", draw: ohpDumbbellFront },
  "press.arnold": { view: "side", draw: arnold },
  "press.landmine": { view: "side", draw: landmine },
  "press.chest.machine": { view: "side", draw: chestPressMachine },
  "press.overhead.machine": { view: "side", draw: shoulderPressMachine },
  "press.overhead.half_kneeling": { view: "side", draw: halfKneelingPress },
  "raise.lateral.dumbbell": { view: "front", draw: lateralRaise },
  "raise.lateral.cable": { view: "front", draw: lateralRaiseCable },
  "raise.front": { view: "side", draw: frontRaise },
  "fly.cable": { view: "front", draw: flyCable },
  "fly.machine": { view: "front", draw: pecDeck },
};
