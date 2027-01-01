package vulgate.mobs;

import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import vulgate.Vulgate;

public final class MobSpawns {
    private static final DeferredRegister<MapCodec<? extends BiomeModifier>> MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, Vulgate.MOD_ID);
    static final Supplier<MapCodec<SetSpawns>> SET_SPAWNS = MODIFIERS.register("set_spawns", () -> SetSpawns.CODEC);

    private static final TagKey<Biome> CAVE_SLIMES = biomes("cave_slimes");
    private static final TagKey<Biome> SURFACE_BATS = biomes("surface_bats");
    private static final TagKey<Biome> RARE_AXOLOTLS = biomes("rare_axolotls");
    private static final int SURFACE_BAT_CHANCE = 8;
    private static final int RARE_AXOLOTL_CHANCE = 20;
    private static final int DEEP_CAVES_TOP = -30;
    private static final SpawnerData DEEP_MAGMA_CUBES = new SpawnerData(EntityType.MAGMA_CUBE, 55, 1, 2);
    private static final SpawnerData DEEP_WITHER_SKELETONS = new SpawnerData(EntityType.WITHER_SKELETON, 30, 1, 1);

    private MobSpawns() {}

    public static void init(IEventBus bus) {
        MODIFIERS.register(bus);
        bus.addListener(EventPriority.LOWEST, MobSpawns::registerPlacements);
        NeoForge.EVENT_BUS.addListener(MobSpawns::onJoinLevel);
        NeoForge.EVENT_BUS.addListener(MobSpawns::onPotentialSpawns);
    }

    private static void onJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Hoglin hoglin
                && !event.getLevel().dimensionType().piglinSafe()) {
            hoglin.setImmuneToZombification(true);
        }
        if (!event.getLevel().isClientSide() && !event.loadedFromDisk() && event.getEntity() instanceof AbstractSkeleton skeleton
                && !skeleton.getMainHandItem().isEmpty() && skeleton.getMainHandItem().is(oldWeapon(skeleton))) {
            skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        }
    }

    private static Item oldWeapon(AbstractSkeleton skeleton) {
        if (skeleton.getType() == EntityType.WITHER_SKELETON) return Items.STONE_SWORD;
        return skeleton.getType() == EntityType.SKELETON && skeleton.level().dimension() == Level.NETHER ? Items.BOW : Items.AIR;
    }

    private static void onPotentialSpawns(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != MobCategory.MONSTER || event.getPos().getY() > DEEP_CAVES_TOP
                || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || event.getSpawnerDataList().isEmpty() || level.getBiome(event.getPos()).is(Biomes.DEEP_DARK)
                || inAncientCity(level, event.getPos())) return;
        event.addSpawnerData(DEEP_MAGMA_CUBES);
        event.addSpawnerData(DEEP_WITHER_SKELETONS);
    }

    private static boolean inAncientCity(ServerLevel level, BlockPos pos) {
        Structure city = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(BuiltinStructures.ANCIENT_CITY);
        return city != null && level.structureManager().getStructureAt(pos, city).isValid();
    }

    private static void registerPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(EntityType.SLIME, (type, level, reason, pos, random) -> level.getBiome(pos).is(CAVE_SLIMES)
                && level.getDifficulty() != Difficulty.PEACEFUL
                && Monster.isDarkEnoughToSpawn(level, pos, random)
                && Mob.checkMobSpawnRules(type, level, reason, pos, random), Operation.OR);

        event.register(EntityType.BAT, (type, level, reason, pos, random) -> level.getBiome(pos).is(SURFACE_BATS)
                && pos.getY() >= level.getSeaLevel()
                && level.getLevel().isNight()
                && level.getBrightness(LightLayer.BLOCK, pos) <= 4
                && random.nextInt(SURFACE_BAT_CHANCE) == 0, Operation.OR);

        event.register(EntityType.AXOLOTL, (type, level, reason, pos, random) -> !level.getBiome(pos).is(RARE_AXOLOTLS)
                || random.nextInt(RARE_AXOLOTL_CHANCE) == 0, Operation.AND);

        event.register(EntityType.HOGLIN, (type, level, reason, pos, random) -> level.dimensionType().piglinSafe()
                || Animal.checkAnimalSpawnRules(type, level, reason, pos, random), Operation.AND);

        event.register(EntityType.MAGMA_CUBE, (type, level, reason, pos, random) -> reason != MobSpawnType.NATURAL
                || level.getLevel().dimension() != Level.OVERWORLD
                || Monster.isDarkEnoughToSpawn(level, pos, random), Operation.AND);

        event.register(EntityType.CAMEL, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> {
                    var below = level.getBlockState(pos.below());
                    return (below.is(BlockTags.SAND) || below.is(BlockTags.ANIMALS_SPAWNABLE_ON))
                            && level.getRawBrightness(pos, 0) > 8;
                }, Operation.REPLACE);
    }

    private static TagKey<Biome> biomes(String name) {
        return TagKey.create(Registries.BIOME, Vulgate.id("spawns/" + name));
    }
}
