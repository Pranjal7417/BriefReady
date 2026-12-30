package com.briefready.analysis;

import com.briefready.ai.ConditionalFollowUpSupport;
import com.briefready.ai.MockQuestionnaireAiProvider;
import com.briefready.ai.QuestionnaireAiProvider;
import com.briefready.api.brief.dto.AnswerStatus;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;
import com.briefready.api.brief.dto.QuestionnaireGenerationResponse;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConditionalFollowUpQuestionnaireTest {

    @Test
    void asksPaymentQuestionsForEcommerceProjectsAndSuppressesThemForNonPaymentProjects() {
        QuestionnaireGenerationService service = new QuestionnaireGenerationService(new MockQuestionnaireAiProvider());

        QuestionnaireGenerationRequest ecommerceRequest = new QuestionnaireGenerationRequest(
                "Build an online store with product catalog.",
                List.of(new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "online store", "Explicit project type.")),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                "E-commerce",
                List.of()
        );

        QuestionnaireGenerationResponse ecommerceResponse = service.generate(ecommerceRequest);
        assertThat(ecommerceResponse.questionnaire().questions())
                .anySatisfy(q -> {
                    assertThat(q.question().toLowerCase()).contains("payment");
                    assertThat(q.inputType()).isEqualTo(QuestionInputType.MULTIPLE_CHOICE);
                    assertThat(q.allowCustomAnswer()).isTrue();
                    assertThat(q.allowNotSure()).isTrue();
                    assertThat(q.allowSkip()).isTrue();
                    assertThat(q.paymentGuidance()).isNotNull();
                    assertThat(q.paymentGuidance().applicable()).isTrue();
                    assertThat(q.paymentGuidance().options())
                            .extracting(com.briefready.api.brief.dto.PaymentGatewayOption::name)
                            .contains(
                                    "Razorpay",
                                    "Cashfree Payments",
                                    "Stripe",
                                    "PayPal",
                                    "Paddle (Merchant of Record Alternative)",
                                    "Square (Omnichannel / Retail Alternative)"
                            );
                    assertThat(q.paymentGuidance().options())
                            .allSatisfy(opt -> {
                                assertThat(opt.idealUseCases()).isNotEmpty();
                                assertThat(opt.geographicConsiderations()).isNotBlank();
                                assertThat(opt.integrationComplexity()).isNotNull();
                                assertThat(opt.officialDocsUrl()).startsWith("https://");
                                assertThat(opt.pricingAndAvailabilityNote()).containsIgnoringCase("official");
                            });
                });

        // Simulate noisy AI trying to inject an irrelevant payment question into an internal analytics dashboard
        QuestionnaireAiProvider noisyAiWithPayment = req -> new Questionnaire(
                "QNR-1",
                "Project Clarification Questionnaire",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-PAY",
                                "Which payment gateway should checkout integrate?",
                                "Payment processing.",
                                QuestionPriority.HIGH,
                                "scope",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-STRIPE", "Stripe", null)),
                                List.of("REQ-M1"),
                                true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-HOST",
                                "Who will manage internal hosting and access?",
                                "Hosting responsibility was omitted.",
                                QuestionPriority.MEDIUM,
                                "responsibilities",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-IT", "Internal IT", null)),
                                List.of("REQ-M1"),
                                true, true, true, null, null
                        )
                )
        );

        QuestionnaireGenerationRequest dashboardRequest = new QuestionnaireGenerationRequest(
                "Build an internal analytics dashboard for sales metrics, no payments needed.",
                List.of(new Requirement("REQ-1", "Project Type", "Internal analytics dashboard", RequirementClassification.CONFIRMED, "internal analytics dashboard", "Explicit project type.")),
                List.of(),
                List.of(new Requirement("REQ-M1", "Responsibilities", "Hosting ownership", RequirementClassification.MISSING, null, "Not specified.")),
                List.of(),
                List.of(),
                "Internal Dashboard",
                List.of()
        );

        QuestionnaireGenerationResponse dashboardResponse = new QuestionnaireGenerationService(noisyAiWithPayment)
                .generate(dashboardRequest);

        assertThat(dashboardResponse.questionnaire().questions())
                .noneMatch(q -> q.question().toLowerCase().contains("payment") || q.question().toLowerCase().contains("checkout"))
                .anyMatch(q -> q.question().toLowerCase().contains("hosting"));
    }

    @Test
    void branchesFollowUpsFromCustomAnswersWhileSkippingAnsweredSkippedAndDuplicateQuestions() {
        String source = "Build a modern SaaS client portal in 15 days.";
        List<Requirement> confirmed = List.of(
                new Requirement("REQ-1", "Project Type", "SaaS client portal", RequirementClassification.CONFIRMED, "SaaS client portal", "Explicitly stated."),
                new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Explicit duration.")
        );
        List<Requirement> unclear = List.of(
                new Requirement("REQ-1-MOD", "Design Details", "Visual style for \"modern\"", RequirementClassification.UNCLEAR, "modern", "Style ambiguous.")
        );
        List<Requirement> missing = List.of(
                new Requirement("REQ-M1", "Dates & Deadlines", "Start date and final calendar deadline", RequirementClassification.MISSING, null, "Calendar start date missing.")
        );

        List<QuestionnaireAnswer> previousAnswers = List.of(
                // Answered start date via DATE input -> do not re-ask start date
                new QuestionnaireAnswer(
                        "Q-DATE",
                        QuestionInputType.DATE,
                        AnswerStatus.ANSWERED,
                        List.of(),
                        null,
                        null,
                        LocalDate.of(2027, 2, 1),
                        null,
                        null
                ),
                // Skipped design preference -> honor skipped decision and do not re-ask
                new QuestionnaireAnswer(
                        "REQ-1-MOD",
                        QuestionInputType.SINGLE_CHOICE,
                        AnswerStatus.SKIPPED,
                        List.of(),
                        null,
                        null,
                        null,
                        null,
                        "Design style deferred for later"
                ),
                // Custom answer introduces Stripe payments AND HubSpot CRM webhook integration
                new QuestionnaireAnswer(
                        "CTX-PAYMENT-METHODS",
                        QuestionInputType.MULTIPLE_CHOICE,
                        AnswerStatus.ANSWERED,
                        List.of(),
                        null,
                        null,
                        null,
                        "Stripe Checkout with HubSpot CRM sync",
                        null
                )
        );

        // Noisy provider tries to duplicate start date, repeat skipped design question, and duplicate integration follow-up
        QuestionnaireAiProvider noisyProvider = req -> new Questionnaire(
                "QNR-1",
                "Project Clarification Questionnaire",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-DUP-DATE",
                                "What target start date should the build begin on?",
                                "Start date missing.",
                                QuestionPriority.HIGH,
                                "timeline",
                                QuestionInputType.DATE,
                                List.of(),
                                List.of("REQ-M1"),
                                true, true, false, "YYYY-MM-DD", null
                        ),
                        new QuestionnaireQuestion(
                                "Q-SKIPPED-DESIGN",
                                "Which visual direction fits \"modern\"?",
                                "Unclear styling.",
                                QuestionPriority.MEDIUM,
                                "design",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-MINIMAL", "Minimal", null)),
                                List.of("REQ-1-MOD"),
                                true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-HUBSPOT-1",
                                "Should HubSpot CRM data sync one-way or two-way?",
                                "Follow-up from your custom answer.",
                                QuestionPriority.MEDIUM,
                                "scope",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(
                                        new QuestionOption("OPT-OUT", "One-way sync", null),
                                        new QuestionOption("OPT-TWOWAY", "Two-way sync", null)
                                ),
                                List.of(ConditionalFollowUpSupport.CTX_INTEGRATION),
                                true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-HUBSPOT-DUP",
                                "How should HubSpot CRM synchronization flow (one-way vs two-way)?",
                                "Duplicate integration question.",
                                QuestionPriority.MEDIUM,
                                "scope",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(
                                        new QuestionOption("OPT-A", "One-way", null),
                                        new QuestionOption("OPT-B", "Two-way", null)
                                ),
                                List.of(ConditionalFollowUpSupport.CTX_INTEGRATION),
                                true, true, true, null, null
                        )
                )
        );

        QuestionnaireGenerationRequest request = new QuestionnaireGenerationRequest(
                source,
                confirmed,
                unclear,
                missing,
                List.of(),
                List.of(),
                "SaaS Portal",
                previousAnswers
        );

        QuestionnaireGenerationResponse response = new QuestionnaireGenerationService(noisyProvider).generate(request);
        List<QuestionnaireQuestion> questions = response.questionnaire().questions();

        // Already-answered start date and skipped design question must NOT be re-asked
        assertThat(questions).noneMatch(q -> q.question().toLowerCase().contains("start date"));
        assertThat(questions).noneMatch(q -> q.question().toLowerCase().contains("modern") || q.dimension().equals("design"));

        // Payment gateway already answered ("Stripe"), so do not re-ask gateway; ask billing model follow-up instead
        assertThat(questions).noneMatch(q -> q.question().toLowerCase().contains("which payment methods"));
        assertThat(questions).anyMatch(q -> q.question().toLowerCase().contains("one-time") || q.question().toLowerCase().contains("subscriptions"));

        // Custom answer's HubSpot CRM integration triggers exactly ONE follow-up (duplicate suppressed)
        long integrationCount = questions.stream()
                .filter(q -> q.question().toLowerCase().contains("hubspot") || q.question().toLowerCase().contains("sync"))
                .count();
        assertThat(integrationCount).isEqualTo(1);

        // User roles follow-up triggered for SaaS Portal since roles weren't defined yet
        assertThat(questions).anyMatch(q -> q.question().toLowerCase().contains("user roles"));
    }

    @Test
    void attachesOfficialPaymentGatewayComparisonOnlyToAiPaymentQuestionsAndNeverInventsPricing() {
        QuestionnaireAiProvider providerWithPaymentGap = req -> new Questionnaire(
                "QNR-1",
                "Project Clarification Questionnaire",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-PAY",
                                "Which payment gateway should checkout integrate?",
                                "Choose a payment provider.",
                                QuestionPriority.HIGH,
                                "scope",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(
                                        new QuestionOption("OPT-RAZORPAY", "Razorpay", "India UPI/cards"),
                                        new QuestionOption("OPT-STRIPE", "Stripe", "Global cards")
                                ),
                                List.of("REQ-M1"),
                                true, true, true, "Or enter custom provider...", null
                        ),
                        new QuestionnaireQuestion(
                                "Q-HOST",
                                "Who owns production hosting?",
                                "Hosting owner omitted.",
                                QuestionPriority.MEDIUM,
                                "responsibilities",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-CLIENT", "Client", "Client managed")),
                                List.of("REQ-M2"),
                                true, true, true, null, null
                        )
                )
        );

        QuestionnaireGenerationRequest paymentRequest = new QuestionnaireGenerationRequest(
                "Build an Indian online store for handicraft sales supporting UPI and cards.",
                List.of(new Requirement("REQ-1", "Project Type", "Online store", RequirementClassification.CONFIRMED, "online store", "Confirmed.")),
                List.of(),
                List.of(
                        new Requirement("REQ-M1", "Features", "Payment gateway selection", RequirementClassification.MISSING, null, "Not specified."),
                        new Requirement("REQ-M2", "Responsibilities", "Hosting ownership", RequirementClassification.MISSING, null, "Not specified.")
                ),
                List.of(),
                List.of(),
                "E-commerce",
                List.of()
        );

        QuestionnaireGenerationResponse response = new QuestionnaireGenerationService(providerWithPaymentGap)
                .generate(paymentRequest);

        QuestionnaireQuestion payQuestion = response.questionnaire().questions().stream()
                .filter(q -> q.question().toLowerCase().contains("payment gateway"))
                .findFirst()
                .orElseThrow();

        assertThat(payQuestion.paymentGuidance()).isNotNull();
        assertThat(payQuestion.paymentGuidance().applicable()).isTrue();
        assertThat(payQuestion.paymentGuidance().advisoryNote()).containsIgnoringCase("Never invent");
        assertThat(payQuestion.paymentGuidance().options())
                .extracting(com.briefready.api.brief.dto.PaymentGatewayOption::name)
                .startsWith("Razorpay", "Cashfree Payments", "Stripe", "PayPal");

        QuestionnaireQuestion nonPayQuestion = response.questionnaire().questions().stream()
                .filter(q -> q.question().toLowerCase().contains("hosting"))
                .findFirst()
                .orElseThrow();
        assertThat(nonPayQuestion.paymentGuidance()).isNull();
    }
}
