package dev.kamionki.chathopper.core;

import dev.kamionki.chathopper.ChatHopperClient;
import dev.kamionki.chathopper.config.KeywordFinder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class AlertSoundPlayer {
    private static final Identifier DEFAULT_SOUND_ID =
            Identifier.withDefaultNamespace("entity.experience_orb.pickup");

    private final Map<String, Long> lastPlayedAtMs = new HashMap<>();

    public void playAlerts(List<KeywordFinder> matchedFinders) {
        if (matchedFinders == null || matchedFinders.isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();

        for (KeywordFinder finder : matchedFinders) {
            if (finder.volume() <= 0.0f) {
                continue;
            }

            Long lastPlayed = lastPlayedAtMs.get(finder.id());
            if (lastPlayed != null && (now - lastPlayed) < finder.cooldownMs()) {
                continue; // Still on spam cooldown!
            }

            SoundEvent sound = resolveSound(finder.soundId());
            if (sound != null) {

                lastPlayedAtMs.put(finder.id(), now);

                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(sound, finder.pitch(), finder.volume())
                );
            }
        }
    }

    public void playPreview(KeywordFinder finder) {
        SoundEvent sound = resolveSound(finder.soundId());
        if (sound != null) {
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(sound, finder.pitch(), Math.max(0.1f, finder.volume()))
            );
        }
    }

    private static SoundEvent resolveSound(String rawSoundId) {
        Identifier parsed = Identifier.tryParse(rawSoundId);
        if (parsed != null) {
            SoundEvent found = BuiltInRegistries.SOUND_EVENT.getValue(parsed);
            if (found != null) {
                return found;
            }
        }
        ChatHopperClient.LOGGER.warn("Unknown sound '{}', falling back to XP orb ding.", rawSoundId);
        return BuiltInRegistries.SOUND_EVENT.getValue(DEFAULT_SOUND_ID);
    }
}