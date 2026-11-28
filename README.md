# DropI

DropI is an ADHD-friendly tool for quickly capturing thoughts across devices. The FastAPI service stores private captures in SQLite. The React and TypeScript web shell is available for local development.

## Windows setup

Use Git, Python 3.12, and Node.js 22.12 or newer with its bundled npm. Run these PowerShell commands from the repository root. The virtual environment can be used directly without activation.

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r backend\requirements.txt
npm.cmd --prefix web ci
```

## Run locally

Start the backend in one PowerShell window from the repository root. These commands generate distinct local credentials for the lifetime of this shell and use an ignored SQLite file. Keep the credential values private.

```powershell
$python = '.\.venv\Scripts\python.exe'
$env:DROPI_OWNER_SECRET = & $python -c 'import secrets; print(secrets.token_urlsafe(32))'
$env:DROPI_DEVICE_TOKEN = & $python -c 'import secrets; print(secrets.token_urlsafe(32))'
$env:DROPI_DB_PATH = './data/dropi.sqlite3'
$env:DROPI_WEB_ORIGIN = 'http://127.0.0.1:5173'
$env:DROPI_SECURE_COOKIE = 'false'
& $python -m backend.run
```

Start the web shell in a second window from the same directory.

```powershell
npm.cmd --prefix web run dev
```

Open [the web shell](http://127.0.0.1:5173/). Both [direct health](http://127.0.0.1:8000/health) and [health through Vite](http://127.0.0.1:5173/health) return HTTP 200 with `{"status":"ok"}`. Vite forwards `/api/v1` to the backend. Both ports are local-only. The backend reads the process environment. See the [API contract and provisioning instructions](docs/api.md).

## Checks

Run these from the repository root. The build checks TypeScript and writes the web bundle to `web/dist/`.

```powershell
.\.venv\Scripts\python.exe -m unittest discover -s backend/tests -v
npm.cmd --prefix web run build
```

With both processes running, check the live endpoints with PowerShell.

```powershell
Invoke-RestMethod http://127.0.0.1:8000/health
Invoke-RestMethod http://127.0.0.1:5173/health
```

See the [disposable PowerShell smoke test](docs/api.md#local-smoke-test) for a manual API check on a separate port and database.

See the [runtime guide](docs/runtime.md) for HTTPS deployment prerequisites, backup and restore, and opt-in LAN debugging.
