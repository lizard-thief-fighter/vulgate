package vulgate.test;

import com.google.gson.JsonArray;
import com.mojang.serialization.JsonOps;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vulgate")
@PrefixGameTestTemplate(false)
public final class OrestoneTest {
    @GameTest(template = "empty")
    public static void orestonesCrushToAlmostNothing(GameTestHelper helper) {
        if (ModList.get().isLoaded("create")) {
            for (String stone : new String[]{"asurine", "crimsite", "ochrum", "veridium"}) {
                check(helper, stone);
                check(helper, stone + "_recycling");
            }
        }
        helper.succeed();
    }

    private static void check(GameTestHelper helper, String name) {
        var level = helper.getLevel();
        var recipe = level.getRecipeManager().byKey(ResourceLocation.parse("create:crushing/" + name));
        helper.assertTrue(recipe.isPresent(), "missing crushing/" + name);
        JsonArray results = Recipe.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, level.registryAccess()), recipe.get().value())
                .getOrThrow().getAsJsonObject().getAsJsonArray("results");
        helper.assertTrue(results.size() == 1, name + " gives " + results);
        float chance = results.get(0).getAsJsonObject().get("chance").getAsFloat();
        helper.assertTrue(Math.abs(chance - 0.01F) < 0.0001F, name + " gives " + results);
    }
}
