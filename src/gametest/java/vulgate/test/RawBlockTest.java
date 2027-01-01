package vulgate.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class RawBlockTest {
    @GameTest(template = "empty")
    public static void rawBlocksDropNine(GameTestHelper helper) {
        drops(helper, "minecraft:raw_iron");
        drops(helper, "minecraft:raw_copper");
        drops(helper, "minecraft:raw_gold");
        if (ModList.get().isLoaded("create")) drops(helper, "create:raw_zinc");
        helper.succeed();
    }

    private static void drops(GameTestHelper helper, String raw) {
        for (int i = 0; i < 20; i++) {
            expect(helper, raw, null, raw, 9);
            expect(helper, raw, Enchantments.FORTUNE, raw, 9);
            expect(helper, raw, Enchantments.SILK_TOUCH, raw + "_block", 1);
        }
    }

    private static void expect(GameTestHelper helper, String raw, ResourceKey<Enchantment> enchantment, String item, int count) {
        ServerLevel level = helper.getLevel();
        ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE);
        if (enchantment != null) {
            pick.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(enchantment), enchantment == Enchantments.FORTUNE ? 3 : 1);
        }
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(raw + "_block"));
        List<ItemStack> drops = Block.getDrops(block.defaultBlockState(), level, helper.absolutePos(BlockPos.ZERO), null, null, pick);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getCount() == count
                && drops.getFirst().getItemHolder().getRegisteredName().equals(item), raw + "_block drops " + drops);
    }
}
