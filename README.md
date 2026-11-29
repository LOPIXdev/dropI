# DropI

DropI is an ADHD-friendly tool for quickly capturing thoughts across devices. The FastAPI service stores private captures in SQLite. The React web app captures text, shows a chronological inbox, and queues offline drops on the device until the server acknowledges them.

## Windows setup

Use Git, Python 3.12, and Node.js 22.12 or newer with its bundled npm. Run these PowerShell commands from the repository root. The virtual environment can be used directly without activation.

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r backend\requirements.txt
npm.cmd --prefix web ci
```

## Run locally

Start the backend in one PowerShell window from the repository root. For a fresh local run these commands generate distinct credentials and use an ignored SQLite file. They reuse credentials already provisioned in this shell. Keep the same owner credential for future runs so pending drops can be recovered. Save generated credentials privately in your password manager.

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

Start Vite in a second window from the same directory.

```powershell
npm.cmd --prefix web run dev
```

Open [DropI](http://127.0.0.1:5173/), paste the owner credential into the sign-in form, then clear the clipboard with `Set-Clipboard -Value ([string]::Empty)` in another PowerShell window. Both [direct health](http://127.0.0.1:8000/health) and [health through Vite](http://127.0.0.1:5173/health) return HTTP 200 with `{"status":"ok"}`. Vite forwards `/api/v1` to the backend. Both ports are local-only. The backend reads the process environment. See the [API contract and provisioning instructions](docs/api.md).

## Test the installable build

The development server uses live modules. For the production worker, stop the backend with Ctrl+C and run the following in **the same backend shell** to keep its credentials and database.

```powershell
$env:DROPI_WEB_ORIGIN = 'http://127.0.0.1:4173'
& $python -m backend.run
```

In the web shell run:

```powershell
npm.cmd --prefix web run build
npm.cmd --prefix web run preview
```

Open [the local PWA](http://127.0.0.1:4173/) and sign in on this origin. The preview proxies the existing API on port 8000. Use the same hostname and port throughout an offline test. To switch back to development, restore the backend web origin to port 5173. The [web verification guide](docs/web.md) includes the offline, mobile and HTTPS checks.

## Checks

Run these from the repository root. The build checks TypeScript and writes the web bundle to `web/dist/`.

```powershell
.\.venv\Scripts\python.exe -m unittest discover -s backend/tests -v
npm.cmd --prefix web test
npm.cmd --prefix web run build
npm.cmd --prefix web run test:browser
```

The browser regression uses installed Chrome, loopback ports 5179 and 8019, fresh credentials and a temporary database. To use another Chromium installation, set `DROPI_TEST_BROWSER` to its executable path.

With both processes running, check the live endpoints with PowerShell.

```powershell
Invoke-RestMethod http://127.0.0.1:8000/health
Invoke-RestMethod http://127.0.0.1:5173/health
```

See the [disposable PowerShell smoke test](docs/api.md#local-smoke-test) for a manual API check on a separate port and database.

See the [runtime guide](docs/runtime.md) for HTTPS deployment prerequisites, backup and restore, and opt-in LAN debugging.

See the [Android and Wear OS guide](docs/android.md) for the native project, debug APK builds, and speech checks.

See the [iPhone guide](docs/web.md#iphone-safari-and-home-screen) for Safari and Home Screen setup and the [DropI Shortcuts guide](shortcuts/README.md) for text, dictation and pending-file retry.
