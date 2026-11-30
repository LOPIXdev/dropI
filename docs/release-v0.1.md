# DropI v0.1 release candidate

**Technical regression: PASS. Physical acceptance: HOLD. Final release: HOLD.** SF.4 verifies the release candidate against disposable test data. Cross-device acceptance on the chosen HTTPS origin and signed native distribution are still open.

## Verification record

The S4.3 starting checkout was `main` at `ac7c678`, matching the local `origin/main` reference. The final local checks passed 13 backend tests, 4 web unit tests, TypeScript and the production build, Chromium integration, and both Android debug build tasks. S4.2 previously passed 23 native JVM and 2 SQLite instrumentation tests. [Commands](../README.md#checks) · [Native build commands](../README.md#android-and-wear-os-debug-installation) · [S4.2 detail](s4.2-verification.md)

Caddy 2.11.9 validated the documented routes over loopback TLS with an explicitly trusted test CA. The check covered the static shell and manifest media types, cache headers, private file paths returning 404, secure owner cookies and CSRF, bearer access, persistence after restarting FastAPI, and a delete tombstone. Both debug APK signatures verified with `apksigner`. Public DNS, certificate issuance and the host supervisor still require acceptance. [Proxy setup](runtime.md#deployment-checklist)

| Surface | Verified conditions |
| --- | --- |
| Web and Windows | Windows Chromium with disposable FastAPI and SQLite. Owner login, CRUD, clipboard, 390 px and desktop layouts, offline reload, one-record recovery and same-owner session recovery passed. |
| Android | API 37 phone emulator with a disposable loopback API. Provisioning, Inbox, airplane-mode text, force-stop and reopen, and background delivery after reconnect passed. |
| Wear OS | Earlier round Wear OS 6 emulator (API 36) with disposable provisioning. Offline keyboard capture survived restart and synced after reconnect. The S4.2 APK inspection confirmed standalone metadata. |
| iPhone | Desktop WebKit checked iPhone-sized layout and the web flow. The shell and pending item reopened with the HTTP connection cut. Playwright’s offline reload produced an internal error. Synthetic Shortcut payloads passed the local API. |

## SF.4 verification

SF.4 started on a clean `main` at `35f2e246a61807cdbf9de3f79559fbd5cb651dc8`. The S4.2 and S4.3 records above are historical. The current run used a temporary SQLite database, a disposable Chromium profile, synthetic captures and a fresh Android API 37 emulator for instrumentation.

- Backend `unittest` discovery passed all 13 tests. Web `npm.cmd test` passed 4 tests, `npm.cmd run build` passed TypeScript and the production build, and `npm.cmd run test:browser` passed against the disposable API on loopback port 8021.
- Gradle reran 30 JVM tests (6 core, 5 shared outbox, 14 mobile, 5 Wear). `:native:connectedDebugAndroidTest` passed 3 tests covering SQLite persistence, scope and acknowledgements, and WorkManager manual retry. APKs built at `android/mobile/build/outputs/apk/debug/mobile-debug.apk` and `android/wear/build/outputs/apk/debug/wear-debug.apk`. Both debug signatures verified with `apksigner verify`. Both merged release manifests disallow cleartext, and Wear declares standalone support.
- The targeted Git check found no tracked signing material, credential values, databases or generated release artifacts. `.env.example` contains empty credential fields. The public preview remains limited to synthetic, read-only media kept separate from the private Inbox.

The loopback checks cover authenticated capture and read, unauthenticated `401`, secure-cookie and CSRF rules, SQLite persistence across restart, immutable raw text and reviewed display text, UTC capture and receipt timestamps, Istanbul display, the exact ten-minute boundary, ordering, and capture source and input type. They also cover replay after a lost acknowledgement or edit, conflicts, deletion tombstones, scoped local persistence, and recovery after a network or authentication failure. S4.3 remains the evidence for proxy rules and local trusted TLS. Public DNS, a publicly trusted certificate and external exposure remain unverified.

### Fix register

| Fix | Technical evidence | Physical status |
| --- | --- | --- |
| SF.1, `d83d17c` · FIX-01–03 | **PASS.** Mobile requests the saved speech language. Fake recognizer tests cover continuation, existing edits, stable UUID and capture time, first-final raw text, cancellation and one explicit save. Wear keeps its delegated recognizer. | **HOLD.** The Redmi accepted English, missed Turkish in one attempt and ended one round after about three seconds. Editing preserved the original. The installed recognizer may ignore a language request or end an utterance early. The early stop and post-fix continuation remain unverified on the phone. |
| SF.2, `50b7942` · FIX-04 | **PASS.** An injected dropped Inbox GET recovered after one retry. Tests cover cancellation, persistent failure, authentication and explicit Refresh. | **HOLD.** The Redmi showed a one-off load error over USB ADB reverse. Refresh immediately succeeded. The cause of that incident remains unknown. |
| SF.2, `50b7942` · FIX-05 | **PASS.** Android emulator paste matched both long fields exactly. Chromium received complete display and Inbox text, with Windows CRLF on clipboard readback. The web original matched its backing text. | **HOLD for long clipboard equality on the Redmi.** The user saw scrollable long text and verified short original and ordinary display copying. |
| SF.3, `35f2e24` · Native sync retry | **PASS.** WorkManager previously blocked manual retry behind backoff. Instrumentation verifies replacement of the delayed request. The prior SF.3 mobile-emulator run retried the identical POST and showed Synced after a valid HTTP 200 acknowledgement. | **HOLD.** The Watch8 launched, transcribed Turkish, entered review and showed Pending. Wireless ADB was unstable and no server POST could be attributed to it. Direct standalone sync and the original pending scope remain unverified. |

## Final acceptance checklist

| Platform | User-reported physical evidence | Gate and next physical check |
| --- | --- | --- |
| Web / Windows | Online basics worked. Long raw and display text were readable. | **HOLD.** On the authorized HTTPS origin, check login and Inbox capture, edit, copy and confirmed delete. Install and launch the PWA, disconnect the PC from the network, save a synthetic drop and reload offline. Reconnect with DropI open and confirm one record. |
| Redmi Note 10 Pro / Android 12 | Text and English dictation reached the shared Inbox. Timestamp, review edit, copy and delete worked. Inbox Refresh recovered the one-off load error. | **HOLD.** On the rebuilt APK, test English and Turkish where supported, language persistence, **Continue speaking** after editing, first-final raw text, cancellation and long clipboard equality. Confirm explicit Inbox Refresh, pending text across offline relaunch, and delivery on reconnect. Record offline dictation separately. [Phone checks](android.md#phone-capture-checks) |
| Galaxy Watch8 / 40 mm | Turkish system speech, review and Pending worked during a debug session. | **HOLD.** With the phone app closed and Bluetooth off, check `/health` from the watch on its own network, then send one text and one voice drop. Confirm attributable `wear` acknowledgements, Retry sync and offline text across relaunch. Record online and offline speech separately and test Home double-press if the option is offered. [Direct watch checks](android.md#verify-direct-watch8-sync) · [Retained pending scope](android.md#recover-pending-drops-after-a-connection-change) |
| iPhone 13 Pro Max | Physical evidence pending. Desktop WebKit and synthetic Shortcut requests are historical. | **HOLD.** In Safari, sign in on HTTPS, check Inbox and install via Add to Home Screen. Run **DropI Text** and **DropI Voice**, verify UUID and capture time before POST and original versus reviewed text. With radios off, verify the local pending JSON exists before the failed request. Reconnect and explicitly retry the same file, with one server record and deletion only after acknowledgement. Test Home Screen and Lock Screen access where offered. If local file or acknowledgement actions fail, keep pending files and use the signed-in PWA for new offline text. [Safari and PWA](web.md#iphone-safari-and-home-screen) · [Shortcut device procedure](../shortcuts/README.md#verify-on-the-iphone-during-final-testing) |

Use distinct disposable captures and compare `source`, `input_type`, capture time, first input and display text in the same private Inbox. For native offline tests, disable Wi-Fi, Bluetooth and cellular and reopen while still offline. A reachable network with the API stopped tests a server outage. For background delivery, relaunch after any Android force-stop, background the app normally, reconnect, and observe delivery before opening it or using manual Retry. Record those results separately. Use text when offline recognition is unavailable. Shortcut retries are explicit.

- [ ] **Hosting and recovery — HOLD.** Supply the approved host and canonical DNS name, private persistent storage, and authorization for deploy, restart and a disposable authenticated test. Use one supervised loopback FastAPI process with SQLite outside the web root. Let Caddy serve `web/dist` and proxy the API on the same HTTPS origin. Set the exact web origin, secure cookies, and fresh, distinct owner and device credentials in private process configuration. Expose only the proxy on ports 80 and 443. From a device, verify TLS trust, HTTP redirect, health, static shell and worker, `401` on private routes, secure owner login and CSRF. With authorization, create a disposable record, restart the API gracefully, read it back and verify a backup restore to a separate database. [Deployment and backup](runtime.md#deployment-checklist)
- [ ] **Signed distribution — HOLD.** Choose the authorized channel and signing identity for `dev.lopix.dropi.mobile` and `dev.lopix.dropi.wear`. The checkout has no release signing configuration. With the approved key stored privately, use Android Studio’s **Build → Generate Signed Bundle / APK** for each module’s `release` variant. Use signed APKs for direct distribution or the channel’s required bundles. Verify APKs with `apksigner verify` and test both a clean install and an upgrade within the same signing lineage, including pending-drop retention and HTTPS enforcement. Use dedicated test installs for this check and keep existing debug data until its pending rows are reconciled. [Android release signing](https://developer.android.com/studio/publish/app-signing)

## Public preview with disposable data

Use a screenshot or a short recording of the running app. Label it **DropI v0.1 technical preview · Synthetic data**. Keep the preview as image or video files for viewing only.

The S4.3 local run produced `build/s43-demo/dropi-v0.1-synthetic-inbox.png` from the production web build and a disposable SQLite database. It remains a local artifact. Use the steps below to reproduce it.

1. Use a new browser profile and the [local installable build](../README.md#test-the-installable-build). Start the backend with this configuration from the repository root in a dedicated local shell. Sign in with the disposable owner credential and confirm the Inbox starts empty.

   ```powershell
   $python = '.\.venv\Scripts\python.exe'
   $env:DROPI_OWNER_SECRET = & $python -c 'import secrets; print(secrets.token_urlsafe(32))'
   $env:DROPI_DEVICE_TOKEN = & $python -c 'import secrets; print(secrets.token_urlsafe(32))'
   $env:DROPI_DB_PATH = "./data/demo-$([guid]::NewGuid()).sqlite3"
   $env:DROPI_WEB_ORIGIN = 'http://127.0.0.1:4173'
   $env:DROPI_SECURE_COOKIE = 'false'
   Set-Clipboard -Value $env:DROPI_OWNER_SECRET
   & $python -m backend.run
   ```

   Clear the clipboard after signing in. Store the demo output separately from the local SQLite file.
2. Enter invented thoughts such as `Try the quieter route home.` and `Water the basil after lunch.` Capture only the signed-in app window. Review the recording for credentials, notifications, personal content and private addresses before sharing. Share the rendered media without the session, database or connection configuration.
3. Close the disposable profile, stop the local processes and remove the demo database. Use the release checklist to record any future hosted acceptance evidence.

## Outside v0.1

Visual refinement, a hosted interactive demo, and a separate voice journal with its own generation features are follow-up work. Full offline recognition and unattended iOS sync are outside the v0.1 guarantees.
