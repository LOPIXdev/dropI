<div align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="brand/variants/dropi-lockup-ivory.png">
    <img src="brand/variants/dropi-lockup-forest.png" alt="DropI" width="210">
  </picture>
  <h1>Drop a thought. Before it slips away.</h1>
  <p><strong>Capture from any supported device. Find everything in one private Inbox.</strong></p>
  <p>Windows &nbsp;·&nbsp; Android &nbsp;·&nbsp; Wear OS &nbsp;·&nbsp; iPhone</p>
  <p align="center">
  <a href="https://projects.lopix.dev/live/dropi-demo/">
    <img src="https://img.shields.io/badge/LIVE_DEMO-193824?style=for-the-badge&logo=googlechrome&logoColor=white" alt="Live Demo">
  </a>
  &nbsp;
  <a href="https://github.com/LOPIXdev/dropI-demo">
    <img src="https://img.shields.io/badge/DEMO_REPOSITORY-45684A?style=for-the-badge&logo=github&logoColor=white" alt="Demo Repository">
  </a>
  &nbsp;
  <a href="https://projects.lopix.dev/dropi">
    <img src="https://img.shields.io/badge/PROJECT_PAGE-657C61?style=for-the-badge&logo=readme&logoColor=white" alt="Project Page">
  </a>
  <br>
  <sub>No account required · Interactive 60-minute demo session</sub>
</p>
</div>

Ideas don't wait until you're at your desk. They arrive on a walk, between tasks, or just as you're about to do something else. By the time you've opened the right app and decided where an idea belongs, it may already be gone.

**DropI (Drop Idea)** is a cross-device thought capture system built around a simple principle: capturing an idea should take less effort than remembering it. Type a thought on your computer, dictate it on your smartwatch, or capture it from your phone. DropI is designed to bring those thoughts into one chronological Inbox without asking for titles, folders, tags or categories.

Capture first. Everything else can wait.

<p align="center">
  <a href="https://projects.lopix.dev/live/dropi-demo/"><img src="temp-dropi/desktop1.png" alt="DropI desktop experience with its ruled-paper capture area, Drop it action and chronological Inbox" width="920"></a>
  <br><sub>The live DropI demo · Click to try the capture experience.</sub>
</p>

## One thought. Any supported device. One Inbox.

DropI is deliberately small. Open it, type or dictate a thought, and drop it. The interface stays ready for the next idea, while the system handles persistence and delivery behind the scenes.

<p align="center">
  <img src="temp-dropi/desktop2.png" alt="Chronological DropI archive with day separators, micro-sessions and capture source labels" width="540">
  &nbsp;
  <img src="temp-dropi/mobile.PNG" alt="DropI interactive web demo running on a physical iPhone" width="190">
  <br><sub>Chronological archive on desktop · Responsive web experience on iPhone</sub>
</p>

- **Capture without friction.** A focused writing surface, keyboard submission and supported voice capture. No organization required before saving.
- **Keep the original.** Edit a thought later without overwriting its original text. Each drop retains its capture timestamp and source.
- **Let time do the organizing.** Chronological entries are grouped into micro-sessions when adjacent captures are no more than ten minutes apart.
- **Capture through interruptions.** Local queues preserve accepted drops when delivery is unavailable and retry using the original capture identity.
- **Make the interaction feel natural.** A falling droplet and ripple acknowledge local persistence, while the Inbox reflects the actual delivery state.

The design combines warm ivory, botanical greens and editorial typography with restrained motion. See the [design language](docs/design.md) for the visual system and interaction rules.

## Product & interactive demo

| Full product — this repository | [Live interactive demo](https://projects.lopix.dev/live/dropi-demo/) |
| :--- | :--- |
| Single-owner API, private shared Inbox, web/PWA, native Android and Wear OS apps, and iPhone Shortcut recipes. | The same web design and Drop animation, with five synthetic ideas spanning several dates and weeks. |
| **v0.1 technical release candidate** — local builds and regression checks passed. | **Live** — add, edit, copy and delete drops without signing in. |
| [Release status and acceptance checklist](docs/release-v0.1.md) | [Independent demo repository](https://github.com/LOPIXdev/dropI-demo) |

The public demo runs entirely in your browser. Its fixed one-hour session resets on expiration (or on reopening if closed), and can be reset manually at any time. It does not connect to the private DropI backend or demonstrate real cross-device synchronization.

---

## Engineering & architecture

The interface is intentionally simple; the underlying system handles four client surfaces, durable delivery, authenticated access and consistent capture semantics through a small shared API.

```mermaid
flowchart TD
    Web["Windows / Web PWA"] --> API["FastAPI · REST API"]
    Phone["Android · Kotlin / Compose"] --> API
    Watch["Wear OS · Standalone"] --> API
    iOS["iPhone · PWA / Shortcuts"] --> API
    API --> DB[(Private SQLite)]
```

| Platform / layer | Implementation |
| :--- | :--- |
| Web & Windows | React, TypeScript, Vite, PWA service worker, IndexedDB outbox |
| Android & Wear OS | Kotlin, Jetpack Compose, Wear Compose, shared Kotlin core and native runtime, SQLite outbox, WorkManager |
| iPhone | Responsive PWA and documented Apple Shortcuts for text and dictated capture |
| Backend | Python, FastAPI, SQLite, versioned REST API; Caddy HTTPS deployment configuration |

### Reliability by design

- **Idempotent delivery:** stable UUIDs and identical retry payloads prevent duplicate captures after interrupted acknowledgements; deletion tombstones prevent old retries from resurrecting deleted records.
- **Durable local outboxes:** browser IndexedDB and native SQLite persist accepted drops before delivery. Pending means saved locally; Synced requires a valid server acknowledgement.
- **Data integrity:** original text and capture time remain unchanged when display text is edited. Voice capture stores the first final transcript as raw text; DropI does not retain audio files.
- **Private access:** single-owner web sessions use cookies and CSRF protection; native and Shortcut clients use a separately provisioned bearer token. Release builds require HTTPS rather than insecure LAN debugging.

[API contract](docs/api.md) · [Runtime, deployment & backup](docs/runtime.md) · [Native architecture](docs/android.md)

## Development & verification

| Milestone | Deliverable |
| :--- | :--- |
| F1 · Foundation | Authenticated API, persistent storage and capture contract |
| F2 · Web & PWA | Shared Inbox, capture interface and offline queue |
| F3 · Native clients | Android, standalone Wear OS and shared native infrastructure |
| F4 · Integration | iPhone Shortcut recipes, integration checks and technical release candidate |
| SF.1–SF.4 · Reliability | Speech continuation, Inbox resilience, clipboard checks and sync retry fixes |
| SX.1 · Product experience | Brand assets, responsive redesign and signature Drop motion |
| D0.1 · Showcase | Independent interactive demo, published on Cloudflare Pages via Workers routing |

**SX.1 verification snapshot:** 13 backend tests, 7 web unit tests, 32 native JVM tests and 7 browser integration checks passed. Production web build and both debug APK builds passed. Earlier SF.4 instrumentation also passed three native tests; it was not rerun during SX.1.

<p>
  <img align="right" src="temp-dropi/war-os.jpeg" alt="Early DropI prototype running on a physical Galaxy Watch with a pending capture" width="145">
  <strong>Beyond the browser.</strong> The native phone and standalone Wear OS clients have been implemented and exercised on emulators and physical devices at different stages. This photograph shows the earlier Wear OS prototype during physical capture testing, before the green SX.1 redesign.
</p>

The full product is a technical release candidate, not a final production release. Direct physical Watch synchronization, post-redesign device acceptance, hosted HTTPS for the private backend and signed distribution remain open. Speech recognition depends on the device's speech service, language and connectivity. The live browser demo is already available independently.

[Verification record and open gates](docs/release-v0.1.md) · [Cross-device test evidence](docs/s4.2-verification.md) · [Commit history](https://github.com/LOPIXdev/dropI/commits/main/)

<br clear="all">

---

## Run locally

<details>
<summary><strong>Web and backend setup (Windows / PowerShell)</strong></summary>

### Windows setup

Requirements: Git, Python 3.12, Node.js 22.12+ and npm. Run from the repository root:

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r backend\requirements.txt
npm.cmd --prefix web ci
```

Start the backend in the first terminal with distinct local credentials. Save the credentials privately for reuse; rotating them can prevent access to an existing pending queue.

```powershell
$python = '.\.venv\Scripts\python.exe'
if (!$env:DROPI_OWNER_SECRET) { $env:DROPI_OWNER_SECRET = & $python -c 'import secrets; print(secrets.token_urlsafe(32))' }
if (!$env:DROPI_DEVICE_TOKEN) { $env:DROPI_DEVICE_TOKEN = & $python -c 'import secrets; print(secrets.token_urlsafe(32))' }
$env:DROPI_DB_PATH = './data/dropi.sqlite3'
$env:DROPI_WEB_ORIGIN = 'http://127.0.0.1:5173'
$env:DROPI_SECURE_COOKIE = 'false'
Set-Clipboard -Value $env:DROPI_OWNER_SECRET
& $python -m backend.run
```

In a second terminal:

```powershell
npm.cmd --prefix web run dev
```

Open [localhost:5173](http://127.0.0.1:5173/), sign in with the owner credential, then clear the clipboard using `Set-Clipboard -Value ([string]::Empty)`. The backend is on loopback port 8000. See [.env.example](.env.example) and the [provisioning guide](docs/api.md#provision-the-service).

### Test the installable build

Stop the backend and restart it in the same shell with the same credentials and database:

```powershell
$env:DROPI_WEB_ORIGIN = 'http://127.0.0.1:4173'
& $python -m backend.run
```

In the web terminal:

```powershell
npm.cmd --prefix web run build
npm.cmd --prefix web run preview
```

Open [localhost:4173](http://127.0.0.1:4173/) for the production PWA and follow the [offline verification guide](docs/web.md). Restore the development origin before returning to Vite dev mode.

</details>

<details>
<summary><strong>Native apps and iPhone capture</strong></summary>

### Android and Wear OS debug installation

Requirements: JDK 17, Android SDK Platform 35, Build Tools 35.0.0 and Platform-Tools. Build from the repository root after configuring the SDK and JDK:

```powershell
Set-Location android
.\gradlew.bat :core:test :native:testDebugUnitTest :mobile:testDebugUnitTest :wear:testDebugUnitTest :mobile:assembleDebug :wear:assembleDebug
```

Use the [native installation guide](docs/android.md#install-and-launch-with-adb) for ADB installation, wireless pairing, APK paths and connection setup. Configure the device API base ending in `/api/v1` and enter the bearer token privately.

For iPhone, use the [Safari / Home Screen PWA guide](docs/web.md#iphone-safari-and-home-screen) and the [DropI Text and DropI Voice recipes](shortcuts/README.md). Native iOS is not part of v0.1.

</details>

<details>
<summary><strong>Tests and deployment</strong></summary>

### Checks

From the repository root:

```powershell
.\.venv\Scripts\python.exe -m unittest discover -s backend/tests -v
npm.cmd --prefix web test
npm.cmd --prefix web run build
npm.cmd --prefix web run test:browser
```

The browser regression uses disposable data, fresh credentials and local test ports. See the [web guide](docs/web.md) and [native guide](docs/android.md) for device and instrumentation procedures.

For a private hosted installation, serve `web/dist/` and proxy `/health` and `/api/v1` on one HTTPS origin. Keep the SQLite directory persistent and outside the web root, set the exact allowed web origin, enable secure cookies and provision separate private credentials. Follow the [runtime deployment and backup guide](docs/runtime.md#deployment-checklist).

</details>

<p align="center">
  <strong>DropI — Drop Idea</strong><br>
  <sub>An independent <a href="https://github.com/LOPIXdev">LOPIX</a> product · Designed for thoughts in motion.</sub>
</p>
