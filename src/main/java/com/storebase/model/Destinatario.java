package com.storebase.model;

import java.time.LocalDate;

/** Para onde vai o pacote de um pedido de venda, para a etiqueta. */
public record Destinatario(int vendaId, LocalDate data, String cliente, String logradouro, String numero,
                           String complemento, String bairro, String cidade, String uf, String cep,
                           String endereco, String telefone) {
}
