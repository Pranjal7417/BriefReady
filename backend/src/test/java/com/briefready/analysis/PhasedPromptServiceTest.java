package com.briefready.analysis;

import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintRequest;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.PhasedPromptRequest;
import com.briefready.api.brief.dto.PhasedPromptResponse;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.SequentialDevelopmentPrompt;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechSelectionSource;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PhasedPromptServiceTest {

    private final DevelopmentBlueprintService blueprintService = new DevelopmentBlueprintService();
    private final PhasedPromptService phasedPromptService = new PhasedPromptService();

    @Test
    void generatesCompactDependencyOrderedPhasesWithoutRepeatedContextOrOversizedPrompts() {
        BriefAnalysisResponse brief = new BriefAnalysisResponse(
                "Build a modern e-commerce website in 15 days with Stripe checkout. Do not include mobile apps.",
                List.of(
                        new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Explicit."),
                        new Requirement("REQ-2", "Features", "Stripe card checkout", RequirementClassification.CONFIRMED, "Stripe checkout", "Confirmed.")
                ),
                List.of(
                        new Requirement("REQ-1-MOD", "Design Details", "Visual styling for \"modern\"", RequirementClassification.UNCLEAR, "modern", "Ambiguous style.")
                ),
                List.of(
                        new Requirement("REQ-M1", "Acceptance Criteria", "Launch sign-off criteria", RequirementClassification.MISSING, null, "Omitted.")
                ),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false),
                        new Deliverable("DEL-2", "Stripe checkout", "Stripe checkout", true, false),
                        new Deliverable("DEL-UNCONF", "Loyalty points wallet", null, false, false)
                ),
                List.of(),
                new DraftBrief("E-commerce Storefront", "Overview", List.of("E-commerce website", "Stripe checkout"), List.of("Native mobile apps"), "15 days", List.of("HTTPS only"), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.MISSING, ReadinessStatus.READY, ReadinessStatus.MISSING)
        );

        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript", "Java"),
                BudgetTier.LOW,
                new BigDecimal("100"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day sprint", true),
                AiCodingTool.CURSOR,
                null,
                null
        );

        List<SelectedCategoryTech> selectedTech = List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript + Vite", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.RECOMMENDED, "Managed PostgreSQL", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + Input Validation", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Render + Vercel", true, null)
        );

        DevelopmentBlueprintResponse blueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(brief, prefs, selectedTech, "Stripe")
        );

        int maxChars = 1400;
        PhasedPromptResponse response = phasedPromptService.generate(
                new PhasedPromptRequest(brief, prefs, blueprint, maxChars)
        );

        // 1. Shared context stated once; excluded unapproved items & unresolved decisions tracked outside loop
        assertThat(response.sharedContextDigest()).contains("E-commerce Storefront").contains("Native mobile apps");
        assertThat(response.excludedUnapprovedItems())
                .anyMatch(s -> s.contains("Native mobile apps"))
                .anyMatch(s -> s.contains("Loyalty points wallet"));
        assertThat(response.unresolvedDecisionsToConfirmBeforeBuild())
                .anyMatch(s -> s.contains("REQ-1-MOD"))
                .anyMatch(s -> s.contains("REQ-M1"));

        List<SequentialDevelopmentPrompt> prompts = response.prompts();
        assertThat(prompts).hasSize(5);

        // 2. Strict phase dependency DAG (each phase depends only on earlier sequence phases)
        Set<String> seenIds = new HashSet<>();
        for (int i = 0; i < prompts.size(); i++) {
            SequentialDevelopmentPrompt p = prompts.get(i);
            assertThat(p.sequenceNumber()).isEqualTo(i + 1);
            assertThat(p.dependsOnPhaseIds()).allSatisfy(dep -> assertThat(seenIds).contains(dep));
            seenIds.add(p.phaseId());

            // 3. Required sections & explicit stop instruction present inside size limit
            assertThat(p.phaseObjective()).isNotBlank();
            assertThat(p.implementationScope()).isNotEmpty();
            assertThat(p.requiredTechnologies()).isNotEmpty();
            assertThat(p.verificationSteps()).isNotEmpty();
            assertThat(p.stopInstruction()).startsWith("STOP");

            assertThat(p.promptText().length()).isLessThanOrEqualTo(maxChars);
            assertThat(p.promptText())
                    .contains("Objective:")
                    .contains("Limited Scope")
                    .contains("Required Technologies:")
                    .contains("Verification Steps:")
                    .contains("STOP RULE:");

            // Unconfirmed deliverables never enter phase build scope
            assertThat(p.promptText().toLowerCase()).doesNotContain("loyalty points wallet");
        }

        // 4. Phase-specific tech isolation (Frontend phase does not pull Docker/Render; Phase 1 avoids Testing bloat)
        SequentialDevelopmentPrompt phase1 = prompts.get(0);
        SequentialDevelopmentPrompt phase4 = prompts.get(3);
        assertThat(phase1.dependsOnPhaseIds()).isEmpty();
        assertThat(phase1.requiredTechnologies()).doesNotContain("Vitest + JUnit 5", "Render + Vercel");
        assertThat(phase4.dependsOnPhaseIds()).containsExactly("PHASE-2", "PHASE-3");
        assertThat(phase4.requiredTechnologies()).containsExactly("React + TypeScript + Vite");

        // 5. Avoids repeating full sharedContextDigest inside every individual prompt
        assertThat(prompts)
                .allSatisfy(p -> assertThat(p.promptText()).doesNotContain(response.sharedContextDigest()));
    }
}
