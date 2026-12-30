package com.pandemic;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Fires one rocket. Hold a rocket in the other hand to choose which kind. */
public class RpgItem extends Item {
	public RpgItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack launcher = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(launcher)) return InteractionResult.PASS;
		if (!(level instanceof ServerLevel server)) return InteractionResult.CONSUME;

		ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
		ItemStack ammo = kind(other) >= 0 ? other : null;
		Inventory inventory = player.getInventory();
		for (int i = 0; ammo == null && i < inventory.getContainerSize(); i++) {
			if (kind(inventory.getItem(i)) >= 0) ammo = inventory.getItem(i);
		}
		if (ammo == null && !player.isCreative()) {
			player.sendOverlayMessage(Component.literal("§cHết đạn RPG!"));
			player.getCooldowns().addCooldown(launcher, 10);
			return InteractionResult.CONSUME;
		}
		int type = ammo == null ? 0 : kind(ammo);
		if (!player.isCreative()) ammo.shrink(1);
		Rockets.launch(server, player, type);
		player.getCooldowns().addCooldown(launcher, 60);
		return InteractionResult.CONSUME;
	}

	private static int kind(ItemStack stack) {
		if (stack.is(Arsenal.ROCKET)) return 0;
		if (stack.is(Arsenal.FIRE_ROCKET)) return 1;
		if (stack.is(Arsenal.CLUSTER_ROCKET)) return 2;
		return -1;
	}
}
