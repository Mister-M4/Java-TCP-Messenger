package ru.coursework.messenger.server;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.coursework.messenger.common.FrameCodec;
import ru.coursework.messenger.common.Packet;
import ru.coursework.messenger.common.ProtocolException;

/** Одна TCP-сессия: читатель команд, ограниченная очередь и единственный писатель. */
public final class ClientSession implements Runnable, AutoCloseable {
    private static final Logger LOG = LogManager.getLogger(ClientSession.class);
    private final Socket socket;
    private final ChatServer server;
    private final BlockingQueue<Packet> outgoing = new ArrayBlockingQueue<>(128);
    private final AtomicBoolean closed = new AtomicBoolean();
    private volatile String login;
    private Thread writer;

    /** Связывает сокет с сервисами сервера без запуска фоновых потоков. */
    public ClientSession(Socket socket, ChatServer server) {
        this.socket = socket;
        this.server = server;
    }

    /** Запускает писатель и читает команды; ошибка затрагивает только эту сессию. */
    @Override
    public void run() {
        writer = new Thread(this::writeLoop, "client-writer");
        writer.start();
        try (var input = new DataInputStream(socket.getInputStream())) {
            while (!closed.get()) {
                process(FrameCodec.read(input));
            }
        } catch (ProtocolException exception) {
            LOG.warn("Malformed frame; closing connection");
        } catch (EOFException exception) {
            LOG.info("Client disconnected");
        } catch (IOException exception) {
            if (!closed.get()) { LOG.info("Client connection lost: {}", exception.getClass().getSimpleName()); }
        } catch (RuntimeException exception) {
            LOG.error("Internal session error: {}", exception.getClass().getSimpleName());
        } finally {
            close();
            server.remove(this);
        }
    }

    /** Превращает ожидаемые ошибки запроса и диска в безопасные ответы. */
    private void process(Packet packet) {
        try {
            dispatch(packet);
        } catch (RequestException exception) {
            send(Packet.of("ERROR", exception.code(), exception.getMessage()));
            LOG.info("Request rejected: {}", exception.code());
        } catch (IOException exception) {
            send(Packet.of("ERROR", "STORAGE_ERROR", "Не удалось сохранить данные. Повторите позже"));
            LOG.error("User storage operation failed: {}", exception.getClass().getSimpleName());
        }
    }

    /** Выбирает обработчик по команде, проверяя число полей до обращения к ним. */
    private void dispatch(Packet packet) throws RequestException, IOException {
        switch (packet.command()) {
            case "REGISTER", "LOGIN" -> authenticate(packet);
            case "LOBBIES" -> {
                requireFields(packet, 0);
                requireLogin();
                send(new Packet("LOBBIES", server.policy().available(login)));
            }
            case "JOIN" -> {
                requireFields(packet, 1);
                requireLogin();
                server.lobbies().join(this, packet.field(0));
            }
            case "SEND" -> {
                requireFields(packet, 2);
                requireLogin();
                server.lobbies().publish(this, packet.field(0), packet.field(1));
            }
            default -> throw new RequestException("UNKNOWN_COMMAND", "Неизвестная команда");
        }
    }

    /** Регистрирует или аутентифицирует пользователя; отправитель далее берётся из сессии. */
    private void authenticate(Packet packet) throws RequestException, IOException {
        requireFields(packet, 2);
        if (login != null) {
            throw new RequestException("ALREADY_AUTHENTICATED", "Вы уже вошли. Переподключитесь для смены пользователя");
        }
        String requestedLogin = packet.field(0);
        if (packet.command().equals("REGISTER")) {
            server.users().register(requestedLogin, packet.field(1));
            send(Packet.of("REGISTERED", "Регистрация завершена. Теперь нажмите Войти"));
        } else {
            if (!server.users().authenticate(requestedLogin, packet.field(1))) {
                throw new RequestException("AUTH_FAILED", "Неверный логин или пароль");
            }
            login = requestedLogin;
            send(Packet.of("AUTHENTICATED", login));
            send(new Packet("LOBBIES", server.policy().available(login)));
        }
    }

    /** Отклоняет команды защищённой части протокола до входа. */
    private void requireLogin() throws RequestException {
        if (login == null) { throw new RequestException("UNAUTHORIZED", "Сначала войдите в систему"); }
    }

    /** Отклоняет лишние поля, в том числе попытку передать подставное имя отправителя. */
    private void requireFields(Packet packet, int count) throws RequestException {
        if (packet.fields().size() != count) {
            throw new RequestException("BAD_FIELDS", "Неверное число полей команды");
        }
    }

    /** Ставит пакет в очередь без ожидания; переполнение закрывает медленного клиента. */
    public void send(Packet packet) {
        if (!closed.get() && !outgoing.offer(packet)) {
            LOG.warn("Slow client disconnected: outgoing queue full");
            close();
        }
    }

    /** Последовательно пишет пакеты в сокет, не удерживая блокировки сервиса лобби. */
    private void writeLoop() {
        try (var output = new DataOutputStream(socket.getOutputStream())) {
            while (!closed.get()) { FrameCodec.write(output, outgoing.take()); }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (IOException exception) {
            if (!closed.get()) { LOG.info("Client write failed: {}", exception.getClass().getSimpleName()); }
        } finally {
            close();
        }
    }

    /** Возвращает подтверждённый сервером логин либо null до входа. */
    public String login() { return login; }

    /** Идемпотентно закрывает сокет и останавливает писатель. */
    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            try { socket.close(); }
            catch (IOException exception) { LOG.warn("Socket close failed: {}", exception.getClass().getSimpleName()); }
            if (writer != null) { writer.interrupt(); }
            outgoing.clear();
        }
    }
}
