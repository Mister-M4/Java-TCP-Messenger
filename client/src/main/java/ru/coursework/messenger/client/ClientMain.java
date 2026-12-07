package ru.coursework.messenger.client;

import javafx.application.Application;

/** Отдельный launcher позволяет запускать JavaFX с библиотеками из Class-Path JAR. */
public final class ClientMain {
    /** Запрещает создание экземпляров точки входа. */
    private ClientMain() { }

    /** Запускает JavaFX Application. */
    public static void main(String[] args) {
        System.setProperty("messenger.pid", Long.toString(ProcessHandle.current().pid()));
        Application.launch(MessengerApp.class, args);
    }
}
