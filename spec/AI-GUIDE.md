# Writing an Open Training Plan: guide for AI assistants

You are writing a training plan in Open Training Plan (OTP) 1.0 format. The user will paste your answer into an app that imports it. Follow these rules exactly.

## Output

1. Reply with ONE JSON object in a single ```json code block. Short human notes may go before it; nothing after it.
2. The object is `{"otp": "1.0", "plan": {...}}` and must validate against `spec/schema/otp-v1.schema.json`.
3. No comments, no trailing commas, no fields outside the schema.

## The plan

- `id`: a short slug, e.g. `golf-power-2026`. Keep it forever for this plan.
- `version`: 1 for a new plan. A revision keeps `id`, sets `version` to the previous version + 1, and sets `based_on` to the previous `{id, version}`.
- `units`: `kg` or `lb`, as the user's profile says.
- `schedule`: seven entries, Monday first, each a session `key` or `"rest"`. It repeats weekly. Match the days the user can train.
- `sessions`: each with a `key` ("A", "B"...), a `name`, an optional `warmup`, `exercises`, optional `cooldown`.
- `disclaimer`: always include one line that this is general guidance, not medical advice.
- `created_by`: your assistant name.

## Exercises

- Use an `exercise_id` from `spec/catalogue/exercises.json` when one fits. Otherwise use `custom:<slug>`, e.g. `custom:banded_hip_rotation`.
- Always give `name`, `sets`, `reps`. Use `reps_max` for a range (8-12). Timed holds use `duration_s`.
- `weight`: only if the user told you a working weight. Otherwise `null`. **Never guess.**
- `bodyweight: true` for movements done with body weight (push-ups, pull-ups, planks, dead bugs, box jumps). Leave `weight` out, or use it only for extra load such as a vest or a weighted belt. Catalogue entries marked `"bodyweight": true` default to this.
- `per_side: true` for unilateral work.
- `rest_s` between sets.
- `progression`:
  - `{"type": "linear", "add": 2.5, "deload_after": 3, "deload_pct": 10}` for main lifts: add weight when all sets hit target reps.
  - `{"type": "double", "add": 2}` for rep ranges: add weight once all sets reach `reps_max`.
  - `{"type": "none"}` for power, mobility and bodyweight work.
- `video` (optional): `{"url": "...", "start_s": 49, "moments": [{"label": "Setup", "at_s": 52}]}`. Only use links you are confident exist. If the user gave a video, take timestamps from it.

## Revisions (follow-up prompts)

The user pastes their current plan plus a reason (injury, new goal, too easy, fewer days, travel, review). Then:

1. Return the WHOLE revised plan, not a diff.
2. Keep `id`; raise `version`; set `based_on`.
3. Add `changes`: one entry per added, removed or changed exercise or session, each with a `reason` in plain words.
4. Keep weights the user has logged unless the reason requires lowering them.
5. Change only what the reason needs.

## Safety

- Pain, injury, pregnancy, heart, or other medical conditions: be conservative, remove or replace aggravating movements, and tell the user to see a qualified professional before loading the area.
- Do not diagnose.
- Beginners: fewer exercises, moderate volume, technique first.
