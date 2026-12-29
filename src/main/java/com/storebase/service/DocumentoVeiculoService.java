package com.storebase.service;

import com.storebase.model.DocumentoVeiculo;
import com.storebase.model.DocumentoVeiculo.*;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Veiculo;
import com.storebase.repository.DocumentoVeiculoRepository;
import com.storebase.repository.VeiculoRepository;
import com.storebase.util.UsuarioAtual;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

@Service
public class DocumentoVeiculoService {
    private final DocumentoVeiculoRepository repository;
    private final VeiculoRepository veiculos;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public DocumentoVeiculoService(DocumentoVeiculoRepository repository, VeiculoRepository veiculos,
                                  EmpresaService empresas, AuditoriaService auditoria) {
        this.repository = repository;
        this.veiculos = veiculos;
        this.empresas = empresas;
        this.auditoria = auditoria;
    }

    public List<VeiculoOpcao> opcoes() {
        empresas.conferirFrota();
        return repository.veiculos();
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Painel painel(Integer veiculo, int dias, boolean historico) {
        empresas.conferirFrota();
        if (dias < 1 || dias > 365) throw new IllegalArgumentException("Informe um prazo entre 1 e 365 dias.");
        if (veiculo != null && repository.veiculos().stream().noneMatch(v -> v.id() == veiculo))
            throw new IllegalArgumentException("Veículo não encontrado.");
        return resumir(repository.listar(veiculo, historico), LocalDate.now(), dias);
    }

    @Transactional
    public DocumentoVeiculo cadastrar(Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada, LocalDate.now());
        conferirVeiculoAtivo(e.veiculoId());
        return inserir(e, null);
    }

    @Transactional
    public DocumentoVeiculo atualizar(int id, Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada, LocalDate.now());
        DocumentoVeiculo atual = travarAtual(id, e.revisao());
        if (atual.veiculoId() != e.veiculoId()) throw new IllegalArgumentException("Não é possível alterar o veículo do documento.");
        var antes = auditoria.fotografar(Entidade.DOCUMENTO_VEICULO, id);
        try {
            repository.atualizar(id, e);
        } catch (DuplicateKeyException ex) { throw duplicado(ex); }
        auditoria.registrar(antes);
        return buscar(id, false);
    }

    @Transactional
    public DocumentoVeiculo renovar(int id, Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada, LocalDate.now());
        DocumentoVeiculo atual = travarAtual(id, e.revisao());
        if (atual.veiculoId() != e.veiculoId() || atual.tipo() != e.tipo() || !atual.nome().equals(e.nome()))
            throw new IllegalArgumentException("A renovação deve manter o veículo e o documento.");
        if (e.situacao() == Situacao.NAO_APLICAVEL || e.vencimento() == null
                || (atual.vencimento() != null && !e.vencimento().isAfter(atual.vencimento())))
            throw new IllegalArgumentException("Informe um novo vencimento posterior ao anterior.");
        conferirVeiculoAtivo(e.veiculoId());
        arquivar(atual, "Renovação");
        return inserir(e, atual.id());
    }

    @Transactional
    public DocumentoVeiculo arquivar(int id, Arquivamento a) {
        empresas.conferirFrota();
        DocumentoVeiculo atual = travarAtual(id, a == null ? null : a.revisao());
        arquivar(atual, texto(a.motivo(), 250, "Motivo", true));
        return buscar(id, false);
    }

    private void arquivar(DocumentoVeiculo atual, String motivo) {
        repository.arquivar(atual.id(), motivo, UsuarioAtual.id());
        auditoria.registrarAcontecimento(Entidade.DOCUMENTO_VEICULO, atual.id(), atual.nome(), Acao.INATIVACAO,
                List.of(new Alteracao("motivo_arquivamento", null, motivo)));
    }

    private DocumentoVeiculo inserir(Entrada e, Integer renovadoDe) {
        int id;
        try {
            id = repository.inserir(e, UsuarioAtual.id(), renovadoDe);
        } catch (DuplicateKeyException ex) { throw duplicado(ex); }
        auditoria.registrarCadastro(Entidade.DOCUMENTO_VEICULO, id);
        return buscar(id, false);
    }

    private static IllegalArgumentException duplicado(DuplicateKeyException ex) {
        return new IllegalArgumentException("Já existe um documento atual desse tipo e nome para o veículo.", ex);
    }

    private void conferirVeiculoAtivo(int id) {
        Veiculo v = veiculos.travar(id).orElseThrow(() -> new IllegalArgumentException("Veículo não encontrado."));
        if (v.situacao() == Veiculo.Situacao.INATIVO) throw new IllegalArgumentException("Veículo inativo.");
    }

    private DocumentoVeiculo travarAtual(int id, Integer revisao) {
        var atual = buscar(id, true);
        if (atual.arquivadoEm() != null || !Objects.equals(atual.revisao(), revisao))
            throw new IllegalArgumentException("Documento arquivado ou alterado. Atualize a lista.");
        return atual;
    }

    private DocumentoVeiculo buscar(int id, boolean travar) {
        return repository.buscar(id, travar).orElseThrow(() -> new IllegalArgumentException("Documento não encontrado."));
    }

    static Entrada validar(Entrada e, LocalDate hoje) {
        if (e == null || e.veiculoId() == null || e.veiculoId() <= 0 || e.tipo() == null
                || e.situacao() == null || e.pagamento() == null)
            throw new IllegalArgumentException("Informe veículo, tipo, situação e pagamento.");
        String nome = e.tipo() == Tipo.OUTRO ? texto(e.nome(), 100, "Nome", true) : e.tipo().nome();
        String ref = texto(e.referencia(), 100, "Referência", false);
        String link = texto(e.link(), 1000, "Link do documento", false);
        if (e.emissao() != null && (e.emissao().isAfter(hoje) || (e.vencimento() != null && e.vencimento().isBefore(e.emissao()))))
            throw new IllegalArgumentException("Confira as datas de emissão e vencimento.");
        if (e.situacao() == Situacao.NAO_APLICAVEL && (e.emissao() != null || e.vencimento() != null
                || ref != null || link != null || e.pagamento() != Pagamento.NAO_APLICAVEL))
            throw new IllegalArgumentException("Um documento não aplicável não deve ter datas, referência, link ou pagamento.");
        if (link != null) {
            try {
                URI uri = URI.create(link);
                if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getRawUserInfo() != null)
                    throw new IllegalArgumentException();
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Informe um link HTTPS válido, sem credenciais.");
            }
        }
        return new Entrada(e.veiculoId(), e.tipo(), nome, e.situacao(), e.pagamento(), ref, e.emissao(), e.vencimento(),
                link, texto(e.observacoes(), 500, "Observações", false), e.revisao());
    }

    private static String texto(String valor, int limite, String nome, boolean obrigatorio) {
        String s = valor == null ? "" : valor.strip();
        if (s.length() > limite || (obrigatorio && s.isEmpty())) throw new IllegalArgumentException("Confira o campo " + nome + ".");
        return s.isEmpty() ? null : s;
    }

    static Item item(DocumentoVeiculo d, LocalDate hoje, int dias) {
        if (d.arquivadoEm() != null) return new Item(d, Prazo.ARQUIVADO, null);
        if (d.situacao() == Situacao.NAO_APLICAVEL) return new Item(d, Prazo.NAO_APLICAVEL, null);
        if (d.vencimento() == null) return new Item(d, Prazo.SEM_DATA, null);
        long restantes = ChronoUnit.DAYS.between(hoje, d.vencimento());
        Prazo p = restantes < 0 ? Prazo.VENCIDO : restantes == 0 ? Prazo.VENCE_HOJE
                : restantes <= dias ? Prazo.A_VENCER : Prazo.EM_DIA;
        return new Item(d, p, restantes);
    }

    static Painel resumir(List<DocumentoVeiculo> registros, LocalDate hoje, int dias) {
        List<Item> itens = registros.stream().map(d -> item(d, hoje, dias)).toList();
        List<Item> atuais = itens.stream().filter(i -> i.prazo() != Prazo.ARQUIVADO).toList();
        return new Painel(itens, new Resumo(atuais.size(), contar(atuais, Prazo.VENCIDO), contar(atuais, Prazo.VENCE_HOJE),
                contar(atuais, Prazo.A_VENCER), contar(atuais, Prazo.SEM_DATA), contar(atuais, Prazo.EM_DIA),
                atuais.stream().filter(i -> i.documento().situacao() == Situacao.PENDENTE).count(),
                atuais.stream().filter(i -> i.documento().pagamento() == Pagamento.PENDENTE).count(),
                contar(atuais, Prazo.NAO_APLICAVEL)));
    }

    private static long contar(List<Item> itens, Prazo p) {
        return itens.stream().filter(i -> i.prazo() == p).count();
    }
}
