package com.uhdboost.client;

import com.uhdboost.UHDBoost;
import com.uhdboost.compat.SodiumCompat;
import com.uhdboost.config.UHDBoostConfig;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.Locale;

/**
 * Minimal debug HUD overlay. Renders nothing unless {@code debugHud} is true in the config.
 */
public final class UHDBoostHud implements HudElement {

	public static final Identifier ID = Identifier.fromNamespaceAndPath(UHDBoost.MOD_ID, "debug_hud");

	@Override
	public void extractRenderState(GuiGraphicsExtractor extractor, DeltaTracker deltaTracker) {
		UHDBoostConfig cfg = UHDBoostConfig.get();
		if (!cfg.debugHud) {
			return;
		}
		try {
			Minecraft mc = Minecraft.getInstance();
			if (mc == null || mc.font == null) {
				return;
			}
			// No debug overlay work while the HUD is hidden with F1.
			if (mc.gui != null && mc.gui.hud != null && mc.gui.hud.isHidden()) {
				return;
			}
			String line1 = "UHD-Boost | FPS " + mc.getFps()
					+ " | Preset " + cfg.currentPreset().displayName
					+ " | Scale " + fmt(cfg.effectiveScale())
					+ " | " + (SodiumCompat.isPresent() ? "Sodium " + SodiumCompat.sodiumVersion() : "Vanilla");
			String line2 = "Foliage " + onOff(cfg.foliage.enabled)
					+ " | Occlusion " + onOff(cfg.occlusion.enabled)
					+ " | Entities " + onOff(cfg.entities.enabled)
					+ " | GL " + onOff(cfg.gl.enabled)
					+ " | " + (cfg.enabled ? "Mod ON" : "Mod OFF");
			extractor.text(mc.font, line1, 4, 4, 0xFFFFFFFF, true);
			extractor.text(mc.font, line2, 4, 14, 0xFFB0E0FF, true);
		} catch (Throwable t) {
			SodiumCompat.softFail("hud:render", t);
		}
	}

	private static String onOff(boolean value) {
		return value ? "on" : "off";
	}

	private static String fmt(float value) {
		return String.format(Locale.ROOT, "%.2f", value);
	}
}
