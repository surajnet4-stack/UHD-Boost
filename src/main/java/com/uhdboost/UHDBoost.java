package com.uhdboost;

import com.uhdboost.config.UHDBoostConfig;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entrypoint of UHD-Boost. It only loads the config.
 * All game hooks live in the client entrypoint and the client mixins.
 */
public final class UHDBoost implements ModInitializer {

	public static final String MOD_ID = "uhdboost";
	public static final String MOD_NAME = "UHD-Boost";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

	@Override
	public void onInitialize() {
		UHDBoostConfig config = UHDBoostConfig.load();
		LOGGER.info("{} config loaded from {} (enabled={}, scale={}, preset={}).",
				MOD_NAME, config.filePath(), config.enabled, config.effectiveScale(), config.currentPreset().id);
	}
}
