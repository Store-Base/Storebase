package com.storebase.service;

import com.storebase.model.ItemCliente;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ItemClienteRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ItemClienteService {

    private static final int MAXIMO_CAMPOS = 20;

    @Autowired
    private ItemClienteRepository repository;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private AuditoriaService auditoria;

    public List<ItemCliente> listar(Integer clienteId) {
        return repository.listar(clienteId);
    }

    public ItemCliente buscar(int id) {
        return repository.buscar(id).orElseThrow(() -> new IllegalArgumentException("Item não encontrado."));
    }

    public ItemCliente.Ficha ficha(int id) {
        return new ItemCliente.Ficha(buscar(id), repository.atendimentos(id), repository.lembretes(id));
    }

    @Transactional
    public int criar(ItemCliente.Entrada entrada) {
        ItemCliente.Entrada item = preparar(entrada);
        int id = repository.inserir(item);
        repository.gravarValores(id, item.campos());
        auditoria.registrarCadastro(Entidade.ITEM_CLIENTE, id);
        return id;
    }

    @Transactional
    public void atualizar(int id, ItemCliente.Entrada entrada) {
        repository.travar(id);
        ItemCliente atual = buscar(id);
        ItemCliente.Entrada item = preparar(entrada);
        // O historico do item e do dono: trocar o cliente levaria as ordens de um para a ficha do outro.
        if (item.clienteId() != atual.clienteId() && repository.temOrdem(id)) {
            throw new IllegalArgumentException("Este item já tem ordem de serviço. Cadastre outro para o novo dono.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ITEM_CLIENTE, id);
        repository.atualizar(id, item);
        repository.gravarValores(id, item.campos());
        auditoria.registrar(antes);
    }

    /** O item some das listas; as ordens antigas continuam apontando para ele. */
    @Transactional
    public void excluir(int id) {
        repository.travar(id);
        buscar(id);
        if (repository.temAssistenciaAberta(id)) throw new IllegalArgumentException("Encerre a assistência antes de excluir o equipamento.");
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ITEM_CLIENTE, id);
        repository.excluir(id);
        auditoria.registrar(antes);
    }

    private ItemCliente.Entrada preparar(ItemCliente.Entrada entrada) {
        if (entrada.clienteId() == null) {
            throw new IllegalArgumentException("Escolha o cliente.");
        }
        clienteService.buscarPorId(entrada.clienteId());
        ItemCliente.Tipo tipo = repository.tipos().stream()
                .filter(t -> entrada.tipoId() != null && t.id() == entrada.tipoId()).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Escolha o tipo do item."));
        String descricao = TextoUtil.limitar(entrada.descricao(), 120);
        if (descricao == null) {
            throw new IllegalArgumentException("Descreva o item, como Fiat Uno 2010 ou Notebook do escritório.");
        }
        Map<Integer, String> nomes = tipo.campos().stream()
                .collect(Collectors.toMap(ItemCliente.Campo::id, ItemCliente.Campo::nome));
        List<ItemCliente.Valor> valores = entrada.campos() == null ? List.of() : entrada.campos().stream()
                .filter(v -> nomes.containsKey(v.campoId()) && TextoUtil.limitar(v.valor(), 120) != null)
                .collect(Collectors.toMap(ItemCliente.Valor::campoId, v -> v, (a, b) -> b)).values().stream()
                .map(v -> new ItemCliente.Valor(v.campoId(), nomes.get(v.campoId()), TextoUtil.limitar(v.valor(), 120)))
                .toList();
        return new ItemCliente.Entrada(entrada.clienteId(), tipo.id(), descricao,
                TextoUtil.limitar(entrada.identificacao(), 60), TextoUtil.limitar(entrada.observacoes(), 1000),
                valores);
    }

    // --- lembretes ---

    @Transactional
    public void lembrar(int itemId, ItemCliente.NovoLembrete novo, int usuario) {
        buscar(itemId);
        String texto = TextoUtil.limitar(novo.texto(), 200);
        if (texto == null || novo.data() == null) {
            throw new IllegalArgumentException("Informe a data e o que lembrar.");
        }
        repository.incluirLembrete(itemId, novo.data(), texto, usuario);
    }

    @Transactional
    public void concluirLembrete(int itemId, int id, boolean feito, int usuario) {
        if (repository.concluirLembrete(itemId, id, feito ? usuario : null) == 0) {
            throw new IllegalArgumentException("Lembrete não encontrado.");
        }
    }

    @Transactional
    public void removerLembrete(int itemId, int id) {
        if (repository.removerLembrete(itemId, id) == 0) {
            throw new IllegalArgumentException("Lembrete não encontrado.");
        }
    }

    // --- tipos ---

    public List<ItemCliente.Tipo> tipos() {
        return repository.tipos();
    }

    @Transactional
    public int criarTipo(ItemCliente.Tipo entrada) {
        ItemCliente.Tipo tipo = prepararTipo(entrada, 0);
        int id = repository.inserirTipo(tipo);
        gravarCampos(id, tipo.campos());
        auditoria.registrarCadastro(Entidade.TIPO_ITEM, id);
        return id;
    }

    @Transactional
    public void atualizarTipo(int id, ItemCliente.Tipo entrada) {
        existeTipo(id);
        ItemCliente.Tipo tipo = prepararTipo(entrada, id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.TIPO_ITEM, id);
        repository.atualizarTipo(id, tipo);
        repository.inativarCampos(id);
        gravarCampos(id, tipo.campos());
        auditoria.registrar(antes);
    }

    @Transactional
    public void excluirTipo(int id) {
        existeTipo(id);
        if (repository.tipos().size() == 1) {
            throw new IllegalArgumentException("Deixe pelo menos um tipo de item.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.TIPO_ITEM, id);
        repository.excluirTipo(id);
        auditoria.registrar(antes);
    }

    private void existeTipo(int id) {
        if (repository.tipos().stream().noneMatch(t -> t.id() == id)) {
            throw new IllegalArgumentException("Tipo de item não encontrado.");
        }
    }

    private void gravarCampos(int tipoId, List<ItemCliente.Campo> campos) {
        for (int i = 0; i < campos.size(); i++) {
            repository.gravarCampo(tipoId, campos.get(i), i + 1);
        }
    }

    private ItemCliente.Tipo prepararTipo(ItemCliente.Tipo entrada, int id) {
        String nome = TextoUtil.limitar(entrada.nome(), 40);
        String identificacao = TextoUtil.limitar(entrada.identificacao(), 40);
        if (nome == null || identificacao == null) {
            throw new IllegalArgumentException("Informe o nome do tipo e o nome da identificação.");
        }
        if (repository.nomeDeTipoEmUso(nome, id)) {
            throw new IllegalArgumentException("Já existe um tipo de item com este nome.");
        }
        List<ItemCliente.Campo> campos = entrada.campos() == null ? List.of() : entrada.campos().stream()
                .filter(c -> TextoUtil.limitar(c.nome(), 40) != null)
                .map(c -> new ItemCliente.Campo(c.id(), TextoUtil.limitar(c.nome(), 40))).toList();
        if (campos.size() > MAXIMO_CAMPOS) {
            throw new IllegalArgumentException("Cada tipo aceita até " + MAXIMO_CAMPOS + " campos.");
        }
        return new ItemCliente.Tipo(id, nome, identificacao, TextoUtil.limitar(entrada.vistoria(), 2000), campos);
    }
}
