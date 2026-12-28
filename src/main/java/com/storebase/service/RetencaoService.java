package com.storebase.service;

import com.storebase.model.Cliente;
import com.storebase.model.Emitente;
import com.storebase.model.OrdemServico;
import com.storebase.model.RegimeTributario;
import com.storebase.model.Retencao;
import com.storebase.repository.RetencaoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.DocumentoUtil;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * As regras de retencao na fonte e a conta de cada nota de servico. So pessoa juridica retem; vale a regra mais
 * especifica de cada servico. Os percentuais sao os cadastrados: o sistema nao traz nenhum pronto.
 */
@Service
public class RetencaoService {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final BigDecimal MINIMO = BigDecimal.TEN;

    @Autowired
    private RetencaoRepository repository;

    @Autowired
    private SimulacaoTributosService simulacaoTributosService;

    public record Calculo(Retencao.Retido retido, List<String> avisos) {
    }

    public List<Retencao.Regra> listar() {
        return repository.listar();
    }

    public void incluir(Retencao.Regra regra) {
        repository.inserir(conferir(regra));
    }

    public void atualizar(int id, Retencao.Regra regra) {
        if (repository.atualizar(id, conferir(regra)) == 0) {
            throw new IllegalArgumentException("Regra não encontrada.");
        }
    }

    public void excluir(int id) {
        repository.excluir(id);
    }

    private static Retencao.Regra conferir(Retencao.Regra r) {
        String nome = TextoUtil.limitar(r.nome(), 80);
        if (nome == null) {
            throw new IllegalArgumentException("Dê um nome à regra.");
        }
        Retencao.Regra limpa = new Retencao.Regra(r.id(), nome, r.servicoId(), null, r.clienteId(), null,
                percentual(r.irrf()), percentual(r.csll()), percentual(r.pis()), percentual(r.cofins()),
                percentual(r.inss()), r.iss(), r.dispensaMinima(), r.ativo());
        BigDecimal federal = limpa.irrf().add(limpa.csll()).add(limpa.pis()).add(limpa.cofins()).add(limpa.inss());
        if (federal.signum() == 0 && !limpa.iss()) {
            throw new IllegalArgumentException("A regra precisa reter alguma coisa.");
        }
        if (federal.compareTo(CEM) >= 0) {
            throw new IllegalArgumentException("A soma dos percentuais precisa ficar abaixo de 100%.");
        }
        return limpa;
    }

    private static BigDecimal percentual(BigDecimal valor) {
        BigDecimal p = valor == null ? BigDecimal.ZERO : valor.setScale(2, RoundingMode.HALF_UP);
        if (p.signum() < 0 || p.compareTo(CEM) > 0) {
            throw new IllegalArgumentException("Cada percentual vai de 0 a 100.");
        }
        return p;
    }

    /**
     * @param itens    os servicos desta nota
     * @param aliquota a do ISS, a mesma para todos os itens de uma nota
     * @param valorIss o ISS da nota
     */
    public Calculo calcular(Emitente emitente, Cliente cliente, List<OrdemServico.ItemServico> itens,
                            BigDecimal aliquota, BigDecimal valorIss) {
        List<String> avisos = new ArrayList<>();
        if (DocumentoUtil.limpar(cliente.getCpf() == null ? "" : cliente.getCpf()).length() != 14) {
            return new Calculo(Retencao.Retido.NADA, avisos);
        }
        List<Retencao.Regra> regras = repository.listar().stream().filter(Retencao.Regra::ativo).toList();
        BigDecimal irrf = BigDecimal.ZERO;
        BigDecimal csll = BigDecimal.ZERO;
        BigDecimal pis = BigDecimal.ZERO;
        BigDecimal cofins = BigDecimal.ZERO;
        BigDecimal inss = BigDecimal.ZERO;
        BigDecimal comIss = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        boolean dispensa = false;
        boolean alguma = false;
        for (OrdemServico.ItemServico item : itens) {
            BigDecimal valor = item.getSubtotal();
            total = total.add(valor);
            Retencao.Regra regra = escolher(regras, item.servicoId(), cliente.getId());
            if (regra == null) {
                continue;
            }
            alguma = true;
            dispensa |= regra.dispensaMinima();
            irrf = irrf.add(valor.multiply(regra.irrf()));
            csll = csll.add(valor.multiply(regra.csll()));
            pis = pis.add(valor.multiply(regra.pis()));
            cofins = cofins.add(valor.multiply(regra.cofins()));
            inss = inss.add(valor.multiply(regra.inss()));
            if (regra.iss()) {
                comIss = comIss.add(valor);
            }
        }
        if (!alguma) {
            return new Calculo(Retencao.Retido.NADA, avisos);
        }
        irrf = reais(irrf);
        csll = reais(csll);
        pis = reais(pis);
        cofins = reais(cofins);
        inss = reais(inss);
        BigDecimal iss = comIss.signum() == 0 ? Dinheiro.ZERO : comIss.compareTo(total) == 0 ? valorIss
                : comIss.multiply(aliquota).divide(CEM, 2, RoundingMode.HALF_UP);

        boolean simples = emitente.crt() == RegimeTributario.CRT_SIMPLES || emitente.crt() == RegimeTributario.CRT_MEI;
        if (simples && irrf.add(csll).add(pis).add(cofins).signum() > 0) {
            irrf = csll = pis = cofins = Dinheiro.ZERO;
            avisos.add("Empresa do Simples ou MEI: em regra não há retenção de IRRF, CSLL, PIS e Cofins. Confira.");
        }
        LocalDate fimDoPis = simulacaoTributosService.buscarConfiguracao().inicioCobranca();
        if (pis.add(cofins).signum() > 0 && !LocalDate.now().isBefore(fimDoPis)) {
            pis = cofins = Dinheiro.ZERO;
            avisos.add("PIS e Cofins não foram retidos: a CBS já está em cobrança. Confira a regra do período.");
        }
        if (dispensa) {
            if (irrf.signum() > 0 && irrf.compareTo(MINIMO) <= 0) {
                irrf = Dinheiro.ZERO;
                avisos.add("IRRF de até R$ 10,00: dispensado.");
            }
            BigDecimal contribuicoes = csll.add(pis).add(cofins);
            if (contribuicoes.signum() > 0 && contribuicoes.compareTo(MINIMO) <= 0) {
                csll = pis = cofins = Dinheiro.ZERO;
                avisos.add("CSLL, PIS e Cofins de até R$ 10,00: dispensados.");
            }
        }
        return new Calculo(new Retencao.Retido(irrf, csll, pis, cofins, inss, iss), avisos);
    }

    private static BigDecimal reais(BigDecimal vezesPercentual) {
        return vezesPercentual.divide(CEM, 2, RoundingMode.HALF_UP);
    }

    /** Servico e cliente vale mais que so o cliente, que vale mais que so o servico, que vale mais que a geral. */
    private static Retencao.Regra escolher(List<Retencao.Regra> regras, Integer servicoId, int clienteId) {
        return regras.stream()
                .filter(r -> r.servicoId() == null || r.servicoId().equals(servicoId))
                .filter(r -> r.clienteId() == null || r.clienteId() == clienteId)
                .max(Comparator.<Retencao.Regra>comparingInt(r -> (r.clienteId() == null ? 0 : 2)
                        + (r.servicoId() == null ? 0 : 1)).thenComparingInt(Retencao.Regra::id))
                .orElse(null);
    }

    public void gravarNaNota(int nfseId, Retencao.Retido retido) {
        repository.gravarNaNota(nfseId, retido);
    }

    /** Sem saldo em aberto, ou com a conta numa fatura, a conta fica como esta e a nota avisa. */
    public void abater(int contaId, BigDecimal valor, int nfseId, int usuarioId) {
        if (repository.abater(contaId, valor, nfseId, usuarioId) == 0) {
            repository.acrescentarAviso(nfseId, "A conta a receber já estava paga ou em fatura: a retenção não foi "
                    + "abatida. Acerte a diferença com o cliente.");
        }
    }

    public void desfazerAbatimentos(int nfseId) {
        repository.desfazerAbatimentos(nfseId);
    }
}
