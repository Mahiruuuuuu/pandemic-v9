package com.pandemic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class PlagueEntity extends Monster {
	public static final int HELMET = 1;
	public static final int PLATE = 2;
	public static final int CLEAVER = 4;
	public static final int CLUB = 8;
	private static final EntityDataAccessor<Integer> GEAR =
			SynchedEntityData.defineId(PlagueEntity.class, EntityDataSerializers.INT);

	private static final EntityDataAccessor<Boolean> STAB =
			SynchedEntityData.defineId(PlagueEntity.class, EntityDataSerializers.BOOLEAN);
	private int stabTicks;
	private final Kind kind;
	private boolean equipped;
	private BlockPos breaking;
	private float broken;
	private int pillarCooldown;
	private int skillCooldown = 100;
	private int fuse;

	public PlagueEntity(EntityType<? extends PlagueEntity> type, Level level, Kind kind) {
		super(type, level);
		this.kind = kind;
	}

	public Kind kind() {
		return kind;
	}

	public boolean isStabbing() {
		return entityData.get(STAB);
	}

	public int gear() {
		return entityData.get(GEAR);
	}

	public static AttributeSupplier.Builder attributes(Kind kind) {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, kind.health)
				.add(Attributes.ATTACK_DAMAGE, kind.damage)
				.add(Attributes.MOVEMENT_SPEED, kind.speed)
				.add(Attributes.SCALE, kind.scale)
				.add(Attributes.ARMOR, 0.0)
				.add(Attributes.FOLLOW_RANGE, 100.0)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(GEAR, 0);
		builder.define(STAB, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true).setUnseenMemoryTicks(400));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, SoldierEntity.class, true));
	}

	private void equip(ServerLevel level) {
		equipped = true;
		boolean blood = Moon.isEmpowered(level);
		int chance = blood ? 75 : 25;
		int gear = 0;
		if (kind == Kind.IRONCLAD || random.nextInt(100) < chance) gear |= HELMET;
		if (kind == Kind.IRONCLAD || random.nextInt(100) < chance / 2) gear |= PLATE;
		if (random.nextInt(100) < chance) gear |= random.nextBoolean() ? CLEAVER : CLUB;
		// The mangled ones carry nothing.
		if (kind.ordinal() >= Kind.FLESH.ordinal()) gear = 0;
		entityData.set(GEAR, gear);

		double armor = ((gear & HELMET) != 0 ? 4 : 0) + ((gear & PLATE) != 0 ? 8 : 0);
		double weapon = (gear & CLEAVER) != 0 ? 4 : (gear & CLUB) != 0 ? 3 : 0;
		getAttribute(Attributes.ARMOR).setBaseValue(armor);
		getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(kind.damage + weapon + (blood ? 2 : 0));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			discard();
			return;
		}
		if (!equipped) equip(level);

		boolean blood = Moon.isEmpowered(level);
		if (stabTicks > 0 && --stabTicks == 0) entityData.set(STAB, false);
		if (tickCount % 20 == 1) {
			// Day: crawling. Night and blood rain: below a walking player. Blood moon: a sprinting player.
			boolean redMoon = Moon.isBloodMoon(level);
			boolean dark = Moon.isNight(level) || Moon.isBloodRain(level);
			double build = Math.max(0.85, Math.min(1.1, kind.speed / 0.28));
			double speed = redMoon ? 0.36 : (dark ? 0.26 : 0.15) * build;
			if (!redMoon) {
				if (kind == Kind.HEADLESS) speed = dark ? 0.34 : 0.2;
				if (kind == Kind.CRAWLER) speed *= 0.75;
				if (kind == Kind.ONELEG) speed *= 0.85;
			}
			getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
		}
		if (pillarCooldown > 0) pillarCooldown--;
		if (skillCooldown > 0) skillCooldown--;

		LivingEntity target = getTarget();
		if (target == null || !target.isAlive()) {
			stopBreaking(level);
			return;
		}
		double dx = target.getX() - getX();
		double dz = target.getZ() - getZ();
		double flat = Math.sqrt(dx * dx + dz * dz);
		double rise = target.getY() - getY();

		if (kind == Kind.BOMBER && tickBomb(level, target)) return;
		useSkill(level, target, blood);

		// No path left: walk straight at them so walls get in the way and can be chewed through.
		if (getNavigation().isDone() && distanceTo(target) > 2.0F) {
			getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
		}

		if (rise > 1.5 && flat < 4.0 && onGround() && pillarCooldown == 0) {
			pillar(level, blood);
		} else if (distanceTo(target) > 1.8F && (horizontalCollision || getNavigation().isDone() || rise < -2)) {
			dig(level, dx / Math.max(flat, 0.01), dz / Math.max(flat, 0.01), rise, blood);
		} else {
			stopBreaking(level);
		}
	}

	/** Jump up and put a block underneath, like a player would. */
	private void pillar(ServerLevel level, boolean blood) {
		BlockPos feet = blockPosition();
		int head = (int) Math.ceil(getBbHeight());
		if (!level.getBlockState(feet.above(head)).isAir()) {
			breakStep(level, feet.above(head), blood);
			return;
		}
		if (!level.getBlockState(feet).canBeReplaced()) return;
		setPos(feet.getX() + 0.5, feet.getY() + 1.05, feet.getZ() + 0.5);
		level.setBlockAndUpdate(feet, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
		Outbreak.remember(level, feet);
		level.playSound(null, getX(), getY(), getZ(), Pandemic.BITE, SoundSource.HOSTILE, 0.7F, 0.5F);
		pillarCooldown = blood ? 8 : 18;
	}

	private void dig(ServerLevel level, double dirX, double dirZ, double rise, boolean blood) {
		double reach = getBbWidth() * 0.5 + 0.6;
		int height = (int) Math.ceil(getBbHeight());
		for (int y = height - 1; y >= 0; y--) {
			BlockPos pos = BlockPos.containing(getX() + dirX * reach, getY() + y + 0.2, getZ() + dirZ * reach);
			if (breakable(level, pos)) {
				breakStep(level, pos, blood);
				return;
			}
		}
		if (rise < -2 && breakable(level, blockPosition().below())) {
			breakStep(level, blockPosition().below(), blood);
			return;
		}
		stopBreaking(level);
	}

	private boolean breakable(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		// Chests and other containers, liquids and very hard blocks are left alone.
		if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()) return false;
		if (state.getCollisionShape(level, pos).isEmpty()) return false;
		float hardness = state.getDestroySpeed(level, pos);
		return hardness >= 0 && hardness < 20;
	}

	private void breakStep(ServerLevel level, BlockPos pos, boolean blood) {
		if (!breakable(level, pos)) return;
		if (!pos.equals(breaking)) {
			stopBreaking(level);
			breaking = pos.immutable();
		}
		float hardness = Math.max(0.3F, level.getBlockState(pos).getDestroySpeed(level, pos));
		float power = (kind == Kind.BRUTE ? 3.0F : 1.0F) * (blood ? 2.0F : 1.0F);
		broken += power / (hardness * 40.0F);
		level.destroyBlockProgress(getId(), breaking, (int) (broken * 9));
		if (tickCount % 10 == 0) {
			level.playSound(null, pos.getX(), pos.getY(), pos.getZ(), Pandemic.BITE, SoundSource.HOSTILE, 0.8F, 0.6F);
		}
		if (broken >= 1.0F) {
			level.destroyBlock(breaking, true);
			stopBreaking(level);
		}
	}

	private void stopBreaking(ServerLevel level) {
		if (breaking != null) level.destroyBlockProgress(getId(), breaking, -1);
		breaking = null;
		broken = 0;
	}

	private boolean tickBomb(ServerLevel level, LivingEntity target) {
		if (fuse == 0 && distanceTo(target) > 3.0F) return false;
		if (fuse++ == 0) level.playSound(null, getX(), getY(), getZ(), Pandemic.SHRIEK, SoundSource.HOSTILE, 1.5F, 0.6F);
		getNavigation().stop();
		level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 3, 0.3, 0.5, 0.3, 0.01);
		if (fuse >= 30) {
			level.explode(this, getX(), getY() + 1, getZ(), Moon.isBloodMoon(level) ? 3.5F : 2.5F, Level.ExplosionInteraction.MOB);
			discard();
		}
		return true;
	}

	private void useSkill(ServerLevel level, LivingEntity target, boolean blood) {
		if (skillCooldown > 0) return;
		float distance = distanceTo(target);
		skillCooldown = 100 + random.nextInt(60);

		if (kind == Kind.TENTACLE) {
			if (distance > 11 || !hasLineOfSight(target)) {
				skillCooldown = 10;
				return;
			}
			skillCooldown = 35;
			stabTicks = 12;
			entityData.set(STAB, true);
			Vec3 from = position().add(0, getBbHeight() * 0.8, 0);
			Vec3 to = target.position().add(0, target.getBbHeight() * 0.6, 0);
			for (int i = 0; i <= 24; i++) {
				Vec3 point = from.add(to.subtract(from).scale(i / 24.0));
				level.sendParticles(ParticleTypes.WITCH, point.x, point.y, point.z, 2, 0.05, 0.05, 0.05, 0);
				level.sendParticles(ParticleTypes.SQUID_INK, point.x, point.y, point.z, 1, 0, 0, 0, 0);
			}
			target.hurtServer(level, damageSources().mobAttack(this), 7.0F);
			target.push((getX() - target.getX()) * 0.12, 0.2, (getZ() - target.getZ()) * 0.12);
			target.hurtMarked = true;
			level.playSound(null, getX(), getY(), getZ(), Pandemic.BITE, SoundSource.HOSTILE, 1.5F, 0.5F);
			return;
		}

		if (kind == Kind.SCREAMER) {
			level.playSound(null, getX(), getY(), getZ(), Pandemic.SHRIEK, SoundSource.HOSTILE, 3.0F, 1.0F);
			for (PlagueEntity other : level.getEntitiesOfClass(PlagueEntity.class, getBoundingBox().inflate(32))) {
				other.setTarget(target);
				other.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 120, 0), this);
			}
		} else if (kind == Kind.SPRINTER && distance < 10 && onGround()) {
			setDeltaMovement((target.getX() - getX()) * 0.14, 0.45, (target.getZ() - getZ()) * 0.14);
			hurtMarked = true;
		} else if (blood && distance > 12 && distance < 32 && random.nextInt(4) == 0) {
			// Ender pearl: blink next to the prey.
			level.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1, getZ(), 40, 0.5, 1.0, 0.5, 0.2);
			randomTeleport(target.getX() + random.nextInt(7) - 3, target.getY(), target.getZ() + random.nextInt(7) - 3, true);
		} else if (blood && distance > 3 && distance < 9 && random.nextInt(8) == 0) {
			PrimedTnt tnt = new PrimedTnt(level, target.getX(), target.getY() + 1, target.getZ(), this);
			tnt.setFuse(60);
			level.addFreshEntity(tnt);
			level.playSound(null, getX(), getY(), getZ(), Pandemic.SHRIEK, SoundSource.HOSTILE, 1.5F, 1.4F);
		}
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit && target instanceof LivingEntity victim) {
			level.playSound(null, getX(), getY(), getZ(), Pandemic.BITE, SoundSource.HOSTILE, 1.0F, 1.0F);
			if (kind == Kind.TOXIC) {
				victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0), this);
				victim.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0), this);
			}
			if (kind == Kind.BRUTE) {
				victim.push((victim.getX() - getX()) * 0.5, 0.45, (victim.getZ() - getZ()) * 0.5);
				victim.hurtMarked = true;
			}
		}
		return hit;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level() instanceof ServerLevel server) {
			stopBreaking(server);
			// The amalgam throws up one last ball of acid.
			if (kind == Kind.FLESH) Acid.launch(server, position().add(0, getBbHeight() * 0.6, 0));
			if (kind == Kind.TOXIC) {
				server.sendParticles(ParticleTypes.SNEEZE, getX(), getY() + 1, getZ(), 120, 1.5, 0.8, 1.5, 0.02);
				for (Player player : server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(3))) {
					player.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0), this);
				}
			}
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Pandemic.GROAN;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return Pandemic.HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return Pandemic.DIE;
	}

	@Override
	public float getVoicePitch() {
		return kind == Kind.BRUTE || kind == Kind.FLESH ? 0.5F : kind == Kind.RUNT ? 1.7F : 0.8F + random.nextFloat() * 0.4F;
	}
}
