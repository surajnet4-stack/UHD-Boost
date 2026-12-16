package com.uhdboost.render;

import com.uhdboost.config.UHDBoostConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Distance culling for passive and decorative entities. Players, the camera entity and hostile
 * mobs are never culled.
 */
public final class EntityCuller {

	private EntityCuller() {
	}

	public static boolean shouldSkip(Entity entity, double camX, double camY, double camZ) {
		if (entity == null) {
			return false;
		}
		UHDBoostConfig cfg = UHDBoostConfig.get();
		if (!cfg.enabled || !cfg.entities.enabled || cfg.entities.cullDistance <= 0.0F) {
			return false;
		}
		if (entity instanceof Player) {
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && (entity == mc.player || entity == mc.getCameraEntity())) {
			return false;
		}

		boolean cullable = false;
		if (cfg.entities.cullPassive
				&& (entity instanceof Animal || entity instanceof AmbientCreature || entity instanceof WaterAnimal)) {
			cullable = true;
		}
		if (cfg.entities.cullDecoration && (entity instanceof ArmorStand || entity instanceof HangingEntity)) {
			cullable = true;
		}
		if (!cullable) {
			return false;
		}

		double dx = entity.getX() - camX;
		double dy = entity.getY() - camY;
		double dz = entity.getZ() - camZ;
		double limit = cfg.entities.cullDistance;
		return dx * dx + dy * dy + dz * dz > limit * limit;
	}
}
