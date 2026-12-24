package com.storebase.service;

import com.storebase.model.LinhaDoTempo.Evento;
import com.storebase.model.LinhaDoTempo.Tipo;
import com.storebase.repository.LinhaDoTempoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

/** A historia da venda, do orcamento ao pagamento e a devolucao. */
@Service
public class LinhaDoTempoService {

    @Autowired
    private LinhaDoTempoRepository repository;

    @Autowired
    private VendaService vendaService;

    /**
     * Do mais antigo para o mais novo, por dia: o que so tem o dia vem antes das horas dele. O que falta receber fica
     * no fim, na ordem dos vencimentos.
     */
    public List<Evento> eventos(int vendaId) {
        vendaService.buscarPorId(vendaId);
        return repository.eventos(vendaId).stream()
                .sorted(Comparator.comparing((Evento evento) -> evento.tipo() == Tipo.PENDENTE)
                        .thenComparing(evento -> evento.data().toLocalDate())
                        .thenComparing(evento -> evento.temHora() ? evento.data().toLocalTime()
                                : java.time.LocalTime.MIN)
                        .thenComparing(Evento::tipo))
                .toList();
    }
}
