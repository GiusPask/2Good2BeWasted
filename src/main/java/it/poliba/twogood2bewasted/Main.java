package it.poliba.twogood2bewasted;

import it.poliba.twogood2bewasted.api.WebServer;
import it.poliba.twogood2bewasted.service.WorkflowOrchestrator;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Entry point dell'applicazione 2Good2BeWasted (Gruppo 64).
 */
public class Main {
    public static void main(String[] args) throws Exception {
        int port = 8080;
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            port = Integer.parseInt(envPort.trim());
        }
        if (args.length >= 1) {
            port = Integer.parseInt(args[0]);
        }
        Path projectRoot = Path.of("").toAbsolutePath();
        Path dataDir = projectRoot.resolve("data");
        Path webDir = projectRoot.resolve("web");
        Path pidFile = dataDir.resolve(".server.pid");

        stopPreviousInstance(pidFile);

        WorkflowOrchestrator orchestrator = new WorkflowOrchestrator(dataDir);
        orchestrator.seedDemoData();

        WebServer server = new WebServer(orchestrator, webDir, port);
        server.start();

        long myPid = ProcessHandle.current().pid();
        writePidFile(pidFile, myPid);

        System.out.println("==========================================================");
        System.out.println("  2Good2BeWasted — Gruppo 64 (Server attivo)");
        System.out.println("  URL Web App:  http://localhost:" + port);
        System.out.println("  API Health:   http://localhost:" + port + "/api/health");
        System.out.println("  Data Dir:     " + dataDir);
        System.out.println("  PID Server:   " + myPid);
        System.out.println("  Account demo: utente | operatore | admin | ricondizionatore | riciclatore (password123)");
        System.out.println("==========================================================");

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop();
            deletePidFileIfOwner(pidFile, myPid);
        }));
        Thread.currentThread().join();
    }

    private static void stopPreviousInstance(Path pidFile) {
        if (!Files.exists(pidFile)) {
            return;
        }
        long oldPid;
        try {
            String raw = Files.readString(pidFile, StandardCharsets.UTF_8).trim();
            if (raw.isEmpty()) {
                return;
            }
            oldPid = Long.parseLong(raw);
        } catch (Exception e) {
            return;
        }

        if (oldPid == ProcessHandle.current().pid()) {
            return;
        }

        Optional<ProcessHandle> opt = ProcessHandle.of(oldPid);
        if (opt.isEmpty()) {
            return;
        }
        ProcessHandle ph = opt.get();
        if (!ph.isAlive()) {
            return;
        }

        // Verifica che il PID appartenga ancora a un processo Java prima di terminarlo
        Optional<String> cmd = ph.info().command();
        if (cmd.isPresent() && !cmd.get().toLowerCase().contains("java")) {
            return;
        }

        System.out.println("Istanza precedente rilevata (PID " + oldPid + "): arresto automatico...");
        try {
            ph.destroy();
            try {
                ph.onExit().get(2, TimeUnit.SECONDS);
            } catch (Exception ignored) {
                if (ph.isAlive()) {
                    ph.destroyForcibly();
                    ph.onExit().get(1, TimeUnit.SECONDS);
                }
            }
            Thread.sleep(200);
        } catch (Exception ignored) {
            // Se il processo e' gia' terminato o non terminabile, procede comunque con l'avvio
        }
    }

    private static void writePidFile(Path pidFile, long pid) {
        try {
            if (pidFile.getParent() != null) {
                Files.createDirectories(pidFile.getParent());
            }
            Files.writeString(pidFile, Long.toString(pid), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private static void deletePidFileIfOwner(Path pidFile, long myPid) {
        try {
            if (!Files.exists(pidFile)) {
                return;
            }
            String raw = Files.readString(pidFile, StandardCharsets.UTF_8).trim();
            if (Long.toString(myPid).equals(raw)) {
                Files.deleteIfExists(pidFile);
            }
        } catch (Exception ignored) {
        }
    }
}
