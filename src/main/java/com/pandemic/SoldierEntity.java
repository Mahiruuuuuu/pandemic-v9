package com.pandemic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A soldier holding a post against the infected. Never attacks players. */
public class SoldierEntity extends PathfinderMob {
	public static final int RIFLE = 1;
	public static final int PISTOL = 2;
	public static final int BOW = 3;
	public static final int SWORD = 4;
	private static final EntityDataAccessor<Integer> WEAPON =
			SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> AIMING =
			SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.BOOLEAN);

	public static final String[] ROLES = {"Nông dân", "Bác sĩ", "Đầu bếp", "Ông lão", "Người mẹ", "Thợ xây"};
	private static final EntityDataAccessor<Integer> LOOK =
			SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.INT);

	private Vec3 post;
	private int cooldown;
	private int rounds;

	public SoldierEntity(EntityType<? extends SoldierEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.ARMOR, 10.0)
				.add(Attributes.ATTACK_DAMAGE, 8.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FOLLOW_RANGE, 48.0);
	}

	public int weapon() {
		return entityData.get(WEAPON);
	}

	public boolean isCivilian() {
		return getType() == Pandemic.SURVIVOR;
	}

	public int look() {
		return entityData.get(LOOK);
	}

	public boolean isAiming() {
		return entityData.get(AIMING);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(WEAPON, 0);
		builder.define(AIMING, false);
		builder.define(LOOK, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true) {
			@Override
			public boolean canUse() {
				return weapon() == SWORD && super.canUse();
			}
		});
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, PlagueEntity.class, true));
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (weapon() == 0) {
			if (isCivilian()) {
				int role = random.nextInt(ROLES.length);
				entityData.set(LOOK, role);
				int[] tools = {BOW, PISTOL, SWORD, BOW, RIFLE, SWORD};
				entityData.set(WEAPON, tools[role]);
			} else {
				int roll = random.nextInt(10);
				entityData.set(WEAPON, roll < 5 ? RIFLE : roll < 7 ? PISTOL : roll < 8 ? BOW : SWORD);
			}
		}
		if (post == null) post = position();
		if (cooldown > 0) cooldown--;
		if (tickCount % 80 == 0 && getTarget() == null) heal(2.0F);
		// The doctor patches up everyone nearby.
		if (isCivilian() && look() == 1 && tickCount % 60 == 0) {
			for (SoldierEntity friend : level.getEntitiesOfClass(SoldierEntity.class, getBoundingBox().inflate(8))) {
				if (friend.getHealth() < friend.getMaxHealth()) {
					friend.heal(4.0F);
					level.sendParticles(ParticleTypes.HEART, friend.getX(), friend.getY() + 2.1, friend.getZ(), 2, 0.3, 0.2, 0.3, 0);
				}
			}
		}

		LivingEntity target = getTarget();
		boolean engaging = target != null && target.isAlive();
		entityData.set(AIMING, engaging && weapon() != SWORD);
		if (!engaging) {
			// Walk back to the post after a fight.
			if (tickCount % 40 == 0 && position().distanceToSqr(post) > 24 * 24) {
				getNavigation().moveTo(post.x, post.y, post.z, 0.9);
			}
			return;
		}
		if (weapon() == SWORD) return;

		double distance = distanceTo(target);
		getLookControl().setLookAt(target, 30.0F, 30.0F);
		if (distance > 30 || !hasLineOfSight(target)) {
			getNavigation().moveTo(target, 0.9);
			return;
		}
		getNavigation().stop();
		if (distance < 5) {
			// Back away from anything that gets too close.
			getMoveControl().strafe(-0.6F, 0.0F);
		}
		if (cooldown == 0) fire(level, target);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		// An attack on one of them is an attack on all of them.
		if (hurt && source.getEntity() instanceof PlagueEntity attacker) {
			for (SoldierEntity friend : level.getEntitiesOfClass(SoldierEntity.class, getBoundingBox().inflate(24))) {
				if (friend.getTarget() == null) friend.setTarget(attacker);
			}
		}
		return hurt;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!level().isClientSide() && hand == InteractionHand.MAIN_HAND) {
			String[] lines = isCivilian()
					? new String[] {"Trăng máu sắp lên, nhớ vào trong.", "Ở đây chúng tôi bảo vệ lẫn nhau.", "Trong thành phố còn nhiều đồ lắm."}
					: new String[] {"Giữ đạn cẩn thận.", "Đứng sau tôi.", "Tiếng súng kéo chúng tới đấy."};
			String who = isCivilian() ? ROLES[look()] : "Lính";
			player.sendSystemMessage(Component.literal("§e" + who + ": §f" + lines[random.nextInt(lines.length)]));
		}
		return InteractionResult.SUCCESS;
	}

	private void fire(ServerLevel level, LivingEntity target) {
		float damage;
		SoundEvent sound;
		if (weapon() == RIFLE) {
			damage = 5.0F;
			sound = Pandemic.AK_SHOT;
			// Short bursts, then a pause.
			cooldown = ++rounds % 3 == 0 ? 30 : 4;
		} else if (weapon() == PISTOL) {
			damage = 6.0F;
			sound = Pandemic.PISTOL_SHOT;
			cooldown = 18;
		} else {
			damage = 7.0F;
			sound = SoundEvents.ARROW_SHOOT;
			cooldown = 30;
		}
		level.playSound(null, getX(), getY(), getZ(), sound, SoundSource.NEUTRAL, 1.5F, 1.0F);
		Vec3 from = getEyePosition().add(0, -0.2, 0);
		Vec3 to = target.position().add(0, target.getBbHeight() * 0.7, 0);
		for (int i = 1; i < 30; i++) {
			Vec3 point = from.add(to.subtract(from).scale(i / 30.0));
			level.sendParticles(ParticleTypes.CRIT, point.x, point.y, point.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.SMALL_FLAME, from.x, from.y, from.z, 6, 0.15, 0.1, 0.15, 0.02);
		if (random.nextInt(5) != 0) {
			target.invulnerableTime = 0;
			target.hurtServer(level, damageSources().mobAttack(this), damage);
		}
	}
}
