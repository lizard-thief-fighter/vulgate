package vulgate.test;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class CarverTest {
    @GameTest(template = "empty")
    public static void cavesCutCobble(GameTestHelper helper) {
        int checked = 0;
        for (var biome : helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getTagOrEmpty(BiomeTags.IS_OVERWORLD)) {
            for (var carver : biome.value().getGenerationSettings().getCarvers(GenerationStep.Carving.AIR)) {
                for (Block block : List.of(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE)) {
                    helper.assertTrue(block.defaultBlockState().is(carver.value().config().replaceable), carver.getRegisteredName() + " can't cut " + block);
                }
                checked++;
            }
        }
        helper.assertTrue(checked > 0, "no carvers found");
        helper.succeed();
    }
}
