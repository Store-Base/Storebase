package com.storebase.service;

import com.storebase.model.ItemVenda;
import com.storebase.model.Venda;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Divide entre os itens o que foi dado ou cobrado na venda inteira. */
@Service
public class RateioVendaService {

    @Autowired
    private CalculadoraTributariaService calculadora;

    /** Valor do item sem o proprio desconto. O desconto dado no total nao entra. */
    public static double semDesconto(ItemVenda item) {
        return Dinheiro.arredondar(item.getSubtotal() - item.getDescontoUnitario() * item.getQuantidade());
    }

    /** Valor de cada item sem o proprio desconto e sem a parte dele no desconto dado no total. */
    public List<BigDecimal> dividirDesconto(Venda venda) {
        List<BigDecimal> valores = venda.getItens().stream()
                .map(item -> BigDecimal.valueOf(semDesconto(item))).toList();
        double nosItens = venda.getItens().stream()
                .mapToDouble(item -> item.getDescontoUnitario() * item.getQuantidade()).sum();
        return calculadora.ratearDesconto(valores,
                BigDecimal.valueOf(Dinheiro.arredondar(venda.getDesconto() - nosItens)));
    }

    /** O que o cliente pagou por item, com os impostos dele e a parte dele nos juros. A soma e sempre o total da venda. */
    public List<BigDecimal> valoresPagos(Venda venda) {
        List<BigDecimal> liquidos = new ArrayList<>(dividirDesconto(venda));
        for (int i = 0; i < liquidos.size(); i++) {
            BigDecimal impostos = BigDecimal.valueOf(venda.getItens().get(i).getImpostosSomados());
            liquidos.set(i, liquidos.get(i).add(impostos));
        }
        BigDecimal soma = liquidos.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        List<BigDecimal> pagos = new ArrayList<>();
        BigDecimal acumulado = BigDecimal.ZERO;
        BigDecimal anterior = BigDecimal.ZERO;
        for (BigDecimal liquido : liquidos) {
            acumulado = acumulado.add(liquido);
            BigDecimal ate = parte(venda.getValorTotal(), acumulado, soma);
            pagos.add(ate.subtract(anterior));
            anterior = ate;
        }
        return pagos;
    }

    /** Fracao de um valor. Calcular sempre do acumulado evita sobra de centavos no fim. */
    public static BigDecimal parte(double valor, BigDecimal pedaco, BigDecimal inteiro) {
        if (inteiro.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(valor).multiply(pedaco).divide(inteiro, 2, RoundingMode.HALF_UP);
    }
}
