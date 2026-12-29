package com.storebase.controller;

import com.storebase.ApiTestBase;
import com.storebase.model.Funcionario;
import com.storebase.security.Acesso;
import com.storebase.security.Tela;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Telas liberadas por funcionario, conferidas no servidor. */
class AcessoTelasTest extends ApiTestBase {

    private String tokenCom(String cargo, Set<Tela> telas) {
        Funcionario funcionario = funcionario(cargo);
        funcionario.setTelas(telas);
        when(funcionarioRepository.buscarPorId(1)).thenReturn(Optional.of(funcionario));
        return token(funcionario);
    }

    private void conferir(String token, String rota, int esperado) throws Exception {
        mvc.perform(get(rota).header(AUTHORIZATION, token)).andExpect(status().is(esperado));
    }

    @Test
    void valemAsTelasDaPessoaENaoAsDoCargo() throws Exception {
        String token = tokenCom("VENDEDOR", EnumSet.of(Tela.ESTOQUE, Tela.RELATORIO_ESTOQUE));
        conferir(token, "/estoque", 200);
        conferir(token, "/relatorios/estoque", 200);
        conferir(token, "/vendas", 403);
        conferir(token, "/clientes", 403);
        conferir(token, "/relatorios/clientes", 403);
    }

    @Test
    void aVendaLeProdutosEClientesSemAbrirOsCadastros() throws Exception {
        String token = tokenCom("GERENTE_ESTOQUE", EnumSet.of(Tela.VENDAS));
        for (String rota : new String[]{"/produtos", "/clientes", "/categorias", "/formas-pagamento", "/configuracoes/venda"}) {
            conferir(token, rota, 200);
        }
        conferir(token, "/produtos/inativos", 403);
        mvc.perform(post("/clientes").header(AUTHORIZATION, token).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void semNenhumaTelaSoSobraOQueEDeTodos() throws Exception {
        String token = tokenCom("VENDEDOR", EnumSet.noneOf(Tela.class));
        conferir(token, "/vendas", 403);
        conferir(token, "/produtos", 403);
        conferir(token, "/formas-pagamento", 200);
        conferir(token, "/frota/veiculos", 403);
        conferir(tokenCom("VENDEDOR", EnumSet.of(Tela.VEICULOS)), "/frota/motoristas", 403);
        conferir(tokenCom("VENDEDOR", EnumSet.of(Tela.VEICULOS, Tela.MOTORISTAS)), "/frota/abastecimentos/opcoes", 403);
        conferir(tokenCom("VENDEDOR", EnumSet.of(Tela.VEICULOS, Tela.ABASTECIMENTOS)), "/frota/manutencoes/opcoes", 403);
        conferir(tokenCom("VENDEDOR", EnumSet.of(Tela.VEICULOS, Tela.MANUTENCOES_FROTA)), "/frota/vencimentos/opcoes", 403);
        conferir(tokenCom("VENDEDOR", EnumSet.of(Tela.VEICULOS, Tela.VENCIMENTOS_FROTA)), "/frota/saidas/opcoes", 403);
        conferir(tokenCom("VENDEDOR", EnumSet.of(Tela.VEICULOS, Tela.SAIDAS_FROTA)), "/frota/custos/opcoes", 403);
        conferir(tokenCom("VENDEDOR", EnumSet.of(Tela.VEICULOS, Tela.CUSTOS_FROTA)), "/frota/mapa", 403);
        conferir(tokenCom("VENDEDOR", EnumSet.of(Tela.MAPA_CLIENTES)), "/frota/mapa/malha", 403);
    }

    @Test
    void funcionariosSoOAdministradorQueNuncaPerdeTelas() throws Exception {
        conferir(tokenCom("VENDEDOR", EnumSet.allOf(Tela.class)), "/funcionarios", 403);
        String administrador = tokenCom("ADMINISTRADOR", EnumSet.noneOf(Tela.class));
        conferir(administrador, "/funcionarios", 200);
        conferir(administrador, "/vendas", 200);
    }

    @Test
    void mudarAsTelasEncerraASessaoENaoEnviarMantem() throws Exception {
        Funcionario outro = funcionario("VENDEDOR");
        outro.setId(2);
        outro.setTelas(EnumSet.of(Tela.CLIENTES));
        when(funcionarioRepository.buscarPorId(2)).thenReturn(Optional.of(outro));
        assertEquals(0, salvar(outro, "").getVersaoSessao());
        Funcionario mudado = salvar(outro, ",\"telas\":[\"CLIENTES\",\"CAIXA\"]");
        assertEquals(Set.of(Tela.CLIENTES, Tela.CAIXA), mudado.getTelas());
        assertEquals(1, mudado.getVersaoSessao());
    }

    private Funcionario salvar(Funcionario existente, String telas) throws Exception {
        org.mockito.Mockito.clearInvocations(funcionarioRepository);
        mvc.perform(put("/funcionarios/2").header(AUTHORIZATION, token("ADMINISTRADOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"A\",\"cargo\":\"VENDEDOR\",\"login\":\"a\"" + telas + "}"))
                .andExpect(status().isNoContent());
        ArgumentCaptor<Funcionario> gravado = ArgumentCaptor.forClass(Funcionario.class);
        verify(funcionarioRepository).atualizar(gravado.capture());
        if (telas.isEmpty()) assertEquals(existente.getTelas(), gravado.getValue().getTelas());
        return gravado.getValue();
    }

    /** Um nome errado numa regra fecharia a rota para todos sem nenhum aviso. */
    @Test
    void asRegrasUsamAsTelasQueExistem() throws Exception {
        Set<String> usadas = new java.util.TreeSet<>();
        for (Field campo : Acesso.class.getFields()) {
            Pattern.compile("TELA_\\w+").matcher((String) campo.get(null)).results().forEach(r -> usadas.add(r.group()));
        }
        assertEquals(Arrays.stream(Tela.values()).map(Tela::autoridade).collect(Collectors.toCollection(java.util.TreeSet::new)),
                usadas);
    }
}
