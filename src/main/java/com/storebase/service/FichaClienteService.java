package com.storebase.service;

import com.storebase.model.Cliente;
import com.storebase.model.ContaReceber;
import com.storebase.model.FichaCliente;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Venda;
import com.storebase.repository.ContaReceberRepository;
import com.storebase.repository.CreditoRepository;
import com.storebase.repository.FichaClienteRepository;
import com.storebase.security.Tela;
import com.storebase.util.DocumentoUtil;
import com.storebase.util.Permissao;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class FichaClienteService {

    private static final int TAMANHO_OBSERVACOES = 4000;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private FichaClienteRepository repository;

    @Autowired
    private ContaReceberRepository contaReceberRepository;

    @Autowired
    private CreditoRepository creditoRepository;

    @Autowired
    private AuditoriaService auditoria;

    public FichaCliente buscar(int clienteId) {
        Cliente cliente = clienteService.buscarPorId(clienteId);
        List<Venda> compras = clienteService.verHistorico(clienteId);
        // As mesmas telas de Acesso.LER_CONTAS_RECEBER.
        List<ContaReceber> contas = Permissao.temAlguma(Tela.CONTAS_RECEBER, Tela.DEBITO_CLIENTE, Tela.FATURAS)
                ? contaReceberRepository.listarDoCliente(clienteId) : null;
        return new FichaCliente(cliente, resumir(cliente, compras, contas), compras, contas,
                creditoRepository.listar(clienteId),
                Permissao.temAlguma(Tela.ORCAMENTOS)
                        ? repository.orcamentos(clienteId, DocumentoUtil.limpar(cliente.getCpf())) : null,
                Permissao.temAlguma(Tela.ORDENS_SERVICO) ? repository.ordens(clienteId) : null);
    }

    private static FichaCliente.Resumo resumir(Cliente cliente, List<Venda> compras, List<ContaReceber> contas) {
        List<Venda> validas = compras.stream().filter(venda -> !venda.isCancelada()).toList();
        BigDecimal total = validas.stream().map(Venda::getValorLiquido)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        BigDecimal emAberto = null;
        BigDecimal vencido = null;
        if (contas != null) {
            LocalDate hoje = LocalDate.now();
            emAberto = somarSaldos(contas);
            vencido = somarSaldos(contas.stream().filter(conta -> conta.vencimento().isBefore(hoje)).toList());
        }
        // A lista de compras vem da mais nova para a mais antiga.
        return new FichaCliente.Resumo(validas.size(), total, validas.isEmpty() ? null : validas.get(0).getData(),
                emAberto, vencido, cliente.getSaldoCredito(), cliente.getLimiteCredito());
    }

    private static BigDecimal somarSaldos(List<ContaReceber> contas) {
        return contas.stream().map(ContaReceber::saldo).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    /** Anotacoes internas: aparecem na ficha e no cadastro, nunca no comprovante. */
    @Transactional
    public void mudarObservacoes(int clienteId, String observacoes) {
        clienteService.buscarPorId(clienteId);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CLIENTE, clienteId);
        repository.mudarObservacoes(clienteId, TextoUtil.limitar(observacoes, TAMANHO_OBSERVACOES));
        auditoria.registrar(antes);
    }
}
