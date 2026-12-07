package ru.coursework.messenger.client;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.coursework.messenger.common.FrameCodec;
import ru.coursework.messenger.common.Packet;

/** Одно подключение клиента; callbacks вызываются в сетевых потоках. */
public final class NetworkClient implements AutoCloseable {
    private static final Logger LOG = LogManager.getLogger(NetworkClient.class);
    private final Socket socket = new Socket();
    private final BlockingQueue<Packet> outgoing = new ArrayBlockingQueue<>(64);
    private final AtomicBoolean closed = new AtomicBoolean();
    private final Consumer<Packet> onPacket;
    private final Consumer<String> onDisconnected;
    private volatile Thread writer;

    /** Сохраняет обработчики входящих пакетов и завершения подключения. */
    public NetworkClient(Consumer<Packet> onPacket, Consumer<String> onDisconnected) {
        this.onPacket = onPacket;
        this.onDisconnected = onDisconnected;
    }

    /** Запускает соединение и чтение вне потока JavaFX с таймаутом подключения 4 секунды. */
    public void connect(String host, int port, Runnable onConnected) {
        Thread reader = new Thread(() -> readLoop(host, port, onConnected), "network-reader");
        reader.setDaemon(true);
        reader.start();
    }

    /** Подключается, запускает писатель и читает кадры до закрытия сокета. */
    private void readLoop(String host, int port, Runnable onConnected) {
        String reason = "Соединение закрыто";
        try {
            socket.connect(new InetSocketAddress(host, port), 4000);
            socket.setTcpNoDelay(true);
            writer = new Thread(this::writeLoop, "network-writer");
            writer.setDaemon(true);
            writer.start();
            onConnected.run();
            try (var input = new DataInputStream(socket.getInputStream())) {
                while (!closed.get()) { onPacket.accept(FrameCodec.read(input)); }
            }
        } catch (IOException | RuntimeException exception) {
            reason = "Сервер недоступен или соединение потеряно. Проверьте адрес и порт";
            if (!closed.get()) { LOG.info("Connection ended: {}", exception.getClass().getSimpleName()); }
        } finally {
            close();
            onDisconnected.accept(reason);
        }
    }

    /** Добавляет пакет в ограниченную очередь без блокировки графического интерфейса. */
    public boolean send(Packet packet) { return !closed.get() && outgoing.offer(packet); }

    /** Единолично записывает кадры, сохраняя порядок команд пользователя. */
    private void writeLoop() {
        try (var output = new DataOutputStream(socket.getOutputStream())) {
            while (!closed.get()) { FrameCodec.write(output, outgoing.take()); }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (IOException exception) {
            if (!closed.get()) { LOG.info("Write failed: {}", exception.getClass().getSimpleName()); }
        } finally { close(); }
    }

    /** Закрывает сокет и очередь; блокирующее чтение завершается исключением. */
    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            try { socket.close(); }
            catch (IOException exception) { LOG.warn("Close failed: {}", exception.getClass().getSimpleName()); }
            Thread activeWriter = writer;
            if (activeWriter != null) { activeWriter.interrupt(); }
            outgoing.clear();
        }
    }
}
