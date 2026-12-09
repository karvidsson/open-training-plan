# Build a plan

The app fills in the {braces} from the user's profile, then the user copies this into any AI assistant.

```
Write me a training plan in Open Training Plan 1.0 format.
Rules: https://github.com/opentraining/open-training-plan/blob/main/spec/AI-GUIDE.md
Schema: https://github.com/opentraining/open-training-plan/blob/main/spec/schema/otp-v1.schema.json
Exercise library (use an id when your exercise is in it, so the app can show how to do it; anything else is fine as custom:<slug>): https://github.com/opentraining/open-training-plan/blob/main/spec/catalogue/exercises.json

About me:
- Age: {age}
- Gender: {gender}
- Height: {height}
- Weight: {weight} {units}
- Goal: {goal}
- Days per week: {days_per_week}
- Equipment: {equipment}
- Injuries or limits: {injuries}
- Known working weights: {known_weights}
- Video to build from (optional): {video_url}

Reply with one JSON code block containing the plan. Use null for any weight you do not know.
```
