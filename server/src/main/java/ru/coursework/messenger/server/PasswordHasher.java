package ru.coursework.messenger.server;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** PBKDF2-HMAC-SHA256 с индивидуальной солью 128 бит и ключом 256 бит. */
public final class PasswordHasher {
    private static final int ITERATIONS = 600_000;
    private final SecureRandom random = new SecureRandom();

    /** Создаёт генератор солей на основе системного SecureRandom. */
    public PasswordHasher() { }

    /** Создаёт запись iterations:salt:hash; исходный пароль не сохраняется. */
    public String hash(String password) {
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        return ITERATIONS + ":" + Base64.getEncoder().encodeToString(salt) + ":"
                + Base64.getEncoder().encodeToString(derive(password, salt, ITERATIONS));
    }

    /** Проверяет пароль сравнением полученного и сохранённого ключей. */
    public boolean verify(String password, String stored) {
        validate(stored);
        String[] parts = stored.split(":");
        byte[] actual = derive(password, Base64.getDecoder().decode(parts[1]),
                Integer.parseInt(parts[0]));
        return MessageDigest.isEqual(Base64.getDecoder().decode(parts[2]), actual);
    }

    /** Проверяет формат записи до загрузки базы; повреждение не считается пустой базой. */
    public void validate(String stored) {
        String[] parts = stored.split(":", -1);
        if (parts.length != 3 || Integer.parseInt(parts[0]) != ITERATIONS
                || Base64.getDecoder().decode(parts[1]).length != 16
                || Base64.getDecoder().decode(parts[2]).length != 32) {
            throw new IllegalArgumentException("Повреждена запись пароля");
        }
    }

    /** Вычисляет ключ и очищает временные массивы пароля. */
    private byte[] derive(String password, byte[] salt, int iterations) {
        char[] chars = password.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, iterations, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("JDK не поддерживает PBKDF2", exception);
        } finally {
            spec.clearPassword();
            Arrays.fill(chars, '\0');
        }
    }
}
