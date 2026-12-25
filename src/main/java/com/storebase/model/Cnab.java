package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Os arquivos de remessa e de retorno trocados com o banco simulado. */
public final class Cnab {

    private Cnab() {
    }

    /** @param pagos quantos boletos da remessa ja foram recebidos */
    public record Remessa(int id, int contaBancariaId, String conta, LocalDateTime criadaEm, int boletos,
                          BigDecimal total, int pagos) {
    }

    public record Arquivo(int remessaId, String nome, String conteudo) {
    }

    public record NovaRemessa(Integer contaBancariaId, List<Integer> boletos) {
    }

    /** @param pagos os boletos que o cliente "pagou" no banco simulado */
    public record Pagamentos(List<Integer> pagos) {
    }

    /** @param resultado BAIXADO, REGISTRADO ou IGNORADO */
    public record Linha(long nossoNumero, String cliente, String resultado, String motivo, BigDecimal valor) {
    }

    public record Retorno(List<Linha> linhas, int baixados, BigDecimal total) {
    }
}
