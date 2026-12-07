package ru.coursework.messenger.server;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import ru.coursework.messenger.common.Packet;

/** Сериализует смену лобби и рассылку, чтобы не смешивать события разных комнат. */
public final class LobbyService {

    private final LobbyPolicy policy;
    private final Map<ClientSession, String> membership = new HashMap<>();

    // Хранилище истории
    private final Map<String, List<Packet>> history = new HashMap<>();

    /** Принимает правила доступа текущего запуска сервера. */
    public LobbyService(LobbyPolicy policy) { this.policy = policy; }

    /** Проверяет права до смены лобби и ставит подтверждение в очередь раньше новых сообщений. */
    public synchronized void join(ClientSession session, String lobby) throws RequestException {
        requireAccess(session, lobby);
        membership.put(session, lobby);
        session.send(Packet.of("JOINED", lobby));

        // Отправка истории при входе
        List<Packet> lobbyHistory = history.getOrDefault(lobby, Collections.emptyList());
        for (Packet p : lobbyHistory) {
            session.send(p);
        }
    }

    /** Проверяет отправителя и получателей; сетевые записи выполняются вне блокировки. */
    public synchronized void publish(ClientSession sender, String lobby, String text)
            throws RequestException {
        requireAccess(sender, lobby);
        if (!lobby.equals(membership.get(sender))) {
            throw new RequestException("NOT_JOINED", "Сначала войдите в это лобби");
        }
        validateMessage(text);
        Packet event = Packet.of("MESSAGE", lobby, sender.login(), Instant.now().toString(), text);

        // Сохранение в историю
        List<Packet> lobbyHistory = history.computeIfAbsent(lobby, k -> new ArrayList<>());
        lobbyHistory.add(event);
        if (lobbyHistory.size() > 50) {
            lobbyHistory.remove(0);
        }

        for (Map.Entry<ClientSession, String> entry : membership.entrySet()) {
            ClientSession recipient = entry.getKey();
            if (lobby.equals(entry.getValue()) && policy.allows(recipient.login(), lobby)) {
                recipient.send(event);
            }
        }
    }

    /** Отклоняет пустой текст и текст длиннее 2000 кодовых единиц UTF-16. */
    private void validateMessage(String text) throws RequestException {
        if (text.isBlank() || text.length() > 2000) {
            throw new RequestException("BAD_MESSAGE", "Сообщение должно содержать от 1 до 2000 символов");
        }
    }

    /** Проверяет серверную политику для конкретного соединения и лобби. */
    private void requireAccess(ClientSession session, String lobby) throws RequestException {
        if (!policy.allows(session.login(), lobby)) {
            throw new RequestException("FORBIDDEN", "Нет доступа к этому лобби");
        }
    }

    /** Удаляет закрытое соединение из списка участников. */
    public synchronized void leave(ClientSession session) { membership.remove(session); }
}