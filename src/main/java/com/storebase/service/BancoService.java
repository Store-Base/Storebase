package com.storebase.service;

import com.storebase.integracao.ClienteHttp;
import com.storebase.model.Banco;
import com.storebase.model.Caixa;
import com.storebase.model.Funcionario;
import com.storebase.model.Empresa;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.BancoRepository;
import com.storebase.repository.ConfiguracaoVendaRepository;
import com.storebase.util.Contexto;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Contas bancarias. O dinheiro das vendas e das baixas chega aqui pelo {@link CaixaService}, por onde passa todo
 * recebimento e pagamento: cada forma de pagamento diz para qual conta vai.
 */
@Service
public class BancoService {

    private static final Logger log = LoggerFactory.getLogger(BancoService.class);
    private static final Set<String> TIPOS = Set.of("CORRENTE", "POUPANCA", "PAGAMENTO", "APLICACAO");
    static final BigDecimal VALOR_MAXIMO = new BigDecimal("999999999.99");
    private static final int IMAGEM_MAXIMA = 300_000;

    @Autowired
    private BancoRepository repository;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private MaquininhaService maquininhaService;

    @Autowired
    @Lazy
    private CaixaService caixaService;

    @Autowired
    private EmpresaService empresaService;

    @Autowired
    private ConfiguracaoVendaRepository configuracaoRepository;

    @Autowired
    private ClienteHttp http;

    @Value("${storebase.brasilapi.url:https://brasilapi.com.br}")
    private String endereco;

    public List<Banco.Conta> listar() {
        return repository.listar();
    }

    public List<Banco.Opcao> opcoes() {
        return repository.opcoes();
    }

    public Banco.Conta buscar(int id) {
        return repository.buscar(id)
                .orElseThrow(() -> new IllegalArgumentException("Conta bancária não encontrada."));
    }

    @Transactional
    public int cadastrar(Banco.Conta dados) {
        int id = repository.inserir(conferir(dados, null));
        auditoria.registrarCadastro(Entidade.CONTA_BANCARIA, id);
        return id;
    }

    @Transactional
    public void atualizar(int id, Banco.Conta dados) {
        Banco.Conta atual = buscar(id);
        Banco.Conta nova = conferir(dados, atual);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONTA_BANCARIA, id);
        repository.atualizar(id, nova);
        auditoria.registrar(antes);
    }

    private Banco.Conta conferir(Banco.Conta dados, Banco.Conta atual) {
        String apelido = TextoUtil.limitar(dados.apelido(), 60);
        if (apelido == null) {
            throw new IllegalArgumentException("Dê um nome para a conta.");
        }
        int id = atual == null ? 0 : atual.id();
        if (repository.listar().stream().anyMatch(c -> c.id() != id && c.apelido().equalsIgnoreCase(apelido))) {
            throw new IllegalArgumentException("Já existe uma conta com este nome.");
        }
        if (dados.tipo() == null || !TIPOS.contains(dados.tipo())) {
            throw new IllegalArgumentException("Escolha o tipo da conta.");
        }
        BigDecimal saldo = Dinheiro.arredondar(dados.saldoInicial());
        if (saldo.abs().compareTo(VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("Saldo fora do limite.");
        }
        return new Banco.Conta(id, apelido, dados.tipo(), TextoUtil.limitar(dados.bancoCodigo(), 10),
                TextoUtil.limitar(dados.bancoNome(), 120), TextoUtil.limitar(dados.agencia(), 20),
                TextoUtil.limitar(dados.numero(), 30), saldo,
                dados.dataSaldo() == null ? LocalDate.now() : dados.dataSaldo(), conferirCor(dados.cor()),
                conferirImagem(dados.imagem()), dados.ativo() == null || dados.ativo(), null, null);
    }

    static String conferirCor(String cor) {
        return cor != null && cor.matches("#[0-9a-fA-F]{6}") ? cor : "#334155";
    }

    /** So imagem embutida, pequena: ela vai junto de cada lista. */
    static String conferirImagem(String imagem) {
        if (imagem == null || imagem.isBlank()) {
            return null;
        }
        if (!imagem.matches("data:image/(png|jpeg|webp);base64,[A-Za-z0-9+/=]+") || imagem.length() > IMAGEM_MAXIMA) {
            throw new IllegalArgumentException("Use uma imagem PNG, JPG ou WEBP de até 200 KB.");
        }
        return imagem;
    }

    public List<Banco.Destino> destinos() {
        return repository.destinos();
    }

    @Transactional
    public void salvarDestinos(List<Banco.Destino> destinos) {
        for (Banco.Destino destino : destinos) {
            String cartao = destino.cartao() == null ? "NAO" : destino.cartao();
            if (!Set.of("NAO", "DEBITO", "CREDITO").contains(cartao)) {
                throw new IllegalArgumentException("Tipo de cartão inválido.");
            }
            if (destino.contaId() != null) {
                buscar(destino.contaId());
            }
            if ("DINHEIRO".equals(destino.formaPagamento()) && (destino.contaId() != null || !cartao.equals("NAO"))) {
                throw new IllegalArgumentException("O dinheiro fica no caixa. Para levar ao banco, faça uma "
                        + "transferência do caixa para a conta.");
            }
            AuditoriaService.Foto antes = auditoria.fotografar(Entidade.FORMA_PAGAMENTO, destino.formaPagamento());
            repository.salvarDestino(destino.formaPagamento(), destino.contaId(), cartao);
            auditoria.registrar(antes);
        }
    }

    /**
     * Dinheiro que entrou ou saiu por uma forma de pagamento. Roda na transacao de quem chama, com o caixa aberto
     * ou nao. Forma sem conta e sem maquininha nao gera nada.
     *
     * @param contaId a conta escolhida na baixa; nula, vale a da forma
     */
    public void registrar(Caixa.Tipo tipo, String forma, BigDecimal valor, Integer vendaId, Integer contaId,
                          int usuarioId, String motivo) {
        registrar(tipo, forma, valor, vendaId, contaId, usuarioId, motivo, LocalDate.now());
    }

    /** @param data o dia do movimento no extrato */
    public void registrar(Caixa.Tipo tipo, String forma, BigDecimal valor, Integer vendaId, Integer contaId,
                          int usuarioId, String motivo, LocalDate data) {
        if (forma == null || valor.signum() == 0) {
            return;
        }
        Banco.Destino destino = repository.destino(forma).orElse(null);
        if (destino == null) {
            return;
        }
        String descricao = descrever(tipo, destino.nome(), vendaId, motivo);
        boolean maquininha = contaId == null && !destino.cartao().equals("NAO")
                && maquininhaService.registrar(tipo, destino, valor, vendaId, descricao);
        if (maquininha) {
            return;
        }
        Integer conta = contaId != null ? contaId : destino.contaId();
        // Pagar uma conta "no cartao" sem escolher o banco nao tira dinheiro de lugar nenhum agora.
        if (conta == null || (contaId == null && tipo == Caixa.Tipo.PAGAMENTO && !destino.cartao().equals("NAO"))) {
            return;
        }
        repository.movimentar(conta, data, valor, tipo.name(), descricao, forma, vendaId, null, null, null,
                null, usuarioId);
    }

    private static String descrever(Caixa.Tipo tipo, String forma, Integer vendaId, String motivo) {
        String nome = switch (tipo) {
            case VENDA -> "Pedido de venda";
            case DEVOLUCAO -> "Devolução";
            case CANCELAMENTO -> "Cancelamento";
            case RECEBIMENTO -> "Recebimento";
            case PAGAMENTO -> "Pagamento";
            default -> "Caixa";
        };
        if (vendaId != null) {
            nome += (tipo == Caixa.Tipo.VENDA ? " " : " do pedido de venda ") + String.format("%06d", vendaId);
        }
        return nome + " em " + forma + (motivo == null ? "" : ": " + motivo);
    }

    public Banco.Extrato extrato(int contaId, LocalDate inicio, LocalDate fim) {
        RelatorioService.conferirPeriodo(inicio, fim);
        Banco.Conta conta = buscar(contaId);
        // Antes da data do saldo inicial, o saldo informado ja inclui tudo.
        LocalDate desde = inicio.isBefore(conta.dataSaldo()) ? conta.dataSaldo() : inicio;
        BigDecimal anterior = repository.saldoAntes(contaId, desde);
        List<Banco.Movimento> movimentos = fim.isBefore(desde) ? List.of()
                : repository.movimentos(contaId, desde, fim);
        BigDecimal entradas = Dinheiro.somar(movimentos.stream().filter(m -> m.valor().signum() > 0).toList(),
                Banco.Movimento::valor);
        BigDecimal saidas = Dinheiro.somar(movimentos.stream().filter(m -> m.valor().signum() < 0).toList(),
                Banco.Movimento::valor).negate();
        return new Banco.Extrato(conta, anterior, entradas, saidas, anterior.add(entradas).subtract(saidas),
                movimentos);
    }

    /** Entre contas, ou entre o caixa e uma conta. Transferencia nao e receita nem despesa. */
    @Transactional
    public void transferir(Banco.Transferencia pedido, int usuarioId) {
        BigDecimal valor = valorPositivo(pedido.valor());
        if (pedido.origem() == null && pedido.destino() == null
                || pedido.origem() != null && pedido.origem().equals(pedido.destino())) {
            throw new IllegalArgumentException("Escolha origem e destino diferentes.");
        }
        LocalDate data = conferirData(pedido.data());
        String texto = TextoUtil.limitar(pedido.descricao(), 160);
        String origem = pedido.origem() == null ? "caixa" : ativa(pedido.origem()).apelido();
        String destino = pedido.destino() == null ? "caixa" : ativa(pedido.destino()).apelido();
        String descricao = "Transferência: " + origem + " para " + destino + (texto == null ? "" : " (" + texto + ")");
        long numero = repository.novaTransferencia();
        if (pedido.origem() == null || pedido.destino() == null) {
            if (!data.equals(LocalDate.now())) {
                throw new IllegalArgumentException("Dinheiro do caixa só se transfere com a data de hoje.");
            }
            // Sem o regime de caixa, nao ha caixa para mexer: so o lado do banco e registrado.
            if (configuracaoRepository.regimeCaixa()) {
                caixaService.movimentar(pedido.origem() == null ? Caixa.Tipo.RETIRADA : Caixa.Tipo.REFORCO, valor,
                        descricao.length() > 255 ? descricao.substring(0, 255) : descricao, usuarioId);
            }
        }
        if (pedido.origem() != null) {
            repository.movimentar(pedido.origem(), data, valor.negate(), "TRANSFERENCIA", descricao, null, null, null,
                    numero, null, null, usuarioId);
        }
        if (pedido.destino() != null) {
            repository.movimentar(pedido.destino(), data, valor, "TRANSFERENCIA", descricao, null, null, null, numero,
                    null, null, usuarioId);
        }
    }

    /** Tarifa, rendimento, aporte: o que nao vem de venda nem de conta a pagar ou receber. */
    @Transactional
    public void lancar(int contaId, Banco.Lancamento dados, Long extratoId, int usuarioId) {
        ativa(contaId);
        String descricao = TextoUtil.limitar(dados.descricao(), 255);
        if (descricao == null) {
            throw new IllegalArgumentException("Descreva o lançamento.");
        }
        BigDecimal valor = Dinheiro.arredondar(dados.valor());
        valorPositivo(valor.abs());
        repository.movimentar(contaId, conferirData(dados.data()), valor, "LANCAMENTO", descricao, null, null, null,
                null, dados.planoContaId(), extratoId, usuarioId);
    }

    /** So o que foi lancado nas telas do banco; o resto se desfaz onde nasceu. */
    @Transactional
    public void excluirMovimento(long id) {
        Banco.Movimento movimento = repository.buscarMovimento(id)
                .filter(m -> !m.cancelado())
                .orElseThrow(() -> new IllegalArgumentException("Lançamento não encontrado."));
        if (!movimento.tipo().equals("LANCAMENTO") && !movimento.tipo().equals("TRANSFERENCIA")) {
            throw new IllegalArgumentException("Este lançamento veio de outra tela. Estorne por lá.");
        }
        if (movimento.extratoId() != null) {
            throw new IllegalArgumentException("Este lançamento está conciliado. Desfaça a conciliação antes.");
        }
        repository.cancelarMovimento(id, movimento.transferencia());
    }

    Banco.Conta ativa(int id) {
        Banco.Conta conta = buscar(id);
        if (!conta.ativo()) {
            throw new IllegalArgumentException("A conta " + conta.apelido() + " está desativada.");
        }
        return conta;
    }

    static BigDecimal valorPositivo(BigDecimal informado) {
        BigDecimal valor = Dinheiro.arredondar(informado);
        if (valor.signum() <= 0 || valor.compareTo(VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("Informe um valor maior que zero.");
        }
        return valor;
    }

    static LocalDate conferirData(LocalDate data) {
        LocalDate dia = data == null ? LocalDate.now() : data;
        if (dia.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("A data não pode estar no futuro.");
        }
        return dia;
    }

    /** O saldo de cada conta, em cada empresa em que a pessoa entra. Sem transacao: cada empresa usa a sua conexao. */
    public Banco.Saldos saldos(Funcionario funcionario) {
        List<Banco.SaldoEmpresa> empresas = new ArrayList<>();
        Contexto.Local antes = Contexto.atual();
        try {
            for (Empresa empresa : empresaService.doFuncionario(funcionario)) {
                Contexto.usar(new Contexto.Local(empresa.id(), empresa.esquema()));
                List<Banco.ContaSaldo> contas = repository.listar().stream().filter(Banco.Conta::ativo)
                        .map(c -> new Banco.ContaSaldo(c.id(), c.apelido(), c.bancoNome(), c.cor(), c.imagem(),
                                c.saldo(), c.ultimaConciliacao()))
                        .toList();
                BigDecimal caixa = caixaService.buscarAberto().map(Caixa::valorEsperado).orElse(null);
                BigDecimal total = Dinheiro.somar(contas, Banco.ContaSaldo::saldo)
                        .add(caixa == null ? Dinheiro.ZERO : caixa);
                empresas.add(new Banco.SaldoEmpresa(empresa.id(), empresa.nome(), contas, caixa, total));
            }
        } finally {
            Contexto.usar(antes);
        }
        return new Banco.Saldos(empresas, Dinheiro.somar(empresas, Banco.SaldoEmpresa::total));
    }

    /** A copia local; vazia, tenta buscar uma vez. Sem internet, o nome do banco e digitado. */
    public List<Banco.Instituicao> instituicoes() {
        List<Banco.Instituicao> lista = repository.instituicoes();
        if (!lista.isEmpty()) {
            return lista;
        }
        try {
            return atualizarInstituicoes();
        } catch (IllegalArgumentException e) {
            log.info("Lista de bancos indisponível: {}", e.getMessage());
            return lista;
        }
    }

    public List<Banco.Instituicao> atualizarInstituicoes() {
        JsonNode resposta;
        try {
            resposta = http.enviar("BrasilAPI", "GET", endereco + "/api/banks/v1",
                    Map.of("Accept", "application/json"), null);
        } catch (ClienteHttp.Falha e) {
            throw new IllegalArgumentException(e.getMessage() + " O nome do banco pode ser digitado.");
        }
        List<Banco.Instituicao> lista = new ArrayList<>();
        for (JsonNode banco : resposta) {
            // Algumas instituicoes nao tem codigo de compensacao.
            JsonNode codigo = banco.path("code");
            String nome = cortar(banco.path("name").asString(""), 120);
            if (codigo.isNumber() && nome != null) {
                lista.add(new Banco.Instituicao(codigo.asInt(), nome,
                        cortar(banco.path("fullName").asString(""), 200)));
            }
        }
        if (lista.isEmpty()) {
            throw new IllegalArgumentException("A BrasilAPI não devolveu a lista de bancos.");
        }
        repository.gravarInstituicoes(lista);
        return repository.instituicoes();
    }

    private static String cortar(String texto, int maximo) {
        return TextoUtil.limitar(texto.length() > maximo ? texto.substring(0, maximo) : texto, maximo);
    }
}
