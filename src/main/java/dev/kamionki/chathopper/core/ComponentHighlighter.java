package dev.kamionki.chathopper.core;

import dev.kamionki.chathopper.config.KeywordFinder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.List;
import java.util.Optional;

public final class ComponentHighlighter {
    private ComponentHighlighter() {}

    public static Component highlight(Component original, List<MatchSpan> spans) {
        if (spans == null || spans.isEmpty()) {
            return original; // Fast path: zero allocations when nothing matched
        }

        String plain = original.getString();
        int length = plain.length();
        if (length == 0) {
            return original;
        }

        // Map each character index to the first matching KeywordFinder that covers it
        KeywordFinder[] winnerAt = new KeywordFinder[length];
        for (MatchSpan span : spans) {
            int start = Math.max(0, span.start());
            int end = Math.min(length, span.end());
            for (int i = start; i < end; i++) {
                if (winnerAt[i] == null) {
                    winnerAt[i] = span.finder();
                }
            }
        }

        MutableComponent result = Component.empty();
        int[] cursor = {0};

        original.visit((style, segment) -> {
            if (segment.isEmpty()) {
                return Optional.empty();
            }

            int segLen = segment.length();
            int runStart = 0;

            while (runStart < segLen) {
                int globalIdx = cursor[0] + runStart;
                KeywordFinder currentWinner = (globalIdx < length) ? winnerAt[globalIdx] : null;

                int runEnd = runStart + 1;
                while (runEnd < segLen) {
                    int nextGlobal = cursor[0] + runEnd;
                    KeywordFinder nextWinner = (nextGlobal < length) ? winnerAt[nextGlobal] : null;
                    if (nextWinner != currentWinner) {
                        break;
                    }
                    runEnd++;
                }

                // Never split a UTF-16 surrogate pair across two styled slices
                if (runEnd < segLen
                        && Character.isHighSurrogate(segment.charAt(runEnd - 1))
                        && Character.isLowSurrogate(segment.charAt(runEnd))) {
                    runEnd++;
                }

                String slice = segment.substring(runStart, runEnd);
                Style appliedStyle = (currentWinner == null)
                        ? style
                        : style.withColor(TextColor.fromRgb(currentWinner.highlightColor())).withBold(true);

                result.append(Component.literal(slice).withStyle(appliedStyle));
                runStart = runEnd;
            }

            cursor[0] += segLen;
            return Optional.empty();
        }, Style.EMPTY);

        return result;
    }
}