# Travel

The app appends the user's current plan as JSON.

```
Revise my Open Training Plan (rules: https://github.com/opentraining/open-training-plan/blob/main/spec/AI-GUIDE.md).
I am travelling for {duration} with only {equipment}. Give me a temporary version of the plan.
Return the whole revised plan as one JSON code block: same id, version + 1, based_on set, and a changes list with a reason for each change.

My current plan:
{current_plan_json}
```
