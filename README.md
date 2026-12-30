# BriefReady

**HackTheFuture Hackathon 2026**  
**Team:** 404 Brain Cells  
**Institution:** DIT University, Dehradun

## Objective

BriefReady is an evidence-grounded web application that converts raw pasted client requests (emails, chat threads, discovery notes, RFPs) into verified project briefs, structured clarification questionnaires, beginner-friendly technology guidance, architectural blueprints, and safe AI coding prompts.

## Actual Implemented Functionality

### Core Brief Analysis (v1)
- **Seven-Step Guided Results Workspace:** Beginner-friendly workflow (`1. Confirmed Scope`, `2. Unclear & Missing`, `3. Conflicts & Risks`, `4. Client Questions`, `5. Deliverables Checklist`, `6. Readiness Check`, `7. Final Draft Brief`) with collapsible full original request text and inline `View Source` toggles displaying verified snippets, character offsets, and surrounding context.
- **Evidence Integrity & Traceability:** Word-boundary and negation-aware verification (`EvidenceMatcher`, `EvidenceValidator`, `RequirementClassifier`) downgrades unsupported or contradictory claims and prevents `MISSING` decisions from entering confirmed deliverables.
- **Neutral Contradiction Detection:** Flags conflicting deadline, responsibility, feature constraint, and scope statements side-by-side without guessing a winner (`ContradictionDetector`) and emits `HIGH`-priority clarification questions.
- **Editable & Copyable Outputs:** Inline editing for `DraftBrief` sections and `Deliverables` checklist (distinguishing `Human Edited` and `User Added` entries), clipboard copy for Brief, Checklist, Questions, Blueprint sections, and Coding Prompts, plus full `Reset Analysis` state isolation.

### Interactive Clarification, Tech Guidance & Blueprint Studio (v2)
- **Adaptive Interactive Questionnaire:** Generates project-specific single-choice (radio), multiple-choice (checkbox), text, number, and date questions with option explanations, priority badges, custom answers, `Skip`/`Not Sure`, progress tracking, strict client-approval provenance verification, and stateless brief refinement (`POST /api/v1/briefs/questionnaire`, `/questionnaire/validate`, `/refine`).
- **Beginner-Friendly Technology Guidance & Payment Comparisons:** Generates stack recommendations tailored to developer experience, budget, complexity, and timeline across 6 layers (`FRONTEND`, `BACKEND`, `DATABASE`, `SECURITY`, `TESTING`, `DEPLOYMENT`) with plain-language `Learn More` guides, alternatives, Recommended/Alternative/Custom selection controls, compatibility validation, and payment-only gateway comparisons (`Razorpay`, `Cashfree`, `Stripe`, `PayPal`, `Paddle`, `Square`) surfaced strictly when payment workflows apply.
- **Project Blueprint & Tool-Customized Coding Prompts:** Synthesizes verified blueprints (`modules`, `workflows`, `dataRequirements`, `security`, `testing`, explicit `unresolvedDecisions`) and editable copyable `MASTER` or sequential `PHASE_WISE` prompts tailored for **Google Antigravity**, **Cursor**, **Claude Code**, **OpenAI Codex**, **GitHub Copilot**, and **Generic AI Coding Tools** without assuming unconfigured MCP servers, live internet access, or automatic execution.
- **Security & Quota Protection:** Stateless execution, per-client per-minute rate limiting (`ApiRateLimitFilter`, HTTP `429`), untrusted-input delimiting (`<UNTRUSTED_CLIENT_REQUEST>`), disabled Gemini tool calling (`mode=NONE`), `https://` URL enforcement, secret redaction, and passive prompt sanitization (`GeneratedPromptSafetySupport`).

## Tech Stack

- **Backend:** Java 21 bytecode (`--release 21`), Spring Boot 3.3.2, Maven, Gemini API via Spring `RestClient`, OpenAPI/Swagger (`springdoc`)
- **Frontend:** React 18, TypeScript, Vite, Tailwind CSS v4, Axios, Vitest
- **Architecture:** Stateless modular monolith (no database or Redis)

## Repository Structure

```text
BriefReady/
├── backend/                  # Java 21 / Spring Boot / Maven stateless API + Dockerfile
├── frontend/                 # React / TypeScript / Vite / Tailwind UI + Nginx Dockerfile
├── docs/                     # API_CONTRACT.md, API_DOCUMENTATION.md, DEPLOYMENT.md, examples/
├── docker-compose.yml        # Two-container backend + frontend Compose definition
├── README.md                 # Project overview and quick start
├── ARCHITECTURE.md           # Modular monolith architecture and security layers
├── AI_DISCLOSURE.md          # Genuine AI assistance & runtime AI disclosure
├── BRIEFREADY_V2_PLAN.md     # BriefReady 2.0 architectural specification
├── ROADMAP.md                # Phased implementation roadmap
├── PROJECT_STATUS.md         # Current verified phase status, test metrics, and history
├── .env.example              # Environment variable template
└── .gitignore                # Git ignore rules
```

## Quick Start (Local Setup)

### Prerequisites
- Java 21+ (JDK 21–25 targeting `--release 21`), Maven 3.9+, Node.js 20+ / 22+, and npm (or Docker + Docker Compose)
- A Google Gemini API key for live AI mode (optional for `dev` mock mode)

### 1. Configure Environment Variables
Copy `.env.example` into your shell or an untracked `.env` file (never commit real keys):
- `GEMINI_API_KEY`: Gemini API key (leave `SPRING_PROFILES_ACTIVE` unset in production/real Gemini mode)
- `CORS_ALLOWED_ORIGINS`: `http://localhost:5173` (or your deployed HTTPS frontend origin)
- `VITE_API_BASE_URL`: `http://localhost:8080` (or your deployed HTTPS backend URL)

### 2. Run Locally (Backend + Frontend)
- **Backend (live Gemini mode, requires `GEMINI_API_KEY`):**
  ```bash
  cd backend
  mvn spring-boot:run
  ```
- **Backend (local mock mode without Gemini key):**
  ```bash
  mvn spring-boot:run -Dspring-boot.run.profiles=dev
  ```
- **Frontend (`http://localhost:5173`):**
  ```bash
  cd frontend
  npm ci
  npm run dev
  ```

### 3. Docker Compose
Validate and run both services with:
```bash
docker-compose config --quiet
docker-compose up -d --build --wait
```
See [docs/API_DOCUMENTATION.md](docs/API_DOCUMENTATION.md) for endpoint contracts and [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) for judge/public deployment details.

## Current Verified Status & Limitations

- **Verified Tests & Builds:** `130/130` backend JUnit tests passing (`41` test classes) + packaged JAR (`BUILD SUCCESS`), `33/33` frontend Vitest tests passing (`10` test files) + `tsc -b` + `vite build` (`114` modules), and `docker-compose config --quiet` valid (`COMPOSE_EXIT=0`).
- **Known Limitations:**
  - Live external Gemini API verification (Phase 15.2) could not run against external servers because `GEMINI_API_KEY` is not set in this workspace (fail-closed `LIVE_UNCONFIGURED` HTTP `502` verified on production profile without mock fallback).
  - Live Docker container build/startup did not run in Phase 15.4 because the local Docker daemon (`docker_engine` pipe) is not running in this environment.
- See [PROJECT_STATUS.md](PROJECT_STATUS.md) for the complete verification log.
