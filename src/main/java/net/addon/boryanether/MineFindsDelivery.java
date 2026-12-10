
package net.addon.boryanether;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public final class MineFindsDelivery {

    private static final int PENDING_TTL = 20 * 60 * 10;

    private record Flight(
        RegistryKey<World> world,
        UUID player,
        Vec3d start,
        int age
    ) {}

    private record Pending(
        RegistryKey<World> world,
        ItemStack stack,
        int age
    ) {}

    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private static boolean initialized;

    private MineFindsDelivery() {}

    public static void initialize() {
        if (initialized) {
            return;
        }

        initialized = true;

        ServerTickEvents.END_WORLD_TICK.register(
            MineFindsDelivery::tickWorld
        );

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (Map.Entry<UUID, Flight> entry : FLIGHTS.entrySet()) {
                ServerWorld world = server.getWorld(
                    entry.getValue().world()
                );

                if (world == null) {
                    continue;
                }

                Entity entity = world.getEntity(entry.getKey());

                if (entity instanceof ItemEntity item && item.isAlive()) {
                    item.setNoGravity(false);
                    item.resetPickupDelay();
                    item.setVelocity(Vec3d.ZERO);
                }
            }

            FLIGHTS.clear();
            PENDING.clear();
        });
    }

    public static void queue(Entity borya, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }

        PENDING.put(
            borya.getUuid(),
            new Pending(
                borya.getWorld().getRegistryKey(),
                stack.copy(),
                0
            )
        );
    }

    public static void clearPending(Entity borya) {
        if (borya != null) {
            PENDING.remove(borya.getUuid());
        }
    }

    public static ItemStack takePending(Entity borya) {
        Pending pending = PENDING.remove(borya.getUuid());

        if (pending == null) {
            return ItemStack.EMPTY;
        }

        if (!pending.world().equals(borya.getWorld().getRegistryKey())) {
            return ItemStack.EMPTY;
        }

        if (pending.age() >= PENDING_TTL) {
            return ItemStack.EMPTY;
        }

        return pending.stack().copy();
    }

    public static ItemEntity throwToHand(
        LivingEntity source,
        ServerPlayerEntity player,
        ItemStack stack
    ) {
        if (stack == null || stack.isEmpty() || player == null) {
            return null;
        }

        if (!(source.getWorld() instanceof ServerWorld world)
                || player.getServerWorld() != world) {
            return null;
        }

        Vec3d forward = source.getRotationVec(1.0F).multiply(0.25);

        Vec3d start = new Vec3d(
            source.getX() + forward.x,
            source.getY() + source.getHeight() * 0.72,
            source.getZ() + forward.z
        );

        ItemEntity item = new ItemEntity(
            world,
            start.x,
            start.y,
            start.z,
            stack.copy()
        );

        item.setNoGravity(true);
        item.setVelocity(Vec3d.ZERO);
        item.setPickupDelayInfinite();

        if (!world.spawnEntity(item)) {
            player.getInventory().offerOrDrop(stack.copy());
            return null;
        }

        FLIGHTS.put(
            item.getUuid(),
            new Flight(
                world.getRegistryKey(),
                player.getUuid(),
                start,
                0
            )
        );

        return item;
    }

    private static void tickWorld(ServerWorld world) {
        tickFlights(world);
        tickPending(world);
    }

    private static void tickPending(ServerWorld world) {
        Iterator<Map.Entry<UUID, Pending>> iterator =
            PENDING.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<UUID, Pending> entry = iterator.next();
            Pending pending = entry.getValue();

            if (!pending.world().equals(world.getRegistryKey())) {
                continue;
            }

            int age = pending.age() + 1;

            if (age >= PENDING_TTL) {
                iterator.remove();
            } else {
                entry.setValue(
                    new Pending(
                        pending.world(),
                        pending.stack(),
                        age
                    )
                );
            }
        }
    }

    private static void tickFlights(ServerWorld world) {
        Iterator<Map.Entry<UUID, Flight>> iterator =
            FLIGHTS.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<UUID, Flight> entry = iterator.next();
            Flight flight = entry.getValue();

            if (!flight.world().equals(world.getRegistryKey())) {
                continue;
            }

            Entity entity = world.getEntity(entry.getKey());

            if (!(entity instanceof ItemEntity item) || !item.isAlive()) {
                iterator.remove();
                continue;
            }

            ServerPlayerEntity player =
                world.getServer().getPlayerManager()
                    .getPlayer(flight.player());

            if (player == null
                    || !player.isAlive()
                    || player.getServerWorld() != world) {
                item.setNoGravity(false);
                item.resetPickupDelay();
                iterator.remove();
                continue;
            }

            int age = flight.age() + 1;
            double progress = Math.min(1.0, age / 10.0);

            Vec3d target = new Vec3d(
                player.getX(),
                player.getY() + player.getHeight() * 0.72,
                player.getZ()
            ).add(player.getRotationVec(1.0F).multiply(0.25));

            double x = flight.start().x
                + (target.x - flight.start().x) * progress;

            double y = flight.start().y
                + (target.y - flight.start().y) * progress;

            double z = flight.start().z
                + (target.z - flight.start().z) * progress;

            double arc = Math.sin(progress * Math.PI) * 0.18;

            item.setPosition(x, y + arc, z);
            item.setVelocity(Vec3d.ZERO);
            item.setNoGravity(true);

            if (progress >= 1.0) {
                ItemStack delivered = item.getStack().copy();

                item.discard();

                player.getInventory().offerOrDrop(delivered);

                iterator.remove();
            } else {
                entry.setValue(
                    new Flight(
                        flight.world(),
                        flight.player(),
                        flight.start(),
                        age
                    )
                );
            }
        }
    }
}
