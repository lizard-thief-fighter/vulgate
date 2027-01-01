package vulgate.test;

import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class BoulderTest {
    private static final int TRIES = 200;

    @GameTest(template = "empty")
    public static void mossyBoulders(GameTestHelper helper) {
        check(helper, false, "mossy", "create:veridium", Set.of("minecraft:cobblestone", "minecraft:mossy_cobblestone"), 3200);
        check(helper, true, "mossy", "create:veridium", Set.of("minecraft:cobblestone", "minecraft:mossy_cobblestone"), 3200);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jungleBoulders(GameTestHelper helper) {
        check(helper, false, "jungle", "create:crimsite", Set.of("minecraft:cobblestone", "minecraft:mossy_cobblestone"), 3210);
        check(helper, true, "jungle", "create:crimsite", Set.of("minecraft:cobblestone", "minecraft:mossy_cobblestone"), 3210);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void paleBoulders(GameTestHelper helper) {
        check(helper, false, "pale", "create:asurine", Set.of("minecraft:diorite", "minecraft:calcite"), 3220);
        check(helper, true, "pale", "create:asurine", Set.of("minecraft:diorite", "minecraft:calcite"), 3220);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void basaltBoulders(GameTestHelper helper) {
        check(helper, false, "basalt", "create:asurine", Set.of("minecraft:smooth_basalt"), 3230);
        check(helper, true, "basalt", "create:asurine", Set.of("minecraft:smooth_basalt"), 3230);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void blackstoneBoulders(GameTestHelper helper) {
        check(helper, false, "blackstone", "create:ochrum", Set.of("minecraft:blackstone", "minecraft:gilded_blackstone"), 3240);
        check(helper, true, "blackstone", "create:ochrum", Set.of("minecraft:blackstone", "minecraft:gilded_blackstone"), 3240);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void terracottaBoulders(GameTestHelper helper) {
        check(helper, false, "terracotta", "create:crimsite", Set.of("minecraft:terracotta", "minecraft:orange_terracotta", "minecraft:yellow_terracotta", "minecraft:brown_terracotta", "minecraft:white_terracotta", "minecraft:light_gray_terracotta", "minecraft:red_terracotta"), 3250);
        check(helper, true, "terracotta", "create:crimsite", Set.of("minecraft:terracotta", "minecraft:orange_terracotta", "minecraft:yellow_terracotta", "minecraft:brown_terracotta", "minecraft:white_terracotta", "minecraft:light_gray_terracotta", "minecraft:red_terracotta"), 3250);
        helper.succeed();
    }

    private static void check(GameTestHelper helper, boolean sealed, String boulder, String orestone, Set<String> shell, int chunk) {
        ServerLevel level = helper.getLevel();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunk(chunk + x, chunk + z);
        BlockPos center = new BlockPos(chunk * 16 + 8, 100, chunk * 16 + 8);
        var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .get(ResourceLocation.parse("vulgate:boulder/" + boulder));
        helper.assertTrue(feature != null, "missing boulder/" + boulder);
        if (sealed) {
            var ops = RegistryOps.create(JsonOps.INSTANCE, level.registryAccess());
            var json = ConfiguredFeature.DIRECT_CODEC.encodeStart(ops, feature).getOrThrow();
            json.getAsJsonObject().getAsJsonObject("config").getAsJsonObject("crack").addProperty("generate_crack_chance", 0.0);
            feature = ConfiguredFeature.DIRECT_CODEC.parse(ops, json).getOrThrow();
        }
        int leaks = 0;
        Set<String> strange = new TreeSet<>();
        int boulders = 0;
        int filled = 0;
        int showing = 0;
        int core = 0;
        int rock = 0;
        int open = 0;
        RandomSource random = RandomSource.create(chunk * 7919L);
        random.nextLong();
        int[] cores = new int[TRIES];
        for (int i = 0; i < TRIES; i++) {
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-10, -10, -10), center.offset(14, 14, 14))) {
                level.setBlock(pos, (pos.getY() > center.getY() + 3 ? Blocks.AIR : Blocks.DIRT).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            feature.place(level, level.getChunkSource().getGenerator(), random, center);
            int inside = 0;
            int outside = 0;
            int seen = 0;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-9, -9, -9), center.offset(13, 13, 13))) {
                String id = level.getBlockState(pos).getBlockHolder().getRegisteredName();
                if (id.equals(orestone)) {
                    inside++;
                    for (Direction side : Direction.values()) {
                        if (level.isEmptyBlock(pos.relative(side))) {
                            seen++;
                            break;
                        }
                    }
                    for (Direction side : Direction.values()) {
                        String next = level.getBlockState(pos.relative(side)).getBlockHolder().getRegisteredName();
                        if (!next.equals(orestone) && !shell.contains(next)) leaks++;
                    }
                } else if (shell.contains(id)) {
                    outside++;
                } else if (!id.equals("minecraft:dirt") && !id.equals("minecraft:air")) {
                    strange.add(id);
                }
            }
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-10, -10, -10), center.offset(14, 14, 14))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            if (inside + outside == 0) continue;
            cores[boulders++] = inside;
            core += inside;
            rock += outside;
            open += seen;
            if (inside > 0) filled++;
            if (seen > 0) showing++;
        }
        Arrays.sort(cores, 0, boulders);
        System.out.println(boulders + (sealed ? " sealed " : " ") + boulder + " boulders, " + filled + " filled, " + showing + " showing, "
                + core + " orestone, " + open + " of it in the open, " + rock + " shell, cores " + cores[boulders / 10] + " / " + cores[boulders / 2] + " / " + cores[boulders * 9 / 10] + " / " + cores[boulders - 1]);
        helper.assertTrue(strange.isEmpty(), boulder + " has " + strange);
        helper.assertTrue(boulders >= 10, "only " + boulders + " " + boulder + " boulders");
        if (!ModList.get().isLoaded("create")) {
            helper.assertTrue(core == 0, boulder + " has orestone without Create");
            return;
        }
        helper.assertTrue(filled == boulders, boulder + ": only " + filled + " of " + boulders + " have orestone");
        helper.assertTrue(core >= boulders * 25 && core <= boulders * 35, boulder + ": " + core + " orestone in " + boulders);
        helper.assertTrue(cores[boulders - 1] <= 60, boulder + ": one has " + cores[boulders - 1] + " orestone");
        if (sealed) {
            helper.assertTrue(leaks == 0, boulder + ": orestone sticks out of the shell in " + leaks + " places");
            return;
        }
        helper.assertTrue(showing > 0 && showing <= boulders * 0.4, boulder + ": orestone only shows on " + showing + " of " + boulders);
    }
}
