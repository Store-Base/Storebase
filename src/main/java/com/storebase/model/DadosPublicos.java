package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** O que vem de consultas publicas, gratis e sem conta. Nada do cadastro vai junto, alem do que foi perguntado. */
public final class DadosPublicos {

    private DadosPublicos() {}

    /** A ultima resposta guardada de uma consulta. */
    public record Guardado(String conteudo, LocalDateTime consultadoEm) {
    }

    public record Livro(String isbn, String titulo, List<String> autores, String editora, Integer ano,
                        Integer paginas, String sinopse) {
    }

    /** O estado de um DDD. */
    public record Ddd(String ddd, String uf) {
    }

    /** @param geojson a malha dos estados, como o IBGE devolve */
    public record Malha(String geojson, LocalDateTime consultadoEm) {
    }

    /** @param referencia o ano a que a expectativa se refere */
    public record Expectativa(String indicador, String referencia, BigDecimal mediana, LocalDate data,
                              Integer respondentes) {
    }

    public record Expectativas(List<Expectativa> itens, LocalDateTime consultadoEm, String aviso) {
    }

    /** @param acumulado os doze meses ate {@code ate}, em percentual */
    public record Indice(String nome, BigDecimal acumulado, String de, String ate, LocalDateTime consultadoEm,
                         String aviso) {
    }
}
