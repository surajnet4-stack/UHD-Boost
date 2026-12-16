package com.uhdboost.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.uhdboost.compat.SodiumCompat;
import com.uhdboost.config.UHDBoostConfig;
import com.uhdboost.render.FoliageCuller;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Module 2 (vanilla chunk compiler):
 * <ul>
 *   <li>fast leaves: force {@code ModelBlockRenderer.forceOpaque(false, state)} so leaves keep
 *       their cutout texture but cull faces between neighbouring leaves.</li>
 *   <li>foliage cutoff: skip tessellating decorative cutout blocks that are beyond the configured
 *       distance from the camera.</li>
 * </ul>
 * Sodium replaces this compiler with its own, so both hooks simply do not run there.
 */
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {

	@WrapOperation(
			method = "compile",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;forceOpaque(ZLnet/minecraft/world/level/block/state/BlockState;)Z"),
			require = 0)
	private boolean uhdboost$fastLeaves(boolean cutoutLeaves, BlockState state, Operation<Boolean> original) {
		try {
			UHDBoostConfig cfg = UHDBoostConfig.get();
			if (cfg.enabled && cfg.foliage.enabled && cfg.foliage.fastLeaves) {
				return original.call(false, state);
			}
		} catch (Throwable t) {
			SodiumCompat.softFail("foliage:fast-leaves", t);
		}
		return original.call(cutoutLeaves, state);
	}

	@WrapOperation(
			method = "compile",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;J)V"),
			require = 0)
	private void uhdboost$skipFarCutout(
			ModelBlockRenderer renderer,
			BlockQuadOutput output,
			float x, float y, float z,
			BlockAndTintGetter region,
			BlockPos pos,
			BlockState state,
			BlockStateModel model,
			long seed,
			Operation<Void> original) {
		try {
			if (FoliageCuller.shouldSkip(state, pos)) {
				return;
			}
		} catch (Throwable t) {
			SodiumCompat.softFail("foliage:cutout-distance", t);
		}
		original.call(renderer, output, x, y, z, region, pos, state, model, seed);
	}
}
