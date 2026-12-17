package dev.kamionki.chathopper.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * Dispatches chat component Style interactions (Shift-click insertions and ClickEvent actions)
 * identically to vanilla ChatScreen without requiring Mixins.
 */
public final class ChatStyleInteractions extends Screen {
    private ChatStyleInteractions() {
        super(Component.empty());
    }

    public static boolean handleStyleClick(Style style, boolean shiftDown, Screen activeScreen) {
        if (style == null) {
            return false;
        }

        // 1. Shift + Left-Click inserts Style#getInsertion at the chat cursor
        if (shiftDown && style.getInsertion() != null && !style.getInsertion().isEmpty()) {
            EditBox input = findChatInputBox(activeScreen);
            if (input != null) {
                input.insertText(style.getInsertion());
                activeScreen.setFocused(input);
                return true;
            }
        }

        // 2. Execute ClickEvent actions
        ClickEvent clickEvent = style.getClickEvent();
        if (clickEvent == null) {
            return false;
        }

        if (clickEvent instanceof ClickEvent.SuggestCommand(String command)) {
            EditBox input = findChatInputBox(activeScreen);
            if (input != null) {
                input.setValue(command);
                activeScreen.setFocused(input);
                return true;
            }
        }

        // Handles RunCommand, OpenUrl (with confirmation prompt), CopyToClipboard, ShowDialog, Custom
        Screen.defaultHandleGameClickEvent(clickEvent, Minecraft.getInstance(), activeScreen);
        return true;
    }

    private static EditBox findChatInputBox(Screen screen) {
        if (screen == null) {
            return null;
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof EditBox editBox) {
                return editBox;
            }
        }
        return null;
    }
}
