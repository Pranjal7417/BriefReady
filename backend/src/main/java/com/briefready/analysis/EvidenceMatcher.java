package com.briefready.analysis;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic text-matching and negation-aware utilities for verifying evidence quotes
 * against {@code originalRequest} and locating exact character span offsets for highlighting.
 */
final class EvidenceMatcher {

    private static final int MIN_EVIDENCE_LENGTH = 3;
    private static final int NEGATION_LOOKBACK_CHARS = 50;
    private static final int NEGATION_LOOKAHEAD_CHARS = 40;

    private static final Pattern CLAUSE_BOUNDARY = Pattern.compile(
            "(?:[.,;!?\\n]|\\b(?:but|though|although|however|yet|while|whereas)\\b)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern NEGATION_CUE = Pattern.compile(
            "\\b(?:no|not|never|zero|without|exclude|excludes|excluded|excluding|avoid|avoids|avoiding"
                    + "|prohibit|prohibited|disallow|disallowed|neither|nor|out\\s+of\\s+scope"
                    + "|do\\s+not|does\\s+not|did\\s+not|will\\s+not|cannot|can't|don't|doesn't|didn't|won't|shouldn't|mustn't)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern TRAILING_NEGATION_CUE = Pattern.compile(
            "\\A\\s*(?:are|is|will\\s+be|must\\s+be|should\\s+be)?\\s*"
                    + "(?:excluded|out\\s+of\\s+scope|not\\s+included|not\\s+required|not\\s+needed|not\\s+supported|omitted|prohibited|disallowed)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private EvidenceMatcher() {
    }

    static boolean containsEvidence(String originalRequest, String quote) {
        return findSpan(originalRequest, quote).isPresent();
    }

    static boolean containsNormalized(String originalRequest, String quote) {
        return findSpan(originalRequest, quote).isPresent();
    }

    /**
     * Locates {@code quote} inside {@code originalRequest}, returning exact character offsets
     * {@code [startOffset, endOffset)} and the verbatim matched slice from {@code originalRequest}.
     * Enforces minimum quote length and word boundaries on alphanumeric edges to prevent partial-word matches.
     */
    static Optional<TextSpan> findSpan(String originalRequest, String quote) {
        if (originalRequest == null || quote == null || quote.isBlank()) {
            return Optional.empty();
        }

        String trimmed = quote.trim();
        if (trimmed.length() < MIN_EVIDENCE_LENGTH) {
            return Optional.empty();
        }

        int exactIndex = findBoundedExactIndex(originalRequest, trimmed);
        if (exactIndex >= 0) {
            return Optional.of(new TextSpan(exactIndex, exactIndex + trimmed.length(), trimmed));
        }

        String[] tokens = trimmed.split("\\s+");
        if (tokens.length == 0) {
            return Optional.empty();
        }

        StringBuilder regex = new StringBuilder();
        if (Character.isLetterOrDigit(trimmed.charAt(0))) {
            regex.append("\\b");
        }
        for (int i = 0; i < tokens.length; i++) {
            if (i > 0) {
                regex.append("\\s+");
            }
            regex.append(Pattern.quote(tokens[i]));
        }
        if (Character.isLetterOrDigit(trimmed.charAt(trimmed.length() - 1))) {
            regex.append("\\b");
        }

        Pattern pattern = Pattern.compile(regex.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        Matcher matcher = pattern.matcher(originalRequest);
        if (matcher.find()) {
            int start = matcher.start();
            int end = matcher.end();
            return Optional.of(new TextSpan(start, end, originalRequest.substring(start, end)));
        }

        return Optional.empty();
    }

    /**
     * Checks whether a matched span in {@code originalRequest} is negated in its local clause
     * while the claimed {@code description} states a positive requirement (or vice versa).
     */
    static boolean isPolarityCompatible(String originalRequest, TextSpan span, String claimDescription) {
        if (originalRequest == null || span == null || claimDescription == null || claimDescription.isBlank()) {
            return true;
        }
        boolean sourceNegated = isNegatedInSource(originalRequest, span);
        boolean claimNegated = hasNegativePolarity(claimDescription);
        if (sourceNegated && !claimNegated) {
            return false;
        }
        return true;
    }

    static boolean isNegatedInSource(String originalRequest, TextSpan span) {
        if (NEGATION_CUE.matcher(span.matchedSlice()).find()) {
            return true;
        }
        int windowStart = Math.max(0, span.startOffset() - NEGATION_LOOKBACK_CHARS);
        String prefix = originalRequest.substring(windowStart, span.startOffset());

        Matcher boundaryMatcher = CLAUSE_BOUNDARY.matcher(prefix);
        int lastBoundaryEnd = 0;
        while (boundaryMatcher.find()) {
            lastBoundaryEnd = boundaryMatcher.end();
        }
        String sameClausePrefix = prefix.substring(lastBoundaryEnd);
        if (NEGATION_CUE.matcher(sameClausePrefix).find()) {
            return true;
        }

        int windowEnd = Math.min(originalRequest.length(), span.endOffset() + NEGATION_LOOKAHEAD_CHARS);
        String suffix = originalRequest.substring(span.endOffset(), windowEnd);
        Matcher suffixBoundary = CLAUSE_BOUNDARY.matcher(suffix);
        String sameClauseSuffix = suffixBoundary.find() ? suffix.substring(0, suffixBoundary.start()) : suffix;
        return TRAILING_NEGATION_CUE.matcher(sameClauseSuffix).find();
    }

    static boolean hasNegativePolarity(String text) {
        return text != null && NEGATION_CUE.matcher(text).find();
    }

    static String normalizeText(String input) {
        if (input == null) {
            return "";
        }
        return collapseWhitespace(input).toLowerCase(Locale.ROOT);
    }

    private static int findBoundedExactIndex(String source, String quote) {
        boolean checkStart = Character.isLetterOrDigit(quote.charAt(0));
        boolean checkEnd = Character.isLetterOrDigit(quote.charAt(quote.length() - 1));

        int fromIndex = 0;
        while (fromIndex <= source.length() - quote.length()) {
            int idx = source.indexOf(quote, fromIndex);
            if (idx < 0) {
                return -1;
            }
            boolean startOk = !checkStart || idx == 0 || !Character.isLetterOrDigit(source.charAt(idx - 1));
            int endIdx = idx + quote.length();
            boolean endOk = !checkEnd || endIdx == source.length() || !Character.isLetterOrDigit(source.charAt(endIdx));
            if (startOk && endOk) {
                return idx;
            }
            fromIndex = idx + 1;
        }
        return -1;
    }

    private static String collapseWhitespace(String input) {
        return input.trim().replaceAll("\\s+", " ");
    }

    record TextSpan(int startOffset, int endOffset, String matchedSlice) {
    }
}
