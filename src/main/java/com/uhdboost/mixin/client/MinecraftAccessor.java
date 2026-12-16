package com.uhdboost.mixin.client;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Access to {@code Minecraft.multiDrawIndirect} so the Intel-safe GL path can turn off
 * indirect terrain multi-draws on the vanilla renderer.
 */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {

	@Accessor("multiDrawIndirect")
	void uhdboost$setMultiDrawIndirect(boolean value);
}
