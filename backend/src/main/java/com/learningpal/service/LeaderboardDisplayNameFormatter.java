package com.learningpal.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Formats student full names into privacy-preserving "FirstName L." short display names
 * for student-facing leaderboards.
 */
public final class LeaderboardDisplayNameFormatter {

    private static final String FALLBACK_NAME = "Student";

    private static final Set<String> SUFFIXES = Set.of(
            "jr", "sr", "ii", "iii", "iv", "v", "vi"
    );

    private static final Set<String> SURNAME_PARTICLES = Set.of(
            "de", "del", "dela", "delos", "la", "las", "los",
            "van", "von", "da", "di", "du", "le", "der", "den"
    );

    private LeaderboardDisplayNameFormatter() {
    }

    /**
     * Converts a full name into "FirstName L." (e.g. "Juan dela Cruz" -> "Juan C.",
     * "Ana Reyes Jr." -> "Ana R.", "Cher" -> "Cher", blank -> "Student").
     */
    public static String formatShortName(String fullName) {
        if (fullName == null) {
            return FALLBACK_NAME;
        }
        String trimmed = fullName.trim();
        if (trimmed.isEmpty()) {
            return FALLBACK_NAME;
        }

        String[] rawTokens = trimmed.split("\\s+");
        List<String> tokens = new ArrayList<>(rawTokens.length);
        for (String t : rawTokens) {
            if (!t.isEmpty()) {
                tokens.add(t);
            }
        }
        if (tokens.isEmpty()) {
            return FALLBACK_NAME;
        }

        // Strip trailing generational suffixes (Jr., Sr., II, III, IV...) while keeping at least the first word
        while (tokens.size() > 1 && isSuffix(tokens.get(tokens.size() - 1))) {
            tokens.remove(tokens.size() - 1);
        }

        String firstName = capitalizeLeadingLetter(tokens.get(0));
        if (tokens.size() == 1) {
            return firstName;
        }

        // Pick the last meaningful non-particle word after the first name for the surname initial
        for (int i = tokens.size() - 1; i >= 1; i--) {
            String candidate = tokens.get(i);
            if (isParticle(candidate)) {
                continue;
            }
            String initial = extractLeadingLetterUpper(candidate);
            if (initial != null) {
                return firstName + " " + initial + ".";
            }
        }

        return firstName;
    }

    private static boolean isSuffix(String token) {
        String normalized = stripEdgePunctuation(token).toLowerCase(Locale.ROOT);
        return SUFFIXES.contains(normalized);
    }

    private static boolean isParticle(String token) {
        String normalized = stripEdgePunctuation(token).toLowerCase(Locale.ROOT);
        return SURNAME_PARTICLES.contains(normalized);
    }

    private static String stripEdgePunctuation(String token) {
        int start = 0;
        int end = token.length();
        while (start < end && (token.charAt(start) == '.' || token.charAt(start) == ',')) {
            start++;
        }
        while (end > start && (token.charAt(end - 1) == '.' || token.charAt(end - 1) == ',')) {
            end--;
        }
        return token.substring(start, end);
    }

    private static String capitalizeLeadingLetter(String word) {
        if (word.isEmpty()) {
            return word;
        }
        int firstCp = word.codePointAt(0);
        if (!Character.isLowerCase(firstCp)) {
            return word;
        }
        int charCount = Character.charCount(firstCp);
        String upperLead = new String(Character.toChars(Character.toTitleCase(firstCp)));
        return upperLead + word.substring(charCount);
    }

    private static String extractLeadingLetterUpper(String word) {
        for (int i = 0; i < word.length(); ) {
            int cp = word.codePointAt(i);
            if (Character.isLetter(cp)) {
                return new String(Character.toChars(Character.toUpperCase(cp)));
            }
            i += Character.charCount(cp);
        }
        return null;
    }
}
