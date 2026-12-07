
package net.addon.boryanether.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Desc;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.donila.friend.skills.MineProgress", remap = false)
public abstract class MineFindsUnlockMixin {
    @Inject(
        target = @Desc(
            value = "\u0441\u043a\u043e\u0440\u043e",
            args = {String.class},
            ret = boolean.class
        ),
        at = @At("HEAD"),
        cancellable = true,
        require = 0,
        remap = false
    )
    private static void boryaNether$unlockFinds(
        String id,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if ("\u043d\u0430\u0445\u043e\u0434\u043a\u0438".equals(id)) {
            cir.setReturnValue(false);
        }
    }
}
