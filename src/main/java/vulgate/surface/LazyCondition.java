package vulgate.surface;

import net.minecraft.world.level.levelgen.SurfaceRules;

import java.util.function.Supplier;

public final class LazyCondition implements SurfaceRules.Condition {
    private Supplier<SurfaceRules.Condition> source;
    private SurfaceRules.Condition condition;

    public LazyCondition(Supplier<SurfaceRules.Condition> source) {
        this.source = source;
    }

    @Override
    public boolean test() {
        if (condition == null) {
            condition = source.get();
            source = null;
        }
        return condition.test();
    }
}
