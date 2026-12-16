package com.uhdboost.mixin.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.uhdboost.config.UHDBoostConfig;
import net.minecraft.client.renderer.feature.ShadowFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Module 4 (entity ground shadows): skip shadow geometry submission when disabled. Sodium also
 * injects here to emit shadows faster; cancelling at HEAD wins regardless of which runs first.
 */
@Mixin(ShadowFeatureRenderer.class)
public abstract class ShadowFeatureRendererMixin {

	@Inject(method = "prepare", at = @At("HEAD"), cancellable = true, require = 0)
	private void uhdboost$disableShadows(ShadowFeatureRenderer.Submit submit, VertexConsumer builder, CallbackInfo ci) {
		UHDBoostConfig cfg = UHDBoostConfig.get();
		if (cfg.enabled && cfg.entities.enabled && cfg.entities.disableEntityShadows) {
			ci.cancel();
		}
	}
}
