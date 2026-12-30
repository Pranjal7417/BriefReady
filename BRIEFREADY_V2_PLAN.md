# BriefReady 2.0 Implementation Plan (Phase 11.1)

**Status:** Planning Complete (No production code implemented in Phase 11.1)  
**Architectural Constraint:** Stateless modular monolith (no database, no Redis, no server-side sessions, no authentication)  
**Compatibility Constraint:** Preserve all BriefReady v1 endpoints, DTO contracts, evidence-integrity invariants, AI security controls, and passing tests.

---

## 1. Inspected v1 Baseline

### 1.1 Backend Architecture (`backend/src/main/java/com/briefready/`)
- **API Layer (`api/`):**
  - `GET /api/v1/health` (`HealthController` -> `HealthResponse` with `status`, `service`, `version`, `environment`, `timestamp`, `aiMode`).
  - `POST /api/v1/briefs/analyze` (`BriefController` -> `AnalyzeRequest` validated `10–20,000` chars -> `BriefAnalysisResponse`).
  - `GlobalExceptionHandler` normalizing validation, payload, and `AiProviderException` errors into `ApiErrorResponse`.
- **AI Layer (`ai/` & `ai/gemini/`):**
  - `@FunctionalInterface public interface AiProvider` with `BriefAnalysisResponse analyze(AnalyzeRequest request)`.
  - `MockAiProvider` (`@Profile({"dev", "test"})`) for deterministic local/test responses.
  - `GeminiAiProvider` (`@Profile("!dev & !test")`) using Spring `RestClient`, `GeminiSchemaBuilder`, `x-goog-api-key` header injection from `AppProperties`, `<UNTRUSTED_CLIENT_REQUEST>` delimiting/neutralization, `toolConfig.functionCallingConfig.mode = "NONE"`, rejection of `functionCall`/`executableCode` parts, `MAX_RESPONSE_CHARS = 100_000`, bounded timeouts (`10s` connect / `30s` read), Jakarta validation, and API key log redaction.
- **Deterministic Analysis Pipeline (`analysis/BriefAnalysisService`):**
  - Orchestrates in sequence: `RequirementClassifier` -> `ContradictionDetector` -> `EvidenceValidator` (+ `EvidenceMatcher`) -> `BriefGenerator` -> `ReadinessAssessor` -> `ClarificationQuestionGenerator`.
  - Key invariants preserved in v2:
    1. Only verbatim-verified quotes in `originalRequest` populate `EvidenceItem` spans (`startOffset`/`endOffset`).
    2. `RequirementClassifier` splits confirmed functional cores from vague aesthetic modifiers (`"modern"` -> confirmed `"E-commerce website"` + `UNCLEAR` `"Design Details"` `"modern"`) and preserves explicit durations (`"15-day duration"`) alongside unresolved start/calendar deadlines.
    3. `ContradictionDetector` surfaces conflicts neutrally without auto-picking a winner.
    4. Only verified positive requirements/deliverables enter `draftBrief.inScope` and `deliverables` (`confirmed = true`).
    5. `MISSING` decisions never become confirmed deliverables; `outOfScope` exclusions never leak into `inScope` or `constraints`.

### 1.2 Shared DTOs & Frontend (`frontend/src/`)
- **Contracts (`api/brief/dto/*.java` <-> `frontend/src/api/types.ts`):**
  - `AnalyzeRequest`, `BriefAnalysisResponse`, `Requirement` (`CONFIRMED`/`UNCLEAR`/`MISSING`), `EvidenceItem`, `Deliverable`, `ClarificationQuestion` (`HIGH`/`MEDIUM`/`LOW`), `Contradiction`, `DraftBrief`, `ReadinessAssessment` (6 dimensions + `reasons`).
- **Frontend Workspace:**
  - `App.tsx` + `useBackendHealth` + `useBriefAnalysis` (min `10` / max `20,000` chars).
  - `BriefResultsView.tsx` organizing results across 4 accessible tabs: `Brief & Readiness`, `Requirements & Conflicts`, `Checklist & Questions`, and `Original & Evidence`.
  - Inline editing in `DraftBriefPanel` and `DeliverablesAndQuestionsPanel` (distinguishing `Human Edited` and `User Added` items), clipboard formatters in `utils/briefFormatters.ts`, and `Reset Analysis`.

### 1.3 Verified Test Baseline (Observed Pre-v2)
- **Backend:** 20 JUnit 5 test classes (`71` passing tests verified under `mvn -o clean test package`), covering DTO validation, controller integration & error handling, CORS, `MockAiProvider`, `GeminiAiProvider`, `AiSecurityTest`, `RequirementClassifier`, `EvidenceValidator`, `ContradictionDetectionTest`, `BriefGenerationTest`, `ClarificationAndReadinessTest`, `DeliverableAndReadinessConsistencyTest`, `AnalysisConsistencyTest`, and `SplitAmbiguityClassificationTest`.
- **Frontend:** 6 Vitest test suites covering `UiComponents`, `BriefResultsView`, `App`, `briefs`, `contract`, and `briefFormatters` + `tsc -b && vite build`.

---

## 2. BriefReady 2.0 Architecture Principles

1. **Zero Breaking Changes to v1:**
   - Keep `POST /api/v1/briefs/analyze` and all existing fields on `BriefAnalysisResponse` unchanged.
   - Keep `AiProvider` as a `@FunctionalInterface` (`analyze(AnalyzeRequest)`) so every existing lambda-based unit test (`AiProvider provider = req -> ...`) continues compiling untouched.
   - Add v2 AI operations via a separate SPI interface (`RefinementAiProvider` or dedicated SPIs for refinement, technical guidance, and coding prompt synthesis) with `@Profile({"dev", "test"})` mock implementations and `@Profile("!dev & !test")` Gemini implementations sharing `GeminiAiProvider` security utilities.
2. **Strictly Stateless Request/Response Flow:**
   - No database, no server-side session cache, and no workflow IDs persisted on the server.
   - Client holds the working `BriefAnalysisResponse` (including user inline edits), questionnaire answers, and generated v2 artifacts in React state, passing the explicit snapshot in each stateless API call.
3. **Truthfulness & Provenance Across Refinement:**
   - Original request quotes (`originalRequest`) remain the sole source for `EvidenceItem` (`startOffset`/`endOffset`).
   - Facts introduced during interactive Q&A carry distinct provenance (`ClarificationAnswer` / `sourceQuestionId`) and explanation notes rather than falsifying substring offsets against `originalRequest`.
4. **Full AI Security Parity:**
   - All user-supplied original text, edited brief fields, and questionnaire answers sent to Gemini are individually delimited (`<UNTRUSTED_CLIENT_REQUEST>`, `<UNTRUSTED_CLARIFICATION_ANSWERS>`), delimiter-neutralized, schema-constrained via `GeminiSchemaBuilder`, executed with `functionCallingConfig.mode = "NONE"`, bounded in character/HTTP payload size (`<= 256KB` Tomcat/Nginx limit), and redacted in logs/errors.

---

## 3. Target Feature Design

### 3.1 Interactive Questionnaires
Goal: Turn static `ClarificationQuestion` cards into an actionable, stateless questionnaire flow inside the workspace.

- **Structured Questionnaire Metadata (additive optional DTO field or companion list):**
  - Extend `ClarificationQuestion` backwards-compatibly or introduce `QuestionPromptMetadata` keyed by `questionId` (or optional fields on `ClarificationQuestion` with `@JsonInclude(NON_NULL)`):
    - `dimension` (`scope`, `deliverables`, `timeline`, `responsibilities`, `constraints`, `acceptanceCriteria`, `design`)
    - `answerType` (`SINGLE_CHOICE`, `MULTI_CHOICE`, `SHORT_TEXT`, `DATE_OR_TIMELINE`, `OWNER_ROLE`)
    - `suggestedOptions` (`List<String>` — grounded quick-pick suggestions, e.g. `["Yes, include in MVP", "Defer to Phase 2", "Client will confirm later"]` for unclear scope, or conflict statements for contradictions)
    - `targetIds` (`List<String>` — related `REQ-*`, `DEL-*`, or `CON-*` IDs)
    - `blocker` (`boolean` — true when `HIGH` priority blocks safe kickoff)
- **Deterministic Mapping (`ClarificationQuestionGenerator`):**
  - Populate `dimension`, `answerType`, `suggestedOptions`, and `targetIds` deterministically from the source contradiction, `UNCLEAR` item, or `MISSING` item so `MockAiProvider`, `GeminiAiProvider`, and unit tests all benefit consistently without requiring extra AI calls.
- **Frontend Interactive Questionnaire UI:**
  - Inside `DeliverablesAndQuestionsPanel` (or a guided **Clarify & Refine** panel above/beside questions):
    - Priority filter (`All`, `High Blockers`, `Medium`, `Low`) + progress indicator (`X / Y resolved`).
    - Quick-select option chips alongside an editable text answer input and a **"Defer / Ask Client Later"** toggle.
    - Answers bound to React state keyed by `question.id` (`Record<string, QuestionnaireAnswerState>`), preserved across tab switches and cleared cleanly on `Reset Analysis`.

### 3.2 Stateless Brief Refinement (`POST /api/v1/briefs/refine`)
Goal: Merge answered questionnaire responses (plus current inline brief/deliverable edits) into an updated, re-validated `BriefAnalysisResponse` without losing v1 grounding or user edits.

- **Request DTO (`RefineBriefRequest`):**
  - `originalRequest` (`@NotBlank`, `10–20,000` chars)
  - `currentBrief` (`@NotNull @Valid DraftBrief` — preserves user inline edits made prior to refinement)
  - `currentDeliverables` (`@NotNull List<@Valid Deliverable>` — preserves user-toggled confirmations and `userAdded: true` deliverables)
  - `confirmedRequirements`, `unclearRequirements`, `missingDecisions`, `contradictions`, `evidence` (current validated context snapshot)
  - `answers` (`@NotEmpty List<@Valid ClarificationAnswer>`, where each answer has `questionId`, `question`, `dimension`, `answerText`, `deferred`, max length bounded e.g. `2,000` chars per answer)
- **Response DTO (`RefineBriefResponse`):**
  - `refinedAnalysis` (`BriefAnalysisResponse` — complete refreshed response compatible with all v1 UI panels)
  - `refinementSummary`:
    - `resolvedRequirementIds` / `resolvedContradictionIds`
    - `appliedAnswersCount`, `deferredAnswersCount`
    - `newlyFlaggedConflicts` (`List<String>`)
    - `readinessBefore` and `readinessAfter` (`ReadinessAssessment`)
- **Backend Pipeline (`BriefRefinementService`):**
  1. Validate input bounds and reject blank non-deferred answers.
  2. Resolve answered items via `RefinementAiProvider`:
     - Answered `UNCLEAR` items become `CONFIRMED` with `evidence` preserved from original text where applicable + `explanation` referencing `[Clarification Q-X: "<answer summary>"]`.
     - Answered `MISSING` items become `CONFIRMED` (`evidence = null`, `explanation = "Confirmed via interactive clarification (Q-X): ..."`).
     - Answered `Contradiction` items mark the conflict resolved if a decisive answer was chosen, or keep the conflict active if answered ambiguously.
     - `deferred = true` items stay `UNCLEAR`/`MISSING` and remain in `clarificationQuestions` + `"To be confirmed"` markers.
  3. **Deterministic Guardrail Pass (Post-AI):**
     - Re-run `RequirementClassifier` rules cleanly while recognizing clarification-backed confirmations (`clarifiedByQuestionId`) so verified clarification answers are not mistakenly rejected for lacking a substring match in the original unclarified request.
     - Preserve original `EvidenceItem` verification untouched against `originalRequest`.
     - Preserve `userAdded` deliverables and merge newly resolved deliverables into `BriefGenerator`.
     - Respect `outOfScope` exclusions if a user explicitly chose "Out of scope / Phase 2" in an answer.
     - Re-compute `ReadinessAssessment` (`readinessAfter`) and remaining `ClarificationQuestion` list.
- **Frontend Flow:**
  - `"Refine Brief with X Answers"` action button with loading, abort cancellation, error banner, and before/after Readiness score badge (`e.g. 42% -> 83% Readiness`).

### 3.3 Technical Guidance (`POST /api/v1/briefs/guidance`)
Goal: Give engineers and technical leads a structured, brief-grounded technical architecture & execution guide based on the current confirmed (or refined) brief.

- **Request DTO (`TechnicalGuidanceRequest`):**
  - `briefAnalysis` (`@NotNull @Valid BriefAnalysisResponse` — uses latest brief, deliverables, constraints, readiness, and unresolved blockers)
  - `optionalPreferences` (`TechnicalPreferences`, optional): `preferredBackendStack`, `preferredFrontendStack`, `deploymentTarget`, `teamSizeOrConstraint` (bounded strings, untrusted-delimited if present)
- **Response DTO (`TechnicalGuidanceResponse`):**
  - `architectureSummary` (`String` — stateless monolith vs. service recommendation tailored to constraints)
  - `recommendedStack` (`List<StackRecommendation>` — `layer`, `choice`, `rationale`, `alternatives`)
  - `moduleBreakdown` (`List<ModuleSpec>` — `name`, `purpose`, `linkedDeliverableIds`, `keyInterfaces`)
  - `dataAndApiBoundaries` (`List<BoundarySpec>` — entities/DTOs/endpoints strictly implied by confirmed deliverables; flags `"To be confirmed"` dependencies if gaps remain)
  - `securityAndQualityChecklist` (`List<String>` — input validation, auth/access boundaries if needed, error handling, test strategy)
  - `risksAndOpenBlockers` (`List<TechnicalRisk>` — `title`, `severity`, `linkedReadinessDimension`, `mitigation`, explicitly linking remaining `NEEDS_CLARIFICATION`/`MISSING` dimensions or contradictions)
  - `assumptions` (`List<String>` — explicit assumptions made where brief items remain `"To be confirmed"`)
- **Backend Guardrails (`TechnicalGuidanceService`):**
  - Validates that guidance does not recommend features present in `draftBrief.outOfScope`.
  - Requires explicit `assumptions` / `risksAndOpenBlockers` entries whenever `readinessAssessment` has `MISSING` or `NEEDS_CLARIFICATION` dimensions or active `contradictions`.
  - Deterministic `MockTechnicalGuidanceProvider` (`dev`/`test`) + schema-validated `GeminiTechnicalGuidanceProvider` (`!dev & !test`).

### 3.4 Coding Prompt Generation (`POST /api/v1/briefs/prompts`)
Goal: Convert the validated/refined brief (plus optional technical guidance) into structured, copy-ready prompts for coding agents/IDEs without hallucinating unconfirmed features.

- **Request DTO (`CodingPromptRequest`):**
  - `briefAnalysis` (`@NotNull @Valid BriefAnalysisResponse`)
  - `technicalGuidance` (`@Valid TechnicalGuidanceResponse`, optional)
  - `options` (`PromptGenerationOptions`, validated):
    - `targetMode`: `FULL_MVP` | `PHASED_PLAN` | `BACKEND_API` | `FRONTEND_UI` | `TEST_PLAN`
    - `includeUnresolvedAsTodoGuards`: `boolean` (default `true` — instructs coding agent NOT to guess `To be confirmed` / `MISSING` items)
    - `enforceOutOfScopeGuardrails`: `boolean` (default `true`)
    - `additionalEngineeringNotes`: optional short bounded string (`<= 1,000` chars)
- **Response DTO (`CodingPromptResponse`):**
  - `prompts` (`List<GeneratedCodingPrompt>`):
    - `id`, `title`, `targetMode`, `targetAudience` (`AI Coding Agent` / `Backend Engineer` / `Frontend Engineer` / `QA`)
    - `promptMarkdown` (complete copyable Markdown prompt containing Role, Confirmed Scope, Deliverables Checklist, Out-of-Scope Do-Not-Build Guardrails, Technical Constraints & Architecture Notes, Acceptance Criteria, Unresolved Blockers / Assumptions, and Verification Requirements)
    - `includedDeliverablesCount`, `activeGuardrails` (`List<String>`)
  - `completenessWarning` (`String`, nullable — surfaced when readiness < 100% or active contradictions remain so users know which gaps are guarded as `TBD`)
- **Deterministic Synthesis Advantage:**
  - Prompt formatting can run deterministically in Java from the validated `BriefAnalysisResponse` + `TechnicalGuidanceResponse` (with optional Gemini polishing only for module decomposition if requested), guaranteeing **zero prompt injection**, **zero invented scope**, strict inclusion of `outOfScope` exclusions, and instant deterministic availability in both `DEMO` and `LIVE` modes.

---

## 4. Planned Frontend Integration (Incremental Tabs & State)

- Preserve `BriefResultsView`'s existing 4 tabs and palette (`#081024` / `#0b1533`, indigo, cyan, emerald/amber/red accessible badges).
- Extend `BriefResultsView` cleanly to 6 tabs (or 4 tabs + v2 Studio tabs) inside the existing keyboard-accessible `tablist`:
  1. `Brief & Readiness` (existing + before/after readiness delta banner when refined)
  2. `Requirements & Conflicts` (existing + clear distinction between source-verified claims and Q&A-clarified requirements)
  3. `Checklist & Questions` (upgraded with interactive answer/defer controls + **"Refine Brief"** action bar)
  4. `Original & Evidence` (existing source span highlighting + evidence verification table)
  5. `Technical Guidance` (new — trigger/refresh guidance, stack preferences, architecture modules, API/data boundaries, risk & assumption callouts, Copy Markdown)
  6. `Coding Prompts` (new — target mode selector, guardrail toggles, preview & one-click copy per prompt or full prompt bundle)
- Add custom hooks (`useBriefRefinement`, `useTechnicalGuidance`, `useCodingPrompts`) alongside `useBriefAnalysis` with clean `AbortController` handling and `Reset Analysis` clearing all v2 state.

---

## 5. Planned Package & File Additions (Post-11.1 Phases)

### Backend (`backend/src/main/java/com/briefready/`)
- `api/brief/dto/`:
  - `ClarificationAnswer.java`, `QuestionPromptMetadata.java`
  - `RefineBriefRequest.java`, `RefineBriefResponse.java`, `RefinementSummary.java`
  - `TechnicalGuidanceRequest.java`, `TechnicalGuidanceResponse.java`, supporting guidance records
  - `CodingPromptRequest.java`, `CodingPromptResponse.java`, `GeneratedCodingPrompt.java`, `PromptTargetMode.java`
- `api/brief/`:
  - Extend `BriefController` (or add `BriefV2Controller` mapped cleanly under `/api/v1/briefs/{refine,guidance,prompts}`)
- `ai/` & `ai/gemini/`:
  - Companion SPIs: `RefinementAiProvider`, `TechnicalGuidanceAiProvider`
  - Mock implementations under `dev`/`test` and schema-validated Gemini implementations under `!dev & !test` (reusing shared `GeminiClientHelper` / `GeminiSchemaBuilder`)
- `analysis/`:
  - `BriefRefinementService.java` (preserving evidence/exclusion/duration/split rules while merging Q&A answers)
  - `TechnicalGuidanceService.java` (out-of-scope guardrail & readiness-risk validation)
  - `CodingPromptBuilder.java` (deterministic grounded prompt assembler)

### Frontend (`frontend/src/`)
- `api/types.ts`, `api/briefs.ts` (v2 request/response interfaces + Axios functions)
- `hooks/useBriefRefinement.ts`, `hooks/useTechnicalGuidance.ts`, `hooks/useCodingPrompts.ts`
- `components/results/`:
  - Upgrade `DeliverablesAndQuestionsPanel.tsx` (interactive Q&A inputs + Refine CTA)
  - Add `TechnicalGuidancePanel.tsx`, `CodingPromptsPanel.tsx`
- `utils/briefFormatters.ts` (guidance & prompt Markdown formatters)

---

## 6. Security & Edge-Case Verification Plan

- **Prompt Injection Defense Across v2 Inputs:**
  - Neutralize closing tags across `answers[].answerText`, `additionalEngineeringNotes`, and `optionalPreferences` inside Gemini payloads.
  - Ensure tool calling stays disabled (`mode=NONE`) and any returned `functionCall` / `executableCode` parts trigger `AiProviderException`.
- **Anti-Hallucination & Scope Guardrails:**
  - Clarified answers cannot silently erase `outOfScope` protections unless explicitly changed, and `CodingPromptBuilder` always embeds explicit `Do NOT Implement (Out of Scope)` sections.
  - Unanswered/deferred items remain `"To be confirmed"` in briefs, trigger `assumptions` in `TechnicalGuidanceResponse`, and emit `TBD` blocker warnings in `CodingPromptResponse`.
- **Payload & Timeout Bounds:**
  - Enforce aggregate payload validation (`<= 20,000` chars on `originalRequest`, bounded list counts and answer lengths) within existing `256KB` Tomcat/Nginx request caps.

---

## 7. Phased Rollout Schedule

| Phase | Scope | Exit Criteria |
| --- | --- | --- |
| **11.1 (Current)** | Inspect codebase, finalize stateless v2 architecture, DTOs, UI & verification plan | `BRIEFREADY_V2_PLAN.md` created; zero production code changes |
| **11.2** | v2 DTOs, Jakarta Validation, TypeScript contracts, `docs/API_CONTRACT.md`, companion AI SPIs & mock providers | Contract tests pass in backend (`JUnit`) & frontend (`Vitest`/`tsc`) |
| **11.3** | Interactive questionnaire metadata, `BriefRefinementService`, Gemini + Mock refinement providers, `POST /api/v1/briefs/refine` | All v1 tests pass (`71+`) + refinement/provenance/security regression tests pass |
| **11.4** | `TechnicalGuidanceService` (`POST /api/v1/briefs/guidance`) & deterministic `CodingPromptBuilder` (`POST /api/v1/briefs/prompts`) | Out-of-scope, assumption, and prompt generation tests pass |
| **11.5** | Frontend interactive questionnaire UI, brief refinement flow, `TechnicalGuidancePanel`, `CodingPromptsPanel`, formatters | Vitest component/hook tests & `tsc -b && vite build` pass |
| **11.6** | End-to-end verification (Demo & Live Gemini security checks, responsive UI, clean `mvn test package` & `PROJECT_STATUS.md`) | Zero regressions across v1 + full v2 workflow verified |
