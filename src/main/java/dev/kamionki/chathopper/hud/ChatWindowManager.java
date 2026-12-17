package dev.kamionki.chathopper.hud;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.kamionki.chathopper.config.ModConfig;
import dev.kamionki.chathopper.config.TabConfig;
import dev.kamionki.chathopper.config.WindowLayout;
import dev.kamionki.chathopper.core.ChatRouter;
import dev.kamionki.chathopper.ChatHopperClient;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ChatWindowManager {
    private final ChatRouter router;
    private final List<ChatWindow> windows = new ArrayList<>();

    private enum DragMode { MOVE, RESIZE }

    private ChatWindow draggingWindow = null;
    private DragMode dragMode = null;
    private double dragStartMouseX, dragStartMouseY;
    private int dragStartX, dragStartY, dragStartW, dragStartH;

    public ChatWindowManager(ChatRouter router) {
        this.router = router;
    }

    public List<ChatWindow> windows() {
        return windows;
    }

    public void registerHud() {
        HudElementRegistry.replaceElement(
                VanillaHudElements.CHAT,
                original -> (graphics, deltaTracker) -> {
                    if (!(Minecraft.getInstance().screen instanceof ChatScreen)) {
                        renderHudPass(graphics);
                    }
                }
        );
    }

    public void syncFromConfig(ModConfig config) {
        router.syncTabs(config.tabs);
        windows.clear();

        Set<String> assignedTabs = new HashSet<>();
        for (WindowLayout layout : config.windows) {
            windows.add(new ChatWindow(layout));
            assignedTabs.addAll(layout.tabIds);
        }

        // Ensure every configured tab lives in at least one window
        if (!windows.isEmpty()) {
            WindowLayout primary = windows.getFirst().layout();
            for (TabConfig tabCfg : config.tabs) {
                if (!assignedTabs.contains(tabCfg.id())) {
                    primary.tabIds.add(tabCfg.id());
                }
            }
        }
    }

    public boolean isTabVisible(String tabId) {
        for (ChatWindow window : windows) {
            WindowLayout layout = window.layout();
            if (!layout.collapsed && tabId.equals(layout.activeTabId)) {
                return true;
            }
        }
        return false;
    }

    public void renderHudPass(GuiGraphics graphics) {
        updateDrag(false);
        for (int i = 0; i < windows.size(); i++) {
            windows.get(i).render(graphics, router, false, i == 0);
        }
    }

    private void renderChatScreenWindows(GuiGraphics graphics) {
        updateDrag(true);
        for (int i = 0; i < windows.size(); i++) {
            windows.get(i).render(graphics, router, true, i == 0);
        }
    }

    private void renderChatScreenHover(GuiGraphics graphics, int mouseX, int mouseY) {
        if (draggingWindow != null) {
            return;
        }
        int screenHeight = graphics.guiHeight();
        int topHoveredIndex = findTopmostWindowAt(mouseX, mouseY, screenHeight);
        if (topHoveredIndex < 0) {
            return;
        }

        ChatWindow win = windows.get(topHoveredIndex);
        if (!win.isInInteractiveBody(mouseX, mouseY, screenHeight)) {
            return;
        }

        Style hoveredStyle = win.findStyleAt(mouseX, mouseY, router);
        if (hoveredStyle == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        boolean hasClickableAction = hoveredStyle.getClickEvent() != null
                || (mc.hasShiftDown() && hoveredStyle.getInsertion() != null && !hoveredStyle.getInsertion().isEmpty());
        if (hasClickableAction) {
            graphics.requestCursor(CursorTypes.POINTING_HAND);
        }

        if (hoveredStyle.getHoverEvent() != null) {
            graphics.renderComponentHoverEffect(mc.font, hoveredStyle, mouseX, mouseY);
            graphics.renderDeferredElements();
        }
    }

    private int findTopmostWindowAt(double mouseX, double mouseY, int screenHeight) {
        for (int i = windows.size() - 1; i >= 0; i--) {
            if (windows.get(i).containsPoint(mouseX, mouseY, screenHeight)) {
                return i;
            }
        }
        return -1;
    }

    public void registerScreenInput() {
        ScreenEvents.BEFORE_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof ChatScreen) {
                ScreenEvents.beforeRender(screen).register(
                        (scr, graphics, mouseX, mouseY, delta) -> renderChatScreenWindows(graphics)
                );
                ScreenEvents.afterRender(screen).register(
                        (scr, graphics, mouseX, mouseY, delta) -> renderChatScreenHover(graphics, mouseX, mouseY)
                );
                ScreenMouseEvents.allowMouseClick(screen).register(
                        (scr, event) -> !onMouseClick(event.x(), event.y(), event.button(), event.hasShiftDown())
                );
                ScreenMouseEvents.allowMouseScroll(screen).register(
                        (scr, mouseX, mouseY, horiz, vert) -> !onMouseScroll(mouseX, mouseY, vert)
                );
                ScreenMouseEvents.allowMouseRelease(screen).register(
                        (scr, event) -> !endDrag()
                );
            }
        });
    }

    private boolean onMouseClick(double mouseX, double mouseY, int button, boolean shiftDown) {
        int screenHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        int topIdx = findTopmostWindowAt(mouseX, mouseY, screenHeight);
        if (topIdx < 0) {
            return false;
        }
        return windows.get(topIdx).handleClick(mouseX, mouseY, button, shiftDown, router, this, topIdx == 0);
    }

    private boolean onMouseScroll(double mouseX, double mouseY, double verticalAmount) {
        int screenHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        int topIdx = findTopmostWindowAt(mouseX, mouseY, screenHeight);
        if (topIdx < 0) {
            return false;
        }
        return windows.get(topIdx).handleScroll(mouseX, mouseY, verticalAmount, router);
    }

    public void popOutTab(String tabId) {
        ModConfig cfg = ChatHopperClient.getConfig();
        for (WindowLayout win : cfg.windows) {
            win.tabIds.remove(tabId);
            if (tabId.equals(win.activeTabId)) {
                win.activeTabId = win.tabIds.isEmpty() ? "main" : win.tabIds.getFirst();
            }
        }
        int offset = Math.max(0, cfg.windows.size() - 1) * 24;
        cfg.windows.add(new WindowLayout(
                "win_" + tabId, 10 + offset, 16 + offset, 260, 120, false,
                List.of(tabId), tabId
        ));
        ChatHopperClient.saveAndRebuild();
    }

    public void dockWindow(WindowLayout floatingLayout) {
        ModConfig cfg = ChatHopperClient.getConfig();
        if (cfg.windows.size() <= 1) {
            return;
        }
        WindowLayout primary = cfg.windows.getFirst();
        for (String tabId : floatingLayout.tabIds) {
            if (!primary.tabIds.contains(tabId)) {
                primary.tabIds.add(tabId);
            }
            primary.activeTabId = tabId;
        }
        cfg.windows.remove(floatingLayout);
        ChatHopperClient.saveAndRebuild();
    }

    public void beginMove(ChatWindow window, double mouseX, double mouseY) {
        Minecraft mc = Minecraft.getInstance();
        this.draggingWindow = window;
        this.dragMode = DragMode.MOVE;
        this.dragStartMouseX = mouseX;
        this.dragStartMouseY = mouseY;
        this.dragStartX = window.layout().x;
        this.dragStartY = window.resolveY(mc.getWindow().getGuiScaledHeight());
    }

    public void beginResize(ChatWindow window, double mouseX, double mouseY) {
        Minecraft mc = Minecraft.getInstance();
        window.layout().y = window.resolveY(mc.getWindow().getGuiScaledHeight());
        this.draggingWindow = window;
        this.dragMode = DragMode.RESIZE;
        this.dragStartMouseX = mouseX;
        this.dragStartMouseY = mouseY;
        this.dragStartW = window.layout().width;
        this.dragStartH = window.layout().height;
    }

    private boolean endDrag() {
        if (draggingWindow != null) {
            draggingWindow = null;
            dragMode = null;
            ChatHopperClient.saveLayout(); // Save once when mouse button is released!
            return true;
        }
        return false;
    }

    private void updateDrag(boolean chatOpen) {
        if (draggingWindow == null) {
            return;
        }
        if (!chatOpen) {
            endDrag();
            return;
        }
        Minecraft mc = Minecraft.getInstance();

        double curX = mc.mouseHandler.getScaledXPos(mc.getWindow());
        double curY = mc.mouseHandler.getScaledYPos(mc.getWindow());
        int dx = (int) Math.round(curX - dragStartMouseX);
        int dy = (int) Math.round(curY - dragStartMouseY);

        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        WindowLayout wl = draggingWindow.layout();

        if (dragMode == DragMode.MOVE) {
            wl.x = Math.clamp(dragStartX + dx, 0, Math.max(0, screenW - wl.width));
            wl.y = Math.clamp(dragStartY + dy, 0, Math.max(0, screenH - ChatWindow.HEADER_HEIGHT));
        } else if (dragMode == DragMode.RESIZE) {
            wl.width = Math.clamp(dragStartW + dx, 140, Math.max(140, screenW - wl.x));
            wl.height = Math.clamp(dragStartH + dy, 45, Math.max(45, screenH - wl.y));
        }
    }
}