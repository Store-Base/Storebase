package com.storebase.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.LocalDateTime;
import java.util.List;

/**
 * NFC-e de uma venda, emitida em homologacao simulada.
 *
 * @param xml    o nfeProc completo, com a assinatura e o protocolo; baixado a parte
 * @param cupom  nulo so no registro que acabou de sair do banco
 */
public record Nfce(Integer vendaId, int serie, int numero, String chave, String protocolo, LocalDateTime emitidaEm,
                   LocalDateTime canceladaEm, List<String> avisos, @JsonIgnore String xml, String qrCode,
                   String urlChave, CupomNfce cupom) {
}
