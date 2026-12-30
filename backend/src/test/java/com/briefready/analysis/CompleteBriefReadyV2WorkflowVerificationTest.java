package com.briefready.analysis;

import com.briefready.ai.AiProvider;
import com.briefready.ai.MockQuestionnaireAiProvider;
import com.briefready.ai.MockTechGuidanceAiProvider;
import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.AnswerStatus;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.CategoryRecommendation;
import com.briefready.api.brief.dto.CustomizedPromptRequest;
import com.briefready.api.brief.dto.CustomizedPromptResponse;
import com.briefready.api.brief.dto.DecisionProvenance;
import com.briefready.api.brief.dto.DecisionRespondentRole;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintRequest;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.PaymentGatewayOption;
import com.briefready.api.brief.dto.PaymentGuidance;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.PromptDeliveryMode;
import com.briefready.api.brief.dto.PromptReadinessStatus;
import com.briefready.api.brief.dto.PromptTargetMode;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;
import com.briefready.api.brief.dto.QuestionnaireGenerationResponse;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.QuestionnaireSubmission;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.RefineBriefRequest;
import com.briefready.api.brief.dto.RefineBriefResponse;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.TechExplanationRequest;
import com.briefready.api.brief.dto.TechExplanationResponse;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import com.briefready.api.brief.dto.TechSelectionSource;
import com.briefready.api.brief.dto.TechStackSelectionRequest;
import com.briefready.api.brief.dto.TechStackValidationResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end verification across e-commerce, portfolio, and management projects covering
 * deduplication, timeline consistency, adaptive MCQs + follow-ups, answer approval provenance,
 * brief refinement, technology explanations, payment guidance, readiness-aware prompt generation,
 * and cross-project stateless isolation.
 */
class CompleteBriefReadyV2WorkflowVerificationTest {

    private final QuestionnaireGenerationService questionnaireService =
            new QuestionnaireGenerationService(new MockQuestionnaireAiProvider());
    private final QuestionnaireAnswerValidator answerValidator = new QuestionnaireAnswerValidator();
    private final BriefRefinementService refinementService = new BriefRefinementService(answerValidator);
    private final TechGuidanceService techGuidanceService = new TechGuidanceService(new MockTechGuidanceAiProvider());
    private final TechnologyExplanationService explanationService = new TechnologyExplanationService();
    private final PaymentGuidanceService paymentGuidanceService = new PaymentGuidanceService();
    private final TechStackCompatibilityService stackCompatibilityService = new TechStackCompatibilityService();
    private final DevelopmentBlueprintService blueprintService = new DevelopmentBlueprintService();
    private final CustomizedPromptService customizedPromptService = new CustomizedPromptService(
            new CodingPromptService(),
            new PhasedPromptService()
    );

    @Test
    void verifiesCompleteEcommerceWorkflowAcrossDeduplicationTimelinePaymentsExplanationsRefinementAndPrompts() {
        String source = "Build a modern e-commerce website in 15 days with a payment gateway and payment gateway integration. "
                + "Do not include native mobile apps.";

        AiProvider ecommerceProvider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Type", "Modern e-commerce website", RequirementClassification.CONFIRMED, "modern e-commerce website", "Explicitly requested."),
                        new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Explicit duration."),
                        new Requirement("REQ-3", "Features", "Payment gateway", RequirementClassification.CONFIRMED, "payment gateway", "Explicit feature."),
                        new Requirement("REQ-4", "Deliverables", "Payment gateway integration", RequirementClassification.CONFIRMED, "payment gateway integration", "Explicit deliverable."),
                        new Requirement("REQ-5", "Constraints", "Do not include native mobile apps", RequirementClassification.CONFIRMED, "Do not include native mobile apps", "Out-of-scope constraint.")
                ),
                List.of(
                        new Requirement("REQ-U1", "Features", "Payment gateway provider decision", RequirementClassification.UNCLEAR, "payment gateway", "Specific gateway not chosen yet.")
                ),
                List.of(
                        new Requirement("REQ-M1", "Acceptance Criteria", "Launch UAT sign-off rules", RequirementClassification.MISSING, null, "No acceptance criteria specified.")
                ),
                List.of(
                        new EvidenceItem("EV-1", "payment gateway", true, null, null, List.of("REQ-3")),
                        new EvidenceItem("EV-2", "payment gateway integration", true, null, null, List.of("REQ-4"))
                ),
                List.of(
                        new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false),
                        new Deliverable("DEL-2", "Payment gateway", "payment gateway", true, false),
                        new Deliverable("DEL-3", "Payment gateway integration", "payment gateway integration", true, false)
                ),
                List.of(),
                new DraftBrief("E-commerce Storefront", "Initial brief", List.of(), List.of("Native mobile apps"), "15 days", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY)
        );

        BriefAnalysisResponse analysis = new BriefAnalysisService(ecommerceProvider).analyze(new AnalyzeRequest(source));

        // 1. Semantic deduplication + evidence preservation + split "modern" ambiguity + confirmed 15d duration
        assertThat(analysis.confirmedRequirements())
                .anyMatch(r -> r.description().contains("E-commerce website"))
                .filteredOn(r -> r.description().toLowerCase().contains("payment gateway"))
                .hasSize(1);
        assertThat(analysis.unclearRequirements())
                .anyMatch(r -> r.description().toLowerCase().contains("modern"))
                .anyMatch(r -> r.description().toLowerCase().contains("payment gateway"));
        assertThat(analysis.deliverables())
                .filteredOn(d -> d.description().toLowerCase().contains("payment gateway"))
                .hasSize(1);
        assertThat(analysis.evidence())
                .anyMatch(ev -> ev.verified() && "payment gateway".equals(ev.quote()))
                .anyMatch(ev -> ev.verified() && "payment gateway integration".equals(ev.quote()));
        assertThat(analysis.draftBrief().timeline()).contains("15");

        // 2. Adaptive MCQs (e-commerce catalog/cart/payments) + embedded payment gateway guidance
        QuestionnaireGenerationResponse qnrResp = questionnaireService.generate(new QuestionnaireGenerationRequest(
                analysis.originalRequest(),
                analysis.confirmedRequirements(),
                analysis.unclearRequirements(),
                analysis.missingDecisions(),
                analysis.evidence(),
                analysis.contradictions(),
                "E-commerce website",
                List.of()
        ));
        Questionnaire qnr = qnrResp.questionnaire();
        assertThat(qnr.questions()).isNotEmpty();

        QuestionnaireQuestion paymentQuestion = qnr.questions().stream()
                .filter(q -> q.paymentGuidance() != null)
                .findFirst()
                .orElseThrow();
        assertThat(paymentQuestion.paymentGuidance().applicable()).isTrue();
        assertThat(paymentQuestion.paymentGuidance().options())
                .extracting(PaymentGatewayOption::name)
                .contains("Razorpay", "Cashfree Payments", "Stripe", "PayPal");

        // Verify payment question + one developer proposal + skipped rest -> strict provenance check
        List<QuestionnaireAnswer> round1Answers = new ArrayList<>();
        boolean developerAdded = false;
        for (int i = 0; i < qnr.questions().size(); i++) {
            QuestionnaireQuestion q = qnr.questions().get(i);
            if (q.id().equals(paymentQuestion.id())) {
                round1Answers.add(new QuestionnaireAnswer(
                        q.id(),
                        q.inputType(),
                        AnswerStatus.ANSWERED,
                        q.options().isEmpty() ? List.of() : List.of(q.options().get(0).id()),
                        q.inputType() == QuestionInputType.TEXT ? "Stripe checkout" : null,
                        null,
                        null,
                        null,
                        null,
                        DecisionRespondentRole.CLIENT,
                        true
                ));
            } else if (!developerAdded) {
                developerAdded = true;
                // Developer suggestion NOT client-approved -> must stay USER_PROVIDED
                round1Answers.add(new QuestionnaireAnswer(
                        q.id(),
                        q.inputType(),
                        AnswerStatus.ANSWERED,
                        q.options().isEmpty() ? List.of() : List.of(q.options().get(0).id()),
                        q.inputType() == QuestionInputType.TEXT ? "Minimalist grid styling" : null,
                        q.inputType() == QuestionInputType.NUMBER ? new BigDecimal("500") : null,
                        q.inputType() == QuestionInputType.DATE ? java.time.LocalDate.of(2026, 6, 1) : null,
                        null,
                        null,
                        DecisionRespondentRole.DEVELOPER,
                        false
                ));
            } else {
                round1Answers.add(new QuestionnaireAnswer(
                        q.id(),
                        q.inputType(),
                        q.allowSkip() ? AnswerStatus.SKIPPED : AnswerStatus.NOT_SURE,
                        List.of(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        DecisionRespondentRole.DEVELOPER,
                        false
                ));
            }
        }

        // Follow-up round respects answered/skipped questions
        QuestionnaireGenerationResponse followUpResp = questionnaireService.generate(new QuestionnaireGenerationRequest(
                analysis.originalRequest(),
                analysis.confirmedRequirements(),
                analysis.unclearRequirements(),
                analysis.missingDecisions(),
                analysis.evidence(),
                analysis.contradictions(),
                "E-commerce website",
                round1Answers
        ));
        assertThat(followUpResp.questionnaire().questions())
                .noneMatch(q -> q.paymentGuidance() != null
                        || q.relatedRequirementIds().stream().anyMatch(id -> paymentQuestion.relatedRequirementIds().contains(id)))
                .anyMatch(q -> q.relatedRequirementIds().contains("CTX-PAYMENT-MODEL"));

        // 3. Refine brief & check provenance + readiness recalculation
        RefineBriefResponse refined = refinementService.refine(new RefineBriefRequest(
                analysis,
                qnr,
                new QuestionnaireSubmission(qnr.id(), round1Answers)
        ));
        assertThat(refined.validationSummary().clientApprovedDecisions())
                .anySatisfy(d -> assertThat(d.provenance()).isEqualTo(DecisionProvenance.CLIENT_APPROVED));
        assertThat(refined.validationSummary().userProvidedDecisions())
                .allSatisfy(d -> assertThat(d.requiresClientSignOff()).isTrue());
        assertThat(refined.refinedBriefAnalysis().draftBrief().timeline()).contains("15");

        // 4. Tech Guidance + independent Technology Explanations + Payment Guidance + Timeline Consistency
        // Even if developer sends default 30d target, timeline sync restores 15d confirmed duration without losing approval gate
        DeveloperPreferences default30dPrefs = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript", "Java"),
                BudgetTier.LOW,
                new BigDecimal("100"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(30, "30-day target", false),
                AiCodingTool.ANTIGRAVITY,
                null,
                null
        );
        TechGuidanceResponse guidance = techGuidanceService.recommend(
                new TechGuidanceRequest(refined.refinedBriefAnalysis(), default30dPrefs)
        );
        assertThat(guidance.recommendations()).hasSize(6);
        assertThat(guidance.paymentGuidance()).isNotNull();
        assertThat(guidance.paymentGuidance().applicable()).isTrue();

        TechExplanationResponse explanations = explanationService.explain(
                new TechExplanationRequest(refined.refinedBriefAnalysis(), default30dPrefs, guidance.recommendations())
        );
        assertThat(explanations.explanations()).isNotEmpty();
        assertThat(explanations.explanations()).allSatisfy(exp -> {
            assertThat(exp.whatItIs()).isNotBlank();
            assertThat(exp.beginnerExplanation()).isNotBlank();
            assertThat(exp.projectSpecificUse()).isNotBlank();
            assertThat(exp.advantages()).isNotEmpty();
        });

        PaymentGuidance standalonePaymentGuidance = paymentGuidanceService.advise(
                new TechGuidanceRequest(refined.refinedBriefAnalysis(), default30dPrefs)
        );
        assertThat(standalonePaymentGuidance.applicable()).isTrue();

        // Unapproved stack -> draft preview with blocked phases
        List<SelectedCategoryTech> unapprovedTech = guidance.recommendations().stream()
                .map(rec -> new SelectedCategoryTech(rec.category(), TechSelectionSource.RECOMMENDED, rec.recommendedChoice(), false, null))
                .toList();
        DevelopmentBlueprintResponse draftBlueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(refined.refinedBriefAnalysis(), default30dPrefs, unapprovedTech, "Razorpay")
        );
        CustomizedPromptResponse draftMaster = customizedPromptService.generate(new CustomizedPromptRequest(
                refined.refinedBriefAnalysis(),
                default30dPrefs,
                draftBlueprint,
                PromptDeliveryMode.MASTER,
                PromptTargetMode.MASTER,
                null,
                null
        ));
        CustomizedPromptResponse draftPhased = customizedPromptService.generate(new CustomizedPromptRequest(
                refined.refinedBriefAnalysis(),
                default30dPrefs,
                draftBlueprint,
                PromptDeliveryMode.PHASE_WISE,
                PromptTargetMode.PHASE_WISE,
                1800,
                null
        ));
        assertThat(draftMaster.masterPrompt().promptReadinessStatus()).isEqualTo(PromptReadinessStatus.DRAFT_PREVIEW);
        assertThat(draftMaster.masterPrompt().draftPreview()).isTrue();
        assertThat(draftMaster.masterPrompt().pendingStackApprovals()).hasSize(6);
        assertThat(draftPhased.phaseWisePrompts().prompts()).anyMatch(p -> p.blocked());

        // Approved stack + synced 15d timeline verification
        DeveloperPreferences synced15dPrefs = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript", "Java"),
                BudgetTier.LOW,
                new BigDecimal("100"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day launch", true),
                AiCodingTool.CURSOR,
                null,
                null
        );
        List<SelectedCategoryTech> approvedTech = guidance.recommendations().stream()
                .map(rec -> new SelectedCategoryTech(rec.category(), TechSelectionSource.RECOMMENDED, rec.recommendedChoice(), true, null))
                .toList();
        TechStackValidationResponse stackVal = stackCompatibilityService.validate(
                new TechStackSelectionRequest(refined.refinedBriefAnalysis(), synced15dPrefs, guidance, approvedTech, "Razorpay")
        );
        assertThat(stackVal.compatible()).isTrue();
        assertThat(stackVal.userApprovedTechnicalDecisions()).hasSize(6);

        DevelopmentBlueprintResponse readyBlueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(refined.refinedBriefAnalysis(), synced15dPrefs, approvedTech, "Razorpay")
        );
        assertThat(readyBlueprint.architecture().unapprovedTechnicalSelections()).isEmpty();
        CustomizedPromptResponse syncedMaster = customizedPromptService.generate(new CustomizedPromptRequest(
                refined.refinedBriefAnalysis(),
                synced15dPrefs,
                readyBlueprint,
                PromptDeliveryMode.MASTER,
                PromptTargetMode.MASTER,
                null,
                null
        ));
        assertThat(syncedMaster.masterPrompt().promptMarkdown()).contains("15 days");
        assertThat(syncedMaster.masterPrompt().pendingStackApprovals()).isEmpty();
    }

    @Test
    void verifiesPortfolioAndManagementWorkflowsPlusStatelessIsolation() {
        // Project 2: Simple Portfolio website (10 days, no database required, zero payment guidance)
        String portfolioSource = "Build a personal portfolio website with project showcase and contact form in 10 days. "
                + "Do not include user accounts or database persistence.";
        AiProvider portfolioProvider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-P1", "Project Type", "Personal portfolio website", RequirementClassification.CONFIRMED, "personal portfolio website", "Explicit."),
                        new Requirement("REQ-P2", "Features", "Project showcase and contact form", RequirementClassification.CONFIRMED, "project showcase and contact form", "Explicit."),
                        new Requirement("REQ-P3", "Dates & Deadlines", "10-day duration", RequirementClassification.CONFIRMED, "10 days", "Explicit."),
                        new Requirement("REQ-P4", "Responsibilities", "Client supplies portfolio copy and domain", RequirementClassification.CONFIRMED, "portfolio", "Assigned cleanly."),
                        new Requirement("REQ-P5", "Constraints", "Do not include user accounts or database persistence", RequirementClassification.CONFIRMED, "Do not include user accounts or database persistence", "Stateless exclusion."),
                        new Requirement("REQ-P6", "Acceptance Criteria", "Contact form submits cleanly on desktop and mobile", RequirementClassification.CONFIRMED, "contact form", "Verified.")
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new Deliverable("DEL-P1", "Personal portfolio website", "personal portfolio website", true, false),
                        new Deliverable("DEL-P2", "Project showcase and contact form", "project showcase and contact form", true, false)
                ),
                List.of(),
                new DraftBrief("Portfolio Site", "10-day portfolio build", List.of(), List.of("User accounts", "Database persistence"), "10 days", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY)
        );

        BriefAnalysisResponse portfolioAnalysis = new BriefAnalysisService(portfolioProvider)
                .analyze(new AnalyzeRequest(portfolioSource));
        QuestionnaireGenerationResponse portfolioQnr = questionnaireService.generate(new QuestionnaireGenerationRequest(
                portfolioAnalysis.originalRequest(),
                portfolioAnalysis.confirmedRequirements(),
                portfolioAnalysis.unclearRequirements(),
                portfolioAnalysis.missingDecisions(),
                portfolioAnalysis.evidence(),
                portfolioAnalysis.contradictions(),
                "Portfolio website",
                List.of()
        ));
        // Payment guidance must NOT be shown on a portfolio site
        assertThat(portfolioQnr.questionnaire().questions()).allSatisfy(q -> assertThat(q.paymentGuidance()).isNull());

        DeveloperPreferences portfolioPrefs = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript"),
                BudgetTier.LOW,
                new BigDecimal("50"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(10, "10 days", true),
                AiCodingTool.CURSOR,
                null,
                null
        );
        TechGuidanceResponse portfolioGuidance = techGuidanceService.recommend(new TechGuidanceRequest(portfolioAnalysis, portfolioPrefs));
        assertThat(portfolioGuidance.paymentGuidance() == null || !portfolioGuidance.paymentGuidance().applicable()).isTrue();
        assertThat(paymentGuidanceService.advise(new TechGuidanceRequest(portfolioAnalysis, portfolioPrefs)).applicable()).isFalse();

        // Approve Frontend/Backend/Security/Testing/Deployment and explicitly mark DATABASE as NOT_REQUIRED + approved
        List<SelectedCategoryTech> portfolioTech = portfolioGuidance.recommendations().stream()
                .map(rec -> rec.category() == TechGuidanceCategory.DATABASE
                        ? new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.NOT_REQUIRED, "Not required for this project", true, null)
                        : new SelectedCategoryTech(rec.category(), TechSelectionSource.RECOMMENDED, rec.recommendedChoice(), true, null))
                .toList();
        DevelopmentBlueprintResponse portfolioBlueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(portfolioAnalysis, portfolioPrefs, portfolioTech, null)
        );
        assertThat(portfolioBlueprint.architecture().style()).contains("Stateless");

        CustomizedPromptResponse portfolioMasterPrompt = customizedPromptService.generate(new CustomizedPromptRequest(
                portfolioAnalysis,
                portfolioPrefs,
                portfolioBlueprint,
                PromptDeliveryMode.MASTER,
                PromptTargetMode.MASTER,
                null,
                null
        ));
        assertThat(portfolioMasterPrompt.masterPrompt().promptMarkdown())
                .contains("10 days")
                .doesNotContain("Razorpay")
                .doesNotContain("E-commerce");

        // Project 3: Hospital / Clinic Management System (non-payment, management domain discovery, readiness -> prompts)
        String mgmtSource = "Build a hospital clinic management system with patient appointment scheduling and doctor portal.";
        AiProvider mgmtProvider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-M1", "Project Type", "Hospital clinic management system", RequirementClassification.CONFIRMED, "hospital clinic management system", "Explicit."),
                        new Requirement("REQ-M2", "Features", "Patient appointment scheduling", RequirementClassification.CONFIRMED, "patient appointment scheduling", "Explicit."),
                        new Requirement("REQ-M3", "Features", "Doctor portal", RequirementClassification.CONFIRMED, "doctor portal", "Explicit.")
                ),
                List.of(
                        new Requirement("REQ-MU1", "Constraints", "Patient data privacy and access roles", RequirementClassification.UNCLEAR, "patient", "Access roles and compliance controls unspecified.")
                ),
                List.of(
                        new Requirement("REQ-MM1", "Dates & Deadlines", "Target rollout timeline", RequirementClassification.MISSING, null, "No timeline mentioned."),
                        new Requirement("REQ-MM2", "Acceptance Criteria", "Staff sign-off criteria", RequirementClassification.MISSING, null, "No acceptance rules mentioned.")
                ),
                List.of(),
                List.of(
                        new Deliverable("DEL-M1", "Hospital clinic management system", "hospital clinic management system", true, false),
                        new Deliverable("DEL-M2", "Patient appointment scheduling", "patient appointment scheduling", true, false)
                ),
                List.of(),
                new DraftBrief("Clinic Management MVP", "Overview", List.of(), List.of(), "To be confirmed", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.READY, ReadinessStatus.MISSING, ReadinessStatus.MISSING, ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.MISSING)
        );

        BriefAnalysisResponse mgmtAnalysis = new BriefAnalysisService(mgmtProvider).analyze(new AnalyzeRequest(mgmtSource));
        QuestionnaireGenerationResponse mgmtQnr = questionnaireService.generate(new QuestionnaireGenerationRequest(
                mgmtAnalysis.originalRequest(),
                mgmtAnalysis.confirmedRequirements(),
                mgmtAnalysis.unclearRequirements(),
                mgmtAnalysis.missingDecisions(),
                mgmtAnalysis.evidence(),
                mgmtAnalysis.contradictions(),
                "Healthcare management system",
                List.of()
        ));
        assertThat(mgmtQnr.questionnaire().questions()).isNotEmpty();
        assertThat(mgmtQnr.questionnaire().questions()).allSatisfy(q -> assertThat(q.paymentGuidance()).isNull());
        assertThat(mgmtQnr.questionnaire().questions())
                .noneMatch(q -> q.question().toLowerCase().contains("shopping cart")
                        || q.question().toLowerCase().contains("portfolio"));

        DeveloperPreferences mgmtPrefs = new DeveloperPreferences(
                ExperienceLevel.INTERMEDIATE,
                List.of("TypeScript", "Java"),
                BudgetTier.MODERATE,
                new BigDecimal("400"),
                ProjectComplexity.MODERATE,
                new DevelopmentTimeline(45, "45-day rollout", false),
                AiCodingTool.CLAUDE_CODE,
                null,
                null
        );
        TechGuidanceResponse mgmtGuidance = techGuidanceService.recommend(new TechGuidanceRequest(mgmtAnalysis, mgmtPrefs));
        assertThat(mgmtGuidance.paymentGuidance() == null || !mgmtGuidance.paymentGuidance().applicable()).isTrue();
        List<SelectedCategoryTech> mgmtTech = mgmtGuidance.recommendations().stream()
                .map(rec -> new SelectedCategoryTech(rec.category(), TechSelectionSource.RECOMMENDED, rec.recommendedChoice(), true, null))
                .toList();
        DevelopmentBlueprintResponse mgmtBlueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(mgmtAnalysis, mgmtPrefs, mgmtTech, null)
        );
        CustomizedPromptResponse mgmtPhased = customizedPromptService.generate(new CustomizedPromptRequest(
                mgmtAnalysis,
                mgmtPrefs,
                mgmtBlueprint,
                PromptDeliveryMode.PHASE_WISE,
                PromptTargetMode.PHASE_WISE,
                1800,
                null
        ));
        // Critical missing timeline & acceptance criteria force DRAFT_PREVIEW and block affected phases while keeping clean stateless isolation
        assertThat(mgmtPhased.phaseWisePrompts().promptReadinessStatus()).isEqualTo(PromptReadinessStatus.DRAFT_PREVIEW);
        assertThat(mgmtPhased.phaseWisePrompts().prompts()).anyMatch(p -> p.blocked());
        assertThat(mgmtPhased.phaseWisePrompts().sharedContextDigest())
                .doesNotContain("Portfolio")
                .doesNotContain("Razorpay")
                .contains("Clinic Management");
    }
}
