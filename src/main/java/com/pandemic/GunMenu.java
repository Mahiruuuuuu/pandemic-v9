package com.pandemic;

import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class GunMenu extends AbstractContainerMenu {
	private final ContainerLevelAccess access;

	public GunMenu(int id, Inventory inventory) {
		this(id, inventory, ContainerLevelAccess.NULL);
	}

	public GunMenu(int id, Inventory inventory, ContainerLevelAccess access) {
		super(Arsenal.MENU, id);
		this.access = access;

		// Display only: what each button makes.
		SimpleContainer shown = new SimpleContainer(Arsenal.RECIPES.size());
		for (int i = 0; i < Arsenal.RECIPES.size(); i++) {
			Arsenal.Recipe recipe = Arsenal.RECIPES.get(i);
			shown.setItem(i, new ItemStack(recipe.result(), recipe.count()));
			addSlot(new Slot(shown, i, 4 + (i % 10) * 17, 17 + (i / 10) * 33) {
				@Override
				public boolean mayPickup(Player player) {
					return false;
				}

				@Override
				public boolean mayPlace(ItemStack stack) {
					return false;
				}
			});
		}
		addStandardInventorySlots(inventory, 8, 84);
	}

	@Override
	public boolean clickMenuButton(Player player, int button) {
		if (button < 0 || button >= Arsenal.RECIPES.size()) return false;
		Arsenal.Recipe recipe = Arsenal.RECIPES.get(button);
		Inventory inventory = player.getInventory();

		if (!player.isCreative()) {
			for (Arsenal.Cost cost : recipe.costs()) {
				if (count(inventory, cost.item()) < cost.count()) {
					player.sendOverlayMessage(Component.literal("§cChưa đủ nguyên liệu"));
					return false;
				}
			}
			for (Arsenal.Cost cost : recipe.costs()) {
				int left = cost.count();
				for (int i = 0; i < inventory.getContainerSize() && left > 0; i++) {
					ItemStack stack = inventory.getItem(i);
					if (!stack.is(cost.item())) continue;
					int take = Math.min(left, stack.getCount());
					stack.shrink(take);
					left -= take;
				}
			}
		}
		ItemStack result = new ItemStack(recipe.result(), recipe.count());
		if (!inventory.add(result) || !result.isEmpty()) player.drop(result, false);
		broadcastChanges();
		return true;
	}

	private static int count(Inventory inventory, Item item) {
		int total = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(item)) total += stack.getCount();
		}
		return total;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, Arsenal.GUN_BENCH);
	}
}
