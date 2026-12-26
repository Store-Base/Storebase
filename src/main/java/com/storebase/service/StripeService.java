package com.storebase.service;

import com.storebase.integracao.ClienteHttp;
import com.storebase.integracao.StripeCliente;
import com.storebase.model.Baixa;
import com.storebase.model.ContaReceber;
import com.storebase.repository.ContaReceberRepository;
import com.storebase.repository.StripeRepository;
import com.storebase.repository.StripeRepository.Cobranca;
import com.storebase.repository.StripeRepository.Configuracao;
import com.storebase.util.Contexto;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Cobranca por link de pagamento do Stripe, so em MODO DE TESTE: chave real e recusada. O sistema nao tem endereco
 * publico, entao em vez de esperar o aviso do Stripe ele pergunta de tempos em tempos quais links foram pagos.
 */
@Service
public class StripeService {

    private static final Logger log = LoggerFactory.getLogger(StripeService.class);
    private static final Pattern CHAVE_DE_TESTE = Pattern.compile("(sk|rk)_test_[A-Za-z0-9]{8,200}");
    /** O minimo do Stripe em reais e R$ 0,50. */
    private static final BigDecimal MINIMO = new BigDecimal("0.50");
    private static final BigDecimal MAXIMO = new BigDecimal("999999.99");
    private static final int NA_TELA = 100;

    @Autowired
    private StripeRepository repository;
    @Autowired
    private StripeCliente stripe;
    @Autowired
    private ChaveChat chave;
    @Autowired
    private ContaReceberRepository contas;
    @Autowired
    private ContaReceberService contaService;
    @Autowired
    private FormaPagamentoService formas;
    @Autowired
    private EmpresaService empresas;
    @Autowired
    private ObjectProvider<PlatformTransactionManager> transacoes;

    /** A chave nunca volta do servidor: so se ja ha uma. */
    public record Situacao(boolean temChave, boolean ligado, String formaBaixa) {
    }

    /** @param chaveNova vazia mantem a gravada */
    public record Entrada(String chaveNova, boolean ligado, String formaBaixa) {
    }

    public Situacao situacao() {
        return repository.configuracao().map(c -> new Situacao(c.chave() != null, c.ligado(), c.formaBaixa()))
                .orElse(new Situacao(false, false, null));
    }

    public void salvar(Entrada e) {
        String nova = e.chaveNova() == null ? "" : e.chaveNova().strip();
        byte[] cifrada = repository.configuracao().map(Configuracao::chave).orElse(null);
        if (!nova.isEmpty()) {
            conferirFormato(nova);
            try {
                stripe.conferirChave(nova);
            } catch (ClienteHttp.Falha falha) {
                throw new IllegalArgumentException(falha.getMessage());
            }
            cifrada = chave.cifrar(nova, contextoDaCifra());
        }
        if (e.ligado() && cifrada == null) {
            throw new IllegalArgumentException("Para ligar, informe a chave de teste do Stripe.");
        }
        formas.validarBaixa(e.formaBaixa());
        repository.salvar(new Configuracao(cifrada, e.ligado(), e.formaBaixa()));
    }

    static void conferirFormato(String texto) {
        if (texto.contains("_live_")) {
            throw new IllegalArgumentException("Esta é uma chave REAL. O sistema só aceita chave de teste "
                    + "(sk_test_ ou rk_test_).");
        }
        if (!CHAVE_DE_TESTE.matcher(texto).matches()) {
            throw new IllegalArgumentException("A chave de teste começa com sk_test_ ou rk_test_.");
        }
    }

    public List<Cobranca> ultimas() {
        return repository.ultimas(NA_TELA);
    }

    /** Cobra o saldo de uma conta a receber. Com um link aberto do mesmo valor, devolve o mesmo. */
    public Cobranca cobrarConta(int contaId, int funcionarioId) {
        ContaReceber conta = contas.buscarPorId(contaId)
                .orElseThrow(() -> new IllegalArgumentException("Conta a receber não encontrada."));
        if (conta.saldo().signum() <= 0) {
            throw new IllegalArgumentException("Esta conta não tem saldo a receber.");
        }
        Cobranca aberta = repository.pendenteDaConta(contaId).orElse(null);
        if (aberta != null) {
            if (aberta.linkId() != null && aberta.valor().compareTo(conta.saldo()) == 0) {
                return aberta;
            }
            cancelar(aberta.id()); // o saldo mudou: o link antigo cobraria o valor errado
            if (repository.pendenteDaConta(contaId).isPresent()) {
                throw new IllegalArgumentException("Já há uma cobrança aberta para esta conta.");
            }
        }
        // O nome do cliente nao vai para o Stripe: so o que esta sendo cobrado.
        return criar(conta.descricao() + " (" + conta.parcela() + "/" + conta.parcelas() + ")", conta.saldo(),
                contaId, funcionarioId);
    }

    /** Cobranca avulsa, como a do PDV, antes de a venda ser registrada. */
    public Cobranca cobrarValor(BigDecimal valor, int funcionarioId) {
        return criar("Pedido de venda no StoreBase", Dinheiro.arredondar(valor), null, funcionarioId);
    }

    private Cobranca criar(String descricao, BigDecimal valor, Integer contaId, int funcionarioId) {
        String segredo = chaveLigada();
        if (valor == null || valor.compareTo(MINIMO) < 0 || valor.compareTo(MAXIMO) > 0) {
            throw new IllegalArgumentException("O Stripe cobra de R$ 0,50 a R$ 999.999,99.");
        }
        String texto = TextoUtil.limitar(descricao, 200);
        int id = repository.inserir(texto, valor, contaId, funcionarioId);
        try {
            StripeCliente.Link link = stripe.criarLink(segredo, texto, valor.movePointRight(2).longValueExact(),
                    "storebase-" + UUID.randomUUID());
            repository.definirLink(id, link.id(), link.url());
        } catch (ClienteHttp.Falha falha) {
            repository.apagar(id);
            throw new IllegalArgumentException(falha.getMessage());
        }
        return buscar(id);
    }

    /** Pergunta ao Stripe se o link foi pago e, se foi, da a baixa. */
    public Cobranca verificar(int id) {
        Cobranca cobranca = buscar(id);
        if (cobranca.situacao().equals("PENDENTE") && cobranca.linkId() != null) {
            try {
                conferir(cobranca, segredo());
            } catch (ClienteHttp.Falha falha) {
                throw new IllegalArgumentException(falha.getMessage());
            }
        }
        return buscar(id);
    }

    public Cobranca cancelar(int id) {
        Cobranca cobranca = buscar(id);
        if (!cobranca.situacao().equals("PENDENTE")) {
            return cobranca;
        }
        if (cobranca.linkId() != null) {
            try {
                String segredo = segredo();
                // Desativa primeiro e so depois confere: um pagamento feito no meio do caminho nao se perde.
                stripe.desativar(segredo, cobranca.linkId());
                if (stripe.foiPago(segredo, cobranca.linkId())) {
                    receber(cobranca);
                    return buscar(id);
                }
            } catch (ClienteHttp.Falha falha) {
                throw new IllegalArgumentException(falha.getMessage());
            }
        }
        repository.cancelar(id);
        return buscar(id);
    }

    public void ligarVenda(int id, int vendaId) {
        if (!repository.ligarVenda(id, vendaId)) {
            throw new IllegalArgumentException("Cobrança ou venda não encontrada.");
        }
    }

    private void conferir(Cobranca cobranca, String segredo) {
        if (stripe.foiPago(segredo, cobranca.linkId())) {
            receber(cobranca);
            return;
        }
        // Conta paga por outro meio ou cancelada: o link nao pode continuar aceitando pagamento.
        if (cobranca.contaReceberId() != null && contas.buscarPorId(cobranca.contaReceberId())
                .map(conta -> conta.saldo().signum() == 0).orElse(true)) {
            cancelar(cobranca.id());
        }
    }

    /** A marca de paga e a baixa saem juntas; se a baixa nao puder, fica a marca com o motivo. */
    private void receber(Cobranca cobranca) {
        if (cobranca.contaReceberId() == null) {
            repository.marcarPaga(cobranca.id(), null);
            return;
        }
        String forma = repository.configuracao().map(Configuracao::formaBaixa).orElseThrow();
        try {
            new TransactionTemplate(transacoes.getObject()).executeWithoutResult(status -> {
                if (!repository.marcarPaga(cobranca.id(), null)) {
                    return;
                }
                ContaReceber conta = contas.buscarPorId(cobranca.contaReceberId()).orElseThrow();
                BigDecimal valor = cobranca.valor().min(conta.saldo());
                if (valor.signum() > 0) {
                    contaService.baixar(new Baixa.Pedido(forma, List.of(new Baixa.Item(conta.id(), valor, null,
                            null))), cobranca.usuarioId());
                }
                if (valor.compareTo(cobranca.valor()) < 0) {
                    repository.avisar(cobranca.id(), "O Stripe recebeu R$ " + cobranca.valor().toPlainString()
                            + " e a conta só devia R$ " + valor.toPlainString() + ". Confira a diferença.");
                }
            });
        } catch (IllegalArgumentException | IllegalStateException e) {
            repository.marcarPaga(cobranca.id(), "Paga no Stripe, mas a baixa não foi feita: " + e.getMessage());
        }
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1M")
    public void verificarPendentes() {
        Contexto.Local antes = Contexto.atual();
        try {
            for (Contexto.Local local : empresas.locaisAtivos()) {
                Contexto.usar(local);
                List<Cobranca> pendentes = repository.pendentes();
                if (pendentes.isEmpty()) {
                    continue;
                }
                try {
                    String segredo = segredo();
                    pendentes.forEach(cobranca -> conferir(cobranca, segredo));
                } catch (RuntimeException e) {
                    log.warn("Cobranças do Stripe não conferidas: {}", e.getMessage());
                }
            }
        } catch (RuntimeException e) {
            log.warn("Falha ao conferir as cobranças do Stripe: {}", e.getMessage());
        } finally {
            Contexto.usar(antes);
        }
    }

    private Cobranca buscar(int id) {
        return repository.buscar(id).orElseThrow(() -> new IllegalArgumentException("Cobrança não encontrada."));
    }

    /** Para criar cobranca nova, o Stripe tem de estar ligado. */
    private String chaveLigada() {
        if (!repository.configuracao().map(Configuracao::ligado).orElse(false)) {
            throw new IllegalArgumentException("A cobrança pelo Stripe está desligada.");
        }
        return segredo();
    }

    private String segredo() {
        byte[] cifrada = repository.configuracao().map(Configuracao::chave).orElseThrow(
                () -> new IllegalArgumentException("O Stripe não está configurado."));
        String texto = chave.decifrar(cifrada, contextoDaCifra()).orElseThrow(() -> new IllegalArgumentException(
                "A chave do Stripe foi gravada com outra chave do sistema. Salve-a de novo."));
        conferirFormato(texto);
        return texto;
    }

    private static String contextoDaCifra() {
        return "stripe:" + Contexto.empresa();
    }
}
