package com.storebase.service;

import java.math.BigDecimal;
import com.storebase.model.Cliente;
import com.storebase.model.CreditoCliente;
import com.storebase.model.MovimentoCredito.Tipo;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.CreditoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Credito do cliente: saldo a favor dele, para gastar na loja. Nao e venda fiada. */
@Service
public class CreditoService {

    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("9999999.99");

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private CreditoRepository creditoRepository;

    @Autowired
    private ClienteService clienteService;

    public CreditoCliente consultar(int clienteId) {
        Cliente cliente = clienteService.buscarPorId(clienteId);
        return new CreditoCliente(cliente.getSaldoCredito(), cliente.getLimiteCredito(),
                creditoRepository.listar(clienteId));
    }

    /** Valor positivo gera credito; negativo retira, para corrigir um lancamento. */
    @Transactional
    public void lancar(int clienteId, BigDecimal valor, String observacao, int funcionarioId) {
        BigDecimal arredondado = Dinheiro.arredondar(valor);
        if (arredondado.signum() == 0 || arredondado.abs().compareTo(VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("Informe um valor de crédito maior que zero.");
        }
        clienteService.buscarPorId(clienteId);
        String motivo = TextoUtil.limitar(observacao, 255);
        if (arredondado.signum() > 0) {
            somar(clienteId, arredondado, true);
        } else {
            baixar(clienteId, arredondado.negate());
        }
        creditoRepository.registrar(clienteId, Tipo.MANUAL, arredondado, null, null, funcionarioId, motivo);
    }

    /** Limite menor que o saldo e aceito: o cliente gasta o que tem, mas nao junta mais. */
    @Transactional
    public void definirLimite(int clienteId, BigDecimal limite) {
        if (limite != null && (limite.signum() < 0 || limite.compareTo(VALOR_MAXIMO) > 0)) {
            throw new IllegalArgumentException("Informe um limite de crédito válido.");
        }
        clienteService.buscarPorId(clienteId);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CLIENTE, clienteId);
        creditoRepository.definirLimite(clienteId, limite == null ? null : Dinheiro.arredondar(limite));
        auditoria.registrar(antes);
    }

    /** Dinheiro que o cliente pagou adiantado. O limite de credito nao vale: o dinheiro e dele. */
    public void adiantar(int clienteId, BigDecimal valor, int funcionarioId) {
        somar(clienteId, valor, false);
        creditoRepository.registrar(clienteId, Tipo.ADIANTAMENTO, valor, null, null, funcionarioId, null);
    }

    public void devolverSaldo(int clienteId, BigDecimal valor, int funcionarioId) {
        baixar(clienteId, valor);
        creditoRepository.registrar(clienteId, Tipo.SALDO_DEVOLVIDO, valor.negate(), null, null, funcionarioId, null);
    }

    /** Paga uma venda. Roda na transacao dela. */
    public void usar(int clienteId, BigDecimal valor, int vendaId, int funcionarioId) {
        baixar(clienteId, valor);
        creditoRepository.registrar(clienteId, Tipo.VENDA, valor.negate(), vendaId, null, funcionarioId, null);
    }

    /** Credito de uma devolucao. Roda na transacao dela. */
    public void devolver(int clienteId, BigDecimal valor, boolean conferirLimite, int vendaId, int devolucaoId,
                         int funcionarioId) {
        somar(clienteId, valor, conferirLimite);
        creditoRepository.registrar(clienteId, Tipo.DEVOLUCAO, valor, vendaId, devolucaoId, funcionarioId, null);
    }

    /** Venda cancelada: o credito gasto nela volta, mesmo que passe do limite. Roda na transacao do cancelamento. */
    public void estornar(int clienteId, BigDecimal valor, int vendaId, int funcionarioId) {
        somar(clienteId, valor, false);
        creditoRepository.registrar(clienteId, Tipo.CANCELAMENTO, valor, vendaId, null, funcionarioId, null);
    }

    /** Premio de quem indicou um cliente. O limite do cliente nao impede, para nao travar o recebimento. */
    public void indicacao(int clienteId, BigDecimal valor, int vendaId, int funcionarioId, String observacao) {
        somar(clienteId, valor, false);
        creditoRepository.registrar(clienteId, Tipo.INDICACAO, valor, vendaId, null, funcionarioId,
                TextoUtil.limitar(observacao, 255));
    }

    /** @return o que deu para tirar: o credito ja gasto nao fica negativo */
    public BigDecimal retirarIndicacao(int clienteId, BigDecimal valor, int vendaId, int funcionarioId,
                                       String observacao) {
        BigDecimal saldo = clienteService.buscarPorId(clienteId).getSaldoCredito();
        BigDecimal retirado = valor.min(saldo);
        if (retirado.signum() <= 0) {
            return Dinheiro.ZERO;
        }
        baixar(clienteId, retirado);
        creditoRepository.registrar(clienteId, Tipo.INDICACAO, retirado.negate(), vendaId, null, funcionarioId,
                TextoUtil.limitar(observacao, 255));
        return retirado;
    }

    private void somar(int clienteId, BigDecimal valor, boolean conferirLimite) {
        if (creditoRepository.somar(clienteId, valor, conferirLimite) == 0) {
            Cliente cliente = clienteService.buscarPorId(clienteId);
            throw new IllegalArgumentException("O crédito passaria do limite de " + cliente.getNome() + ": "
                    + Dinheiro.formatar(cliente.getLimiteCredito() == null ? Dinheiro.ZERO : cliente.getLimiteCredito())
                    + ". Saldo atual: " + Dinheiro.formatar(cliente.getSaldoCredito()) + ".");
        }
    }

    private void baixar(int clienteId, BigDecimal valor) {
        if (creditoRepository.baixar(clienteId, valor) == 0) {
            Cliente cliente = clienteService.buscarPorId(clienteId);
            throw new IllegalArgumentException("Crédito insuficiente de " + cliente.getNome() + ". Saldo atual: "
                    + Dinheiro.formatar(cliente.getSaldoCredito()) + ".");
        }
    }
}
