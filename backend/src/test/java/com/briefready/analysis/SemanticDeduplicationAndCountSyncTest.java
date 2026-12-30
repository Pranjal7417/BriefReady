package com.briefready.analysis;

import com.briefready.ai.AiProvider;
import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.AnswerStatus;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.ClarificationQuestion;
import com.briefready.api.brief.dto.CodingPromptRequest;
import com.briefready.api.brief.dto.CodingPromptResponse;
import com.briefready.api.brief.dto.DecisionRespondentRole;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintRequest;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.PhasedPromptRequest;
import com.briefready.api.brief.dto.PhasedPromptResponse;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.PromptTargetMode;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.QuestionnaireSubmission;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.RefineBriefRequest;
import com.briefready.api.brief.dto.RefineBriefResponse;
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

class SemanticDeduplicationAndCountSyncTest {

    private final DevelopmentBlueprintService blueprintService = new DevelopmentBlueprintService();
    private final CodingPromptService codingPromptService = new CodingPromptService();
    private final PhasedPromptService phasedPromptService = new PhasedPromptService();
    private final BriefRefinementService refinementService = new BriefRefinementService(new QuestionnaireAnswerValidator());

    @Test
    void mergesPaymentGatewayAndPaymentGatewayIntegrationWhilePreservingEvidenceAndDistinctDecisions() {
        String source = "Build an e-commerce website in 15 days with a payment gateway. "
                + "The backend must support Stripe payment gateway integration and define the payment refund policy.";

        AiProvider duplicateRichProvider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Explicit platform."),
                        new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Explicit duration."),
                        new Requirement("REQ-3", "Features", "Payment gateway", RequirementClassification.CONFIRMED, "payment gateway", "Core checkout requirement."),
                        new Requirement("REQ-4", "Deliverables", "Payment gateway integration", RequirementClassification.CONFIRMED, "payment gateway integration", "Backend payment module."),
                        new Requirement("REQ-5", "Features", "Payment refund policy", RequirementClassification.CONFIRMED, "payment refund policy", "Distinct refund rules requirement.")
                ),
                List.of(
                        new Requirement("REQ-U1", "Features", "Payment gateway", RequirementClassification.UNCLEAR, "payment gateway", "Merchant credentials unspecified."),
                        new Requirement("REQ-U2", "Design Details", "Visual style preferences", RequirementClassification.UNCLEAR, null, "Not stated explicitly.")
                ),
                List.of(
                        new Requirement("REQ-M1", "Features", "Payment gateway integration", RequirementClassification.MISSING, null, "Gateway onboarding steps missing."),
                        new Requirement("REQ-M2", "Responsibilities", "Shipping carrier ownership", RequirementClassification.MISSING, null, "Distinct shipping responsibility missing."),
                        new Requirement("REQ-M3", "Acceptance Criteria", "UAT sign-off rules", RequirementClassification.MISSING, null, "Missing sign-off criteria.")
                ),
                List.of(
                        new EvidenceItem("EV-A", "payment gateway", true, null, null, List.of("REQ-3")),
                        new EvidenceItem("EV-B", "payment gateway integration", true, null, null, List.of("REQ-4"))
                ),
                List.of(
                        new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false),
                        new Deliverable("DEL-2", "Payment gateway", "payment gateway", true, false),
                        new Deliverable("DEL-3", "Payment gateway integration", "payment gateway integration", true, false)
                ),
                List.of(),
                new DraftBrief("Storefront", "Draft", List.of(), List.of(), "15 days", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.MISSING, ReadinessStatus.READY, ReadinessStatus.MISSING)
        );

        BriefAnalysisResponse analysis = new BriefAnalysisService(duplicateRichProvider)
                .analyze(new AnalyzeRequest(source));

        // 1. Confirmed: REQ-3 ("Payment gateway") and REQ-4 ("Payment gateway integration") merge into 1,
        // while distinct REQ-5 ("Payment refund policy") is preserved.
        assertThat(analysis.confirmedRequirements())
                .extracting(Requirement::description)
                .containsExactly("E-commerce website", "15-day duration", "Payment gateway", "Payment refund policy");

        // 2. Evidence references from BOTH merged quotes are preserved and linked to surviving canonical ID "REQ-3"
        assertThat(analysis.evidence())
                .anySatisfy(ev -> {
                    assertThat(ev.verified()).isTrue();
                    assertThat(ev.quote()).isEqualTo("payment gateway");
                    assertThat(ev.relatedRequirementIds()).contains("REQ-3").doesNotContain("REQ-4");
                })
                .anySatisfy(ev -> {
                    assertThat(ev.verified()).isTrue();
                    assertThat(ev.quote()).isEqualTo("payment gateway integration");
                    assertThat(ev.relatedRequirementIds()).contains("REQ-3").doesNotContain("REQ-4");
                });

        // 3. Cross-tier UNCLEAR + MISSING payment gateway duplicates collapse into ONE unclear item,
        // while distinct shipping responsibility and UAT sign-off missing decisions stay intact.
        assertThat(analysis.unclearRequirements())
                .extracting(Requirement::description)
                .contains("Payment gateway");
        assertThat(analysis.missingDecisions())
                .extracting(Requirement::description)
                .doesNotContain("Payment gateway integration")
                .contains("Shipping carrier ownership", "UAT sign-off rules");

        // 4. Deliverables checklist & DraftBrief inScope collapse DEL-2 + DEL-3 cleanly into 1 Payment gateway deliverable
        assertThat(analysis.deliverables()).hasSize(2);
        assertThat(analysis.deliverables())
                .anySatisfy(d -> {
                    assertThat(d.description()).isEqualTo("E-commerce website");
                    assertThat(d.confirmed()).isTrue();
                })
                .filteredOn(d -> d.description().toLowerCase().contains("payment gateway"))
                .hasSize(1)
                .first()
                .satisfies(d -> assertThat(d.confirmed()).isTrue());
        assertThat(analysis.draftBrief().inScope())
                .filteredOn(s -> s.toLowerCase().contains("payment gateway"))
                .hasSize(1);
        assertThat(analysis.draftBrief().inScope())
                .anyMatch(s -> s.contains("Payment refund policy"));

        // 5. DraftBrief.overview() & ReadinessAssessment counts stay strictly synchronized with deduplicated lists
        String expectedOverviewCounts = "Validated " + analysis.confirmedRequirements().size()
                + " confirmed requirement(s); " + analysis.unclearRequirements().size()
                + " unclear item(s) and " + analysis.missingDecisions().size() + " missing decision(s)";
        assertThat(analysis.draftBrief().overview()).contains(expectedOverviewCounts);
        assertThat(analysis.readinessAssessment().reasonFor("deliverables"))
                .contains("2 evidence-confirmed item(s)");

        // 6. Downstream Blueprint, Master Prompt, and Phase-Wise Prompt share identical deduplicated counts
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
        List<SelectedCategoryTech> allApprovedTech = List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.NOT_REQUIRED, "Not required", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + Validation", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Docker + Render", true, null)
        );

        DevelopmentBlueprintResponse blueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(analysis, prefs, allApprovedTech, "Stripe")
        );
        assertThat(blueprint.blueprintSummary())
                .contains("4 confirmed requirement(s)")
                .contains("2 confirmed deliverable(s)")
                .contains(blueprint.unresolvedDecisions().size() + " unresolved item(s)");
        assertThat(blueprint.unresolvedDecisions())
                .filteredOn(u -> u.description().toLowerCase().contains("payment gateway"))
                .hasSize(1);

        CodingPromptResponse masterPrompt = codingPromptService.generate(
                new CodingPromptRequest(analysis, prefs, blueprint, PromptTargetMode.MASTER, null)
        );
        PhasedPromptResponse phasedPrompt = phasedPromptService.generate(
                new PhasedPromptRequest(analysis, prefs, blueprint, 2400)
        );

        assertThat(masterPrompt.includedConfirmedFeatures())
                .filteredOn(f -> f.toLowerCase().contains("payment gateway"))
                .hasSize(1);
        assertThat(masterPrompt.labeledUnresolvedDecisions()).hasSize(blueprint.unresolvedDecisions().size());
        assertThat(phasedPrompt.unresolvedDecisionsToConfirmBeforeBuild()).hasSize(blueprint.unresolvedDecisions().size());
        assertThat(masterPrompt.criticalBlockers()).hasSameSizeAs(phasedPrompt.criticalBlockers());
        assertThat(masterPrompt.criticalBlockers())
                .filteredOn(b -> b.toLowerCase().contains("payment gateway"))
                .hasSize(1);
    }

    @Test
    void deduplicatesEquivalentDecisionsDuringBlueprintAndBriefRefinementKeepingCountsSynchronized() {
        String source = "Build a store website with payment gateway and order tracking in 15 days.";
        BriefAnalysisResponse rawWithDuplicates = new BriefAnalysisResponse(
                source,
                List.of(
                        new Requirement("REQ-1", "Project Type", "Store website", RequirementClassification.CONFIRMED, "store website", "Confirmed.")
                ),
                List.of(
                        new Requirement("REQ-U1", "Features", "Payment gateway", RequirementClassification.UNCLEAR, "payment gateway", "Provider open.")
                ),
                List.of(
                        new Requirement("REQ-M1", "Deliverables", "Payment gateway integration", RequirementClassification.MISSING, null, "Duplicate wording of payment gateway gap."),
                        new Requirement("REQ-M2", "Features", "Order tracking emails", RequirementClassification.MISSING, null, "Distinct tracking email requirement.")
                ),
                List.of(
                        new EvidenceItem("EV-1", "store website", true, 8, 21, List.of("REQ-1")),
                        new EvidenceItem("EV-2", "payment gateway", true, 27, 42, List.of("REQ-U1"))
                ),
                List.of(
                        new Deliverable("DEL-1", "Store website", "store website", true, false),
                        new Deliverable("DEL-2", "Payment gateway", "payment gateway", false, false),
                        new Deliverable("DEL-3", "Payment gateway integration", null, false, false)
                ),
                List.of(),
                new DraftBrief("Store MVP", "Overview", List.of("Store website"), List.of(), "15 days", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.READY, ReadinessStatus.MISSING, ReadinessStatus.READY, ReadinessStatus.READY)
        );

        // Blueprint collapses semantic duplicate unresolved items across UNCLEAR ("Payment gateway"),
        // MISSING ("Payment gateway integration"), and unconfirmed DEL-2/DEL-3 into a SINGLE OPEN entry.
        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript", "Java"),
                BudgetTier.LOW,
                new BigDecimal("100"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15 days", true),
                AiCodingTool.CURSOR,
                null,
                null
        );
        List<SelectedCategoryTech> approvedTech = List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.NOT_REQUIRED, "Not required", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Docker", true, null)
        );
        DevelopmentBlueprintResponse blueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(rawWithDuplicates, prefs, approvedTech, null)
        );
        assertThat(blueprint.unresolvedDecisions())
                .filteredOn(d -> d.description().toLowerCase().contains("payment gateway"))
                .hasSize(1)
                .first()
                .satisfies(d -> assertThat(d.sourceId()).contains("REQ-U1"));
        assertThat(blueprint.unresolvedDecisions())
                .anySatisfy(d -> assertThat(d.description()).contains("Order tracking emails"));

        // Refinement resolving REQ-U1 cleanly updates brief, deliverables checklist, readiness, and overview counts
        Questionnaire questionnaire = new Questionnaire(
                "QNR-1",
                "Store Clarification",
                List.of(
                        new QuestionnaireQuestion(
                                "QQ-1",
                                "Which payment gateway should be used?",
                                "Payment gateway selection required before checkout build.",
                                QuestionPriority.HIGH,
                                "features",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-STRIPE", "Stripe", "Use Stripe checkout")),
                                List.of("REQ-U1"),
                                true,
                                true,
                                false,
                                null,
                                null
                        )
                )
        );
        QuestionnaireSubmission submission = new QuestionnaireSubmission(
                "QNR-1",
                List.of(
                        new QuestionnaireAnswer(
                                "QQ-1",
                                QuestionInputType.SINGLE_CHOICE,
                                AnswerStatus.ANSWERED,
                                List.of("OPT-STRIPE"),
                                null,
                                null,
                                null,
                                null,
                                null,
                                DecisionRespondentRole.CLIENT,
                                true
                        )
                )
        );

        RefineBriefResponse refined = refinementService.refine(
                new RefineBriefRequest(rawWithDuplicates, questionnaire, submission)
        );
        BriefAnalysisResponse after = refined.refinedBriefAnalysis();

        // Duplicate unconfirmed payment gateway deliverables collapse cleanly with approved Stripe deliverable
        assertThat(after.deliverables())
                .filteredOn(d -> d.description().toLowerCase().contains("payment gateway"))
                .hasSize(0); // replaced by verified "Stripe" deliverable without leaving unconfirmed duplicate
        assertThat(after.deliverables())
                .anySatisfy(d -> {
                    assertThat(d.confirmed()).isTrue();
                    assertThat(d.description()).contains("Stripe");
                });
        assertThat(after.draftBrief().overview())
                .contains("Validated " + after.confirmedRequirements().size() + " confirmed requirement(s)")
                .contains(after.unclearRequirements().size() + " unclear item(s)")
                .contains(after.missingDecisions().size() + " missing decision(s)");
    }
}
