package vulgate.crops;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;

public final class DispenserRules {
    private static final String MOD = "biome_crops";

    private DispenserRules() {
    }

    public static void init() {
        if (ModList.get().isLoaded(MOD)) NeoForge.EVENT_BUS.addListener(DispenserRules::onBonemeal);
    }

    private static void onBonemeal(BonemealEvent event) {
        if (event.getPlayer() == null && isForeign(event.getLevel(), event.getPos(), event.getState())) event.setSuccessful(false);
    }

    public static boolean isForeign(Level level, BlockPos pos, BlockState state) {
        return state.getTags().map(TagKey::location)
                .filter(id -> id.getNamespace().equals(MOD) && id.getPath().startsWith("bonemeal_limited/"))
                .anyMatch(id -> !level.getBiome(pos).is(TagKey.create(Registries.BIOME, id)));
    }
}
