package com.storebase.service;

import com.storebase.model.Agendados.Formato;
import com.storebase.model.Agendados.Frequencia;
import com.storebase.model.Agendados.Opcao;
import com.storebase.model.Agendados.Painel;
import com.storebase.model.Agendados.PastaContador;
import com.storebase.model.Agendados.Relatorio;
import com.storebase.model.Agendados.TipoRelatorio;
import com.storebase.model.CentralAvisos.Novo;
import com.storebase.model.CentralAvisos.Tipo;
import com.storebase.model.Fechamento;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AgendadosRepository;
import com.storebase.repository.CentralAvisoRepository;
import com.storebase.repository.ExportacaoRepository;
import com.storebase.util.Contexto;
import com.storebase.util.PdfTabela;
import com.storebase.util.Permissao;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Relatorios agendados e o pacote do contador, gravados numa pasta do computador onde o sistema roda. */
@Service
public class AgendadosService {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Autowired
    private AgendadosRepository repository;
    @Autowired
    private ExportacaoRepository exportacao;
    @Autowired
    private ProdutoService produtos;
    @Autowired
    private PacoteContadorService pacote;
    @Autowired
    private FechamentoService fechamento;
    @Autowired
    private EmpresaService empresas;
    @Autowired
    private CentralAvisoRepository avisos;
    @Autowired
    private AuditoriaService auditoria;

    public Painel painel() {
        return new Painel(repository.relatorios().stream().filter(r -> Permissao.tem(r.relatorio().tela())).toList(),
                Stream.of(TipoRelatorio.values()).filter(t -> Permissao.tem(t.tela()))
                        .map(t -> new Opcao(t, t.titulo())).toList(), Permissao.administrador());
    }

    @Transactional
    public int cadastrar(Relatorio dados) {
        int id = repository.inserir(conferir(dados, LocalDateTime.now()), UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.RELATORIO_AGENDADO, id);
        return id;
    }

    @Transactional
    public void atualizar(int id, Relatorio dados) {
        buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.RELATORIO_AGENDADO, id);
        repository.atualizar(id, conferir(dados, LocalDateTime.now()));
        auditoria.registrar(antes);
    }

    @Transactional
    public void excluir(int id) {
        buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.RELATORIO_AGENDADO, id);
        repository.excluir(id);
        auditoria.registrar(antes);
    }

    /** Grava agora, para conferir a pasta e o conteudo, sem mexer na agenda dele. */
    public String gerarAgora(int id) {
        Relatorio r = buscar(id);
        try {
            String arquivo = gravar(r, LocalDate.now());
            repository.enviado(id, null, arquivo);
            return arquivo;
        } catch (IOException e) {
            throw new IllegalArgumentException("Não deu para gravar na pasta: " + e.getMessage());
        }
    }

    private Relatorio buscar(int id) {
        Relatorio r = repository.relatorio(id)
                .orElseThrow(() -> new IllegalArgumentException("Relatório agendado não encontrado."));
        Permissao.exigir(r.relatorio().tela());
        return r;
    }

    private Relatorio conferir(Relatorio r, LocalDateTime agora) {
        String nome = TextoUtil.limitar(r.nome(), 100);
        if (nome == null || r.relatorio() == null || r.formato() == null || r.frequencia() == null) {
            throw new IllegalArgumentException("Informe o nome, o relatório, o formato e a frequência.");
        }
        Permissao.exigir(r.relatorio().tela());
        int dia = r.frequencia() == Frequencia.DIARIO ? 1 : r.dia();
        int maximo = r.frequencia() == Frequencia.SEMANAL ? 7 : 28;
        if (dia < 1 || dia > maximo || r.hora() < 0 || r.hora() > 23) {
            throw new IllegalArgumentException("Dia ou hora inválidos.");
        }
        Relatorio novo = new Relatorio(r.id(), nome, r.relatorio(), r.formato(), pasta(r.pasta()).toString(),
                r.frequencia(), dia, r.hora(), r.nomes(), r.ligado(), null, null, null);
        // O primeiro arquivo sai no proximo dia marcado, e nao logo ao salvar.
        return new Relatorio(novo.id(), nome, novo.relatorio(), novo.formato(), novo.pasta(), novo.frequencia(), dia,
                novo.hora(), novo.nomes(), novo.ligado(), marcado(novo, agora), null, null);
    }

    /** A pasta tem de existir: o caminho vale no computador onde o sistema esta ligado. */
    private static Path pasta(String texto) {
        String limpo = TextoUtil.limitar(texto, 500);
        if (limpo == null) {
            throw new IllegalArgumentException("Informe a pasta.");
        }
        Path pasta;
        try {
            pasta = Path.of(limpo);
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException("Esse caminho de pasta não vale.");
        }
        if (!pasta.isAbsolute() || !Files.isDirectory(pasta) || !Files.isWritable(pasta)) {
            throw new IllegalArgumentException("A pasta precisa ser um caminho completo, já existir no computador do "
                    + "sistema e aceitar gravação.");
        }
        return pasta.normalize();
    }

    /** O ultimo dia marcado cuja hora ja chegou. */
    static LocalDate marcado(Relatorio r, LocalDateTime agora) {
        LocalDate dia = agora.getHour() >= r.hora() ? agora.toLocalDate() : agora.toLocalDate().minusDays(1);
        while (r.frequencia() == Frequencia.SEMANAL && dia.getDayOfWeek().getValue() != r.dia()
                || r.frequencia() == Frequencia.MENSAL && dia.getDayOfMonth() != r.dia()) {
            dia = dia.minusDays(1);
        }
        return dia;
    }

    /** Os que chegaram a hora. O que ficou para tras com o computador desligado sai uma vez so, o mais recente. */
    public void enviar(LocalDateTime agora) {
        for (Relatorio r : repository.relatorios()) {
            if (!r.ligado()) {
                continue;
            }
            LocalDate marcado = marcado(r, agora);
            if (r.ultimoEnvio() != null && !r.ultimoEnvio().isBefore(marcado)) {
                continue;
            }
            try {
                repository.enviado(r.id(), marcado, gravar(r, marcado));
            } catch (IOException | RuntimeException e) {
                String erro = "Não deu para gravar em " + r.pasta() + ": " + e.getMessage();
                repository.falhou(r.id(), erro);
                avisos.gravar(new Novo(Tipo.RELATORIO, "relatorio:" + r.id() + ":" + marcado,
                        "O relatório " + r.nome() + " não foi gravado", erro));
            }
        }
    }

    private String gravar(Relatorio r, LocalDate dia) throws IOException {
        LocalDate de = switch (r.frequencia()) {
            case DIARIO -> dia.minusDays(1);
            case SEMANAL -> dia.minusDays(7);
            case MENSAL -> YearMonth.from(dia).minusMonths(1).atDay(1);
        };
        LocalDate ate = r.frequencia() == Frequencia.MENSAL ? YearMonth.from(dia).atDay(1) : dia;
        List<Map<String, Object>> linhas = switch (r.relatorio()) {
            case VENDAS -> exportacao.vendas(de, ate, r.nomes());
            case ITENS_VENDIDOS -> exportacao.itensVendidos(de, ate);
            case RECEBIMENTOS -> exportacao.recebimentos(de, ate, r.nomes());
            case PAGAMENTOS -> exportacao.pagamentos(de, ate);
            case DESPESAS -> exportacao.despesas(de, ate);
            case CONTAS_A_PAGAR -> repository.contasAPagar();
            case CONTAS_A_RECEBER -> repository.contasAReceber(r.nomes());
            case ESTOQUE_BAIXO -> estoqueBaixo();
        };
        boolean pdf = r.formato() == Formato.PDF;
        byte[] bytes = pdf ? pdf(r, de, ate.minusDays(1), linhas)
                : PacoteContadorService.csv(linhas).getBytes(StandardCharsets.UTF_8);
        Path arquivo = pasta(r.pasta()).resolve(semAcentos(empresa() + "-" + r.nome()) + "-" + dia
                + (pdf ? ".pdf" : ".csv"));
        Files.write(arquivo, bytes);
        return arquivo.toString();
    }

    private byte[] pdf(Relatorio r, LocalDate de, LocalDate ate, List<Map<String, Object>> linhas) {
        List<String> colunas = linhas.isEmpty() ? List.of() : new ArrayList<>(linhas.get(0).keySet());
        List<List<String>> celulas = linhas.stream()
                .map(l -> colunas.stream().map(c -> celula(l.get(c))).toList()).toList();
        List<Boolean> numeros = colunas.stream()
                .map(c -> linhas.stream().anyMatch(l -> l.get(c) instanceof BigDecimal)).toList();
        String periodo = r.relatorio().periodo() ? "De " + DIA.format(de) + " a " + DIA.format(ate)
                : "Posição em " + DIA.format(LocalDate.now());
        return PdfTabela.montar(r.relatorio().titulo() + " - " + empresa(), periodo,
                colunas.stream().map(c -> c.replace('_', ' ')).toList(), celulas, numeros);
    }

    /** O mesmo texto da planilha, sem as aspas e o apostrofo que so servem ao Excel. */
    private static String celula(Object valor) {
        if (valor instanceof String texto) {
            return texto;
        }
        return PacoteContadorService.celula(valor);
    }

    private List<Map<String, Object>> estoqueBaixo() {
        return produtos.listarEstoqueBaixo(null).stream().map(p -> {
            Map<String, Object> linha = new LinkedHashMap<>();
            linha.put("codigo", p.getCodigo());
            linha.put("produto", p.getNome());
            linha.put("em_estoque", p.getQuantidadeEstoque());
            linha.put("minimo", p.getEstoqueMinimo());
            return linha;
        }).toList();
    }

    private String empresa() {
        return empresas.listar().stream().filter(e -> e.id() == Contexto.empresa()).map(e -> e.nome()).findFirst()
                .orElse("empresa");
    }

    static String semAcentos(String texto) {
        String limpo = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z0-9]+", "-").replaceAll("^-|-$", "").toLowerCase();
        return limpo.length() <= 80 ? limpo : limpo.substring(0, 80);
    }

    // --- pasta do contador ---

    public PastaContador pastaContador() {
        return repository.contador().map(AgendadosRepository.Contador::pasta)
                .orElse(new PastaContador(false, "", 5, false, true, null, null, null));
    }

    @Transactional
    public void salvarPastaContador(PastaContador dados) {
        if (dados.dia() < 1 || dados.dia() > 28) {
            throw new IllegalArgumentException("O dia vai de 1 a 28.");
        }
        String pasta = dados.ligado() ? pasta(dados.pasta()).toString()
                : java.util.Objects.requireNonNullElse(TextoUtil.limitar(dados.pasta(), 500), "");
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PASTA_CONTADOR, 1);
        repository.salvarContador(new PastaContador(dados.ligado(), pasta, dados.dia(), dados.nomes(), dados.xml(),
                null, null, null), UsuarioAtual.id());
        auditoria.registrar(antes);
    }

    /** Do mes anterior, a partir do dia escolhido e so com o mes fechado. Aberto, avisa uma vez. */
    public void enviarAoContador(LocalDate hoje) {
        AgendadosRepository.Contador contador = repository.contador().orElse(null);
        if (contador == null || !contador.pasta().ligado() || hoje.getDayOfMonth() < contador.pasta().dia()) {
            return;
        }
        PastaContador p = contador.pasta();
        YearMonth mes = YearMonth.from(hoje).minusMonths(1);
        if (mes.toString().equals(p.ultimoMes())) {
            return;
        }
        boolean fechado = fechamento.listar().stream()
                .anyMatch(m -> m.mes().equals(mes.toString()) && m.situacao() == Fechamento.Situacao.FECHADO);
        String nomeDoMes = String.format("%02d/%d", mes.getMonthValue(), mes.getYear());
        if (!fechado) {
            avisos.gravar(new Novo(Tipo.RELATORIO, "pasta:" + mes, "O pacote do contador de " + nomeDoMes
                    + " espera o fechamento do mês", "Feche o mês em Fechamento e o pacote sai sozinho."));
            return;
        }
        try {
            Path arquivo = pasta(p.pasta()).resolve("contador-" + semAcentos(empresa()) + "-" + mes + ".zip");
            Files.write(arquivo, pacote.montar(new PacoteContadorService.Pedido(mes, p.nomes(), p.xml()),
                    contador.usuarioId()));
            repository.contadorEnviado(mes.toString(), arquivo.toString());
        } catch (IOException | RuntimeException e) {
            String erro = "Não deu para gravar em " + p.pasta() + ": " + e.getMessage();
            repository.contadorFalhou(erro);
            avisos.gravar(new Novo(Tipo.RELATORIO, "pasta-erro:" + mes, "O pacote do contador de " + nomeDoMes
                    + " não foi gravado", erro));
        }
    }
}
