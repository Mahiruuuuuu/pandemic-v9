package com.pandemic;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Rockets in flight. They are drawn with their own smoke trail. */
public final class Rockets {
	private static final class Rocket {
		ServerLevel level;
		Player owner;
		Vec3 position;
		Vec3 velocity;
		int type;
		int life = 100;
	}

	private static final List<Rocket> FLYING = new ArrayList<>();

	private Rockets() { }

	public static void clear() {
		FLYING.clear();
	}

	public static void launch(ServerLevel level, Player player, int type) {
		Rocket rocket = new Rocket();
		rocket.level = level;
		rocket.owner = player;
		rocket.type = type;
		rocket.velocity = player.getViewVector(1.0F).scale(1.8);
		rocket.position = player.getEyePosition().add(0, -0.2, 0);
		FLYING.add(rocket);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), Pandemic.ROCKET_LAUNCH, SoundSource.PLAYERS, 4.0F, 1.0F);
		Vec3 back = player.getEyePosition().subtract(player.getViewVector(1.0F).scale(1.5));
		level.sendParticles(ParticleTypes.LARGE_SMOKE, back.x, back.y, back.z, 40, 0.3, 0.3, 0.3, 0.08);
	}

	public static void tick(MinecraftServer server) {
		Iterator<Rocket> it = FLYING.iterator();
		while (it.hasNext()) {
			Rocket rocket = it.next();
			ServerLevel level = rocket.level;
			Vec3 next = rocket.position.add(rocket.velocity);
			if (!level.hasChunkAt(BlockPos.containing(next))) {
				it.remove();
				continue;
			}
			HitResult wall = level.clip(new ClipContext(rocket.position, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, rocket.owner));
			Vec3 impact = wall.getType() == HitResult.Type.MISS ? null : wall.getLocation();
			Vec3 end = impact == null ? next : impact;
			for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(rocket.position, end).inflate(1.0),
					e -> e != rocket.owner && e.isAlive() && e.isPickable())) {
				Vec3 at = entity.getBoundingBox().inflate(0.3).clip(rocket.position, end).orElse(null);
				if (at != null) impact = at;
			}
			for (int i = 0; i < 4; i++) {
				Vec3 trail = rocket.position.add(rocket.velocity.scale(i / 4.0));
				level.sendParticles(ParticleTypes.FLAME, trail.x, trail.y, trail.z, 2, 0.05, 0.05, 0.05, 0.01);
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, trail.x, trail.y, trail.z, 1, 0.02, 0.02, 0.02, 0.001);
			}
			rocket.position = next;
			if (impact != null) {
				explode(rocket, impact);
				it.remove();
			} else if (--rocket.life <= 0) {
				explode(rocket, next);
				it.remove();
			}
		}
	}

	private static void explode(Rocket rocket, Vec3 at) {
		ServerLevel level = rocket.level;
		if (rocket.type == 1) {
			level.explode(rocket.owner, at.x, at.y, at.z, 4.0F, true, Level.ExplosionInteraction.TNT);
			level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 60, 2.0, 1.0, 2.0, 0.1);
			return;
		}
		level.explode(rocket.owner, at.x, at.y, at.z, rocket.type == 2 ? 3.0F : 5.0F, Level.ExplosionInteraction.TNT);
		if (rocket.type == 2) {
			for (int i = 0; i < 6; i++) {
				double angle = i * Math.PI / 3;
				level.explode(rocket.owner, at.x + Math.cos(angle) * 4.5, at.y + 0.5, at.z + Math.sin(angle) * 4.5, 2.5F,
						Level.ExplosionInteraction.TNT);
			}
		}
	}
}
