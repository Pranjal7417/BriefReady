package com.briefready.analysis;

import com.briefready.ai.MockQuestionnaireAiProvider;
import com.briefready.ai.QuestionnaireAiProvider;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;
import com.briefready.api.brief.dto.QuestionnaireGenerationResponse;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class QuestionnaireGenerationServiceTest {

    @Test
    void generatesProjectSpecificOptionsAndReasonsWhileBlockingConfirmedFactsAndHallucinations() {
        String source = "Build a modern e-commerce website in 15 days.";

        List<Requirement> confirmed = List.of(
                new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Explicitly requested."),
                new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Explicitly stated duration.")
        );
        List<Requirement> unclear = List.of(
                new Requirement("REQ-1-MOD", "Design Details", "Visual expectations for \"modern\"", RequirementClassification.UNCLEAR, "modern", "Client wrote modern without style specifics.")
        );
        List<Requirement> missing = List.of(
                new Requirement("REQ-M1", "Dates & Deadlines", "Start date and final calendar deadline", RequirementClassification.MISSING, null, "Start date and completion date are absent.")
        );
        List<EvidenceItem> rawEvidence = List.of(
                new EvidenceItem("EV-1", "e-commerce website", true, null, null, List.of("REQ-1")),
                new EvidenceItem("EV-2", "15 days", true, null, null, List.of("REQ-2")),
                new EvidenceItem("EV-3", "modern", true, null, null, List.of("REQ-1-MOD")),
                new EvidenceItem("EV-FAKE", "mobile loyalty app", true, 0, 10, List.of("REQ-999"))
        );

        // Simulated noisy AI output trying to:
        // 1) Question confirmed REQ-1 & REQ-2
        // 2) Sneak confirmed "e-commerce website" into a question tagged with REQ-1-MOD
        // 3) Invent an ungrounded "blockchain rewards" question with fake ID REQ-999
        // 4) Provide a valid project-specific DATE question for REQ-M1
        QuestionnaireAiProvider noisyProvider = req -> new Questionnaire(
                "QNR-1",
                "Project Clarification Questionnaire",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-BAD-CONF",
                                "Do you want an e-commerce website?",
                                "Confirming project type.",
                                QuestionPriority.HIGH,
                                "scope",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-Y", "Yes", null), new QuestionOption("OPT-N", "No", null)),
                                List.of("REQ-1"),
                                false, true, false, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-BAD-DURATION",
                                "Should the 15 days duration be changed?",
                                "Checking timeline.",
                                QuestionPriority.HIGH,
                                "timeline",
                                QuestionInputType.NUMBER,
                                List.of(),
                                List.of("REQ-2"),
                                false, true, false, null, "days"
                        ),
                        new QuestionnaireQuestion(
                                "Q-SNEAKY",
                                "Confirm the e-commerce website storefront.",
                                "Confirm storefront.",
                                QuestionPriority.MEDIUM,
                                "design",
                                QuestionInputType.TEXT,
                                List.of(),
                                List.of("REQ-1-MOD"),
                                true, true, true, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-INVENTED",
                                "Which blockchain reward points system should we integrate?",
                                "Added loyalty feature.",
                                QuestionPriority.HIGH,
                                "scope",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-ETH", "Ethereum", null)),
                                List.of("REQ-999"),
                                false, true, false, null, null
                        ),
                        new QuestionnaireQuestion(
                                "Q-VALID-DATE",
                                "What start date should the 15-day e-commerce website build begin on?",
                                "Needed to map kickoff and final launch dates on the calendar.",
                                QuestionPriority.HIGH,
                                "timeline",
                                QuestionInputType.DATE,
                                List.of(),
                                List.of("REQ-M1"),
                                true, true, false, "YYYY-MM-DD", null
                        )
                )
        );

        QuestionnaireGenerationResponse response = new QuestionnaireGenerationService(noisyProvider)
                .generate(new QuestionnaireGenerationRequest(source, confirmed, unclear, missing, rawEvidence, List.of()));

        assertThat(response.originalRequest()).isEqualTo(source);

        // Verified source evidence preserved with exact offsets; fabricated evidence marked unverified
        List<EvidenceItem> verifiedEvidence = response.preservedEvidence().stream()
                .filter(EvidenceItem::verified)
                .toList();
        assertThat(verifiedEvidence)
                .extracting(EvidenceItem::quote)
                .containsExactlyInAnyOrder("e-commerce website", "15 days", "modern");
        assertThat(verifiedEvidence)
                .allSatisfy(ev -> {
                    assertThat(ev.startOffset()).isNotNull();
                    assertThat(source.substring(ev.startOffset(), ev.endOffset())).isEqualTo(ev.quote());
                });
        assertThat(response.preservedEvidence())
                .anySatisfy(ev -> {
                    assertThat(ev.id()).isEqualTo("EV-FAKE");
                    assertThat(ev.verified()).isFalse();
                    assertThat(ev.startOffset()).isNull();
                });

        List<QuestionnaireQuestion> questions = response.questionnaire().questions();
        assertThat(questions).hasSize(2);

        // Q-1 is HIGH priority DATE question referencing REQ-M1 (keeps valid context without inventing requirements)
        QuestionnaireQuestion startDateQuestion = questions.get(0);
        assertThat(startDateQuestion.id()).isEqualTo("Q-1");
        assertThat(startDateQuestion.priority()).isEqualTo(QuestionPriority.HIGH);
        assertThat(startDateQuestion.inputType()).isEqualTo(QuestionInputType.DATE);
        assertThat(startDateQuestion.relatedRequirementIds()).containsExactly("REQ-M1");

        // Q-2 is deterministic fallback for REQ-1-MOD with meaningful options & preserved "modern" quote
        QuestionnaireQuestion modernQuestion = questions.get(1);
        assertThat(modernQuestion.id()).isEqualTo("Q-2");
        assertThat(modernQuestion.priority()).isEqualTo(QuestionPriority.MEDIUM);
        assertThat(modernQuestion.inputType()).isEqualTo(QuestionInputType.SINGLE_CHOICE);
        assertThat(modernQuestion.options()).hasSizeGreaterThanOrEqualTo(2);
        assertThat(modernQuestion.question()).contains("\"modern\"");
        assertThat(modernQuestion.relatedRequirementIds()).containsExactly("REQ-1-MOD");
        assertThat(modernQuestion.reason()).containsIgnoringCase("modern");

        // Confirmed facts and invented requirements never appear as standalone questions
        assertThat(questions).noneMatch(q -> q.question().toLowerCase().contains("blockchain"));
        assertThat(questions).noneMatch(q -> q.question().equalsIgnoreCase("Do you want an e-commerce website?"));
        assertThat(questions).noneMatch(q -> q.question().toLowerCase().contains("duration be changed"));
    }

    @Test
    void preservesSourceQuoteInAiReasonWhenProviderOmitsVerbatimQuote() {
        String source = "Need a sleek dashboard with export options ready next month.";

        QuestionnaireAiProvider minimalReasonProvider = req -> new Questionnaire(
                "QNR-1",
                "Project Clarification Questionnaire",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-1",
                                "Which export file formats are required?",
                                "Helps pick the right export generators.",
                                QuestionPriority.HIGH,
                                "deliverables",
                                QuestionInputType.MULTIPLE_CHOICE,
                                List.of(
                                        new QuestionOption("OPT-PDF", "PDF", "Printable report"),
                                        new QuestionOption("OPT-CSV", "CSV", "Spreadsheet data")
                                ),
                                List.of("REQ-U1"),
                                true, true, false, null, null
                        )
                )
        );

        QuestionnaireGenerationResponse response = new QuestionnaireGenerationService(minimalReasonProvider)
                .generate(new QuestionnaireGenerationRequest(
                        source,
                        List.of(),
                        List.of(new Requirement("REQ-U1", "Deliverables", "Export options", RequirementClassification.UNCLEAR, "export options", "Formats unspecified.")),
                        List.of(),
                        List.of(new EvidenceItem("EV-1", "export options", true, null, null, List.of("REQ-U1"))),
                        List.of()
                ));

        assertThat(response.questionnaire().questions())
                .singleElement()
                .satisfies(q -> {
                    assertThat(q.reason()).contains("\"export options\"");
                    assertThat(q.options()).extracting(QuestionOption::label).containsExactly("PDF", "CSV");
                });
    }

    @Test
    void returnsEmptyQuestionnaireAndSkipsProviderWhenNoUnclearOrMissingItemsExist() {
        AtomicInteger calls = new AtomicInteger(0);
        QuestionnaireAiProvider countingProvider = req -> {
            calls.incrementAndGet();
            return new MockQuestionnaireAiProvider().generate(req);
        };

        String source = "Build a customer invoice portal launched by June 15.";
        QuestionnaireGenerationResponse response = new QuestionnaireGenerationService(countingProvider)
                .generate(new QuestionnaireGenerationRequest(
                        source,
                        List.of(new Requirement("REQ-1", "Project Type", "Customer invoice portal", RequirementClassification.CONFIRMED, "customer invoice portal", "Explicit.")),
                        List.of(),
                        List.of(),
                        List.of(new EvidenceItem("EV-1", "customer invoice portal", true, null, null, List.of("REQ-1"))),
                        List.of()
                ));

        assertThat(calls.get()).isZero();
        assertThat(response.questionnaire().questions()).isEmpty();
        assertThat(response.preservedEvidence()).hasSize(1);
        assertThat(response.preservedEvidence().get(0).startOffset()).isEqualTo(8);
    }
}
