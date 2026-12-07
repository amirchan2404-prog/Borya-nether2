
package net.addon.boryanether.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Desc;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@Pseudo
@Mixin(targets = "net.donila.friend.skills.MineProgress", remap = false)
public abstract class MinePointsTestMixin {

        @Inject(
        target = @Desc(
            value = "\u043e\u0447\u043a\u0438",
            ret = int.class
        ),
        at = @At("RETURN"),
        cancellable = true,
        require = 0,
        remap = false
    )
    private static void boryaNether$infiniteMinePoints(
        CallbackInfoReturnable<Integer> cir
    ) {
        try {
            Class<?> skillsClass = Class.forName(
                "net.donila.friend.skills.WorldSkills"
            );

            Object skills = skillsClass.getMethod("get").invoke(null);

            Field pointsField = skillsClass.getDeclaredField(
                "\u043e\u0447\u043a\u0438\u0428\u0430\u0445\u0442\u044b"
            );
            pointsField.setAccessible(true);
            pointsField.setInt(skills, 999_999);

            Method changedMethod = skillsClass.getDeclaredMethod(
                "\u0438\u0437\u043c\u0435\u043d\u0435\u043d\u043e"
            );
            changedMethod.setAccessible(true);
            changedMethod.invoke(skills);

            cir.setReturnValue(999_999);

        } catch (Exception exception) {
            System.err.println(
                "[borya_nether] Не удалось выдать очки шахты: "
                + exception
            );
        }
    }
}
