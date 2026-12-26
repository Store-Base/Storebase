package com.storebase.service;

import com.storebase.model.Recente;
import com.storebase.repository.RecenteRepository;
import com.storebase.security.Tela;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Abertos por ultimo, de quem esta logado. So aparece o que a pessoa ainda pode abrir. */
@Service
public class RecenteService {

    private static final int MOSTRADOS = 10;

    @Autowired
    private RecenteRepository repository;

    @Transactional
    public void registrar(Recente.Tipo tipo, int id, Set<Tela> telas) {
        if (tipo == null || !telas.contains(tipo.tela()) || repository.descrever(tipo, id).isEmpty()) {
            return;
        }
        repository.registrar(UsuarioAtual.id(), tipo, id);
    }

    public List<Recente> listar(Set<Tela> telas) {
        return repository.daPessoa(UsuarioAtual.id()).stream()
                .filter(aberto -> telas.contains(aberto.tipo().tela()))
                .map(aberto -> repository.descrever(aberto.tipo(), aberto.id()))
                .flatMap(Optional::stream)
                .filter(Objects::nonNull)
                .limit(MOSTRADOS)
                .toList();
    }
}
