package com.storebase.service;

import com.storebase.model.ItemCalculo;
import com.storebase.model.RegraTributaria;
import com.storebase.model.ResultadoImposto;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Contas dos tributos (secao 7.0 do plano), sem banco. Nenhuma aliquota mora aqui (D20). */
@Service
public class CalculadoraTributariaService {

    private static final int CASAS_ALIQUOTA = 4;

    public ResultadoImposto calcular(ItemCalculo item, RegraTributaria regra) {
        BigDecimal valor = item.valor();
        BigDecimal aliqIs = item.incideImpostoSeletivo() ? regra.aliqIs() : BigDecimal.ZERO;
        BigDecimal is = item.incideImpostoSeletivo()
                ? dinheiro(valor.multiply(aliqIs).movePointLeft(2)
                        .add(regra.valorIsUnitario().multiply(BigDecimal.valueOf(item.quantidade()))))
                : dinheiro(BigDecimal.ZERO);
        // O IS entra na base do IBS e da CBS (L08). ICMS, IPI e os proprios IBS e CBS ficam fora.
        BigDecimal base = dinheiro(valor.add(is));

        BigDecimal aliqCbs = comReducao(regra.aliqCbs(), regra.percReducao());
        BigDecimal aliqIbsUf = comReducao(regra.aliqIbsUf(), regra.percReducao());
        BigDecimal aliqIbsMun = comReducao(regra.aliqIbsMun(), regra.percReducao());
        BigDecimal cbs = percentual(base, aliqCbs);
        BigDecimal ibsUf = percentual(base, aliqIbsUf);
        BigDecimal ibsMun = percentual(base, aliqIbsMun);
        BigDecimal icms = percentual(valor, regra.aliqIcms());
        BigDecimal ipi = percentual(valor, regra.aliqIpi());

        return new ResultadoImposto(base, aliqCbs, aliqIbsUf, aliqIbsMun, aliqIs, cbs, ibsUf, ibsMun, is,
                icms, ipi,
                cbs.add(ibsUf).add(ibsMun).add(is).add(icms).add(ipi));
    }

    /**
     * Valor de cada item depois do desconto, dividido pelo valor de cada um. As partes sao
     * arredondadas para baixo, e a sobra de centavos vai para o ultimo item. Se ela nao couber
     * nele, o resto passa para o anterior, para nenhum item ficar negativo.
     */
    public List<BigDecimal> ratearDesconto(List<BigDecimal> valores, BigDecimal desconto) {
        BigDecimal soma = valores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        List<BigDecimal> liquidos = new ArrayList<>(valores);
        if (soma.signum() == 0 || desconto.signum() == 0) {
            return liquidos;
        }
        BigDecimal sobra = desconto;
        for (int i = 0; i < valores.size(); i++) {
            BigDecimal parte = desconto.multiply(valores.get(i)).divide(soma, 2, RoundingMode.DOWN);
            liquidos.set(i, valores.get(i).subtract(parte));
            sobra = sobra.subtract(parte);
        }
        for (int i = liquidos.size() - 1; i >= 0 && sobra.signum() > 0; i--) {
            BigDecimal cabe = sobra.min(liquidos.get(i));
            liquidos.set(i, liquidos.get(i).subtract(cabe));
            sobra = sobra.subtract(cabe);
        }
        return liquidos;
    }

    private static BigDecimal comReducao(BigDecimal aliquota, BigDecimal reducao) {
        return aliquota.multiply(BigDecimal.ONE.subtract(reducao.movePointLeft(2)))
                .setScale(CASAS_ALIQUOTA, RoundingMode.HALF_UP);
    }

    private static BigDecimal percentual(BigDecimal base, BigDecimal aliquota) {
        return dinheiro(base.multiply(aliquota).movePointLeft(2));
    }

    private static BigDecimal dinheiro(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
