package com.pandemic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The rounds left in the magazine are shown by the item's durability bar. */
public class GunItem extends Item {
	private final boolean automatic;
	private final int magazine;
	private final float damage;

	public GunItem(Item.Properties properties, boolean automatic, int magazine, float damage) {
		super(properties);
		this.automatic = automatic;
		this.magazine = magazine;
		this.damage = damage;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.PASS;

		if ((player.isShiftKeyDown() && stack.getDamageValue() > 0) || stack.getDamageValue() >= magazine) {
			if (level instanceof ServerLevel server) reload(server, player, stack);
			return InteractionResult.CONSUME;
		}
		if (automatic) {
			player.startUsingItem(hand);
		} else {
			if (level instanceof ServerLevel server) shoot(server, player, stack);
			player.getCooldowns().addCooldown(stack, 6);
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
		if (!(user instanceof Player player)) return;
		if (stack.getDamageValue() >= magazine) {
			player.stopUsingItem();
			if (level instanceof ServerLevel server) reload(server, player, stack);
			return;
		}
		if (remaining % 3 == 0 && level instanceof ServerLevel server) shoot(server, player, stack);
	}

	/** Stops the gun dipping every time a round is used up. */
	public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	private void shoot(ServerLevel level, Player player, ItemStack stack) {
		stack.setDamageValue(stack.getDamageValue() + 1);

		double spread = automatic ? 0.035 : 0.01;
		Vec3 eye = player.getEyePosition();
		Vec3 direction = player.getViewVector(1.0F).add(
				level.getRandom().nextGaussian() * spread,
				level.getRandom().nextGaussian() * spread,
				level.getRandom().nextGaussian() * spread).normalize();
		Vec3 end = eye.add(direction.scale(automatic ? 96 : 64));
		end = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();

		LivingEntity target = null;
		Vec3 impact = null;
		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.0),
				e -> e != player && e.isAlive() && e.isPickable())) {
			Vec3 at = entity.getBoundingBox().inflate(0.15).clip(eye, end).orElse(null);
			if (at != null && (impact == null || eye.distanceToSqr(at) < eye.distanceToSqr(impact))) {
				target = entity;
				impact = at;
			}
		}
		if (target != null) {
			boolean headshot = impact.y > target.getEyeY() - 0.25;
			target.invulnerableTime = 0;
			target.hurtServer(level, level.damageSources().playerAttack(player), headshot ? damage * 1.8F : damage);
			level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, impact.x, impact.y, impact.z, headshot ? 8 : 3, 0.1, 0.1, 0.1, 0.1);
			end = impact;
		} else {
			level.sendParticles(ParticleTypes.POOF, end.x, end.y, end.z, 4, 0.05, 0.05, 0.05, 0.02);
		}

		Vec3 muzzle = eye.add(player.getViewVector(1.0F).scale(1.2)).add(0, -0.15, 0);
		level.sendParticles(ParticleTypes.SMALL_FLAME, muzzle.x, muzzle.y, muzzle.z, 3, 0.03, 0.03, 0.03, 0.01);
		level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 3, 0.05, 0.05, 0.05, 0.01);
		double length = eye.distanceTo(end);
		for (double d = 3; d < length; d += 3) {
			Vec3 point = eye.add(end.subtract(eye).scale(d / length));
			level.sendParticles(ParticleTypes.CRIT, point.x, point.y - 0.1, point.z, 1, 0, 0, 0, 0);
		}
		sound(level, player, automatic ? Pandemic.AK_SHOT : Pandemic.PISTOL_SHOT, 3.0F);

		// Gunfire draws the infected.
		for (PlagueEntity zombie : level.getEntitiesOfClass(PlagueEntity.class, player.getBoundingBox().inflate(48),
				z -> z.getTarget() == null)) {
			zombie.getNavigation().moveTo(player, 1.1);
		}
		player.sendOverlayMessage(Component.literal((magazine - stack.getDamageValue()) + " / " + magazine));
	}

	private void reload(ServerLevel level, Player player, ItemStack stack) {
		Item ammo = automatic ? Arsenal.RIFLE_AMMO : Arsenal.PISTOL_AMMO;
		int missing = stack.getDamageValue();
		int loaded = 0;
		if (player.isCreative()) {
			loaded = missing;
		} else {
			Inventory inventory = player.getInventory();
			for (int i = 0; i < inventory.getContainerSize() && loaded < missing; i++) {
				ItemStack slot = inventory.getItem(i);
				if (!slot.is(ammo)) continue;
				int take = Math.min(slot.getCount(), missing - loaded);
				slot.shrink(take);
				loaded += take;
			}
		}
		if (loaded == 0) {
			sound(level, player, Pandemic.EMPTY, 1.0F);
			player.sendOverlayMessage(Component.literal("§cHết đạn!"));
			player.getCooldowns().addCooldown(stack, 10);
			return;
		}
		stack.setDamageValue(missing - loaded);
		sound(level, player, Pandemic.RELOAD, 1.0F);
		player.getCooldowns().addCooldown(stack, automatic ? 40 : 25);
	}

	private static void sound(ServerLevel level, Player player, SoundEvent event, float volume) {
		level.playSound(null, player.getX(), player.getY(), player.getZ(), event, SoundSource.PLAYERS, volume, 1.0F);
	}
}
