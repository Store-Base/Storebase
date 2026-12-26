package com.storebase.service;

import com.storebase.model.Atendimento;
import com.storebase.model.Atendimento.Alerta;
import com.storebase.model.Atendimento.Contagem;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.SituacaoEstoque;
import com.storebase.repository.AtendimentoRepository;
import com.storebase.security.Tela;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;

/** Alertas, busca geral e notas da ajuda. Cada um so ve o que as telas dele permitem. */
@Service
public class AtendimentoService {

    private static final int MINIMO_BUSCA = 2;
    private static final int MAXIMO_BUSCA = 60;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private RelacionamentoService relacionamentoService;

    @Autowired
    private DespesaFixaService despesaFixaService;

    @Autowired
    private AtendimentoRepository repository;

    @Autowired
    private ProdutoService produtoService;

    public Atendimento.Configuracao configuracao() {
        return repository.buscarConfiguracao().orElse(Atendimento.Configuracao.PADRAO);
    }

    @Transactional
    public void salvarConfiguracao(Atendimento.Configuracao c) {
        int diasContas = dias(c.diasContas());
        int diasOrcamentos = dias(c.diasOrcamentos());
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_ATENDIMENTO, 1);
        Atendimento.Configuracao atual = configuracao();
        repository.salvarConfiguracao(new Atendimento.Configuracao(c.alertaReceber(), c.alertaPagar(),
                c.alertaEstoque(), c.alertaOrcamentos(), c.alertaOrdens(), diasContas, diasOrcamentos,
                mensagem(c.mensagemOrcamento()), mensagem(c.mensagemVenda()), mensagem(c.mensagemOrdem()),
                mensagem(c.mensagemCobranca(), atual.mensagemCobranca()),
                mensagem(c.mensagemPedido(), atual.mensagemPedido())));
        auditoria.registrar(antes);
    }

    private static int dias(Integer dias) {
        if (dias == null || dias < 0 || dias > 90) {
            throw new IllegalArgumentException("A antecedência vai de 0 a 90 dias.");
        }
        return dias;
    }

    /** As mensagens que vieram depois ficam como estao quando quem grava nao as manda. */
    private static String mensagem(String texto, String atual) {
        return mensagem(texto == null ? atual : texto);
    }

    private static String mensagem(String texto) {
        String limpo = TextoUtil.limitar(texto, 1000);
        if (limpo == null) {
            throw new IllegalArgumentException("Escreva o texto de todas as mensagens.");
        }
        return limpo;
    }

    public List<Alerta> alertas(Set<Tela> telas) {
        Atendimento.Configuracao c = configuracao();
        LocalDate hoje = LocalDate.now();
        List<Alerta> alertas = new ArrayList<>();
        if (c.alertaReceber() && telas.contains(Tela.CONTAS_RECEBER)) {
            contas(alertas, "RECEBER", "a receber", "/receber", c.diasContas(), repository::contasReceber);
        }
        if (c.alertaPagar() && telas.contains(Tela.CONTAS_PAGAR)) {
            despesaFixaService.lancarPendentes();
            contas(alertas, "PAGAR", "a pagar", "/pagar", c.diasContas(), repository::contasPagar);
        }
        if (c.alertaEstoque() && (telas.contains(Tela.ESTOQUE) || telas.contains(Tela.PRODUTOS))) {
            estoque(alertas, telas.contains(Tela.ESTOQUE) ? "/estoque" : "/produtos");
        }
        if (c.alertaOrcamentos() && telas.contains(Tela.ORCAMENTOS)) {
            Contagem vencendo = repository.orcamentosVencendo(hoje, hoje.plusDays(c.diasOrcamentos()));
            adicionar(alertas, "ORCAMENTOS", false, plural(vencendo.quantidade(), "orçamento", "orçamentos")
                    + " " + prazo(c.diasOrcamentos()), vencendo.quantidade(), vencendo, "/orcamentos");
        }
        if (c.alertaOrdens() && telas.contains(Tela.ORDENS_SERVICO)) {
            int atrasadas = repository.ordensAtrasadas(hoje);
            adicionar(alertas, "ORDENS_ATRASADAS", true, plural(atrasadas, "ordem de serviço atrasada",
                    "ordens de serviço atrasadas"), atrasadas, null, "/ordens-servico");
            int prontas = repository.ordensProntas();
            adicionar(alertas, "ORDENS_PRONTAS", false, plural(prontas, "ordem de serviço pronta para entregar",
                    "ordens de serviço prontas para entregar"), prontas, null, "/ordens-servico");
        }
        if (telas.contains(Tela.RELACIONAMENTO)) {
            relacionamento(alertas);
        }
        return alertas;
    }

    private void relacionamento(List<Alerta> alertas) {
        var c = relacionamentoService.configuracao();
        if (c.alertaAniversario()) {
            int quantos = relacionamentoService.aniversariantes(c.diasAniversario()).size();
            adicionar(alertas, "ANIVERSARIOS", false, plural(quantos, "aniversário de cliente",
                    "aniversários de clientes") + (c.diasAniversario() == 0 ? " hoje"
                    : " em até " + plural(c.diasAniversario(), "dia", "dias")), quantos, null,
                    "/clientes/relacionamento");
        }
        if (c.alertaSumidos()) {
            int quantos = relacionamentoService.sumidos().size();
            adicionar(alertas, "SUMIDOS", false, plural(quantos, "cliente sumido", "clientes sumidos")
                    + " há " + c.diasSumido() + " dias ou mais", quantos, null,
                    "/clientes/relacionamento?aba=sumidos");
        }
    }

    private static void contas(List<Alerta> alertas, String codigo, String nome, String caminho, int dias,
                               BiFunction<LocalDate, LocalDate, Contagem> contar) {
        LocalDate hoje = LocalDate.now();
        Contagem vencidas = contar.apply(null, hoje.minusDays(1));
        adicionar(alertas, codigo + "_VENCIDAS", true, plural(vencidas.quantidade(), "conta " + nome + " vencida",
                "contas " + nome + " vencidas"), vencidas.quantidade(), vencidas, caminho);
        Contagem vencendo = contar.apply(hoje, hoje.plusDays(dias));
        adicionar(alertas, codigo + "_VENCENDO", false, plural(vencendo.quantidade(), "conta " + nome,
                "contas " + nome) + " " + prazo(dias), vencendo.quantidade(), vencendo, caminho);
    }

    /** O estoque e o da loja em que se esta trabalhando. */
    private void estoque(List<Alerta> alertas, String caminho) {
        List<Produto> baixos = produtoService.listarEstoqueBaixo(null);
        int criticos = (int) baixos.stream()
                .filter(produto -> produto.getSituacaoEstoque() == SituacaoEstoque.CRITICO).count();
        adicionar(alertas, "ESTOQUE_CRITICO", true, plural(criticos, "produto com estoque crítico",
                "produtos com estoque crítico"), criticos, null, caminho);
        int outros = baixos.size() - criticos;
        adicionar(alertas, "ESTOQUE_BAIXO", false, plural(outros, "produto com estoque baixo",
                "produtos com estoque baixo"), outros, null, caminho);
    }

    private static void adicionar(List<Alerta> alertas, String codigo, boolean urgente, String titulo, int quantidade,
                                  Contagem contagem, String caminho) {
        if (quantidade > 0) {
            alertas.add(new Alerta(codigo, urgente, titulo, quantidade,
                    contagem == null ? null : contagem.valor(), caminho));
        }
    }

    private static String plural(int quantidade, String um, String varios) {
        return quantidade + " " + (quantidade == 1 ? um : varios);
    }

    private static String prazo(int dias) {
        return dias == 0 ? "vencendo hoje" : "vencendo em até " + plural(dias, "dia", "dias");
    }

    public List<Atendimento.Achado> buscar(String termo, Set<Tela> telas) {
        if (termo == null || termo.length() > MAXIMO_BUSCA) {
            return List.of();
        }
        // Um numero so e um codigo, mesmo com um digito.
        if (termo.trim().length() < MINIMO_BUSCA && !termo.trim().matches("\\d")) {
            return List.of();
        }
        List<Atendimento.Achado> achados = new ArrayList<>();
        if (telas.contains(Tela.PRODUTOS)) {
            achados.addAll(repository.produtos(termo));
        }
        if (telas.contains(Tela.CLIENTES)) {
            achados.addAll(repository.clientes(termo));
        }
        if (telas.contains(Tela.FORNECEDORES)) {
            achados.addAll(repository.fornecedores(termo));
        }
        if (telas.contains(Tela.VENDAS)) {
            achados.addAll(repository.vendas(termo));
        }
        if (telas.contains(Tela.ORCAMENTOS)) {
            achados.addAll(repository.orcamentos(termo));
        }
        if (telas.contains(Tela.ORDENS_SERVICO)) {
            achados.addAll(repository.ordens(termo));
        }
        return achados;
    }

    public List<Atendimento.Nota> notas() {
        return repository.listarNotas();
    }

    public void salvarNota(Atendimento.Nota nota) {
        if (nota.tela() == null || !nota.tela().matches("/[a-z/\\-]{1,59}")) {
            throw new IllegalArgumentException("Tela inválida.");
        }
        repository.salvarNota(nota.tela(), TextoUtil.limitar(nota.texto(), 2000));
    }
}
