package ru.coursework.messenger.client;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.stage.Stage;
import ru.coursework.messenger.server.*;

/** Исполняемый GUI-сценарий: контролы приложения и TCP-сокеты. */
public final class GuiSmoke {
    private static Stage alice, bob;
    private static MessengerApp aliceApp, bobApp;
    private static final Path OUTPUT = Path.of("docs/evidence/screenshots");

    public static void main(String[] args) throws Exception {
        System.setProperty("messenger.pid", Long.toString(ProcessHandle.current().pid()));
        Files.createDirectories(OUTPUT);
        Path data = Files.createTempDirectory("messenger-gui-");
        Path policy = data.resolve("lobbies.properties");
        // Добавил Secret, чтобы тест не падал, если вы захотите его проверить.
        // Но сами проверки alice/bob я не трогал.
        Files.writeString(policy, "general=*\nstudy=alice,bob\nSecret=ISec1,ISec2\n");

        ChatServer server = new ChatServer("127.0.0.1", 0, new UserStore(data.resolve("users.properties")),
                new LobbyPolicy(policy));
        ExecutorService runner = Executors.newSingleThreadExecutor();
        Future<?> serving = runner.submit(() -> { server.serve(); return null; });
        Platform.startup(() -> {});
        Platform.setImplicitExit(false);
        try {
            fx(() -> {
                aliceApp = new MessengerApp(); alice = new Stage(); aliceApp.start(alice);
                bobApp = new MessengerApp(); bob = new Stage(); bobApp.start(bob);
                return null;
            });
            connect(alice, server.port());
            credentials(alice, "alice", "DemoPass123");
            click(alice, "register"); await(() -> status(alice).contains("Регистрация завершена"));
            capture(alice, "01-registration.png");
            click(alice, "register"); await(() -> status(alice).contains("LOGIN_EXISTS"));
            capture(alice, "02-duplicate.png");
            credentials(alice, "alice", "WrongPass123");
            click(alice, "signIn"); await(() -> status(alice).contains("AUTH_FAILED"));
            capture(alice, "03-wrong-password.png");
            credentials(alice, "alice", "DemoPass123"); click(alice, "signIn");
            await(() -> status(alice).contains("Вы вошли как"));
            connect(bob, server.port()); credentials(bob, "bob", "DemoPass123");
            click(bob, "register"); await(() -> status(bob).contains("Регистрация завершена"));
            click(bob, "signIn"); await(() -> status(bob).contains("Вы вошли как"));
            join(alice, "study"); join(bob, "study");
            text(alice, "message", "Привет, Боб! Проверяем обмен по TCP."); click(alice, "send");
            await(() -> history(bob).contains("Привет, Боб!"));
            text(bob, "message", "Привет, Alice! Сообщение получено в лобби study."); click(bob, "send");
            await(() -> history(alice).contains("Сообщение получено"));
            capture(alice, "04-alice-chat.png"); capture(bob, "05-bob-chat.png");
            text(alice, "message", "   "); click(alice, "send");
            await(() -> status(alice).contains("от 1 до 2000")); capture(alice, "06-empty-message.png");
            join(bob, "general");
            text(alice, "message", "Это сообщение остаётся в study"); click(alice, "send");
            await(() -> history(alice).contains("остаётся в study"));
            Thread.sleep(400);
            if (history(bob).contains("остаётся в study")) { throw new AssertionError("Lobby leak"); }
            capture(bob, "07-isolated-room.png");
            server.close(); serving.get(5, TimeUnit.SECONDS);
            await(() -> status(alice).contains("соединение потеряно"));
            capture(alice, "08-disconnected.png");
            text(alice, "message", "");
            click(alice, "connect"); await(() -> status(alice).contains("соединение потеряно"));
            capture(alice, "09-unavailable.png");
            System.out.println("GUI_SMOKE_PASS: registration, duplicate, bad password, two clients, exchange, empty text, room isolation, disconnect, unavailable server");
        } finally {
            fx(() -> { aliceApp.stop(); bobApp.stop(); alice.close(); bob.close(); return null; });
            Platform.exit(); server.close(); runner.shutdownNow();
        }
    }

    private static <T> T fx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work); Platform.runLater(task);
        return task.get(10, TimeUnit.SECONDS);
    }
    private static void click(Stage stage, String id) throws Exception {
        fx(() -> { ((Button) stage.getScene().lookup("#" + id)).fire(); return null; });
    }
    private static void text(Stage stage, String id, String value) throws Exception {
        fx(() -> { ((TextInputControl) stage.getScene().lookup("#" + id)).setText(value); return null; });
    }
    private static void credentials(Stage stage, String name, String password) throws Exception {
        text(stage, "login", name); text(stage, "password", password);
    }
    private static void connect(Stage stage, int port) throws Exception {
        text(stage, "port", Integer.toString(port)); click(stage, "connect");
        await(() -> status(stage).contains("Подключено"));
    }
    @SuppressWarnings("unchecked")
    private static void join(Stage stage, String lobby) throws Exception {
        fx(() -> { ((ListView<String>) stage.getScene().lookup("#lobbies")).getSelectionModel().select(lobby); return null; });
        click(stage, "join"); await(() -> status(stage).equals("Вы вошли в лобби " + lobby));
    }
    private static String status(Stage stage) {
        try { return fx(() -> ((Label) stage.getScene().lookup("#status")).getText()); }
        catch (Exception exception) { throw new RuntimeException(exception); }
    }

    // ИСПРАВЛЕНО ПОД ListView<Label>
    private static String history(Stage stage) {
        try {
            return fx(() -> {
                ListView<?> listView = (ListView<?>) stage.getScene().lookup("#history");
                StringBuilder sb = new StringBuilder();
                for (Object item : listView.getItems()) {
                    if (item instanceof Label) {
                        sb.append(((Label) item).getText()).append("\n");
                    }
                }
                return sb.toString();
            });
        } catch (Exception exception) {
            throw new RuntimeException(exception);
        }
    }

    private static void await(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) { throw new AssertionError("GUI condition timed out"); }
            Thread.sleep(50);
        }
    }
    private static void capture(Stage stage, String name) throws Exception {
        BufferedImage image = fx(() -> {
            var snapshot = stage.getScene().snapshot(null);
            int width = (int) snapshot.getWidth(), height = (int) snapshot.getHeight();
            BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) { result.setRGB(x, y, snapshot.getPixelReader().getArgb(x, y)); }
            }
            return result;
        });
        ImageIO.write(image, "png", OUTPUT.resolve(name).toFile());
    }
}