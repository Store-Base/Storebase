package com.storebase.service;

import com.storebase.model.Endereco;
import com.storebase.repository.ClienteEnderecoRepository;
import com.storebase.util.TextoUtil;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.storebase.model.Cliente;
import com.storebase.model.Pagina;
import com.storebase.model.RegimeTributario;
import com.storebase.model.Venda;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ClienteRepository;
import com.storebase.repository.ContaReceberRepository;
import com.storebase.repository.VendaRepository;
import com.storebase.repository.OrdemServicoRepository;
import com.storebase.repository.RelacionamentoRepository;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import com.storebase.util.DocumentoUtil;

@Service
public class ClienteService {

    @Autowired
    private ClienteEnderecoRepository enderecoRepository;

    private static final int TAMANHO_ENDERECO = 255;

    // Valores do campo indIEDest da NF-e.
    private static final int CONTRIBUINTE = 1;
    private static final int ISENTO = 2;
    private static final int NAO_CONTRIBUINTE = 9;

    private static final Set<String> ATIVIDADES =
            Set.of("CONSUMIDOR", "COMERCIO", "INDUSTRIA", "SERVICOS", "PRODUTOR_RURAL", "OUTRA");
    private static final Set<String> FINALIDADES = Set.of("CONSUMO", "REVENDA");
    private static final Set<String> REGIMES = Arrays.stream(RegimeTributario.values())
            .map(RegimeTributario::name).collect(Collectors.toSet());
    private static final int TAMANHO_CNAE = 7;
    private static final int TAMANHO_INSCRICAO_MUNICIPAL = 15; // campo IM da NF-e

    @Autowired
    private RelacionamentoRepository relacionamento;

    @Autowired
    private OrdemServicoRepository ordemRepository;

    @Autowired
    private ContaReceberRepository contaReceberRepository;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private VendaRepository vendaRepository;

    @Transactional
    public void cadastrar(Cliente cliente) {
        cliente.setCpf(DocumentoUtil.limpar(cliente.getCpf()));
        validarDocumento(cliente);
        prepararTelefones(cliente);
        prepararEndereco(cliente, new Cliente());
        prepararDadosFiscais(cliente, new Cliente());
        prepararPerfilFiscal(cliente, new Cliente());
        prepararRelacionamento(cliente, new Cliente());
        clienteRepository.salvar(cliente);
        relacionamento.gravarPreferencias(cliente.getId(), cliente.getPreferencias());
        auditoria.registrarCadastro(Entidade.CLIENTE, cliente.getId());
    }

    @Transactional
    public void atualizar(Cliente cliente) {
        Cliente existente = buscarPorId(cliente.getId());
        cliente.setCpf(DocumentoUtil.limpar(cliente.getCpf()));
        // Cadastro antigo pode ter documento invalido: so confere quando ele muda.
        if (cliente.getCpf().equals(DocumentoUtil.limpar(existente.getCpf()))) {
            cliente.setCpf(existente.getCpf());
        } else {
            validarDocumento(cliente);
        }
        boolean semCelular = cliente.getCelular() == null;
        prepararTelefones(cliente);
        // Quem chama a API pode nao enviar o celular: sem ele, vale o que ja estava gravado.
        if (semCelular && cliente.getCelular() == null) {
            cliente.setCelular(existente.getCelular());
        }
        prepararEndereco(cliente, existente);
        prepararDadosFiscais(cliente, existente);
        prepararPerfilFiscal(cliente, existente);
        prepararRelacionamento(cliente, existente);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CLIENTE, cliente.getId());
        clienteRepository.atualizar(cliente);
        relacionamento.gravarPreferencias(cliente.getId(), cliente.getPreferencias());
        auditoria.registrar(antes);
    }

    @Transactional
    public void deletar(int id) {
        buscarPorId(id);
        if (contaReceberRepository.clienteDeve(id)) {
            throw new IllegalArgumentException(
                    "Este cliente tem conta em aberto. Receba ou cancele a conta antes de excluir.");
        }
        if (ordemRepository.clienteTemOrdem(id)) {
            throw new IllegalArgumentException("Este cliente tem ordem de serviço e não pode ser excluído.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CLIENTE, id);
        clienteRepository.deletar(id);
        auditoria.registrar(antes);
    }

    public Cliente buscarPorId(int id) {
        return clienteRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Cliente não encontrado com id: " + id));
    }

    /** Nulo mantem; data vazia apaga. */
    private void prepararRelacionamento(Cliente cliente, Cliente existente) {
        if (cliente.getAceitaMensagens() == null) {
            cliente.setAceitaMensagens(existente.getAceitaMensagens() == null || existente.getAceitaMensagens());
        }
        String nascimento = cliente.getDataNascimento();
        if (nascimento == null) {
            cliente.setDataNascimento(existente.getDataNascimento());
            return;
        }
        if (nascimento.isBlank()) {
            cliente.setDataNascimento(null);
            return;
        }
        LocalDate data;
        try {
            data = LocalDate.parse(nascimento.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Data de nascimento inválida.");
        }
        if (data.isAfter(LocalDate.now()) || data.getYear() < 1900) {
            throw new IllegalArgumentException("Confira a data de nascimento.");
        }
        cliente.setDataNascimento(data.toString());
    }

    public Pagina<Cliente> listarPagina(int page, int size, String search, Collection<Integer> apenas) {
        return clienteRepository.listarPagina(page, size, search, apenas);
    }

    public List<Cliente> listarTodos() {
        return clienteRepository.listarTodos();
    }

    public Pagina<Cliente> listarPagina(int page, int size, String search) {
        return clienteRepository.listarPagina(page, size, search);
    }

    public List<Cliente> buscarPorNome(String nome) {
        return clienteRepository.buscarPorNome(nome);
    }

    public Cliente buscarPorCpf(String cpf) {
        return clienteRepository.buscarPorCpf(DocumentoUtil.limpar(cpf))
                .filter(Cliente::isAtivo)
                .orElseThrow(() -> new IllegalArgumentException("Cliente não encontrado com CPF ou CNPJ: " + cpf));
    }

    public List<Venda> verHistorico(int clienteId) {
        buscarPorId(clienteId);
        return vendaRepository.listarPorCliente(clienteId);
    }

    private void validarDocumento(Cliente cliente) {
        String documento = cliente.getCpf();
        if (documento.isEmpty()) {
            throw new IllegalArgumentException("CPF ou CNPJ do cliente não pode ser vazio.");
        }
        DocumentoUtil.Tipo tipo = DocumentoUtil.tipo(documento);
        if (tipo == null) {
            throw new IllegalArgumentException("Informe um CPF com 11 dígitos ou um CNPJ com 14 caracteres.");
        }
        if (!DocumentoUtil.valido(documento)) {
            throw new IllegalArgumentException(tipo + " inválido. Confira os números digitados.");
        }
        clienteRepository.buscarPorCpf(documento).ifPresent(c -> {
            throw new IllegalArgumentException(c.isAtivo()
                    ? "Já existe um cliente com esse " + tipo + ": " + c.getNome()
                    : "Esse " + tipo + " é de um cliente excluído: " + c.getNome());
        });
    }

    /** Grava so os numeros: telefone fixo com 10 digitos e celular com 11, os dois opcionais. */
    private void prepararTelefones(Cliente cliente) {
        String telefone = soNumeros(cliente.getTelefone());
        String celular = soNumeros(cliente.getCelular());
        // Celular enviado no campo do telefone vai para o campo certo.
        if (celular == null && telefone != null && telefone.length() == 11) {
            celular = telefone;
            telefone = null;
        }
        if (telefone != null && telefone.length() != 10) {
            throw new IllegalArgumentException("Telefone deve ter 10 dígitos, com o DDD.");
        }
        if (celular != null && celular.length() != 11) {
            throw new IllegalArgumentException("Celular deve ter 11 dígitos, com o DDD.");
        }
        cliente.setTelefone(telefone);
        cliente.setCelular(celular);
    }

    /**
     * Indicador da inscricao estadual com os valores do campo indIEDest da NF-e. Sem nenhum dos tres
     * campos, vale o que estava gravado.
     */
    private void prepararDadosFiscais(Cliente cliente, Cliente existente) {
        if (cliente.getIndicadorIe() == null && cliente.getInscricaoEstadual() == null
                && cliente.getOrgaoPublico() == null) {
            cliente.setIndicadorIe(existente.getIndicadorIe());
            cliente.setInscricaoEstadual(existente.getInscricaoEstadual());
            cliente.setOrgaoPublico(existente.getOrgaoPublico());
        }
        cliente.setOrgaoPublico(Boolean.TRUE.equals(cliente.getOrgaoPublico()));

        String inscricao = cliente.getInscricaoEstadual() == null ? ""
                : cliente.getInscricaoEstadual().replaceAll("[^0-9A-Za-z]", "").toUpperCase(Locale.ROOT);
        cliente.setInscricaoEstadual(inscricao.isEmpty() ? null : inscricao);
        if (inscricao.length() > 20 || (!inscricao.isEmpty() && !inscricao.matches(".*\\d.*"))) {
            throw new IllegalArgumentException("Inscrição estadual inválida. Informe o número, com até 20 caracteres.");
        }

        Integer indicador = cliente.getIndicadorIe();
        if (indicador == null) {
            return;
        }
        if (indicador != CONTRIBUINTE && indicador != ISENTO && indicador != NAO_CONTRIBUINTE) {
            throw new IllegalArgumentException("Indicador de inscrição estadual inválido. Use 1, 2 ou 9.");
        }
        if (indicador == CONTRIBUINTE && inscricao.isEmpty()) {
            throw new IllegalArgumentException("Informe a inscrição estadual do cliente contribuinte do ICMS.");
        }
        if (indicador == ISENTO && !inscricao.isEmpty()) {
            throw new IllegalArgumentException("Cliente isento de inscrição estadual não pode ter o número dela.");
        }
    }

    /** Campo nao enviado (nulo) fica como estava; vazio apaga. */
    private void prepararPerfilFiscal(Cliente cliente, Cliente existente) {
        cliente.setAtividade(escolher("Atividade", cliente.getAtividade(), existente.getAtividade(), ATIVIDADES));
        cliente.setRegimeTributario(escolher("Regime tributário", cliente.getRegimeTributario(),
                existente.getRegimeTributario(), REGIMES));
        cliente.setFinalidadeCompra(escolher("Finalidade da compra", cliente.getFinalidadeCompra(),
                existente.getFinalidadeCompra(), FINALIDADES));

        String cnae = cliente.getCnae() == null ? existente.getCnae() : soNumeros(cliente.getCnae());
        if (cnae != null && cnae.length() != TAMANHO_CNAE) {
            throw new IllegalArgumentException("CNAE deve ter 7 dígitos.");
        }
        cliente.setCnae(cnae);

        String municipal = cliente.getInscricaoMunicipal() == null
                ? existente.getInscricaoMunicipal() : textoOuNulo(cliente.getInscricaoMunicipal());
        if (municipal != null && municipal.length() > TAMANHO_INSCRICAO_MUNICIPAL) {
            throw new IllegalArgumentException("Inscrição municipal deve ter até "
                    + TAMANHO_INSCRICAO_MUNICIPAL + " caracteres.");
        }
        cliente.setInscricaoMunicipal(municipal);
    }

    private static String escolher(String campo, String novo, String atual, Set<String> opcoes) {
        if (novo == null) {
            return atual;
        }
        String valor = textoOuNulo(novo);
        if (valor != null && !opcoes.contains(valor)) {
            throw new IllegalArgumentException(campo + " do cliente inválido. Escolha uma opção da lista.");
        }
        return valor;
    }

    public List<Endereco> listarEnderecos(int clienteId) {
        buscarPorId(clienteId);
        return enderecoRepository.listar(clienteId);
    }

    /** @param id nulo cria */
    @Transactional
    public Endereco salvarEndereco(int clienteId, Integer id, Endereco dados) {
        buscarPorId(clienteId);
        if (id != null) {
            endereco(clienteId, id);
        }
        Endereco limpo = conferir(dados);
        int gravado = id == null ? enderecoRepository.inserir(clienteId, limpo) : id;
        if (id != null) {
            enderecoRepository.atualizar(id, limpo);
        }
        return endereco(clienteId, gravado);
    }

    @Transactional
    public void excluirEndereco(int clienteId, int id) {
        endereco(clienteId, id);
        enderecoRepository.excluir(id);
    }

    private Endereco endereco(int clienteId, int id) {
        return enderecoRepository.buscar(clienteId, id)
                .orElseThrow(() -> new IllegalArgumentException("Endereço não encontrado para este cliente."));
    }

    /** As mesmas regras do endereco principal. */
    private Endereco conferir(Endereco e) {
        String nome = TextoUtil.limitar(e.nome(), 60);
        if (nome == null) {
            throw new IllegalArgumentException("Dê um nome ao endereço, como Casa ou Obra.");
        }
        Cliente campos = new Cliente();
        campos.setCep(e.cep());
        campos.setLogradouro(e.logradouro());
        campos.setNumero(e.numero());
        campos.setComplemento(e.complemento());
        campos.setBairro(e.bairro());
        campos.setCidade(e.cidade());
        campos.setUf(e.uf());
        campos.setCodigoIbge(e.codigoIbge());
        prepararEndereco(campos, new Cliente());
        if (campos.getLogradouro() == null) {
            throw new IllegalArgumentException("Informe o logradouro.");
        }
        return new Endereco(null, nome, campos.getCep(), campos.getLogradouro(), campos.getNumero(),
                campos.getComplemento(), campos.getBairro(), campos.getCidade(), campos.getUf(),
                campos.getCodigoIbge());
    }

    private void prepararEndereco(Cliente cliente, Cliente existente) {
        boolean soTexto = camposDeEndereco(cliente).allMatch(campo -> campo == null);
        if (soTexto) {
            // Endereco em texto igual ao gravado: a pessoa nao mexeu nele, os campos continuam valendo.
            // Se mudou, o texto novo e o certo e os campos separados ficam vazios.
            if (textoOuNulo(cliente.getEndereco()) == null
                    ? textoOuNulo(existente.getEndereco()) == null
                    : cliente.getEndereco().trim().equals(textoOuNulo(existente.getEndereco()))) {
                copiarEndereco(existente, cliente);
            }
            return;
        }

        cliente.setCep(soNumeros(cliente.getCep()));
        cliente.setLogradouro(textoOuNulo(cliente.getLogradouro()));
        cliente.setNumero(textoOuNulo(cliente.getNumero()));
        cliente.setComplemento(textoOuNulo(cliente.getComplemento()));
        cliente.setBairro(textoOuNulo(cliente.getBairro()));
        cliente.setCidade(textoOuNulo(cliente.getCidade()));
        String uf = textoOuNulo(cliente.getUf());
        cliente.setUf(uf == null ? null : uf.toUpperCase(Locale.ROOT));
        cliente.setCodigoIbge(soNumeros(cliente.getCodigoIbge()));

        if (cliente.getCep() != null && cliente.getCep().length() != 8) {
            throw new IllegalArgumentException("CEP deve ter 8 dígitos.");
        }
        if (cliente.getUf() != null && !cliente.getUf().matches("[A-Z]{2}")) {
            throw new IllegalArgumentException("UF deve ter 2 letras.");
        }
        if (cliente.getCodigoIbge() != null && cliente.getCodigoIbge().length() != 7) {
            throw new IllegalArgumentException("Código IBGE deve ter 7 dígitos.");
        }
        if ((cliente.getUf() == null) != (cliente.getCodigoIbge() == null)) {
            throw new IllegalArgumentException("Informe a UF e o código IBGE do município juntos.");
        }

        if (camposDeEndereco(cliente).anyMatch(campo -> campo != null)) {
            cliente.setEndereco(montarEndereco(cliente));
        } else {
            // Cliente antigo, que so tem o texto, nao perde o endereco ao salvar outra coisa.
            boolean gravadoSoTexto = camposDeEndereco(existente).allMatch(campo -> campo == null);
            cliente.setEndereco(gravadoSoTexto ? existente.getEndereco() : null);
        }
    }

    private static Stream<String> camposDeEndereco(Cliente c) {
        return Stream.of(c.getCep(), c.getLogradouro(), c.getNumero(), c.getComplemento(),
                c.getBairro(), c.getCidade(), c.getUf(), c.getCodigoIbge());
    }

    private static void copiarEndereco(Cliente de, Cliente para) {
        para.setCep(de.getCep());
        para.setLogradouro(de.getLogradouro());
        para.setNumero(de.getNumero());
        para.setComplemento(de.getComplemento());
        para.setBairro(de.getBairro());
        para.setCidade(de.getCidade());
        para.setUf(de.getUf());
        para.setCodigoIbge(de.getCodigoIbge());
    }

    /** Ex.: "Praça da Sé, 10, Sala 2 - Sé - São Paulo/SP - CEP 01001-000". */
    private static String montarEndereco(Cliente c) {
        String cep = c.getCep() == null ? null : "CEP " + c.getCep().substring(0, 5) + "-" + c.getCep().substring(5);
        String texto = juntar(" - ",
                juntar(", ", c.getLogradouro(), c.getNumero(), c.getComplemento()),
                c.getBairro(),
                juntar("/", c.getCidade(), c.getUf()),
                cep);
        return texto.length() > TAMANHO_ENDERECO ? texto.substring(0, TAMANHO_ENDERECO) : texto;
    }

    private static String juntar(String separador, String... partes) {
        return Stream.of(partes)
                .filter(parte -> parte != null && !parte.isEmpty())
                .collect(Collectors.joining(separador));
    }

    private static String textoOuNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    /** Vazio quando so ha outros caracteres, para a conferencia de tamanho recusar. Nulo sem nada digitado. */
    private static String soNumeros(String texto) {
        return textoOuNulo(texto) == null ? null : texto.replaceAll("\\D", "");
    }
}
