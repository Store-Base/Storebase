package com.storebase.service;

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
import java.util.function.ToDoubleFunction;

/**
 * Caixa da loja, um aberto por vez. So existe com o regime de caixa ligado nas configuracoes. Venda, devolucao e
 * cancelamento entram sozinhos no caixa aberto; sem nenhum aberto, seguem sem ele.
 */
@Service
public class CaixaService {

    private static final String DINHEIRO = "DINHEIRO";
    private static final double VALOR_MAXIMO = 9_999_999.99;

    @Autowired
    private CaixaRepository caixaRepository;

    @Autowired
    private ConfiguracaoVendaRepository configuracaoRepository;

    @Autowired
    private FormaPagamentoService formaPagamentoService;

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
    public Caixa abrir(double valor, int funcionarioId) {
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
    public Caixa movimentar(Tipo tipo, double valor, String motivo, int funcionarioId) {
        if (tipo != Tipo.REFORCO && tipo != Tipo.RETIRADA) {
            throw new IllegalArgumentException("Escolha reforço ou retirada.");
        }
        double arredondado = conferirValor(valor, false);
        String texto = TextoUtil.limitar(motivo, 255);
        if (texto == null) {
            throw new IllegalArgumentException("Informe o motivo.");
        }
        int id = travarParaMudar();
        if (tipo == Tipo.RETIRADA) {
            double disponivel = buscarPorId(id).valorEsperado();
            if (arredondado > disponivel) {
                throw new IllegalArgumentException("A retirada passa do dinheiro do caixa, que é de "
                        + Dinheiro.formatar(disponivel) + ".");
            }
        }
        caixaRepository.movimentar(id, tipo, DINHEIRO, tipo == Tipo.RETIRADA ? -arredondado : arredondado,
                null, null, funcionarioId, texto);
        return buscarPorId(id);
    }

    @Transactional
    public Caixa fechar(double contado, String observacao, int funcionarioId) {
        double arredondado = conferirValor(contado, true);
        String texto = TextoUtil.limitar(observacao, 255);
        int id = travarParaMudar();
        caixaRepository.fechar(id, buscarPorId(id).valorEsperado(), arredondado, texto, funcionarioId);
        return buscarPorId(id);
    }

    /** O que foi pago com credito do cliente nao passa pelo caixa. Roda na transacao da venda. */
    public void registrarVenda(Venda venda) {
        lancar(Tipo.VENDA, venda.getFormaPagamento(), Dinheiro.arredondar(venda.getValorTotal() - venda.getCreditoUsado()),
                venda.getId(), null, venda.getFuncionario().getId(), null);
    }

    /**
     * Dinheiro que volta para o cliente, na devolucao ou no cancelamento. Sai do caixa aberto agora, mesmo que a
     * venda seja de outro. Roda na transacao de quem chama.
     *
     * @param forma como o valor voltou; nula, vale a forma da venda
     */
    public void registrarEstorno(Venda venda, String forma, double valor, Integer devolucaoId, int funcionarioId,
                                 String motivo) {
        String escolhida = forma == null || forma.isBlank() ? venda.getFormaPagamento() : forma;
        if (forma != null && !forma.isBlank()
                && formaPagamentoService.listar().stream().noneMatch(f -> f.codigo().equals(forma))) {
            throw new IllegalArgumentException("Forma de pagamento inválida.");
        }
        lancar(devolucaoId == null ? Tipo.CANCELAMENTO : Tipo.DEVOLUCAO, escolhida, -Dinheiro.arredondar(valor),
                venda.getId(), devolucaoId, funcionarioId, motivo);
    }

    private void lancar(Tipo tipo, String forma, double valor, int vendaId, Integer devolucaoId, int funcionarioId,
                        String motivo) {
        if (valor == 0) {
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
                total(caixas, caixa -> caixa.diferenca() == null ? 0 : caixa.diferenca()), agrupar(somas)));
    }

    private static double total(List<Caixa> caixas, ToDoubleFunction<Caixa> campo) {
        return Dinheiro.arredondar(caixas.stream().mapToDouble(campo).sum());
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
        double emDinheiro = somar(somas, soma -> true);
        double esperado = d.valorEsperado() != null
                ? d.valorEsperado() : Dinheiro.arredondar(d.valorAbertura() + emDinheiro);
        return new Caixa(d.id(), d.abertoEm(), d.abertoPor(), d.valorAbertura(), d.fechadoEm(), d.fechadoPor(),
                esperado, d.valorContado(), d.observacao(), somar(somas, soma -> soma.tipo() == Tipo.VENDA),
                somar(somas, soma -> soma.tipo() == Tipo.REFORCO),
                Math.abs(somar(somas, soma -> soma.tipo() == Tipo.RETIRADA)),
                Math.abs(somar(somas, CaixaService::ehEstorno)), agrupar(somas), movimentos);
    }

    private static double somar(List<Soma> somas, Predicate<Soma> filtro) {
        return Dinheiro.arredondar(somas.stream().filter(soma -> soma.forma().equals(DINHEIRO)).filter(filtro)
                .mapToDouble(Soma::valor).sum());
    }

    private static List<Forma> agrupar(List<Soma> somas) {
        List<Forma> formas = new ArrayList<>();
        somas.stream().map(Soma::forma).distinct().sorted().forEach(codigo -> {
            List<Soma> daForma = somas.stream().filter(soma -> soma.forma().equals(codigo)).toList();
            double vendas = Dinheiro.arredondar(daForma.stream().filter(soma -> soma.tipo() == Tipo.VENDA)
                    .mapToDouble(Soma::valor).sum());
            double devolucoes = Dinheiro.arredondar(-daForma.stream().filter(CaixaService::ehEstorno)
                    .mapToDouble(Soma::valor).sum());
            if (vendas != 0 || devolucoes != 0) {
                formas.add(new Forma(codigo, vendas, devolucoes, Dinheiro.arredondar(vendas - devolucoes)));
            }
        });
        return formas;
    }

    private static boolean ehEstorno(Soma soma) {
        return soma.tipo() == Tipo.DEVOLUCAO || soma.tipo() == Tipo.CANCELAMENTO;
    }

    private static double conferirValor(double valor, boolean aceitaZero) {
        double arredondado = Dinheiro.arredondar(valor);
        if (arredondado < 0 || (arredondado == 0 && !aceitaZero) || arredondado > VALOR_MAXIMO) {
            throw new IllegalArgumentException("Informe um valor válido.");
        }
        return arredondado;
    }
}
