
package net.addon.boryanether.mixin;

import net.minecraft.client.gui.DrawContext;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(
    targets = "net.donila.friend.client.skills.MineScreen",
    remap = false
)
public abstract class MineScreenPointsMixin {

    @Redirect(
        method = "опыт(Lnet/minecraft/client/gui/DrawContext;D)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/donila/friend/client/skills/MineScreen;текст(Lnet/minecraft/client/gui/DrawContext;Ljava/lang/String;DDIZ)V"
        ),
        require = 1,
        remap = false
    )
    private void boryaNether$hidePointsLabel(
        @Coerce Object screen,
        DrawContext context,
        String text,
        double x,
        double y,
        int color,
        boolean shadow
    ) {
        // Скрываем только надпись «Очки: ...».
    }
}
