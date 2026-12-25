package com.storebase.service;

import com.storebase.model.Fechamento;
import com.storebase.model.Fechamento.Situacao;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.FechamentoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Fechamento do mes. A trava fica no banco (M100); aqui estao o fechar, o reabrir e o que mudou. */
@Service
public class FechamentoService {

    /** Ate onde a lista volta. */
    private static final int MESES = 36;
    private static final DateTimeFormatter NOME = DateTimeFormatter.ofPattern("MM/yyyy");

    @Autowired
    private FechamentoRepository repository;

    @Autowired
    private FuncionarioService funcionarioService;

    @Autowired
    private AuditoriaService auditoria;

    /** Os meses ja encerrados, do mais novo para o mais velho. O mes corrente nao se fecha. */
    public List<Fechamento.Mes> listar() {
        Map<YearMonth, FechamentoRepository.Gravado> gravados = repository.listar().stream()
                .collect(Collectors.toMap(FechamentoRepository.Gravado::mes, Function.identity()));
        Map<YearMonth, FechamentoRepository.Vendas> vendas = repository.vendasPorMes().stream()
                .collect(Collectors.toMap(FechamentoRepository.Vendas::mes, Function.identity()));
        YearMonth ultimo = YearMonth.now().minusMonths(1);
        YearMonth primeiro = repository.primeiroMovimento().map(YearMonth::from).orElse(ultimo);
        if (primeiro.isBefore(ultimo.minusMonths(MESES - 1))) {
            primeiro = ultimo.minusMonths(MESES - 1);
        }
        List<Fechamento.Mes> meses = new ArrayList<>();
        for (YearMonth mes = ultimo; !mes.isBefore(primeiro); mes = mes.minusMonths(1)) {
            meses.add(montar(mes, gravados.get(mes), vendas.get(mes)));
        }
        return meses;
    }

    public Fechamento.Detalhe detalhar(String texto) {
        YearMonth mes = ler(texto);
        Fechamento.Mes resumo = listar().stream().filter(m -> m.mes().equals(mes.toString())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Mês fora da lista de fechamento."));
        List<Fechamento.Mudanca> mudancas = resumo.situacao() == Situacao.ABERTO ? List.of() : mudancas(mes);
        return new Fechamento.Detalhe(resumo, mudancas);
    }

    @Transactional
    public void fechar(String texto, int usuarioId) {
        YearMonth mes = ler(texto);
        if (!mes.isBefore(YearMonth.now())) {
            throw new IllegalArgumentException("Só dá para fechar um mês que já terminou.");
        }
        if (repository.caixaAbertoAte(mes)) {
            throw new IllegalArgumentException("Há um caixa aberto em " + mes.format(NOME)
                    + " ou antes. Feche o caixa primeiro.");
        }
        // O que mudou enquanto ficou reaberto entra na Auditoria junto com o novo fechamento.
        List<Alteracao> detalhes = mudancas(mes).stream()
                .map(m -> new Alteracao(m.descricao(), resumir(m.antes()), resumir(m.depois()))).toList();
        boolean refeito = !repository.foto(mes).isEmpty();
        if (!repository.fechar(mes, usuarioId, repository.linhas(mes))) {
            throw new IllegalArgumentException("O mês " + mes.format(NOME) + " já está fechado.");
        }
        auditoria.registrarAcontecimento(Entidade.FECHAMENTO, mes, "Mês " + mes.format(NOME), Acao.FECHAMENTO,
                refeito ? detalhes : List.of());
    }

    @Transactional
    public void reabrir(String texto, String senha, String motivo, int usuarioId) {
        YearMonth mes = ler(texto);
        String justificativa = TextoUtil.limitar(motivo, 255);
        if (justificativa == null) {
            throw new IllegalArgumentException("Informe o motivo para reabrir o mês.");
        }
        funcionarioService.conferirSenha(usuarioId, senha);
        if (!repository.reabrir(mes, usuarioId, justificativa)) {
            throw new IllegalArgumentException("O mês " + mes.format(NOME) + " não está fechado.");
        }
        auditoria.registrarAcontecimento(Entidade.FECHAMENTO, mes, "Mês " + mes.format(NOME), Acao.REABERTURA,
                List.of(new Alteracao("motivo", null, justificativa)));
    }

    /** Compara a foto do ultimo fechamento com o que esta gravado agora. */
    private List<Fechamento.Mudanca> mudancas(YearMonth mes) {
        List<Fechamento.Linha> foto = repository.foto(mes);
        return foto.isEmpty() && repository.listar().stream().noneMatch(g -> g.mes().equals(mes))
                ? List.of() : comparar(foto, repository.linhas(mes));
    }

    static List<Fechamento.Mudanca> comparar(List<Fechamento.Linha> antes, List<Fechamento.Linha> depois) {
        Map<String, Fechamento.Linha> velhas = new LinkedHashMap<>();
        antes.forEach(linha -> velhas.put(linha.chave(), linha));
        List<Fechamento.Mudanca> mudancas = new ArrayList<>();
        for (Fechamento.Linha nova : depois) {
            Fechamento.Linha velha = velhas.remove(nova.chave());
            if (velha == null || velha.valor().compareTo(nova.valor()) != 0
                    || !velha.situacao().equals(nova.situacao())
                    || !java.util.Objects.equals(velha.tipo(), nova.tipo())) {
                mudancas.add(new Fechamento.Mudanca(nova.descricao(), velha, nova));
            }
        }
        velhas.values().forEach(velha -> mudancas.add(new Fechamento.Mudanca(velha.descricao(), velha, null)));
        return mudancas;
    }

    private static String resumir(Fechamento.Linha linha) {
        return linha == null ? null : Dinheiro.formatar(linha.valor()) + ", " + linha.situacao().toLowerCase();
    }

    private static Fechamento.Mes montar(YearMonth mes, FechamentoRepository.Gravado g,
                                         FechamentoRepository.Vendas v) {
        Situacao situacao = g == null ? Situacao.ABERTO : g.reabertoEm() == null ? Situacao.FECHADO
                : Situacao.REABERTO;
        return new Fechamento.Mes(mes.toString(), situacao, g == null ? null : g.fechadoEm(),
                g == null ? null : g.fechadoPor(), g == null ? null : g.reabertoEm(),
                g == null ? null : g.reabertoPor(), g == null ? null : g.motivo(),
                v == null ? 0 : v.quantidade(), v == null ? Dinheiro.ZERO : v.total());
    }

    private static YearMonth ler(String texto) {
        try {
            return YearMonth.parse(texto);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Mês inválido.");
        }
    }
}
