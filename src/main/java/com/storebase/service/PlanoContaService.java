package com.storebase.service;

import com.storebase.model.PlanoContas.Classificacao;
import com.storebase.model.PlanoContas.Configuracao;
import com.storebase.model.PlanoContas.Conta;
import com.storebase.model.PlanoContas.Linha;
import com.storebase.model.PlanoContas.Termo;
import com.storebase.model.PlanoContas.TipoDaForma;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.PlanoContaRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class PlanoContaService {

    @Autowired
    private LixeiraService lixeira;

    @Autowired
    private PlanoContaRepository repository;

    @Autowired
    private AuditoriaService auditoria;

    public List<Conta> listar() {
        return repository.listar();
    }

    @Transactional
    public Conta cadastrar(Conta dados) {
        Conta conta = conferir(new Conta(0, dados.codigo(), dados.nome(), dados.paiId(), dados.grupo(), true));
        int id = repository.inserir(conta);
        auditoria.registrarCadastro(Entidade.PLANO_CONTA, id);
        return new Conta(id, conta.codigo(), conta.nome(), conta.paiId(), conta.grupo(), true);
    }

    @Transactional
    public void atualizar(int id, Conta dados) {
        Conta atual = buscar(id);
        // Grupo nao vira tipo nem o contrario: mudaria o sentido do que ja foi lancado.
        Conta conta = conferir(new Conta(id, dados.codigo(), dados.nome(), dados.paiId(), atual.grupo(), dados.ativo()));
        if (!conta.ativo() && automatico(id)) {
            throw new IllegalArgumentException("Este tipo é automático em Configurações. Troque lá antes de desativar.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PLANO_CONTA, id);
        repository.atualizar(conta);
        auditoria.registrar(antes);
    }

    @Transactional
    public void excluir(int id) {
        buscar(id);
        if (automatico(id) || repository.emUso(id)) {
            throw new IllegalArgumentException("Esta conta está em uso (lançamentos, contas dentro dela, linhas do DRE "
                    + "ou tipo automático). Desative em vez de excluir.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PLANO_CONTA, id);
        lixeira.guardar(Entidade.PLANO_CONTA, id);
        repository.excluir(id);
        auditoria.registrar(antes);
    }

    public Configuracao buscarConfiguracao() {
        return repository.buscarConfiguracao();
    }

    public List<TipoDaForma> listarTiposDasFormas() {
        return repository.listarTiposDasFormas();
    }

    @Transactional
    public void salvarConfiguracao(Configuracao configuracao, List<TipoDaForma> formas) {
        if (configuracao == null || configuracao.tipos().stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Escolha o tipo de todas as situações.");
        }
        configuracao.tipos().forEach(this::conferirTipo);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_PLANO, 1);
        repository.salvarConfiguracao(configuracao);
        if (formas != null) {
            for (TipoDaForma forma : formas) {
                conferirTipo(forma.planoContaId());
                repository.salvarTipoDaForma(forma.forma(), forma.planoContaId());
            }
        }
        auditoria.registrar(antes);
    }

    public List<Linha> listarLinhas() {
        return repository.listarLinhas();
    }

    @Transactional
    public void salvarLinhas(List<Linha> linhas) {
        if (linhas == null || linhas.size() > 30) {
            throw new IllegalArgumentException("O DRE aceita até 30 linhas calculadas.");
        }
        List<Linha> limpas = new ArrayList<>();
        for (int i = 0; i < linhas.size(); i++) {
            Linha linha = linhas.get(i);
            String nome = TextoUtil.limitar(linha.nome(), 80);
            if (nome == null || linha.termos() == null || linha.termos().isEmpty() || linha.termos().size() > 30) {
                throw new IllegalArgumentException("Cada linha precisa de um nome e de 1 a 30 parcelas.");
            }
            for (Termo termo : linha.termos()) {
                boolean conta = termo.contaId() != null;
                if ((termo.sinal() != 1 && termo.sinal() != -1) || conta == (termo.linha() != null)) {
                    throw new IllegalArgumentException("Parcela inválida na linha " + nome + ".");
                }
                if (conta) {
                    buscar(termo.contaId());
                } else if (termo.linha() < 0 || termo.linha() >= i) {
                    throw new IllegalArgumentException("A linha " + nome + " só pode usar linhas que estão acima dela.");
                }
            }
            limpas.add(new Linha(nome, linha.termos()));
        }
        repository.substituirLinhas(limpas);
    }

    /** O tipo escolhido numa tela: nulo e o automatico; senao, tem de ser um tipo ativo. */
    public void conferirTipo(Integer id) {
        if (id == null) {
            return;
        }
        Conta conta = buscar(id);
        if (conta.grupo() || !conta.ativo()) {
            throw new IllegalArgumentException("Escolha um tipo ativo, e não um grupo: " + conta.codigo() + " "
                    + conta.nome() + ".");
        }
    }

    /** "AAAA-MM" para o dia 1; vazio e nulo. */
    public static LocalDate mes(String competencia) {
        if (competencia == null || competencia.isBlank()) {
            return null;
        }
        try {
            YearMonth mes = YearMonth.parse(competencia.trim());
            if (mes.getYear() < 2000 || mes.getYear() > 2100) {
                throw new IllegalArgumentException("Mês fora do intervalo aceito.");
            }
            return mes.atDay(1);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Informe o mês no formato AAAA-MM.");
        }
    }

    public void classificarVenda(int vendaId, Integer planoContaId) {
        repository.classificarVenda(vendaId, planoContaId);
    }

    public void classificarDevolucao(int devolucaoId, Integer planoContaId) {
        repository.classificarDevolucao(devolucaoId, planoContaId);
    }

    public void classificarContaReceber(int contaId, Integer planoContaId, LocalDate competencia) {
        if (planoContaId != null || competencia != null) {
            repository.classificarContaReceber(contaId, planoContaId, competencia);
        }
    }

    public void classificarContaPagar(int contaId, Integer planoContaId, LocalDate competencia) {
        if (planoContaId != null || competencia != null) {
            repository.classificarContaPagar(contaId, planoContaId, competencia);
        }
    }

    public Classificacao buscarClassificacaoVenda(int id) {
        return repository.buscarClassificacaoVenda(id)
                .orElseThrow(() -> new IllegalArgumentException("Pedido de venda não encontrado."));
    }

    /** Troca o tipo de uma venda ja gravada; nulo volta ao automatico. */
    @Transactional
    public void reclassificarVenda(int id, Integer planoContaId) {
        buscarClassificacaoVenda(id);
        conferirTipo(planoContaId);
        repository.classificarVenda(id, planoContaId);
    }

    public Classificacao buscarClassificacaoContaReceber(int id) {
        return repository.buscarClassificacaoContaReceber(id)
                .orElseThrow(() -> new IllegalArgumentException("Conta não encontrada."));
    }

    public Classificacao buscarClassificacaoContaPagar(int id) {
        return repository.buscarClassificacaoContaPagar(id)
                .orElseThrow(() -> new IllegalArgumentException("Conta não encontrada."));
    }

    @Transactional
    public void reclassificarContaReceber(int id, Classificacao nova) {
        buscarClassificacaoContaReceber(id);
        conferirTipo(nova.planoContaId());
        repository.classificarContaReceber(id, nova.planoContaId(), mes(nova.competencia()));
    }

    @Transactional
    public void reclassificarContaPagar(int id, Classificacao nova) {
        buscarClassificacaoContaPagar(id);
        conferirTipo(nova.planoContaId());
        repository.classificarContaPagar(id, nova.planoContaId(), mes(nova.competencia()));
    }

    private boolean automatico(int id) {
        Configuracao configuracao = repository.buscarConfiguracao();
        return configuracao != null && configuracao.tipos().contains(id);
    }

    private Conta conferir(Conta conta) {
        String nome = TextoUtil.limitar(conta.nome(), 80);
        if (nome == null) {
            throw new IllegalArgumentException("Dê um nome à conta.");
        }
        if (conta.codigo() <= 0 || conta.codigo() > 999999) {
            throw new IllegalArgumentException("O número da conta vai de 1 a 999999.");
        }
        if (repository.listar().stream().anyMatch(outra -> outra.codigo() == conta.codigo() && outra.id() != conta.id())) {
            throw new IllegalArgumentException("Já existe uma conta com o número " + conta.codigo() + ".");
        }
        if (conta.paiId() == null) {
            if (!conta.grupo()) {
                throw new IllegalArgumentException("Todo tipo fica dentro de um grupo.");
            }
        } else {
            // Sobe ate a raiz: o pai tem de ser grupo, e a conta nao pode ir para dentro dela mesma.
            Integer acima = conta.paiId();
            for (int nivel = 0; acima != null; nivel++) {
                Conta pai = buscar(acima);
                if (!pai.grupo()) {
                    throw new IllegalArgumentException("Só grupos têm contas dentro.");
                }
                if (pai.id() == conta.id() || nivel > 5) {
                    throw new IllegalArgumentException("Este grupo não pode ficar dentro dele mesmo nem passar de 6 níveis.");
                }
                acima = pai.paiId();
            }
        }
        return new Conta(conta.id(), conta.codigo(), nome, conta.paiId(), conta.grupo(), conta.ativo());
    }

    private Conta buscar(int id) {
        return repository.buscar(id).orElseThrow(() -> new IllegalArgumentException("Conta do plano não encontrada."));
    }
}
