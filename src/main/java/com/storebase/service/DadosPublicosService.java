package com.storebase.service;

import com.storebase.integracao.ClienteHttp;
import com.storebase.model.DadosPublicos.Ddd;
import com.storebase.model.DadosPublicos.Expectativa;
import com.storebase.model.DadosPublicos.Expectativas;
import com.storebase.model.DadosPublicos.Guardado;
import com.storebase.model.DadosPublicos.Indice;
import com.storebase.model.DadosPublicos.Livro;
import com.storebase.model.DadosPublicos.Malha;
import com.storebase.repository.DadoPublicoRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Consultas publicas: livro pelo ISBN e estado do DDD (BrasilAPI), malha dos estados (IBGE), expectativas do mercado
 * e indices de precos (Banco Central). O que muda devagar fica guardado, e vale a copia quando a internet falta.
 */
@Service
public class DadosPublicosService {

    private static final Map<String, Integer> SERIES = Map.of("IPCA", 433, "INPC", 188, "IGPM", 189);
    private static final String SEM_INTERNET = "A consulta de agora falhou; estes são os últimos dados recebidos.";

    @Value("${storebase.brasilapi.url:https://brasilapi.com.br}")
    private String brasilApi;
    @Value("${storebase.ibge.url:https://servicodados.ibge.gov.br}")
    private String ibge;
    @Value("${storebase.bcb.url:https://api.bcb.gov.br}")
    private String bancoCentral;
    @Value("${storebase.bcb-olinda.url:https://olinda.bcb.gov.br}")
    private String olinda;

    @Autowired
    private ClienteHttp http;
    @Autowired
    private DadoPublicoRepository repository;
    @Autowired
    private IntegracoesService integracoes;
    @Autowired
    private ObjectMapper json;

    public Livro livro(String informado) {
        IntegracoesService.exigir(integracoes.chaves().isbn(), "A consulta pelo ISBN");
        String isbn = informado == null ? "" : informado.replaceAll("[^0-9Xx]", "").toUpperCase();
        if (!isbnValido(isbn)) {
            throw new IllegalArgumentException("ISBN inválido. Confira os 10 ou 13 dígitos.");
        }
        JsonNode r;
        try {
            r = buscar("BrasilAPI", brasilApi + "/api/isbn/v1/" + isbn);
        } catch (ClienteHttp.Falha e) {
            throw new IllegalArgumentException(e.status() == 404 ? "Nenhum livro encontrado com este ISBN."
                    : e.getMessage());
        }
        String titulo = TextoUtil.limitar(r.path("title").asString(""), 200);
        if (titulo == null) {
            throw new IllegalArgumentException("Nenhum livro encontrado com este ISBN.");
        }
        String subtitulo = TextoUtil.limitar(r.path("subtitle").asString(""), 200);
        List<String> autores = new ArrayList<>();
        for (JsonNode autor : r.path("authors")) {
            String nome = TextoUtil.limitar(autor.asString(""), 120);
            if (nome != null) {
                autores.add(nome);
            }
        }
        return new Livro(isbn, subtitulo == null ? titulo : titulo + ": " + subtitulo, autores,
                TextoUtil.limitar(r.path("publisher").asString(""), 100), inteiro(r.path("year")),
                inteiro(r.path("page_count")), TextoUtil.limitar(r.path("synopsis").asString(""), 2000));
    }

    /** O digito verificador do ISBN-10 e do ISBN-13. */
    static boolean isbnValido(String isbn) {
        if (isbn.matches("\\d{9}[0-9X]")) {
            int soma = 0;
            for (int i = 0; i < 10; i++) {
                soma += (10 - i) * (isbn.charAt(i) == 'X' ? 10 : isbn.charAt(i) - '0');
            }
            return soma % 11 == 0;
        }
        if (isbn.matches("97[89]\\d{10}")) {
            int soma = 0;
            for (int i = 0; i < 13; i++) {
                soma += (isbn.charAt(i) - '0') * (i % 2 == 0 ? 1 : 3);
            }
            return soma % 10 == 0;
        }
        return false;
    }

    /** So o DDD e enviado. */
    public Ddd ddd(String ddd) {
        IntegracoesService.exigir(integracoes.chaves().ddd(), "A conferência do telefone");
        if (ddd == null || !ddd.matches("[1-9][1-9]")) {
            throw new IllegalArgumentException("DDD inválido.");
        }
        // O estado de um DDD nao muda: uma consulta basta.
        Guardado guardado = repository.buscar("ddd-" + ddd).orElse(null);
        if (guardado != null) {
            return new Ddd(ddd, guardado.conteudo());
        }
        String uf;
        try {
            uf = buscar("BrasilAPI", brasilApi + "/api/ddd/v1/" + ddd).path("state").asString("");
        } catch (ClienteHttp.Falha e) {
            throw new IllegalArgumentException(e.getMessage());
        }
        if (!uf.matches("[A-Z]{2}")) {
            throw new IllegalArgumentException("A BrasilAPI não informou o estado deste DDD.");
        }
        repository.salvar("ddd-" + ddd, uf);
        return new Ddd(ddd, uf);
    }

    /** Baixada uma vez e guardada: depois o mapa abre sem internet. */
    public Malha malha() {
        IntegracoesService.exigir(integracoes.chaves().mapaBrasil(), "O mapa do Brasil");
        Guardado guardado = repository.buscar("malha-uf").orElse(null);
        if (guardado != null) {
            return new Malha(guardado.conteudo(), guardado.consultadoEm());
        }
        JsonNode r;
        try {
            r = buscar("IBGE", ibge + "/api/v3/malhas/paises/BR?intrarregiao=UF&qualidade=minima"
                    + "&formato=application/vnd.geo%2Bjson");
        } catch (ClienteHttp.Falha e) {
            throw new IllegalArgumentException(e.getMessage());
        }
        // 26 estados e o Distrito Federal: menos que isso, a resposta veio pela metade.
        if (r.path("features").size() < 27) {
            throw new IllegalArgumentException("O IBGE não devolveu o mapa completo. Tente de novo mais tarde.");
        }
        String geojson = json.writeValueAsString(r);
        repository.salvar("malha-uf", geojson);
        return new Malha(geojson, LocalDateTime.now());
    }

    /** O boletim sai uma vez por semana: a consulta do dia vale o dia todo. */
    public Expectativas expectativas(boolean agora) {
        IntegracoesService.exigir(integracoes.chaves().expectativas(), "As expectativas do mercado");
        Guardado guardado = repository.buscar("expectativas").orElse(null);
        if (guardado != null && !agora && guardado.consultadoEm().toLocalDate().equals(LocalDate.now())) {
            return lidas(guardado, null);
        }
        try {
            String filtro = "baseCalculo eq 0 and Data ge '" + LocalDate.now().minusDays(20) + "' and ("
                    + "Indicador eq 'IPCA' or Indicador eq 'IGP-M' or Indicador eq 'Selic' or "
                    + "Indicador eq 'Câmbio' or Indicador eq 'PIB Total')";
            JsonNode r = buscar("Banco Central", olinda + "/olinda/servico/Expectativas/versao/v1/odata/"
                    + "ExpectativasMercadoAnuais?$filter=" + ClienteHttp.codificar(filtro).replace("+", "%20")
                    + "&$orderby=Data%20desc&$top=2000&$format=json");
            List<Expectativa> itens = ultimas(r.path("value"));
            if (itens.isEmpty()) {
                throw new ClienteHttp.Falha(0, "", "O Banco Central não devolveu expectativas.");
            }
            repository.salvar("expectativas", json.writeValueAsString(itens));
            return new Expectativas(itens, LocalDateTime.now(), null);
        } catch (ClienteHttp.Falha e) {
            if (guardado == null) {
                throw new IllegalArgumentException(e.getMessage());
            }
            return lidas(guardado, SEM_INTERNET);
        }
    }

    /** De cada indicador e ano, a pesquisa mais nova. Do ano atual aos dois seguintes. */
    private static List<Expectativa> ultimas(JsonNode linhas) {
        int ano = LocalDate.now().getYear();
        Map<String, Expectativa> porAno = new LinkedHashMap<>();
        for (JsonNode linha : linhas) {
            String indicador = linha.path("Indicador").asString("");
            String referencia = linha.path("DataReferencia").asString("");
            if (!referencia.matches("\\d{4}") || Integer.parseInt(referencia) < ano
                    || Integer.parseInt(referencia) > ano + 2 || !linha.path("Mediana").isNumber()) {
                continue;
            }
            LocalDate data;
            try {
                data = LocalDate.parse(linha.path("Data").asString(""));
            } catch (DateTimeParseException e) {
                continue;
            }
            Expectativa nova = new Expectativa(indicador, referencia, linha.path("Mediana").decimalValue(), data,
                    inteiro(linha.path("numeroRespondentes")));
            porAno.merge(indicador + referencia, nova, (a, b) -> b.data().isAfter(a.data()) ? b : a);
        }
        return porAno.values().stream()
                .sorted(Comparator.comparing(Expectativa::indicador).thenComparing(Expectativa::referencia)).toList();
    }

    private Expectativas lidas(Guardado guardado, String aviso) {
        return new Expectativas(json.readValue(guardado.conteudo(), new TypeReference<List<Expectativa>>() {
        }), guardado.consultadoEm(), aviso);
    }

    private record Acumulado(BigDecimal valor, String de, String ate) {
    }

    /** Os ultimos doze meses publicados, compostos mes a mes. */
    public Indice indice(String nome) {
        IntegracoesService.exigir(integracoes.chaves().indices(), "A consulta dos índices");
        Integer serie = nome == null ? null : SERIES.get(nome);
        if (serie == null) {
            throw new IllegalArgumentException("Índice desconhecido.");
        }
        String chave = "indice-" + nome;
        Guardado guardado = repository.buscar(chave).orElse(null);
        if (guardado != null && guardado.consultadoEm().toLocalDate().equals(LocalDate.now())) {
            return lido(nome, guardado, null);
        }
        try {
            JsonNode r = buscar("Banco Central", bancoCentral + "/dados/serie/bcdata.sgs." + serie
                    + "/dados/ultimos/12?formato=json");
            Acumulado acumulado = acumular(r);
            repository.salvar(chave, json.writeValueAsString(acumulado));
            return new Indice(nome, acumulado.valor(), acumulado.de(), acumulado.ate(), LocalDateTime.now(), null);
        } catch (ClienteHttp.Falha e) {
            if (guardado == null) {
                throw new IllegalArgumentException(e.getMessage());
            }
            return lido(nome, guardado, SEM_INTERNET);
        }
    }

    private static Acumulado acumular(JsonNode meses) {
        if (meses.size() != 12) {
            throw new ClienteHttp.Falha(0, "", "O Banco Central não devolveu os doze meses do índice.");
        }
        BigDecimal fator = BigDecimal.ONE;
        for (JsonNode mes : meses) {
            try {
                BigDecimal taxa = new BigDecimal(mes.path("valor").asString(""));
                fator = fator.multiply(BigDecimal.ONE.add(taxa.movePointLeft(2)), MathContext.DECIMAL64);
            } catch (NumberFormatException e) {
                throw new ClienteHttp.Falha(0, "", "O Banco Central devolveu um valor que não é número.");
            }
        }
        return new Acumulado(fator.subtract(BigDecimal.ONE).movePointRight(2).setScale(2, RoundingMode.HALF_UP),
                mes(meses.get(0)), mes(meses.get(11)));
    }

    /** "01/11/2026" vira "2026-11". */
    private static String mes(JsonNode linha) {
        String data = linha.path("data").asString("");
        return data.length() == 10 ? data.substring(6) + "-" + data.substring(3, 5) : data;
    }

    private Indice lido(String nome, Guardado guardado, String aviso) {
        Acumulado a = json.readValue(guardado.conteudo(), Acumulado.class);
        return new Indice(nome, a.valor(), a.de(), a.ate(), guardado.consultadoEm(), aviso);
    }

    private JsonNode buscar(String servico, String url) {
        return http.enviar(servico, "GET", url, Map.of("Accept", "application/json"), null);
    }

    private static Integer inteiro(JsonNode no) {
        return no.isNumber() ? no.intValue() : null;
    }
}
