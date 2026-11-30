# DropI v0.1 release candidate

**Technical status: feature-complete. Production readiness: HOLD.** The S0.1–S4.2 implementation review is complete, and S4.3 leaves the core ready to freeze. Physical acceptance, a public HTTPS origin and signed distribution are still open.

## Verification record

The S4.3 starting checkout was `main` at `ac7c678`, matching the local `origin/main` reference. The final local checks passed 13 backend tests, 4 web unit tests, TypeScript and the production build, Chromium integration, and both Android debug build tasks. S4.2 previously passed 23 native JVM and 2 SQLite instrumentation tests. [Commands](../README.md#checks) · [Native build commands](../README.md#android-and-wear-os-debug-installation) · [S4.2 detail](s4.2-verification.md)

Caddy 2.11.9 validated the documented routes over loopback TLS with an explicitly trusted test CA. The check covered the static shell and manifest media types, cache headers, private file paths returning 404, secure owner cookies and CSRF, bearer access, persistence after restarting FastAPI, and a delete tombstone. Both debug APK signatures verified with `apksigner`. Public DNS, certificate issuance and the host supervisor still require acceptance. [Proxy setup](runtime.md#deployment-checklist)

| Surface | Verified conditions |
| --- | --- |
| Web and Windows | Windows Chromium with disposable FastAPI and SQLite. Owner login, CRUD, clipboard, 390 px and desktop layouts, offline reload, one-record recovery and same-owner session recovery passed. |
| Android | API 37 phone emulator with a disposable loopback API. Provisioning, Inbox, airplane-mode text, force-stop and reopen, and background delivery after reconnect passed. |
| Wear OS | Earlier round Wear OS 6 emulator (API 36) with disposable provisioning. Offline keyboard capture survived restart and synced after reconnect. The S4.2 APK inspection confirmed standalone metadata. |
| iPhone | Desktop WebKit checked iPhone-sized layout and the web flow. The shell and pending item reopened with the HTTP connection cut. Playwright’s offline reload produced an internal error. Synthetic Shortcut payloads passed the local API. |

## Final acceptance checklist

- [ ] **Hosting and recovery.** Select the authorized host and canonical HTTPS origin. Provision distinct owner and device credentials and private persistent SQLite storage. Verify trusted TLS and HTTP redirect from a device, `/health`, static app/manifest/worker, `401` on private routes, and owner login with secure cookies. Create a disposable record, restart the API and read it back. Verify the backup and a restore into a separate database before relying on it. [Deployment and backup](runtime.md#deployment-checklist)
- [ ] **Capture and Inbox.** On the chosen origin, send distinct disposable thoughts from Windows web, an Android phone, a Galaxy Watch8 and an iPhone. Set up the watch manually and run both iPhone shortcuts. Confirm all records in the same private Inbox with correct source, input type, capture time and original text. Verify edit visibility, copy and confirmed deletion. Check iPhone Safari and the installed PWA for login, touch keyboard and safe areas. [Android and Wear checks](android.md#phone-capture-checks) · [iPhone checks](web.md#iphone-safari-and-home-screen)
- [ ] **Pending and retry.** Save offline in the PWA and on both native devices, reopen offline, then reconnect and confirm one record per capture. On the watch, keep the phone app closed and Bluetooth off and use the watch’s own network. Record background delivery separately from foreground retry. On iPhone, test the Shortcut’s local pending file through a failed send and explicit retry. Confirm the same UUID and capture time, and file removal only after acknowledgement. Use the PWA for new offline text if the required Shortcut actions are unavailable. [Native offline checks](android.md#native-airplane-mode-and-reconnect-check) · [Shortcut retry checks](../shortcuts/README.md#verify-on-the-iphone-during-final-testing)
- [ ] **Speech and quick access.** On each speech-capable device, verify an online final transcript, a correction that preserves the original, and cancellation. Try a new phrase offline with radios off and record the OS, language and recognizer result. Verify typed fallback. Check installed browser launch, watch Home double-press if offered, and iPhone Home Screen and available Lock Screen controls.
- [ ] **Distribution.** Choose the authorized delivery channel. The current APKs are debug builds for testing. For native public distribution, prepare signed release artifacts in the channel’s required format, keep signing keys in private storage, and verify signatures and a compatible clean install and upgrade on test devices. Check that upgrading preserves pending drops and that release builds require HTTPS. Share the authorized web origin and manual Apple Shortcuts instructions. Run the checklist before publication.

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
