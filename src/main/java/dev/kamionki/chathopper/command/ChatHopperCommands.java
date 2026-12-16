package dev.kamionki.chathopper.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.kamionki.chathopper.ChatHopperClient;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class ChatHopperCommands {
    private ChatHopperCommands() {}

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

                                                ChatHopperClient.sendFeedback("Simulated incoming message.");

                                                return Command.SINGLE_SUCCESS;
                                            })
                                    )
                            )
            );
        });
    }
}