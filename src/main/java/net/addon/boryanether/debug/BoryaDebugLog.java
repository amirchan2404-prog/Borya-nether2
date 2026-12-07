
package net.addon.boryanether.debug;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BoryaDebugLog {
    private static final Path LOG_DIR = FabricLoader.getInstance()
            .getGameDir().resolve("logs");

    private static final DateTimeFormatter FILE_DATE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS");

    private static final DateTimeFormatter DISPLAY_DATE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    private static MinecraftServer activeServer;
    private static Path logFile;
    private static boolean missingTypeLogged = false;
    
    private record Snapshot(
            String dimension,
            double x,
            double y,
            double z,
            int lastLogTick
    ) {}

    private static final Map<UUID, Snapshot> LAST = new HashMap<>();

    private BoryaDebugLog() {}

    public static synchronized void scan(
        MinecraftServer server,
        int tick,
        EntityType<?> boryaType
) {
    if (activeServer != server) {
        startSession(server);
        missingTypeLogged = false;
    }

    if (boryaType == null) {
        if (!missingTypeLogged) {
            write("ERROR: Borya entity type mcfriend:borya not found");
            missingTypeLogged = true;
        }
        return;
    }

    if (missingTypeLogged) {
        write("BORYA_ENTITY_TYPE_FOUND");
        missingTypeLogged = false;
    }

        for (ServerWorld world : server.getWorlds()) {
            String dimension = world.getRegistryKey().getValue().toString();

            for (Entity entity : world.iterateEntities()) {
                if (entity.getType() != boryaType || !entity.isAlive()) continue;

                UUID uuid = entity.getUuid();
                double x = entity.getX();
                double y = entity.getY();
                double z = entity.getZ();

                Snapshot previous = LAST.get(uuid);

                boolean firstSeen = previous == null;
                boolean dimensionChanged = previous != null
                        && !previous.dimension().equals(dimension);

                double dx = firstSeen ? 0 : x - previous.x();
                double dy = firstSeen ? 0 : y - previous.y();
                double dz = firstSeen ? 0 : z - previous.z();

                boolean moved = firstSeen
                        || dx * dx + dy * dy + dz * dz >= 16.0;

                boolean heartbeat = firstSeen
                        || tick - previous.lastLogTick() >= 600;

                if (firstSeen) {
                    write("FOUND uuid=" + uuid
                            + " dimension=" + dimension
                            + " pos=" + position(x, y, z)
                            + health(entity));

                } else if (dimensionChanged) {
                    write("DIMENSION_CHANGE uuid=" + uuid
                            + " from=" + previous.dimension()
                            + " to=" + dimension
                            + " pos=" + position(x, y, z)
                            + health(entity));

                } else if (moved || heartbeat) {
                    write("POSITION uuid=" + uuid
                            + " dimension=" + dimension
                            + " pos=" + position(x, y, z)
                            + health(entity));
                }

                int lastLogTick =
                        (firstSeen || dimensionChanged || moved || heartbeat)
                                ? tick
                                : previous.lastLogTick();

                LAST.put(uuid, new Snapshot(
                        dimension, x, y, z, lastLogTick
                ));
            }
        }
    }

    private static void startSession(MinecraftServer server) {
        activeServer = server;
        LAST.clear();

        LocalDateTime now = LocalDateTime.now();

        String fileName = "borya-debug-"
                + now.format(FILE_DATE)
                + ".log";

        logFile = LOG_DIR.resolve(fileName);

        try {
            Files.createDirectories(LOG_DIR);

            String header =
                    "========================================\n"
                    + "НАЧАЛО ИГРОВОЙ СЕССИИ\n"
                    + "Дата и время: "
                    + now.format(DISPLAY_DATE)
                    + "\n"
                    + "========================================\n";

            Files.writeString(
                    logFile,
                    header,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE
            );

        } catch (IOException exception) {
            System.err.println(
                    "[borya_nether] Не удалось создать лог Бори: "
                            + exception.getClass().getSimpleName()
            );
        }
    }

    private static String position(double x, double y, double z) {
        return String.format(
                java.util.Locale.ROOT,
                "X=%.2f Y=%.2f Z=%.2f",
                x, y, z
        );
    }

    private static String health(Entity entity) {
        if (entity instanceof LivingEntity living) {
            return " health=" + living.getHealth()
                    + "/" + living.getMaxHealth();
        }
        return "";
    }

    private static void write(String message) {
        if (logFile == null) return;

        String line = "[" + Instant.now() + "] " + message;

        try {
            Files.writeString(
                    logFile,
                    line + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException exception) {
            System.err.println(
                    "[borya_nether] Не удалось записать лог Бори: "
                            + exception.getClass().getSimpleName()
            );
        }
    }
}
