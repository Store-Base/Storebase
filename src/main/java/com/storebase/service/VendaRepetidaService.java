package com.storebase.service;

import com.storebase.model.CentralAvisos;
import com.storebase.model.VendaRepetida;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.VendaRepetidaRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class VendaRepetidaService {

    private static final String NOME = "Venda que se repete";

    @Autowired
    private VendaRepetidaRepository repository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private RecursosVendaService recursosService;

    @Autowired
    private AuditoriaService auditoria;

    public List<VendaRepetida> listar() {
        return repository.listar();
    }

    public VendaRepetida buscar(int id) {
        return repository.buscar(id)
                .orElseThrow(() -> new IllegalArgumentException("Repetição não encontrada."));
    }

    @Transactional
    public VendaRepetida criar(VendaRepetida dados, int funcionarioId) {
        VendaRepetida pronta = preparar(dados, null);
        int id = repository.inserir(pronta, funcionarioId);
        auditoria.registrarCadastro(Entidade.VENDA_REPETIDA, id);
        return buscar(id);
    }

    @Transactional
    public VendaRepetida atualizar(int id, VendaRepetida dados) {
        VendaRepetida atual = buscar(id);
        VendaRepetida pronta = preparar(dados, atual);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.VENDA_REPETIDA, id);
        repository.atualizar(id, pronta);
        auditoria.registrar(antes);
        return buscar(id);
    }

    @Transactional
    public void excluir(int id) {
        buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.VENDA_REPETIDA, id);
        repository.excluir(id);
        auditoria.registrar(antes);
    }

    /** Passa para a data seguinte sem vender. */
    @Transactional
    public VendaRepetida pular(int id) {
        VendaRepetida atual = buscar(id);
        repository.avancar(id, atual.proximaData(), proxima(atual, atual.proximaData()), null);
        return buscar(id);
    }

    /**
     * O pedido de venda saiu desta repeticao. Roda na transacao da venda.
     *
     * @param esperada a data que a tela mostrava; se ja andou, alguem gerou antes
     */
    public void registrada(int id, LocalDate esperada, int vendaId, Integer clienteId) {
        VendaRepetida atual = buscar(id);
        if (clienteId == null || clienteId != atual.clienteId()) {
            throw new IllegalArgumentException("O cliente do pedido é diferente do cliente da venda que se repete.");
        }
        if (esperada == null || !repository.avancar(id, esperada, proxima(atual, esperada), vendaId)) {
            throw new IllegalArgumentException("Esta venda que se repete já foi gerada ou mudou. Volte à lista.");
        }
    }

    /** A primeira data depois de hoje: quem atrasou varios ciclos nao fica devendo um pedido por ciclo. */
    private static LocalDate proxima(VendaRepetida repeticao, LocalDate esperada) {
        LocalDate data = repeticao.depoisDe(esperada);
        while (!data.isAfter(LocalDate.now())) {
            data = repeticao.depoisDe(data);
        }
        return data;
    }

    public List<CentralAvisos.Novo> avisos(LocalDate hoje) {
        if (!recursosService.buscar().vendaRepetida()) {
            return List.of();
        }
        return repository.listar().stream()
                .filter(r -> r.ativa() && !r.proximaData().isAfter(hoje))
                .map(r -> new CentralAvisos.Novo(CentralAvisos.Tipo.VENDA_REPETIDA, r.id() + ":" + r.proximaData(),
                        "Venda que se repete para " + DateTimeFormatter.ofPattern("dd/MM").format(r.proximaData()),
                        r.clienteNome() + " · " + r.nome()))
                .toList();
    }

    private VendaRepetida preparar(VendaRepetida dados, VendaRepetida atual) {
        RecursosVendaService.exigir(recursosService.buscar().vendaRepetida(), NOME);
        clienteService.buscarPorId(dados.clienteId());
        String nome = TextoUtil.limitar(dados.nome(), 120);
        if (nome == null) {
            throw new IllegalArgumentException("Dê um nome, como \"Ração do mês\".");
        }
        if (dados.unidade() == null || dados.intervalo() < 1 || dados.intervalo() > 365) {
            throw new IllegalArgumentException("Informe de quanto em quanto tempo a venda se repete.");
        }
        LocalDate data = dados.proximaData();
        if (data == null) {
            throw new IllegalArgumentException("Informe a data do próximo pedido.");
        }
        if (dados.itens() == null || dados.itens().isEmpty()) {
            throw new IllegalArgumentException("Inclua ao menos um produto.");
        }
        Set<Integer> usados = new HashSet<>();
        for (VendaRepetida.Item item : dados.itens()) {
            if (item.quantidade() <= 0 || !usados.add(item.produtoId())
                    || produtoRepository.buscarPorId(item.produtoId()).isEmpty()) {
                throw new IllegalArgumentException("Confira os produtos e as quantidades.");
            }
        }
        // Sem mexer na data, o dia escolhido antes continua: 31 nao vira 28 so porque passou por fevereiro.
        int diaBase = atual != null && data.equals(atual.proximaData()) ? atual.diaBase() : data.getDayOfMonth();
        return new VendaRepetida(atual == null ? 0 : atual.id(), dados.clienteId(), null, nome, dados.unidade(),
                dados.intervalo(), data, diaBase, TextoUtil.limitar(dados.formaPagamento(), 50),
                TextoUtil.limitar(dados.observacoes(), 500), atual == null || dados.ativa(),
                atual == null ? null : atual.ultimaVendaId(), dados.itens());
    }
}
