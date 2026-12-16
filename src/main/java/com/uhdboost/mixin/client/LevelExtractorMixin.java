package com.uhdboost.mixin.client;

import com.uhdboost.compat.SodiumCompat;
import com.uhdboost.config.UHDBoostConfig;
import com.uhdboost.render.EntityCuller;
import com.uhdboost.render.OcclusionCuller;
import com.uhdboost.util.UHDBoostRuntime;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Module 3 (occlusion) and module 4 (entity culling) hooks on the per-frame level extraction.
 */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {

	@Shadow
	@Final
	private LevelRenderer levelRenderer;

	@Shadow
	private @Nullable ClientLevel level;

	@Shadow
	@Final
	private LevelRenderState levelRenderState;

	/** Publish the camera position for the foliage cutoff logic. */
	@Inject(method = "extract", at = @At("HEAD"), require = 0)
	private void uhdboost$trackCamera(DeltaTracker deltaTracker, Camera camera, float worldPartialTicks, CallbackInfo ci) {
		try {
			if (camera != null) {
				Vec3 pos = camera.position();
				UHDBoostRuntime.updateCamera(pos.x, pos.y, pos.z);
			}
		} catch (Throwable t) {
			SodiumCompat.softFail("camera:track", t);
		}
	}

	/**
	 * Prune fully underground or solid-occluded sections from the visible section list right
	 * after the vanilla occlusion graph rebuilds it. The list is rebuilt from the graph on the
	 * next frustum update, so pruning is always per frame.
	 */
	@Inject(method = "applyFrustum", at = @At("RETURN"), require = 0)
	private void uhdboost$pruneVisibleSections(Frustum frustum, CallbackInfo ci) {
		SodiumCompat.runSafely("occlusion:prune", () -> {
			if (this.level == null || this.levelRenderer == null) {
				return false;
			}
			UHDBoostConfig cfg = UHDBoostConfig.get();
			if (!cfg.enabled || !cfg.occlusion.enabled) {
				return false;
			}
			Vec3 cam = this.levelRenderState.cameraRenderState.pos;
			ObjectArrayList<SectionRenderDispatcher.RenderSection> sections = this.levelRenderer.visibleSections();
			if (sections.isEmpty()) {
				return false;
			}
			Object[] snapshot = sections.toArray();
			sections.clear();
			for (Object element : snapshot) {
				SectionRenderDispatcher.RenderSection section = (SectionRenderDispatcher.RenderSection) element;
				AABB bb = section.getBoundingBox();
				if (bb == null || !OcclusionCuller.shouldCull(this.level, bb, cam.x, cam.y, cam.z)) {
					sections.add(section);
				}
			}
			return true;
		});
	}

	/** Skip distant passive and decorative entities before their render state is extracted. */
	@Inject(method = "isEntityVisible", at = @At("HEAD"), cancellable = true, require = 0)
	private void uhdboost$cullEntities(
			Entity entity,
			Frustum frustum,
			double camX,
			double camY,
			double camZ,
			float partialTicks,
			long chunkFadeDuration,
			CallbackInfoReturnable<Boolean> cir) {
		try {
			if (EntityCuller.shouldSkip(entity, camX, camY, camZ)) {
				cir.setReturnValue(false);
			}
		} catch (Throwable t) {
			SodiumCompat.softFail("entities:cull", t);
		}
	}
}
