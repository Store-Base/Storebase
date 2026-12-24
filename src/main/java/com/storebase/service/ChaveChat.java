package com.storebase.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;

/**
 * Cifra as mensagens do chat com AES-256-GCM. A chave fica num arquivo fora do projeto, do banco e do backup; o
 * sistema a cria no primeiro uso e nunca troca uma que ja exista. Sem o arquivo, as mensagens antigas nao abrem mais.
 */
@Component
public class ChaveChat {

    private static final int TAMANHO_CHAVE = 32;
    private static final int TAMANHO_NONCE = 12;
    private static final int BITS_TAG = 128;

    private final Path arquivo;
    private final SecureRandom aleatorio = new SecureRandom();
    private SecretKey chave;

    public ChaveChat(@Value("${storebase.chat.chave-arquivo}") String arquivo) {
        this.arquivo = Path.of(arquivo).toAbsolutePath();
    }

    /** O contexto entra na conferencia: o texto de uma conversa nao abre se for movido para outra. */
    public byte[] cifrar(String texto, String contexto) {
        try {
            byte[] nonce = new byte[TAMANHO_NONCE];
            aleatorio.nextBytes(nonce);
            byte[] cifrado = preparar(Cipher.ENCRYPT_MODE, nonce, contexto)
                    .doFinal(texto.getBytes(StandardCharsets.UTF_8));
            byte[] junto = Arrays.copyOf(nonce, TAMANHO_NONCE + cifrado.length);
            System.arraycopy(cifrado, 0, junto, TAMANHO_NONCE, cifrado.length);
            return junto;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Não foi possível cifrar a mensagem.", e);
        }
    }

    /** Vazio quando a mensagem foi gravada com outra chave ou alterada no banco. */
    public Optional<String> decifrar(byte[] junto, String contexto) {
        try {
            Cipher cifra = preparar(Cipher.DECRYPT_MODE, Arrays.copyOf(junto, TAMANHO_NONCE), contexto);
            return Optional.of(new String(cifra.doFinal(junto, TAMANHO_NONCE, junto.length - TAMANHO_NONCE),
                    StandardCharsets.UTF_8));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private Cipher preparar(int modo, byte[] nonce, String contexto) throws GeneralSecurityException {
        Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
        cifra.init(modo, chave(), new GCMParameterSpec(BITS_TAG, nonce));
        cifra.updateAAD(contexto.getBytes(StandardCharsets.UTF_8));
        return cifra;
    }

    private synchronized SecretKey chave() {
        if (chave == null) {
            try {
                if (Files.notExists(arquivo)) {
                    criar();
                }
                byte[] bytes = Base64.getDecoder().decode(Files.readString(arquivo).strip());
                if (bytes.length != TAMANHO_CHAVE) {
                    throw new IllegalStateException("O arquivo da chave do chat está incompleto: " + arquivo);
                }
                chave = new SecretKeySpec(bytes, "AES");
            } catch (IOException e) {
                throw new UncheckedIOException("Não foi possível ler a chave do chat em " + arquivo, e);
            }
        }
        return chave;
    }

    private void criar() throws IOException {
        byte[] bytes = new byte[TAMANHO_CHAVE];
        aleatorio.nextBytes(bytes);
        Files.createDirectories(arquivo.getParent());
        try {
            // No Windows vale a permissao da pasta do usuario; nos outros, so o dono le.
            if (arquivo.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                Files.createFile(arquivo,
                        PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            } else {
                Files.createFile(arquivo);
            }
        } catch (FileAlreadyExistsException e) {
            return;
        }
        Files.writeString(arquivo, Base64.getEncoder().encodeToString(bytes), StandardOpenOption.TRUNCATE_EXISTING);
    }
}
