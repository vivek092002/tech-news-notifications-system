# Agent Handoff & Change Log

This file tracks all architectural decisions, created/modified files, configuration, and verification status for the **TLDR.tech NewsFeed PWA + Spring Boot** project so any agent can resume work immediately.

---

## 1. Project Overview
- **Goal:** Scrape `https://tldr.tech/` (`https://tldr.tech/api/latest/tech`) for new tech news articles, summarize each in ~50 words via Gemini API, send a Web Push notification to mobile devices, and open the full news article when the notification is tapped.
- **FigJam Design Board:** https://www.figma.com/board/SZLolLJl61S0g9M18JtNNY
- **Stack:**
  - **Backend:** Spring Boot 3.4.4 (Maven, Java 21 target, running on Homebrew OpenJDK 25.0.1), Jsoup, `nl.martijndwars:web-push` + `httpclient:4.5.14`, BouncyCastle, Spring Data JPA (H2 local / PostgreSQL prod), Gemini REST API (`gemini-2.5-flash`).
  - **Frontend:** React 19 + Vite PWA (`manifest.json`, `public/sw.js` Service Worker, VAPID Web Push subscription, News Feed & `/news/:id` Reader View).
- **Environment:**
  - `JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.1/libexec/openjdk.jdk/Contents/Home`
  - Maven: `3.9.11`, Node: `v25.1.0`, npm: `11.6.2`

---

## 2. Files Created & Modified

### Root
- `AGENT_HANDOFF.md` — This handoff & changelog file.

### Backend (`backend/`)
- `backend/pom.xml` — Maven project (Spring Web, Data JPA, H2, PostgreSQL, Jsoup, Web-Push, `org.bitbucket.b_c:jose4j:0.7.9` for compile-time `JoseException`, Apache HttpClient, BouncyCastle).
- `backend/src/main/resources/application.yml` — Config for port `8080`, H2 local DB (`./data/newsfeed`), Postgres env overrides, `GEMINI_API_KEY`, `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `FRONTEND_URL`, and `app.tldr.url`.
- `backend/src/main/java/com/newsfeed/NewsfeedApplication.java` — Main Spring Boot entrypoint with `@EnableScheduling`.
- `backend/src/main/java/com/newsfeed/config/CorsConfig.java` — CORS config for `/api/**`.
- `backend/src/main/java/com/newsfeed/config/WebPushConfig.java` — Registers BouncyCastle provider and configures `PushService` bean.
- `backend/src/main/java/com/newsfeed/model/Article.java` — JPA entity (`id`, `urlHash`, `sourceUrl`, `title`, `summary50w`, `fullContent`, `createdAt`).
- `backend/src/main/java/com/newsfeed/model/PushSubscriptionEntity.java` — JPA entity (`id`, `endpoint`, `p256dh`, `auth`, `createdAt`).
- `backend/src/main/java/com/newsfeed/repository/ArticleRepository.java` — `existsByUrlHash`, `findTop30ByOrderByCreatedAtDesc`.
- `backend/src/main/java/com/newsfeed/repository/PushSubscriptionRepository.java` — `findByEndpoint`.
- `backend/src/main/java/com/newsfeed/service/SummarizerService.java` — Calls Gemini `generateContent` REST API for 40–50 word summary with extractive fallback.
- `backend/src/main/java/com/newsfeed/service/PushNotificationService.java` — Sends VAPID Web Push notifications via `PushService` and cleans up 404/410 expired subscriptions.
- `backend/src/main/java/com/newsfeed/service/TldrScraperService.java` — Scrapes `https://tldr.tech/api/latest/tech` (`article.mt-3`), skips `(Sponsor)` and `advertise.tldr.tech`, strips `utm_*` params, hashes URL (SHA-256), fetches full article text, summarizes, saves, and pushes alerts.
- `backend/src/main/java/com/newsfeed/service/ScraperScheduler.java` — `@Scheduled` poller every 2 minutes (`app.tldr.poll-interval-ms`).
- `backend/src/main/java/com/newsfeed/controller/NewsController.java` — `GET /api/news`, `GET /api/news/{id}`, `POST /api/scrape`.
- `backend/src/main/java/com/newsfeed/controller/PushController.java` — `GET /api/push/public-key`, `POST /api/push/subscribe`, `POST /api/push/test`.

### Frontend (`frontend/`)
- `frontend/package.json` — React 19 + Vite 6.
- `frontend/vite.config.js` — Vite config with `allowedHosts: true` (for Cloudflare Tunnel) and `/api` proxy to `http://localhost:8080`.
- `frontend/index.html` — PWA meta tags, manifest, and icon links.
- `frontend/public/manifest.json` — Standalone PWA manifest.
- `frontend/public/sw.js` — Service worker handling `push` and `notificationclick` (navigates/opens `/news/:id`).
- `frontend/public/icon.svg` — App icon.
- `frontend/src/api.js` — API client + VAPID base64-to-Uint8Array helper.
- `frontend/src/main.jsx` — Registers `/sw.js` and mounts React app.
- `frontend/src/App.jsx` — News feed, "Enable Mobile Alerts" button, "Check Now" manual scrape trigger, and `/news/:id` reader view.
- `frontend/src/App.css` — Dark-mode responsive mobile-first styling.

---

## 3. Environment Variables & Run Commands

### Generate VAPID Keys (once)
```bash
npx web-push generate-vapid-keys
```

### Run Backend
```bash
export JAVA_HOME=/opt/homebrew/Cellar/openjdk/25.0.1/libexec/openjdk.jdk/Contents/Home
export GEMINI_API_KEY="your-key"
export VAPID_PUBLIC_KEY="your-public-key"
export VAPID_PRIVATE_KEY="your-private-key"
mvn -f backend/pom.xml spring-boot:run
```

### Run Frontend
```bash
cd frontend
npm run dev
```

---

## 4. Verification Status
- [x] `mvn -f backend/pom.xml clean compile` — **PASSED** (`BUILD SUCCESS`, 13 source files compiled)
- [x] `cd frontend && npm install && npm run build` — **PASSED** (`vite build` succeeded, 30 modules transformed)
