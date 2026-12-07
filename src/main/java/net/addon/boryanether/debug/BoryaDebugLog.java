
package net.addon.boryanether.debug;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

public final class BoryaDebugLog {
    private static final Path LOG_FILE = FabricLoader.getInstance()
            .getGameDir().resolve("logs").resolve("borya-debug.log");

    private BoryaDebugLog() {
    }

    public static synchronized void log(String message) {
        String line = "[" + Instant.now() + "] " + message;
        try {
            Files.createDirectories(LOG_FILE.getParent());
            Files.writeString(
                    LOG_FILE,
                    line + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException exception) {
            System.err.println("[borya_nether] Не удалось записать лог: "
                    + exception.getClass().getSimpleName());
        }
    }
}

