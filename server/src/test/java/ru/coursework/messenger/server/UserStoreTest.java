package ru.coursework.messenger.server;

import java.io.IOException;
import java.nio.file.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class UserStoreTest {
    @TempDir Path directory;

    @Test
    void registrationSurvivesRestartAndWrongPasswordFails() throws Exception {
        Path file = directory.resolve("users.properties");
        UserStore first = new UserStore(file);
        first.register("alice", "Password123");
        UserStore restarted = new UserStore(file);
        assertTrue(restarted.authenticate("alice", "Password123"));
        assertFalse(restarted.authenticate("alice", "WrongPass123"));
        assertFalse(restarted.authenticate("missing", "Password123"));
        assertFalse(Files.readString(file).contains("Password123"));
        assertEquals("LOGIN_EXISTS", assertThrows(RequestException.class,
                () -> restarted.register("alice", "Another123")).code());
    }

    @Test
    void saltsDifferAndBothHashesVerify() {
        PasswordHasher hasher = new PasswordHasher();
        String first = hasher.hash("Password123"), second = hasher.hash("Password123");
        assertNotEquals(first, second);
        assertTrue(hasher.verify("Password123", first));
        assertTrue(hasher.verify("Password123", second));
        assertFalse(hasher.verify("WrongPassword", first));
    }

    @Test
    void corruptedDatabaseIsNotSilentlyReplaced() throws Exception {
        Path file = directory.resolve("users.properties");
        Files.writeString(file, "alice=broken");
        assertThrows(IOException.class, () -> new UserStore(file));
        assertEquals("alice=broken", Files.readString(file));
    }

    @Test
    void failedSaveDoesNotRegisterInMemory() throws Exception {
        Path file = directory.resolve("users.properties");
        UserStore store = new UserStore(file);
        Files.createDirectory(file);
        Files.writeString(file.resolve("obstacle"), "test");
        assertThrows(IOException.class, () -> store.register("alice", "Password123"));
        assertFalse(store.authenticate("alice", "Password123"));
    }

    @Test
    void validatesLoginAndPasswordBoundaries() throws Exception {
        UserStore store = new UserStore(directory.resolve("users.properties"));
        assertThrows(RequestException.class, () -> store.register("a", "Password123"));
        assertThrows(RequestException.class, () -> store.register("../alice", "Password123"));
        assertThrows(RequestException.class, () -> store.register("alice", "1234567"));
        assertThrows(RequestException.class, () -> store.register("alice", " ".repeat(8)));
        assertThrows(RequestException.class, () -> store.register("alice", "x".repeat(129)));
    }

    @Test
    void simultaneousRegistrationHasExactlyOneWinner() throws Exception {
        UserStore store = new UserStore(directory.resolve("users.properties"));
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Callable<Boolean> attempt = () -> {
                try { store.register("alice", "Password123"); return true; }
                catch (RequestException exception) { return false; }
            };
            var a = pool.submit(attempt); var b = pool.submit(attempt);
            assertNotEquals(a.get(), b.get());
        }
    }
}
