package com.storebase.service;

import com.storebase.model.Grafica.*;
import com.storebase.model.Orcamento;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.GraficaRepository;
import com.storebase.repository.OrcamentoRepository;
import com.storebase.util.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class GraficaService {
    private final GraficaRepository repo;
    private final OrcamentoRepository orcamentos;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;
    public GraficaService(GraficaRepository repo,OrcamentoRepository orcamentos,EmpresaService empresas,AuditoriaService auditoria){
        this.repo=repo;this.orcamentos=orcamentos;this.empresas=empresas;this.auditoria=auditoria;
    }
    public List<Pedido> pedidos(){empresas.conferirGrafica();return repo.pedidos();}
    public List<Opcao> opcoes(){empresas.conferirGrafica();return repo.opcoes();}
    public List<Fila> fila(){empresas.conferirGrafica();return repo.fila();}
    public Detalhe detalhe(int id){
        empresas.conferirGrafica();Pedido p=pedido(id);List<Arte> artes=repo.artes(id);
        boolean compativel=!artes.isEmpty()&&artes.get(0).status()==EstadoArte.APROVADA
                && p.status()!=Estado.AGUARDANDO_ARTE && artes.get(0).assinaturaOrcamento().equals(assinatura(orcamento(p.orcamentoId())));
        return new Detalhe(p,artes,compativel);
    }
    @Transactional
    public Detalhe criar(Entrada e){
        empresas.conferirGrafica();repo.travar();Entrada dados=validar(e);
        orcamentos.travar(dados.orcamentoId());Orcamento o=orcamento(dados.orcamentoId());
        if(!aberto(o)||o.getClienteId()<=0||o.getItens().isEmpty())throw erro("Escolha um orçamento aberto, vigente, com cliente e itens.");
        if(repo.vinculado(o.getId()))throw erro("Este orçamento já possui pedido gráfico.");
        int id=repo.criar(dados,UsuarioAtual.id());auditoria.registrarCadastro(Entidade.PEDIDO_GRAFICA,id);return detalhe(id);
    }
    @Transactional
    public Detalhe editar(int id,Entrada e){
        if(e==null)throw erro("Informe as especificações.");
        Pedido p=travar(id,e.revisao());preProducao(p);
        Entrada dados=validar(e);
        if(p.orcamentoId()!=dados.orcamentoId())throw erro("O orçamento vinculado não pode ser trocado.");
        var foto=auditoria.fotografar(Entidade.PEDIDO_GRAFICA,id);
        substituirPendente(id);repo.editar(id,dados,UsuarioAtual.id());auditoria.registrar(foto);return detalhe(id);
    }
    @Transactional
    public Detalhe reagendar(int id,Prazo e){
        if(e==null)throw erro("Informe o prazo.");
        Pedido p=travar(id,e.revisao());naoTerminal(p);validarPrazo(e.prazo());
        var foto=auditoria.fotografar(Entidade.PEDIDO_GRAFICA,id);
        repo.prazo(id,e,UsuarioAtual.id());auditoria.registrar(foto);return detalhe(id);
    }
    @Transactional
    public Detalhe submeter(int id,NovaArte e){
        if(e==null)throw erro("Informe a referência da arte.");
        Pedido p=travar(id,e.revisao());preProducao(p);Orcamento o=orcamento(p.orcamentoId());comercialValido(p,o);
        var dados=new NovaArte(texto(e.referencia(),300,true),texto(e.observacao(),500,false),e.revisao());
        var foto=auditoria.fotografar(Entidade.PEDIDO_GRAFICA,id);
        List<Arte> artes=repo.artes(id);int numero=artes.isEmpty()?1:artes.get(0).numero()+1;
        substituirPendente(id);
        int arte=repo.novaArte(id,numero,dados,assinatura(o),UsuarioAtual.id());
        repo.estado(id,Estado.ARTE_EM_APROVACAO,null,null,UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.ARTE_GRAFICA,arte);auditoria.registrar(foto);return detalhe(id);
    }
    @Transactional
    public Detalhe decidir(int id,int arteId,Decisao e){
        if(e==null||(e.decisao()!=EstadoArte.APROVADA&&e.decisao()!=EstadoArte.REPROVADA))throw erro("Informe aprovação ou reprovação.");
        Pedido p=travar(id,e.revisao());preProducao(p);Arte a=ultima(id);
        if(p.status()!=Estado.ARTE_EM_APROVACAO||a.id()!=arteId||a.status()!=EstadoArte.PENDENTE)throw erro("Apenas a última arte pendente pode ser decidida.");
        if(e.decisao()==EstadoArte.APROVADA){
            Orcamento o=orcamento(p.orcamentoId());comercialValido(p,o);
            if(!a.assinaturaOrcamento().equals(assinatura(o)))throw erro("O cliente ou itens do orçamento mudaram. Envie uma nova versão da arte.");
        }
        Decisao dados=new Decisao(e.decisao(),texto(e.aprovador(),120,e.decisao()==EstadoArte.APROVADA),
                texto(e.motivo(),300,e.decisao()==EstadoArte.REPROVADA),e.revisao());
        var foto=auditoria.fotografar(Entidade.PEDIDO_GRAFICA,id);var arteFoto=auditoria.fotografar(Entidade.ARTE_GRAFICA,arteId);
        repo.decidir(arteId,dados,UsuarioAtual.id());repo.estado(id,e.decisao()==EstadoArte.APROVADA?Estado.ARTE_APROVADA:Estado.AGUARDANDO_ARTE,null,null,UsuarioAtual.id());
        auditoria.registrar(arteFoto);auditoria.registrar(foto);return detalhe(id);
    }
    @Transactional
    public Fila produzir(int id,Producao e){
        if(e==null||e.destino()==null)throw erro("Informe a etapa.");
        Pedido p=travar(id,e.revisao());
        String conferencia=null;
        if(e.destino()==Estado.EM_PRODUCAO&&p.status()==Estado.ARTE_APROVADA){
            Orcamento o=orcamento(p.orcamentoId());comercialValido(p,o);
            Arte a=ultima(id);
            if(a.status()!=EstadoArte.APROVADA||!a.assinaturaOrcamento().equals(assinatura(o)))throw erro("A arte precisa de nova aprovação antes da produção.");
        }else if(e.destino()==Estado.PRONTA&&p.status()==Estado.EM_PRODUCAO){
            conferencia=texto(e.conferencia(),500,true);
        }else throw erro("Transição de produção inválida.");
        var foto=auditoria.fotografar(Entidade.PEDIDO_GRAFICA,id);
        repo.estado(id,e.destino(),conferencia,null,UsuarioAtual.id());auditoria.registrar(foto);return repo.fila(id);
    }
    @Transactional
    public Detalhe entregar(int id,Acao e){
        if(e==null)throw erro("Informe o pedido.");
        Pedido p=travar(id,e.revisao());
        if(p.status()!=Estado.PRONTA)throw erro("Conclua a conferência da produção antes da entrega.");
        if(!vendaValida(p))throw erro("Converta o orçamento em uma venda válida antes da entrega.");
        var foto=auditoria.fotografar(Entidade.PEDIDO_GRAFICA,id);
        repo.estado(id,Estado.ENTREGUE,null,null,UsuarioAtual.id());auditoria.registrar(foto);return detalhe(id);
    }
    @Transactional
    public Detalhe cancelar(int id,Acao e){
        if(e==null)throw erro("Informe o motivo.");
        Pedido p=travar(id,e.revisao());naoTerminal(p);
        if(vendaValida(p))throw erro("Cancele a venda vinculada pelo procedimento comum antes de cancelar o pedido gráfico.");
        String motivo=texto(e.motivo(),300,true);
        var foto=auditoria.fotografar(Entidade.PEDIDO_GRAFICA,id);
        substituirPendente(id);repo.estado(id,Estado.CANCELADA,null,motivo,UsuarioAtual.id());auditoria.registrar(foto);return detalhe(id);
    }
    private void substituirPendente(int id){
        var pendente=repo.artes(id).stream().filter(a->a.status()==EstadoArte.PENDENTE).findFirst();
        if(pendente.isPresent()){
            var foto=auditoria.fotografar(Entidade.ARTE_GRAFICA,pendente.get().id());
            repo.substituir(id,UsuarioAtual.id());auditoria.registrar(foto);
        }
    }
    private Pedido travar(int id,int revisao){
        empresas.conferirGrafica();repo.travar();Pedido p=pedido(id);orcamentos.travar(p.orcamentoId());p=pedido(id);
        if(p.revisao()!=revisao)throw erro("O pedido foi alterado. Atualize antes de continuar.");return p;
    }
    private Pedido pedido(int id){return repo.pedido(id).orElseThrow(()->erro("Pedido gráfico não encontrado."));}
    private Orcamento orcamento(int id){return orcamentos.buscarPorId(id).orElseThrow(()->erro("Orçamento não encontrado."));}
    private Arte ultima(int id){return repo.artes(id).stream().findFirst().orElseThrow(()->erro("Nenhuma arte registrada."));}
    private static boolean aberto(Orcamento o){return "aberto".equals(o.getStatus())&&!o.isVencido();}
    private static boolean vendaValida(Pedido p){return "convertido".equals(p.statusOrcamento())&&p.vendaId()!=null&&!p.vendaCancelada();}
    private static void comercialValido(Pedido p,Orcamento o){
        if(o.getClienteId()<=0||o.getItens().isEmpty()||(!aberto(o)&&!vendaValida(p)))
            throw erro("O orçamento deve estar aberto e vigente ou convertido em venda válida, com cliente e itens.");
    }
    private static void naoTerminal(Pedido p){if(p.status()==Estado.ENTREGUE||p.status()==Estado.CANCELADA)throw erro("Pedido finalizado não pode ser alterado.");}
    private static void preProducao(Pedido p){
        naoTerminal(p);if(p.status()==Estado.EM_PRODUCAO||p.status()==Estado.PRONTA)throw erro("As especificações e a arte ficam bloqueadas depois de iniciar a produção.");
    }
    private static Entrada validar(Entrada e){
        if(e==null||e.tipo()==null||e.cores()==null||e.faces()==null)throw erro("Informe tipo, cores e faces.");
        if(e.tiragem()<1||e.tiragem()>1000000)throw erro("Informe tiragem de 1 a 1.000.000.");
        validarPrazo(e.prazo());
        return new Entrada(e.orcamentoId(),texto(e.titulo(),120,true),e.tipo(),texto(e.material(),120,true),
                texto(e.formato(),80,true),texto(e.acabamento(),120,false),e.cores(),e.faces(),e.tiragem(),e.prazo(),
                texto(e.observacao(),500,false),e.revisao());
    }
    private static void validarPrazo(LocalDateTime prazo){if(prazo==null||!prazo.isAfter(LocalDateTime.now()))throw erro("Informe um prazo futuro.");}
    private static String texto(String valor,int maximo,boolean obrigatorio){
        String v=valor==null?null:valor.trim();if(v==null||v.isBlank()){if(obrigatorio)throw erro("Preencha os campos obrigatórios.");return null;}
        if(v.length()>maximo)throw erro("Texto acima do limite de "+maximo+" caracteres.");return v;
    }
    static String assinatura(Orcamento o){
        String itens=o.getItens().stream().map(i->i.getProduto().getId()+":"+i.getQuantidade().stripTrailingZeros().toPlainString())
                .sorted().collect(Collectors.joining(";"));
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((o.getClienteId()+"|"+itens).getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
    }
    private static IllegalArgumentException erro(String msg){return new IllegalArgumentException(msg);}
}
