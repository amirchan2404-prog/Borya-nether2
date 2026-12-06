package net.addon.boryanether;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.BlazeEntity;
import net.minecraft.entity.mob.GhastEntity;
import net.minecraft.entity.mob.PiglinBruteEntity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.dimension.DimensionTypes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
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

    private record Delayed(int at, UUID player, String[] pool) {}

    private static final Map<UUID, Last> LAST = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> NEXT_IDLE = new ConcurrentHashMap<>();
    private static final Map<String, Integer> NEXT = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_SPOKE = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> FAR_COUNT = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> HEALTH = new ConcurrentHashMap<>();
    private static final List<Delayed> DELAYED = new ArrayList<>();

    private static final double RADIUS = 24.0;
    private static final double FAR = 48.0;

    private static volatile EntityType<?> BORYA;
    private static volatile Method BUBBLE_GET;
    private static volatile Method BUBBLE_SAY;
    private static boolean warned = false;
    private static final String SAY = "\u0441\u043a\u0430\u0437\u0430\u0442\u044c";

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

    private static final String[] DIZZY = {
        "Ой, голова закружилась после портала...",
        "Меня как будто выжали и надули обратно.",
        "Всё плывёт. Дай секунду.",
        "Портал так щекочет, брр!"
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
        "Смотри под ноги, тут лава на каждом шагу.",
        "Мне кажется, тут слишком тихо. Это плохо.",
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

    private static final String[] WASTES = {
        "Сплошные скалы и лава. Как в плохом сне.",
        "Тут даже эхо какое-то горячее.",
        "Надо держаться вместе, тут легко заблудиться."
    };
    private static final String[] CRIMSON = {
        "Красный лес! Грибы размером с дом.",
        "Не нравятся мне эти огромные грибы.",
        "Тут воняет, но красиво, не отрицаю."
    };
    private static final String[] WARPED = {
        "Синий лес! Тут как-то спокойнее.",
        "Смотри, светящиеся грибы. Почти уютно.",
        "Тут не так страшно, как в красном."
    };
    private static final String[] SOUL = {
        "Долина душ... Мне кажется, кто-то шепчет.",
        "Синий огонь и песок под ногами. Жутковато.",
        "Тут слишком тихо, и пахнет грустью."
    };
    private static final String[] BASALT = {
        "Базальтовые дельты. Пепел так и сыплется.",
        "Тут всё серое и колючее. Не люблю.",
        "Кашляю от пепла. Скорее бы отсюда."
    };
    private static final String[] FORTRESS = {
        "Это же крепость! Тут могут водиться иссушители.",
        "Кирпичи вокруг... Говорят, тут есть сундуки.",
        "Осторожно, в таких местах всегда кто-то прячется."
    };
    private static final String[] BASTION = {
        "Бастион! Тут живут пиглины, и они жадные.",
        "Чёрный камень и золото. Не нравится мне здесь.",
        "Может, заглянем в сундуки? Только тихо."
    };

    private static final String[] GHAST = {
        "Это гаст?! Прячься за что-нибудь!",
        "Слышишь, кто-то вздыхает вдалеке... Это же гаст?",
        "Он плачет и стреляет. Давай обойдём.",
        "Огненный шар! Не стой на месте!"
    };
    private static final String[] PIGLIN = {
        "Свинки в золоте. Не трогай их, ладно?",
        "Они на нас смотрят. Золота у тебя нет?",
        "Если они разозлятся, всей толпой набегут."
    };
    private static final String[] BLAZE = {
        "Это же ифрит! Огненный шар в голову не хочу.",
        "Горящие палки в воздухе. Держи дистанцию.",
        "Берегись, они стреляют сразу тремя."
    };
    private static final String[] LAVA = {
        "Лава рядом! Не шагай вперёд.",
        "Осторожно, тут жжётся!",
        "Одна ошибка, и всё. Смотри под ноги.",
        "Не люблю лаву. Давай отойдём."
    };
    private static final String[] PLAYER_FIRE = {
        "Ты горишь! Беги к воде или отойди от огня!",
        "Горишь! Прыгай куда-нибудь, где не пылает!",
        "Тушись, быстрее! Я рядом.",
        "Ой, у тебя дым идёт!"
    };
    private static final String[] PLAYER_LOW = {
        "У тебя мало здоровья! Давай передохнём.",
        "Тебе плохо? Поешь что-нибудь, пожалуйста.",
        "Не рискуй, ты еле стоишь.",
        "Я за тебя переживаю. Отдышись."
    };
    private static final String[] BORYA_HURT = {
        "Ай! Больно же!",
        "Меня задело! Осторожнее!",
        "Ой-ой, зацепило!",
        "Кто-то на меня напал!"
    };
    private static final String[] BORYA_LOW = {
        "Мне совсем плохо... Давай уйдём.",
        "Я ранен. Не бросай меня тут.",
        "Что-то я слабею. Хочу домой."
    };
    private static final String[] DEBRIS = {
        "Что-то странное рядом... Чую древние обломки!",
        "Тут где-то спрятано что-то редкое.",
        "У меня предчувствие. Посмотри вокруг."
    };
    private static final String[] RECALL = {
        "Фух, нашёл тебя! Я уж думал, потерялся.",
        "Ты ушёл так далеко, что я испугался.",
        "Не бросай меня одного, пожалуйста.",
        "Вот ты где! Я тебя искал."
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
            int t = server.getTicks();
            try {
                runDelayed(server, t);
                if (t % 5 == 0) {
                    for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                        LAST.put(p.getUuid(), new Last(p.getServerWorld().getRegistryKey(), p.getPos()));
                    }
                }
                if (t % 10 == 0) {
                    for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                        reactions(p, t);
                    }
                }
                if (t % 100 == 50) {
                    safety(server, t);
                }
            } catch (Throwable ex) {
                LOG.warn("Borya Nether tick error", ex);
            }
        });
    }

    private static boolean isNether(World w) {
        return w.getDimensionEntry().matchesKey(DimensionTypes.THE_NETHER);
    }

    private static boolean isOverworld(World w) {
        return w.getDimensionEntry().matchesKey(DimensionTypes.OVERWORLD);
    }

    private static EntityType<?> boryaType() {
        EntityType<?> t = BORYA;
        if (t == null) {
            Optional<EntityType<?>> o = Registries.ENTITY_TYPE.getOrEmpty(Identifier.of("mcfriend", "borya"));
            if (o.isPresent()) {
                t = o.get();
                BORYA = t;
            }
        }
        return t;
    }

    private static List<Entity> findBoryas(ServerWorld w, Vec3d center, double radius) {
        final EntityType<?> type = boryaType();
        if (type == null) return new ArrayList<>();
        Box box = Box.of(center, radius * 2, radius * 2, radius * 2);
        return w.getOtherEntities(null, box, e -> e.getType() == type && e.isAlive());
    }

    private static boolean blockNear(ServerWorld w, BlockPos c, int rx, int ry, int rz, Block... blocks) {
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int x = -rx; x <= rx; x++) {
            for (int y = -ry; y <= ry; y++) {
                for (int z = -rz; z <= rz; z++) {
                    m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    BlockState s = w.getBlockState(m);
                    for (Block b : blocks) {
                        if (s.isOf(b)) return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean standable(ServerWorld w, BlockPos p) {
        BlockState feet = w.getBlockState(p);
        BlockState head = w.getBlockState(p.up());
        BlockState floor = w.getBlockState(p.down());
        if (!feet.getCollisionShape(w, p).isEmpty()) return false;
        if (!head.getCollisionShape(w, p.up()).isEmpty()) return false;
        if (!feet.getFluidState().isEmpty() || !head.getFluidState().isEmpty()) return false;
        if (feet.isOf(Blocks.NETHER_PORTAL) || head.isOf(Blocks.NETHER_PORTAL)) return false;
        if (feet.isOf(Blocks.FIRE) || feet.isOf(Blocks.SOUL_FIRE)) return false;
        if (!floor.isSolidBlock(w, p.down())) return false;
        if (!floor.getFluidState().isEmpty()) return false;
        if (floor.isOf(Blocks.MAGMA_BLOCK)) return false;
        if (blockNear(w, p, 1, 1, 1, Blocks.LAVA)) return false;
        return true;
    }

    private static Vec3d safeSpot(ServerWorld w, Vec3d want) {
        BlockPos c = BlockPos.ofFloored(want);
        Vec3d best = null;
        double bestD = Double.MAX_VALUE;
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos p = c.add(dx, dy, dz);
                    if (!standable(w, p)) continue;
                    double d = p.getSquaredDistance(c);
                    if (d < bestD) {
                        bestD = d;
                        best = new Vec3d(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                    }
                }
            }
        }
        return best != null ? best : want;
    }

    private static void protect(Entity e) {
        if (e instanceof LivingEntity le && isNether(le.getWorld())) {
            le.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 400, 0, true, false));
            le.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 400, 1, true, false));
        }
    }

    private static Entity move(Entity borya, ServerWorld dest, Vec3d want) {
        Vec3d spot = safeSpot(dest, want);
        UUID id = borya.getUuid();
        TAKEN.add(id);
        Entity moved = borya.teleportTo(new TeleportTarget(dest, spot, Vec3d.ZERO,
                borya.getYaw(), borya.getPitch(), TeleportTarget.NO_OP));
        if (moved == null) {
            TAKEN.remove(id);
        } else {
            protect(moved);
        }
        return moved;
    }

    private static void safety(MinecraftServer server, int t) {
        final EntityType<?> type = boryaType();
        if (type == null) return;
        for (ServerWorld w : server.getWorlds()) {
            if (!isNether(w)) continue;
            List<Entity> list = new ArrayList<>();
            for (Entity e : w.iterateEntities()) {
                if (e.getType() == type && e.isAlive()) list.add(e);
            }
            for (Entity b : list) {
                protect(b);
                ServerPlayerEntity near = null;
                double best = Double.MAX_VALUE;
                for (ServerPlayerEntity p : w.getPlayers()) {
                    double d = p.squaredDistanceTo(b);
                    if (d < best) {
                        best = d;
                        near = p;
                    }
                }
                if (near == null) {
                    rescueToOverworld(server, b, t);
                    continue;
                }
                if (best > FAR * FAR) {
                    int c = FAR_COUNT.merge(b.getUuid(), 1, Integer::sum);
                    if (c >= 3) {
                        FAR_COUNT.remove(b.getUuid());
                        Entity moved = move(b, w, near.getPos());
                        if (moved != null) say(moved, near, RECALL, t);
                    }
                } else {
                    FAR_COUNT.remove(b.getUuid());
                }
            }
        }
    }

    private static void rescueToOverworld(MinecraftServer server, Entity borya, int t) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            ServerWorld pw = p.getServerWorld();
            if (!isOverworld(pw)) continue;
            Entity moved = move(borya, pw, p.getPos());
            if (moved != null) {
                LOG.info("Borya was alone in the Nether, brought to {}", p.getName().getString());
                say(moved, p, RECALL, t);
            }
            return;
        }
    }

    private static void bring(ServerPlayerEntity player, ServerWorld origin, ServerWorld dest) {
        try {
            if (origin == null || dest == null || origin == dest) return;
            boolean ok = (isOverworld(origin) && isNether(dest)) || (isNether(origin) && isOverworld(dest));
            if (!ok) return;

            Last last = LAST.get(player.getUuid());
            if (last == null || !last.world().equals(origin.getRegistryKey())) return;

            List<Entity> found = findBoryas(origin, last.pos(), RADIUS);
            boolean anyMoved = false;
            for (Entity borya : found) {
                Entity moved = move(borya, dest, player.getPos());
                if (moved == null) {
                    LOG.info("Borya was not moved");
                } else {
                    anyMoved = true;
                    LOG.info("Borya follows: {} -> {}", origin.getRegistryKey().getValue(), dest.getRegistryKey().getValue());
                }
            }
            if (anyMoved) {
                int now = dest.getServer().getTicks();
                DELAYED.add(new Delayed(now + 20, player.getUuid(), isNether(dest) ? ENTER : RETURN));
                if (isNether(dest) && ThreadLocalRandom.current().nextBoolean()) {
                    DELAYED.add(new Delayed(now + 120, player.getUuid(), DIZZY));
                }
            }
        } catch (Throwable t) {
            LOG.warn("Could not bring Borya along", t);
        }
    }

    private static void runDelayed(MinecraftServer server, int t) {
        Iterator<Delayed> it = DELAYED.iterator();
        while (it.hasNext()) {
            Delayed d = it.next();
            if (t < d.at()) continue;
            it.remove();
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(d.player());
            if (p == null) continue;
            List<Entity> bs = findBoryas(p.getServerWorld(), p.getPos(), 16);
            if (bs.isEmpty()) continue;
            say(bs.get(0), p, d.pool(), t);
        }
    }

    private static void say(Entity borya, ServerPlayerEntity p, String[] pool, int t) {
        String line = pool[ThreadLocalRandom.current().nextInt(pool.length)];
        LAST_SPOKE.put(p.getUuid(), t);
        if (!bubble(borya, line)) {
            p.sendMessage(Text.literal("<Боря> " + line), false);
        }
    }

    private static boolean bubble(Entity borya, String line) {
        try {
            Method get = BUBBLE_GET;
            if (get == null) {
                get = borya.getClass().getMethod("bubble");
                BUBBLE_GET = get;
            }
            Object bubble = get.invoke(borya);
            if (bubble == null) return false;
            Method say = BUBBLE_SAY;
            if (say == null) {
                say = bubble.getClass().getMethod(SAY, String.class);
                BUBBLE_SAY = say;
            }
            say.invoke(bubble, line);
            return true;
        } catch (Throwable ex) {
            if (!warned) {
                warned = true;
                LOG.warn("Borya bubble is unavailable, using chat", ex);
            }
            return false;
        }
    }

    private static boolean ready(UUID pid, String cat, int t, int cooldown) {
        Integer g = LAST_SPOKE.get(pid);
        if (g != null && t - g < 160) return false;
        String key = pid + ":" + cat;
        Integer n = NEXT.get(key);
        if (n != null && t < n) return false;
        NEXT.put(key, t + cooldown);
        return true;
    }

    private static boolean canSpeak(UUID pid, int t) {
        Integer g = LAST_SPOKE.get(pid);
        return g == null || t - g >= 160;
    }

    private static int randomDelay() {
        return 2400 + ThreadLocalRandom.current().nextInt(2400);
    }

    private static String[] idlePool(ServerWorld w, ServerPlayerEntity p) {
        BlockPos pos = p.getBlockPos();
        if (blockNear(w, pos, 3, 2, 3, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.GILDED_BLACKSTONE)) return BASTION;
        if (blockNear(w, pos, 3, 2, 3, Blocks.NETHER_BRICKS, Blocks.NETHER_BRICK_FENCE)) return FORTRESS;
        var biome = w.getBiome(pos);
        String[] bp = null;
        if (biome.matchesKey(BiomeKeys.CRIMSON_FOREST)) bp = CRIMSON;
        else if (biome.matchesKey(BiomeKeys.WARPED_FOREST)) bp = WARPED;
        else if (biome.matchesKey(BiomeKeys.SOUL_SAND_VALLEY)) bp = SOUL;
        else if (biome.matchesKey(BiomeKeys.BASALT_DELTAS)) bp = BASALT;
        else if (biome.matchesKey(BiomeKeys.NETHER_WASTES)) bp = WASTES;
        if (bp != null && ThreadLocalRandom.current().nextInt(100) < 65) return bp;
        return IDLE;
    }

    private static void reactions(ServerPlayerEntity p, int t) {
        ServerWorld w = p.getServerWorld();
        UUID pid = p.getUuid();
        if (!isNether(w)) {
            NEXT_IDLE.remove(pid);
            return;
        }
        List<Entity> bs = findBoryas(w, p.getPos(), RADIUS);
        if (bs.isEmpty()) return;
        Entity b = bs.get(0);

        if (b instanceof LivingEntity le) {
            float hp = le.getHealth();
            Float prev = HEALTH.put(b.getUuid(), hp);
            if (prev != null && hp < prev - 0.5f) {
                if (ready(pid, "hurt", t, 400)) {
                    say(b, p, BORYA_HURT, t);
                    return;
                }
            } else if (hp < le.getMaxHealth() * 0.35f && ready(pid, "lowhp", t, 900)) {
                say(b, p, BORYA_LOW, t);
                return;
            }
        }

        if (p.isOnFire() && ready(pid, "pfire", t, 600)) {
            say(b, p, PLAYER_FIRE, t);
            return;
        }
        if (p.getHealth() <= 6.0f && ready(pid, "plow", t, 900)) {
            say(b, p, PLAYER_LOW, t);
            return;
        }

        if (t % 20 == 0) {
            Vec3d pos = p.getPos();
            if (!w.getEntitiesByClass(GhastEntity.class, Box.of(pos, 80, 80, 80), g -> true).isEmpty()
                    && ready(pid, "ghast", t, 1800)) {
                say(b, p, GHAST, t);
                return;
            }
            Box pigBox = Box.of(pos, 28, 28, 28);
            if ((!w.getEntitiesByClass(PiglinEntity.class, pigBox, g -> true).isEmpty()
                    || !w.getEntitiesByClass(PiglinBruteEntity.class, pigBox, g -> true).isEmpty())
                    && ready(pid, "piglin", t, 2400)) {
                say(b, p, PIGLIN, t);
                return;
            }
            if (!w.getEntitiesByClass(BlazeEntity.class, Box.of(pos, 48, 48, 48), g -> true).isEmpty()
                    && ready(pid, "blaze", t, 2400)) {
                say(b, p, BLAZE, t);
                return;
            }
            if (blockNear(w, p.getBlockPos(), 2, 1, 2, Blocks.LAVA) && ready(pid, "lava", t, 1200)) {
                say(b, p, LAVA, t);
                return;
            }
        }

        if (t % 100 == 0 && blockNear(w, p.getBlockPos(), 6, 6, 6, Blocks.ANCIENT_DEBRIS)
                && ready(pid, "debris", t, 3600)) {
            say(b, p, DEBRIS, t);
            return;
        }

        Integer next = NEXT_IDLE.get(pid);
        if (next == null) {
            NEXT_IDLE.put(pid, t + randomDelay());
            return;
        }
        if (t >= next) {
            NEXT_IDLE.put(pid, t + randomDelay());
            if (canSpeak(pid, t)) {
                say(b, p, idlePool(w, p), t);
            }
        }
    }
        }
