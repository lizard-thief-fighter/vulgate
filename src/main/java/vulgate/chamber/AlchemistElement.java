package vulgate.chamber;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class AlchemistElement extends SinglePoolElement {
    public static final MapCodec<AlchemistElement> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            templateCodec(), processorsCodec(), projectionCodec(), overrideLiquidSettingsCodec()
    ).apply(instance, AlchemistElement::new));

    private static final Map<Block, ResourceKey<ConfiguredFeature<?, ?>>> PLACEHOLDERS = Map.of(
            Blocks.BLUE_CONCRETE, pots("artisanship"),
            Blocks.RED_CONCRETE, pots("potions"),
            Blocks.YELLOW_CONCRETE, pots("alchemy"),
            Blocks.ORANGE_CONCRETE, pots("artisanship"));

    private AlchemistElement(Either<ResourceLocation, StructureTemplate> template, Holder<StructureProcessorList> processors,
                             StructureTemplatePool.Projection projection, Optional<LiquidSettings> liquid) {
        super(template, processors, projection, liquid);
    }

    private static ResourceKey<ConfiguredFeature<?, ?>> pots(String kind) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE,
                ResourceLocation.fromNamespaceAndPath("nomansland", "pots/pots_alchemist_" + kind));
    }

    public ResourceLocation location() {
        return template.left().orElseThrow();
    }

    @Override
    public boolean place(StructureTemplateManager templates, WorldGenLevel level, StructureManager structures,
                         ChunkGenerator generator, BlockPos offset, BlockPos pos, Rotation rotation, BoundingBox box,
                         RandomSource random, LiquidSettings liquid, boolean keepJigsaws) {
        if (!super.place(templates, level, structures, generator, offset, pos, rotation, box, random, liquid, keepJigsaws)) {
            return false;
        }
        BoundingBox own = getBoundingBox(templates, offset, rotation);
        if (!own.intersects(box)) return true;
        record Marker(BlockPos pos, ResourceKey<ConfiguredFeature<?, ?>> feature) {}
        List<Marker> markers = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(
                Math.max(own.minX(), box.minX()), Math.max(own.minY(), box.minY()), Math.max(own.minZ(), box.minZ()),
                Math.min(own.maxX(), box.maxX()), Math.min(own.maxY(), box.maxY()), Math.min(own.maxZ(), box.maxZ()))) {
            var feature = PLACEHOLDERS.get(level.getBlockState(p).getBlock());
            if (feature != null) markers.add(new Marker(p.immutable(), feature));
        }
        for (Marker marker : markers) {
            boolean wet = false;
            for (Direction direction : Direction.values()) {
                if (direction != Direction.DOWN && level.getBlockState(marker.pos().relative(direction)).is(Blocks.WATER)) {
                    wet = true;
                    break;
                }
            }
            level.setBlock(marker.pos(), (wet ? Blocks.WATER : Blocks.AIR).defaultBlockState(), 2);
        }
        var features = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        for (Marker marker : markers) {
            features.getHolder(marker.feature()).ifPresent(f -> f.value().place(level, generator, random, marker.pos()));
        }
        return true;
    }

    @Override
    public StructurePoolElementType<?> getType() {
        return ChamberFeature.ALCHEMIST_ELEMENT.get();
    }

    @Override
    public String toString() {
        return "ChamberAlchemist[" + template + "]";
    }
}
