package com.storebase.service;

import java.math.BigDecimal;
import com.storebase.model.Caixa;
import com.storebase.model.Caixa.Forma;
import com.storebase.model.Caixa.Tipo;
import com.storebase.model.FormaPagamento;
import com.storebase.model.Venda;
import com.storebase.repository.CaixaRepository;
import com.storebase.repository.CaixaRepository.Dados;
import com.storebase.repository.CaixaRepository.Soma;
import com.storebase.repository.ConfiguracaoVendaRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Function;

/**
 * Caixa da loja, um aberto por vez. So existe com o regime de caixa ligado nas configuracoes. Venda, devolucao e
 * cancelamento entram sozinhos no caixa aberto; sem nenhum aberto, seguem sem ele.
 */
@Service
public class CaixaService {

    private static final String DINHEIRO = "DINHEIRO";
    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("9999999.99");

    @Autowired
    private CaixaRepository caixaRepository;

    @Autowired
    private ConfiguracaoVendaRepository configuracaoRepository;

    @Autowired
    private FormaPagamentoService formaPagamentoService;

    @Autowired
    private BloqueioService bloqueioService;

    @Autowired
    private BancoService bancoService;

    public Optional<Caixa> buscarAberto() {
        return caixaRepository.buscarAberto().map(this::detalhar);
    }

    public boolean temCaixaAberto() {
        return caixaRepository.buscarAberto().isPresent();
    }

    public Caixa buscarPorId(int id) {
        return caixaRepository.buscar(id).map(this::detalhar)
                .orElseThrow(() -> new IllegalArgumentException("Caixa não encontrado com id: " + id));
    }

    @Transactional
    public Caixa abrir(BigDecimal valor, int funcionarioId) {
        if (!configuracaoRepository.regimeCaixa()) {
            throw new IllegalArgumentException("O regime de caixa está desligado nas Configurações.");
        }
        if (caixaRepository.abrir(conferirValor(valor, true), funcionarioId) == 0) {
            throw new IllegalArgumentException("Já existe um caixa aberto. Feche esse caixa antes de abrir outro.");
        }
        return aberto();
    }

    /** Reforco ou retirada de dinheiro. O valor vem sempre positivo. */
    @Transactional
    public Caixa movimentar(Tipo tipo, BigDecimal valor, String motivo, int funcionarioId) {
        if (tipo != Tipo.REFORCO && tipo != Tipo.RETIRADA) {
            throw new IllegalArgumentException("Escolha reforço ou retirada.");
        }
        BigDecimal arredondado = conferirValor(valor, false);
        String texto = TextoUtil.limitar(motivo, 255);
        if (texto == null) {
            throw new IllegalArgumentException("Informe o motivo.");
        }
        int id = travarParaMudar();
        if (tipo == Tipo.RETIRADA) {
            BigDecimal disponivel = buscarPorId(id).valorEsperado();
            if (arredondado.compareTo(disponivel) > 0) {
                throw new IllegalArgumentException("A retirada passa do dinheiro do caixa, que é de "
                        + Dinheiro.formatar(disponivel) + ".");
            }
            bloqueioService.conferirSangria(arredondado, funcionarioId);
        }
        caixaRepository.movimentar(id, tipo, DINHEIRO, tipo == Tipo.RETIRADA ? arredondado.negate() : arredondado,
                null, null, funcionarioId, texto);
        return buscarPorId(id);
    }

    @Transactional
    public Caixa fechar(BigDecimal contado, String observacao, int funcionarioId) {
        BigDecimal arredondado = conferirValor(contado, true);
        String texto = TextoUtil.limitar(observacao, 255);
        int id = travarParaMudar();
        caixaRepository.fechar(id, buscarPorId(id).valorEsperado(), arredondado, texto, funcionarioId);
        return buscarPorId(id);
    }

    /** O que foi pago com credito do cliente nao passa pelo caixa. Roda na transacao da venda. */
    public void registrarVenda(Venda venda) {
        if (venda.getSinal() != null) {
            lancar(Tipo.VENDA, venda.getSinal().formaPagamento(), venda.getSinal().valor(), venda.getId(), null,
                    venda.getFuncionario().getId(), "Sinal");
            return; // O restante entra na baixa da conta.
        }
        if (formaPagamentoService.buscarAPrazo(venda.getFormaPagamento()).isPresent()) {
            return; // O dinheiro da venda a prazo entra na baixa da conta.
        }
        if (!venda.getPagamentos().isEmpty()) {
            venda.getPagamentos().forEach(parte -> lancar(Tipo.VENDA, parte.formaPagamento(), parte.valor(),
                    venda.getId(), null, venda.getFuncionario().getId(), null));
            return;
        }
        lancar(Tipo.VENDA, venda.getFormaPagamento(), Dinheiro.arredondar(venda.getValorTotal().subtract(venda.getCreditoUsado())),
                venda.getId(), null, venda.getFuncionario().getId(), null);
    }

    /**
     * Dinheiro que volta para o cliente, na devolucao ou no cancelamento. Sai do caixa aberto agora, mesmo que a
     * venda seja de outro. Roda na transacao de quem chama.
     *
     * @param forma como o valor voltou; nula, vale a forma da venda
     */
    public void registrarEstorno(Venda venda, String forma, BigDecimal valor, Integer devolucaoId, int funcionarioId,
                                 String motivo) {
        Tipo tipo = devolucaoId == null ? Tipo.CANCELAMENTO : Tipo.DEVOLUCAO;
        boolean semEscolha = forma == null || forma.isBlank() || FormaPagamento.VARIAS.equals(forma);
        if (semEscolha && !venda.getPagamentos().isEmpty()) {
            // Volta por onde entrou, o dinheiro primeiro.
            BigDecimal resta = Dinheiro.arredondar(valor);
            for (var parte : venda.getPagamentos()) {
                BigDecimal devolve = resta.min(parte.valor());
                lancar(tipo, parte.formaPagamento(), devolve.negate(), venda.getId(), devolucaoId, funcionarioId,
                        motivo);
                resta = resta.subtract(devolve);
            }
            // O que passar do que foi pago assim sai em dinheiro.
            lancar(tipo, DINHEIRO, resta.negate(), venda.getId(), devolucaoId, funcionarioId, motivo);
            return;
        }
        String escolhida = semEscolha ? venda.getFormaPagamento() : forma;
        if (!semEscolha
                && formaPagamentoService.listar().stream().noneMatch(f -> f.codigo().equals(forma))) {
            throw new IllegalArgumentException("Forma de pagamento inválida.");
        }
        if (formaPagamentoService.buscarAPrazo(escolhida).isPresent()) {
            escolhida = DINHEIRO; // O que foi recebido de uma venda a prazo volta em dinheiro, se nada for escolhido.
        }
        lancar(tipo, escolhida, Dinheiro.arredondar(valor).negate(),
                venda.getId(), devolucaoId, funcionarioId, motivo);
    }

    /**
     * Baixa de conta a receber ou a pagar, e o estorno dela. Roda na transacao da baixa.
     *
     * @param valor positivo quando o dinheiro entra e negativo quando sai
     */
    public void registrarBaixa(Tipo tipo, String forma, BigDecimal valor, int funcionarioId, String motivo) {
        registrarBaixa(tipo, forma, valor, funcionarioId, motivo, null);
    }

    /** @param contaBancariaId a conta escolhida na baixa; nula, vale a da forma de pagamento */
    public void registrarBaixa(Tipo tipo, String forma, BigDecimal valor, int funcionarioId, String motivo,
                               Integer contaBancariaId) {
        String texto = TextoUtil.limitar(motivo, 255);
        BigDecimal arredondado = Dinheiro.arredondar(valor);
        bancoService.registrar(tipo, forma, arredondado, null, contaBancariaId, funcionarioId, texto);
        guardarNoCaixa(tipo, forma, arredondado, null, null, funcionarioId, texto);
    }

    /** Todo dinheiro que entra ou sai: vai para a conta do banco, se a forma tem uma, e para o caixa aberto. */
    private void lancar(Tipo tipo, String forma, BigDecimal valor, Integer vendaId, Integer devolucaoId, int funcionarioId,
                        String motivo) {
        bancoService.registrar(tipo, forma, valor, vendaId, null, funcionarioId, motivo);
        guardarNoCaixa(tipo, forma, valor, vendaId, devolucaoId, funcionarioId, motivo);
    }

    private void guardarNoCaixa(Tipo tipo, String forma, BigDecimal valor, Integer vendaId, Integer devolucaoId,
                                int funcionarioId, String motivo) {
        if (valor.signum() == 0) {
            return;
        }
        // Venda antiga pode estar sem a forma de pagamento.
        String gravada = forma == null || forma.equals(FormaPagamento.CREDITO_DO_CLIENTE.codigo()) ? DINHEIRO : forma;
        caixaRepository.travarAberto(true).ifPresent(id ->
                caixaRepository.movimentar(id, tipo, gravada, valor, vendaId, devolucaoId, funcionarioId, motivo));
    }

    public Caixa.Relatorio gerarRelatorio(LocalDate dataInicio, LocalDate dataFim) {
        RelatorioService.conferirPeriodo(dataInicio, dataFim);
        List<Dados> dados = caixaRepository.listar(dataInicio, dataFim);
        List<Soma> somas = dados.isEmpty() ? List.of()
                : caixaRepository.somar(dados.stream().map(Dados::id).toList());
        List<Caixa> caixas = dados.stream().map(caixa -> montar(caixa,
                somas.stream().filter(soma -> soma.caixaId() == caixa.id()).toList(), null)).toList();
        return new Caixa.Relatorio(caixas, new Caixa.Totais(total(caixas, Caixa::vendasDinheiro),
                total(caixas, Caixa::reforcos), total(caixas, Caixa::retiradas), total(caixas, Caixa::devolucoes),
                total(caixas, Caixa::recebimentos), total(caixas, Caixa::pagamentos),
                total(caixas, caixa -> caixa.diferenca() == null ? Dinheiro.ZERO : caixa.diferenca()), agrupar(somas)));
    }

    private static BigDecimal total(List<Caixa> caixas, Function<Caixa, BigDecimal> campo) {
        return Dinheiro.somar(caixas, campo);
    }

    private Caixa aberto() {
        return buscarAberto().orElseThrow(() -> new IllegalArgumentException("Nenhum caixa aberto."));
    }

    private int travarParaMudar() {
        return caixaRepository.travarAberto(false)
                .orElseThrow(() -> new IllegalArgumentException("Nenhum caixa aberto."));
    }

    private Caixa detalhar(Dados dados) {
        return montar(dados, caixaRepository.somar(List.of(dados.id())), caixaRepository.listarMovimentos(dados.id()));
    }

    private static Caixa montar(Dados d, List<Soma> somas, List<Caixa.Movimento> movimentos) {
        BigDecimal emDinheiro = somar(somas, soma -> true);
        BigDecimal esperado = d.valorEsperado() != null
                ? d.valorEsperado() : Dinheiro.arredondar(d.valorAbertura().add(emDinheiro));
        return new Caixa(d.id(), d.abertoEm(), d.abertoPor(), d.valorAbertura(), d.fechadoEm(), d.fechadoPor(),
                esperado, d.valorContado(), d.observacao(), somar(somas, soma -> soma.tipo() == Tipo.VENDA),
                somar(somas, soma -> soma.tipo() == Tipo.REFORCO),
                somar(somas, soma -> soma.tipo() == Tipo.RETIRADA).abs(),
                somar(somas, CaixaService::ehEstorno).abs(), somar(somas, soma -> soma.tipo() == Tipo.RECEBIMENTO),
                somar(somas, soma -> soma.tipo() == Tipo.PAGAMENTO).negate(), agrupar(somas), movimentos);
    }

    private static BigDecimal somar(List<Soma> somas, Predicate<Soma> filtro) {
        return Dinheiro.somar(somas.stream().filter(soma -> soma.forma().equals(DINHEIRO)).filter(filtro).toList(),
                Soma::valor);
    }

    private static List<Forma> agrupar(List<Soma> somas) {
        List<Forma> formas = new ArrayList<>();
        somas.stream().map(Soma::forma).distinct().sorted().forEach(codigo -> {
            List<Soma> daForma = somas.stream().filter(soma -> soma.forma().equals(codigo)).toList();
            BigDecimal vendas = Dinheiro.somar(daForma.stream().filter(soma -> soma.tipo() == Tipo.VENDA).toList(),
                    Soma::valor);
            BigDecimal devolucoes = Dinheiro.somar(daForma.stream().filter(CaixaService::ehEstorno).toList(),
                    Soma::valor).negate();
            BigDecimal recebimentos = Dinheiro.somar(daForma.stream().filter(s -> s.tipo() == Tipo.RECEBIMENTO).toList(),
                    Soma::valor);
            BigDecimal pagamentos = Dinheiro.somar(daForma.stream().filter(s -> s.tipo() == Tipo.PAGAMENTO).toList(),
                    Soma::valor).negate();
            if (vendas.signum() != 0 || devolucoes.signum() != 0 || recebimentos.signum() != 0
                    || pagamentos.signum() != 0) {
                formas.add(new Forma(codigo, vendas, devolucoes, recebimentos, pagamentos, Dinheiro.arredondar(
                        vendas.subtract(devolucoes).add(recebimentos).subtract(pagamentos))));
            }
        });
        return formas;
    }

    private static boolean ehEstorno(Soma soma) {
        return soma.tipo() == Tipo.DEVOLUCAO || soma.tipo() == Tipo.CANCELAMENTO;
    }

    private static BigDecimal conferirValor(BigDecimal valor, boolean aceitaZero) {
        BigDecimal arredondado = Dinheiro.arredondar(valor);
        if (arredondado.signum() < 0 || (arredondado.signum() == 0 && !aceitaZero)
                || arredondado.compareTo(VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("Informe um valor válido.");
        }
        return arredondado;
    }
}
