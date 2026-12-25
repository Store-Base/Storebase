package com.storebase.model;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** O backup automatico do banco inteiro, com todas as empresas. */
public final class Backup {

    private Backup() {}

    /**
     * @param dias  dias da semana em que roda
     * @param pasta onde gravar; vazia, a pasta backups do sistema
     * @param manter quantos arquivos deste backup ficam na pasta; os mais antigos sao apagados
     */
    public record Configuracao(boolean ligado, List<DayOfWeek> dias, LocalTime hora, String pasta, int manter) {

        public static final Configuracao PADRAO =
                new Configuracao(false, List.of(DayOfWeek.values()), LocalTime.NOON, "", 30);
    }

    public record Execucao(int id, LocalDateTime inicio, LocalDateTime fim, boolean sucesso, boolean automatico,
                           String arquivo, Long tamanho, String erro, String funcionario, String copia,
                           String copiaErro) {
    }

    /**
     * DESLIGADO, EM_DIA, FALHOU (a ultima tentativa deu errado), ATRASADO (passou da hora sem um que desse certo) ou
     * COPIA_FALHOU (o backup saiu, a segunda copia nao).
     */
    public enum Estado { DESLIGADO, EM_DIA, FALHOU, ATRASADO, COPIA_FALHOU }

    /** A segunda copia. A senha nunca volta do servidor. */
    public record Copia(String pasta, boolean temSenha) {
    }

    /**
     * @param pasta    o caminho completo no computador do servidor
     * @param proximo  nulo com o backup desligado
     * @param execucoes as mais recentes primeiro
     */
    public record Situacao(Configuracao configuracao, Estado estado, String pasta, LocalDateTime ultimoSucesso,
                           LocalDateTime proximo, boolean rodando, List<Execucao> execucoes, Copia copia) {
    }
}
