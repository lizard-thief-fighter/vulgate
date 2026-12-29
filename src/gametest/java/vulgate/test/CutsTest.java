package vulgate.test;

import vulgate.cuts.MapListing;
import vulgate.cuts.RemovedMaps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class CutsTest {
    private static final List<String> REMOVED = List.of("minecraft:stronghold", "minecraft:mansion",
            "minecraft:desert_pyramid", "minecraft:igloo", "minecraft:buried_treasure", "minecraft:monument",
            "minecraft:end_city", "minecraft:trial_chambers", "nomansland:bell_sanctuary");

    @GameTest(template = "empty")
    public static void cutsRemovedStructures(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Registry<Structure> structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Registry<StructureSet> sets = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        List<Holder<Structure>> removed = new ArrayList<>();
        for (String id : REMOVED) {
            removed.add(structures.getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE, ResourceLocation.parse(id))));
        }
        for (String id : REMOVED.subList(0, 8)) {
            Structure structure = structures.get(ResourceLocation.parse(id));
            helper.assertTrue(structure.biomes().size() == 0, id + " still has biomes");
        }
        for (String id : List.of("drowned_monument", "sniffer_monument", "deep_well")) {
            helper.assertTrue(structures.get(ResourceLocation.parse("nomansland:" + id)).biomes().size() == 0, id + " still has biomes");
        }
        for (String id : List.of("nomansland:bell_sanctuaries", "minecraft:trial_chambers")) {
            StructureSet set = sets.get(ResourceLocation.parse(id));
            helper.assertTrue(set != null && set.structures().isEmpty(), id + " structure set is not empty");
        }
        for (String id : List.of("minecraft:jungle_pyramid", "minecraft:mineshaft", "minecraft:village_plains",
                "minecraft:pillager_outpost", "minecraft:ancient_city", "minecraft:shipwreck",
                "minecraft:trail_ruins", "minecraft:ruined_portal", "nomansland:alchemist_ruins",
                "nomansland:creeper_monument", "nomansland:desert_well")) {
            Structure structure = structures.get(ResourceLocation.parse(id));
            boolean inSet = sets.stream().anyMatch(set -> set.structures().stream().anyMatch(e -> e.structure().value() == structure));
            helper.assertTrue(inSet && structure.biomes().size() > 0, id + " should still generate");
        }
        for (ServerLevel dimension : level.getServer().getAllLevels()) {
            long start = System.nanoTime();
            var found = dimension.getChunkSource().getGenerator().findNearestMapStructure(
                    dimension, HolderSet.direct(removed), BlockPos.ZERO, 100, false);
            helper.assertTrue(found == null, "located a removed structure in " + dimension.dimension().location());
            helper.assertTrue(System.nanoTime() - start < 5_000_000_000L, "locating a removed structure stalled");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void coalOnlyInSwampsAndMountains(GameTestHelper helper) {
        for (var biome : helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).entrySet()) {
            String name = biome.getKey().location().toString();
            Set<String> coal = new HashSet<>();
            for (var step : biome.getValue().getGenerationSettings().features()) {
                for (var feature : step) {
                    String id = feature.unwrapKey().map(key -> key.location().toString()).orElse("");
                    if (id.contains("coal")) coal.add(id);
                }
            }
            if (name.equals("minecraft:swamp") || name.equals("vulgate:bayou")) {
                helper.assertTrue(coal.equals(Set.of("vulgate:ore/coal_high", "vulgate:ore/coal_prime")), name + " has " + coal);
            }
            if (name.equals("minecraft:forest") || name.equals("minecraft:plains") || name.equals("minecraft:jagged_peaks")) {
                helper.assertTrue(coal.equals(Set.of("vulgate:ore/coal_high")), name + " has " + coal);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void riversHaveNoLilyPads(GameTestHelper helper) {
        List<String> with = new ArrayList<>();
        for (var biome : helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).entrySet()) {
            for (var step : biome.getValue().getGenerationSettings().features()) {
                for (var feature : step) {
                    String id = feature.unwrapKey().map(key -> key.location().toString()).orElse("");
                    if (id.contains("waterlily") || id.contains("lily_pad")) with.add(biome.getKey().location().toString());
                }
            }
        }
        System.out.println("lily pads in " + with);
        helper.assertTrue(!with.contains("minecraft:river"), "lily pads in rivers");
        helper.assertTrue(with.contains("minecraft:swamp"), "no lily pads in swamps");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void cutsSurfaceLavaLakes(GameTestHelper helper) {
        int underground = 0;
        for (var biome : helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).entrySet()) {
            for (var step : biome.getValue().getGenerationSettings().features()) {
                for (var feature : step) {
                    String id = feature.unwrapKey().map(key -> key.location().toString()).orElse("");
                    helper.assertTrue(!id.equals("minecraft:lake_lava_surface"), "surface lava lakes in " + biome.getKey().location());
                    if (id.equals("minecraft:lake_lava_underground")) underground++;
                }
            }
        }
        helper.assertTrue(underground > 30, "underground lava lakes are gone too");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void monumentsHaveOurBiomes(GameTestHelper helper) {
        Registry<Structure> structures = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (String id : List.of("creeper_monument", "alchemist_ruins")) {
            Set<String> biomes = new java.util.TreeSet<>();
            structures.get(ResourceLocation.parse("nomansland:" + id)).biomes().forEach(biome -> {
                String name = biome.unwrapKey().orElseThrow().location().toString();
                if (!name.startsWith("nomansland:")) biomes.add(name);
            });
            helper.assertTrue(!biomes.isEmpty(), id + " has no biomes");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void cutsStructureTagsRetargeted(GameTestHelper helper) {
        helper.assertValueEqual(tagIds(helper, StructureTags.EYE_OF_ENDER_LOCATED), Set.of("minecraft:ancient_city"), "eye tag");
        helper.assertValueEqual(tagIds(helper, TagKey.create(Registries.STRUCTURE,
                ResourceLocation.parse("nomansland:alchemist_ruins"))), Set.of("nomansland:alchemist_ruins"), "alchemist map tag");
        helper.succeed();
    }

    private static Set<String> tagIds(GameTestHelper helper, TagKey<Structure> tag) {
        Set<String> ids = new HashSet<>();
        helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).getTagOrEmpty(tag)
                .forEach(holder -> ids.add(holder.unwrapKey().orElseThrow().location().toString()));
        return ids;
    }

    @GameTest(template = "empty")
    public static void cutsTradesOfferNoRemovedMaps(GameTestHelper helper) {
        List<VillagerTrades.ItemListing> cartographer = new ArrayList<>();
        VillagerTrades.TRADES.get(VillagerProfession.CARTOGRAPHER).values()
                .forEach(level -> cartographer.addAll(Arrays.asList(level)));
        List<VillagerTrades.ItemListing> wanderer = new ArrayList<>();
        VillagerTrades.WANDERING_TRADER_TRADES.values().forEach(level -> wanderer.addAll(Arrays.asList(level)));

        Set<TagKey<Structure>> sold = destinations(cartographer);
        Set<TagKey<Structure>> wandering = destinations(wanderer);
        helper.assertTrue(sold.stream().noneMatch(RemovedMaps::isRemoved), "cartographer sells " + sold);
        helper.assertTrue(wandering.stream().noneMatch(RemovedMaps::isRemoved), "wandering trader sells " + wandering);
        helper.assertTrue(!sold.contains(StructureTags.ON_TRIAL_CHAMBERS_MAPS), "trial chamber maps are still sold");
        helper.assertTrue(wandering.stream().anyMatch(tag -> tag.location().toString().equals("nomansland:alchemist_ruins")),
                "the alchemist map trade is gone");
        helper.succeed();
    }

    private static Set<TagKey<Structure>> destinations(List<VillagerTrades.ItemListing> trades) {
        Set<TagKey<Structure>> destinations = new HashSet<>();
        trades.forEach(trade -> {
            if (trade instanceof MapListing map) destinations.add(map.vulgate$destination());
        });
        return destinations;
    }

    @GameTest(template = "empty")
    public static void cutsLootGivesNoRemovedMaps(GameTestHelper helper) {
        for (String table : List.of("nomansland:archaeology/alchemist_maps", "nomansland:gameplay/frienderman_gift",
                "nomansland:chests/alchemist_pot_alchemy", "nomansland:chests/alchemist_pot_artisanship",
                "nomansland:chests/alchemist_pot_potions", "nomansland:chests/alchemist_pot_treasure",
                "minecraft:chests/shipwreck_map", "minecraft:chests/underwater_ruin_small",
                "minecraft:chests/underwater_ruin_big")) {
            Set<String> names = rolledNames(helper, table, 2000);
            helper.assertTrue(!names.contains("nomansland.filled_map.bell_sanctuary")
                    && !names.contains("filled_map.buried_treasure"), table + " gave " + names);
            if (table.startsWith("nomansland:archaeology/")) {
                helper.assertTrue(names.contains("nomansland.filled_map.alchemist_ruins"), table + " lost the alchemist map: " + names);
            }
            if (table.endsWith("shipwreck_map")) {
                helper.assertTrue(names.contains("item.minecraft.compass") && names.contains("item.minecraft.paper"),
                        "shipwreck map chest has no cartography loot: " + names);
            }
        }
        helper.succeed();
    }

    private static Set<String> rolledNames(GameTestHelper helper, String id, int rolls) {
        ServerLevel level = helper.getLevel();
        LootTable table = level.getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(id)));
        helper.assertTrue(table != LootTable.EMPTY, "missing loot table " + id);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.CHEST);
        Set<String> names = new HashSet<>();
        for (int i = 0; i < rolls; i++) {
            for (ItemStack stack : table.getRandomItems(params)) {
                var name = stack.get(DataComponents.ITEM_NAME);
                if (name != null && name.getContents() instanceof TranslatableContents translatable) {
                    names.add(translatable.getKey());
                } else {
                    names.add(stack.getDescriptionId());
                }
            }
        }
        return names;
    }
}
