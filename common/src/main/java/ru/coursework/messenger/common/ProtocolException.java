package ru.coursework.messenger.common;

import java.io.IOException;

/** Ошибка формата кадра, после которой соединение закрывается. */
public final class ProtocolException extends IOException {
    /** Создаёт ошибку с безопасным описанием без содержимого запроса. */
    public ProtocolException(String message) {
        super(message);
    }
}
