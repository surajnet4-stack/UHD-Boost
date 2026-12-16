package com.uhdboost;

import com.uhdboost.client.KeyBindings;
import com.uhdboost.client.UHDBoostCommands;
import com.uhdboost.client.UHDBoostHud;
import com.uhdboost.compat.SodiumCompat;
import com.uhdboost.config.UHDBoostConfig;
import com.uhdboost.util.UHDBoostRuntime;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Client entrypoint of UHD-Boost: loads the config, detects Sodium, registers the F8 keybind,
 * the {@code /uhdboost} client command, the optional debug HUD and the per-tick runtime that
 * keeps fast leaves and the foliage refresh ring in sync with the config.
 */
public final class UHDBoostClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		UHDBoostConfig config = UHDBoostConfig.get();
		SodiumCompat.init();
		UHDBoostRuntime.reset();

		KeyBindings.register();
		UHDBoostCommands.register();
		HudElementRegistry.addLast(UHDBoostHud.ID, new UHDBoostHud());
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			KeyBindings.handleTick(client);
			UHDBoostRuntime.onEndClientTick(client);
		});

		String modVersion = FabricLoader.getInstance()
				.getModContainer(UHDBoost.MOD_ID)
				.map(mod -> mod.getMetadata().getVersion().getFriendlyString())
				.orElse("unknown");

		UHDBoost.LOGGER.info(
				"UHD-Boost {} client init complete: pipeline={}, preset={}, enabled={}, scale={}, debugHud={}.",
				modVersion, SodiumCompat.pipelineName(), config.currentPreset().id, config.enabled,
				config.effectiveScale(), config.debugHud);
	}
}
