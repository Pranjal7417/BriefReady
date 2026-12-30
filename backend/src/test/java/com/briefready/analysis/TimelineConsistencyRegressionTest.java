package com.briefready.analysis;

import com.briefready.ai.MockTechGuidanceAiProvider;
import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.CompatibilitySeverity;
import com.briefready.api.brief.dto.CustomizedPromptRequest;
import com.briefready.api.brief.dto.CustomizedPromptResponse;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintRequest;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.PromptDeliveryMode;
import com.briefready.api.brief.dto.PromptTargetMode;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.TechCompatibilityIssue;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import com.briefready.api.brief.dto.TechSelectionSource;
import com.briefready.api.brief.dto.TechStackSelectionRequest;
import com.briefready.api.brief.dto.TechStackValidationResponse;
import com.briefready.api.brief.dto.UnresolvedBlueprintDecision;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TimelineConsistencyRegressionTest {

    private final TechGuidanceService techGuidanceService = new TechGuidanceService(new MockTechGuidanceAiProvider());
    private final TechStackCompatibilityService compatibilityService = new TechStackCompatibilityService();
    private final DevelopmentBlueprintService blueprintService = new DevelopmentBlueprintService();
    private final CodingPromptService codingPromptService = new CodingPromptService();
    private final PhasedPromptService phasedPromptService = new PhasedPromptService();
    private final CustomizedPromptService customizedPromptService =
            new CustomizedPromptService(codingPromptService, phasedPromptService);

    @Test
    void neverOverridesConfirmed15DayClientDurationWithDefault30DayTargetAcrossPipeline() {
        BriefAnalysisResponse fifteenDayBrief = build15DayClientBrief("15-day duration (To be confirmed: Start date and deadline details)");
        DeveloperPreferences unmodifiedDefault30Prefs = buildPrefsWithTimeline(30, "30 days target", false);

        // 1. Tech Guidance automatically uses confirmed 15 days instead of default 30
        TechGuidanceResponse guidance = techGuidanceService.recommend(
                new TechGuidanceRequest(fifteenDayBrief, unmodifiedDefault30Prefs)
        );
        assertThat(guidance.architectureOverview())
                .contains("15 days")
                .doesNotContain("30 days");
        assertThat(guidance.unresolvedBriefBlockers())
                .noneMatch(b -> b.contains("TIMELINE-CONFLICT") || b.contains("conflicts with confirmed client duration"));

        // 2. Stack compatibility sees 15 days synced -> zero timeline conflict warning
        TechStackValidationResponse validation = compatibilityService.validate(
                new TechStackSelectionRequest(fifteenDayBrief, unmodifiedDefault30Prefs, guidance, approvedStack(), null)
        );
        assertThat(validation.compatibilityIssues())
                .noneMatch(i -> TimelineConsistencySupport.TIMELINE_CONFLICT_ISSUE_CODE.equals(i.code()));

        // 3. Development Blueprint uses 15 days across summary, rationale, and data schedule (never 30)
        DevelopmentBlueprintResponse blueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(fifteenDayBrief, unmodifiedDefault30Prefs, approvedStack(), null)
        );
        assertThat(blueprint.blueprintSummary())
                .contains("targeting 15 days")
                .doesNotContain("30 days");
        assertThat(blueprint.architecture().rationale())
                .contains("15 days")
                .doesNotContain("30 days");
        assertThat(blueprint.unresolvedDecisions())
                .noneMatch(u -> TimelineConsistencySupport.TIMELINE_CONFLICT_SOURCE_ID.equals(u.sourceId()));

        // 4. Generated Master and Phase-Wise Prompts stay synchronized at 15 days
        CustomizedPromptResponse master = customizedPromptService.generate(
                new CustomizedPromptRequest(
                        fifteenDayBrief,
                        unmodifiedDefault30Prefs,
                        blueprint,
                        PromptDeliveryMode.MASTER,
                        PromptTargetMode.MASTER,
                        null,
                        null
                )
        );
        assertThat(master.masterPrompt().promptMarkdown())
                .contains("15 days (15 days (confirmed client duration))")
                .doesNotContain("30 days target")
                .doesNotContain("TIMELINE CONFLICT");

        CustomizedPromptResponse phased = customizedPromptService.generate(
                new CustomizedPromptRequest(
                        fifteenDayBrief,
                        unmodifiedDefault30Prefs,
                        blueprint,
                        PromptDeliveryMode.PHASE_WISE,
                        null,
                        2000,
                        null
                )
        );
        assertThat(phased.phaseWisePrompts().sharedContextDigest())
                .contains("Timeline: 15d")
                .doesNotContain("Timeline: 30d")
                .doesNotContain("CONFLICT");
    }

    @Test
    void flagsConflictingUserTimelineSelectionForExplicitApprovalWithoutOverridingClientDuration() {
        BriefAnalysisResponse fifteenDayBrief = build15DayClientBrief("15-day duration");
        DeveloperPreferences conflictingUserPrefs = buildPrefsWithTimeline(45, "45 days custom user selection", false);

        TechGuidanceResponse guidance = techGuidanceService.recommend(
                new TechGuidanceRequest(fifteenDayBrief, conflictingUserPrefs)
        );
        assertThat(guidance.architectureOverview()).contains("15 days");
        assertThat(guidance.unresolvedBriefBlockers())
                .anyMatch(b -> b.contains("45 days") && b.contains("15 days") && b.contains("approval"));

        TechStackValidationResponse validation = compatibilityService.validate(
                new TechStackSelectionRequest(fifteenDayBrief, conflictingUserPrefs, guidance, approvedStack(), null)
        );
        assertThat(validation.compatibilityIssues())
                .anySatisfy(issue -> {
                    assertThat(issue.code()).isEqualTo(TimelineConsistencySupport.TIMELINE_CONFLICT_ISSUE_CODE);
                    assertThat(issue.severity()).isEqualTo(CompatibilitySeverity.WARNING);
                    assertThat(issue.explanation()).contains("45 days").contains("15 days");
                    assertThat(issue.suggestedResolution()).containsIgnoringCase("approval");
                });

        DevelopmentBlueprintResponse blueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(fifteenDayBrief, conflictingUserPrefs, approvedStack(), null)
        );
        assertThat(blueprint.blueprintSummary()).contains("targeting 15 days");
        assertThat(blueprint.unresolvedDecisions())
                .anySatisfy(u -> {
                    assertThat(u.sourceId()).isEqualTo(TimelineConsistencySupport.TIMELINE_CONFLICT_SOURCE_ID);
                    assertThat(u.priority()).isEqualTo(QuestionPriority.HIGH);
                    assertThat(u.description()).contains("45 days").contains("15 days");
                    assertThat(u.handlingInstruction()).containsIgnoringCase("approval");
                });

        CustomizedPromptResponse master = customizedPromptService.generate(
                new CustomizedPromptRequest(
                        fifteenDayBrief,
                        conflictingUserPrefs,
                        blueprint,
                        PromptDeliveryMode.MASTER,
                        PromptTargetMode.MASTER,
                        null,
                        null
                )
        );
        assertThat(master.masterPrompt().promptMarkdown())
                .contains("15 days")
                .contains("[TIMELINE CONFLICT — REQUIRES APPROVAL]")
                .contains("45 days")
                .contains("[UNRESOLVED | HIGH | TIMELINE-CONFLICT");

        CustomizedPromptResponse phased = customizedPromptService.generate(
                new CustomizedPromptRequest(
                        fifteenDayBrief,
                        conflictingUserPrefs,
                        blueprint,
                        PromptDeliveryMode.PHASE_WISE,
                        null,
                        2500,
                        null
                )
        );
        assertThat(phased.phaseWisePrompts().sharedContextDigest())
                .contains("Timeline: 15d")
                .contains("User selected 45d")
                .contains("REQUIRES APPROVAL");
    }

    @Test
    void flagsConflictingDraftBriefTimelineEditWhenItDivergesFromConfirmedRequirements() {
        BriefAnalysisResponse editedConflictBrief = build15DayClientBrief("25 days");
        DeveloperPreferences synced15Prefs = buildPrefsWithTimeline(15, "15 days (confirmed client duration)", false);

        DevelopmentBlueprintResponse blueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(editedConflictBrief, synced15Prefs, approvedStack(), null)
        );
        assertThat(blueprint.unresolvedDecisions())
                .extracting(UnresolvedBlueprintDecision::sourceId)
                .contains(TimelineConsistencySupport.TIMELINE_CONFLICT_SOURCE_ID);
    }

    private BriefAnalysisResponse build15DayClientBrief(String draftTimeline) {
        return new BriefAnalysisResponse(
                "Build a modern e-commerce website in 15 days. Do not include mobile apps.",
                List.of(
                        new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Confirmed."),
                        new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Explicit duration.")
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false)),
                List.of(),
                new DraftBrief(
                        "E-commerce Storefront",
                        "Confirmed e-commerce website.",
                        List.of("E-commerce website"),
                        List.of("Mobile apps"),
                        draftTimeline,
                        List.of(),
                        List.of("All tests pass")
                ),
                List.of(),
                new ReadinessAssessment(
                        ReadinessStatus.READY,
                        ReadinessStatus.READY,
                        ReadinessStatus.NEEDS_CLARIFICATION,
                        ReadinessStatus.READY,
                        ReadinessStatus.READY,
                        ReadinessStatus.READY
                )
        );
    }

    private DeveloperPreferences buildPrefsWithTimeline(int days, String summary, boolean fixedDeadline) {
        return new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript", "Java"),
                BudgetTier.LOW,
                new BigDecimal("100"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(days, summary, fixedDeadline),
                AiCodingTool.ANTIGRAVITY,
                null,
                null
        );
    }

    private List<SelectedCategoryTech> approvedStack() {
        return List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript + Vite", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.RECOMMENDED, "Managed PostgreSQL", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + Server Input Validation", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Render + Vercel", true, null)
        );
    }
}
