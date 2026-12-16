# ChatHopper Design Specification

**Date:** 2026-12-16  
**Mod Name / ID:** ChatHopper (`chathopper`)  
**Target Platform:** Minecraft 1.21.11 (Client-Side Fabric Mod)  
**Toolchain:** Java 21, Mojang Official Mappings (`loom.officialMojangMappings()`), Fabric Loader 0.18.1+, Fabric API `0.141.4+1.21.11` (or latest 1.21.11 release), Fabric Loom `1.14+`  
**Development Mode:** Interactive Coach (the developer writes each file step by step in IntelliJ IDEA across 4 playable milestones)

---

## 1. Overview & Goals

ChatHopper is a strictly client-side Fabric mod that listens to incoming player and server chat messages, scans them against user-defined Keyword Finders, highlights matched keywords in-place, plays configurable client-side alert sounds, and routes messages into customizable chat tabs or popped-out floating chat boxes.

### Core Capabilities
- **Multiple Keyword Finders:** Create any number of independent finders, each with its own keyword list, target tab, `MOVE` or `COPY` routing behavior, matching options (case-sensitive, whole-word, regex), highlight color, optional row background tint, and alert sound with spam cooldown.
- **Multiple Tabs & Pop-out Windows:** A unified `ChatWindow` system powers both the tabbed main chat panel (defaulting to `All` and `Alerts`) and any tabs popped out into separate floating chat boxes on the HUD.
- **Window & Format Controls:** Drag to move, drag corner handle to resize, collapse/expand with unread counters, and reformat per tab (text scale, background opacity, line spacing, fade-out timer, timestamps, accent color).
- **Client-Side Only & Server-Safe:** Uses Fabric's `ClientReceiveMessageEvents`, `HudElementRegistry`, and `ClientCommandRegistrationCallback`. No network packets are sent to multiplayer servers when inspecting chat or running `/chathopper` commands.

---

## 2. Package Architecture & Data Model

Base package: `dev.chathopper` (or the group ID chosen in the Fabric template generator, e.g., `com.<name>.chathopper`).

```text
dev.chathopper
├── ChatHopperClient.java          # ClientModInitializer: config, events, HUD, keybind, commands
├── config/
│   ├── RouteMode.java             # enum { MOVE, COPY }
│   ├── KeywordFinder.java         # record defining matching, routing, highlight, and sound rules
│   ├── TabFormat.java             # record defining per-tab visual formatting
│   ├── TabConfig.java             # record defining tab identity + TabFormat
│   ├── WindowLayout.java          # class storing window geometry, collapse state, and docked tab IDs
│   ├── ModConfig.java             # top-level serializable config + safe defaults factory
│   └── ConfigManager.java         # Gson load/save at config/chathopper.json
├── core/                          # Pure Java logic + Component models (no HUD/OpenGL imports)
│   ├── MatchSpan.java             # record(int start, int end, KeywordFinder finder)
│   ├── KeywordMatcher.java        # Pattern compilation, error capture, span matching
│   ├── ComponentHighlighter.java  # Style-preserving span recoloring & bolding
│   ├── ChatMessage.java           # record(Component content, Instant receivedAt, long receivedTicks, Integer rowTintColor)
│   ├── ChatTab.java               # Tab runtime state: capped buffer (200), scrollOffset, unreadCount
│   ├── ChatRouter.java            # Routes messages across tabs based on MOVE/COPY semantics
│   └── AlertSoundPlayer.java      # Registry lookup + per-finder cooldown + client UI sound playback
├── hud/
│   ├── ChatWindow.java            # Unified renderer & hit-tester for main and pop-out windows
│   └── ChatWindowManager.java     # Owns ChatWindows, registers with HudElementRegistry, handles screen input
├── mixin/
│   └── ChatScreenMixin.java       # ~15-line Mixin forwarding mouseDragged/mouseReleased from ChatScreen
├── command/
│   └── ChatHopperCommands.java    # /chathopper client commands (test, list, tab, finder, reload)
└── ui/
    └── SettingsScreen.java        # Custom Fabric Screen for managing finders, tabs, and formatting
```

### Key Data Records & Defaults
1. **`KeywordFinder` (`record`)**
   - `String id`, `String name`, `boolean enabled`
   - `List<String> keywords`
   - `String targetTabId` (e.g., `"alerts"`, `"egg_alerts"`)
   - `RouteMode routeMode` (defaults to `RouteMode.MOVE`)
   - `boolean wholeWord`, `boolean caseSensitive`, `boolean regex`
   - `int highlightColor` (RGB hex, e.g., `0xFFD700`)
   - `Integer rowTintColor` (nullable ARGB background tint)
   - `String soundId` (e.g., `"minecraft:entity.experience_orb.pickup"`), `float volume`, `float pitch`, `int cooldownMs` (default `1000`)

2. **`TabFormat` (`record`)**
   - `float textScale` (`0.5f`–`1.5f`, default `1.0f`)
   - `float bgOpacity` (`0.0f`–`1.0f`, default `0.5f`)
   - `int lineSpacing` (`0`–`6`, default `1`)
   - `int fadeSeconds` (`0` = always visible; default `10` for `main`, `0` for popped-out alert boxes)
   - `boolean showTimestamps` (default `false` for `main`, `true` for `alerts`)
   - `int accentColor` (RGB hex for tab highlight & unread badge)

3. **`TabConfig` (`record`) & `WindowLayout`**
   - `TabConfig`: `String id`, `String name`, `boolean removable`, `TabFormat format`.
   - `WindowLayout`: `String id`, `int x`, `int y`, `int width`, `int height`, `boolean collapsed`, `List<String> tabIds`, `String activeTabId`.
   - Default layout creates one main `WindowLayout` (`320×180`, bottom-left above hotbar) containing two tabs: `main` (`"All"`, `removable = false`) and `alerts` (`"Alerts"`, `removable = false`).
   - Popping a tab out moves its `tabId` from the main `WindowLayout` into a new single-tab `WindowLayout`; docking moves it back.

4. **`ConfigManager` Persistence**
   - File location: `FabricLoader.getInstance().getConfigDir().resolve("chathopper.json")`.
   - Uses Minecraft's bundled **Gson** (`setPrettyPrinting()`).
   - Writes atomically to `chathopper.json.tmp` followed by `Files.move(..., StandardCopyOption.REPLACE_EXISTING)`.
   - If parsing fails due to manual JSON edits, backs up the broken file to `chathopper.json.bak`, logs the error, and loads safe defaults.

---

## 3. Message Pipeline, Routing & Edge Cases

### Pipeline Flow
1. **Receive (`ClientReceiveMessageEvents.ALLOW_CHAT` & `ALLOW_GAME`):**
   - Ignore `ALLOW_GAME` when `overlay == true` (action-bar messages above the hotbar are skipped).
   - Ignore internal messages emitted while ChatHopper's `isInternalFeedback` flag is active so `/chathopper` output never triggers keyword alerts.
2. **Match (`KeywordMatcher`):**
   - Pre-compiles regex `Pattern`s whenever config loads or updates. When `regex == false`, each keyword is escaped with `Pattern.quote(...)`.
   - Evaluates enabled finders against `message.getString()`, collecting `MatchSpan` ranges `[start, end)` in finder order.
3. **Highlight (`ComponentHighlighter`):**
   - Walks the original `Component`'s styled runs (`visit`), preserving sender colors, `ClickEvent`s, and `HoverEvent`s.
   - Splits runs at matched boundaries and applies `finder.highlightColor()` + bold (`withBold(true)`). If two finders match overlapping characters, the earlier finder in the config list wins that character span.
   - Selects `rowTintColor` from the first matching finder that defines a non-null tint.
4. **Route (`ChatRouter`):**
   - **0 matches:** Append original message to `main`.
   - **1+ matches:** Append highlighted `ChatMessage` to every unique `targetTabId` among matching finders (capped at `200` messages per `ChatTab`). Increment `unreadCount` on any target tab that is not currently both active and uncollapsed.
   - **Main tab rule:** `main` also receives the highlighted message if and only if **all** matching finders use `RouteMode.COPY`. If **any** matching finder uses `RouteMode.MOVE`, `main` omits it.
5. **Sound (`AlertSoundPlayer`) & Suppression:**
   - Plays each matching finder's sound locally via `SimpleSoundInstance.forUI(...)` if `System.currentTimeMillis() - lastPlayedMs >= finder.cooldownMs()`.
   - Once Milestone 3's custom HUD is active, `ALLOW_CHAT` / `ALLOW_GAME` returns `false` so vanilla `ChatComponent` does not double-render underneath ChatHopper.

### Error Handling & Edge Cases
| Scenario | Handling |
| :--- | :--- |
| Invalid regex syntax in a finder | Catch `PatternSyntaxException` during compile; store error string for UI/command display; skip that finder safely without crashing. |
| Finder points to a deleted `targetTabId` | Fall back to the default `alerts` tab (re-creating `alerts` in memory if needed) and log a warning. |
| Unknown `soundId` | Validate against `BuiltInRegistries.SOUND_EVENT`; fall back to `SoundEvents.EXPERIENCE_ORB_PICKUP`. |
| Corrupt `chathopper.json` | Copy to `chathopper.json.bak`, log error, and initialize default config (`main` + `alerts`). |
| Typo in `/chathopper` command on a server | Valid `/chathopper` commands are handled 100% client-side with zero packets sent. Use Tab-autocomplete or the `[⚙]` button / keybind to avoid misspelled commands reaching server chat. |

---

## 4. HUD Interaction, Commands & Settings UI

### `ChatWindow` & `ChatWindowManager`
- **HUD Layering:** Registered via `HudElementRegistry` (replacing `VanillaHudElements.CHAT`), rendering every `WindowLayout` using its active tab's `TabFormat`.
- **Closed Chat View:** Displays visible (non-faded) wrapped lines (`ComponentRenderUtils.wrapComponents`), optional `HH:mm` timestamps, row background tints, and compact unread pills (e.g., `Egg Alerts (2)`) when collapsed or on inactive tabs.
- **Open Chat View (`ChatScreen`):** Reveals full interactive window chrome on each window:
  - Tab strip (click to switch tab and clear `unreadCount`)
  - Pop-out `[↗]` / Dock `[↙]` button
  - Collapse `[-]` / Expand `[+]` button
  - Settings `[⚙]` button (opens `SettingsScreen`)
  - Draggable title bar (move window) and bottom-right resize grip (minimum `120×40`, clamped to scaled screen bounds)
  - Mouse-wheel scrolling over any hovered window, plus hover `Style` inspection for clickable links and tooltips.
- **Input Wiring:** `ScreenEvents` / `ScreenMouseEvents` handle clicks and scroll events; `ChatScreenMixin` forwards `mouseDragged` and `mouseReleased` for smooth drag/resize.

### Client Commands (`/chathopper`) & Keybind
- `/chathopper test "<message>"` — injects a simulated message into the ChatHopper pipeline for offline singleplayer testing.
- `/chathopper list` — lists configured tabs and keyword finders.
- `/chathopper tab create <name>` / `/chathopper tab popout <tabId>` — quick tab management.
- `/chathopper finder add <name> <targetTab> <move|copy> <keywords...>` — quick rule creation in Milestones 2–3.
- `/chathopper reload` — reloads `config/chathopper.json` from disk.
- **Keybind (Milestone 4):** Registered via `KeyBindingHelper` (default unbound or `O` / configurable in Controls) to open `SettingsScreen` directly without typing a command.

---

## 5. Testing & Verification Plan

1. **Automated Unit Tests (`src/test/java`, JUnit 5):**
   - `KeywordMatcherTest`: substring matching, case-sensitivity toggle, whole-word boundaries (`egg` matches `"1 egg"` and ignores `"eggplant"`), regex matching, invalid regex error isolation, and overlapping match spans.
   - `ChatRouterTest`: single `MOVE`, single `COPY`, multi-finder mixed `MOVE` + `COPY` (verifying `main` omits and all matched tabs receive), deleted target tab fallback, unread badge increments, and 200-message ring buffer cap.
2. **In-Game Verification (every milestone):**
   - Launch via Gradle `runClient` from IntelliJ IDEA and test in singleplayer using `/chathopper test "..."` plus real chat messages.
   - Verify milestone-specific behavior: console logs (M1), highlights + sound cooldowns + JSON persistence (M2), tab switching + unread counts + pop-out rendering (M3), and drag/resize/collapse/format/`SettingsScreen` persistence across restarts (M4).

---

## 6. 4-Milestone Interactive Coaching Roadmap

1. **Milestone 1 — Toolchain & First Chat Listener**
   - Generate and open the official Fabric 1.21.11 template (Mojang Official Mappings) in IntelliJ IDEA using Java 21.
   - Boot the game via `runClient`.
   - Implement `ChatHopperClient` (`ClientReceiveMessageEvents`) and `/chathopper test` (`ClientCommandRegistrationCallback`).
2. **Milestone 2 — Keyword Engine, Highlight, Ding & JSON Config**
   - Implement `config/` records (`RouteMode`, `KeywordFinder`, `TabFormat`, `TabConfig`, `WindowLayout`, `ModConfig`, `ConfigManager`).
   - Implement `KeywordMatcher` + JUnit 5 tests, `ComponentHighlighter`, `AlertSoundPlayer`, and `/chathopper finder` commands.
3. **Milestone 3 — Tabbed Chat HUD & Pop-out Windows**
   - Implement `ChatMessage`, `ChatTab`, `ChatRouter` + JUnit 5 tests.
   - Implement `ChatWindow` and `ChatWindowManager` via `HudElementRegistry` (replacing `VanillaHudElements.CHAT`) with tab switching, unread badges, scrolling, and pop-out windows.
4. **Milestone 4 — Move/Resize/Collapse, Reformatting & Settings GUI**
   - Add `ChatScreenMixin` for drag-to-move and corner drag-to-resize, plus collapse toggles and full `TabFormat` rendering.
   - Build `SettingsScreen` (plus `[⚙]` chat bar button, Controls keybind, and optional Mod Menu entrypoint).
