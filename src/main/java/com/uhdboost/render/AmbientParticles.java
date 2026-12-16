package com.uhdboost.render;

import com.uhdboost.config.UHDBoostConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;

/**
 * Identifies low-priority ambient particles (falling leaves, spores, drifting blossom petals)
 * and decides whether they should be skipped at the current frame rate.
 */
public final class AmbientParticles {

	private static final String[] AMBIENT_KEYWORDS = {
			"fallingleaves", "spore", "pollen", "ambient", "paleoak", "cherry", "poplar"
	};

	private AmbientParticles() {
	}

	/** True when the particle class is an ambient leaf or spore effect. */
	public static boolean isAmbient(Particle particle) {
		if (particle == null) {
			return false;
		}
		Class<?> type = particle.getClass();
		while (type != null && type != Object.class) {
			String name = type.getSimpleName().toLowerCase(java.util.Locale.ROOT);
			for (String keyword : AMBIENT_KEYWORDS) {
				if (name.contains(keyword)) {
					return true;
				}
			}
			// FallingLeavesParticle variants are anonymous subclasses in some versions.
			type = type.getSuperclass();
		}
		return false;
	}

	/** True when ambient particles must be skipped: module on and FPS below the threshold. */
	public static boolean shouldSkipAmbient() {
		UHDBoostConfig cfg = UHDBoostConfig.get();
		if (!cfg.enabled || !cfg.entities.enabled || !cfg.entities.skipAmbientParticles) {
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		return mc != null && mc.getFps() < cfg.entities.ambientFpsThreshold;
	}
}
