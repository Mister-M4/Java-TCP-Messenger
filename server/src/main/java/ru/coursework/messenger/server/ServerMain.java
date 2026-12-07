package ru.coursework.messenger.server;

import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Консольная точка входа: host port dataDirectory lobbyFile. */
public final class ServerMain {
    static { System.setProperty("messenger.pid", Long.toString(ProcessHandle.current().pid())); }
    private static final Logger LOG = LogManager.getLogger(ServerMain.class);

    /** Запрещает создание экземпляров точки входа. */
    private ServerMain() { }

    /** Проверяет аргументы, блокирует каталог данных и запускает сервер до Ctrl+C. */
    public static void main(String[] args) {
        try {
            String host = args.length > 0 ? args[0] : "127.0.0.1";
            int port = args.length > 1 ? Integer.parseInt(args[1]) : 5555;
            Path data = Path.of(args.length > 2 ? args[2] : "data");
            Path policy = Path.of(args.length > 3 ? args[3] : "config/lobbies.properties");
            if (args.length > 4 || port < 1 || port > 65535) {
                throw new IllegalArgumentException("Usage: server [host] [port 1..65535] [dataDirectory] [lobbyFile]");
            }
            Files.createDirectories(data);
            try (var channel = FileChannel.open(data.resolve("server.lock"),
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 var lock = channel.tryLock()) {
                if (lock == null) { throw new IllegalStateException("Каталог данных уже используется"); }
                runServer(host, port, data, policy);
            }
        } catch (Exception exception) {
            LOG.error("Cannot start server: {}", exception.getMessage());
            System.exit(1);
        }
    }

    /** Создаёт сервисы и гарантирует закрытие ресурсов при штатном выходе и Ctrl+C. */
    private static void runServer(String host, int port, Path data, Path policy) throws Exception {
        try (ChatServer server = new ChatServer(host, port,
                new UserStore(data.resolve("users.properties")), new LobbyPolicy(policy))) {
            Thread shutdown = new Thread(server::close, "server-shutdown");
            Runtime.getRuntime().addShutdownHook(shutdown);
            try { server.serve(); }
            finally {
                try { Runtime.getRuntime().removeShutdownHook(shutdown); }
                catch (IllegalStateException exception) { LOG.debug("JVM shutdown already in progress"); }
            }
        }
    }
}
