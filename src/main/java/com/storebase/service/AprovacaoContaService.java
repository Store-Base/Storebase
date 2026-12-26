package com.storebase.service;

import com.storebase.model.AprovacaoConta;
import com.storebase.model.Bloqueio;
import com.storebase.model.ContaPagar;
import com.storebase.repository.AprovacaoContaRepository;
import com.storebase.repository.BloqueioRepository;
import com.storebase.repository.ContaPagarRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Conta a pagar acima do limite de quem lanca fica esperando a aprovacao, que sai pela Central de liberacoes. As
 * parcelas de um lancamento contam pela soma, para parcelar nao servir de atalho. O administrador nao precisa.
 */
@Service
public class AprovacaoContaService {

    private static final String CHAVE = "contas-pagar:";
    private static final BigDecimal LIMITE_MAXIMO = new BigDecimal("9999999.99");

    @Autowired
    private AprovacaoContaRepository repository;

    @Autowired
    private ContaPagarRepository contaRepository;

    @Autowired
    private BloqueioRepository bloqueioRepository;

    @Autowired
    private BloqueioService bloqueioService;

    @Autowired
    private TelegramService telegramService;

    /** Roda na transacao do lancamento. */
    public void aoLancar(List<Integer> ids, BigDecimal total, String descricao, int usuario) {
        if (ids.isEmpty() || BloqueioService.isento()) {
            return;
        }
        BigDecimal limite = repository.limiteDe(usuario).orElseGet(() -> repository.regra().limite());
        if (limite == null || total.compareTo(limite) <= 0) {
            return;
        }
        contaRepository.marcarAprovacao(ids, ContaPagar.Aprovacao.PENDENTE);
        String chave = CHAVE + ids.stream().map(String::valueOf).collect(Collectors.joining(","));
        int pedido = bloqueioRepository.inserir(Bloqueio.Tipo.APROVACAO_CONTA, usuario, TextoUtil.limitar(
                        "Conta a pagar \"" + descricao + "\", de " + Dinheiro.formatar(total)
                                + (ids.size() > 1 ? " em " + ids.size() + " parcelas" : "")
                                + ". O limite de quem lançou é " + Dinheiro.formatar(limite) + ".", 500), total,
                chave, false);
        bloqueioRepository.pedir(pedido, "Lançamento acima do limite.");
        if (bloqueioService.configuracao().avisoTelegram()) {
            telegramService.avisarDepois("StoreBase: conta a pagar de " + Dinheiro.formatar(total)
                    + " esperando aprovação na Central de liberações.");
        }
    }

    /** @param chave a da liberacao respondida */
    public void responder(String chave, boolean aprovada) {
        List<Integer> ids = Arrays.stream(chave.substring(CHAVE.length()).split(",")).map(Integer::valueOf).toList();
        contaRepository.marcarAprovacao(ids, aprovada ? ContaPagar.Aprovacao.APROVADA : ContaPagar.Aprovacao.NEGADA);
    }

    public void conferirPagavel(ContaPagar conta) {
        if (conta.aprovacao() == ContaPagar.Aprovacao.PENDENTE) {
            throw new IllegalArgumentException("A conta \"" + conta.descricao() + "\" espera aprovação na Central "
                    + "de liberações.");
        }
        if (conta.aprovacao() == ContaPagar.Aprovacao.NEGADA) {
            throw new IllegalArgumentException("A aprovação da conta \"" + conta.descricao() + "\" foi negada. "
                    + "Cancele a conta.");
        }
    }

    public boolean propriaProibida() {
        return repository.regra().propriaProibida();
    }

    public AprovacaoConta.Regras regras() {
        return new AprovacaoConta.Regras(repository.regra(), repository.limites());
    }

    @Transactional
    public AprovacaoConta.Regras salvarRegra(AprovacaoConta.Regra regra) {
        repository.salvarRegra(new AprovacaoConta.Regra(conferir(regra.limite()), regra.propriaProibida()));
        return regras();
    }

    @Transactional
    public AprovacaoConta.Regras salvarLimite(AprovacaoConta.Limite limite) {
        repository.salvarLimite(limite.funcionarioId(), conferir(limite.limite()));
        return regras();
    }

    private static BigDecimal conferir(BigDecimal valor) {
        if (valor == null) {
            return null;
        }
        if (valor.signum() < 0 || valor.compareTo(LIMITE_MAXIMO) > 0) {
            throw new IllegalArgumentException("Informe um valor válido.");
        }
        return Dinheiro.arredondar(valor);
    }
}
