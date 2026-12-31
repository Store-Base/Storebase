package com.storebase.service;

import com.storebase.model.Salao.*;
import com.storebase.model.OrdemServico;
import com.storebase.model.Servico;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.SalaoRepository;
import com.storebase.util.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

@Service
public class SalaoService {
    private final SalaoRepository repo;
    private final EmpresaService empresas;
    private final OrdemServicoService ordens;
    private final ServicoService servicos;
    private final ClienteService clientes;
    private final AuditoriaService auditoria;

    public SalaoService(SalaoRepository repo,EmpresaService empresas,OrdemServicoService ordens,
                        ServicoService servicos,ClienteService clientes,AuditoriaService auditoria) {
        this.repo=repo; this.empresas=empresas; this.ordens=ordens; this.servicos=servicos; this.clientes=clientes; this.auditoria=auditoria;
    }
    public Opcoes opcoes() {
        empresas.conferirSalao();
        return new Opcoes(ordens.listarTecnicos(),servicos.listar(),repo.clientes());
    }
    public Periodo agenda(LocalDate inicio,LocalDate fim) {
        empresas.conferirSalao(); periodo(inicio,fim);
        return new Periodo(registros(repo.listar(inicio,fim,null)),repo.bloqueios(inicio,fim));
    }
    public List<Registro> historico(LocalDate inicio,LocalDate fim,Integer clienteId) {
        empresas.conferirSalao(); periodo(inicio,fim);
        return registros(repo.listar(inicio,fim,clienteId));
    }
    public List<Registro> retornos(LocalDate ate) {
        empresas.conferirSalao();
        if (ate==null || ate.isAfter(LocalDate.now().plusYears(1))) throw erro("Informe uma data de consulta de até um ano.");
        return registros(repo.retornos(ate));
    }

    @Transactional
    public Registro agendar(Entrada e) {
        empresas.conferirSalao(); repo.travarAgenda();
        if (e==null || e.servicos()==null || e.servicos().isEmpty() || e.servicos().size()>20) throw erro("Escolha de 1 a 20 serviços.");
        clientes.buscarPorId(e.clienteId()); profissional(e.profissionalId());
        List<Servico> tabela=servicos.listar();
        List<Item> itens=new ArrayList<>(); var ids=new HashSet<Integer>();
        for (Escolha escolha:e.servicos()) {
            if (escolha==null || !ids.add(escolha.servicoId()) || escolha.minutos()<5 || escolha.minutos()>720)
                throw erro("Informe serviços diferentes, com duração de 5 a 720 minutos.");
            Servico s=tabela.stream().filter(i->i.id()==escolha.servicoId()).findFirst().orElseThrow(()->erro("Serviço não encontrado ou inativo."));
            itens.add(new Item(s.id(),s.nome(),s.preco(),escolha.minutos(),s.codigo(),s.aliquotaIss()));
        }
        int minutos=itens.stream().mapToInt(Item::minutos).sum();
        if (minutos>720) throw erro("Um atendimento pode durar até 12 horas.");
        LocalDateTime fim=horario(e.inicio(),minutos);
        disponivel(e.profissionalId(),e.inicio(),fim,0);
        int id=repo.inserir(new Entrada(e.clienteId(),e.profissionalId(),e.inicio(),e.servicos(),texto(e.observacao(),500,false)),fim,UsuarioAtual.id());
        itens.forEach(i->repo.inserirItem(id,i));
        auditoria.registrarCadastro(Entidade.AGENDAMENTO_SALAO,id);
        return registro(buscar(id));
    }
    @Transactional
    public Registro remarcar(int id,Remarcar e) {
        empresas.conferirSalao(); repo.travarAgenda();
        Agendamento a=buscar(id);
        if (e==null) throw erro("Informe o novo horário.");
        revisao(a,e.revisao());
        if (!a.status().antesDoAtendimento()) throw erro("Só é possível remarcar antes do atendimento.");
        profissional(e.profissionalId());
        int minutos=repo.itens(id).stream().mapToInt(Item::minutos).sum();
        LocalDateTime fim=horario(e.inicio(),minutos);
        disponivel(e.profissionalId(),e.inicio(),fim,id);
        var antes=auditoria.fotografar(Entidade.AGENDAMENTO_SALAO,id);
        repo.remarcar(id,new Remarcar(e.revisao(),e.profissionalId(),e.inicio(),texto(e.observacao(),500,false)),fim,UsuarioAtual.id());
        auditoria.registrar(antes);
        return registro(buscar(id));
    }
    @Transactional
    public Registro mover(int id,Alterar e) {
        empresas.conferirSalao(); repo.travarAgenda();
        Agendamento a=buscar(id);
        if (e==null || e.destino()==null) throw erro("Informe a situação.");
        revisao(a,e.revisao());
        if (!a.status().antesDoAtendimento()) throw erro("O atendimento iniciado é controlado pela ordem de serviço.");
        boolean cancelar=e.destino()==Estado.CANCELADO;
        boolean falta=e.destino()==Estado.FALTOU && (a.status()==Estado.MARCADO || a.status()==Estado.CONFIRMADO)
                && !a.inicio().isAfter(LocalDateTime.now());
        boolean avancar=(a.status()==Estado.MARCADO && e.destino()==Estado.CONFIRMADO)
                || ((a.status()==Estado.MARCADO || a.status()==Estado.CONFIRMADO) && e.destino()==Estado.CHEGOU)
                || (a.status()==Estado.CHEGOU && e.destino()==Estado.INICIADO);
        if (!cancelar && !falta && !avancar) throw erro("Mudança de situação não permitida.");
        var antes=auditoria.fotografar(Entidade.AGENDAMENTO_SALAO,id);
        Integer ordem=null;
        if (e.destino()==Estado.INICIADO) {
            profissional(a.profissionalId());
            if (repo.emAtendimento(a.profissionalId())) throw erro("Este profissional tem outro atendimento em andamento.");
            var itens=repo.itens(id).stream().map(i->new OrdemServico.ItemServico(i.servicoId(),i.nome(),1,i.preco(),i.codigo(),i.aliquotaIss())).toList();
            ordem=ordens.abrir(new OrdemServico.Entrada(a.clienteId(),"Atendimento de beleza #"+id,
                    "Serviços agendados no salão",null,a.observacao(),a.profissionalId(),a.inicio().toLocalDate(),null,
                    List.of(),null,null,null,null,null,null,itens,null,null),UsuarioAtual.id());
            ordens.mudarStatus(ordem,OrdemServico.Status.EM_ANDAMENTO,UsuarioAtual.id());
        }
        repo.mover(id,e.destino(),cancelar||falta?texto(e.motivo(),500,true):null,ordem,UsuarioAtual.id());
        auditoria.registrar(antes);
        return registro(buscar(id));
    }
    @Transactional
    public Registro retorno(int id,Retorno e) {
        empresas.conferirSalao(); repo.travarAgenda();
        Agendamento a=buscar(id);
        if (e==null) throw erro("Informe o retorno.");
        revisao(a,e.revisao());
        if (a.status()!=Estado.CONCLUIDO) throw erro("Registre o retorno após a entrega da ordem.");
        if (e.resolvido() && (e.data()==null || !e.data().equals(a.retorno()))) throw erro("Escolha primeiro a data do retorno.");
        if (!e.resolvido() && e.data()!=null && !e.data().equals(a.retorno()) &&
                (e.data().isBefore(LocalDate.now()) || e.data().isAfter(LocalDate.now().plusYears(1)))) throw erro("Escolha uma data de retorno entre hoje e um ano.");
        var antes=auditoria.fotografar(Entidade.AGENDAMENTO_SALAO,id);
        repo.retorno(id,e,UsuarioAtual.id()); auditoria.registrar(antes);
        return registro(buscar(id));
    }
    @Transactional
    public Bloqueio bloquear(EntradaBloqueio e) {
        empresas.conferirSalao(); repo.travarAgenda();
        if (e==null || e.inicio()==null || e.fim()==null || !e.fim().isAfter(e.inicio())
                || !e.inicio().toLocalDate().equals(e.fim().toLocalDate())) throw erro("Informe um intervalo válido no mesmo dia.");
        horario(e.inicio(),1);
        profissional(e.profissionalId()); disponivel(e.profissionalId(),e.inicio(),e.fim(),0);
        int id=repo.bloquear(new EntradaBloqueio(e.profissionalId(),e.inicio(),e.fim(),texto(e.motivo(),200,true)),UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.BLOQUEIO_SALAO,id);
        return repo.bloqueio(id).orElseThrow();
    }
    @Transactional
    public void liberar(int id) {
        empresas.conferirSalao(); repo.travarAgenda();
        var b=repo.bloqueio(id).orElseThrow(()->erro("Bloqueio não encontrado."));
        if (!b.ativo()) throw erro("Bloqueio já removido.");
        var antes=auditoria.fotografar(Entidade.BLOQUEIO_SALAO,id);
        repo.liberar(id,UsuarioAtual.id()); auditoria.registrar(antes);
    }

    private void disponivel(int profissional,LocalDateTime inicio,LocalDateTime fim,int exceto) {
        if (repo.conflitoSalao(profissional,inicio,fim,exceto)||repo.conflitoTecnico(profissional,inicio,fim))
            throw erro("O profissional já tem um horário ocupado ou bloqueado neste intervalo.");
    }
    private void profissional(int id) {
        if (ordens.listarTecnicos().stream().noneMatch(p->p.id()==id)) throw erro("Selecione um profissional ativo desta empresa.");
    }
    private static LocalDateTime horario(LocalDateTime inicio,int minutos) {
        if (inicio==null || inicio.isBefore(LocalDate.now().atStartOfDay()) || inicio.isAfter(LocalDate.now().plusYears(1).atTime(23,59))
                || inicio.getSecond()!=0 || inicio.getNano()!=0) throw erro("Informe dia e horário, entre hoje e um ano, com precisão de minutos.");
        LocalDateTime fim=inicio.plusMinutes(minutos);
        if (!fim.toLocalDate().equals(inicio.toLocalDate())) throw erro("O atendimento deve terminar no mesmo dia.");
        return fim;
    }
    private static void periodo(LocalDate inicio,LocalDate fim) {
        if (inicio==null || fim==null || inicio.isAfter(fim) || inicio.plusYears(1).isBefore(fim)) throw erro("Informe um período de até um ano.");
    }
    private static String texto(String valor,int max,boolean necessario) {
        String s=valor==null?"":valor.trim();
        if (s.length()>max || (necessario&&s.isEmpty())) throw erro("Informe "+(necessario?"de 1 a ":"até ")+max+" caracteres.");
        return s.isEmpty()?null:s;
    }
    private Agendamento buscar(int id) { return repo.buscar(id).orElseThrow(()->erro("Agendamento não encontrado.")); }
    private Registro registro(Agendamento a) { return new Registro(a,repo.itens(a.id())); }
    private List<Registro> registros(List<Agendamento> a) { return a.stream().map(this::registro).toList(); }
    private static void revisao(Agendamento a,int rev) { if (a.revisao()!=rev) throw erro("Registro alterado. Atualize a tela."); }
    private static IllegalArgumentException erro(String msg) { return new IllegalArgumentException(msg); }
}
