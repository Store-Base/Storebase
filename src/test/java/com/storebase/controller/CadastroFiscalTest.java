package com.storebase.controller;

import com.storebase.ApiTestBase;
import com.storebase.model.Emitente;
import com.storebase.model.RegimeTributario;
import com.storebase.model.RegraTributaria;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** CT52 e CT53: emitente e matriz tributaria. Codigos e aliquotas ficticios (D20). */
class CadastroFiscalTest extends ApiTestBase {

    private static final String EMITENTE = "{\"razaoSocial\":\"Loja Teste\",\"cnpj\":\"11.222.333/0001-81\","
            + "\"uf\":\"pr\",\"codigoIbge\":\"4113700\",\"crt\":1,\"regimeIbsCbs\":\"SIMPLES\"}";
    private static final String REGRA = "{\"ncm\":\"1234.56.78\",\"ufDestino\":\"PR\",\"codigoIbgeDestino\":\"\","
            + "\"vigenciaInicio\":\"2030-01-01\",\"cstIbsCbs\":\"999\",\"cClassTrib\":\"999001\",\"aliqCbs\":1.5}";

    @Test
    void emitenteEGravadoSemMascaraEConsultadoPorTodosOsPerfis() throws Exception {
        enviarEmitente("ADMINISTRADOR", EMITENTE).andExpect(status().isNoContent());
        Emitente esperado = new Emitente("Loja Teste", "11222333000181", "PR", "4113700", 1, "SIMPLES",
                RegimeTributario.SIMPLES_NACIONAL);
        verify(emitenteRepository).salvar(esperado);

        when(emitenteRepository.buscar()).thenReturn(Optional.of(esperado));
        for (String perfil : List.of("ADMINISTRADOR", "VENDEDOR", "GERENTE_ESTOQUE")) {
            mvc.perform(get("/emitente").header(AUTHORIZATION, token(perfil)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.razaoSocial").value("Loja Teste"))
                    .andExpect(jsonPath("$.crt").value(1));
        }
    }

    /** O CRT sai do regime, e so o Simples escolhe como recolhe IBS e CBS. */
    @ParameterizedTest
    @CsvSource({
            "MEI, REGULAR, 4, SIMPLES",
            "SIMPLES_NACIONAL, REGULAR, 1, REGULAR",
            "SIMPLES_EXCESSO_SUBLIMITE, SIMPLES, 2, SIMPLES",
            "LUCRO_PRESUMIDO, SIMPLES, 3, REGULAR",
            "LUCRO_REAL, REGULAR, 3, REGULAR",
            "LUCRO_ARBITRADO, REGULAR, 3, REGULAR"})
    void regimeDefineOCrtEORecolhimento(RegimeTributario regime, String enviado, int crt, String gravado)
            throws Exception {
        enviarEmitente("ADMINISTRADOR", EMITENTE.replace("\"crt\":1", "\"regimeTributario\":\"" + regime + "\"")
                .replace("\"SIMPLES\"", "\"" + enviado + "\"")).andExpect(status().isNoContent());

        verify(emitenteRepository).salvar(
                new Emitente("Loja Teste", "11222333000181", "PR", "4113700", crt, gravado, regime));
    }

    @Test
    void emitenteAindaNaoCadastradoDevolve404() throws Exception {
        mvc.perform(get("/emitente").header(AUTHORIZATION, token("VENDEDOR")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Loja Teste         |             | razão social",
            "11.222.333/0001-81 | 11222333000182 | CNPJ",
            "11.222.333/0001-81 | 52998224725 | CNPJ",
            "\"pr\"             | \"XX\"      | UF",
            "4113700            | 3550308     | não é de um município de PR",
            "4113700            | 411         | 7 dígitos",
            "\"crt\":1          | \"crt\":5   | CRT",
            "\"crt\":1          | \"crt\":null | CRT",
            "SIMPLES            | OUTRO       | regime"})
    void emitenteIncompletoOuInvalidoERecusado(String de, String para, String mensagem) throws Exception {
        enviarEmitente("ADMINISTRADOR", EMITENTE.replace(de, para == null ? "" : para))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString(mensagem)));
        verify(emitenteRepository, never()).salvar(any());
    }

    @Test
    void soAdministradorAlteraOEmitenteEUsaAMatriz() throws Exception {
        for (String perfil : List.of("VENDEDOR", "GERENTE_ESTOQUE")) {
            enviarEmitente(perfil, EMITENTE).andExpect(status().isForbidden());
            enviarRegra(perfil, REGRA).andExpect(status().isForbidden());
            mvc.perform(get("/tributos/matriz").header(AUTHORIZATION, token(perfil)))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void regraEGravadaNormalizada() throws Exception {
        enviarRegra("ADMINISTRADOR", REGRA).andExpect(status().isCreated());

        ArgumentCaptor<RegraTributaria> gravada = ArgumentCaptor.forClass(RegraTributaria.class);
        verify(matrizTributariaRepository).inserir(gravada.capture());
        assertEquals("12345678", gravada.getValue().ncm());
        assertNull(gravada.getValue().codigoIbgeDestino());
        assertEquals("999001", gravada.getValue().cClassTrib());
        assertEquals(new BigDecimal("1.5000"), gravada.getValue().aliqCbs());
        assertEquals(new BigDecimal("0.0000"), gravada.getValue().aliqIbsUf());
    }

    @Test
    void regraComVigenciaSobrepostaERecusada() throws Exception {
        when(matrizTributariaRepository.buscarSobreposta(any())).thenReturn(Optional.of(regra()));

        enviarRegra("ADMINISTRADOR", REGRA).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("a partir de 01/01/2030")));
        verify(matrizTributariaRepository, never()).inserir(any());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "1234.56.78      | 1234567        | NCM",
            "\"999\"         | \"\"           | CST",
            "\"999001\"      | \"\"           | cClassTrib",
            "\"999001\"      | \"888001\"     | não pertence ao CST",
            "\"PR\"          | \"XX\"         | UF",
            "Destino\":\"\"  | Destino\":\"3550308\" | não é de um município de PR",
            "2030-01-01\"    | 2030-01-01\",\"vigenciaFim\":\"2029-12-31\" | fim da vigência",
            "\"2030-01-01\"  | null           | início da vigência",
            "1.5             | 100.01         | CBS",
            "1.5             | -1             | CBS"})
    void regraInvalidaERecusada(String de, String para, String mensagem) throws Exception {
        enviarRegra("ADMINISTRADOR", REGRA.replace(de, para))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString(mensagem)));
        verify(matrizTributariaRepository, never()).inserir(any());
    }

    @Test
    void editarRegraConfereAPropriaVigenciaPeloId() throws Exception {
        when(matrizTributariaRepository.atualizar(any())).thenReturn(1);
        editarRegra(7).andExpect(status().isNoContent());
        ArgumentCaptor<RegraTributaria> conferida = ArgumentCaptor.forClass(RegraTributaria.class);
        verify(matrizTributariaRepository).buscarSobreposta(conferida.capture());
        assertEquals(7L, conferida.getValue().id());

        when(matrizTributariaRepository.atualizar(any())).thenReturn(0);
        editarRegra(8).andExpect(status().isBadRequest());
    }

    @Test
    void consultaDaRegraVigenteUsaOsFiltrosEDevolve404SemRegra() throws Exception {
        LocalDate data = LocalDate.of(2030, 5, 1);
        when(matrizTributariaRepository.buscarVigente("12345678", "PR", "4113700", data))
                .thenReturn(Optional.of(regra()));

        String rota = "/tributos/matriz/vigente?ncm=1234.56.78&uf=pr&data=2030-05-01";
        mvc.perform(get(rota + "&codigoIbge=4113700").header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cClassTrib").value("999001"))
                .andExpect(jsonPath("$.vigenciaInicio").value("2030-01-01"));
        mvc.perform(get(rota).header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"?ncm=123", "?uf=XX"})
    void filtroInvalidoERecusado(String filtro) throws Exception {
        mvc.perform(get("/tributos/matriz" + filtro).header(AUTHORIZATION, token("ADMINISTRADOR")))
                .andExpect(status().isBadRequest());
    }

    private ResultActions enviarEmitente(String perfil, String corpo) throws Exception {
        return mvc.perform(put("/emitente").header(AUTHORIZATION, token(perfil))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions enviarRegra(String perfil, String corpo) throws Exception {
        return mvc.perform(post("/tributos/matriz").header(AUTHORIZATION, token(perfil))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions editarRegra(int id) throws Exception {
        return mvc.perform(put("/tributos/matriz/" + id).header(AUTHORIZATION, token("ADMINISTRADOR"))
                .contentType(MediaType.APPLICATION_JSON).content(REGRA));
    }

    private static RegraTributaria regra() {
        BigDecimal zero = BigDecimal.ZERO;
        return new RegraTributaria(1L, "12345678", "PR", null, LocalDate.of(2030, 1, 1), null,
                "999", "999001", zero, zero, zero, zero, zero, zero, null, zero, null, zero, zero, zero, zero);
    }
}
