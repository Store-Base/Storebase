package com.storebase.service;

import com.storebase.model.*;
import com.storebase.model.Restaurante.*;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.RestauranteRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.UsuarioAtual;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class RestauranteService {
    private final RestauranteRepository repo;
    private final ProdutoRepository produtos;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;
    private final VendaService vendas;
    private final TributosVendaService tributos;
    private final FormaPagamentoService formas;
    public RestauranteService(RestauranteRepository repo,ProdutoRepository produtos,EmpresaService empresas,
                              AuditoriaService auditoria,VendaService vendas,TributosVendaService tributos,
                              FormaPagamentoService formas) {
        this.repo=repo; this.produtos=produtos; this.empresas=empresas; this.auditoria=auditoria;
        this.vendas=vendas; this.tributos=tributos; this.formas=formas;
    }
    public List<Mesa> mesas() { empresas.conferirRestaurante(); return repo.mesas(); }
    public List<ProdutoDisponivel> produtos() {
        empresas.conferirRestaurante();
        return produtos.listarTodos().stream().filter(Produto::isAtivo)
            .map(p -> new ProdutoDisponivel(p.getId(),p.getNome(),p.getCodigo(),p.getPrecoVigente(),p.getQuantidadeEstoque())).toList();
    }
    public List<Cardapio> cardapio() {
        empresas.conferirRestaurante();
        return repo.cardapio().stream().map(c -> cardapio(c,produto(c.produtoId()))).toList();
    }
    private Cardapio cardapio(RestauranteRepository.Configuracao c,Produto p) {
        return new Cardapio(p.getId(),p.getNome(),p.getCodigo(),c.categoria(),c.setor(),c.ativo(),p.isAtivo(),p.getPrecoVigente(),p.getQuantidadeEstoque());
    }
    @Transactional
    public Mesa salvarMesa(Integer id,EntradaMesa e) {
        empresas.conferirRestaurante();
        if (e==null || e.lugares()<1 || e.lugares()>100) throw erro("Informe de 1 a 100 lugares.");
        e=new EntradaMesa(texto(e.nome(),60,true,"Nome da mesa"),e.lugares(),e.ativo(),e.revisao());
        if (repo.nomeUsado(e.nome(),id==null?0:id)) throw erro("Já existe uma mesa com este nome.");
        try {
            if (id==null) {
                id=repo.criarMesa(e);
                auditoria.registrarCadastro(Entidade.MESA_RESTAURANTE,id);
            } else {
                repo.travarMesa(id);
                Mesa m=mesa(id);
                revisao(m.revisao(),e.revisao());
                if (m.comandaId()!=null && (!e.ativo() || !m.nome().equals(e.nome())))
                    throw erro("Encerre a comanda antes de desativar ou renomear a mesa.");
                var antes=auditoria.fotografar(Entidade.MESA_RESTAURANTE,id);
                repo.atualizarMesa(id,e);
                auditoria.registrar(antes);
            }
        } catch (DuplicateKeyException ex) { throw erro("Já existe uma mesa com este nome."); }
        return mesa(id);
    }
    @Transactional
    public Cardapio salvarCardapio(int id,EntradaCardapio e) {
        empresas.conferirRestaurante();
        if (e==null || e.setor()==null) throw erro("Informe o setor de preparo.");
        Produto p=produto(id);
        if (e.ativo() && !p.isAtivo()) throw erro("O produto está inativo.");
        var antes=auditoria.fotografar(Entidade.CARDAPIO_RESTAURANTE,id);
        boolean existe=repo.configuracao(id).isPresent();
        repo.salvarCardapio(id,new EntradaCardapio(texto(e.categoria(),60,true,"Categoria"),e.setor(),e.ativo()));
        if (existe) auditoria.registrar(antes); else auditoria.registrarCadastro(Entidade.CARDAPIO_RESTAURANTE,id);
        return cardapio(repo.configuracao(id).orElseThrow(),p);
    }
    public List<Comanda> comandas(LocalDate inicio,LocalDate fim) {
        empresas.conferirRestaurante();
        if (inicio==null || fim==null || inicio.isAfter(fim) || inicio.plusYears(1).isBefore(fim))
            throw erro("Informe um período de até um ano.");
        return repo.comandas(inicio,fim);
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Detalhe detalhe(int id) { empresas.conferirRestaurante(); return detalheInterno(id); }
    private Detalhe detalheInterno(int id) { return new Detalhe(comanda(id),repo.itens(id)); }
    @Transactional
    public Detalhe abrir(Abertura e) {
        empresas.conferirRestaurante();
        if (e==null || e.tipo()==null || ((e.tipo()==Tipo.MESA)!=(e.mesaId()!=null))) throw erro("Escolha o tipo e a mesa, quando necessário.");
        String local = e.tipo()==Tipo.BALCAO ? "Balcão" : "Retirada";
        if (e.tipo()==Tipo.MESA) {
            repo.travarMesa(e.mesaId());
            Mesa m=mesa(e.mesaId());
            if (!m.ativo() || m.comandaId()!=null) throw erro("Mesa indisponível.");
            local=m.nome();
        }
        int id=repo.abrir(new Abertura(e.tipo(),e.mesaId(),texto(e.identificacao(),100,false,"Identificação")),local,UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.COMANDA_RESTAURANTE,id);
        return detalheInterno(id);
    }
    @Transactional
    public Detalhe adicionar(int id,EntradaItem e) {
        empresas.conferirRestaurante();
        if (e==null || e.quantidade()<1 || e.quantidade()>999) throw erro("Informe de 1 a 999 unidades.");
        Comanda c=travarAberta(id);
        revisao(c.revisao(),e.revisao());
        var config=repo.configuracao(e.produtoId()).filter(RestauranteRepository.Configuracao::ativo)
            .orElseThrow(() -> erro("Produto fora do cardápio."));
        Produto p=produto(e.produtoId());
        if (!p.isAtivo()) throw erro("Produto inativo.");
        // Uma comanda mantém o primeiro preço combinado de cada produto, inclusive em novos pedidos.
        BigDecimal preco=repo.itens(id).stream().filter(i -> i.produtoId()==p.getId()).findFirst()
            .map(Item::preco).orElse(p.getPrecoVigente());
        int item=repo.adicionar(id,new EntradaItem(p.getId(),e.quantidade(),texto(e.observacao(),500,false,"Observação"),e.revisao()),
            p.getNome(),config.setor(),preco,UsuarioAtual.id());
        repo.revisar(id);
        auditoria.registrarCadastro(Entidade.ITEM_RESTAURANTE,item);
        return detalheInterno(id);
    }
    public List<Fila> fila() { empresas.conferirRestaurante(); return repo.fila(); }
    @Transactional
    public void preparar(int id,Mudanca e) { mudar(id,e,true); }
    @Transactional
    public void mudarItem(int id,Mudanca e) { mudar(id,e,false); }
    private void mudar(int id,Mudanca e,boolean cozinha) {
        empresas.conferirRestaurante();
        if (e==null || e.anterior()==null || e.destino()==null) throw erro("Informe a situação do item.");
        int comanda=item(id).comandaId();
        travarAberta(comanda);
        Item i=item(id);
        if (i.status()!=e.anterior()) throw erro("O item mudou. Atualize a tela.");
        boolean cancelar=e.destino()==Preparo.CANCELADO;
        if (cozinha && (cancelar || e.destino()==Preparo.ENTREGUE)) throw erro("A entrega e o cancelamento são registrados no atendimento.");
        if (cancelar ? (i.status()==Preparo.ENTREGUE || i.status()==Preparo.CANCELADO) : !i.status().avancar(e.destino()))
            throw erro("Mudança de situação não permitida.");
        var antes=auditoria.fotografar(Entidade.ITEM_RESTAURANTE,id);
        repo.mudar(id,e.destino(),cancelar?texto(e.motivo(),500,true,"Motivo"):null,UsuarioAtual.id());
        repo.revisar(comanda);
        auditoria.registrar(antes);
    }
    @Transactional
    public Detalhe cancelar(int id,Cancelamento e) {
        empresas.conferirRestaurante();
        Comanda c=travarAberta(id);
        if (e==null) throw erro("Informe o motivo.");
        revisao(c.revisao(),e.revisao());
        if (repo.itens(id).stream().anyMatch(i -> i.status()!=Preparo.CANCELADO))
            throw erro("Cancele os itens não entregues antes de cancelar a comanda.");
        var antes=auditoria.fotografar(Entidade.COMANDA_RESTAURANTE,id);
        repo.encerrar(id,Situacao.CANCELADA,null,null,texto(e.motivo(),500,true,"Motivo"),UsuarioAtual.id());
        auditoria.registrar(antes);
        return detalheInterno(id);
    }
    public List<FormaPagamento> pagamentos() {
        empresas.conferirRestaurante();
        return formas.listar().stream().filter(f -> Boolean.TRUE.equals(f.ativo()) && !Boolean.TRUE.equals(f.aPrazo())).toList();
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Conferencia conferir(int id) {
        empresas.conferirRestaurante();
        Comanda c=comanda(id);
        if (c.status()!=Situacao.ABERTA) throw erro("Comanda já encerrada.");
        Venda v=montarVenda(c,repo.itens(id));
        tributos.calcular(v,false);
        BigDecimal impostos=Dinheiro.somar(v.getItens(),ItemVenda::getImpostosSomados);
        return new Conferencia(c.revisao(),c.subtotal(),impostos,Dinheiro.arredondar(c.subtotal().add(impostos)));
    }
    @Transactional
    public Detalhe fechar(int id,Restaurante.Fechamento e) {
        empresas.conferirRestaurante();
        if (e==null || e.impostos()==null || e.formaPagamento()==null) throw erro("Confira o total e a forma de pagamento.");
        Comanda c=travarAberta(id);
        revisao(c.revisao(),e.revisao());
        Venda v=montarVenda(c,repo.itens(id));
        if (pagamentos().stream().noneMatch(f -> f.codigo().equals(e.formaPagamento())))
            throw erro("Escolha uma forma de pagamento ativa à vista.");
        v.setFormaPagamento(e.formaPagamento());
        v.setValorRecebido(e.valorRecebido());
        // A venda e o encerramento compartilham a transação. A trava evita dupla cobrança.
        vendas.registrarVendaDeComanda(v,e.impostos());
        var antes=auditoria.fotografar(Entidade.COMANDA_RESTAURANTE,id);
        repo.encerrar(id,Situacao.FECHADA,v.getId(),v.getValorTotal(),null,UsuarioAtual.id());
        auditoria.registrar(antes);
        return detalheInterno(id);
    }
    private Venda montarVenda(Comanda c,List<Item> itens) {
        var ativos=itens.stream().filter(i -> i.status()!=Preparo.CANCELADO).toList();
        if (ativos.isEmpty() || ativos.stream().anyMatch(i -> i.status()!=Preparo.ENTREGUE))
            throw erro("Entregue todos os itens válidos antes de fechar a comanda.");
        Map<Integer,ItemVenda> agrupados=new TreeMap<>();
        for (Item i:ativos) {
            ItemVenda existente=agrupados.get(i.produtoId());
            if (existente==null) {
                Produto p=new Produto();
                p.setId(i.produtoId());
                p.setPrecoVenda(i.preco());
                agrupados.put(i.produtoId(),new ItemVenda(p,BigDecimal.valueOf(i.quantidade())));
            } else {
                existente.setQuantidade(existente.getQuantidade().add(BigDecimal.valueOf(i.quantidade())));
                existente.calcularSubtotal();
            }
        }
        Funcionario f=new Funcionario(); f.setId(UsuarioAtual.id());
        Venda v=new Venda(null,f);
        v.setItens(new ArrayList<>(agrupados.values()));
        v.calcularTotal();
        v.setObservacoes("Comanda restaurante #"+c.id()+" - "+c.local());
        return v;
    }
    private Mesa mesa(int id) { return repo.mesa(id).orElseThrow(() -> erro("Mesa não encontrada.")); }
    private Produto produto(int id) { return produtos.buscarPorId(id).orElseThrow(() -> erro("Produto não encontrado.")); }
    private Comanda comanda(int id) { return repo.comanda(id).orElseThrow(() -> erro("Comanda não encontrada.")); }
    private Item item(int id) { return repo.item(id).orElseThrow(() -> erro("Item não encontrado.")); }
    private Comanda travarAberta(int id) {
        repo.travarComanda(id);
        Comanda c=comanda(id);
        if (c.status()!=Situacao.ABERTA) throw erro("Comanda já encerrada.");
        return c;
    }
    private static void revisao(int atual,int enviada) { if (atual!=enviada) throw erro("Registro alterado. Atualize a tela."); }
    private static String texto(String valor,int max,boolean obrigatorio,String campo) {
        String s=valor==null?"":valor.trim();
        if (s.length()>max || (obrigatorio && s.isEmpty())) throw erro(campo+": informe "+(obrigatorio?"de 1 a ":"até ")+max+" caracteres.");
        return s.isEmpty()?null:s;
    }
    private static IllegalArgumentException erro(String msg) { return new IllegalArgumentException(msg); }
}
