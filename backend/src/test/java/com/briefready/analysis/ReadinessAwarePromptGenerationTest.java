package com.briefready.analysis;

import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.ClarificationQuestion;
import com.briefready.api.brief.dto.CodingPromptRequest;
import com.briefready.api.brief.dto.CodingPromptResponse;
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
import com.briefready.api.brief.dto.PromptReadinessStatus;
import com.briefready.api.brief.dto.PromptTargetMode;
import com.briefready.api.brief.dto.QuestionPriority;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReadinessAwarePromptGenerationTest {

    private final DevelopmentBlueprintService blueprintService = new DevelopmentBlueprintService();
    private final CodingPromptService codingPromptService = new CodingPromptService();
    private final PhasedPromptService phasedPromptService = new PhasedPromptService();

    @Test
    void returnsDraftPreviewAndBlocksAffectedPhasesWhenCriticalDecisionsAndStackApprovalsRemain() {
        BriefAnalysisResponse briefWithPaymentBlocker = new BriefAnalysisResponse(
                "Build an online store website in 15 days with online checkout.",
                List.of(
                        new Requirement("REQ-1", "Project Type", "Online store website", RequirementClassification.CONFIRMED, "online store website", "Explicitly stated."),
                        new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Explicitly stated.")
                ),
                List.of(
                        new Requirement("REQ-PAY", "Payment Processing", "Payment gateway provider decision", RequirementClassification.UNCLEAR, "online checkout", "No payment gateway chosen yet.")
                ),
                List.of(),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "Online store website", "online store website", true, false)
                ),
                List.of(
                        new ClarificationQuestion("Q-PAY", "Which payment gateway should process online checkout?", QuestionPriority.HIGH, "Required before implementing payment adapter.")
                ),
                new DraftBrief("Online Store MVP", "Storefront with checkout pending gateway.", List.of("Online store website"), List.of(), "15 days", List.of(), List.of("All confirmed checkout and storefront tests pass.")),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY)
        );

        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript", "Java"),
                BudgetTier.LOW,
                new BigDecimal("100"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15 days", true),
                AiCodingTool.ANTIGRAVITY,
                null,
                null
        );

        // Frontend & Backend approved; Testing left unapproved -> blocks Phase 5; Payment blocker -> blocks Phases 2, 3, 4, 5; Phase 1 stays unblocked scaffolding
        List<SelectedCategoryTech> partialTech = List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript + Vite", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.NOT_REQUIRED, "Not required for this project", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + Input Validation", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5", false, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Docker + Render", true, null)
        );

        DevelopmentBlueprintResponse blueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(briefWithPaymentBlocker, prefs, partialTech, null)
        );

        CodingPromptResponse masterDraft = codingPromptService.generate(
                new CodingPromptRequest(briefWithPaymentBlocker, prefs, blueprint, PromptTargetMode.MASTER, null)
        );

        assertThat(masterDraft.promptReadinessStatus()).isEqualTo(PromptReadinessStatus.DRAFT_PREVIEW);
        assertThat(masterDraft.draftPreview()).isTrue();
        assertThat(masterDraft.title()).startsWith("[Draft Preview]");
        assertThat(masterDraft.criticalBlockers()).anyMatch(b -> b.toLowerCase().contains("payment"));
        assertThat(masterDraft.pendingStackApprovals()).anyMatch(p -> p.contains("TESTING"));
        assertThat(masterDraft.promptMarkdown())
                .contains("DRAFT PREVIEW (BLOCKERS REMAIN — NOT DEVELOPMENT-READY)")
                .contains("[CRITICAL BLOCKER]")
                .contains("[PENDING STACK APPROVAL]");

        PhasedPromptResponse phasedDraft = phasedPromptService.generate(
                new PhasedPromptRequest(briefWithPaymentBlocker, prefs, blueprint, 2200)
        );

        assertThat(phasedDraft.promptReadinessStatus()).isEqualTo(PromptReadinessStatus.DRAFT_PREVIEW);
        assertThat(phasedDraft.draftPreview()).isTrue();
        assertThat(phasedDraft.readinessSummary()).containsIgnoringCase("Draft Preview Only");
        assertThat(phasedDraft.criticalBlockers()).isNotEmpty();
        assertThat(phasedDraft.pendingStackApprovals()).anyMatch(p -> p.contains("TESTING"));

        List<SequentialDevelopmentPrompt> phases = phasedDraft.prompts();
        assertThat(phases).hasSize(5);

        // Phase 1 skeleton is unblocked scaffolding because Frontend & Backend are approved and core Scope is READY
        assertThat(phases.get(0).phaseId()).isEqualTo("PHASE-1");
        assertThat(phases.get(0).blocked()).isFalse();
        assertThat(phases.get(0).blockingReasons()).isEmpty();
        assertThat(phases.get(0).promptText()).contains("UNBLOCKED SCAFFOLDING (Draft Mode");

        // Phases 2, 3, 4, 5 are blocked by payment decision / pending Testing stack approval
        assertThat(phases.get(1).blocked()).isTrue();
        assertThat(phases.get(1).blockingReasons()).anyMatch(r -> r.toLowerCase().contains("payment"));
        assertThat(phases.get(1).promptText()).contains("BLOCKED (DRAFT PREVIEW ONLY");

        assertThat(phases.get(2).blocked()).isTrue();
        assertThat(phases.get(3).blocked()).isTrue();
        assertThat(phases.get(4).blocked()).isTrue();
        assertThat(phases.get(4).blockingReasons()).anyMatch(r -> r.contains("TESTING"));
    }

    @Test
    void promotesPromptsToDevelopmentReadyWhenBlockersResolvedAndAllRequiredTechApprovedIncludingNotRequiredLayers() {
        BriefAnalysisResponse resolvedBrief = new BriefAnalysisResponse(
                "Build a stateless online store website in 15 days with Stripe checkout.",
                List.of(
                        new Requirement("REQ-1", "Project Type", "Online store website", RequirementClassification.CONFIRMED, "online store website", "Explicitly stated."),
                        new Requirement("REQ-2", "Features", "Stripe checkout", RequirementClassification.CONFIRMED, "Stripe checkout", "Confirmed.")
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "Online store website", "online store website", true, false),
                        new Deliverable("DEL-2", "Stripe checkout", "Stripe checkout", true, false)
                ),
                List.of(),
                new DraftBrief("Online Store MVP", "Verified storefront with Stripe checkout.", List.of("Online store website", "Stripe checkout"), List.of(), "15 days", List.of("HTTPS + server webhook signature verification"), List.of("All backend and frontend tests pass.")),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY)
        );

        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.INTERMEDIATE,
                List.of("TypeScript", "Java"),
                BudgetTier.MODERATE,
                new BigDecimal("250"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15 days", true),
                AiCodingTool.CURSOR,
                null,
                null
        );

        // DATABASE is explicitly approved as NOT_REQUIRED; all other layers explicitly approved
        List<SelectedCategoryTech> fullApprovedTech = List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript + Vite", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.NOT_REQUIRED, "Not required for this project", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + Webhook Validation", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Docker + Render", true, null)
        );

        DevelopmentBlueprintResponse blueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(resolvedBrief, prefs, fullApprovedTech, "Stripe")
        );

        CodingPromptResponse masterReady = codingPromptService.generate(
                new CodingPromptRequest(resolvedBrief, prefs, blueprint, PromptTargetMode.MASTER, null)
        );

        assertThat(masterReady.promptReadinessStatus()).isEqualTo(PromptReadinessStatus.DEVELOPMENT_READY);
        assertThat(masterReady.draftPreview()).isFalse();
        assertThat(masterReady.criticalBlockers()).isEmpty();
        assertThat(masterReady.pendingStackApprovals()).isEmpty();
        assertThat(masterReady.readinessWarning()).isNull();
        assertThat(masterReady.title()).doesNotContain("[Draft Preview]");
        assertThat(masterReady.promptMarkdown()).contains("## Prompt Readiness Status: DEVELOPMENT-READY");

        PhasedPromptResponse phasedReady = phasedPromptService.generate(
                new PhasedPromptRequest(resolvedBrief, prefs, blueprint, 2200)
        );

        assertThat(phasedReady.promptReadinessStatus()).isEqualTo(PromptReadinessStatus.DEVELOPMENT_READY);
        assertThat(phasedReady.draftPreview()).isFalse();
        assertThat(phasedReady.criticalBlockers()).isEmpty();
        assertThat(phasedReady.pendingStackApprovals()).isEmpty();
        assertThat(phasedReady.readinessSummary()).startsWith("Development-Ready:");
        assertThat(phasedReady.prompts()).allSatisfy(phase -> {
            assertThat(phase.blocked()).isFalse();
            assertThat(phase.blockingReasons()).isEmpty();
            assertThat(phase.promptText()).contains("Status: DEVELOPMENT-READY");
        });
    }
}
