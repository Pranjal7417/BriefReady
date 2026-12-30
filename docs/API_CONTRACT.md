# API Contract — BriefReady

> **Status:** BriefReady v1 & v2 Implemented (`13` Endpoints across Brief Analysis, Questionnaires, Refinement, Tech Guidance, Blueprints & Prompts)  
> **Endpoint Status:** All v1 and v2 endpoints implemented, rate-limited, and OpenAPI-documented (`/v3/api-docs`). Also see [API_DOCUMENTATION.md](API_DOCUMENTATION.md).

## Endpoints

### `GET /api/v1/health` *(Implemented in Phase 1.2)*

Returns backend service liveness and environment metadata.

---

### `POST /api/v1/briefs/analyze` *(Implemented)*

Analyzes a raw pasted client request and returns an evidence-grounded, editable project brief payload.

- **Method:** `POST`
- **Path:** `/api/v1/briefs/analyze`
- **Content-Type:** `application/json`
- **Produces:** `application/json`

#### Request Body: `AnalyzeRequest`

| Field | Type | Validation | Description |
| :--- | :--- | :--- | :--- |
| `originalRequest` | `string` | `@NotBlank`, `@Size(min = 10, max = 20000)` | Raw client text pasted by the user |

Example: [analyze-request.example.json](examples/analyze-request.example.json)

#### Response Body (`200 OK`): `BriefAnalysisResponse`

| Field | Type | Description |
| :--- | :--- | :--- |
| `originalRequest` | `string` | Echoed source text for traceability |
| `confirmedRequirements` | `Requirement[]` | Requirements explicitly supported by source text |
| `unclearRequirements` | `Requirement[]` | Ambiguous or conflicting requirements needing clarification |
| `missingDecisions` | `Requirement[]` | Important omitted project decisions |
| `evidence` | `EvidenceItem[]` | Traceable source quotes with verification status and optional offsets |
| `deliverables` | `Deliverable[]` | Checklist of actionable deliverables (AI-extracted or user-added) |
| `clarificationQuestions` | `ClarificationQuestion[]` | Prioritized follow-up questions (`HIGH`, `MEDIUM`, `LOW`) |
| `draftBrief` | `DraftBrief` | Structured, human-editable brief summary |
| `contradictions` | `Contradiction[]` | Detected conflicting statements and scope-risk impacts |
| `readinessAssessment` | `ReadinessAssessment` | Readiness status across `scope`, `deliverables`, `timeline`, `responsibilities`, `constraints`, `acceptanceCriteria` |

Example: [analyze-response.example.json](examples/analyze-response.example.json)

#### Shared Enums

- **`RequirementClassification`**: `CONFIRMED`, `UNCLEAR`, `MISSING`
- **`QuestionPriority`**: `HIGH`, `MEDIUM`, `LOW`
- **`ReadinessStatus`**: `READY`, `NEEDS_CLARIFICATION`, `MISSING`
- **`QuestionInputType`**: `SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `TEXT`, `NUMBER`, `DATE`
- **`AnswerStatus`**: `ANSWERED`, `NOT_SURE`, `SKIPPED`
- **`DecisionProvenance`**: `CLIENT_CONFIRMED_ORIGINAL`, `USER_PROVIDED`, `CLIENT_APPROVED`, `AI_RECOMMENDED`, `UNRESOLVED`
- **`DecisionRespondentRole`**: `DEVELOPER`, `USER`, `CLIENT`, `AI`
- **`ExperienceLevel`**: `BEGINNER`, `INTERMEDIATE`, `EXPERIENCED`
- **`BudgetTier`**: `LOW`, `MODERATE`, `HIGH`, `FLEXIBLE`
- **`ProjectComplexity`**: `SIMPLE`, `MODERATE`, `COMPLEX`
- **`AiCodingTool`**: `ANTIGRAVITY`, `CURSOR`, `CLAUDE_CODE`, `GITHUB_COPILOT`, `WINDSURF`, `CODEX`, `CHATGPT`, `GENERIC`, `OTHER`

---

## BriefReady 2.0 Questionnaire & Answer DTOs *(Phase 11.2)*

Interactive questionnaire and answer contracts remain strictly stateless and preserve v1 `ClarificationQuestion` compatibility.

### `Questionnaire`

| Field | Type | Validation | Description |
| :--- | :--- | :--- | :--- |
| `id` | `string` | `@NotBlank` | Questionnaire identifier |
| `title` | `string` | `@NotBlank`, `@Size(max = 200)` | Questionnaire heading |
| `questions` | `QuestionnaireQuestion[]` | `@NotNull`, `@Valid`, unique `id` values | Ordered interactive prompts |

### `QuestionnaireQuestion`

| Field | Type | Validation | Description |
| :--- | :--- | :--- | :--- |
| `id` | `string` | `@NotBlank` | Question identifier |
| `question` | `string` | `@NotBlank`, `@Size(max = 500)` | Client-facing question text |
| `reason` | `string` | `@NotBlank`, `@Size(max = 1000)` | Explanation of impact/risk |
| `priority` | `QuestionPriority` | `@NotNull` | `HIGH`, `MEDIUM`, or `LOW` |
| `dimension` | `string` | `@NotBlank` | Target readiness dimension (e.g., `scope`, `timeline`) |
| `inputType` | `QuestionInputType` | `@NotNull` | `SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `TEXT`, `NUMBER`, or `DATE` |
| `options` | `QuestionOption[]` | `@NotNull`, `@Valid`; non-empty with unique IDs for choice types, empty for scalar types | Selectable options |
| `relatedRequirementIds` | `string[]` | `@NotNull`, non-blank elements | Linked `REQ-*`, `DEL-*`, or `CON-*` IDs |
| `allowCustomAnswer` | `boolean` | — | Whether free-text `customAnswer` fallback is allowed |
| `allowNotSure` | `boolean` | — | Whether `NOT_SURE` response state is enabled |
| `allowSkip` | `boolean` | — | Whether `SKIPPED` response state is enabled |
| `placeholder` | `string \| null` | `@Size(max = 200)` | Optional UI input hint |
| `unit` | `string \| null` | `@Size(max = 40)` | Optional unit suffix for numeric inputs |

#### `QuestionOption`

| Field | Type | Validation | Description |
| :--- | :--- | :--- | :--- |
| `id` | `string` | `@NotBlank` | Option identifier |
| `label` | `string` | `@NotBlank`, `@Size(max = 200)` | Short choice label |
| `description` | `string \| null` | `@Size(max = 500)` | Optional clarifying helper text |

Example: [questionnaire.example.json](examples/questionnaire.example.json)

### `QuestionnaireSubmission` & `QuestionnaireAnswer`

`QuestionnaireSubmission` groups `questionnaireId` (`@NotBlank`) and `answers` (`@NotEmpty`, unique `questionId` per answer).

| Field | Type | Validation | Description |
| :--- | :--- | :--- | :--- |
| `questionId` | `string` | `@NotBlank` | Target `QuestionnaireQuestion.id` |
| `inputType` | `QuestionInputType` | `@NotNull` | Expected response input type |
| `status` | `AnswerStatus` | `@NotNull` | `ANSWERED`, `NOT_SURE`, or `SKIPPED` |
| `selectedOptionIds` | `string[]` | `@NotNull`, non-blank unique IDs | Selected option IDs (`1` for `SINGLE_CHOICE` unless custom; `1+` for `MULTIPLE_CHOICE`) |
| `textValue` | `string \| null` | `@Size(max = 2000)` | Text answer when `inputType = TEXT` |
| `numberValue` | `number \| null` | `BigDecimal` | Numeric answer when `inputType = NUMBER` |
| `dateValue` | `string \| null` | ISO-8601 date (`YYYY-MM-DD`, `LocalDate`) | Date answer when `inputType = DATE` |
| `customAnswer` | `string \| null` | `@Size(max = 2000)` | Custom answer text (supported across types) |
| `note` | `string \| null` | `@Size(max = 1000)` | Optional context note (permitted on `NOT_SURE` / `SKIPPED`) |
| `respondentRole` | `DecisionRespondentRole \| null` | Defaults to `DEVELOPER` when null | Actor who supplied the answer (`DEVELOPER`, `USER`, `CLIENT`, `AI`) |
| `clientApproved` | `boolean` | Allowed only when `status = ANSWERED` and `respondentRole = CLIENT` | Marks explicit client sign-off; developer/AI selections can never be `clientApproved` |

Validation invariants on `QuestionnaireAnswer`:
- When `status` is `NOT_SURE` or `SKIPPED`, primary answer fields (`selectedOptionIds`, `textValue`, `numberValue`, `dateValue`, `customAnswer`) must remain empty/null (`note` remains optional).
- When `status` is `ANSWERED`, payload fields must match `inputType`:
  - `SINGLE_CHOICE`: either `selectedOptionIds.size == 1` or non-blank `customAnswer` (mutually exclusive), with scalar fields null/blank.
  - `MULTIPLE_CHOICE`: at least one `selectedOptionIds` entry or non-blank `customAnswer`, with scalar fields null/blank.
  - `TEXT`: non-blank `textValue` or `customAnswer`, with options empty and number/date null.
  - `NUMBER`: non-null `numberValue` or non-blank `customAnswer`, with options empty and text/date null.
  - `DATE`: non-null `dateValue` (`YYYY-MM-DD`) or non-blank `customAnswer`, with options empty and text/number null.

Example: [questionnaire-submission.example.json](examples/questionnaire-submission.example.json)

---

### `POST /api/v1/briefs/questionnaire` *(Implemented — Phase 11.3)*

Generates a project-specific interactive `Questionnaire` grounded in `unclearRequirements`, `missingDecisions`, and `contradictions` while blocking questions about `confirmedRequirements` and preserving verbatim source `evidence`.

- **Method:** `POST`
- **Path:** `/api/v1/briefs/questionnaire`
- **Content-Type:** `application/json`
- **Produces:** `application/json`

#### Request Body: `QuestionnaireGenerationRequest`

| Field | Type | Validation | Description |
| :--- | :--- | :--- | :--- |
| `originalRequest` | `string` | `@NotBlank`, `@Size(min = 10, max = 20000)` | Original raw client request |
| `confirmedRequirements` | `Requirement[]` | `@NotNull`, `@Valid` | Confirmed requirements that must not be questioned |
| `unclearRequirements` | `Requirement[]` | `@NotNull`, `@Valid` | Unclear items needing targeted clarification |
| `missingDecisions` | `Requirement[]` | `@NotNull`, `@Valid` | Missing project decisions needing resolution |
| `evidence` | `EvidenceItem[]` | `@NotNull`, `@Valid` | Source quotes preserved & re-verified against `originalRequest` |
| `contradictions` | `Contradiction[]` | `@NotNull`, `@Valid` | Active conflicting statements needing choice resolution |
| `projectType` | `string \| null` | `@Size(max = 120)` | Optional project type context for conditional follow-ups (e.g. `E-commerce`, `Portfolio Website`) |
| `previousAnswers` | `QuestionnaireAnswer[]` | `@Valid` (optional) | Prior answers (including custom answers and `SKIPPED` / `NOT_SURE` states) driving conditional branching and duplicate suppression |

#### Response Body (`200 OK`): `QuestionnaireGenerationResponse`

| Field | Type | Description |
| :--- | :--- | :--- |
| `originalRequest` | `string` | Echoed source request |
| `questionnaire` | `Questionnaire` | Prioritized project-specific questions with grounded options, reasons, capabilities, and gap references |
| `preservedEvidence` | `EvidenceItem[]` | Verbatim-verified source quotes and offsets preserved from `originalRequest` |

---

### `POST /api/v1/briefs/questionnaire/validate` *(Implemented — Phase 11.5)*

Validates a `QuestionnaireSubmission` against its `Questionnaire` rules (`inputType`, option IDs, capability flags, bounds, approval authority) and separates decisions into `originalClientConfirmed`, `userProvidedDecisions`, `clientApprovedDecisions`, `aiRecommendations`, and `unresolvedDecisions`. Developer/team/AI selections are never elevated to client-approved decisions.

---

### `POST /api/v1/briefs/refine` *(Implemented — Phase 11.6 & Phase 11.7)*

Statelessly refines an existing `BriefAnalysisResponse` (`currentBriefAnalysis`) using validated `Questionnaire` + `QuestionnaireSubmission` inputs, returning `RefineBriefResponse` (`refinedBriefAnalysis`, `validationSummary`, `resolvedQuestionIds`, `keptUnresolvedQuestionIds`, `readinessBefore`, `readinessAfter`, `readinessScoreBefore`, `readinessScoreAfter`). Updates requirements, scope, deliverables, timeline, and responsibilities from genuinely resolved client-approved decisions while preserving original confirmed facts and source evidence, preserving remaining untouched/skipped conflicts, demoting conflict-introducing answers back to unresolved, and exposing transparent readiness score breakdowns (`((readyCount * 1.0 + needsClarificationCount * 0.5) / 6) * 100`).

---

## Developer Preference Models *(Phase 12.1)*

### `DeveloperPreferences`

| Field | Type | Validation | Description |
| :--- | :--- | :--- | :--- |
| `experienceLevel` | `ExperienceLevel` | `@NotNull` | `BEGINNER`, `INTERMEDIATE`, or `EXPERIENCED` |
| `preferredLanguages` | `string[]` | `@NotEmpty`, `@Size(max = 10)`, non-blank distinct entries (`<= 50` chars each) | Preferred implementation languages |
| `budgetTier` | `BudgetTier` | `@NotNull` | `LOW`, `MODERATE`, `HIGH`, or `FLEXIBLE` |
| `maxBudgetUsd` | `number \| null` | `@DecimalMin("0.0")` (when present) | Optional explicit numeric budget ceiling in USD |
| `projectComplexity` | `ProjectComplexity` | `@NotNull` | `SIMPLE`, `MODERATE`, or `COMPLEX` |
| `developmentTimeline` | `DevelopmentTimeline` | `@NotNull`, `@Valid` (`durationDays` `1..1825`, non-blank `summary` `<= 120` chars, `fixedDeadline`) | Target engineering schedule |
| `preferredAiTool` | `AiCodingTool` | `@NotNull` | Preferred AI coding assistant (`ANTIGRAVITY`, `CURSOR`, `CLAUDE_CODE`, `GITHUB_COPILOT`, `WINDSURF`, `CODEX`, `CHATGPT`, `GENERIC`, `OTHER`) |
| `customAiToolName` | `string \| null` | Required non-blank (`<= 80` chars) when `preferredAiTool = OTHER` | Custom coding tool label |
| `additionalNotes` | `string \| null` | `@Size(max = 500)` | Optional engineering preference notes |

Example: [developer-preferences.example.json](examples/developer-preferences.example.json)

---

### `POST /api/v1/briefs/guidance` *(Implemented — Phase 12.2 & Phase 12.3)*

Accepts `TechGuidanceRequest` (`briefAnalysis` + `developerPreferences`) and returns `TechGuidanceResponse` with advisory technology recommendations across all six domains (`FRONTEND`, `BACKEND`, `DATABASE`, `SECURITY`, `TESTING`, `DEPLOYMENT`), viable `TechnologyAlternative` options, `unnecessaryTechnologiesAvoided`, `unresolvedBriefBlockers`, independent plain-language `technologyExplanations`, and an explicit `advisoryDisclaimer` keeping recommendations strictly separated from client requirements.

---

### `POST /api/v1/briefs/guidance/explain` *(Implemented — Phase 12.3)*

Accepts `TechExplanationRequest` (`briefAnalysis`, `developerPreferences`, `recommendations`) and returns `TechExplanationResponse` containing one independent `TechnologyExplanation` per discrete technology (`name`, `category`, `whatItIs`, `whyRecommended`, `projectSpecificUse`, `advantages`, `limitations`, and jargon-free `beginnerExplanation`).

---

### `POST /api/v1/briefs/guidance/payments` *(Implemented — Phase 12.4)*

Accepts `TechGuidanceRequest` (`briefAnalysis` + `developerPreferences`) and returns `PaymentGuidance`. Shown (`applicable = true`) **only** for payment-related projects (e-commerce, checkout, billing, subscriptions), comparing Razorpay, Cashfree, Stripe, PayPal, and relevant alternatives across use cases, `integrationComplexity`, `geographicConsiderations`, and official documentation URLs without inventing pricing or availability claims. For non-payment or payment-excluded projects, `applicable = false` (`options = []`) and `TechGuidanceResponse.paymentGuidance` is omitted (`null`).

---

### `POST /api/v1/briefs/guidance/validate-stack` *(Implemented — Phase 12.5)*

Accepts `TechStackSelectionRequest` (`briefAnalysis`, `developerPreferences`, `aiGuidance`, `selections` with `RECOMMENDED` / `ALTERNATIVE` / `CUSTOM` entries and `userApproved` flags) and returns `TechStackValidationResponse` checking runtime, database/hosting, testing-language, and `outOfScope` compatibility while strictly separating `aiRecommendations` from `userApprovedTechnicalDecisions` and `unapprovedTechProposals`.

---

### `POST /api/v1/briefs/blueprint` *(Implemented — Phase 13.1)*

Accepts `DevelopmentBlueprintRequest` (`briefAnalysis`, `developerPreferences`, `selectedTechnologies`, optional `selectedPaymentGateway`) and returns `DevelopmentBlueprintResponse` covering `architecture`, `modules`, `workflows`, `dataRequirements`, `security`, `testing`, and explicit `unresolvedDecisions`. Derived solely from confirmed/refined requirements and selected technologies; never invents or auto-approves missing features, conflicts, or excluded `outOfScope` items.

---

### `POST /api/v1/briefs/prompt` *(Implemented — Phase 13.2)*

Accepts `CodingPromptRequest` (`briefAnalysis`, `developerPreferences`, `blueprint`, `targetMode`, optional `additionalEngineeringNotes`) and returns `CodingPromptResponse` with a complete copy-ready `promptMarkdown` covering requirements, selected stack, architecture, features, security, testing, and implementation constraints while explicitly excluding unapproved features (`excludedUnapprovedItems`) and labeling unresolved decisions (`labeledUnresolvedDecisions` / `[UNRESOLVED ...]`).

---

### `POST /api/v1/briefs/prompts/phased` *(Implemented — Phase 13.3)*

Accepts `PhasedPromptRequest` (`briefAnalysis`, `developerPreferences`, `blueprint`, optional `maxCharsPerPrompt` defaulting to `1800`) and returns `PhasedPromptResponse` with sequential dependency-ordered `SequentialDevelopmentPrompt` steps (`PHASE-1`..`PHASE-5`), each bounded in length, carrying `phaseObjective`, `implementationScope`, `requiredTechnologies`, `verificationSteps`, explicit `stopInstruction`, and avoiding repeated context across phases.

---

### `POST /api/v1/briefs/prompts/customized` *(Implemented — Phase 13.4)*

Accepts `CustomizedPromptRequest` (`briefAnalysis`, `developerPreferences`, `blueprint`, `deliveryMode` = `MASTER` | `PHASE_WISE`) and returns `CustomizedPromptResponse` pairing explicit tool customization & capability-boundary metadata (`ToolCustomizationProfile` for `ANTIGRAVITY`, `CURSOR`, `CLAUDE_CODE`, `CODEX`, `GITHUB_COPILOT`, or `GENERIC`) with either `masterPrompt` or sequential `phaseWisePrompts`. Never assumes unconfigured MCP servers, live internet access, autonomous terminals (where absent), or remote deployment credentials.

#### Standard Error Responses

Errors use `ApiErrorResponse` (handled centrally by `GlobalExceptionHandler`):

- **`400 Bad Request`**: Validation failure (e.g., blank/out-of-range fields, tampered `clientApproved` flags, or invalid `https://` URLs populated in `validationErrors`) or malformed JSON.
- **`429 Too Many Requests`**: Per-client per-minute rate limit / AI quota exceeded (`Retry-After: 60`, `X-RateLimit-Limit`, `X-RateLimit-Remaining`).
- **`500 Internal Server Error`**: Unexpected server failure.
- **`502 Bad Gateway` / `503 Service Unavailable`**: Safe sanitized upstream AI provider failure (missing key, malformed response, timeout, or upstream overload) without leaking secrets.

Example `400 Bad Request`:

```json
{
  "timestamp": "2026-12-27T08:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Request validation failed",
  "path": "/api/v1/briefs/analyze",
  "validationErrors": {
    "originalRequest": "originalRequest must not be blank"
  }
}
```
