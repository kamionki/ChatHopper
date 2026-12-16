package dev.kamionki.chathopper.core;

import dev.kamionki.chathopper.config.KeywordFinder;
import dev.kamionki.chathopper.config.RouteMode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KeywordMatcherTest {

    @Test
    void caseInsensitiveSubstringMatchFindsExactSpan() {
        KeywordFinder eggFinder = KeywordFinder.simple(
                "eggs", "Egg Alerts", List.of("egg"), "alerts", RouteMode.MOVE
        );
        KeywordMatcher matcher = new KeywordMatcher();
        matcher.rebuild(List.of(eggFinder));

        KeywordMatcher.MatchResult result = matcher.match("Selling 1 EGG now!");

        assertTrue(result.hasMatches());
        assertEquals(1, result.spans().size());
        assertEquals(10, result.spans().getFirst().start());
        assertEquals(13, result.spans().getFirst().end());
    }

    @Test
    void invalidRegexIsCapturedWithoutCrashing() {
        KeywordFinder brokenRegex = new KeywordFinder(
                "bad", "Broken", true, List.of("[unclosed"), "alerts", RouteMode.MOVE,
                false, false, true, 0xFFD700, null, "", 1.0f, 1.0f, 1000
        );
        KeywordMatcher matcher = new KeywordMatcher();
        matcher.rebuild(List.of(brokenRegex));

        assertFalse(matcher.match("anything").hasMatches());
        assertTrue(matcher.getValidationErrors().containsKey("bad"));
    }

    @Test
    void wholeWordIgnoresPartialWords() {
        KeywordFinder wholeWordEgg = new KeywordFinder(
                "eggs", "Egg Alerts", true, List.of("egg"), "alerts", RouteMode.MOVE,
                true, false, false, 0xFFD700, null, "", 1.0f, 1.0f, 1000
        );
        KeywordMatcher matcher = new KeywordMatcher();
        matcher.rebuild(List.of(wholeWordEgg));

        assertTrue(matcher.match("Buying 1 egg!").hasMatches());
        assertFalse(matcher.match("Buying 1 eggplant!").hasMatches());


        // YOUR CODE HERE:
        // 1. Assert that matcher.match("Buying 1 egg!").hasMatches() is true
        // 2. Assert that matcher.match("Buying 1 eggplant!").hasMatches() is false
    }

    @Test
    void caseSensitiveRespectsLetterCasing() {
        KeywordFinder exactCase = new KeywordFinder(
                "vip", "VIP", true, List.of("EGG"), "alerts", RouteMode.MOVE,
                false, true, false, 0xFFD700, null, "", 1.0f, 1.0f, 1000
        );
        KeywordMatcher matcher = new KeywordMatcher();
        matcher.rebuild(List.of(exactCase));

        assertTrue(matcher.match("Selling EGG").hasMatches());
        assertFalse(matcher.match("Selling egg").hasMatches());
    }
}