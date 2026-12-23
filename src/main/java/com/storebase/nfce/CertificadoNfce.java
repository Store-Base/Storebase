package com.storebase.nfce;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Certificado que assina a NFC-e. Sem configuracao, gera um de teste, sem valor, que vale enquanto a API
 * estiver no ar. Para a homologacao de verdade, aponte NFCE_CERTIFICADO para um certificado A1 (.pfx).
 */
@Component
public class CertificadoNfce {

    public record Chaves(PrivateKey privada, X509Certificate certificado) {
    }

    @Value("${storebase.nfce.certificado:}")
    private String arquivo;

    @Value("${storebase.nfce.certificado-senha:}")
    private String senha;

    private Chaves chaves;

    public synchronized Chaves chaves() {
        if (chaves == null) {
            try {
                chaves = arquivo.isBlank() ? gerarDeTeste() : carregar(Path.of(arquivo), senha.toCharArray());
            } catch (Exception e) {
                throw new IllegalStateException("Não foi possível abrir o certificado da NFC-e.", e);
            }
        }
        return chaves;
    }

    private static Chaves carregar(Path caminho, char[] senha) throws Exception {
        KeyStore cofre = KeyStore.getInstance("PKCS12");
        try (InputStream entrada = Files.newInputStream(caminho)) {
            cofre.load(entrada, senha);
        }
        for (String nome : List.copyOf(Collections.list(cofre.aliases()))) {
            if (cofre.isKeyEntry(nome)) {
                return new Chaves((PrivateKey) cofre.getKey(nome, senha), (X509Certificate) cofre.getCertificate(nome));
            }
        }
        throw new IllegalStateException("O arquivo não tem chave privada.");
    }

    /** O keytool vem com o Java. A senha e a chave nascem e morrem nesta maquina. */
    private static Chaves gerarDeTeste() throws Exception {
        Path pasta = Files.createTempDirectory("nfce-teste");
        Path cofre = pasta.resolve("teste.p12");
        byte[] aleatorio = new byte[24];
        new SecureRandom().nextBytes(aleatorio);
        String senha = Base64.getUrlEncoder().encodeToString(aleatorio);
        try {
            ProcessBuilder comando = new ProcessBuilder(
                    Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                    "-genkeypair", "-alias", "teste", "-keyalg", "RSA", "-keysize", "2048", "-validity", "365",
                    "-dname", "CN=CERTIFICADO DE TESTE SEM VALOR, O=StoreBase",
                    "-storetype", "PKCS12", "-keystore", cofre.toString(),
                    "-storepass:env", "SENHA_TESTE", "-keypass:env", "SENHA_TESTE");
            comando.environment().put("SENHA_TESTE", senha);
            Process processo = comando.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            if (!processo.waitFor(60, TimeUnit.SECONDS) || processo.exitValue() != 0) {
                processo.destroyForcibly();
                throw new IOException("O keytool não gerou o certificado de teste.");
            }
            return carregar(cofre, senha.toCharArray());
        } finally {
            Files.deleteIfExists(cofre);
            Files.deleteIfExists(pasta);
        }
    }
}
