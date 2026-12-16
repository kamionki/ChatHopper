package dev.kamionki.chathopper.core;

import dev.kamionki.chathopper.config.KeywordFinder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class KeywordMatcher {

    public record MatchResult(List<KeywordFinder> matchedFinders, List<MatchSpan> spans) {
        public static final MatchResult EMPTY = new MatchResult(List.of(), List.of());

        public boolean hasMatches() {
            return !matchedFinders.isEmpty();
        }
    }

    private record CompiledRule(KeywordFinder finder, Pattern pattern) {}

    private List<CompiledRule> compiledRules = List.of();
    private Map<String, String> validationErrors = Map.of();

    public void rebuild(List<KeywordFinder> finders) {
        if (finders == null || finders.isEmpty()) {
            this.compiledRules = List.of();
            this.validationErrors = Map.of();
            return;
        }

        List<CompiledRule> rules = new ArrayList<>();
        Map<String, String> errors = new HashMap<>();

        for (KeywordFinder finder : finders) {
            if (!finder.enabled() || finder.keywords().isEmpty()) {
                continue;
            }
            try {
                Pattern pattern = compileFinder(finder);
                if (pattern != null) {
                    rules.add(new CompiledRule(finder, pattern));
                }
            } catch (PatternSyntaxException e) {
                errors.put(finder.id(), e.getDescription());
            }
        }

        this.compiledRules = List.copyOf(rules);
        this.validationErrors = Collections.unmodifiableMap(errors);
    }

    private static Pattern compileFinder(KeywordFinder finder) {
        List<String> parts = new ArrayList<>();
        for (String rawKeyword : finder.keywords()) {
            if (rawKeyword == null || rawKeyword.isEmpty()) {
                continue;
            }
            // If regex mode is OFF, Pattern.quote escapes special characters like + ? [ ] ( )
            String part = finder.regex() ? rawKeyword : Pattern.quote(rawKeyword);
            parts.add("(?:" + part + ")");
        }

        if (parts.isEmpty()) {
            return null;
        }

        String combined = String.join("|", parts);

        if (finder.wholeWord()) {
            combined = "\\b(?:" + combined + ")\\b";
        }

        int flags;

        if (finder.caseSensitive()) {
            flags = 0;
        } else {
            flags = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
        }

        return Pattern.compile(combined, flags);
    }

    public MatchResult match(String plainText) {
        if (plainText == null || plainText.isEmpty() || compiledRules.isEmpty()) {
            return MatchResult.EMPTY;
        }

        List<KeywordFinder> matchedFinders = null;
        List<MatchSpan> spans = null;

        for (CompiledRule rule : compiledRules) {
            Matcher matcher = rule.pattern().matcher(plainText);
            boolean matchedThisFinder = false;

            while (matcher.find()) {
                if (matcher.end() > matcher.start()) { // Ignore zero-length regex matches
                    if (spans == null) {
                        spans = new ArrayList<>();
                        matchedFinders = new ArrayList<>();
                    }
                    spans.add(new MatchSpan(matcher.start(), matcher.end(), rule.finder()));
                    matchedThisFinder = true;
                }
            }

            if (matchedThisFinder) {
                matchedFinders.add(rule.finder());
            }
        }

        return (matchedFinders == null)
                ? MatchResult.EMPTY
                : new MatchResult(List.copyOf(matchedFinders), List.copyOf(spans));
    }

    public Map<String, String> getValidationErrors() {
        return validationErrors;
    }
}