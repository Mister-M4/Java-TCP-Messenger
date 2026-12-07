# Источники и происхождение компонентов

## Сравнение четырёх проектов

### DomHeal JavaFX-Chat

Репозиторий: https://github.com/DomHeal/JavaFX-Chat

Проверенный commit: `43afdec30d4e83b1f3c6ab6904e5770d38efc888`.

Проверенные файлы: [pom.xml](https://github.com/DomHeal/JavaFX-Chat/blob/43afdec30d4e83b1f3c6ab6904e5770d38efc888/pom.xml), [Server.java](https://github.com/DomHeal/JavaFX-Chat/blob/43afdec30d4e83b1f3c6ab6904e5770d38efc888/server/src/main/java/com/server/Server.java), [client/pom.xml](https://github.com/DomHeal/JavaFX-Chat/blob/43afdec30d4e83b1f3c6ab6904e5770d38efc888/client/pom.xml), [LICENSE.txt](https://github.com/DomHeal/JavaFX-Chat/blob/43afdec30d4e83b1f3c6ab6904e5770d38efc888/LICENSE.txt).

Java source/target 1.8, JavaFX/FXML, Maven; Kryonet и внешние элементы интерфейса присутствуют среди зависимостей клиента. Основной сервер использует ServerSocket, обработчик соединения, ObjectInputStream/ObjectOutputStream. Есть несколько клиентов, имена, статусы и дополнительные голосовые возможности. Использована только общая идея «одно соединение — обработчик», конкретный код не заимствован.

### Laity000 ChatRoom-JavaFX

Репозиторий: https://github.com/Laity000/ChatRoom-JavaFX

Commit: `898e5ee6f281d830bc9e3136a7e58716210de881`.

Проверенные файлы: [ChatClient/pom.xml](https://github.com/Laity000/ChatRoom-JavaFX/blob/898e5ee6f281d830bc9e3136a7e58716210de881/ChatClient/pom.xml), [TCP Server.java](https://github.com/Laity000/ChatRoom-JavaFX/blob/898e5ee6f281d830bc9e3136a7e58716210de881/ChatServer-TXP/src/main/java/com/chatroom/chatserver/Server.java), [LICENSE](https://github.com/Laity000/ChatRoom-JavaFX/blob/898e5ee6f281d830bc9e3136a7e58716210de881/LICENSE).

Java 8, JavaFX, Maven, Gson 2.2.4, SLF4J; у клиента также есть Java-WebSocket. Java-сервер реализует TCP с JSON-строками, альтернативный сервер использует PHP Workerman/WebSocket. Есть общий и личный чат, список пользователей, emoji. Корневая лицензия Apache-2.0; вложенные сторонние части имеют собственные лицензии. Для целой адаптации пришлось бы убрать WebSocket, PHP, личный чат, emoji и переписать авторизацию/рассылку. В текущем проекте использована идея явного протокола; JSON заменён собственным простым UTF-8/Base64 форматом с длиной.

### ensarshterbani threadium

Репозиторий: https://github.com/ensarshterbani/threadium

Commit: `e88f0830435d353c48fffda04e3f20f1cf7dd6cb`.

Проверены [pom.xml](https://github.com/ensarshterbani/threadium/blob/e88f0830435d353c48fffda04e3f20f1cf7dd6cb/pom.xml), [UserManager.java](https://github.com/ensarshterbani/threadium/blob/e88f0830435d353c48fffda04e3f20f1cf7dd6cb/src/main/java/com/threadium/chat/server/UserManager.java), [ClientHandler.java](https://github.com/ensarshterbani/threadium/blob/e88f0830435d353c48fffda04e3f20f1cf7dd6cb/src/main/java/com/threadium/chat/server/ClientHandler.java).

Java 17, JavaFX 17.0.6, Maven. Регистрация, вход, создание/вход в комнаты, история и сохранение пользователей. Наиболее близкий кандидат по функциям. Однако UserManager сохраняет Map логинов и исходных паролей посредством Java-сериализации, а ClientHandler пересылает объект сообщения, полученный от клиента. Нужны хеширование, серверное авторство и политика разрешённых лобби; также замена формата хранения и протокола.

### jabezedu java-chat-system

Репозиторий: https://github.com/jabezedu/java-chat-system

Commit: `923038706bcdb785aa72aed506e0b70373a51f52`.

Проверены [RoomManager.java](https://github.com/jabezedu/java-chat-system/blob/923038706bcdb785aa72aed506e0b70373a51f52/src/com/netapps/chat/server/RoomManager.java), [Message.java](https://github.com/jabezedu/java-chat-system/blob/923038706bcdb785aa72aed506e0b70373a51f52/src/com/netapps/chat/common/Message.java), [build.bat](https://github.com/jabezedu/java-chat-system/blob/923038706bcdb785aa72aed506e0b70373a51f52/scripts/build.bat), README.

В README заявлена Java 17; build.bat вызывает javac без --release и не фиксирует версию. TCP, Swing, строковый протокол, комнаты, уникальные имена, личные сообщения и heartbeat. Maven/Gradle отсутствуют. Подходит разделение транспорта, протокола и управления комнатами. Для задания потребовались бы JavaFX, регистрация с паролями и сохранением, права лобби, Gradle, Log4j.


## Компоненты, включённые без изменения исходного кода

| Компонент | Версия и источник | Что включено / изменено |
|---|---|---|
| Gradle Wrapper | 8.14.3, https://github.com/gradle/gradle/tree/v8.14.3/gradle/wrapper | Стандартные gradlew, gradlew.bat и wrapper JAR; properties задаёт distribution URL и SHA-256. Получены из уже имевшейся локальной поставки Gradle 8.14.3; сам wrapper затем успешно скачал и проверил дистрибутив |
| OpenJFX | 21.0.10, https://repo.maven.apache.org/maven2/org/openjfx/ | Неизменённые JAR base, graphics, controls с классификатором win и необходимые пустые мета-JAR. DLL внутри graphics JAR. Лицензии из SDK Gluon той же версии |
| Apache Log4j | 2.25.3, https://logging.apache.org/log4j/2.x/ | Неизменённые API/Core JAR. META-INF/LICENSE и NOTICE сохранены внутри и отдельно извлечены |
| JUnit Jupiter | 5.12.2, https://docs.junit.org/5.12.2/user-guide/ | Только тестовая зависимость, в runtime-поставку не входит; исходники не заимствованы |

Gradle — Apache-2.0; Log4j — Apache-2.0; OpenJFX — GPL-2.0 с Classpath Exception и уведомлениями о встроенных компонентах; JUnit — EPL-2.0. Полные уведомления находятся в `licenses`. Ссылки на исходники OpenJFX и доступные архивы той же версии приведены в `licenses/README.md`.

## Документация и технические решения

Все материалы ниже использованы как технические сведения.

1. Oracle. Java SE 21 API, Socket. https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/net/Socket.html — TCP, connect timeout, закрытие сокета.
2. Oracle. Java SE 21 API, PBEKeySpec. https://docs.oracle.com/en/java/javase/21/docs/api/java.base/javax/crypto/spec/PBEKeySpec.html — стандартная Java-криптография, очистка временного пароля.
3. OWASP Foundation. Password Storage Cheat Sheet. https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html — соль и параметр PBKDF2-HMAC-SHA256 600000 итераций. PBKDF2 выбран ради стандартного JDK без новой библиотеки; это не утверждение, что он предпочтительнее Argon2id во всех системах.
4. Gradle, Inc. Compatibility Matrix. https://docs.gradle.org/current/userguide/compatibility.html — запуск Java 21 поддерживается начиная с Gradle 8.5.
5. Gradle, Inc. Gradle 8.14.3 Release Notes. https://docs.gradle.org/8.14.3/release-notes.html — закреплённый выпуск сборщика.
6. OpenJFX. JavaFX 21 Highlights. https://openjfx.io/highlights/21/ — ветка JavaFX 21.
7. Gluon. JavaFX Downloads. https://gluonhq.com/products/javafx/ — дистрибутив OpenJFX 21.0.10.
8. Apache Software Foundation. Log4j Installation. https://logging.apache.org/log4j/2.x/manual/installation.html — требования к Java, подключение API/Core.
9. Apache Software Foundation. Log4j 2.25.3 Release Notes. https://logging.apache.org/log4j/2.x/release-notes.html — выбор фиксированной версии.
10. JUnit Team. JUnit 5 User Guide 5.12.2. https://docs.junit.org/5.12.2/user-guide/ — Jupiter и Gradle test engine.