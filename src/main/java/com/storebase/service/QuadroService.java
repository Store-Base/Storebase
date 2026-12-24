package com.storebase.service;

import com.storebase.model.Agenda.Opcao;
import com.storebase.model.Agenda.Vinculo;
import com.storebase.model.Quadro.Automacoes;
import com.storebase.model.Quadro.Cartao;
import com.storebase.model.Quadro.Coluna;
import com.storebase.model.Quadro.Detalhe;
import com.storebase.model.Quadro.Entrada;
import com.storebase.model.Quadro.Movimento;
import com.storebase.model.Quadro.Prioridade;
import com.storebase.model.Quadro.Tela;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AgendaRepository;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.repository.QuadroRepository;
import com.storebase.util.Contexto;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Quadro de tarefas. Cada um ve os cartoes que faz e os que criou; o administrador ve todos. Colunas, etiquetas e
 * automacoes sao do administrador.
 */
@Service
public class QuadroService {

    private static final int LEMBRETE_MAXIMO = 43200;
    public static final int ANEXO_MAXIMO = 5 * 1024 * 1024;
    private static final Pattern COR = Pattern.compile("#[0-9a-fA-F]{6}");

    @Autowired
    private QuadroRepository repository;

    @Autowired
    private AgendaRepository agendaRepository;

    @Autowired
    private FuncionarioRepository funcionarioRepository;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private LixeiraService lixeira;

    @Transactional
    public Tela tela() {
        arrumar();
        return new Tela(repository.colunas(), repository.etiquetas(), pessoas(),
                repository.cartoes(UsuarioAtual.id(), administrador()));
    }

    /** Aplica as automacoes ligadas e acerta as colunas. Vale tambem para a sincronizacao. */
    public void arrumar() {
        Automacoes regras = repository.automacoes();
        if (regras.cartaoParaOs()) {
            repository.criarDasOrdens();
        }
        repository.arrumar();
        List<Coluna> colunas = repository.colunas();
        Coluna feito = colunas.stream().filter(Coluna::conclui).findFirst().orElse(null);
        if (feito == null) {
            return;
        }
        if (regras.concluirOs()) {
            aplicar("OS", feito, "Movido para " + feito.nome() + ": a ordem de serviço foi entregue.");
        }
        if (regras.concluirConta()) {
            aplicar("PAGAR", feito, "Movido para " + feito.nome() + ": a conta foi paga.");
            aplicar("RECEBER", feito, "Movido para " + feito.nome() + ": a conta foi recebida.");
        }
        if (regras.concluirPedido()) {
            aplicar("PEDIDO", feito, "Movido para " + feito.nome() + ": o pedido de compra foi recebido.");
        }
        if (regras.concluirChecklist()) {
            aplicar("LISTA", feito, "Movido para " + feito.nome() + ": a lista foi toda marcada.");
        }
    }

    private void aplicar(String regra, Coluna feito, String texto) {
        for (int id : repository.aConcluir(regra)) {
            repository.mover(id, feito, null, null);
            repository.registrar(id, null, texto);
        }
    }

    /** Quem pode receber cartao: tem o quadro ou a Agenda e entra na empresa. */
    public List<Opcao> pessoas() {
        boolean todos = administrador() || agendaRepository.configuracao().tarefaParaColega();
        return funcionarioRepository.listarTodos().stream()
                .filter(f -> "ADMINISTRADOR".equals(f.getCargo()) || f.getEmpresas().contains(Contexto.empresa())
                        && (f.getTelas().contains(com.storebase.security.Tela.QUADRO) || AgendaService.usaAgenda(f)))
                .filter(f -> todos || f.getId() == UsuarioAtual.id())
                .map(f -> new Opcao(f.getId(), f.getNome())).toList();
    }

    @Transactional
    public Detalhe detalhe(int id) {
        Cartao cartao = buscar(id);
        return new Detalhe(cartao, repository.itens(id), repository.comentarios(id), repository.anexos(id),
                repository.historico(id));
    }

    public List<Opcao> vinculos(Vinculo tipo, String busca) {
        AgendaService.exigir(tipo);
        return agendaRepository.opcoes(tipo, busca);
    }

    @Transactional
    public int cadastrar(Entrada dados) {
        repository.arrumar();
        Coluna coluna = dados.colunaId() == null ? primeiraAberta() : coluna(dados.colunaId());
        Entrada pronta = preparar(dados, null, coluna.id());
        int id = repository.inserir(pronta, UsuarioAtual.id());
        repository.definirPessoas(id, pronta.pessoas());
        repository.definirEtiquetas(id, pronta.etiquetas());
        repository.mover(id, coluna, null, UsuarioAtual.id());
        repository.registrar(id, UsuarioAtual.id(), "Criou o cartão em " + coluna.nome() + ".");
        auditoria.registrarCadastro(Entidade.TAREFA, id);
        return id;
    }

    @Transactional
    public void atualizar(int id, Entrada dados) {
        Cartao atual = buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.TAREFA, id);
        Entrada pronta = preparar(dados, atual, atual.colunaId());
        repository.atualizar(id, pronta);
        repository.definirPessoas(id, pronta.pessoas());
        repository.definirEtiquetas(id, pronta.etiquetas());
        List<String> mudou = mudancas(atual, pronta);
        if (!mudou.isEmpty()) {
            repository.registrar(id, UsuarioAtual.id(), "Mudou " + String.join(", ", mudou) + ".");
        }
        auditoria.registrar(antes);
    }

    @Transactional
    public void mover(int id, Movimento movimento) {
        Cartao atual = buscar(id);
        Coluna destino = coluna(movimento.colunaId());
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.TAREFA, id);
        if (atual.colunaId() != destino.id()) {
            if (destino.limite() != null && repository.cartoes(UsuarioAtual.id(), true).stream()
                    .filter(c -> c.colunaId() == destino.id()).count() >= destino.limite()) {
                throw new IllegalArgumentException("A coluna " + destino.nome() + " já está no limite de "
                        + destino.limite() + " cartões.");
            }
            repository.registrar(id, UsuarioAtual.id(), "Moveu para " + destino.nome() + ".");
        }
        repository.mover(id, destino, movimento.antesDe(), UsuarioAtual.id());
        auditoria.registrar(antes);
    }

    @Transactional
    public void excluir(int id) {
        Cartao cartao = buscar(id);
        if (!administrador() && cartao.criadaPorId() != UsuarioAtual.id()) {
            throw new IllegalArgumentException("Só quem criou o cartão ou o administrador pode excluir.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.TAREFA, id);
        lixeira.guardar(Entidade.TAREFA, id);
        agendaRepository.excluir(id);
        auditoria.registrar(antes);
    }

    // --- dentro do cartao ---

    @Transactional
    public void adicionarItem(int id, String texto) {
        buscar(id);
        repository.inserirItem(id, obrigatorio(texto, 200, "Escreva o item."));
    }

    @Transactional
    public void marcarItem(int id, int item, boolean feito) {
        buscar(id);
        repository.marcarItem(id, item, feito);
    }

    @Transactional
    public void excluirItem(int id, int item) {
        buscar(id);
        repository.excluirItem(id, item);
    }

    @Transactional
    public void comentar(int id, String texto) {
        buscar(id);
        repository.comentar(id, UsuarioAtual.id(), obrigatorio(texto, 2000, "Escreva o comentário."));
    }

    @Transactional
    public void excluirComentario(int id, int comentario) {
        buscar(id);
        if (!repository.excluirComentario(id, comentario, administrador() ? null : UsuarioAtual.id())) {
            throw new IllegalArgumentException("Só quem escreveu ou o administrador pode apagar o comentário.");
        }
    }

    @Transactional
    public void anexar(int id, String nome, byte[] conteudo) {
        buscar(id);
        if (conteudo == null || conteudo.length == 0) {
            throw new IllegalArgumentException("O arquivo está vazio.");
        }
        if (conteudo.length > ANEXO_MAXIMO) {
            throw new IllegalArgumentException("O anexo pode ter até 5 MB.");
        }
        String limpo = obrigatorio(nome, 160, "O arquivo precisa de um nome.").replaceAll("[\\\\/\\p{Cntrl}\"]", "_");
        repository.anexar(id, UsuarioAtual.id(), limpo, conteudo);
        repository.registrar(id, UsuarioAtual.id(), "Anexou " + limpo + ".");
    }

    @Transactional(readOnly = true)
    public QuadroRepository.Arquivo arquivo(int id, int anexo) {
        buscar(id);
        return repository.arquivo(id, anexo)
                .orElseThrow(() -> new IllegalArgumentException("Anexo não encontrado."));
    }

    @Transactional
    public void excluirAnexo(int id, int anexo) {
        buscar(id);
        repository.excluirAnexo(id, anexo);
    }

    // --- personalizacao ---

    @Transactional
    public void salvarColuna(Integer id, Coluna dados) {
        // O Notion nao aceita virgula no nome de uma opcao.
        String nome = obrigatorio(dados.nome(), 40, "Informe o nome da coluna.").replace(",", " ");
        String cor = cor(dados.cor());
        if (dados.limite() != null && dados.limite() < 1) {
            throw new IllegalArgumentException("O limite deve ser de pelo menos 1 cartão.");
        }
        if (id != null) {
            Coluna atual = coluna(id);
            if (atual.conclui() != dados.conclui()) {
                exigirOutraDoMesmoTipo(atual);
            }
        }
        try {
            if (id == null) {
                repository.inserirColuna(nome, cor, dados.limite(), dados.conclui());
            } else {
                repository.atualizarColuna(id, nome, cor, dados.limite(), dados.conclui());
            }
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("Já existe uma coluna com esse nome.");
        }
        repository.arrumar();
    }

    @Transactional
    public void ordenarColunas(List<Integer> ids) {
        for (int i = 0; i < ids.size(); i++) {
            repository.ordenarColuna(ids.get(i), i + 1);
        }
    }

    @Transactional
    public void excluirColuna(int id) {
        Coluna atual = coluna(id);
        Coluna destino = exigirOutraDoMesmoTipo(atual);
        repository.excluirColuna(id, destino.id());
    }

    @Transactional
    public void salvarEtiqueta(Integer id, String nome, String cor) {
        String limpo = obrigatorio(nome, 30, "Informe o nome da etiqueta.").replace(",", " ");
        try {
            if (id == null) {
                repository.inserirEtiqueta(limpo, cor(cor));
            } else {
                repository.atualizarEtiqueta(id, limpo, cor(cor));
            }
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("Já existe uma etiqueta com esse nome.");
        }
    }

    @Transactional
    public void excluirEtiqueta(int id) {
        repository.excluirEtiqueta(id);
    }

    public Automacoes automacoes() {
        return repository.automacoes();
    }

    @Transactional
    public void salvarAutomacoes(Automacoes novas) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_QUADRO, 1);
        repository.salvarAutomacoes(novas);
        auditoria.registrar(antes);
    }

    // --- apoio ---

    private Coluna coluna(int id) {
        return repository.colunas().stream().filter(c -> c.id() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Coluna não encontrada."));
    }

    private Coluna primeiraAberta() {
        return repository.colunas().stream().filter(c -> !c.conclui()).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("O quadro precisa de uma coluna aberta."));
    }

    /** O quadro precisa sempre de uma coluna que conclui e de uma que nao conclui. */
    private Coluna exigirOutraDoMesmoTipo(Coluna coluna) {
        return repository.colunas().stream().filter(c -> c.id() != coluna.id() && c.conclui() == coluna.conclui())
                .findFirst().orElseThrow(() -> new IllegalArgumentException(coluna.conclui()
                        ? "O quadro precisa de pelo menos uma coluna que conclui."
                        : "O quadro precisa de pelo menos uma coluna aberta."));
    }

    private Cartao buscar(int id) {
        Cartao cartao = repository.cartao(id, UsuarioAtual.id()).orElse(null);
        if (cartao == null || !administrador() && cartao.criadaPorId() != UsuarioAtual.id()
                && cartao.responsavelId() != UsuarioAtual.id() && !cartao.pessoas().contains(UsuarioAtual.id())) {
            throw new IllegalArgumentException("Cartão não encontrado.");
        }
        return cartao;
    }

    private Entrada preparar(Entrada dados, Cartao atual, int coluna) {
        String titulo = obrigatorio(dados.titulo(), 120, "Informe o que precisa ser feito.");
        Integer minutos = dados.data() == null ? null : dados.lembreteMinutos();
        if (minutos != null && (minutos < 0 || minutos > LEMBRETE_MAXIMO)) {
            throw new IllegalArgumentException("O aviso pode ser de até 30 dias antes.");
        }
        List<Integer> permitidas = pessoas().stream().map(Opcao::id).toList();
        int responsavel = dados.responsavelId() == null ? UsuarioAtual.id() : dados.responsavelId();
        List<Integer> outras = dados.pessoas() == null ? List.of()
                : dados.pessoas().stream().filter(p -> p != null && p != responsavel).distinct().toList();
        List<Integer> novas = new ArrayList<>(outras);
        novas.add(responsavel);
        for (int pessoa : novas) {
            boolean jaEstava = atual != null && (atual.responsavelId() == pessoa || atual.pessoas().contains(pessoa));
            if (!jaEstava && !permitidas.contains(pessoa)) {
                throw new IllegalArgumentException("Essa pessoa não pode receber o cartão: confira o acesso dela.");
            }
        }
        Vinculo tipo = dados.vinculoId() == null ? null : dados.vinculoTipo();
        if (tipo != null && (atual == null || atual.vinculoTipo() != tipo
                || !Objects.equals(atual.vinculoId(), dados.vinculoId()))) {
            AgendaService.exigir(tipo);
            agendaRepository.nomeDoVinculo(tipo, dados.vinculoId())
                    .orElseThrow(() -> new IllegalArgumentException("O registro ligado não foi encontrado."));
        }
        return new Entrada(titulo, TextoUtil.limitar(dados.descricao(), 1000), coluna,
                dados.prioridade() == null ? Prioridade.NORMAL : dados.prioridade(), responsavel, outras, dados.data(),
                dados.data() == null ? null : dados.hora(), minutos, tipo, tipo == null ? null : dados.vinculoId(),
                dados.etiquetas() == null ? List.of() : dados.etiquetas().stream().distinct().toList());
    }

    private static List<String> mudancas(Cartao antes, Entrada depois) {
        List<String> mudou = new ArrayList<>();
        if (!antes.titulo().equals(depois.titulo())) {
            mudou.add("o título");
        }
        if (!Objects.equals(antes.descricao(), depois.descricao())) {
            mudou.add("a descrição");
        }
        if (!Objects.equals(antes.data(), depois.data()) || !Objects.equals(antes.hora(), depois.hora())) {
            mudou.add("o prazo");
        }
        if (antes.prioridade() != depois.prioridade()) {
            mudou.add("a prioridade");
        }
        if (antes.responsavelId() != depois.responsavelId()
                || !antes.pessoas().stream().sorted().toList().equals(depois.pessoas().stream().sorted().toList())) {
            mudou.add("os responsáveis");
        }
        if (!antes.etiquetas().stream().sorted().toList().equals(depois.etiquetas().stream().sorted().toList())) {
            mudou.add("as etiquetas");
        }
        return mudou;
    }

    private static String obrigatorio(String texto, int maximo, String mensagem) {
        String limpo = TextoUtil.limitar(texto, maximo);
        if (limpo == null) {
            throw new IllegalArgumentException(mensagem);
        }
        return limpo;
    }

    private static String cor(String cor) {
        if (cor == null || !COR.matcher(cor).matches()) {
            throw new IllegalArgumentException("Escolha uma cor.");
        }
        return cor.toLowerCase();
    }

    private static boolean administrador() {
        return UsuarioAtual.ehAdministrador(SecurityContextHolder.getContext().getAuthentication());
    }
}
