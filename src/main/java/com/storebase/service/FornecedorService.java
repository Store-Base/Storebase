package com.storebase.service;

import com.storebase.model.Fornecedor;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.FornecedorRepository;
import com.storebase.util.DocumentoUtil;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class FornecedorService {

    @Autowired
    private FornecedorRepository fornecedorRepository;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private LixeiraService lixeira;

    public List<Fornecedor> listar() {
        return fornecedorRepository.listar();
    }

    public Fornecedor buscar(int id) {
        return fornecedorRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Fornecedor não encontrado com id: " + id));
    }

    @Transactional
    public int cadastrar(Fornecedor fornecedor) {
        int id = fornecedorRepository.inserir(preparar(fornecedor, null));
        auditoria.registrarCadastro(Entidade.FORNECEDOR, id);
        return id;
    }

    @Transactional
    public void atualizar(int id, Fornecedor fornecedor) {
        buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.FORNECEDOR, id);
        fornecedorRepository.atualizar(id, preparar(fornecedor, id));
        auditoria.registrar(antes);
    }

    @Transactional
    public void excluir(int id) {
        Fornecedor fornecedor = buscar(id);
        if (fornecedorRepository.temMovimento(id)) {
            throw new IllegalArgumentException("O fornecedor " + fornecedor.nome()
                    + " tem entradas, pedidos ou contas. Deixe o cadastro inativo em vez de excluir.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.FORNECEDOR, id);
        lixeira.guardar(Entidade.FORNECEDOR, id);
        fornecedorRepository.excluir(id);
        auditoria.registrar(antes);
    }

    /**
     * O fornecedor de uma nota: pelo documento, senao pelo nome; se nao houver, e cadastrado.
     * O cadastro achado pelo nome e sem documento ganha o da nota.
     */
    @Transactional
    public int identificar(String nome, String documento) {
        if (documento != null) {
            Optional<Fornecedor> porDocumento = fornecedorRepository.buscarPorDocumento(documento);
            if (porDocumento.isPresent()) {
                return porDocumento.get().id();
            }
        }
        Optional<Fornecedor> porNome = fornecedorRepository.buscarPorNome(nome)
                .filter(f -> documento == null || f.documento() == null);
        if (porNome.isEmpty()) {
            return cadastrar(new Fornecedor(null, nome, documento, null, null, null, null, true));
        }
        Fornecedor achado = porNome.get();
        if (documento != null) {
            atualizar(achado.id(), new Fornecedor(achado.id(), achado.nome(), documento, achado.telefone(),
                    achado.email(), achado.contato(), achado.observacao(), achado.ativo()));
        }
        return achado.id();
    }

    private Fornecedor preparar(Fornecedor fornecedor, Integer id) {
        String nome = TextoUtil.limitar(fornecedor.nome(), 120);
        if (nome == null) {
            throw new IllegalArgumentException("Informe o nome do fornecedor.");
        }
        String documento = DocumentoUtil.limpar(fornecedor.documento());
        if (!documento.isEmpty()) {
            if (!DocumentoUtil.valido(documento)) {
                throw new IllegalArgumentException("CPF ou CNPJ do fornecedor inválido.");
            }
            fornecedorRepository.buscarPorDocumento(documento).filter(outro -> !outro.id().equals(id))
                    .ifPresent(outro -> {
                        throw new IllegalArgumentException("Esse CPF ou CNPJ já é do fornecedor " + outro.nome() + ".");
                    });
        }
        String email = TextoUtil.limitar(fornecedor.email(), 120);
        if (email != null && !email.matches("[^@\\s]+@[^@\\s]+")) {
            throw new IllegalArgumentException("E-mail inválido.");
        }
        return new Fornecedor(id, nome, documento.isEmpty() ? null : documento,
                TextoUtil.limitar(fornecedor.telefone(), 20), email, TextoUtil.limitar(fornecedor.contato(), 80),
                TextoUtil.limitar(fornecedor.observacao(), 500), fornecedor.ativo() == null || fornecedor.ativo());
    }
}
