package com.storebase.service;

import com.storebase.model.Emitente;
import com.storebase.model.NotaFiscal;
import com.storebase.nfce.EventosSimulados;
import com.storebase.repository.NfeRepository;
import com.storebase.util.DocumentoUtil;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** O que acontece com uma nota depois de emitida (cancelamento, correcao) e com os numeros que ficaram para tras. */
@Service
public class EventoFiscalService {

    public static final int MINUTOS_NFE = 24 * 60;
    public static final int MINUTOS_NFCE = 30;
    private static final int MINUTOS_CORRECAO = 30 * 24 * 60;
    private static final int MAXIMO_DE_CORRECOES = 20;
    private static final int MAIOR_FAIXA = 10_000;

    @Autowired
    private NfeRepository repository;
    @Autowired
    private EventosSimulados eventos;
    @Autowired
    private EmitenteService emitenteService;
    @Autowired
    private EstornoNotaManualService estornoNotaManual;

    /** Cancela a NF-e ou a NFC-e da chave. */
    @Transactional
    public void cancelar(String chave, String justificativa, int usuarioId) {
        String texto = texto(justificativa, "a justificativa", 15, 255);
        boolean nfce = modelo(chave) == 65;
        String protocolo;
        if (nfce) {
            protocolo = repository.buscarNfce(chave)
                    .orElseThrow(() -> new IllegalArgumentException("Nota não encontrada, ou já cancelada."));
        } else {
            NotaFiscal nota = buscarValida(chave);
            if ("VENDA".equals(nota.tipo()) && repository.temDevolucaoDaVenda(nota.vendaId())) {
                throw new IllegalArgumentException("Há uma nota de devolução desta venda. Cancele-a antes.");
            }
            protocolo = nota.protocolo();
        }
        int limite = nfce ? MINUTOS_NFCE : MINUTOS_NFE;
        if (repository.buscarConfiguracao().prazos() && !repository.emitidaHaMenosDe(chave, limite)) {
            throw new IllegalArgumentException((nfce ? "A NFC-e só pode ser cancelada até 30 minutos"
                    : "A NF-e só pode ser cancelada até 24 horas") + " depois de emitida. Faça uma devolução.");
        }
        registrarCancelamento(chave, protocolo, texto, usuarioId);
    }

    /** Roda na transacao do cancelamento da venda: a NF-e que valer e cancelada junto. */
    public void cancelarDaVenda(int vendaId, String motivo, int usuarioId) {
        repository.buscarDaVenda(vendaId).filter(nota -> nota.canceladaEm() == null).ifPresent(nota -> {
            String texto = TextoUtil.limitar("Cancelamento do pedido de venda: " + (motivo == null ? "" : motivo), 255);
            cancelar(nota.chave(), texto, usuarioId);
        });
    }

    private void registrarCancelamento(String chave, String protocolo, String justificativa, int usuarioId) {
        EventosSimulados.Registrado evento = eventos.cancelar(chave, cnpj(), protocolo, justificativa);
        repository.inserirEvento(chave, "CANCELAMENTO", 1, justificativa, evento.protocolo(), evento.xml(),
                usuarioId);
        repository.cancelar(chave);
        estornoNotaManual.desfazer(chave);
    }

    @Transactional
    public void corrigir(String chave, String correcao, int usuarioId) {
        String texto = texto(correcao, "a correção", 15, 1000);
        if (modelo(chave) != 55) {
            throw new IllegalArgumentException("A carta de correção vale só para a NF-e.");
        }
        // Travada: duas correcoes juntas nao pegam a mesma sequencia.
        repository.travarNumeracao(55);
        buscarValida(chave);
        if (repository.buscarConfiguracao().prazos() && !repository.emitidaHaMenosDe(chave, MINUTOS_CORRECAO)) {
            throw new IllegalArgumentException("A carta de correção só vale até 30 dias depois da emissão.");
        }
        int sequencia = (int) repository.eventos(chave).stream().filter(e -> "CORRECAO".equals(e.tipo())).count() + 1;
        if (sequencia > MAXIMO_DE_CORRECOES) {
            throw new IllegalArgumentException("Esta nota já tem 20 cartas de correção, o máximo.");
        }
        EventosSimulados.Registrado evento = eventos.corrigir(chave, cnpj(), sequencia, texto);
        repository.inserirEvento(chave, "CORRECAO", sequencia, texto, evento.protocolo(), evento.xml(), usuarioId);
    }

    public record Inutilizar(int modelo, int serie, int numeroInicial, int numeroFinal, String justificativa) {
    }

    @Transactional
    public void inutilizar(Inutilizar pedido, int usuarioId) {
        if (pedido.modelo() != 55 && pedido.modelo() != 65) {
            throw new IllegalArgumentException("Escolha NF-e ou NFC-e.");
        }
        if (pedido.serie() < 1 || pedido.serie() > 999) {
            throw new IllegalArgumentException("A série deve ficar entre 1 e 999.");
        }
        int inicio = pedido.numeroInicial();
        int fim = pedido.numeroFinal();
        if (inicio < 1 || fim < inicio || fim > 999_999_999 || fim - inicio >= MAIOR_FAIXA) {
            throw new IllegalArgumentException("Informe uma faixa de 1 a " + MAIOR_FAIXA + " números.");
        }
        String justificativa = texto(pedido.justificativa(), "a justificativa", 15, 255);
        repository.travarNumeracao(pedido.modelo());
        if (repository.faixaOcupada(pedido.modelo(), pedido.serie(), inicio, fim)) {
            throw new IllegalArgumentException("Há número desta faixa já usado em nota ou já inutilizado.");
        }
        Emitente emitente = emitente();
        String ano = "%02d".formatted(LocalDate.now(ZoneId.of("America/Sao_Paulo")).getYear() % 100);
        EventosSimulados.Registrado registrado = eventos.inutilizar(emitente.codigoIbge().substring(0, 2), ano,
                DocumentoUtil.limpar(emitente.cnpj()), pedido.modelo(), pedido.serie(), inicio, fim, justificativa);
        repository.inserirInutilizacao(pedido.modelo(), pedido.serie(), inicio, fim, justificativa,
                registrado.protocolo(), registrado.xml(), usuarioId);
    }

    public List<NotaFiscal.Inutilizacao> inutilizacoes() {
        return repository.inutilizacoes();
    }

    public List<NotaFiscal.Serie> series() {
        return repository.series();
    }

    public String xmlDaInutilizacao(int id) {
        return repository.xmlDaInutilizacao(id)
                .orElseThrow(() -> new IllegalArgumentException("Inutilização não encontrada."));
    }

    public String xmlDoEvento(int id) {
        return repository.xmlDoEvento(id)
                .orElseThrow(() -> new IllegalArgumentException("Evento não encontrado."));
    }

    private NotaFiscal buscarValida(String chave) {
        return repository.buscarPorChave(chave).filter(nota -> nota.canceladaEm() == null)
                .orElseThrow(() -> new IllegalArgumentException("Nota não encontrada, ou já cancelada."));
    }

    private Emitente emitente() {
        return emitenteService.buscar().orElse(NfceService.LOJA_FICTICIA);
    }

    private String cnpj() {
        return DocumentoUtil.limpar(emitente().cnpj());
    }

    /** O modelo esta nas posicoes 21 e 22 da chave. */
    private static int modelo(String chave) {
        if (chave == null || !chave.matches("\\d{6}[0-9A-Z]{14}\\d{24}")) {
            throw new IllegalArgumentException("Chave de acesso inválida.");
        }
        return Integer.parseInt(chave.substring(20, 22));
    }

    private static String texto(String valor, String nome, int minimo, int maximo) {
        String texto = valor == null ? "" : valor.replaceAll("\\s+", " ").trim();
        if (texto.length() < minimo || texto.length() > maximo) {
            throw new IllegalArgumentException("Escreva " + nome + " com " + minimo + " a " + maximo
                    + " caracteres.");
        }
        return texto;
    }
}
