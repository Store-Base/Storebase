package com.storebase.nfce;

/**
 * Quem autoriza a NFC-e. Hoje e o {@link SimuladorSefaz}. A homologacao de verdade entra como outra
 * implementacao, que envia o XML assinado ao web service da SEFAZ do estado e devolve o nfeProc.
 */
public interface AutorizadorNfce {

    /** @param xml o nfeProc: a nota assinada com o protocolo */
    record Autorizacao(String xml, String protocolo) {
    }

    /** Lanca IllegalArgumentException com o motivo quando a nota e rejeitada. */
    Autorizacao autorizar(String xmlAssinado);
}
