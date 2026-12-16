package com.uhdboost.mixin.client;

import com.mojang.blaze3d.pipeline.MainTarget;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.uhdboost.compat.SodiumCompat;
import com.uhdboost.config.UHDBoostConfig;
import com.uhdboost.UHDBoost;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Module 1: dynamic sub-native 3D world scaling.
 *
 * <p>Minecraft 26.3 renders the 3D world, post effects and 3D HUD into
 * {@code GameRenderer.mainRenderTarget} (with {@code hud3DTarget} as an optional depth target),
 * then draws the GUI into the same target through {@code GuiRenderer}, and finally blits the
 * result to the window surface. This mixin swaps both targets for smaller ones only while the
 * world is rendered, then restores the native targets and upscales the world color texture with a
 * linear-filtered fullscreen blit before the GUI pass runs. Text and HUD stay at native size.
 *
 * <p>Works with and without Sodium because both pipelines read {@code mainRenderTarget()} during
 * the world pass. Window resize and F11 fullscreen are handled automatically: the scaled targets
 * are recreated on the first world frame with a new native size.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

	@Shadow
	@Final
	@Mutable
	private RenderTarget mainRenderTarget;

	@Shadow
	@Final
	@Mutable
	private RenderTarget hud3DTarget;

	@Unique
	private MainTarget uhdboost$worldTarget;

	@Unique
	private TextureTarget uhdboost$worldHud3dTarget;

	@Unique
	private RenderTarget uhdboost$savedMain;

	@Unique
	private RenderTarget uhdboost$savedHud3d;

	@Unique
	private boolean uhdboost$scaled;

	/** Safety net: if a previous frame aborted while swapped, restore the native targets first. */
	@Inject(method = "render", at = @At("HEAD"), require = 0)
	private void uhdboost$recoverFromAbortedFrame(CallbackInfo ci) {
		if (this.uhdboost$scaled) {
			if (this.uhdboost$savedMain != null) {
				this.mainRenderTarget = this.uhdboost$savedMain;
			}
			if (this.uhdboost$savedHud3d != null) {
				this.hud3DTarget = this.uhdboost$savedHud3d;
			}
			this.uhdboost$savedMain = null;
			this.uhdboost$savedHud3d = null;
			this.uhdboost$scaled = false;
		}
	}

	/** Swap to the scaled world target right before the 3D world is rendered. */
	@Inject(
			method = "render",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel()V", shift = At.Shift.BEFORE),
			require = 0)
	private void uhdboost$beginScaledWorld(CallbackInfo ci) {
		SodiumCompat.runSafely("upscale:begin", () -> {
			UHDBoostConfig cfg = UHDBoostConfig.get();
			if (!cfg.enabled) {
				return false;
			}
			float scale = cfg.effectiveScale();
			if (scale >= 0.999F || scale <= 0.0F) {
				return false;
			}
			RenderTarget nativeMain = this.mainRenderTarget;
			if (nativeMain == null || nativeMain.width <= 0 || nativeMain.height <= 0) {
				return false;
			}
			int scaledWidth = Math.max(1, Math.round(nativeMain.width * scale));
			int scaledHeight = Math.max(1, Math.round(nativeMain.height * scale));
			if (scaledWidth >= nativeMain.width && scaledHeight >= nativeMain.height) {
				return false;
			}

			if (this.uhdboost$worldTarget == null) {
				this.uhdboost$worldTarget = new MainTarget(scaledWidth, scaledHeight);
			} else if (this.uhdboost$worldTarget.width != scaledWidth || this.uhdboost$worldTarget.height != scaledHeight) {
				this.uhdboost$worldTarget.resize(scaledWidth, scaledHeight);
			}

			if (this.uhdboost$worldHud3dTarget == null) {
				this.uhdboost$worldHud3dTarget = new TextureTarget(
						"uhdboost_hud_3d_depth", scaledWidth, scaledHeight, null, GpuFormat.D32_FLOAT);
			} else if (this.uhdboost$worldHud3dTarget.width != scaledWidth || this.uhdboost$worldHud3dTarget.height != scaledHeight) {
				this.uhdboost$worldHud3dTarget.resize(scaledWidth, scaledHeight);
			}

			this.uhdboost$savedMain = nativeMain;
			this.uhdboost$savedHud3d = this.hud3DTarget;
			this.mainRenderTarget = this.uhdboost$worldTarget;
			this.hud3DTarget = this.uhdboost$worldHud3dTarget;
			this.uhdboost$scaled = true;
			return true;
		});
	}

	/** Restore the native targets and upscale the world before the GUI pass. */
	@Inject(
			method = "render",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/fog/FogRenderer;endFrame()V", shift = At.Shift.BEFORE),
			require = 0)
	private void uhdboost$endScaledWorld(CallbackInfo ci) {
		if (!this.uhdboost$scaled) {
			return;
		}
		RenderTarget scaled = this.uhdboost$worldTarget;
		RenderTarget nativeMain = this.uhdboost$savedMain;
		RenderTarget nativeHud3d = this.uhdboost$savedHud3d;

		this.mainRenderTarget = nativeMain;
		this.hud3DTarget = nativeHud3d;
		this.uhdboost$savedMain = null;
		this.uhdboost$savedHud3d = null;
		this.uhdboost$scaled = false;

		if (scaled != null && nativeMain != null) {
			SodiumCompat.runSafely("upscale:blit", () -> {
				uhdboost$blitLinear(scaled, nativeMain);
				return true;
			});
		}
	}

	/**
	 * Fullscreen blit from the scaled world color texture to the native main target using the
	 * game's own screen-quad pipeline and a linear-filtered clamp sampler.
	 */
	@Unique
	private static void uhdboost$blitLinear(RenderTarget source, RenderTarget destination) {
		RenderSystem.assertOnRenderThread();
		GpuTextureView sourceView = source.getColorTextureView();
		GpuTextureView destinationView = destination.getColorTextureView();
		if (sourceView == null || destinationView == null) {
			return;
		}

		RenderPass pass = RenderSystem.getDevice()
				.createCommandEncoder()
				.createRenderPass(() -> "UHD-Boost upscale", destinationView, Optional.empty(), null, OptionalDouble.empty());
		try {
			pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.TRACY_BLIT));
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("InSampler", sourceView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			pass.draw(3, 1, 0, 0);
		} finally {
			pass.close();
		}
	}

	@Inject(method = "close", at = @At("TAIL"), require = 0)
	private void uhdboost$closeTargets(CallbackInfo ci) {
		MainTarget world = this.uhdboost$worldTarget;
		this.uhdboost$worldTarget = null;
		if (world != null) {
			try {
				world.destroyBuffers();
			} catch (Throwable t) {
				UHDBoost.LOGGER.warn("UHD-Boost could not release the scaled world target.", t);
			}
		}
		TextureTarget hud = this.uhdboost$worldHud3dTarget;
		this.uhdboost$worldHud3dTarget = null;
		if (hud != null) {
			try {
				hud.destroyBuffers();
			} catch (Throwable t) {
				UHDBoost.LOGGER.warn("UHD-Boost could not release the scaled 3D HUD depth target.", t);
			}
		}
	}
}
