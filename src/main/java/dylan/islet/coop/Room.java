package dylan.islet.coop;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

//the code a co-op shares. it makes the key and the name of the topic, so the code itself never goes to the relay
public record Room(String code) {
    private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int LENGTH = 20; //100 bits, nobody guesses that
    private static final int NONCE = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    public static Room make() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < LENGTH; i++) code.append(LETTERS.charAt(RANDOM.nextInt(LETTERS.length())));
        return new Room(code.toString());
    }

    //null when it isnt a code. dashes, spaces and small letters are fine
    public static Room read(String text) {
        String code = text.toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "");
        return code.matches("[A-Z2-7]{" + LENGTH + "}") ? new Room(code) : null;
    }

    //ABCDE-FGHIJ-KLMNO-PQRST
    public String shown() {
        return code.replaceAll("(.{5})(?=.)", "$1-");
    }

    public String topic() {
        return "islet" + HexFormat.of().formatHex(derive("topic"), 0, 16);
    }

    String archiveFolder() {
        return HexFormat.of().formatHex(derive("archive"), 0, 16);
    }

    private byte[] derive(String what) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(code.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(("islet " + what).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e); //every java has it
        }
    }

    private Cipher cipher(int mode, byte[] nonce) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(derive("key"), "AES"), new GCMParameterSpec(128, nonce));
        return cipher;
    }

    public String seal(String text) {
        return Base64.getEncoder().encodeToString(seal(text.getBytes(StandardCharsets.UTF_8)));
    }

    public byte[] seal(byte[] plain) {
        byte[] nonce = new byte[NONCE];
        RANDOM.nextBytes(nonce);
        try {
            byte[] hidden = cipher(Cipher.ENCRYPT_MODE, nonce).doFinal(plain);
            return ByteBuffer.allocate(NONCE + hidden.length).put(nonce).put(hidden).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    //null when whoever sent it doesnt have the code
    public String open(String sealed) {
        try {
            byte[] plain = open(Base64.getDecoder().decode(sealed));
            return plain == null ? null : new String(plain, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public byte[] open(byte[] all) {
        if (all.length <= NONCE) return null;
        try {
            return cipher(Cipher.DECRYPT_MODE, Arrays.copyOf(all, NONCE)).doFinal(all, NONCE, all.length - NONCE);
        } catch (GeneralSecurityException e) {
            return null;
        }
    }
}
