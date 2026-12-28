package com.storebase.service;

import com.storebase.model.Baixa;
import com.storebase.model.Caixa;
import com.storebase.model.ContaReceber;
import com.storebase.repository.BancoRepository;
import com.storebase.repository.FeriadoRepository;
import com.storebase.model.FormaPagamento;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ContaReceberRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.Parcelas;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class ContaReceberService {

    @Autowired
    private ContaReceberRepository contaRepository;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private FormaPagamentoService formaPagamentoService;

    @Autowired
    private CaixaService caixaService;

    @Autowired
    private BancoService bancoService;

    @Autowired
    private BancoRepository bancoRepository;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private PlanoContaService planoService;

    @Autowired
    private IndicacaoService indicacaoService;

    @Autowired
    private FeriadoRepository feriados;

    @Autowired
    private AssinaturaService assinaturaService;

    public List<ContaReceber> listar() {
        assinaturaService.gerarCobrancasPendentes();
        return contaRepository.listar();
    }

    public List<Baixa> listarBaixas(int contaId) {
        buscar(contaId);
        return contaRepository.listarBaixas(contaId);
    }

    /** @return o id de cada parcela, na ordem */
    @Transactional
    public List<Integer> lancarDebito(ContaReceber.Debito debito, int funcionarioId) {
        if (debito.clienteId() == null) {
            throw new IllegalArgumentException("Escolha o cliente.");
        }
        clienteService.buscarPorId(debito.clienteId());
        String descricao = TextoUtil.limitar(debito.descricao(), 160);
        if (descricao == null) {
            throw new IllegalArgumentException("Descreva o débito.");
        }
        Plano plano = Plano.de(debito.valor(), debito.parcelas(), debito.primeiroVencimento(), debito.intervaloDias());
        planoService.conferirTipo(debito.planoContaId());
        LocalDate competencia = PlanoContaService.mes(debito.competencia());
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < plano.valores().size(); i++) {
            int id = contaRepository.inserir(debito.clienteId(), null, descricao, i + 1, plano.valores().size(),
                    plano.valores().get(i), feriados.diaUtil(plano.vencimento(i)), funcionarioId);
            planoService.classificarContaReceber(id, debito.planoContaId(), competencia);
            ids.add(id);
        }
        return ids;
    }

    /** Contas de uma venda a prazo. Roda na transacao da venda. */
    public void gerarDaVenda(int vendaId, int clienteId, BigDecimal valor, int parcelas, FormaPagamento forma,
                             int funcionarioId) {
        if (valor.signum() == 0) {
            return;
        }
        List<BigDecimal> valores = Parcelas.dividir(valor, parcelas);
        for (int i = 0; i < valores.size(); i++) {
            contaRepository.inserir(clienteId, vendaId, "Pedido de venda " + String.format("%06d", vendaId) + ", "
                    + forma.nome(), i + 1, valores.size(), valores.get(i),
                    feriados.diaUtil(LocalDate.now().plusDays((long) forma.diasPrazo() * (i + 1))), funcionarioId);
        }
    }

    /** O que falta de um pedido com sinal, numa conta que vence na entrega. */
    public void gerarRestante(int vendaId, int clienteId, BigDecimal valor, LocalDate vencimento, int funcionarioId) {
        contaRepository.inserir(clienteId, vendaId, "Pedido de venda " + String.format("%06d", vendaId)
                + ", restante na entrega", 1, 1, valor, vencimento, funcionarioId);
    }

    /**
     * Venda paga na hora: fatura e ja quita, numa conta so, mesmo com o cartao parcelado. Nao lanca no caixa, que
     * recebeu o dinheiro pela propria venda. Roda na transacao da venda.
     */
    public void faturarPaga(int vendaId, int clienteId, BigDecimal valor, int parcelas, String forma,
                            String nomeForma, int funcionarioId) {
        if (valor.signum() == 0) {
            return; // Paga inteira com o credito do cliente: nao ha o que faturar.
        }
        String descricao = "Pedido de venda " + String.format("%06d", vendaId) + ", " + nomeForma
                + (parcelas > 1 ? " em " + parcelas + "x" : "");
        int id = contaRepository.inserir(clienteId, vendaId, descricao, 1, 1, valor, LocalDate.now(), funcionarioId);
        contaRepository.quitarNaVenda(id, valor, forma, funcionarioId);
    }

    @Transactional
    public void baixar(Baixa.Pedido pedido, int funcionarioId) {
        if (pedido.data() != null) {
            throw new IllegalArgumentException("Só o pagamento aceita outra data.");
        }
        formaPagamentoService.validarBaixa(pedido.formaPagamento());
        if (pedido.contaBancariaId() != null) {
            if ("DINHEIRO".equals(pedido.formaPagamento())) {
                throw new IllegalArgumentException("Dinheiro fica no caixa: não escolha conta bancária.");
            }
            bancoService.ativa(pedido.contaBancariaId());
        }
        for (Baixa.Item item : Plano.conferirItens(pedido)) {
            receber(item, pedido.formaPagamento(), pedido.contaBancariaId(), funcionarioId);
        }
    }

    /**
     * Baixa de um boleto, manual ou pelo retorno. A forma e sempre BOLETO, mesmo que a empresa a tenha
     * desativado para vendas novas. Roda na transacao de quem chama.
     */
    void receberBoleto(Baixa.Item item, int contaBancariaId, int funcionarioId) {
        bancoService.ativa(contaBancariaId);
        receber(item, "BOLETO", contaBancariaId, funcionarioId);
    }

    private void receber(Baixa.Item item, String forma, Integer contaBancariaId, int funcionarioId) {
        ContaReceber conta = buscar(item.contaId());
        Baixa.Item baixa = Plano.completar(item, conta.saldo(), conta.descricao());
        if (contaRepository.pagar(conta.id(), baixa.valor()) == 0) {
            throw new IllegalArgumentException("A conta \"" + conta.descricao() + "\" mudou. Atualize a lista.");
        }
        contaRepository.inserirBaixa(conta.id(), baixa, forma, funcionarioId);
        if (contaBancariaId != null) {
            bancoRepository.gravarContaDaUltimaBaixa("conta_receber_id", conta.id(), contaBancariaId);
        }
        caixaService.registrarBaixa(Caixa.Tipo.RECEBIMENTO, forma,
                baixa.valor().add(baixa.juros()).subtract(baixa.desconto()), funcionarioId,
                conta.cliente() + ": " + conta.descricao(), contaBancariaId);
        indicacaoService.reavaliar(conta.vendaId(), funcionarioId);
    }

    /** Desfaz uma baixa lancada por engano: a conta volta a dever e o caixa devolve o valor. */
    @Transactional
    public void estornar(long baixaId, int funcionarioId) {
        Baixa baixa = contaRepository.buscarBaixa(baixaId)
                .orElseThrow(() -> new IllegalArgumentException("Baixa não encontrada."));
        ContaReceber conta = buscar(baixa.contaId());
        if ("Retenção na fonte".equals(baixa.formaPagamento())) {
            throw new IllegalArgumentException("Esta baixa é a retenção de uma nota de serviço. Cancele a nota.");
        }
        if (baixa.automatica()) {
            throw new IllegalArgumentException("Esta baixa é do próprio pedido de venda. Cancele ou devolva o pedido de venda.");
        }
        if (conta.cancelada()) {
            throw new IllegalArgumentException("A conta foi cancelada.");
        }
        if (!contaRepository.estornarBaixa(baixaId)) {
            throw new IllegalArgumentException("Esta baixa já foi estornada.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONTA_RECEBER, conta.id());
        contaRepository.desfazerPagamento(conta.id(), baixa.valor());
        auditoria.registrar(antes);
        caixaService.registrarBaixa(Caixa.Tipo.RECEBIMENTO, baixa.formaPagamento(), baixa.dinheiro().negate(),
                funcionarioId, "Estorno: " + conta.cliente() + ", " + conta.descricao(),
                bancoRepository.contaDaBaixa(baixaId));
        // A compra voltou a dever: o credito de quem indicou sai.
        indicacaoService.reavaliar(conta.vendaId(), funcionarioId);
    }

    /** So o debito lancado a mao e sem nada recebido. */
    @Transactional
    public void cancelar(int id) {
        ContaReceber conta = buscar(id);
        if (conta.vendaId() != null) {
            throw new IllegalArgumentException("Esta conta é de um pedido de venda. Cancele ou devolva o pedido de venda.");
        }
        if (conta.valorPago().signum() > 0) {
            throw new IllegalArgumentException("Esta conta já tem recebimento. Estorne as baixas antes.");
        }
        if (conta.faturaId() != null) {
            throw new IllegalArgumentException("Esta conta está numa fatura. Cancele a fatura antes.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONTA_RECEBER, id);
        contaRepository.cancelar(id);
        auditoria.registrar(antes);
    }

    public List<ContaReceber> listarDaVenda(int vendaId) {
        return contaRepository.listarDaVenda(vendaId);
    }

    /** Venda cancelada: as contas dela deixam de valer. Devolve o dinheiro que ja tinha entrado. */
    public BigDecimal cancelarDaVenda(List<ContaReceber> contas) {
        BigDecimal recebido = Dinheiro.ZERO;
        for (ContaReceber conta : contas) {
            recebido = recebido.add(Dinheiro.somar(contaRepository.listarBaixas(conta.id()).stream()
                    .filter(baixa -> !baixa.estornada()).toList(), Baixa::dinheiro));
            contaRepository.cancelar(conta.id());
        }
        return recebido;
    }

    /** Devolucao de venda a prazo: abate o que falta pagar, da ultima parcela para a primeira. */
    public void abater(List<ContaReceber> contas, BigDecimal valor) {
        BigDecimal restante = valor;
        for (int i = contas.size() - 1; i >= 0 && restante.signum() > 0; i--) {
            BigDecimal parte = restante.min(contas.get(i).saldo());
            if (parte.signum() > 0) {
                contaRepository.abater(contas.get(i).id(), parte);
                restante = restante.subtract(parte);
            }
        }
    }

    ContaReceber buscar(int id) {
        return contaRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Conta a receber não encontrada com id: " + id));
    }
}
