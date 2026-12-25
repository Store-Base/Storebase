package com.storebase.service;

import com.storebase.model.CentroCusto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.CentroCustoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Gastos por veiculo, obra, setor ou o que a empresa criar. O rateio so informa: nao muda o DRE. */
@Service
public class CentroCustoService {

    private static final Set<String> ORIGENS = Set.of("PAGAR", "CARTAO", "BANCO", "FIXA");
    private static final BigDecimal CEM = new BigDecimal("100");

    @Autowired
    private CentroCustoRepository repository;

    @Autowired
    private DespesaFixaService despesaFixaService;

    @Autowired
    private AuditoriaService auditoria;

    public CentroCusto.Cadastro cadastro() {
        return new CentroCusto.Cadastro(repository.grupos(), repository.centros());
    }

    @Transactional
    public int salvarGrupo(Integer id, String informado) {
        String nome = nome(informado);
        if (repository.grupos().stream().anyMatch(g -> (id == null || g.id() != id)
                && g.nome().equalsIgnoreCase(nome))) {
            throw new IllegalArgumentException("Já existe um grupo com este nome.");
        }
        if (id == null) {
            int novo = repository.inserirGrupo(nome);
            auditoria.registrarCadastro(Entidade.GRUPO_CENTRO, novo);
            return novo;
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.GRUPO_CENTRO, id);
        repository.renomearGrupo(id, nome);
        auditoria.registrar(antes);
        return id;
    }

    @Transactional
    public void excluirGrupo(int id) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.GRUPO_CENTRO, id);
        if (!repository.excluirGrupo(id)) {
            throw new IllegalArgumentException("Exclua ou mude de grupo os itens dele antes.");
        }
        auditoria.registrar(antes);
    }

    @Transactional
    public int salvarCentro(Integer id, CentroCusto.Centro dados) {
        String nome = nome(dados.nome());
        if (repository.grupos().stream().noneMatch(g -> g.id() == dados.grupoId())) {
            throw new IllegalArgumentException("Escolha o grupo.");
        }
        if (repository.centros().stream().anyMatch(c -> (id == null || c.id() != id) && c.grupoId() == dados.grupoId()
                && c.nome().equalsIgnoreCase(nome))) {
            throw new IllegalArgumentException("Já existe este nome no grupo.");
        }
        if (id == null) {
            int novo = repository.inserirCentro(dados.grupoId(), nome);
            auditoria.registrarCadastro(Entidade.CENTRO_CUSTO, novo);
            return novo;
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CENTRO_CUSTO, id);
        repository.atualizarCentro(id, dados.grupoId(), nome, dados.ativo() == null || dados.ativo());
        auditoria.registrar(antes);
        return id;
    }

    @Transactional
    public void excluirCentro(int id) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CENTRO_CUSTO, id);
        if (!repository.excluirCentro(id)) {
            throw new IllegalArgumentException("Já há gasto rateado neste item. Desative em vez de excluir.");
        }
        auditoria.registrar(antes);
    }

    private static String nome(String informado) {
        String nome = TextoUtil.limitar(informado, 60);
        if (nome == null) {
            throw new IllegalArgumentException("Informe o nome.");
        }
        return nome;
    }

    /** O rateio gravado; a conta de despesa fixa sem o proprio mostra o padrao dela. */
    public CentroCusto.Rateio rateio(String origem, long documentoId) {
        conferirOrigem(origem);
        List<CentroCusto.Parte> partes = repository.rateio(origem, documentoId);
        if (partes.isEmpty() && origem.equals("PAGAR")) {
            Integer fixa = repository.despesaFixaDaConta(documentoId);
            if (fixa != null) {
                partes = repository.rateio("FIXA", fixa);
            }
        }
        return new CentroCusto.Rateio(partes);
    }

    /** Lista vazia tira o rateio. */
    @Transactional
    public void ratear(String origem, long documentoId, CentroCusto.Rateio dados) {
        conferirOrigem(origem);
        if (!repository.existeDespesa(origem, documentoId)) {
            throw new IllegalArgumentException("Despesa não encontrada.");
        }
        List<CentroCusto.Parte> partes = dados.partes() == null ? List.of() : dados.partes();
        Set<Integer> conhecidos = new HashSet<>(repository.centros().stream().map(CentroCusto.Centro::id).toList());
        Set<Integer> usados = new HashSet<>();
        BigDecimal soma = BigDecimal.ZERO;
        List<CentroCusto.Parte> limpas = new ArrayList<>();
        for (CentroCusto.Parte parte : partes) {
            if (!conhecidos.contains(parte.centroId()) || !usados.add(parte.centroId())) {
                throw new IllegalArgumentException("Escolha cada item uma vez só.");
            }
            BigDecimal percentual = parte.percentual() == null ? BigDecimal.ZERO
                    : parte.percentual().setScale(4, RoundingMode.HALF_UP);
            if (percentual.signum() <= 0 || percentual.compareTo(CEM) > 0) {
                throw new IllegalArgumentException("Cada percentual vai de mais que 0 até 100.");
            }
            soma = soma.add(percentual);
            limpas.add(new CentroCusto.Parte(parte.centroId(), percentual));
        }
        if (soma.compareTo(CEM) > 0) {
            throw new IllegalArgumentException("Os percentuais somam mais que 100%.");
        }
        repository.gravarRateio(origem, documentoId, limpas);
    }

    private static void conferirOrigem(String origem) {
        if (!ORIGENS.contains(origem)) {
            throw new IllegalArgumentException("Origem inválida.");
        }
    }

    public CentroCusto.Relatorio relatorio(LocalDate inicio, LocalDate fim) {
        RelatorioService.conferirPeriodo(inicio, fim);
        despesaFixaService.lancarPendentes();
        Map<String, List<CentroCusto.Parte>> rateios = repository.rateios();
        Map<Integer, BigDecimal> porCentro = new HashMap<>();
        List<CentroCusto.Gasto> gastos = new ArrayList<>();
        BigDecimal total = Dinheiro.ZERO;
        BigDecimal semCentro = Dinheiro.ZERO;
        for (CentroCustoRepository.Saida s : repository.saidas(inicio, fim)) {
            List<CentroCusto.Parte> partes = rateios.get(s.origem() + ":" + s.documentoId());
            boolean padrao = partes == null && s.despesaFixaId() != null;
            if (padrao) {
                partes = rateios.get("FIXA:" + s.despesaFixaId());
                padrao = partes != null;
            }
            partes = partes == null ? List.of() : partes;
            BigDecimal sobra = dividir(s.valor(), partes, porCentro);
            total = total.add(s.valor());
            semCentro = semCentro.add(sobra);
            gastos.add(new CentroCusto.Gasto(s.origem(), s.documentoId(), s.data(), s.descricao(), s.tipo(), s.valor(),
                    partes, padrao));
        }
        List<CentroCusto.Total> totais = repository.centros().stream().filter(c -> porCentro.containsKey(c.id()))
                .map(c -> new CentroCusto.Total(c.id(), c.grupo(), c.nome(), porCentro.get(c.id()))).toList();
        return new CentroCusto.Relatorio(totais, gastos, total, semCentro);
    }

    /**
     * Soma a parte de cada centro e devolve o que sobrou sem centro. Rateio de 100% nao perde centavo: o ultimo leva
     * o resto.
     */
    static BigDecimal dividir(BigDecimal valor, List<CentroCusto.Parte> partes, Map<Integer, BigDecimal> porCentro) {
        BigDecimal distribuido = Dinheiro.ZERO;
        BigDecimal percentual = BigDecimal.ZERO;
        for (int i = 0; i < partes.size(); i++) {
            CentroCusto.Parte parte = partes.get(i);
            percentual = percentual.add(parte.percentual());
            BigDecimal dela = i == partes.size() - 1 && percentual.compareTo(CEM) == 0
                    ? valor.subtract(distribuido)
                    : valor.multiply(parte.percentual()).divide(CEM, 2, RoundingMode.HALF_UP);
            dela = dela.min(valor.subtract(distribuido));
            distribuido = distribuido.add(dela);
            porCentro.merge(parte.centroId(), dela, BigDecimal::add);
        }
        return valor.subtract(distribuido);
    }
}
