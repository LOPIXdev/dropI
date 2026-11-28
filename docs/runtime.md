# DropI runtime

Run one supervised Python 3.12 process with a writable, persistent SQLite directory. The [Windows setup and run commands](../README.md#windows-setup) use the pinned Python requirements. Start the service from the checkout with its virtual environment.

```powershell
.\.venv\Scripts\python.exe -m backend.run
```

The launcher starts one worker at `127.0.0.1:8000`, disables access logs, and allows up to 15 seconds for graceful request shutdown. Stop with Ctrl+C locally or a graceful stop from the host supervisor. Wait for the process to exit, then start it with the same environment and database path. Give the supervisor more than 15 seconds before forced termination. Keep the database and its containing directory on persistent local storage across releases. The service initializes and checks the schema at startup.

## API URLs

| Environment | Origin | API base |
| --- | --- | --- |
| Direct local | `http://127.0.0.1:8000` | `http://127.0.0.1:8000/api/v1` |
| Vite development | `http://127.0.0.1:5173` | `http://127.0.0.1:5173/api/v1` |
| Local PWA preview | `http://127.0.0.1:4173` | `http://127.0.0.1:4173/api/v1` |
| Opt-in LAN debug | `http://<host-private-ip>:8000` | `http://<host-private-ip>:8000/api/v1` |
| Hosted | Confirmed HTTPS origin after deployment | Confirmed HTTPS origin followed by `/api/v1` |

Health is always `GET /health` on the origin, outside the API prefix. Expect HTTP 200 and `{"status":"ok"}`. For local PowerShell, run `Invoke-RestMethod http://127.0.0.1:8000/health`.

## LAN debug

**Debug HTTP is unencrypted.** Use only disposable captures and a fresh debug token on a trusted private network. The launcher binds only the requested RFC 1918 address, gives the API a temporary SQLite file, and generates a separate owner credential. Use bearer authentication for device checks. On Windows, use `ipconfig` to find the IPv4 address of your active LAN adapter.

```powershell
$python = '.\.venv\Scripts\python.exe'
$env:DROPI_LAN_DEVICE_TOKEN = & $python -c 'import secrets; print(secrets.token_urlsafe(32))'
$lanIp = Read-Host 'Private IPv4 address assigned to this PC'
try {
    & $python -m backend.run --lan-debug $lanIp
} finally {
    Remove-Item Env:DROPI_LAN_DEVICE_TOKEN -ErrorAction SilentlyContinue
}
```

From a device on the same LAN, open `http://<host-private-ip>:8000/health`. For authenticated testing, configure the same disposable token privately in the trusted test client. If a firewall rule is needed, limit TCP 8000 to the private profile and the test device or local subnet. Remove the temporary rule after testing and avoid router port forwarding. Stop with Ctrl+C. The launcher removes the temporary database on normal shutdown.

## Deployment checklist

1. Confirm the host can run Python 3.12, supervise one long-running process, and keep a writable private directory across restarts and releases. Install from `backend/requirements.txt` and run the virtual environment's `python -m backend.run` from the checkout. This command assumes the HTTPS reverse proxy can reach loopback on the same host.
2. Set `DROPI_DB_PATH` to an absolute path on persistent storage outside the checkout and web root. Grant the service account access to the containing directory and restrict it to the service account and authorized operators. Provision `DROPI_OWNER_SECRET` and `DROPI_DEVICE_TOKEN` as distinct generated secrets through the supervisor or host secret store. Set `DROPI_SECURE_COOKIE=true` and `DROPI_WEB_ORIGIN` to the exact public HTTPS origin. See the [API environment contract](api.md#provision-the-service).
3. Terminate TLS at the host reverse proxy and redirect public HTTP to HTTPS. Proxy `/health`, `/api/v1`, and `/api/v1/*` unchanged to `http://127.0.0.1:8000`. Preserve the method, path, query, `Host`, `Origin`, auth headers and cookies. Have the proxy set forwarded headers itself. The launcher trusts forwarding only from loopback. Keep CORS permissions disabled for same-origin web requests.
4. Build with `npm ci` and `npm run build` from `web/`. Serve `web/dist/` on the same HTTPS origin. Resolve API and health routes before static handling. Use `index.html` only for browser navigation paths, with missing assets returning 404. Keep the web client on relative `/api/v1` URLs. Serve `sw.js` and `index.html` with revalidation. Keep the API’s `Cache-Control: no-store`. The production build generates the worker from the public shell and hashed Vite assets.
5. After the target is authorized and provisioned, verify `/health` over HTTPS, then create and read one synthetic capture using the [API contract](api.md#captures). Restart with the same database, confirm the record still exists, and delete it. Confirm unauthenticated requests receive 401 and the proxy passes API errors as API responses. Record the observed HTTPS origin as the canonical client configuration.

## Backup and restore

Keep backups as private as the live database. Use a private backup directory and a fresh destination filename. The utility uses SQLite's backup API and checks the resulting file, so a backup can run while the application is active. It refuses to overwrite any existing destination.

```powershell
$python = '.\.venv\Scripts\python.exe'
$backup = Join-Path (Split-Path $env:DROPI_DB_PATH -Parent) ("dropi-backup-" + [guid]::NewGuid() + ".sqlite3")
& $python -m backend.backup $env:DROPI_DB_PATH $backup
if ($LASTEXITCODE -ne 0) { throw 'Backup failed.' }
```

To restore, stop the service and keep the prior database intact. Copy the chosen backup into a new file in the private persistent directory. Update the supervisor's database path only after the copy succeeds. Rotate the owner secret before serving the restored snapshot so old browser sessions cannot become valid again.

```powershell
$restored = Join-Path (Split-Path $env:DROPI_DB_PATH -Parent) ("dropi-restored-" + [guid]::NewGuid() + ".sqlite3")
& $python -m backend.backup $backup $restored
if ($LASTEXITCODE -ne 0) { throw 'Restore failed.' }
$env:DROPI_DB_PATH = $restored
$env:DROPI_OWNER_SECRET = & $python -c 'import secrets; print(secrets.token_urlsafe(32))'
```

Start the service, check health and confirm an expected capture through authenticated read. A restore returns the inbox and tombstones to the snapshot time. Pause client sync until any later deletions are reconciled.
