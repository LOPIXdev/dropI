# DropI

DropI is an ADHD-friendly tool for quickly capturing thoughts across devices. S0.1 provides a FastAPI health endpoint and a React and TypeScript web shell.

## Windows setup

Use Git, Python 3.12, and Node.js 22.12 or newer with its bundled npm. Run these PowerShell commands from the repository root. The virtual environment can be used directly without activation.

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r backend\requirements.txt
npm.cmd --prefix web ci
```

## Run locally

Start the backend in one PowerShell window from the repository root.

```powershell
.\.venv\Scripts\python.exe -m uvicorn backend.main:app --host 127.0.0.1 --port 8000
```

Start the web shell in a second window from the same directory.

```powershell
npm.cmd --prefix web run dev
```

Open [the web shell](http://127.0.0.1:5173/). Both [direct health](http://127.0.0.1:8000/health) and [health through Vite](http://127.0.0.1:5173/health) return HTTP 200 with `{"status":"ok"}`. Vite also forwards `/api/v1` to the backend for the future capture API. Both ports are local-only. S0.1 requires no `.env` file.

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

See [foundation decisions](docs/foundation.md) for the planned service and client boundaries.
