# Release and upgrade guide

## Build 14 signing identity

The release certificate fingerprint is tracked in [scripts/release.sha256](scripts/release.sha256). Compare the release using Android SDK Build Tools.

```sh
apksigner verify --verbose --print-certs CodePad-1.0.0.apk
aapt dump badging CodePad-1.0.0.apk
```

The expected application ID is `com.codepad.editor`, the version code is 14 and the version name is 1.0.0. The next distributed release must use a version code greater than 14, retain the same application ID, and match the pinned certificate. All debug workflows use disposable keys and must not be used to deliver updates. The release key is managed offline. The signed workflow needs separately provisioned credentials and checks both its configured pin and the checked-in pin.

## Keep signing identities intact

The two legacy Android debug builds, 40967836993 and 40967896174, used different certificates. Identify the **APK actually installed** and compare it with the original keystore on the owner's machine. A certificate fingerprint cannot replace its private key. Do not remove the currently installed app while it holds private drafts. Do not put keystores, passwords or base64 copies into source control, build logs, issues or chat.

* Keep the release application ID at `com.codepad.editor`. The current Android build code is 14. Increase codepad.build in gradle.properties for every new distributed build. Update the displayed release, iOS build and marketing version together. MSI packages use family 7A669EAD-6A23-3CCF-9F92-CBBCA39D3175 and version 1.0.<build> to stay above the previous Windows package 1.0.0.
* Test APKs use a separate ID and an ephemeral runner key. Do not use CI debug artifacts as a chain of permanent updates. The upgrade workflow builds both tested revisions with the same temporary identity on one runner.
* To test a release on the owner’s machine, install Python 3 and add Android SDK build-tools to PATH. Build `gradle :composeApp:assembleRelease`, then run the following command using local paths. Enter passwords only at apksigner prompts.

```sh
python scripts/sign_update.py --unsigned composeApp/build/outputs/apk/release/composeApp-release-unsigned.apk --previous installed.apk --keystore /private/path/codepad.jks --alias YOUR_ALIAS --out CodePad-update.apk
```

The script verifies the old package, higher version code and matching certificate before copying the signed file. It does not install it. Verify the update on an expendable device with representative settings, unsaved drafts and documents. Reopen each file, check Persian text and save an edit. Test cancellation, expired URI grants and external changes.

## If the old private key cannot be located

Keep the old app. Open every recovered or modified tab and use Save As to export it outside the app. Check the exported text in another editor, including empty files and non-UTF encodings. Record preferences manually for legacy versions without a portable backup command. A preview with the separate package ID can coexist. It cannot inherit private settings from the old application. Build 14 has its own permanent certificate. Keep all private key material separate from the repository. Never rotate it as part of routine builds.

## Controlled release

The manual signed workflow runs only on main in the codepad-release environment. Configure CODEPAD_KEYSTORE_BASE64, CODEPAD_STORE_PASSWORD, CODEPAD_KEY_PASSWORD and CODEPAD_KEY_ALIAS as environment secrets and CODEPAD_CERT_SHA256 as an independently checked environment variable. Store an encrypted backup outside GitHub. Missing values or a different signer stop the job. The action only uploads a build artifact. Publishing to stores and GitHub Releases is separate.

Windows and macOS package tests require real upgrade checks, platform signing and notarization as appropriate. Do not label an unsigned preview as a production installer.
