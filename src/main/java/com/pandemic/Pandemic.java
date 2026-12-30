package com.pandemic;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

public class Pandemic implements ModInitializer {
	public static final String ID = "pandemic";
	public static final Map<Kind, EntityType<PlagueEntity>> TYPES = new EnumMap<>(Kind.class);

	public static final SoundEvent GROAN = sound("groan");
	public static final SoundEvent SHRIEK = sound("shriek");
	public static final SoundEvent BITE = sound("bite");
	public static final SoundEvent DIE = sound("die");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent SIREN = sound("siren");
	public static final SoundEvent BLOODNIGHT = sound("bloodnight");

	public static final SoundEvent PISTOL_SHOT = sound("pistol_shot");
	public static final SoundEvent AK_SHOT = sound("ak_shot");
	public static final SoundEvent RELOAD = sound("reload");
	public static final SoundEvent EMPTY = sound("empty");

	public static final SoundEvent ROCKET_LAUNCH = sound("rocket_launch");

	public static EntityType<SoldierEntity> SOLDIER;
	public static EntityType<SoldierEntity> SURVIVOR;

	public static final SoundEvent RAIN = sound("rain");

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(ID, path);
	}

	private static SoundEvent sound(String name) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id(name), SoundEvent.createVariableRangeEvent(id(name)));
	}

	@Override
	public void onInitialize() {
		for (Kind kind : Kind.values()) {
			ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(kind.id));
			EntityType<PlagueEntity> type = EntityType.Builder
					.<PlagueEntity>of((t, level) -> new PlagueEntity(t, level, kind), MobCategory.MONSTER)
					.sized(kind == Kind.CRAWLER ? 0.8F : 0.6F, kind == Kind.CRAWLER ? 0.8F : 1.95F)
					.clientTrackingRange(8)
					.build(key);
			Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
			FabricDefaultAttributeRegistry.register(type, PlagueEntity.attributes(kind));
			TYPES.put(kind, type);
		}
		Registry.register(BuiltInRegistries.FEATURE, id("city"), new CityFeature(NoneFeatureConfiguration.CODEC));
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.TOP_LAYER_MODIFICATION,
				ResourceKey.create(Registries.PLACED_FEATURE, id("city")));
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				dispatcher.register(Commands.literal("pandemic").then(Commands.literal("city").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					player.sendSystemMessage(Component.literal(CityFeature.describeNearest(player.level().getSeed(),
							player.getBlockX(), player.getBlockZ())));
					return 1;
				}))));

		ResourceKey<EntityType<?>> soldierKey = ResourceKey.create(Registries.ENTITY_TYPE, id("soldier"));
		SOLDIER = EntityType.Builder.<SoldierEntity>of(SoldierEntity::new, MobCategory.MISC)
				.sized(0.6F, 1.95F)
				.clientTrackingRange(10)
				.build(soldierKey);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, soldierKey, SOLDIER);
		FabricDefaultAttributeRegistry.register(SOLDIER, SoldierEntity.attributes());

		ResourceKey<EntityType<?>> survivorKey = ResourceKey.create(Registries.ENTITY_TYPE, id("survivor"));
		SURVIVOR = EntityType.Builder.<SoldierEntity>of(SoldierEntity::new, MobCategory.MISC)
				.sized(0.6F, 1.95F)
				.clientTrackingRange(10)
				.build(survivorKey);
		Registry.register(BuiltInRegistries.ENTITY_TYPE, survivorKey, SURVIVOR);
		FabricDefaultAttributeRegistry.register(SURVIVOR, SoldierEntity.attributes());

		Arsenal.register();
		ServerTickEvents.END_SERVER_TICK.register(Rockets::tick);
		ServerTickEvents.END_SERVER_TICK.register(Acid::tick);

		Outbreak outbreak = new Outbreak();
		ServerTickEvents.END_SERVER_TICK.register(outbreak::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			Outbreak.clearAll();
			Rockets.clear();
			Acid.clear();
		});
	}
}
