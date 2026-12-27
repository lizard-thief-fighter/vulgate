package vulgate.warpedforest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

public final class EndStoneBiomes {
    private EndStoneBiomes() {}

    public static final ResourceKey<Biome> TWISTING_THICKET =
            ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("abyssaline", "twisting_thicket"));

    public static boolean contains(WorldGenRegion region, BlockPos pos) {
        ChunkPos center = region.getCenter();
        if (Math.abs((pos.getX() >> 4) - center.x) > 1 || Math.abs((pos.getZ() >> 4) - center.z) > 1) return false;
        var biome = region.getBiomeManager().withDifferentSource((x, y, z) ->
                Math.abs((x >> 2) - center.x) <= 1 && Math.abs((z >> 2) - center.z) <= 1
                        ? region.getNoiseBiome(x, y, z) : region.getUncachedNoiseBiome(x, y, z)).getBiome(pos);
        return biome.is(Biomes.WARPED_FOREST) || biome.is(TWISTING_THICKET);
    }
}
