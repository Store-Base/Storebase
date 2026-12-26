package com.storebase.service;

import com.storebase.model.Difal;
import com.storebase.model.Impostos;
import com.storebase.model.Impostos.ResultadoLinha;
import com.storebase.model.RegraTributaria;
import com.storebase.repository.AliquotaUfRepository;
import com.storebase.repository.ImpostoRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Importa por planilha a matriz tributaria, as aliquotas internas e os beneficios. Cada linha passa pelas mesmas
 * regras da tela; a linha com erro fica de fora e as outras entram. Cada importacao pode ser desfeita.
 */
@Service
public class ImportacaoFiscalService {

    private static final int LIMITE = 1000;
    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("d/M/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    @Autowired
    private ImpostoRepository repository;
    @Autowired
    private MatrizTributariaService matrizService;
    @Autowired
    private DifalService difalService;
    @Autowired
    private AliquotaUfRepository aliquotaUfRepository;
    @Autowired
    private BeneficioFiscalService beneficioService;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private ObjectProvider<PlatformTransactionManager> transacoes;

    private record Gravado(String situacao, String descricao, String chave, Object antes, Object depois) {
    }

    /** Grava tudo e desfaz no fim: o que a previa mostra e o que a importacao faria. */
    public List<ResultadoLinha> previa(Impostos.PlanilhaFiscal planilha) {
        validar(planilha);
        return new TransactionTemplate(transacoes.getObject()).execute(status -> {
            status.setRollbackOnly();
            return gravar(planilha, null);
        });
    }

    public List<ResultadoLinha> importar(Impostos.PlanilhaFiscal planilha, int usuarioId) {
        validar(planilha);
        return new TransactionTemplate(transacoes.getObject()).execute(status -> {
            int id = repository.criarImportacao(planilha.tipo(), usuarioId, planilha.linhas().size());
            List<ResultadoLinha> resultado = gravar(planilha, id);
            if (resultado.stream().allMatch(linha -> linha.situacao().equals("ERRO"))) {
                status.setRollbackOnly();
            }
            return resultado;
        });
    }

    public List<Impostos.Importacao> listar() {
        return repository.importacoes();
    }

    private static void validar(Impostos.PlanilhaFiscal planilha) {
        if (planilha.tipo() == null || !List.of("MATRIZ", "DIFAL", "BENEFICIO").contains(planilha.tipo())) {
            throw new IllegalArgumentException("Escolha o que a planilha traz.");
        }
        if (planilha.linhas() == null || planilha.linhas().isEmpty()) {
            throw new IllegalArgumentException("A planilha não tem linhas.");
        }
        if (planilha.linhas().size() > LIMITE) {
            throw new IllegalArgumentException("Importe até " + LIMITE + " linhas por vez.");
        }
    }

    private List<ResultadoLinha> gravar(Impostos.PlanilhaFiscal planilha, Integer importacaoId) {
        TransactionTemplate porLinha = new TransactionTemplate(transacoes.getObject());
        porLinha.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
        List<ResultadoLinha> resultados = new ArrayList<>();
        for (Impostos.LinhaImportada linha : planilha.linhas()) {
            Map<String, String> c = linha.campos() == null ? Map.of() : linha.campos();
            try {
                Gravado g = porLinha.execute(status -> switch (planilha.tipo()) {
                    case "MATRIZ" -> matriz(c);
                    case "DIFAL" -> aliquota(c);
                    default -> beneficio(c);
                });
                if (importacaoId != null) {
                    repository.guardarMudanca(importacaoId, g.chave(), texto(g.antes()), texto(g.depois()));
                }
                resultados.add(new ResultadoLinha(linha.linha(), g.descricao(), g.situacao(), null));
            } catch (IllegalArgumentException e) {
                resultados.add(new ResultadoLinha(linha.linha(), descrever(c), "ERRO", e.getMessage()));
            } catch (org.springframework.dao.DataAccessException e) {
                resultados.add(new ResultadoLinha(linha.linha(), descrever(c), "ERRO",
                        "O banco recusou a linha: confira o tamanho dos textos."));
            }
        }
        return resultados;
    }

    private Gravado matriz(Map<String, String> c) {
        LocalDate inicio = data(c, "inicio");
        String ibge = c.getOrDefault("ibge", "").trim();
        RegraTributaria nova = new RegraTributaria(null, c.get("ncm"), c.get("uf"), ibge.isEmpty() ? null : ibge,
                inicio, data(c, "fim"), c.get("cst"), c.get("cclasstrib"), numero(c, "cbs"), numero(c, "ibsuf"),
                numero(c, "ibsmun"), numero(c, "reducao"), numero(c, "is"), numero(c, "isunidade"), c.get("csticms"),
                numero(c, "icms"), c.get("cstipi"), numero(c, "ipi"), numero(c, "reducaoicms"), numero(c, "mva"),
                numero(c, "icmsst"));
        RegraTributaria antes = regra(nova).orElse(null);
        String descricao = "NCM " + c.get("ncm") + " em " + c.get("uf");
        if (antes == null) {
            matrizService.cadastrar(nova);
        } else {
            matrizService.atualizar(antes.id(), nova);
        }
        RegraTributaria depois = regra(nova).orElseThrow();
        return new Gravado(antes == null ? "NOVO" : "ATUALIZAR", descricao, String.valueOf(depois.id()), antes, depois);
    }

    /** A regra do mesmo NCM, destino e inicio de vigencia. */
    private Optional<RegraTributaria> regra(RegraTributaria r) {
        if (r.ncm() == null || r.ufDestino() == null) {
            return Optional.empty();
        }
        return matrizService.listar(r.ncm(), r.ufDestino()).stream()
                .filter(e -> Objects.equals(e.codigoIbgeDestino(), r.codigoIbgeDestino())
                        && e.vigenciaInicio().equals(r.vigenciaInicio()))
                .findFirst();
    }

    private Gravado aliquota(Map<String, String> c) {
        String uf = c.getOrDefault("uf", "").trim().toUpperCase();
        String ncm = c.getOrDefault("ncm", "").replaceAll("[.\\s]", "");
        Difal.Aliquota antes = aliquotaGravada(uf + "|" + ncm).orElse(null);
        difalService.salvar(new Difal.Aliquota(uf, ncm, numero(c, "interna"), numero(c, "fcp"), c.get("fonte"),
                data(c, "conferido")));
        return new Gravado(antes == null ? "NOVO" : "ATUALIZAR",
                uf + (ncm.isEmpty() ? ", alíquota geral" : ", NCM " + ncm), uf + "|" + ncm, antes,
                aliquotaGravada(uf + "|" + ncm).orElseThrow());
    }

    private Optional<Difal.Aliquota> aliquotaGravada(String chave) {
        return aliquotaUfRepository.listar().stream().filter(a -> (a.uf() + "|" + a.ncm()).equals(chave)).findFirst();
    }

    private Gravado beneficio(Map<String, String> c) {
        Impostos.Beneficio novo = BeneficioFiscalService.preparar(null, new Impostos.Beneficio(null, c.get("codigo"),
                c.get("descricao"), c.getOrDefault("tipo", "").trim().replace(' ', '_'), c.get("uf"), c.get("ncm"),
                numero(c, "percentual"), c.get("baselegal"), data(c, "inicio"), data(c, "fim")));
        Impostos.Beneficio antes = beneficioService.listar().stream()
                .filter(b -> b.uf().equals(novo.uf()) && b.ncm().equals(novo.ncm()) && b.tipo().equals(novo.tipo())
                        && b.codigo().equals(novo.codigo()) && b.inicio().equals(novo.inicio()))
                .findFirst().orElse(null);
        long id;
        if (antes == null) {
            id = beneficioService.cadastrar(novo);
        } else {
            id = antes.id();
            beneficioService.atualizar(id, novo);
        }
        return new Gravado(antes == null ? "NOVO" : "ATUALIZAR", novo.descricao() + " (" + novo.uf() + ")",
                String.valueOf(id), antes, beneficioGravado(id).orElseThrow());
    }

    private Optional<Impostos.Beneficio> beneficioGravado(long id) {
        return beneficioService.listar().stream().filter(b -> b.id() == id).findFirst();
    }

    /**
     * Volta cada registro ao que era. O que foi alterado depois da importacao fica como esta.
     *
     * @return quantas linhas ficaram como estavam
     */
    @Transactional
    public int desfazer(int id) {
        String tipo = repository.marcarDesfeita(id).orElseThrow(
                () -> new IllegalArgumentException("Importação não encontrada ou já desfeita."));
        int mantidas = 0;
        for (ImpostoRepository.Mudanca m : repository.mudancas(id)) {
            String atual = texto(switch (tipo) {
                case "MATRIZ" -> matrizAtual(m);
                case "DIFAL" -> aliquotaGravada(m.chave()).orElse(null);
                default -> beneficioGravado(Long.parseLong(m.chave())).orElse(null);
            });
            if (!Objects.equals(atual, m.depois())) {
                mantidas++;
                continue;
            }
            switch (tipo) {
                case "MATRIZ" -> {
                    if (m.antes() == null) {
                        repository.excluirRegra(Long.parseLong(m.chave()));
                    } else {
                        matrizService.atualizar(Long.parseLong(m.chave()), json.readValue(m.antes(),
                                RegraTributaria.class));
                    }
                }
                case "DIFAL" -> {
                    if (m.antes() == null) {
                        String[] chave = m.chave().split("\\|", 2);
                        repository.excluirAliquotaUf(chave[0], chave[1]);
                    } else {
                        difalService.salvar(json.readValue(m.antes(), Difal.Aliquota.class));
                    }
                }
                default -> {
                    if (m.antes() == null) {
                        beneficioService.excluir(Long.parseLong(m.chave()));
                    } else {
                        beneficioService.atualizar(Long.parseLong(m.chave()), json.readValue(m.antes(),
                                Impostos.Beneficio.class));
                    }
                }
            }
        }
        return mantidas;
    }

    private RegraTributaria matrizAtual(ImpostoRepository.Mudanca m) {
        RegraTributaria depois = json.readValue(m.depois(), RegraTributaria.class);
        return matrizService.listar(depois.ncm(), depois.ufDestino()).stream()
                .filter(r -> r.id().equals(depois.id())).findFirst().orElse(null);
    }

    private String texto(Object valor) {
        return valor == null ? null : json.writeValueAsString(valor);
    }

    private static String descrever(Map<String, String> c) {
        String descricao = (c.getOrDefault("descricao", "") + " " + c.getOrDefault("uf", "") + " "
                + c.getOrDefault("ncm", "")).trim();
        return descricao.length() > 120 ? descricao.substring(0, 120) : descricao;
    }

    static BigDecimal numero(Map<String, String> c, String campo) {
        String valor = c.getOrDefault(campo, "").replace("%", "").replace("R$", "").replaceAll("\\s", "");
        if (valor.isEmpty()) {
            return null;
        }
        if (valor.contains(",")) {
            valor = valor.replace(".", "").replace(',', '.');
        }
        if (!valor.matches("\\d{1,10}(\\.\\d{1,10})?")) {
            throw new IllegalArgumentException("Número inválido na coluna " + campo + ": " + c.get(campo));
        }
        return new BigDecimal(valor);
    }

    static LocalDate data(Map<String, String> c, String campo) {
        String valor = c.getOrDefault(campo, "").trim();
        if (valor.isEmpty()) {
            return null;
        }
        try {
            return valor.contains("/") ? LocalDate.parse(valor, DATA_BR) : LocalDate.parse(valor);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Data inválida na coluna " + campo + ": use dia/mês/ano.");
        }
    }
}
