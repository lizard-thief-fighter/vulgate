package vulgate.ores;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

public final class Cinnabar {
    private Cinnabar() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Vulgate.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Vulgate.MOD_ID);

    public static final DeferredBlock<Block> RAW_BLOCK = BLOCKS.registerSimpleBlock("raw_cinnabar_block",
            BlockBehaviour.Properties.ofFullCopy(Blocks.RAW_IRON_BLOCK).mapColor(MapColor.COLOR_RED));
    public static final DeferredItem<Item> ITEM = ITEMS.registerSimpleItem("cinnabar");
    private static final DeferredItem<BlockItem> RAW_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(RAW_BLOCK);

    public static void init(IEventBus bus) {
        ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath("lizardcore", "cinnabar"), Vulgate.id("cinnabar"));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) event.accept(RAW_BLOCK_ITEM.get());
            if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) event.accept(ITEM.get());
        });
    }
}
