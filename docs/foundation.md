# DropI foundation decisions

- Keep one FastAPI service in `backend/` and one React and TypeScript app in `web/`. The service owns SQLite persistence and private capture access. The public `GET /health` endpoint checks that the initialized process can answer requests.
- Local development binds both processes to IPv4 loopback. Vite proxies `/health` and requests under `/api/v1` to `http://127.0.0.1:8000`, preserving the path and query. Browser requests use relative URLs. The intended hosted arrangement puts the web build and API on the same HTTPS origin.
- The web/PWA, Android, Wear OS, and iOS Shortcuts use the [versioned capture API](api.md). Add the Kotlin Gradle project and shared capture core when native development starts.
