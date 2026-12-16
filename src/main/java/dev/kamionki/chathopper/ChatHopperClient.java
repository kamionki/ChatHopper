package dev.kamionki.chathopper;

import dev.kamionki.chathopper.command.ChatHopperCommands;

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

	@Override
	public void onInitializeClient() {
		// This code runs as soon as Minecraft is in a mod-load-ready state.
		// However, some things (like resources) may still be uninitialized.
		// Proceed with mild caution.

		LOGGER.info("ChatHopper client initialized!");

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
			return true;
		}

		String plainText = message.getString();
		LOGGER.info("[Chat Caught] {}", plainText);

		return true;
	}

	public static void sendFeedback(String text) {
		sendingFeedback = true;

		try {
			Component prefixed = Component.literal("[ChatHopper] ").withStyle(ChatFormatting.GOLD)
					.append(Component.literal(text).withStyle(ChatFormatting.GRAY));
			Minecraft.getInstance().gui.getChat().addMessage(prefixed);
		} finally {
			sendingFeedback = false;
		}
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
