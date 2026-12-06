package net.addon.boryanether;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import net.minecraft.world.dimension.DimensionTypes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BoryaNether implements ModInitializer {
    public static final String ID = "borya_nether";
    public static final Logger LOG = LoggerFactory.getLogger(ID);

    /** Боря, которых мы только что взяли с собой (чистится каждый тик). */
    public static final Set<UUID> TAKEN = ConcurrentHashMap.newKeySet();

    private record Last(RegistryKey<World> world, Vec3d pos) {}

    private static final Map<UUID, Last> LAST = new ConcurrentHashMap<>();
    private static final double RADIUS = 24.0;

    @Override
    public void onInitialize() {
        // Наш обработчик должен сработать РАНЬШЕ обработчика оригинала.
        Identifier early = Identifier.of(ID, "early");
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.addPhaseOrdering(early, Event.DEFAULT_PHASE);
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register(early,
                (player, origin, destination) -> bring(player, origin, destination));

        // Игрок умер в Незере и воскрес в обычном мире (или наоборот).
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            Last last = LAST.get(newPlayer.getUuid());
            if (last == null) return;
            ServerWorld now = newPlayer.getServerWorld();
            if (last.world().equals(now.getRegistryKey())) return;
            ServerWorld from = now.getServer().getWorld(last.world());
            bring(newPlayer, from, now);
        });

        // Запоминаем, где был игрок (для поиска Бори возле портала), и чистим TAKEN.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            TAKEN.clear();
            if (server.getTicks() % 5 != 0) return;
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                LAST.put(p.getUuid(), new Last(p.getServerWorld().getRegistryKey(), p.getPos()));
            }
        });
    }

    private static boolean isNether(World w) {
        return w.getDimensionEntry().matchesKey(DimensionTypes.THE_NETHER);
    }

    private static boolean isOverworld(World w) {
        return w.getDimensionEntry().matchesKey(DimensionTypes.OVERWORLD);
    }

    private static void bring(ServerPlayerEntity player, ServerWorld origin, ServerWorld dest) {
        try {
            if (origin == null || dest == null || origin == dest) return;
            boolean ok = (isOverworld(origin) && isNether(dest)) || (isNether(origin) && isOverworld(dest));
            if (!ok) return;

            Last last = LAST.get(player.getUuid());
            if (last == null || !last.world().equals(origin.getRegistryKey())) return;

            Optional<EntityType<?>> type = Registries.ENTITY_TYPE.getOrEmpty(Identifier.of("mcfriend", "borya"));
            if (type.isEmpty()) return;

            Box box = Box.of(last.pos(), RADIUS * 2, RADIUS * 2, RADIUS * 2);
            List<Entity> found = origin.getOtherEntities(null, box,
                    e -> e.getType() == type.get() && e.isAlive());

            for (Entity borya : found) {
                UUID id = borya.getUuid();
                TAKEN.add(id);
                TeleportTarget target = new TeleportTarget(dest, player.getPos(), Vec3d.ZERO,
                        player.getYaw(), player.getPitch(), TeleportTarget.NO_OP);
                Entity moved = borya.teleportTo(target);
                if (moved == null) {
                    TAKEN.remove(id);
                    LOG.info("Боря не перенёсся (оригинальный мод отказал или мир недоступен)");
                } else {
                    LOG.info("Боря идёт с тобой: {} -> {}", origin.getRegistryKey().getValue(), dest.getRegistryKey().getValue());
                }
            }
        } catch (Throwable t) {
            LOG.warn("Не удалось взять Борю с собой", t);
        }
    }
}
