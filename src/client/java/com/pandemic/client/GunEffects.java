package com.pandemic.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import com.pandemic.GunItem;
import com.pandemic.Pandemic;
import com.pandemic.RpgItem;

/** What the shooter sees: flash, tracer, recoil and rocket trails. */
public final class GunEffects {
	private static final class Trail {
		Vec3 position;
		Vec3 velocity;
		int life = 60;
	}

	private static final List<Trail> ROCKETS = new ArrayList<>();
	private static Item lastItem;
	private static int lastDamage;
	private static boolean lastCooling;
	private static int flash;

	private GunEffects() { }

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(GunEffects::tick);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Pandemic.id("gunfire"), GunEffects::overlay);
	}

	private static void tick(Minecraft client) {
		if (client.player == null || client.level == null || client.isPaused()) {
			ROCKETS.clear();
			lastItem = null;
			return;
		}
		if (flash > 0) flash--;
		LocalPlayer player = client.player;
		ItemStack stack = player.getMainHandItem();
		Item item = stack.getItem();
		boolean cooling = player.getCooldowns().isOnCooldown(stack);

		// A round left the magazine, or the launcher started cooling down.
		if (item instanceof GunItem && item == lastItem && stack.getDamageValue() > lastDamage) shot(client, player);
		if (item instanceof RpgItem && item == lastItem && cooling && !lastCooling) rocket(client, player);
		lastItem = item;
		lastDamage = stack.getDamageValue();
		lastCooling = cooling;

		Iterator<Trail> it = ROCKETS.iterator();
		while (it.hasNext()) {
			Trail trail = it.next();
			for (int i = 0; i < 6; i++) {
				Vec3 at = trail.position.add(trail.velocity.scale(i / 6.0));
				client.level.addParticle(ParticleTypes.FLAME, at.x, at.y, at.z, 0, 0, 0);
				client.level.addParticle(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 0, 0.01, 0);
			}
			trail.position = trail.position.add(trail.velocity);
			boolean blocked = !client.level.getBlockState(net.minecraft.core.BlockPos.containing(trail.position)).isAir();
			if (blocked || --trail.life <= 0) it.remove();
		}
	}

	private static Vec3 muzzle(LocalPlayer player) {
		Vec3 look = player.getViewVector(1.0F);
		Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
		return player.getEyePosition().add(look.scale(1.3)).add(right.scale(0.3)).add(0, -0.22, 0);
	}

	private static void shot(Minecraft client, LocalPlayer player) {
		flash = 3;
		Vec3 from = muzzle(player);
		HitResult hit = player.pick(96.0, 1.0F, false);
		Vec3 line = hit.getLocation().subtract(from);
		double length = line.length();
		Vec3 step = line.normalize();
		for (double d = 0.5; d < length; d += 0.6) {
			Vec3 at = from.add(step.scale(d));
			client.level.addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, step.x * 0.3, step.y * 0.3, step.z * 0.3);
			if (((int) (d * 2)) % 4 == 0) client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 0, 0, 0);
		}
		for (int i = 0; i < 6; i++) {
			client.level.addParticle(ParticleTypes.FLAME, from.x, from.y, from.z,
					step.x * 0.12 + (Math.random() - 0.5) * 0.05, step.y * 0.12 + (Math.random() - 0.5) * 0.05,
					step.z * 0.12 + (Math.random() - 0.5) * 0.05);
			client.level.addParticle(ParticleTypes.SMOKE, from.x, from.y, from.z, 0, 0.03, 0);
		}
		Vec3 end = hit.getLocation();
		for (int i = 0; i < 6; i++) client.level.addParticle(ParticleTypes.SMOKE, end.x, end.y, end.z, 0, 0.02, 0);
		client.level.addParticle(ParticleTypes.LAVA, end.x, end.y, end.z, 0, 0, 0);
		player.setXRot(player.getXRot() - 1.4F);
	}

	private static void rocket(Minecraft client, LocalPlayer player) {
		flash = 5;
		Trail trail = new Trail();
		trail.position = muzzle(player);
		trail.velocity = player.getViewVector(1.0F).scale(1.8);
		ROCKETS.add(trail);
		player.setXRot(player.getXRot() - 4.0F);
	}

	/** Drawn on screen so it shows whatever the particle setting is. */
	private static void overlay(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (flash <= 0) return;
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		int size = height / 4;
		int fromX = width / 2 + width / 9;
		int fromY = height / 2 + height / 7;
		graphics.blit(RenderPipelines.GUI_TEXTURED, Pandemic.id("textures/gui/flash.png"),
				fromX - size / 2, fromY - size / 2, 0, 0, size, size, size, size);
		for (int i = 2; i < 22; i++) {
			int x = fromX + (width / 2 - fromX) * i / 22;
			int y = fromY + (height / 2 - fromY) * i / 22;
			int thick = i < 10 ? 3 : 2;
			graphics.fill(x, y, x + thick, y + thick, i % 2 == 0 ? 0xFFFFE070 : 0xFFFF9020);
		}
	}
}
