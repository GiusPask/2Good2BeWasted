package it.poliba.twogood2bewasted;

import it.poliba.twogood2bewasted.api.WebServer;
import it.poliba.twogood2bewasted.service.WorkflowOrchestrator;

import java.nio.file.Path;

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

        WorkflowOrchestrator orchestrator = new WorkflowOrchestrator(dataDir);
        orchestrator.seedDemoData();

        WebServer server = new WebServer(orchestrator, webDir, port);
        server.start();

        System.out.println("==========================================================");
        System.out.println("  2Good2BeWasted — Gruppo 64 (Server attivo)");
        System.out.println("  URL Web App:  http://localhost:" + port);
        System.out.println("  API Health:   http://localhost:" + port + "/api/health");
        System.out.println("  Data Dir:     " + dataDir);
        System.out.println("  Account demo: utente | operatore | admin | ricondizionatore | riciclatore (password123)");
        System.out.println("==========================================================");

        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        Thread.currentThread().join();
    }
}
