package com.storebase.service;

import java.math.BigDecimal;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import com.storebase.repository.RelatorioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public class RelatorioService {

    @Autowired
    private RelatorioRepository relatorioRepository;

    public List<Venda> listarVendasPorPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        conferirPeriodo(dataInicio, dataFim);
        return relatorioRepository.listarVendasPorPeriodo(dataInicio, dataFim);
    }

    public List<Produto> listarEstoque() {
        return relatorioRepository.listarEstoque();
    }

    public Map<String, BigDecimal> calcularFaturamento(LocalDate dataInicio, LocalDate dataFim) {
        conferirPeriodo(dataInicio, dataFim);
        return relatorioRepository.calcularFaturamento(dataInicio, dataFim);
    }

    public List<Map<String, Object>> listarMaisVendidos(int limite, LocalDate dataInicio, LocalDate dataFim) {
        if (limite <= 0) {
            throw new IllegalArgumentException("Limite deve ser maior que zero.");
        }
        LocalDate inicio = inicioOuTudo(dataInicio);
        LocalDate fim = fimOuTudo(dataFim);
        conferirPeriodo(inicio, fim);
        return relatorioRepository.listarMaisVendidos(limite, inicio, fim);
    }

    public List<Map<String, Object>> listarFaturamentoPorAno(int ano) {
        return relatorioRepository.listarFaturamentoPorAno(ano);
    }

    public List<Map<String, Object>> listarClientesComHistorico(LocalDate dataInicio, LocalDate dataFim) {
        LocalDate inicio = inicioOuTudo(dataInicio);
        LocalDate fim = fimOuTudo(dataFim);
        conferirPeriodo(inicio, fim);
        return relatorioRepository.listarClientesComHistorico(inicio, fim);
    }

    public List<Map<String, Object>> listarProdutosPorPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        conferirPeriodo(dataInicio, dataFim);
        return relatorioRepository.listarProdutosPorPeriodo(dataInicio, dataFim);
    }

    static void conferirPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        if (dataInicio.isAfter(dataFim)) {
            throw new IllegalArgumentException("Data de inicio nao pode ser posterior a data de fim.");
        }
    }

    /** Sem data, o relatorio vale para todas as vendas. */
    private static LocalDate inicioOuTudo(LocalDate data) {
        return data != null ? data : LocalDate.of(1900, 1, 1);
    }

    private static LocalDate fimOuTudo(LocalDate data) {
        return data != null ? data : LocalDate.of(9999, 12, 31);
    }
}
