package vulgate;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import vulgate.caves.CavePatchesFeature;
import vulgate.caves.RingedPoolFeature;
import vulgate.ocean.SeaFloorFeature;
import vulgate.ocean.GlacierFeature;
import vulgate.crops.DispenserRules;
import vulgate.fortress.FortressFeature;
import vulgate.golem.AbandonedVillages;
import vulgate.golem.SpawnConfig;
import vulgate.golem.ZombieReplacement;
import vulgate.mobs.MobSpawns;
import vulgate.ores.NetherOres;
import vulgate.ores.RockOres;
import vulgate.river.WaterlineFeature;
import vulgate.scenery.SceneryFeature;
import vulgate.surface.LevelCondition;
import vulgate.warpedforest.WarpedForestFeature;

import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Supplier;

@Mod(Vulgate.MOD_ID)
public final class Vulgate {
    public static final String MOD_ID = "vulgate";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<TrunkPlacerType<?>> TRUNK_PLACERS = DeferredRegister.create(Registries.TRUNK_PLACER_TYPE, MOD_ID);
    static final Supplier<TrunkPlacerType<RaisedBranchingTrunkPlacer>> RAISED_BRANCHING =
            TRUNK_PLACERS.register("raised_branching_trunk_placer", () -> new TrunkPlacerType<>(RaisedBranchingTrunkPlacer.CODEC));

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue ORES = BUILDER
            .comment("Use the Vulgate ore layout. Off leaves ores to vanilla and other mods. Only affects new chunks.")
            .gameRestart()
            .define("ores", true);
    private static final ModConfigSpec.BooleanValue STRUCTURES = BUILDER
            .comment("Use Vulgate's structure changes: removed, reworked and added structures, their loot, maps and mobs. Off leaves structures to vanilla and other mods. Only affects new chunks, except for mobs, loot and maps.")
            .gameRestart()
            .define("structures", true);
    private static final ModConfigSpec SPEC = BUILDER.build();

    public Vulgate(IEventBus bus, ModContainer container) {
        NmlBiomes.disable();
        container.registerConfig(ModConfig.Type.STARTUP, SPEC, "vulgate.toml");
        container.registerConfig(ModConfig.Type.COMMON, SpawnConfig.SPEC, "vulgate-spawns.toml");
        TRUNK_PLACERS.register(bus);
        LevelCondition.init(bus);
        CavePatchesFeature.init(bus);
        RingedPoolFeature.init(bus);
        SeaFloorFeature.init(bus);
        GlacierFeature.init(bus);
        WaterlineFeature.init(bus);
        WarpedForestFeature.init(bus);
        SceneryFeature.init(bus);
        DispenserRules.init();
        NetherOres.init(bus);
        RockOres.init(bus);
        MobSpawns.init(bus);
        if (structures()) FortressFeature.init();
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ZombieReplacement::onFinalizeSpawn);
        if (structures()) NeoForge.EVENT_BUS.addListener(AbandonedVillages::potentialSpawns);
        bus.addListener(EventPriority.LOWEST, this::addPacks);
        NeoForge.EVENT_BUS.addListener(NmlBiomes::onLogin);
    }

    public static boolean structures() {
        return STRUCTURES.get();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() == PackType.CLIENT_RESOURCES) {
            add(event, "plant_names");
            add(event, "textures");
            return;
        }
        add(event, "worldgen");
        if (ModList.get().isLoaded("create")) add(event, "create");
        if (ModList.get().isLoaded("farmersdelight")) add(event, "farmersdelight");
        if (ORES.get()) add(event, "ores");
        if (structures()) add(event, "structures");
    }

    private static void add(AddPackFindersEvent event, String name) {
        Path path = ModList.get().getModFileById(MOD_ID).getFile().findResource("packs", name);
        String id = name.equals("worldgen") ? MOD_ID : MOD_ID + "_" + name;
        PackLocationInfo info = new PackLocationInfo(id, Component.literal(id), PackSource.BUILT_IN, Optional.empty());
        Pack pack = Pack.readMetaAndCreate(info, new PathPackResources.PathResourcesSupplier(path), event.getPackType(),
                new PackSelectionConfig(true, Pack.Position.TOP, false));
        if (pack == null) throw new IllegalStateException("Missing built-in pack " + name);
        event.addRepositorySource(out -> out.accept(pack));
    }
}
