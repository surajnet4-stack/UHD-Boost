package com.uhdboost.util;

import com.uhdboost.compat.SodiumCompat;
import com.uhdboost.config.UHDBoostConfig;
import com.uhdboost.mixin.client.MinecraftAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.LeavesBlock;

/**
 * Per-tick and per-frame runtime glue for the mixins and the client entrypoint.
 *
 * <p>The camera position is published by the level extractor on the render thread and read by
 * chunk compile workers (foliage cutoff) and by the tick logic (foliage refresh ring).
 */
public final class UHDBoostRuntime {

	private static volatile double cameraX;
	private static volatile double cameraY;
	private static volatile double cameraZ;
	private static volatile boolean cameraValid;

	/** Last chunk column for which the foliage refresh ring was rebuilt. */
	private static long lastFoliageChunk = Long.MIN_VALUE;

	/** True when the Intel-safe path switched the terrain multi-draw flag off. */
	private static boolean intelPathApplied;

	private UHDBoostRuntime() {
	}

	public static void reset() {
		cameraValid = false;
		lastFoliageChunk = Long.MIN_VALUE;
	}

	public static void updateCamera(double x, double y, double z) {
		cameraX = x;
		cameraY = y;
		cameraZ = z;
		cameraValid = true;
	}

	public static boolean hasCamera() {
		return cameraValid;
	}

	public static double cameraX() {
		return cameraX;
	}

	public static double cameraY() {
		return cameraY;
	}

	public static double cameraZ() {
		return cameraZ;
	}

	/** Called every client tick from the client entrypoint. Never throws. */
	public static void onEndClientTick(Minecraft mc) {
		if (mc == null) {
			return;
		}
		try {
			applyLeafFlag(mc);
			applyIntelSafePath(mc);
			refreshFoliageRing(mc);
		} catch (Throwable t) {
			SodiumCompat.softFail("tick:runtime", t);
		}
	}

	/**
	 * Forces the vanilla/Sodium fast-leaf flag (cull faces between neighbouring leaves) while the
	 * foliage module and fastLeaves are on. Restores the user's graphics option when turned off.
	 */
	private static void applyLeafFlag(Minecraft mc) {
		if (mc.options == null) {
			return;
		}
		UHDBoostConfig cfg = UHDBoostConfig.get();
		boolean fast = cfg.enabled && cfg.foliage.enabled && cfg.foliage.fastLeaves;
		boolean cutout = fast ? false : Boolean.TRUE.equals(mc.options.cutoutLeaves().get());
		LeavesBlock.setCutoutLeaves(cutout);
	}

	/**
	 * Intel-safe path: disable the GL_ARB_multi_draw_indirect terrain path. Old Intel Windows GL
	 * drivers translate it poorly, and plain per-section draws are faster there.
	 */
	private static void applyIntelSafePath(Minecraft mc) {
		UHDBoostConfig cfg = UHDBoostConfig.get();
		if (cfg.enabled && cfg.gl.enabled && cfg.gl.intelSafePaths) {
			if (mc.multiDrawIndirect) {
				((MinecraftAccessor) mc).uhdboost$setMultiDrawIndirect(false);
				intelPathApplied = true;
			}
		} else if (intelPathApplied) {
			intelPathApplied = false;
			if (!mc.multiDrawIndirect) {
				((MinecraftAccessor) mc).uhdboost$setMultiDrawIndirect(true);
			}
		}
	}

	/**
	 * The vanilla 26.3 renderer compiles a chunk section once and caches it. Sections near the
	 * foliage cutoff are therefore marked dirty again when the player enters a new chunk column,
	 * so decorative cutout blocks appear and disappear at the configured distance.
	 *
	 * <p>Only used on the vanilla terrain renderer. Sodium replaces the section compiler, so this
	 * is skipped there instead of scheduling rebuilds nobody uses.
	 */
	private static void refreshFoliageRing(Minecraft mc) {
		UHDBoostConfig cfg = UHDBoostConfig.get();
		if (!cfg.enabled || !cfg.foliage.enabled || cfg.foliage.cutoutDistance <= 0.0F) {
			return;
		}
		if (SodiumCompat.useSodiumPath()) {
			return;
		}
		if (!cameraValid || mc.level == null || mc.player == null || mc.levelExtractor == null) {
			return;
		}

		ClientLevel level = mc.level;
		int pcx = ((int) Math.floor(cameraX)) >> 4;
		int pcz = ((int) Math.floor(cameraZ)) >> 4;
		long chunkKey = (((long) pcx) << 32) ^ (pcz & 0xFFFFFFFFL);
		if (chunkKey == lastFoliageChunk) {
			return;
		}
		lastFoliageChunk = chunkKey;

		double cutoff = cfg.foliage.cutoutDistance;
		double inner = cutoff - 20.0;
		double outer = cutoff + 20.0;
		int range = (int) Math.ceil(outer / 16.0) + 1;
		int pcy = ((int) Math.floor(cameraY)) >> 4;
		int minSectionY = Math.max(level.getMinSectionY(), pcy - 1);
		int maxSectionY = Math.min(level.getMaxSectionY(), pcy + 1);

		for (int cx = pcx - range; cx <= pcx + range; cx++) {
			double minX = cx * 16.0;
			double nearX = clamp(cameraX, minX, minX + 16.0);
			for (int cz = pcz - range; cz <= pcz + range; cz++) {
				double minZ = cz * 16.0;
				double nearZ = clamp(cameraZ, minZ, minZ + 16.0);
				double dx = nearX - cameraX;
				double dz = nearZ - cameraZ;
				double dist = Math.sqrt(dx * dx + dz * dz);
				if (dist < inner || dist > outer) {
					continue;
				}
				for (int sy = minSectionY; sy <= maxSectionY; sy++) {
					mc.levelExtractor.setSectionDirty(cx, sy, cz);
				}
			}
		}
	}

	/**
	 * True when a decorative cutout block at the given position is beyond the configured distance
	 * from the current camera. Used by the chunk compiler (vanilla pipeline only).
	 */
	public static boolean isFoliageBeyondCutoff(double x, double y, double z) {
		if (!cameraValid) {
			return false;
		}
		UHDBoostConfig cfg = UHDBoostConfig.get();
		if (!cfg.enabled || !cfg.foliage.enabled) {
			return false;
		}
		float cutoff = cfg.foliage.cutoutDistance;
		if (cutoff <= 0.0F) {
			return false;
		}
		// 4 block hysteresis keeps the refresh ring cheap and avoids flicker at the boundary.
		double limit = cutoff + 4.0;
		double dx = x - cameraX;
		double dz = z - cameraZ;
		return dx * dx + dz * dz > limit * limit;
	}

	public static boolean isLocalPlayer(LocalPlayer player) {
		Minecraft mc = Minecraft.getInstance();
		return mc != null && player != null && player == mc.player;
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}
}
