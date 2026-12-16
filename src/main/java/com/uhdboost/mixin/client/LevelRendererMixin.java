package com.uhdboost.mixin.client;

import com.uhdboost.compat.SodiumCompat;
import com.uhdboost.config.UHDBoostConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Options;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.level.block.LeavesBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Module 2 (fast leaves): vanilla sets {@code LeavesBlock.cutoutLeaves} from the graphics option
 * in {@code invalidateCompiledGeometry}. Re-apply fast leaves right after that when the module
 * asks for it. The client tick handler keeps the flag enforced for Sodium's own compiler too.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

	@Inject(method = "invalidateCompiledGeometry", at = @At("RETURN"), require = 0)
	private void uhdboost$forceFastLeaves(ClientLevel level, Options options, Camera camera, BlockColors blockColors, CallbackInfo ci) {
		SodiumCompat.runSafely("foliage:leaves-flag", () -> {
			UHDBoostConfig cfg = UHDBoostConfig.get();
			if (cfg.enabled && cfg.foliage.enabled && cfg.foliage.fastLeaves) {
				LeavesBlock.setCutoutLeaves(false);
				return true;
			}
			return false;
		});
	}
}
