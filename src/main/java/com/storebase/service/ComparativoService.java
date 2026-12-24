package com.storebase.service;

import com.storebase.model.Comparativo;
import com.storebase.model.Empresa;
import com.storebase.model.Funcionario;
import com.storebase.model.Loja;
import com.storebase.repository.ComparativoRepository;
import com.storebase.util.Contexto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Empresas e lojas lado a lado. Sem transacao de proposito: cada consulta pega uma conexao nova, ja apontada para
 * as tabelas da empresa da vez.
 */
@Service
public class ComparativoService {

    @Autowired
    private ComparativoRepository repository;

    @Autowired
    private EmpresaService empresaService;

    @Autowired
    private LojaService lojaService;

    /** @param pedidas nulo ou vazio, todas as empresas em que a pessoa entra */
    public Comparativo gerar(Funcionario funcionario, List<Integer> pedidas, LocalDate inicio, LocalDate fim) {
        RelatorioService.conferirPeriodo(inicio, fim);
        List<Empresa> acessiveis = empresaService.doFuncionario(funcionario);
        List<Empresa> empresas = acessiveis;
        if (pedidas != null && !pedidas.isEmpty()) {
            if (!pedidas.stream().allMatch(id -> acessiveis.stream().anyMatch(empresa -> empresa.id() == id))) {
                throw new AccessDeniedException("Você não tem acesso a esta empresa.");
            }
            empresas = acessiveis.stream().filter(empresa -> pedidas.contains(empresa.id())).toList();
        }
        List<Comparativo.Linha> linhas = new ArrayList<>();
        Contexto.Local antes = Contexto.atual();
        try {
            for (Empresa empresa : empresas) {
                Contexto.usar(new Contexto.Local(empresa.id(), empresa.esquema(), Contexto.LOJA_PRINCIPAL));
                for (Loja loja : lojaService.listar()) {
                    Comparativo.Linha linha = repository.montar(empresa, loja, inicio, fim);
                    // A loja desativada so aparece se teve venda no periodo.
                    if (loja.ativa() || linha.vendas() > 0) {
                        linhas.add(linha);
                    }
                }
            }
        } finally {
            Contexto.usar(antes);
        }
        return new Comparativo(linhas);
    }
}
