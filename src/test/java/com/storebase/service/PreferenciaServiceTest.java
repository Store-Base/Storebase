package com.storebase.service;

import com.storebase.model.Preferencias;
import com.storebase.repository.PreferenciaRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PreferenciaServiceTest {

    @Mock
    private PreferenciaRepository repository;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private PreferenciaService service;

    @BeforeEach
    void entrar() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("7", null, List.of()));
    }

    @AfterEach
    void sair() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void jsonAntigoSemIdiomaAssumePortugues() {
        when(repository.daPessoa(7)).thenReturn(Optional.of(
                "{\"tema\":\"claro\",\"paleta\":null,\"letra\":\"normal\",\"contraste\":false,"
                        + "\"folga\":\"normal\",\"semAnimacao\":false,\"sublinharLinks\":false,\"calculadora\":true}"));

        Preferencias lidas = service.minhas().orElseThrow();
        assertEquals("pt-BR", lidas.idioma());
    }

    @Test
    void gravaIdiomaValidoPorFuncionario() {
        Preferencias entrada = new Preferencias("escuro", "azul", "grande", false, "ampla",
                false, true, true, "en");

        Preferencias salvas = service.gravar(entrada);
        assertEquals("en", salvas.idioma());

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(repository).gravar(eq(7), json.capture());
        assertEquals("en", objectMapper.readValue(json.getValue(), Preferencias.class).idioma());

        Preferencias espanhol = new Preferencias("claro", null, "normal", false, "normal",
                false, false, true, "es");
        assertEquals("es", service.gravar(espanhol).idioma());
    }

    @Test
    void recusaIdiomaDesconhecido() {
        Preferencias invalida = new Preferencias("claro", null, "normal", false, "normal",
                false, false, true, "fr");
        assertThrows(IllegalArgumentException.class, () -> service.gravar(invalida));
    }
}
