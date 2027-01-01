package com.storebase.service;

import com.storebase.model.Construcao.*;
import com.storebase.model.Cliente;
import com.storebase.model.ItemOrcamento;
import com.storebase.model.Orcamento;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ConstrucaoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.DocumentoUtil;
import com.storebase.util.Quantidade;
import com.storebase.util.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ConstrucaoService {
    private static final BigDecimal MAX_MEDIDA=new BigDecimal("9999999");
    private static final BigDecimal MAX_VALOR=new BigDecimal("99999999.99");
    private final ConstrucaoRepository repo;
    private final ProdutoService produtos;
    private final ClienteService clientes;
    private final OrcamentoService orcamentos;
    private final FormaPagamentoService pagamentos;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public ConstrucaoService(ConstrucaoRepository repo,ProdutoService produtos,ClienteService clientes,
                             OrcamentoService orcamentos,FormaPagamentoService pagamentos,EmpresaService empresas,AuditoriaService auditoria) {
        this.repo=repo;this.produtos=produtos;this.clientes=clientes;this.orcamentos=orcamentos;this.pagamentos=pagamentos;
        this.empresas=empresas;this.auditoria=auditoria;
    }

    public List<ProdutoOpcao> materiais() {empresas.conferirConstrucao();return opcoesProdutos(false);}
    private List<ProdutoOpcao> opcoesProdutos(boolean configurados) {
        var mapa=repo.materiais().stream().collect(Collectors.toMap(Material::produtoId,Function.identity()));
        return produtos.listarTodos().stream().filter(p->p.isAtivo()&&!p.isKit()).map(p->opcao(p,mapa.get(p.getId())))
                .filter(p->!configurados||p.material()!=null&&p.material().ativo()).toList();
    }
    private static ProdutoOpcao opcao(Produto p,Material m) {
        return new ProdutoOpcao(p.getId(),p.getNome(),p.getCodigo(),p.getQuantidadeEstoque(),p.getPrecoVigente(),casas(p),m);
    }
    @Transactional
    public ProdutoOpcao configurar(int id,EntradaMaterial e) {
        empresas.conferirConstrucao();repo.travar();
        Produto p=produto(id);
        if(e==null||e.unidade()==null)throw erro("Informe a unidade de medida.");
        var dados=new EntradaMaterial(e.unidade(),medida(e.rendimento(),"Rendimento"),e.ativo(),e.revisao());
        var atual=repo.material(id);
        if(atual.isEmpty()){
            revisar(0,e.revisao());
            repo.inserirMaterial(id,dados,UsuarioAtual.id());
            auditoria.registrarCadastro(Entidade.MATERIAL_CONSTRUCAO,id);
        } else {
            revisar(atual.get().revisao(),e.revisao());
            var foto=auditoria.fotografar(Entidade.MATERIAL_CONSTRUCAO,id);
            repo.editarMaterial(id,dados,UsuarioAtual.id());auditoria.registrar(foto);
        }
        return opcao(p,material(id));
    }
    public Opcoes opcoes() {
        empresas.conferirConstrucao();
        return new Opcoes(clientes.listarTodos().stream().filter(Cliente::isAtivo).map(c->new ClienteOpcao(c.getId(),c.getNome())).toList(),
                opcoesProdutos(true),pagamentos.listar().stream().filter(f->Boolean.TRUE.equals(f.ativo()))
                .map(f->new PagamentoOpcao(f.codigo(),f.nome())).toList());
    }
    public List<Obra> obras() {empresas.conferirConstrucao();return repo.obras();}
    public Detalhe detalhe(int id) {empresas.conferirConstrucao();return new Detalhe(obra(id),repo.itens(id));}
    public Calculo simular(EntradaItem e) {empresas.conferirConstrucao();return calcular(e);}
    private Calculo calcular(EntradaItem e) {
        if(e==null)throw erro("Informe o material e a medida.");
        Produto p=produto(e.produtoId());
        Material m=material(e.produtoId());
        if(!m.ativo())throw erro("O rendimento deste material está inativo.");
        BigDecimal base=medida(e.medida(),"Medida");
        if(e.repeticoes()<1||e.repeticoes()>100)throw erro("Informe de 1 a 100 repetições.");
        BigDecimal sobra=e.sobraPercentual()==null?BigDecimal.ZERO:e.sobraPercentual();
        if(sobra.scale()>30||sobra.signum()<0||sobra.compareTo(BigDecimal.valueOf(100))>0)
            throw erro("Informe sobra de 0 a 100% com até duas casas decimais.");
        sobra=sobra.stripTrailingZeros();
        if(sobra.scale()>2)throw erro("Informe sobra de 0 a 100% com até duas casas decimais.");
        BigDecimal total=base.multiply(BigDecimal.valueOf(e.repeticoes())).multiply(BigDecimal.ONE.add(sobra.movePointLeft(2)));
        BigDecimal qtd=Quantidade.aceitar(total.divide(m.rendimento(),casas(p),RoundingMode.CEILING));
        BigDecimal preco=Dinheiro.arredondar(p.getPrecoVigente());
        BigDecimal subtotal=Dinheiro.vezes(preco,qtd);
        limiteValor(subtotal);
        return new Calculo(p.getId(),p.getNome(),texto(e.ambiente(),120,false),m.unidade(),m.rendimento(),base,e.repeticoes(),
                sobra,total,qtd,preco,subtotal,p.getQuantidadeEstoque(),p.getQuantidadeEstoque().compareTo(qtd)>=0);
    }
    @Transactional
    public Detalhe criar(EntradaObra e) {
        empresas.conferirConstrucao();repo.travar();
        var dados=validarObra(e);
        var calculos=calculos(dados.itens());
        int id=repo.inserirObra(dados,UsuarioAtual.id());
        gravarItens(id,calculos);
        auditoria.registrarCadastro(Entidade.OBRA_CONSTRUCAO,id);return detalhe(id);
    }
    @Transactional
    public Detalhe editar(int id,EntradaObra e) {
        empresas.conferirConstrucao();repo.travar();
        Obra o=obra(id);aberta(o);
        var dados=validarObra(e);revisar(o.revisao(),dados.revisao());
        var calculos=calculos(dados.itens());
        var antes=auditoria.fotografar(Entidade.OBRA_CONSTRUCAO,id);
        repo.editarObra(id,dados,UsuarioAtual.id());
        repo.removerItens(id);gravarItens(id,calculos);
        auditoria.registrar(antes);return detalhe(id);
    }
    private void gravarItens(int id,List<Calculo> calculos) {
        for(var c:calculos)repo.inserirItem(id,c);
    }
    @Transactional
    public Detalhe gerar(int id,Gerar e) {
        empresas.conferirConstrucao();repo.travar();Obra o=obra(id);aberta(o);
        if(e==null||e.validadeDias()<1||e.validadeDias()>365)throw erro("Informe validade entre 1 e 365 dias.");
        revisar(o.revisao(),e.revisao());
        String forma=texto(e.formaPagamento(),50,true);pagamentos.validar(forma,1);
        Cliente cliente=cliente(o.clienteId());
        // O orçamento comum também omite documento legado inválido (documento é opcional).
        String documento=DocumentoUtil.valido(cliente.getCpf())?cliente.getCpf():null;
        Orcamento orc=new Orcamento(cliente.getId(),UsuarioAtual.id(),cliente.getNome(),documento);
        orc.setValidadeDias(e.validadeDias());orc.setFormaPagamento(forma);orc.setParcelas(1);
        List<ItemOrcamento> itens=new ArrayList<>();
        BigDecimal total=BigDecimal.ZERO;
        for(Item i:repo.itens(id)) {
            Produto p=produto(i.produtoId());
            // A medida e quantidade acordadas são históricas. O preço é o vigente ao gerar.
            BigDecimal qtd=Quantidade.aceitar(i.quantidade());
            if(qtd.stripTrailingZeros().scale()>casas(p))throw erro("A unidade de venda de "+p.getNome()+" mudou. Edite a estimativa.");
            BigDecimal preco=Dinheiro.arredondar(p.getPrecoVigente());
            total=total.add(Dinheiro.vezes(preco,qtd));
            itens.add(new ItemOrcamento(0,p,qtd,preco));
        }
        limiteValor(total);
        if(itens.isEmpty())throw erro("Inclua materiais na estimativa.");
        orc.setItens(itens);
        // A criação do orçamento comum calcula impostos e condições, sem venda ou baixa de estoque.
        orcamentos.criar(orc);
        var antes=auditoria.fotografar(Entidade.OBRA_CONSTRUCAO,id);
        repo.orcar(id,orc.getId(),UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.ORCAMENTO,orc.getId());
        auditoria.registrar(antes);return detalhe(id);
    }
    @Transactional
    public Detalhe cancelar(int id,Cancelar e) {
        empresas.conferirConstrucao();repo.travar();Obra o=obra(id);aberta(o);
        if(e==null)throw erro("Informe o motivo.");
        revisar(o.revisao(),e.revisao());
        var antes=auditoria.fotografar(Entidade.OBRA_CONSTRUCAO,id);
        repo.cancelar(id,texto(e.motivo(),300,true),UsuarioAtual.id());auditoria.registrar(antes);return detalhe(id);
    }
    private EntradaObra validarObra(EntradaObra e) {
        if(e==null)throw erro("Informe a estimativa.");
        cliente(e.clienteId());
        return new EntradaObra(e.clienteId(),texto(e.nome(),120,true),texto(e.endereco(),300,false),
                texto(e.observacao(),500,false),e.itens(),e.revisao());
    }
    private List<Calculo> calculos(List<EntradaItem> itens) {
        if(itens==null||itens.isEmpty()||itens.size()>100)throw erro("Inclua de 1 a 100 materiais.");
        var ids=new HashSet<Integer>();var r=new ArrayList<Calculo>();
        for(var i:itens){
            if(i==null||!ids.add(i.produtoId()))throw erro("Use uma linha por produto, somando as medidas dos ambientes.");
            r.add(calcular(i));
        }
        limiteValor(r.stream().map(Calculo::subtotal).reduce(BigDecimal.ZERO,BigDecimal::add));
        return r;
    }
    private static int casas(Produto p){return p.getCasasQuantidade()==null?0:p.getCasasQuantidade();}
    private Produto produto(int id){Produto p=produtos.buscarAtivoPorId(id);if(p.isKit())throw erro("Escolha um produto que não seja kit.");return p;}
    private Cliente cliente(int id){Cliente c=clientes.buscarPorId(id);if(!c.isAtivo())throw erro("Escolha um cliente ativo.");return c;}
    private Material material(int id){return repo.material(id).orElseThrow(()->erro("Configure o rendimento deste produto."));}
    private Obra obra(int id){return repo.obra(id).orElseThrow(()->erro("Estimativa não encontrada."));}
    private static void aberta(Obra o){if(o.status()!=Estado.ESTIMATIVA)throw erro("Estimativa já orçada ou cancelada.");}
    private static void revisar(int atual,int enviado){if(atual!=enviado)throw erro("Registro alterado. Atualize a tela.");}
    private static BigDecimal medida(BigDecimal n,String campo) {
        if(n==null||n.scale()>30||n.signum()<=0||n.compareTo(MAX_MEDIDA)>0)
            throw erro(campo+" deve ser maior que zero e até 9.999.999.");
        return Quantidade.aceitar(n);
    }
    private static void limiteValor(BigDecimal valor){if(valor.signum()<0||valor.compareTo(MAX_VALOR)>0)throw erro("Valor da estimativa fora do limite.");}
    private static String texto(String v,int max,boolean obrigatorio){String s=v==null?"":v.trim();if(s.length()>max||obrigatorio&&s.isEmpty())throw erro("Informe "+(obrigatorio?"de 1 a ":"até ")+max+" caracteres.");return s.isEmpty()?null:s;}
    private static IllegalArgumentException erro(String msg){return new IllegalArgumentException(msg);}
}
