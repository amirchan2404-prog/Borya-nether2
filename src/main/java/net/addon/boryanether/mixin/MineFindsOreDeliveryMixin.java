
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
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Comparator;

@Pseudo
@Mixin(
    targets = "net.donila.friend.task.ПодЗемлёй",
    remap = false
)
public abstract class MineFindsOreDeliveryMixin {

    @Redirect(
        method = "отдать(Lnet/donila/friend/entity/BoryaEntity;Lnet/minecraft/class_1657;)I",
        at = @At(
            value = "INVOKE",
            target = "Lnet/donila/friend/drop/Toss;toss(Lnet/minecraft/class_1309;Lnet/minecraft/class_1799;Lnet/minecraft/class_243;)Lnet/minecraft/class_1542;",
            remap = false
        ),
        require = 1,
        remap = false
    )
    private static ItemEntity boryaNether$deliverOreToHand(
        LivingEntity source,
        ItemStack stack,
        Vec3d target
    ) {
        if (stack.isEmpty()
                || !(source.getWorld() instanceof ServerWorld world)) {
            return null;
        }

        ServerPlayerEntity player = world.getPlayers().stream()
            .filter(p -> p.isAlive()
                && p.getPos().squaredDistanceTo(target) <= 0.25)
            .min(Comparator.comparingDouble(
                p -> p.getPos().squaredDistanceTo(target)
            ))
            .orElse(null);

        if (player == null) {
            return null;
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

        return thrown;
    }
}

