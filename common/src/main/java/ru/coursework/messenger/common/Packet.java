package ru.coursework.messenger.common;

import java.util.List;

/** Неизменяемая команда и её строковые поля. Не выводите пакет с паролем в журнал. */
public final class Packet {
    private final String command;
    private final List<String> fields;

    /** Сохраняет команду и защитную копию полей. */
    public Packet(String command, List<String> fields) {
        this.command = command;
        this.fields = List.copyOf(fields);
    }

    /** Создаёт пакет из переменного числа полей. */
    public static Packet of(String command, String... fields) {
        return new Packet(command, List.of(fields));
    }

    /** Возвращает имя команды. */
    public String command() { return command; }

    /** Возвращает неизменяемый список полей. */
    public List<String> fields() { return fields; }

    /** Возвращает поле по индексу после проверки числа полей обработчиком. */
    public String field(int index) { return fields.get(index); }
}
