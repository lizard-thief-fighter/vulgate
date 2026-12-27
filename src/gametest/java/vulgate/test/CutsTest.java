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
            "minecraft:end_city", "nomansland:bell_sanctuary", "nomansland:alchemist_ruins");

    @GameTest(template = "empty")
    public static void cutsRemovedStructures(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Registry<Structure> structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Registry<StructureSet> sets = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        List<Holder<Structure>> removed = new ArrayList<>();
        for (String id : REMOVED) {
            removed.add(structures.getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE, ResourceLocation.parse(id))));
        }
        for (String id : REMOVED.subList(0, 7)) {
            Structure structure = structures.get(ResourceLocation.parse(id));
            helper.assertTrue(structure.biomes().size() == 0, id + " still has biomes");
        }
        for (String id : List.of("nomansland:bell_sanctuaries", "nomansland:alchemist_ruins")) {
            StructureSet set = sets.get(ResourceLocation.parse(id));
            helper.assertTrue(set != null && set.structures().isEmpty(), id + " structure set is not empty");
        }
        for (String id : List.of("minecraft:jungle_pyramid", "minecraft:mineshaft", "minecraft:village_plains",
                "minecraft:pillager_outpost", "minecraft:ancient_city", "minecraft:shipwreck",
                "minecraft:trail_ruins", "minecraft:ruined_portal", "minecraft:trial_chambers")) {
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
    public static void cutsTrialChambersStayCentral(GameTestHelper helper) {
        Structure chambers = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceLocation.parse("minecraft:trial_chambers"));
        Set<String> biomes = new HashSet<>();
        chambers.biomes().forEach(biome -> biomes.add(biome.unwrapKey().orElseThrow().location().toString()));
        helper.assertValueEqual(biomes, Set.of("minecraft:forest", "minecraft:dark_forest", "minecraft:cherry_grove", "minecraft:meadow", "minecraft:taiga", "minecraft:old_growth_spruce_taiga", "minecraft:savanna", "minecraft:savanna_plateau", "vulgate:chaparral", "minecraft:old_growth_birch_forest", "minecraft:plains"), "trial chamber biomes");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void cutsStructureTagsRetargeted(GameTestHelper helper) {
        helper.assertValueEqual(tagIds(helper, StructureTags.EYE_OF_ENDER_LOCATED), Set.of("minecraft:ancient_city"), "eye tag");
        helper.assertValueEqual(tagIds(helper, TagKey.create(Registries.STRUCTURE,
                ResourceLocation.parse("nomansland:alchemist_ruins"))), Set.of("minecraft:trial_chambers"), "alchemist map tag");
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
        helper.assertTrue(sold.contains(StructureTags.ON_TRIAL_CHAMBERS_MAPS), "trial chamber map trade is gone");
        helper.assertTrue(wandering.stream().anyMatch(tag -> tag.location().toString().equals("nomansland:alchemist_ruins")),
                "the retargeted alchemist map trade is gone");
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
