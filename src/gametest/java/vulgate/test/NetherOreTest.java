package vulgate.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class NetherOreTest {
    private static Set<String> features(GameTestHelper helper, String biome) {
        Biome value = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).get(ResourceLocation.parse(biome));
        helper.assertTrue(value != null, "missing biome " + biome);
        Set<String> ids = new TreeSet<>();
        value.getGenerationSettings().features().forEach(step -> {
            for (Holder<PlacedFeature> feature : step) feature.unwrapKey().ifPresent(key -> ids.add(key.location().toString()));
        });
        return ids;
    }

    private static void check(GameTestHelper helper, String biome, String... wanted) {
        Set<String> ids = features(helper, biome);
        for (String gone : List.of("minecraft:ore_gold_nether", "minecraft:ore_gold_deltas", "minecraft:ore_quartz_nether",
                "minecraft:ore_quartz_deltas", "infernalexp:basalt_iron_ore", "infernalexp:planted_quartz",
                "infernalexp:ore_basalt_iron_shores")) {
            helper.assertTrue(!ids.contains(gone), biome + " still has " + gone);
        }
        Set<String> ours = new TreeSet<>();
        for (String id : ids) if (id.startsWith("vulgate:ore/") || id.startsWith("vulgate:geode/")) ours.add(id);
        Set<String> expected = new TreeSet<>();
        for (String id : wanted) {
            if (id.contains("iron") && !ModList.get().isLoaded("infernalexp")) continue;
            if (id.contains("zinc") && !ModList.get().isLoaded("create")) continue;
            expected.add("vulgate:" + id);
        }
        expected.add(ModList.get().isLoaded("create") ? "vulgate:geode/adamant" : "vulgate:geode/adamant_plain");
        helper.assertValueEqual(ours, expected, biome + " ores");
    }

    @GameTest(template = "empty")
    public static void netherOresFollowBiomes(GameTestHelper helper) {
        check(helper, "minecraft:nether_wastes", "ore/gold_nether_few", "ore/iron_nether_scarce", "ore/zinc_nether_low", "ore/zinc_nether_high");
        check(helper, "minecraft:basalt_deltas", "ore/gold_nether_many", "ore/iron_nether", "ore/zinc_nether_low_many", "ore/zinc_nether_high_many");
        check(helper, "minecraft:soul_sand_valley", "ore/gold_nether", "ore/iron_nether_scarce", "ore/zinc_nether_low", "ore/zinc_nether_high");
        check(helper, "minecraft:crimson_forest", "ore/gold_nether", "ore/zinc_nether_low", "ore/zinc_nether_high", "geode/quartz");
        check(helper, "minecraft:warped_forest", "geode/quartz");
        if (ModList.get().isLoaded("mr_abyssaline_nether")) {
            check(helper, "abyssaline:crimson_steppe", "ore/gold_nether_few", "ore/iron_nether_scarce", "ore/zinc_nether_low", "ore/zinc_nether_high");
            check(helper, "abyssaline:infected_valley", "ore/gold_nether", "ore/iron_nether_scarce", "ore/zinc_nether_low", "ore/zinc_nether_high");
            check(helper, "abyssaline:twisting_thicket", "geode/quartz");
        }
        if (ModList.get().isLoaded("infernalexp")) {
            check(helper, "infernalexp:glowstone_canyon", "ore/gold_nether", "ore/zinc_nether_low", "ore/zinc_nether_high");
            check(helper, "infernalexp:delta_shores", "ore/gold_nether", "ore/iron_nether", "ore/zinc_nether_low_many", "ore/zinc_nether_high_many");
        }
        helper.succeed();
    }

    private static void drops(GameTestHelper helper, String block, String item) {
        ServerLevel level = helper.getLevel();
        Block ore = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(block));
        List<ItemStack> drops = Block.getDrops(ore.defaultBlockState(), level, helper.absolutePos(BlockPos.ZERO), null, null,
                new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getCount() == 1
                && drops.getFirst().is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(item))), block + " dropped " + drops);
    }

    @GameTest(template = "empty")
    public static void netherOresDropRawItems(GameTestHelper helper) {
        drops(helper, "minecraft:nether_gold_ore", "minecraft:raw_gold");
        drops(helper, "vulgate:soul_sand_gold_ore", "minecraft:raw_gold");
        drops(helper, "vulgate:soul_soil_gold_ore", "minecraft:raw_gold");
        if (ModList.get().isLoaded("infernalexp")) drops(helper, "infernalexp:basalt_iron_ore", "minecraft:raw_iron");
        if (ModList.get().isLoaded("create")) {
            drops(helper, "vulgate:soul_sand_zinc_ore", "create:raw_zinc");
            drops(helper, "vulgate:soul_soil_zinc_ore", "create:raw_zinc");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void netherIsHalfScale(GameTestHelper helper) {
        var type = helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER).dimensionType();
        helper.assertValueEqual(type.coordinateScale(), 2.0, "nether scale");
        helper.assertValueEqual(type.logicalHeight(), ModList.get().isLoaded("mr_abyssaline_nether") ? 256 : 128, "nether height");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fortressChestsHoldScrap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootTable table = level.getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse("minecraft:chests/nether_bridge")));
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                .create(LootContextParamSets.CHEST);
        int chests = 0;
        for (int i = 0; i < 4000; i++) {
            if (table.getRandomItems(params).stream().anyMatch(stack -> stack.is(Items.NETHERITE_SCRAP))) chests++;
        }
        helper.assertTrue(chests > 850 && chests < 1150, "expected scrap in about 1000 of 4000 chests, got " + chests);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void zincFollowsCreateWorldgenSwitch(GameTestHelper helper) {
        var placed = helper.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        int zinc = 0;
        for (var entry : placed.entrySet()) {
            String id = entry.getKey().location().toString();
            if (!id.startsWith("vulgate:ore/zinc") && !id.equals("create:zinc_ore")) continue;
            zinc++;
            helper.assertTrue(entry.getValue().placement().stream().anyMatch(modifier ->
                    BuiltInRegistries.PLACEMENT_MODIFIER_TYPE.getKey(modifier.type()).getNamespace().equals("create")),
                    id + " ignores Create's worldgen config");
        }
        helper.assertTrue(!ModList.get().isLoaded("create") || zinc == 6, "expected 6 zinc features, got " + zinc);
        helper.succeed();
    }
}
