package com.uhdboost.mixin.client;

import com.uhdboost.config.UHDBoostConfig;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Module 4 (particle cap): stop adding quads to the per-frame particle render state once the
 * configured cap is reached. The render state is cleared by {@code ParticlesRenderState.reset()}
 * every frame, so this is a true per-frame render cap.
 */
@Mixin(QuadParticleRenderState.class)
public abstract class QuadParticleRenderStateMixin {

	@Shadow
	private int particleCount;

	@Inject(method = "add", at = @At("HEAD"), cancellable = true, require = 0)
	private void uhdboost$capParticles(
			SingleQuadParticle.Layer layer,
			float x, float y, float z,
			float xRot, float yRot, float zRot, float wRot,
			float scale,
			float u0, float u1, float v0, float v1,
			int color,
			int lightCoords,
			CallbackInfo ci) {
		try {
			UHDBoostConfig cfg = UHDBoostConfig.get();
			if (cfg.enabled && cfg.entities.enabled && cfg.entities.maxParticles > 0
					&& this.particleCount >= cfg.entities.maxParticles) {
				ci.cancel();
			}
		} catch (Throwable ignored) {
			// Fail soft: keep the particle.
		}
	}
}
