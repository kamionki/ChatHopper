package dev.kamionki.chathopper.hud;

import dev.kamionki.chathopper.config.TabFormat;
import dev.kamionki.chathopper.config.WindowLayout;
import dev.kamionki.chathopper.core.ChatMessage;
import dev.kamionki.chathopper.core.ChatRouter;
import dev.kamionki.chathopper.core.ChatTab;
import dev.kamionki.chathopper.ChatHopperClient;
import dev.kamionki.chathopper.ui.SettingsScreen;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class ChatWindow {
    public static final int HEADER_HEIGHT = 14;
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

    private record WrappedLine(FormattedCharSequence text, long createdMs, Integer rowTintColor) {
    }

    private final WindowLayout layout;

    // Wrapped-line cache (recomputed ONLY when tab revision, width, or format changes)
    private String cachedTabId = "";
    private long cachedRevision = -1;
    private int cachedWidth = -1;
    private float cachedScale = -1f;
    private boolean cachedTimestamps = false;
    private final List<WrappedLine> cachedLines = new ArrayList<>();

    public ChatWindow(WindowLayout layout) {
        this.layout = layout;
    }

    public WindowLayout layout() {
        return layout;
    }

    public int resolveY(int screenHeight) {
        if (layout.y < 0) {
            return Math.max(4, screenHeight - 40 - layout.height);
        }
        return Math.clamp(layout.y, 0, Math.max(0, screenHeight - HEADER_HEIGHT));
    }

    public boolean containsPoint(double mouseX, double mouseY, int screenHeight) {
        int x = layout.x;
        int y = resolveY(screenHeight);
        int totalHeight = layout.collapsed
                ? HEADER_HEIGHT
                : HEADER_HEIGHT + Math.max(20, layout.height - HEADER_HEIGHT);
        return mouseX >= x && mouseX <= x + layout.width
                && mouseY >= y && mouseY <= y + totalHeight;
    }

    public boolean isInInteractiveBody(double mouseX, double mouseY, int screenHeight) {
        if (layout.collapsed) {
            return false;
        }
        int x = layout.x;
        int y = resolveY(screenHeight);
        int width = layout.width;
        int bodyTop = y + HEADER_HEIGHT;
        int bodyHeight = Math.max(20, layout.height - HEADER_HEIGHT);
        int bottomY = bodyTop + bodyHeight;

        if (mouseX >= x + width - 10 && mouseX <= x + width
                && mouseY >= bottomY - 10 && mouseY <= bottomY) {
            return false;
        }
        return mouseX >= x && mouseX <= x + width
                && mouseY > bodyTop && mouseY <= bottomY;
    }

    public ChatTab resolveActiveTab(ChatRouter router) {
        if (layout.activeTabId != null) {
            ChatTab active = router.getTab(layout.activeTabId);
            if (active != null && layout.tabIds.contains(active.id())) {
                return active;
            }
        }
        for (String id : layout.tabIds) {
            ChatTab fallback = router.getTab(id);
            if (fallback != null) {
                layout.activeTabId = id;
                return fallback;
            }
        }
        return router.getTab("main");
    }

    public void render(GuiGraphics graphics, ChatRouter router, boolean chatOpen, boolean isPrimary) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int screenHeight = graphics.guiHeight();

        int x = layout.x;
        int y = resolveY(screenHeight);
        int width = layout.width;
        int bodyTop = y + HEADER_HEIGHT;
        int bodyHeight = Math.max(20, layout.height - HEADER_HEIGHT);

        ChatTab activeTab = resolveActiveTab(router);
        if (activeTab == null) {
            return;
        }
        if (!layout.collapsed) {
            activeTab.clearUnread();
        }

        TabFormat fmt = activeTab.config().format();

        boolean hasAnyUnread = layout.tabIds.stream()
                .map(router::getTab)
                .anyMatch(t -> t != null && t.unreadCount() > 0);

        // Draw header strip when chat is open, window is collapsed, or hidden tabs have unread alerts
        if (chatOpen || layout.collapsed || hasAnyUnread) {
            renderHeader(graphics, font, router, activeTab, x, y, width, chatOpen, isPrimary);
        }

        if (layout.collapsed) {
            return;
        }

        ensureCacheValid(activeTab, font, width, fmt);

        float scale = fmt.textScale();
        int lineStep = Math.max(6, Math.round((font.lineHeight + fmt.lineSpacing()) * scale));
        int maxVisibleLines = Math.max(1, bodyHeight / lineStep);

        long now = System.currentTimeMillis();
        int totalLines = cachedLines.size();
        int scroll = chatOpen ? Math.clamp(activeTab.scrollOffset(), 0, Math.max(0, totalLines - 1)) : 0;

        // Draw background panel when chat is open
        if (chatOpen) {
            int bgAlpha = Math.round(fmt.bgOpacity() * 255.0f);

            if (bgAlpha > 4) {
                graphics.fill(x, bodyTop, x + width, bodyTop + bodyHeight, (bgAlpha << 24));
            }

            int bottomY = bodyTop + bodyHeight;
            graphics.fill(x, bodyTop, x + 1, bottomY, 0x44FFFFFF);             // Left edge
            graphics.fill(x + width - 1, bodyTop, x + width, bottomY, 0x44FFFFFF); // Right edge
            graphics.fill(x, bottomY - 1, x + width, bottomY, 0x44FFFFFF);     // Bottom edge

            // Gold corner resize grip (bottom-right)
            graphics.fill(x + width - 7, bottomY - 2, x + width - 1, bottomY - 1, 0xCCFFD700);
            graphics.fill(x + width - 2, bottomY - 7, x + width - 1, bottomY - 1, 0xCCFFD700);


        }

        int drawY = bodyTop + bodyHeight - lineStep;
        int drawn = 0;

        for (int i = totalLines - 1 - scroll; i >= 0 && drawn < maxVisibleLines; i--) {
            WrappedLine line = cachedLines.get(i);
            float fadeFactor = computeFade(now - line.createdMs(), fmt.fadeSeconds(), chatOpen);
            int textAlpha = Math.round(fadeFactor * 255.0f);
            if (textAlpha <= 4) {
                drawn++;
                drawY -= lineStep;
                continue;
            }

            if (!chatOpen) {
                int bgAlpha = Math.round(fmt.bgOpacity() * fadeFactor * 255.0f);
                if (bgAlpha > 4) {
                    graphics.fill(x, drawY - 1, x + width, drawY + lineStep - 1, (bgAlpha << 24));
                }
            }

            if (line.rowTintColor() != null) {
                int tintRgb = line.rowTintColor() & 0xFFFFFF;
                int tintAlpha = Math.round(75 * fadeFactor);
                graphics.fill(x, drawY - 1, x + width, drawY + lineStep - 1, (tintAlpha << 24) | tintRgb);
            }

            graphics.pose().pushMatrix();
            try {
                graphics.pose().translate(x + 3, drawY);
                graphics.pose().scale(scale, scale);
                graphics.drawString(font, line.text(), 0, 0, (textAlpha << 24) | 0xFFFFFF, true);
            } finally {
                graphics.pose().popMatrix();
            }

            drawY -= lineStep;
            drawn++;
        }
    }

    private void renderHeader(
            GuiGraphics graphics, Font font, ChatRouter router,
            ChatTab activeTab, int x, int y, int width, boolean chatOpen, boolean isPrimary
    ) {
        if (chatOpen || layout.collapsed) {
            graphics.fill(x, y, x + width, y + HEADER_HEIGHT, 0xAA111111);
        }

        int tabX = x + 2;
        if (chatOpen) {
            graphics.drawString(font, "::", tabX + 1, y + 3, 0xFF888888, true);
            tabX += font.width("::") + 5;


        }
        for (String tabId : layout.tabIds) {
            ChatTab tab = router.getTab(tabId);
            if (tab == null) continue;

            boolean isActive = tab.id().equals(activeTab.id()) && !layout.collapsed;
            int unread = tab.unreadCount();

            if (!chatOpen && !layout.collapsed && unread == 0) {
                continue;
            }

            String label = (unread > 0)
                    ? tab.config().name() + " (" + unread + ")"
                    : tab.config().name();
            int pillWidth = font.width(label) + 8;

            int accent = tab.config().format().accentColor() & 0xFFFFFF;
            int pillBg = isActive ? 0xCC2A2A2A : (unread > 0 ? (0xAA000000 | accent) : 0x881A1A1A);
            graphics.fill(tabX, y + 1, tabX + pillWidth, y + HEADER_HEIGHT - 1, pillBg);

            if (isActive) {
                graphics.fill(tabX, y + HEADER_HEIGHT - 2, tabX + pillWidth, y + HEADER_HEIGHT - 1, 0xFF000000 | accent);
            }

            int textColor = (unread > 0 && !isActive) ? 0xFFFFFFFF : (isActive ? 0xFFFFFFFF : 0xFFBBBBBB);
            graphics.drawString(font, label, tabX + 4, y + 3, textColor, true);
            tabX += pillWidth + 3;
        }

        // Right-aligned window controls when chat is open
        if (chatOpen) {
            int rightX = x + width - 2;

            // 1. Collapse / Expand button: [-] or [+]
            String collapseLabel = layout.collapsed ? "+" : "-";
            int collapseW = font.width(collapseLabel) + 6;
            rightX -= collapseW;
            graphics.fill(rightX, y + 1, rightX + collapseW, y + HEADER_HEIGHT - 1, 0xCC2A2A2A);
            graphics.drawString(font, collapseLabel, rightX + 3, y + 3, 0xFFFFFFFF, true);

            if (isPrimary) {
                String gearLabel = "⚙";
                int gearW = font.width(gearLabel) + 6;
                rightX -= (gearW + 2);
                graphics.fill(rightX, y + 1, rightX + gearW, y + HEADER_HEIGHT - 1, 0xCC2A2A2A);
                graphics.drawString(font, gearLabel, rightX + 3, y + 3, 0xFFDDDDDD, true);
            }

            // 2. Pop-out [↗] (on primary window for non-main tabs) OR Dock [↙] (on floating windows)
            boolean canPopOut = isPrimary && layout.tabIds.size() > 1 && !"main".equals(activeTab.id());
            boolean canDock = !isPrimary;
            if (canPopOut || canDock) {
                String actionLabel = canPopOut ? "↗" : "↙";
                int actionW = font.width(actionLabel) + 6;
                rightX -= (actionW + 2);
                graphics.fill(rightX, y + 1, rightX + actionW, y + HEADER_HEIGHT - 1, 0xCC2A2A2A);
                graphics.drawString(font, actionLabel, rightX + 3, y + 3, 0xFFFFD700, true);
            }
        }
    }

    private static float computeFade(long ageMs, int fadeSeconds, boolean chatOpen) {
        if (chatOpen || fadeSeconds <= 0) {
            return 1.0f;
        }
        long fadeStartMs = (fadeSeconds - 1L) * 1000L;
        long fadeEndMs = fadeSeconds * 1000L;
        if (ageMs <= fadeStartMs) return 1.0f;
        if (ageMs >= fadeEndMs) return 0.0f;
        return 1.0f - ((ageMs - fadeStartMs) / 1000.0f);
    }

    private void ensureCacheValid(ChatTab tab, Font font, int width, TabFormat fmt) {
        if (tab.id().equals(cachedTabId)
                && tab.revision() == cachedRevision
                && width == cachedWidth
                && fmt.textScale() == cachedScale
                && fmt.showTimestamps() == cachedTimestamps) {
            return; // Cache hit: zero allocations!
        }

        cachedLines.clear();
        int wrapWidth = Math.max(40, Math.round((width - 6) / fmt.textScale()));

        for (ChatMessage msg : tab.snapshotMessages()) {
            Component toWrap = msg.content();
            if (fmt.showTimestamps()) {
                MutableComponent prefix = Component.literal("[" + TIME_FMT.format(msg.receivedAt()) + "] ")
                        .withStyle(ChatFormatting.DARK_GRAY);
                toWrap = Component.empty().append(prefix).append(msg.content());
            }
            for (FormattedCharSequence seq : ComponentRenderUtils.wrapComponents(toWrap, wrapWidth, font)) {
                cachedLines.add(new WrappedLine(seq, msg.createdMs(), msg.rowTintColor()));
            }
        }

        cachedTabId = tab.id();
        cachedRevision = tab.revision();
        cachedWidth = width;
        cachedScale = fmt.textScale();
        cachedTimestamps = fmt.showTimestamps();
    }

    public boolean handleClick(
            double mouseX, double mouseY, int button, boolean shiftDown,
            ChatRouter router, ChatWindowManager manager, boolean isPrimary
    ) {
        if (button != 0) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int x = layout.x;
        int y = resolveY(mc.getWindow().getGuiScaledHeight());
        int width = layout.width;
        int bodyHeight = Math.max(20, layout.height - HEADER_HEIGHT);
        int bottomY = y + HEADER_HEIGHT + bodyHeight;

        // 1. Bottom-right 10x10 corner resize grip (when expanded)
        if (!layout.collapsed
                && mouseX >= x + width - 10 && mouseX <= x + width
                && mouseY >= bottomY - 10 && mouseY <= bottomY) {
            manager.beginResize(this, mouseX, mouseY);
            return true;
        }

        // 2. Interactive chat text inside expanded message body (ClickEvent / Shift-click insertion)
        if (!layout.collapsed
                && mouseX >= x && mouseX <= x + width
                && mouseY > y + HEADER_HEIGHT && mouseY <= bottomY) {
            Style clickedStyle = findStyleAt(mouseX, mouseY, router);
            return ChatStyleInteractions.handleStyleClick(clickedStyle, shiftDown, mc.screen);
        }

        // Must be inside header bar for all remaining header actions
        if (mouseX < x || mouseX > x + width || mouseY < y || mouseY > y + HEADER_HEIGHT) {
            return false;
        }

        ChatTab activeTab = resolveActiveTab(router);
        if (activeTab == null) {
            return false;
        }

        // 2. Right-side collapse / pop-out / dock buttons
        int rightX = x + width - 2;
        String collapseLabel = layout.collapsed ? "+" : "-";
        int collapseW = font.width(collapseLabel) + 6;
        rightX -= collapseW;
        if (mouseX >= rightX && mouseX <= rightX + collapseW) {
            layout.collapsed = !layout.collapsed;
            playClickSound();
            ChatHopperClient.saveLayout();
            return true;
        }

        if (isPrimary) {
            String gearLabel = "⚙";
            int gearW = font.width(gearLabel) + 6;
            rightX -= (gearW + 2);
            if (mouseX >= rightX && mouseX <= rightX + gearW) {
                playClickSound();
                mc.setScreen(new SettingsScreen(mc.screen));
                return true;
            }
        }

        boolean canPopOut = isPrimary && layout.tabIds.size() > 1 && !"main".equals(activeTab.id());
        boolean canDock = !isPrimary;
        if (canPopOut || canDock) {
            String actionLabel = canPopOut ? "↗" : "↙";
            int actionW = font.width(actionLabel) + 6;
            rightX -= (actionW + 2);
            if (mouseX >= rightX && mouseX <= rightX + actionW) {
                playClickSound();
                if (canPopOut) {
                    manager.popOutTab(activeTab.id());
                } else {
                    manager.dockWindow(layout);
                }
                return true;
            }
        }

        // 3. Tab pills (offset past the "::" grip)
        int tabX = x + 2 + font.width("::") + 5;
        for (String tabId : layout.tabIds) {
            ChatTab tab = router.getTab(tabId);
            if (tab == null) continue;

            int unread = tab.unreadCount();
            String label = (unread > 0) ? tab.config().name() + " (" + unread + ")" : tab.config().name();
            int pillWidth = font.width(label) + 8;

            if (mouseX >= tabX && mouseX <= tabX + pillWidth && tabX + pillWidth <= rightX) {
                layout.activeTabId = tab.id();
                layout.collapsed = false;
                tab.clearUnread();
                playClickSound();
                ChatHopperClient.saveLayout();
                return true;
            }
            tabX += pillWidth + 3;
        }

        // 4. Clicked "::" grip or empty header bar space -> drag to move!
        manager.beginMove(this, mouseX, mouseY);
        return true;
    }

    public Style findStyleAt(double mouseX, double mouseY, ChatRouter router) {
        if (layout.collapsed) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        int x = layout.x;
        int y = resolveY(screenHeight);
        int width = layout.width;
        int bodyTop = y + HEADER_HEIGHT;
        int bodyHeight = Math.max(20, layout.height - HEADER_HEIGHT);

        if (mouseX < x + 3 || mouseX > x + width || mouseY <= bodyTop || mouseY > bodyTop + bodyHeight) {
            return null;
        }

        ChatTab activeTab = resolveActiveTab(router);
        if (activeTab == null) {
            return null;
        }

        TabFormat fmt = activeTab.config().format();
        ensureCacheValid(activeTab, font, width, fmt);

        float scale = fmt.textScale();
        int lineStep = Math.max(6, Math.round((font.lineHeight + fmt.lineSpacing()) * scale));
        int maxVisibleLines = Math.max(1, bodyHeight / lineStep);
        int totalLines = cachedLines.size();
        int scroll = Math.clamp(activeTab.scrollOffset(), 0, Math.max(0, totalLines - 1));

        int drawY = bodyTop + bodyHeight - lineStep;
        int drawn = 0;
        for (int i = totalLines - 1 - scroll; i >= 0 && drawn < maxVisibleLines; i--) {
            if (mouseY >= drawY - 1 && mouseY < drawY + lineStep - 1) {
                int localX = (int) Math.floor((mouseX - (x + 3)) / scale);
                return styleAtWidth(font, cachedLines.get(i).text(), localX);
            }
            drawY -= lineStep;
            drawn++;
        }
        return null;
    }

    private static Style styleAtWidth(Font font, FormattedCharSequence line, int targetX) {
        if (targetX < 0) {
            return null;
        }
        int[] currentX = {0};
        Style[] found = {null};
        line.accept((index, style, codePoint) -> {
            int charWidth = font.width((FormattedCharSequence) sink -> sink.accept(0, style, codePoint));
            if (targetX >= currentX[0] && targetX < currentX[0] + charWidth) {
                found[0] = style;
                return false;
            }
            currentX[0] += charWidth;
            return true;
        });
        return found[0];
    }

    public boolean handleScroll(double mouseX, double mouseY, double verticalAmount, ChatRouter router) {
        if (layout.collapsed || verticalAmount == 0) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        int x = layout.x;
        int y = resolveY(mc.getWindow().getGuiScaledHeight());
        int totalHeight = HEADER_HEIGHT + Math.max(20, layout.height - HEADER_HEIGHT);

        if (mouseX < x || mouseX > x + layout.width || mouseY < y || mouseY > y + totalHeight) {
            return false;
        }

        ChatTab activeTab = resolveActiveTab(router);
        if (activeTab == null) {
            return false;
        }

        int step = (verticalAmount > 0) ? 3 : -3;
        int maxScroll = Math.max(0, cachedLines.size() - 1);
        activeTab.setScrollOffset(Math.clamp(activeTab.scrollOffset() + step, 0, maxScroll));
        return true;
    }

    private static void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f)
        );
    }
}