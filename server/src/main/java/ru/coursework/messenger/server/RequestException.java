package ru.coursework.messenger.server;

/** Ожидаемый отказ в запросе, который можно безопасно показать клиенту. */
public final class RequestException extends Exception {
    private final String code;

    /** Сохраняет машинный код и понятное пользователю описание. */
    public RequestException(String code, String message) {
        super(message);
        this.code = code;
    }

    /** Возвращает машинный код ошибки протокола. */
    public String code() { return code; }
}
