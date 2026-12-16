package com.uhdboost.render;

import com.uhdboost.config.UHDBoostConfig;
import com.uhdboost.util.UHDBoostRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Classifies decorative cutout foliage (flowers, grass, vines, kelp, seagrass, leaves, poplar
 * foliage and similar) and decides whether a block is beyond the foliage distance cutoff.
 */
public final class FoliageCuller {

	/** Block id path fragments that identify decorative cutout foliage across versions. */
	private static final String[] KEYWORDS = {
			"leaves", "sapling", "flower", "grass", "fern", "vine", "kelp", "seagrass", "lichen",
			"azalea", "mushroom", "roots", "sprout", "petal", "bush", "shrub", "poplar",
			"dandelion", "poppy", "tulip", "orchid", "daisy", "cornflower", "lily",
			"torchflower", "pitcher", "dead_bush", "sugar_cane", "wart", "berry"
	};

	private static final Map<Block, Boolean> CACHE = new ConcurrentHashMap<>();

	private FoliageCuller() {
	}

	/** True when the block state is a non-solid decorative cutout block. */
	public static boolean isDecorativeCutout(BlockState state) {
		if (state == null || state.isAir()) {
			return false;
		}
		try {
			if (state.getRenderShape() != RenderShape.MODEL) {
				return false;
			}
			if (state.isSolidRender()) {
				return false;
			}
			Block block = state.getBlock();
			if (block instanceof LeavesBlock) {
				return true;
			}
			return CACHE.computeIfAbsent(block, FoliageCuller::matchesKeyword);
		} catch (Throwable ignored) {
			return false;
		}
	}

	private static boolean matchesKeyword(Block block) {
		Identifier id = BuiltInRegistries.BLOCK.getKey(block);
		if (id == null) {
			return false;
		}
		String path = id.getPath();
		for (String keyword : KEYWORDS) {
			if (path.contains(keyword)) {
				return true;
			}
		}
		return false;
	}

	/** True when this block should not be tessellated: decorative foliage beyond the cutoff. */
	public static boolean shouldSkip(BlockState state, BlockPos pos) {
		UHDBoostConfig cfg = UHDBoostConfig.get();
		if (!cfg.enabled || !cfg.foliage.enabled || cfg.foliage.cutoutDistance <= 0.0F) {
			return false;
		}
		if (pos == null || !isDecorativeCutout(state)) {
			return false;
		}
		return UHDBoostRuntime.isFoliageBeyondCutoff(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
	}
}
