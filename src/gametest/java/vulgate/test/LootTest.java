package vulgate.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.BuriedTreasurePieces;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class LootTest {
    private static ResourceLocation id(String path) {
        return ResourceLocation.parse(path);
    }

    private static BlockPos remote(GameTestHelper helper, int x, int z) {
        BlockPos pos = new BlockPos(x * 16 + 8, 100, z * 16 + 8);
        helper.getLevel().getChunk(x, z);
        return pos;
    }

    private static int shards(ServerLevel level, BlockPos pos, ItemStack tool, int rolls) {
        int shards = 0;
        for (int i = 0; i < rolls; i++) {
            for (ItemStack drop : Block.getDrops(Blocks.SCULK.defaultBlockState(), level, pos, null, null, tool)) {
                if (drop.is(Items.ECHO_SHARD)) shards += drop.getCount();
            }
        }
        return shards;
    }

    @GameTest(template = "empty")
    public static void lootSculkShardsOnlyInCities(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos inside = remote(helper, 2000, 2000);
        Structure city = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id("minecraft:ancient_city"));
        var chunk = level.getChunk(2000, 2000);
        StructureStart start = new StructureStart(city, chunk.getPos(), 0,
                new PiecesContainer(List.of(new BuriedTreasurePieces.BuriedTreasurePiece(inside))));
        chunk.setStartForStructure(city, start);
        chunk.addReferenceForStructure(city, chunk.getPos().toLong());

        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        ItemStack silk = new ItemStack(Items.IRON_PICKAXE);
        silk.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
        int in = shards(level, inside, pick, 20000);
        helper.assertTrue(in > 130 && in < 280, "expected about 200 shards from 20000 sculk, got " + in);
        helper.assertTrue(shards(level, inside, silk, 3000) == 0, "silk touch gave shards");
        helper.assertTrue(shards(level, inside.east(), pick, 3000) == 0, "shards outside the city piece");
        helper.assertTrue(shards(level, helper.absolutePos(BlockPos.ZERO), pick, 3000) == 0, "shards with no city");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lootSpongeOnlyUnderWater(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var placed = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE)
                .get(id("vulgate:loot_warm_ocean_wet_sponge"));
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        int step = GenerationStep.Decoration.VEGETAL_DECORATION.ordinal();
        for (var biome : List.of(Biomes.WARM_OCEAN, Biomes.PLAINS, Biomes.OCEAN)) {
            var steps = biomes.getOrThrow(biome).getGenerationSettings().features();
            boolean has = steps.size() > step && steps.get(step).stream().anyMatch(f -> f.value() == placed);
            helper.assertTrue(has == (biome == Biomes.WARM_OCEAN), "sponge feature wrong in " + biome.location());
        }

        List<PlacementModifier> local = placed.placement().stream()
                .filter(m -> !(m instanceof RarityFilter || m instanceof InSquarePlacement || m instanceof BiomeFilter)).toList();
        PlacedFeature feature = new PlacedFeature(placed.feature(), local);
        BlockPos wet = remote(helper, 2010, 2000);
        BlockPos dry = remote(helper, 2014, 2000);
        for (BlockPos p : BlockPos.betweenClosed(-4, 0, -4, 4, 0, 4)) {
            level.setBlock(wet.offset(p), Blocks.SAND.defaultBlockState(), 2);
            level.setBlock(wet.offset(p).above(), Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(wet.offset(p).above(2), Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(dry.offset(p), Blocks.SAND.defaultBlockState(), 2);
        }
        RandomSource random = RandomSource.create(7);
        int most = 0;
        for (int attempt = 0; attempt < 30; attempt++) {
            feature.place(level, level.getChunkSource().getGenerator(), random, wet);
            feature.place(level, level.getChunkSource().getGenerator(), random, dry);
            int placedNow = 0;
            for (BlockPos p : BlockPos.betweenClosed(wet.offset(-4, 1, -4), wet.offset(4, 2, 4))) {
                if (level.getBlockState(p).is(Blocks.WET_SPONGE)) {
                    placedNow++;
                    level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
                }
            }
            helper.assertTrue(placedNow >= 1 && placedNow <= 3, "cluster of " + placedNow);
            most = Math.max(most, placedNow);
        }
        helper.assertTrue(most > 1, "never clustered");
        for (BlockPos p : BlockPos.betweenClosed(dry.offset(-4, 1, -4), dry.offset(4, 3, 4))) {
            helper.assertTrue(!level.getBlockState(p).is(Blocks.WET_SPONGE), "sponge on dry land");
        }
        helper.succeed();
    }

    private static Map<Item, Integer> brush(GameTestHelper helper, BlockPos pos, ResourceKey<Biome> biome) {
        ServerLevel level = helper.getLevel();
        Holder<Biome> holder = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(biome);
        FillBiomeCommand.fill(level, pos.offset(-4, -4, -4), pos.offset(4, 4, 4), holder);
        helper.assertTrue(level.getBiome(pos).is(biome), "could not set biome " + biome.location());
        LootTable table = level.getServer().reloadableRegistries().getLootTable(
                ResourceKey.create(Registries.LOOT_TABLE, id("minecraft:archaeology/trail_ruins_common")));
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .create(LootContextParamSets.CHEST);
        Map<Item, Integer> found = new HashMap<>();
        for (int i = 0; i < 6000; i++) {
            List<ItemStack> loot = table.getRandomItems(params);
            helper.assertTrue(loot.size() == 1, "brushing must give one stack, got " + loot);
            found.merge(loot.get(0).getItem(), 1, Integer::sum);
        }
        return found;
    }

    @GameTest(template = "empty")
    public static void lootTrailRuins(GameTestHelper helper) {
        BlockPos pos = remote(helper, 2020, 2000);
        List<Item> supplies = List.of(Items.OAK_SAPLING, Items.SPRUCE_SAPLING, Items.BIRCH_SAPLING, Items.JUNGLE_SAPLING,
                Items.ACACIA_SAPLING, Items.SUGAR_CANE, Items.BAMBOO, Items.MELON_SEEDS);
        Map<ResourceKey<Biome>, List<Item>> native_ = Map.of(
                Biomes.DESERT, List.of(Items.SUGAR_CANE),
                Biomes.JUNGLE, List.of(Items.OAK_SAPLING, Items.JUNGLE_SAPLING, Items.BAMBOO, Items.MELON_SEEDS),
                Biomes.TAIGA, List.of(Items.SPRUCE_SAPLING),
                Biomes.SAVANNA, List.of(Items.OAK_SAPLING, Items.ACACIA_SAPLING));
        native_.forEach((biome, has) -> {
            Map<Item, Integer> found = brush(helper, pos, biome);
            helper.assertTrue(!found.containsKey(Items.GOLD_NUGGET), "gold nugget in " + biome.location());
            for (Item item : supplies) {
                helper.assertTrue(found.containsKey(item) != has.contains(item),
                        BuiltInRegistries.ITEM.getKey(item) + " wrong in " + biome.location());
            }
            boolean dry = biome == Biomes.DESERT || biome == Biomes.SAVANNA;
            int clay = found.getOrDefault(Items.CLAY, 0);
            int reference = found.getOrDefault(Items.BRICK, 0);
            helper.assertTrue(dry ? clay > reference * 1.5 : clay < reference * 1.5,
                    "clay " + clay + " vs brick " + reference + " in " + biome.location());
        });

        var structures = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        TagKey<Biome> ruins = TagKey.create(Registries.BIOME, id("minecraft:has_structure/trail_ruins"));
        for (var biome : List.of(Biomes.SAVANNA, Biomes.PLAINS, Biomes.DESERT, Biomes.BADLANDS, Biomes.SWAMP, Biomes.TAIGA, Biomes.JUNGLE)) {
            helper.assertTrue(structures.getHolderOrThrow(biome).is(ruins), "no trail ruins in " + biome.location());
        }
        helper.succeed();
    }
}
