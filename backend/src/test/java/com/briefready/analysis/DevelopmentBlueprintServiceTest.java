package com.briefready.analysis;

import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BlueprintModule;
import com.briefready.api.brief.dto.BlueprintWorkflow;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintRequest;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechSelectionSource;
import com.briefready.api.brief.dto.UnresolvedBlueprintDecision;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DevelopmentBlueprintServiceTest {

    private final DevelopmentBlueprintService blueprintService = new DevelopmentBlueprintService();

    @Test
    void buildsCompleteBlueprintAndPreservesUnresolvedDecisionsWithoutInventingOrApprovingMissingFeatures() {
        String source = "Build a modern e-commerce website in 15 days with Stripe card checkout. Do not include native mobile apps.";

        BriefAnalysisResponse refinedBrief = new BriefAnalysisResponse(
                source,
                List.of(
                        new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Explicitly requested."),
                        new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Explicit duration."),
                        new Requirement("REQ-3", "Features", "Stripe card checkout", RequirementClassification.CONFIRMED, "Stripe card checkout", "Client approved."),
                        new Requirement("REQ-CON", "Constraints", "HTTPS only and audit logging required", RequirementClassification.CONFIRMED, "HTTPS only", "Security constraint."),
                        new Requirement("REQ-EX", "Constraints", "Do not include native mobile apps", RequirementClassification.CONFIRMED, "Do not include native mobile apps", "Excluded.")
                ),
                List.of(
                        new Requirement("REQ-1-MOD", "Design Details", "Visual direction for \"modern\"", RequirementClassification.UNCLEAR, "modern", "Client wrote modern without specifics.")
                ),
                List.of(
                        new Requirement("REQ-M1", "Responsibilities", "Hosting and operations ownership", RequirementClassification.MISSING, null, "Hosting owner omitted."),
                        new Requirement("REQ-M2", "Acceptance Criteria", "Launch sign-off criteria", RequirementClassification.MISSING, null, "Sign-off omitted.")
                ),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "E-commerce website storefront", "e-commerce website", true, false),
                        new Deliverable("DEL-2", "Stripe card checkout", "Stripe card checkout", true, false),
                        // Unconfirmed deliverable must NOT become a built module
                        new Deliverable("DEL-UNCONF", "Loyalty points wallet", null, false, false)
                ),
                List.of(),
                new DraftBrief(
                        "E-commerce Website MVP",
                        "Refined brief.",
                        List.of("E-commerce website storefront", "Stripe card checkout"),
                        List.of("Native mobile apps", "Social community forum"),
                        "15-day duration (To be confirmed: Start date)",
                        List.of("Do not include native mobile apps"),
                        List.of()
                ),
                List.of(
                        new Contradiction("CON-1", "Conflicting launch targets.", List.of("15 days", "June 1"), "Schedule ambiguity.")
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
                ExperienceLevel.INTERMEDIATE,
                List.of("Java", "TypeScript"),
                BudgetTier.MODERATE,
                new BigDecimal("250"),
                ProjectComplexity.MODERATE,
                new DevelopmentTimeline(15, "15-day sprint", true),
                AiCodingTool.CURSOR,
                null,
                null
        );

        List<SelectedCategoryTech> selectedTech = List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript + Vite + Tailwind CSS", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.RECOMMENDED, "Managed PostgreSQL", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + Server Input Validation", true, null),
                // Unapproved testing selection -> must appear in unapprovedTechnicalSelections & unresolvedDecisions
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.ALTERNATIVE, "Vitest + JUnit 5 + Playwright", false, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Render + Vercel", true, null)
        );

        DevelopmentBlueprintResponse response = blueprintService.generate(
                new DevelopmentBlueprintRequest(refinedBrief, prefs, selectedTech, "Stripe")
        );

        // 1. Architecture covers selected stack, out-of-scope guardrails, and separates approved vs unapproved tech
        assertThat(response.projectTitle()).isEqualTo("E-commerce Website MVP");
        assertThat(response.architecture().style()).contains("Modular Monolith with Single-Primary Persistence");
        assertThat(response.architecture().approvedTechnicalDecisions()).hasSize(5);
        assertThat(response.architecture().unapprovedTechnicalSelections())
                .singleElement()
                .satisfies(u -> assertThat(u.category()).isEqualTo(TechGuidanceCategory.TESTING));
        assertThat(response.architecture().outOfScopeGuardrails())
                .containsExactly("Native mobile apps", "Social community forum");

        // 2. Modules derived strictly from confirmed items; unconfirmed DEL-UNCONF & outOfScope NEVER enter modules
        assertThat(response.modules())
                .extracting(BlueprintModule::name)
                .anyMatch(n -> n.contains("E-commerce website"))
                .anyMatch(n -> n.contains("Stripe card checkout"))
                .noneMatch(n -> n.toLowerCase().contains("loyalty"))
                .noneMatch(n -> n.toLowerCase().contains("mobile"))
                .noneMatch(n -> n.toLowerCase().contains("forum"));

        // 3. Workflows cover primary user journey + verified checkout with open decision gates
        assertThat(response.workflows())
                .extracting(BlueprintWorkflow::name)
                .anyMatch(w -> w.contains("Primary User Journey"))
                .anyMatch(w -> w.contains("Checkout & Payment Reconciliation"));

        // 4. Data, Security, and Testing sections grounded cleanly
        assertThat(response.dataRequirements().storageMode()).contains("Managed PostgreSQL");
        assertThat(response.dataRequirements().confirmedDataEntities()).isNotEmpty();
        assertThat(response.security().baselineControls())
                .anyMatch(c -> c.contains("Stripe"))
                .anyMatch(c -> c.contains("HTTPS only and audit logging required"));
        assertThat(response.security().unresolvedSecurityDecisions())
                .anyMatch(s -> s.contains("REQ-M1"));
        assertThat(response.testing().selectedTestingApproach()).contains("Pending tech approval");
        assertThat(response.testing().acceptanceChecks())
                .anyMatch(c -> c.startsWith("To be confirmed"));

        // 5. Unresolved decisions explicitly preserve conflict, unclear, missing, unconfirmed deliverable, & unapproved tech
        assertThat(response.unresolvedDecisions())
                .extracting(UnresolvedBlueprintDecision::sourceId)
                .contains("CON-1", "REQ-1-MOD", "REQ-M1", "REQ-M2", "DEL-UNCONF", "TECH-TESTING");
        assertThat(response.provenanceBoundaryNote())
                .containsIgnoringCase("MUST NOT be invented");
    }

    @Test
    void reflectsStatelessArchitectureWhenStatelessStorageIsSelected() {
        BriefAnalysisResponse brief = new BriefAnalysisResponse(
                "Build a client brief converter web tool with no database needed.",
                List.of(new Requirement("REQ-1", "Project Type", "Client brief converter web tool", RequirementClassification.CONFIRMED, "client brief converter", "Confirmed.")),
                List.of(),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "Brief converter API & UI", "client brief converter", true, false)),
                List.of(),
                new DraftBrief("BriefReady Converter", "Overview", List.of("Brief converter"), List.of(), "15 days", List.of(), List.of("All API tests pass")),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY)
        );

        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript", "Java"),
                BudgetTier.LOW,
                BigDecimal.ZERO,
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day hackathon", true),
                AiCodingTool.ANTIGRAVITY,
                null,
                null
        );

        List<SelectedCategoryTech> statelessSelections = List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript + Vite", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.RECOMMENDED, "Stateless In-Memory Processing", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + Validation + CORS", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Render + Vercel", true, null)
        );

        DevelopmentBlueprintResponse response = blueprintService.generate(
                new DevelopmentBlueprintRequest(brief, prefs, statelessSelections, null)
        );

        assertThat(response.architecture().style()).isEqualTo("Stateless Modular Monolith");
        assertThat(response.dataRequirements().stateAndRetentionNotes())
                .anyMatch(note -> note.contains("Stateless per-request processing"));
        assertThat(response.unresolvedDecisions()).isEmpty();
        assertThat(response.testing().acceptanceChecks()).containsExactly("All API tests pass");
    }
}
