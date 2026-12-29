package vulgate.spawn;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.DensityFunction;

public final class ContinentSpawn {
    private static final double INLAND = -0.11;
    private static final double RIVER = 0.16;
    private static final int ROOM = 256;
    private static final int STEP = 128;
    private static final int REACH = 16384;

    private ContinentSpawn() {}

    public static BlockPos find(BlockPos original, DensityFunction continents, DensityFunction ridges) {
        if (roomy(continents, original.getX(), original.getZ())) return original;
        for (int radius = STEP; radius <= REACH; radius += STEP) {
            int points = (int) (Math.PI * 2 * radius / STEP);
            for (int i = 0; i < points; i++) {
                double angle = Math.PI * 2 * i / points;
                int x = (int) (Math.sin(angle) * radius);
                int z = (int) (Math.cos(angle) * radius);
                if (roomy(continents, x, z) && Math.abs(at(ridges, x, z)) >= RIVER) return new BlockPos(x, 0, z);
            }
        }
        return original;
    }

    private static boolean roomy(DensityFunction continents, int x, int z) {
        if (at(continents, x, z) < INLAND) return false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (at(continents, x + dx * ROOM, z + dz * ROOM) < INLAND) return false;
            }
        }
        return true;
    }

    private static double at(DensityFunction function, int x, int z) {
        return function.compute(new DensityFunction.SinglePointContext(x & ~3, 0, z & ~3));
    }
}
