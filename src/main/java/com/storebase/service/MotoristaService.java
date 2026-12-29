package com.storebase.service;

import com.storebase.model.Motorista;
import com.storebase.model.Motorista.*;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.MotoristaRepository;
import com.storebase.util.DocumentoUtil;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
public class MotoristaService {
    private static final Set<String> CATEGORIAS = Set.of("A", "B", "C", "D", "E", "AB", "AC", "AD", "AE");
    private final MotoristaRepository repository;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public MotoristaService(MotoristaRepository repository, EmpresaService empresas, AuditoriaService auditoria) {
        this.repository = repository;
        this.empresas = empresas;
        this.auditoria = auditoria;
    }

    public List<Resumo> listar() {
        empresas.conferirFrota();
        return repository.listar(LocalDate.now());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Motorista detalhar(int id) {
        empresas.conferirFrota();
        return buscar(id);
    }

    private Motorista buscar(int id) {
        return repository.buscar(id).orElseThrow(() -> new IllegalArgumentException("Motorista não encontrado."));
    }

    @Transactional
    public Motorista salvar(Integer id, Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada);
        Acao acao = Acao.CADASTRO;
        try {
            if (id == null) {
                id = repository.inserir(e);
            } else {
                Motorista antes = buscar(id);
                if (!Objects.equals(e.revisao(), antes.revisao()) || !repository.atualizar(id, e)) {
                    throw new IllegalArgumentException("O cadastro mudou. Reabra o motorista antes de editar novamente.");
                }
                acao = antes.ativo() == e.ativo() ? Acao.ALTERACAO : e.ativo() ? Acao.REATIVACAO : Acao.INATIVACAO;
            }
        } catch (DuplicateKeyException ex) {
            throw new IllegalArgumentException("CPF ou CNH já cadastrado nesta empresa.", ex);
        }
        repository.substituirDocumentos(id, e.documentos());
        // Registra autor e ação sem copiar CPF, telefone ou números de documentos para a auditoria.
        auditoria.registrarAcontecimento(Entidade.MOTORISTA, id, e.nome(), acao, List.of());
        return buscar(id);
    }

    static Entrada validar(Entrada e) {
        String nome = nome(e.nome(), 120);
        String cpf = DocumentoUtil.limpar(e.cpf());
        if (cpf.length() != 11 || !DocumentoUtil.valido(cpf) || !e.cpf().matches("[0-9. -]+")) {
            throw new IllegalArgumentException("Informe um CPF válido.");
        }
        String telefone = null;
        if (e.telefone() != null && !e.telefone().isBlank()) {
            telefone = e.telefone().replaceAll("[() -]", "");
            if (!telefone.matches("[0-9]{10,11}")) throw new IllegalArgumentException("Informe o telefone com DDD.");
        }
        String cnh = e.cnh() == null ? "" : e.cnh().strip();
        if (!cnh.matches("[0-9]{11}") || cnh.chars().distinct().count() == 1) {
            throw new IllegalArgumentException("Informe os 11 dígitos do registro da CNH.");
        }
        String categoria = e.categoria() == null ? "" : e.categoria().strip().toUpperCase(Locale.ROOT);
        if (!CATEGORIAS.contains(categoria) || e.validade() == null) {
            throw new IllegalArgumentException("Informe a categoria e a validade da CNH.");
        }
        if (e.ativo() == null || e.ear() == null || e.documentos() == null) {
            throw new IllegalArgumentException("Informe situação, EAR e lista de documentos.");
        }
        if (e.documentos().size() > 50) throw new IllegalArgumentException("Use até 50 documentos por motorista.");
        Set<String> nomes = new HashSet<>(Set.of("CNH"));
        List<Documento> documentos = new ArrayList<>();
        for (Documento d : e.documentos()) {
            if (d == null || d.validade() == null) throw new IllegalArgumentException("Informe a validade do documento.");
            String tipo = nome(d.nome(), 80);
            if (!nomes.add(tipo.toUpperCase(Locale.ROOT))) {
                throw new IllegalArgumentException("O documento já está na lista.");
            }
            documentos.add(new Documento(tipo, d.validade()));
        }
        return new Entrada(nome, cpf, telefone, cnh, categoria, e.validade(), e.ear(), e.ativo(), e.revisao(), documentos);
    }

    private static String nome(String valor, int limite) {
        if (valor == null || valor.isBlank() || valor.strip().length() > limite) {
            throw new IllegalArgumentException("Informe um nome com até " + limite + " caracteres.");
        }
        return valor.strip();
    }
}
