package com.storebase.model;

/** O pedido de compra foi recebido ou cancelado. Quem esperava por ele reage na mesma transacao. */
public record PedidoCompraEncerrado(int pedidoId, PedidoCompra.Status status) {
}
