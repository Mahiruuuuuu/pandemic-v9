package com.pandemic;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Spawning, blood moon rules and removal of the ordinary zombies. */
public class Outbreak {
	private record Placed(ServerLevel level, BlockPos pos, long expires) { }

	private static final List<Placed> PLACED = new ArrayList<>();
	private long ticks;
	private boolean wasBlood;
	private Boolean wasRain;

	/** Blocks the infected stack are temporary. */
	public static void remember(ServerLevel level, BlockPos pos) {
		PLACED.add(new Placed(level, pos, level.getGameTime() + 20 * 120));
	}

	public static void clearAll() {
		PLACED.forEach(Outbreak::remove);
		PLACED.clear();
	}

	private static void remove(Placed placed) {
		if (placed.level().getBlockState(placed.pos()).is(Blocks.MOSSY_COBBLESTONE)) {
			placed.level().setBlockAndUpdate(placed.pos(), Blocks.AIR.defaultBlockState());
		}
	}

	public void tick(MinecraftServer server) {
		ticks++;
		ServerLevel overworld = server.overworld();
		boolean blood = Moon.isBloodMoon(overworld) && overworld.getDifficulty() != Difficulty.PEACEFUL;

		boolean rain = Moon.isBloodRain(overworld) && overworld.getDifficulty() != Difficulty.PEACEFUL;
		boolean cursed = blood || rain;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!cursed || player.isSpectator()) continue;
			// No sleeping it off, and no running to another dimension.
			if (player.isSleeping()) {
				player.stopSleepInBed(true, true);
				player.sendSystemMessage(Component.literal("§4Bạn không thể ngủ trong ngày bị nguyền này..."));
			}
			player.setPortalCooldown(100);
		}

		if (ticks % 20 != 0) {
			return;
		}

		if (blood && !wasBlood) {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				player.sendSystemMessage(Component.literal("§4§lSIÊU TRĂNG MÁU ĐÃ LÊN. Chạy đi."));
				ServerLevel level = player.level();
				level.playSound(null, player.getX(), player.getY(), player.getZ(), Pandemic.SIREN, SoundSource.AMBIENT, 2.0F, 0.7F);
			}
		}
		wasBlood = blood;

		// The blood rain day lasts 1.3 times as long as a normal one.
		if (wasRain == null ? rain : wasRain != rain) {
			run(server, rain ? "time rate 0.769" : "time rate 1");
			if (rain) {
				run(server, "weather clear 30000");
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					player.sendSystemMessage(Component.literal("§4§lMƯA MÁU đã bắt đầu. Bóng tối sẽ kéo dài..."));
					player.level().playSound(null, player.getX(), player.getY(), player.getZ(), Pandemic.SIREN, SoundSource.AMBIENT, 2.0F, 0.5F);
				}
			}
		}
		wasRain = rain;

		Iterator<Placed> it = PLACED.iterator();
		while (it.hasNext()) {
			Placed placed = it.next();
			if (placed.level().getGameTime() >= placed.expires()) {
				remove(placed);
				it.remove();
			}
		}

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerLevel level = player.level();
			removeOldZombies(level, player);
			if (player.isSpectator() || level.dimension() != Level.OVERWORLD || level.getDifficulty() == Difficulty.PEACEFUL) continue;
			if (ticks % 60 != 0) continue;

			int limit = cursed ? 24 : Moon.isNight(level) ? 10 : 3;
			int count = level.getEntitiesOfClass(PlagueEntity.class, player.getBoundingBox().inflate(64)).size();
			int wave = cursed ? 5 : Moon.isNight(level) ? 2 : 1;
			for (int i = 0; i < wave && count + i < limit; i++) spawn(level, player);
		}
	}

	private static void run(MinecraftServer server, String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
	}

	/** The ordinary zombie family does not exist in this world. Named ones are kept. */
	private void removeOldZombies(ServerLevel level, ServerPlayer player) {
		for (Monster mob : level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(128), m -> {
			EntityType<?> type = m.getType();
			return !m.hasCustomName() && (type == EntityType.ZOMBIE || type == EntityType.HUSK
					|| type == EntityType.DROWNED || type == EntityType.ZOMBIE_VILLAGER);
		})) {
			mob.discard();
		}
	}

	private void spawn(ServerLevel level, ServerPlayer player) {
		RandomSource random = level.getRandom();
		int roll = random.nextInt(100);
		Kind kind = roll < 30 ? Kind.WALKER : roll < 45 ? Kind.SPRINTER : roll < 57 ? Kind.RUNT : roll < 64 ? Kind.BRUTE
				: roll < 74 ? Kind.IRONCLAD : roll < 83 ? Kind.TOXIC : roll < 91 ? Kind.SCREAMER : Kind.BOMBER;
		// Mangled variants only come out in the blood rain.
		if (Moon.isBloodRain(level) && random.nextInt(100) < 60) {
			int pick = random.nextInt(100);
			kind = pick < 10 ? Kind.FLESH : pick < 30 ? Kind.HEADLESS : pick < 48 ? Kind.TENTACLE
					: pick < 66 ? Kind.ONEARM : pick < 82 ? Kind.ONELEG : Kind.CRAWLER;
		}
		boolean surface = level.canSeeSky(player.blockPosition());

		for (int attempt = 0; attempt < 12; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double range = 22 + random.nextInt(18);
			BlockPos pos = BlockPos.containing(player.getX() + Math.cos(angle) * range,
					player.getY() + (surface ? 0 : random.nextInt(7) - 3), player.getZ() + Math.sin(angle) * range);
			if (!level.hasChunkAt(pos)) continue;
			if (surface) pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
			if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
			if (!level.getFluidState(pos).isEmpty()) continue;
			EntityType<PlagueEntity> type = Pandemic.TYPES.get(kind);
			if (!level.noCollision(type.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))) continue;
			type.spawn(level, pos, EntitySpawnReason.EVENT);
			return;
		}
	}


}
