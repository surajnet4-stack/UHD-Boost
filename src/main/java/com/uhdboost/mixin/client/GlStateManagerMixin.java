package com.uhdboost.mixin.client;

import com.mojang.renderpearl.backend.opengl.GlStateManager;
import com.uhdboost.config.UHDBoostConfig;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Module 5: skip redundant core OpenGL state calls in the OpenGL backend of the 26.3 renderer.
 *
 * <p>GlStateManager already caches blend, depth, cull, scissor-test, texture and color-mask
 * state. This mixin adds caches for program, vertex array, buffer bindings and the scissor box,
 * which were passed straight to OpenGL on every call. All calls go through GlStateManager, so
 * the cache stays in sync. Sodium's own mixin caches the viewport; this mixin does not touch it.
 *
 * <p>Only core OpenGL calls are used (GL 3.3 core subset of 4.6). No GL_NV_* extension and no
 * mesh shaders are referenced. On the Vulkan backend these methods are never called, so the
 * mixin is inert.
 */
@Mixin(GlStateManager.class)
public abstract class GlStateManagerMixin {

	@Unique
	private static int uhdboost$lastProgram = -1;

	@Unique
	private static int uhdboost$lastVertexArray = -1;

	@Unique
	private static final Int2IntMap uhdboost$boundBuffers = new Int2IntOpenHashMap();

	@Unique
	private static int uhdboost$scissorX = Integer.MIN_VALUE;
	@Unique
	private static int uhdboost$scissorY = Integer.MIN_VALUE;
	@Unique
	private static int uhdboost$scissorW = Integer.MIN_VALUE;
	@Unique
	private static int uhdboost$scissorH = Integer.MIN_VALUE;

	@Unique
	private static boolean uhdboost$stateCacheEnabled() {
		UHDBoostConfig cfg = UHDBoostConfig.get();
		return cfg.enabled && cfg.gl.enabled && cfg.gl.stateCache;
	}

	@Inject(method = "_glUseProgram", at = @At("HEAD"), cancellable = true, require = 0)
	private static void uhdboost$cacheProgram(int program, CallbackInfo ci) {
		try {
			if (!uhdboost$stateCacheEnabled()) {
				uhdboost$lastProgram = -1;
				return;
			}
			if (program == uhdboost$lastProgram) {
				ci.cancel();
				return;
			}
			uhdboost$lastProgram = program;
		} catch (Throwable ignored) {
			// Fail soft: let the original call run.
		}
	}

	@Inject(method = "_glBindVertexArray", at = @At("HEAD"), cancellable = true, require = 0)
	private static void uhdboost$cacheVertexArray(int arrayId, CallbackInfo ci) {
		try {
			if (!uhdboost$stateCacheEnabled()) {
				uhdboost$lastVertexArray = -1;
				return;
			}
			if (arrayId == uhdboost$lastVertexArray) {
				ci.cancel();
				return;
			}
			uhdboost$lastVertexArray = arrayId;
		} catch (Throwable ignored) {
			// Fail soft.
		}
	}

	@Inject(method = "_glBindBuffer", at = @At("HEAD"), cancellable = true, require = 0)
	private static void uhdboost$cacheBuffer(int target, int buffer, CallbackInfo ci) {
		try {
			if (!uhdboost$stateCacheEnabled()) {
				uhdboost$boundBuffers.clear();
				return;
			}
			if (uhdboost$boundBuffers.containsKey(target)) {
				if (uhdboost$boundBuffers.get(target) == buffer) {
					ci.cancel();
					return;
				}
			}
			uhdboost$boundBuffers.put(target, buffer);
		} catch (Throwable ignored) {
			// Fail soft.
		}
	}

	@Inject(method = "_scissorBox", at = @At("HEAD"), cancellable = true, require = 0)
	private static void uhdboost$cacheScissorBox(int x, int y, int width, int height, CallbackInfo ci) {
		try {
			if (!uhdboost$stateCacheEnabled()) {
				uhdboost$scissorX = Integer.MIN_VALUE;
				return;
			}
			if (x == uhdboost$scissorX && y == uhdboost$scissorY && width == uhdboost$scissorW && height == uhdboost$scissorH) {
				ci.cancel();
				return;
			}
			uhdboost$scissorX = x;
			uhdboost$scissorY = y;
			uhdboost$scissorW = width;
			uhdboost$scissorH = height;
		} catch (Throwable ignored) {
			// Fail soft.
		}
	}
}
