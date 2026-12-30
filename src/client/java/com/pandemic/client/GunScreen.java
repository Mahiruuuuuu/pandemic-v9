package com.pandemic.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import com.pandemic.Arsenal;
import com.pandemic.GunMenu;
import com.pandemic.Pandemic;

public class GunScreen extends AbstractContainerScreen<GunMenu> {
	public GunScreen(GunMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		inventoryLabelY = 10000;
	}

	@Override
	protected void init() {
		super.init();
		for (int i = 0; i < Arsenal.RECIPES.size(); i++) {
			Arsenal.Recipe recipe = Arsenal.RECIPES.get(i);
			MutableComponent cost = Component.literal("Cần:");
			for (Arsenal.Cost part : recipe.costs()) {
				cost.append(Component.literal("\n" + part.count() + " x "))
						.append(new ItemStack(part.item()).getHoverName());
			}
			int id = i;
			addRenderableWidget(Button.builder(Component.literal("+"),
							button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
					.bounds(leftPos + 4 + (i % 10) * 17, topPos + 34 + (i / 10) * 33, 16, 14)
					.tooltip(Tooltip.create(cost))
					.build());
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractBackground(graphics, mouseX, mouseY, delta);
		graphics.blit(RenderPipelines.GUI_TEXTURED, Pandemic.id("textures/gui/gun_bench.png"),
				leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);
	}
}
