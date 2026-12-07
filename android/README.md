# Open Training for Android

The reference app for the [Open Training Plan](../README.md) format: build a plan with any AI, import it, train, track progress. Fully local: no account, no server, and no `INTERNET` permission. Videos and searches open in the YouTube app or your browser.

## What it does

- **About you.** Age, gender, height, weight, units (kg/cm or lb/in), your goal in your own words, and optionally days per week, equipment and injuries. Stored only on the phone.
- **Build with AI.** Fills `spec/prompts/build.md` with your profile and recent working weights. Every field can be switched off, and the screen shows exactly what is copied. Copy or share it into ChatGPT, Claude, Gemini or any other assistant. An optional YouTube link asks the AI to build the plan from a video (works best with Gemini).
- **Import.** Share the AI's reply to Open Training, or copy it and tap Paste. The app finds the JSON block, checks it against OTP 1.0, and shows a preview: exercises that need a starting weight, names that don't match the exercise list, and for a revision (same `id`, newer `version`) the AI's `changes` with their reasons next to the app's own diff. Nothing is saved until you tap Save. An invalid plan gets a ready-made fix prompt to paste back into the AI.
- **Adjust with AI.** Follow-up prompts for an injury, a new goal, too easy, fewer days, travel, or a review of recent training. Each carries the current plan with today's working weights.
- **Today.** The session the weekly schedule says is next, with each exercise's target, and the week at a glance.
- **Workout.** Warm-up and cool-down checklists with countdowns for timed items. One circle per set: tap when done, tap again to count reps down, hold to edit reps and weight. Tap the target to change today's weight. A rest timer starts after each set and vibrates at zero. Weights the plan leaves `null` are asked for before the first set. The play icon opens the exercise video at its `start_s`; holding it lists the labelled `moments`. Exercises without a video get a search instead.
- **Progression.** When you finish, each exercise's rule sets the next target: `linear` adds weight when every set hits target reps and deloads after the set number of missed sessions; `double` climbs the rep range, then adds weight. The app says what changed ("Trap Bar Deadlift: 80 -> 82.5 kg next time") and you can undo it.
- **Progress and history.** Per exercise, across every session it appears in: working weight, best set, estimated 1RM, a chart of the heaviest set per session, and recent sessions. Every finished session is stored as it was done.
- **Your data.** Copy recent training as text for your AI, share the plan as OTP JSON, and export or restore a full backup file.
- **Try an example.** The two plans in `spec/examples/` ship with the app.

The protocol files (`spec/prompts`, `spec/examples`, `spec/catalogue`, `spec/schema`) are packaged straight from `../spec`, so the app and the published spec stay the same.

## Not in this version

Health Connect export, editing plans by hand in the app, adding your own video links and moments, sharing a YouTube video into an exercise, a rest-timer notification while the app is in the background, plate calculator, and Wear OS.

## Build

Needs JDK 17 or newer and the Android SDK (platform 36).

```sh
cd android
echo "sdk.dir=/path/to/android/sdk" > local.properties   # or set ANDROID_HOME
./gradlew assembleDebug testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release builds are signed from the environment; no keystore lives in this repository:

```sh
OT_KEYSTORE=/path/to/release.jks OT_KEYSTORE_PASSWORD=... ./gradlew assembleRelease
```

## Layout

| Path | What |
|---|---|
| `app/src/main/java/app/opentraining/otp/` | OTP model, parser and validator, catalogue matching, prompts, plan diff, YouTube links |
| `app/src/main/java/app/opentraining/training/` | Progression rules and the workout in progress |
| `app/src/main/java/app/opentraining/data/` | Room database, profile, backup |
| `app/src/main/java/app/opentraining/ui/` | Compose screens |
| `app/src/test/` | Unit tests: every example in `spec/examples` imports, malformed plans give clear errors, progression rules |

Kotlin, Jetpack Compose (Material 3), Room, kotlinx.serialization. minSdk 26, targetSdk 36.
