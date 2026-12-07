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
@Mixin(
    targets = "net.donila.friend.skills.WorldSkills",
    remap = false
)
public abstract class MinePointsTestMixin {

    @Unique
    private static boolean boryaNether$logged = false;

    @Inject(
        method = "get()Lnet/donila/friend/skills/WorldSkills;",
        at = @At("HEAD"),
        require = 1,
        remap = false
    )
    private static void boryaNether$beforeGet(
        CallbackInfoReturnable<Object> cir
    ) {
        System.err.println(
            "[borya_nether] TEST: WorldSkills.get() CALLED"
        );
    }

    @Inject(
        method = "get()Lnet/donila/friend/skills/WorldSkills;",
        at = @At("RETURN"),
        require = 1,
        remap = false
    )
    private static void boryaNether$afterGet(
        CallbackInfoReturnable<Object> cir
    ) {
        Object skills = cir.getReturnValue();

        System.err.println(
            "[borya_nether] TEST: get() RETURNED: " +
            (skills == null ? "NULL" : skills.getClass().getName())
        );

        if (skills == null) return;

        try {
            Field points = skills.getClass().getDeclaredField(
                "\u043e\u0447\u043a\u0438\u0428\u0430\u0445\u0442\u044b"
            );
            points.setAccessible(true);

            int oldPoints = points.getInt(skills);

            System.err.println(
                "[borya_nether] TEST: OLD POINTS = " + oldPoints
            );

            if (oldPoints != 999999) {
                points.setInt(skills, 999999);

                Method changed = skills.getClass().getDeclaredMethod(
                    "\u0438\u0437\u043c\u0435\u043d\u0435\u043d\u043e"
                );
                changed.setAccessible(true);
                changed.invoke(skills);
            }

            System.err.println(
                "[borya_nether] TEST: NEW POINTS = " +
                points.getInt(skills)
            );

            if (!boryaNether$logged) {
                System.err.println(
                    "[borya_nether] TEST: 999999 MINE POINTS SET"
                );
                boryaNether$logged = true;
            }

        } catch (Throwable e) {
            System.err.println(
                "[borya_nether] TEST: REFLECTION ERROR"
            );
            e.printStackTrace();
        }
    }
}
