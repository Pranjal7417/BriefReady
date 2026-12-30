package com.briefready.ai;

import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.RequirementClassification;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MockAiProviderTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private final MockAiProvider provider = new MockAiProvider();
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(MockAiProvider.class);

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDownValidator() {
        validatorFactory.close();
    }

    @Test
    void returnsDeterministicValidBriefAnalysisWithAllRequiredSections() {
        AnalyzeRequest request = new AnalyzeRequest(
                "Build a client portal with role-based access and weekly invoice reporting."
        );

        BriefAnalysisResponse first = provider.analyze(request);
        BriefAnalysisResponse second = provider.analyze(request);

        assertThat(first).isEqualTo(second);
        assertThat(validator.validate(first)).isEmpty();

        assertThat(first.originalRequest()).isEqualTo(request.originalRequest());
        assertThat(first.confirmedRequirements())
                .hasSize(1)
                .allSatisfy(req -> assertThat(req.classification()).isEqualTo(RequirementClassification.CONFIRMED));
        assertThat(first.unclearRequirements())
                .hasSize(1)
                .allSatisfy(req -> assertThat(req.classification()).isEqualTo(RequirementClassification.UNCLEAR));
        assertThat(first.missingDecisions())
                .hasSize(1)
                .allSatisfy(req -> assertThat(req.classification()).isEqualTo(RequirementClassification.MISSING));

        assertThat(first.evidence()).hasSize(1);
        assertThat(first.evidence().get(0).verified()).isTrue();
        assertThat(first.originalRequest()).contains(first.evidence().get(0).quote());

        assertThat(first.deliverables()).hasSize(1);
        assertThat(first.deliverables().get(0).confirmed()).isTrue();

        assertThat(first.clarificationQuestions()).hasSize(1);
        assertThat(first.clarificationQuestions().get(0).priority()).isEqualTo(QuestionPriority.HIGH);

        assertThat(first.draftBrief().title()).isNotBlank();
        assertThat(first.readinessAssessment().scope()).isEqualTo(ReadinessStatus.READY);
        assertThat(first.readinessAssessment().acceptanceCriteria()).isEqualTo(ReadinessStatus.MISSING);
    }

    @Test
    void rejectsNullOrBlankRequests() {
        assertThatThrownBy(() -> provider.analyze(null))
                .isInstanceOf(AiProviderException.class);
        assertThatThrownBy(() -> provider.analyze(new AnalyzeRequest("   ")))
                .isInstanceOf(AiProviderException.class);
    }

    @Test
    void registersBeanOnlyForDevAndTestProfiles() {
        contextRunner.withPropertyValues("spring.profiles.active=dev")
                .run(ctx -> assertThat(ctx).hasSingleBean(AiProvider.class));

        contextRunner.withPropertyValues("spring.profiles.active=test")
                .run(ctx -> assertThat(ctx).hasSingleBean(AiProvider.class));

        contextRunner.withPropertyValues("spring.profiles.active=prod")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(AiProvider.class));

        contextRunner.run(ctx -> assertThat(ctx).doesNotHaveBean(AiProvider.class));
    }
}
