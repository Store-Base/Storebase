package com.storebase.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChaveChatTest {

    @Test
    void criaAChaveNoPrimeiroUsoEAbreDepoisDeSubirDeNovo(@TempDir Path pasta) throws Exception {
        Path arquivo = pasta.resolve("nova/chat.chave");
        byte[] cifrado = new ChaveChat(arquivo.toString()).cifrar("oi, tudo bem?", "1>2");
        byte[] chave = Files.readAllBytes(arquivo);

        assertEquals(Optional.of("oi, tudo bem?"), new ChaveChat(arquivo.toString()).decifrar(cifrado, "1>2"));
        assertArrayEquals(chave, Files.readAllBytes(arquivo)); // nunca troca a que ja existe
    }

    @Test
    void naoAbreComOutraChaveNemEmOutraConversa(@TempDir Path pasta) {
        ChaveChat chave = new ChaveChat(pasta.resolve("a").toString());
        byte[] cifrado = chave.cifrar("segredo", "1>2");

        assertEquals(Optional.empty(), chave.decifrar(cifrado, "1>3"));
        assertEquals(Optional.empty(), new ChaveChat(pasta.resolve("b").toString()).decifrar(cifrado, "1>2"));
        assertEquals(Optional.empty(), chave.decifrar(new byte[3], "1>2"));
    }

    @Test
    void arquivoEstragadoNaoESubstituido(@TempDir Path pasta) throws Exception {
        Path arquivo = Files.writeString(pasta.resolve("chat.chave"), "dGVzdGU=");

        assertThrows(IllegalStateException.class, () -> new ChaveChat(arquivo.toString()).cifrar("oi", "1>2"));
        assertEquals("dGVzdGU=", Files.readString(arquivo));
    }
}
