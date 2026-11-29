# DropI F3 handoff

## Checkout and milestone status

- Repository `C:\lopix\dropI`, branch `main`, HEAD `d1f983c0b365ab9780189ca36cb464376d7f9fbe` (S3.3). The local `origin/main` reference points to the same commit. The working tree was clean before S3.4 and now contains unstaged S3.4 source, tests, and documentation. The staging area is empty.
- F1 and F2 are locally complete through S2.3. S3.1–S3.4 are implemented. Physical acceptance and public HTTPS remain open.

## Architecture and constraints

- `backend/` owns private SQLite persistence and the [versioned API](../api.md). `web/` is the React/Vite PWA with an IndexedDB queue. It uses same-origin cookie authentication with CSRF protection. Device clients use a separate bearer token. The local Vite defaults are 5173 and 8000. The earlier Windows handoff used 5181 and 8019 with `DROPI_API_PROXY_TARGET`.
- `android/mobile/` has Android capture, transcript review, and the Inbox. `android/wear/` has standalone round-screen capture and review. `android/core/` contains the shared models and validating HTTP client. `android/native/` shares the SQLite queue, Android Keystore connection store, and network-constrained WorkManager worker. The app packages have separate stores and can sync independently.
- Commit the local queue before reporting **Pending**. Keep the same UUID, timezone-aware capture instant, raw text, display text, source, and input type across retries. Only a valid server acknowledgement clears payload contents automatically. Auth failures pause the active queue. Terminal validation and conflict responses, including deletion tombstones, retain the local copy. Transient failures back off. Re-enter the original URL and token to recover pending drops after switching connections. Keep transport credentials and private data outside Git. Preserve HTTPS in release and cleartext only for private debug destinations.
- The server owns `received_at` and synced records. Keep the raw text immutable, the display text separately editable, and the Inbox in Europe/Istanbul with a new group only when the gap exceeds ten minutes. Leave microphone and offline recognition behavior to the platform. Background sync depends on OS scheduling.

## Build and verification evidence

JDK 17, Gradle wrapper 8.13, AGP 8.13.2, Android Platform 35, and Build Tools 35.0.0 were used. Both apps target API 35 and support API 31 and later. The round Wear OS 6 emulator used API 36. From `android/` run:

```powershell
.\gradlew.bat :core:test :native:testDebugUnitTest :mobile:testDebugUnitTest :wear:testDebugUnitTest :mobile:assembleDebug :wear:assembleDebug
.\gradlew.bat :native:connectedDebugAndroidTest
```

- Both debug APKs built and both release Kotlin variants compiled. Actual outputs are `C:\lopix\dropI\android\mobile\build\outputs\apk\debug\mobile-debug.apk` and `C:\lopix\dropI\android\wear\build\outputs\apk\debug\wear-debug.apk`. The [native guide](../android.md) has Windows setup and ADB install/run commands.
- 23 JVM tests passed (6 core, 5 shared native, 7 mobile, 5 Wear). They cover acknowledgement loss and exact retry, failure classes, scope isolation, and reviewed text. Two SQLite instrumentation tests passed on Wear OS 6 and verified reopen, duplicate IDs, scope isolation, and durable acknowledgement and error state.
- The round emulator saved a real keyboard capture in airplane mode with Wi-Fi off, retained it through force-stop and an offline reopen, and synced in the background after reconnect. The disposable FastAPI instance returned one `wear` text record with the original text and a capture time preceding receipt. A separate cold reopen showed **Synced**. Test instrumentation seeded disposable credentials through the same Keystore store. This run leaves manual watch provisioning unverified.

## Physical and deployment checks still open

- No physical phone or Galaxy Watch8 was connected. Verify native airplane-mode text persistence, direct watch Wi-Fi sync with the phone app closed, background scheduling under real battery restrictions, and the Samsung Home double-press assignment. Test live phone and watch speech in the device language, transcript correction, cancellation, and offline recognition separately. Offline speech remains unverified. Use the typed fallback when recognition fails.
- Confirm physical phone Inbox delete and physical watch credential entry. S3.2 verified emulator Inbox read, edit, and copy. Emulator UI deletion hit a connection error, and the shared client verified deletion separately. S3.3 emulator credential automation was unreliable. S3.4 verified the Keystore and sync path with disposable test provisioning.
- Public HTTPS, physical Android/iPhone PWA installation, and final manual cross-device web capture remain open. Follow the [runtime checklist](../runtime.md#deployment-checklist) for an authorized host with persistent private SQLite storage, a supervised FastAPI process, TLS, exact web origin, secure cookies, and separate owner and device credentials. Verify the public health route and a disposable authenticated capture before using the URL for device acceptance.

## Next

Start **S4.1 iOS Web App & Apple Shortcuts Integration** after confirming the iPhone and canonical HTTPS origin. Then follow **S4.2 Cross-Device Verification & Targeted Fixes** and **S4.3 Technical Release Candidate & Reusable Foundation** in the [Master Development Plan](../../plan/DropI-v0.1-Master-Development-Plan.md). Repository staging, commits, pushes, and deployment remain user-managed.
