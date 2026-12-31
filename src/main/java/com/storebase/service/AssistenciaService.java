package com.storebase.service;

import com.storebase.model.Assistencia.*;
import com.storebase.model.OrdemServico;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AssistenciaRepository;
import com.storebase.repository.ItemClienteRepository;
import com.storebase.repository.OrdemServicoRepository;
import com.storebase.util.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class AssistenciaService {
    private final AssistenciaRepository repo;
    private final ItemClienteRepository itens;
    private final OrdemServicoRepository ordemRepo;
    private final OrdemServicoService ordens;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public AssistenciaService(AssistenciaRepository repo, ItemClienteRepository itens, OrdemServicoRepository ordemRepo,
                             OrdemServicoService ordens, EmpresaService empresas, AuditoriaService auditoria) {
        this.repo=repo; this.itens=itens; this.ordemRepo=ordemRepo; this.ordens=ordens;
        this.empresas=empresas; this.auditoria=auditoria;
    }
    public List<Equipamento> equipamentos() { empresas.conferirAssistencia(); return repo.equipamentos(); }
    public List<OrdemServico.Tecnico> tecnicos() { empresas.conferirAssistencia(); return ordens.listarTecnicos(); }
    public List<Garantia> garantias(int item) {
        empresas.conferirAssistencia();
        var e = equipamento(item);
        return repo.garantias(item,e.clienteId(),LocalDate.now());
    }
    public List<Atendimento> historico(int item) {
        empresas.conferirAssistencia();
        // Lista de equipamentos é ativa; históricos de itens inativos continuam no painel de ordens encerradas.
        equipamento(item);
        return repo.historico(item);
    }
    public Atendimento detalhe(int ordem) { empresas.conferirAssistencia(); return atendimento(ordem); }
    public List<Teste> testes(int ordem) { empresas.conferirAssistencia(); atendimento(ordem); return repo.testes(ordem); }

    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public Painel painel(LocalDate inicio, LocalDate fim) {
        empresas.conferirAssistencia();
        if (inicio == null || fim == null || inicio.isAfter(fim)) throw erro("Confira o período do histórico.");
        var hoje = LocalDate.now();
        var lista = repo.painel(inicio,fim);
        return new Painel(lista, lista.stream().filter(a -> !a.status().encerrada()).count(),
                lista.stream().filter(a -> a.status() == OrdemServico.Status.PRONTA).count(),
                lista.stream().filter(a -> !a.status().encerrada() && a.previsao()!=null && a.previsao().isBefore(hoje)).count(),
                lista.stream().filter(a -> !a.status().encerrada() && (a.ultimoResultado()==null || !a.ultimoResultado().libera())).count(),
                lista.stream().filter(a -> !a.status().encerrada() && a.ordemGarantiaId()!=null).count());
    }

    @Transactional
    public Atendimento receber(Entrada entrada) {
        empresas.conferirAssistencia();
        var e = validar(entrada,LocalDate.now());
        // O cadastro comum é o mesmo da OS. A trava serializa recepções e alterações concorrentes de titular.
        itens.travar(e.itemId());
        var item = equipamento(e.itemId());
        if (repo.ocupado(item.id())) throw erro("Este item já possui uma ordem de serviço em aberto.");
        Garantia garantia = null;
        if (e.ordemGarantiaId()!=null) {
            garantia=repo.garantias(item.id(),item.clienteId(),LocalDate.now()).stream()
                    .filter(g -> g.ordemId()==e.ordemGarantiaId()).findFirst()
                    .orElseThrow(() -> erro("Escolha uma ordem entregue do mesmo equipamento com garantia vigente."));
        }
        int usuario=UsuarioAtual.id();
        int ordem=ordens.abrir(new OrdemServico.Entrada(item.clienteId(),item.descricao(),e.defeito(),null,null,
                e.tecnicoId(),e.previsao(),BigDecimal.ZERO,List.of(),null,item.identificacao(),e.acessorios(),
                e.prioridade(),null,null,List.of(),null,item.id()),usuario);
        repo.receber(ordem,item,e,garantia,usuario);
        auditoria.registrarCadastro(Entidade.ENTRADA_ASSISTENCIA,ordem);
        return atendimento(ordem);
    }

    /** A mesma trava da OS impede que um teste seja lançado depois de uma entrega concorrente. */
    @Transactional
    public Atendimento testar(int ordem, EntradaTeste e) {
        empresas.conferirAssistencia();
        ordemRepo.travar(ordem);
        var a=atendimento(ordem);
        if (a.status().encerrada()) throw erro("A ordem já foi encerrada.");
        if (e==null || e.resultado()==null || e.resultado()==Resultado.INVALIDADO) throw erro("Informe o resultado do teste.");
        String detalhe=texto(e.detalhe(),1000,true,"Resultado e evidência do teste");
        int usuario=UsuarioAtual.id();
        int id=repo.registrarTeste(ordem,e.resultado(),detalhe,usuario);
        auditoria.registrarCadastro(Entidade.TESTE_ASSISTENCIA,id);
        ordemRepo.anotar(ordem,usuario,"Teste da assistência: "+e.resultado().name());
        if (e.resultado()==Resultado.REPROVADO && a.status()==OrdemServico.Status.PRONTA) {
            ordens.mudarStatus(ordem,OrdemServico.Status.EM_ANDAMENTO,usuario);
        }
        return atendimento(ordem);
    }

    static Entrada validar(Entrada e, LocalDate hoje) {
        if (e==null || e.itemId()==null || e.itemId()<=0) throw erro("Escolha o equipamento do cliente.");
        if (e.carcaca()==null || e.tela()==null || e.energia()==null || e.conectores()==null)
            throw erro("Preencha a conferência de entrada, inclusive os itens não verificados ou não aplicáveis.");
        String vistoria=texto(e.vistoria(),1000,false,"Observações da vistoria");
        if (List.of(e.carcaca(),e.tela(),e.energia(),e.conectores()).contains(Conferencia.ATENCAO) && vistoria==null)
            throw erro("Descreva as condições que precisam de atenção.");
        if (e.previsao()!=null && e.previsao().isBefore(hoje)) throw erro("A previsão não pode estar no passado.");
        return new Entrada(e.itemId(),texto(e.defeito(),1000,true,"Queixa do cliente"),e.carcaca(),e.tela(),e.energia(),
                e.conectores(),texto(e.acessorios(),500,false,"Acessórios entregues"),vistoria,e.tecnicoId(),e.previsao(),
                e.prioridade()==null?OrdemServico.Prioridade.NORMAL:e.prioridade(),e.ordemGarantiaId());
    }
    static String texto(String valor,int limite,boolean obrigatorio,String nome) {
        String s=valor==null?"":valor.strip();
        if (s.length()>limite || (obrigatorio && s.isEmpty())) throw erro(nome+" inválido.");
        return s.isEmpty()?null:s;
    }
    private Equipamento equipamento(int id) { return repo.equipamento(id).orElseThrow(() -> erro("Equipamento ou cliente ativo não encontrado.")); }
    private Atendimento atendimento(int ordem) { return repo.atendimento(ordem).orElseThrow(() -> erro("Atendimento de assistência não encontrado.")); }
    private static IllegalArgumentException erro(String mensagem) { return new IllegalArgumentException(mensagem); }
}
