package com.storebase.service;

import com.storebase.integracao.ClienteHttp;
import com.storebase.model.Integracoes.Calendario;
import com.storebase.model.Integracoes.Feriado;
import com.storebase.model.Integracoes.Vencimentos;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.FeriadoRepository;
import com.storebase.util.TextoUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Feriados nacionais baixados da BrasilAPI, os da empresa cadastrados a mao e a regra de vencimento. */
@Service
public class FeriadoService {

    private static final Logger log = LoggerFactory.getLogger(FeriadoService.class);

    @Value("${storebase.brasilapi.url:https://brasilapi.com.br}")
    private String endereco;

    @Autowired
    private ClienteHttp http;

    @Autowired
    private FeriadoRepository repository;

    @Autowired
    private IntegracoesService integracoes;

    @Autowired
    private AuditoriaService auditoria;

    public Calendario calendario() {
        return new Calendario(repository.configuracao(), repository.anosBaixados(), repository.locais());
    }

    /** Os do periodo para a Agenda. Desligada a integracao, so os cadastrados a mao. */
    public List<Feriado> entre(LocalDate de, LocalDate ate) {
        return repository.entre(de, ate, integracoes.chaves().feriados());
    }

    /** Este ano e o proximo. A chamada de fora fica fora da transacao. */
    public Calendario atualizar() {
        IntegracoesService.exigir(integracoes.chaves().feriados(), "O calendário de feriados");
        int ano = LocalDate.now().getYear();
        baixar(ano);
        baixar(ano + 1);
        return calendario();
    }

    private void baixar(int ano) {
        JsonNode resposta;
        try {
            resposta = http.enviar("BrasilAPI", "GET", endereco + "/api/feriados/v1/" + ano,
                    Map.of("Accept", "application/json"), null);
        } catch (ClienteHttp.Falha e) {
            throw new IllegalArgumentException(e.getMessage() + " A cópia anterior continua valendo.");
        }
        List<Feriado> lista = new ArrayList<>();
        for (JsonNode item : resposta) {
            String nome = TextoUtil.limitar(item.path("name").asString(""), 120);
            try {
                LocalDate data = LocalDate.parse(item.path("date").asString(""));
                if (nome != null && data.getYear() == ano) {
                    lista.add(new Feriado(null, data, nome, false, false));
                }
            } catch (DateTimeParseException e) {
                log.warn("Feriado sem data válida ignorado.");
            }
        }
        // Um ano tem ao menos os feriados fixos: menos que isso, a resposta veio pela metade.
        if (lista.size() < 8) {
            throw new IllegalArgumentException("A BrasilAPI não devolveu os feriados de " + ano
                    + ". A cópia anterior continua valendo; tente de novo mais tarde.");
        }
        repository.substituirAno(ano, lista);
    }

    /** Baixa sozinho o que faltar deste ano e do proximo. Sem internet, tenta de novo no dia seguinte. */
    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT24H")
    public void completar() {
        try {
            if (!integracoes.chaves().feriados()) {
                return;
            }
            List<Integer> anos = repository.anosBaixados();
            int ano = LocalDate.now().getYear();
            for (int falta : new int[]{ano, ano + 1}) {
                if (!anos.contains(falta)) {
                    baixar(falta);
                }
            }
        } catch (RuntimeException e) {
            log.warn("Feriados não baixados: {}", e.getMessage());
        }
    }

    @Transactional
    public void salvarConfiguracao(Vencimentos vencimentos) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_FERIADOS, 1);
        repository.salvarConfiguracao(vencimentos);
        auditoria.registrar(antes);
    }

    @Transactional
    public void cadastrar(Feriado dados) {
        String nome = TextoUtil.limitar(dados.nome(), 120);
        if (nome == null || dados.data() == null) {
            throw new IllegalArgumentException("Informe o dia e o nome do feriado.");
        }
        int id = repository.inserirLocal(dados.data(), nome, dados.todoAno());
        auditoria.registrarCadastro(Entidade.FERIADO_LOCAL, id);
    }

    @Transactional
    public void excluir(int id) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.FERIADO_LOCAL, id);
        if (repository.excluirLocal(id) == 0) {
            throw new IllegalArgumentException("Feriado não encontrado.");
        }
        auditoria.registrar(antes);
    }
}
