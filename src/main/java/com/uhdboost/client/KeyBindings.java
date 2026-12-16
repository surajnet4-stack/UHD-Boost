package com.uhdboost.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.uhdboost.UHDBoost;
import com.uhdboost.compat.SodiumCompat;
import com.uhdboost.config.UHDBoostConfig;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Locale;

/**
 * F8 keybind: cycles Default -> Balanced -> Ultra -> Off. Each press saves the config.
 */
public final class KeyBindings {

	private static KeyMapping cyclePreset;

	private KeyBindings() {
	}

	public static void register() {
		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath(UHDBoost.MOD_ID, "general"));
		cyclePreset = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.uhdboost.cycle_preset", InputConstants.Type.KEYBOARD, InputConstants.KEY_F8, category));
	}

	public static void handleTick(Minecraft client) {
		if (cyclePreset == null) {
			return;
		}
		try {
			while (cyclePreset.consumeClick()) {
				UHDBoostConfig.Preset preset = UHDBoostConfig.get().cyclePreset();
				String message = "[UHD-Boost] Preset: " + preset.displayName
						+ (preset.enabled
						? " (scale " + String.format(Locale.ROOT, "%.2f", preset.scale) + ")"
						: " (mod off)");
				LocalPlayer player = client.player;
				if (player != null) {
					player.sendSystemMessage(Component.literal(message));
				}
				UHDBoost.LOGGER.info("Preset changed with F8: {}", preset.id);
			}
		} catch (Throwable t) {
			SodiumCompat.softFail("keybind:f8", t);
		}
	}
}
