package com.storebase.service;

import com.storebase.model.EtapaOrdem;
import com.storebase.model.OrdemServico;
import com.storebase.repository.EtapaOrdemRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Stream;

@Service
public class EtapaOrdemService {

    private static final int MAXIMO = 12;

    @Autowired
    private EtapaOrdemRepository repository;

    public List<EtapaOrdem> listar() {
        return repository.listar();
    }

    @Transactional
    public void salvar(List<EtapaOrdem> etapas) {
        if (etapas == null || etapas.size() > MAXIMO) {
            throw new IllegalArgumentException("Cadastre até " + MAXIMO + " etapas.");
        }
        List<EtapaOrdem> prontas = etapas.stream().map(e -> {
            String nome = TextoUtil.limitar(e.nome(), 40);
            if (nome == null || e.situacao() == null || e.situacao().encerrada()) {
                throw new IllegalArgumentException("Cada etapa precisa de um nome e de uma situação em aberto.");
            }
            return new EtapaOrdem(e.id(), nome, e.situacao());
        }).toList();
        // Toda ordem em aberto precisa de um lugar no quadro.
        boolean falta = Stream.of(OrdemServico.Status.values()).filter(s -> !s.encerrada())
                .anyMatch(s -> prontas.stream().noneMatch(e -> e.situacao() == s));
        if (falta) {
            throw new IllegalArgumentException(
                    "Deixe pelo menos uma etapa para cada situação: Aberta, Em andamento, Aguardando e Pronta.");
        }
        repository.gravar(prontas);
    }
}
