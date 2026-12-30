# Deployment Guide — BriefReady (Judge & Public Access)

BriefReady is a stateless two-service application (`frontend` + `backend`) with no database or Redis dependencies.

## Required Environment Variables

### Backend Runtime
| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `GEMINI_API_KEY` | **Yes** (production) | `""` | Google Gemini API key supplied at runtime (never committed). |
| `CORS_ALLOWED_ORIGINS` | **Yes** (public) | `http://localhost:5173` | Comma-separated frontend origins (e.g., `https://briefready.example.com`). Supports wildcard patterns (`https://*.vercel.app`). |
| `APP_ENV` | No | `local` (`docker` in Compose) | Environment label returned by `GET /api/v1/health`. |
| `PORT` / `SERVER_PORT` | No | `8080` | HTTP listen port (`SERVER_PORT` overrides `PORT`). |
| `GEMINI_MODEL` | No | `gemini-2.5-flash` | Gemini model ID. |
| `GEMINI_API_BASE_URL` | No | `https://generativelanguage.googleapis.com/v1beta` | Gemini API base URL. |
| `FORWARD_HEADERS_STRATEGY` | No | `framework` | Honors `X-Forwarded-Proto` / `X-Forwarded-Host` behind HTTPS reverse proxies. |
| `RATE_LIMIT_ENABLED` | No | `true` | Enables per-client per-minute rate limiting (`ApiRateLimitFilter`). |
| `RATE_LIMIT_AI_PER_MINUTE` | No | `60` | Max AI-backed endpoint calls per client per minute (`429` beyond quota). |
| `RATE_LIMIT_API_PER_MINUTE` | No | `240` | Max non-AI API calls per client per minute (`429` beyond quota). |
| `SPRING_PROFILES_ACTIVE` | No | `""` | Leave empty in production for `GeminiAiProvider`; set `dev` only for mock responses. |

### Request & Timeout Limits (Built-In)
- **Request Payload:** `AnalyzeRequest.originalRequest` enforces `10–20,000` characters (`400 Bad Request` otherwise); bounded DTO collections (`<= 20..200` items), Tomcat `max-http-form-post-size` / `max-swallow-size` and Nginx `client_max_body_size` capped at `256KB`/`256k`.
- **Gemini Timeouts & Payload Bounds:** Connect timeout `10s` (`<= 60s`), read timeout `30s` (`<= 120s`), max serialized AI input context `80,000` characters, and max AI JSON response `100,000` characters.

### Frontend Build
| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `VITE_API_BASE_URL` | **Yes** (public) | `http://localhost:8080` | Public HTTPS URL of the deployed backend API, baked into `frontend/dist` during `npm run build` / `docker build`. |

## Option A — Docker Compose (Single Host / VM behind HTTPS Reverse Proxy)

1. Copy `.env.example` to `.env` and set production values:
   - `GEMINI_API_KEY=<real_key>`
   - `CORS_ALLOWED_ORIGINS=https://<your-frontend-domain>`
   - `VITE_API_BASE_URL=https://<your-api-domain>`
2. **Build and validate configuration:**
   ```bash
   docker-compose config --quiet
   docker-compose up -d --build --wait
   ```
3. Terminate TLS/HTTPS at your reverse proxy (Caddy, Nginx, or cloud load balancer) forwarding:
   - `https://<your-frontend-domain>` -> `http://127.0.0.1:5173`
   - `https://<your-api-domain>` -> `http://127.0.0.1:8080`

## Option B — Managed Cloud Platforms (No Extra Infrastructure)

- **Backend (`backend/Dockerfile`):** Deploy to Render, Railway, Cloud Run, or Fly.io. Set `GEMINI_API_KEY`, `CORS_ALLOWED_ORIGINS=https://<frontend-url>`, and `APP_ENV=production`. Platform provides managed HTTPS and injects `PORT` automatically.
- **Frontend (`frontend/` or `frontend/Dockerfile`):** Deploy static `dist/` (Vite build with `npm ci && npm run build`) to Vercel, Netlify, or Cloudflare Pages (or containerize via `frontend/Dockerfile`). Set `VITE_API_BASE_URL=https://<backend-url>` at build time. Ensure both frontend and backend use `https://` to avoid mixed-content blocks.

## Post-Deployment Verification

1. **Health endpoint:** `GET https://<backend-url>/api/v1/health` -> HTTP `200` with `status: "UP"` and `aiMode: "LIVE"`.
2. **CORS:** `OPTIONS https://<backend-url>/api/v1/briefs/analyze` with `Origin: https://<frontend-url>` -> `Access-Control-Allow-Origin: https://<frontend-url>` (and no credentials header leakage).
3. **Production frontend:** Open `https://<frontend-url>/` -> confirms `Service Online`, `Live AI`, and runs the 7-step guided workflow cleanly.
4. **API errors & rate limits:** Invalid payloads (`<10` chars) return HTTP `400` (`ApiErrorResponse`); excess burst calls return HTTP `429` with `Retry-After`; missing/invalid AI provider responses return safe `502`/`503` JSON without exposing secrets.
