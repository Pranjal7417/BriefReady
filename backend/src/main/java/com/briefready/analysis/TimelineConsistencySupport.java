package com.briefready.analysis;

import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.Requirement;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Enforces timeline consistency across brief analysis, developer preferences, compatibility validation,
 * blueprints, and generated coding prompts using confirmed client duration as the source of truth.
 */
public final class TimelineConsistencySupport {

    public static final String TIMELINE_CONFLICT_SOURCE_ID = "TIMELINE-CONFLICT";
    public static final String TIMELINE_CONFLICT_ISSUE_CODE = "TIMELINE_PREFERENCE_CONFLICT";

    private static final int DEFAULT_PLACEHOLDER_DAYS = 30;
    private static final int MAX_TIMELINE_DAYS = 1825;

    private static final Pattern DURATION_PATTERN = Pattern.compile(
            "\\b(\\d{1,4})\\s*(?:-|\\s)\\s*(?:(?:calendar|business|working)\\s+)?(days?|weeks?|months?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern FIXED_DEADLINE_PATTERN = Pattern.compile(
            "\\b(?:fixed\\s+deadline|hard\\s+deadline|strict\\s+deadline|firm\\s+deadline|non-negotiable"
                    + "|no\\s+later\\s+than|must\\s+(?:launch|deliver|ship)\\s+by)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private TimelineConsistencySupport() {
    }

    public record ConfirmedClientTimeline(
            int durationDays,
            String sourceLabel,
            boolean fixedDeadline
    ) {
    }

    public record TimelineResolution(
            DeveloperPreferences effectivePreferences,
            Optional<ConfirmedClientTimeline> confirmedClientTimeline,
            boolean conflictingUserSelection,
            Integer userSelectedDays,
            String conflictMessage,
            String approvalRequirementNote
    ) {
        public int effectiveDurationDays() {
            return effectivePreferences.developmentTimeline().durationDays();
        }
    }

    /**
     * Resolves effective {@link DeveloperPreferences} by treating any confirmed client duration as the
     * source of truth, automatically overriding unmodified 30-day defaults, and flagging explicit
     * user selections that diverge from the confirmed client schedule for explicit approval.
     */
    public static TimelineResolution resolve(BriefAnalysisResponse brief, DeveloperPreferences prefs) {
        if (prefs == null) {
            throw new IllegalArgumentException("DeveloperPreferences must not be null");
        }

        Optional<ConfirmedClientTimeline> confirmedOpt = extractConfirmedClientTimeline(brief);
        DevelopmentTimeline userTimeline = prefs.developmentTimeline();

        if (confirmedOpt.isEmpty()) {
            return new TimelineResolution(prefs, Optional.empty(), false, null, null, null);
        }

        ConfirmedClientTimeline confirmed = confirmedOpt.get();
        int confirmedDays = confirmed.durationDays();
        Integer briefEditedDays = extractConfirmedDraftBriefDurationDays(brief);
        boolean briefEditConflict = briefEditedDays != null && briefEditedDays.intValue() != confirmedDays;
        boolean synchronizedFixedDeadline = confirmed.fixedDeadline()
                || (userTimeline != null && userTimeline.fixedDeadline());

        if (userTimeline == null || userTimeline.durationDays() == null || isUnmodifiedDefaultPlaceholder(userTimeline)) {
            DeveloperPreferences syncedPrefs = withTimeline(
                    prefs,
                    new DevelopmentTimeline(
                            confirmedDays,
                            buildConfirmedSummary(confirmedDays),
                            synchronizedFixedDeadline
                    )
            );
            if (briefEditConflict) {
                return new TimelineResolution(
                        syncedPrefs,
                        confirmedOpt,
                        true,
                        briefEditedDays,
                        "Brief timeline (" + briefEditedDays + " days) conflicts with confirmed client duration (" + confirmedDays + " days).",
                        "Explicit client/stakeholder approval required before overriding confirmed " + confirmedDays + "-day client schedule."
                );
            }
            return new TimelineResolution(syncedPrefs, confirmedOpt, false, null, null, null);
        }

        int userDays = userTimeline.durationDays();
        if (userDays == confirmedDays && !briefEditConflict) {
            return new TimelineResolution(prefs, confirmedOpt, false, userDays, null, null);
        }

        Integer conflictingDays = userDays != confirmedDays ? userDays : briefEditedDays;
        String conflictMsg = userDays != confirmedDays
                ? "Developer preference timeline (" + userDays + " days) conflicts with confirmed client duration ("
                        + confirmedDays + " days)."
                : "Brief timeline (" + briefEditedDays + " days) conflicts with confirmed client duration ("
                        + confirmedDays + " days).";
        String approvalNote = "Explicit client/stakeholder approval required before overriding confirmed "
                + confirmedDays + "-day client schedule.";

        DeveloperPreferences authoritativePrefs = withTimeline(
                prefs,
                new DevelopmentTimeline(
                        confirmedDays,
                        buildConfirmedSummary(confirmedDays),
                        synchronizedFixedDeadline
                )
        );

        return new TimelineResolution(
                authoritativePrefs,
                confirmedOpt,
                true,
                conflictingDays,
                conflictMsg,
                approvalNote
        );
    }

    /**
     * Extracts confirmed client duration in days from confirmed {@code Dates & Deadlines} requirements,
     * falling back to the confirmed portion of {@code draftBrief.timeline} when present.
     */
    public static Optional<ConfirmedClientTimeline> extractConfirmedClientTimeline(BriefAnalysisResponse brief) {
        if (brief == null) {
            return Optional.empty();
        }

        List<Requirement> confirmed = brief.confirmedRequirements() == null ? List.of() : brief.confirmedRequirements();
        for (Requirement req : confirmed) {
            if (req == null || EvidenceMatcher.hasNegativePolarity(req.description())) {
                continue;
            }
            if (!isTimelineCategory(req.category())) {
                continue;
            }
            Integer days = parseDurationDays(req.description());
            if (days == null) {
                days = parseDurationDays(req.evidence());
            }
            if (days != null) {
                String label = hasText(req.description()) ? req.description().trim() : (days + " days");
                boolean fixed = hasFixedDeadlineSignal(req.description()) || hasFixedDeadlineSignal(req.evidence());
                return Optional.of(new ConfirmedClientTimeline(days, label, fixed));
            }
        }

        if (brief.draftBrief() != null && hasText(brief.draftBrief().timeline())) {
            String confirmedPrefix = stripToBeConfirmedSuffix(brief.draftBrief().timeline());
            Integer days = parseDurationDays(confirmedPrefix);
            if (days != null) {
                return Optional.of(new ConfirmedClientTimeline(
                        days,
                        confirmedPrefix,
                        hasFixedDeadlineSignal(confirmedPrefix)
                ));
            }
        }

        return Optional.empty();
    }

    private static Integer extractConfirmedDraftBriefDurationDays(BriefAnalysisResponse brief) {
        if (brief == null || brief.draftBrief() == null || !hasText(brief.draftBrief().timeline())) {
            return null;
        }
        String confirmedPrefix = stripToBeConfirmedSuffix(brief.draftBrief().timeline());
        return parseDurationDays(confirmedPrefix);
    }

    public static boolean isUnmodifiedDefaultPlaceholder(DevelopmentTimeline timeline) {
        if (timeline == null || timeline.durationDays() == null) {
            return true;
        }
        if (timeline.durationDays() != DEFAULT_PLACEHOLDER_DAYS || timeline.fixedDeadline()) {
            return false;
        }
        String normSummary = timeline.summary() == null
                ? ""
                : timeline.summary().trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        return normSummary.isEmpty()
                || normSummary.equals("30 days target")
                || normSummary.equals("30-day target")
                || normSummary.equals("default 30 days")
                || normSummary.equals("30 days (default)");
    }

    static Integer parseDurationDays(String text) {
        if (!hasText(text)) {
            return null;
        }
        Matcher matcher = DURATION_PATTERN.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        try {
            int rawValue = Integer.parseInt(matcher.group(1));
            if (rawValue <= 0) {
                return null;
            }
            String unit = matcher.group(2).toLowerCase(Locale.ROOT);
            int days;
            if (unit.startsWith("week")) {
                days = rawValue * 7;
            } else if (unit.startsWith("month")) {
                days = rawValue * 30;
            } else {
                days = rawValue;
            }
            return Math.max(1, Math.min(MAX_TIMELINE_DAYS, days));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String stripToBeConfirmedSuffix(String rawTimeline) {
        String trimmed = rawTimeline.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("to be confirmed")) {
            return "";
        }
        int parenIdx = lower.indexOf("(to be confirmed");
        if (parenIdx >= 0) {
            return trimmed.substring(0, parenIdx).trim();
        }
        int bracketIdx = lower.indexOf("to be confirmed:");
        if (bracketIdx >= 0) {
            return trimmed.substring(0, bracketIdx).trim();
        }
        return trimmed;
    }

    private static boolean isTimelineCategory(String category) {
        if (!hasText(category)) {
            return false;
        }
        String normalized = ExtractionCategory.normalize(category);
        return ExtractionCategory.DATES_DEADLINES.label().equalsIgnoreCase(normalized)
                || "Timeline".equalsIgnoreCase(category.trim());
    }

    private static boolean hasFixedDeadlineSignal(String text) {
        return hasText(text) && FIXED_DEADLINE_PATTERN.matcher(text).find();
    }

    private static String buildConfirmedSummary(int days) {
        String label = days + " " + (days == 1 ? "day" : "days") + " (confirmed client duration)";
        return label.length() <= 120 ? label : label.substring(0, 120);
    }

    private static DeveloperPreferences withTimeline(DeveloperPreferences prefs, DevelopmentTimeline timeline) {
        return new DeveloperPreferences(
                prefs.experienceLevel(),
                prefs.preferredLanguages(),
                prefs.budgetTier(),
                prefs.maxBudgetUsd(),
                prefs.projectComplexity(),
                timeline,
                prefs.preferredAiTool(),
                prefs.customAiToolName(),
                prefs.additionalNotes()
        );
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
