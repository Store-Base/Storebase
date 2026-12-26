package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.jayway.jsonpath.JsonPath;
import com.storebase.ApiTestBase;
import com.storebase.model.Funcionario;
import com.storebase.model.Orcamento;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Login, troca da propria senha e fim da sessao de quem foi desativado (T29, US45 e US46). */
class SessaoFuncionarioTest extends ApiTestBase {

    private static final String SENHA = "senha-atual";

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Funcionario ana;

    @BeforeEach
    void cadastro() {
        ana = funcionario("VENDEDOR");
        // Um login por teste: a contagem de tentativas fica na memoria.
        ana.setLogin("ana-" + UUID.randomUUID());
        ana.setSenha(passwordEncoder.encode(SENHA));
        when(funcionarioRepository.buscarPorId(1)).thenReturn(Optional.of(ana));
        when(funcionarioRepository.buscarPorLogin(ana.getLogin())).thenReturn(Optional.of(ana));
    }

    @Test
    void desativadoPerdeOAcessoNaChamadaSeguinte() throws Exception {
        String token = token(ana);
        consultar(token).andExpect(status().isOk());

        when(funcionarioRepository.buscarPorId(1)).thenReturn(Optional.empty());
        consultar(token).andExpect(status().isUnauthorized());
    }

    @Test
    void mudarOCargoOuASenhaDerrubaASessao() throws Exception {
        String token = token(ana);
        for (String corpo : new String[]{
                "{\"nome\":\"Ana\",\"login\":\"ana\",\"cargo\":\"GERENTE_ESTOQUE\"}",
                "{\"nome\":\"Ana\",\"login\":\"ana\",\"cargo\":\"VENDEDOR\",\"senha\":\"outra-senha\"}"}) {
            assertEquals(1, editar(corpo).getVersaoSessao());
        }
        assertEquals(0, editar("{\"nome\":\"Ana Maria\",\"login\":\"ana\",\"cargo\":\"VENDEDOR\"}").getVersaoSessao());

        ana.setVersaoSessao(1);
        when(funcionarioRepository.buscarPorId(1)).thenReturn(Optional.of(ana));
        consultar(token).andExpect(status().isUnauthorized());
    }

    @Test
    void oCorpoNaoControlaAVersaoNemATrocaObrigatoria() throws Exception {
        ana.setTrocarSenha(true);
        ana.setVersaoSessao(4);
        Funcionario gravado = editar("{\"nome\":\"Ana\",\"login\":\"ana\",\"cargo\":\"VENDEDOR\","
                + "\"trocarSenha\":false,\"versaoSessao\":0}");
        assertTrue(gravado.isTrocarSenha());
        assertEquals(4, gravado.getVersaoSessao());
    }

    @Test
    void bancoForaDoArNaoDeslogaNinguem() throws Exception {
        String token = token(ana);
        when(funcionarioRepository.buscarPorId(1)).thenThrow(new DataAccessResourceFailureException("fora do ar"));
        consultar(token).andExpect(status().is5xxServerError()).andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void senhaDeDemonstracaoSoPermiteTrocarASenha() throws Exception {
        ana.setTrocarSenha(true);
        String resposta = entrar(ana.getLogin(), SENHA).andExpect(status().isOk())
                .andExpect(jsonPath("$.trocarSenha").value(true))
                .andReturn().getResponse().getContentAsString();
        String token = "Bearer " + JsonPath.read(resposta, "$.token");
        consultar(token).andExpect(status().isForbidden());

        String nova = trocar(token, SENHA, "senha-nova").andExpect(status().isOk())
                .andExpect(jsonPath("$.trocarSenha").value(false))
                .andReturn().getResponse().getContentAsString();

        consultar(token).andExpect(status().isUnauthorized());
        consultar("Bearer " + JsonPath.read(nova, "$.token")).andExpect(status().isOk());
        entrar(ana.getLogin(), SENHA).andExpect(status().isBadRequest());
        entrar(ana.getLogin(), "senha-nova").andExpect(status().isOk());
    }

    @Test
    void trocaRecusadaNaoGravaNada() throws Exception {
        String token = token(ana);
        trocar(token, "errada", "senha-nova").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("atual não confere")));
        trocar(token, SENHA, "curta").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("8 caracteres")));
        trocar(token, SENHA, "é".repeat(37)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("72")));
        trocar(token, SENHA, SENHA).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("diferente")));
        mvc.perform(put("/funcionarios/minha-senha").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        verify(funcionarioRepository, never()).atualizar(any());
    }

    @Test
    void sextaTentativaDevolve429MesmoComASenhaCerta() throws Exception {
        for (int i = 0; i < 5; i++) {
            entrar(ana.getLogin(), "errada").andExpect(status().isBadRequest());
        }
        entrar(ana.getLogin(), SENHA).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.message", containsString("minutos")));
    }

    @Test
    void loginSemSenhaRespondeEmPortugues() throws Exception {
        mvc.perform(post("/funcionarios/autenticar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"" + ana.getLogin() + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Login ou senha inválidos."));
    }

    @Test
    void vendaEOrcamentoSaemNoNomeDeQuemEntrou() throws Exception {
        Produto mouse = new Produto("Mouse", "M-1", dec("10"), dec("5"), "", java.math.BigDecimal.valueOf(9));
        mouse.setId(3);
        when(produtoRepository.buscarPorId(3)).thenReturn(Optional.of(mouse));
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);

        mvc.perform(post("/vendas").header(AUTHORIZATION, token(ana)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"funcionarioId\":99,\"formaPagamento\":\"PIX\","
                                + "\"itens\":[{\"produtoId\":3,\"quantidade\":1}]}"))
                .andExpect(status().isCreated());
        ArgumentCaptor<Venda> venda = ArgumentCaptor.forClass(Venda.class);
        verify(vendaRepository).inserirPedido(venda.capture());
        assertEquals(1, venda.getValue().getFuncionario().getId());

        mvc.perform(post("/orcamentos").header(AUTHORIZATION, token(ana)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\":99,\"clienteNome\":\"Bia\",\"formaPagamento\":\"PIX\","
                                + "\"itens\":[{\"produtoId\":3,\"quantidade\":1,\"precoUnitario\":10}]}"))
                .andExpect(status().isCreated());
        ArgumentCaptor<Orcamento> orcamento = ArgumentCaptor.forClass(Orcamento.class);
        verify(orcamentoRepository).inserirOrcamento(orcamento.capture());
        assertEquals(1, orcamento.getValue().getUsuarioId());
    }

    /** O administrador edita a Ana. Devolve o que foi mandado para o banco. */
    private Funcionario editar(String corpo) throws Exception {
        Funcionario admin = funcionario("ADMINISTRADOR");
        admin.setId(2);
        when(funcionarioRepository.buscarPorId(2)).thenReturn(Optional.of(admin));
        clearInvocations(funcionarioRepository);
        mvc.perform(put("/funcionarios/1").header(AUTHORIZATION, token(admin))
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isNoContent());
        ArgumentCaptor<Funcionario> gravado = ArgumentCaptor.forClass(Funcionario.class);
        verify(funcionarioRepository).atualizar(gravado.capture());
        assertFalse(gravado.getValue().getSenha().contains("outra-senha"));
        return gravado.getValue();
    }

    private ResultActions consultar(String token) throws Exception {
        return mvc.perform(get("/produtos").header(AUTHORIZATION, token));
    }

    private ResultActions entrar(String login, String senha) throws Exception {
        return mvc.perform(post("/funcionarios/autenticar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"login\":\"" + login + "\",\"senha\":\"" + senha + "\"}"));
    }

    private ResultActions trocar(String token, String atual, String nova) throws Exception {
        return mvc.perform(put("/funcionarios/minha-senha").header(AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"senhaAtual\":\"" + atual + "\",\"novaSenha\":\"" + nova + "\"}"));
    }
}
