package com.storebase.model;

import java.math.BigDecimal;

/**
 * Como a etiqueta sai no papel. Medidas em milimetros.
 *
 * @param folha  A4, com varias linhas por pagina, ou ROLO, em que cada pagina e uma linha da bobina
 * @param linhas so vale na folha A4
 * @param fonte  tamanho da letra, em pontos
 * @param texto  linha livre, igual em todas as etiquetas
 */
public record ModeloEtiqueta(Integer id, String nome, Folha folha, BigDecimal largura, BigDecimal altura,
                             Integer colunas, Integer linhas, BigDecimal margemSuperior, BigDecimal margemEsquerda,
                             BigDecimal espacoHorizontal, BigDecimal espacoVertical, Integer fonte,
                             boolean mostrarLoja, boolean mostrarNome, boolean mostrarMarca, boolean mostrarPreco,
                             boolean mostrarBarras, boolean mostrarCodigo, String texto, boolean mostrarLocalizacao) {

    public enum Folha { A4, ROLO }
}
