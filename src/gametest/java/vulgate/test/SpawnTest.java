package vulgate.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class SpawnTest {
    @GameTest(template = "empty")
    public static void spawnsFollowTheBiome(GameTestHelper helper) {
        only(helper, "minecraft:desert", MobCategory.CREATURE, EntityType.CAMEL, 3);
        only(helper, "vulgate:arid_river", MobCategory.MONSTER, EntityType.DROWNED, 27);
        only(helper, "minecraft:savanna", MobCategory.CREATURE, EntityType.PIG, 3);
        only(helper, "minecraft:dark_forest", MobCategory.CREATURE, EntityType.HOGLIN, 2);
        only(helper, "minecraft:dripstone_caves", MobCategory.MONSTER, EntityType.SLIME, 22);
        only(helper, "minecraft:ocean", MobCategory.UNDERGROUND_WATER_CREATURE, EntityType.GLOW_SQUID, 10);
        none(helper, "minecraft:lush_caves", MobCategory.MONSTER, EntityType.CREEPER);
        none(helper, "minecraft:plains", MobCategory.UNDERGROUND_WATER_CREATURE, EntityType.GLOW_SQUID);
        none(helper, "minecraft:stony_shore", MobCategory.CREATURE, EntityType.ARMADILLO);
        none(helper, "minecraft:nether_wastes", MobCategory.MONSTER, EntityType.ZOMBIFIED_PIGLIN);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deepCavesHaveMagmaCubes(GameTestHelper helper) {
        WeightedRandomList<SpawnerData> usual = WeightedRandomList.create(new SpawnerData(EntityType.ZOMBIE, 95, 4, 4));
        helper.assertTrue(deepMobs(helper, -30, usual) == 2, "no magma cubes or wither skeletons at -30");
        helper.assertTrue(deepMobs(helper, -29, usual) == 0, "deep mobs above -30");
        helper.assertTrue(deepMobs(helper, -30, WeightedRandomList.create()) == 0, "deep mobs where no monsters spawn");
        helper.succeed();
    }

    private static long deepMobs(GameTestHelper helper, int y, WeightedRandomList<SpawnerData> usual) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO).atY(y);
        return EventHooks.getPotentialSpawns(helper.getLevel(), MobCategory.MONSTER, pos, usual).unwrap().stream()
                .filter(data -> data.type == EntityType.MAGMA_CUBE || data.type == EntityType.WITHER_SKELETON).count();
    }

    private static List<SpawnerData> entries(GameTestHelper helper, String biome, MobCategory category, EntityType<?> type) {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME)
                .getOrThrow(ResourceKey.create(Registries.BIOME, ResourceLocation.parse(biome)))
                .getMobSettings().getMobs(category).unwrap().stream().filter(data -> data.type == type).toList();
    }

    private static void only(GameTestHelper helper, String biome, MobCategory category, EntityType<?> type, int weight) {
        List<SpawnerData> found = entries(helper, biome, category, type);
        helper.assertTrue(found.size() == 1 && found.getFirst().getWeight().asInt() == weight, biome + " has " + found);
    }

    private static void none(GameTestHelper helper, String biome, MobCategory category, EntityType<?> type) {
        helper.assertTrue(entries(helper, biome, category, type).isEmpty(), biome + " still has " + type);
    }
}
