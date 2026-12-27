package vulgate.scenery;

import vulgate.Vulgate;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SceneryFeature {
    private SceneryFeature() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Vulgate.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Vulgate.MOD_ID);
    private static final DeferredRegister<StructureType<?>> STRUCTURES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Vulgate.MOD_ID);

    public static final DeferredBlock<SuspiciousSoulSandBlock> SUSPICIOUS_SOUL_SAND = BLOCKS.register("suspicious_soul_sand",
            () -> new SuspiciousSoulSandBlock(Blocks.SOUL_SAND, SoundEvents.BRUSH_SAND, SoundEvents.BRUSH_SAND_COMPLETED,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_BROWN)
                            .strength(0.25F)
                            .speedFactor(0.4F)
                            .sound(SoundType.SOUL_SAND)
                            .pushReaction(PushReaction.DESTROY)
                            .isViewBlocking((state, level, pos) -> true)
                            .isSuffocating((state, level, pos) -> true)
                            .noLootTable()));
    public static final DeferredItem<BlockItem> SUSPICIOUS_SOUL_SAND_ITEM = ITEMS.registerSimpleBlockItem(SUSPICIOUS_SOUL_SAND);
    public static final DeferredHolder<StructureType<?>, StructureType<SceneryStructure>> FLOOR_STRUCTURE =
            STRUCTURES.register("scenery_floor", () -> () -> SceneryStructure.CODEC);

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        STRUCTURES.register(modBus);
        modBus.addListener((BlockEntityTypeAddBlocksEvent event) ->
                event.modify(BlockEntityType.BRUSHABLE_BLOCK, SUSPICIOUS_SOUL_SAND.get()));
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) event.accept(SUSPICIOUS_SOUL_SAND_ITEM.get());
        });
    }
}
