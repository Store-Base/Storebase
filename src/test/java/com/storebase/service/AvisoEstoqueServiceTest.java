package com.storebase.service;

import com.storebase.ApiTestBase;
import com.storebase.model.AvisoEstoque;
import com.storebase.model.Produto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US54: um e-mail por dia, e so quando ha produto critico. */
@TestPropertySource(properties = {"spring.mail.host=smtp.teste", "storebase.email.remetente=loja@teste.com"})
class AvisoEstoqueServiceTest extends ApiTestBase {

    private static final String ROTA = "/configuracoes/aviso-estoque";
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 23);
    private static final LocalDateTime AS_NOVE = HOJE.atTime(9, 0);

    @MockitoBean
    private JavaMailSender carteiro;

    @Autowired
    private AvisoEstoqueService service;

    @BeforeEach
    void umProdutoDeCada() {
        configurar(true, null);
        when(produtoRepository.listarTodos()).thenReturn(List.of(
                produto("Teclado", 4, 10), produto("Mouse", 5, 10), produto("Monitor", 10, 10)));
    }

    private void configurar(boolean ligado, LocalDate ultimoEnvio) {
        when(avisoEstoqueRepository.buscar()).thenReturn(Optional.of(
                new AvisoEstoque(ligado, "a@teste.com, b@teste.com", 8, ultimoEnvio, null)));
    }

    private static Produto produto(String nome, int quantidade, int minimo) {
        Produto produto = new Produto();
        produto.setNome(nome);
        produto.setCodigo("REF-" + nome);
        produto.setQuantidadeEstoque(java.math.BigDecimal.valueOf(quantidade));
        produto.setEstoqueMinimo(java.math.BigDecimal.valueOf(minimo));
        return produto;
    }

    private void conferirQueNaoEnviou() {
        verify(carteiro, never()).send(any(SimpleMailMessage.class));
        verify(avisoEstoqueRepository, never()).registrarEnvio(any());
    }

    @Test
    void enviaSoOsCriticosEMarcaODia() {
        service.verificar(AS_NOVE);

        ArgumentCaptor<SimpleMailMessage> mensagem = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(carteiro).send(mensagem.capture());
        assertArrayEquals(new String[]{"a@teste.com", "b@teste.com"}, mensagem.getValue().getTo());
        assertEquals("loja@teste.com", mensagem.getValue().getFrom());
        assertEquals("StoreBase: 1 produto com estoque crítico", mensagem.getValue().getSubject());
        String texto = mensagem.getValue().getText();
        assertTrue(texto.contains("Teclado (REF-Teclado): 4 em estoque, mínimo de 10"));
        assertFalse(texto.contains("Mouse"));
        verify(avisoEstoqueRepository).registrarEnvio(HOJE);
    }

    @Test
    void naoRepeteNoMesmoDiaMasEnviaNoSeguinte() {
        configurar(true, HOJE);
        service.verificar(AS_NOVE);
        conferirQueNaoEnviou();

        service.verificar(AS_NOVE.plusDays(1));
        verify(avisoEstoqueRepository).registrarEnvio(HOJE.plusDays(1));
    }

    @Test
    void naoEnviaAntesDaHoraNemDesligadoNemSemConfiguracao() {
        service.verificar(HOJE.atTime(7, 59));
        configurar(false, null);
        service.verificar(AS_NOVE);
        when(avisoEstoqueRepository.buscar()).thenReturn(Optional.empty());
        service.verificar(AS_NOVE);
        conferirQueNaoEnviou();
    }

    @Test
    void semProdutoCriticoNaoEnviaNemMarcaODia() {
        when(produtoRepository.listarTodos()).thenReturn(List.of(produto("Mouse", 5, 10)));
        service.verificar(AS_NOVE);
        conferirQueNaoEnviou();
    }

    @Test
    void aFalhaFicaGravadaEODiaSegueAberto() {
        doThrow(new MailAuthenticationException("535 senha-secreta")).when(carteiro).send(any(SimpleMailMessage.class));
        service.verificar(AS_NOVE);
        verify(avisoEstoqueRepository).registrarErro("O servidor de e-mail recusou o usuário ou a senha.");
        verify(avisoEstoqueRepository, never()).registrarEnvio(any());
    }

    @Test
    void oTesteEnviaNaHoraENaoContaComoODoDia() throws Exception {
        mvc.perform(post(ROTA + "/testar").header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isNoContent());
        verify(carteiro).send(any(SimpleMailMessage.class));
        verify(avisoEstoqueRepository, never()).registrarEnvio(any());
    }

    @Test
    void aTelaConfereOsEnderecosEOVendedorNaoEntra() throws Exception {
        for (String corpo : List.of("{\"ligado\":true,\"destinatarios\":\"\",\"hora\":8}",
                "{\"ligado\":true,\"destinatarios\":\"sem-arroba\",\"hora\":8}",
                "{\"ligado\":true,\"destinatarios\":\"a@b.com\\nBcc: x@y.com\",\"hora\":8}",
                "{\"ligado\":true,\"destinatarios\":\"a@b.com\",\"hora\":24}",
                "{\"ligado\":true,\"destinatarios\":\"a@b.co,b@b.co,c@b.co,d@b.co,e@b.co,f@b.co\",\"hora\":8}")) {
            mvc.perform(put(ROTA).header(AUTHORIZATION, token("ADMINISTRADOR"))
                    .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isBadRequest());
        }
        verify(avisoEstoqueRepository, never()).salvar(anyBoolean(), anyString(), anyInt());

        mvc.perform(get(ROTA).header(AUTHORIZATION, token("ADMINISTRADOR"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.servidorConfigurado").value(true));
        mvc.perform(get(ROTA).header(AUTHORIZATION, token("VENDEDOR"))).andExpect(status().isForbidden());
        mvc.perform(post(ROTA + "/testar").header(AUTHORIZATION, token("VENDEDOR"))).andExpect(status().isForbidden());
    }
}
