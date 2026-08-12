package com.smartenergysaver;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Main {
    private static final Path PROJECT_ROOT = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
    private static final long DETECTION_INTERVAL_MS = 3000L;
    private static final long AUTO_OFF_DELAY_MS = 5000L;

    public static void main(String[] args) throws Exception {
        int port = 8080;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }

        AppState appState = new AppState();
        StorageService storageService = new StorageService(PROJECT_ROOT.toString());
        AutomationService automationService = new AutomationService(appState, storageService);
        automationService.start();

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", exchange -> handleRoot(exchange));
        server.createContext("/status", exchange -> handleStatus(exchange, appState, storageService));
        server.createContext("/toggle", exchange -> handleToggle(exchange, appState, storageService));
        server.createContext("/camera-frame", exchange -> handleCameraFrame(exchange));
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();

        System.out.println("Smart Energy Saver Java server running at http://localhost:" + port);
    }

    private static void handleRoot(HttpExchange exchange) throws IOException {
        String html = """
                <!doctype html>
                <html lang="en">
                  <head>
                    <meta charset="utf-8" />
                    <meta name="viewport" content="width=device-width, initial-scale=1" />
                    <title>Smart Energy Saver</title>
                    <style>
                      :root {
                        color-scheme: dark;
                        color: #f5f7fb;
                        background: radial-gradient(circle at top, #1e3a8a 0%, #0f172a 55%, #04111f 100%);
                        font-family: Inter, system-ui, -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
                        line-height: 1.5;
                      }
                      * { box-sizing: border-box; }
                      body {
                        margin: 0;
                        min-height: 100vh;
                        padding: 1.5rem;
                      }
                      .shell {
                        max-width: 980px;
                        margin: 0 auto;
                        padding: 2rem;
                        background: rgba(15, 23, 42, 0.92);
                        border: 1px solid rgba(148, 163, 184, 0.18);
                        border-radius: 28px;
                        box-shadow: 0 24px 80px rgba(15, 23, 42, 0.45);
                      }
                      h1 {
                        margin: 0 0 0.5rem;
                        font-size: clamp(2rem, 3vw, 3rem);
                      }
                      p.lead {
                        margin: 0 0 1.75rem;
                        color: #cbd5e1;
                      }
                      .grid {
                        display: grid;
                        gap: 1rem;
                        grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
                      }
                      .card {
                        padding: 1.4rem;
                        border-radius: 22px;
                        background: rgba(255, 255, 255, 0.04);
                        border: 1px solid rgba(148, 163, 184, 0.12);
                      }
                      .card h2 {
                        margin: 0 0 0.75rem;
                        font-size: 1rem;
                        color: #a5b4fc;
                        text-transform: uppercase;
                        letter-spacing: 0.12em;
                      }
                      .status-value {
                        display: flex;
                        align-items: center;
                        gap: 0.75rem;
                        font-size: 2rem;
                        font-weight: 700;
                      }
                      .status-dot {
                        width: 14px;
                        height: 14px;
                        border-radius: 50%;
                        background: #34d399;
                        box-shadow: 0 0 0 6px rgba(52, 211, 153, 0.12);
                      }
                      .controls {
                        display: flex;
                        gap: 0.85rem;
                        flex-wrap: wrap;
                        margin-top: 0.8rem;
                      }
                      .button {
                        padding: 0.95rem 1.3rem;
                        border-radius: 999px;
                        border: none;
                        font-size: 0.95rem;
                        cursor: pointer;
                        font-weight: 700;
                        transition: transform 160ms ease, background 160ms ease, box-shadow 160ms ease;
                      }
                      .button:hover { transform: translateY(-1px); }
                      .button:active { transform: translateY(0); }
                      .button-primary {
                        background: linear-gradient(135deg, #818cf8 0%, #6366f1 100%);
                        color: white;
                        box-shadow: 0 18px 40px rgba(99, 102, 241, 0.18);
                      }
                      .button-secondary {
                        background: rgba(148, 163, 184, 0.16);
                        color: #e2e8f0;
                      }
                      pre {
                        margin: 0;
                        padding: 1rem;
                        background: rgba(15, 23, 42, 0.78);
                        border-radius: 18px;
                        color: #e2e8f0;
                        overflow-x: auto;
                        font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, 'Liberation Mono', 'Courier New', monospace;
                        line-height: 1.55;
                      }
                      .footer {
                        margin-top: 1.75rem;
                        color: #94a3b8;
                        font-size: 0.95rem;
                      }
                    </style>
                  </head>
                  <body>
                    <div class="shell">
                      <h1>Smart Energy Saver</h1>
                      <p class="lead">Automated room occupancy control with smart light reminders and energy-aware action.</p>

                      <div class="grid">
                        <section class="card">
                          <h2>Current State</h2>
                          <div class="status-value">
                            <span id="state">Loading...</span>
                            <span class="status-dot" id="state-dot"></span>
                          </div>
                          <p id="subtext">Waiting for sensor status...</p>
                        </section>

                        <section class="card">
                          <h2>Room Occupancy</h2>
                          <div class="status-value">
                            <span id="occupancy">Loading...</span>
                          </div>
                        </section>

                        <section class="card">
                          <h2>Controls</h2>
                          <div class="controls">
                            <button class="button button-primary" onclick="toggle(1)">💡 Turn ON</button>
                            <button class="button button-secondary" onclick="toggle(0)">⚡ Turn OFF</button>
                          </div>
                        </section>
                      </div>

                      <section class="card" style="margin-top: 1rem;">
                        <h2>Recent activity</h2>
                        <pre id="logs">Loading latest events...</pre>
                      </section>

                      <p class="footer">Status refreshes automatically every 3 seconds. The assistant speaks only when the room is empty and the light is turning off.</p>
                    </div>

                    <script>
                      async function fetchStatus(){
                        try {
                          const response = await fetch('/status');
                          const data = await response.json();
                          const onState = data.appliance_state === 1;
                          document.getElementById('state').innerText = onState ? 'ON' : 'OFF';
                          document.getElementById('state-dot').style.background = onState ? '#34d399' : '#f87171';
                          document.getElementById('subtext').innerText = onState ? 'Light is active in the room' : 'Light is currently off';
                          document.getElementById('occupancy').innerText = data.occupancy === 1 ? '👤 Present' : '🚫 Empty';
                          document.getElementById('logs').innerText = data.recent_logs.join('\n');
                        } catch (error) {
                          document.getElementById('state').innerText = 'Error';
                          document.getElementById('occupancy').innerText = 'Error';
                          document.getElementById('logs').innerText = 'Unable to load data.';
                        }
                      }

                      async function toggle(state) {
                        await fetch('/toggle', {
                          method: 'POST',
                          headers: {'Content-Type':'application/json'},
                          body: JSON.stringify({state})
                        });
                        setTimeout(fetchStatus, 500);
                      }

                      setInterval(fetchStatus, 3000);
                      fetchStatus();
                    </script>
                  </body>
                </html>
                """;
        sendText(exchange, 200, html, "text/html; charset=utf-8");
    }

    private static void handleStatus(HttpExchange exchange, AppState appState, StorageService storageService) throws IOException {
        String payload = String.format("{\"appliance_state\":%d,\"occupancy\":%d,\"recent_logs\":%s}",
                appState.isApplianceState() ? 1 : 0,
                appState.isOccupancy() ? 1 : 0,
                storageService.readRecentLogsJson(10));
        sendText(exchange, 200, payload, "application/json; charset=utf-8");
    }

    private static void handleToggle(HttpExchange exchange, AppState appState, StorageService storageService) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Pattern pattern = Pattern.compile("\\\"state\\\"\\s*:\\s*(\\d+)");
        Matcher matcher = pattern.matcher(body);
        boolean newState = true;
        if (matcher.find()) {
            newState = Integer.parseInt(matcher.group(1)) != 0;
        }

        appState.setApplianceState(newState);
        appState.clearPendingAutoOff();
        storageService.appendEvent("manual_toggle", "set_state=" + newState);
        String payload = String.format("{\"result\":\"ok\",\"state\":%d}", newState ? 1 : 0);
        sendText(exchange, 200, payload, "application/json; charset=utf-8");
    }

    private static void handleCameraFrame(HttpExchange exchange) throws IOException {
        byte[] body = "camera placeholder".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(body);
        }
    }

    private static void sendText(HttpExchange exchange, int status, String body, String contentType) throws IOException {
        byte[] data = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, data.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(data);
        }
    }

    static class AppState {
        private volatile boolean applianceState = true;
        private volatile boolean occupancy = false;
        private volatile boolean pendingAutoOff = false;
        private volatile long pendingAutoOffSince = 0L;

        public boolean isApplianceState() {
            return applianceState;
        }

        public void setApplianceState(boolean applianceState) {
            this.applianceState = applianceState;
        }

        public boolean isOccupancy() {
            return occupancy;
        }

        public void setOccupancy(boolean occupancy) {
            this.occupancy = occupancy;
        }

        public boolean isPendingAutoOff() {
            return pendingAutoOff;
        }

        public void markPendingAutoOff() {
            this.pendingAutoOff = true;
            this.pendingAutoOffSince = System.currentTimeMillis();
        }

        public void clearPendingAutoOff() {
            this.pendingAutoOff = false;
            this.pendingAutoOffSince = 0L;
        }

        public long getPendingAutoOffSince() {
            return pendingAutoOffSince;
        }
    }

    static class StorageService {
        private final Path dataDir;
        private final Path energyLogPath;
        private final Path eventLogPath;

        StorageService(String baseDir) {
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

        synchronized void appendEnergyLog(boolean occupancy, boolean applianceState, double measuredPower) {
            String line = String.format("%s|%s|%s|%.2f%n", Instant.now(), occupancy ? 1 : 0, applianceState ? 1 : 0, measuredPower);
            try {
                Files.writeString(energyLogPath, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                throw new RuntimeException("Unable to write energy log", e);
            }
        }

        synchronized void appendEvent(String type, String description) {
            String line = String.format("%s|%s|%s%n", Instant.now(), type, description);
            try {
                Files.writeString(eventLogPath, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                throw new RuntimeException("Unable to write event log", e);
            }
        }

        synchronized List<String> readRecentLogs(int limit) {
            try {
                if (!Files.exists(energyLogPath)) {
                    return new ArrayList<>();
                }
                List<String> lines = Files.readAllLines(energyLogPath, StandardCharsets.UTF_8);
                int start = Math.max(0, lines.size() - limit);
                return lines.subList(start, lines.size());
            } catch (IOException e) {
                throw new RuntimeException("Unable to read energy log", e);
            }
        }

        synchronized String readRecentLogsJson(int limit) {
            List<String> logs = readRecentLogs(limit);
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < logs.size(); i++) {
                if (i > 0) {
                    sb.append(",");
                }
                sb.append("\"").append(logs.get(i).replace("\"", "\\\"")).append("\"");
            }
            sb.append("]");
            return sb.toString();
        }
    }

    static class AutomationService {
        private final AppState appState;
        private final StorageService storageService;
        private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

        AutomationService(AppState appState, StorageService storageService) {
            this.appState = appState;
            this.storageService = storageService;
        }

        void start() {
            scheduler.scheduleAtFixedRate(this::runCycle, 0, DETECTION_INTERVAL_MS, TimeUnit.MILLISECONDS);
        }

        private void runCycle() {
            try {
                boolean occupancy = detectOccupancy();
                appState.setOccupancy(occupancy);

                if (occupancy) {
                    appState.clearPendingAutoOff();
                    if (!appState.isApplianceState()) {
                        appState.setApplianceState(true);
                        storageService.appendEvent("auto_on", "occupancy_detected");
                    }
                    storageService.appendEnergyLog(true, appState.isApplianceState(), simulatePower(true, appState.isApplianceState()));
                    return;
                }

                if (appState.isApplianceState()) {
                    if (!appState.isPendingAutoOff()) {
                        appState.markPendingAutoOff();
                        speak("No one is in the room. Please turn off the light.");
                    } else if (System.currentTimeMillis() - appState.getPendingAutoOffSince() >= AUTO_OFF_DELAY_MS) {
                        appState.setApplianceState(false);
                        appState.clearPendingAutoOff();
                        storageService.appendEvent("auto_off", "room_empty");
                        speak("No one is in the room. Turning off the light automatically.");
                    }
                }

                storageService.appendEnergyLog(false, appState.isApplianceState(), simulatePower(false, appState.isApplianceState()));
            } catch (Exception ex) {
                System.out.println("Automation error: " + ex.getMessage());
            }
        }

        private boolean detectOccupancy() {
            try {
                ProcessBuilder builder = new ProcessBuilder(detectPythonExecutable(), PROJECT_ROOT.resolve("occupancy_detector.py").toString());
                builder.directory(PROJECT_ROOT.toFile());
                builder.redirectErrorStream(true);
                Process process = builder.start();
                boolean finished = process.waitFor(8, TimeUnit.SECONDS);
                if (!finished) {
                    process.destroyForcibly();
                    return false;
                }

                String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                if (output.toLowerCase().contains("occupancy: true")) {
                    return true;
                }
                if (output.toLowerCase().contains("occupancy: false")) {
                    return false;
                }
            } catch (Exception ex) {
                System.out.println("Camera detection error: " + ex.getMessage());
            }
            return false;
        }

        private double simulatePower(boolean occupancy, boolean applianceState) {
            if (!applianceState) {
                return 3 + (Math.random() * 4);
            }
            if (occupancy) {
                return 50 + (Math.random() * 30);
            }
            return 40 + (Math.random() * 25);
        }

        private void speak(String text) {
            try {
                String pythonExe = detectPythonExecutable();
                String escapedText = text.replace("\\", "\\\\").replace("'", "\\'");
                ProcessBuilder builder = new ProcessBuilder(
                        pythonExe,
                        "-c",
                        "from voice_assistant import speak; speak('" + escapedText + "')"
                );
                builder.directory(PROJECT_ROOT.toFile());
                builder.redirectErrorStream(true);
                Process process = builder.start();
                process.waitFor(8, TimeUnit.SECONDS);
            } catch (Exception ex) {
                System.out.println("Voice error: " + ex.getMessage());
            }
        }

        private String detectPythonExecutable() {
            Path windowsPath = PROJECT_ROOT.resolve("venv").resolve("Scripts").resolve("python.exe");
            Path linuxPath = PROJECT_ROOT.resolve("venv").resolve("bin").resolve("python");
            if (Files.exists(windowsPath)) {
                return windowsPath.toString();
            }
            if (Files.exists(linuxPath)) {
                return linuxPath.toString();
            }
            return "python";
        }
    }
}
