package ru.coursework.messenger.server;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import ru.coursework.messenger.common.*;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(30)
class ServerIntegrationTest {
    @TempDir Path directory;
    ChatServer server;
    ExecutorService executor;
    Future<?> serverTask;

    @BeforeEach
    void start() throws Exception {
        Path policy = directory.resolve("lobbies.properties");
        Files.writeString(policy, "general=*\nstudy=alice,bob\n");
        server = new ChatServer("127.0.0.1", 0, new UserStore(directory.resolve("users.properties")),
                new LobbyPolicy(policy));
        executor = Executors.newSingleThreadExecutor();
        serverTask = executor.submit(() -> { server.serve(); return null; });
    }

    @AfterEach
    void stop() throws Exception {
        server.close();
        serverTask.get(5, TimeUnit.SECONDS);
        executor.shutdownNow();
    }

    @Test
    void deliversToTwoClientsAndIsolatesRooms() throws Exception {
        try (Peer alice = user("alice"); Peer bob = user("bob"); Peer guest = user("guest")) {
            alice.join("study"); bob.join("study"); guest.join("general");
            alice.send("SEND", "study", "Привет, Боб! 🌍");
            assertEquals("alice", alice.read().field(1));
            Packet delivered = bob.read();
            assertEquals("MESSAGE", delivered.command());
            assertEquals("Привет, Боб! 🌍", delivered.field(3));
            guest.assertSilent();
            bob.join("general");
            alice.send("SEND", "study", "Только Alice");
            assertEquals("MESSAGE", alice.read().command());
            bob.assertSilent();
        }
    }

    @Test
    void rejectsDirectUnauthorizedRequestsAndSpoofing() throws Exception {
        try (Peer peer = new Peer(server.port())) {
            peer.send("JOIN", "general"); peer.error("UNAUTHORIZED");
            peer.send("SEND", "general", "text"); peer.error("UNAUTHORIZED");
            peer.send("LOBBIES"); peer.error("UNAUTHORIZED");
        }
        try (Peer guest = user("guest")) {
            guest.send("JOIN", "study"); guest.error("FORBIDDEN");
            guest.send("SEND", "study", "attack"); guest.error("FORBIDDEN");
            guest.send("SEND", "general", "text"); guest.error("NOT_JOINED");
            guest.join("general");
            guest.send("SEND", "general", "text", "alice"); guest.error("BAD_FIELDS");
            guest.send("LOGIN", "alice", "Password123"); guest.error("ALREADY_AUTHENTICATED");
        }
    }

    @Test
    void handlesBadCommandsAndMessageBoundariesWithoutStoppingServer() throws Exception {
        try (Peer peer = user("alice")) {
            peer.join("general");
            peer.send("NO_SUCH_COMMAND"); peer.error("UNKNOWN_COMMAND");
            peer.send("JOIN"); peer.error("BAD_FIELDS");
            peer.send("SEND", "general", " \t"); peer.error("BAD_MESSAGE");
            peer.send("SEND", "general", "x".repeat(2001)); peer.error("BAD_MESSAGE");
            peer.send("SEND", "general", "x".repeat(2000));
            assertEquals(2000, peer.read().field(3).length());
            peer.send("JOIN", "missing"); peer.error("FORBIDDEN");
            peer.send("SEND", "general", "still here");
            assertEquals("still here", peer.read().field(3));
        }
    }

    @Test
    void duplicateRegistrationAndBadPasswordReturnErrors() throws Exception {
        try (Peer first = user("alice"); Peer second = new Peer(server.port())) {
            second.send("REGISTER", "alice", "Password123"); second.error("LOGIN_EXISTS");
            second.send("LOGIN", "alice", "BadPassword123"); second.error("AUTH_FAILED");
            second.send("LOGIN", "alice", "Password123");
            assertEquals("AUTHENTICATED", second.read().command());
            assertEquals("LOBBIES", second.read().command());
        }
    }

    @Test
    void malformedFrameDisconnectsOnlyOffendingClient() throws Exception {
        try (Peer bad = new Peer(server.port())) {
            bad.output.writeInt(Integer.MAX_VALUE); bad.output.flush();
            assertThrows(EOFException.class, bad::read);
        }
        try (Peer good = user("alice")) {
            good.join("general");
            good.send("SEND", "general", "server alive");
            assertEquals("server alive", good.read().field(3));
        }
    }

    private Peer user(String login) throws Exception {
        Peer peer = new Peer(server.port());
        peer.send("REGISTER", login, "Password123");
        assertEquals("REGISTERED", peer.read().command());
        peer.send("LOGIN", login, "Password123");
        assertEquals("AUTHENTICATED", peer.read().command());
        assertEquals("LOBBIES", peer.read().command());
        return peer;
    }

    static final class Peer implements AutoCloseable {
        final Socket socket;
        final DataInputStream input;
        final DataOutputStream output;
        Peer(int port) throws Exception {
            socket = new Socket("127.0.0.1", port);
            socket.setSoTimeout(5000);
            input = new DataInputStream(socket.getInputStream());
            output = new DataOutputStream(socket.getOutputStream());
        }
        void send(String command, String... fields) throws Exception { FrameCodec.write(output, Packet.of(command, fields)); }
        Packet read() throws Exception { return FrameCodec.read(input); }
        void join(String lobby) throws Exception { send("JOIN", lobby); assertEquals("JOINED", read().command()); }
        void error(String code) throws Exception {
            Packet packet = read(); assertEquals("ERROR", packet.command()); assertEquals(code, packet.field(0));
        }
        void assertSilent() throws Exception {
            socket.setSoTimeout(350);
            assertThrows(SocketTimeoutException.class, this::read);
            socket.setSoTimeout(5000);
        }
        @Override public void close() throws IOException { socket.close(); }
    }
}
