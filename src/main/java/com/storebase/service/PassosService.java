package com.storebase.service;

import com.storebase.model.LinhaDoTempo.Evento;
import com.storebase.model.LinhaDoTempo.Tipo;
import com.storebase.model.Recente;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AuditoriaRepository;
import com.storebase.repository.AuditoriaRepository.Gravado;
import com.storebase.repository.PassosRepository;
import com.storebase.security.Tela;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** A linha do tempo de um cadastro ou documento, com quem fez cada passo. A da venda e a LinhaDoTempoService. */
@Service
public class PassosService {

    private static final Map<String, String> SITUACOES = Map.of("ABERTA", "Voltou para aberta",
            "EM_ANDAMENTO", "Serviço em andamento", "AGUARDANDO", "Aguardando", "PRONTA", "Pronta para entregar",
            "RECEBIDO", "Mercadoria recebida", "CANCELADO", "Pedido cancelado");

    @Autowired
    private PassosRepository passos;

    @Autowired
    private AuditoriaRepository auditoria;

    public List<Evento> eventos(Recente.Tipo tipo, int id, Set<Tela> telas) {
        if (!telas.contains(tipo.tela())) {
            throw new AccessDeniedException("Sem acesso a este histórico.");
        }
        List<Evento> eventos = new ArrayList<>();
        switch (tipo) {
            case ORCAMENTO -> {
                eventos.addAll(passos.orcamento(id));
                eventos.addAll(passos.envios("ORCAMENTO", id));
                eventos.addAll(passos.vendaDoOrcamento(id));
                eventos.addAll(mudancas(Entidade.ORCAMENTO, id, true));
            }
            case ORDEM -> {
                eventos.addAll(passos.ordem(id));
                eventos.addAll(passos.envios("ORDEM", id));
                eventos.addAll(passos.ordemEncerrada(id));
                eventos.addAll(mudancas(Entidade.ORDEM_SERVICO, id, true));
            }
            case PEDIDO_COMPRA -> {
                eventos.addAll(passos.pedidoCompra(id));
                eventos.addAll(mudancas(Entidade.PEDIDO_COMPRA, id, true));
            }
            case PRODUTO -> eventos.addAll(mudancas(Entidade.PRODUTO, id, false));
            case CLIENTE -> eventos.addAll(mudancas(Entidade.CLIENTE, id, false));
            case FORNECEDOR -> eventos.addAll(mudancas(Entidade.FORNECEDOR, id, false));
            case VENDA -> throw new IllegalArgumentException("A história do pedido de venda abre pelo detalhe dele.");
        }
        eventos.sort(Comparator.comparing(Evento::data));
        return eventos;
    }

    /** @param semCadastro quando a tabela do documento ja conta quem o criou */
    private List<Evento> mudancas(Entidade entidade, int id, boolean semCadastro) {
        return auditoria.doRegistro(entidade, String.valueOf(id)).stream()
                .filter(registro -> !semCadastro || registro.acao() != Acao.CADASTRO)
                // A entrega e o cancelamento da ordem ja saem da propria ordem.
                .filter(registro -> !entregaOuCancelamento(entidade, registro))
                .map(PassosService::evento)
                .toList();
    }

    private static boolean entregaOuCancelamento(Entidade entidade, Gravado registro) {
        return entidade == Entidade.ORDEM_SERVICO && registro.alteracoes().stream()
                .anyMatch(a -> a.campo().equals("status")
                        && ("ENTREGUE".equals(a.depois()) || "CANCELADA".equals(a.depois())));
    }

    private static Evento evento(Gravado registro) {
        Tipo tipo = switch (registro.acao()) {
            case CADASTRO, RESTAURACAO, REATIVACAO -> Tipo.CADASTRO;
            case EXCLUSAO, INATIVACAO -> Tipo.EXCLUSAO;
            default -> Tipo.ALTERACAO;
        };
        String titulo = switch (registro.acao()) {
            case CADASTRO -> "Cadastrado";
            case EXCLUSAO -> "Excluído";
            case INATIVACAO -> "Inativado";
            case REATIVACAO -> "Reativado";
            case RESTAURACAO -> "Restaurado";
            default -> registro.alteracoes().stream().filter(a -> a.campo().equals("status"))
                    .map(a -> SITUACOES.getOrDefault(String.valueOf(a.depois()), "Situação mudada"))
                    .findFirst().orElse("Alterado");
        };
        String campos = registro.alteracoes().stream().map(Alteracao::campo)
                .filter(campo -> !campo.equals("status") && !campo.startsWith("encerrada"))
                .map(campo -> campo.replace('_', ' ')).collect(Collectors.joining(", "));
        return new Evento(registro.data(), true, tipo, titulo, campos.isEmpty() ? null : campos,
                registro.funcionario(), null);
    }
}
