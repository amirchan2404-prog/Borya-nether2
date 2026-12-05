package net.addon.boryanether;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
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
import java.util.concurrent.ThreadLocalRandom;

public class BoryaNether implements ModInitializer {
    public static final String ID = "borya_nether";
    public static final Logger LOG = LoggerFactory.getLogger(ID);

    public static final Set<UUID> TAKEN = ConcurrentHashMap.newKeySet();

    private record Last(RegistryKey<World> world, Vec3d pos) {}

    private static final Map<UUID, Last> LAST = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> NEXT_IDLE = new ConcurrentHashMap<>();
    private static final double RADIUS = 24.0;

    private static final String[] ENTER = {
        "Ого, а тут жарковато!",
        "Фу, чем тут пахнет? Серой, что ли?",
        "Так вот он какой, ад... Держусь рядом с тобой.",
        "Не отходи далеко, я тут ничего не знаю.",
        "Тут же всё из мяса и камня! Мне не нравится.",
        "Красное небо... или это потолок? Не пойму.",
        "Если что, это была твоя идея.",
        "Мамочки, лава повсюду. Идём аккуратно."
    };

    private static final String[] RETURN = {
        "Фух, наконец-то нормальный воздух!",
        "Дом, милый дом. Ну, почти.",
        "Там было жарко. Пойдём куда-нибудь, где трава.",
        "Я скучал по солнышку.",
        "Больше никаких порталов в ближайший час, ладно?",
        "Живы! Это уже победа."
    };

    private static final String[] IDLE = {
        "Слышишь, кто-то вздыхает вдалеке... Это же гаст? Давай не будем проверять.",
        "Смотри под ноги, тут лава на каждом шагу.",
        "Мне кажется, тут слишком тихо. Это плохо.",
        "Свинки в золоте ходят... Надо им что-нибудь отдать.",
        "Чего мы тут ищем, кстати?",
        "У меня уже ботинки нагрелись.",
        "Давай не будем копать вниз, ладно?",
        "Я бы тут жить не стал. Ни дерева, ни воды.",
        "Если услышишь взрыв, не оглядывайся, просто беги.",
        "Красивый тут свет, но настроение жуткое.",
        "Ты уверен, что мы правильно идём? Тут всё одинаковое.",
        "Хочу домой, но с тобой не страшно.",
        "Это точно не кухня? Всё кипит.",
        "Только не стой у края, я за тебя волнуюсь."
    };

    @Override
    public void onInitialize() {
        Identifier early = Identifier.of(ID, "early");
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.addPhaseOrdering(early, Event.DEFAULT_PHASE);
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register(early,
                (player, origin, destination) -> bring(player, origin, destination));

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            Last last = LAST.get(newPlayer.getUuid());
            if (last == null) return;
            ServerWorld now = newPlayer.getServerWorld();
            if (last.world().equals(now.getRegistryKey())) return;
            ServerWorld from = now.getServer().getWorld(last.world());
            bring(newPlayer, from, now);
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            TAKEN.clear();
            int now = server.getTicks();
            if (now % 5 != 0) return;
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                ServerWorld w = p.getServerWorld();
                LAST.put(p.getUuid(), new Last(w.getRegistryKey(), p.getPos()));
                if (isNether(w)) {
                    Integer next = NEXT_IDLE.get(p.getUuid());
                    if (next == null) {
                        NEXT_IDLE.put(p.getUuid(), now + randomDelay());
                    } else if (now >= next) {
                        NEXT_IDLE.put(p.getUuid(), now + randomDelay());
                        if (boryaNear(w, p.getPos())) say(p, IDLE);
                    }
                } else {
                    NEXT_IDLE.remove(p.getUuid());
                }
            }
        });
    }

    private static int randomDelay() {
        return 2400 + ThreadLocalRandom.current().nextInt(2400);
    }

    private static void say(ServerPlayerEntity p, String[] pool) {
        String line = pool[ThreadLocalRandom.current().nextInt(pool.length)];
        p.sendMessage(Text.literal("<Боря> " + line), false);
    }

    private static boolean isNether(World w) {
        return w.getDimensionEntry().matchesKey(DimensionTypes.THE_NETHER);
    }

    private static boolean isOverworld(World w) {
        return w.getDimensionEntry().matchesKey(DimensionTypes.OVERWORLD);
    }

    private static boolean boryaNear(ServerWorld w, Vec3d pos) {
        Optional<EntityType<?>> type = Registries.ENTITY_TYPE.getOrEmpty(Identifier.of("mcfriend", "borya"));
        if (type.isEmpty()) return false;
        Box box = Box.of(pos, RADIUS * 2, RADIUS * 2, RADIUS * 2);
        return !w.getOtherEntities(null, box, e -> e.getType() == type.get() && e.isAlive()).isEmpty();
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

            boolean anyMoved = false;
            for (Entity borya : found) {
                UUID id = borya.getUuid();
                TAKEN.add(id);
                TeleportTarget target = new TeleportTarget(dest, player.getPos(), Vec3d.ZERO,
                        player.getYaw(), player.getPitch(), TeleportTarget.NO_OP);
                Entity moved = borya.teleportTo(target);
                if (moved == null) {
                    TAKEN.remove(id);
                    LOG.info("Borya was not moved");
                } else {
                    anyMoved = true;
                    LOG.info("Borya follows: {} -> {}", origin.getRegistryKey().getValue(), dest.getRegistryKey().getValue());
                }
            }
            if (anyMoved) {
                say(player, isNether(dest) ? ENTER : RETURN);
            }
        } catch (Throwable t) {
            LOG.warn("Could not bring Borya along", t);
        }
    }
}
