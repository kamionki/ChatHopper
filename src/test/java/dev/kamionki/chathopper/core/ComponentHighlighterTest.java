package dev.kamionki.chathopper.core;

import dev.kamionki.chathopper.config.KeywordFinder;
import dev.kamionki.chathopper.config.RouteMode;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ComponentHighlighterTest {

    private record VisitedRun(Style style, String text) {}

    @Test
    void highlightPreservesHoverClickAndInsertionOnMatchedAndUnmatchedRuns() {
        HoverEvent hover = new HoverEvent.ShowText(Component.literal("First Joined: 1373d ago"));
        ClickEvent click = new ClickEvent.SuggestCommand("/msg FreeKit ");
        Style interactiveNameStyle = Style.EMPTY
                .withColor(ChatFormatting.YELLOW)
                .withHoverEvent(hover)
                .withClickEvent(click)
                .withInsertion("FreeKit");

        ClickEvent duelClick = new ClickEvent.RunCommand("/duel FreeKit");
        Style duelStyle = Style.EMPTY
                .withColor(ChatFormatting.AQUA)
                .withClickEvent(duelClick);

        MutableComponent original = Component.empty()
                .append(Component.literal("[Ascendant] FreeKit").withStyle(interactiveNameStyle))
                .append(Component.literal(": selling 1 dragon egg "))
                .append(Component.literal("[/duel]").withStyle(duelStyle));

        KeywordFinder eggFinder = KeywordFinder.simple(
                "eggs", "Eggs", List.of("egg"), "alerts", RouteMode.MOVE
        );
        KeywordMatcher matcher = new KeywordMatcher();
        matcher.rebuild(List.of(eggFinder));

        KeywordMatcher.MatchResult matchResult = matcher.match(original.getString());
        assertTrue(matchResult.hasMatches());

        Component highlighted = ComponentHighlighter.highlight(original, matchResult.spans());
        assertEquals(original.getString(), highlighted.getString());

        List<VisitedRun> runs = new ArrayList<>();
        highlighted.visit((style, text) -> {
            runs.add(new VisitedRun(style, text));
            return Optional.empty();
        }, Style.EMPTY);

        VisitedRun nameRun = runs.stream()
                .filter(r -> r.text().contains("FreeKit"))
                .findFirst()
                .orElseThrow();
        assertEquals(hover, nameRun.style().getHoverEvent());
        assertEquals(click, nameRun.style().getClickEvent());
        assertEquals("FreeKit", nameRun.style().getInsertion());

        VisitedRun eggRun = runs.stream()
                .filter(r -> "egg".equals(r.text()))
                .findFirst()
                .orElseThrow();
        assertTrue(eggRun.style().isBold());
        assertNotNull(eggRun.style().getColor());
        assertEquals(0xFFD700, eggRun.style().getColor().getValue());

        VisitedRun duelRun = runs.stream()
                .filter(r -> "[/duel]".equals(r.text()))
                .findFirst()
                .orElseThrow();
        assertEquals(duelClick, duelRun.style().getClickEvent());
    }

    @Test
    void highlightOnInteractiveSpanPreservesUnderlyingEventsWhileRecoloring() {
        HoverEvent hover = new HoverEvent.ShowText(Component.literal("Click to bid!"));
        ClickEvent click = new ClickEvent.RunCommand("/bidwars");
        Component clickableAlert = Component.literal("Bid War for Dragon Egg!")
                .withStyle(Style.EMPTY.withHoverEvent(hover).withClickEvent(click));

        KeywordFinder finder = KeywordFinder.simple(
                "eggs", "Eggs", List.of("Egg"), "alerts", RouteMode.COPY
        );
        KeywordMatcher matcher = new KeywordMatcher();
        matcher.rebuild(List.of(finder));

        Component highlighted = ComponentHighlighter.highlight(
                clickableAlert,
                matcher.match(clickableAlert.getString()).spans()
        );

        List<VisitedRun> runs = new ArrayList<>();
        highlighted.visit((style, text) -> {
            runs.add(new VisitedRun(style, text));
            return Optional.empty();
        }, Style.EMPTY);

        VisitedRun matchedWord = runs.stream()
                .filter(r -> "Egg".equals(r.text()))
                .findFirst()
                .orElseThrow();
        assertEquals(hover, matchedWord.style().getHoverEvent());
        assertEquals(click, matchedWord.style().getClickEvent());
        assertTrue(matchedWord.style().isBold());
    }
}
