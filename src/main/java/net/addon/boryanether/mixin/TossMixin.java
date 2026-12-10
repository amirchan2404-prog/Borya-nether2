
package net.addon.boryanether.mixin;

import net.addon.boryanether.MineFindsDelivery;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Comparator;

@Pseudo
@Mixin(
    targets = "net.donila.friend.drop.Toss",
    remap = false
)
public abstract class TossMixin {

    @Inject(
        method = "/^подНоги$/",
        at = @At("HEAD"),
        cancellable = true,
        require = 1,
        remap = false
    )
    private static void boryaNether$throwToHand(
        LivingEntity source,
        ItemStack stack,
        Vec3d target,
        CallbackInfoReturnable<ItemEntity> cir
    ) {
        if (stack.isEmpty()
                || !source.getClass().getName().equals(
                    "net.donila.friend.entity.BoryaEntity"
                )) {
            return;
        }

        if (!(source.getWorld() instanceof ServerWorld world)) {
            return;
        }

        ServerPlayerEntity player = world.getPlayers().stream()
            .filter(p -> p.isAlive()
                && p.getPos().squaredDistanceTo(target) <= 0.25)
            .min(Comparator.comparingDouble(
                p -> p.getPos().squaredDistanceTo(target)
            ))
            .orElse(null);

        if (player == null) {
            return;
        }

        ItemEntity thrown = MineFindsDelivery.throwToHand(
            source,
            player,
            stack
        );

        ItemStack reward = MineFindsDelivery.takePending(source);

        if (!reward.isEmpty()) {
            MineFindsDelivery.throwToHand(
                source,
                player,
                reward
            );
        }

        cir.setReturnValue(thrown);
    }
}

