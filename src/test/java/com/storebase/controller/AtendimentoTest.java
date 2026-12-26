package com.storebase.controller;

import com.storebase.ApiTestBase;
import com.storebase.model.Venda;
import com.storebase.security.Tela;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Base64;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = {"spring.mail.host=smtp.teste", "storebase.email.remetente=loja@teste.com"})
class AtendimentoTest extends ApiTestBase {

    @MockitoBean
    private JavaMailSender carteiro;

    @BeforeEach
    void venda() {
        Venda venda = new Venda();
        venda.setId(7);
        when(vendaRepository.buscarPorId(7)).thenReturn(Optional.of(venda));
        when(carteiro.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));
    }

    private static String email(String destino, byte[] arquivo) {
        return "{\"destino\":\"" + destino + "\",\"mensagem\":\"Segue o comprovante\",\"arquivo\":\""
                + Base64.getEncoder().encodeToString(arquivo) + "\"}";
    }

    private void enviar(String token, String corpo, int esperado) throws Exception {
        mvc.perform(post("/envios/vendas/7").header(AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().is(esperado));
    }

    @Test
    void enviaOPdfAoCliente() throws Exception {
        enviar(token("ADMINISTRADOR"), email("cliente@teste.com", "%PDF-1.7 teste".getBytes()), 204);

        ArgumentCaptor<MimeMessage> carta = ArgumentCaptor.forClass(MimeMessage.class);
        verify(carteiro).send(carta.capture());
        assertEquals("cliente@teste.com", carta.getValue().getAllRecipients()[0].toString());
        assertEquals("Comprovante do pedido de venda 000007", carta.getValue().getSubject());
        MimeMultipart partes = (MimeMultipart) carta.getValue().getContent();
        assertEquals("comprovante-000007.pdf", partes.getBodyPart(partes.getCount() - 1).getFileName());
    }

    /** O e-mail da loja nao serve para mandar qualquer arquivo nem para varios destinos de uma vez. */
    @Test
    void recusaOQueNaoForPdfOuUmDestino() throws Exception {
        String admin = token("ADMINISTRADOR");
        enviar(admin, email("cliente@teste.com", "outro arquivo".getBytes()), 400);
        enviar(admin, email("a@teste.com,b@teste.com", "%PDF-1.7".getBytes()), 400);
        verify(carteiro, never()).send(any(MimeMessage.class));
    }

    @Test
    void semATelaNaoEnviaNemVeOrdensNemAlertasDoFinanceiro() throws Exception {
        String estoque = token("GERENTE_ESTOQUE");
        enviar(estoque, email("cliente@teste.com", "%PDF-1.7".getBytes()), 403);
        mvc.perform(get("/ordens-servico").header(AUTHORIZATION, estoque)).andExpect(status().isForbidden());
        mvc.perform(get("/alertas").header(AUTHORIZATION, estoque)).andExpect(status().isOk());
        mvc.perform(get("/busca?q=joao").header(AUTHORIZATION, estoque)).andExpect(status().isOk());
        verify(atendimentoRepository, never()).contasReceber(any(), any());
        verify(atendimentoRepository, never()).clientes(any());
        verify(atendimentoRepository, never()).vendas(any());
        verifyNoInteractions(carteiro);
    }

    @Test
    void entregarPedeTambemATelaDeVendas() throws Exception {
        var soOrdens = funcionario("VENDEDOR");
        soOrdens.setTelas(EnumSet.of(Tela.ORDENS_SERVICO));
        when(funcionarioRepository.buscarPorId(1)).thenReturn(Optional.of(soOrdens));
        mvc.perform(post("/ordens-servico/1/entrega").header(AUTHORIZATION, token(soOrdens))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
    }
}
