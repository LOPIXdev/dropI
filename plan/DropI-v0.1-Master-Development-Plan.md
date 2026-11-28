# DropI — v0.1 Master Development Plan

**Durum:** Teknik geliştirme başlangıç planı  
**Tarih:** 28.11.2026  
**Hedef:** İngilizce, çalışan, portföye uygun ilk sürüm; 4 teknik faz / 13 ana Codex promptu.  
**Çalışma biçimi:** Codex implementasyonu → kısa manuel kontrol → PASS/HOLD → manuel commit.  
**Süre hedefi:** 1–2 yoğun geliştirme günü; cihaz, SDK ve hosting hazırsa. UX polish ayrıca 2–4 iterasyon; süre ve kota garantisi değildir.

## 0. Başlamadan önce

### Ürün tanımı

> **Capture thoughts before they disappear.** DropI is a cross-device thought capture tool designed to reduce the time and cognitive effort between having a thought and saving it.

ADHD dostu, düşük bilişsel yük hedefleyen kişisel bir fikir tamponu. Bir tıbbi ürün veya kapsamlı not yöneticisi değildir. Fikirler farklı cihazlardan tek özel Inbox'a düşer, uygun zamanda okunur, düzeltilir, kopyalanır veya silinir. Kayıt sırasında başlık, proje ve kategori seçilmez. İkinci günlük uygulaması bu teknik temeli kopyalayabilir; AI ile günlük üretimi yalnızca o projenin konusu olacaktır.

### Kapsam ve öncelikler

| Yüzey | v0.1 teknik hedefi |
|---|---|
| Web / Windows | Responsive web Inbox, hızlı metin girişi, düzenle/kopyala/sil; PWA, yerel kuyruk |
| Android | Gerçek native APK; text + voice, transkript inceleme, ortak Inbox, offline queue |
| Wear OS | Bağımsız native APK; ses öncelikli capture, metin alternatifi, review, offline queue, otomatik retry, hızlı erişim |
| iOS | Safari/PWA Inbox ve iki Apple Shortcut: DropI Text / DropI Voice; kilit ekranı erişimi cihazda doğrulanır |
| Sunucu | Tek FastAPI servisi, SQLite, REST, HTTPS, özel erişim; gerçek ortak veri |
| Portföy | İngilizce UI/README, cihazlarda doğrulanmış akışlar, güvenli demo; son görseller ayrı UX aşamasında |

**Korunacak ürün kuralları:** ham metin/transkript değişmez (açık silme tüm kaydı kaldırabilir); kullanıcı düzeltmesi ayrı alanda tutulur; capture zamanı upload zamanından bağımsızdır; aynı ID tekrar gönderilirse tek kayıt oluşur. Ardışık kayıtlar arasındaki boşluk **10 dakikadan büyükse** yeni mikro oturum görünür; tam 10 dakika aynı oturumdur. UTC saklama, varsayılan Europe/Istanbul gösterimi (sabit zaman farkı kullanma). Offline kayıt kaybolmamalı; `Saved on device / Pending` ile sunucu onayı olan `Synced` ayrı durumlar olmalı.

**Kapsam dışı:** AI/Jev, Notion entegrasyonu, ses arşivi, gelişmiş arama/etiketler, SaaS/multi-user yönetimi, native iOS, mağaza yayını, Windows native hotkey, Rainmeter mirror/skin, ESP Pocket, karmaşık animasyonlar. Son üç Windows/donanım fikri geleceğe bırakılmıştır. Teknik fazlarda iyi temel UI; görsel yeniden tasarım Phase X'te. Yeni özellik eklemek yerine gerçek cihaz blokajlarını çöz.

### Teknik kararlar (uygulama öncesi varsayımlar)

- Monorepo, tek aktif geliştirme branch'i (mevcut branch'i koru): `backend/`, `web/`, `android/` (mobile, wear, core), `shortcuts/`, `docs/`, `README.md`, `AGENTS.md`. Gereksiz paketler veya boş katmanlar açma.
- Python/FastAPI + SQLite (tek kalıcı DB dosyası); React + TypeScript + Vite; Kotlin + Jetpack Compose / Compose for Wear OS. Stabil, birbirine uyumlu sürümler, lockfile ve Gradle wrapper. Toolchain sürümlerini kurulu SDK/JDK ile uyumlu seç; preview sürümlere geçme. Android 12 gerçek cihazı ve Galaxy Watch 8 hedeflerini destekleyecek minSdk seçimini belgele.
- Android/Wear ortak `core`: veri modeli, API istemcisi, kalıcı kuyruk ve retry mantığı; UI ve cihaz ses girişi ayrı. WorkManager gibi standart mekanizma; WebSocket, Redis, ayrı worker sunucusu yok.
- Kişisel kullanım: tek kullanıcı, sunucu tarafından doğrulanan web oturumu ve cihaz bearer token'ı. Gerçek token kaynak koda, APK'ya, URL'ye, screenshot'a veya loga gömülmez. Cihaz ayarından/provizyon akışından girilir, platformun güvenli yerel depolaması kullanılır. HTTPS üretimde zorunlu; LAN HTTP yalnız debug. Web cookie auth için CSRF koruması. Demo gerekiyorsa özel veriden tamamen ayrılmış, salt okunur fixture; kişisel API'ye demo token verme.
- Tek servis web build'ini de sunabilir; geliştirmede Vite proxy ile aynı origin API; üretimde statik UI + API aynı HTTPS origin. Mobil istemciler aynı API'ye gider. Hosting sağlayıcısı henüz seçilmedi; mevcut statik hosting'in Python ve kalıcı SQLite desteklediğini varsayma.
- Ses: cihazın yerleşik speech-to-text mekanizması, ham son transkript + review; DropI içinde harici AI/STT servisi yok. Android/Wear'de mümkünse partial sonuç göster; desteklenmiyorsa final transkript görünmeli. iOS Shortcuts'ta sistem diktesinin sunduğu davranışı kullan, gerçek zamanlı partial garantisi verme. PWA'da klavye diktesi metin girişi olarak kullanılabilir; tarayıcı voice API desteğini varsayma.
- **Offline ses riski:** yerel metin/transkriptin offline saklanması ile offline speech recognition ayrı gereksinimler. S3.1'de gerçek cihazda erken dene. Offline tanıma yoksa metin fallback'i çalıştır, voice offline özelliğini doğrulanmadı/HOLD olarak açıkça raporla. Geçici ses dosyası + sonradan transkripsiyon ayrı ürün kararıdır; kendiliğinden ekleme. Arka plan sync OS tarafından zamanlanır, anlık çalışacağı vaat edilmez; uygulama açılışı da retry tetikleyebilir.
- İkinci proje için kod okunabilir ve taşınabilir olsun; API, persistence, auth ve capture akışlarını ürün UI'sından ayır. Ortak framework, plugin sistemi veya iki ürünü aynı DB'de tutma. Yeni günlük projesinin kodunu şimdi yazma.

### API sözleşmesi (S1.1'de sabitlenecek)

| Alan | Anlam |
|---|---|
| `id` | İstemcide üretilen UUID, retry'da değişmez |
| `raw_text` | İlk yazılan metin veya ilk nihai speech transcript |
| `text` | Görünen/düzenlenen metin; ilk değer raw ile aynı, voice review düzeltmesi varsa farklı olabilir |
| `captured_at` | Capture başlatıldığında alınan timezone-aware zaman, UTC normalizasyonu |
| `received_at` | Sunucunun ilk başarılı kayıt zamanı, UTC |
| `source` | `web`, `android`, `wear`, `ios_shortcut`, geleceğe açık `windows` |
| `input_type` | `text` veya `voice` (gerçek kaynak davranışına göre) |

Önerilen endpoint'ler: `GET /health`, `POST /api/v1/captures`, `GET /api/v1/captures`, `PATCH /api/v1/captures/{id}`, `DELETE /api/v1/captures/{id}`, `POST /api/v1/auth/login`, `POST /api/v1/auth/logout`. Auth uygulamasını S1.1'de kesinleştir ve `docs/api.md` ile istemcilere tek sözleşme sağla. Retry'da aynı ID ve aynı create payload mevcut kaydı döndürür, içerik düzenlemesini ezmez; aynı ID farklı create payload ise açık conflict. Silinmiş kaydın gecikmiş POST ile geri gelmemesi için minimal tombstone (yalnız ID, içerik yok) veya eşdeğer testli çözüm. Boş/yalnız whitespace kayıt reddedilir; kısa fikirler geçerli. Raw içeriği sessizce trim/normalize etme. Kopyalama tek kayıtta ve mümkünse tüm görünen Inbox metninde (düşük maliyetliyse). Bütün görünüm capture zamanına göre deterministik sıralanır.

### Hazırlık (kullanıcı)

1. GitHub reposunu ve yerel klasörü oluştur; Codex'i **tam bu klasörde** başlat. Repo adı/URL/path'i dosyada tahmin edilmiyor. S0.1 gerçek konumu ve branch'i tespit edecek.
2. Python, Node.js ve Git kullanılabilir olsun. Android Studio'yu indir; SDK/Platform Tools/JDK kurulumunu S3.1'e yakın tamamla. Gerçek Android telefon, Galaxy Watch 8 ve iPhone hazır olsun.
3. S1.2'de **chate dön:** barındırma ve domain/HTTPS kararını gerçek mevcut altyapına göre ver. Özel anahtarı chate yapıştırma.
4. Test için PC localhost; aynı Wi-Fi'deki telefon için PC LAN IP'si, uygun bind/firewall ve debug build. Telefonun `localhost` adresi PC değildir. Vite mobile viewport yalnız görsel ön kontrol; gerçek telefon/Watch testinin yerine geçmez. LAN HTTP'de service worker ve bazı browser özellikleri güvenli context ister; PWA ve iOS Shortcut'ları gerçek HTTPS origin'de doğrula.

### Model / efor ve kota stratejisi

Bu planda **Standart** = Codex menüsünde günlük kullandığın varsayılan kod modeli. Medium/High önerileri efor seviyesidir; model/efor etiketi menüde farklıysa en yakın seçeneği kullan. Belirli bir modelin hesabında veya Codex'te bulunduğu varsayılmıyor. Çoğunlukla Standart + Medium, veri güvenliği ve native sync adımlarında High. Astra ya da üst seviye model yalnız gerçekten mevcutsa, zor bir blokajı çözmek veya süre/kota gerekçesiyle açıkça birleştirilmiş adım çalıştırmak için istisna. Birleştirilse bile her adımın kabul ölçütü ve manuel commit sınırı korunur; kota kullanımına dair kesin token tahmini yok.

### Her adım için çalışma protokolü

- Promptu olduğu gibi Codex'e gönder. Codex mevcut çalışma ağacını, `AGENTS.md` ve ilgili dokümantasyonu inceleyip sadece adımın kapsamını uygulasın. Testleri kendisi çalıştırsın; olmayan testleri yazsın. Bir önceki adımdaki açık HOLD bağımlılıkları varsa gizlemesin.
- Codex çıktısında: `Status: PASS/HOLD`, değişen dosyalar, çalıştırılan komutlar ve gerçek test sonucu, yerel çalıştırma/URL bilgisi, kalan blokajlar ve **gerçek cihazda doğrulanmamış noktalar**. Kısa rapor, tam repo audit değil.
- İlgili 1–3 manuel kontrolü yap. Sorun varsa çıktıyı teknik geliştirme sohbetine getir; küçük düzeltme promptu ile çöz. PASS/HOLD kararı otomatik rapor + manuel kanıtla verilir.
- **Codex hiçbir zaman commit/push yapmayacak.** Her adım sonunda kullanıcı manuel commit alır. PASS ise normal commit; HOLD ise istersen güvenli ve anlamlı ara değişiklikleri açık `checkpoint` adıyla commit et, durum HOLD kalır. Fix sonrasında ikinci commit al. Derlenmeyen/sır içeren veya ilgisiz değişiklikleri körlemesine commit etme.
- Commit komutu örneği (her adım için verilen İngilizce mesajla):

```powershell
git status --short
git diff --stat
git diff
# Review untracked files and stage only intended files:
git add -- <reviewed-paths>
git diff --cached --stat
git diff --cached
git commit -m "<step commit message>"
```

`<reviewed-paths>` ve `<step commit message>` yer tutucu; gerçek dosyaları/mesajı kullan. `.env`, token, signing key, private DB, APK/build cache, kişisel demo kaydı commit edilmez. Gerçek cihaz kontrolünü yapmadan Codex'in build PASS'ini cihaz PASS sayma.

## Yol haritası

| Faz | Adımlar | Çıktı |
|---|---|---|
| F1 — Foundation & Backend | S0.1, S1.1, S1.2 | Repo, güvenli API, çalışır servis |
| F2 — Web Application & Inbox | S2.1, S2.2, S2.3 | Responsive gerçek Inbox, PWA, offline capture |
| F3 — Native & Wearable | S3.1, S3.2, S3.3, S3.4 | Android ve Watch APK, voice, kalıcı sync |
| F4 — Integration & Release Candidate | S4.1, S4.2, S4.3 | iOS, cross-device kanıt, teknik release |

---

# F1 — Foundation & Backend (3 adım)

## S0.1 — Repository & Development Foundation

**Önerilen model / efor:** Standart / Medium  
**Amaç:** Mevcut yerel repoda temiz ve tekrar üretilebilir proje iskeleti. Ürün fonksiyonlarını bu adımda yazma.

### Codex Prompt

```text
Implement DropI step S0.1 only, in the current local repository. Inspect the actual root, current branch, git status and installed Python/Node/Git tools first. Do not create another repository or silently overwrite existing user files.

DropI is an English-language, ADHD-friendly cross-device thought capture tool, not a note manager. The portfolio MVP uses FastAPI + SQLite, React + TypeScript + Vite (web/PWA), and later a Kotlin Android/Wear OS Gradle project with shared capture core. iOS will use the web app and Apple Shortcuts. No AI, SaaS framework, native iOS/Windows, Rainmeter or hardware scope. Keep the structure easy to copy into a separate future voice-journal project, without building that project or creating a generic framework.

Set up a minimal backend with a health endpoint and a web shell that can run locally. Prefer stable compatible versions, reproducible Python dependency installation and npm lockfile. Add .gitignore for secrets, local databases, generated assets, build outputs, IDE-local files and signing material; add .env.example with safe placeholders only. Create a concise README with exact Windows PowerShell setup/run/test commands, port choices and expected URLs. Add AGENTS.md with the product constraints, manual-commit-only policy, English UI/code/docs, targeted tests, no fabricated verification, and later client/API boundaries. Create docs/ for durable decisions; do not create fake native implementations or empty abstraction layers. Configure Vite development proxy to the backend or document the exact intended proxy contract. Include minimal health and web build checks.

Run the actual available setup, health and build checks. If a required tool is missing, report its version requirement and exact next action rather than pretending success. Report Status PASS/HOLD, files changed, commands and real test results, local URLs and blockers. Do not git add, commit, push, create a branch or deploy. Stop after S0.1.
```

### Hızlı manuel kontrol

- Codex'in verdiği komutla backend ve web'i aç; tarayıcıda web shell ve `/health` çalışıyor mu?
- Repo kökü, branch ve `.gitignore` doğru mu? İlgisiz dosya/secret eklenmiş mi?

**PASS:** Çalışır health ve web build; README komutları gerçek. Eksik runtime varsa HOLD ve kurulum için chate dön.

**Manuel commit:** `S0.1 - Initialize DropI development foundation`

## S1.1 — Capture API, Database & Authentication

**Önerilen model / efor:** Standart / High  
**Amaç:** Gerçek ve güvenli ortak havuzun tamamlanması.

### Codex Prompt

```text
Implement S1.1 in the existing DropI repo. Read AGENTS.md and inspect the current backend. Build the minimal real single-user capture service, not a mock or multi-tenant SaaS.

Use FastAPI and a persistent SQLite file configurable via environment. Keep API, data persistence and auth code separated where useful, with parameterized queries or a small established ORM and a simple reproducible schema initialization/migration approach. Define the /api/v1 contract in docs/api.md and implement GET /health, POST/GET /captures, PATCH/DELETE /captures/{id}, and web login/logout routes under the documented prefix. Use UUID generated by clients, raw_text (immutable except explicit deletion), text (editable, default raw_text), captured_at (timezone-aware, stored UTC), received_at (server-generated once, UTC), source and input_type. Accept source web/android/wear/ios_shortcut/windows and input type text/voice. Reject empty or whitespace-only content and unreasonable payload sizes without altering valid raw text. PATCH must not modify raw_text, id, source or timestamps. List newest capture time first with deterministic tie-breaking.

Implement idempotent create: identical original create payload + ID returns the existing record without resetting edited text or received_at; a conflicting payload for an existing ID returns a documented conflict. Prevent delayed POST retries from resurrecting deleted entries using a minimal ID-only tombstone or equivalent tested design. Store no deleted content in that mechanism. Use safe transactions and indexes where necessary; avoid elaborate abstractions.

Implement private access: one configured owner credential for web login, secure server-verifiable HttpOnly session cookie, CSRF protection for cookie-authenticated writes, and a separately configured bearer token for trusted device clients. Use standard security primitives, constant-time secret comparisons where appropriate, configurable secure cookie mode for local development versus HTTPS, no permissive production CORS, no secrets in logs/errors/repo. Fail closed on missing production credentials. Do not pass a credential in a URL or expose it to the public web bundle. Document provisioning and environment keys without real values. Do not add public registration or account management.

Write focused tests for health, unauthorized access, login/logout and CSRF, create/list/edit/delete, raw preservation, ordering/timezone, duplicate retry after edit, conflict and retry after delete, plus DB persistence. Run tests against isolated temporary DBs, not personal data. Update local run instructions and docs/api.md with exact request/response examples, status codes, auth, payload bounds and retry behavior so every client uses one contract. Report real results and one safe manual verification procedure. Do not stage, commit, push or deploy. Stop after S1.1.
```

### Hızlı manuel kontrol

- Yerel API üzerinden dokümandaki güvenli örnekle bir test kaydı oluştur, listele ve düzenle (Codex gerekli komutu vermeli; gerçek token ekranda paylaşma).
- Ham metnin değişmediğini ve aynı ID tekrar gönderildiğinde tek kayıt kaldığını kontrol et.

**PASS:** CRUD ve auth testleri PASS; DB kalıcı, idempotency ve raw korunuyor. Auth veya veri kaybı hatası HOLD.

**Manuel commit:** `S1.1 - Implement secure capture API and persistent storage`

## S1.2 — Runtime, Deployment Readiness & HTTPS

**Önerilen model / efor:** Standart / Medium; hosting sorunu çıkarsa High.  
**Amaç:** Web ve native cihazların kullanabileceği gerçek backend adresini hazırlamak.

**CHATE DÖN — prompt öncesi:** Hosting/domain ve erişim yöntemini seç. Mevcut server'ın Python çalıştırabildiğini ve yeniden başlatma sonrası SQLite dosyasını koruduğunu doğrula. Henüz hosting hazır değilse localhost + LAN debug ile devam edilebilir; dış HTTPS doğrulaması açık HOLD olarak takip edilir. Kişisel şifre/token paylaşma.

### Codex Prompt

```text
Implement S1.2 for DropI. Inspect AGENTS.md, backend contract, local run scripts and the hosting/runtime details actually provided by the user. Do not assume a cloud provider, credentials, SSH access or a domain. Do not create paid resources or expose a private database.

Prepare the smallest reproducible deployment for one FastAPI service with persistent SQLite and an eventual same-origin web build. Prefer a simple process/service or a minimal container only if supported by the chosen environment. Provide explicit environment configuration, health check, persistent DB location, safe restart behavior and a short backup/restore procedure (no elaborate infrastructure). Use HTTPS via the chosen host/reverse proxy for external traffic. Keep production credentials outside source control; use restricted CORS and secure cookies. Support LAN debug with explicit opt-in and a clear warning that debug HTTP is not production. Keep dev Vite proxy and production SPA/API routing compatible; until the real web UI exists, do not invent a deployed UI.

If the user has provided and explicitly authorized a deployment target, perform only the agreed deployment actions and verify health plus authenticated create/read using disposable test data; remove test data afterwards. Otherwise provide exact local commands and a short deployment checklist tailored to known facts, verify the service locally, and report public HTTPS deployment as not verified/HOLD. Never claim an external endpoint is working without observing it. Run focused backend regression tests and check that data persists across a local restart. Record the canonical API base URL in local configuration/documentation, not a hardcoded secret or private token. Report Status for local runtime separately from external deployment, exact commands/URLs and remaining prerequisites. Do not stage, commit, push or provision unapproved resources. Stop after S1.2.
```

### Hızlı manuel kontrol

- Localhost `/health` ve mümkünse telefondan LAN adresi çalışıyor mu? Firewall sadece gerekli özel ağ erişimine izin versin.
- HTTPS hedefi hazırsa telefondan `/health` ve oturumlu test; servis restart sonrası kayıt korunuyor mu?

**PASS:** Yerel runtime + persistence doğrulanmış. Dış hosting yoksa yerel adım PASS, HTTPS alt hedefi HOLD; S4.1/S4.3'te kapatılması gerekir. Deployment hataları diğer platformların üretim doğrulaması yerine geçmez.

**Manuel commit:** `S1.2 - Prepare reproducible service runtime and HTTPS deployment`

---

# F2 — Web Application & Inbox (3 adım)

## S2.1 — Design Foundation & Responsive App Shell

**Önerilen model / efor:** Standart / Medium  
**Amaç:** Basit ama portföye yakışır temel görsel sistem. Nihai tasarımı bu adımda aramayacağız.

### Codex Prompt

```text
Implement S2.1 in the existing DropI web app. Read AGENTS.md and docs/api.md. Build a minimal, polished English-language responsive application shell for a thought capture tool. Use React, TypeScript and existing Vite configuration; avoid a heavy component framework unless already necessary. Keep API and UI boundaries clean for a future separate journal app.

Create a compact design foundation with reusable tokens for color, typography, spacing, radius and interaction states. Prefer a calm, restrained visual identity, high contrast, readable text, generous touch targets, keyboard navigation and visible focus. Support mobile safe areas, reduced motion and narrow screens. No dashboard charts, tag systems, onboarding carousel or decorative clutter. Build Capture and Inbox views plus a minimal sign-in/connection surface and an entry review/edit surface as needed; avoid unnecessary pages. Capture should be the obvious primary action. Use copy such as "Capture a thought", "Your inbox", "Save drop", "Pending", "Synced". Do not add a fake voice or fake sync control.

Connect the basic web login flow to the real backend contract if available and show proper loading/unauthorized/error states. Until S2.2, any structural example must be clearly labeled sample data and never masquerade as live records. Avoid hardcoded personal data. Keep visual tokens easily transferable to native clients via a short design note (no shared runtime theme engine).

Run TypeScript/build checks and focused UI tests where practical. If browser automation exists, verify desktop and mobile widths (e.g. 390 and 1440 px) and no horizontal overflow; report what was actually inspected. Provide localhost URL and exact start commands. Report short Status, changes, tests, issues and manual checks. Do not stage, commit or push. Stop after S2.1.
```

### Hızlı manuel kontrol

- PC tarayıcıda localhost aç; 1440 ve 390 px görünümde taşma var mı, ana capture butonu net mi?
- Giriş ve hata durumları anlaşılır mı? Tasarım temel seviyede yeterli mi? Renk revizyonunu Phase X'e bırak.

**PASS:** Responsive shell, temel accessibility ve build çalışıyor. Sahte kayıt/işlev gerçekmiş gibi gösterilmiyor.

**Manuel commit:** `S2.1 - Build responsive web shell and design foundation`

## S2.2 — Functional Capture & Unified Inbox

**Önerilen model / efor:** Standart / Medium  
**Amaç:** Web üzerinden gerçek kayıtların yönetimi ve kolay transfer.

### Codex Prompt

```text
Implement S2.2 only. Read AGENTS.md and docs/api.md and use the real existing FastAPI API. Replace structural sample content in the private app with actual authenticated records. No mock fallback when the API fails.

Implement fast text capture without titles, tags or category selection. Generate UUID and timezone-aware capture time when capture begins; send the original raw_text and display text with source=web and input_type=text. Keep drafts on recoverable errors, guard repeated submissions, display accurate pending/error/synced state, and return focus to capture for quick reuse. Use the system keyboard dictation where available as a text input; do not claim native web speech recognition unless actually implemented and verified.

Implement chronological inbox sorted by captured_at, device and input-type indicators, readable local timestamps (Europe/Istanbul default using IANA timezone), and simple visual micro-sessions. Compute groups from ordered adjacent capture timestamps, strictly greater than 10 minutes starts a new group. Do not create a session table or manual grouping workflow. Implement edit (text only), show original raw text/transcript, copy single entry, and explicit delete with appropriate confirmation. If trivial, add one Copy inbox action for visible entries; no bulk management system. Use accurate empty/loading/error states and safe text rendering; never inject raw HTML. Handle auth expiry and API failures without silently dropping user input. Keep a compact API client separate from UI. Do not introduce categories, filtering systems, AI or Notion integrations.

Add focused tests for successful capture, edit/raw retention, delete, chronological grouping including exactly 10 minutes, and network/auth error behavior. Run relevant backend regressions and web build/tests. Provide exact local steps for real manual checks. Report Status, changed files, commands, test results and blockers. Do not stage, commit or push. Stop after S2.2.
```

### Hızlı manuel kontrol

- İki kısa kayıt ekle; sayfayı yenile. Birini düzenle, orijinali aç, kopyala ve test kaydını sil.
- Farklı cihaz/saate ait örneklerle kronoloji ve mikro oturum ayrımı doğru mu? Codex testleri özellikle 10 dakikalık sınırı kapsamalı.

**PASS:** Gerçek API ile kayıt yönetimi çalışıyor, raw korunuyor, UI hata durumunda veri kaybı yaratmıyor.

**Manuel commit:** `S2.2 - Implement functional capture and unified inbox`

## S2.3 — PWA, Offline Queue & Mobile Experience

**Önerilen model / efor:** Standart / High  
**Amaç:** Web uygulamasını telefonda kurulabilir ve bağlantı kesintisinde güvenilir hale getirmek.

### Codex Prompt

```text
Implement S2.3 only in DropI. Read AGENTS.md, the existing web implementation and docs/api.md. Make the web capture path installable where the browser supports it and resilient to intermittent connectivity without adding a separate app or fake browser capabilities.

Add a web app manifest, simple original app icons, appropriate metadata, and a versioned service worker that caches only the necessary public app shell/static assets. Do not cache authenticated API responses or private inbox content in a shared HTTP cache. Support offline app-shell access after an initial successful online visit where the platform permits it. Clearly distinguish local/offline data from server-synced records. Do not implement fake installation prompts on Safari; document the actual Add to Home Screen flow.

Use IndexedDB or an equivalently durable browser store for a minimal pending-create queue. Persist an accepted text capture before attempting network delivery. Keep its original UUID, captured_at, source and raw_text across reloads and retries. Retry on app startup, reconnect, foreground/resume and explicit retry where practical; do not rely on background sync support across all browsers. Only mark Synced after a valid API acknowledgement; retain network/server/auth failures safely and distinguish permanent conflicts from retryable failures. Do not silently erase pending data at logout; warn the owner and prevent pending content from appearing to another session. Keep offline editing/deletion of existing server entries out of scope; show a clear disabled/offline state instead. Pending entries should appear as pending and merge into the inbox without duplicates after acknowledgement. No need for a full offline archive of the server inbox.

Verify mobile-safe layout, focus, feedback, online/offline indicators and accessible error states. Keep installation and sync details in a short help section, not a complex settings area. Ensure local development works, but document that service workers/installability generally require HTTPS or a trusted localhost context; plain LAN IP HTTP is only a visual/limited debug path. Test offline queue persistence across reload, repeated retry with stable ID, successful reconciliation, failure and authentication recovery. Run the web build and relevant tests; report real browser/device verification separately. Provide precise local and HTTPS test steps. Do not stage, commit or push. Stop after S2.3.
```

### Hızlı manuel kontrol

- Web'de oturum aç; tarayıcıyı offline yap, yeni Drop kaydet ve sayfayı yeniden aç. Pending kayıt duruyor mu? Online olunca tek kayıt halinde Synced oluyor mu?
- Android/iPhone'da HTTPS üzerinden ana ekrana ekleme ve mobil görünüm. HTTPS henüz yoksa görsel kontrolü LAN/DevTools ile yap, kurulum ve gerçek offline PWA kontrolünü açık bırak.

**PASS:** Kalıcı offline create kuyruğu ve online reconciliation testleri PASS; gerçek PWA platform kontrolü yapılamadıysa ilgili alt hedef HOLD olarak izlenir.

**Manuel commit:** `S2.3 - Add installable web app and durable offline capture`

**F2 kapanışı:** Web Inbox temel işlevleri tamamlanmış olmalı. UI'nın son halini arama; bir ekran görüntüsü alıp native geliştirmeye geç.

---

# F3 — Native & Wearable Applications (4 adım)

## S3.1 — Android/Wear OS Scaffold & Shared Kotlin Core

**Önerilen model / efor:** Standart / High  
**Amaç:** Tek Android Studio projesi, iki gerçek app modülü, ortak capture altyapısı ve erken cihaz risk kontrolü.

**CHATE DÖN — prompt öncesi:** Android Studio kurulumunu tamamla. SDK Manager, JDK, Platform Tools/ADB, telefon USB debugging ve Galaxy Watch geliştirici seçenekleri/wireless debugging için teknik sohbette cihazına özel kısa kurulum adımları alın. Wear OS sürümünü ve yüklü SDK'ları doğrula. Gerekirse emulator yalnız ilk build kontrolünde kullanılır. ADB cihaz kimlikleri veya IP'ler herkese açık dokümana yazılmaz.

### Codex Prompt

```text
Implement S3.1 only in the existing DropI repository. Inspect AGENTS.md, docs/api.md, installed Android SDK/JDK/Gradle tools and current working tree. Create one Android Studio-importable Gradle Kotlin project under android/ with :mobile, :wear and :core modules. Use stable compatible Android Gradle Plugin, Kotlin and Compose versions, a Gradle wrapper, and documented min/compile/target SDK decisions that support the target Android 12 phone and Galaxy Watch 8. Prefer installed compatible SDK versions; do not install arbitrary preview dependencies or silently change system toolchains.

Create minimal genuine launchable app shells: Jetpack Compose for mobile, Compose for Wear OS for the round watch. Give them distinct sensible application IDs and English labels, plus the correct watch declarations for a standalone Wear OS app. Do not require the companion phone app to run for watch API access. Add only necessary permissions for networking and the chosen speech integration. Define shared Kotlin capture models, serialization, a small API client matching docs/api.md, injectable base URL/auth configuration, and a simple interface for durable queue operations to be implemented in S3.4. Separate device-specific UI/speech behavior from shared core. Use stable IDs and explicit timezone-aware timestamps. Do not add unnecessary dependency injection or framework layers. Do not embed secrets, personal addresses, signing keys or production tokens. Debug LAN HTTP must be isolated from production configuration.

Include a minimal, honest speech-recognition capability diagnostic in each app (or documented real-device diagnostic using the actual available platform recognizer). Determine runtime recognizer availability, offline/on-device capability where the platform exposes it, supported recognition behavior and language handling. Capability flags are not proof of successful offline recognition. Do not download a custom model or build a second speech backend. Document a short real-device airplane-mode test and the typed-input fallback if on-device recognition is unavailable. Keep any diagnostic UI debug-only or remove it in later release polish.

Build both debug APKs and run shared-core unit tests; verify the Gradle project opens and provide the actual APK paths from the build outputs, not guessed paths. If tools/devices are missing, report the precise blocker and what has actually been built. Give Windows/Android Studio and ADB install/run steps appropriate to the environment. Do not claim device tests without evidence. Report short Status, changes, commands/results, APK paths and open speech/device risks. Do not stage, commit, push or sign for a public store. Stop after S3.1.
```

### Hızlı manuel kontrol

- Android Studio'da `android/` projesini aç; Gradle Sync ve iki modülün debug APK build'ini kontrol et.
- **CHATE DÖN — APK/cihaz:** Codex çıktısını getir; APK'ları gerçek telefon ve saate yükleyelim. Saatte ve telefonda online ve offline ses tanıma denemesini yap, desteklenen dili ve gerçek sonucu raporla. Bu erken kontrol S3.2–S3.4'ün kapsamını belirler.

**PASS:** İki gerçek app modülü build oluyor; ortak core testleri PASS. Offline speech çalışması doğrulanmadıysa bunu ayrı risk olarak kaydet; başarısız tanımayı başarılı capture gibi gösterme. APK/SDK blokajında ilgili hedef HOLD.

**Manuel commit:** `S3.1 - Initialize Android and Wear OS apps with shared capture core`

## S3.2 — Android Application & Voice/Text Capture

**Önerilen model / efor:** Standart / Medium  
**Amaç:** Android telefonda günlük kullanıma uygun gerçek Capture ve Inbox deneyimi.

### Codex Prompt

```text
Implement S3.2 only for the Android mobile app. Read AGENTS.md, docs/api.md, the shared Kotlin core, and the actual S3.1 device/speech findings. Use Jetpack Compose with the web design foundation as a visual reference; keep a calm, cohesive English UI without overbuilding screens.

Implement a primary Capture surface with fast text entry and a clear voice action, a chronological authenticated Inbox, entry review/edit/copy/delete, and a minimal connection setup surface. Use the existing API for all real records. Show device/input source, timestamp, original raw text and edited display text separately; use Europe/Istanbul as the default display timezone and 10-minute micro-session grouping consistent with the web. Avoid account systems, tags and decorative dashboards.

Use the device's available speech recognition mechanism. Request required permissions only when needed, handle cancellation/no result/error, show partial transcript when actually supported and always show the final transcript before Save. Allow the user to edit the displayed transcript while retaining the first final transcript as raw_text. Do not silently substitute fabricated results, require titles, or auto-submit an unreviewed transcript. A short typed thought remains a valid fallback. Use device locale or a simple configurable recognition language if necessary; UI strings remain English. Handle lifecycle and permission changes safely.

Generate the capture ID and original timestamp at capture start, and send them through the shared client. Integrate the existing queue interface so the UI can display accurate local/pending/synced/error states; S3.4 will complete durable persistence and background retry. Do not claim offline reliability before it is implemented. Preserve drafts on recoverable errors during this step. Let the owner configure HTTPS API base URL and token securely, without hardcoding real credentials. Use safe secret storage; never log tokens or note contents unnecessarily.

Build the mobile debug APK and run focused shared/client and UI/state tests where practical: text submission, speech state/review, raw preservation, auth/network errors, inbox operations. Use fake recognizer responses only in explicitly labeled tests, not the production app. Provide actual APK path, install/run commands and two quick manual checks. Report what is not verified on a physical phone. Do not stage, commit or push. Stop after S3.2.
```

### Hızlı manuel kontrol

- **CHATE DÖN — Android Studio/APK:** Yeni APK'yı telefona yükle; bağlantı ayarını yap. Bir kısa text Drop ve bir voice Drop oluştur. Transkript ekranda görünüyor mu, düzeltmeden önceki hali korunuyor mu?
- Web Inbox'ı aç; aynı kayıtlar, zamanlar ve Android kaynak bilgisi görünüyor mu? Mobil Inbox'tan bir kaydı düzenle/kopyala.

**PASS:** Android'den gerçek sunucuya text ve voice capture çalışıyor; build PASS. S3.4'e kadar offline queue tamamlanmış sayılmaz. Gerçek speech/device blokajı HOLD.

**Manuel commit:** `S3.2 - Implement Android capture and inbox experience`

## S3.3 — Standalone Wear OS Capture Application

**Önerilen model / efor:** Standart / High  
**Amaç:** Galaxy Watch 8'de gerçek, bağımsız ve portföyün en önemli native capture yüzeyi.

### Codex Prompt

```text
Implement S3.3 only for the existing standalone Wear OS app. Read AGENTS.md, docs/api.md, shared Kotlin core, and real-device findings from S3.1/S3.2. Use Compose for Wear OS and patterns suitable for a small circular display. Reuse the API/model layer, not mobile screen layouts. Do not depend on the Android phone app being active or installed; the watch must communicate with the same API using its own available network path.

Make capture the primary screen: a large, accessible voice action, a text alternative using the supported system input method, a compact transcript review with scrolling where needed, Save/Cancel, and clear saved/pending/error feedback. Keep screen count and navigation minimal; use round-screen-safe margins, readable typography, large tap targets, sensible permission flow and reduced-motion support where applicable. Show partial recognition only when supported; always show the real final transcript for review before submission, allow correction when practical with system input, preserve raw_text and store edited display text separately. Never show a fake successful recognition state. Support cancellation, empty results, errors and a text fallback.

Integrate the common capture model, UUID/time-at-start, source=wear and appropriate input_type. Provide minimal connection provisioning through a secure, documented watch setup path that is usable on the physical device; do not embed credentials or require companion app development. Make the shared queue interface usable by the watch; do not promise background sync until S3.4. Support the system-recognizer behavior actually observed on the watch, including offline mode only if verified. Ensure a local pending state is distinguishable from server acknowledgement. Implement app-launch access cleanly so the user can assign the physical Home double-press shortcut using Samsung settings later; do not try to intercept or remap protected hardware long-press behavior. A Tile is not required for this step.

Build the wear debug APK, run relevant core/recognition/state tests and inspect round-screen preview or emulator when available. Report actual output path, commands and real results. Provide a short install and physical Galaxy Watch test sequence; label emulator/preview results separately. Do not stage, commit or push. Stop after S3.3.
```

### Hızlı manuel kontrol

- **CHATE DÖN — Galaxy Watch APK:** Watch APK'yı ADB/wireless debugging ile gerçek saate yükle. Yuvarlak ekranda ana buton, transkript ve Save taşmıyor mu? Bir ses kaydı oluştur.
- Web/Android Inbox'ta `wear` kaynaklı gerçek kaydı gör. Telefon DropI uygulaması kapalıyken de uygun watch ağ bağlantısıyla dene. Ekran görüntüsü al (screenshot yöntemi teknik chatte).

**PASS:** Saatte gerçek voice/text capture ve ortak API çalışıyor; round UI kullanılabilir. Preview tek başına PASS değildir. Bağımsız bağlantı veya speech başarısızsa HOLD ve açık fallback kararı.

**Manuel commit:** `S3.3 - Build standalone Wear OS capture experience`

## S3.4 — Durable Offline Queue, Sync & Quick Access

**Önerilen model / efor:** Standart / High (gerekirse mevcut üst seviye model ile hedefli fix)  
**Amaç:** Telefon ve saatte güvenilir local-first capture ve bağlantı geldiğinde otomatik senkronizasyon.

### Codex Prompt

```text
Implement S3.4 only. Read AGENTS.md, docs/api.md, the shared Kotlin core, mobile/wear apps and real offline recognition findings. Finish the native reliability layer with the smallest maintainable implementation. Use a durable per-app local queue (Room or another appropriate transactional Android persistence mechanism) and standard WorkManager network-constrained retry; share code between mobile and wear, but each device has its own local store. Avoid a companion-dependent sync service, polling daemon, WebSocket, foreground service or extra backend.

Persist the accepted capture locally before network submission or success feedback. Preserve its original UUID, captured_at, raw_text, display text and source across process death, restart and retry. Use a clear Pending state after local persistence, and mark Synced only after a valid server acknowledgement. Recover from timeout after server acceptance using the same UUID. Make queue drain concurrency-safe with unique work or an equivalent minimal mechanism. Retry on available network through WorkManager with appropriate backoff, and also on app startup/resume or explicit retry where useful. Treat authentication failures, permanent validation/conflict/deleted-ID responses differently from transient network/server failures; retain actionable failed items and avoid infinite rapid retry. Do not silently discard data, expose another owner's pending entries, or resurrect deleted records. Do not claim immediate background execution; document OS scheduling limits. Keep native inbox pending/synced presentation consistent with web behavior. Only cache what is necessary; offline editing/deleting previously synced records is not required.

Verify the watch can create a local typed capture without any internet/phone connection and sync it later when a usable network returns, without needing the mobile app to be open. For voice offline, use the proven on-device recognizer if available; if it is not available or cannot recognize offline, provide clear text fallback and report offline voice as unsupported/unverified on that device. Do not introduce retained audio, a cloud transcription service or a custom model without explicit product approval. Online voice capture must still work and preserve the transcript.

Add a small launch shortcut/deep link only if useful and low-risk; document setting Samsung Home double-press to DropI through the actual device settings when available. Do not implement hardware-button interception or elaborate Tiles. Ensure secure connection config is retained appropriately and not committed. Test durable storage, repeated ID, ack-loss recovery, retry/failure classes, pending state and queue restart using targeted unit/instrumentation tests as feasible. Build both APKs, report actual paths and results, provide short real-device airplane-mode/reconnect checks and identify unverified background execution. Do not stage, commit or push. Stop after S3.4.
```

### Hızlı manuel kontrol

- **CHATE DÖN — iki APK:** Yeni build'leri yükle. Telefonda ve özellikle saatte interneti kapat, bir metin Drop oluştur; saatte offline speech destekleniyorsa ayrıca ses Drop oluştur. Pending durumunu gör, uygulamayı kapat/aç ve kaydın durduğunu kontrol et.
- Bağlantıyı geri getir; önce uygulama kapalıyken OS'nin sync fırsatı vermesini gözle, sonra gerekirse açılış/retry ile doğrula. Web'de her ID tek kez, orijinal capture zamanı ile görünmeli. Manuel retry çalışıp background henüz gözlenmediyse ikisini ayrı raporla.
- Saat ayarlarında mümkünse Home çift basış → DropI. Gemini uzun basışını değiştirmiyoruz.

**PASS:** Kalıcı offline text queue, reconnect, dedup ve gerçek cihaz kanıtı. Offline voice ve background scheduling cihazda ayrıca doğrulanmalı; çalışmıyorsa kısıt/HOLD olarak saklanır, ürünün tam offline voice iddiası yapılmaz.

**Manuel commit:** `S3.4 - Add durable native offline capture and background sync`

**F3 kapanışı:** Android ve Wear APK'ları aynı API ile gerçekten kayıt oluşturmalı. Offline riskleri bir satırlık durum tablosuna yaz; küçük bug dışında yeni özellik geliştirme.

---

# F4 — Integration & Release Candidate (3 adım)

## S4.1 — iOS Web App & Apple Shortcuts Integration

**Önerilen model / efor:** Standart / Medium  
**Amaç:** Native Swift geliştirmeden gerçek iPhone uyumluluğu ve hızlı capture.

**CHATE DÖN — prompt öncesi:** iPhone'un mevcut iOS sürümünü ve gerçek HTTPS API adresini doğrula. Kestirmeler iPhone'da manuel oluşturulacak; Codex bir Apple Shortcut'ın cihazda kurulduğunu veya çalıştığını kendiliğinden varsayamaz. S1.2'deki HTTPS HOLD varsa burada çöz. Token'ı özel tut.

### Codex Prompt

```text
Implement S4.1 only. Read AGENTS.md, docs/api.md, the actual deployed/available HTTPS endpoint configuration, and the existing PWA. Make DropI usable on an iPhone without writing a native iOS app. Verify responsive Safari-friendly behavior, safe areas, keyboard interaction, owner login, text capture/inbox actions and home-screen web app metadata. Fix only concrete iOS compatibility issues; no broad redesign.

Create concise English documentation in shortcuts/ for two real Apple Shortcuts: DropI Text and DropI Voice. Specify actual action order, configurable HTTPS API URL and private bearer token input, stable UUID and ISO 8601 capture timestamp generated before submission, source=ios_shortcut, appropriate input_type, and the exact POST JSON from docs/api.md. Text accepts a short typed thought; Voice uses the system Dictate Text action, shows the actual final transcript for review/correction when supported by the action sequence, retains the original final transcript as raw_text, and submits the reviewed display text. Cancel or empty input must not create a record. Do not fake partial transcription support or package an unverifiable .shortcut file as working.

Design a minimal durable pending-file workflow using available Shortcuts file actions: save the full pending payload including original UUID and timestamp to a user-controlled local On My iPhone location before POST, retain it until confirmed server acknowledgement, and document retrying pending items on the next shortcut run or explicit retry. Do not put the device token inside queued JSON. Validate what is actually possible with the provided iOS/Shortcuts version; network action failures may terminate a shortcut, so persistence must happen before the request. If the needed actions/acknowledgement behavior are unavailable, clearly document the limitation and use the existing PWA offline text path as a fallback rather than promising unreliable automatic retry. Do not promise unattended iOS background sync. Include instructions for Home Screen and, when supported by the actual iOS version, lock-screen Shortcut control placement (or another quick access method). Do not assume an Action Button on the iPhone 13 Pro Max.

Add only minimal server/web adjustments that are justified by the existing API contract and actual iOS compatibility. Keep production credentials out of documentation, URLs, source and logs. Do not weaken auth/HTTPS to make Shortcuts work. Run relevant web/backend checks; provide the exact manual setup steps and expected server response, and explicitly separate documentation/build PASS from real iPhone verification. Do not stage, commit or push. Stop after S4.1.
```

### Hızlı manuel kontrol

- **CHATE DÖN — iPhone Kestirmeler:** Codex'in `shortcuts/` dokümanıyla iki kestirmeyi iPhone'da adım adım kur; mümkünse kilit ekranına birini ekle. Bir text ve bir voice kaydı gönder. Web Inbox'ta iOS kaynağını, ham transkripti ve zamanı kontrol et.
- Safari'de özel Inbox'ı aç, ana ekrana ekle; mobil görünüm ve düzenleme çalışıyor mu? Offline testte local queue gerçekten duruyor mu, bağlantı sonrası yeniden gönderim tek kayıt mı? Kestirme offline retry yapılamıyorsa PWA fallback'ini doğrula ve limitation kaydet.

**PASS:** Gerçek iPhone'dan HTTPS üzerinden capture ve Inbox; iki kestirmenin gerçek çalışması doğrulanmış. Offline retry doğrulanamıyorsa ilgili hedef HOLD, iOS arka plan sync zaten vaat edilmiyor.

**Manuel commit:** `S4.1 - Integrate iPhone web experience and capture shortcuts`

## S4.2 — Cross-Device Verification & Targeted Fixes

**Önerilen model / efor:** Standart / High  
**Amaç:** Yeni fonksiyon değil, bütünleşik akışın kanıtlanması ve kritik hataların düzeltilmesi.

### Codex Prompt

```text
Implement S4.2 only as a focused integration verification and fix pass. Read AGENTS.md, docs/api.md, all existing clients, and the actual manual evidence/known HOLD items supplied by the user. Do not start a feature expansion or refactor working code for style. Build the web app, run backend and client tests, build both native debug APKs, and exercise the real API with isolated test data. Reconcile findings with the existing release criteria.

Verify the capture contract end to end: authenticated create/list/edit/delete, raw_text immutability, timestamps/timezone and ordering, 10-minute micro-session boundary, source/input_type, duplicate retries, retry after edit/delete, and honest pending/synced/error state. Verify app reload/restart queue persistence, auth expiry and recovery, and retry after network failure. Check that the mobile and wear clients use the same contract and do not require the mobile app to relay the watch's requests. Verify the production web bundle does not include real secrets, that private routes reject unauthenticated access, and that any sample/demo data is isolated from personal data. Test only against an isolated database or explicitly designated test records, never bulk-modify personal records.

Fix only defects preventing the agreed MVP from working. Run targeted regressions after fixes. Provide a compact cross-device verification matrix for Web/Windows, Android, Wear OS and iOS: actual observed result versus tests or not verified. Record offline text, offline voice recognition, background sync, quick access and HTTPS separately. An emulator or automated test is not a physical-device result. If an offline voice capability is not available, report the specific limitation and working fallback; do not implement new audio storage/transcription without approval. Do not conceal incomplete requirements or mark every cell PASS automatically.

Report Status PASS/HOLD, changed files, commands and real results, open blockers, and the shortest physical-device checklist. Do not stage, commit, push or deploy unrelated changes. Stop after S4.2.
```

### Hızlı manuel kontrol

- Web → Android → Wear → iPhone'dan birer benzersiz kısa Drop gönder. Aynı özel Inbox'ta dört kaydı kaynak ve zaman bilgileriyle gör. Birini düzenle; başka cihazdan yeniden yükleyince raw ve düzenlenmiş metin doğru mu? Kopyala/sil çalışıyor mu?
- Saatte offline kayıt + yeniden bağlantı senaryosunu bir kez tekrarla; duplicate yok. Varsa kalan platform HOLD'larını gerçek cihazda kapat.

**PASS:** Test/build'ler yeşil, dört platformun gerçek temel akışı kanıtlı, veri kaybı veya auth açığı yok. Doğrulanmamış offline/quick-access durumları açıkça raporlanır. Temel capture/sync hatası varsa HOLD.

**Manuel commit:** `S4.2 - Verify cross-device capture and fix integration defects`

## S4.3 — Technical Release Candidate & Reusable Foundation

**Önerilen model / efor:** Standart / Medium  
**Amaç:** Teknik fazları kapat, ikinci proje için temiz temel bırak, UX polish'e geçilebilsin.

### Codex Prompt

```text
Implement S4.3 only. Read AGENTS.md, docs/api.md, current repository state and S4.2 verification matrix. Prepare the v0.1 technical release candidate of DropI without adding new product features or performing a visual redesign. Review only release-relevant issues: reproducible setup, real build outputs, authentication, data integrity, private/demo separation, and accurate documentation. Do not restructure the repository just for a hypothetical second project.

Update the English README with the product story (ADHD-friendly, low-friction cross-device thought capture; no medical claims), architecture diagram, current implemented platform support, precise local run/build commands, environment placeholders, Android/Wear debug APK build/install steps, iOS Shortcuts/PWA setup link, deployment notes, and verified limitations. Distinguish native Android/Wear OS from iOS PWA/Shortcuts and Windows web access. Do not claim store publication, native iOS, AI, instant background sync, full offline speech, or a feature that has not been verified. Provide a concise reuse note for a future independent voice-journal app: capture API, authentication, persistence, Kotlin core, speech and web foundation are candidates for copying; product rules, AI journal generation and databases remain independent. Do not implement the journal app.

Confirm a single reproducible FastAPI/SQLite + web build deployment configuration and the agreed external HTTPS target if available. For a public portfolio preview, provide a clearly marked read-only demo using synthetic fixture content only, isolated from personal data and without a device token or access to private endpoints. If a live demo cannot be safely hosted in the time budget, document an honest screenshot/video demo instead; never publish the owner's inbox. Do not invent screenshots, device verification, links, test numbers or deployment success. Make only small release-blocking fixes. Add a short technical release checklist and status record in docs/ with exact verified devices/conditions from the user, remaining HOLD items, and future optional features clearly out of v0.1.

Run final targeted backend tests, web typecheck/build/tests and both native debug builds with actual commands. Ensure gitignore and tracked files exclude credentials, private DBs, signing material, local cache and user data. Inspect real output paths and report a short release decision with local/external URLs only when observed, APK paths, tests, blockers and next manual action. Do not auto-commit, push, tag, publish, provision or deploy without explicit authorization. Stop after S4.3; UX polish is a separate phase.
```

### Hızlı manuel kontrol

- README'yi aç; gerçek desteklenen platformlar, kurulum ve kısıtlar doğru mu? Git diff'te secret/kişisel veri yok mu? Public demo varsa özel Inbox'tan tamamen ayrı mı?
- **CHATE DÖN — teknik kapanış:** Son build/test raporunu, gerçek cihaz durum tablosunu ve açık HOLD'ları gönder. HTTPS/public demo gerekliliğini son kez doğrula. Teknik release kararı burada verilecek.

**PASS:** Çalışır web ve iki native APK; iPhone uyumlu gerçek capture; ana dört platformdan ortak havuz kanıtı; güvenli erişim; tekrar üretilebilir build ve doğru İngilizce dokümantasyon. Gerçek cihaz/HTTPS alt hedefi açık kaldıysa tam PASS değil; kapsam azaltımı kullanıcı tarafından açıkça onaylanır ve release notunda belirtilir. Kod hazır olsa bile eksik doğrulamaya "verified" deme.

**Manuel commit:** `S4.3 - Prepare technical v0.1 release candidate`

---

# Phase X — UX & Visual Polish (ayrı sohbet; şimdi uygulanmayacak)

Teknik release candidate sonrasında gerçek ekran görüntüleri üzerinden ilerle. Nihai görsel kimliği teknik fazlarda zorla kilitleme. Kullanıcı gerekirse `_temp/references/` klasörüne referans ekran görüntüsü/asset bırakır; klasör varsayılan olarak Git dışı tutulur. Kullanılacak özgün üretim asset'lerini sonradan uygun proje dizinine taşı. Referans görsellerdeki kişisel bilgi veya lisanssız varlıkları yayınlama.

| Olası adım | Çalışma alanı | Önerilen manuel commit |
|---|---|---|
| SX.1 | Visual identity, references, design tokens | `SX.1 - Refine DropI visual identity` |
| SX.2 | Web & Android UI refinement, interaction states | `SX.2 - Polish web and mobile experience` |
| SX.3 | Wear OS round layout, capture feedback, subtle motion | `SX.3 - Polish wearable capture experience` |
| SX.4 | Actual device screenshots, portfolio assets, final release | `SX.4 - Prepare portfolio visuals and final release` |

Bu dört satır birer zorunlu prompt değildir. 2–4 iterasyona birleştirilebilir. Promptlar o aşamada mevcut UI ve kullanıcının referansları üzerinden İngilizce yazılacak. Her görsel iterasyonda sadece etkilenen build/test + kısa gerçek ekran kontrolü yap; manuel commit protokolü korunur. Animasyonlar capture hızını düşürmemeli; accessibility/reduced motion korunmalı. Native uygulamaların ekranlarını web mockup olarak üretip gerçek cihazmış gibi sunma.

**Portföy gösterimi:** Gerçek Galaxy Watch'ta kısa voice capture → Android veya web Inbox'ta aynı kayıt → iPhone/desktop görünümü. Gerçek ekran görüntüleri, kısa demo videosu, İngilizce README ve repo linki. Private içerik veya token göstermeden, demo için uydurma fakat açıkça örnek olarak etiketlenmiş metinleri kullan. Release adı/etiket/push yalnızca kullanıcı kararıyla.

# Teknik geliştirme sohbeti için handoff

Bu MD dosyası teknik sohbetin ana planı olarak kullanılır. Yeni sohbete dosyayı yükle ve aşağıdaki mesajı gönder. Teknik sohbet tek adım odağında ilerleyecek; bu genel planlama sohbeti ürün kararları için kalacak.

```text
Bu sohbet DropI v0.1 teknik geliştirmesi içindir. Ekteki Master Development Plan ana çalışma sözleşmemizdir. GitHub reposunu ve yerel klasörü oluşturdum; gerçek konum ve branch bilgilerini gerekirse paylaşacağım. S0.1'den başlayalım. Her seferinde yalnızca mevcut adımı ele al. İngilizce Codex promptu ve önerilen model/efor, kısa Türkçe manuel kontrol, PASS/HOLD değerlendirmesi ve İngilizce commit mesajı kullan. Codex otomatik commit/push yapmayacak; her adımda manuel commit alacağım. Çıktıları gönderdiğimde kapsam dışı audit/refactor yapma; yalnızca gerekli düzeltme promptunu ver. Android Studio, gerçek APK, Watch ADB, iOS Shortcuts veya hosting kararı gereken yerde dur ve bana cihaz/ortam özelinde yardım et. 13 teknik adımın ardından UX polish için ayrı sohbet açacağız. Öncelik: gerçek ortak havuz, temiz ve taşınabilir küçük backend, gerçek Android/Wear OS uygulamaları, iPhone PWA/Shortcuts, iyi temel UX ve hızlı portföy release. AI, native Windows, Rainmeter ve ESP bu teknik kapsamın dışında. S0.1 promptunu hazırlayıp başlatalım.
```

## Release kontrol listesi

- [ ] S0.1 / S1.1 / S1.2 — repo, backend, auth, deployment readiness
- [ ] S2.1 / S2.2 / S2.3 — responsive web, gerçek Inbox, PWA/queue
- [ ] S3.1 / S3.2 / S3.3 / S3.4 — Android ve Wear APK, gerçek capture, native offline sync
- [ ] S4.1 / S4.2 / S4.3 — iOS, gerçek dört platform doğrulaması, teknik release candidate
- [ ] Phase X — UX polish ve gerçek cihaz portföy görselleri (ayrı süreç)

**Durma kuralı:** Portföye hazır çalışan v0.1 elde edildiğinde geliştirmeyi durdur. Sonraki özellikleri yalnızca gerçek kullanım ihtiyacı doğarsa düşün. DropI'nin teknik başarısı çok sayıda özelliği olması değil, hızlı ve güvenilir capture'ın cihazlar arasında çalışmasıdır.

## Planın dayanağı ve açık varsayımlar

Bu doküman, 23.09.2026 tarihli `DropI-v0.1-Genel-Plan-guncel-v3(1).md` dosyasındaki ürün amacı, ham içerik, ortak havuz, offline-first ve 10 dakikalık mikro oturum kurallarını; 28.11.2026 tarihli portföy odaklı yeni kapsam ve dört fazlı çalışma biçimiyle birleştirir. Yeni Android native kapsamı ve ayrı UX polish bu konuşmadaki güncel kararlardır. Windows hotkey, Rainmeter ve donanım deneyleri ertelenmiştir. React/TypeScript/Vite, Kotlin modül ayrımı, tek servisli deployment, ID-only tombstone ve IndexedDB/WorkManager önerileri bu planın teknik seçimleridir; yeni gereksinim olarak kapsam büyütmek için kullanılmamalıdır. Gerçek repo konumu, domain/hosting, SDK/JDK, cihaz ses tanıma davranışı ve Codex model menüsü henüz doğrulanmadığından ilgili adımlarda netleştirilecektir.
