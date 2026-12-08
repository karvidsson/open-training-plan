# Open Training for Android

The reference app for the [Open Training Plan](../README.md) format: build a plan with any AI, import it, train, track progress. Fully local: no account, no server, no analytics. Videos and searches open in the YouTube app or your browser.

## Privacy and network

Your profile, plans and training history never leave the phone except inside text you copy or share yourself.

There are two builds:

- **direct** (the APK on [GitHub Releases](https://github.com/opentraining/open-training-plan/releases)) goes online for one thing only: checking GitHub for a newer release, at most once a day, and downloading it when you tap install. The request is a plain `GET` of this repository's latest-release JSON and carries nothing about you. Turn it off with the "Check GitHub for updates" switch in Profile; with it off, the app makes no network requests at all. This build has the `INTERNET` and `REQUEST_INSTALL_PACKAGES` permissions for that.
- **play** (for the Play Store) has no updater code and no `INTERNET` permission.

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
- **Updates (direct build).** Checks this repository's latest GitHub release, compares its `vX.Y.Z` tag with the installed version, downloads the `.apk`, refuses it unless its SHA-256 matches the release's `SHA256SUMS`, and hands it to Android's installer, where you tap Update. A card on Today says when an update is waiting; Profile has the switch, the current version and "Check for updates now".

The protocol files (`spec/prompts`, `spec/examples`, `spec/catalogue`, `spec/schema`) are packaged straight from `../spec`, so the app and the published spec stay the same.

## Not in this version

Health Connect export, editing plans by hand in the app, adding your own video links and moments, sharing a YouTube video into an exercise, a rest-timer notification while the app is in the background, plate calculator, and Wear OS.

## Build

Needs JDK 17 or newer and the Android SDK (platform 36).

```sh
cd android
echo "sdk.dir=/path/to/android/sdk" > local.properties   # or set ANDROID_HOME
./gradlew assembleDirectDebug testDirectDebugUnitTest testPlayDebugUnitTest
adb install -r app/build/outputs/apk/direct/debug/app-direct-debug.apk
```

Release builds are signed from the environment; no keystore lives in this repository:

```sh
OT_KEYSTORE=/path/to/release.keystore OT_KEYSTORE_PASSWORD=... OT_KEY_ALIAS=... ./gradlew assembleDirectRelease assemblePlayRelease
```

To publish a direct release, `scripts/release.sh 0.1.2 "What changed"` sets the version (`version.properties`; versionCode is `major*10000 + minor*100 + patch`), runs the tests, builds and signs `directRelease`, writes `open-training-0.1.2.apk` and `SHA256SUMS`, commits the version, and creates the `v0.1.2` GitHub release with both files. It reads the signing variables from `~/.config/opentraining/release.env` (or `OT_ENV_FILE`). Every release must use the same key, or installed copies cannot update.

## Layout

| Path | What |
|---|---|
| `app/src/main/java/app/opentraining/otp/` | OTP model, parser and validator, catalogue matching, prompts, plan diff, YouTube links |
| `app/src/main/java/app/opentraining/training/` | Progression rules and the workout in progress |
| `app/src/main/java/app/opentraining/data/` | Room database, profile, backup |
| `app/src/main/java/app/opentraining/ui/` | Compose screens |
| `app/src/direct/` | The GitHub Releases updater and its permissions |
| `app/src/play/` | No-op stand-ins for the updater |
| `scripts/release.sh` | Build, sign and publish a direct release |
| `app/src/test/`, `app/src/testDirect/` | Unit tests: every example in `spec/examples` imports, malformed plans give clear errors, progression rules, update version checks, release parsing and SHA-256 |

Kotlin, Jetpack Compose (Material 3), Room, kotlinx.serialization. minSdk 26, targetSdk 36.
