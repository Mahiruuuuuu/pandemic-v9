package com.pandemic;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Flying balls of acid and the pools they leave behind. */
public final class Acid {
	private static final class Blob {
		ServerLevel level;
		Vec3 position;
		Vec3 velocity;
		boolean big;
		int life = 100;
	}

	private static final class Pool {
		ServerLevel level;
		Vec3 centre;
		double radius;
		int life;
	}

	private static final List<Blob> BLOBS = new ArrayList<>();
	private static final List<Pool> POOLS = new ArrayList<>();

	private Acid() { }

	public static void clear() {
		BLOBS.clear();
		POOLS.clear();
	}

	public static void launch(ServerLevel level, Vec3 from) {
		throwBlob(level, from, new Vec3(0, 0.75, 0), true);
		level.playSound(null, from.x, from.y, from.z, Pandemic.DIE, SoundSource.HOSTILE, 2.0F, 0.5F);
	}

	private static void throwBlob(ServerLevel level, Vec3 from, Vec3 velocity, boolean big) {
		Blob blob = new Blob();
		blob.level = level;
		blob.position = from;
		blob.velocity = velocity;
		blob.big = big;
		BLOBS.add(blob);
	}

	public static void tick(MinecraftServer server) {
		List<Blob> landed = new ArrayList<>();
		Iterator<Blob> flying = BLOBS.iterator();
		while (flying.hasNext()) {
			Blob blob = flying.next();
			blob.velocity = blob.velocity.add(0, -0.06, 0);
			blob.position = blob.position.add(blob.velocity);
			double spread = blob.big ? 0.35 : 0.1;
			blob.level.sendParticles(ParticleTypes.ITEM_SLIME, blob.position.x, blob.position.y, blob.position.z,
					blob.big ? 30 : 6, spread, spread, spread, 0.01);
			BlockPos at = BlockPos.containing(blob.position);
			boolean hit = blob.velocity.y < 0 && !blob.level.getBlockState(at).getCollisionShape(blob.level, at).isEmpty();
			if (hit || --blob.life <= 0) {
				landed.add(blob);
				flying.remove();
			}
		}
		for (Blob blob : landed) {
			Pool pool = new Pool();
			pool.level = blob.level;
			pool.centre = blob.position.add(0, 0.6, 0);
			pool.radius = blob.big ? 4.0 : 1.8;
			pool.life = blob.big ? 200 : 100;
			POOLS.add(pool);
			blob.level.sendParticles(ParticleTypes.SNEEZE, pool.centre.x, pool.centre.y, pool.centre.z, 80, pool.radius / 2, 0.3, pool.radius / 2, 0.08);
			// The big ball bursts into smaller ones.
			if (blob.big) {
				for (int i = 0; i < 8; i++) {
					double angle = i * Math.PI / 4;
					throwBlob(blob.level, pool.centre, new Vec3(Math.cos(angle) * 0.4, 0.45, Math.sin(angle) * 0.4), false);
				}
			}
		}

		Iterator<Pool> pools = POOLS.iterator();
		while (pools.hasNext()) {
			Pool pool = pools.next();
			if (--pool.life <= 0) {
				pools.remove();
				continue;
			}
			pool.level.sendParticles(ParticleTypes.ITEM_SLIME, pool.centre.x, pool.centre.y - 0.4, pool.centre.z,
					(int) (pool.radius * 4), pool.radius / 2, 0.05, pool.radius / 2, 0);
			if (pool.life % 10 != 0) continue;
			AABB area = new AABB(pool.centre, pool.centre).inflate(pool.radius, 1.2, pool.radius);
			// The infected are immune to their own acid.
			for (LivingEntity victim : pool.level.getEntitiesOfClass(LivingEntity.class, area, e -> !(e instanceof PlagueEntity))) {
				victim.hurtServer(pool.level, pool.level.damageSources().magic(), 4.0F);
				victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
			}
		}
	}
}
