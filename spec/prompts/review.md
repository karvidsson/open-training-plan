# Progress review

The app appends the user's current plan as JSON.

```
Revise my Open Training Plan (rules: https://github.com/opentraining/open-training-plan/blob/main/spec/AI-GUIDE.md).
Here is my recent training log: {log_summary}. Review my progress and adjust weights, volume or exercises where it helps.
Return the whole revised plan as one JSON code block: same id, version + 1, based_on set, and a changes list with a reason for each change.

My current plan:
{current_plan_json}
```
