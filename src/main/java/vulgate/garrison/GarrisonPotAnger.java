package vulgate.garrison;

import vulgate.Vulgate;
import com.farcr.nomansland.common.entity.living_pot.LivingPot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

public final class GarrisonPotAnger {
    private GarrisonPotAnger() {}

    private static final double RANGE = 12;

    public static void onWoken(LivingPot pot, LivingEntity disturber) {
        if (!Vulgate.structures() || !(disturber instanceof Mob) || disturber instanceof LivingPot || !(pot.level() instanceof ServerLevel level)
                || !GarrisonPieces.inChamber(level, pot.blockPosition())) return;
        Player nearest = null;
        double best = RANGE * RANGE;
        for (Player player : level.players()) {
            double distance = player.distanceToSqr(pot);
            if (distance <= best && !player.isSpectator() && player.canBeSeenAsEnemy()) {
                nearest = player;
                best = distance;
            }
        }
        if (nearest != null) pot.angerAt(nearest);
    }
}
