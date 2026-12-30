# Architecture — BriefReady

## Overview

BriefReady is a **stateless modular monolith** with no database or Redis. Every workflow step executes statelessly per HTTP request: the browser holds the active project session in memory, while the Spring Boot backend coordinates Gemini AI extraction/guidance (`!dev & !test` profile) or deterministic mock providers (`dev`/`test` profile), enforces grounding and provenance invariants, and exposes hardened REST endpoints.

## System Architecture

```text
[React + TS + Vite + Tailwind UI (7-Step Guided Workspace / Nginx SPA)]
        │  /api/v1/health
        │  /api/v1/briefs/{analyze, questionnaire, questionnaire/validate, refine,
        │                  guidance, guidance/explain, guidance/payments, guidance/validate-stack,
        │                  blueprint, prompt, prompts/phased, prompts/customized}
        ▼
[Spring Boot 3.3.2 Modular Monolith (Java 21 bytecode, Maven)]
  ├── config/     AppProperties, ApiRateLimitFilter (per-client quota),
  │               WebConfig (CORS allowCredentials=false), RestClientConfig, OpenApiConfig
  ├── api/        HealthController, BriefController, QuestionnaireController,
  │               BriefRefinementController, TechGuidanceController,
  │               DevelopmentBlueprintController, GlobalExceptionHandler, validated DTOs
  ├── analysis/   BriefAnalysisService, RequirementClassifier, EvidenceMatcher,
  │               EvidenceValidator, ContradictionDetector, BriefGenerator,
  │               ClarificationQuestionGenerator, ReadinessAssessor,
  │               QuestionnaireGenerationService, QuestionnaireAnswerValidator,
  │               BriefRefinementService, TechGuidanceService,
  │               TechnologyExplanationService, PaymentGuidanceService,
  │               TechStackCompatibilityService, DevelopmentBlueprintService,
  │               CodingPromptService, PhasedPromptService, CustomizedPromptService,
  │               ToolPromptCustomizationSupport, GeneratedPromptSafetySupport
  └── ai/         AiProvider, QuestionnaireAiProvider, TechGuidanceAiProvider,
                  Mock* providers (dev/test), Gemini* providers + GeminiGateway +
                  GeminiSchemaBuilder (!dev & !test)
        │  HTTPS (x-goog-api-key header, toolConfig mode=NONE, schema validation)
        ▼
[Gemini API (generativelanguage.googleapis.com/v1beta)]
```

## Module Responsibilities

### Backend (`backend/` — Implemented)
- **Configuration & Security Layer (`config/`):** Externalizes `GEMINI_API_KEY`, CORS origin patterns (`allowCredentials=false`), and per-client per-minute quota limits (`ApiRateLimitFilter`, returning HTTP `429` + `X-RateLimit-*` + `Retry-After`) while masking API secrets in `AppProperties.toString()`.
- **REST & Contract Layer (`api/`):** 13 stateless endpoints documented under `/v3/api-docs` and `/swagger-ui.html`, validating request bounds (`10–20,000` chars on `originalRequest`, bounded collections, `https://` docs URL checks, strict answer-provenance invariants) and mapping failures cleanly via `GlobalExceptionHandler`.
- **Deterministic Analysis & Studio Layer (`analysis/`):**
  - Verifies verbatim quotes and offsets (`EvidenceMatcher`, `EvidenceValidator`) before allowing confirmed scope or deliverables.
  - Detects scope/deadline/responsibility contradictions neutrally (`ContradictionDetector`) and calculates transparent 6-dimension readiness (`ReadinessAssessor`).
  - Separates 5 decision provenance tiers across questionnaire answers (`CLIENT_CONFIRMED_ORIGINAL`, `USER_PROVIDED`, `CLIENT_APPROVED`, `AI_RECOMMENDED`, `UNRESOLVED`) and prevents developer/AI selections from elevating to client-approved scope (`QuestionnaireAnswerValidator`, `BriefRefinementService`).
  - Generates advisory tech recommendations, plain-language explanations, payment-only gateway comparisons, compatibility diagnostics, project blueprints, and passive/sanitized `MASTER` or `PHASE_WISE` coding prompts tailored to developer tools (`ANTIGRAVITY`, `CURSOR`, `CLAUDE_CODE`, `CODEX`, `GITHUB_COPILOT`, `GENERIC`).
- **AI Transport Layer (`ai/` & `ai/gemini/`):** Reuses `GeminiGateway` across all Gemini providers (`GeminiAiProvider`, `GeminiQuestionnaireAiProvider`, `GeminiTechGuidanceAiProvider`) enforcing `<UNTRUSTED_CLIENT_REQUEST>` wrapping/neutralization, `MAX_INPUT_CHARS = 80_000`, `MAX_RESPONSE_CHARS = 100_000`, disabled tool calls (`mode=NONE`), `functionCall`/`executableCode` rejection, bounded timeouts (`10s` connect / `30s` read), and log secret redaction. Fails closed (`502`) when `GEMINI_API_KEY` is missing in production profiles.

### Frontend (`frontend/` — Implemented)
- **Guided 7-Step Workspace (`BriefResultsView.tsx`):** Replaces legacy tabs with `1. Confirmed Scope`, `2. Unclear & Missing`, `3. Conflicts & Risks`, `4. Client Questions`, `5. Deliverables Checklist`, `6. Readiness Check`, and `7. Final Draft Brief` plus progress indicators, arrow-key navigation, `CollapsibleOriginalRequest`, and `InlineSourceViewer` (`View Source` toggles).
- **Interactive Modules:** `InteractiveQuestionnairePanel` (all 5 input types + provenance verification + brief refinement), `TechGuidancePanel` (beginner explanations, `Learn More`, Recommended/Alternative/Custom selection + approval, compatibility check, conditional payment gateway cards with `https://` sanitization), and `ProjectBlueprintPanel` (overview, unresolved decisions, editable Master/Phase-Wise prompts, passive prompt safety banner, individual copy buttons).
- **Session Isolation Hooks:** `useBriefAnalysis`, `useQuestionnaire`, `useTechGuidance`, and `useDevelopmentBlueprint` manage `AbortController` lifecycles and clear prior project data cleanly on reset or brief refinement.

## Non-Goals & Current Limitations

- Stateless architecture by design: browser reload clears the active session (no database, Redis, auth, or multi-user persistence).
- Live external Gemini API calls require setting `GEMINI_API_KEY` outside `dev`/`test`; local runs without a key use `dev` mock providers or fail closed (`502`) in production mode.
- Automatic code execution, MCP plugin invocation, and cloud deployments are never performed or assumed inside generated coding prompts.
