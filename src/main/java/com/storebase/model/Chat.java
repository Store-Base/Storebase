package com.storebase.model;

import java.time.LocalDateTime;
import java.util.List;

/** Conversa entre duas pessoas. Cada uma so enxerga as proprias; nem o administrador le as dos outros. */
public final class Chat {

    private Chat() {}

    /** @param disponivel falso para quem saiu ou perdeu o acesso ao chat: so da para ler o que ja foi dito */
    public record Conversa(int id, String nome, boolean disponivel, LocalDateTime ultimaEm, int naoLidas) {
    }

    /** @param ilegivel gravada com outra chave: o texto nao pode ser aberto */
    public record Mensagem(long id, boolean minha, String texto, LocalDateTime enviadaEm, boolean lida,
                           boolean ilegivel) {
    }

    /** Como esta gravada. */
    public record Cifrada(long id, int deId, int paraId, LocalDateTime enviadaEm, boolean lida, byte[] conteudo) {
    }

    /** O que o aviso do topo mostra. */
    public record NaoLidas(int total, long ultimaId, String de) {
    }

    public record Envio(String texto) {
    }

    /** @param maisAntigas ha mensagens antes da primeira desta lista */
    public record Pagina(List<Mensagem> mensagens, boolean maisAntigas) {
    }
}
