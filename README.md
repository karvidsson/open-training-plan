# Open Training Plan (OTP)

An open format for training plans that any AI assistant can write and any app can import.

Ask ChatGPT, Claude, Gemini or any other assistant for a plan, paste the result into an OTP app, train, and track progress. When your goal changes or you get injured, a follow-up prompt asks the AI for a revised plan that keeps the same id, raises the version and says what changed and why.

## What is in this repo

| Path | What |
|---|---|
| `spec/schema/otp-v1.schema.json` | JSON Schema for OTP 1.0 |
| `spec/AI-GUIDE.md` | Rules an AI follows to write a valid, safe plan |
| `spec/catalogue/exercises.json` | Stable exercise ids |
| `spec/prompts/` | Copy-paste prompts: build a plan, injury, new goal, too easy, too hard, fewer days, travel, review |
| `spec/examples/` | A plan, its injury revision, and a band plan with cable-or-band choices |
| `android/` | Open Training, the reference Android app (Kotlin, Compose, fully local) |

## A plan in one glance

```json
{
  "otp": "1.0",
  "plan": {
    "id": "example-golf-power", "version": 1, "name": "Golf power", "units": "kg",
    "schedule": ["A", "rest", "B", "rest", "A", "rest", "rest"],
    "sessions": [{
      "key": "A", "name": "Power",
      "warmup": [{ "name": "Rowing Machine", "duration_s": 300 }],
      "exercises": [{
        "exercise_id": "deadlift.trap_bar", "name": "Trap Bar Deadlift",
        "sets": 3, "reps": 8, "weight": null, "rest_s": 180,
        "progression": { "type": "linear", "add": 2.5 },
        "video": { "url": "https://www.youtube.com/watch?v=35xDJPzWM9E", "start_s": 274 }
      }]
    }]
  }
}
```

Full examples: [`spec/examples/`](spec/examples/).

## Principles

- **Plain JSON, no server.** A plan moves by copy and paste or share. Apps keep data on the device.
- **Never guess weight.** Unknown weight is `null`; the app asks on the first session.
- **Load types.** An exercise may say how it is loaded: `"load": "free"` (plates, dumbbells), `"stack"` (cable or machine), `"bodyweight"` or `"band"`. Bands have a level (`"band": "medium"`), never a weight; apps map levels onto the user's own band colours. `"load_options": ["stack", "band"]` lets the user pick, e.g. for a Pallof press. All optional: apps infer the load when it is missing.
- **Revisions explain themselves.** Every revision lists its `changes` with a reason.
- **Safety first.** Pain, injury or medical conditions mean conservative changes and a recommendation to see a professional.

## Validate a plan

```sh
pip install check-jsonschema
check-jsonschema --schemafile spec/schema/otp-v1.schema.json my-plan.json
```

## Status

Draft 1.0. Feedback and catalogue additions welcome via issues and pull requests.

## License

MIT
