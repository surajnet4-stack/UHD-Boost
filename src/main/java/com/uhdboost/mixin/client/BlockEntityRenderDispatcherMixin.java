package com.uhdboost.mixin.client;

import com.uhdboost.compat.SodiumCompat;
import com.uhdboost.render.BlockEntityCuller;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Module 4 (block entity culling): skip extracting render state for signs, chests and banners
 * beyond the configured distance. Both the vanilla extractor and Sodium's block entity
 * extraction call this dispatcher method, so the cull works in both pipelines.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {

	@Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true, require = 0)
	private void uhdboost$cullBlockEntity(
			BlockEntity blockEntity,
			float partialTick,
			ModelFeatureRenderer.CrumblingOverlay crumblingOverlay,
			boolean global,
			CallbackInfoReturnable<BlockEntityRenderState> cir) {
		try {
			if (blockEntity == null) {
				return;
			}
			Minecraft mc = Minecraft.getInstance();
			if (mc == null || mc.gameRenderer == null) {
				return;
			}
			Camera camera = mc.gameRenderer.mainCamera();
			if (camera == null) {
				return;
			}
			Vec3 pos = camera.position();
			if (BlockEntityCuller.shouldSkip(blockEntity, pos.x, pos.y, pos.z)) {
				cir.setReturnValue(null);
			}
		} catch (Throwable t) {
			SodiumCompat.softFail("blockentities:cull", t);
		}
	}
}
