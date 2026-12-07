
package net.addon.boryanether.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@Pseudo
@Mixin(targets = "net.donila.friend.skills.WorldSkills", remap = false)
public abstract class MinePointsTestMixin {

    @Unique
    private static boolean boryaNether$logged = false;

    @Inject(
        method = "get()Lnet/donila/friend/skills/WorldSkills;",
        at = @At("RETURN"),
        require = 1,
        remap = false
    )
    private static void boryaNether$infiniteMinePoints(
        CallbackInfoReturnable<Object> cir
    ) {
        Object skills = cir.getReturnValue();
        if (skills == null) return;

        try {
            Field points = skills.getClass().getDeclaredField(
                "\u043e\u0447\u043a\u0438\u0428\u0430\u0445\u0442\u044b"
            );
            points.setAccessible(true);

            if (points.getInt(skills) != 999_999) {
                points.setInt(skills, 999_999);

                Method changed = skills.getClass().getDeclaredMethod(
                    "\u0438\u0437\u043c\u0435\u043d\u0435\u043d\u043e"
                );
                changed.setAccessible(true);
                changed.invoke(skills);
            }

            if (!boryaNether$logged) {
                System.err.println(
                    "[borya_nether] TEST: 999999 MINE POINTS SET"
                );
                boryaNether$logged = true;
            }

        } catch (Exception e) {
            System.err.println(
                "[borya_nether] Mine points error: " + e
            );
        }
    }
}
