package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Perdas e quebras: o que saiu do estoque sem venda. */
public final class Perda {

    private Perda() {}

    /** @param inventario o motivo usado pela diferenca de inventario */
    public record Motivo(int id, String nome, boolean ativo, boolean inventario) {
    }

    /**
     * @param limiteSenha          acima deste valor pede a senha do gerente; nulo nao pede
     * @param inventarioViraPerda  a falta achada no inventario entra como perda
     */
    public record Configuracao(BigDecimal limiteSenha, boolean inventarioViraPerda) {

        public static final Configuracao PADRAO = new Configuracao(null, true);
    }

    public record Pedido(Integer produtoId, @Qtd BigDecimal quantidade, Integer motivoId, String observacao,
                         String foto, Integer autorizacaoId) {
    }

    public record Estorno(String motivo, Integer autorizacaoId) {
    }

    public record Registro(int id, LocalDateTime data, int produtoId, String produto, BigDecimal quantidade,
                           BigDecimal custoUnitario, BigDecimal valor, String motivo, String observacao,
                           boolean temFoto, String usuario, String autorizador, Integer inventarioId,
                           LocalDateTime estornadaEm, String estornadaPor, String motivoEstorno) {
    }

    public record Total(String rotulo, int registros, BigDecimal quantidade, BigDecimal valor) {
    }

    public record Analise(BigDecimal valor, List<Total> porMotivo, List<Total> porProduto,
                          List<Total> porFuncionario) {
    }
}
