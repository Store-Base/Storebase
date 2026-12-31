package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Baixa;
import com.storebase.model.Cliente;
import com.storebase.model.ContaReceber;
import com.storebase.model.EtapaOrdem;
import com.storebase.model.Funcionario;
import com.storebase.model.ItemVenda;
import com.storebase.model.OrdemServico;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import com.storebase.repository.EtapaOrdemRepository;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.repository.ItemClienteRepository;
import com.storebase.repository.ModeloOrdemRepository;
import com.storebase.repository.ReservaRepository;
import com.storebase.repository.TempoOrdemRepository;
import com.storebase.repository.OrdemServicoRepository;
import com.storebase.repository.ServicoRepository;
import com.storebase.util.Contexto;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class OrdemServicoService {

    private static final BigDecimal MAIOR_VALOR = new BigDecimal("9999999999.99");

    private static final BigDecimal MAIOR_PRECO = new BigDecimal("99999999.99");

    private static final Map<OrdemServico.Status, String> NOMES = Map.of(
            OrdemServico.Status.ABERTA, "Aberta", OrdemServico.Status.EM_ANDAMENTO, "Em andamento",
            OrdemServico.Status.AGUARDANDO, "Aguardando", OrdemServico.Status.PRONTA, "Pronta",
            OrdemServico.Status.ENTREGUE, "Entregue", OrdemServico.Status.CANCELADA, "Cancelada");

    @Autowired
    private ItemClienteRepository itemRepository;

    @Autowired
    private com.storebase.repository.OficinaRepository oficinaRepository;

    @Autowired
    private com.storebase.repository.AssistenciaRepository assistenciaRepository;

    @Autowired
    private com.storebase.repository.SalaoRepository salaoRepository;

    @Autowired
    private EtapaOrdemRepository etapaRepository;

    @Autowired
    private ServicoRepository servicoRepository;

    /** Preguicoso: a comissao tambem consulta este servico. */
    @Autowired
    @Lazy
    private ComissaoService comissaoService;

    @Autowired
    private ModeloOrdemRepository modeloRepository;

    @Autowired
    private TempoOrdemRepository tempoRepository;

    @Autowired
    private ReservaRepository reservaRepository;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private BloqueioService bloqueioService;

    @Autowired
    private OrdemServicoRepository ordemRepository;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private FormaPagamentoService formaPagamentoService;

    @Autowired
    private VendaService vendaService;

    @Autowired
    private ContaReceberService contaReceberService;

    public List<OrdemServico> listar() {
        return ordemRepository.listar();
    }

    public OrdemServico buscar(int id) {
        return ordemRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Ordem de serviço não encontrada."));
    }

    /** Quem pode ser escolhido como responsavel: os funcionarios ativos desta empresa. */
    public List<OrdemServico.Tecnico> listarTecnicos() {
        return funcionarioRepository.listarTodos().stream()
                .filter(funcionario -> funcionario.isAtivo() && funcionario.entraNa(Contexto.empresa()))
                .map(funcionario -> new OrdemServico.Tecnico(funcionario.getId(), funcionario.getNome()))
                .toList();
    }

    @Transactional
    public int abrir(OrdemServico.Entrada entrada, int funcionarioId) {
        conferirVinculoAssistencia(entrada.itemId(), 0);
        OrdemServico.Entrada ordem = preparar(entrada, null);
        int id = ordemRepository.inserir(ordem, funcionarioId);
        ordem.servicos().forEach(item -> ordemRepository.inserirServico(id, item));
        gravarPecas(id, ordem.itens(), Map.of());
        if (ordem.modeloId() != null) {
            modeloRepository.buscar(ordem.modeloId())
                    .orElseThrow(() -> new IllegalArgumentException("Modelo não encontrado."))
                    .conferencia().forEach(texto -> modeloRepository.incluirConferencia(id, texto));
        }
        auditoria.registrarCadastro(Entidade.ORDEM_SERVICO, id);
        ordemRepository.anotar(id, funcionarioId, "Ordem aberta");
        return id;
    }

    @Transactional
    public void atualizar(int id, OrdemServico.Entrada entrada, int funcionarioId) {
        ordemRepository.travar(id);
        OrdemServico atual = buscarAberta(id);
        if ((!java.util.Objects.equals(entrada.clienteId(), atual.clienteId())
                || entrada.itemId() != null) && oficinaRepository.ordemDaOficina(id)) {
            throw new IllegalArgumentException("O cliente e o vínculo do veículo de uma ordem de oficina não podem ser trocados.");
        }
        if (salaoRepository.ordemDoSalao(id) && (!java.util.Objects.equals(entrada.clienteId(), atual.clienteId())
                || !java.util.Objects.equals(entrada.tecnicoId(), atual.tecnicoId()) || entrada.itemId() != null)) {
            throw new IllegalArgumentException("O cliente e o profissional da ordem do salão não podem ser trocados.");
        }
        boolean daAssistencia = assistenciaRepository.ordemDaAssistencia(id);
        if (daAssistencia && (!java.util.Objects.equals(entrada.clienteId(), atual.clienteId())
                || !java.util.Objects.equals(entrada.itemId(), atual.itemId()))) {
            throw new IllegalArgumentException("O cliente e o equipamento da ordem de assistência não podem ser trocados.");
        }
        if (!java.util.Objects.equals(entrada.itemId(), atual.itemId())) conferirVinculoAssistencia(entrada.itemId(), id);
        OrdemServico.Entrada ordem = preparar(entrada, atual);
        Map<Integer, BigDecimal> combinados = new HashMap<>();
        atual.itens().forEach(peca -> combinados.put(peca.produtoId(), peca.precoUnitario()));
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ORDEM_SERVICO, id);
        ordemRepository.atualizar(id, ordem);
        ordemRepository.removerPecas(id);
        gravarPecas(id, ordem.itens(), combinados);
        ordemRepository.removerServicos(id);
        ordem.servicos().forEach(item -> ordemRepository.inserirServico(id, item));
        reservaRepository.apararOrdem(id);
        conferirAprovacao(atual, funcionarioId);
        auditoria.registrar(antes);
        // Uma edição da OS torna o último teste/liberação obsoleto. Exige nova verificação.
        if (daAssistencia && assistenciaRepository.ultimoResultado(id).map(com.storebase.model.Assistencia.Resultado::libera).orElse(false)) {
            int teste = assistenciaRepository.registrarTeste(id, com.storebase.model.Assistencia.Resultado.INVALIDADO,
                    "Ordem de serviço alterada após a liberação.", funcionarioId);
            auditoria.registrarCadastro(Entidade.TESTE_ASSISTENCIA, teste);
            ordemRepository.anotar(id, funcionarioId, "Teste da assistência invalidado pela edição da ordem");
            if (atual.status() == OrdemServico.Status.PRONTA) mudarStatus(id, OrdemServico.Status.EM_ANDAMENTO, funcionarioId);
        }
    }

    private void conferirVinculoAssistencia(Integer itemId, int ordem) {
        if (itemId == null) return;
        itemRepository.travar(itemId);
        if (assistenciaRepository.assistenciaAberta(itemId, ordem)) {
            throw new IllegalArgumentException("O equipamento já está em um atendimento de assistência aberto.");
        }
    }

    private void conferirTesteAssistencia(int id) {
        if (assistenciaRepository.ordemDaAssistencia(id)
                && !assistenciaRepository.ultimoResultado(id).map(com.storebase.model.Assistencia.Resultado::libera).orElse(false)) {
            throw new IllegalArgumentException("Registre o teste aprovado ou a dispensa justificada na Assistência técnica antes de concluir.");
        }
    }

    /** O cliente respondeu a outro valor: a resposta dele nao vale para o novo. */
    private void conferirAprovacao(OrdemServico antes, int funcionarioId) {
        if (antes.detalhes().aprovacao() != OrdemServico.Aprovacao.PENDENTE
                && buscar(antes.id()).getTotal().compareTo(antes.getTotal()) != 0) {
            ordemRepository.responder(antes.id(), OrdemServico.Aprovacao.PENDENTE, null);
            ordemRepository.anotar(antes.id(), funcionarioId,
                    "O valor mudou: o orçamento voltou a aguardar aprovação");
        }
    }

    /**
     * Soma uma linha a mao de obra, como o deslocamento da visita ou o tempo gasto. A mao de obra digitada em um
     * valor so vira a primeira linha, para nao se perder.
     */
    void lancarServico(int id, String descricao, BigDecimal preco, int funcionarioId) {
        OrdemServico atual = buscarAberta(id);
        BigDecimal total = Dinheiro.arredondar(atual.valorServico().add(preco));
        if (total.compareTo(MAIOR_VALOR) > 0 || preco.compareTo(MAIOR_PRECO) > 0) {
            throw new IllegalArgumentException("Valor da mão de obra inválido.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ORDEM_SERVICO, id);
        if (atual.servicos().isEmpty() && atual.valorServico().signum() > 0) {
            ordemRepository.inserirServico(id,
                    new OrdemServico.ItemServico(null, "Mão de obra", 1, atual.valorServico(), null, null));
        }
        ordemRepository.inserirServico(id, new OrdemServico.ItemServico(null, descricao, 1, preco, null, null));
        ordemRepository.atualizarValorServico(id, total);
        ordemRepository.anotar(id, funcionarioId, TextoUtil.limitar("Lançado na mão de obra: " + descricao, 200));
        conferirAprovacao(atual, funcionarioId);
        auditoria.registrar(antes);
    }

    /** Anota se o cliente aprovou o orcamento e quem respondeu. */
    @Transactional
    public void responder(int id, OrdemServico.Resposta resposta, int funcionarioId) {
        ordemRepository.travar(id);
        OrdemServico ordem = buscarAberta(id);
        String por = TextoUtil.limitar(resposta.por(), 80);
        if (por == null) {
            por = TextoUtil.limitar(ordem.cliente(), 80);
        }
        ordemRepository.responder(id,
                resposta.aprovado() ? OrdemServico.Aprovacao.APROVADO : OrdemServico.Aprovacao.RECUSADO, por);
        ordemRepository.anotar(id, funcionarioId,
                TextoUtil.limitar("Orçamento " + (resposta.aprovado() ? "aprovado" : "recusado") + " por " + por, 200));
    }

    public List<OrdemServico.Historico> historico(int id) {
        buscar(id);
        return ordemRepository.historico(id);
    }

    /** Entregar passa pela cobranca; aqui ficam os outros passos. */
    @Transactional
    public void mudarStatus(int id, OrdemServico.Status status, int funcionarioId) {
        if (status == null || status == OrdemServico.Status.ENTREGUE) {
            throw new IllegalArgumentException("Situação inválida. Para entregar, use a entrega da ordem.");
        }
        ordemRepository.travar(id);
        if (status == OrdemServico.Status.PRONTA) conferirTesteAssistencia(id);
        if (buscarAberta(id).status() != status) {
            AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ORDEM_SERVICO, id);
            ordemRepository.mudarStatus(id, status, funcionarioId);
            if (status.encerrada()) {
                encerrarExecucao(id);
            }
            auditoria.registrar(antes);
            ordemRepository.anotar(id, funcionarioId, "Situação: " + NOMES.get(status));
        }
    }

    /** Muda para uma etapa da empresa; a situacao da ordem passa a ser a da etapa. */
    @Transactional
    public void mudarEtapa(int id, int etapaId, int funcionarioId) {
        EtapaOrdem etapa = etapaRepository.listar().stream().filter(e -> e.id() == etapaId).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Etapa não encontrada."));
        ordemRepository.travar(id);
        OrdemServico ordem = buscarAberta(id);
        if (ordem.status() != etapa.situacao()) {
            mudarStatus(id, etapa.situacao(), funcionarioId);
        }
        ordemRepository.mudarEtapa(id, etapaId);
        ordemRepository.anotar(id, funcionarioId, TextoUtil.limitar("Etapa: " + etapa.nome(), 200));
    }

    /**
     * Entrega ao cliente: as pecas viram uma venda, que baixa o estoque e entra no caixa e nos relatorios, e a mao de
     * obra vira conta a receber. Tudo na mesma transacao: se uma parte falhar, nada muda.
     */
    @Transactional
    public OrdemServico entregar(int id, OrdemServico.Entrega entrega, int funcionarioId) {
        ordemRepository.travar(id);
        OrdemServico ordem = buscarAberta(id);
        conferirTesteAssistencia(id);
        // A reserva desta ordem sai antes da venda, que e quem leva as pecas.
        encerrarExecucao(id);
        Integer vendaId = ordem.itens().isEmpty() ? null : venderPecas(ordem, entrega, funcionarioId);
        Integer contaId = ordem.valorServico().signum() == 0 ? null : cobrarServico(ordem, entrega, funcionarioId);
        ordemRepository.ligarCobranca(id, vendaId, contaId);
        ordemRepository.mudarStatus(id, OrdemServico.Status.ENTREGUE, funcionarioId);
        ordemRepository.anotar(id, funcionarioId, "Entregue ao cliente");
        OrdemServico entregue = buscar(id);
        comissaoService.gerar(entregue);
        return entregue;
    }

    private int venderPecas(OrdemServico ordem, OrdemServico.Entrega entrega, int funcionarioId) {
        if (entrega.formaPagamento() == null) {
            throw new IllegalArgumentException("Escolha a forma de pagamento.");
        }
        int parcelas = entrega.parcelas() == null ? 1 : entrega.parcelas();
        formaPagamentoService.validar(entrega.formaPagamento(), parcelas);

        Cliente cliente = new Cliente();
        cliente.setId(ordem.clienteId());
        Funcionario funcionario = new Funcionario();
        funcionario.setId(funcionarioId);
        Venda venda = new Venda(cliente, funcionario);
        venda.setFormaPagamento(entrega.formaPagamento());
        venda.setParcelas(parcelas);
        venda.setObservacoes("Peças da ordem de serviço " + codigo(ordem.id()));
        for (OrdemServico.Peca peca : ordem.itens()) {
            Produto produto = new Produto();
            produto.setId(peca.produtoId());
            produto.setPrecoVenda(peca.precoUnitario());
            venda.getItens().add(new ItemVenda(produto, peca.quantidade()));
        }
        // Vale o preco combinado na ordem, como na conversao de um orcamento.
        vendaService.registrarVendaDeOrcamento(venda, false, entrega.impostosSomados());
        return venda.getId();
    }

    private int cobrarServico(OrdemServico ordem, OrdemServico.Entrega entrega, int funcionarioId) {
        LocalDate vencimento = entrega.maoDeObraRecebida() || entrega.vencimento() == null
                ? LocalDate.now() : entrega.vencimento();
        if (!entrega.maoDeObraRecebida()) {
            bloqueioService.conferirAPrazo(ordem.clienteId(), ordem.valorServico(), funcionarioId,
                    "mão de obra em aberto");
        }
        String descricao = "Ordem de serviço " + codigo(ordem.id()) + ", mão de obra";
        int contaId = contaReceberService.lancarDebito(new ContaReceber.Debito(ordem.clienteId(), descricao,
                ordem.valorServico(), 1, vencimento, 30), funcionarioId).get(0);
        if (entrega.maoDeObraRecebida()) {
            contaReceberService.baixar(new Baixa.Pedido(entrega.formaPagamento(),
                    List.of(new Baixa.Item(contaId, ordem.valorServico(), BigDecimal.ZERO, BigDecimal.ZERO))),
                    funcionarioId);
        }
        return contaId;
    }

    private void encerrarExecucao(int id) {
        tempoRepository.pararTodos(id);
        reservaRepository.liberarOrdem(id);
    }

    OrdemServico buscarAberta(int id) {
        OrdemServico ordem = buscar(id);
        if (ordem.status().encerrada()) {
            throw new IllegalArgumentException("Esta ordem já foi " + (ordem.status() == OrdemServico.Status.ENTREGUE
                    ? "entregue" : "cancelada") + " e não muda mais.");
        }
        return ordem;
    }

    /** @param atual nulo na ordem nova */
    private OrdemServico.Entrada preparar(OrdemServico.Entrada entrada, OrdemServico atual) {
        if (entrada.clienteId() == null) {
            throw new IllegalArgumentException("Escolha o cliente.");
        }
        clienteService.buscarPorId(entrada.clienteId());
        // Quem ja estava na ordem continua, mesmo que o item tenha sido excluido depois.
        if (entrada.itemId() != null && (atual == null || !entrada.itemId().equals(atual.itemId())
                || entrada.clienteId() != atual.clienteId())
                && !itemRepository.doCliente(entrada.itemId(), entrada.clienteId())) {
            throw new IllegalArgumentException("Este item não é do cliente escolhido.");
        }
        String equipamento = TextoUtil.limitar(entrada.equipamento(), 160);
        if (equipamento == null) {
            throw new IllegalArgumentException("Informe o equipamento ou o serviço pedido.");
        }
        String defeito = TextoUtil.limitar(entrada.defeito(), 1000);
        if (defeito == null) {
            throw new IllegalArgumentException("Descreva o defeito ou o que precisa ser feito.");
        }
        // Quem ja era responsavel continua, mesmo que tenha sido desativado depois.
        if (entrada.tecnicoId() != null && (atual == null || !entrada.tecnicoId().equals(atual.tecnicoId()))
                && listarTecnicos().stream().noneMatch(tecnico -> tecnico.id() == entrada.tecnicoId())) {
            throw new IllegalArgumentException("Escolha um funcionário ativo como responsável.");
        }
        List<OrdemServico.ItemServico> servicos = servicos(entrada.servicos());
        BigDecimal valor = servicos.isEmpty() ? Dinheiro.arredondar(entrada.valorServico())
                : Dinheiro.somar(servicos, OrdemServico.ItemServico::getSubtotal);
        if (valor.signum() < 0 || valor.compareTo(MAIOR_VALOR) > 0) {
            throw new IllegalArgumentException("Valor da mão de obra inválido.");
        }
        List<OrdemServico.ItemEntrada> itens = entrada.itens() == null ? List.of() : entrada.itens();
        Set<Integer> produtos = new HashSet<>();
        for (OrdemServico.ItemEntrada item : itens) {
            if (item.produtoId() == null || item.quantidade() == null || item.quantidade().signum() <= 0) {
                throw new IllegalArgumentException("A quantidade de cada peça deve ser maior que zero.");
            }
            if (!produtos.add(item.produtoId())) {
                throw new IllegalArgumentException("A mesma peça aparece duas vezes.");
            }
        }
        itens = itens.stream().map(i -> new OrdemServico.ItemEntrada(i.produtoId(), Quantidade.aceitar(i.quantidade()))).toList();
        return new OrdemServico.Entrada(entrada.clienteId(), equipamento, defeito,
                TextoUtil.limitar(entrada.servico(), 1000), TextoUtil.limitar(entrada.observacoes(), 1000),
                entrada.tecnicoId(), entrada.previsao(), valor, itens,
                TextoUtil.limitar(entrada.marcaModelo(), 80), TextoUtil.limitar(entrada.numeroSerie(), 60),
                TextoUtil.limitar(entrada.acessorios(), 500),
                entrada.prioridade() == null ? OrdemServico.Prioridade.NORMAL : entrada.prioridade(),
                garantia(entrada.garantiaDias()), TextoUtil.limitar(entrada.laudo(), 2000), servicos, entrada.modeloId(),
                entrada.itemId());
    }

    static Integer garantia(Integer dias) {
        if (dias != null && (dias < 0 || dias > 3650)) {
            throw new IllegalArgumentException("A garantia deve ficar entre 0 e 3650 dias.");
        }
        return dias;
    }

    List<OrdemServico.ItemServico> servicos(List<OrdemServico.ItemServico> itens) {
        if (itens == null) {
            return List.of();
        }
        return itens.stream().map(item -> {
            String descricao = TextoUtil.limitar(item.descricao(), 200);
            if (descricao == null || item.quantidade() <= 0) {
                throw new IllegalArgumentException("Cada serviço precisa de descrição e quantidade maior que zero.");
            }
            BigDecimal preco = Dinheiro.arredondar(item.precoUnitario());
            if (preco.signum() < 0 || preco.compareTo(MAIOR_PRECO) > 0) {
                throw new IllegalArgumentException("Preço do serviço " + descricao + " inválido.");
            }
            if (item.servicoId() != null && !servicoRepository.existe(item.servicoId())) {
                throw new IllegalArgumentException("Serviço não encontrado na tabela.");
            }
            return new OrdemServico.ItemServico(item.servicoId(), descricao, item.quantidade(), preco,
                    ServicoService.codigo(item.codigo()), ServicoService.aliquota(item.aliquotaIss()));
        }).toList();
    }

    private void gravarPecas(int ordemId, List<OrdemServico.ItemEntrada> itens, Map<Integer, BigDecimal> combinados) {
        for (OrdemServico.ItemEntrada item : itens) {
            BigDecimal preco = combinados.get(item.produtoId());
            if (preco == null) {
                preco = produtoService.buscarAtivoPorId(item.produtoId()).getPrecoVigente();
            }
            ordemRepository.inserirPeca(ordemId, item.produtoId(), item.quantidade(), preco);
        }
    }

    private static String codigo(int id) {
        return String.format("%06d", id);
    }
}
