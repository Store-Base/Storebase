package com.storebase.service;

import com.storebase.model.ContaPagar;
import com.storebase.model.Emitente;
import com.storebase.model.Impostos;
import com.storebase.repository.AliquotaUfRepository;
import com.storebase.repository.EmitenteRepository;
import com.storebase.repository.ImpostoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.storebase.service.ContaFiscal.dinheiro;
import static com.storebase.service.ContaFiscal.reais;
import static com.storebase.service.ContaFiscal.taxa;

/** DIFAL das compras de outro estado para uso, consumo ou ativo imobilizado. */
@Service
public class DifalCompraService {

    private static final Set<BigDecimal> INTERESTADUAIS = Set.of(new BigDecimal("4"), new BigDecimal("7"),
            new BigDecimal("12"));
    private static final Set<String> FINALIDADES = Set.of("USO_CONSUMO", "ATIVO");

    @Autowired
    private ImpostoRepository repository;
    @Autowired
    private EmitenteRepository emitenteRepository;
    @Autowired
    private AliquotaUfRepository aliquotaUfRepository;
    @Autowired
    private ContaPagarService contaPagarService;

    public List<Impostos.EntradaDeFora> listar() {
        return repository.entradasDeFora(empresa().uf().toUpperCase());
    }

    public List<Impostos.MesDifal> porMes() {
        return repository.difalPorMes();
    }

    public Impostos.EntradaDetalhe detalhe(int entradaId) {
        Impostos.EntradaDeFora entrada = entradaDeFora(entradaId);
        var gravado = repository.difalGravado(entradaId).orElse(null);
        return new Impostos.EntradaDetalhe(entrada, empresa().uf(), gravado == null ? "BASE_DUPLA" : gravado.metodo(),
                gravado == null ? null : gravado.contaPagarId(), repository.itens(entradaId));
    }

    /** A conta de cada item marcado, sem gravar. */
    public Impostos.Difal calcular(int entradaId, Impostos.Escolha escolha) {
        Impostos.EntradaDeFora entrada = entradaDeFora(entradaId);
        Emitente empresa = empresa();
        String destino = empresa.uf().toUpperCase();
        String origem = entrada.uf().toUpperCase();
        String metodo = "BASE_UNICA".equals(escolha.metodo()) ? "BASE_UNICA" : "BASE_DUPLA";
        Map<Integer, String> finalidades = escolha.finalidades() == null ? Map.of() : escolha.finalidades();
        var regras = aliquotaUfRepository.listar();
        List<Impostos.LinhaDifal> linhas = new ArrayList<>();
        List<String> observacoes = new ArrayList<>();
        BigDecimal total = dinheiro(BigDecimal.ZERO);
        BigDecimal totalFcp = dinheiro(BigDecimal.ZERO);
        boolean comSt = false;
        for (Impostos.ItemDaEntrada item : repository.itens(entradaId)) {
            String finalidade = finalidades.get(item.itemId());
            if (finalidade == null || finalidade.isBlank()) {
                continue;
            }
            if (!FINALIDADES.contains(finalidade)) {
                throw new IllegalArgumentException("Finalidade inválida.");
            }
            var regra = DifalService.regra(regras, destino, item.ncm()).orElseThrow(() -> new IllegalArgumentException(
                    "Cadastre a alíquota interna de " + destino + " em Configurações, aba Fiscal."));
            boolean daNota = INTERESTADUAIS.stream().anyMatch(a -> a.compareTo(item.aliquotaNota()) == 0);
            BigDecimal inter = daNota ? item.aliquotaNota()
                    : DifalService.interestadual(origem, destino, item.origem());
            comSt |= item.valorSt().signum() > 0;
            BigDecimal valor = item.valor().subtract(item.valorSt());
            BigDecimal[] conta = ContaFiscal.difalDeCompra(valor, inter, regra.interna(), regra.fcp(),
                    metodo.equals("BASE_DUPLA"));
            String texto = metodo.equals("BASE_DUPLA")
                    ? "(" + reais(valor) + " - " + reais(conta[1]) + " de ICMS de " + taxa(inter) + ") / (1 - "
                            + taxa(regra.interna()) + ") = " + reais(conta[2]) + "; x " + taxa(regra.interna()) + " - "
                            + reais(conta[1]) + " = " + reais(conta[3])
                    : reais(valor) + " x (" + taxa(regra.interna()) + " - " + taxa(inter) + ") = " + reais(conta[3]);
            if (!daNota) {
                texto += ". A nota não traz alíquota interestadual: usada a das resoluções do Senado.";
            }
            linhas.add(new Impostos.LinhaDifal(item.itemId(), item.produto(), finalidade, conta[0], inter, conta[1],
                    conta[2], regra.interna(), regra.fcp(), conta[3], conta[4], texto));
            total = total.add(conta[3]);
            totalFcp = totalFcp.add(conta[4]);
        }
        if (comSt) {
            observacoes.add("Há item com ICMS-ST na nota: o DIFAL pode já ter sido recolhido pelo fornecedor.");
        }
        if (com.storebase.model.RegimeTributario.usaCsosn(empresa.crt())) {
            observacoes.add("No Simples Nacional e no MEI as regras do DIFAL de compra variam. Confirme com o contador "
                    + "antes de pagar.");
        }
        observacoes.add("A base dupla segue a LC 190/2022; há estados que calculam de outro jeito. Valores simulados.");
        var gravado = repository.difalGravado(entradaId).orElse(null);
        return new Impostos.Difal(entradaId, entrada.numero(), origem, destino, metodo, linhas, total, totalFcp,
                gravado == null ? null : gravado.contaPagarId(), observacoes);
    }

    /**
     * Grava a marcacao. Com vencimento, lanca uma conta a pagar com o DIFAL mais o FCP; a conta anterior desta nota
     * e cancelada, e, se ja teve pagamento, nada muda.
     */
    @Transactional
    public Impostos.Difal gravar(int entradaId, Impostos.Escolha escolha, int funcionarioId) {
        Impostos.Difal difal = calcular(entradaId, escolha);
        cancelarConta(entradaId);
        repository.apagarDifal(entradaId);
        BigDecimal total = difal.totalDifal().add(difal.totalFcp());
        Integer conta = null;
        if (escolha.vencimento() != null && total.signum() > 0) {
            conta = contaPagarService.cadastrar(new ContaPagar.Nova(null,
                    "DIFAL da nota " + difal.numero() + " (" + difal.ufDestino() + ")", total, 1,
                    escolha.vencimento(), 30), funcionarioId);
        }
        for (Impostos.LinhaDifal linha : difal.linhas()) {
            repository.gravarDifal(entradaId, difal.ufOrigem(), difal.ufDestino(), difal.metodo(), conta, linha);
        }
        return new Impostos.Difal(entradaId, difal.numero(), difal.ufOrigem(), difal.ufDestino(), difal.metodo(),
                difal.linhas(), difal.totalDifal(), difal.totalFcp(), conta, difal.observacoes());
    }

    private void cancelarConta(int entradaId) {
        Integer anterior = repository.difalGravado(entradaId).map(ImpostoRepository.GravadoDifal::contaPagarId)
                .orElse(null);
        if (anterior == null) {
            return;
        }
        if (repository.somaDaConta(anterior).signum() > 0) {
            throw new IllegalArgumentException(
                    "A conta a pagar do DIFAL desta nota já teve pagamento. Estorne o pagamento antes de refazer.");
        }
        contaPagarService.cancelarSeAberta(anterior);
    }

    private Impostos.EntradaDeFora entradaDeFora(int id) {
        Impostos.EntradaDeFora entrada = repository.entrada(id)
                .orElseThrow(() -> new IllegalArgumentException("Entrada não encontrada."));
        if (entrada.uf() == null || entrada.uf().isBlank()) {
            throw new IllegalArgumentException("O fornecedor desta nota está sem UF. Complete o cadastro dele.");
        }
        if (entrada.uf().equalsIgnoreCase(empresa().uf())) {
            throw new IllegalArgumentException("A nota é do mesmo estado da empresa: não há DIFAL.");
        }
        return entrada;
    }

    private Emitente empresa() {
        return emitenteRepository.buscar().orElseThrow(() -> new IllegalArgumentException(
                "Cadastre os dados fiscais da empresa em Configurações."));
    }
}
