package net.addon.boryanether.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.EnchantedBookItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;
import java.util.concurrent.ThreadLocalRandom;

@Pseudo
@Mixin(
    targets = "net.donila.friend.task.\u0421\u0430\u043c\u0412\u0428\u0430\u0445\u0442\u0443",
    remap = false
)
public abstract class MineFindsRewardMixin {

    @Shadow(remap = false)
    private boolean кончил;

    @Unique
    private boolean boryaNether$rewarded;

    @Inject(
        method = "begin(Lnet/donila/friend/entity/BoryaEntity;)V",
        at = @At("HEAD"),
        require = 0,
        remap = false
    )
    private void boryaNether$resetReward(
        @Coerce Object borya,
        CallbackInfo ci
    ) {
        boryaNether$rewarded = false;
    }

    @Inject(
        method = "end(Lnet/donila/friend/entity/BoryaEntity;)V",
        at = @At("TAIL"),
        require = 0,
        remap = false
    )
    private void boryaNether$giveFind(
        @Coerce Object borya,
        CallbackInfo ci
    ) {
        if (!кончил || boryaNether$rewarded) {
            return;
        }

        if (!boryaNether$hasFindsSkill()) {
            return;
        }

        if (!(borya instanceof Entity entity)) {
            return;
        }

        boryaNether$rewarded = true;

        ItemStack reward = boryaNether$createReward(entity.getWorld());

        try {
            Method bagMethod = borya.getClass().getMethod("bag");
            Object inventory = bagMethod.invoke(borya);

            if (inventory instanceof SimpleInventory bag) {
                ItemStack remainder = bag.addStack(reward);

                if (!remainder.isEmpty()) {
                    boryaNether$drop(entity, remainder);
                }

                return;
            }
        } catch (Exception ignored) {
        }

        boryaNether$drop(entity, reward);
    }

    @Unique
private static boolean boryaNether$hasFindsSkill() {
    try {
        Class<?> openSkills = Class.forName(
            "net.donila.friend.skills.OpenSkills"
        );

        Method method = openSkills.getMethod(
            "\u043e\u0442\u043a\u0440\u044b\u0442",
            String.class,
            String.class
        );

        return Boolean.TRUE.equals(
            method.invoke(null, "mine", "\u043d\u0430\u0445\u043e\u0434\u043a\u0438")
        );

    } catch (ReflectiveOperationException | LinkageError ignored) {
        return false;
    }
}
        try {
            Class<?> mineProgress = Class.forName(
                "net.donila.friend.skills.MineProgress"
            );

            Method method = mineProgress.getMethod(
                "\u0432\u0437\u044f\u0442",
                String.class
            );

            Object result = method.invoke(
                null,
                "\u043d\u0430\u0445\u043e\u0434\u043a\u0438"
            );

            return Boolean.TRUE.equals(result);

        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }

    @Unique
    private static void boryaNether$drop(Entity entity, ItemStack stack) {
        World world = entity.getWorld();

        world.spawnEntity(
            new ItemEntity(
                world,
                entity.getX(),
                entity.getY(),
                entity.getZ(),
                stack
            )
        );
    }

    @Unique
    private static ItemStack boryaNether$createReward(World world) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int roll = random.nextInt(100);

        if (roll < 50) {
            return boryaNether$enchantedBook(world, random.nextInt(8));
        }

        if (roll < 85) {
            return new ItemStack(Items.GOLDEN_APPLE);
        }

        ItemStack[] discs = {
            new ItemStack(Items.MUSIC_DISC_13),
            new ItemStack(Items.MUSIC_DISC_CAT),
            new ItemStack(Items.MUSIC_DISC_BLOCKS),
            new ItemStack(Items.MUSIC_DISC_CHIRP),
            new ItemStack(Items.MUSIC_DISC_FAR),
            new ItemStack(Items.MUSIC_DISC_MALL),
            new ItemStack(Items.MUSIC_DISC_MELLOHI),
            new ItemStack(Items.MUSIC_DISC_STAL),
            new ItemStack(Items.MUSIC_DISC_STRAD),
            new ItemStack(Items.MUSIC_DISC_WARD),
            new ItemStack(Items.MUSIC_DISC_11),
            new ItemStack(Items.MUSIC_DISC_WAIT),
            new ItemStack(Items.MUSIC_DISC_OTHERSIDE),
            new ItemStack(Items.MUSIC_DISC_5),
            new ItemStack(Items.MUSIC_DISC_PIGSTEP),
            new ItemStack(Items.MUSIC_DISC_RELIC)
        };

        return discs[random.nextInt(discs.length)];
    }

    @Unique
    private static ItemStack boryaNether$enchantedBook(
        World world,
        int choice
    ) {
        RegistryKey<Enchantment> key;
        int level;

        switch (choice) {
            case 0 -> {
                key = Enchantments.UNBREAKING;
                level = 2;
            }
            case 1 -> {
                key = Enchantments.EFFICIENCY;
                level = 2;
            }
            case 2 -> {
                key = Enchantments.FORTUNE;
                level = 1;
            }
            case 3 -> {
                key = Enchantments.MENDING;
                level = 1;
            }
            case 4 -> {
                key = Enchantments.PROTECTION;
                level = 2;
            }
            case 5 -> {
                key = Enchantments.SHARPNESS;
                level = 2;
            }
            case 6 -> {
                key = Enchantments.POWER;
                level = 2;
            }
            default -> {
                key = Enchantments.SILK_TOUCH;
                level = 1;
            }
        }

        Registry<Enchantment> registry =
            world.getRegistryManager().get(RegistryKeys.ENCHANTMENT);

        RegistryEntry<Enchantment> enchantment =
            registry.getEntry(key).orElse(null);

        if (enchantment == null) {
            return new ItemStack(Items.GOLDEN_APPLE);
        }

        return EnchantedBookItem.forEnchantment(
            new EnchantmentLevelEntry(enchantment, level)
        );
    }
}
