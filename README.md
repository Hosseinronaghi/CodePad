# CodePad

A Kotlin Multiplatform and Compose editor for Android, desktop and iOS. Release **1.0.0**, build **14**. The first APK with the permanent release certificate starts a new update chain. See the [migration guide](BUILD-GITHUB.md) before installing over any earlier build. The production Android ID remains `com.codepad.editor`. Test APKs install as `com.codepad.editor.preview` under the name **CodePad Preview**.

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

The desktop runner and command console execute trusted input with your local privileges. One-shot commands have a ten-second timeout. The interactive line shell preserves its working directory and environment until stopped or the app exits. It uses standard streams and has no PTY. Stop the shell before leaving a shared computer. Install the relevant interpreter or compiler on PATH. Only run code from projects you trust. No background AI upload is enabled. Choose text and review the endpoint before sending it. A response opens in a new tab for review.

Font licenses are bundled with the app in the composeResources/files directory.


## Editing and services

* Choose **Fold code**, select one brace block, and choose the edit action. A collapsed region keeps all original text. A selection into the hidden content expands it. To change a hidden block, expand it first.
* Android can run small JS files with the installed AndroidX JavaScript sandbox when supported by WebView. The isolate has a five-second evaluation deadline. Web preview remains static. This feature is separate from the desktop runner.
* On desktop, **Type diagnostics** checks a temporary single file with pyright, tsc, javac, clang, clang++ or kotlinc. Install the matching tool on PATH. The tool can report unresolved imports because the project is not copied into the temporary directory.
* **Cloud sync** on desktop and Android connects one new tab to one HTTPS WebDAV UTF-8 resource. The server must issue strong ETags and enforce conditional PUT. Opening or creating a file requires explicit action. Optional 30-second polling only runs while the tab is linked and the application can run. Server-side and local edits pause sync. Save or copy local edits before disconnecting. Open the server version in a separate tab to compare. WebDAV credentials are kept in process memory for the session.
* Desktop can start a browser sign-in with an installed rclone for Google Drive, OneDrive or Dropbox. Approve access only on the provider's page. The separate rclone configuration holds the login. A backup sends the text of all tabs and selected preferences to the chosen account as a new JSON object. Downloads open detached copies. Use the provider's access controls to revoke permission and remove the named rclone configuration if needed. No personal cloud account is used by CI.
* Windows installer version **1.0.14** and macOS package version **1.0.14** reflect the increasing build counter. The iOS artifact targets the ARM64 simulator only.
