package ru.coursework.messenger.server;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/** Синхронизированное хранилище пользователей для одного процесса сервера. */
public final class UserStore {
    private final Path file;
    private final Properties users = new Properties();
    private final PasswordHasher hasher = new PasswordHasher();

    /** Загружает базу и проверяет все записи, не перезаписывая повреждённые данные. */
    public UserStore(Path file) throws IOException {
        this.file = file.toAbsolutePath();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                users.load(reader);
                for (String login : users.stringPropertyNames()) {
                    if (!login.matches("[a-zA-Z0-9_]{3,24}")) {
                        throw new IllegalArgumentException("Повреждён логин");
                    }
                    hasher.validate(users.getProperty(login));
                }
            } catch (IllegalArgumentException exception) {
                throw new IOException("Повреждён файл пользователей", exception);
            }
        }
    }

    /** Регистрирует уникальный логин; обновляет память только после успешной записи файла. */
    public synchronized void register(String login, String password)
            throws IOException, RequestException {
        validateCredentials(login, password);
        if (users.containsKey(login)) {
            throw new RequestException("LOGIN_EXISTS", "Этот логин уже зарегистрирован");
        }
        Properties next = new Properties();
        next.putAll(users);
        next.setProperty(login, hasher.hash(password));
        save(next);
        users.putAll(next);
    }

    /** Проверяет логин и пароль без раскрытия причины неуспешного входа. */
    public synchronized boolean authenticate(String login, String password)
            throws RequestException {
        validateCredentials(login, password);
        String stored = users.getProperty(login);
        return stored != null && hasher.verify(password, stored);
    }

    /** Проверяет согласованные ограничения логина и пароля на сервере. */
    private void validateCredentials(String login, String password) throws RequestException {
        if (!login.matches("[a-zA-Z0-9_]{3,24}")) {
            throw new RequestException("BAD_LOGIN", "Логин: 3–24 латинские буквы, цифры или _");
        }
        if (password.length() < 8 || password.length() > 128 || password.isBlank()) {
            throw new RequestException("BAD_PASSWORD", "Пароль: от 8 до 128 символов, не только пробелы");
        }
    }

    /** Сохраняет снимок через временный файл и замену; при ошибке исходный файл сохраняется. */
    private void save(Properties snapshot) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "users-", ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                snapshot.store(writer, "PBKDF2WithHmacSHA256; iterations:salt:hash");
            }
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
