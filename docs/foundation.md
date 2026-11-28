# DropI foundation decisions

- Keep one FastAPI service in `backend/` and one React and TypeScript app in `web/`. Start the SQLite persistence and authenticated capture API in S1.1. The public `GET /health` endpoint checks that the process can answer requests.
- Local development binds both processes to IPv4 loopback. Vite proxies `/health` and requests under `/api/v1` to `http://127.0.0.1:8000`, preserving the path and query. Browser requests use relative URLs. The intended hosted arrangement puts the web build and API on the same HTTPS origin.
- Define the versioned capture API contract when implementing S1.1. The web/PWA, Android, Wear OS, and iOS Shortcuts all use that contract. SQLite is owned by the service. Add the Kotlin Gradle project and shared capture core when native development starts.
