package ru.coursework.messenger.server;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** TCP-сервер с ограничением в 64 одновременных соединения. */
public final class ChatServer implements AutoCloseable {
    private static final Logger LOG = LogManager.getLogger(ChatServer.class);
    private final UserStore users;
    private final LobbyPolicy policy;
    private final LobbyService lobbies;
    private final ServerSocket listener;
    private final Set<ClientSession> sessions = ConcurrentHashMap.newKeySet();
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(0, 64, 30,
            TimeUnit.SECONDS, new SynchronousQueue<>());

    /** Привязывает сервер к адресу; порт 0 допустим для изолированных тестов. */
    public ChatServer(String host, int port, UserStore users, LobbyPolicy policy) throws IOException {
        this.users = users;
        this.policy = policy;
        this.lobbies = new LobbyService(policy);
        listener = new ServerSocket();
        try { listener.bind(new InetSocketAddress(host, port)); }
        catch (IOException | RuntimeException exception) {
            listener.close();
            throw exception;
        }
    }

    /** Принимает подключения до закрытия сервера; перегрузка не останавливает приём. */
    public void serve() throws IOException {
        LOG.info("Server listening on {}", listener.getLocalSocketAddress());
        while (!listener.isClosed()) {
            try { acceptClient(listener.accept()); }
            catch (IOException exception) {
                if (!listener.isClosed()) { throw exception; }
            }
        }
    }

    /** Передаёт сокет рабочему потоку либо закрывает его при превышении лимита. */
    private void acceptClient(Socket socket) {
        try {
            socket.setTcpNoDelay(true);
            socket.setKeepAlive(true);
        } catch (IOException exception) {
            LOG.warn("Cannot configure accepted socket");
            try { socket.close(); }
            catch (IOException closeError) { LOG.warn("Cannot close rejected socket"); }
            return;
        }
        ClientSession session = new ClientSession(socket, this);
        sessions.add(session);
        try { workers.execute(session); }
        catch (RejectedExecutionException exception) {
            sessions.remove(session);
            session.close();
            LOG.warn("Connection rejected: server capacity reached");
        }
    }

    /** Удаляет завершённую сессию из обоих реестров. */
    public void remove(ClientSession session) {
        lobbies.leave(session);
        sessions.remove(session);
    }

    /** Возвращает фактический порт, в том числе после привязки к порту 0. */
    public int port() { return listener.getLocalPort(); }

    /** Возвращает общее хранилище пользователей. */
    public UserStore users() { return users; }

    /** Возвращает политику разрешений текущего запуска. */
    public LobbyPolicy policy() { return policy; }

    /** Возвращает сервис членства и доставки сообщений. */
    public LobbyService lobbies() { return lobbies; }

    /** Закрывает слушатель, все соединения и рабочие потоки. */
    @Override
    public void close() {
        try { listener.close(); }
        catch (IOException exception) { LOG.warn("Listener close failed", exception); }
        sessions.forEach(ClientSession::close);
        workers.shutdownNow();
        try {
            if (!workers.awaitTermination(5, TimeUnit.SECONDS)) { LOG.warn("Workers still stopping"); }
        } catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
    }
}
