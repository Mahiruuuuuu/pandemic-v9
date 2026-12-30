package com.pandemic;

import java.util.List;
import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;

/** Guns, parts, the workbench and what everything costs. */
public final class Arsenal {
	public static final Item PISTOL = item("pistol", p -> new GunItem(p, false, 12, 8.0F), new Item.Properties().durability(13));
	public static final Item AK47 = item("ak47", p -> new GunItem(p, true, 30, 7.0F), new Item.Properties().durability(31));
	public static final Item PISTOL_AMMO = item("pistol_ammo", Item::new, new Item.Properties());
	public static final Item RIFLE_AMMO = item("rifle_ammo", Item::new, new Item.Properties());
	public static final Item STEEL_PLATE = item("steel_plate", Item::new, new Item.Properties());
	public static final Item BULLET_CASING = item("bullet_casing", Item::new, new Item.Properties());
	public static final Item GUN_SPRING = item("gun_spring", Item::new, new Item.Properties());
	public static final Item GUN_GRIP = item("gun_grip", Item::new, new Item.Properties());
	public static final Item GUN_BARREL = item("gun_barrel", Item::new, new Item.Properties());
	public static final Item GUN_STOCK = item("gun_stock", Item::new, new Item.Properties());
	public static final Item AK_RECEIVER = item("ak_receiver", Item::new, new Item.Properties());

	public static final Item RPG = item("rpg", RpgItem::new, new Item.Properties().stacksTo(1));
	public static final Item ROCKET = item("rocket", Item::new, new Item.Properties());
	public static final Item FIRE_ROCKET = item("fire_rocket", Item::new, new Item.Properties());
	public static final Item CLUSTER_ROCKET = item("cluster_rocket", Item::new, new Item.Properties());
	public static final Item WARHEAD = item("warhead", Item::new, new Item.Properties());
	public static final Item ROCKET_MOTOR = item("rocket_motor", Item::new, new Item.Properties());
	public static final Item LAUNCH_TUBE = item("launch_tube", Item::new, new Item.Properties());
	public static final Item OPTICS = item("optics", Item::new, new Item.Properties());

	public static final Block GUN_BENCH = bench();
	public static final MenuType<GunMenu> MENU = Registry.register(BuiltInRegistries.MENU, Pandemic.id("gun_bench"),
			new MenuType<>(GunMenu::new, FeatureFlagSet.of()));

	public record Cost(Item item, int count) { }

	public record Recipe(Item result, int count, List<Cost> costs) { }

	public static final List<Recipe> RECIPES = List.of(
			new Recipe(STEEL_PLATE, 2, List.of(new Cost(Items.IRON_INGOT, 3))),
			new Recipe(BULLET_CASING, 8, List.of(new Cost(Items.COPPER_INGOT, 1))),
			new Recipe(PISTOL_AMMO, 12, List.of(new Cost(BULLET_CASING, 6), new Cost(Items.GUNPOWDER, 2), new Cost(Items.IRON_INGOT, 1))),
			new Recipe(RIFLE_AMMO, 30, List.of(new Cost(BULLET_CASING, 10), new Cost(Items.GUNPOWDER, 4), new Cost(Items.IRON_INGOT, 2))),
			new Recipe(GUN_SPRING, 2, List.of(new Cost(Items.IRON_INGOT, 2))),
			new Recipe(GUN_GRIP, 1, List.of(new Cost(Items.STICK, 4), new Cost(Items.LEATHER, 1))),
			new Recipe(GUN_BARREL, 1, List.of(new Cost(STEEL_PLATE, 2))),
			new Recipe(GUN_STOCK, 1, List.of(new Cost(Items.STICK, 8), new Cost(STEEL_PLATE, 1))),
			new Recipe(AK_RECEIVER, 1, List.of(new Cost(STEEL_PLATE, 4), new Cost(GUN_SPRING, 2))),
			new Recipe(PISTOL, 1, List.of(new Cost(GUN_BARREL, 1), new Cost(GUN_GRIP, 1), new Cost(GUN_SPRING, 1), new Cost(STEEL_PLATE, 2))),
			new Recipe(AK47, 1, List.of(new Cost(AK_RECEIVER, 1), new Cost(GUN_BARREL, 2), new Cost(GUN_STOCK, 1), new Cost(GUN_GRIP, 1))),
			new Recipe(LAUNCH_TUBE, 1, List.of(new Cost(STEEL_PLATE, 5))),
			new Recipe(OPTICS, 1, List.of(new Cost(Items.GLASS, 2), new Cost(Items.COPPER_INGOT, 1))),
			new Recipe(WARHEAD, 1, List.of(new Cost(Items.GUNPOWDER, 3), new Cost(STEEL_PLATE, 1))),
			new Recipe(ROCKET_MOTOR, 1, List.of(new Cost(Items.GUNPOWDER, 2), new Cost(Items.IRON_INGOT, 1))),
			new Recipe(ROCKET, 2, List.of(new Cost(WARHEAD, 2), new Cost(ROCKET_MOTOR, 2))),
			new Recipe(FIRE_ROCKET, 1, List.of(new Cost(ROCKET, 1), new Cost(Items.COAL, 3))),
			new Recipe(CLUSTER_ROCKET, 1, List.of(new Cost(ROCKET, 1), new Cost(Items.GUNPOWDER, 3), new Cost(STEEL_PLATE, 1))),
			new Recipe(RPG, 1, List.of(new Cost(LAUNCH_TUBE, 1), new Cost(OPTICS, 1), new Cost(GUN_GRIP, 2), new Cost(GUN_SPRING, 2))));

	private Arsenal() { }

	private static <T extends Item> T item(String name, Function<Item.Properties, T> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Pandemic.id(name));
		T item = factory.apply(properties.setId(key));
		Registry.register(BuiltInRegistries.ITEM, key, item);
		return item;
	}

	private static Block bench() {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Pandemic.id("gun_bench"));
		Block block = new GunBenchBlock(BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.WOOD).noOcclusion().setId(key));
		Registry.register(BuiltInRegistries.BLOCK, key, block);
		item("gun_bench", p -> new BlockItem(block, p), new Item.Properties().useBlockDescriptionPrefix());
		return block;
	}

	public static void register() {
		CreativeModeTab tab = FabricCreativeModeTab.builder()
				.icon(() -> new ItemStack(AK47))
				.title(Component.translatable("creativeTab.pandemic"))
				.displayItems((parameters, output) -> {
					output.accept(PISTOL);
					output.accept(AK47);
					output.accept(PISTOL_AMMO);
					output.accept(RIFLE_AMMO);
					output.accept(GUN_BENCH.asItem());
					output.accept(STEEL_PLATE);
					output.accept(BULLET_CASING);
					output.accept(GUN_SPRING);
					output.accept(GUN_GRIP);
					output.accept(GUN_BARREL);
					output.accept(GUN_STOCK);
					output.accept(AK_RECEIVER);
					output.accept(RPG);
					output.accept(ROCKET);
					output.accept(FIRE_ROCKET);
					output.accept(CLUSTER_ROCKET);
					output.accept(WARHEAD);
					output.accept(ROCKET_MOTOR);
					output.accept(LAUNCH_TUBE);
					output.accept(OPTICS);
				})
				.build();
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
				ResourceKey.create(BuiltInRegistries.CREATIVE_MODE_TAB.key(), Pandemic.id("guns")), tab);
	}
}
