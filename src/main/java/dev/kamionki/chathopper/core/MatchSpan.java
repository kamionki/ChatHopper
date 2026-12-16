package dev.kamionki.chathopper.core;

import dev.kamionki.chathopper.config.KeywordFinder;

public record MatchSpan(int start, int end, KeywordFinder finder) {

}