package vulgate.ores;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

public final class BiomeChanceFilter extends PlacementFilter {
    public static final MapCodec<BiomeChanceFilter> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(filter -> filter.biomes),
            Codec.floatRange(0.0F, 1.0F).optionalFieldOf("inside", 1.0F).forGetter(filter -> filter.inside),
            Codec.floatRange(0.0F, 1.0F).optionalFieldOf("outside", 1.0F).forGetter(filter -> filter.outside)
    ).apply(instance, BiomeChanceFilter::new));

    private static final DeferredRegister<PlacementModifierType<?>> TYPES =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, Vulgate.MOD_ID);
    private static final DeferredHolder<PlacementModifierType<?>, PlacementModifierType<BiomeChanceFilter>> TYPE =
            TYPES.register("biome_chance", () -> () -> CODEC);

    private final HolderSet<Biome> biomes;
    private final float inside;
    private final float outside;

    private BiomeChanceFilter(HolderSet<Biome> biomes, float inside, float outside) {
        this.biomes = biomes;
        this.inside = inside;
        this.outside = outside;
    }

    public static void init(IEventBus bus) {
        TYPES.register(bus);
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        float chance = biomes.contains(context.getLevel().getBiome(pos)) ? inside : outside;
        return chance >= 1.0F || random.nextFloat() < chance;
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE.get();
    }
}
