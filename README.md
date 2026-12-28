# CodePad

A Kotlin Multiplatform and Compose editor for Android, desktop and iOS. This development branch contains **1.0.0-rc.2**. The production Android ID remains `com.codepad.editor`. Test APKs install as `com.codepad.editor.preview` under the name **CodePad Preview**.

## Start here

Use the project panel to browse files or open a single document. Use the three-dot menu or Ctrl/Cmd P to find commands in English or Persian. Tap the line number to bookmark a line. Tap the status bar to navigate, enter or exit focus mode, or choose the output encoding and line ending. On a phone, swipe a tab upward to request closing it. Modified documents offer Save, Discard and Cancel. A tap on Save updates a bound file. Save As binds the tab to the new destination.

The Settings command switches Persian and English, system/light/dark/graphite/AMOLED/sepia/custom palettes, indentation, extra keys, zoom, wrapping, line numbers and recovery. The recovery interval controls local snapshots. Writing to the original file on idle requires a separate opt-in. The backup command creates **plaintext JSON** with the text of open tabs and a subset of editor preferences. It does not back up a project directory or passwords. Import creates detached copies.

## Build and verification

Install JDK 17, Gradle 8.13 and Android SDK platform 35. This repository uses the system Gradle installation. On Linux without a display run the desktop tests under Xvfb.

```sh
gradle :composeApp:testDebugUnitTest :composeApp:assembleDebug
xvfb-run -a gradle :composeApp:desktopTest
gradle :composeApp:run
```

Build MSI on Windows with `gradle :composeApp:packageMsi` and DMG on macOS with `gradle :composeApp:packageDmg`. See [the iOS host](iosApp/README.md), [release and upgrade guide](BUILD-GITHUB.md) and [implementation scope](ROADMAP.md).

The desktop runner and command console execute trusted input with your local privileges. Commands are one-shot and have a ten-second timeout. Install the relevant interpreter or compiler on PATH. Only run code from projects you trust. No background AI upload is enabled. Choose text and review the endpoint before sending it. A response opens in a new tab for review.

Font licenses are bundled with the app in the composeResources/files directory.
