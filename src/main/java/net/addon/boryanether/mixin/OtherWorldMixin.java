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
import org.spongepowered.asm.mixin.injection.Desc;
@Pseudo
@Mixin(targets = "net.donila.friend.task.\u0414\u0440\u0443\u0433\u043e\u0439\u041c\u0438\u0440", remap = false)
public class OtherWorldMixin {

    @Inject(
    target = @Desc(
        value = "\u0432\u0435\u0440\u0445\u043d\u0438\u0439",
        args = {World.class},
        ret = boolean.class
    ),
    at = @At("HEAD"),
    cancellable = true,
    require = 0,
    remap = false
)
    private static void boryaNether$allowNether(World world, CallbackInfoReturnable<Boolean> cir) {
        if (world != null && world.getDimensionEntry().matchesKey(DimensionTypes.THE_NETHER)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(
    target = @Desc(
        value = "\u0442\u044b\u041f\u0435\u0440\u0435\u0448\u0451\u043b",
        args = {
            net.donila.friend.entity.BoryaEntity.class,
            net.donila.friend.task.\u0414\u0440\u0443\u0433\u043e\u0439\u041c\u0438\u0440.\u041c\u0438\u0440.class,
            net.donila.friend.task.\u0414\u0440\u0443\u0433\u043e\u0439\u041c\u0438\u0440.\u041c\u0438\u0440.class
        },
        ret = void.class
    ),
    at = @At("HEAD"),
    cancellable = true,
    require = 0,
    remap = false
)
    private void boryaNether$keepWithPlayer(@Coerce Object borya, @Coerce Object from, @Coerce Object to, CallbackInfo ci) {
        if (borya instanceof Entity e
                && BoryaNether.TAKEN.contains(e.getUuid())
                && to instanceof Enum<?> en
                && "\u0410\u0414".equals(en.name())) {
            ci.cancel();
        }
    }
}
