package net.addon.boryanether;

import net.addon.boryanether.debug.BoryaDebugLog;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.BlazeEntity;
import net.minecraft.entity.mob.GhastEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PiglinBruteEntity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.dimension.DimensionTypes;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class BoryaNether implements ModInitializer {
    public static final String ID = "borya_nether";
    public static final Logger LOG = LoggerFactory.getLogger(ID);

    public static final Set<UUID> TAKEN = ConcurrentHashMap.newKeySet();

    private record Last(RegistryKey<World> world, Vec3d pos) {}
    private record Delayed(int at, UUID player, RegistryKey<World> world, String[] pool, int arg) {}
    private record LavaState(int lastWarn, Vec3d pos) {}

    private static final Map<UUID, Last> LAST = new ConcurrentHashMap<>();
    private static final Map<UUID, Vec3d> PREV = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> NEXT_IDLE = new ConcurrentHashMap<>();
    private static final Map<String, Integer> NEXT = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_SPOKE = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> FAR_COUNT = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> HEALTH = new ConcurrentHashMap<>();
    private static final Map<UUID, RegistryKey<Biome>> BIOME = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> FEAR_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> PANIC_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, LavaState> LAVA = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> NAV_UNTIL = new ConcurrentHashMap<>();
    private static final Map<String, Integer> GREED = new ConcurrentHashMap<>();
    private static final List<Delayed> DELAYED = new ArrayList<>();

    private static final Properties STORE = new Properties();
    private static Path storePath;

    private static final double RADIUS = 24.0;
    private static final double FAR = 48.0;

    private static volatile EntityType<?> BORYA;
    private static volatile Method BUBBLE_GET;
    private static volatile Method BUBBLE_SAY;
    private static boolean warned = false;
    private static final String SAY = "\u0441\u043a\u0430\u0437\u0430\u0442\u044c";

    // ---------- Реплики ----------

    private static final String[] FIRST_VISIT = {
        "Ну всё, мы в Незере. Я тут впервые, держусь за тобой!"
    };
    private static final String[] REPEAT_VISIT = {
        "Опять в Незер? Это уже {n}-й раз, ты не устал?",
        "{n}-й заход сюда. Я начинаю привыкать... нет, не начинаю.",
        "Снова жара! Уже {n} раз, а я всё не привык.",
        "Ну что, в {n}-й раз нам повезёт больше?"
    };
    private static final String[] DIZZY = {
        "Ой, голова закружилась после портала...",
        "Меня как будто выжали и надули обратно.",
        "Всё плывёт. Дай секунду.",
        "Портал так щекочет, брр!"
    };
    private static final String[] RETURN_FIRST = {
        "Мы вернулись из ада живыми! Я тобой горжусь!",
        "Первый раз в Незере, и вернулись целые. Вот это да!"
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
        "Смотри под ноги, тут всё жжётся.",
        "Мне кажется, тут слишком тихо. Это плохо.",
        "Чего мы тут ищем, кстати?",
        "У меня уже ботинки нагрелись.",
        "Давай не будем копать вниз, ладно?",
        "Я бы тут жить не стал. Ни дерева, ни воды.",
        "Если услышишь взрыв, не оглядывайся, просто беги.",
        "Красивый тут свет, но настроение жуткое.",
        "Ты уверен, что мы правильно идём? Тут всё одинаковое.",
        "Хочу домой, но с тобой не страшно."
    };

    private static final String[] FEAR_GHAST = {
        "Гаст! Прячься за меня... то есть, я за тебя!",
        "Слышишь, кто-то плачет вдалеке... Это же гаст?",
        "Он стреляет огнём! Я не хочу туда смотреть!",
        "Огненный шар! Не стой на месте!"
    };
    private static final String[] FEAR_BLAZE = {
        "Ифрит! Они горят и стреляют, давай подальше!",
        "Мамочки, горящая палка в воздухе!",
        "Ифриты стреляют по три раза. Прячемся!"
    };
    private static final String[] CALM_FEAR = {
        "Фух, вроде ушёл. Можно выдохнуть.",
        "Опасность прошла. Моё сердце ещё стучит...",
        "Ладно, всё тихо. Только давай без героизма."
    };

    private static final String[] GREED_ITEM = {
        "О, золото! Давай подберём, не пропадать же добру!",
        "Золото лежит! Я мигом.",
        "Блестит! Это точно золото, я такое чую.",
        "Не оставлять же его пиглинам!"
    };
    private static final String[] GREED_ORE = {
        "Золотая руда! Смотри, блестит!",
        "Ого, золото в стене! Копнём?",
        "Мне кажется, тут золото. Я прав?",
        "Золото! Пиглины за него что угодно отдадут."
    };

    private static final String[] CRIMSON = {
        "Багровый лес! Грибы размером с дом.",
        "Не нравятся мне эти огромные грибы.",
        "Тут воняет, но красиво, не отрицаю."
    };
    private static final String[] WARPED = {
        "Искажённый лес! Тут как-то спокойнее.",
        "Смотри, светящиеся грибы. Почти уютно.",
        "Синий лес не такой страшный, как красный."
    };
    private static final String[] BASALT = {
        "Базальтовые дельты. Пепел так и сыплется.",
        "Тут всё серое и колючее. Не люблю.",
        "Кашляю от пепла. Скорее бы отсюда."
    };
    private static final String[] SOUL = {
        "Долина песка душ... Мне кажется, кто-то шепчет.",
        "Синий огонь и песок под ногами. Жутковато.",
        "Тут слишком тихо, и пахнет грустью."
    };

    private static final String[] LAVA_WARN = {
        "Лава рядом! Не шагай вперёд.",
        "Осторожно, там лава!",
        "Одна ошибка, и всё. Смотри под ноги.",
        "Не подходи к лаве, пожалуйста!"
    };
    private static final String[] LAVA_REPEAT = {
        "Ты всё ещё у лавы! Отойди, я волнуюсь.",
        "Давай отойдём от лавы подальше, ладно?",
        "Лава никуда не делась, будь осторожен."
    };
    private static final String[] LAVA_BORYA = {
        "Ой, лава у моих ног! Я отойду.",
        "Мне тут жарко, там лава. Отхожу!",
        "Я у самой лавы... Мамочки."
    };
    private static final String[] LAVA_CALM = {
        "Фух, отошёл от лавы. Так спокойнее.",
        "Подальше от лавы мне лучше.",
        "Молодец, что отошёл. Не рискуй так."
    };

    private static final String[] PIGLIN_NEAR = {
        "Свинки в золоте. Не трогай их, ладно?",
        "Они на нас смотрят. Золота у тебя нет?",
        "Не люблю пиглинов. Они жадные и шумные."
    };
    private static final String[] BRUTE_NEAR = {
        "Это брут! Он с топором, держись подальше!",
        "Пиглин-брут! Такого лучше не злить.",
        "Он огромный и злой. Идём в другую сторону."
    };
    private static final String[] PANIC = {
        "Они на тебя напали! Бежим!",
        "Спасайся! Они нас убьют!",
        "Помогите! Нас окружают свинки!",
        "Не стой, беги!"
    };
    private static final String[] PIGLIN_CALM = {
        "Фух, отстали. Какие же они злые.",
        "Всё, они потеряли нас. Можно выдохнуть.",
        "Больше к ним ни ногой, ладно?"
    };

    private static final String[] ACH_BASTION = {
        "Бастион! Тут живут пиглины, и они жадные.",
        "Чёрный камень и золото. Не нравится мне здесь.",
        "Первый раз в бастионе! Только тихо."
    };
    private static final String[] ACH_FORTRESS = {
        "Крепость Незера! Тут могут водиться иссушители.",
        "Кирпичи вокруг... Говорят, тут есть сундуки.",
        "Осторожно, в таких местах всегда кто-то прячется."
    };
    private static final String[] ACH_DEBRIS = {
        "Что-то странное рядом... Чую древние обломки!",
        "Тут где-то спрятано что-то очень редкое.",
        "У меня предчувствие. Это древние обломки?"
    };

    private static final String[] PLAYER_FIRE = {
        "Ты горишь! Беги к воде или отойди от огня!",
        "Горишь! Прыгай куда-нибудь, где не пылает!",
        "Тушись, быстрее! Я рядом."
    };
    private static final String[] PLAYER_LOW = {
        "У тебя мало здоровья! Давай передохнём.",
        "Тебе плохо? Поешь что-нибудь, пожалуйста.",
        "Не рискуй, ты еле стоишь."
    };
    private static final String[] BORYA_HURT = {
        "Ай! Больно же!",
        "Меня задело! Осторожнее!",
        "Ой-ой, зацепило!"
    };
    private static final String[] BORYA_LOW = {
        "Мне совсем плохо... Давай уйдём.",
        "Я ранен. Не бросай меня тут.",
        "Что-то я слабею. Хочу домой."
    };
    private static final String[] RECALL = {
        "Фух, нашёл тебя! Я уж думал, потерялся.",
        "Ты ушёл так далеко, что я испугался.",
        "Не бросай меня одного, пожалуйста.",
        "Вот ты где! Я тебя искал."
    };

    // ---------- Запуск ----------

    @Override
    public void onInitialize() {
            MineFindsDelivery.initialize();
        
        ServerLifecycleEvents.SERVER_STARTED.register(BoryaNether::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            save();
            resetState();
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                forgetPlayer(handler.getPlayer().getUuid()));

        Identifier early = Identifier.of(ID, "early");
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.addPhaseOrdering(early, Event.DEFAULT_PHASE);
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register(early, (player, origin, destination) -> {
            countVisit(player, origin, destination);
            bring(player, origin, destination);
        });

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
            } catch (Throwable ex) {
                LOG.warn("Borya Nether delayed lines error", ex);
            }
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                try {
                    if (t % 5 == 0) {
                        LAST.put(p.getUuid(), new Last(p.getServerWorld().getRegistryKey(), p.getPos()));
                    }
                    if (t % 10 == 0) {
                        reactions(p, t);
                    }
                } catch (Throwable ex) {
                    LOG.warn("Borya Nether error for player {}", p.getName().getString(), ex);
                }
            }
            if (t % 100 == 50) {
                try {
                    BoryaDebugLog.scan(server, t, boryaType());
                } catch (Throwable ex) {
                    LOG.warn("Borya debug log error", ex);
                }
                try {
                    safety(server, t);
                } catch (Throwable ex) {
                    LOG.warn("Borya Nether safety error", ex);
                }
            }
        });
    }

    // ---------- Сохранение (визиты и достижения) ----------

    private static void load(MinecraftServer server) {
        resetState();
        try {
            storePath = server.getSavePath(WorldSavePath.ROOT).resolve("borya_nether.properties");
            STORE.clear();
            if (Files.exists(storePath)) {
                try (InputStream in = Files.newInputStream(storePath)) {
                    STORE.load(in);
                }
            }
        } catch (Throwable ex) {
            LOG.warn("Could not load Borya Nether data", ex);
        }
    }

    /** Тики сервера начинаются с нуля в каждом мире, поэтому старые таймеры надо сбрасывать. */
    private static void resetState() {
        TAKEN.clear();
        LAST.clear();
        PREV.clear();
        NEXT_IDLE.clear();
        NEXT.clear();
        LAST_SPOKE.clear();
        FAR_COUNT.clear();
        HEALTH.clear();
        BIOME.clear();
        FEAR_UNTIL.clear();
        PANIC_UNTIL.clear();
        LAVA.clear();
        NAV_UNTIL.clear();
        GREED.clear();
        DELAYED.clear();
        MineFindsDialogue.clear();
    }

    private static void forgetPlayer(UUID pid) {
        LAST.remove(pid);
        PREV.remove(pid);
        NEXT_IDLE.remove(pid);
        LAST_SPOKE.remove(pid);
        BIOME.remove(pid);
        PANIC_UNTIL.remove(pid);
        LAVA.remove(pid);
        String prefix = pid + ":";
        NEXT.keySet().removeIf(k -> k.startsWith(prefix));
        DELAYED.removeIf(d -> d.player().equals(pid))                   
        MineFindsDialogue.forgetPlayer(pid);
    }

    private static void save() {
        if (storePath == null) return;
        try (OutputStream out = Files.newOutputStream(storePath)) {
            STORE.store(out, "Borya Nether data");
        } catch (Throwable ex) {
            LOG.warn("Could not save Borya Nether data", ex);
        }
    }

    private static int visits(UUID id) {
        try {
            return Integer.parseInt(STORE.getProperty(id + ".visits", "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static boolean has(UUID id, String ach) {
        return "1".equals(STORE.getProperty(id + ".ach." + ach));
    }

    private static void give(UUID id, String ach) {
        STORE.setProperty(id + ".ach." + ach, "1");
        save();
    }

    private static void countVisit(ServerPlayerEntity player, ServerWorld origin, ServerWorld dest) {
        if (origin == null || dest == null) return;
        if (isNether(dest) && !isNether(origin)) {
            STORE.setProperty(player.getUuid() + ".visits", String.valueOf(visits(player.getUuid()) + 1));
            save();
        }
    }

    // ---------- Общие помощники ----------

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
        return findBlock(w, c, rx, ry, rz, blocks) != null;
    }

    private static BlockPos findBlock(ServerWorld w, BlockPos c, int rx, int ry, int rz, Block... blocks) {
        BlockPos.Mutable m = new BlockPos.Mutable();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int x = -rx; x <= rx; x++) {
            for (int y = -ry; y <= ry; y++) {
                for (int z = -rz; z <= rz; z++) {
                    m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    BlockState s = w.getBlockState(m);
                    for (Block b : blocks) {
                        if (s.isOf(b)) {
                            double d = m.getSquaredDistance(c);
                            if (d < bestD) {
                                bestD = d;
                                best = m.toImmutable();
                            }
                            break;
                        }
                    }
                }
            }
        }
        return best;
    }

    // ---------- Безопасность ----------

    private static boolean standable(ServerWorld w, BlockPos p) {
    BlockState feet = w.getBlockState(p);
    BlockState head = w.getBlockState(p.up());
    BlockState floor = w.getBlockState(p.down());

    if (!feet.getCollisionShape(w, p).isEmpty()) return false;
    if (!head.getCollisionShape(w, p.up()).isEmpty()) return false;

    if (!feet.getFluidState().isEmpty() || !head.getFluidState().isEmpty()) return false;

    if (feet.isOf(Blocks.NETHER_PORTAL) || head.isOf(Blocks.NETHER_PORTAL)) return false;

    if (feet.isOf(Blocks.FIRE) || feet.isOf(Blocks.SOUL_FIRE)
            || head.isOf(Blocks.FIRE) || head.isOf(Blocks.SOUL_FIRE)) return false;

    if (!floor.isSolidBlock(w, p.down())) return false;
    if (!floor.getFluidState().isEmpty()) return false;
    if (floor.isOf(Blocks.MAGMA_BLOCK)) return false;
    if (blockNear(w, p, 1, 1, 1, Blocks.LAVA)) return false;

    return true;
    }

    private static Vec3d searchSpot(ServerWorld w, Vec3d want, int r, int ry) {
        BlockPos c = BlockPos.ofFloored(want);
        Vec3d best = null;
        double bestD = Double.MAX_VALUE;
        for (int dy = -ry; dy <= ry; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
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
        return best;
    }

    /** Безопасное место рядом с точкой: сначала близко, потом шире. Если не нашлось, вернёт null. */
    private static Vec3d safeSpot(ServerWorld w, Vec3d want) {
        Vec3d s = searchSpot(w, want, 3, 2);
        if (s == null) s = searchSpot(w, want, 6, 4);
        return s;
    }

    /** Для маршрутов пешком: безопасное место или сама точка. */
    private static Vec3d safeOr(ServerWorld w, Vec3d want) {
        Vec3d s = safeSpot(w, want);
        return s != null ? s : want;
    }

    private static void protect(Entity e) {
        if (e instanceof LivingEntity le && isNether(le.getWorld())) {
            le.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 400, 0, true, false));
            le.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 400, 1, true, false));
        }
    }

    private static Entity move(Entity borya, ServerWorld dest, Vec3d want) {
        Vec3d spot = safeSpot(dest, want);

        if (spot == null) {
            LOG.info("No safe spot for Borya, not moving him");
            return null;
        }

        UUID id = borya.getUuid();
        TAKEN.add(id);

        Entity moved = borya.teleportTo(new TeleportTarget(
                dest,
                spot,
                Vec3d.ZERO,
                borya.getYaw(),
                borya.getPitch(),
                TeleportTarget.NO_OP
        ));

        if (moved == null) {
            TAKEN.remove(id);
        } else {
            protect(moved);
        }

        return moved;
    }

    /** Короткая команда идти в точку. Не чаще раза в lock тиков, чтобы не мешать обычному следованию. */
    private static boolean walkTo(Entity b, Vec3d target, double speed, int t, int lock) {
        if (!(b instanceof MobEntity mob)) return false;
        Integer until = NAV_UNTIL.get(b.getUuid());
        if (until != null && t < until) return false;
        NAV_UNTIL.put(b.getUuid(), t + lock);
        return mob.getNavigation().startMovingTo(target.x, target.y, target.z, speed);
    }

    /** Убегать значит прятаться за игрока: от угрозы, но не терять игрока. */
    private static void flee(ServerWorld w, Entity b, ServerPlayerEntity p, Entity threat, int t) {
        Vec3d pp = p.getPos();
        Vec3d away = pp.subtract(threat.getPos()).multiply(1, 0, 1).normalize().multiply(3);
        walkTo(b, safeOr(w, pp.add(away)), 1.3, t, 40);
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

        if (moved == null) {
            continue;
        }

        LOG.info("Borya was alone in the Nether, brought to {}",
                p.getName().getString());
        say(moved, p, RECALL, t);
        return;
    }
    }

    // ---------- Перенос через портал ----------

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
            if (!anyMoved) return;

            UUID id = player.getUuid();
            int now = dest.getServer().getTicks();
            LAST_SPOKE.put(id, now + 20);
            if (isNether(dest)) {
                int n = visits(id);
                DELAYED.add(new Delayed(now + 20, id, dest.getRegistryKey(), n <= 1 ? FIRST_VISIT : REPEAT_VISIT, n));
                if (ThreadLocalRandom.current().nextBoolean()) {
                    DELAYED.add(new Delayed(now + 120, id, dest.getRegistryKey(), DIZZY, 0));
                }
            } else {
                boolean first = !has(id, "return");
                if (first) give(id, "return");
                DELAYED.add(new Delayed(now + 20, id, dest.getRegistryKey(), first ? RETURN_FIRST : RETURN, 0));
            }
        } catch (Throwable t) {
            LOG.warn("Could not bring Borya along", t);
        }
    }

    // ---------- Речь ----------

    private static void runDelayed(MinecraftServer server, int t) {
        Iterator<Delayed> it = DELAYED.iterator();
        while (it.hasNext()) {
            Delayed d = it.next();
            if (t < d.at()) continue;
            it.remove();
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(d.player());
            if (p == null) continue;

            if (!p.getServerWorld().getRegistryKey().equals(d.world())) {
                continue;
            }

            List<Entity> bs = findBoryas(p.getServerWorld(), p.getPos(), 16);
            if (bs.isEmpty()) continue;
            String line = d.pool()[ThreadLocalRandom.current().nextInt(d.pool().length)];
            sayText(bs.get(0), p, line.replace("{n}", String.valueOf(d.arg())), t);
        }
    }

    private static void say(Entity borya, ServerPlayerEntity p, String[] pool, int t) {
        sayText(borya, p, pool[ThreadLocalRandom.current().nextInt(pool.length)], t);
    }

    private static void sayText(Entity borya, ServerPlayerEntity p, String line, int t) {
        LAST_SPOKE.put(p.getUuid(), t);
        if (!bubble(borya, line)) {
            p.sendMessage(Text.literal("<Боря> " + line), false);
        }
    }
    public static void sayMineFinds(
    Entity borya,
    ServerPlayerEntity player,
    String line
) {
    if (borya == null || player == null || line == null || line.isBlank()) {
        return;
    }

    int ticks = player.getServerWorld().getServer().getTicks();
    sayText(borya, player, line, ticks);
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

    /**
     * Единая точка для всех реплик: общая пауза между репликами (8 сек, для опасности 3 сек)
     * и своя пауза для каждой категории. Так функции не спамят и не перебивают друг друга.
     */
    private static boolean speak(Entity b, ServerPlayerEntity p, String cat, int cooldown,
                                 String[] pool, int prio, int t) {
        UUID pid = p.getUuid();
        Integer g = LAST_SPOKE.get(pid);
        int gap = prio >= 4 ? 60 : 160;
        if (g != null && t - g < gap) return false;
        String key = pid + ":" + cat;
        Integer n = NEXT.get(key);
        if (n != null && t < n) return false;
        NEXT.put(key, t + cooldown);
        say(b, p, pool, t);
        return true;
    }

    private static int randomDelay() {
        return 2400 + ThreadLocalRandom.current().nextInt(2400);
    }

    private static void forget(UUID pid) {
        NEXT_IDLE.remove(pid);
        BIOME.remove(pid);
        LAVA.remove(pid);
        PANIC_UNTIL.remove(pid);
        PREV.remove(pid);
    }

    // ---------- Реакции в Незере (раз в полсекунды) ----------

    private static void reactions(ServerPlayerEntity p, int t) {
        ServerWorld w = p.getServerWorld();
        UUID pid = p.getUuid();
        if (!isNether(w)) {
            forget(pid);
            return;
        }
        Vec3d pos = p.getPos();
        Vec3d prev = PREV.put(pid, pos);
        double moved = prev == null ? 0 : prev.distanceTo(pos);

        List<Entity> bs = findBoryas(w, pos, RADIUS);
        if (bs.isEmpty()) return;
        Entity b = bs.get(0);

        if (b instanceof LivingEntity le) {
            float hp = le.getHealth();
            Float old = HEALTH.put(b.getUuid(), hp);
            if (old != null && hp < old - 0.5f) {
                if (speak(b, p, "hurt", 400, BORYA_HURT, 4, t)) return;
            } else if (hp < le.getMaxHealth() * 0.35f
                    && speak(b, p, "lowhp", 900, BORYA_LOW, 4, t)) {
                return;
            }
        }

        if (piglins(w, b, p, t)) return;
        if (fear(w, b, p, t)) return;
        if (lava(w, b, p, t)) return;

        if (p.isOnFire() && speak(b, p, "pfire", 600, PLAYER_FIRE, 4, t)) return;
        if (p.getHealth() <= 6.0f && speak(b, p, "plow", 900, PLAYER_LOW, 4, t)) return;

        if (biome(w, b, p, t)) return;
        if (achievements(w, b, p, t)) return;
        if (greed(w, b, p, t, moved)) return;

        Integer next = NEXT_IDLE.get(pid);
        if (next == null) {
            NEXT_IDLE.put(pid, t + randomDelay());
            return;
        }
        if (t >= next) {
            NEXT_IDLE.put(pid, t + randomDelay());
            speak(b, p, "idle", 0, IDLE, 1, t);
        }
    }

    // 6. Неприязнь к пиглинам (возвращает true, пока пиглины рядом или идёт паника)
    private static boolean piglins(ServerWorld w, Entity b, ServerPlayerEntity p, int t) {
        UUID pid = p.getUuid();
        Box box = Box.of(b.getPos(), 32, 32, 32);
        List<PiglinEntity> pigs = w.getEntitiesByClass(PiglinEntity.class, box,
                x -> x.isAlive() && x.squaredDistanceTo(b) < 256.0);
        List<PiglinBruteEntity> brutes = w.getEntitiesByClass(PiglinBruteEntity.class, box,
                x -> x.isAlive() && x.squaredDistanceTo(b) < 256.0);

        Entity attacker = null;
        for (PiglinEntity x : pigs) {
            if (x.getTarget() == p) attacker = x;
        }
        for (PiglinBruteEntity x : brutes) {
            if (x.getTarget() == p) attacker = x;
        }

        if (attacker != null) {
            PANIC_UNTIL.put(pid, t + 100);
            speak(b, p, "panic", 300, PANIC, 5, t);
            flee(w, b, p, attacker, t);
            return true;
        }

        Integer until = PANIC_UNTIL.get(pid);
        if (until != null) {
            if (t < until) return true;
            PANIC_UNTIL.remove(pid);
            speak(b, p, "pcalm", 600, PIGLIN_CALM, 2, t);
        }

        if (!brutes.isEmpty()) {
            speak(b, p, "brute", 1800, BRUTE_NEAR, 3, t);
            return true;
        }
        if (!pigs.isEmpty()) {
            speak(b, p, "piglin", 1800, PIGLIN_NEAR, 3, t);
            return true;
        }
        return false;
    }

    // 1. Страх Бори (гасты и ифриты)
    private static boolean fear(ServerWorld w, Entity b, ServerPlayerEntity p, int t) {
        Box box = Box.of(b.getPos(), 64, 64, 64);
        List<Entity> all = new ArrayList<>();
        all.addAll(w.getEntitiesByClass(GhastEntity.class, box, x -> x.isAlive()));
        all.addAll(w.getEntitiesByClass(BlazeEntity.class, box, x -> x.isAlive()));

        Entity danger = null;
        double bestD = Double.MAX_VALUE;
        for (Entity m : all) {
            double lim = m instanceof GhastEntity ? 32.0 : 24.0;
            double d = m.squaredDistanceTo(b);
            if (d > lim * lim || d >= bestD) continue;
            if (b instanceof LivingEntity le && !le.canSee(m)) continue;
            bestD = d;
            danger = m;
        }

        UUID bid = b.getUuid();
        if (danger != null) {
            FEAR_UNTIL.put(bid, t + 100);
            speak(b, p, "fear", 600, danger instanceof GhastEntity ? FEAR_GHAST : FEAR_BLAZE, 4, t);
            flee(w, b, p, danger, t);
            return true;
        }
        Integer until = FEAR_UNTIL.get(bid);
        if (until != null) {
            if (t < until) return true;
            FEAR_UNTIL.remove(bid);
            speak(b, p, "fearcalm", 1200, CALM_FEAR, 2, t);
        }
        return false;
    }

    // 5. Лава
    private static boolean lava(ServerWorld w, Entity b, ServerPlayerEntity p, int t) {
        UUID pid = p.getUuid();
        boolean playerNear = blockNear(w, p.getBlockPos(), 3, 2, 3, Blocks.LAVA);
        boolean boryaNear = blockNear(w, b.getBlockPos(), 2, 1, 2, Blocks.LAVA);
        LavaState st = LAVA.get(pid);

        if (!playerNear && !boryaNear) {
            if (st != null) {
                LAVA.remove(pid);
                speak(b, p, "lavacalm", 1800, LAVA_CALM, 2, t);
            }
            return false;
        }

        if (boryaNear) {
            speak(b, p, "lavab", 1200, LAVA_BORYA, 4, t);
            walkTo(b, safeOr(w, p.getPos()), 1.2, t, 60);
        }
        if (playerNear) {
            Vec3d pp = p.getPos();
            if (st == null) {
                if (speak(b, p, "lavap", 600, LAVA_WARN, 4, t)) {
                    LAVA.put(pid, new LavaState(t, pp));
                }
            } else if (t - st.lastWarn() >= 900 && pp.distanceTo(st.pos()) >= 2.5) {
                if (speak(b, p, "lavar", 900, LAVA_REPEAT, 4, t)) {
                    LAVA.put(pid, new LavaState(t, pp));
                }
            }
        }
        return true;
    }

    // 3. Реакция на биомы (только при входе в новый биом)
    private static boolean biome(ServerWorld w, Entity b, ServerPlayerEntity p, int t) {
        var keyOpt = w.getBiome(p.getBlockPos()).getKey();
        if (keyOpt.isEmpty()) return false;

        RegistryKey<Biome> key = keyOpt.get();
        UUID id = p.getUuid();

        RegistryKey<Biome> old = BIOME.get(id);
        if (key.equals(old)) return false;

        String[] pool = null;

        if (key.equals(BiomeKeys.CRIMSON_FOREST)) pool = CRIMSON;
        else if (key.equals(BiomeKeys.WARPED_FOREST)) pool = WARPED;
        else if (key.equals(BiomeKeys.BASALT_DELTAS)) pool = BASALT;
        else if (key.equals(BiomeKeys.SOUL_SAND_VALLEY)) pool = SOUL;

        if (pool == null) {
            BIOME.put(id, key);
            return false;
        }

        if (speak(b, p, "biome:" + key.getValue(), 3600, pool, 2, t)) {
            BIOME.put(id, key);
            return true;
        }

        return false;
    }

    // 7. Достижения (каждое один раз, хранятся в мире)
    private static boolean achievements(ServerWorld w, Entity b, ServerPlayerEntity p, int t) {
        if (t % 20 != 0) return false;
        UUID id = p.getUuid();
        BlockPos pos = p.getBlockPos();

        if (!has(id, "bastion") && inStructure(w, pos, StructureKeys.BASTION_REMNANT)) {
            if (speak(b, p, "ach_bastion", 0, ACH_BASTION, 3, t)) give(id, "bastion");
            return true;
        }
        if (!has(id, "fortress") && inStructure(w, pos, StructureKeys.FORTRESS)) {
            if (speak(b, p, "ach_fortress", 0, ACH_FORTRESS, 3, t)) give(id, "fortress");
            return true;
        }
        if (t % 100 == 0 && !has(id, "debris")
                && blockNear(w, pos, 6, 6, 6, Blocks.ANCIENT_DEBRIS)) {
            if (speak(b, p, "ach_debris", 0, ACH_DEBRIS, 3, t)) give(id, "debris");
            return true;
        }
        return false;
    }

    private static boolean inStructure(ServerWorld w, BlockPos pos, RegistryKey<Structure> key) {
        try {
            return w.getStructureAccessor().getStructureContaining(pos, entry -> entry.matchesKey(key)).hasChildren();
        } catch (Throwable ex) {
            return false;
        }
    }

    private static boolean isGold(ItemStack s) {
        return Registries.ITEM.getId(s.getItem()).getPath().contains("gold");
    }

    // 2. Жадность Бори
    private static boolean greed(ServerWorld w, Entity b, ServerPlayerEntity p, int t, double moved) {
        if (t % 40 != 0) return false;
        if (moved > 3.0) return false;
        if (b.distanceTo(p) > 12.0f) return false;
        if (GREED.size() > 300) GREED.clear();

        ItemEntity bestItem = null;
        double bestD = Double.MAX_VALUE;
        for (ItemEntity i : w.getEntitiesByClass(ItemEntity.class, Box.of(b.getPos(), 16, 16, 16),
                x -> x.isAlive() && isGold(x.getStack()))) {
            String key = "i:" + i.getUuid();
            if (GREED.getOrDefault(key, 0) >= 2) continue;
            if (i.squaredDistanceTo(p) > 144.0) continue;
            double d = i.squaredDistanceTo(b);
            if (d < bestD) {
                bestD = d;
                bestItem = i;
            }
        }
        if (bestItem != null) {
            String key = "i:" + bestItem.getUuid();
            int tries = GREED.getOrDefault(key, 0);
            GREED.put(key, bestD < 4.0 ? 99 : tries + 1);
            if (tries == 0) speak(b, p, "greed", 1200, GREED_ITEM, 2, t);
            walkTo(b, bestItem.getPos(), 1.0, t, 30);
            return true;
        }

        BlockPos ore = findBlock(w, b.getBlockPos(), 6, 3, 6,
                Blocks.NETHER_GOLD_ORE, Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE,
                Blocks.GILDED_BLACKSTONE, Blocks.GOLD_BLOCK);
        if (ore != null) {
            String key = "o:" + ore.asLong();
            int tries = GREED.getOrDefault(key, 0);
            Vec3d center = Vec3d.ofCenter(ore);
            if (tries < 2
                    && center.squaredDistanceTo(p.getPos()) <= 144.0
                    && !blockNear(w, ore, 2, 2, 2, Blocks.LAVA)) {
                GREED.put(key, center.squaredDistanceTo(b.getPos()) < 6.0 ? 99 : tries + 1);
                if (tries == 0) speak(b, p, "greedore", 1200, GREED_ORE, 2, t);
                walkTo(b, center, 1.0, t, 30);
                return true;
            }
        }
        return false;
    }
                                     }
