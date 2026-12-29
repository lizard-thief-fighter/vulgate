package vulgate.surface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import vulgate.Vulgate;

public record LevelCondition(int maxDifference) implements SurfaceRules.ConditionSource {
    private static final KeyDispatchDataCodec<LevelCondition> CODEC = KeyDispatchDataCodec.of(
            Codec.intRange(0, 384).fieldOf("max_difference").xmap(LevelCondition::new, LevelCondition::maxDifference));
    private static final DeferredRegister<MapCodec<? extends SurfaceRules.ConditionSource>> CONDITIONS =
            DeferredRegister.create(Registries.MATERIAL_CONDITION, Vulgate.MOD_ID);

    static {
        CONDITIONS.register("level", CODEC::codec);
    }

    public static void init(IEventBus bus) {
        CONDITIONS.register(bus);
    }

    @Override
    public KeyDispatchDataCodec<? extends SurfaceRules.ConditionSource> codec() {
        return CODEC;
    }

    @Override
    public SurfaceRules.Condition apply(SurfaceRules.Context context) {
        return new Level(context, maxDifference);
    }

    private static final class Level extends SurfaceRules.LazyXZCondition {
        private final int maxDifference;

        private Level(SurfaceRules.Context context, int maxDifference) {
            super(context);
            this.maxDifference = maxDifference;
        }

        @Override
        protected boolean compute() {
            int x = context.blockX & 15;
            int z = context.blockZ & 15;
            int low = Integer.MAX_VALUE;
            int high = Integer.MIN_VALUE;
            for (int i = Math.max(x - 1, 0); i <= Math.min(x + 1, 15); i++) {
                for (int j = Math.max(z - 1, 0); j <= Math.min(z + 1, 15); j++) {
                    int y = context.chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, i, j);
                    low = Math.min(low, y);
                    high = Math.max(high, y);
                }
            }
            return high - low <= maxDifference;
        }
    }
}
