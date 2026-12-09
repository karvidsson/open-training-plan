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

- You choose the training. Write whatever programme fits the user, with any exercises you think are right; the exercise library is not a limit.
- The library (`spec/catalogue/exercises.json`) is for the app experience. When an exercise you chose is in it, use its `exercise_id`: the app then shows an illustration of how to do it, coaching cues, the muscles worked, and knows how it is loaded. When it is not in the library, use `custom:<slug>`, e.g. `custom:banded_hip_rotation`; it works the same, just without the extras.
- Each library entry also describes the exercise, which you may use when it helps:
  - `equipment`: the ways to load it; any one is enough (`bodyweight` needs nothing). `needs`: props such as a bench, box or pull-up bar.
  - `pattern`: the movement (squat, hinge, lunge, push.horizontal, pull.vertical, core.anti_rotation...), handy for swapping like for like.
  - `muscles.primary` / `muscles.secondary`: what it trains.
  - `benefits`: what it is good for (strength, hypertrophy, power, core_strength, stability, balance, mobility, conditioning, injury_prevention...).
  - `level`: beginner, intermediate or advanced.
  - `unilateral: true`: set `per_side: true` in the plan.
- Always give `name`, `sets`, `reps`. Use `reps_max` for a range (8-12). Timed holds use `duration_s`.
- `weight`: only if the user told you a working weight. Otherwise `null`. **Never guess.**
- `bodyweight: true` for movements done with body weight (push-ups, pull-ups, planks, dead bugs, box jumps). Leave `weight` out, or use it only for extra load such as a vest or a weighted belt. Catalogue entries marked `"bodyweight": true` default to this.
- `load` (optional): how the exercise is loaded. Apps work it out from the name and catalogue when you leave it out, so set it when the equipment matters or is not obvious from the name.
  - `"free"`: barbell, dumbbell, kettlebell, plates. `weight` is the load.
  - `"stack"`: cable or machine with a pin-selected stack. `weight` is the stack setting; apps move it in the stack's steps.
  - `"bodyweight"`: same as `bodyweight: true`. `weight` is only extra load (vest, belt).
  - `"band"`: resistance band. **No `weight`.** Give `band`: `"light"`, `"medium"`, `"heavy"` or `"x-heavy"`. You never know the user's band colours; the app maps the level onto their own bands, and progresses to the next heavier band.
- `load_options` (optional): when the exercise works just as well another way, list the ways, e.g. a Pallof press on a cable or with a band: `["stack", "band"]`. The user switches in the app and each way keeps its own target. Without `load`, the first entry is the default; with `load`, `load` must be one of them. Catalogue entries carry a `load` and, where it fits, `load_options`.
- Keep `load`, `load_options` and `band` as they are in a revision unless the reason requires a change (e.g. travel with bands only).
- `per_side: true` for unilateral work.
- `rest_s` between sets.
- `progression`:
  - `{"type": "linear", "add": 2.5, "deload_after": 3, "deload_pct": 10}` for main lifts: add weight when all sets hit target reps.
  - `{"type": "double", "add": 2}` for rep ranges: add weight once all sets reach `reps_max`.
  - `{"type": "none"}` for power, mobility and bodyweight work.
  - Band exercises: `linear` or `double` with `"add": 1`. Apps move one band heavier instead of adding weight.

Two examples of `load`:

```json
{"exercise_id": "band.pull_apart", "name": "Band Pull-Apart", "sets": 3, "reps": 15, "reps_max": 20,
 "load": "band", "band": "light", "progression": {"type": "double", "add": 1}}
```

```json
{"exercise_id": "pallof_press", "name": "Pallof Press", "sets": 3, "reps": 10, "per_side": true,
 "load_options": ["stack", "band"], "weight": null, "band": "medium", "progression": {"type": "double", "add": 1}}
```

The second one is done on a cable by default (weight unknown, the app asks); if the user switches to a band, they start on their medium band.
- `video` (optional): `{"url": "...", "start_s": 49, "moments": [{"label": "Setup", "at_s": 52}]}`. Only use links you are confident exist. If the user gave a video, take timestamps from it.

## Revisions (follow-up prompts)

The user pastes their current plan plus a reason (injury, new goal, too easy, fewer days, travel, review). Then:

1. Return the WHOLE revised plan, not a diff.
2. Keep `id`; raise `version`; set `based_on`.
3. Add `changes`: one entry per added, removed or changed exercise or session, each with a `reason` in plain words.
4. Keep weights and bands the user has logged unless the reason requires lowering them.
5. Change only what the reason needs.

## Safety

- Pain, injury, pregnancy, heart, or other medical conditions: be conservative, remove or replace aggravating movements, and tell the user to see a qualified professional before loading the area.
- Do not diagnose.
- Beginners: fewer exercises, moderate volume, technique first.
