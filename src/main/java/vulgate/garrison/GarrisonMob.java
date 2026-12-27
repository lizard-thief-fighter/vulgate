package vulgate.garrison;

import vulgate.WarpstoneMobs;
import java.util.Locale;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public enum GarrisonMob {
    BREEZE, GARRISON_SKELETON, BOW_SKELETON, TUFF_GOLEM, SILVERFISH;

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public static GarrisonMob byName(String name) {
        return valueOf(name.toUpperCase(Locale.ROOT));
    }

    public EntityType<? extends Mob> type() {
        return switch (this) {
            case BREEZE -> EntityType.BREEZE;
            case GARRISON_SKELETON, BOW_SKELETON -> EntityType.SKELETON;
            case TUFF_GOLEM -> WarpstoneMobs.stoneGolem().orElse(null);
            case SILVERFISH -> EntityType.SILVERFISH;
        };
    }

    boolean matches(Entity entity) {
        if (entity.getType() != type()) return false;
        if (this == GARRISON_SKELETON || this == BOW_SKELETON) {
            boolean sword = ((Mob) entity).getMainHandItem().is(net.minecraft.tags.ItemTags.SWORDS);
            return sword == (this == GARRISON_SKELETON);
        }
        return true;
    }

    static boolean isGarrisonType(Entity entity) {
        for (GarrisonMob mob : values()) {
            if (entity.getType() == mob.type()) return true;
        }
        return false;
    }

    Mob create(ServerLevel level) {
        if (this == TUFF_GOLEM) return WarpstoneMobs.createGolem(level, type(), "tuff");
        return type().create(level);
    }

    static void equipGarrison(Mob skeleton, RandomSource random) {
        float dropChance = GarrisonConfig.GEAR_DROP_CHANCE.get().floatValue();
        skeleton.setItemSlot(EquipmentSlot.MAINHAND, worn(random.nextBoolean() ? Items.IRON_SWORD : Items.STONE_SWORD, random));
        skeleton.setDropChance(EquipmentSlot.MAINHAND, dropChance);
        ItemStack[] chain = {new ItemStack(Items.CHAINMAIL_HELMET), new ItemStack(Items.CHAINMAIL_CHESTPLATE),
                new ItemStack(Items.CHAINMAIL_LEGGINGS), new ItemStack(Items.CHAINMAIL_BOOTS)};
        int certain = random.nextInt(ARMOR.length);
        for (int i = 0; i < ARMOR.length; i++) {
            boolean wears = i == certain || random.nextBoolean();
            skeleton.setItemSlot(ARMOR[i], wears ? damage(chain[i], random) : ItemStack.EMPTY);
            skeleton.setDropChance(ARMOR[i], dropChance);
        }
    }

    private static ItemStack worn(net.minecraft.world.item.Item item, RandomSource random) {
        return damage(new ItemStack(item), random);
    }

    private static ItemStack damage(ItemStack stack, RandomSource random) {
        stack.setDamageValue((int) (stack.getMaxDamage() * (0.3F + 0.5F * random.nextFloat())));
        return stack;
    }
}
