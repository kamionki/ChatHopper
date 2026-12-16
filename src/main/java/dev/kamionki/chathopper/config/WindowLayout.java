package dev.kamionki.chathopper.config;

import java.util.ArrayList;
import java.util.List;

public final class WindowLayout {
    public String id;
    public int x;
    public int y; // -1 means auto-anchor above the hotbar until dragged
    public int width;
    public int height;
    public boolean collapsed;
    public List<String> tabIds = new ArrayList<>();
    public String activeTabId;

    public WindowLayout() {} // Required by Gson when loading JSON

    public WindowLayout(String id, int x, int y, int width, int height,
                        boolean collapsed, List<String> tabIds, String activeTabId) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.collapsed = collapsed;
        this.tabIds = new ArrayList<>(tabIds);
        this.activeTabId = activeTabId;
    }
}