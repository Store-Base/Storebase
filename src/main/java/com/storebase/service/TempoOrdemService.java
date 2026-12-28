package com.storebase.service;

import com.storebase.model.OrdemServico;
import com.storebase.model.TempoOrdem;
import com.storebase.repository.AgendaTecnicoRepository;
import com.storebase.repository.OrdemServicoRepository;
import com.storebase.repository.TempoOrdemRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.Permissao;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** O relogio do servico: iniciar, pausar com motivo e terminar. */
@Service
public class TempoOrdemService {

    private static final String LINHA = "Tempo de serviço";

    @Autowired
    private TempoOrdemRepository repository;

    @Autowired
    private AgendaTecnicoRepository agendaRepository;

    @Autowired
    private OrdemServicoRepository ordemRepository;

    @Autowired
    private OrdemServicoService ordemService;

    public TempoOrdem consultar(int ordemId, int funcionarioId) {
        ordemService.buscar(ordemId);
        List<TempoOrdem.Apontamento> apontamentos = repository.daOrdem(ordemId);
        Integer aberto = apontamentos.stream().filter(a -> a.fim() == null && a.usuarioId() == funcionarioId)
                .map(TempoOrdem.Apontamento::id).findFirst().orElse(null);
        return new TempoOrdem(apontamentos, gasto(apontamentos), repository.previsto(ordemId),
                agendaRepository.configuracao().valorHora(), aberto);
    }

    @Transactional
    public void iniciar(int ordemId, int funcionarioId) {
        OrdemServico ordem = abrirParaMudar(ordemId);
        repository.ordemAberta(funcionarioId).ifPresent(outra -> {
            throw new IllegalArgumentException(outra == ordemId ? "O relógio desta ordem já está correndo."
                    : "Seu relógio está correndo na ordem " + String.format("%06d", outra)
                            + ". Pause ou termine lá antes de começar esta.");
        });
        repository.iniciar(ordemId, funcionarioId);
        ordemRepository.anotar(ordemId, funcionarioId, "Serviço iniciado");
        if (ordem.status() == OrdemServico.Status.ABERTA) {
            ordemRepository.mudarStatus(ordemId, OrdemServico.Status.EM_ANDAMENTO, funcionarioId);
            ordemRepository.anotar(ordemId, funcionarioId, "Situação: Em andamento");
        }
    }

    @Transactional
    public void pausar(int ordemId, TempoOrdem.Pausa pausa, int funcionarioId) {
        String motivo = TextoUtil.limitar(pausa.motivo(), 180);
        if (motivo == null) {
            throw new IllegalArgumentException("Diga por que o serviço vai parar.");
        }
        parar(ordemId, funcionarioId, motivo, false, "Serviço pausado: " + motivo);
    }

    @Transactional
    public void terminar(int ordemId, int funcionarioId) {
        parar(ordemId, funcionarioId, null, true, "Serviço terminado");
    }

    private void parar(int ordemId, int funcionarioId, String motivo, boolean concluiu, String historico) {
        abrirParaMudar(ordemId);
        if (repository.parar(ordemId, funcionarioId, motivo, concluiu) == 0) {
            throw new IllegalArgumentException("Seu relógio não está correndo nesta ordem.");
        }
        ordemRepository.anotar(ordemId, funcionarioId, historico);
    }

    /** Relogio esquecido ligado: quem apontou, ou o administrador, apaga o periodo. */
    @Transactional
    public void excluir(int ordemId, int id, int funcionarioId) {
        abrirParaMudar(ordemId);
        TempoOrdem.Apontamento alvo = repository.daOrdem(ordemId).stream().filter(a -> a.id() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Período não encontrado."));
        if (alvo.usuarioId() != funcionarioId && !Permissao.administrador()) {
            throw new IllegalArgumentException("Só quem apontou ou o administrador pode apagar este período.");
        }
        repository.excluir(id);
        ordemRepository.anotar(ordemId, funcionarioId,
                TextoUtil.limitar("Período de " + alvo.minutos() + " min de " + alvo.quem() + " apagado", 200));
    }

    /** Cobrar o tempo e opcional: vira uma linha da mao de obra pelo valor da hora configurado. */
    @Transactional
    public void cobrar(int ordemId, int funcionarioId) {
        OrdemServico ordem = abrirParaMudar(ordemId);
        BigDecimal valorHora = agendaRepository.configuracao().valorHora();
        if (valorHora == null || valorHora.signum() == 0) {
            throw new IllegalArgumentException("Informe o valor da hora em Configurações, aba Vendas.");
        }
        List<TempoOrdem.Apontamento> apontamentos = repository.daOrdem(ordemId);
        if (apontamentos.stream().anyMatch(a -> a.fim() == null)) {
            throw new IllegalArgumentException("Pare o relógio antes de cobrar o tempo.");
        }
        int minutos = gasto(apontamentos);
        if (minutos == 0) {
            throw new IllegalArgumentException("Nenhum tempo apontado nesta ordem.");
        }
        if (ordem.servicos().stream().anyMatch(s -> s.descricao().startsWith(LINHA))) {
            throw new IllegalArgumentException("O tempo já foi lançado. Para lançar de novo, remova a linha da ordem.");
        }
        BigDecimal preco = valorHora.multiply(BigDecimal.valueOf(minutos))
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        ordemService.lancarServico(ordemId, LINHA + " (" + minutos / 60 + "h" + String.format("%02d", minutos % 60)
                + " a " + Dinheiro.formatar(valorHora) + " a hora)", preco, funcionarioId);
    }

    private static int gasto(List<TempoOrdem.Apontamento> apontamentos) {
        return apontamentos.stream().mapToInt(TempoOrdem.Apontamento::minutos).sum();
    }

    private OrdemServico abrirParaMudar(int ordemId) {
        ordemRepository.travar(ordemId);
        return ordemService.buscarAberta(ordemId);
    }
}
