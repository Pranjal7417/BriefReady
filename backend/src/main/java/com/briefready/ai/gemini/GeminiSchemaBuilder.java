package com.briefready.ai.gemini;

import java.util.List;
import java.util.Map;

/**
 * Builds the OpenAPI-subset JSON schema passed in Gemini {@code generationConfig.responseSchema}
 * so responses conform to {@link com.briefready.api.brief.dto.BriefAnalysisResponse}.
 */
final class GeminiSchemaBuilder {

    private GeminiSchemaBuilder() {
    }

    static Map<String, Object> briefAnalysisSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of(
                        "originalRequest",
                        "confirmedRequirements",
                        "unclearRequirements",
                        "missingDecisions",
                        "evidence",
                        "deliverables",
                        "clarificationQuestions",
                        "draftBrief",
                        "contradictions",
                        "readinessAssessment"
                ),
                "properties", Map.of(
                        "originalRequest", stringSchema(),
                        "confirmedRequirements", arrayOf(requirementSchema()),
                        "unclearRequirements", arrayOf(requirementSchema()),
                        "missingDecisions", arrayOf(requirementSchema()),
                        "evidence", arrayOf(evidenceItemSchema()),
                        "deliverables", arrayOf(deliverableSchema()),
                        "clarificationQuestions", arrayOf(clarificationQuestionSchema()),
                        "draftBrief", draftBriefSchema(),
                        "contradictions", arrayOf(contradictionSchema()),
                        "readinessAssessment", readinessAssessmentSchema()
                )
        );
    }

    private static Map<String, Object> requirementSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of("id", "category", "description", "classification", "explanation"),
                "properties", Map.of(
                        "id", stringSchema(),
                        "category", stringSchema(),
                        "description", stringSchema(),
                        "classification", enumSchema(List.of("CONFIRMED", "UNCLEAR", "MISSING")),
                        "evidence", nullableStringSchema(),
                        "explanation", stringSchema()
                )
        );
    }

    private static Map<String, Object> evidenceItemSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of("id", "quote", "verified", "relatedRequirementIds"),
                "properties", Map.of(
                        "id", stringSchema(),
                        "quote", stringSchema(),
                        "verified", Map.of("type", "BOOLEAN"),
                        "startOffset", Map.of("type", "INTEGER", "nullable", true),
                        "endOffset", Map.of("type", "INTEGER", "nullable", true),
                        "relatedRequirementIds", arrayOf(stringSchema())
                )
        );
    }

    private static Map<String, Object> deliverableSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of("id", "description", "confirmed", "userAdded"),
                "properties", Map.of(
                        "id", stringSchema(),
                        "description", stringSchema(),
                        "source", nullableStringSchema(),
                        "confirmed", Map.of("type", "BOOLEAN"),
                        "userAdded", Map.of("type", "BOOLEAN")
                )
        );
    }

    private static Map<String, Object> clarificationQuestionSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of("id", "question", "priority", "reason"),
                "properties", Map.of(
                        "id", stringSchema(),
                        "question", stringSchema(),
                        "priority", enumSchema(List.of("HIGH", "MEDIUM", "LOW")),
                        "reason", stringSchema()
                )
        );
    }

    private static Map<String, Object> draftBriefSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of(
                        "title",
                        "overview",
                        "inScope",
                        "outOfScope",
                        "constraints",
                        "acceptanceCriteria"
                ),
                "properties", Map.of(
                        "title", stringSchema(),
                        "overview", stringSchema(),
                        "inScope", arrayOf(stringSchema()),
                        "outOfScope", arrayOf(stringSchema()),
                        "timeline", nullableStringSchema(),
                        "constraints", arrayOf(stringSchema()),
                        "acceptanceCriteria", arrayOf(stringSchema())
                )
        );
    }

    private static Map<String, Object> contradictionSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of("id", "description", "conflictingStatements", "impact"),
                "properties", Map.of(
                        "id", stringSchema(),
                        "description", stringSchema(),
                        "conflictingStatements", arrayOf(stringSchema()),
                        "impact", stringSchema()
                )
        );
    }

    private static Map<String, Object> readinessAssessmentSchema() {
        Map<String, Object> readinessStatus = enumSchema(List.of("READY", "NEEDS_CLARIFICATION", "MISSING"));
        return Map.of(
                "type", "OBJECT",
                "required", List.of(
                        "scope",
                        "deliverables",
                        "timeline",
                        "responsibilities",
                        "constraints",
                        "acceptanceCriteria"
                ),
                "properties", Map.of(
                        "scope", readinessStatus,
                        "deliverables", readinessStatus,
                        "timeline", readinessStatus,
                        "responsibilities", readinessStatus,
                        "constraints", readinessStatus,
                        "acceptanceCriteria", readinessStatus
                )
        );
    }

    static Map<String, Object> questionnaireSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of("id", "title", "questions"),
                "properties", Map.of(
                        "id", stringSchema(),
                        "title", stringSchema(),
                        "questions", arrayOf(questionnaireQuestionSchema())
                )
        );
    }

    private static Map<String, Object> questionnaireQuestionSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of(
                        "id",
                        "question",
                        "reason",
                        "priority",
                        "dimension",
                        "inputType",
                        "options",
                        "relatedRequirementIds",
                        "allowCustomAnswer",
                        "allowNotSure",
                        "allowSkip"
                ),
                "properties", Map.ofEntries(
                        Map.entry("id", stringSchema()),
                        Map.entry("question", stringSchema()),
                        Map.entry("reason", stringSchema()),
                        Map.entry("priority", enumSchema(List.of("HIGH", "MEDIUM", "LOW"))),
                        Map.entry("dimension", stringSchema()),
                        Map.entry("inputType", enumSchema(List.of("SINGLE_CHOICE", "MULTIPLE_CHOICE", "TEXT", "NUMBER", "DATE"))),
                        Map.entry("options", arrayOf(questionOptionSchema())),
                        Map.entry("relatedRequirementIds", arrayOf(stringSchema())),
                        Map.entry("allowCustomAnswer", Map.of("type", "BOOLEAN")),
                        Map.entry("allowNotSure", Map.of("type", "BOOLEAN")),
                        Map.entry("allowSkip", Map.of("type", "BOOLEAN")),
                        Map.entry("placeholder", nullableStringSchema()),
                        Map.entry("unit", nullableStringSchema())
                )
        );
    }

    private static Map<String, Object> questionOptionSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of("id", "label"),
                "properties", Map.of(
                        "id", stringSchema(),
                        "label", stringSchema(),
                        "description", nullableStringSchema()
                )
        );
    }

    static Map<String, Object> techGuidanceSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of(
                        "advisoryDisclaimer",
                        "architectureOverview",
                        "recommendations",
                        "unnecessaryTechnologiesAvoided",
                        "unresolvedBriefBlockers"
                ),
                "properties", Map.of(
                        "advisoryDisclaimer", stringSchema(),
                        "architectureOverview", stringSchema(),
                        "recommendations", arrayOf(categoryRecommendationSchema()),
                        "unnecessaryTechnologiesAvoided", arrayOf(stringSchema()),
                        "unresolvedBriefBlockers", arrayOf(stringSchema())
                )
        );
    }

    private static Map<String, Object> categoryRecommendationSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of(
                        "category",
                        "recommendedChoice",
                        "rationale",
                        "alternatives",
                        "avoidedTechnologies",
                        "groundedBriefReferences"
                ),
                "properties", Map.of(
                        "category", enumSchema(List.of("FRONTEND", "BACKEND", "DATABASE", "SECURITY", "TESTING", "DEPLOYMENT")),
                        "recommendedChoice", stringSchema(),
                        "rationale", stringSchema(),
                        "alternatives", arrayOf(technologyAlternativeSchema()),
                        "avoidedTechnologies", arrayOf(stringSchema()),
                        "groundedBriefReferences", arrayOf(stringSchema())
                )
        );
    }

    private static Map<String, Object> technologyAlternativeSchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of("name", "whenToChoose"),
                "properties", Map.of(
                        "name", stringSchema(),
                        "whenToChoose", stringSchema()
                )
        );
    }

    private static Map<String, Object> stringSchema() {
        return Map.of("type", "STRING");
    }

    private static Map<String, Object> nullableStringSchema() {
        return Map.of("type", "STRING", "nullable", true);
    }

    private static Map<String, Object> enumSchema(List<String> values) {
        return Map.of("type", "STRING", "enum", values);
    }

    private static Map<String, Object> arrayOf(Map<String, Object> itemSchema) {
        return Map.of("type", "ARRAY", "items", itemSchema);
    }
}
