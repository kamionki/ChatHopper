package dev.kamionki.chathopper.core;

import dev.kamionki.chathopper.config.KeywordFinder;
import dev.kamionki.chathopper.config.ModConfig;
import dev.kamionki.chathopper.config.RouteMode;
import dev.kamionki.chathopper.config.TabConfig;
import dev.kamionki.chathopper.config.TabFormat;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChatRouterTest {

    @Test
    void moveOmitsMainAndIncrementsHiddenTabUnreadCount() {
        ChatRouter router = new ChatRouter();
        router.syncTabs(ModConfig.createDefault().tabs);

        KeywordFinder eggMove = KeywordFinder.simple("eggs", "Eggs", List.of("egg"), "alerts", RouteMode.MOVE);
        Component msg = Component.literal("Selling 1 egg");

        // Suppose only "main" is currently visible on screen
        router.route(msg, msg, List.of(eggMove), tabId -> "main".equals(tabId));

        assertEquals(0, router.getTab("main").size());
        assertEquals(1, router.getTab("alerts").size());
        assertEquals(1, router.getTab("alerts").unreadCount());
    }

    @Test
    void mixedMoveAndCopyRoutesToAllTabsAndOmitsMain() {
        ChatRouter router = new ChatRouter();
        ModConfig cfg = ModConfig.createDefault();
        cfg.tabs.add(new TabConfig("trades", "Trades", true, TabFormat.defaultAlerts()));
        router.syncTabs(cfg.tabs);

        KeywordFinder eggMove = KeywordFinder.simple("eggs", "Eggs", List.of("egg"), "alerts", RouteMode.MOVE);
        KeywordFinder tradeCopy = KeywordFinder.simple("trade", "Trade", List.of("selling"), "trades", RouteMode.COPY);
        Component msg = Component.literal("Selling 1 egg");

        router.route(msg, msg, List.of(eggMove, tradeCopy), tabId -> "main".equals(tabId));

        assertEquals(0, router.getTab("main").size());
        assertEquals(1, router.getTab("alerts").size());
        assertEquals(1, router.getTab("trades").size());
    }

    @Test
    void copyOnlyKeepsHighlightedCopyInMain() {
        ChatRouter router = new ChatRouter();
        router.syncTabs(ModConfig.createDefault().tabs);

        KeywordFinder eggCopy = KeywordFinder.simple("eggs", "Eggs", List.of("egg"), "alerts", RouteMode.COPY);
        Component msg = Component.literal("Selling 1 egg");

        router.route(msg, msg, List.of(eggCopy), tabId -> "main".equals(tabId));

        assertEquals(1, router.getTab("main").size());
        assertEquals(1, router.getTab("alerts").size());
    }

    @Test
    void customMaxMessagesCapsAndTrimsHistory() {
        TabFormat fmt60 = new TabFormat(1.0f, 0.5f, 1, 10, false, 0xFFFFFF, 60);
        ChatTab tab = new ChatTab(new TabConfig("main", "All", false, fmt60));

        for (int i = 0; i < 85; i++) {
            tab.addMessage(ChatMessage.of(Component.literal("msg " + i), null));
        }
        assertEquals(60, tab.size());
        assertEquals("msg 25", tab.snapshotMessages().getFirst().content().getString());

        // Lowering maxMessages to 50 trims the oldest 10 messages immediately
        TabFormat fmt50 = new TabFormat(1.0f, 0.5f, 1, 10, false, 0xFFFFFF, 50);
        tab.updateConfig(new TabConfig("main", "All", false, fmt50));

        assertEquals(50, tab.size());
        assertEquals("msg 35", tab.snapshotMessages().getFirst().content().getString());
    }
}