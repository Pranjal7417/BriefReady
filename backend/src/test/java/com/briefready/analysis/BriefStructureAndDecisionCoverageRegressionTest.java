package com.briefready.analysis;

import com.briefready.ai.AiProvider;
import com.briefready.ai.MockQuestionnaireAiProvider;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.OpenBriefDecision;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;
import com.briefready.api.brief.dto.QuestionnaireGenerationResponse;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression suite verifying final brief structure and decision coverage:
 * <ul>
 *   <li>Concise Overview without duplicated section bodies.</li>
 *   <li>Dedicated Responsibilities, Design & Performance, and Open Decisions sections.</li>
 *   <li>E-commerce payment provider and shipping discovery (suppressed on non-commerce sites).</li>
 *   <li>Open decisions linked to interactive/clarification questions.</li>
 *   <li>Preserved confirmed facts, exclusions, timelines, and zero assumed unapproved features.</li>
 * </ul>
 */
class BriefStructureAndDecisionCoverageRegressionTest {

    @Test
    void buildsConciseOverviewWithDedicatedSectionsDiscoversEcommercePaymentAndShippingAndLinksOpenDecisions() {
        String source = "Build a fast, modern e-commerce website in 15 days. "
                + "Client team will supply product photos. Do not include native mobile apps.";

        AiProvider provider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Type", "Fast, modern e-commerce website", RequirementClassification.CONFIRMED, "fast, modern e-commerce website", "Explicit store."),
                        new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Explicit duration."),
                        new Requirement("REQ-3", "Responsibilities", "Client team will supply product photos", RequirementClassification.CONFIRMED, "Client team will supply product photos", "Explicit client ownership."),
                        new Requirement("REQ-4", "Constraints", "Do not include native mobile apps", RequirementClassification.CONFIRMED, "Do not include native mobile apps", "Explicit exclusion.")
                ),
                List.of(),
                List.of(
                        new Requirement("REQ-M1", "Acceptance Criteria", "Launch UAT sign-off rules", RequirementClassification.MISSING, null, "No acceptance rules specified.")
                ),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false),
                        new Deliverable("DEL-SUG", "Unverified recommendation engine", "smart recommendations", true, false)
                ),
                List.of(),
                new DraftBrief("Storefront Brief", "Verbose raw overview", List.of(), List.of("Native mobile apps"), "30 days", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.MISSING, ReadinessStatus.MISSING)
        );

        BriefAnalysisResponse response = new BriefAnalysisService(provider).analyze(new AnalyzeRequest(source));
        DraftBrief brief = response.draftBrief();

        // 1. Overview stays concise without duplicating responsibilities, design/performance, or open decisions
        assertThat(brief.overview())
                .startsWith("E-commerce website. Validated")
                .doesNotContain("Client responsibilities")
                .doesNotContain("supply product photos")
                .doesNotContain("Open design, performance")
                .doesNotContain("Native mobile apps");

        // 2. Dedicated Responsibilities section separates ownership cleanly from software inScope & constraints
        assertThat(brief.responsibilities())
                .containsExactly("Client team will supply product photos");
        assertThat(brief.inScope())
                .contains("E-commerce website")
                .noneMatch(s -> s.toLowerCase().contains("supply product photos"))
                .noneMatch(s -> s.toLowerCase().contains("recommendation engine"))
                .noneMatch(s -> s.toLowerCase().contains("mobile app"));

        // 3. Dedicated Design & Performance section captures unresolved visual & performance expectations without duplicating in constraints
        assertThat(brief.designAndPerformance())
                .anyMatch(item -> item.contains("Design:") && item.toLowerCase().contains("modern"))
                .anyMatch(item -> item.contains("Performance:") && item.toLowerCase().contains("fast"));
        assertThat(brief.constraints())
                .noneMatch(item -> item.toLowerCase().contains("modern"))
                .noneMatch(item -> item.toLowerCase().contains("fast"))
                .noneMatch(item -> item.toLowerCase().contains("supply product photos"));

        // 4. Preserves confirmed 15-day timeline & exclusions without assuming unapproved features
        assertThat(brief.timeline()).contains("15-day duration").doesNotContain("30 days");
        assertThat(brief.outOfScope()).anyMatch(item -> item.toLowerCase().contains("native mobile apps"));
        assertThat(response.deliverables())
                .filteredOn(Deliverable::confirmed)
                .extracting(Deliverable::description)
                .containsExactly("E-commerce website");

        // 5. E-commerce Payment Provider & Shipping decisions are discovered and linked to clarification questions
        assertThat(brief.openDecisions())
                .anySatisfy(dec -> {
                    assertThat(dec.id()).isEqualTo("DEC-PAY-PROVIDER");
                    assertThat(dec.category()).isEqualTo("Payments");
                    assertThat(dec.priority()).isEqualTo(QuestionPriority.HIGH);
                    assertThat(dec.interactiveTopicKey()).isEqualTo("payment_methods");
                    assertThat(dec.linkedQuestionId()).isNotBlank();
                    assertThat(dec.linkedQuestionPrompt()).containsIgnoringCase("payment gateway");
                })
                .anySatisfy(dec -> {
                    assertThat(dec.id()).isEqualTo("DEC-SHIPPING");
                    assertThat(dec.category()).isEqualTo("Shipping & Fulfillment");
                    assertThat(dec.interactiveTopicKey()).isEqualTo("fulfillment");
                    assertThat(dec.linkedQuestionId()).isNotBlank();
                    assertThat(dec.linkedQuestionPrompt()).containsIgnoringCase("shipping");
                });

        List<String> questionIds = response.clarificationQuestions().stream()
                .map(q -> q.id())
                .toList();
        assertThat(brief.openDecisions())
                .filteredOn(d -> d.linkedQuestionId() != null)
                .allSatisfy(d -> assertThat(questionIds).contains(d.linkedQuestionId()));

        // No duplicate open decisions
        assertThat(brief.openDecisions())
                .filteredOn(d -> d.description().toLowerCase().contains("payment"))
                .hasSize(1);
        assertThat(brief.openDecisions())
                .filteredOn(d -> d.description().toLowerCase().contains("shipping"))
                .hasSize(1);

        // 6. Interactive questionnaire discovers both payment provider options and shipping rate/fulfillment options
        QuestionnaireGenerationResponse qnr = new QuestionnaireGenerationService(new MockQuestionnaireAiProvider())
                .generate(new QuestionnaireGenerationRequest(
                        response.originalRequest(),
                        response.confirmedRequirements(),
                        response.unclearRequirements(),
                        response.missingDecisions(),
                        response.evidence(),
                        response.contradictions(),
                        "E-commerce website",
                        List.of()
                ));
        assertThat(qnr.questionnaire().questions())
                .anyMatch(q -> q.question().toLowerCase().contains("payment gateway") && q.paymentGuidance() != null)
                .anyMatch(q -> q.question().toLowerCase().contains("shipping"))
                .anyMatch(q -> q.relatedRequirementIds().contains("CTX-ECOM-SHIPPING"));
    }

    @Test
    void doesNotDiscoverEcommercePaymentOrShippingDecisionsForNonCommercePortfolioProject() {
        String source = "Build a personal portfolio website in 10 days. Do not include e-commerce or payments.";
        AiProvider portfolioProvider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Type", "Personal portfolio website", RequirementClassification.CONFIRMED, "personal portfolio website", "Explicit portfolio."),
                        new Requirement("REQ-2", "Dates & Deadlines", "10-day duration", RequirementClassification.CONFIRMED, "10 days", "Explicit duration."),
                        new Requirement("REQ-3", "Constraints", "Do not include e-commerce or payments", RequirementClassification.CONFIRMED, "Do not include e-commerce or payments", "Explicit exclusion.")
                ),
                List.of(),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "Personal portfolio website", "personal portfolio website", true, false)),
                List.of(),
                new DraftBrief("Portfolio Brief", "Overview", List.of(), List.of("E-commerce or payments"), "10 days", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.MISSING, ReadinessStatus.READY, ReadinessStatus.MISSING)
        );

        BriefAnalysisResponse response = new BriefAnalysisService(portfolioProvider).analyze(new AnalyzeRequest(source));
        assertThat(response.draftBrief().openDecisions())
                .extracting(OpenBriefDecision::id)
                .doesNotContain("DEC-PAY-PROVIDER", "DEC-SHIPPING");
        assertThat(response.clarificationQuestions())
                .noneMatch(q -> q.question().toLowerCase().contains("payment") || q.question().toLowerCase().contains("shipping"));
    }
}
