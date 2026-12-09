#!/usr/bin/env python3
"""Rewrites spec/catalogue/exercises.json in the house style: one key per line, short arrays inline."""
import json, pathlib
p = pathlib.Path(__file__).resolve().parent.parent / "spec/catalogue/exercises.json"
d = json.loads(p.read_text())
def val(v):
    if isinstance(v, dict):
        return "{" + ", ".join(f"{json.dumps(k)}: {json.dumps(x, ensure_ascii=False)}" for k, x in v.items()) + "}"
    return json.dumps(v, ensure_ascii=False)
lines = ["{", f'  "catalogue": {json.dumps(d["catalogue"])},', f'  "note": {json.dumps(d["note"], ensure_ascii=False)},', '  "exercises": [']
ents = []
for e in d["exercises"]:
    ents.append("    {\n" + ",\n".join(f"      {json.dumps(k)}: {val(v)}" for k, v in e.items()) + "\n    }")
lines.append(",\n".join(ents)); lines += ["  ]", "}"]
p.write_text("\n".join(lines) + "\n")
json.loads(p.read_text())
