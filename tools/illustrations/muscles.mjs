// Where each catalogue muscle is painted on the figure. seg: torso, ua (upper arm), fa (forearm),
// th (thigh), sh (shin); t: span along the segment from its root; side: front/back of the segment
// (in side view); w: stroke width as a share of the segment width.
export const MUSCLE_MAP = {
  chest:         [{ seg: "torso", t: [0.6, 0.9], side: "front" }],
  abs:           [{ seg: "torso", t: [0.12, 0.52], side: "front" }],
  deep_core:     [{ seg: "torso", t: [0.15, 0.5], w: 0.35 }],
  obliques:      [{ seg: "torso", t: [0.18, 0.55], w: 0.4 }],
  serratus:      [{ seg: "torso", t: [0.5, 0.68], side: "front", w: 0.4 }],
  lower_back:    [{ seg: "torso", t: [0.06, 0.42], side: "back", w: 0.4 }],
  lats:          [{ seg: "torso", t: [0.38, 0.82], side: "back", w: 0.55 }],
  upper_back:    [{ seg: "torso", t: [0.7, 0.95], side: "back", w: 0.55 }],
  traps:         [{ seg: "torso", t: [0.88, 1.0], side: "back", w: 0.5 }, { seg: "neck", t: [0, 0.8], w: 0.8 }],
  neck:          [{ seg: "neck", t: [0, 1], w: 0.8 }],
  front_delts:   [{ seg: "ua", t: [0, 0.25], side: "front", w: 0.7 }],
  side_delts:    [{ seg: "ua", t: [0, 0.28], w: 0.7 }],
  rear_delts:    [{ seg: "ua", t: [0, 0.25], side: "back", w: 0.7 }],
  rotator_cuff:  [{ seg: "ua", t: [0, 0.18], w: 0.45 }],
  biceps:        [{ seg: "ua", t: [0.28, 0.85], side: "front" }],
  triceps:       [{ seg: "ua", t: [0.28, 0.88], side: "back" }],
  forearms:      [{ seg: "fa", t: [0.1, 0.75], w: 0.6 }],
  glutes:        [{ seg: "th", t: [0, 0.3], side: "back", w: 0.6 }],
  hip_flexors:   [{ seg: "th", t: [0, 0.3], side: "front", w: 0.55 }],
  hip_abductors: [{ seg: "th", t: [0, 0.22], w: 0.5 }],
  adductors:     [{ seg: "th", t: [0.3, 0.8], w: 0.35 }],
  quads:         [{ seg: "th", t: [0.25, 0.88], side: "front" }],
  hamstrings:    [{ seg: "th", t: [0.25, 0.88], side: "back" }],
  calves:        [{ seg: "sh", t: [0.12, 0.55], side: "back", w: 0.6 }],
  tibialis:      [{ seg: "sh", t: [0.12, 0.7], side: "front", w: 0.45 }],
};

// Overlays for an entry's muscles: primary is level 1, secondary level 2. Secondary first so
// primary paints on top. `mirror` also paints the legs and arms on the far side (front view).
export function overlays(muscles, { mirror = false } = {}) {
  const res = [];
  const push = (names, level) => (names || []).forEach((name) => (MUSCLE_MAP[name] || []).forEach((m) => {
    res.push({ name, level, ...m });
    if (mirror && ["th", "sh", "ua", "fa"].includes(m.seg)) res.push({ name, level, ...m, seg: m.seg + "f" });
  }));
  push(muscles?.secondary, 2);
  push(muscles?.primary, 1);
  return res;
}
