package ru.coursework.messenger.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

/** Неизменяемые правила доступа, загружаемые при запуске сервера. */
public final class LobbyPolicy {
    private final Map<String, Set<String>> permissions = new HashMap<>();

    /** Читает UTF-8 properties и отклоняет неизвестный формат вместо разрешения всем. */
    public LobbyPolicy(Path file) throws IOException {
        Properties source = new Properties();
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            source.load(reader);
        }
        if (source.isEmpty() || source.size() > 32) {
            throw new IOException("Нужно от 1 до 32 лобби");
        }
        for (String lobby : source.stringPropertyNames()) {
            String value = source.getProperty(lobby).trim();
            if (!lobby.matches("[a-zA-Z0-9_-]{1,24}")
                    || !value.matches("\\*|[a-zA-Z0-9_]{3,24}(\\s*,\\s*[a-zA-Z0-9_]{3,24})*")) {
                throw new IOException("Неверная настройка лобби");
            }
            permissions.put(lobby, Arrays.stream(value.split(","))
                    .map(String::trim).collect(Collectors.toUnmodifiableSet()));
        }
    }

    /** Разрешает только известное лобби и явно разрешённого авторизованного пользователя. */
    public boolean allows(String login, String lobby) {
        Set<String> allowed = permissions.get(lobby);
        return login != null && allowed != null && (allowed.contains("*") || allowed.contains(login));
    }

    /** Фильтрует доступные лобби через Stream API и возвращает стабильный порядок. */
    public List<String> available(String login) {
        return permissions.keySet().stream().filter(lobby -> allows(login, lobby)).sorted().toList();
    }
}
