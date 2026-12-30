package com.pandemic.client;

import java.util.Random;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import com.pandemic.Moon;
import com.pandemic.Pandemic;

public final class BloodRain {
	private static final Random RANDOM = new Random();
	private static int soundTimer;
	private static boolean playing;

	private BloodRain() { }

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(BloodRain::tick);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Pandemic.id("blood_rain"), BloodRain::overlay);
	}

	private static boolean inOverworld(Minecraft client) {
		return client.player != null && client.level != null && client.level.dimension() == Level.OVERWORLD;
	}

	private static boolean outside(Minecraft client) {
		return client.level.canSeeSky(BlockPos.containing(client.player.getEyePosition()));
	}

	private static void tick(Minecraft client) {
		if (client.isPaused()) return;
		if (!inOverworld(client) || !Moon.isBloodRain(client.level)) {
			if (playing) client.getSoundManager().stop(Pandemic.id("rain"), null);
			playing = false;
			soundTimer = 0;
			return;
		}
		playing = true;
		boolean outside = outside(client);
		if (--soundTimer <= 0) {
			client.getSoundManager().play(SimpleSoundInstance.forUI(Pandemic.RAIN, 1.0F, outside ? 0.6F : 0.25F));
			soundTimer = 20 * 5;
		}
		if (!outside) return;
		BlockParticleOption drop = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.REDSTONE_BLOCK.defaultBlockState());
		for (int i = 0; i < 40; i++) {
			client.level.addParticle(drop,
					client.player.getX() + RANDOM.nextDouble() * 24 - 12,
					client.player.getY() + 3 + RANDOM.nextDouble() * 6,
					client.player.getZ() + RANDOM.nextDouble() * 24 - 12, 0, -1, 0);
		}
	}

	private static void overlay(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (!inOverworld(client)) return;
		int width = graphics.guiWidth();
		if (Moon.isRainWarning(client.level)) {
			long seconds = (24000 - Moon.timeOfDay(client.level)) / 20;
			graphics.text(client.font, "⚠ Mưa máu sẽ đến sau " + seconds + " giây", 8, 20, 0xFFFF6060, true);
		}
		if (!Moon.isBloodRain(client.level)) return;
		int height = graphics.guiHeight();
		if (outside(client)) {
			int scroll = (client.player.tickCount * 22) % 256;
			for (int x = 0; x < width; x += 128) {
				for (int y = scroll - 256; y < height; y += 256) {
					graphics.blit(RenderPipelines.GUI_TEXTURED, Pandemic.id("textures/gui/blood_rain.png"), x, y, 0, 0, 128, 256, 128, 256);
				}
			}
		}
		graphics.fill(0, 0, width, height, 0x30100000);
		graphics.text(client.font, "☂ NGÀY MƯA MÁU", 8, 20, 0xFFD01818, true);
	}
}
