package dev.kamionki.chathopper;

import com.mojang.blaze3d.platform.InputConstants;

import dev.kamionki.chathopper.command.ChatHopperCommands;
import dev.kamionki.chathopper.config.ConfigManager;
import dev.kamionki.chathopper.config.ModConfig;
import dev.kamionki.chathopper.core.AlertSoundPlayer;
import dev.kamionki.chathopper.core.ComponentHighlighter;
import dev.kamionki.chathopper.core.KeywordMatcher;
import dev.kamionki.chathopper.core.ChatMessage;
import dev.kamionki.chathopper.core.ChatRouter;
import dev.kamionki.chathopper.hud.ChatWindowManager;
import dev.kamionki.chathopper.ui.SettingsScreen;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ChatHopperClient implements ClientModInitializer {
	public static final String MOD_ID = "chathopper";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static boolean sendingFeedback = false;
	private static final ConfigManager CONFIG_MANAGER = new ConfigManager();
	private static final KeywordMatcher MATCHER = new KeywordMatcher();
	private static final AlertSoundPlayer SOUND_PLAYER = new AlertSoundPlayer();
	private static final ChatRouter CHAT_ROUTER = new ChatRouter();
	private static final ChatWindowManager WINDOW_MANAGER = new ChatWindowManager(CHAT_ROUTER);
	private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(id("general"));
	private static KeyMapping openSettingsKey;

	@Override
	public void onInitializeClient() {
		// This code runs as soon as Minecraft is in a mod-load-ready state.
		// However, some things (like resources) may sotill be uninitialized.
		// Proceed with mild caution.

		LOGGER.info("ChatHopper client initialized!");

		reloadConfig();

		WINDOW_MANAGER.registerHud();
		WINDOW_MANAGER.registerScreenInput();

		openSettingsKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.chathopper.open_settings",
				InputConstants.Type.KEYSYM,
				InputConstants.KEY_O,
				KEY_CATEGORY
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openSettingsKey.consumeClick()) {
				client.setScreen(new SettingsScreen(client.screen));
			}
		});

		ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signedMessage, sender, params, receptionTimestamp) -> handleIncomingMessage(message));
		ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
			if (overlay) {
				return true;
			}
			return handleIncomingMessage(message);
		});

		ChatHopperCommands.register();
	}

	public static boolean handleIncomingMessage(Component message) {
		if (sendingFeedback) {
			return false;
		}

		KeywordMatcher.MatchResult result = MATCHER.match(message.getString());

		Component highlighted;

		if (result.hasMatches()) {
			highlighted = ComponentHighlighter.highlight(message, result.spans());
			SOUND_PLAYER.playAlerts(result.matchedFinders());
		} else {
			highlighted = message;
		}

		CHAT_ROUTER.route(message, highlighted, result.matchedFinders(), WINDOW_MANAGER::isTabVisible);

		return false;
	}

	public static void sendFeedback(String text) {
		Component prefixed = Component.literal("[ChatHopper] ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal(text).withStyle(ChatFormatting.GRAY));
		CHAT_ROUTER.getTab("main").addMessage(ChatMessage.of(prefixed, null));
	}

	public static ModConfig getConfig() {
		return CONFIG_MANAGER.getConfig();
	}

	public static KeywordMatcher getMatcher() {
		return MATCHER;
	}

	public static AlertSoundPlayer getSoundPlayer() {
		return SOUND_PLAYER;
	}

	public static ChatRouter getRouter() {
		return CHAT_ROUTER;
	}

	public static ChatWindowManager getWindowManager() {
		return WINDOW_MANAGER;
	}

	public static void reloadConfig() {
		CONFIG_MANAGER.load();
		MATCHER.rebuild(CONFIG_MANAGER.getConfig().finders);
		WINDOW_MANAGER.syncFromConfig(CONFIG_MANAGER.getConfig());
	}

	public static void saveAndRebuild() {
		CONFIG_MANAGER.save();
		MATCHER.rebuild(CONFIG_MANAGER.getConfig().finders);
		WINDOW_MANAGER.syncFromConfig(CONFIG_MANAGER.getConfig());
	}

	public static void saveLayout() {
		CONFIG_MANAGER.save();
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
