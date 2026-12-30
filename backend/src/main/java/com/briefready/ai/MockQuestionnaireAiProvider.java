package com.briefready.ai;

import com.briefready.api.brief.dto.Contradiction;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireGenerationRequest;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.Requirement;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Deterministic {@link QuestionnaireAiProvider} active in {@code dev} and {@code test} profiles.
 * Generates project-specific questions solely from {@code UNCLEAR}, {@code MISSING}, and conflict items,
 * plus conditional follow-ups from project type and previous answers while respecting skipped decisions.
 */
@Component
@Profile({"dev", "test"})
public class MockQuestionnaireAiProvider implements QuestionnaireAiProvider {

    @Override
    public Questionnaire generate(QuestionnaireGenerationRequest request) {
        if (request == null || request.originalRequest() == null || request.originalRequest().isBlank()) {
            throw new AiProviderException("QuestionnaireGenerationRequest and originalRequest must not be blank");
        }

        List<QuestionnaireQuestion> questions = new ArrayList<>();
        Set<String> coveredTopics = new LinkedHashSet<>();
        Set<String> coveredTargetIds = new LinkedHashSet<>();
        int index = 1;

        for (Contradiction contradiction : safeList(request.contradictions())) {
            QuestionnaireQuestion candidate = DeterministicQuestionnaireSupport.buildForContradiction(index, contradiction);
            if (!ConditionalFollowUpSupport.isAddressedOrSkipped(candidate, request)) {
                questions.add(candidate);
                coveredTargetIds.addAll(candidate.relatedRequirementIds());
                String topic = ConditionalFollowUpSupport.topicKey(candidate);
                if (!topic.isEmpty()) {
                    coveredTopics.add(topic);
                }
                index++;
            }
        }

        for (Requirement unclear : safeList(request.unclearRequirements())) {
            if (ConditionalFollowUpSupport.isRequirementAddressedOrSkipped(unclear, request.previousAnswers())) {
                continue;
            }
            QuestionnaireQuestion candidate = DeterministicQuestionnaireSupport.buildForGap(index, unclear, true);
            if (!ConditionalFollowUpSupport.isAddressedOrSkipped(candidate, request)) {
                questions.add(candidate);
                coveredTargetIds.addAll(candidate.relatedRequirementIds());
                String topic = ConditionalFollowUpSupport.topicKey(candidate);
                if (!topic.isEmpty()) {
                    coveredTopics.add(topic);
                }
                index++;
            }
        }

        for (Requirement missing : safeList(request.missingDecisions())) {
            if (ConditionalFollowUpSupport.isRequirementAddressedOrSkipped(missing, request.previousAnswers())) {
                continue;
            }
            QuestionnaireQuestion candidate = DeterministicQuestionnaireSupport.buildForGap(index, missing, false);
            if (!ConditionalFollowUpSupport.isAddressedOrSkipped(candidate, request)) {
                questions.add(candidate);
                coveredTargetIds.addAll(candidate.relatedRequirementIds());
                String topic = ConditionalFollowUpSupport.topicKey(candidate);
                if (!topic.isEmpty()) {
                    coveredTopics.add(topic);
                }
                index++;
            }
        }

        String projectType = ConditionalFollowUpSupport.resolveProjectType(request);
        List<QuestionnaireQuestion> conditional = ConditionalFollowUpSupport.buildConditionalFollowUps(
                request,
                projectType,
                coveredTopics,
                coveredTargetIds,
                index
        );
        questions.addAll(conditional);

        return new Questionnaire(
                "QNR-1",
                "Project Clarification Questionnaire",
                List.copyOf(questions)
        );
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }
}
