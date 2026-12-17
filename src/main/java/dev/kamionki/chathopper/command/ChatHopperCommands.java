package dev.kamionki.chathopper.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.kamionki.chathopper.ChatHopperClient;
import dev.kamionki.chathopper.config.KeywordFinder;
import dev.kamionki.chathopper.config.ModConfig;
import dev.kamionki.chathopper.config.RouteMode;
import dev.kamionki.chathopper.config.TabConfig;
import dev.kamionki.chathopper.config.TabFormat;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class ChatHopperCommands { private ChatHopperCommands() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(
                    ClientCommandManager.literal("chathopper")
                            .then(ClientCommandManager.literal("test")
                                    .then(ClientCommandManager.argument("message", StringArgumentType.greedyString())
                                            .executes(context -> {
                                                String rawText = StringArgumentType.getString(context, "message");
                                                Component simulated = Component.literal(rawText);

                                                if (ChatHopperClient.handleIncomingMessage(simulated)) {
                                                    Minecraft.getInstance().gui.getChat().addMessage(simulated);
                                                }
                                                return Command.SINGLE_SUCCESS;
                                            })
                                    )
                            )
                            .then(ClientCommandManager.literal("testrich")
                                    .executes(context -> {
                                        Component hoverCard = Component.empty()
                                                .append(Component.literal("[Ascendant] ").withStyle(ChatFormatting.GRAY))
                                                .append(Component.literal("FreeKit\n").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                                                .append(Component.literal("$ Money: ").withStyle(ChatFormatting.GREEN))
                                                .append(Component.literal("$7,500\n").withStyle(ChatFormatting.WHITE))
                                                .append(Component.literal("K/D: ").withStyle(ChatFormatting.GRAY))
                                                .append(Component.literal("0/0\n").withStyle(ChatFormatting.WHITE))
                                                .append(Component.literal("First Joined: ").withStyle(ChatFormatting.AQUA))
                                                .append(Component.literal("1373d 9h ago\n\n").withStyle(ChatFormatting.WHITE))
                                                .append(Component.literal("Click to Message FreeKit").withStyle(ChatFormatting.WHITE, ChatFormatting.UNDERLINE));

                                        Style playerTagStyle = Style.EMPTY
                                                .withColor(ChatFormatting.YELLOW)
                                                .withHoverEvent(new HoverEvent.ShowText(hoverCard))
                                                .withClickEvent(new ClickEvent.SuggestCommand("/msg FreeKit "))
                                                .withInsertion("FreeKit");

                                        Style commandTagStyle = Style.EMPTY
                                                .withColor(ChatFormatting.AQUA)
                                                .withUnderlined(true)
                                                .withHoverEvent(new HoverEvent.ShowText(
                                                        Component.literal("Click to run /chathopper list").withStyle(ChatFormatting.GREEN)
                                                ))
                                                .withClickEvent(new ClickEvent.RunCommand("/chathopper list"));

                                        MutableComponent richMessage = Component.empty()
                                                .append(Component.literal("[Voter] ").withStyle(ChatFormatting.YELLOW))
                                                .append(Component.literal("[Ascendant] FreeKit").withStyle(playerTagStyle))
                                                .append(Component.literal(": selling 1 dragon egg! ").withStyle(ChatFormatting.WHITE))
                                                .append(Component.literal("[/chathopper list]").withStyle(commandTagStyle));

                                        ChatHopperClient.handleIncomingMessage(richMessage);
                                        return Command.SINGLE_SUCCESS;
                                    })
                            )
                            .then(ClientCommandManager.literal("list")
                                    .executes(context -> {
                                        ModConfig cfg = ChatHopperClient.getConfig();
                                        ChatHopperClient.sendFeedback("Tabs (" + cfg.tabs.size() + "), Finders (" + cfg.finders.size() + "):");
                                        for (KeywordFinder f : cfg.finders) {
                                            String err = ChatHopperClient.getMatcher().getValidationErrors().get(f.id());
                                            String status = (err != null) ? " [INVALID REGEX: " + err + "]" : "";
                                            ChatHopperClient.sendFeedback(" - " + f.id() + " -> " + f.targetTabId()
                                                    + " (" + f.routeMode() + "): " + f.keywords() + status);
                                        }
                                        return Command.SINGLE_SUCCESS;
                                    })
                            )
                            .then(ClientCommandManager.literal("reload")
                                    .executes(context -> {
                                        ChatHopperClient.reloadConfig();
                                        ChatHopperClient.sendFeedback("Reloaded chathopper.json.");
                                        return Command.SINGLE_SUCCESS;
                                    })
                            )
                            .then(ClientCommandManager.literal("tab")
                                    .then(ClientCommandManager.literal("create")
                                            .then(ClientCommandManager.argument("name", StringArgumentType.greedyString())
                                                    .executes(context -> {
                                                        String name = StringArgumentType.getString(context, "name").trim();
                                                        String id = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_");
                                                        if (id.isEmpty()) {
                                                            ChatHopperClient.sendFeedback("Invalid tab name.");
                                                            return Command.SINGLE_SUCCESS;
                                                        }
                                                        ModConfig cfg = ChatHopperClient.getConfig();
                                                        if (cfg.tabs.stream().anyMatch(t -> t.id().equals(id))) {
                                                            ChatHopperClient.sendFeedback("Tab '" + id + "' already exists!");
                                                            return Command.SINGLE_SUCCESS;
                                                        }
                                                        cfg.tabs.add(new TabConfig(id, name, true, TabFormat.defaultAlerts()));
                                                        cfg.windows.getFirst().tabIds.add(id);
                                                        ChatHopperClient.saveAndRebuild();
                                                        ChatHopperClient.sendFeedback("Created tab '" + name + "' (id: " + id + ").");
                                                        return Command.SINGLE_SUCCESS;
                                                    })
                                            )
                                    )
                            )
                            .then(ClientCommandManager.literal("finder")
                                    .then(ClientCommandManager.literal("add")
                                            .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                                    .then(ClientCommandManager.argument("targetTab", StringArgumentType.word())
                                                            .then(ClientCommandManager.argument("mode", StringArgumentType.word())
                                                                    .then(ClientCommandManager.argument("keywords", StringArgumentType.greedyString())
                                                                            .executes(context -> {
                                                                                String name = StringArgumentType.getString(context, "name");
                                                                                String targetTab = StringArgumentType.getString(context, "targetTab");
                                                                                String modeStr = StringArgumentType.getString(context, "mode");
                                                                                String rawKeywords = StringArgumentType.getString(context, "keywords");

                                                                                RouteMode mode = "copy".equalsIgnoreCase(modeStr)
                                                                                        ? RouteMode.COPY
                                                                                        : RouteMode.MOVE;

                                                                                List<String> keywords = Arrays.stream(rawKeywords.split(","))
                                                                                        .map(String::trim)
                                                                                        .filter(s -> !s.isEmpty())
                                                                                        .toList();

                                                                                if (keywords.isEmpty()) {
                                                                                    ChatHopperClient.sendFeedback("Provide at least one keyword!");
                                                                                    return Command.SINGLE_SUCCESS;
                                                                                }

                                                                                String id = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_");
                                                                                ModConfig cfg = ChatHopperClient.getConfig();
                                                                                cfg.finders.removeIf(f -> f.id().equals(id));
                                                                                cfg.finders.add(KeywordFinder.simple(id, name, keywords, targetTab, mode));
                                                                                ChatHopperClient.saveAndRebuild();

                                                                                ChatHopperClient.sendFeedback("Saved finder '" + name + "' with keywords " + keywords);
                                                                                return Command.SINGLE_SUCCESS;
                                                                            })
                                                                    )
                                                            )
                                                    )
                                            )
                                    )
                                    .then(ClientCommandManager.literal("remove")
                                            .then(ClientCommandManager.argument("id", StringArgumentType.word())
                                                    .executes(context -> {
                                                        String id = StringArgumentType.getString(context, "id");
                                                        boolean removed = ChatHopperClient.getConfig().finders.removeIf(f -> f.id().equals(id));
                                                        if (removed) {
                                                            ChatHopperClient.saveAndRebuild();
                                                            ChatHopperClient.sendFeedback("Removed finder '" + id + "'.");
                                                        } else {
                                                            ChatHopperClient.sendFeedback("No finder found with id '" + id + "'.");
                                                        }
                                                        return Command.SINGLE_SUCCESS;
                                                    })
                                            )
                                    )
                            )
            );
        });
    }
}