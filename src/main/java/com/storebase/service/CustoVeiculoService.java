package com.storebase.service;

import com.storebase.integracao.ClienteHttp;
import com.storebase.model.CustoVeiculo;
import com.storebase.model.CustoVeiculo.*;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.CustoVeiculoRepository;
import com.storebase.repository.VeiculoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class CustoVeiculoService {
    private final CustoVeiculoRepository repository;
    private final VeiculoRepository veiculos;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;
    private final ClienteHttp http;
    private final String brasilApi;

    public CustoVeiculoService(CustoVeiculoRepository repository, VeiculoRepository veiculos,
                               EmpresaService empresas, AuditoriaService auditoria, ClienteHttp http,
                               @Value("${storebase.brasilapi.url:https://brasilapi.com.br}") String brasilApi) {
        this.repository = repository;
        this.veiculos = veiculos;
        this.empresas = empresas;
        this.auditoria = auditoria;
        this.http = http;
        this.brasilApi = brasilApi;
    }

    public List<VeiculoOpcao> opcoes() {
        empresas.conferirFrota();
        return repository.veiculos();
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Painel painel(Integer veiculo, LocalDate inicio, LocalDate fim) {
        empresas.conferirFrota();
        if (inicio == null || fim == null || inicio.isAfter(fim))
            throw new IllegalArgumentException("Confira o período.");
        if (ChronoUnit.MONTHS.between(YearMonth.from(inicio), YearMonth.from(fim)) > 60)
            throw new IllegalArgumentException("Informe um período de até 60 meses.");
        List<VeiculoOpcao> frota = repository.veiculos();
        if (veiculo != null) {
            frota = frota.stream().filter(v -> v.id() == veiculo).toList();
            if (frota.isEmpty()) throw new IllegalArgumentException("Veículo não encontrado.");
        }
        return consolidar(frota, repository.abastecimentos(veiculo, inicio, fim),
                repository.manutencoes(veiculo, inicio, fim), repository.viagens(veiculo, inicio, fim),
                repository.avaliacoesFipe(veiculo), inicio, fim);
    }

    public List<CotacaoFipe> consultarFipe(String codigoInformado, Integer ano) {
        empresas.conferirFrota();
        String codigo = normalizarCodigoFipe(codigoInformado, true);
        JsonNode resposta;
        try {
            resposta = http.enviar("BrasilAPI", "GET", brasilApi + "/api/fipe/preco/v1/" + codigo,
                    Map.of("Accept", "application/json"), null);
        } catch (ClienteHttp.Falha e) {
            if (e.status() == 404)
                throw new IllegalArgumentException("Código FIPE não encontrado na BrasilAPI. Informe o valor manualmente.");
            throw new IllegalArgumentException(e.getMessage() + " Você pode registrar o valor FIPE manualmente.");
        }
        List<CotacaoFipe> cotacoes = lerCotacoesFipe(resposta, codigo, ano);
        if (cotacoes.isEmpty())
            throw new IllegalArgumentException("Nenhum preço retornado pela BrasilAPI. Informe o valor manualmente.");
        return cotacoes;
    }

    @Transactional
    public AvaliacaoFipe registrarFipe(EntradaFipe entrada) {
        empresas.conferirFrota();
        EntradaFipe e = validarFipe(entrada, LocalDate.now());
        veiculos.travar(e.veiculoId()).orElseThrow(() -> new IllegalArgumentException("Veículo não encontrado."));
        int id;
        try {
            id = repository.inserirFipe(e, UsuarioAtual.id());
        } catch (DuplicateKeyException ex) {
            throw new IllegalArgumentException("Já existe uma avaliação FIPE ativa para este veículo nessa data.", ex);
        }
        auditoria.registrarCadastro(Entidade.AVALIACAO_FIPE, id);
        return buscarFipe(id, false);
    }

    @Transactional
    public AvaliacaoFipe cancelarFipe(int id, CancelamentoFipe c) {
        empresas.conferirFrota();
        AvaliacaoFipe atual = buscarFipe(id, true);
        if (!Objects.equals(atual.revisao(), c == null ? null : c.revisao()))
            throw new IllegalArgumentException("A avaliação FIPE mudou. Atualize a tela antes de alterar novamente.");
        if (atual.canceladoEm() != null) throw new IllegalArgumentException("Avaliação FIPE já cancelada.");
        String motivo = texto(c.motivo(), 250, "Motivo", true);
        repository.cancelarFipe(id, motivo, UsuarioAtual.id());
        auditoria.registrarAcontecimento(Entidade.AVALIACAO_FIPE, id, atual.mesReferencia(), Acao.CANCELADA,
                List.of(new Alteracao("motivo_cancelamento", null, motivo)));
        return buscarFipe(id, false);
    }

    private AvaliacaoFipe buscarFipe(int id, boolean travar) {
        return repository.buscarFipe(id, travar).orElseThrow(() -> new IllegalArgumentException("Avaliação FIPE não encontrada."));
    }

    static EntradaFipe validarFipe(EntradaFipe e, LocalDate hoje) {
        if (e == null || e.veiculoId() == null || e.veiculoId() <= 0 || e.dataReferencia() == null
                || e.dataReferencia().isAfter(hoje) || e.valor() == null || e.valor().signum() <= 0
                || e.valor().compareTo(new BigDecimal("999999999999.99")) > 0 || e.valor().stripTrailingZeros().scale() > 2)
            throw new IllegalArgumentException("Confira veículo, data até hoje e valor positivo com até duas casas decimais.");
        OrigemFipe origem = e.origem() == null ? OrigemFipe.MANUAL : e.origem();
        String codigo = normalizarCodigoFipe(e.codigoFipe(), origem == OrigemFipe.BRASILAPI);
        return new EntradaFipe(e.veiculoId(), codigo, texto(e.mesReferencia(), 40, "Mês de referência", true),
                e.dataReferencia(), e.valor().setScale(2), origem, texto(e.observacoes(), 500, "Observações", false));
    }

    static String normalizarCodigoFipe(String informado, boolean obrigatorio) {
        String s = informado == null ? "" : informado.strip().replaceAll("\\s+", "");
        if (s.isEmpty()) {
            if (obrigatorio) throw new IllegalArgumentException("Informe o código FIPE no formato 000000-0.");
            return null;
        }
        if (s.matches("^[0-9]{7}$")) s = s.substring(0, 6) + "-" + s.substring(6);
        if (!s.matches("^[0-9]{6}-[0-9]$"))
            throw new IllegalArgumentException("Código FIPE inválido. Use o formato 000000-0.");
        return s;
    }

    static List<CotacaoFipe> lerCotacoesFipe(JsonNode raiz, String codigoPadrao, Integer anoPreferido) {
        List<CotacaoFipe> lista = new ArrayList<>();
        Iterable<JsonNode> nos = raiz != null && raiz.isArray() ? raiz : raiz == null ? List.of() : List.of(raiz);
        for (JsonNode no : nos) {
            BigDecimal valor = lerMoedaFipe(campoTexto(no, "valor", "Valor"));
            if (valor == null) continue;
            String codigo = normalizarCodigoFipe(campoTexto(no, "codigoFipe", "codigo_fipe", "CodigoFipe"), false);
            String mes = campoTexto(no, "mesReferencia", "mes_referencia", "MesReferencia");
            int ano = campoInteiro(no, "anoModelo", "ano_modelo", "AnoModelo");
            lista.add(new CotacaoFipe(codigo == null ? codigoPadrao : codigo,
                    limitar(campoTexto(no, "marca", "Marca"), 60, ""),
                    limitar(campoTexto(no, "modelo", "Modelo"), 90, ""), ano,
                    limitar(campoTexto(no, "combustivel", "Combustivel"), 40, ""),
                    limitar(mes, 40, "Referência atual"), valor));
        }
        lista.sort(Comparator.<CotacaoFipe, Boolean>comparing(c -> anoPreferido == null || c.anoModelo() != anoPreferido)
                .thenComparing(Comparator.comparingInt(CotacaoFipe::anoModelo).reversed()));
        return lista;
    }

    static BigDecimal lerMoedaFipe(String texto) {
        if (texto == null) return null;
        String limpo = texto.replaceAll("[^0-9,.-]", "");
        if (limpo.isEmpty()) return null;
        if (limpo.contains(",")) limpo = limpo.replace(".", "").replace(',', '.');
        try {
            BigDecimal v = new BigDecimal(limpo).setScale(2, RoundingMode.HALF_UP);
            return v.signum() > 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Painel consolidar(List<VeiculoOpcao> veiculos, List<GastoCombustivel> abastecimentos,
                             List<GastoManutencao> manutencoes, List<TrechoViagem> viagens,
                             List<AvaliacaoFipe> avaliacoes, LocalDate inicio, LocalDate fim) {
        BigDecimal totalOperacional = abastecimentos.stream().map(GastoCombustivel::total).reduce(Dinheiro.ZERO, BigDecimal::add)
                .add(manutencoes.stream().map(m -> m.pecas().add(m.maoObra()).add(m.outros())).reduce(Dinheiro.ZERO, BigDecimal::add));

        List<CustoVeiculo> bruto = new ArrayList<>();
        for (VeiculoOpcao v : veiculos) {
            var comb = abastecimentos.stream().filter(a -> a.veiculoId() == v.id()).toList();
            var man = manutencoes.stream().filter(m -> m.veiculoId() == v.id()).toList();
            var trechos = viagens.stream().filter(t -> t.veiculoId() == v.id()).toList();
            var fipes = avaliacoes.stream().filter(f -> f.veiculoId() == v.id() && f.canceladoEm() == null
                    && !f.dataReferencia().isAfter(fim))
                    .sorted(Comparator.comparing(AvaliacaoFipe::dataReferencia).thenComparingInt(AvaliacaoFipe::id))
                    .toList();

            BigDecimal litros = comb.stream().map(GastoCombustivel::litros).reduce( new BigDecimal("0.000"), BigDecimal::add);
            BigDecimal cComb = Dinheiro.somar(comb, GastoCombustivel::total);
            BigDecimal pecas = Dinheiro.somar(man, GastoManutencao::pecas);
            BigDecimal maoObra = Dinheiro.somar(man, GastoManutencao::maoObra);
            BigDecimal outros = Dinheiro.somar(man, GastoManutencao::outros);
            BigDecimal cMan = pecas.add(maoObra).add(outros);
            BigDecimal oper = cComb.add(cMan);
            long km = kmRodados(comb, man, trechos);

            AvaliacaoFipe atual = fipes.isEmpty() ? null : fipes.get(fipes.size() - 1);
            AvaliacaoFipe base = fipeBase(fipes, inicio);
            BigDecimal variacao = base != null && atual != null && base.id() != atual.id()
                    ? atual.valor().subtract(base.valor()) : null;
            BigDecimal desval = variacao != null && variacao.signum() < 0 ? variacao.negate() : Dinheiro.ZERO;

            bruto.add(new CustoVeiculo(0, v.id(), v.placa(), v.numeroFrota(), v.marcaModelo(), v.situacao(), v.km(),
                    comb.size(), litros, cComb, man.size(), pecas, maoObra, outros, cMan, oper,
                    Dinheiro.percentual(oper, totalOperacional), km, custoKm(oper, km),
                    base != null && atual != null && base.id() != atual.id() ? base.valor() : null,
                    atual == null ? null : atual.valor(), atual == null ? null : atual.mesReferencia(),
                    variacao, desval));
        }

        bruto.sort(Comparator.comparing(CustoVeiculo::operacional).reversed()
                .thenComparing(Comparator.comparing(CustoVeiculo::desvalorizacaoFipe).reversed())
                .thenComparing(CustoVeiculo::numeroFrota).thenComparing(CustoVeiculo::placa));
        List<CustoVeiculo> ranking = new ArrayList<>(bruto.size());
        for (int i = 0; i < bruto.size(); i++) {
            CustoVeiculo c = bruto.get(i);
            ranking.add(new CustoVeiculo(i + 1, c.veiculoId(), c.placa(), c.numeroFrota(), c.marcaModelo(),
                    c.situacao(), c.kmAtual(), c.abastecimentos(), c.litros(), c.combustivel(), c.manutencoes(),
                    c.pecas(), c.maoObra(), c.outros(), c.manutencao(), c.operacional(), c.participacao(),
                    c.kmRodados(), c.custoPorKm(), c.fipeAnterior(), c.fipeAtual(), c.mesReferenciaFipe(),
                    c.variacaoFipe(), c.desvalorizacaoFipe()));
        }

        List<MesCusto> evolucao = new ArrayList<>();
        for (YearMonth ym = YearMonth.from(inicio), ultimo = YearMonth.from(fim); !ym.isAfter(ultimo); ym = ym.plusMonths(1)) {
            YearMonth mes = ym;
            var combMes = abastecimentos.stream().filter(a -> YearMonth.from(a.data()).equals(mes)).toList();
            var manMes = manutencoes.stream().filter(m -> YearMonth.from(m.data()).equals(mes)).toList();
            var viaMes = viagens.stream().filter(t -> YearMonth.from(t.data()).equals(mes)).toList();
            BigDecimal cComb = Dinheiro.somar(combMes, GastoCombustivel::total);
            BigDecimal cMan = manMes.stream().map(m -> m.pecas().add(m.maoObra()).add(m.outros()))
                    .reduce(Dinheiro.ZERO, BigDecimal::add);
            BigDecimal oper = cComb.add(cMan);
            long kmMes = 0;
            for (VeiculoOpcao v : veiculos) {
                kmMes += kmRodados(combMes.stream().filter(a -> a.veiculoId() == v.id()).toList(),
                        manMes.stream().filter(m -> m.veiculoId() == v.id()).toList(),
                        viaMes.stream().filter(t -> t.veiculoId() == v.id()).toList());
            }
            evolucao.add(new MesCusto(mes.toString(), cComb, cMan, oper, kmMes, custoKm(oper, kmMes)));
        }

        BigDecimal totalComb = Dinheiro.somar(ranking, CustoVeiculo::combustivel);
        BigDecimal totalPecas = Dinheiro.somar(ranking, CustoVeiculo::pecas);
        BigDecimal totalMao = Dinheiro.somar(ranking, CustoVeiculo::maoObra);
        BigDecimal totalOutros = Dinheiro.somar(ranking, CustoVeiculo::outros);
        BigDecimal totalMan = totalPecas.add(totalMao).add(totalOutros);
        BigDecimal totalLitros = ranking.stream().map(CustoVeiculo::litros).reduce(new BigDecimal("0.000"), BigDecimal::add);
        long totalAbast = ranking.stream().mapToLong(CustoVeiculo::abastecimentos).sum();
        long totalManut = ranking.stream().mapToLong(CustoVeiculo::manutencoes).sum();
        long totalKm = ranking.stream().mapToLong(CustoVeiculo::kmRodados).sum();
        BigDecimal totalFipe = ranking.stream().map(CustoVeiculo::fipeAtual).filter(Objects::nonNull)
                .reduce(Dinheiro.ZERO, BigDecimal::add);
        BigDecimal totalDesval = Dinheiro.somar(ranking, CustoVeiculo::desvalorizacaoFipe);
        long avaliados = ranking.stream().filter(c -> c.fipeAtual() != null).count();

        return new Painel(ranking, evolucao, avaliacoes, new Resumo(totalComb, totalMan, totalPecas, totalMao,
                totalOutros, totalOperacional, totalLitros, totalAbast, totalManut, totalKm,
                custoKm(totalOperacional, totalKm), totalFipe, totalDesval, avaliados));
    }

    /** Usa a maior distância entre as viagens retornadas e a diferença de hodômetro observada no recorte. */
    static long kmRodados(List<GastoCombustivel> comb, List<GastoManutencao> man, List<TrechoViagem> viagens) {
        long kmViagens = viagens.stream().mapToLong(t -> Math.max(0L, (long) t.kmRetorno() - t.kmSaida())).sum();
        int menor = Integer.MAX_VALUE, maior = Integer.MIN_VALUE, leituras = 0;
        for (GastoCombustivel a : comb) { menor = Math.min(menor, a.km()); maior = Math.max(maior, a.km()); leituras++; }
        for (GastoManutencao m : man) { menor = Math.min(menor, m.km()); maior = Math.max(maior, m.km()); leituras++; }
        for (TrechoViagem t : viagens) {
            menor = Math.min(menor, Math.min(t.kmSaida(), t.kmRetorno()));
            maior = Math.max(maior, Math.max(t.kmSaida(), t.kmRetorno()));
            leituras += 2;
        }
        long amplitude = leituras >= 2 ? Math.max(0L, (long) maior - menor) : 0L;
        return Math.max(kmViagens, amplitude);
    }

    private static AvaliacaoFipe fipeBase(List<AvaliacaoFipe> ordenadas, LocalDate inicio) {
        if (ordenadas.size() < 2) return null;
        AvaliacaoFipe antes = null;
        for (AvaliacaoFipe f : ordenadas) {
            if (f.dataReferencia().isBefore(inicio)) antes = f;
        }
        return antes != null ? antes : ordenadas.get(0);
    }

    private static BigDecimal custoKm(BigDecimal valor, long km) {
        return km > 0 ? valor.divide(BigDecimal.valueOf(km), 2, RoundingMode.HALF_UP) : null;
    }

    private static String campoTexto(JsonNode no, String... nomes) {
        for (String n : nomes) {
            JsonNode c = no.path(n);
            if (c.isString()) return c.stringValue();
        }
        return null;
    }

    private static int campoInteiro(JsonNode no, String... nomes) {
        for (String n : nomes) {
            JsonNode c = no.path(n);
            if (c.isNumber()) return c.intValue();
        }
        return 0;
    }

    private static String limitar(String v, int max, String padrao) {
        String s = v == null ? "" : v.strip();
        if (s.isEmpty()) return padrao;
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static String texto(String v, int limite, String nome, boolean obrigatorio) {
        String s = v == null ? "" : v.strip();
        if (s.length() > limite || (obrigatorio && s.isEmpty()))
            throw new IllegalArgumentException("Confira o campo " + nome + ".");
        return s.isEmpty() ? null : s;
    }
}
