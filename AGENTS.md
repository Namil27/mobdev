# Repository Guidelines

## Project Structure & Module Organization

This is an Android/Kotlin repository for mobile development labs. Each lab is expected to live in its own branch, for example `lab-4`.

- `app/` contains the Android application module.
- `app/src/main/java/io/github/mobdev/` contains Kotlin source code.
- `app/src/main/java/io/github/mobdev/ui/` contains Jetpack Compose UI.
- `app/src/main/java/io/github/mobdev/network/` contains network API code.
- `app/src/main/java/io/github/mobdev/data/` contains data models.
- `app/src/main/res/` contains resources such as strings, themes, icons, and XML config.
- `app/src/test/` contains JVM unit tests.
- `app/src/androidTest/` contains Android instrumentation tests.
- `Lab.md`, `lab4.md`, and `api.md` describe lab requirements and API notes.

## Build, Test, and Development Commands

Use the Gradle wrapper from the repository root:

```bash
./gradlew build
```

Builds debug and release variants, runs tests, and executes lint checks.

```bash
./gradlew test
```

Runs local JVM unit tests.

```bash
./gradlew connectedAndroidTest
```

Runs instrumentation tests on a connected emulator or device.

```bash
./gradlew assembleDebug
```

Creates a debug APK at `app/build/outputs/apk/debug/`.

If `java` is not in `PATH`, set `JAVA_HOME`, for example:

```bash
JAVA_HOME=/opt/android-studio/jbr ./gradlew build
```

## Coding Style & Naming Conventions

Use Kotlin with 4-space indentation and idiomatic Android style. Keep state immutable where practical, especially for Compose UI state. Prefer small, focused functions over large mixed-responsibility blocks.

Use `PascalCase` for classes and composables, `camelCase` for functions and properties, and `UPPER_SNAKE_CASE` only for true constants. Resource names should be lowercase with underscores, such as `app_name` or `empty_messages`.

Put user-facing strings in `app/src/main/res/values/strings.xml`; avoid hardcoded UI text in Kotlin.

## Testing Guidelines

The project uses JUnit for local tests and AndroidX test/Espresso for instrumentation tests. Place fast logic tests in `app/src/test/java/` and device/UI tests in `app/src/androidTest/java/`.

Name tests after the behavior under test, for example `sendMessage_offline_showsError`. Run `./gradlew test` before submitting changes. Run `./gradlew build` when changing UI, resources, manifests, or Gradle files.

## Commit & Pull Request Guidelines

Existing commit messages are short and task-oriented, for example `lab3 done` and `lab done`. Keep commits concise and specific, such as `lab4 offline cache`.

Pull requests should include a short description of the lab/task, main changes, and verification performed. For UI-visible changes, include screenshots or a short note describing tested orientation and offline/online behavior.

## Security & Configuration Tips

Do not commit personal credentials, tokens, emulator artifacts, or local IDE files. API credentials used during testing should stay on the device or in local configuration, not in source code.
