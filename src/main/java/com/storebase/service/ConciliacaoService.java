package com.storebase.service;

import com.storebase.model.Banco;
import com.storebase.model.Cartao;
import com.storebase.repository.ConciliacaoRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Confere o extrato do banco com o que o sistema registrou. */
@Service
public class ConciliacaoService {

    private static final int TAMANHO_MAXIMO = 2_000_000;
    /** Quantos dias de diferenca ainda valem como o mesmo lancamento. */
    private static final int DIAS = 5;

    @Autowired
    private ConciliacaoRepository repository;

    @Autowired
    private BancoService bancoService;

    @Autowired
    private MaquininhaService maquininhaService;

    @Transactional
    public Banco.Importado importar(int contaId, String conteudo) {
        Banco.Conta conta = bancoService.ativa(contaId);
        if (conteudo == null || conteudo.length() > TAMANHO_MAXIMO * 4 / 3) {
            throw new IllegalArgumentException("Envie um arquivo OFX de até 2 MB.");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(conteudo);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("O arquivo não pôde ser lido.");
        }
        LeitorOfx.Arquivo arquivo = LeitorOfx.ler(bytes);
        int novos = 0;
        int anteriores = 0;
        for (LeitorOfx.Transacao t : arquivo.transacoes()) {
            // O que veio antes do saldo inicial ja esta dentro dele.
            if (t.data().isBefore(conta.dataSaldo())) {
                anteriores++;
            } else if (repository.inserir(contaId, t.identificador(), t.data(), t.valor(), t.historico())) {
                novos++;
            }
        }
        String aviso = null;
        if (conta.numero() != null && arquivo.conta() != null
                && !digitos(arquivo.conta()).contains(digitos(conta.numero()))) {
            aviso = "O arquivo é da conta " + arquivo.conta() + ", e o cadastro diz " + conta.numero()
                    + ". Confira se escolheu a conta certa.";
        }
        if (anteriores > 0) {
            aviso = (aviso == null ? "" : aviso + " ") + anteriores + " lançamento(s) anteriores à data do saldo "
                    + "inicial da conta ficaram de fora.";
        }
        return new Banco.Importado(arquivo.transacoes().size(), novos,
                arquivo.transacoes().size() - novos - anteriores, arquivo.saldo(), arquivo.dataSaldo(), aviso);
    }

    private static String digitos(String texto) {
        return texto.replaceAll("\\D", "");
    }

    public Banco.Conciliacao conferir(int contaId) {
        Banco.Conta conta = bancoService.buscar(contaId);
        List<Banco.Candidato> candidatos = repository.candidatos(contaId);
        List<Banco.Pendente> pendentes = repository.pendentes(contaId).stream()
                .map(item -> new Banco.Pendente(item, sugerir(item, candidatos))).toList();
        List<Banco.Candidato> semExtrato = candidatos.stream().filter(c -> c.origem().equals("MOVIMENTO")).toList();
        return new Banco.Conciliacao(pendentes, repository.feitos(contaId), semExtrato, conta.saldo());
    }

    /** Mesmo valor e data proxima, do mais perto para o mais longe. */
    private static List<Banco.Candidato> sugerir(Banco.ItemExtrato item, List<Banco.Candidato> candidatos) {
        return candidatos.stream()
                .filter(c -> c.valor().compareTo(item.valor()) == 0 && distancia(c.data(), item.data()) <= DIAS)
                .sorted(Comparator.<Banco.Candidato>comparingLong(c -> distancia(c.data(), item.data()))
                        .thenComparing(c -> c.origem().equals("MOVIMENTO") ? 0 : 1))
                .limit(5).toList();
    }

    private static long distancia(LocalDate a, LocalDate b) {
        return Math.abs(ChronoUnit.DAYS.between(a, b));
    }

    private Banco.ItemExtrato pendente(long id) {
        return repository.travar(id).filter(item -> !item.conciliado())
                .orElseThrow(() -> new IllegalArgumentException("Este item já foi conferido. Atualize a tela."));
    }

    /** A soma dos escolhidos tem que dar o valor do extrato. O cartao escolhido e recebido na data do banco. */
    @Transactional
    public void conciliar(long itemId, List<Long> movimentos, List<Long> recebiveis, int usuarioId) {
        Banco.ItemExtrato item = pendente(itemId);
        List<Long> escolhidos = movimentos == null ? List.of() : new ArrayList<>(new HashSet<>(movimentos));
        Set<Long> cartoes = recebiveis == null ? Set.of() : new HashSet<>(recebiveis);
        if (escolhidos.isEmpty() && cartoes.isEmpty()) {
            throw new IllegalArgumentException("Escolha o que corresponde a este item do extrato.");
        }
        BigDecimal soma = Dinheiro.ZERO;
        for (Long id : escolhidos) {
            soma = soma.add(repository.valorDoMovimento(id, item.contaId()));
        }
        for (Banco.Candidato c : repository.candidatos(item.contaId())) {
            if (c.origem().equals("CARTAO") && cartoes.contains(c.id())) {
                soma = soma.add(c.valor());
            }
        }
        if (soma.compareTo(item.valor()) != 0) {
            throw new IllegalArgumentException("O que foi escolhido soma " + Dinheiro.formatar(soma)
                    + ", e o extrato mostra " + Dinheiro.formatar(item.valor()) + ".");
        }
        escolhidos.forEach(id -> repository.ligar(id, itemId));
        if (!cartoes.isEmpty()) {
            maquininhaService.receber(new Cartao.Recebimento(List.copyOf(cartoes), item.data(), item.contaId()),
                    itemId, usuarioId);
        }
        repository.conciliar(itemId, usuarioId);
    }

    /** Confere de uma vez os itens que tem um so candidato, e que nao e candidato de outro item. */
    @Transactional
    public int conciliarAutomaticos(int contaId, int usuarioId) {
        List<Banco.Pendente> pendentes = conferir(contaId).pendentes();
        List<String> todos = pendentes.stream().flatMap(p -> p.sugestoes().stream())
                .map(c -> c.origem() + c.id()).toList();
        int feitos = 0;
        for (Banco.Pendente p : pendentes) {
            if (p.sugestoes().size() != 1) {
                continue;
            }
            Banco.Candidato c = p.sugestoes().get(0);
            if (todos.indexOf(c.origem() + c.id()) != todos.lastIndexOf(c.origem() + c.id())) {
                continue;
            }
            boolean movimento = c.origem().equals("MOVIMENTO");
            conciliar(p.item().id(), movimento ? List.of(c.id()) : null, movimento ? null : List.of(c.id()),
                    usuarioId);
            feitos++;
        }
        return feitos;
    }

    /** O item nao existe no sistema, como uma tarifa: cria o lancamento e ja confere. */
    @Transactional
    public void lancar(long itemId, String descricao, Integer planoContaId, int usuarioId) {
        Banco.ItemExtrato item = pendente(itemId);
        bancoService.lancar(item.contaId(), new Banco.Lancamento(item.data(), item.valor(),
                descricao == null || descricao.isBlank() ? item.historico() : descricao, planoContaId), itemId,
                usuarioId);
        repository.conciliar(itemId, usuarioId);
    }

    @Transactional
    public void ignorar(long itemId) {
        pendente(itemId);
        repository.ignorar(itemId);
    }

    @Transactional
    public void desfazer(long itemId) {
        repository.travar(itemId).orElseThrow(() -> new IllegalArgumentException("Item não encontrado."));
        repository.desfazer(itemId);
    }
}
