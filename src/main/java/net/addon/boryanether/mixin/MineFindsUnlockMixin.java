
package net.addon.boryanether.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
    targets = "net.donila.friend.skills.MineProgress",
    remap = false
)
public abstract class MineFindsUnlockMixin {

        @Inject(
        method = "/^скоро$/",
        at = @At("HEAD"),
        cancellable = true,
        require = 1,
        remap = false
    )
    private static void boryaNether$unlockFinds(
        String id,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if ("находки".equals(id)) {
            cir.setReturnValue(false);
        }
    }
}
