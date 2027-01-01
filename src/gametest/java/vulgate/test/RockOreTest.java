package vulgate.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import vulgate.ores.Cinnabar;
import vulgate.ores.RockOres;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class RockOreTest {
    private static final Map<String, String> DROPS = Map.of("coal", "minecraft:coal", "copper", "minecraft:raw_copper",
            "iron", "minecraft:raw_iron", "redstone", "vulgate:cinnabar", "emerald", "minecraft:emerald",
            "diamond", "minecraft:diamond", "zinc", "create:raw_zinc", "lead", "oreganized:raw_lead", "gold", "minecraft:raw_gold");

    @GameTest(template = "empty")
    public static void rockOresDropLikeTheirOre(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        ItemStack silk = new ItemStack(Items.IRON_PICKAXE);
        silk.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
        int checked = 0;
        for (RockOres.Entry entry : RockOres.ALL) {
            if (!entry.available()) continue;
            checked++;
            BlockState state = entry.block().get().defaultBlockState();
            String id = entry.block().getId().toString();
            helper.assertTrue(new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(state), id + " can't be mined with iron");
            helper.assertTrue(!new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state) || entry.ore() == RockOres.Ore.COAL || entry.ore() == RockOres.Ore.GOLD,
                    id + " can be mined with wood");
            List<ItemStack> drops = Block.getDrops(state, level, pos, null, null, new ItemStack(Items.IRON_PICKAXE));
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(item(DROPS.get(entry.ore().id()))), id + " dropped " + drops);
            List<ItemStack> whole = Block.getDrops(state, level, pos, null, null, silk);
            helper.assertTrue(whole.size() == 1 && whole.getFirst().is(entry.item().get()), id + " with silk touch dropped " + whole);
        }
        System.out.println("rock ores with the right drops: " + checked + " of " + RockOres.ALL.size());
        helper.assertTrue(checked >= 48, "only " + checked + " rock ores checked");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void rawCinnabarUnpacks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState state = Cinnabar.RAW_BLOCK.get().defaultBlockState();
        helper.assertTrue(!new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(state), "raw cinnabar can be mined with stone");
        List<ItemStack> drops = Block.getDrops(state, level, helper.absolutePos(BlockPos.ZERO), null, null, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(drops.stream().allMatch(stack -> stack.is(Cinnabar.ITEM.get())) && drops.stream().mapToInt(ItemStack::getCount).sum() == 9, "raw cinnabar dropped " + drops);
        var input = net.minecraft.world.item.crafting.CraftingInput.of(1, 1, List.of(new ItemStack(state.getBlock())));
        ItemStack result = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
        helper.assertTrue(result.getCount() == 9 && result.is(Cinnabar.ITEM.get()),
                "raw cinnabar unpacked into " + result);
        helper.assertTrue(BuiltInRegistries.ITEM.get(ResourceLocation.parse("lizardcore:cinnabar")) == Cinnabar.ITEM.get(), "old cinnabar is gone");
        helper.succeed();
    }

    private static net.minecraft.world.item.Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    @GameTest(template = "empty")
    public static void oresMatchTheirRock(GameTestHelper helper) {
        Map<String, String> features = Map.of("coal", "minecraft:ore_coal", "copper", "minecraft:ore_copper_small",
                "iron", "minecraft:ore_iron", "redstone", "minecraft:ore_redstone", "emerald", "minecraft:ore_emerald",
                "diamond", "minecraft:ore_diamond_medium", "zinc", "create:zinc_ore", "lead", "oreganized:lead_ore");
        Map<String, String> rocks = Map.of("granite", "granite", "diorite", "diorite", "andesite", "andesite", "tuff", "tuff",
                "calcite", "calcite", "dripstone", "dripstone_block", "smooth_sandstone", "smooth_sandstone",
                "smooth_red_sandstone", "smooth_red_sandstone");
        for (var feature : features.entrySet()) {
            String ore = feature.getKey();
            if (ore.equals("zinc") && !ModList.get().isLoaded("create")) continue;
            if (ore.equals("lead") && !ModList.get().isLoaded("oreganized_plumbum")) continue;
            for (var rock : rocks.entrySet()) {
                check(helper, feature.getValue(), "minecraft:" + rock.getValue(), "vulgate:" + rock.getKey() + "_" + ore + "_ore");
            }
            if (ModList.get().isLoaded("create")) {
                check(helper, feature.getValue(), "create:limestone", "vulgate:limestone_" + ore + "_ore");
            }
            String plain = ore.equals("zinc") ? "create:zinc_ore" : ore.equals("lead") ? "oreganized:lead_ore" : "minecraft:" + ore + "_ore";
            check(helper, feature.getValue(), "minecraft:stone", plain);
            check(helper, feature.getValue(), "minecraft:deepslate", plain.replace(":", ":deepslate_"));
            check(helper, feature.getValue(), "minecraft:sandstone", null);
            check(helper, feature.getValue(), "minecraft:red_sandstone", null);
        }
        if (ModList.get().isLoaded("create")) {
            for (String rock : List.of("netherrack", "blackstone")) {
                check(helper, "vulgate:ore/zinc_nether", "minecraft:" + rock, "vulgate:" + rock + "_zinc_ore");
            }
        }
        if (ModList.get().isLoaded("infernalexp")) {
            for (String rock : List.of("netherrack", "blackstone", "smooth_basalt")) {
                check(helper, "vulgate:ore/iron_nether", "minecraft:" + rock, "vulgate:" + rock + "_iron_ore");
            }
            check(helper, "vulgate:ore/iron_nether", "minecraft:basalt", "infernalexp:basalt_iron_ore");
        }
        helper.succeed();
    }

    private static void check(GameTestHelper helper, String feature, String rock, String expected) {
        ServerLevel level = helper.getLevel();
        int chunk = 3300;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunk(chunk + x, chunk + z);
        BlockPos center = new BlockPos(chunk * 16 + 8, 100, chunk * 16 + 8);
        Iterable<BlockPos> box = BlockPos.betweenClosed(center.offset(-6, -5, -6), center.offset(6, 5, 6));
        BlockState filling = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(rock)).defaultBlockState();
        for (BlockPos pos : box) level.setBlock(pos, filling, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        var ore = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(ResourceLocation.parse(feature));
        helper.assertTrue(ore != null, "missing " + feature);
        for (int seed = 0; seed < 4; seed++) {
            ore.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), center);
        }
        Set<String> found = new HashSet<>();
        for (BlockPos pos : box) {
            BlockState state = level.getBlockState(pos);
            if (!state.is(filling.getBlock()) && !state.isAir()) found.add(state.getBlockHolder().getRegisteredName());
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        helper.assertTrue(found.equals(expected == null ? Set.of() : Set.of(expected)), feature + " in " + rock + " made " + found);
    }
}
