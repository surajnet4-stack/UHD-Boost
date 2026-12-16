package com.uhdboost.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.uhdboost.config.UHDBoostConfig;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Module 2 (animated texture throttle).
 *
 * <p>In 26.3 all animated block sprites of an atlas advance and upload together in
 * {@code TextureAtlas.cycleAnimationFrames()}. There is no per-block animation upload in the
 * vanilla path, so the throttle skips every second atlas upload pass (and therefore halves the
 * animation upload rate and frame rate) while the module and the animated-texture radius are on.
 * The radius setting acts as the on/off gate: set it to 0 to disable throttling. Sodium already
 * tracks animated sprites per visible section, so the effect is mostly relevant to vanilla.
 */
@Mixin(TextureAtlas.class)
public abstract class TextureAtlasMixin {

	@Unique
	private static boolean uhdboost$skipNextUpload;

	@WrapOperation(
			method = "cycleAnimationFrames",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureAtlas;uploadAnimationFrames()V"),
			require = 0)
	private void uhdboost$throttleAnimationUpload(TextureAtlas instance, Operation<Void> original) {
		try {
			UHDBoostConfig cfg = UHDBoostConfig.get();
			if (cfg.enabled && cfg.foliage.enabled && cfg.foliage.animatedTextureRadius > 0.0F) {
				uhdboost$skipNextUpload = !uhdboost$skipNextUpload;
				if (uhdboost$skipNextUpload) {
					return;
				}
			}
		} catch (Throwable ignored) {
			// Fail soft: run the upload.
		}
		original.call(instance);
	}
}
