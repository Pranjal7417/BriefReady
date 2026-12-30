# API Documentation — BriefReady (v1 & v2)

Complete reference for all implemented stateless REST endpoints under `/api/v1` (OpenAPI JSON at `/v3/api-docs`, Swagger UI at `/swagger-ui.html`). See [API_CONTRACT.md](API_CONTRACT.md) and [examples/](examples/) for detailed DTO field tables and sample JSON payloads.

## Implemented Endpoints

| Method | Path | Purpose | Quota Bucket |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/health` | Service status, version, environment, timestamp, and `aiMode` (`DEMO`, `LIVE`, `LIVE_UNCONFIGURED`) | Exempt |
| `POST` | `/api/v1/briefs/analyze` | Extract & verify requirements, contradictions, evidence offsets, deliverables, questions, draft brief, and 6-dimension readiness | AI (`60/min`) |
| `POST` | `/api/v1/briefs/questionnaire` | Generate adaptive project-specific questionnaire (`SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `TEXT`, `NUMBER`, `DATE`) from unclear/missing/conflicting items and prior answers | AI (`60/min`) |
| `POST` | `/api/v1/briefs/questionnaire/validate` | Validate submitted answers against question constraints and separate provenance (`originalClientConfirmed`, `userProvidedDecisions`, `clientApprovedDecisions`, `aiRecommendations`, `unresolvedDecisions`) | API (`240/min`) |
| `POST` | `/api/v1/briefs/refine` | Statelessly refine `BriefAnalysisResponse` from validated answers, detect new conflicts, filter genuinely resolved questions, and compute before/after readiness | API (`240/min`) |
| `POST` | `/api/v1/briefs/guidance` | Generate 6-layer advisory tech stack guidance + beginner explanations + payment-only guidance tailored to `DeveloperPreferences` | AI (`60/min`) |
| `POST` | `/api/v1/briefs/guidance/explain` | Generate plain-language independent explanations per technology (`whatItIs`, `projectSpecificUse`, `advantages`, `limitations`, `beginnerExplanation`) | AI (`60/min`) |
| `POST` | `/api/v1/briefs/guidance/payments` | Compare payment gateways (`Razorpay`, `Cashfree`, `Stripe`, `PayPal`, etc.) strictly when payment scope applies; empty for non-payment projects | API (`240/min`) |
| `POST` | `/api/v1/briefs/guidance/validate-stack` | Validate compatibility across `RECOMMENDED`, `ALTERNATIVE`, and `CUSTOM` selections while keeping AI advice distinct from `userApprovedTechnicalDecisions` | API (`240/min`) |
| `POST` | `/api/v1/briefs/blueprint` | Generate `DevelopmentBlueprintResponse` (`architecture`, `modules`, `workflows`, `dataRequirements`, `security`, `testing`, `unresolvedDecisions`) | API (`240/min`) |
| `POST` | `/api/v1/briefs/prompt` | Generate a sanitized single Markdown coding prompt (`MASTER` / target mode) excluding unapproved items and labeling unresolved items | API (`240/min`) |
| `POST` | `/api/v1/briefs/prompts/phased` | Split a blueprint into dependency-ordered `PHASE-1`..`PHASE-5` prompts bounded by `maxCharsPerPrompt` (`400..3000`) with stop instructions | API (`240/min`) |
| `POST` | `/api/v1/briefs/prompts/customized` | Unified endpoint returning tool customization boundaries (`ANTIGRAVITY`, `CURSOR`, `CLAUDE_CODE`, `CODEX`, `GITHUB_COPILOT`, `GENERIC`) plus either `masterPrompt` or `phaseWisePrompts` | API (`240/min`) |

## Security, Validation & Rate Limiting Behavior

- **Standard Error Schema (`ApiErrorResponse`):**
  - `400 Bad Request`: Jakarta validation / DTO invariant violations (`validationErrors` map) or malformed JSON.
  - `429 Too Many Requests`: Returned by `ApiRateLimitFilter` with `Retry-After: 60`, `X-RateLimit-Limit`, and `X-RateLimit-Remaining` headers when per-client per-minute quotas are exceeded.
  - `502 Bad Gateway`: Missing `GEMINI_API_KEY`, schema validation failure, or disallowed `functionCall`/`executableCode` response from upstream Gemini (never falls back to mock responses in production profiles).
  - `503 Service Unavailable`: Retryable Gemini timeout (`10s` connect / `30s` read) or upstream HTTP `429`/`5xx`.
- **Tamper & XSS Guards:**
  - `clientApproved: true` is rejected unless `status == ANSWERED` and `respondentRole == CLIENT`.
  - `PaymentGatewayOption.officialDocsUrl` enforces `https://` (`@AssertTrue`) on backend DTOs and safe-protocol checking on frontend links.
  - Prompt generation sanitizes untrusted project/note inputs via `GeneratedPromptSafetySupport` and includes explicit passive no-auto-execute guardrails.
