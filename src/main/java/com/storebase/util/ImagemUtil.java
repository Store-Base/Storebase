package com.storebase.util;

import java.util.Base64;
import java.util.regex.Pattern;

/** Confere o logo que chega da tela como data URL. */
public final class ImagemUtil {

    private static final Pattern IMAGEM = Pattern.compile("data:image/(png|jpeg);base64,([A-Za-z0-9+/]+={0,2})");
    private static final int MAXIMO_DO_LOGO = 400 * 1024;

    private ImagemUtil() {}

    /** Foto tirada na tela, como a de uma perda. */
    public static String conferirFoto(String foto) {
        if (foto == null || foto.isBlank()) {
            return null;
        }
        try {
            return conferirLogo(foto);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("A foto precisa ser uma imagem PNG ou JPEG de até 400 KB.");
        }
    }

    /** Devolve a mesma imagem, ou nulo quando nao veio nenhuma. */
    public static String conferirLogo(String logo) {
        if (logo == null || logo.isBlank()) {
            return null;
        }
        String invalido = "O logo precisa ser uma imagem PNG ou JPEG.";
        var partes = IMAGEM.matcher(logo);
        if (!partes.matches()) {
            throw new IllegalArgumentException(invalido);
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(partes.group(2));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(invalido);
        }
        if (bytes.length > MAXIMO_DO_LOGO) {
            throw new IllegalArgumentException("O logo é grande demais. Use uma imagem menor.");
        }
        boolean png = bytes.length > 8 && bytes[0] == (byte) 0x89 && bytes[1] == 'P' && bytes[2] == 'N';
        boolean jpeg = bytes.length > 3 && bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8;
        if (!png && !jpeg) {
            throw new IllegalArgumentException(invalido);
        }
        return logo;
    }
}
