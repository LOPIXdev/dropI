# Working on DropI

- DropI is an ADHD-friendly, cross-device thought capture tool. Keep the path from thought to capture short and leave note management outside the product scope.
- Write application UI, code, and documentation in English. Use the existing milestone plan and implement only the requested step.
- Keep the repo small and app-specific so its structure can be reused in a separate future voice journal. Keep AI, SaaS frameworks, native iOS and Windows apps, Rainmeter, and hardware integrations out of scope.
- Keep FastAPI and SQLite on the server. The React web/PWA, future Kotlin Android and Wear OS apps with a shared capture core, and iOS Shortcuts use the same documented HTTP API. iOS also uses the web app. Keep persistence and access rules on the server and keep clients independent of its internals.
- Run checks targeted to the change. Report what ran and its actual outcome. Identify anything that remains unverified. Keep private captures, credentials, local databases, and signing material out of Git.
- The user stages and commits changes manually. Leave Git staging, commits, pushes, branch creation, and deployment to the user.
