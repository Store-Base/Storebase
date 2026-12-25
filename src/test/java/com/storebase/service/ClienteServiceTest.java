package com.storebase.service;

import com.storebase.model.Cliente;
import com.storebase.repository.ClienteRepository;
import com.storebase.repository.VendaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** CT29, CT30, CT31, CT34 e CT51: documento, telefones, endereco e dados fiscais do cliente. */
@ExtendWith(MockitoExtension.class)
class ClienteServiceTest {

    private static final String CPF = "529.982.247-25";

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private VendaRepository vendaRepository;

    @Mock
    private com.storebase.repository.RelacionamentoRepository relacionamento;

    @Mock
    private AuditoriaService auditoria;

    @InjectMocks
    private ClienteService clienteService;

    @ParameterizedTest
    @CsvSource({
            "529.982.247-25,     52998224725",
            "11.222.333/0001-81, 11222333000181",
            "12.abc.345/01de-35, 12ABC34501DE35"})
    void cadastraCpfECnpjSemMascara(String digitado, String gravado) {
        Cliente cliente = novo(digitado);

        clienteService.cadastrar(cliente);

        assertEquals(gravado, cliente.getCpf());
        verify(clienteRepository).salvar(cliente);
    }

    @Test
    void documentoComDigitoErradoVazioOuIncompletoERecusado() {
        assertTrue(erroAoCadastrar(novo("529.982.247-26")).contains("CPF inválido"));
        assertTrue(erroAoCadastrar(novo("11.222.333/0001-82")).contains("CNPJ inválido"));
        assertTrue(erroAoCadastrar(novo("")).contains("vazio"));
        assertTrue(erroAoCadastrar(novo(null)).contains("vazio"));
        assertTrue(erroAoCadastrar(novo("123")).contains("11 dígitos"));
    }

    @Test
    void documentoRepetidoERecusadoMesmoDeClienteExcluido() {
        Cliente existente = gravado();
        when(clienteRepository.buscarPorCpf("52998224725")).thenReturn(Optional.of(existente));

        assertTrue(erroAoCadastrar(novo(CPF)).contains("Já existe"));
        existente.setAtivo(false);
        assertTrue(erroAoCadastrar(novo(CPF)).contains("excluído"));
    }

    /** Nulo mantem o que estava gravado, e vazio apaga. */
    @Test
    void perfilFiscalNaoEnviadoFicaComoEstava() {
        Cliente existente = gravado();
        existente.setAtividade("COMERCIO");
        existente.setCnae("4751201");
        existente.setRegimeTributario("LUCRO_REAL");
        when(clienteRepository.buscarPorId(existente.getId())).thenReturn(Optional.of(existente));
        Cliente novo = novo(CPF);
        novo.setId(existente.getId());
        novo.setAtividade("");
        novo.setFinalidadeCompra("REVENDA");

        clienteService.atualizar(novo);

        assertNull(novo.getAtividade());
        assertEquals("4751201", novo.getCnae());
        assertEquals("LUCRO_REAL", novo.getRegimeTributario());
        assertEquals("REVENDA", novo.getFinalidadeCompra());
    }

    @Test
    void perfilFiscalForaDaListaERecusado() {
        Cliente cliente = novo(CPF);
        cliente.setAtividade("BANCO");
        assertTrue(erroAoCadastrar(cliente).contains("Atividade"));
        cliente = novo(CPF);
        cliente.setCnae("4751-2");
        assertTrue(erroAoCadastrar(cliente).contains("CNAE"));
        cliente = novo(CPF);
        cliente.setRegimeTributario("OUTRO");
        assertTrue(erroAoCadastrar(cliente).contains("Regime"));
    }

    @Test
    void atualizarSoConfereODocumentoQuandoEleMuda() {
        Cliente existente = gravado();
        existente.setCpf("12345678900"); // cadastro antigo, com digito errado
        when(clienteRepository.buscarPorId(1)).thenReturn(Optional.of(existente));
        Cliente edicao = edicao("123.456.789-00");

        clienteService.atualizar(edicao);
        assertEquals("12345678900", edicao.getCpf());

        assertThrows(IllegalArgumentException.class, () -> clienteService.atualizar(edicao("123.456.789-01")));
    }

    @Test
    void atualizarComDocumentoDeOutroClienteERecusado() {
        Cliente outro = gravado();
        outro.setId(2);
        when(clienteRepository.buscarPorId(1)).thenReturn(Optional.of(gravado()));
        when(clienteRepository.buscarPorCpf("11222333000181")).thenReturn(Optional.of(outro));

        assertThrows(IllegalArgumentException.class, () -> clienteService.atualizar(edicao("11222333000181")));
        verify(clienteRepository, never()).atualizar(any());
    }

    @Test
    void telefoneECelularFicamSoComNumeros() {
        Cliente cliente = novo(CPF);
        cliente.setTelefone("(43) 3322-1111");
        cliente.setCelular("(43) 99901-1111");

        clienteService.cadastrar(cliente);

        assertEquals("4333221111", cliente.getTelefone());
        assertEquals("43999011111", cliente.getCelular());
    }

    @Test
    void telefonesComTamanhoErradoSaoRecusados() {
        Cliente telefoneCurto = novo(CPF);
        telefoneCurto.setTelefone("3322-1111");
        assertTrue(erroAoCadastrar(telefoneCurto).contains("Telefone"));

        Cliente celularCurto = novo(CPF);
        celularCurto.setCelular("4333221111");
        assertTrue(erroAoCadastrar(celularCurto).contains("Celular"));
    }

    @Test
    void celularNoCampoTelefoneVaiParaOCelular() {
        Cliente cliente = novo(CPF);
        cliente.setTelefone("(43) 99901-1111");

        clienteService.cadastrar(cliente);

        assertNull(cliente.getTelefone());
        assertEquals("43999011111", cliente.getCelular());
    }

    @Test
    void celularNaoEnviadoEMantidoEVazioEApagado() {
        Cliente existente = gravado();
        existente.setCelular("43999011111");
        when(clienteRepository.buscarPorId(1)).thenReturn(Optional.of(existente));

        Cliente semCelular = edicao(CPF);
        clienteService.atualizar(semCelular);
        assertEquals("43999011111", semCelular.getCelular());

        Cliente telaNova = edicao(CPF);
        telaNova.setCelular("");
        clienteService.atualizar(telaNova);
        // Vazio chega como texto, entao e a tela nova pedindo para apagar.
        assertNull(telaNova.getCelular());
    }

    @Test
    void enderecoEmCamposMontaOTextoECepFicaSoComNumeros() {
        Cliente cliente = comEndereco(novo(CPF));

        clienteService.cadastrar(cliente);

        assertEquals("01001000", cliente.getCep());
        assertEquals("SP", cliente.getUf());
        assertEquals("Praça da Sé, 10 - Sé - São Paulo/SP - CEP 01001-000", cliente.getEndereco());
    }

    @Test
    void cepUfECodigoIbgeInvalidosSaoRecusados() {
        Cliente cepCurto = comEndereco(novo(CPF));
        cepCurto.setCep("0100-100");
        assertTrue(erroAoCadastrar(cepCurto).contains("CEP"));

        Cliente semIbge = comEndereco(novo(CPF));
        semIbge.setCodigoIbge("");
        assertTrue(erroAoCadastrar(semIbge).contains("juntos"));

        Cliente semUf = comEndereco(novo(CPF));
        semUf.setUf(null);
        assertTrue(erroAoCadastrar(semUf).contains("juntos"));

        Cliente ibgeCurto = comEndereco(novo(CPF));
        ibgeCurto.setCodigoIbge("355");
        assertTrue(erroAoCadastrar(ibgeCurto).contains("IBGE"));
    }

    @Test
    void enderecoReenviadoSoEmTextoMantemOsCampos() {
        Cliente existente = comEndereco(gravado());
        existente.setEndereco("Praça da Sé, 10");
        when(clienteRepository.buscarPorId(1)).thenReturn(Optional.of(existente));

        Cliente igual = edicao(CPF);
        igual.setEndereco("Praça da Sé, 10");
        clienteService.atualizar(igual);
        assertEquals("Praça da Sé", igual.getLogradouro());

        Cliente mudou = edicao(CPF);
        mudou.setEndereco("Rua Nova, 5");
        clienteService.atualizar(mudou);
        assertEquals("Rua Nova, 5", mudou.getEndereco());
        assertNull(mudou.getLogradouro());
    }

    @Test
    void camposVaziosNaoApagamOEnderecoAntigoEmTexto() {
        Cliente existente = gravado();
        existente.setEndereco("Rua das Flores, 123");
        when(clienteRepository.buscarPorId(1)).thenReturn(Optional.of(existente));

        Cliente edicao = edicao(CPF);
        edicao.setCep("");
        clienteService.atualizar(edicao);

        assertEquals("Rua das Flores, 123", edicao.getEndereco());
    }

    /** CT51. */
    @Test
    void contribuinteSemInscricaoEstadualERecusado() {
        assertTrue(erroAoCadastrar(fiscal(1, "", false)).contains("Informe a inscrição estadual"));
        assertTrue(erroAoCadastrar(fiscal(1, "ISENTO", false)).contains("Inscrição estadual inválida"));
        assertTrue(erroAoCadastrar(fiscal(2, "123", false)).contains("isento"));
        assertTrue(erroAoCadastrar(fiscal(3, "123", false)).contains("Indicador"));

        Cliente contribuinte = fiscal(1, "110.042.490.114", true);
        clienteService.cadastrar(contribuinte);
        assertEquals("110042490114", contribuinte.getInscricaoEstadual());
        clienteService.cadastrar(fiscal(9, "110042490114", false));
        clienteService.cadastrar(fiscal(9, null, false));
    }

    @Test
    void dadosFiscaisNaoEnviadosSaoMantidos() {
        Cliente gravado = gravado();
        gravado.setIndicadorIe(1);
        gravado.setInscricaoEstadual("110042490114");
        gravado.setOrgaoPublico(true);
        when(clienteRepository.buscarPorId(1)).thenReturn(Optional.of(gravado));

        Cliente semFiscal = edicao(CPF);
        clienteService.atualizar(semFiscal);
        assertEquals(1, semFiscal.getIndicadorIe());
        assertEquals("110042490114", semFiscal.getInscricaoEstadual());
        assertTrue(semFiscal.getOrgaoPublico());

        Cliente apagando = edicao(CPF);
        apagando.setInscricaoEstadual("");
        clienteService.atualizar(apagando);
        assertNull(apagando.getIndicadorIe());
        assertNull(apagando.getInscricaoEstadual());
    }

    private static Cliente fiscal(int indicador, String inscricao, boolean orgaoPublico) {
        Cliente cliente = novo(CPF);
        cliente.setIndicadorIe(indicador);
        cliente.setInscricaoEstadual(inscricao);
        cliente.setOrgaoPublico(orgaoPublico);
        return cliente;
    }

    private String erroAoCadastrar(Cliente cliente) {
        String mensagem = assertThrows(IllegalArgumentException.class,
                () -> clienteService.cadastrar(cliente)).getMessage();
        verify(clienteRepository, never()).salvar(any());
        return mensagem;
    }

    private static Cliente novo(String documento) {
        return new Cliente("Ana", documento, "ana@email.com", null);
    }

    private static Cliente edicao(String documento) {
        Cliente cliente = novo(documento);
        cliente.setId(1);
        return cliente;
    }

    private static Cliente gravado() {
        return edicao("52998224725");
    }

    private static Cliente comEndereco(Cliente cliente) {
        cliente.setCep("01001-000");
        cliente.setLogradouro("Praça da Sé");
        cliente.setNumero("10");
        cliente.setBairro("Sé");
        cliente.setCidade("São Paulo");
        cliente.setUf("sp");
        cliente.setCodigoIbge("3550308");
        return cliente;
    }
}
