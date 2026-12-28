package com.storebase.service;

import com.storebase.util.Contexto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * De cinco em cinco minutos, em cada empresa: automacoes, tarefas repetidas, datas, marcos, relatorios, pacote do
 * contador e, por fim, a central de avisos. So roda com o sistema ligado; o que ficou para tras sai na volta.
 */
@Component
public class AgendadorAvisos {

    private static final Logger LOG = LoggerFactory.getLogger(AgendadorAvisos.class);

    @Autowired
    private EmpresaService empresas;
    @Autowired
    private CentralAvisoService central;
    @Autowired
    private AutomacaoService automacoes;
    @Autowired
    private NegocioService negocio;
    @Autowired
    private AgendadosService agendados;
    @Autowired
    private AssinaturaService assinaturas;

    @Scheduled(initialDelay = 60_000, fixedDelay = 300_000)
    public void rodar() {
        empresas.locaisAtivos().forEach(local -> {
            Contexto.usar(local);
            try {
                rodarEmpresa(LocalDateTime.now());
            } finally {
                Contexto.limpar();
            }
        });
    }

    /** Na empresa que estiver em uso. */
    public void rodarEmpresa(LocalDateTime agora) {
        LocalDate hoje = agora.toLocalDate();
        passo("cobranças de assinaturas", () -> {
            assinaturas.gerarCobrancasPendentes();
            assinaturas.sincronizarInadimplencia();
        });
        passo("automações", () -> automacoes.executar(hoje));
        passo("tarefas repetidas", () -> automacoes.gerarRepetidas(hoje));
        passo("datas comerciais", () -> negocio.prepararDatas(hoje));
        passo("marcos", () -> negocio.conferirMarcos(hoje));
        passo("relatórios agendados", () -> agendados.enviar(agora));
        passo("pacote do contador", () -> agendados.enviarAoContador(hoje));
        passo("central de avisos", () -> central.gerar(hoje));
        passo("envio dos avisos", () -> central.enviar(agora));
    }

    /** A falha de um passo nao segura os outros. */
    private static void passo(String nome, Runnable acao) {
        try {
            acao.run();
        } catch (RuntimeException e) {
            LOG.warn("Falha em {} da empresa {}: {}", nome, Contexto.empresa(), e.getMessage());
        }
    }
}
