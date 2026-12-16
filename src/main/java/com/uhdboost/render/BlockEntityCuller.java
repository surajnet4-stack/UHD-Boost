package com.uhdboost.render;

import com.uhdboost.config.UHDBoostConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Distance culling for block entities that are purely decorative or low value at range:
 * signs, chests and banners (matched by class name so new sign variants are covered too).
 */
public final class BlockEntityCuller {

	private BlockEntityCuller() {
	}

	public static boolean shouldSkip(BlockEntity blockEntity, double camX, double camY, double camZ) {
		if (blockEntity == null) {
			return false;
		}
		UHDBoostConfig cfg = UHDBoostConfig.get();
		if (!cfg.enabled || !cfg.entities.enabled || !cfg.entities.cullBlockEntities || cfg.entities.cullDistance <= 0.0F) {
			return false;
		}
		String name = blockEntity.getClass().getSimpleName();
		if (!(name.contains("Sign") || name.contains("Chest") || name.contains("Banner"))) {
			return false;
		}
		BlockPos pos = blockEntity.getBlockPos();
		double dx = pos.getX() + 0.5 - camX;
		double dy = pos.getY() + 0.5 - camY;
		double dz = pos.getZ() + 0.5 - camZ;
		double limit = cfg.entities.cullDistance;
		return dx * dx + dy * dy + dz * dz > limit * limit;
	}
}
