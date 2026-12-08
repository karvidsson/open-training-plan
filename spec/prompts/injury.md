# Injury

The app appends the user's current plan as JSON.

```
Revise my Open Training Plan (rules: https://github.com/opentraining/open-training-plan/blob/main/spec/AI-GUIDE.md).
I have an injury: {injury_description}. Remove or replace anything that loads it, keep training everything else. Remind me to get it assessed.
Return the whole revised plan as one JSON code block: same id, version + 1, based_on set, and a changes list with a reason for each change.

My current plan:
{current_plan_json}
```
