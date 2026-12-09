#!/usr/bin/env node
// Renders spec/illustrations/<id>.svg for every catalogue entry that has a pose in poses/*.mjs.
//   node tools/illustrations/build.mjs [--only id,id] [--png DIR] [--sheet FILE.png] [--catalogue FILE]
// Muscles come from the catalogue entry (primary = accent, secondary = light accent).
import fs from "node:fs";
import path from "node:path";
import { execFileSync } from "node:child_process";
import { fileURLToPath, pathToFileURL } from "node:url";
import { rig } from "./rig.mjs";
import { overlays } from "./muscles.mjs";

const here = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(here, "../..");
const args = process.argv.slice(2);
const opt = (k) => { const i = args.indexOf(k); return i >= 0 ? args[i + 1] : null; };

const catFile = opt("--catalogue") || path.join(root, "spec/catalogue/exercises.json");
const raw = JSON.parse(fs.readFileSync(catFile, "utf8"));
const cat = Array.isArray(raw) ? { exercises: raw } : raw;
const byId = Object.fromEntries(cat.exercises.map((e) => [e.id, e]));

const poses = {};
for (const f of fs.readdirSync(path.join(here, "poses")).filter((f) => f.endsWith(".mjs")).sort()) {
  const mod = await import(pathToFileURL(path.join(here, "poses", f)));
  for (const [id, p] of Object.entries(mod.default)) {
    if (poses[id]) throw new Error(`pose ${id} defined twice (${f})`);
    poses[id] = { ...p, file: f };
  }
}

const only = opt("--only")?.split(",");
const outDir = path.join(root, "spec/illustrations");
fs.mkdirSync(outDir, { recursive: true });
const pngDir = opt("--png");
if (pngDir) fs.mkdirSync(pngDir, { recursive: true });

const done = [], missingEntry = [];
for (const [id, p] of Object.entries(poses)) {
  if (only && !only.includes(id)) continue;
  const entry = byId[id];
  if (!entry && !p.muscles) { missingEntry.push(id); continue; }
  const R = rig(p.W || 664, p.H || 332);
  R.muscles = overlays(entry?.muscles || p.muscles, { mirror: p.view === "front" });
  p.draw(R);
  const file = path.join(outDir, id + ".svg");
  fs.writeFileSync(file, R.svg());
  done.push({ id, name: entry?.name || id, file });
  if (pngDir) execFileSync("qlmanage", ["-t", "-s", "1328", "-o", pngDir, file], { stdio: "ignore" });
}

const sheet = opt("--sheet");
if (sheet && done.length) {
  const html = `<html><body style="margin:0;background:#0E0F11;font:600 15px system-ui;color:#F3F4F6;display:flex;flex-wrap:wrap;gap:16px;padding:16px;width:${3 * 664 + 4 * 16}px">` +
    done.map((d) => `<div style="background:#17191C;border-radius:16px;overflow:hidden;width:664px"><img src="${pathToFileURL(d.file)}" width="664" height="332"><div style="padding:10px 16px 14px">${d.name}<div style="font:400 12px ui-monospace;color:#9AA1AB;margin-top:4px">${d.id}</div></div></div>`).join("") + `</body></html>`;
  const htmlFile = sheet.replace(/\.png$/, ".html");
  fs.writeFileSync(htmlFile, html);
  const rows = Math.ceil(done.length / 3), h = rows * (332 + 70 + 16) + 16;
  execFileSync("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    ["--headless=new", "--disable-gpu", "--hide-scrollbars", "--allow-file-access-from-files", `--screenshot=${path.resolve(sheet)}`, `--window-size=${3 * 664 + 4 * 16},${h}`, pathToFileURL(htmlFile).href], { stdio: "ignore" });
}

console.log(`rendered ${done.length}` + (missingEntry.length ? `; no catalogue entry for: ${missingEntry.join(", ")}` : ""));
const noPose = cat.exercises.filter((e) => !poses[e.id]).map((e) => e.id);
if (!only && !process.argv.includes("--quiet")) console.log(`catalogue entries without a pose: ${noPose.length}`);
