package com.briefready.analysis;

import com.briefready.ai.AiProvider;
import com.briefready.ai.AiProviderException;
import com.briefready.ai.MockAiProvider;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BriefAnalysisServiceTest {

    private final MockAiProvider mockAiProvider = new MockAiProvider();
    private final BriefAnalysisService serviceWithMock = new BriefAnalysisService(mockAiProvider);

    @Test
    void extractsGroundedBriefUsingMockAiProviderWithoutContradictionDetection() {
        AnalyzeRequest request = new AnalyzeRequest(
                "Build a marketing website with 5 content pages, launch deadline May 15, and PDF download deliverable."
        );

        BriefAnalysisResponse response = serviceWithMock.analyze(request);

        assertThat(response.originalRequest()).isEqualTo(request.originalRequest());
        assertThat(response.confirmedRequirements()).hasSize(1);
        assertThat(response.confirmedRequirements().get(0).category()).isEqualTo("Features");
        assertThat(response.confirmedRequirements().get(0).classification()).isEqualTo(RequirementClassification.CONFIRMED);
        assertThat(response.unclearRequirements()).hasSize(1);
        assertThat(response.missingDecisions()).hasSize(1);
        assertThat(response.evidence()).hasSize(1);
        assertThat(response.evidence().get(0).verified()).isTrue();
        assertThat(response.deliverables()).hasSize(1);
        assertThat(response.deliverables().get(0).confirmed()).isTrue();
        assertThat(response.contradictions()).isEmpty();
    }

    @Test
    void downgradesUngroundedConfirmedClaimsAndUnverifiedDeliverables() {
        String sourceText = "We need a client portal MVP by June 30 with PDF invoice uploads.";
        AiProvider hallucinatingProvider = request -> new BriefAnalysisResponse(
                request.originalRequest(),
                List.of(
                        new Requirement(
                                "REQ-1",
                                "deadline",
                                "Launch by June 30",
                                RequirementClassification.CONFIRMED,
                                "by June 30",
                                "Explicit target date."
                        ),
                        new Requirement(
                                "REQ-2",
                                "budget",
                                "Budget capped at $15,000",
                                RequirementClassification.CONFIRMED,
                                "capped at $15,000",
                                "Claimed budget constraint."
                        )
                ),
                List.of(),
                List.of(
                        new Requirement(
                                "REQ-3",
                                "acceptance",
                                "No sign-off criteria defined",
                                RequirementClassification.MISSING,
                                "fabricated quote",
                                "Missing acceptance criteria."
                        )
                ),
                List.of(
                        new EvidenceItem("EV-1", "PDF invoice uploads", false, null, null, List.of("REQ-1")),
                        new EvidenceItem("EV-2", "nonexistent text", true, 0, 10, List.of("REQ-2"))
                ),
                List.of(
                        new Deliverable("DEL-1", "PDF invoice upload flow", "PDF invoice uploads", true, false),
                        new Deliverable("DEL-2", "Mobile iOS app", "iOS native app", true, false)
                ),
                List.of(),
                new DraftBrief("Portal MVP", "Summary", List.of(), List.of(), "June 30", List.of(), List.of()),
                List.of(new Contradiction("CON-1", "Ignored in 3.1", List.of("a"), "none")),
                new ReadinessAssessment(
                        ReadinessStatus.READY,
                        ReadinessStatus.READY,
                        ReadinessStatus.READY,
                        ReadinessStatus.MISSING,
                        ReadinessStatus.MISSING,
                        ReadinessStatus.MISSING
                )
        );

        BriefAnalysisService service = new BriefAnalysisService(hallucinatingProvider);
        BriefAnalysisResponse result = service.analyze(new AnalyzeRequest(sourceText));

        assertThat(result.confirmedRequirements())
                .hasSize(1)
                .first()
                .satisfies(req -> {
                    assertThat(req.id()).isEqualTo("REQ-1");
                    assertThat(req.category()).isEqualTo("Dates & Deadlines");
                    assertThat(req.classification()).isEqualTo(RequirementClassification.CONFIRMED);
                });

        assertThat(result.unclearRequirements())
                .hasSize(1)
                .first()
                .satisfies(req -> {
                    assertThat(req.id()).isEqualTo("REQ-2");
                    assertThat(req.category()).isEqualTo("Constraints");
                    assertThat(req.classification()).isEqualTo(RequirementClassification.UNCLEAR);
                    assertThat(req.evidence()).isNull();
                });

        assertThat(result.missingDecisions().get(0).category()).isEqualTo("Acceptance Criteria");
        assertThat(result.missingDecisions().get(0).evidence()).isNull();

        assertThat(result.evidence().get(0).verified()).isTrue();
        assertThat(result.evidence().get(0).startOffset()).isEqualTo(sourceText.indexOf("PDF invoice uploads"));
        assertThat(result.evidence().get(0).endOffset())
                .isEqualTo(sourceText.indexOf("PDF invoice uploads") + "PDF invoice uploads".length());

        assertThat(result.evidence().get(1).verified()).isFalse();
        assertThat(result.evidence().get(1).startOffset()).isNull();

        assertThat(result.deliverables().get(0).confirmed()).isTrue();
        assertThat(result.deliverables().get(1).confirmed()).isFalse();
        assertThat(result.deliverables().get(1).source()).isNull();
        assertThat(result.contradictions()).isEmpty();
    }

    @Test
    void normalizesAllSupportedExtractionCategories() {
        assertThat(ExtractionCategory.normalize("project type")).isEqualTo("Project Type");
        assertThat(ExtractionCategory.normalize("deliverables")).isEqualTo("Deliverables");
        assertThat(ExtractionCategory.normalize("features")).isEqualTo("Features");
        assertThat(ExtractionCategory.normalize("dates/deadlines")).isEqualTo("Dates & Deadlines");
        assertThat(ExtractionCategory.normalize("responsibilities")).isEqualTo("Responsibilities");
        assertThat(ExtractionCategory.normalize("constraints")).isEqualTo("Constraints");
        assertThat(ExtractionCategory.normalize("content requirements")).isEqualTo("Content Requirements");
        assertThat(ExtractionCategory.normalize("acceptance criteria")).isEqualTo("Acceptance Criteria");
    }

    @Test
    void rejectsBlankRequestOrNullProviderOutput() {
        assertThatThrownBy(() -> serviceWithMock.analyze(null))
                .isInstanceOf(AiProviderException.class);

        BriefAnalysisService emptyProviderService = new BriefAnalysisService(req -> null);
        assertThatThrownBy(() -> emptyProviderService.analyze(new AnalyzeRequest("Valid client request payload.")))
                .isInstanceOf(AiProviderException.class)
                .hasMessageContaining("empty brief analysis response");
    }
}
