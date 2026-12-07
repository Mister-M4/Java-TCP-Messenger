package ru.coursework.messenger.server;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LobbyPolicyTest {
    @TempDir Path directory;

    @Test
    void defaultsToDenyAndFiltersAllowedRooms() throws Exception {
        Path file = directory.resolve("lobbies.properties");
        Files.writeString(file, "general=*\nstudy=alice,bob\n");
        LobbyPolicy policy = new LobbyPolicy(file);
        assertEquals(List.of("general", "study"), policy.available("alice"));
        assertEquals(List.of("general"), policy.available("guest"));
        assertFalse(policy.allows("guest", "study"));
        assertFalse(policy.allows("alice", "missing"));
        assertFalse(policy.allows(null, "general"));
    }

    @Test
    void missingOrMalformedPolicyFailsClosed() throws Exception {
        Path file = directory.resolve("lobbies.properties");
        assertThrows(IOException.class, () -> new LobbyPolicy(file));
        Files.writeString(file, "general=*,alice");
        assertThrows(IOException.class, () -> new LobbyPolicy(file));
        Files.writeString(file, "");
        assertThrows(IOException.class, () -> new LobbyPolicy(file));
    }
}
