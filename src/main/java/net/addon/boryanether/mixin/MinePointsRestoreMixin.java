
package net.addon.boryanether.mixin;

import net.addon.boryanether.BoryaNether;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

@Pseudo
@Mixin(
    targets = "net.donila.friend.skills.WorldSkills",
    remap = false
)
public abstract class MinePointsRestoreMixin {

    @Inject(
        method = "load",
        at = @At("RETURN"),
        require = 1,
        remap = false
    )
    private static void boryaNether$restoreMinePoints(
        NbtCompound tag,
        RegistryWrapper.WrapperLookup registries,
        CallbackInfoReturnable<Object> cir
    ) {
        Object skills = cir.getReturnValue();

        if (skills == null) return;

        try {
            Class<?> type = skills.getClass();

            Field pointsField =
                type.getDeclaredField("очкиШахты");
            Field levelField =
                type.getDeclaredField("уровеньШахты");
            Field openedField =
                type.getDeclaredField("открытые");

            pointsField.setAccessible(true);
            levelField.setAccessible(true);
            openedField.setAccessible(true);

            Object value = openedField.get(skills);

            if (!(value instanceof List<?> opened)) return;

            int level = Math.max(
                0,
                Math.min(10, levelField.getInt(skills))
            );

            int earned = Math.max(0, level - 1);
            int spent = 0;

            for (Object entry : opened) {
                if (entry instanceof String id
                    && id.startsWith("mine.")
                    && !id.equals("mine.к1")
                    && !id.equals("mine.находки")) {
                    spent++;
                }
            }

            int expected = Math.max(0, earned - spent);
            int current = pointsField.getInt(skills);

            if (current <= expected) return;

            pointsField.setInt(skills, expected);

            Method changed =
                type.getDeclaredMethod("изменено");

            changed.setAccessible(true);
            changed.invoke(skills);

            BoryaNether.LOG.info(
                "Mine points restored: {} -> {}",
                current,
                expected
            );

        } catch (ReflectiveOperationException
                | RuntimeException error) {

            BoryaNether.LOG.error(
                "Failed to restore mine points",
                error
            );
        }
    }
}
