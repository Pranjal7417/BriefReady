# AI Disclosure — BriefReady

**Project:** BriefReady (HackTheFuture Hackathon 2026)  
**Team:** 404 Brain Cells  
**Institution:** DIT University, Dehradun

## Origin & Pre-Build-Window Disclosure

- **Fresh Repository Origin:** BriefReady was initialized from an empty repository on `2026-12-26` (`Phase 1.1`) specifically for HackTheFuture Hackathon 2026.
- **Pre-Build-Window Work:** Zero pre-build-window application code, UI templates, backend modules, or external project source code (including UniFlow) were reused. All source files, tests, Dockerfiles, and documentation in `backend/`, `frontend/`, `docs/`, and root configuration files were authored during the documented phases below.

## Development Assistance Log

- **2026-12-26 — Phase 1.1 (Repository & Planning Initialization):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated the initial fresh directory placeholders (`backend/`, `frontend/`, `docs/`), `.gitignore`, `.env.example`, and initial drafts of `README.md`, `ARCHITECTURE.md`, `ROADMAP.md`, `PROJECT_STATUS.md`, and `AI_DISCLOSURE.md` based on team-specified requirements and stack constraints.
  - **Human Responsibility:** Team 404 Brain Cells defines all product goals, architectural decisions, verification, and subsequent implementation. No existing codebase (such as UniFlow) was reused.
- **2026-12-26 — Phase 1.2 (Backend Foundation):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated the Spring Boot Maven backend skeleton under `backend/` (`com.briefready`), environment-based configuration, `RestClientConfig`, `OpenApiConfig`, `WebConfig`, `GlobalExceptionHandler`, `HealthController`, and initial JUnit/MockMvc tests; verified via `mvn test` and live server startup.
- **2026-12-26 — Phase 1.3 (Frontend Foundation):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated the React, TypeScript, Vite, and Tailwind CSS frontend foundation under `frontend/` including reusable UI components (`Button`, `Card`, `Badge`, `Textarea`), centralized Axios client, backend health check hook/UI states, and Vitest tests; verified via `vitest run` and `tsc -b && vite build`.
- **2026-12-27 — Phase 1.4 (API Contracts and Data Models):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated strongly typed backend DTOs/enums with Jakarta Validation, matching frontend TypeScript interfaces, `docs/API_CONTRACT.md`, example JSON contracts, and DTO validation tests; verified via `mvn test`, `vitest run`, and `tsc -b && vite build`.
- **2026-12-27 — Phase 2.1 (AI Provider SPI):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated provider-independent `AiProvider` interface, `AiProviderException`, and `AiProviderSpiTest` under `com.briefready.ai`; verified via `mvn test` (`12/12` tests passing).
- **2026-12-27 — Phase 2.2 (Mock AI Provider):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated `MockAiProvider` (`@Profile({"dev", "test"})`) and `MockAiProviderTest` under `com.briefready.ai`; verified via `mvn test` (`15/15` tests passing).
- **2026-12-27 — Phase 2.3 (Gemini Provider):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated `GeminiAiProvider`, `GeminiSchemaBuilder`, and `GeminiAiProviderTest` using Spring `RestClient` and `MockRestServiceServer`; verified via `mvn test` (`22/22` tests passing).
- **2026-12-27 — Phase 2.4 (Analyze API):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated `BriefAnalysisService`, `BriefController` (`POST /api/v1/briefs/analyze`), `GlobalExceptionHandler` `AiProviderException` mapping, `BriefControllerIntegrationTest`, and `BriefControllerErrorHandlingTest`; verified via `mvn test` (`30/30` tests passing).
- **2026-12-27 — Phase 3.1 (Requirement Extraction):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated `ExtractionCategory`, evidence-grounded extraction verification in `BriefAnalysisService`, updated `GeminiAiProvider` extraction categories, and added `BriefAnalysisServiceTest`; verified via `mvn test` (`34/34` tests passing).
- **2026-12-27 — Phase 3.2 (Requirement Classification):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated `EvidenceMatcher`, deterministic `RequirementClassifier` with deliverable guards for `MISSING` items, `BriefAnalysisService` integration, and `RequirementClassificationTest`; verified via `mvn test` (`38/38` tests passing).
- **2026-12-27 — Phase 3.3 (Evidence Validation):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Added `EvidenceMatcher.findSpan`, `EvidenceValidator`, deliverable grounding guards for unsupported requirements, and `EvidenceValidationTest` (valid, missing, and altered quotes); verified via `mvn test` (`41/41` tests passing).
- **2026-12-27 — Phase 3.4 (Brief Generation):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated deterministic `BriefGenerator` (`DraftBrief`, confirmed deliverables checklist, constraints, timeline, acceptance criteria, and `"To be confirmed"` rules) wired into `BriefAnalysisService` plus `BriefGenerationTest`; verified via `mvn test` (`44/44` tests passing).
- **2026-12-27 — Phase 3.5 (Clarification Questions & Readiness Assessment):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated request-grounded `ClarificationQuestionGenerator` (`HIGH`/`MEDIUM`/`LOW`), deterministic 6-dimension `ReadinessAssessor`, `BriefAnalysisService` wiring, and `ClarificationAndReadinessTest`; verified via `mvn test` (`47/47` tests passing).
- **2026-12-27 — Phase 4.1 (Frontend Analysis Integration):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Connected React frontend to `POST /api/v1/briefs/analyze` via `briefs.ts`, `useBriefAnalysis.ts`, `client.ts` validation-error extraction, `App.tsx` loading/error/summary states, and Vitest tests; verified via `vitest run` (`11/11` tests) and `tsc -b && vite build`.
- **2026-12-27 — Phase 4.2 (Analysis Results UI):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Built modular Analysis Results UI (`BriefResultsView`, `ReadinessPanel`, `DraftBriefPanel`, `RequirementsSection`, `DeliverablesAndQuestionsPanel`, `EvidenceAndOriginalPanel`) and `BriefResultsView.test.tsx`; verified via `vitest run` (`12/12` tests) and `tsc -b && vite build`.
- **2026-12-27 — Phase 4.3 (Human Editing & Copyable Output):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Added `briefFormatters.ts`, inline editing in `DraftBriefPanel` and `DeliverablesAndQuestionsPanel`, `"User Added"` / `"Human Edited"` distinction, Copy Brief / Checklist / Questions, Reset Analysis, and Vitest tests; verified via `vitest run` (`16/16` tests) and `tsc -b && vite build`.
- **2026-12-27 — Phase 5.1 (Contradiction Detection):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Generated `ContradictionDetector`, wired neutral conflict handling and `HIGH`-priority clarification questions into `BriefAnalysisService` and `ClarificationQuestionGenerator`, updated `GeminiAiProvider` prompt, and added `ContradictionDetectionTest`; verified via `mvn test` (`51/51` tests passing).
- **2026-12-27 — Phase 5.2 (Evidence Integrity Improvement):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Enhanced `EvidenceMatcher` (word-boundary and negation-aware clause polarity checks), `EvidenceValidator` (ordered highlighting spans and link filtering), `RequirementClassifier` (negation downgrades and deliverable blocking), and added `EvidenceIntegrityImprovementTest`; verified via `mvn test` (`53/53` tests passing).
- **2026-12-27 — Phase 5.3 (Final Readiness Improvement):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Refined clarification prioritization in `ClarificationQuestionGenerator` (`HIGH`/`MEDIUM`/`LOW`), added per-dimension `reasons` to `ReadinessAssessment` and `ReadinessAssessor`, updated `MockAiProvider`, `BriefAnalysisService`, `ClarificationAndReadinessTest`, and `BriefControllerIntegrationTest`; verified via `mvn test` (`53/53` tests passing).
- **2026-12-27 — Phase 6.1 (AI Security):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Hardened `GeminiAiProvider`, `BriefAnalysisService`, `AppProperties.GeminiProperties`, and `GlobalExceptionHandler` for untrusted-input isolation, tool-execution prevention, output validation, size bounds, secret masking/redaction, and bounded timeouts, plus `AiSecurityTest`; verified via `mvn test` (`58/58` tests passing).
- **2026-12-27 — Phase 6.2 (Backend Verification):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Fixed word-boundary quote truncation in `MockAiProvider.extractLeadingQuote` discovered during live HTTP workflow testing and updated `BriefControllerIntegrationTest`; verified `mvn clean test` (`58/58` passing) and live `POST /api/v1/briefs/analyze` execution.
- **2026-12-27 — Phase 6.3 (Frontend Verification):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Fixed stale copy-button state reset and user-added edit tracking in `BriefResultsView`, expanded `BriefResultsView.test.tsx` and `App.test.tsx` across all 8 frontend verification areas; verified via `vitest run` (`17/17` passing) and `tsc -b && vite build`.
- **2026-12-27 — Phase 7.1 (Dockerization):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Created `backend/Dockerfile`, `backend/.dockerignore`, `frontend/Dockerfile`, `frontend/.dockerignore`, `frontend/nginx.conf`, and `docker-compose.yml` (`backend` and `frontend` only, no PostgreSQL or Redis); verified `docker compose config --quiet`, image builds, container startup/healthchecks (`briefready-backend` and `briefready-frontend` both `healthy` with `SERVER_PORT=18080` due to pre-existing host `8080` listener), HTTP responses, and `docker compose down`.
- **2026-12-27 — Phase 7.2 (End-to-End Verification):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Verified `mvn -o test` (`58/58` backend tests), `npx vitest run` (`17/17` frontend tests), `npm run build` (`tsc -b && vite build`, `105` modules), and live browser end-to-end workflow against Spring Boot (`port 18080`, `dev` profile) and Vite (`http://localhost:5173/`); updated [PROJECT_STATUS.md](file:///d:/BriefReady/PROJECT_STATUS.md) and `AI_DISCLOSURE.md`.
- **2026-12-27 — Phase 7.3 (Judge-Accessible Deployment):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Updated `AppProperties`, `WebConfig`, `application.yml`, `frontend/nginx.conf`, `frontend/src/App.tsx`, `.env.example`, and `README.md`; added `CorsConfigurationTest` and `docs/DEPLOYMENT.md`; verified `mvn -o clean test package` (`61/61` tests), `vitest run` (`17/17`), `tsc -b && vite build`, and production container/JAR runtime checks for health, CORS, HTTPS proxy forwarding, security headers, and error responses.
- **2026-12-27 — Phase 8 & 8.1 (Final MVP Verification & UI Display Gaps):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Re-verified full backend (`61/61`) and frontend (`17/17`) suites, desktop/mobile responsive production preview UI, updated `README.md`, `ARCHITECTURE.md`, and `PROJECT_STATUS.md`; closed UI display gaps via `ContradictionsPanel`, `ReadinessPanel` dimension reasons, and `BriefResultsView.test.tsx` (`18/18` Vitest tests, `tsc -b && vite build` passing).
- **2026-12-27 — Phase 8.2 & 8.3 (Live Gemini Check & Repository Preparation):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Checked environment/workspace for `GEMINI_API_KEY` (unconfigured locally; verified real `GeminiAiProvider` returns safe `502` without falling back to mock data), audited `.gitignore`, `git status`, secret hygiene, `README.md` setup instructions, and updated `AI_DISCLOSURE.md`.
- **2026-12-29 — Phases 11.1–11.7 (BriefReady 2.0 Questionnaire & Brief Refinement):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Created `BRIEFREADY_V2_PLAN.md`; implemented stateless interactive questionnaire DTOs, Gemini & deterministic mock questionnaire generation (`/api/v1/briefs/questionnaire`) with conditional follow-up branching (`ConditionalFollowUpSupport`), provenance-strict validation (`/questionnaire/validate`), and brief refinement with transparent readiness recalculation (`/api/v1/briefs/refine`); verified via JUnit (`95/95` backend tests passing).
- **2026-12-29 — Phases 12.1–12.5 (Developer Preferences, Tech Guidance & Stack Validation):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Implemented `DeveloperPreferences` DTOs, project-specific 6-layer advisory tech guidance (`/api/v1/briefs/guidance`), plain-language explanations (`/guidance/explain`), payment-only gateway comparisons (`/guidance/payments`), and stack compatibility validation (`/guidance/validate-stack`); verified via JUnit (`112/112` backend tests) and Vitest (`20/20` frontend tests).
- **2026-12-29 — Phases 13.1–13.4 (Development Blueprints & Tool-Customized Coding Prompts):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Implemented `DevelopmentBlueprintService`, `CodingPromptService`, `PhasedPromptService`, `CustomizedPromptService`, and `ToolPromptCustomizationSupport` across `ANTIGRAVITY`, `CURSOR`, `CLAUDE_CODE`, `CODEX`, `GITHUB_COPILOT`, and `GENERIC` (`MASTER` and `PHASE_WISE` modes) via `DevelopmentBlueprintController`; verified via JUnit (`125/125` backend tests passing).
- **2026-12-29 — Phases 14.1–14.5 (Guided Seven-Step Workspace, Interactive UI & Polish):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Replaced legacy tabs in `BriefResultsView` with the 7-step guided workflow (`CollapsibleOriginalRequest`, `InlineSourceViewer` `View Source` toggles), built `InteractiveQuestionnairePanel`, `TechGuidancePanel`, `ProjectBlueprintPanel`, and typed hooks/API clients, and completed mobile/desktop, keyboard navigation, and empty/loading/error polish; verified via Vitest (`31/31` tests) and `tsc -b && vite build`.
- **2026-12-29 — Phases 15.1–15.4 (Workflow Isolation, Non-Mock Gemini Probe, Security Audit & Final Docs):**
  - **Tool Used:** Antigravity AI coding assistant (Gemini).
  - **Scope:** Fixed cross-project/post-refinement state isolation (`EndToEndWorkflowIntegrationTest`, `EndToEndWorkflowIsolation.test.tsx`), verified non-mock production JAR fails closed (`502` / `LIVE_UNCONFIGURED`) without `GEMINI_API_KEY`, added `ApiRateLimitFilter`, DTO bounds, `https://` URL guards, CORS hardening, and `GeneratedPromptSafetySupport` (`SecurityAuditTest`), and updated final project documentation (`130/130` backend tests, `33/33` frontend tests, `tsc -b && vite build`, `docker-compose config --quiet`).

## Runtime AI Usage

- BriefReady calls the **Gemini API** (`generateContent`) from the Spring Boot backend via `RestClient` (`GeminiAiProvider`, `GeminiQuestionnaireAiProvider`, `GeminiTechGuidanceAiProvider` via shared `GeminiGateway`, active outside `dev`/`test` profiles) strictly using user-submitted text wrapped in `<UNTRUSTED_CLIENT_REQUEST>` tags with tool execution disabled (`mode=NONE`).
- `MockAiProvider`, `MockQuestionnaireAiProvider`, and `MockTechGuidanceAiProvider` are strictly scoped to `dev` and `test` Spring profiles for local development and automated tests, and never act as runtime fallbacks in production mode.
- API credentials are supplied solely via environment variables (`GEMINI_API_KEY`) and are never committed to source control or returned in API error payloads.
