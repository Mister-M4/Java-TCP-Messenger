package ru.coursework.messenger.common;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;

/** Кодек: четырёхбайтовая длина big endian, затем команда и Base64-поля в UTF-8. */
public final class FrameCodec {
    public static final int MAX_FRAME_BYTES = 16_384;

    /** Запрещает создание экземпляров служебного класса. */
    private FrameCodec() { }

    /** Читает один полный кадр; усечённый, слишком большой или неверный кадр отклоняется. */
    public static Packet read(DataInputStream input) throws IOException {
        int length = input.readInt();
        if (length < 1 || length > MAX_FRAME_BYTES) {
            throw new ProtocolException("Недопустимая длина кадра");
        }
        byte[] data = new byte[length];
        input.readFully(data);
        return decode(data);
    }

    /** Разбирает текст и проверяет алфавит команды, Base64 и UTF-8 всех полей. */
    private static Packet decode(byte[] data) throws ProtocolException {
        String[] parts = utf8(data).split("\t", -1);
        if (!parts[0].matches("[A-Z_]{1,24}") || parts.length > 65) {
            throw new ProtocolException("Неверная команда или число полей");
        }
        var fields = new ArrayList<String>();
        try {
            for (int i = 1; i < parts.length; i++) {
                fields.add(utf8(Base64.getDecoder().decode(parts[i])));
            }
        } catch (IllegalArgumentException exception) {
            throw new ProtocolException("Некорректное поле Base64");
        }
        return new Packet(parts[0], fields);
    }

    /** Декодирует UTF-8 без молчаливой замены повреждённых символов. */
    private static String utf8(byte[] data) throws ProtocolException {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data)).toString();
        } catch (CharacterCodingException exception) {
            throw new ProtocolException("Некорректный UTF-8");
        }
    }

    /** Записывает и сбрасывает один кадр; внешний владелец обеспечивает одного писателя. */
    public static void write(DataOutputStream output, Packet packet) throws IOException {
        StringBuilder text = new StringBuilder(packet.command());
        for (String field : packet.fields()) {
            text.append('\t').append(Base64.getEncoder()
                    .encodeToString(field.getBytes(StandardCharsets.UTF_8)));
        }
        byte[] bytes = text.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_FRAME_BYTES) {
            throw new ProtocolException("Кадр превышает допустимый размер");
        }
        output.writeInt(bytes.length);
        output.write(bytes);
        output.flush();
    }
}
