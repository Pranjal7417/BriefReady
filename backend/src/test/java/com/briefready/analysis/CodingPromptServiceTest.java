package com.briefready.analysis;

import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.CodingPromptRequest;
import com.briefready.api.brief.dto.CodingPromptResponse;
import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintRequest;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.PromptTargetMode;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechSelectionSource;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CodingPromptServiceTest {

    private final DevelopmentBlueprintService blueprintService = new DevelopmentBlueprintService();
    private final CodingPromptService codingPromptService = new CodingPromptService();

    @Test
    void generatesCompleteCopyablePromptExcludingUnapprovedFeaturesAndLabelingUnresolvedDecisions() {
        String source = "Build a modern e-commerce website in 15 days with Stripe card checkout. Do not include native mobile apps.";

        BriefAnalysisResponse refinedBrief = new BriefAnalysisResponse(
                source,
                List.of(
                        new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Explicitly requested."),
                        new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Explicit duration."),
                        new Requirement("REQ-3", "Features", "Stripe card checkout", RequirementClassification.CONFIRMED, "Stripe card checkout", "Client approved."),
                        new Requirement("REQ-CON", "Constraints", "HTTPS only and zero hardcoded API keys", RequirementClassification.CONFIRMED, "HTTPS only", "Security constraint.")
                ),
                List.of(
                        new Requirement("REQ-1-MOD", "Design Details", "Visual style for \"modern\"", RequirementClassification.UNCLEAR, "modern", "Ambiguous aesthetic preference.")
                ),
                List.of(
                        new Requirement("REQ-M1", "Responsibilities", "Hosting ownership", RequirementClassification.MISSING, null, "Not specified."),
                        new Requirement("REQ-M2", "Features", "AI product recommendation chatbot", RequirementClassification.MISSING, null, "Not approved or requested by client.")
                ),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "E-commerce website storefront", "e-commerce website", true, false),
                        new Deliverable("DEL-2", "Stripe card checkout", "Stripe card checkout", true, false),
                        new Deliverable("DEL-UNCONF", "Crypto wallet loyalty program", null, false, false)
                ),
                List.of(),
                new DraftBrief(
                        "E-commerce Storefront MVP",
                        "Refined project brief.",
                        List.of("E-commerce website storefront", "Stripe card checkout"),
                        List.of("Native mobile apps"),
                        "15-day duration (To be confirmed: Start date)",
                        List.of("HTTPS only and zero hardcoded API keys"),
                        List.of()
                ),
                List.of(
                        new Contradiction("CON-1", "Conflicting launch schedule statements.", List.of("15 days", "October 1"), "Schedule conflict.")
                ),
                new ReadinessAssessment(
                        ReadinessStatus.READY,
                        ReadinessStatus.READY,
                        ReadinessStatus.NEEDS_CLARIFICATION,
                        ReadinessStatus.MISSING,
                        ReadinessStatus.READY,
                        ReadinessStatus.MISSING
                )
        );

        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript", "Java"),
                BudgetTier.LOW,
                new BigDecimal("100"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day solo MVP sprint", true),
                AiCodingTool.CURSOR,
                null,
                null
        );

        List<SelectedCategoryTech> selectedTech = List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript + Vite + Tailwind CSS", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.RECOMMENDED, "Managed PostgreSQL", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + Input Validation", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.ALTERNATIVE, "Vitest + JUnit 5 + Playwright", false, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Render + Vercel", true, null)
        );

        DevelopmentBlueprintResponse blueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(refinedBrief, prefs, selectedTech, "Stripe")
        );

        CodingPromptResponse response = codingPromptService.generate(
                new CodingPromptRequest(
                        refinedBrief,
                        prefs,
                        blueprint,
                        PromptTargetMode.FULL_MVP,
                        "Keep endpoints stateless and modular."
                )
        );

        String markdown = response.promptMarkdown();

        // 1. Complete sections included
        assertThat(markdown)
                .contains("## Role & Target Execution Context")
                .contains("## Verified Client Requirements")
                .contains("## Confirmed Features & Deliverables In Scope")
                .contains("## Excluded & Unapproved Features")
                .contains("## Selected & Approved Technology Stack")
                .contains("## Architecture Modules & Confirmed Workflows")
                .contains("## Data Requirements")
                .contains("## Security & Implementation Constraints")
                .contains("## Testing & Acceptance Plan")
                .contains("## Unresolved Decisions");

        // 2. Confirmed stack, preferences, constraints & custom notes included cleanly
        assertThat(response.targetAiTool()).isEqualTo(AiCodingTool.CURSOR);
        assertThat(markdown)
                .contains("Cursor")
                .contains("BEGINNER")
                .contains("15 days")
                .contains("E-commerce website storefront")
                .contains("Stripe card checkout")
                .contains("[APPROVED TECH | BACKEND] Java 21 + Spring Boot")
                .contains("HTTPS only and zero hardcoded API keys")
                .contains("Keep endpoints stateless and modular.");

        // 3. Unapproved features, outOfScope, & unapproved tech are EXCLUDED from confirmed scope and marked DO NOT BUILD
        assertThat(response.includedConfirmedFeatures())
                .noneMatch(f -> f.toLowerCase().contains("crypto"))
                .noneMatch(f -> f.toLowerCase().contains("mobile"))
                .noneMatch(f -> f.toLowerCase().contains("chatbot"));

        assertThat(response.excludedUnapprovedItems())
                .anyMatch(item -> item.contains("[OUT OF SCOPE]") && item.contains("Native mobile apps"))
                .anyMatch(item -> item.contains("[UNCONFIRMED DELIVERABLE — EXCLUDED]") && item.contains("Crypto wallet loyalty program"))
                .anyMatch(item -> item.contains("[UNAPPROVED TECH SELECTION]") && item.contains("Vitest + JUnit 5 + Playwright"))
                .anyMatch(item -> item.contains("[MISSING / UNAPPROVED FEATURE]") && item.contains("AI product recommendation chatbot"));

        assertThat(markdown)
                .contains("[DO NOT BUILD] [UNCONFIRMED DELIVERABLE — EXCLUDED] Crypto wallet loyalty program")
                .contains("[DO NOT BUILD] [OUT OF SCOPE] Native mobile apps")
                .contains("[UNAPPROVED TECH — DO NOT LOCK] TESTING: Vitest + JUnit 5 + Playwright");

        // 4. Unresolved decisions clearly labeled & readiness warning surfaced
        assertThat(response.readinessWarning()).containsIgnoringCase("unresolved");
        assertThat(response.labeledUnresolvedDecisions())
                .anyMatch(u -> u.contains("[UNRESOLVED | HIGH | CON-1"))
                .anyMatch(u -> u.contains("[UNRESOLVED |") && u.contains("REQ-1-MOD"))
                .anyMatch(u -> u.contains("[UNRESOLVED |") && u.contains("REQ-M1"));
    }

    @Test
    void clearsReadinessWarningWhenAllRequirementsAndTechAreFullyApproved() {
        BriefAnalysisResponse cleanBrief = new BriefAnalysisResponse(
                "Build a stateless brief converter API and UI in 15 days.",
                List.of(
                        new Requirement("REQ-1", "Project Type", "Brief converter tool", RequirementClassification.CONFIRMED, "brief converter", "Explicit.")
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "Brief converter API and UI", "brief converter", true, false)),
                List.of(),
                new DraftBrief("BriefReady Converter", "Overview", List.of("Brief converter API and UI"), List.of(), "15 days", List.of("Stateless architecture"), List.of("All unit and API tests pass")),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY)
        );

        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.EXPERIENCED,
                List.of("Java", "TypeScript"),
                BudgetTier.MODERATE,
                new BigDecimal("200"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day sprint", true),
                AiCodingTool.OTHER,
                "Zed AI Agent",
                null
        );

        List<SelectedCategoryTech> approvedTech = List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.RECOMMENDED, "Stateless In-Memory Processing", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + CORS + Validation", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Docker + Render", true, null)
        );

        DevelopmentBlueprintResponse blueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(cleanBrief, prefs, approvedTech, null)
        );

        CodingPromptResponse response = codingPromptService.generate(
                new CodingPromptRequest(cleanBrief, prefs, blueprint, PromptTargetMode.BACKEND_API, null)
        );

        assertThat(response.title()).contains("Zed AI Agent").contains("BACKEND_API");
        assertThat(response.readinessWarning()).isNull();
        assertThat(response.labeledUnresolvedDecisions()).isEmpty();
        assertThat(response.promptMarkdown())
                .contains("Zed AI Agent")
                .contains("BACKEND_API")
                .contains("All unit and API tests pass");
    }
}
