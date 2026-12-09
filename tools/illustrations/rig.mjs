// Figure rig for exercise illustrations. Forward kinematics on a side-view (or front-view) body,
// drawn as round-capped strokes. Angles: 0 = up, 90 = forward (right), 180 = down, 270 = back.
// Colours follow the app's dark theme (android/.../ui/Theme.kt).

export const THEME = {
  bg: "#17191C",      // C.surface: illustrations sit on a card
  near: "#8B929D",    // near-side body
  far: "#59606A",     // far-side limbs
  floor: "#2C3036",   // C.line
  arrow: "#9AA1AB",   // C.muted
  m1: "#FF5A36",      // primary muscles: C.accent
  m2: "#FFB09C",      // secondary muscles: lighter tint of the accent
  eq: "#C9CED6",      // bars, handles, dumbbells
  eq2: "#2A2E34",     // plates, benches, boxes (C.surface3)
  eq3: "#646B75",     // plate and bench edges
  cable: "#9AA1AB",
};

const f1 = (n) => (Math.round(n * 10) / 10).toString();

export function rig(W = 664, H = 332, theme = THEME) {
  const C = theme;
  const S = 1.3;
  const L = { torso: 62 * S, neck: 9 * S, head: 12 * S, ua: 34 * S, fa: 30 * S, hand: 7 * S, th: 50 * S, sh: 48 * S, ft: 16 * S };
  const Wd = { torso: 26 * S, neck: 10 * S, ua: 13 * S, fa: 11 * S, hand: 11 * S, th: 19 * S, sh: 14 * S, ft: 9 * S };
  const out = [];
  const dv = (a) => [Math.sin((a * Math.PI) / 180), -Math.cos((a * Math.PI) / 180)];
  const ang = (a, b) => (Math.atan2(b[0] - a[0], -(b[1] - a[1])) * 180) / Math.PI;
  const add = (p, a, l) => { const v = dv(a); return [p[0] + v[0] * l, p[1] + v[1] * l]; };
  const mv = (p, v, k) => [p[0] + v[0] * k, p[1] + v[1] * k];
  const lerp = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t];
  const ik = (o, t, l1, l2, bend) => {
    const d = Math.min(Math.hypot(t[0] - o[0], t[1] - o[1]), l1 + l2 - 0.01), a0 = ang(o, t);
    const A = (Math.acos(Math.max(-1, Math.min(1, (l1 * l1 + d * d - l2 * l2) / (2 * l1 * d)))) * 180) / Math.PI;
    const a1 = a0 + bend * A, e = add(o, a1, l1);
    return [a1, ang(e, t)];
  };

  // --- primitives (all append SVG to `out`) ---
  const path = (d, o = {}) => {
    const attrs = [`d="${d}"`];
    attrs.push(`fill="${o.fill || "none"}"`);
    if (o.stroke) attrs.push(`stroke="${o.stroke}"`, `stroke-width="${f1(o.width || 1)}"`, `stroke-linecap="${o.cap || "round"}"`, `stroke-linejoin="round"`);
    if (o.dash) attrs.push(`stroke-dasharray="${o.dash.join(" ")}"`);
    if (o.opacity != null) attrs.push(`opacity="${o.opacity}"`);
    out.push(`<path ${attrs.join(" ")}/>`);
  };
  const line = (a, b, w, c, o = {}) => path(`M${f1(a[0])} ${f1(a[1])}L${f1(b[0])} ${f1(b[1])}`, { stroke: c, width: w, ...o });
  const poly = (pts, o) => path("M" + pts.map((q) => f1(q[0]) + " " + f1(q[1])).join("L") + (o.open ? "" : "Z"), o);
  const circle = (c, r, o = {}) => out.push(`<circle cx="${f1(c[0])}" cy="${f1(c[1])}" r="${f1(r)}" fill="${o.fill || "none"}"${o.stroke ? ` stroke="${o.stroke}" stroke-width="${f1(o.width || 1)}"` : ""}/>`);
  const rect = (x, y, w, h, o = {}) => out.push(`<rect x="${f1(x)}" y="${f1(y)}" width="${f1(w)}" height="${f1(h)}" rx="${f1(o.r || 0)}" fill="${o.fill || "none"}"${o.stroke ? ` stroke="${o.stroke}" stroke-width="${f1(o.width || 1)}"` : ""}${o.rot ? ` transform="rotate(${f1(o.rot[0])} ${f1(o.rot[1])} ${f1(o.rot[2])})"` : ""}/>`);

  // --- skeleton ---
  // p: {torso, head, n:{leg:[th,sh,ft], ls?, arm:[ua,fa,hand] | armTo:J=>pt, bend, handA, armScale}, f:{...}, pin:[joint,x,y], front?, farColor?, muscles?}
  const joints = (p) => {
    const J = { hip: [0, 0] };
    J.sho = add(J.hip, p.torso, L.torso);
    const hd = p.head ?? p.torso;
    J.nk = add(J.sho, hd, L.neck);
    J.hd = add(J.nk, hd, L.head);
    const pr = dv(p.torso + 90), hw = p.front ? Wd.th * 0.6 : 0, sw = p.front ? Wd.torso * 0.72 : 0;
    J.hipn = mv(J.hip, pr, -hw); J.hipf = mv(J.hip, pr, hw); J.shon = mv(J.sho, pr, -sw); J.shof = mv(J.sho, pr, sw);
    for (const s of ["n", "f"]) {
      const m = p[s] || p.n;
      J["kn" + s] = add(J["hip" + s], m.leg[0], L.th * (m.ls || 1));
      J["an" + s] = add(J["kn" + s], m.leg[1], L.sh * (m.ls || 1));
      J["to" + s] = add(J["an" + s], m.leg[2], L.ft * (p.front ? 0.6 : 1));
    }
    const pin = p.pin || ["hip", W / 2, H / 2];
    const arms = () => { for (const s of ["n", "f"]) {
      const m = p[s] || p.n, k = m.armScale || 1;
      const arm = m.armTo ? ik(J["sho" + s], m.armTo(J), L.ua * k, L.fa * k, m.bend || 1).concat([m.handA ?? null]) : m.arm;
      J["el" + s] = add(J["sho" + s], arm[0], L.ua * k);
      J["wr" + s] = add(J["el" + s], arm[1], L.fa * k);
      J["hn" + s] = add(J["wr" + s], arm[2] ?? arm[1], L.hand);
    } };
    // Pinning to a hand (push-up, hang) needs the arms first; armTo targets are in pinned space.
    const armPin = /^(el|wr|hn)/.test(pin[0]);
    if (armPin) arms();
    const q = J[pin[0]], dx = pin[1] - q[0], dy = pin[2] - q[1];
    for (const k in J) J[k] = [J[k][0] + dx, J[k][1] + dy];
    if (!armPin) arms();
    return J;
  };

  // Solve a pose parameter by bisection so that fn(joints(pose(x))) crosses `target`.
  const solve = (make, fn, target, lo, hi, iters = 40) => {
    const sgn = Math.sign(fn(joints(make(hi))) - fn(joints(make(lo))));
    for (let i = 0; i < iters; i++) {
      const m = (lo + hi) / 2;
      if ((fn(joints(make(m))) - target) * sgn > 0) hi = m; else lo = m;
    }
    return make((lo + hi) / 2);
  };

  // --- figure ---
  const fig = (p, pre, post, mid) => {
    const J = joints(p), off = p.front ? [0, 0] : [-6 * S, -4 * S], sh = (a) => [a[0] + off[0], a[1] + off[1]], fc = p.farColor || C.far;
    const legP = (s) => [[J["hip" + s], J["kn" + s], Wd.th], [J["kn" + s], J["an" + s], Wd.sh], [J["an" + s], J["to" + s], Wd.ft]];
    const armP = (s) => [[J["sho" + s], J["el" + s], Wd.ua], [J["el" + s], J["wr" + s], Wd.fa], [J["wr" + s], J["hn" + s], Wd.hand]];
    const draw = (segs, c, gap, shift) => {
      if (gap) segs.forEach(([a, b, w]) => line(a, b, w + 5, C.bg));
      segs.forEach(([a, b, w]) => line(shift ? sh(a) : a, shift ? sh(b) : b, w, c));
    };
    const SEG = {
      torso: [J.hip, J.sho, p.front ? Wd.torso * 1.5 : Wd.torso, 1], neck: [J.sho, J.nk, Wd.neck, 1],
      ua: [J.shon, J.eln, Wd.ua, -1], fa: [J.eln, J.wrn, Wd.fa, -1],
      th: [J.hipn, J.knn, Wd.th, -1], sh: [J.knn, J.ann, Wd.sh, -1],
      uaf: [sh(J.shof), sh(J.elf), Wd.ua, -1], faf: [sh(J.elf), sh(J.wrf), Wd.fa, -1],
      thf: [p.front ? J.hipf : sh(J.hipf), p.front ? J.knf : sh(J.knf), Wd.th, -1], shf: [p.front ? J.knf : sh(J.knf), p.front ? J.anf : sh(J.anf), Wd.sh, -1],
    };
    const mus = (g) => (p.muscles ?? R.muscles ?? []).filter((m) => g.includes(m.seg)).forEach((m) => {
      const [a, b, w, fs] = SEG[m.seg], vx = b[0] - a[0], vy = b[1] - a[1], ln = Math.hypot(vx, vy) || 1;
      const sg = p.front ? 0 : (m.side === "front" ? fs : m.side === "back" ? -fs : 0) * w * 0.2, ox = (-vy / ln) * sg, oy = (vx / ln) * sg;
      const pt = (t) => [a[0] + vx * t + ox, a[1] + vy * t + oy];
      line(pt(m.t[0]), pt(m.t[1]), w * (m.w || 0.5), m.level === 1 ? C.m1 : C.m2);
    });
    const farFirst = !p.farArmFront;
    draw(legP("f"), fc, p.front, !p.front); mus(["thf", "shf"]);
    if (farFirst) { draw(armP("f"), fc, false, !p.front); mus(["uaf", "faf"]); }
    if (pre) pre(J);
    if (p.front) poly([J.shof, J.shon, J.hipn, J.hipf], { fill: C.near, stroke: C.near, width: 12 });
    else line(J.hip, J.sho, Wd.torso, C.near);
    line(J.sho, J.nk, Wd.neck, C.near); mus(["torso", "neck"]);
    circle(J.hd, L.head, { fill: C.near });
    if (mid) mid(J);
    draw(legP("n"), C.near, true); mus(["th", "sh"]);
    if (!farFirst) { draw(armP("f"), fc, true, false); mus(["uaf", "faf"]); }
    draw(armP("n"), C.near, true); mus(["ua", "fa"]);
    if (post) post(J);
    return J;
  };

  // --- annotations ---
  const head = (a, b, c = C.arrow) => {
    const u = [a[0] - b[0], a[1] - b[1]], n = Math.hypot(...u), e = [u[0] / n, u[1] / n];
    const tip = mv(a, e, 9), l = [a[0] - e[1] * 8, a[1] + e[0] * 8], r = [a[0] + e[1] * 8, a[1] - e[0] * 8];
    poly([l, tip, r], { fill: c });
  };
  // Straight (2 points) or curved (3 points: start, control, end) arrow.
  const arrow = (pts, o = {}) => {
    const d = pts.length === 3
      ? `M${f1(pts[0][0])} ${f1(pts[0][1])}Q${f1(pts[1][0])} ${f1(pts[1][1])} ${f1(pts[2][0])} ${f1(pts[2][1])}`
      : "M" + pts.map((q) => f1(q[0]) + " " + f1(q[1])).join("L");
    path(d, { stroke: C.arrow, width: 4, dash: o.dash });
    head(pts[pts.length - 1], pts[pts.length - 2]);
    if (o.both) head(pts[0], pts[1]);
  };
  const floor = (FL, x0 = 24, x1 = W - 24) => line([x0, FL + 5], [x1, FL + 5], 4, C.floor);

  // --- equipment ---
  const eq = {
    // Barbell seen end-on: plate disc at point c.
    plate: (c, r = 31) => { circle(c, r, { fill: C.eq2, stroke: C.eq3, width: 4 }); circle(c, 6, { fill: C.eq }); },
    // Dumbbell seen end-on (in hand): small hex-ish disc.
    dumbbellEnd: (c, r = 11) => { circle(c, r, { fill: C.eq2, stroke: C.eq, width: 4 }); },
    // Dumbbell seen from the side, centred at c, along angle a.
    dumbbell: (c, a = 90, len = 34) => {
      const v = dv(a), p0 = mv(c, v, -len / 2), p1 = mv(c, v, len / 2);
      line(p0, p1, 5, C.eq);
      line(mv(p0, v, 2), mv(p0, v, 9), 16, C.eq, { cap: "butt" });
      line(mv(p1, v, -9), mv(p1, v, -2), 16, C.eq, { cap: "butt" });
    },
    kettlebell: (handle, r = 14) => {
      const c = [handle[0], handle[1] + r + 8];
      path(`M${f1(handle[0] - 9)} ${f1(c[1] - r + 2)}Q${f1(handle[0])} ${f1(handle[1] - 10)} ${f1(handle[0] + 9)} ${f1(c[1] - r + 2)}`, { stroke: C.eq, width: 5 });
      circle(c, r, { fill: C.eq2, stroke: C.eq, width: 4 });
    },
    bar: (a, b) => line(a, b, 6, C.eq),
    bench: (x, y, w, h = 16, legs = true) => {
      if (legs) { line([x + 14, y + h], [x + 14, y + h + 30], 6, C.eq3); line([x + w - 14, y + h], [x + w - 14, y + h + 30], 6, C.eq3); }
      rect(x, y, w, h, { r: 6, fill: C.eq2, stroke: C.eq3, width: 3 });
    },
    box: (x, y, w, h) => rect(x, y, w, h, { r: 6, fill: C.eq2, stroke: C.eq3, width: 3 }),
    ball: (c, r = 18) => { circle(c, r, { fill: C.eq2, stroke: C.eq, width: 4 }); path(`M${f1(c[0] - r + 3)} ${f1(c[1])}Q${f1(c[0])} ${f1(c[1] - r * 0.5)} ${f1(c[0] + r - 3)} ${f1(c[1])}`, { stroke: C.eq, width: 2.5 }); },
    // Cable or band from anchor to hand.
    cable: (a, b, band = false) => line(a, b, band ? 5 : 2.5, band ? C.m2 : C.cable, band ? { opacity: 0.9 } : {}),
    pulley: (c) => { circle(c, 7, { fill: C.eq2, stroke: C.eq, width: 3 }); },
    tower: (x, y0, y1, w = 16) => rect(x - w / 2, y0, w, y1 - y0, { r: 4, fill: C.eq2, stroke: C.eq3, width: 3 }),
    pullupBar: (a, b) => line(a, b, 7, C.eq),
    handle: (c, a = 0) => line(add(c, a, -8), add(c, a, 8), 6, C.eq),
  };

  const svg = () =>
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${W} ${H}" width="${W}" height="${H}">` +
    `<rect width="${W}" height="${H}" fill="${C.bg}"/>` + out.join("") + `</svg>\n`;

  const R = { S, L, Wd, C, W, H, dv, ang, add, mv, lerp, ik, joints, solve, fig, arrow, head, floor, line, path, poly, circle, rect, eq, svg, muscles: null };
  return R;
}
