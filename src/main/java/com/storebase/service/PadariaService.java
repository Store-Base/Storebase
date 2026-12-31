package com.storebase.service;

import com.storebase.model.Padaria.*;
import com.storebase.model.Producao;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.OrcamentoRepository;
import com.storebase.repository.PadariaRepository;
import com.storebase.repository.ProducaoRepository;
import com.storebase.util.Quantidade;
import com.storebase.util.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class PadariaService {
    private final PadariaRepository repo;
    private final ProducaoRepository receitas;
    private final ProducaoService producao;
    private final ProdutoService produtos;
    private final OrcamentoRepository orcamentos;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public PadariaService(PadariaRepository repo,ProducaoRepository receitas,ProducaoService producao,ProdutoService produtos,
                          OrcamentoRepository orcamentos,EmpresaService empresas,AuditoriaService auditoria) {
        this.repo=repo; this.receitas=receitas; this.producao=producao; this.produtos=produtos; this.orcamentos=orcamentos;
        this.empresas=empresas; this.auditoria=auditoria;
    }

    public List<Fornada> fornadas(LocalDate inicio,LocalDate fim) {
        empresas.conferirPadariaProducao(); periodo(inicio,fim); return repo.fornadas(inicio,fim);
    }
    public List<Fornada> validades(LocalDate ate) {
        empresas.conferirPadariaProducao();
        if (ate==null || ate.isAfter(LocalDate.now().plusYears(1))) throw erro("Informe uma data de validade de consulta.");
        return repo.validades(ate);
    }
    public Producao.Simulacao simular(int receita,int lotes) {
        empresas.conferirPadariaProducao();
        return producao.simular(receita,lotes);
    }
    @Transactional
    public Fornada programar(EntradaFornada e) {
        empresas.conferirPadariaProducao();
        if (e==null) throw erro("Informe a fornada.");
        data(e.previstaEm());
        receitas.travarReceita(e.receitaId());
        var receita=receita(e.receitaId());
        produtos.buscarAtivoPorId(receita.produtoId());
        var sim=producao.simular(receita.id(),e.lotes());
        if (sim.quantidadePrevista().signum()<=0) throw erro("A receita não tem rendimento previsto positivo.");
        int id=repo.criarFornada(new EntradaFornada(receita.id(),e.previstaEm(),e.lotes(),
                texto(e.observacao(),500,false,"Observação")),receita.produtoId(),receita.produto(),sim.quantidadePrevista(),UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.FORNADA_PADARIA,id);
        return fornada(id);
    }
    @Transactional
    public Fornada moverFornada(int id,AlterarFornada e) {
        empresas.conferirPadariaProducao();
        repo.travarFornada(id);
        var f=fornada(id);
        if (e==null || e.destino()==null) throw erro("Informe a situação.");
        revisao(f.revisao(),e.revisao());
        boolean pode = f.status()==EstadoFornada.PROGRAMADA && e.destino()==EstadoFornada.EM_PRODUCAO;
        boolean cancelar = (f.status()==EstadoFornada.PROGRAMADA || f.status()==EstadoFornada.EM_PRODUCAO)
                && e.destino()==EstadoFornada.CANCELADA;
        if (!pode && !cancelar) throw erro("Mudança de situação não permitida.");
        if (pode && f.receitaId()==null) throw erro("A receita foi excluída. Cancele e programe outra fornada.");
        var antes=auditoria.fotografar(Entidade.FORNADA_PADARIA,id);
        repo.moverFornada(id,e.destino(),cancelar?texto(e.motivo(),500,true,"Motivo"):null,UsuarioAtual.id());
        auditoria.registrar(antes);
        return fornada(id);
    }
    /** A entrada de produto e a baixa dos ingredientes acontecem uma só vez, na transação do módulo comum. */
    @Transactional
    public Fornada produzir(int id,Produzir e) {
        empresas.conferirPadariaProducao();
        Fornada original=fornada(id);
        if (original.receitaId()==null) throw erro("Receita excluída. Cancele a fornada e programe outra.");
        // Receita antes da fornada: a exclusão da receita também atualiza a FK da fornada.
        receitas.travarReceita(original.receitaId());
        repo.travarFornada(id);
        Fornada f=fornada(id);
        if (e==null || e.rendimentoReal()==null || e.rendimentoReal().signum()<=0 || e.validade()==null
                || e.validade().isBefore(LocalDate.now())) throw erro("Informe o rendimento positivo e a validade declarada, a partir de hoje.");
        revisao(f.revisao(),e.revisao());
        if (f.status()!=EstadoFornada.EM_PRODUCAO) throw erro("Inicie a fornada antes de registrar a produção.");
        var r=receita(f.receitaId());
        if (r.produtoId()!=f.produtoId()) throw erro("A receita mudou de produto. Cancele e programe outra fornada.");
        var quantidade=Quantidade.aceitar(e.rendimentoReal());
        var produto=produtos.buscarAtivoPorId(f.produtoId());
        int casas=produto.getCasasQuantidade()==null?Produto.CASAS_QUANTIDADE_PADRAO:produto.getCasasQuantidade();
        if (quantidade.scale()>casas) throw erro("O rendimento não respeita as casas decimais do produto.");
        // As matérias-primas e o custo seguem a receita atual; não se alteram preço nem custo cadastrado.
        int producaoId=producao.produzir(new Producao.Pedido(r.id(),f.lotes(),quantidade,false,null),UsuarioAtual.id(),false);
        var antes=auditoria.fotografar(Entidade.FORNADA_PADARIA,id);
        repo.produzir(id,producaoId,quantidade,e.validade(),UsuarioAtual.id());
        auditoria.registrar(antes);
        return fornada(id);
    }
    /** Conferência documental: não retira produtos nem declara que são próprios para consumo. */
    @Transactional
    public Fornada conferir(int id,ConferirValidade e) {
        empresas.conferirPadariaProducao();
        repo.travarFornada(id);
        Fornada f=fornada(id);
        if (e==null || f.status()!=EstadoFornada.PRODUZIDA) throw erro("Escolha uma fornada produzida.");
        revisao(f.revisao(),e.revisao());
        var antes=auditoria.fotografar(Entidade.FORNADA_PADARIA,id);
        repo.conferir(id,texto(e.observacao(),500,true,"Conferência"),UsuarioAtual.id());
        auditoria.registrar(antes);
        return fornada(id);
    }

    public List<Encomenda> encomendas(LocalDate inicio,LocalDate fim) {
        empresas.conferirPadaria(); periodo(inicio,fim); return repo.encomendas(inicio,fim);
    }
    @Transactional
    public Encomenda reservar(EntradaEncomenda e) {
        empresas.conferirPadaria();
        if (e==null || e.orcamentoId()<=0) throw erro("Escolha um orçamento.");
        data(e.retiradaEm());
        orcamentos.travar(e.orcamentoId());
        var o=orcamentos.buscarPorId(e.orcamentoId()).orElseThrow(()->erro("Orçamento não encontrado."));
        if (!"aberto".equals(o.getStatus()) || o.isVencido() || o.getItens().isEmpty())
            throw erro("Escolha um orçamento aberto, vigente e com itens.");
        if (repo.encomendaDoOrcamento(e.orcamentoId()).isPresent()) throw erro("Este orçamento já tem uma encomenda.");
        int id=repo.criarEncomenda(new EntradaEncomenda(e.orcamentoId(),e.retiradaEm(),texto(e.descricao(),200,true,"Descrição"),
                texto(e.personalizacao(),1000,false,"Personalização")),UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.ENCOMENDA_PADARIA,id);
        return encomenda(id);
    }
    @Transactional
    public Encomenda remarcar(int id,Remarcar e) {
        empresas.conferirPadaria();
        var encomenda=travarEncomenda(id);
        if (e==null) throw erro("Informe a encomenda.");
        revisao(encomenda.revisao(),e.revisao());
        if (encomenda.status().encerrada()) throw erro("Encomenda encerrada.");
        data(e.retiradaEm());
        var antes=auditoria.fotografar(Entidade.ENCOMENDA_PADARIA,id);
        repo.remarcar(id,e.retiradaEm(),texto(e.descricao(),200,true,"Descrição"),
                texto(e.personalizacao(),1000,false,"Personalização"),UsuarioAtual.id());
        auditoria.registrar(antes);
        return encomenda(id);
    }
    @Transactional
    public Encomenda moverEncomenda(int id,AlterarEncomenda e) {
        empresas.conferirPadaria();
        var c=travarEncomenda(id);
        if (e==null || e.destino()==null) throw erro("Informe a situação.");
        revisao(c.revisao(),e.revisao());
        if (c.status().encerrada()) throw erro("Encomenda encerrada.");
        boolean cancelar=e.destino()==EstadoEncomenda.CANCELADA;
        if (!cancelar && !c.status().avanca(e.destino())) throw erro("Mudança de situação não permitida.");
        if (cancelar && c.vendaId()!=null && !c.vendaCancelada())
            throw erro("Há uma venda válida vinculada. Resolva o cancelamento da venda antes de cancelar a encomenda.");
        if (!cancelar) {
            if ("perdido".equals(c.statusOrcamento()) || c.vendaCancelada())
                throw erro("Orçamento perdido ou venda cancelada. Regularize o vínculo antes de avançar.");
            if (e.destino()==EstadoEncomenda.CONFIRMADA && !"convertido".equals(c.statusOrcamento())
                    && c.venceEm().isBefore(LocalDate.now())) throw erro("Renove a validade do orçamento antes de confirmar.");
            if (e.destino()==EstadoEncomenda.ENTREGUE && (!"convertido".equals(c.statusOrcamento()) || c.vendaId()==null))
                throw erro("Converta o orçamento em venda antes de registrar a entrega.");
        }
        var antes=auditoria.fotografar(Entidade.ENCOMENDA_PADARIA,id);
        repo.moverEncomenda(id,e.destino(),cancelar?texto(e.motivo(),500,true,"Motivo"):null,UsuarioAtual.id());
        auditoria.registrar(antes);
        return encomenda(id);
    }
    private Encomenda travarEncomenda(int id) {
        // Serializa com a conversão e exclusão do orçamento. A encomenda não cria outra venda.
        orcamentos.travar(encomenda(id).orcamentoId());
        repo.travarEncomenda(id);
        return encomenda(id);
    }
    private Encomenda encomenda(int id) { return repo.encomenda(id).orElseThrow(()->erro("Encomenda não encontrada.")); }
    private Fornada fornada(int id) { return repo.fornada(id).orElseThrow(()->erro("Fornada não encontrada.")); }
    private Producao.Receita receita(int id) { return receitas.buscar(id).orElseThrow(()->erro("Receita não encontrada.")); }
    private static void periodo(LocalDate inicio,LocalDate fim) {
        if (inicio==null || fim==null || inicio.isAfter(fim) || inicio.plusYears(1).isBefore(fim)) throw erro("Informe um período de até um ano.");
    }
    private static void data(LocalDateTime valor) {
        if (valor==null || valor.isBefore(LocalDate.now().atStartOfDay())) throw erro("Informe uma data e hora a partir de hoje.");
    }
    private static void revisao(int atual,int enviada) { if (atual!=enviada) throw erro("Registro alterado. Atualize a tela."); }
    private static String texto(String valor,int max,boolean obrigatorio,String campo) {
        String s=valor==null?"":valor.trim();
        if (s.length()>max || (obrigatorio&&s.isEmpty())) throw erro(campo+": informe "+(obrigatorio?"de 1 a ":"até ")+max+" caracteres.");
        return s.isEmpty()?null:s;
    }
    private static IllegalArgumentException erro(String msg) { return new IllegalArgumentException(msg); }
}
