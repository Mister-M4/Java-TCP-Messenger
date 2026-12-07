package ru.coursework.messenger.client;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import ru.coursework.messenger.common.Packet;

/** Минимальный интерфейс мессенджера; состояние изменяется только в JavaFX Application Thread. */
public final class MessengerApp extends Application {
    private final TextField host = new TextField("127.0.0.1");
    private final TextField port = new TextField("5555");
    private final TextField login = new TextField();
    private final PasswordField password = new PasswordField();
    private final TextField message = new TextField();

    // Меняем TextArea на ListView<Label> для цветных сообщений. *_*
    private final ListView<Label> history = new ListView<>();

    private final ListView<String> lobbies = new ListView<>();
    private final Label status = new Label("Нет подключения");
    private final Label roomTitle = new Label("Выберите лобби после входа");
    private final Button connect = new Button("Подключиться");
    private final Button disconnect = new Button("Отключиться");
    private final Button register = new Button("Регистрация");
    private final Button signIn = new Button("Войти");
    private final Button join = new Button("Войти в лобби");
    private final Button send = new Button("Отправить");
    private NetworkClient network;
    private long generation;
    private boolean connected;
    private boolean authenticated;
    private boolean pending;
    private String currentLobby;

    /** Создаёт Application; элементы JavaFX инициализируются при запуске платформы. */
    public MessengerApp() { }

    /** Собирает окно и связывает действия пользователя с сетевыми командами. */
    @Override
    public void start(Stage stage) {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(18));
        root.setTop(connectionPane());
        root.setLeft(lobbyPane());
        root.setCenter(chatPane());
        status.setId("status");
        status.setWrapText(true);
        status.setMinHeight(48);
        root.setBottom(status);

        // Цвет фона
        root.setStyle("-fx-font-family: 'Segoe UI'; -fx-font-size: 14px; -fx-background-color: #2b2b2b;");

        // Цвет надписей
        status.setStyle("-fx-text-fill: white;");
        roomTitle.setStyle("-fx-text-fill: white;");

        // Цвет кнопки (фиолетовый фон, белый текст)
        String btnStyle = "-fx-background-color: #9370DB; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand;";
        connect.setStyle(btnStyle);
        disconnect.setStyle(btnStyle);
        register.setStyle(btnStyle);
        signIn.setStyle(btnStyle);
        join.setStyle(btnStyle);
        send.setStyle(btnStyle);

        // Цвет списка лобби (темный фон, белый текст)
        lobbies.setStyle("-fx-control-inner-background: #1e1e1e; -fx-text-fill: white;");

        connect.setOnAction(event -> connect());
        disconnect.setOnAction(event -> disconnect());
        register.setOnAction(event -> authenticate("REGISTER"));
        signIn.setOnAction(event -> authenticate("LOGIN"));
        join.setOnAction(event -> join());
        send.setOnAction(event -> sendMessage());
        message.setOnAction(event -> sendMessage());
        updateControls();
        stage.setTitle("Учебный TCP-мессенджер");
        stage.setScene(new Scene(root, 960, 650));
        stage.setMinWidth(850);
        stage.setMinHeight(560);

        // Текст всех меток в окне белым
        root.lookupAll(".label").forEach(node -> node.setStyle("-fx-text-fill: white;"));

        stage.show();
    }

    /** Создаёт поля адреса и учётных данных с понятными подписями. */
    private VBox connectionPane() {
        host.setId("host"); port.setId("port"); login.setId("login"); password.setId("password");
        connect.setId("connect"); register.setId("register"); signIn.setId("signIn");
        disconnect.setId("disconnect");
        host.setPrefColumnCount(13); port.setPrefColumnCount(5);
        login.setPromptText("alice"); password.setPromptText("Не менее 8 символов");

        GridPane grid = new GridPane(10, 10);
        Label lblServer = new Label("Сервер"); lblServer.setStyle("-fx-text-fill: white;");
        Label lblPort = new Label("Порт"); lblPort.setStyle("-fx-text-fill: white;");
        Label lblLogin = new Label("Логин"); lblLogin.setStyle("-fx-text-fill: white;");
        Label lblPass = new Label("Пароль"); lblPass.setStyle("-fx-text-fill: white;");

        grid.addRow(0, lblServer, host, lblPort, port, connect, disconnect);
        grid.addRow(1, lblLogin, login, lblPass, password, register, signIn);

        Label title = new Label("Клиент-серверный мессенджер");
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: white;");

        VBox box = new VBox(14, title, grid);
        box.setPadding(new Insets(0, 0, 20, 0));
        return box;
    }

    /** Создаёт список только тех лобби, которые сообщил сервер. */
    private VBox lobbyPane() {
        lobbies.setId("lobbies"); join.setId("join");
        lobbies.setPrefWidth(170);
        VBox.setVgrow(lobbies, Priority.ALWAYS);
        VBox box = new VBox(10, new Label("Доступные лобби"), lobbies, join);
        box.setPadding(new Insets(0, 16, 0, 0));
        box.setPrefWidth(200);
        return box;
    }

    /** Создаёт область истории и поле нового сообщения. */
    private VBox chatPane() {
        history.setId("history"); message.setId("message"); send.setId("send");

        // Настройка ListView для отображения цветных сообщений
        history.setStyle("-fx-control-inner-background: #1e1e1e; -fx-background-color: #1e1e1e;");
        history.setCellFactory(lv -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(Label item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setGraphic(item);
                }
            }
        });

        message.setPromptText("Сообщение до 2000 символов");
        HBox.setHgrow(message, Priority.ALWAYS);
        VBox.setVgrow(history, Priority.ALWAYS);
        return new VBox(10, roomTitle, history, new HBox(10, message, send));
    }

    /** Проверяет адрес и запускает отдельное сетевое подключение. */
    private void connect() {
        int serverPort;
        try {
            serverPort = Integer.parseInt(port.getText());
            if (serverPort < 1 || serverPort > 65535 || host.getText().isBlank()) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException exception) {
            status.setText("Укажите адрес сервера и порт от 1 до 65535");
            return;
        }
        long token = ++generation;
        pending = true;
        status.setText("Подключение…");
        updateControls();
        network = new NetworkClient(packet -> ui(token, () -> receive(packet)),
                reason -> ui(token, () -> connectionEnded(reason)));
        network.connect(host.getText().trim(), serverPort,
                () -> ui(token, () -> connectionReady()));
    }

    /** Отбрасывает запоздалые события старого соединения и переключается в поток JavaFX. */
    private void ui(long token, Runnable action) {
        Platform.runLater(() -> { if (token == generation) { action.run(); } });
    }

    /** Отображает успешное TCP-подключение до входа пользователя. */
    private void connectionReady() {
        connected = true; pending = false;
        status.setText("Подключено. Зарегистрируйтесь или войдите");
        updateControls();
    }

    /** Отправляет регистрационные данные; сервер выполняет окончательную проверку. */
    private void authenticate(String command) {
        if (connected && !pending) {
            pending = true;
            transmit(Packet.of(command, login.getText().trim(), password.getText()));
            updateControls();
        }
    }

    /** Запрашивает смену лобби и ждёт подтверждения перед очисткой истории. */
    private void join() {
        String selected = lobbies.getSelectionModel().getSelectedItem();
        if (selected == null) { status.setText("Выберите лобби из списка"); return; }
        pending = true;
        transmit(Packet.of("JOIN", selected));
        updateControls();
    }

    /** Проверяет размер сообщения для удобства; сервер независимо повторяет проверку. */
    private void sendMessage() {
        if (currentLobby == null || pending) { return; }
        String text = message.getText();
        if (text.isBlank() || text.length() > 2000) {
            status.setText("Сообщение должно содержать от 1 до 2000 символов");
            return;
        }
        if (transmit(Packet.of("SEND", currentLobby, text))) { message.clear(); }
    }

    /** Добавляет команду в очередь или сообщает об отсутствии соединения/свободного места. */
    private boolean transmit(Packet packet) {
        if (network == null || !network.send(packet)) {
            pending = false;
            status.setText("Не удалось отправить запрос. Проверьте подключение");
            updateControls();
            return false;
        }
        return true;
    }

    /** Обрабатывает ответы сервера и обновляет элементы интерфейса. */
    private void receive(Packet packet) {
        switch (packet.command()) {
            case "REGISTERED" -> { pending = false; status.setText(packet.field(0)); }
            case "AUTHENTICATED" -> {
                authenticated = true; pending = false; password.clear();
                status.setText("Вы вошли как " + packet.field(0));
            }
            case "LOBBIES" -> lobbies.getItems().setAll(packet.fields());
            case "JOINED" -> {
                currentLobby = packet.field(0); pending = false;
                history.getItems().clear(); // Очистка ListView
                roomTitle.setText("Лобби: " + currentLobby);
                status.setText("Вы вошли в лобби " + currentLobby);
            }
            case "MESSAGE" -> appendMessage(packet);
            case "ERROR" -> { pending = false; status.setText(packet.field(0) + ": " + packet.field(1)); }
            default -> status.setText("Получен неизвестный ответ сервера");
        }
        updateControls();
    }

    /** Генерирует уникальный цвет на основе логина */
    private String getUserColor(String login) {
        // 1. Берем хэш от логина
        int hash = login.hashCode();

        // 2. Перемешиваем биты (алгоритм смешивания, чтобы похожие строки/логины давали разные числа)
        hash = hash ^ (hash >>> 16);
        hash = hash * 0x85ebca6b;
        hash = hash ^ (hash >>> 13);
        hash = hash * 0xc2b2ae35;
        hash = hash ^ (hash >>> 16);

        // 3. Теперь генерируем яркие цвета (красный, зеленый, синий от 100 до 255)
        int r = 100 + (Math.abs(hash) % 156);
        int g = 100 + (Math.abs(hash / 256) % 156);
        int b = 100 + (Math.abs(hash / 65536) % 156);

        return String.format("#%02X%02X%02X", r, g, b);
    }

    /** Показывает доставленное сообщение только для текущего лобби. */
    private void appendMessage(Packet packet) {
        if (packet.field(0).equals(currentLobby)) {
            // Ограничиваем историю последними 200 сообщениями
            if (history.getItems().size() > 200) {
                history.getItems().remove(0);
            }

            String time = packet.field(2).substring(0, 19).replace('T', ' ');
            String sender = packet.field(1);
            String text = packet.field(3);

            Label msgLabel = new Label(time + "  " + sender + ":\n" + text);
            msgLabel.setStyle("-fx-text-fill: " + getUserColor(sender) + "; -fx-font-family: 'Consolas'; -fx-font-size: 14px;");

            history.getItems().add(msgLabel);
            history.scrollTo(history.getItems().size() - 1);
        }
    }

    /** Возвращает интерфейс в исходное состояние после разрыва связи. */
    private void connectionEnded(String reason) {
        connected = false; authenticated = false; pending = false; currentLobby = null;
        network = null; password.clear(); lobbies.getItems().clear();
        roomTitle.setText("Выберите лобби после входа");
        status.setText(reason);
        updateControls();
    }

    /** Закрывает подключение и игнорирует его последующие callbacks. */
    private void disconnect() {
        generation++;
        if (network != null) { network.close(); }
        connectionEnded("Отключено пользователем");
    }

    /** Включает только действия, допустимые в текущем состоянии интерфейса. */
    private void updateControls() {
        connect.setDisable(connected || pending);
        disconnect.setDisable(!connected && !pending);
        register.setDisable(!connected || authenticated || pending);
        signIn.setDisable(!connected || authenticated || pending);
        login.setDisable(authenticated || pending); password.setDisable(authenticated || pending);
        host.setDisable(connected || pending); port.setDisable(connected || pending);
        join.setDisable(!authenticated || pending); lobbies.setDisable(!authenticated || pending);
        send.setDisable(currentLobby == null || pending); message.setDisable(currentLobby == null || pending);
    }

    /** Освобождает сетевые ресурсы при закрытии последнего окна. */
    @Override
    public void stop() { if (network != null) { network.close(); } }
}