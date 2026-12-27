package vulgate.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import vulgate.WarpstoneMobs;
import vulgate.golem.SpawnConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.structures.OceanRuinPieces;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(OceanRuinPieces.OceanRuinPiece.class)
abstract class OceanRuinPieceMixin {
    @WrapOperation(method = "handleDataMarker", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/ServerLevelAccessor;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
    private void vulgate$golem(ServerLevelAccessor level, Entity drowned, Operation<Void> original) {
        EntityType<? extends Mob> type = WarpstoneMobs.stoneGolem().orElse(null);
        if (type == null || !SpawnConfig.REPLACE_ZOMBIES.get()) {
            original.call(level, drowned);
            return;
        }
        Mob golem = WarpstoneMobs.createGolem(level.getLevel(), type, "prismarine");
        golem.setPersistenceRequired();
        golem.moveTo(drowned.getX(), drowned.getY(), drowned.getZ(), drowned.getYRot(), 0.0F);
        original.call(level, golem);
    }
}
