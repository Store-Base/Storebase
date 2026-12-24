package com.storebase.service;

import com.storebase.model.Quadro.Cartao;
import com.storebase.model.Quadro.Coluna;
import com.storebase.model.Quadro.Entrada;
import com.storebase.model.Quadro.Etiqueta;
import com.storebase.model.Quadro.Prioridade;
import com.storebase.repository.IntegracaoRepository;
import com.storebase.repository.QuadroRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** O cartao como um conjunto de campos em texto, para comparar com o outro lado e gravar o que vier dele. */
@Component
public class CartoesSincronizados {

    public static final String TITULO = "título";
    public static final String DESCRICAO = "descrição";
    public static final String PRAZO = "prazo";
    public static final String COLUNA = "coluna";
    public static final String PRIORIDADE = "prioridade";
    public static final String ETIQUETAS = "etiquetas";

    @Autowired
    private QuadroRepository quadro;

    @Autowired
    private IntegracaoRepository integracao;

    @Autowired
    private ObjectMapper json;

    public Map<String, String> campos(Cartao c, List<Coluna> colunas, List<Etiqueta> etiquetas) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put(TITULO, c.titulo());
        campos.put(DESCRICAO, c.descricao() == null ? "" : c.descricao());
        campos.put(PRAZO, prazo(c.data(), c.hora()));
        campos.put(COLUNA, colunas.stream().filter(x -> x.id() == c.colunaId()).map(Coluna::nome).findFirst()
                .orElse(""));
        campos.put(PRIORIDADE, c.prioridade().name());
        campos.put(ETIQUETAS, etiquetas.stream().filter(e -> c.etiquetas().contains(e.id())).map(Etiqueta::nome)
                .sorted(String.CASE_INSENSITIVE_ORDER).collect(Collectors.joining(",")));
        return campos;
    }

    /** "2026-12-24" no dia todo, "2026-12-24T14:30" com hora, vazio sem prazo. */
    public static String prazo(LocalDate data, LocalTime hora) {
        if (data == null) {
            return "";
        }
        return hora == null ? data.toString() : data + "T" + String.format("%02d:%02d", hora.getHour(),
                hora.getMinute());
    }

    public static LocalDate dia(String prazo) {
        return prazo == null || prazo.isEmpty() ? null : LocalDate.parse(prazo.substring(0, 10));
    }

    public static LocalTime hora(String prazo) {
        return prazo == null || prazo.length() <= 10 ? null : LocalDateTime.parse(prazo).toLocalTime();
    }

    public String escrever(Map<String, String> campos) {
        return json.writeValueAsString(campos);
    }

    public Map<String, String> ler(String texto) {
        return json.readValue(texto, new TypeReference<LinkedHashMap<String, String>>() {
        });
    }

    /**
     * Grava aqui os campos que vieram diferentes do outro lado. Coluna e etiqueta que nao existem sao criadas.
     *
     * @param conclui se uma coluna nova com este nome conclui
     */
    public void aplicar(Cartao c, Map<String, String> atuais, Map<String, String> novos,
                        java.util.function.Predicate<String> conclui) {
        Map<String, String> v = new LinkedHashMap<>(atuais);
        v.putAll(novos);
        if (!v.equals(atuais)) {
            integracao.aplicar(c.id(), v.get(TITULO), v.get(DESCRICAO).isEmpty() ? null : v.get(DESCRICAO),
                    dia(v.get(PRAZO)), hora(v.get(PRAZO)), v.get(PRIORIDADE));
        }
        if (!v.get(ETIQUETAS).equals(atuais.get(ETIQUETAS))) {
            quadro.definirEtiquetas(c.id(), idsDasEtiquetas(v.get(ETIQUETAS)));
        }
        if (!v.get(COLUNA).equalsIgnoreCase(atuais.get(COLUNA)) && !v.get(COLUNA).isEmpty()) {
            quadro.mover(c.id(), coluna(v.get(COLUNA), conclui.test(v.get(COLUNA))), null, null);
        }
    }

    /** Cria o cartao que nasceu do outro lado. */
    public int criar(Map<String, String> v, int dono, java.util.function.Predicate<String> conclui) {
        String nome = v.getOrDefault(COLUNA, "");
        Coluna coluna = nome.isEmpty()
                ? quadro.colunas().stream().filter(x -> !x.conclui()).findFirst().orElseThrow()
                : coluna(nome, conclui.test(nome));
        String prazo = v.getOrDefault(PRAZO, "");
        String descricao = v.getOrDefault(DESCRICAO, "");
        int id = quadro.inserir(new Entrada(v.get(TITULO), descricao.isEmpty() ? null : descricao, coluna.id(),
                Prioridade.valueOf(v.getOrDefault(PRIORIDADE, "NORMAL")), dono, List.of(), dia(prazo), hora(prazo),
                null, null, null, List.of()), dono);
        quadro.definirEtiquetas(id, idsDasEtiquetas(v.getOrDefault(ETIQUETAS, "")));
        quadro.mover(id, coluna, null, null);
        return id;
    }

    private Coluna coluna(String nome, boolean conclui) {
        return quadro.colunas().stream().filter(x -> x.nome().equalsIgnoreCase(nome)).findFirst().orElseGet(() -> {
            int id = quadro.inserirColuna(nome, conclui ? "#16a34a" : "#64748b", null, conclui);
            return quadro.colunas().stream().filter(x -> x.id() == id).findFirst().orElseThrow();
        });
    }

    private List<Integer> idsDasEtiquetas(String nomes) {
        List<Integer> ids = new ArrayList<>();
        Arrays.stream(nomes.split(",")).filter(n -> !n.isBlank()).forEach(nome -> ids.add(quadro.etiquetas().stream()
                .filter(e -> e.nome().equalsIgnoreCase(nome)).map(Etiqueta::id).findFirst()
                .orElseGet(() -> quadro.inserirEtiqueta(nome, "#64748b"))));
        return ids;
    }
}
