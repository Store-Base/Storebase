package com.storebase.model;

import java.time.LocalDateTime;
import java.util.List;

/** O estado em que a coisa estava num momento, com fotos e, se quiser, a assinatura do cliente. */
public record Vistoria(int id, Momento momento, String observacoes, LocalDateTime criadaEm, String criadaPor,
                       String assinante, String assinatura, LocalDateTime assinadaEm, List<Item> itens,
                       List<Foto> fotos) {

    public enum Momento { ENTRADA, SAIDA }

    public enum Situacao { OK, PROBLEMA, NAO_VISTO }

    public record Item(String texto, Situacao situacao, String observacao) {
    }

    public record Foto(int id, String imagem, String legenda) {
    }

    public record Entrada(Momento momento, String observacoes, List<Item> itens) {
    }

    public record NovaFoto(String imagem, String legenda) {
    }

    /** @param assinatura o desenho feito na tela, em PNG */
    public record Assinatura(String assinante, String assinatura) {
    }

    public Vistoria com(List<Item> lista, List<Foto> imagens) {
        return new Vistoria(id, momento, observacoes, criadaEm, criadaPor, assinante, assinatura, assinadaEm, lista,
                imagens);
    }
}
