package dev.kamionki.chathopper.ui;

import dev.kamionki.chathopper.ChatHopperClient;
import dev.kamionki.chathopper.config.ModConfig;
import dev.kamionki.chathopper.config.TabConfig;
import dev.kamionki.chathopper.config.TabFormat;
import dev.kamionki.chathopper.config.WindowLayout;
import dev.kamionki.chathopper.config.KeywordFinder;
import dev.kamionki.chathopper.config.RouteMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.Arrays;
import java.util.List;

public final class SettingsScreen extends Screen {
    private enum Section {TABS, FINDERS}

    private String selectedFinderId = "";
    private EditBox newFinderNameBox;
    private final Screen parent;
    private Section activeSection = Section.TABS;
    private String selectedTabId = "main";
    private EditBox newTabNameBox;

    public SettingsScreen(Screen parent) {
        super(Component.literal("ChatHopper Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;

        // Top section switcher: [Tabs & Formatting]  [Keyword Finders]
        addRenderableWidget(Button.builder(
                Component.literal(activeSection == Section.TABS ? "> Tabs & Formatting <" : "Tabs & Formatting"),
                btn -> {
                    activeSection = Section.TABS;
                    rebuildWidgets();
                }
        ).bounds(centerX - 155, 24, 150, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal(activeSection == Section.FINDERS ? "> Keyword Finders <" : "Keyword Finders"),
                btn -> {
                    activeSection = Section.FINDERS;
                    rebuildWidgets();
                }
        ).bounds(centerX + 5, 24, 150, 20).build());

        if (activeSection == Section.TABS) {
            buildTabsSection(centerX);
        } else {
            buildFindersSection(centerX);
        }

        // Bottom Done button
        addRenderableWidget(Button.builder(Component.literal("Done"), btn -> onClose())
                .bounds(centerX - 50, this.height - 26, 100, 20)
                .build());
    }

    private void buildTabsSection(int centerX) {
        ModConfig cfg = ChatHopperClient.getConfig();
        if (cfg.tabs.stream().noneMatch(t -> t.id().equals(selectedTabId))) {
            selectedTabId = "main";
        }

        int leftX = centerX - 165;
        int listY = 50;

        // Left column: selectable tab buttons
        for (int i = 0; i < cfg.tabs.size() && listY < this.height - 82; i++) {
            TabConfig tab = cfg.tabs.get(i);
            boolean selected = tab.id().equals(selectedTabId);
            String label = selected ? "> " + tab.name() : tab.name();

            addRenderableWidget(Button.builder(Component.literal(label), btn -> {
                selectedTabId = tab.id();
                rebuildWidgets();
            }).bounds(leftX, listY, 110, 18).build());
            listY += 20;
        }

        // Add new tab input + button at bottom-left
        int bottomLeftY = this.height - 74;
        newTabNameBox = new EditBox(this.font, leftX, bottomLeftY, 110, 18, Component.literal("New Tab"));
        newTabNameBox.setHint(Component.literal("New tab name..."));
        newTabNameBox.setMaxLength(24);
        addRenderableWidget(newTabNameBox);

        addRenderableWidget(Button.builder(Component.literal("+ Add Tab"), btn -> createNewTab())
                .bounds(leftX, bottomLeftY + 20, 54, 18)
                .build());

        TabConfig current = getSelectedTab();
        Button deleteBtn = Button.builder(Component.literal("Delete"), btn -> deleteSelectedTab())
                .bounds(leftX + 56, bottomLeftY + 20, 54, 18)
                .build();
        deleteBtn.active = (current != null && current.removable());
        addRenderableWidget(deleteBtn);

        if (current == null) {
            return;
        }

        // Right column: live formatting controls for `current`
        int rightX = centerX - 35;
        int w = 205;
        TabFormat fmt = current.format();

        // Row 1 (y=50): Display Name EditBox
        EditBox renameBox = new EditBox(this.font, rightX + 60, 50, w - 60, 18, Component.literal("Tab Name"));
        renameBox.setMaxLength(24);
        renameBox.setValue(current.name());
        renameBox.setResponder(newName -> {
            if (!newName.isBlank()) {
                TabConfig latest = getSelectedTab();
                if (latest != null) {
                    replaceSelectedTab(new TabConfig(latest.id(), newName.trim(), latest.removable(), latest.format()));
                }
            }
        });
        addRenderableWidget(renameBox);

        // Row 2 (y=70): Text Scale (0.50 - 1.50) + Background Opacity (0.00 - 1.00)
        addRenderableWidget(new SimpleSlider(rightX, 70, 100, 18, "Scale",
                fmt.textScale(), 0.5, 1.5, false,
                val -> updateFormat(f -> new TabFormat((float) val, f.bgOpacity(), f.lineSpacing(), f.fadeSeconds(), f.showTimestamps(), f.accentColor(), f.maxMessages()))));

        addRenderableWidget(new SimpleSlider(rightX + 104, 70, 101, 18, "Opacity",
                fmt.bgOpacity(), 0.0, 1.0, false,
                val -> updateFormat(f -> new TabFormat(f.textScale(), (float) val, f.lineSpacing(), f.fadeSeconds(), f.showTimestamps(), f.accentColor(), f.maxMessages()))));

        // Row 3 (y=90): Line Spacing (0 - 6 px) + Fade Timer (0 = Never, up to 30s)
        addRenderableWidget(new SimpleSlider(rightX, 90, 100, 18, "Spacing",
                fmt.lineSpacing(), 0, 6, true,
                val -> updateFormat(f -> new TabFormat(f.textScale(), f.bgOpacity(), (int) val, f.fadeSeconds(), f.showTimestamps(), f.accentColor(), f.maxMessages()))));

        addRenderableWidget(new SimpleSlider(rightX + 104, 90, 101, 18, "Fade(s)",
                fmt.fadeSeconds(), 0, 30, true,
                val -> updateFormat(f -> new TabFormat(f.textScale(), f.bgOpacity(), f.lineSpacing(), (int) val, f.showTimestamps(), f.accentColor(), f.maxMessages()))));

        // Row 4 (y=110): Max History slider (50 - 5000 messages, snapped in steps of 50)
        addRenderableWidget(new SimpleSlider(rightX, 110, w, 18, "Max History",
                fmt.maxMessages(), TabFormat.MIN_MAX_MESSAGES, TabFormat.MAX_MAX_MESSAGES, 50,
                val -> updateFormat(f -> new TabFormat(f.textScale(), f.bgOpacity(), f.lineSpacing(), f.fadeSeconds(), f.showTimestamps(), f.accentColor(), (int) val))));

        // Row 5 (y=130): Timestamps toggle button
        addRenderableWidget(Button.builder(
                Component.literal("Timestamps: " + (fmt.showTimestamps() ? "ON" : "OFF")),
                btn -> {
                    TabConfig latest = getSelectedTab();
                    if (latest != null) {
                        boolean next = !latest.format().showTimestamps();
                        updateFormat(f -> new TabFormat(f.textScale(), f.bgOpacity(), f.lineSpacing(), f.fadeSeconds(), next, f.accentColor(), f.maxMessages()));
                        btn.setMessage(Component.literal("Timestamps: " + (next ? "ON" : "OFF")));
                    }
                }
        ).bounds(rightX, 130, w, 18).build());

        // Row 6 (y=152): Accent Hex Color box (e.g. #FFD700)
        EditBox colorBox = new EditBox(this.font, rightX + 68, 152, 112, 18, Component.literal("Accent Hex"));
        colorBox.setMaxLength(7);
        colorBox.setValue(String.format(Locale.ROOT, "#%06X", fmt.accentColor() & 0xFFFFFF));
        colorBox.setResponder(hex -> {
            Integer parsed = tryParseHex(hex);
            if (parsed != null) {
                updateFormat(f -> new TabFormat(f.textScale(), f.bgOpacity(), f.lineSpacing(), f.fadeSeconds(), f.showTimestamps(), parsed, f.maxMessages()));
            }
        });
        addRenderableWidget(colorBox);
    }

    private interface FormatUpdater {
        TabFormat apply(TabFormat current);
    }

    private void updateFormat(FormatUpdater updater) {
        TabConfig latest = getSelectedTab();
        if (latest != null) {
            TabFormat updatedFmt = updater.apply(latest.format());
            replaceSelectedTab(new TabConfig(latest.id(), latest.name(), latest.removable(), updatedFmt));
        }
    }

    private void replaceSelectedTab(TabConfig updated) {
        ModConfig cfg = ChatHopperClient.getConfig();
        for (int i = 0; i < cfg.tabs.size(); i++) {
            if (cfg.tabs.get(i).id().equals(updated.id())) {
                cfg.tabs.set(i, updated);
                ChatHopperClient.getRouter().syncTabs(cfg.tabs);
                break;
            }
        }
    }

    private void createNewTab() {
        String rawName = (newTabNameBox == null) ? "" : newTabNameBox.getValue().trim();
        String id = rawName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_");
        if (id.isEmpty()) return;

        ModConfig cfg = ChatHopperClient.getConfig();
        if (cfg.tabs.stream().anyMatch(t -> t.id().equals(id))) return;

        cfg.tabs.add(new TabConfig(id, rawName, true, TabFormat.defaultAlerts()));
        cfg.windows.getFirst().tabIds.add(id);
        selectedTabId = id;
        ChatHopperClient.saveAndRebuild();
        rebuildWidgets();
    }

    private void deleteSelectedTab() {
        TabConfig target = getSelectedTab();
        if (target == null || !target.removable()) return;

        ModConfig cfg = ChatHopperClient.getConfig();
        cfg.tabs.removeIf(t -> t.id().equals(target.id()));
        for (WindowLayout win : cfg.windows) {
            win.tabIds.remove(target.id());
            if (target.id().equals(win.activeTabId)) {
                win.activeTabId = win.tabIds.isEmpty() ? "main" : win.tabIds.getFirst();
            }
        }
        cfg.windows.removeIf(win -> win.tabIds.isEmpty());
        selectedTabId = "main";
        ChatHopperClient.saveAndRebuild();
        rebuildWidgets();
    }

    private TabConfig getSelectedTab() {
        return ChatHopperClient.getConfig().tabs.stream()
                .filter(t -> t.id().equals(selectedTabId))
                .findFirst()
                .orElse(null);
    }

    private void buildFindersSection(int centerX) {
        ModConfig cfg = ChatHopperClient.getConfig();
        if (!cfg.finders.isEmpty() && cfg.finders.stream().noneMatch(f -> f.id().equals(selectedFinderId))) {
            selectedFinderId = cfg.finders.getFirst().id();
        }

        int leftX = centerX - 165;
        int listY = 50;

        // Left column: selectable finder list
        for (int i = 0; i < cfg.finders.size() && listY < this.height - 82; i++) {
            KeywordFinder finder = cfg.finders.get(i);
            boolean selected = finder.id().equals(selectedFinderId);
            boolean hasRegexErr = ChatHopperClient.getMatcher().getValidationErrors().containsKey(finder.id());
            String prefix = selected ? "> " : "";
            String suffix = hasRegexErr ? " [!]" : (!finder.enabled() ? " (off)" : "");

            addRenderableWidget(Button.builder(Component.literal(prefix + finder.name() + suffix), btn -> {
                selectedFinderId = finder.id();
                rebuildWidgets();
            }).bounds(leftX, listY, 110, 18).build());
            listY += 20;
        }

        // Bottom-left: create / delete finder
        int bottomLeftY = this.height - 74;
        newFinderNameBox = new EditBox(this.font, leftX, bottomLeftY, 110, 18, Component.literal("New Finder"));
        newFinderNameBox.setHint(Component.literal("New finder name..."));
        newFinderNameBox.setMaxLength(24);
        addRenderableWidget(newFinderNameBox);

        addRenderableWidget(Button.builder(Component.literal("+ Add"), btn -> createNewFinder())
                .bounds(leftX, bottomLeftY + 20, 54, 18)
                .build());

        KeywordFinder current = getSelectedFinder();
        Button deleteBtn = Button.builder(Component.literal("Delete"), btn -> deleteSelectedFinder())
                .bounds(leftX + 56, bottomLeftY + 20, 54, 18)
                .build();
        deleteBtn.active = (current != null);
        addRenderableWidget(deleteBtn);

        if (current == null) {
            return;
        }

        int rightX = centerX - 35;

        // Row 1 (y=50): Name + Enabled toggle
        EditBox nameBox = new EditBox(this.font, rightX + 35, 50, 96, 18, Component.literal("Name"));
        nameBox.setMaxLength(24);
        nameBox.setValue(current.name());
        nameBox.setResponder(val -> {
            if (!val.isBlank()) {
                updateFinder(f -> new KeywordFinder(f.id(), val.trim(), f.enabled(), f.keywords(), f.targetTabId(),
                        f.routeMode(), f.wholeWord(), f.caseSensitive(), f.regex(), f.highlightColor(),
                        f.rowTintColor(), f.soundId(), f.volume(), f.pitch(), f.cooldownMs()));
            }
        });
        addRenderableWidget(nameBox);

        addRenderableWidget(Button.builder(
                Component.literal("Active: " + (current.enabled() ? "ON" : "OFF")),
                btn -> {
                    KeywordFinder latest = getSelectedFinder();
                    if (latest != null) {
                        boolean next = !latest.enabled();
                        updateFinder(f -> new KeywordFinder(f.id(), f.name(), next, f.keywords(), f.targetTabId(),
                                f.routeMode(), f.wholeWord(), f.caseSensitive(), f.regex(), f.highlightColor(),
                                f.rowTintColor(), f.soundId(), f.volume(), f.pitch(), f.cooldownMs()));
                        rebuildWidgets();
                    }
                }
        ).bounds(rightX + 135, 50, 70, 18).build());

        // Row 2 (y=71): Keywords (comma-separated, or single pattern when Regex is ON)
        EditBox kwBox = new EditBox(this.font, rightX, 71, 205, 18, Component.literal("Keywords"));
        kwBox.setMaxLength(256);
        kwBox.setHint(Component.literal(current.regex() ? "Regex pattern..." : "Keywords (e.g. egg, dragon egg)"));
        kwBox.setValue(String.join(", ", current.keywords()));
        kwBox.setResponder(raw -> updateFinder(f -> new KeywordFinder(
                f.id(), f.name(), f.enabled(), parseKeywordsInput(raw, f.regex()), f.targetTabId(),
                f.routeMode(), f.wholeWord(), f.caseSensitive(), f.regex(), f.highlightColor(),
                f.rowTintColor(), f.soundId(), f.volume(), f.pitch(), f.cooldownMs())));
        addRenderableWidget(kwBox);

        // Row 3 (y=92): Target Tab cycler + MOVE/COPY toggle
        addRenderableWidget(Button.builder(
                Component.literal("Tab: " + resolveTabName(cfg, current.targetTabId())),
                btn -> {
                    KeywordFinder latest = getSelectedFinder();
                    if (latest != null && !cfg.tabs.isEmpty()) {
                        int idx = 0;
                        for (int i = 0; i < cfg.tabs.size(); i++) {
                            if (cfg.tabs.get(i).id().equals(latest.targetTabId())) {
                                idx = (i + 1) % cfg.tabs.size();
                                break;
                            }
                        }
                        String nextTabId = cfg.tabs.get(idx).id();
                        updateFinder(f -> new KeywordFinder(f.id(), f.name(), f.enabled(), f.keywords(), nextTabId,
                                f.routeMode(), f.wholeWord(), f.caseSensitive(), f.regex(), f.highlightColor(),
                                f.rowTintColor(), f.soundId(), f.volume(), f.pitch(), f.cooldownMs()));
                        btn.setMessage(Component.literal("Tab: " + resolveTabName(cfg, nextTabId)));
                    }
                }
        ).bounds(rightX, 92, 116, 18).build());

        addRenderableWidget(Button.builder(
                Component.literal("Mode: " + current.routeMode()),
                btn -> {
                    KeywordFinder latest = getSelectedFinder();
                    if (latest != null) {
                        RouteMode next = (latest.routeMode() == RouteMode.MOVE) ? RouteMode.COPY : RouteMode.MOVE;
                        updateFinder(f -> new KeywordFinder(f.id(), f.name(), f.enabled(), f.keywords(), f.targetTabId(),
                                next, f.wholeWord(), f.caseSensitive(), f.regex(), f.highlightColor(),
                                f.rowTintColor(), f.soundId(), f.volume(), f.pitch(), f.cooldownMs()));
                        btn.setMessage(Component.literal("Mode: " + next));
                    }
                }
        ).bounds(rightX + 120, 92, 85, 18).build());

        // Row 4 (y=113): Whole Word, Case Sensitive, Regex toggles
        addRenderableWidget(Button.builder(
                Component.literal("Word: " + (current.wholeWord() ? "ON" : "OFF")),
                btn -> {
                    KeywordFinder latest = getSelectedFinder();
                    if (latest != null) {
                        boolean next = !latest.wholeWord();
                        updateFinder(f -> new KeywordFinder(f.id(), f.name(), f.enabled(), f.keywords(), f.targetTabId(),
                                f.routeMode(), next, f.caseSensitive(), f.regex(), f.highlightColor(),
                                f.rowTintColor(), f.soundId(), f.volume(), f.pitch(), f.cooldownMs()));
                        btn.setMessage(Component.literal("Word: " + (next ? "ON" : "OFF")));
                    }
                }
        ).bounds(rightX, 113, 66, 18).build());

        addRenderableWidget(Button.builder(
                Component.literal("Case: " + (current.caseSensitive() ? "ON" : "OFF")),
                btn -> {
                    KeywordFinder latest = getSelectedFinder();
                    if (latest != null) {
                        boolean next = !latest.caseSensitive();
                        updateFinder(f -> new KeywordFinder(f.id(), f.name(), f.enabled(), f.keywords(), f.targetTabId(),
                                f.routeMode(), f.wholeWord(), next, f.regex(), f.highlightColor(),
                                f.rowTintColor(), f.soundId(), f.volume(), f.pitch(), f.cooldownMs()));
                        btn.setMessage(Component.literal("Case: " + (next ? "ON" : "OFF")));
                    }
                }
        ).bounds(rightX + 69, 113, 66, 18).build());

        addRenderableWidget(Button.builder(
                Component.literal("Regex: " + (current.regex() ? "ON" : "OFF")),
                btn -> {
                    KeywordFinder latest = getSelectedFinder();
                    if (latest != null) {
                        boolean next = !latest.regex();
                        updateFinder(f -> new KeywordFinder(f.id(), f.name(), f.enabled(), f.keywords(), f.targetTabId(),
                                f.routeMode(), f.wholeWord(), f.caseSensitive(), next, f.highlightColor(),
                                f.rowTintColor(), f.soundId(), f.volume(), f.pitch(), f.cooldownMs()));
                        rebuildWidgets();
                    }
                }
        ).bounds(rightX + 138, 113, 67, 18).build());

        // Row 5 (y=134): Highlight Color Hex + Optional Row Tint Hex
        EditBox hlBox = new EditBox(this.font, rightX + 34, 134, 52, 18, Component.literal("Highlight"));
        hlBox.setMaxLength(7);
        hlBox.setValue(String.format(Locale.ROOT, "#%06X", current.highlightColor() & 0xFFFFFF));
        hlBox.setResponder(hex -> {
            Integer parsed = tryParseHex(hex);
            if (parsed != null) {
                updateFinder(f -> new KeywordFinder(f.id(), f.name(), f.enabled(), f.keywords(), f.targetTabId(),
                        f.routeMode(), f.wholeWord(), f.caseSensitive(), f.regex(), parsed,
                        f.rowTintColor(), f.soundId(), f.volume(), f.pitch(), f.cooldownMs()));
            }
        });
        addRenderableWidget(hlBox);

        EditBox tintBox = new EditBox(this.font, rightX + 135, 134, 52, 18, Component.literal("Row Tint"));
        tintBox.setMaxLength(7);
        tintBox.setHint(Component.literal("None"));
        tintBox.setValue(current.rowTintColor() == null
                ? ""
                : String.format(Locale.ROOT, "#%06X", current.rowTintColor() & 0xFFFFFF));
        tintBox.setResponder(hex -> {
            if (hex.isBlank()) {
                updateFinder(f -> new KeywordFinder(f.id(), f.name(), f.enabled(), f.keywords(), f.targetTabId(),
                        f.routeMode(), f.wholeWord(), f.caseSensitive(), f.regex(), f.highlightColor(),
                        null, f.soundId(), f.volume(), f.pitch(), f.cooldownMs()));
            } else {
                Integer parsed = tryParseHex(hex);
                if (parsed != null) {
                    updateFinder(f -> new KeywordFinder(f.id(), f.name(), f.enabled(), f.keywords(), f.targetTabId(),
                            f.routeMode(), f.wholeWord(), f.caseSensitive(), f.regex(), f.highlightColor(),
                            parsed, f.soundId(), f.volume(), f.pitch(), f.cooldownMs()));
                }
            }
        });
        addRenderableWidget(tintBox);

        // Row 6 (y=155): Sound ID + [Test ♪] preview button
        EditBox soundBox = new EditBox(this.font, rightX, 155, 148, 18, Component.literal("Sound ID"));
        soundBox.setMaxLength(128);
        soundBox.setValue(current.soundId());
        soundBox.setResponder(snd -> updateFinder(f -> new KeywordFinder(
                f.id(), f.name(), f.enabled(), f.keywords(), f.targetTabId(),
                f.routeMode(), f.wholeWord(), f.caseSensitive(), f.regex(), f.highlightColor(),
                f.rowTintColor(), snd.trim(), f.volume(), f.pitch(), f.cooldownMs())));
        addRenderableWidget(soundBox);

        addRenderableWidget(Button.builder(Component.literal("Test ♪"), btn -> {
            KeywordFinder latest = getSelectedFinder();
            if (latest != null) {
                ChatHopperClient.getSoundPlayer().playPreview(latest);
            }
        }).bounds(rightX + 152, 155, 53, 18).build());

        // Row 7 (y=176): Volume, Pitch, and Cooldown sliders
        addRenderableWidget(new SimpleSlider(rightX, 176, 66, 18, "Vol",
                current.volume(), 0.0, 1.0, false,
                val -> updateFinder(f -> new KeywordFinder(f.id(), f.name(), f.enabled(), f.keywords(), f.targetTabId(),
                        f.routeMode(), f.wholeWord(), f.caseSensitive(), f.regex(), f.highlightColor(),
                        f.rowTintColor(), f.soundId(), (float) val, f.pitch(), f.cooldownMs()))));

        addRenderableWidget(new SimpleSlider(rightX + 69, 176, 66, 18, "Pitch",
                current.pitch(), 0.5, 2.0, false,
                val -> updateFinder(f -> new KeywordFinder(f.id(), f.name(), f.enabled(), f.keywords(), f.targetTabId(),
                        f.routeMode(), f.wholeWord(), f.caseSensitive(), f.regex(), f.highlightColor(),
                        f.rowTintColor(), f.soundId(), f.volume(), (float) val, f.cooldownMs()))));

        addRenderableWidget(new SimpleSlider(rightX + 138, 176, 67, 18, "CD(s)",
                current.cooldownMs() / 1000.0, 0.0, 10.0, false,
                val -> updateFinder(f -> new KeywordFinder(f.id(), f.name(), f.enabled(), f.keywords(), f.targetTabId(),
                        f.routeMode(), f.wholeWord(), f.caseSensitive(), f.regex(), f.highlightColor(),
                        f.rowTintColor(), f.soundId(), f.volume(), f.pitch(), (int) Math.round(val * 1000.0)))));
    }

    private interface FinderUpdater {
        KeywordFinder apply(KeywordFinder current);
    }

    private void updateFinder(FinderUpdater updater) {
        KeywordFinder latest = getSelectedFinder();
        if (latest != null) {
            replaceSelectedFinder(updater.apply(latest));
        }
    }

    private void replaceSelectedFinder(KeywordFinder updated) {
        ModConfig cfg = ChatHopperClient.getConfig();
        for (int i = 0; i < cfg.finders.size(); i++) {
            if (cfg.finders.get(i).id().equals(updated.id())) {
                cfg.finders.set(i, updated);
                ChatHopperClient.getMatcher().rebuild(cfg.finders);
                break;
            }
        }
    }

    private void createNewFinder() {
        String rawName = (newFinderNameBox == null) ? "" : newFinderNameBox.getValue().trim();
        String id = rawName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_");
        if (id.isEmpty()) return;

        ModConfig cfg = ChatHopperClient.getConfig();
        if (cfg.finders.stream().anyMatch(f -> f.id().equals(id))) return;

        cfg.finders.add(KeywordFinder.simple(id, rawName, List.of(rawName), "alerts", RouteMode.MOVE));
        selectedFinderId = id;
        ChatHopperClient.saveAndRebuild();
        rebuildWidgets();
    }

    private void deleteSelectedFinder() {
        KeywordFinder target = getSelectedFinder();
        if (target == null) return;

        ChatHopperClient.getConfig().finders.removeIf(f -> f.id().equals(target.id()));
        selectedFinderId = "";
        ChatHopperClient.saveAndRebuild();
        rebuildWidgets();
    }

    private KeywordFinder getSelectedFinder() {
        return ChatHopperClient.getConfig().finders.stream()
                .filter(f -> f.id().equals(selectedFinderId))
                .findFirst()
                .orElse(null);
    }

    private static String resolveTabName(ModConfig cfg, String tabId) {
        return cfg.tabs.stream()
                .filter(t -> t.id().equals(tabId))
                .map(TabConfig::name)
                .findFirst()
                .orElse(tabId);
    }

    private static List<String> parseKeywordsInput(String raw, boolean isRegex) {
        if (raw == null || raw.isBlank()) return List.of();
        if (isRegex) return List.of(raw.trim());
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static Integer tryParseHex(String raw) {
        if (raw == null) return null;
        String clean = raw.trim();
        if (clean.startsWith("#")) clean = clean.substring(1);
        if (clean.length() != 6) return null;
        try {
            return Integer.parseUnsignedInt(clean, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int centerX = this.width / 2;

        graphics.drawCenteredString(this.font, this.title, centerX, 8, 0xFFFFFFFF);

        if (activeSection == Section.TABS) {
            int rightX = centerX - 35;
            graphics.drawString(this.font, "Tab Name:", rightX, 55, 0xFFCCCCCC, true);
            graphics.drawString(this.font, "Accent Hex:", rightX, 157, 0xFFCCCCCC, true);

            TabConfig current = getSelectedTab();
            if (current != null) {
                int rgb = current.format().accentColor() & 0xFFFFFF;
                int swatchX = rightX + 186;
                graphics.fill(swatchX - 1, 151, swatchX + 19, 171, 0xFFFFFFFF);
                graphics.fill(swatchX, 152, swatchX + 18, 170, 0xFF000000 | rgb);
            }
        } else {
            KeywordFinder current = getSelectedFinder();
            if (current == null) {
                graphics.drawCenteredString(this.font,
                        Component.literal("No Keyword Finders yet — add one on the bottom-left!"),
                        centerX, 95, 0xFFAAAAAA);
            } else {
                int rightX = centerX - 35;
                graphics.drawString(this.font, "Name:", rightX, 55, 0xFFCCCCCC, true);
                graphics.drawString(this.font, "Color:", rightX, 139, 0xFFCCCCCC, true);
                graphics.drawString(this.font, "Tint:", rightX + 108, 139, 0xFFCCCCCC, true);

                // Highlight color swatch
                int hlRgb = current.highlightColor() & 0xFFFFFF;
                graphics.fill(rightX + 87, 134, rightX + 103, 152, 0xFFFFFFFF);
                graphics.fill(rightX + 88, 135, rightX + 102, 151, 0xFF000000 | hlRgb);

                // Optional row tint swatch
                if (current.rowTintColor() != null) {
                    int tintRgb = current.rowTintColor() & 0xFFFFFF;
                    graphics.fill(rightX + 188, 134, rightX + 205, 152, 0xFFFFFFFF);
                    graphics.fill(rightX + 189, 135, rightX + 204, 151, 0xFF000000 | tintRgb);
                }

                // Live Regex syntax validation warning
                String regexErr = ChatHopperClient.getMatcher().getValidationErrors().get(current.id());
                if (regexErr != null) {
                    graphics.drawString(this.font, "Invalid Regex: " + regexErr, rightX, 198, 0xFFFF5555, true);
                }
            }
        }
    }

    @Override
    public void onClose() {
        ChatHopperClient.saveAndRebuild();
        if (this.minecraft != null) {
            this.minecraft.setScreen(parent);
        }
    }

    private static final class SimpleSlider extends AbstractSliderButton {
        private final String labelPrefix;
        private final double min;
        private final double max;
        private final int stepSize; // 0 = 0.01 float steps, >=1 = integer multiple step
        private final DoubleConsumer onChanged;

        SimpleSlider(int x, int y, int width, int height, String labelPrefix,
                     double current, double min, double max, boolean integerSteps,
                     DoubleConsumer onChanged) {
            this(x, y, width, height, labelPrefix, current, min, max, integerSteps ? 1 : 0, onChanged);
        }

        SimpleSlider(int x, int y, int width, int height, String labelPrefix,
                     double current, double min, double max, int stepSize,
                     DoubleConsumer onChanged) {
            super(x, y, width, height, Component.empty(),
                    Math.clamp((current - min) / (max - min), 0.0, 1.0));
            this.labelPrefix = labelPrefix;
            this.min = min;
            this.max = max;
            this.stepSize = Math.max(0, stepSize);
            this.onChanged = onChanged;
            updateMessage();
        }

        private double realValue() {
            double v = min + (this.value * (max - min));
            if (stepSize >= 1) {
                return Math.clamp(Math.rint(v / stepSize) * stepSize, min, max);
            }
            return Math.round(v * 100.0) / 100.0;
        }

        @Override
        protected void updateMessage() {
            double v = realValue();
            String text = (stepSize >= 1) ? Integer.toString((int) v) : String.format(Locale.ROOT, "%.2f", v);
            setMessage(Component.literal(labelPrefix + ": " + text));
        }

        @Override
        protected void applyValue() {
            onChanged.accept(realValue());
        }
    }
}