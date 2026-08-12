package com.smartenergysaver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class StorageService {
    private final Path dataDir;
    private final Path energyLogPath;
    private final Path eventLogPath;

    public StorageService(String baseDir) {
        this.dataDir = Paths.get(baseDir, "data").toAbsolutePath().normalize();
        this.energyLogPath = dataDir.resolve("energy_logs.txt");
        this.eventLogPath = dataDir.resolve("events.txt");
        initialize();
    }

    private void initialize() {
        try {
            Files.createDirectories(dataDir);
            if (!Files.exists(energyLogPath)) {
                Files.writeString(energyLogPath, "", StandardCharsets.UTF_8);
            }
            if (!Files.exists(eventLogPath)) {
                Files.writeString(eventLogPath, "", StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new RuntimeException("Unable to initialize storage", e);
        }
    }

    public synchronized void appendEnergyLog(boolean occupancy, boolean applianceState, double measuredPower) {
        String line = String.format("%s|%s|%s|%.2f%n",
                Instant.now().toString(),
                occupancy ? 1 : 0,
                applianceState ? 1 : 0,
                measuredPower);
        try {
            Files.writeString(energyLogPath, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new RuntimeException("Unable to write energy log", e);
        }
    }

    public synchronized void appendEvent(String type, String description) {
        String line = String.format("%s|%s|%s%n", Instant.now().toString(), type, description);
        try {
            Files.writeString(eventLogPath, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new RuntimeException("Unable to write event log", e);
        }
    }

    public synchronized List<String> readRecentLogs(int limit) {
        if (!Files.exists(energyLogPath)) {
            return new ArrayList<>();
        }
        try {
            List<String> lines = Files.readAllLines(energyLogPath, StandardCharsets.UTF_8);
            int startIndex = Math.max(0, lines.size() - limit);
            return lines.subList(startIndex, lines.size());
        } catch (IOException e) {
            throw new RuntimeException("Unable to read energy log", e);
        }
    }
}
