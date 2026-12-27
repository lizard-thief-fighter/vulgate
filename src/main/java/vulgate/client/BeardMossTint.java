package vulgate.client;

import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

import vulgate.Vulgate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@EventBusSubscriber(modid = Vulgate.MOD_ID, value = Dist.CLIENT)
public final class BeardMossTint {
    private static final ResourceLocation MOSS = ResourceLocation.fromNamespaceAndPath("nomansland", "beard_moss");
    private static final float RED = 1.26F;
    private static final float GREEN = 1.10F;
    private static final float BLUE = 1.44F;

    private BeardMossTint() {}

    private static Optional<Block> moss() {
        return BuiltInRegistries.BLOCK.getOptional(MOSS);
    }

    private static int lift(int foliage) {
        return FastColor.ARGB32.color(255,
                Math.min(255, Math.round(FastColor.ARGB32.red(foliage) * RED)),
                Math.min(255, Math.round(FastColor.ARGB32.green(foliage) * GREEN)),
                Math.min(255, Math.round(FastColor.ARGB32.blue(foliage) * BLUE)));
    }

    @SubscribeEvent
    public static void onBlockColors(RegisterColorHandlersEvent.Block e) {
        moss().ifPresent(b -> e.register((state, level, pos, tint) ->
                lift(level != null && pos != null ? BiomeColors.getAverageFoliageColor(level, pos) : FoliageColor.getDefaultColor()), b));
    }

    @SubscribeEvent
    public static void onItemColors(RegisterColorHandlersEvent.Item e) {
        moss().ifPresent(b -> e.register((stack, tint) -> lift(FoliageColor.getDefaultColor()), b));
    }

    @SubscribeEvent
    public static void onModels(ModelEvent.ModifyBakingResult e) {
        moss().ifPresent(b -> {
            for (BlockState state : b.getStateDefinition().getPossibleStates()) {
                e.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (loc, model) -> model instanceof Tinted ? model : new Tinted(model));
            }
        });
    }

    private static final class Tinted extends BakedModelWrapper<BakedModel> {
        private Tinted(BakedModel model) {
            super(model);
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
            return tint(super.getQuads(state, side, random));
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
            return tint(super.getQuads(state, side, random, data, type));
        }

        private static List<BakedQuad> tint(List<BakedQuad> quads) {
            if (quads.isEmpty()) return quads;
            List<BakedQuad> out = new ArrayList<>(quads.size());
            for (BakedQuad q : quads) {
                out.add(new BakedQuad(q.getVertices(), 0, q.getDirection(), q.getSprite(), q.isShade(), q.hasAmbientOcclusion()));
            }
            return out;
        }
    }
}
