package com.storebase.service;

import com.storebase.model.Modulo;
import com.storebase.model.RastreamentoEntrega.Publico;
import com.storebase.repository.EmpresaRepository;
import com.storebase.repository.RastreamentoEntregaRepository;
import com.storebase.util.Contexto;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class RastreamentoPublicoService {
    private final RastreamentoEntregaRepository rastreamento;
    private final EmpresaRepository empresas;
    public RastreamentoPublicoService(RastreamentoEntregaRepository rastreamento, EmpresaRepository empresas) {
        this.rastreamento = rastreamento;
        this.empresas = empresas;
    }

    /** Não abre transação antes de escolher a empresa pelo segredo, nunca pelo cabeçalho informado pelo cliente. */
    public Optional<Publico> consultar(String token) {
        if (!TokensRastreamento.valido(token)) return Optional.empty();
        String hash = TokensRastreamento.hash(token);
        Contexto.Local anterior = Contexto.atual();
        try {
            Contexto.limpar();
            var chave = rastreamento.chaveAtiva(hash);
            if (chave.isEmpty()) return Optional.empty();
            var e = empresas.buscar(chave.get().empresaId()).filter(v -> v.ativa() && v.modulos().contains(Modulo.FROTA));
            if (e.isEmpty() || e.get().id() != Contexto.EMPRESA_PRINCIPAL && e.get().esquema() == null)
                return Optional.empty();
            Contexto.usar(new Contexto.Local(e.get().id(), e.get().esquema()));
            return rastreamento.publico(chave.get(), hash);
        } finally {
            Contexto.usar(anterior);
        }
    }
}
