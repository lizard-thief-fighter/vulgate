package vulgate.crops;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

import java.util.List;
import java.util.function.Supplier;

public final class VillageCrops extends StructureProcessor {
    private static final VillageCrops INSTANCE = new VillageCrops();
    private static final MapCodec<VillageCrops> CODEC = MapCodec.unit(INSTANCE);
    private static final DeferredRegister<StructureProcessorType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, Vulgate.MOD_ID);
    private static final Supplier<StructureProcessorType<VillageCrops>> TYPE = TYPES.register("village_crops", () -> () -> CODEC);

    private static final List<Crop> CROPS = List.of(
            crop("wheat", "minecraft:wheat", 4),
            crop("carrot", "minecraft:carrots", 4),
            crop("potato", "minecraft:potatoes", 4),
            crop("beetroot", "minecraft:beetroots", 4),
            crop("onion", "farmersdelight:onions", 4),
            crop("cabbage", "farmersdelight:cabbages", 4),
            crop("tomato", "farmersdelight:budding_tomatoes", 4),
            crop("flax", "supplementaries:flax", 4),
            crop("melon", "minecraft:melon_stem", 1),
            crop("pumpkin", "minecraft:pumpkin_stem", 1));
    private static final TagKey<Biome> MELON = tag("melon");
    private static final TagKey<Biome> PUMPKIN = tag("pumpkin");

    private VillageCrops() {
    }

    public static void init(IEventBus bus) {
        TYPES.register(bus);
    }

    @Override
    public StructureBlockInfo processBlock(LevelReader level, BlockPos offset, BlockPos pos, StructureBlockInfo original,
                                           StructureBlockInfo info, StructurePlaceSettings settings) {
        Block block = info.state().getBlock();
        boolean fruit = block == Blocks.MELON || block == Blocks.PUMPKIN;
        if (!fruit && CROPS.stream().noneMatch(c -> c.is(block))) return info;
        BoundingBox box = settings.getBoundingBox();
        if (box != null && !box.isInside(info.pos())) return info;
        Holder<Biome> biome = level.getBiome(info.pos());
        if (fruit) return biome.is(block == Blocks.MELON ? MELON : PUMPKIN) ? info : with(info, Blocks.AIR);

        List<Crop> local = CROPS.stream().filter(c -> biome.is(c.biomes) && BuiltInRegistries.BLOCK.containsKey(c.block)).toList();
        if (local.isEmpty()) return info;
        int roll = RandomSource.create(Mth.getSeed(info.pos())).nextInt(local.stream().mapToInt(Crop::weight).sum());
        for (Crop crop : local) {
            roll -= crop.weight;
            if (roll < 0) return crop.is(block) ? info : with(info, BuiltInRegistries.BLOCK.get(crop.block));
        }
        return info;
    }

    private static StructureBlockInfo with(StructureBlockInfo info, Block block) {
        return new StructureBlockInfo(info.pos(), block.defaultBlockState(), null);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return TYPE.get();
    }

    private static TagKey<Biome> tag(String crop) {
        return TagKey.create(Registries.BIOME, Vulgate.id("village_crop/" + crop));
    }

    private static Crop crop(String name, String block, int weight) {
        return new Crop(tag(name), ResourceLocation.parse(block), weight);
    }

    private record Crop(TagKey<Biome> biomes, ResourceLocation block, int weight) {
        boolean is(Block other) {
            return BuiltInRegistries.BLOCK.getKey(other).equals(block);
        }
    }
}
