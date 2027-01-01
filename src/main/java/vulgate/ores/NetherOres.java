package vulgate.ores;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoulSandBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

public final class NetherOres {
    private NetherOres() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Vulgate.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Vulgate.MOD_ID);

    public static final DeferredBlock<SoulSandBlock> SOUL_SAND_ZINC = soulSand("zinc");
    public static final DeferredBlock<Block> SOUL_SOIL_ZINC = soulSoil("zinc");
    public static final DeferredBlock<SoulSandBlock> SOUL_SAND_GOLD = soulSand("gold");
    public static final DeferredBlock<Block> SOUL_SOIL_GOLD = soulSoil("gold");
    private static final DeferredItem<BlockItem> SOUL_SAND_ZINC_ITEM = ITEMS.registerSimpleBlockItem(SOUL_SAND_ZINC);
    private static final DeferredItem<BlockItem> SOUL_SOIL_ZINC_ITEM = ITEMS.registerSimpleBlockItem(SOUL_SOIL_ZINC);
    private static final DeferredItem<BlockItem> SOUL_SAND_GOLD_ITEM = ITEMS.registerSimpleBlockItem(SOUL_SAND_GOLD);
    private static final DeferredItem<BlockItem> SOUL_SOIL_GOLD_ITEM = ITEMS.registerSimpleBlockItem(SOUL_SOIL_GOLD);

    private static DeferredBlock<SoulSandBlock> soulSand(String ore) {
        return BLOCKS.register("soul_sand_" + ore + "_ore",
                () -> new SoulSandBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SOUL_SAND).strength(1.0F)));
    }

    private static DeferredBlock<Block> soulSoil(String ore) {
        return BLOCKS.register("soul_soil_" + ore + "_ore",
                () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.SOUL_SOIL).strength(1.0F)));
    }

    public static void init(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() != CreativeModeTabs.NATURAL_BLOCKS) return;
            event.accept(SOUL_SAND_GOLD_ITEM.get());
            event.accept(SOUL_SOIL_GOLD_ITEM.get());
            if (!ModList.get().isLoaded("create")) return;
            event.accept(SOUL_SAND_ZINC_ITEM.get());
            event.accept(SOUL_SOIL_ZINC_ITEM.get());
        });
    }
}
