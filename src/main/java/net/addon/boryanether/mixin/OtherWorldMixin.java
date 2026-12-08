package net.addon.boryanether.mixin;

import net.addon.boryanether.BoryaNether;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import net.minecraft.world.dimension.DimensionTypes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
    targets = "net.donila.friend.task.\u0414\u0440\u0443\u0433\u043e\u0439\u041c\u0438\u0440",
    remap = false
)
public class OtherWorldMixin {

    @Inject(
        method = "верхний(Lnet/minecraft/class_1937;)Z", 
        at = @At("HEAD"),
        cancellable = true,
        require = 0,
        remap = false
    )
    private static void boryaNether$allowNether(
        World world,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (world != null
                && world.getDimensionEntry().matchesKey(DimensionTypes.THE_NETHER)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(
        method = "тыПерешёл(Lnet/donila/friend/entity/BoryaEntity;Lnet/donila/friend/task/ДругойМир$Мир;Lnet/donila/friend/task/ДругойМир$Мир;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0,
        remap = false
    )
    private void boryaNether$keepWithPlayer(
        @Coerce Object borya,
        @Coerce Object from,
        @Coerce Object to,
        CallbackInfo ci
    ) {
        if (borya instanceof Entity entity
                && BoryaNether.TAKEN.contains(entity.getUuid())
                && to instanceof Enum<?> destination
                && "\u0410\u0414".equals(destination.name())) {
            ci.cancel();
        }
    }
}
