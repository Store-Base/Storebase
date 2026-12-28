package com.storebase.service;

import com.storebase.repository.BancoRepository;
import com.storebase.repository.DevolucaoFornecedorRepository;
import com.storebase.repository.FeriadoRepository;
import com.storebase.model.Baixa;
import com.storebase.model.Caixa;
import com.storebase.model.ContaPagar;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ContaPagarRepository;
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
public class ContaPagarService {

    /** Baixa paga com o credito de uma devolucao: nao e dinheiro e nao passa pelo caixa. */
    public static final String CREDITO_FORNECEDOR = "CREDITO_FORNECEDOR";

    @Autowired
    private DevolucaoFornecedorRepository devolucaoRepository;

    @Autowired
    private FeriadoRepository feriados;

    @Autowired
    private ContaPagarRepository contaRepository;

    @Autowired
    private FornecedorService fornecedorService;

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
    private DespesaFixaService despesaFixaService;

    @Autowired
    private AprovacaoContaService aprovacaoService;

    public List<ContaPagar> listar() {
        despesaFixaService.lancarPendentes();
        return contaRepository.listar();
    }

    public List<Baixa> listarBaixas(int contaId) {
        buscar(contaId);
        return contaRepository.listarBaixas(contaId);
    }

    @Transactional
    /** @return o id da primeira parcela */
    public int cadastrar(ContaPagar.Nova conta, int funcionarioId) {
        if (conta.fornecedorId() != null) {
            fornecedorService.buscar(conta.fornecedorId());
        }
        String descricao = TextoUtil.limitar(conta.descricao(), 160);
        if (descricao == null) {
            throw new IllegalArgumentException("Descreva a conta.");
        }
        Plano plano = Plano.de(conta.valor(), conta.parcelas(), conta.primeiroVencimento(), conta.intervaloDias());
        planoService.conferirTipo(conta.planoContaId());
        LocalDate competencia = PlanoContaService.mes(conta.competencia());
        int primeira = 0;
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < plano.valores().size(); i++) {
            int id = contaRepository.inserir(conta.fornecedorId(), null, descricao, i + 1, plano.valores().size(),
                    plano.valores().get(i), feriados.diaUtil(plano.vencimento(i)), funcionarioId);
            planoService.classificarContaPagar(id, conta.planoContaId(), competencia);
            primeira = i == 0 ? id : primeira;
            ids.add(id);
        }
        aprovacaoService.aoLancar(ids, Dinheiro.arredondar(conta.valor()), descricao, funcionarioId);
        return primeira;
    }

    /** Parcelas de uma nota que deu entrada. Roda na transacao da entrada. */
    public void gerarDaEntrada(int entradaId, int fornecedorId, String numeroNota, List<ContaPagar.Parcela> parcelas,
                               int funcionarioId) {
        if (parcelas == null || parcelas.isEmpty()) {
            return;
        }
        if (parcelas.size() > Parcelas.MAXIMO) {
            throw new IllegalArgumentException("O número de parcelas deve ficar entre 1 e " + Parcelas.MAXIMO + ".");
        }
        List<Integer> ids = new ArrayList<>();
        BigDecimal total = Dinheiro.ZERO;
        for (int i = 0; i < parcelas.size(); i++) {
            ContaPagar.Parcela parcela = parcelas.get(i);
            if (parcela.vencimento() == null || Dinheiro.arredondar(parcela.valor()).signum() <= 0) {
                throw new IllegalArgumentException("Informe o vencimento e o valor de cada parcela da nota.");
            }
            ids.add(contaRepository.inserir(fornecedorId, entradaId, "Nota " + numeroNota, i + 1, parcelas.size(),
                    Dinheiro.arredondar(parcela.valor()), parcela.vencimento(), funcionarioId));
            total = total.add(Dinheiro.arredondar(parcela.valor()));
        }
        aprovacaoService.aoLancar(ids, total, "Nota " + numeroNota, funcionarioId);
    }

    @Transactional
    public void baixar(Baixa.Pedido pedido, int funcionarioId) {
        formaPagamentoService.validarBaixa(pedido.formaPagamento());
        if (pedido.contaBancariaId() != null) {
            if ("DINHEIRO".equals(pedido.formaPagamento())) {
                throw new IllegalArgumentException("Dinheiro fica no caixa: não escolha conta bancária.");
            }
            bancoService.ativa(pedido.contaBancariaId());
        }
        LocalDate hoje = LocalDate.now();
        LocalDate data = pedido.data() == null || pedido.data().equals(hoje) ? null : pedido.data();
        if (data != null) {
            if (data.isAfter(hoje)) {
                throw new IllegalArgumentException("A data do pagamento não pode ser no futuro.");
            }
            if ("DINHEIRO".equals(pedido.formaPagamento())) {
                throw new IllegalArgumentException("Dinheiro sai do caixa de hoje: não mude a data.");
            }
        }
        for (Baixa.Item item : Plano.conferirItens(pedido)) {
            ContaPagar conta = buscar(item.contaId());
            aprovacaoService.conferirPagavel(conta);
            Baixa.Item baixa = Plano.completar(item, conta.saldo(), conta.descricao());
            if (contaRepository.pagar(conta.id(), baixa.valor()) == 0) {
                throw new IllegalArgumentException("A conta \"" + conta.descricao() + "\" mudou. Atualize a lista.");
            }
            contaRepository.inserirBaixa(conta.id(), baixa, pedido.formaPagamento(), funcionarioId, data);
            if (pedido.contaBancariaId() != null) {
                bancoRepository.gravarContaDaUltimaBaixa("conta_pagar_id", conta.id(), pedido.contaBancariaId());
            }
            BigDecimal dinheiro = baixa.valor().add(baixa.juros()).subtract(baixa.desconto()).negate();
            if (data == null) {
                caixaService.registrarBaixa(Caixa.Tipo.PAGAMENTO, pedido.formaPagamento(), dinheiro, funcionarioId,
                        nome(conta), pedido.contaBancariaId());
            } else {
                // Pagamento de outro dia entra so no extrato do banco: o caixa de hoje nao participou dele.
                bancoService.registrar(Caixa.Tipo.PAGAMENTO, pedido.formaPagamento(), Dinheiro.arredondar(dinheiro),
                        null, pedido.contaBancariaId(), funcionarioId, TextoUtil.limitar(nome(conta), 255), data);
            }
        }
    }

    @Transactional
    public void estornar(long baixaId, int funcionarioId) {
        Baixa baixa = contaRepository.buscarBaixa(baixaId)
                .orElseThrow(() -> new IllegalArgumentException("Baixa não encontrada."));
        ContaPagar conta = buscar(baixa.contaId());
        if (!contaRepository.estornarBaixa(baixaId)) {
            throw new IllegalArgumentException("Esta baixa já foi estornada.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONTA_PAGAR, conta.id());
        contaRepository.desfazerPagamento(conta.id(), baixa.valor());
        auditoria.registrar(antes);
        if (CREDITO_FORNECEDOR.equals(baixa.formaPagamento())) {
            devolucaoRepository.lancarCredito(conta.fornecedorId(), baixa.valor(), null, conta.id(), funcionarioId);
            return;
        }
        caixaService.registrarBaixa(Caixa.Tipo.PAGAMENTO, baixa.formaPagamento(), baixa.dinheiro(), funcionarioId,
                "Estorno: " + nome(conta), bancoRepository.contaDaBaixa(baixaId));
    }

    /** Para a conta que o proprio sistema lancou e vai refazer. Conta paga ou ja cancelada nao muda. */
    public void cancelarSeAberta(int id) {
        contaRepository.cancelar(id);
    }

    @Transactional
    public void cancelar(int id) {
        ContaPagar conta = buscar(id);
        if (conta.valorPago().signum() > 0) {
            throw new IllegalArgumentException("Esta conta já tem pagamento. Estorne as baixas antes.");
        }
        if (contaRepository.faturaDeCartao(id)) {
            throw new IllegalArgumentException("Esta conta é a fatura de um cartão. Reabra a fatura na tela "
                    + "Cartão da empresa.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONTA_PAGAR, id);
        contaRepository.cancelar(id);
        auditoria.registrar(antes);
    }

    private static String nome(ContaPagar conta) {
        return (conta.fornecedor() == null ? "" : conta.fornecedor() + ": ") + conta.descricao();
    }

    private ContaPagar buscar(int id) {
        return contaRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Conta a pagar não encontrada com id: " + id));
    }
}
