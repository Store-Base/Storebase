package com.storebase.model;

import java.time.LocalDateTime;
import java.util.List;

/** O teste que restaura um backup num banco a parte e compara os dados. */
public final class TesteRestauracao {

    private TesteRestauracao() {}

    /**
     * @param backupDe quando o arquivo testado foi feito
     * @param detalhe  o que foi conferido, ou o que deu errado
     */
    public record Execucao(int id, LocalDateTime inicio, LocalDateTime fim, boolean sucesso, boolean automatico,
                           String arquivo, LocalDateTime backupDe, Integer tabelas, Long linhas, String detalhe,
                           String funcionario) {
    }

    public record Situacao(boolean mensal, boolean rodando, List<Execucao> execucoes) {
    }
}
