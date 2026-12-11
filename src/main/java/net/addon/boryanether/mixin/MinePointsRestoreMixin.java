package net.addon.boryanether.mixin;

import net.addon.boryanether.BoryaNether;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Repairs only an inflated saved mine-points balance when McFriend loads a world.
 * The level, XP, unlocked skills and all other saved fields remain untouched.
 */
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
        CallbackInfoReturnable<Object> cir
    ) {
        Object skills = cir.getReturnValue();
        if (skills == null) {
            return;
        }

        try {
            Class<?> type = skills.getClass();

            Field pointsField = type.getDeclaredField("очкиШахты");
            Field levelField = type.getDeclaredField("уровеньШахты");
            Field openedField = type.getDeclaredField("открытые");

            pointsField.setAccessible(true);
            levelField.setAccessible(true);
            openedField.setAccessible(true);

            Object openedValue = openedField.get(skills);
            if (!(openedValue instanceof List<?> opened)) {
                BoryaNether.LOG.error(
                    "Cannot restore McFriend mine points: opened skills list is unavailable"
                );
                return;
            }

            int level = Math.max(0, Math.min(10, levelField.getInt(skills)));

            // Level 1 grants the wooden pickaxe, not a point.
            // Every later level grants exactly one mine point.
            int earned = Math.max(0, level - 1);

            // Every unlocked mine node except the free wooden pickaxe costs one point.
            // This includes 'находки': the add-on makes it purchasable via MineFindsUnlockMixin.
            int spent = 0;
            for (Object value : opened) {
                if (value instanceof String id
                    && id.startsWith("mine.")
                    && !"mine.к1".equals(id)) {
                    spent++;
                }
            }

            int expected = Math.max(0, earned - spent);
            int current = pointsField.getInt(skills);

            // Never raise or otherwise rewrite a legitimate lower balance.
            // This only clamps inflated values such as the old 999999 test value.
            if (current <= expected) {
                return;
            }

            pointsField.setInt(skills, expected);

            Method changed = type.getDeclaredMethod("изменено");
            changed.setAccessible(true);
            changed.invoke(skills);

            BoryaNether.LOG.info(
                "Restored McFriend mine points: {} -> {} (level {}, spent {})",
                current,
                expected,
                level,
                spent
            );
        } catch (ReflectiveOperationException | RuntimeException error) {
            BoryaNether.LOG.error(
                "Failed to restore McFriend mine points; saved data was left unchanged when possible",
                error
            );
        }
    }
}
