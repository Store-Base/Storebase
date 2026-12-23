package com.storebase.service;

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

    private static final double VALOR_MAXIMO = 9_999_999.99;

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
    public void lancar(int clienteId, double valor, String observacao, int funcionarioId) {
        double arredondado = Dinheiro.arredondar(valor);
        if (arredondado == 0 || Math.abs(arredondado) > VALOR_MAXIMO) {
            throw new IllegalArgumentException("Informe um valor de crédito maior que zero.");
        }
        clienteService.buscarPorId(clienteId);
        String motivo = TextoUtil.limitar(observacao, 255);
        if (arredondado > 0) {
            somar(clienteId, arredondado, true);
        } else {
            baixar(clienteId, -arredondado);
        }
        creditoRepository.registrar(clienteId, Tipo.MANUAL, arredondado, null, null, funcionarioId, motivo);
    }

    /** Limite menor que o saldo e aceito: o cliente gasta o que tem, mas nao junta mais. */
    @Transactional
    public void definirLimite(int clienteId, Double limite) {
        if (limite != null && (limite < 0 || limite > VALOR_MAXIMO)) {
            throw new IllegalArgumentException("Informe um limite de crédito válido.");
        }
        clienteService.buscarPorId(clienteId);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CLIENTE, clienteId);
        creditoRepository.definirLimite(clienteId, limite == null ? null : Dinheiro.arredondar(limite));
        auditoria.registrar(antes);
    }

    /** Paga uma venda. Roda na transacao dela. */
    public void usar(int clienteId, double valor, int vendaId, int funcionarioId) {
        baixar(clienteId, valor);
        creditoRepository.registrar(clienteId, Tipo.VENDA, -valor, vendaId, null, funcionarioId, null);
    }

    /** Credito de uma devolucao. Roda na transacao dela. */
    public void devolver(int clienteId, double valor, boolean conferirLimite, int vendaId, int devolucaoId,
                         int funcionarioId) {
        somar(clienteId, valor, conferirLimite);
        creditoRepository.registrar(clienteId, Tipo.DEVOLUCAO, valor, vendaId, devolucaoId, funcionarioId, null);
    }

    /** Venda cancelada: o credito gasto nela volta, mesmo que passe do limite. Roda na transacao do cancelamento. */
    public void estornar(int clienteId, double valor, int vendaId, int funcionarioId) {
        somar(clienteId, valor, false);
        creditoRepository.registrar(clienteId, Tipo.CANCELAMENTO, valor, vendaId, null, funcionarioId, null);
    }

    private void somar(int clienteId, double valor, boolean conferirLimite) {
        if (creditoRepository.somar(clienteId, valor, conferirLimite) == 0) {
            Cliente cliente = clienteService.buscarPorId(clienteId);
            throw new IllegalArgumentException("O crédito passaria do limite de " + cliente.getNome() + ": "
                    + Dinheiro.formatar(cliente.getLimiteCredito() == null ? 0 : cliente.getLimiteCredito())
                    + ". Saldo atual: " + Dinheiro.formatar(cliente.getSaldoCredito()) + ".");
        }
    }

    private void baixar(int clienteId, double valor) {
        if (creditoRepository.baixar(clienteId, valor) == 0) {
            Cliente cliente = clienteService.buscarPorId(clienteId);
            throw new IllegalArgumentException("Crédito insuficiente de " + cliente.getNome() + ". Saldo atual: "
                    + Dinheiro.formatar(cliente.getSaldoCredito()) + ".");
        }
    }
}
