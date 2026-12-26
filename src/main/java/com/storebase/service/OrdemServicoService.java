package com.storebase.service;

import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Baixa;
import com.storebase.model.Cliente;
import com.storebase.model.ContaReceber;
import com.storebase.model.Funcionario;
import com.storebase.model.ItemVenda;
import com.storebase.model.OrdemServico;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.repository.OrdemServicoRepository;
import com.storebase.util.Contexto;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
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
        OrdemServico.Entrada ordem = preparar(entrada, null);
        int id = ordemRepository.inserir(ordem, funcionarioId);
        gravarPecas(id, ordem.itens(), Map.of());
        auditoria.registrarCadastro(Entidade.ORDEM_SERVICO, id);
        return id;
    }

    @Transactional
    public void atualizar(int id, OrdemServico.Entrada entrada) {
        ordemRepository.travar(id);
        OrdemServico atual = buscarAberta(id);
        OrdemServico.Entrada ordem = preparar(entrada, atual);
        Map<Integer, BigDecimal> combinados = new HashMap<>();
        atual.itens().forEach(peca -> combinados.put(peca.produtoId(), peca.precoUnitario()));
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ORDEM_SERVICO, id);
        ordemRepository.atualizar(id, ordem);
        ordemRepository.removerPecas(id);
        gravarPecas(id, ordem.itens(), combinados);
        auditoria.registrar(antes);
    }

    /** Entregar passa pela cobranca; aqui ficam os outros passos. */
    @Transactional
    public void mudarStatus(int id, OrdemServico.Status status, int funcionarioId) {
        if (status == null || status == OrdemServico.Status.ENTREGUE) {
            throw new IllegalArgumentException("Situação inválida. Para entregar, use a entrega da ordem.");
        }
        ordemRepository.travar(id);
        buscarAberta(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ORDEM_SERVICO, id);
        ordemRepository.mudarStatus(id, status, funcionarioId);
        auditoria.registrar(antes);
    }

    /**
     * Entrega ao cliente: as pecas viram uma venda, que baixa o estoque e entra no caixa e nos relatorios, e a mao de
     * obra vira conta a receber. Tudo na mesma transacao: se uma parte falhar, nada muda.
     */
    @Transactional
    public OrdemServico entregar(int id, OrdemServico.Entrega entrega, int funcionarioId) {
        ordemRepository.travar(id);
        OrdemServico ordem = buscarAberta(id);
        Integer vendaId = ordem.itens().isEmpty() ? null : venderPecas(ordem, entrega, funcionarioId);
        Integer contaId = ordem.valorServico().signum() == 0 ? null : cobrarServico(ordem, entrega, funcionarioId);
        ordemRepository.ligarCobranca(id, vendaId, contaId);
        ordemRepository.mudarStatus(id, OrdemServico.Status.ENTREGUE, funcionarioId);
        return buscar(id);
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

    private OrdemServico buscarAberta(int id) {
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
        BigDecimal valor = Dinheiro.arredondar(entrada.valorServico());
        if (valor.signum() < 0 || valor.compareTo(MAIOR_VALOR) > 0) {
            throw new IllegalArgumentException("Valor da mão de obra inválido.");
        }
        List<OrdemServico.ItemEntrada> itens = entrada.itens() == null ? List.of() : entrada.itens();
        Set<Integer> produtos = new HashSet<>();
        for (OrdemServico.ItemEntrada item : itens) {
            if (item.produtoId() == null || item.quantidade() <= 0) {
                throw new IllegalArgumentException("A quantidade de cada peça deve ser maior que zero.");
            }
            if (!produtos.add(item.produtoId())) {
                throw new IllegalArgumentException("A mesma peça aparece duas vezes.");
            }
        }
        return new OrdemServico.Entrada(entrada.clienteId(), equipamento, defeito,
                TextoUtil.limitar(entrada.servico(), 1000), TextoUtil.limitar(entrada.observacoes(), 1000),
                entrada.tecnicoId(), entrada.previsao(), valor, itens);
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
