package com.storebase.service;

import com.storebase.model.Fornecedor;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.FornecedorRepository;
import com.storebase.util.DocumentoUtil;
import com.storebase.util.MunicipioUtil;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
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
            atualizar(achado.id(), achado.comDocumento(documento));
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
                TextoUtil.limitar(fornecedor.observacao(), 500), fornecedor.ativo() == null || fornecedor.ativo(),
                inscricao(fornecedor.inscricaoEstadual()), cep(fornecedor.cep()),
                TextoUtil.limitar(fornecedor.logradouro(), 60), TextoUtil.limitar(fornecedor.numero(), 60),
                TextoUtil.limitar(fornecedor.bairro(), 60), TextoUtil.limitar(fornecedor.cidade(), 60),
                uf(fornecedor.uf(), fornecedor.codigoIbge()), TextoUtil.limitar(fornecedor.codigoIbge(), 7));
    }

    private static String inscricao(String valor) {
        String ie = valor == null ? "" : valor.replaceAll("[.\\s/-]", "").toUpperCase(Locale.ROOT);
        if (!ie.isEmpty() && !ie.matches("\\d{2,14}|ISENTO")) {
            throw new IllegalArgumentException("A inscrição estadual deve ter de 2 a 14 números, ou ISENTO.");
        }
        return ie.isEmpty() ? null : ie;
    }

    private static String cep(String valor) {
        String cep = valor == null ? "" : valor.replaceAll("\\D", "");
        if (!cep.isEmpty() && cep.length() != 8) {
            throw new IllegalArgumentException("O CEP deve ter 8 números.");
        }
        return cep.isEmpty() ? null : cep;
    }

    private static String uf(String valor, String codigoIbge) {
        String uf = TextoUtil.limitar(valor, 2);
        if (uf != null) {
            uf = uf.toUpperCase(Locale.ROOT);
            MunicipioUtil.validarUf(uf);
        }
        if (codigoIbge != null && !codigoIbge.isBlank()) {
            MunicipioUtil.validarCodigoIbge(codigoIbge.trim(), uf);
        }
        return uf;
    }

    /** Guarda o endereco da nota no cadastro que ainda nao tem um. */
    @Transactional
    public void completarEndereco(int id, Fornecedor lido) {
        Fornecedor atual = buscar(id);
        if (atual.logradouro() == null && lido.logradouro() != null) {
            AuditoriaService.Foto antes = auditoria.fotografar(Entidade.FORNECEDOR, id);
            fornecedorRepository.atualizar(id, atual.comEndereco(lido));
            auditoria.registrar(antes);
        }
    }
}
