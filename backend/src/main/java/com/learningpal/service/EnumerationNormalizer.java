package com.learningpal.service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Deterministic normalization for rule-based ENUMERATION grading.
 * Order: Unicode NFKC -> trim & collapse whitespace -> strip surrounding punctuation -> lowercase.
 * No fuzzy matching.
 */
public final class EnumerationNormalizer {

    private static final Pattern MULTI_WHITESPACE = Pattern.compile("\\s+");

    private EnumerationNormalizer() {
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String nfkc = Normalizer.normalize(raw, Normalizer.Form.NFKC).trim();
        // WHY: Convert typographic minus/en-dash/em-dash before digits to ASCII '-' so numeric answers (e.g. "–3") match "-3".
        String normalizedDashes = nfkc.replaceAll("[\\u2212\\u2013\\u2014](?=\\s*(?:\\d|\\.\\d))", "-");
        String stripped = stripSurroundingPunctuation(normalizedDashes);
        String collapsed = MULTI_WHITESPACE.matcher(stripped.trim()).replaceAll(" ");
        return collapsed.toLowerCase(Locale.ROOT);
    }

    /**
     * Strips decorative edge punctuation (quotes, brackets, trailing sentence marks) while
     * preserving numeric signs (-3, +5), leading decimal points (.5), trailing percent (50%),
     * and C-programming / math operators (*ptr, &x, %d, #include, i--).
     */
    private static String stripSurroundingPunctuation(String s) {
        int start = 0;
        int end = s.length();

        while (start < end) {
            char c = s.charAt(start);
            if (Character.isWhitespace(c)) {
                start++;
                continue;
            }
            if (isDecorativeEdgePunctuation(c)) {
                boolean isNumericSign = (c == '-' || c == '+') && start + 1 < end
                        && (Character.isDigit(s.charAt(start + 1))
                        || (s.charAt(start + 1) == '.' && start + 2 < end && Character.isDigit(s.charAt(start + 2))));
                boolean isLeadingDecimal = c == '.' && start + 1 < end && Character.isDigit(s.charAt(start + 1));
                if (!isNumericSign && !isLeadingDecimal) {
                    start++;
                    continue;
                }
            }
            break;
        }

        while (end > start) {
            char c = s.charAt(end - 1);
            if (Character.isWhitespace(c)) {
                end--;
                continue;
            }
            if (isDecorativeEdgePunctuation(c)) {
                boolean isPercentAfterDigit = c == '%' && end - 2 >= start && Character.isDigit(s.charAt(end - 2));
                if (!isPercentAfterDigit) {
                    end--;
                    continue;
                }
            }
            break;
        }

        return s.substring(start, end);
    }

    private static boolean isDecorativeEdgePunctuation(char c) {
        // Keep programming and mathematical operators intact at token boundaries
        return switch (c) {
            case '.', ',', ';', ':', '!', '?',
                 '"', '\'', '`',
                 '\u2018', '\u2019', '\u201C', '\u201D',
                 '(', ')', '[', ']', '{', '}' -> true;
            default -> false;
        };
    }

    public static boolean matchesAny(String studentText, List<String> acceptedVariants) {
        if (acceptedVariants == null || acceptedVariants.isEmpty()) {
            return false;
        }
        String normalizedStudent = normalize(studentText);
        if (normalizedStudent.isEmpty()) {
            return false;
        }
        for (String variant : acceptedVariants) {
            String normalizedVariant = normalize(variant);
            if (!normalizedVariant.isEmpty() && normalizedStudent.equals(normalizedVariant)) {
                return true;
            }
        }
        return false;
    }
}
