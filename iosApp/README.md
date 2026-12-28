# iOS host

The iOS workflow builds the Apple silicon simulator with JDK 17, Gradle 8.13, Xcode and XcodeGen. It links ComposeApp.framework, copies the two fonts and OFL notices into the bundle, generates the project and builds without code signing. See .github/workflows/ios-build.yml for the exact commands.

Open and Save use a UIDocumentPicker with sandbox access to the chosen Files provider. UTF-8 only. Same-session saves compare the prior contents under an NSFileCoordinator. After process restart the app requests a new destination if it no longer has the provider URL. Recovery uses application preferences, unsuitable for large workspaces. Device and iCloud-provider testing is still needed.

A device distribution requires an iosArm64 framework, a matching device target in Xcode and the original Apple signing team and provisioning. The simulator artifact cannot be installed on an iPhone.
