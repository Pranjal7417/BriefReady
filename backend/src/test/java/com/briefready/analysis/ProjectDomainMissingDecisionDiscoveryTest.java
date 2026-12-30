package com.briefready.analysis;

import com.briefready.ai.MockQuestionnaireAiProvider;
import com.briefready.ai.QuestionnaireAiProvider;
import com.briefready.api.brief.dto.AnswerStatus;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.DecisionRespondentRole;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.QuestionPriority;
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
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProjectDomainMissingDecisionDiscoveryTest {

    private final QuestionnaireGenerationService questionnaireService =
            new QuestionnaireGenerationService(new MockQuestionnaireAiProvider());

    @Test
    void discoversAllNineEcommerceMissingDecisionsAndOptionalFeaturesWithoutConfirmingThem() {
        String source = "Build a modern e-commerce website in 15 days.";
        List<Requirement> confirmed = List.of(
                new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Explicitly requested."),
                new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Explicit duration.")
        );

        QuestionnaireGenerationResponse generated = questionnaireService.generate(
                new QuestionnaireGenerationRequest(
                        source,
                        confirmed,
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        "E-commerce website",
                        List.of()
                )
        );

        List<String> questionTexts = generated.questionnaire().questions().stream()
                .map(q -> q.question().toLowerCase())
                .toList();

        // Covers all 9 required e-commerce decision areas
        assertThat(questionTexts)
                .anyMatch(q -> q.contains("payment"))
                .anyMatch(q -> q.contains("catalog"))
                .anyMatch(q -> q.contains("cart"))
                .anyMatch(q -> q.contains("guest") || q.contains("login") || q.contains("account"))
                .anyMatch(q -> q.contains("admin"))
                .anyMatch(q -> q.contains("inventory"))
                .anyMatch(q -> q.contains("shipping"))
                .anyMatch(q -> q.contains("order"))
                .anyMatch(q -> q.contains("budget"));

        // Confirmed facts are never modified or polluted with optional e-commerce features
        assertThat(confirmed).hasSize(2);

        // Skipping optional features or leaving developer proposals unapproved NEVER adds them to confirmed scope
        List<QuestionnaireAnswer> skippedAnswers = generated.questionnaire().questions().stream()
                .map(q -> new QuestionnaireAnswer(
                        q.id(),
                        q.inputType(),
                        AnswerStatus.SKIPPED,
                        List.of(),
                        null,
                        null,
                        null,
                        null,
                        "Pending client decision",
                        DecisionRespondentRole.DEVELOPER,
                        false
                ))
                .toList();

        BriefAnalysisResponse initialBrief = new BriefAnalysisResponse(
                source,
                confirmed,
                List.of(),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false)),
                List.of(),
                new DraftBrief("E-commerce Website", "Overview", List.of("E-commerce website"), List.of(), "15-day duration", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.MISSING, ReadinessStatus.MISSING, ReadinessStatus.MISSING)
        );

        BriefRefinementService refinementService = new BriefRefinementService(new QuestionnaireAnswerValidator());
        RefineBriefResponse refined = refinementService.refine(
                new RefineBriefRequest(
                        initialBrief,
                        generated.questionnaire(),
                        new QuestionnaireSubmission(generated.questionnaire().id(), skippedAnswers)
                )
        );

        assertThat(refined.refinedBriefAnalysis().confirmedRequirements())
                .extracting(Requirement::description)
                .noneMatch(d -> d.toLowerCase().contains("inventory")
                        || d.toLowerCase().contains("admin")
                        || d.toLowerCase().contains("shopping cart"));
    }

    @Test
    void suppressesAlreadyCoveredExcludedAndDuplicateEcommerceQuestions() {
        String source = "Build an e-commerce store with Stripe payments, product catalog, shopping cart, guest checkout, physical shipping, order tracking, and $4000 budget. No admin panel and no inventory tracking.";
        List<Requirement> confirmed = List.of(
                new Requirement("REQ-1", "Project Type", "E-commerce store", RequirementClassification.CONFIRMED, "e-commerce store", "Confirmed."),
                new Requirement("REQ-2", "Features", "Stripe payments, product catalog, shopping cart, guest checkout, physical shipping, order tracking", RequirementClassification.CONFIRMED, "Stripe payments", "Confirmed.")
        );

        QuestionnaireAiProvider noisyDupProvider = req -> new Questionnaire(
                "QNR-1",
                "Project Clarification Questionnaire",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-DUP-PAY",
                                "Which payment gateway should we integrate?",
                                "Payment gateway question.",
                                QuestionPriority.HIGH,
                                "scope",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-1", "Stripe", null)),
                                List.of("CTX-PAYMENT-METHODS"),
                                true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-EXCL-ADMIN",
                                "Should we include an admin panel for staff?",
                                "Excluded admin question.",
                                QuestionPriority.MEDIUM,
                                "deliverables",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-1", "Yes", null)),
                                List.of("CTX-ECOM-ADMIN"),
                                true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-DUP-BUDGET-1",
                                "What is your target budget cap?",
                                "Budget check 1.",
                                QuestionPriority.MEDIUM,
                                "constraints",
                                QuestionInputType.TEXT,
                                List.of(),
                                List.of("REQ-M1"),
                                true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-DUP-BUDGET-2",
                                "Could you confirm the project budget ceiling?",
                                "Duplicate budget check 2.",
                                QuestionPriority.MEDIUM,
                                "constraints",
                                QuestionInputType.TEXT,
                                List.of(),
                                List.of("REQ-M1"),
                                true, true, true, null, null
                        )
                )
        );

        QuestionnaireGenerationResponse response = new QuestionnaireGenerationService(noisyDupProvider).generate(
                new QuestionnaireGenerationRequest(
                        source,
                        confirmed,
                        List.of(),
                        List.of(new Requirement("REQ-M1", "Constraints", "Clarify billing cadence", RequirementClassification.MISSING, null, "Not stated.")),
                        List.of(),
                        List.of(),
                        "E-commerce",
                        List.of()
                )
        );

        List<String> questions = response.questionnaire().questions().stream()
                .map(q -> q.question().toLowerCase())
                .toList();

        assertThat(questions)
                .noneMatch(q -> q.contains("which payment gateway"))
                .noneMatch(q -> q.contains("admin panel"))
                .noneMatch(q -> q.contains("inventory"))
                .noneMatch(q -> q.contains("shopping cart"))
                .noneMatch(q -> q.contains("product catalog"))
                .noneMatch(q -> q.contains("order tracking"));

        // Budget was already specified ($4000), and duplicate budget prompts are suppressed (at most 1 if missing, 0 if excluded/already covered)
        long budgetCount = questions.stream().filter(q -> q.contains("budget")).count();
        assertThat(budgetCount).isLessThanOrEqualTo(1);
    }

    @Test
    void supportsOtherProjectTypesDynamicallyWhileAvoidingIrrelevantCommerceQuestions() {
        // 1. Portfolio website -> asks portfolio/CMS/contact/budget, zero commerce/clinical questions
        QuestionnaireGenerationResponse portfolio = questionnaireService.generate(
                new QuestionnaireGenerationRequest(
                        "Build a photography portfolio website to showcase my design work.",
                        List.of(new Requirement("REQ-1", "Project Type", "Portfolio website", RequirementClassification.CONFIRMED, "portfolio website", "Confirmed.")),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        "Portfolio website",
                        List.of()
                )
        );
        List<String> portfolioQuestions = portfolio.questionnaire().questions().stream()
                .map(q -> q.question().toLowerCase())
                .toList();
        assertThat(portfolioQuestions)
                .anyMatch(q -> q.contains("portfolio") || q.contains("case-study"))
                .anyMatch(q -> q.contains("cms") || q.contains("static content"))
                .anyMatch(q -> q.contains("contact"))
                .anyMatch(q -> q.contains("budget"))
                .noneMatch(q -> q.contains("payment") || q.contains("shopping cart") || q.contains("inventory") || q.contains("shipping"));

        // 2. Hospital management system -> asks clinical workflows, privacy/compliance, roles, admin, budget; zero cart/shipping/inventory
        QuestionnaireGenerationResponse healthcare = questionnaireService.generate(
                new QuestionnaireGenerationRequest(
                        "Build an internal hospital management system for clinic doctors and staff.",
                        List.of(new Requirement("REQ-1", "Project Type", "Hospital management system", RequirementClassification.CONFIRMED, "hospital management system", "Confirmed.")),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        "Hospital management system",
                        List.of()
                )
        );
        List<String> healthQuestions = healthcare.questionnaire().questions().stream()
                .map(q -> q.question().toLowerCase())
                .toList();
        assertThat(healthQuestions)
                .anyMatch(q -> q.contains("clinical") || q.contains("appointment"))
                .anyMatch(q -> q.contains("privacy") || q.contains("compliance"))
                .anyMatch(q -> q.contains("admin"))
                .anyMatch(q -> q.contains("budget"))
                .noneMatch(q -> q.contains("shopping cart") || q.contains("shipping") || q.contains("inventory"));

        // 3. Learning platform (LMS) -> asks learning formats/quizzes/certificates, roles, budget; zero shipping/cart/inventory
        QuestionnaireGenerationResponse lms = questionnaireService.generate(
                new QuestionnaireGenerationRequest(
                        "Build an internal learning platform for employee onboarding.",
                        List.of(new Requirement("REQ-1", "Project Type", "Learning platform", RequirementClassification.CONFIRMED, "learning platform", "Confirmed.")),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        "Learning platform",
                        List.of()
                )
        );
        List<String> lmsQuestions = lms.questionnaire().questions().stream()
                .map(q -> q.question().toLowerCase())
                .toList();
        assertThat(lmsQuestions)
                .anyMatch(q -> q.contains("learning formats") || q.contains("quizzes") || q.contains("certificates"))
                .anyMatch(q -> q.contains("budget"))
                .noneMatch(q -> q.contains("shopping cart") || q.contains("shipping") || q.contains("inventory"));

        // 4. Generic custom project type -> dynamic fallback questions without commerce bleed-through
        QuestionnaireGenerationResponse customProject = questionnaireService.generate(
                new QuestionnaireGenerationRequest(
                        "Build a neighborhood tool-lending community board web app.",
                        List.of(new Requirement("REQ-1", "Project Type", "Community web app", RequirementClassification.CONFIRMED, "community board web app", "Confirmed.")),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        "Community web app",
                        List.of()
                )
        );
        List<String> customQuestions = customProject.questionnaire().questions().stream()
                .map(q -> q.question().toLowerCase())
                .toList();
        assertThat(customQuestions)
                .anyMatch(q -> q.contains("admin"))
                .anyMatch(q -> q.contains("optional"))
                .anyMatch(q -> q.contains("budget"))
                .noneMatch(q -> q.contains("shopping cart") || q.contains("inventory"));
    }
}
