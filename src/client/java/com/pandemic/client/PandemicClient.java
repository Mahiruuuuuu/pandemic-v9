package com.pandemic.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.MenuScreens;
import com.pandemic.Arsenal;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.level.Level;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import com.pandemic.Kind;
import com.pandemic.Moon;
import com.pandemic.Pandemic;

public class PandemicClient implements ClientModInitializer {
	public static final ModelLayerLocation BODY = new ModelLayerLocation(Pandemic.id("plague"), "main");

	public static final ModelLayerLocation SOLDIER = new ModelLayerLocation(Pandemic.id("soldier"), "main");

	public static final ModelLayerLocation SURVIVOR = new ModelLayerLocation(Pandemic.id("survivor"), "main");

	private int musicTimer;
	private boolean playing;

	@Override
	public void onInitializeClient() {
		MenuScreens.register(Arsenal.MENU, GunScreen::new);
		GunEffects.init();
		BloodRain.init();
		ModelLayerRegistry.registerModelLayer(SOLDIER, SoldierModel::mesh);
		EntityRenderers.register(Pandemic.SOLDIER, context -> new SoldierRenderer(context, false));
		ModelLayerRegistry.registerModelLayer(SURVIVOR, SoldierModel::civilianMesh);
		EntityRenderers.register(Pandemic.SURVIVOR, context -> new SoldierRenderer(context, true));
		ModelLayerRegistry.registerModelLayer(BODY, PlagueModel::mesh);
		for (Kind kind : Kind.values()) {
			EntityRenderers.register(Pandemic.TYPES.get(kind), context -> new PlagueRenderer(context, kind));
		}
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Pandemic.id("sky"), this::overlay);
	}

	private static boolean inOverworld(Minecraft client) {
		return client.player != null && client.level != null && client.level.dimension() == Level.OVERWORLD;
	}

	private void tick(Minecraft client) {
		if (client.isPaused()) return;
		boolean blood = inOverworld(client) && Moon.isBloodMoon(client.level);
		if (!blood) {
			if (playing) client.getSoundManager().stop(Pandemic.id("bloodnight"), null);
			musicTimer = 0;
		} else if (--musicTimer <= 0) {
			client.getSoundManager().play(SimpleSoundInstance.forUI(Pandemic.BLOODNIGHT, 1.0F, 0.6F));
			musicTimer = 20 * 10;
		}
		playing = blood;
	}

	private void overlay(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (!inOverworld(client)) return;
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();

		if (Moon.isBloodMoon(client.level)) {
			graphics.fill(0, 0, width, height, 0x14800000);
			graphics.blit(RenderPipelines.GUI_TEXTURED, Pandemic.id("textures/gui/red.png"),
					0, 0, 0, 0, width, height, width, height);
			graphics.text(client.font, "☠ SIÊU TRĂNG MÁU", 8, 8, 0xFFFF3030, true);
		} else if (Moon.isWarning(client.level)) {
			long seconds = (13000 - Moon.timeOfDay(client.level)) / 20;
			graphics.text(client.font, "⚠ Trăng máu sẽ lên sau " + seconds + " giây", 8, 8, 0xFFFF8040, true);
		}
	}
}
