package com.storebase.service;

import com.storebase.model.MetasDoMes;
import com.storebase.model.MetasDoMes.Andamento;
import com.storebase.model.MetasDoMes.DoFuncionario;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.MetaRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Meta de venda por mes, da loja e de cada funcionario. */
@Service
public class MetaService {

    /** O que cabe na coluna. */
    private static final double MAXIMO = 9_999_999_999.99;

    @Autowired
    private MetaRepository metaRepository;

    @Autowired
    private AuditoriaService auditoria;

    public MetasDoMes buscar(YearMonth mes) {
        return new MetasDoMes(mes.toString(), metaRepository.daLoja(mes), metaRepository.dosFuncionarios(mes));
    }

    /** A deste mes, pela data do servidor. */
    public MetasDoMes.Minha buscarMinha(int funcionarioId) {
        YearMonth mes = YearMonth.now();
        Andamento andamento = metaRepository.doFuncionario(mes, funcionarioId);
        return new MetasDoMes.Minha(mes.toString(), andamento.valor(), andamento.vendido());
    }

    @Transactional
    public void salvar(YearMonth mes, MetasDoMes.Entrada entrada) {
        Map<Integer, DoFuncionario> conhecidos = metaRepository.dosFuncionarios(mes).stream()
                .collect(Collectors.toMap(DoFuncionario::id, Function.identity()));
        gravar(mes, null, "loja", entrada.loja());
        for (MetasDoMes.Entrada.Item item : entrada.funcionarios() == null
                ? List.<MetasDoMes.Entrada.Item>of() : entrada.funcionarios()) {
            DoFuncionario funcionario = conhecidos.get(item.id());
            if (funcionario == null) {
                throw new IllegalArgumentException("Funcionário não encontrado com id: " + item.id());
            }
            gravar(mes, item.id(), funcionario.nome(), item.valor());
        }
    }

    private void gravar(YearMonth mes, Integer funcionarioId, String dono, Double informado) {
        double valor = informado == null ? 0 : Dinheiro.arredondar(informado);
        if (valor < 0 || valor > MAXIMO) {
            throw new IllegalArgumentException("Meta inválida para " + dono + ".");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.META,
                mes + "-" + (funcionarioId == null ? "loja" : funcionarioId));
        if (valor == 0) {
            metaRepository.excluir(mes, funcionarioId);
        } else {
            metaRepository.salvar(mes, funcionarioId, valor);
        }
        auditoria.registrar(antes);
    }
}
