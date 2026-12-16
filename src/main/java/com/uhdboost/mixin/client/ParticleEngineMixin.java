package com.uhdboost.mixin.client;

import com.uhdboost.compat.SodiumCompat;
import com.uhdboost.render.AmbientParticles;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Module 4 (ambient particles): drop falling-leaf and spore particles at spawn time while the
 * frame rate is below the configured threshold. This saves tick, extraction and draw work.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {

	@Inject(method = "add", at = @At("HEAD"), cancellable = true, require = 0)
	private void uhdboost$skipAmbientParticles(Particle particle, CallbackInfo ci) {
		try {
			if (particle != null && AmbientParticles.shouldSkipAmbient() && AmbientParticles.isAmbient(particle)) {
				ci.cancel();
			}
		} catch (Throwable t) {
			SodiumCompat.softFail("particles:ambient", t);
		}
	}
}
