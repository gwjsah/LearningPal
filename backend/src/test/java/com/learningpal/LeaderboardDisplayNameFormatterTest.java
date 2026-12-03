package com.learningpal;

import com.learningpal.service.LeaderboardDisplayNameFormatter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("LeaderboardDisplayNameFormatter Unit Tests")
class LeaderboardDisplayNameFormatterTest {

    @Test
    void formatsStandardTwoWordName() {
        assertEquals("Maria S.", LeaderboardDisplayNameFormatter.formatShortName("Maria Santos"));
    }

    @Test
    void ignoresSurnameParticles() {
        assertEquals("Juan C.", LeaderboardDisplayNameFormatter.formatShortName("Juan dela Cruz"));
        assertEquals("Juan C.", LeaderboardDisplayNameFormatter.formatShortName("Juan de la Cruz"));
        assertEquals("Jose S.", LeaderboardDisplayNameFormatter.formatShortName("Jose de los Santos"));
        assertEquals("Ludwig B.", LeaderboardDisplayNameFormatter.formatShortName("Ludwig van Beethoven"));
    }

    @Test
    void ignoresTrailingSuffixes() {
        assertEquals("Ana R.", LeaderboardDisplayNameFormatter.formatShortName("Ana Reyes Jr."));
        assertEquals("Carlos M.", LeaderboardDisplayNameFormatter.formatShortName("Carlos Mendoza III"));
        assertEquals("Elena V.", LeaderboardDisplayNameFormatter.formatShortName("Elena Vega, Sr."));
    }

    @Test
    void handlesSingleWordName() {
        assertEquals("Cher", LeaderboardDisplayNameFormatter.formatShortName("Cher"));
    }

    @Test
    void collapsesExtraWhitespace() {
        assertEquals("Maria S.", LeaderboardDisplayNameFormatter.formatShortName("   Maria    Santos   "));
    }

    @Test
    void normalizesLowercaseInput() {
        assertEquals("Maria S.", LeaderboardDisplayNameFormatter.formatShortName("maria santos"));
    }

    @Test
    void handlesNonAsciiLetters() {
        assertEquals("José G.", LeaderboardDisplayNameFormatter.formatShortName("josé garcía"));
        assertEquals("Özgür Ç.", LeaderboardDisplayNameFormatter.formatShortName("özgür çelik"));
    }

    @Test
    void handlesBlankAndNullNames() {
        assertEquals("Student", LeaderboardDisplayNameFormatter.formatShortName(null));
        assertEquals("Student", LeaderboardDisplayNameFormatter.formatShortName(""));
        assertEquals("Student", LeaderboardDisplayNameFormatter.formatShortName("   \t  "));
    }
}
