# ChatHopper

A lightweight, client-side **Fabric** mod for **Minecraft 1.21.11** that scans incoming chat for keywords or regex patterns, highlights matches, plays configurable alert sounds, and routes messages into custom chat tabs or floating HUD alert boxes.

Built purely on official Fabric APIs (**zero Mixins**, **zero external libraries**, and **zero packets sent to multiplayer servers**).

---

## Features

- **Multiple Keyword Finders**
  - Match comma-separated keywords or full **Regular Expressions (Regex)** with live syntax validation.
  - Per-finder toggles for **Whole Word**, **Case Sensitive**, and **Regex** matching.
  - Choose **`MOVE`** (routes matched messages out of `All` into the target tab) or **`COPY`** (keeps a highlighted copy in `All` as well).
  - Customize **keyword highlight hex color** (preserving original message click/hover events and sender colors) plus an optional **row background tint**.
- **Configurable Audio Alerts**
  - Pick any Minecraft sound ID (default: `minecraft:entity.experience_orb.pickup`) with per-finder **Volume**, **Pitch**, **Cooldown** (anti-spam), and an in-menu **`Test ♪`** preview button.
- **Multi-Tab Chat & Pop-Out Floating Windows**
  - Ships with **`All`** and **`Alerts`** tabs out of the box; create as many custom tabs as you want (e.g., `Egg Alerts`, `Trades`, `Coords`).
  - Unread alert badges (e.g., `Egg Alerts (2)`) stay visible even while chat is closed or collapsed.
  - Click **`↗`** on any non-main tab to pop it out into its own independent floating HUD window, or **`↙`** to dock it back into the main chat bar.
- **Full Vanilla Chat Interactivity**
  - Hover over player names, items, or entities in **any** tab or popped-out box to see multi-line server hover cards, weapon/item lore tooltips, and pointing-hand cursor indicators (`HoverEvent`).
  - Left-click interactive chat elements to suggest commands (e.g. `/msg Player `), run server/client commands (`/duel`, `/rtp`), copy text, or open links (`ClickEvent`), and `Shift` + Left-Click to insert player names at your cursor (`Style#getInsertion`).
- **Move, Resize, Collapse & Reformat**
  - Open chat (`T` / `/`) to drag any window by its **`::`** header grip, resize width & height from the **gold bottom-right corner** with real-time line reflow, or collapse/expand via **`-` / `+`**.
  - Per-tab formatting controls: **Text Scale** (`0.50x`–`1.50x`), **Background Opacity**, **Line Spacing**, **Fade-Out Timer** (`0` = always visible, up to `30s`), **Max History** (`50`–`5000` messages), **Timestamps** (`[HH:mm]`), and **Tab Accent Color**.
- **Lightweight by Design**
  - Event-driven matching using single-pass pre-compiled `Pattern`s (never runs in tick or render loops).
  - Revision-cached wrapped display lines so rendering at high FPS performs zero per-frame text wrapping allocations.

---

## Requirements & Installation

- **Minecraft:** `1.21.11`
- **Mod Loader:** [Fabric Loader](https://fabricmc.net/) `0.20.1` or newer
- **Dependencies:** [Fabric API](https://modrinth.com/mod/fabric-api) for `1.21.11`
- **Java:** `21` or newer

Drop `chathopper-1.0.0.jar` alongside **Fabric API** into your `.minecraft/mods` folder.

---

## In-Game Usage

### Settings GUI & Window Controls
- Press **`O`** *(rebindable under **Options → Controls → Key Binds → ChatHopper**)* or open chat (`T`) and click **`⚙`** on the main chat header to open **ChatHopper Settings**:
  - **Tabs & Formatting:** Create/delete tabs and adjust scale, opacity, spacing, fade timer, max message history (`50`–`5000`), timestamps, and accent hex color.
  - **Keyword Finders:** Create/delete finders, configure keywords or regex patterns, pick target tabs and `MOVE`/`COPY` mode, customize colors/tints, and test alert sounds.
- While chat (`T`) is open:
  - **Switch Tabs:** Left-click any tab pill.
  - **Move Window:** Drag the **`::`** handle or empty header bar space.
  - **Resize Window:** Drag the gold bottom-right corner grip.
  - **Pop Out / Dock:** Click **`↗`** to pop the active tab into a floating box, or **`↙`** on a floating box to dock it back.
  - **Collapse / Expand:** Click **`-`** or **`+`**.

### Client Commands (`/chathopper`)
All `/chathopper` commands are registered locally via Fabric's client command dispatcher — **no command packets are sent to the server**:

```text
/chathopper test <message>                              # Simulate an incoming chat message locally
/chathopper testrich                                    # Simulate an interactive message with hover card & click actions
/chathopper list                                        # List configured tabs and keyword finders
/chathopper tab create <name>                           # Create a new chat tab
/chathopper finder add <name> <tab> <move|copy> <kws>   # Add/update a finder (comma-separated keywords)
/chathopper finder remove <id>                          # Remove a finder by ID
/chathopper reload                                      # Reload config/chathopper.json from disk
```

---

## Configuration

Settings and window layouts are stored automatically at `.minecraft/config/chathopper.json`.
- Saves use atomic `.tmp` writes so crashes or power loss cannot leave a half-written file.
- If manual edits introduce invalid JSON syntax, ChatHopper backs up the broken file to `chathopper.json.bak` and loads safe defaults.

---

## Building from Source

> **Note:** Fabric Loom `1.20` requires running the Gradle daemon on **JDK 25+**, while the build script automatically cross-compiles mod bytecode to **Java 21** (`options.release = 21`).

```powershell
# Run JUnit 5 unit tests (KeywordMatcher & ChatRouter)
.\gradlew.bat test

# Build the distributable mod JAR (output in build/libs/)
.\gradlew.bat build
```

---

## License

Released under the [CC0-1.0 Universal](LICENSE) license.
