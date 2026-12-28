# CodePad implementation and validation scope

| Milestone | Available on this branch | Boundaries |
|---|---|---|
| 0.4 | Session recovery, changed-file detection, backup rotation on Android and desktop, production signer verification | Android document providers may lack atomic writes. Reopen local history after any failed write. |
| 0.5 | Responsive Persian and English workbench, focus, split desktop editor, keyboard shortcuts, command search, on-screen symbols, day/night and custom colors | Tab move commands, vertical swipe close and desktop file drop. Touch and accessibility checks are still needed. |
| 0.6 | Project navigation, text search, rename, copy, move, delete, favorites and starter files | Search stops at 2,000 entries or 200 hits. Android transfers and normal file opens are limited to 8 MiB. ZIP extraction is bounded and may leave a partial Android folder on failure. |
| 0.7 | Dictionary and document-word completions, bracket diagnostics, function list, bookmarks, snippets, JSON formatting, indentation, line comparisons, folding preview | Lightweight lexical rules. Not a complete language server. Always inspect formatting previews. |
| 0.8 | Live Markdown heading/list and JSON views, Android static web preview, desktop browser snapshot and external compilers | No mobile compiler runtime. Browser snapshot is for self-contained content. JavaScript is a separate opt-in. |
| 0.9 | Desktop Git, one-shot console, WebDAV fetch and create, explicit local or HTTPS AI requests | Use installed Git credentials for GitHub or GitLab. Drive and OneDrive require a mounted folder or system provider. No native cloud sign-in or automatic sync. |
| 0.9.5 | Workspace import/export, pinch zoom, headless desktop UI checks and a preview upgrade workflow | No production migration is claimed. |
| 1.0 RC | Local signing tool, bounded text macros, apply one edit to selected ranges, desktop native file drops, SFTP and anonymous FTP download, optional original-file autosave | SFTP needs the host in known_hosts, an installed OpenSSH client and configured key. FTP is for public files. No persistent interactive terminal. |

## 1.0.0, build 14

This release adds one editable fold, interactive desktop stdin/stdout, single-file compiler checks, HTTPS WebDAV synchronization on desktop and Android, named rclone cloud backups, supported-device Android JavaScript execution, and a pinned Android release identity. The old previews and legacy debug keys are outside the new signing chain.

## Further device and service validation

Verify a production-signed upgrade with test data on physical Android hardware, DMG upgrades, iOS device signing, large documents, mixed RTL and code input, live provider logins and touch interactions. Validate retained files before uninstalling any legacy build. Track test results separately from package builds.
