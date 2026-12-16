package com.uhdboost.render;

import com.uhdboost.config.UHDBoostConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Safe underground and occlusion test for chunk sections on the vanilla terrain path.
 *
 * <p>A section is culled only when it is farther than the configured chunk radius and either:
 * <ul>
 *   <li>it lies fully below the world surface while the player is above ground, or</li>
 *   <li>a ray from the camera to the section centre crosses at least
 *       {@code occlusion.minSolidLayers} separate fully solid blocks.</li>
 * </ul>
 * The "aggressive" flag lowers these requirements; it is off by default.
 */
public final class OcclusionCuller {

	private OcclusionCuller() {
	}

	public static boolean shouldCull(ClientLevel level, AABB bb, double camX, double camY, double camZ) {
		if (level == null || bb == null) {
			return false;
		}
		UHDBoostConfig cfg = UHDBoostConfig.get();
		if (!cfg.enabled || !cfg.occlusion.enabled) {
			return false;
		}

		double radiusBlocks = Math.max(1, cfg.occlusion.radiusChunks) * 16.0;
		double nearX = clamp(camX, bb.minX, bb.maxX);
		double nearZ = clamp(camZ, bb.minZ, bb.maxZ);
		double dx = nearX - camX;
		double dz = nearZ - camZ;
		double horizontal = Math.sqrt(dx * dx + dz * dz);
		if (horizontal <= radiusBlocks) {
			return false;
		}

		boolean aggressive = cfg.occlusion.aggressive;
		double centerX = (bb.minX + bb.maxX) * 0.5;
		double centerY = (bb.minY + bb.maxY) * 0.5;
		double centerZ = (bb.minZ + bb.maxZ) * 0.5;

		try {
			if (cfg.occlusion.skipUnderground) {
				int topBlockY = (int) Math.floor(bb.maxY) - 1;
				int blockX = (int) Math.floor(centerX);
				int blockZ = (int) Math.floor(centerZ);
				int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ);
				if (topBlockY <= surface - 2) {
					if (aggressive) {
						return true;
					}
					LocalPlayer player = Minecraft.getInstance().player;
					if (player != null) {
						int playerSurface = level.getHeight(
								Heightmap.Types.MOTION_BLOCKING,
								(int) Math.floor(camX),
								(int) Math.floor(camZ));
						if (player.getY() >= playerSurface - 2.0) {
							return true;
						}
					}
				}
			}

			if (cfg.occlusion.skipOccluded) {
				int needed = aggressive ? 1 : Math.max(1, cfg.occlusion.minSolidLayers);
				int layers = countSolidLayers(level, camX, camY, camZ, centerX, centerY, centerZ, needed);
				if (layers >= needed) {
					return true;
				}
			}
		} catch (Throwable ignored) {
			// Fail soft: keep the section when the world data is not readable.
			return false;
		}
		return false;
	}

	private static int countSolidLayers(
			ClientLevel level,
			double x0, double y0, double z0,
			double x1, double y1, double z1,
			int stopAt) {
		double dx = x1 - x0;
		double dy = y1 - y0;
		double dz = z1 - z0;
		double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (distance < 1.0) {
			return 0;
		}
		int steps = (int) Math.ceil(distance * 1.5);
		int layers = 0;
		boolean wasSolid = false;
		for (int i = 1; i < steps; i++) {
			double t = (double) i / (double) steps;
			BlockPos pos = BlockPos.containing(x0 + dx * t, y0 + dy * t, z0 + dz * t);
			boolean solid = level.getBlockState(pos).isSolidRender();
			if (solid && !wasSolid) {
				layers++;
				if (layers >= stopAt) {
					return layers;
				}
			}
			wasSolid = solid;
		}
		return layers;
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}
}
