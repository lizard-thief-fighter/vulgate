package vulgate.ores;

import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

import java.util.ArrayList;
import java.util.List;

public final class RockOres {
    public enum Rock {
        GRANITE(Blocks.GRANITE),
        DIORITE(Blocks.DIORITE),
        ANDESITE(Blocks.ANDESITE),
        TUFF(Blocks.TUFF),
        CALCITE(Blocks.CALCITE),
        DRIPSTONE(Blocks.DRIPSTONE_BLOCK),
        LIMESTONE(Blocks.CALCITE, "create"),
        SMOOTH_SANDSTONE(Blocks.SMOOTH_SANDSTONE),
        SMOOTH_RED_SANDSTONE(Blocks.SMOOTH_RED_SANDSTONE),
        NETHERRACK(Blocks.NETHERRACK),
        BLACKSTONE(Blocks.BLACKSTONE),
        SMOOTH_BASALT(Blocks.SMOOTH_BASALT),
        DULLSTONE(Blocks.NETHERRACK, "infernalexp");

        private final Block like;
        private final String mod;

        Rock(Block like) {
            this(like, "minecraft");
        }

        Rock(Block like, String mod) {
            this.like = like;
            this.mod = mod;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public enum Ore {
        COAL(UniformInt.of(0, 2), "minecraft"),
        COPPER(ConstantInt.ZERO, "minecraft"),
        IRON(ConstantInt.ZERO, "minecraft", Rock.NETHERRACK, Rock.BLACKSTONE, Rock.SMOOTH_BASALT),
        GOLD(ConstantInt.ZERO, "minecraft", Rock.DULLSTONE),
        REDSTONE(ConstantInt.ZERO, "minecraft"),
        EMERALD(UniformInt.of(3, 7), "minecraft"),
        DIAMOND(UniformInt.of(3, 7), "minecraft"),
        ZINC(ConstantInt.ZERO, "create", Rock.NETHERRACK, Rock.BLACKSTONE, Rock.DULLSTONE),
        LEAD(ConstantInt.ZERO, "oreganized_plumbum");

        private static final List<Rock> OVERWORLD = List.of(Rock.GRANITE, Rock.DIORITE, Rock.ANDESITE, Rock.TUFF, Rock.CALCITE,
                Rock.DRIPSTONE, Rock.LIMESTONE, Rock.SMOOTH_SANDSTONE, Rock.SMOOTH_RED_SANDSTONE);

        private final IntProvider experience;
        private final String mod;
        private final List<Rock> nether;

        Ore(IntProvider experience, String mod, Rock... nether) {
            this.experience = experience;
            this.mod = mod;
            this.nether = List.of(nether);
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public record Entry(Rock rock, Ore ore, DeferredBlock<Block> block, DeferredItem<BlockItem> item) {
        public boolean available() {
            String nether = ore == Ore.IRON && ore.nether.contains(rock) ? "infernalexp" : "minecraft";
            return ModList.get().isLoaded(rock.mod) && ModList.get().isLoaded(ore.mod) && ModList.get().isLoaded(nether);
        }
    }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Vulgate.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Vulgate.MOD_ID);
    public static final List<Entry> ALL = new ArrayList<>();

    static {
        for (Ore ore : Ore.values()) {
            if (ore != Ore.GOLD) for (Rock rock : Ore.OVERWORLD) register(rock, ore);
            for (Rock rock : ore.nether) register(rock, ore);
        }
    }

    private RockOres() {}

    private static void register(Rock rock, Ore ore) {
        DeferredBlock<Block> block = BLOCKS.register(rock.id() + "_" + ore.id() + "_ore", () -> create(rock, ore));
        ALL.add(new Entry(rock, ore, block, ITEMS.registerSimpleBlockItem(block)));
    }

    private static Block create(Rock rock, Ore ore) {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.ofFullCopy(rock.like)
                .strength(3.0F, 3.0F).requiresCorrectToolForDrops();
        if (ore != Ore.REDSTONE) return new DropExperienceBlock(ore.experience, properties);
        return new RedStoneOreBlock(properties.randomTicks().lightLevel(state -> state.getValue(RedStoneOreBlock.LIT) ? 9 : 0));
    }

    public static void init(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() != CreativeModeTabs.NATURAL_BLOCKS) return;
            for (Entry entry : ALL) if (entry.available()) event.accept(entry.item.get());
        });
    }
}
