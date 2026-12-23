package com.storebase.nfce;

import com.storebase.model.Cliente;
import com.storebase.model.ConfiguracaoNfce;
import com.storebase.model.Emitente;
import com.storebase.model.Produto;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.Venda;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Tudo o que entra no XML de uma NFC-e.
 *
 * @param produtos um para cada item da venda, na mesma ordem, com o cadastro completo
 * @param liquidos valor de cada item depois dos descontos
 * @param pagos    o que o cliente pagou por item; a soma e o total da venda
 * @param tributos por produto, so os itens que tinham regra vigente na venda
 * @param cliente  nulo na venda avulsa
 */
public record DadosNfce(Emitente emitente, ConfiguracaoNfce configuracao, Venda venda, List<Produto> produtos,
                        List<BigDecimal> liquidos, List<BigDecimal> pagos,
                        Map<Integer, SimulacaoTributos.Item> tributos, Cliente cliente,
                        List<Pagamento> pagamentos, int numero, int codigoNumerico, OffsetDateTime emissao) {

    /** @param codigo tPag da NF-e; 99 pede o nome */
    public record Pagamento(String codigo, String nome, BigDecimal valor, boolean aPrazo) {
    }
}
