package com.pandemic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.serialization.Codec;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A 1000 x 1000 ruined city. Every block is a pure function of the world seed and its
 * position, so each chunk can be generated on its own.
 */
public class CityFeature extends Feature<NoneFeatureConfiguration> {
	private static final int REGION = 3072;
	private static final int SIZE = 1000;
	private static final int CELL = 48;
	private static final int LOTS = 20;
	private static final int BASE = 70;
	private static final int W = 30;

	private static final Map<String, BlockState> CACHE = new ConcurrentHashMap<>();

	private static BlockState b(String name) {
		return CACHE.computeIfAbsent(name, n -> BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(n)).defaultBlockState());
	}

	private static BlockState stair(String name, Direction facing) {
		return b(name).setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
	}

	private static BlockState lamp() {
		return b("lantern").setValue(BlockStateProperties.HANGING, true);
	}

	private static final BlockState AIR = b("air");
	private static final BlockState ASPHALT = b("gray_concrete");
	private static final BlockState CRACK = b("blackstone");
	private static final BlockState LINE = b("yellow_concrete");
	private static final BlockState WHITE = b("white_concrete");
	private static final BlockState PAVE = b("smooth_stone");
	private static final BlockState MOSS = b("moss_block");
	private static final BlockState STONE = b("stone");
	private static final BlockState CHEST = b("chest");
	private static final BlockState LADDER = b("ladder");
	private static final BlockState COBWEB = b("cobweb");
	private static final String[] LOOT = {"food", "medical", "weapons", "tools", "valuables", "misc"};

	public CityFeature(Codec<NoneFeatureConfiguration> codec) {
		super(codec);
	}

	private static long hash(long... values) {
		long h = 0x9E3779B97F4A7C15L;
		for (long v : values) {
			h ^= v + 0x632BE59BD9B4E019L + (h << 6) + (h >>> 2);
			h *= 0xBF58476D1CE4E5B9L;
			h ^= h >>> 29;
		}
		return h;
	}

	private static int rand(int bound, long... values) {
		return (int) Math.floorMod(hash(values) >>> 8, (long) bound);
	}

	/** Centre of the city belonging to a region. The first one is always near spawn. */
	private static int[] center(long seed, int rx, int rz) {
		if (rx == 0 && rz == 0) return new int[] {700, 0};
		return new int[] {rx * REGION + rand(1800, seed, rx, rz, 1) - 900, rz * REGION + rand(1800, seed, rx, rz, 2) - 900};
	}

	public static String describeNearest(long seed, int x, int z) {
		int rx = Math.floorDiv(x + REGION / 2, REGION);
		int rz = Math.floorDiv(z + REGION / 2, REGION);
		int[] best = null;
		double distance = Double.MAX_VALUE;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				int[] c = center(seed, rx + i, rz + j);
				double d = Math.hypot(c[0] - x, c[1] - z);
				if (d < distance) {
					distance = d;
					best = c;
				}
			}
		}
		return "Thành phố gần nhất: X " + best[0] + ", Z " + best[1] + " (cách " + (int) distance + " ô). Thử: /tp @s "
				+ best[0] + " 318 " + best[1];
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
		WorldGenLevel level = context.level();
		long seed = level.getSeed();
		int startX = context.origin().getX() & ~15;
		int startZ = context.origin().getZ() & ~15;
		int rx = Math.floorDiv(startX + 8 + REGION / 2, REGION);
		int rz = Math.floorDiv(startZ + 8 + REGION / 2, REGION);
		int[] c = center(seed, rx, rz);
		int minX = c[0] - SIZE / 2;
		int minZ = c[1] - SIZE / 2;
		if (startX + 15 < minX || startX >= minX + SIZE || startZ + 15 < minZ || startZ >= minZ + SIZE) return false;

		long city = hash(seed, rx, rz);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		// Columns belonging to one of the mod's structures are left untouched.
		List<BoundingBox> keep = new ArrayList<>();
		ChunkAccess chunk = level.getChunk(startX >> 4, startZ >> 4);
		for (var entry : chunk.getAllReferences().entrySet()) {
			Structure structure = entry.getKey();
			Identifier name = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getKey(structure);
			if (name == null || !name.getNamespace().equals("pandemic")) continue;
			for (long reference : entry.getValue()) {
				StructureStart start = level.getChunk((int) reference, (int) (reference >>> 32), ChunkStatus.STRUCTURE_STARTS)
						.getStartForStructure(structure);
				if (start != null && start.isValid()) keep.add(start.getBoundingBox());
			}
		}

		for (int x = startX; x < startX + 16; x++) {
			for (int z = startZ; z < startZ + 16; z++) {
				int dx = x - minX;
				int dz = z - minZ;
				if (dx < 0 || dz < 0 || dx >= SIZE || dz >= SIZE) continue;
				boolean occupied = false;
				for (BoundingBox box : keep) {
					occupied |= x >= box.minX() - 4 && x <= box.maxX() + 4 && z >= box.minZ() - 4 && z <= box.maxZ() + 4;
				}
				if (!occupied) column(level, pos, city, x, z, dx, dz);
			}
		}
		return true;
	}

	private void column(WorldGenLevel level, BlockPos.MutableBlockPos pos, long city, int x, int z, int dx, int dz) {
		// Flatten: clear everything above street level and fill the hollows below it.
		int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
		for (int y = BASE + 1; y <= Math.min(318, surface + 8); y++) {
			pos.set(x, y, z);
			if (!level.getBlockState(pos).isAir()) level.setBlock(pos, AIR, 2);
		}
		for (int y = BASE - 1; y > BASE - 40; y--) {
			pos.set(x, y, z);
			BlockState state = level.getBlockState(pos);
			if (!state.isAir() && state.getFluidState().isEmpty()) break;
			level.setBlock(pos, STONE, 2);
		}

		int i = dx / CELL;
		int j = dz / CELL;
		int u = dx % CELL;
		int v = dz % CELL;
		boolean road = u < 10 || v < 10 || i >= LOTS || j >= LOTS;
		BlockState ground = road ? (rand(14, city, x, z) == 0 ? CRACK : ASPHALT)
				: (rand(9, city, x, z, 3) == 0 ? MOSS : PAVE);
		if (road && ((u == 4 && v % 6 < 3) || (v == 4 && u % 6 < 3))) ground = LINE;
		if (road && ((u < 10 && v >= 11 && v <= 14 && u % 2 == 1) || (v < 10 && u >= 11 && u <= 14 && v % 2 == 1))) ground = WHITE;
		pos.set(x, BASE, z);
		level.setBlock(pos, ground, 2);

		for (int y = 1; y <= 244; y++) {
			BlockState state = null;
			int lootType = -1;
			// Own lot first, then lots to the west whose towers lean or have fallen this way.
			for (int back = 0; back <= 2 && state == null; back++) {
				int li = i - back;
				if (li < 0 || li >= LOTS || j >= LOTS) continue;
				Lot lot = lot(city, li, j);
				state = sample(lot, u + back * CELL, y, v);
				if (state == CHEST) lootType = lot.loot(y);
			}
			if (state == null && road) state = street(city, x, y, z, u, v);
			if (state == null || state == AIR) continue;
			pos.set(x, BASE + y, z);
			level.setBlock(pos, state, 2);
			if (state == CHEST && level.getBlockEntity(pos) instanceof RandomizableContainer container) {
				String table = "chests/" + LOOT[lootType < 0 ? 5 : lootType];
				container.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("pandemic", table)));
				container.setLootTableSeed(hash(city, x, y, z));
			}
		}
	}

	private BlockState street(long city, int x, int y, int z, int u, int v) {
		boolean post = (u == 9 && v % 16 == 12) || (v == 9 && u % 16 == 12);
		if (post) {
			if (y <= 6) return b("iron_bars");
			if (y == 7) return b("smooth_stone");
			return y == 8 && rand(3, city, x, z, 4) != 0 ? b("soul_lantern") : null;
		}
		// Bus shelters, kiosks and sidewalk trees.
		if (u == 9 && v >= 24 && v <= 29) {
			int kind = rand(5, city, x, Math.floorDiv(z, 48), 31);
			if (kind == 0) return y <= 3 && (v == 24 || v == 29) ? b("iron_bars") : y == 4 ? b("smooth_stone_slab") : y == 1 ? b("spruce_slab") : null;
			if (kind == 1 && v <= 26) return y <= 2 ? b("red_terracotta") : y == 3 ? b("red_wool") : null;
			if (kind == 2 && v == 26) return y <= 4 ? b("oak_log") : y <= 6 ? b("oak_leaves") : null;
		}
		// Abandoned cars and buses.
		if (y <= 4 && u >= 5 && u <= 7 && v >= 16) {
			int slot = Math.floorDiv(z, 16);
			int along = Math.floorMod(z, 16);
			if (rand(3, city, x - u, slot, 5) == 0) {
				boolean bus = rand(6, city, x - u, slot, 8) == 0;
				int length = bus ? 12 : 6;
				if (along < length) {
					String[] paints = {"red_concrete", "blue_concrete", "white_concrete", "yellow_concrete", "light_gray_concrete", "green_concrete", "black_concrete"};
					BlockState paint = b(paints[rand(paints.length, city, x - u, slot, 6)]);
					boolean end = along == 0 || along == length - 1;
					if (y == 1) return u != 6 && (along == 1 || along == length - 2) ? b("blackstone") : paint;
					if (y == 2) return end && !bus ? null : rand(5, city, x, z, 7) == 0 ? COBWEB : end || along % 4 == 0 ? paint : b("glass");
					if (y == 3) return !bus && (along < 2 || along > 3) ? null : paint;
				}
			}
		}
		int roll = rand(200, city, x, y, z);
		if (y == 1 && roll < 3) return b("stone_brick_slab");
		if (y == 1 && roll < 5) return b("cobblestone");
		return null;
	}

	// ---- building kinds ----
	private static final int GLASS_TOWER = 0, TWIST = 1, ROUND = 2, OCTAGON = 3, CROSS = 4, TAPER = 5, STACKED = 6, FINS = 7,
			WEDGE = 8, TWIN = 9, TERRACE = 10, DECO = 11, GOTHIC = 12, PAGODA = 13, BRICK_FLATS = 14, CLOCK = 15, MUSEUM = 16,
			MEDITERRANEAN = 17, ROW_HOUSES = 18, SUBURB = 19, VILLA = 20, PARK = 21, PLAZA = 22, FACTORY = 23, CONSTRUCTION = 24,
			OPERA = 25, MARKET = 26, RUBBLE_LOT = 27;
	private static final int[] CENTRE = {GLASS_TOWER, TWIST, DECO, ROUND, STACKED, GOTHIC, OCTAGON, TAPER, TWIN, FINS, CROSS, WEDGE,
			PLAZA, TERRACE, CLOCK};
	private static final int[] MIDDLE = {BRICK_FLATS, DECO, MUSEUM, TERRACE, PAGODA, CROSS, MEDITERRANEAN, ROW_HOUSES, FINS, PARK,
			GOTHIC, ROUND, OPERA, MARKET, CLOCK, STACKED, CONSTRUCTION, OCTAGON};
	private static final int[] OUTER = {SUBURB, ROW_HOUSES, VILLA, BRICK_FLATS, PARK, FACTORY, MEDITERRANEAN, MARKET, SUBURB, PAGODA,
			VILLA, CONSTRUCTION, MUSEUM, RUBBLE_LOT, ROW_HOUSES};

	// ---- room themes: each floor picks its own ----
	private static final int LIVING = 0, BEDROOM = 1, KITCHEN = 2, CUBICLES = 3, MEETING = 4, SERVERS = 5, LIBRARY = 6,
			RESTAURANT = 7, BAR = 8, GYM = 9, CLINIC = 10, CLASSROOM = 11, SHOP = 12, STORAGE = 13, GALLERY = 14, THEATRE = 15,
			GREENHOUSE = 16, LAUNDRY = 17, CASINO = 18, ARMOURY = 19, VAULT = 20, MUSIC = 21;
	private static final int[] THEME_LOOT = {5, 5, 0, 5, 5, 3, 5, 0, 0, 5, 1, 5, 0, 3, 4, 5, 0, 5, 4, 2, 4, 5};
	private static final int[] HOMES = {LIVING, BEDROOM, KITCHEN, BEDROOM, LAUNDRY, LIVING, MUSIC};
	private static final int[] WORK = {CUBICLES, MEETING, SERVERS, CUBICLES, STORAGE, GYM, RESTAURANT, CLINIC, CUBICLES, VAULT};
	private static final int[] OLD = {LIBRARY, GALLERY, LIVING, BAR, MUSIC, THEATRE, BEDROOM, CASINO, CLASSROOM};
	private static final int[] PUBLIC = {SHOP, RESTAURANT, CLINIC, GYM, CLASSROOM, BAR, THEATRE, GREENHOUSE, CASINO, ARMOURY, SHOP};

	/** Everything about one building, derived from its lot. */
	private record Lot(long id, int kind, int height, int fate, int colour) {
		int theme(int floor) {
			int[] set = switch (kind) {
				case BRICK_FLATS, MEDITERRANEAN, ROW_HOUSES, SUBURB, VILLA -> HOMES;
				case GOTHIC, DECO, PAGODA, CLOCK, MUSEUM, OPERA -> OLD;
				case MARKET, FACTORY -> PUBLIC;
				default -> floor == 0 ? PUBLIC : rand(3, id, floor, 40) == 0 ? (rand(2, id, floor, 41) == 0 ? HOMES : PUBLIC) : WORK;
			};
			return set[rand(set.length, id, floor, 42)];
		}

		int loot(int y) {
			return THEME_LOOT[theme((y - 1) / 5)];
		}
	}

	private static Lot lot(long city, int i, int j) {
		long id = hash(city, i, j, 77);
		double fromCentre = Math.hypot(i - 9.5, j - 9.5) / 10.0;
		int[] list = fromCentre < 0.4 ? CENTRE : fromCentre < 0.72 ? MIDDLE : OUTER;
		// Stepping through the list keeps neighbours from ever matching.
		int kind = list[Math.floorMod(i * 7 + j * 4 + rand(2, id, 1) + (int) Math.floorMod(city, 97L), list.length)];
		int tallest = fromCentre < 0.4 ? 230 : fromCentre < 0.72 ? 110 : 45;
		int height = 30 + rand(Math.max(1, tallest - 29), id, 2);
		if (fromCentre < 0.4 && rand(5, id, 3) == 0) height = 190 + rand(45, id, 4);
		height = switch (kind) {
			case PAGODA -> 36 + 6 * rand(6, id, 9);
			case CLOCK -> 50 + rand(50, id, 9);
			case MUSEUM, OPERA, MARKET -> 15 + 5 * rand(2, id, 9);
			case MEDITERRANEAN -> 20 + 5 * rand(4, id, 9);
			case BRICK_FLATS -> 25 + 5 * rand(9, id, 9);
			case ROW_HOUSES, SUBURB, VILLA, PARK, PLAZA, FACTORY, CONSTRUCTION, RUBBLE_LOT -> 60;
			default -> height;
		};
		int fateRoll = rand(100, id, 5);
		boolean tall = kind <= DECO;
		// 0 standing, 1 broken top, 2 leaning, 3 toppled
		int fate = !tall ? 0 : fateRoll < 55 ? 0 : fateRoll < 82 ? 1 : fateRoll < 90 && height <= 140 ? 2 : fateRoll < 96 ? 3 : 1;
		return new Lot(id, kind, height, fate, rand(8, id, 6));
	}

	private BlockState sample(Lot lot, int u, int y, int v) {
		int x = u - 14;
		int z = v - 14;
		if (lot.kind() >= ROW_HOUSES && lot.kind() != OPERA && lot.kind() != MARKET) {
			return y <= 60 && x >= 0 && z >= 0 && x < W && z < W ? low(lot, x, y, z) : null;
		}
		if (lot.fate() == 2) return y > lot.height() ? null : building(lot, x - (int) (y * 0.18), y, z);
		if (lot.fate() == 3) {
			int stump = 10 + rand(10, lot.id(), 8);
			if (x >= 0 && x < W) return y <= stump - rand(7, lot.id(), x / 3, z / 3) ? building(lot, x, y, z) : null;
			int along = x - W - 3;
			if (along < 0 || along >= Math.min(lot.height(), 66) || y > 24) return null;
			if (rand(100, lot.id(), along / 4, y / 4, z / 4) < 18) return y <= 2 ? b("cobblestone") : null;
			return building(lot, y + 3, along + 1, z);
		}
		if (lot.fate() == 1) {
			int top = lot.height() - rand(24, lot.id(), Math.floorDiv(x, 4), Math.floorDiv(z, 4));
			return y > top ? null : building(lot, x, y, z);
		}
		return y > lot.height() ? roof(lot, x, y - lot.height(), z) : building(lot, x, y, z);
	}

	/** The floor plan of a building at a given height. */
	private static boolean inside(Lot lot, int x, int y, int z) {
		double cx = x - 14.5;
		double cz = z - 14.5;
		double ax = Math.abs(cx);
		double az = Math.abs(cz);
		int height = lot.height();
		return switch (lot.kind()) {
			case TWIST -> {
				double angle = y * 0.013;
				double rx = cx * Math.cos(angle) + cz * Math.sin(angle);
				double rz = cz * Math.cos(angle) - cx * Math.sin(angle);
				yield Math.max(Math.abs(rx), Math.abs(rz)) <= 10.5;
			}
			case ROUND -> cx * cx + cz * cz <= 182;
			case OCTAGON -> ax <= 13 && az <= 13 && ax + az <= 19;
			case CROSS -> (ax <= 6 && az <= 14) || (az <= 6 && ax <= 14);
			case TAPER -> Math.max(ax, az) <= 14.5 - 9.0 * y / height;
			case STACKED -> {
				int block = (y - 1) / 20;
				yield Math.abs(cx - rand(9, lot.id(), block, 11) + 4) <= 10 && Math.abs(cz - rand(9, lot.id(), block, 12) + 4) <= 10;
			}
			case WEDGE -> ax <= 14 && az <= 11 && y <= height - x;
			case TWIN -> (x <= 11 || x >= 18 || (((y - 1) / 5) % 8 == 5 && z >= 12 && z <= 17)) && x >= 0 && x < W && az <= 12;
			case TERRACE -> ax <= 14 && cz >= -14 && cz <= 14 - 4 * (y * 5 / (height + 1));
			case DECO -> Math.max(ax, az) <= 14 - 3 * (y * 4 / (height + 1));
			case GOTHIC -> Math.max(ax, az) <= 9.5 || (ax <= 12.5 && az <= 12.5 && ax > 7 && az > 7 && y < height * 2 / 3);
			case PAGODA -> Math.max(ax, az) <= 9.5;
			case CLOCK -> Math.max(ax, az) <= 6.5;
			case BRICK_FLATS -> ax <= 13 && az <= 9;
			case MEDITERRANEAN -> ax <= 13 && az <= 13 && !(ax <= 5 && az <= 5 && y > 1);
			case OPERA -> cx * cx + cz * cz <= 196;
			default -> ax <= 14 && az <= 12;
		};
	}

	private BlockState building(Lot lot, int x, int y, int z) {
		if (x < -1 || z < -1 || x > W || z > W) return null;
		long id = lot.id();
		int kind = lot.kind();
		int floor = (y - 1) / 5;
		int ly = (y - 1) % 5;
		if (!inside(lot, x, y, z)) return ornament(lot, x, y, z, floor, ly);

		boolean edge = !inside(lot, x - 1, y, z) || !inside(lot, x + 1, y, z) || !inside(lot, x, y, z - 1) || !inside(lot, x, y, z + 1);

		// The ladder shaft.
		if (x == 14 && z == 15) return b("polished_andesite");
		if (x == 14 && z == 14) return LADDER;
		if (kind == TWIN && z == 15 && (x == 5 || x == 24)) return b("polished_andesite");
		if (kind == TWIN && z == 14 && (x == 5 || x == 24)) return LADDER;

		if (y > 6 && rand(100, id, x / 5, y / 6, z / 5) < 4) return null;
		if (edge) return facade(lot, x, y, z, floor, ly);
		if (ly == 4) return rand(40, id, x, y, z) == 0 ? null : floorBlock(lot, x, z, floor);
		return interior(lot, x, y, z, floor, ly);
	}

	private static BlockState floorBlock(Lot lot, int x, int z, int floor) {
		return switch (lot.theme(floor)) {
			case LIVING, BEDROOM, MUSIC -> b(lot.colour() % 2 == 0 ? "oak_planks" : "spruce_planks");
			case KITCHEN, LAUNDRY -> b((x + z) % 2 == 0 ? "white_concrete" : "light_blue_concrete");
			case RESTAURANT, BAR, THEATRE -> b("dark_oak_planks");
			case CASINO -> b((x / 2 + z / 2) % 2 == 0 ? "red_wool" : "black_wool");
			case CLINIC -> b("smooth_quartz");
			case GALLERY, VAULT -> b("polished_diorite");
			case GREENHOUSE -> b("moss_block");
			default -> b("smooth_stone");
		};
	}

	private BlockState facade(Lot lot, int x, int y, int z, int floor, int ly) {
		int c = lot.colour();
		int along = (x % 5 == 0 || z % 5 == 0) ? 0 : (x + z) % 5;
		boolean pillar = (x % 5 == 0 && z % 5 == 0) || (lot.kind() != ROUND && (x + z) % 7 == 0);
		boolean broken = rand(100, lot.id(), x, y, z) < 14;
		if (y <= 3 && ((x >= 13 && x <= 16) || (z >= 13 && z <= 16))) return null;
		String[] glasses = {"light_blue_stained_glass", "cyan_stained_glass", "blue_stained_glass", "gray_stained_glass",
				"black_stained_glass", "green_stained_glass", "orange_stained_glass", "light_gray_stained_glass"};
		String[] solids = {"white_concrete", "light_gray_concrete", "gray_concrete", "black_concrete", "cyan_terracotta",
				"white_terracotta", "brown_terracotta", "blue_terracotta"};
		BlockState glass = b(glasses[c]);
		BlockState solid;
		BlockState window = glass;
		switch (lot.kind()) {
			case GLASS_TOWER, TAPER -> solid = ly == 4 ? b(solids[c]) : pillar && c % 2 == 0 ? b("iron_block") : null;
			case TWIST -> solid = ly == 4 ? b("white_concrete") : null;
			case ROUND -> solid = ly == 4 || (x + z) % 6 == 0 ? b("smooth_quartz") : null;
			case OCTAGON -> solid = ly == 4 || pillar ? b("polished_deepslate") : null;
			case CROSS -> solid = ly <= 1 || ly == 4 ? b(solids[c]) : pillar ? b("white_concrete") : null;
			case STACKED -> solid = ly == 4 || ((y - 1) / 20) % 2 == 0 && along == 0 ? b(solids[(c + (y - 1) / 20) % 8]) : null;
			case FINS -> solid = ly == 4 || ly == 0 ? b("smooth_quartz") : (x + z) % 3 == 0 ? b("quartz_pillar") : null;
			case WEDGE -> solid = ly == 4 ? b("black_concrete") : (x + y) % 9 == 0 ? b("purpur_pillar") : null;
			case TWIN -> solid = ly == 4 || pillar ? b("polished_andesite") : null;
			case TERRACE -> solid = ly == 4 || ly == 0 ? b("white_concrete") : pillar ? b("oak_planks") : null;
			case DECO -> {
				solid = ly == 4 || (x + z) % 4 == 0 ? b(c % 2 == 0 ? "smooth_sandstone" : "stone_bricks") : null;
				window = b("orange_stained_glass");
			}
			case GOTHIC -> {
				solid = (ly >= 1 && ly <= 3 && (x + z) % 5 == 2) ? null : b(rand(5, lot.id(), x, y, z, 3) == 0 ? "cracked_deepslate_bricks" : "deepslate_bricks");
				window = b(c % 2 == 0 ? "purple_stained_glass" : "red_stained_glass");
			}
			case PAGODA -> {
				solid = (x + z) % 4 == 0 || ly == 4 || ly == 0 ? b("dark_oak_planks") : null;
				window = b("white_stained_glass");
			}
			case BRICK_FLATS -> {
				String brick = new String[] {"bricks", "mud_bricks", "red_nether_bricks", "stone_bricks"}[c % 4];
				solid = ly == 4 || ly == 0 || (x + z) % 4 < 2 ? b(brick) : null;
				window = b("glass");
			}
			case CLOCK -> {
				// Clock faces near the top.
				int dy = y - (lot.height() - 8);
				int off = (x == 8 || x == 21) ? Math.abs(z - 15) : Math.abs(x - 15);
				if (dy * dy + off * off <= 20) return b((off == 0 && dy >= 0) || (dy == 0 && off < 3) ? "black_concrete" : "white_concrete");
				solid = ly == 2 && off == 0 ? null : b(c % 2 == 0 ? "stone_bricks" : "bricks");
				window = b("glass");
			}
			case MUSEUM -> {
				solid = (x + z) % 4 < 2 ? b("quartz_pillar") : ly >= 1 && ly <= 3 ? null : b("smooth_quartz");
				window = b("glass");
			}
			case MEDITERRANEAN -> {
				solid = ly == 1 || ly == 2 ? ((x + z) % 4 == 1 ? null : b(c % 2 == 0 ? "white_terracotta" : "terracotta")) : b("smooth_sandstone");
				window = b("glass");
			}
			case OPERA -> {
				solid = (x + z) % 5 == 0 || ly == 4 ? b("calcite") : null;
				window = b("red_stained_glass");
			}
			default -> {
				solid = ly == 4 || ly == 0 || pillar ? b("waxed_oxidized_cut_copper") : null;
				window = b("glass");
			}
		}
		if (solid != null) {
			if (rand(20, lot.id(), x, y, z, 9) == 0) return b(y < 10 ? "mossy_cobblestone" : "cracked_stone_bricks");
			return solid;
		}
		return broken ? null : window;
	}

	/** Parts that stick out of a facade: balconies, buttresses, flared roofs, gardens. */
	private BlockState ornament(Lot lot, int x, int y, int z, int floor, int ly) {
		switch (lot.kind()) {
			case BRICK_FLATS -> {
				if ((z == 4 || z == 25) && x % 7 >= 2 && x % 7 <= 4 && x > 1 && x < 28 && floor > 0) {
					if (ly == 4) return b("stone_slab");
					if (ly == 0) return rand(3, lot.id(), x, floor, z) == 0 ? b("flowering_azalea") : b("iron_bars");
				}
			}
			case PAGODA -> {
				int r = Math.max(Math.abs(x * 2 - 29), Math.abs(z * 2 - 29)) / 2;
				int step = y % 6;
				if (y > 3 && step == 0 && r <= 13) return b("dark_prismarine_slab");
				if (y > 3 && step == 1 && r == 13) return b("red_nether_brick_wall");
				if (y > 3 && step == 5 && r <= 11) return b("dark_prismarine");
			}
			case TERRACE -> {
				if (x > 0 && x < 29 && z > 14 && z < 29 && inside(lot, x, Math.max(1, y - 5), z)) {
					if (ly == 0) return b("moss_block");
					if (ly == 1 && rand(5, lot.id(), x, y, z) == 0) return b("azalea");
				}
			}
			case GOTHIC -> {
				int ax = Math.abs(x * 2 - 29) / 2;
				int az = Math.abs(z * 2 - 29) / 2;
				if (ax >= 7 && ax <= 9 && az == 10 && y < lot.height() / 2) return b("deepslate_brick_wall");
			}
			case MUSEUM -> {
				if (z == 1 && x % 4 == 2 && y <= lot.height() - 2) return b("quartz_pillar");
				if (z >= 0 && z <= 2 && y == lot.height() - 1 && x > 0 && x < 29) return b("smooth_quartz");
			}
			default -> { }
		}
		return null;
	}

	private BlockState roof(Lot lot, int x, int up, int z) {
		if (x < 0 || z < 0 || x >= W || z >= W) return null;
		double cx = x - 14.5;
		double cz = z - 14.5;
		double r = Math.hypot(cx, cz);
		double square = Math.max(Math.abs(cx), Math.abs(cz));
		switch (lot.kind()) {
			case GOTHIC -> {
				double half = 10 - up * 0.45;
				if (half >= 0 && square <= half && square > half - 1.3) return b("deepslate_tiles");
				if (square < 1 && up < 32) return b("iron_bars");
			}
			case CLOCK -> {
				double half = 7 - up * 0.4;
				if (half >= 0 && square <= half && square > half - 1.3) return b("waxed_oxidized_copper");
				if (square < 1 && up < 24) return b("iron_bars");
			}
			case DECO -> {
				if (square <= Math.max(0, 3 - up / 5)) return b(up % 4 == 0 ? "gold_block" : "smooth_sandstone");
				if (square < 1 && up < 28) return b("iron_bars");
			}
			case OPERA, ROUND, MUSEUM -> {
				double radius = lot.kind() == ROUND ? 8 : 11;
				double d = Math.sqrt(r * r + up * up * 1.4);
				if (d <= radius && d > radius - 1.3) return b(lot.colour() % 2 == 0 ? "waxed_weathered_copper" : "smooth_quartz");
			}
			case PAGODA -> {
				double half = 13 - up * 1.3;
				if (half >= 0 && square <= half) return b("dark_prismarine");
				if (square < 1 && up < 16) return b("gold_block");
			}
			case GLASS_TOWER, TAPER, TWIST -> {
				if (square < 1 && up < 8 + lot.colour() * 2) return b("iron_bars");
				if (up == 1 && lot.colour() < 4 && r < 7 && r > 5.5) return b("yellow_concrete");
			}
			case BRICK_FLATS -> {
				if (up <= 3 && x >= 8 && x <= 12 && z >= 12 && z <= 16) return b("spruce_planks");
				if (up == 4 && x >= 7 && x <= 13 && z >= 11 && z <= 17) return b("dark_oak_slab");
			}
			case MEDITERRANEAN -> {
				if (up <= 6 && Math.abs(cz) <= 14 - up * 2 && Math.abs(cx) <= 13 && Math.abs(cz) > 12 - up * 2) return b("red_terracotta");
			}
			default -> {
				if (up == 1 && square > 9 && square < 10.5) return b("stone_brick_slab");
				if (up <= 3 && x >= 16 && x <= 20 && z >= 6 && z <= 10) return b("tuff_bricks");
				if (up == 1 && x % 6 == 2 && z % 7 == 3 && square < 8) return b("iron_trapdoor");
			}
		}
		return null;
	}

	/** Furniture. Every theme has its own, and every floor its own room layout. */
	private BlockState interior(Lot lot, int x, int y, int z, int floor, int ly) {
		long id = lot.id();
		int theme = lot.theme(floor);
		if (ly == 0 && ((x == 9 && z == 9) || (x == 20 && z == 20) || (x == 20 && z == 9))) {
			return rand(100, id, x, floor, z) < 30 ? CHEST : b("barrel");
		}
		int layout = rand(5, id, floor, 50);
		boolean wall = switch (layout) {
			case 0 -> z == 11 || z == 19;
			case 1 -> x == 11 || x == 19;
			case 2 -> x == 17 || (z == 12 && x < 17);
			case 3 -> Math.max(Math.abs(x - 14), Math.abs(z - 15)) == 5;
			default -> false;
		};
		if (wall) {
			boolean door = ly < 3 && ((x + z) % 8 == 3 || (x + z) % 8 == 4);
			String[] paint = {"white_concrete", "oak_planks", "light_gray_terracotta", "yellow_terracotta", "light_blue_terracotta", "stripped_birch_log"};
			return door || rand(18, id, x, y, z, 3) == 0 ? null : b(paint[rand(paint.length, id, floor, 51)]);
		}
		if (ly == 3 && rand(50, id, x, y, z) == 0) return COBWEB;
		if (ly == 3 && x % 8 == 6 && z % 8 == 6) return rand(3, id, x, floor, z) == 0 ? lamp() : null;
		if (ly == 0 && rand(60, id, x, y, z, 2) == 0) return b("cobblestone_slab");
		int gx = Math.floorMod(x + floor * 2, 6);
		int gz = Math.floorMod(z + floor, 6);
		int colour = rand(5, id, floor, 52);
		String wool = new String[] {"red", "blue", "green", "yellow", "purple"}[colour];
		switch (theme) {
			case LIVING -> {
				if (ly == 0 && gz == 1 && gx >= 1 && gx <= 3) return stair("oak_stairs", Direction.NORTH);
				if (gz == 3 && gx == 2) return ly == 0 ? b("oak_fence") : ly == 1 ? b("oak_pressure_plate") : null;
				if (ly == 0 && gz >= 2 && gz <= 4 && gx >= 1 && gx <= 3) return b(wool + "_carpet");
				if (ly <= 1 && gz == 5 && gx == 2) return ly == 0 ? b("chiseled_bookshelf") : b("black_concrete");
				if (ly == 0 && gx == 5 && gz == 5) return b("flowering_azalea");
			}
			case BEDROOM -> {
				if (ly == 0 && gx >= 1 && gx <= 2 && gz >= 1 && gz <= 3) return b(gz == 1 ? "white_wool" : wool + "_wool");
				if (ly == 0 && gx == 3 && gz == 1) return b("barrel");
				if (ly <= 2 && gx == 5 && gz <= 2) return b("spruce_planks");
				if (ly == 1 && gx == 3 && gz == 1) return b("lantern");
			}
			case KITCHEN -> {
				if (ly == 0 && gz == 0) return b(new String[] {"furnace", "smoker", "cauldron", "barrel", "crafting_table", "smooth_quartz"}[gx]);
				if (ly == 2 && gz == 0 && gx < 3) return b("spruce_slab");
				if (gz == 3 && gx >= 2 && gx <= 3) return ly == 0 ? b("smooth_quartz_slab") : null;
			}
			case CUBICLES -> {
				if (ly <= 1 && gx == 0 && gz <= 3) return b(wool + "_stained_glass");
				if (ly == 0 && gz == 2 && gx >= 2 && gx <= 3) return b("smooth_stone_slab");
				if (ly == 1 && gz == 2 && gx == 3) return b("black_concrete");
				if (ly == 0 && gz == 3 && gx == 2) return stair("oak_stairs", Direction.SOUTH);
				if (ly == 0 && gz == 5 && gx == 5) return b("composter");
			}
			case MEETING -> {
				if (ly == 0 && z >= 13 && z <= 17 && x >= 4 && x <= 25 && x != 14) return b(z == 15 ? "dark_oak_slab" : z == 13 || z == 17 ? "dark_oak_stairs" : "air");
				if (ly >= 1 && ly <= 2 && z == 3 && x >= 11 && x <= 18) return b("white_wool");
			}
			case SERVERS -> {
				if (gx == 2 && gz != 0) return ly <= 2 ? b(rand(6, id, x, y, z) == 0 ? "redstone_lamp" : "polished_blackstone") : null;
				if (ly == 0 && gx == 3 && gz == 0) return b("lightning_rod");
			}
			case LIBRARY -> {
				if ((gx == 1 || gx == 4) && gz <= 3) return ly <= 2 ? b("bookshelf") : null;
				if (ly == 0 && gz == 5 && gx == 2) return b("lectern");
			}
			case RESTAURANT -> {
				if (gx == 2 && gz == 2) return ly == 0 ? b("dark_oak_fence") : ly == 1 ? b(wool + "_carpet") : null;
				if (ly == 0 && gz == 2 && gx == 1) return stair("spruce_stairs", Direction.WEST);
				if (ly == 0 && gz == 2 && gx == 3) return stair("spruce_stairs", Direction.EAST);
				if (ly == 1 && gx == 2 && gz == 5) return b("cake");
				if (ly == 0 && gx == 2 && gz == 5) return b("smooth_quartz");
			}
			case BAR -> {
				if (ly == 0 && z == 8 && x > 4 && x < 25) return b("stripped_dark_oak_log");
				if (ly <= 2 && z == 4 && x > 4 && x < 25) return ly == 1 && x % 2 == 0 ? b("brewing_stand") : b("barrel");
				if (ly == 0 && z == 9 && x % 3 == 0) return b("spruce_fence");
				if (ly == 0 && z > 14 && gx == 2 && gz == 2) return b("jukebox");
			}
			case GYM -> {
				if (ly == 0 && gx <= 2 && gz == 1) return b(gx == 1 ? "iron_bars" : "anvil");
				if (ly <= 2 && gx == 4 && gz == 4) return b("hay_block");
				if (ly == 0 && gx >= 1 && gx <= 3 && gz >= 3 && gz <= 4) return b("blue_carpet");
			}
			case CLINIC -> {
				if (ly == 0 && gx == 2 && gz >= 1 && gz <= 2) return b("quartz_slab");
				if (ly <= 1 && gx == 3 && gz == 1) return b("iron_bars");
				if (ly <= 2 && gx == 0 && gz <= 3) return b("white_wool");
				if (ly == 0 && gx == 4 && gz == 4) return b("brewing_stand");
			}
			case CLASSROOM -> {
				if (ly == 0 && x % 3 == 1 && z % 3 == 1 && z > 7) return b("oak_slab");
				if (ly == 0 && x % 3 == 1 && z % 3 == 2 && z > 7) return stair("oak_stairs", Direction.SOUTH);
				if (ly >= 1 && ly <= 2 && z == 4 && x >= 8 && x <= 21) return b("green_concrete");
				if (ly == 0 && z == 6 && x == 14) return b("lectern");
			}
			case SHOP -> {
				if (gx == 2 && gz >= 1 && gz <= 4) return ly == 0 ? b(rand(2, id, x, y, z) == 0 ? "barrel" : "composter") : ly == 1 ? b("oak_fence") : ly == 2 ? b("oak_slab") : null;
				if (ly == 0 && gx == 5 && gz == 0) return b("smooth_quartz_slab");
				if (ly == 0 && gx == 4 && gz == 2 && colour < 2) return b(colour == 0 ? "melon" : "pumpkin");
			}
			case STORAGE -> {
				if (gx >= 1 && gx <= 3 && gz >= 1 && gz <= 2 && ly <= rand(4, id, x / 6, floor, z / 6)) {
					return b(rand(3, id, x, y, z) == 0 ? "hay_block" : "barrel");
				}
			}
			case GALLERY -> {
				if (gx == 3 && gz == 3) {
					if (ly == 0) return b("quartz_pillar");
					if (ly == 1) return b(new String[] {"gold_block", "amethyst_block", "skeleton_skull", "decorated_pot", "lapis_block"}[rand(5, id, x, floor, z)]);
				}
				if (ly == 0 && gz == 0) return b("red_carpet");
			}
			case THEATRE -> {
				if (ly == 0 && z > 10 && z < 24 && z % 2 == 0 && x != 14 && x % 9 != 0) return stair("dark_oak_stairs", Direction.SOUTH);
				if (ly == 0 && z >= 3 && z <= 7) return b("stripped_oak_log");
				if (ly >= 1 && z == 3) return b("red_wool");
			}
			case GREENHOUSE -> {
				if (gx == 1 || gx == 3) return ly == 0 ? b("composter") : ly == 1 && rand(3, id, x, y, z) != 0 ? b(rand(2, id, x, z) == 0 ? "azalea" : "fern") : null;
				if (ly <= 2 && gx == 5 && gz == 5) return b("birch_leaves");
			}
			case LAUNDRY -> {
				if (ly == 0 && gz == 1) return b(gx < 3 ? "blast_furnace" : "cauldron");
				if (ly == 2 && gz == 4) return b(wool + "_carpet");
				if (ly <= 1 && gz == 4 && (gx == 0 || gx == 5)) return b("oak_fence");
			}
			case CASINO -> {
				if (gx >= 1 && gx <= 3 && gz == 2) return ly == 0 ? b("green_wool") : ly == 1 && gx == 2 ? b("red_carpet") : null;
				if (ly <= 1 && gz == 5 && gx % 2 == 0) return b(ly == 0 ? "black_concrete" : "redstone_lamp");
			}
			case ARMOURY -> {
				if (gz == 1 && gx >= 1 && gx <= 4) return ly == 0 ? b("smithing_table") : ly == 2 ? b("iron_bars") : null;
				if (ly == 0 && gz == 4 && gx == 2) return b("grindstone");
				if (ly <= 1 && gz == 4 && gx == 4) return b("target");
			}
			case VAULT -> {
				if (Math.max(Math.abs(x - 14), Math.abs(z - 8)) == 4 && z < 14) return x == 14 && z == 12 && ly < 3 ? null : b("iron_bars");
				if (ly == 0 && Math.max(Math.abs(x - 14), Math.abs(z - 8)) < 3) return rand(3, id, x, floor, z) == 0 ? b("gold_block") : null;
			}
			default -> {
				if (gx == 2 && gz == 2) return ly == 0 ? b("note_block") : null;
				if (ly == 0 && gx == 4 && gz == 2) return stair("spruce_stairs", Direction.EAST);
				if (ly == 0 && gx == 2 && gz == 4) return b("jukebox");
			}
		}
		return null;
	}

	/** Houses and open places. x and z are inside the 30 x 30 footprint. */
	private BlockState low(Lot lot, int x, int y, int z) {
		long id = lot.id();
		double r = Math.hypot(x - 14.5, z - 14.5);
		switch (lot.kind()) {
			case ROW_HOUSES -> {
				// Three narrow townhouses, each its own colour and height.
				if (x % 10 == 9 || z < 5 || z > 24) return y == 1 && z == 2 && x % 3 == 0 ? b("oak_leaves") : null;
				return house(id, x / 10, x % 10, y, z - 5, 9, 20, 8 + 5 * rand(2, id, x / 10, 60));
			}
			case SUBURB -> {
				// Four detached houses with fenced gardens.
				int hx = x % 15;
				int hz = z % 15;
				int which = x / 15 + 2 * (z / 15);
				if (hx < 2 || hx > 12 || hz < 3 || hz > 12) {
					if (y == 1 && (hx == 0 || hz == 0) && !(hx >= 6 && hx <= 8)) return b("oak_fence");
					return y == 1 && rand(14, id, x, z) == 0 ? b("dandelion") : null;
				}
				return house(id, which, hx - 2, y, hz - 3, 11, 10, 5 + 4 * rand(2, id, which, 60));
			}
			case VILLA -> {
				if (x >= 4 && x <= 25 && z >= 14 && z <= 26) return house(id, 0, x - 4, y, z - 14, 22, 13, 10);
				if (x >= 7 && x <= 22 && z >= 3 && z <= 10) {
					boolean rim = x == 7 || x == 22 || z == 3 || z == 10;
					return y == 1 ? (rim ? b("smooth_quartz") : rand(3, id, x, z) == 0 ? b("moss_carpet") : b("light_blue_stained_glass")) : null;
				}
				if (y <= 5 && (x == 2 || x == 27) && z % 6 == 2) return y == 5 ? b("azalea_leaves") : b("spruce_log");
				return y == 1 && (x == 0 || x == 29 || z == 0) && !(x >= 13 && x <= 16) ? b("stone_brick_wall") : null;
			}
			case PARK -> {
				boolean trunk = (x % 12 == 5) && (z % 12 == 5);
				if (trunk && y <= 7) return b(lot.colour() % 2 == 0 ? "oak_log" : "cherry_log");
				int tx = Math.abs(x % 12 - 5);
				int tz = Math.abs(z % 12 - 5);
				if (y >= 6 && y <= 10 && tx + tz + Math.abs(y - 8) <= 4) return b(lot.colour() % 2 == 0 ? "oak_leaves" : "cherry_leaves");
				if (y == 1 && r > 6 && r < 7.5) return b("stone_bricks");
				if (y <= 6 && r < 1.5) return b("mossy_stone_bricks");
				if (y == 1 && rand(10, id, x, z) == 0) return b(rand(2, id, z, x) == 0 ? "short_grass" : "poppy");
			}
			case PLAZA -> {
				if (y <= 3 && r < 10 - y * 2) return b("smooth_quartz");
				int statue = lot.colour() % 3;
				if (statue == 0 && r < 2.6 && y <= 44 - (int) (r * 4)) return b("smooth_sandstone");
				if (statue == 1 && r < 1.8 && y <= 18) return b("waxed_oxidized_copper");
				if (statue == 1 && y >= 18 && y <= 24 && Math.abs(x - 14) <= (y - 18) && Math.abs(z - 15) <= 1) return b("waxed_oxidized_copper");
				if (statue == 2 && y <= 20 && Math.abs(r - 8) < 0.8 && (x + z) % 5 == 0) return b("quartz_pillar");
				if (y == 1 && r > 12 && r < 13) return b("spruce_slab");
			}
			case FACTORY -> {
				if ((x == 4 || x == 12) && z == 4) return y <= 44 ? b(y % 8 == 0 ? "red_concrete" : "bricks") : null;
				if (z >= 8) {
					if (y == 14 + (x % 8) / 2) return b("deepslate_tiles");
					if (y < 14 && (x == 0 || x == W - 1 || z == 8 || z == W - 1)) {
						if (z == 8 && x >= 12 && x <= 18 && y <= 7) return null;
						return b(y >= 9 && y <= 11 && x % 3 != 0 ? "gray_stained_glass" : "polished_andesite");
					}
					if (y <= 3 && x % 7 == 3 && z % 6 < 3 && z > 11 && z < 27) return y == 1 && x == 3 && z == 12 ? CHEST : b(y == 3 ? "iron_bars" : "blast_furnace");
					if (y == 7 && x % 7 == 3) return b("iron_bars");
				}
			}
			case CONSTRUCTION -> {
				if ((x == 2 || x == 3) && (z == 2 || z == 3)) return y <= 52 ? b("iron_bars") : null;
				if (y == 52 && z == 2) return b("yellow_concrete");
				if (y > 40 && y < 52 && x == 24 && z == 2) return b("iron_bars");
				if (x >= 8 && z >= 8) {
					int built = 10 + rand(30, id, 9);
					if (y <= built && x % 7 == 1 && z % 7 == 1) return b("red_concrete");
					if (y <= built && y % 5 == 0 && (x % 7 == 1 || z % 7 == 1)) return rand(5, id, x, y, z) == 0 ? null : b("smooth_stone");
					if (y == 1 && x == 10 && z == 10) return CHEST;
					if (y <= 2 && x % 9 == 4 && z % 9 == 5) return b("scaffolding");
				}
			}
			default -> {
				int pile = (int) (14 - r) + rand(5, id, x / 2, z / 2) - 2;
				if (y <= pile) {
					String[] mix = {"cobblestone", "mossy_cobblestone", "cracked_stone_bricks", "tuff", "bricks", "gravel"};
					return b(mix[y == 1 ? rand(5, id, x, y, z) : rand(mix.length - 1, id, x, y, z)]);
				}
				if (y == pile + 1 && rand(14, id, x, z) == 0) return b("iron_bars");
			}
		}
		return null;
	}

	/** One house with a pitched roof, its own materials and its own rooms. */
	private BlockState house(long id, int which, int x, int y, int z, int width, int depth, int walls) {
		int style = rand(6, id, which, 61);
		String wall = new String[] {"oak_planks", "bricks", "white_terracotta", "spruce_planks", "light_blue_terracotta", "yellow_terracotta"}[style];
		String roof = new String[] {"dark_oak", "stone_brick", "spruce", "brick", "deepslate_tile", "acacia"}[rand(6, id, which, 62)];
		int rise = Math.min(x, width - 1 - x) / (width > 14 ? 2 : 1);
		if (y > walls) {
			if (y == walls + 1 + rise) {
				if (rand(14, id, which, x, z) == 0) return null;
				return stair(roof + "_stairs", x < width / 2 ? Direction.EAST : Direction.WEST);
			}
			// Gable ends and the chimney.
			if (y <= walls + rise && (z == 0 || z == depth - 1)) return b(wall);
			return x == width - 2 && z == depth - 2 && y <= walls + rise + 3 ? b("bricks") : null;
		}
		boolean side = x == 0 || x == width - 1;
		boolean end = z == 0 || z == depth - 1;
		int ly = (y - 1) % 5;
		if (side && end) return b("stripped_spruce_log");
		if (side || end) {
			if (z == 0 && x >= width / 2 - 1 && x <= width / 2 && y <= 3) return null;
			if ((ly == 1 || ly == 2) && (side ? z : x) % 4 == 2) return rand(5, id, which, x, y, z) == 0 ? null : b("glass");
			return b(wall);
		}
		if (ly == 4) return x == 1 && z == depth - 2 ? LADDER : b("oak_planks");
		if (x == 1 && z == depth - 2) return LADDER;
		if (x == 1 && z == depth - 1) return b(wall);
		int room = (y - 1) / 5 == 0 ? rand(3, id, which, 63) : 3;
		if (ly == 0 && x == width - 2 && z == 1) return rand(2, id, which, y) == 0 ? CHEST : b("barrel");
		if (ly == 3 && x == width / 2 && z == depth / 2) return lamp();
		if (ly == 0) {
			if (room == 3 && x <= 2 && z <= 3) return b(z == 1 ? "white_wool" : "red_wool");
			if (room == 0 && z == depth - 2 && x > 2 && x < width - 2) return b(x % 3 == 0 ? "furnace" : x % 3 == 1 ? "crafting_table" : "cauldron");
			if (room == 1 && z == depth - 2 && x > 2 && x < width - 2) return b("bookshelf");
			if (room == 2 && z == depth / 2 && x > 1 && x < 5) return stair("oak_stairs", Direction.NORTH);
			if (x == width / 2 && z == depth / 2 + 1) return b("oak_fence");
			return rand(30, id, which, x, z) == 0 ? COBWEB : null;
		}
		return ly == 1 && x == width / 2 && z == depth / 2 + 1 ? b("oak_pressure_plate") : null;
	}
}
