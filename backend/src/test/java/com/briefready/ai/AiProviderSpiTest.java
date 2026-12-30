package com.briefready.ai;

import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiProviderSpiTest {

    @Test
    void aiProviderAcceptsAnalyzeRequestAndReturnsBriefAnalysisResponse() {
        AiProvider provider = request -> new BriefAnalysisResponse(
                request.originalRequest(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                new DraftBrief("Sample Brief", "Overview", List.of(), List.of(), null, List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(
                        ReadinessStatus.READY,
                        ReadinessStatus.MISSING,
                        ReadinessStatus.MISSING,
                        ReadinessStatus.MISSING,
                        ReadinessStatus.MISSING,
                        ReadinessStatus.MISSING
                )
        );

        AnalyzeRequest request = new AnalyzeRequest("Build an internal analytics portal in 3 weeks.");
        BriefAnalysisResponse response = provider.analyze(request);

        assertThat(response.originalRequest()).isEqualTo(request.originalRequest());
        assertThat(response.draftBrief().title()).isEqualTo("Sample Brief");
        assertThat(response.readinessAssessment().scope()).isEqualTo(ReadinessStatus.READY);
    }

    @Test
    void aiProviderExceptionCapturesMessageCauseAndRetryableFlag() {
        IllegalStateException rootCause = new IllegalStateException("upstream timeout");
        AiProviderException retryableEx = new AiProviderException("Provider timed out", true, rootCause);

        assertThat(retryableEx.getMessage()).isEqualTo("Provider timed out");
        assertThat(retryableEx.isRetryable()).isTrue();
        assertThat(retryableEx.getCause()).isSameAs(rootCause);

        AiProvider failingProvider = request -> {
            throw new AiProviderException("Invalid response payload");
        };

        assertThatThrownBy(() -> failingProvider.analyze(new AnalyzeRequest("Valid client request text.")))
                .isInstanceOf(AiProviderException.class)
                .hasMessage("Invalid response payload")
                .extracting(ex -> ((AiProviderException) ex).isRetryable())
                .isEqualTo(false);
    }
}
