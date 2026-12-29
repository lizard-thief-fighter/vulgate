package vulgate.temple;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public final class TempleBridges {
    private TempleBridges() {}

    public static StructureTemplate rebuild(ResourceLocation id, StructureTemplate template, HolderGetter<Block> blocks) {
        if (!id.getNamespace().equals("betterjungletemples")) return template;
        CompoundTag tag = template.save(new CompoundTag());
        if (!tag.contains("palette", Tag.TAG_LIST) || !swap(tag)) return template;
        StructureTemplate out = new StructureTemplate();
        out.load(blocks, tag);
        return out;
    }

    private static boolean swap(CompoundTag tag) {
        ListTag palette = tag.getList("palette", Tag.TAG_COMPOUND);
        ListTag placed = tag.getList("blocks", Tag.TAG_COMPOUND);
        Set<BlockPos> campfires = new HashSet<>();
        for (int i = 0; i < placed.size(); i++) {
            CompoundTag block = placed.getCompound(i);
            if (unlitCampfire(palette.getCompound(block.getInt("state")))) campfires.add(pos(block));
        }
        int[] platforms = new int[palette.size()];
        boolean changed = false;
        for (int i = 0; i < placed.size(); i++) {
            CompoundTag block = placed.getCompound(i);
            BlockPos pos = pos(block);
            if (!campfires.contains(pos) || Direction.Plane.HORIZONTAL.stream().noneMatch(d -> campfires.contains(pos.relative(d)))) continue;
            int state = block.getInt("state");
            if (platforms[state] == 0) {
                platforms[state] = palette.size();
                palette.add(platform(palette.getCompound(state).getCompound("Properties").getString("facing")));
            }
            block.putInt("state", platforms[state]);
            block.remove("nbt");
            changed = true;
        }
        return changed;
    }

    private static boolean unlitCampfire(CompoundTag state) {
        return state.getString("Name").equals("minecraft:campfire") && state.getCompound("Properties").getString("lit").equals("false");
    }

    private static CompoundTag platform(String facing) {
        CompoundTag properties = new CompoundTag();
        properties.putString("axis", facing.equals("east") || facing.equals("west") ? "x" : "z");
        properties.putString("up", "false");
        CompoundTag state = new CompoundTag();
        state.putString("Name", "nomansland:wooden_platform");
        state.put("Properties", properties);
        return state;
    }

    private static BlockPos pos(CompoundTag block) {
        ListTag pos = block.getList("pos", Tag.TAG_INT);
        return new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2));
    }
}
