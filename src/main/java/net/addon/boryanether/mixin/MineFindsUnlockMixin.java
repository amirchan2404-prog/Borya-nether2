
package net.addon.boryanether.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(
    targets = "net.donila.friend.skills.MineProgress",
    remap = false
)
public abstract class MineFindsUnlockMixin {

    @Overwrite(remap = false)
    public static boolean скоро(String id) {
        return false;
    }
}
