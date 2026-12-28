package com.storebase.service;

import com.storebase.model.Comissao;
import com.storebase.model.ContaPagar;
import com.storebase.model.OrdemServico;
import com.storebase.repository.ComissaoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Comissao das ordens entregues: calculada uma vez, na entrega, e paga por Contas a pagar. */
@Service
public class ComissaoService {

    private static final BigDecimal CEM = new BigDecimal("100");

    @Autowired
    private ComissaoRepository repository;

    @Autowired
    private OrdemServicoService ordemService;

    @Autowired
    private ServicoService servicoService;

    @Autowired
    private ContaPagarService contaPagarService;

    /** Sem responsavel, ou com percentual zero, nao gera nada. Roda na transacao da entrega. */
    public void gerar(OrdemServico ordem) {
        Integer usuario = ordem.tecnicoId();
        if (usuario == null) {
            return;
        }
        BigDecimal[] regra = repository.regras().getOrDefault(usuario,
                new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        Map<Integer, BigDecimal> porServico = repository.porServico();
        BigDecimal baseServico = Dinheiro.arredondar(ordem.valorServico());
        BigDecimal valorServico = BigDecimal.ZERO;
        if (ordem.servicos().isEmpty()) {
            valorServico = parte(baseServico, regra[0]);
        } else {
            for (OrdemServico.ItemServico item : ordem.servicos()) {
                BigDecimal percentual = item.servicoId() == null ? regra[0]
                        : porServico.getOrDefault(item.servicoId(), regra[0]);
                valorServico = valorServico.add(parte(item.getSubtotal(), percentual));
            }
        }
        BigDecimal basePeca = Dinheiro.somar(ordem.itens(), OrdemServico.Peca::getSubtotal);
        BigDecimal valorPeca = parte(basePeca, regra[1]);
        if (valorServico.add(valorPeca).signum() > 0) {
            repository.inserir(ordem.id(), usuario, baseServico, Dinheiro.arredondar(valorServico), basePeca,
                    Dinheiro.arredondar(valorPeca));
        }
    }

    private static BigDecimal parte(BigDecimal base, BigDecimal percentual) {
        return base.multiply(percentual).divide(CEM, 2, RoundingMode.HALF_UP);
    }

    public List<Comissao> listar(LocalDate de, LocalDate ate) {
        if (de == null || ate == null || ate.isBefore(de)) {
            throw new IllegalArgumentException("Informe um período válido.");
        }
        return repository.entre(de, ate);
    }

    /** Uma conta a pagar por profissional, com a soma das comissoes escolhidas. */
    @Transactional
    public int pagar(Comissao.Pagamento pagamento, int funcionarioId) {
        if (pagamento.ids() == null || pagamento.ids().isEmpty()) {
            throw new IllegalArgumentException("Escolha as comissões que vão ser pagas.");
        }
        if (pagamento.vencimento() == null) {
            throw new IllegalArgumentException("Informe o vencimento.");
        }
        Map<Integer, List<Comissao>> porPessoa = new LinkedHashMap<>();
        // Sempre na mesma ordem, para duas telas pagando juntas nao travarem uma a outra.
        for (int id : pagamento.ids().stream().distinct().sorted().toList()) {
            repository.travar(id);
            Comissao comissao = aberta(id);
            porPessoa.computeIfAbsent(comissao.usuarioId(), k -> new java.util.ArrayList<>()).add(comissao);
        }
        porPessoa.values().forEach(comissoes -> {
            BigDecimal total = Dinheiro.somar(comissoes, Comissao::total);
            String descricao = TextoUtil.limitar("Comissão de " + comissoes.get(0).profissional() + ", "
                    + (comissoes.size() == 1 ? "ordem " : "ordens ")
                    + String.join(", ", comissoes.stream().map(c -> String.format("%06d", c.ordemId())).toList()), 200);
            int contaId = contaPagarService.cadastrar(
                    new ContaPagar.Nova(null, descricao, total, 1, pagamento.vencimento(), 30), funcionarioId);
            comissoes.forEach(c -> repository.ligarConta(c.id(), contaId));
        });
        return porPessoa.size();
    }

    @Transactional
    public void cancelar(int id, String motivo) {
        String texto = TextoUtil.limitar(motivo, 200);
        if (texto == null) {
            throw new IllegalArgumentException("Informe o motivo.");
        }
        repository.travar(id);
        aberta(id);
        repository.cancelar(id, texto);
    }

    private Comissao aberta(int id) {
        Comissao comissao = repository.buscar(id)
                .orElseThrow(() -> new IllegalArgumentException("Comissão não encontrada."));
        if (comissao.canceladaEm() != null) {
            throw new IllegalArgumentException("Esta comissão foi cancelada.");
        }
        if (comissao.contaPagarId() != null) {
            throw new IllegalArgumentException("A comissão da ordem " + comissao.ordemId()
                    + " já está em Contas a pagar.");
        }
        return comissao;
    }

    public Comissao.Regras regras() {
        Map<Integer, BigDecimal[]> regras = repository.regras();
        Map<Integer, BigDecimal> porServico = repository.porServico();
        return new Comissao.Regras(
                ordemService.listarTecnicos().stream().map(t -> {
                    BigDecimal[] r = regras.getOrDefault(t.id(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                    return new Comissao.Regra(t.id(), t.nome(), r[0], r[1]);
                }).toList(),
                servicoService.listar().stream()
                        .map(s -> new Comissao.PorServico(s.id(), s.nome(), porServico.get(s.id()))).toList());
    }

    @Transactional
    public void salvarRegras(Comissao.Regras regras) {
        if (regras.profissionais() != null) {
            regras.profissionais().forEach(r -> {
                if (ordemService.listarTecnicos().stream().noneMatch(t -> t.id() == r.usuarioId())) {
                    throw new IllegalArgumentException("Profissional não encontrado.");
                }
                repository.gravarRegra(r.usuarioId(), percentual(r.percentualServico()),
                        percentual(r.percentualPeca()));
            });
        }
        if (regras.servicos() != null) {
            regras.servicos().forEach(s -> {
                if (servicoService.listar().stream().noneMatch(x -> x.id() == s.servicoId())) {
                    throw new IllegalArgumentException("Serviço não encontrado.");
                }
                repository.gravarServico(s.servicoId(), s.percentual() == null ? null : percentual(s.percentual()));
            });
        }
    }

    private static BigDecimal percentual(BigDecimal valor) {
        if (valor == null) {
            return BigDecimal.ZERO;
        }
        if (valor.signum() < 0 || valor.compareTo(CEM) > 0) {
            throw new IllegalArgumentException("O percentual vai de 0 a 100.");
        }
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
