package com.uhdboost.client;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.uhdboost.compat.SodiumCompat;
import com.uhdboost.config.UHDBoostConfig;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * Client-side {@code /uhdboost} command.
 *
 * <pre>
 * /uhdboost status
 * /uhdboost on
 * /uhdboost off
 * /uhdboost preset &lt;default|balanced|ultra|off&gt;
 * /uhdboost scale &lt;0.5-1.0&gt;
 * /uhdboost reload
 * </pre>
 */
public final class UHDBoostCommands {

	private UHDBoostCommands() {
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> dispatcher.register(
				ClientCommands.literal("uhdboost")
						.executes(UHDBoostCommands::status)
						.then(ClientCommands.literal("status").executes(UHDBoostCommands::status))
						.then(ClientCommands.literal("on").executes(UHDBoostCommands::enable))
						.then(ClientCommands.literal("off").executes(UHDBoostCommands::disable))
						.then(ClientCommands.literal("preset")
								.then(ClientCommands.argument("name", StringArgumentType.word())
										.executes(UHDBoostCommands::preset)))
						.then(ClientCommands.literal("scale")
								.then(ClientCommands.argument("value", FloatArgumentType.floatArg(UHDBoostConfig.MIN_SCALE, UHDBoostConfig.MAX_SCALE))
										.executes(UHDBoostCommands::scale)))
						.then(ClientCommands.literal("reload").executes(UHDBoostCommands::reload))));
	}

	private static int status(CommandContext<FabricClientCommandSource> ctx) {
		UHDBoostConfig cfg = UHDBoostConfig.get();
		FabricClientCommandSource source = ctx.getSource();
		feedback(source, "UHD-Boost status");
		feedback(source, "  Mod: " + (cfg.enabled ? "on" : "off") + " | Preset: " + cfg.currentPreset().displayName
				+ " | Scale: " + fmt(cfg.effectiveScale()));
		feedback(source, "  Sodium: " + (SodiumCompat.isPresent()
				? "detected (" + SodiumCompat.sodiumVersion() + ")"
				: "not detected (vanilla pipeline)"));
		feedback(source, "  Resolution: " + onOff(cfg.resolution.scale < 0.999F) + " (raw scale " + fmt(cfg.resolution.scale) + ")");
		feedback(source, "  Foliage: " + onOff(cfg.foliage.enabled) + " | fastLeaves " + onOff(cfg.foliage.fastLeaves)
				+ " | cutoff " + fmt(cfg.foliage.cutoutDistance) + " | animRadius " + fmt(cfg.foliage.animatedTextureRadius));
		feedback(source, "  Occlusion: " + onOff(cfg.occlusion.enabled) + " | radius " + cfg.occlusion.radiusChunks
				+ " chunks | layers " + cfg.occlusion.minSolidLayers + " | aggressive " + onOff(cfg.occlusion.aggressive));
		feedback(source, "  Entities: " + onOff(cfg.entities.enabled) + " | particles " + cfg.entities.maxParticles
				+ " | cull " + fmt(cfg.entities.cullDistance) + " blocks | shadows " + onOff(!cfg.entities.disableEntityShadows));
		feedback(source, "  GL: " + onOff(cfg.gl.enabled) + " | stateCache " + onOff(cfg.gl.stateCache)
				+ " | intelSafePaths " + onOff(cfg.gl.intelSafePaths) + " | debugHud " + onOff(cfg.debugHud));
		return 1;
	}

	private static int enable(CommandContext<FabricClientCommandSource> ctx) {
		UHDBoostConfig cfg = UHDBoostConfig.get();
		cfg.enabled = true;
		if (cfg.resolution.scale >= 0.999F) {
			cfg.resolution.scale = UHDBoostConfig.DEFAULT_SCALE;
		}
		cfg.save();
		feedback(ctx.getSource(), "UHD-Boost is on. Preset: " + cfg.currentPreset().displayName
				+ ", scale " + fmt(cfg.effectiveScale()) + ".");
		return 1;
	}

	private static int disable(CommandContext<FabricClientCommandSource> ctx) {
		UHDBoostConfig cfg = UHDBoostConfig.get();
		cfg.enabled = false;
		cfg.save();
		feedback(ctx.getSource(), "UHD-Boost is off. All modules are inactive.");
		return 1;
	}

	private static int preset(CommandContext<FabricClientCommandSource> ctx) {
		String name = StringArgumentType.getString(ctx, "name");
		UHDBoostConfig.Preset match = null;
		for (UHDBoostConfig.Preset candidate : UHDBoostConfig.Preset.values()) {
			if (candidate != UHDBoostConfig.Preset.CUSTOM && candidate.id.equalsIgnoreCase(name)) {
				match = candidate;
				break;
			}
		}
		if (match == null) {
			ctx.getSource().sendError(Component.literal("[UHD-Boost] Unknown preset '" + name + "'. Use: default, balanced, ultra, off."));
			return 0;
		}
		UHDBoostConfig cfg = UHDBoostConfig.get();
		cfg.applyPreset(match);
		feedback(ctx.getSource(), "Preset set to " + match.displayName + " (enabled=" + cfg.enabled
				+ ", scale " + fmt(cfg.effectiveScale()) + ").");
		return 1;
	}

	private static int scale(CommandContext<FabricClientCommandSource> ctx) {
		float value = FloatArgumentType.getFloat(ctx, "value");
		UHDBoostConfig cfg = UHDBoostConfig.get();
		cfg.enabled = true;
		cfg.resolution.scale = Math.max(UHDBoostConfig.MIN_SCALE, Math.min(UHDBoostConfig.MAX_SCALE, value));
		cfg.save();
		feedback(ctx.getSource(), "Render scale set to " + fmt(cfg.effectiveScale())
				+ " (preset " + cfg.currentPreset().displayName + ").");
		return 1;
	}

	private static int reload(CommandContext<FabricClientCommandSource> ctx) {
		UHDBoostConfig cfg = UHDBoostConfig.reload();
		feedback(ctx.getSource(), "Config reloaded from " + cfg.filePath() + ". Mod " + (cfg.enabled ? "on" : "off")
				+ ", preset " + cfg.currentPreset().displayName + ", scale " + fmt(cfg.effectiveScale()) + ".");
		return 1;
	}

	private static void feedback(FabricClientCommandSource source, String message) {
		source.sendFeedback(Component.literal("[UHD-Boost] " + message));
	}

	private static String onOff(boolean value) {
		return value ? "on" : "off";
	}

	private static String fmt(float value) {
		return String.format(Locale.ROOT, "%.2f", value);
	}
}
