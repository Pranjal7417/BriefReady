# Roadmap — BriefReady

## Phase 1: Project Setup & Scaffolding

- **Phase 1.1 — Repository & Planning Initialization (Current)**
  - Initialize fresh Git repository and top-level structure (`backend/`, `frontend/`, `docs/`).
  - Add `.gitignore`, `.env.example`, and core planning documentation (`README.md`, `ARCHITECTURE.md`, `ROADMAP.md`, `PROJECT_STATUS.md`, `AI_DISCLOSURE.md`).
- **Phase 1.2 — Application Skeletons**
  - Initialize Maven + Spring Boot (Java 21) project in `backend/` with health endpoint and `RestClient` configuration.
  - Initialize Vite + React + TypeScript + Tailwind CSS project in `frontend/`.

## Phase 2: Core MVP Pipeline

- **Backend Brief Generation**
  - Implement Gemini API integration via Spring `RestClient`.
  - Define structured brief schema: Confirmed, Unclear, and Missing requirements, source evidence, ambiguities, deliverables checklist, and clarification questions.
- **Frontend Brief Workspace**
  - Build raw request input view and structured brief output view.
  - Add inline editing for brief items and copyable output (Markdown/plain text).

## Phase 3: Planned Improvements

1. **Evidence Integrity and Traceability**
   - Deterministic verification that cited evidence snippets match the original pasted input.
   - Visual traceability linking each requirement/deliverable to its source evidence.
2. **Contradiction and Scope-Risk Detection**
   - Detect conflicting requirements or constraints across the pasted request.
   - Highlight scope-creep risks and unstated technical/operational dependencies.
3. **Prioritized Clarification and Readiness Assessment**
   - Rank clarification questions by blocking impact and decision urgency.
   - Present an actionable readiness summary indicating whether work can start safely.

## Phase 4: Hardening & Hackathon Demo

- Input edge-case handling (short, noisy, or oversized requests) and graceful API error states.
- End-to-end verification and demo preparation for HackTheFuture Hackathon 2026.
