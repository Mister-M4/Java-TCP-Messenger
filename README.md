# Клиент-серверный мессенджер

JavaFX-клиент и отдельный TCP-сервер. Регистрация, вход, несколько лобби, серверные права доступа, сохранение пользователей.
## Быстрый запуск на Windows x64

Нужен **JDK 21**. Проверенная среда: Eclipse Temurin 21.0.13.1+2, Windows x64. JDK не входит в распространяемый архив. JavaFX и его Windows DLL входят в `build/distribution/lib` после сборки.

Откройте PowerShell в корне проекта. Укажите фактический каталог своего JDK:

```powershell
$env:JAVA_HOME = 'C:\path\to\jdk-21'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$env:GRADLE_USER_HOME = "$PWD\.gradle-user-home"
java -version
javac -version
.\gradlew.bat --version
.\gradlew.bat --no-daemon clean test javadoc packageApp
```

Первой сборке нужен интернет для Gradle и Maven Central. Все версии закреплены, транзитивные зависимости зафиксированы в `*/gradle.lockfile`. Отдельные команды:

```powershell
.\gradlew.bat --no-daemon test
.\gradlew.bat --no-daemon javadoc
.\gradlew.bat --no-daemon packageApp
.\gradlew.bat --no-daemon :client:guiSmoke
```

Последняя команда открывает два реальных окна JavaFX и выполняет сценарий на временной тестовой базе. Она требует доступного графического рабочего стола. HTML JavaDoc находится в `common/build/docs/javadoc`, `server/build/docs/javadoc`, `client/build/docs/javadoc`, включая закрытые методы. HTML-результаты JUnit находятся в `common/build/reports/tests/test` и `server/build/reports/tests/test`.

Сервер в первом PowerShell:

```powershell
Set-Location .\build\distribution
java '-Dprocess.name=server' -jar .\lib\server-1.0.0.jar 127.0.0.1 5555 .\data .\config\lobbies.properties
```

Второй и третий PowerShell, каждый в `build\distribution`:

```powershell
java '-Dprocess.name=client' -jar .\lib\client-1.0.0.jar
```

Можно запустить сразу два окна из одного PowerShell:

```powershell
Start-Process -FilePath "$env:JAVA_HOME\bin\javaw.exe" -ArgumentList '-Dprocess.name=client','-jar','.\lib\client-1.0.0.jar' -WorkingDirectory $PWD
Start-Process -FilePath "$env:JAVA_HOME\bin\javaw.exe" -ArgumentList '-Dprocess.name=client','-jar','.\lib\client-1.0.0.jar' -WorkingDirectory $PWD
```

У каждого клиента собственный лог с PID. Сервер останавливается Ctrl+C. Альтернативно используйте поставляемые `start-server.ps1` и `start-client.ps1`. Не переносите JAR отдельно от соседних библиотек: манифест использует относительный Class-Path. Эта поставка клиента предназначена для Windows x64; для Linux/macOS нужны соответствующие классификаторы JavaFX и отдельная проверка.

## Демонстрация

1. Подключите оба клиента к `127.0.0.1:5555`.
2. Зарегистрируйте `ISec1` и `ISec2`, придумав учебные пароли длиной 8–128 символов. Нажмите «Войти» после регистрации.
3. В обоих окнах выберите `Secret`, нажмите «Войти в лобби» и обменяйтесь сообщениями.
4. Переведите пользователя в general: новые сообщения Secret ему не поступят. При смене лобби история окна сохраняется на сервере.
5. Зарегистрируйте `guest`: ему доступно только `general`. Прямые запрещённые JOIN/SEND проверяются интеграционным тестом, а не только скрытием кнопок.
6. Проверьте повторную регистрацию, неправильный пароль, пустое сообщение, остановку сервера. Перезапустите сервер: ранее зарегистрированные аккаунты сохраняются.

Логин чувствителен к регистру и состоит из 3–24 латинских букв, цифр или `_`. Один аккаунт может иметь несколько независимых сессий. Одна сессия находится максимум в одном лобби.

## Разрешения и данные

`config/lobbies.properties` в рабочем каталоге поставки:

```properties
general=*
Secret=ISec2,ISec1
study=alice,bob
```

`*` означает всех вошедших пользователей. Иначе перечислите точные логины через запятую. Неизвестные лобби запрещены. После изменения правил перезапустите сервер. При новой сборке packageApp каталог поставки обновляется из исходной config; не храните единственную копию рабочих данных внутри build. Для постоянного использования скопируйте поставку в отдельную папку либо укажите внешние пути данных и конфигурации.

`data/users.properties` хранит только PBKDF2-HMAC-SHA256: 600000 итераций, случайная 16-байтовая соль, 32-байтовый результат. Регистрация сначала сохраняется в файл, потом обновляет память. Повреждённая база останавливает запуск с ошибкой, не заменяется пустой. `server.lock` исключает одновременный запуск двух серверов на одном каталоге данных. Для резервной копии остановите сервер и скопируйте каталог данных.

Это учебный TCP-протокол без TLS: хеш защищает сохранённые пароли, но не шифрует трафик. Используйте вымышленные учебные учётные данные в доверенной локальной сети. История сообщений хранится в оперативной памяти сервера в течение его работы. При перезапуске сервера история очищается. Доставкой считается помещение сообщения в очередь активного получателя, подтверждения прочтения и повторов нет. Ограничение сервера — 64 соединения.

На серверном компьютере узнайте IPv4 командой `ipconfig`, например `192.168.1.20`. Запустите сервер с адресом интерфейса либо `0.0.0.0`:

```powershell
java '-Dprocess.name=server' -jar .\lib\server-1.0.0.jar 0.0.0.0 5555 .\data .\config\lobbies.properties
```

На обоих клиентах укажите фактический IPv4 сервера и порт 5555. `localhost` на втором компьютере обозначает сам второй компьютер. Устройства должны находиться в сети, где разрешён обмен между ними.

При необходимости администратор выполняет на сервере PowerShell от имени администратора:

```powershell
New-NetFirewallRule -DisplayName 'Coursework Messenger TCP 5555' -Direction Inbound -Action Allow -Protocol TCP -LocalPort 5555 -RemoteAddress LocalSubnet -Profile Private
```

После демонстрации созданное именно этой командой правило можно убрать:

```powershell
Remove-NetFirewallRule -DisplayName 'Coursework Messenger TCP 5555'
```

Проверка со второго компьютера: `Test-NetConnection 192.168.1.20 -Port 5555` с заменой адреса. Правило брандмауэра автоматически не создавалось. Проверка на двух физических компьютерах остаётся ручной: проведённые автоматические проверки работают через loopback на одном компьютере.

## Как проходит сообщение

JavaFX берёт текст и имя текущего лобби. NetworkClient ставит SEND в очередь; сетевой поток записывает кадр в Socket. Серверный ClientSession читает полный кадр и берёт логин из авторизованной сессии. LobbyService проверяет право отправлять в это лобби и фактическое членство. Затем он выбирает только участников этого лобби, повторяет проверку их прав и ставит MESSAGE в их очереди. Писатели отправляют кадры, а клиенты через `Platform.runLater` обновляют окно.

## Журналирование

В приложении используется библиотека **Apache Log4j 2**. Настройка ведется через файлы `log4j2.xml` в модулях `client` и `server`.

Логи пишутся в консоль и в файлы в папке `logs/`. Имя файла формируется динамически и содержит роль процесса и его PID:
```text
logs/messenger-{process.name}-{pid}.log
```
## Структура проекта

```text
Curs2/
├── .gitignore
├── build.gradle
├── build.ps1
├── gradlew
├── gradlew.bat
├── README.md
├── settings.gradle
├── SOURCES.md
│
├── client/                         # Модуль клиента (JavaFX)
│   ├── gradle.lockfile
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/ru/coursework/messenger/client/
│   │   │   │   ├── ClientMain.java
│   │   │   │   ├── MessengerApp.java
│   │   │   │   └── NetworkClient.java
│   │   │   └── resources/
│   │   │       └── log4j2.xml
│   │   └── test/
│   │       └── java/ru/coursework/messenger/client/
│   │           └── GuiSmoke.java
│   └── build.gradle
│
├── common/                         # Модуль общих классов (протокол)
│   ├── gradle.lockfile
│   ├── src/
│   │   ├── main/
│   │   │   └── java/ru/coursework/messenger/common/
│   │   │       ├── FrameCodec.java
│   │   │       ├── Packet.java
│   │   │       └── ProtocolException.java
│   │   └── test/
│   │       └── java/ru/coursework/messenger/common/
│   │           └── FrameCodecTest.java
│   └── build.gradle
│
├── server/                         # Модуль сервера
│   ├── gradle.lockfile
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/ru/coursework/messenger/server/
│   │   │   │   ├── ChatServer.java
│   │   │   │   ├── ClientSession.java
│   │   │   │   ├── LobbyPolicy.java
│   │   │   │   ├── LobbyService.java
│   │   │   │   ├── PasswordHasher.java
│   │   │   │   ├── RequestException.java
│   │   │   │   ├── ServerMain.java
│   │   │   │   └── UserStore.java
│   │   │   └── resources/
│   │   │       └── log4j2.xml
│   │   └── test/
│   │       └── java/ru/coursework/messenger/server/
│   │           ├── LobbyPolicyTest.java
│   │           ├── ServerIntegrationTest.java
│   │           └── UserStoreTest.java
│   └── build.gradle
│
├── config/                         # Настройки (исходные)
│   └── lobbies.properties
│
├── gradle/                         # Gradle Wrapper
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties
│
├── licenses/                       # Лицензии сторонних библиотек
│   ├── GRADLE-LICENSE.txt
│   ├── GRADLE-NOTICE.txt
│   ├── log4j-api-2.25.3/
│   ├── log4j-core-2.25.3/
│   └── openjfx-21.0.10/
│
└── scripts/                        # Скрипты запуска
    ├── start-client.ps1
    └── start-server.ps1
```
- `common` — общие классы протокола (`Packet`, `FrameCodec`).
- `server` — серверная часть: авторизация, хэширование паролей, политика лобби и рассылка сообщений.
- `client` — клиентское приложение на JavaFX (интерфейс и сетевое подключение).
- `config` — файлы настроек доступа к лобби (`lobbies.properties`).
- `data` — база данных пользователей (создается при запуске).

---


### Курсовая работа по дисциплине «Разработка защищённых сетевых приложений». ###