package com.briefready.analysis;

import java.util.Locale;
import java.util.Map;

/**
 * Canonical requirement extraction categories supported by BriefReady.
 */
public enum ExtractionCategory {
    PROJECT_TYPE("Project Type"),
    DELIVERABLES("Deliverables"),
    FEATURES("Features"),
    DATES_DEADLINES("Dates & Deadlines"),
    RESPONSIBILITIES("Responsibilities"),
    CONSTRAINTS("Constraints"),
    CONTENT_REQUIREMENTS("Content Requirements"),
    ACCEPTANCE_CRITERIA("Acceptance Criteria");

    private static final Map<String, ExtractionCategory> ALIASES = Map.ofEntries(
            Map.entry("project type", PROJECT_TYPE),
            Map.entry("project_type", PROJECT_TYPE),
            Map.entry("type", PROJECT_TYPE),
            Map.entry("application type", PROJECT_TYPE),
            Map.entry("project overview", PROJECT_TYPE),
            Map.entry("deliverable", DELIVERABLES),
            Map.entry("deliverables", DELIVERABLES),
            Map.entry("core deliverables", DELIVERABLES),
            Map.entry("key deliverables", DELIVERABLES),
            Map.entry("project deliverables", DELIVERABLES),
            Map.entry("mvp deliverables", DELIVERABLES),
            Map.entry("artifact", DELIVERABLES),
            Map.entry("artifacts", DELIVERABLES),
            Map.entry("output", DELIVERABLES),
            Map.entry("outputs", DELIVERABLES),
            Map.entry("feature", FEATURES),
            Map.entry("features", FEATURES),
            Map.entry("core features", FEATURES),
            Map.entry("functional requirements", FEATURES),
            Map.entry("core scope", FEATURES),
            Map.entry("core functionality", FEATURES),
            Map.entry("scope", FEATURES),
            Map.entry("date", DATES_DEADLINES),
            Map.entry("dates", DATES_DEADLINES),
            Map.entry("deadline", DATES_DEADLINES),
            Map.entry("deadlines", DATES_DEADLINES),
            Map.entry("dates/deadlines", DATES_DEADLINES),
            Map.entry("dates & deadlines", DATES_DEADLINES),
            Map.entry("dates and deadlines", DATES_DEADLINES),
            Map.entry("timeline", DATES_DEADLINES),
            Map.entry("target timeline", DATES_DEADLINES),
            Map.entry("delivery timeline", DATES_DEADLINES),
            Map.entry("timeline & milestones", DATES_DEADLINES),
            Map.entry("milestones", DATES_DEADLINES),
            Map.entry("launch date", DATES_DEADLINES),
            Map.entry("schedule", DATES_DEADLINES),
            Map.entry("responsibility", RESPONSIBILITIES),
            Map.entry("responsibilities", RESPONSIBILITIES),
            Map.entry("ownership", RESPONSIBILITIES),
            Map.entry("ownership & roles", RESPONSIBILITIES),
            Map.entry("roles", RESPONSIBILITIES),
            Map.entry("constraint", CONSTRAINTS),
            Map.entry("constraints", CONSTRAINTS),
            Map.entry("technical constraints", CONSTRAINTS),
            Map.entry("hosting & budget", CONSTRAINTS),
            Map.entry("budget", CONSTRAINTS),
            Map.entry("content", CONTENT_REQUIREMENTS),
            Map.entry("content requirement", CONTENT_REQUIREMENTS),
            Map.entry("content requirements", CONTENT_REQUIREMENTS),
            Map.entry("content & copy", CONTENT_REQUIREMENTS),
            Map.entry("copy", CONTENT_REQUIREMENTS),
            Map.entry("acceptance", ACCEPTANCE_CRITERIA),
            Map.entry("acceptance criterion", ACCEPTANCE_CRITERIA),
            Map.entry("acceptance criteria", ACCEPTANCE_CRITERIA),
            Map.entry("sign-off criteria", ACCEPTANCE_CRITERIA),
            Map.entry("success criteria", ACCEPTANCE_CRITERIA),
            Map.entry("uat criteria", ACCEPTANCE_CRITERIA),
            Map.entry("definition of done", ACCEPTANCE_CRITERIA)
    );

    private final String label;

    ExtractionCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /**
     * Normalizes provider-supplied category strings to canonical BriefReady labels when recognized.
     */
    public static String normalize(String rawCategory) {
        if (rawCategory == null || rawCategory.isBlank()) {
            return FEATURES.label;
        }
        String key = rawCategory.trim().toLowerCase(Locale.ROOT).replace('_', ' ').replaceAll("\\s+", " ");
        ExtractionCategory matched = ALIASES.get(key);
        if (matched != null) {
            return matched.label;
        }
        if ("design details".equals(key) || "design".equals(key)) {
            return "Design Details";
        }
        if ("performance".equals(key) || "performance requirements".equals(key) || "performance targets".equals(key)) {
            return "Performance";
        }
        if (containsAny(key, "acceptance", "sign-off", "sign off", "definition of done", "uat")) {
            return ACCEPTANCE_CRITERIA.label;
        }
        if (containsAny(key, "deliverable", "artifact", "output")) {
            return DELIVERABLES.label;
        }
        if (containsAny(key, "deadline", "timeline", "milestone", "schedule", "launch date")) {
            return DATES_DEADLINES.label;
        }
        if (containsAny(key, "responsibilit", "ownership")) {
            return RESPONSIBILITIES.label;
        }
        if (containsAny(key, "constraint", "budget", "hosting", "compliance")) {
            return CONSTRAINTS.label;
        }
        if (containsAny(key, "content", "copy")) {
            return CONTENT_REQUIREMENTS.label;
        }
        if (containsAny(key, "project type", "application type")) {
            return PROJECT_TYPE.label;
        }
        if (containsAny(key, "feature", "capabilit", "functional", "scope")) {
            return FEATURES.label;
        }
        return rawCategory.trim();
    }

    private static boolean containsAny(String value, String... needles) {
        for (String needle : needles) {
            if (value.contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
