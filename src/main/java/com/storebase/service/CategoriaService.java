package com.storebase.service;

import com.storebase.model.Categoria;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.CategoriaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class CategoriaService {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private LixeiraService lixeira;

    public List<Categoria> listar() {
        return categoriaRepository.listar();
    }

    @Transactional
    public void cadastrar(Categoria categoria) {
        auditoria.registrarCadastro(Entidade.CATEGORIA, categoriaRepository.inserir(preparar(categoria, null)));
    }

    @Transactional
    public void atualizar(int id, Categoria categoria) {
        buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CATEGORIA, id);
        categoriaRepository.atualizar(id, preparar(categoria, id));
        auditoria.registrar(antes);
    }

    @Transactional
    public void excluir(int id) {
        Categoria categoria = buscar(id);
        if (categoria.produtos() > 0) {
            throw new IllegalArgumentException("A categoria " + categoria.nome() + " está em "
                    + (categoria.produtos() == 1 ? "1 produto" : categoria.produtos() + " produtos")
                    + ", contando os inativos. Troque a categoria deles antes de excluir.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CATEGORIA, id);
        lixeira.guardar(Entidade.CATEGORIA, id);
        categoriaRepository.excluir(id);
        auditoria.registrar(antes);
    }

    /** Nome como esta no cadastro. Vazio e permitido: o produto fica sem categoria. */
    public String conferirNome(String nome) {
        if (nome == null || nome.isBlank()) {
            return null;
        }
        return categoriaRepository.buscarPorNome(nome.trim()).map(Categoria::nome)
                .orElseThrow(() -> new IllegalArgumentException("A categoria " + nome.trim()
                        + " não está cadastrada. Cadastre em Produtos, Categoria."));
    }

    private Categoria buscar(int id) {
        return categoriaRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Categoria não encontrada com id: " + id));
    }

    private Categoria preparar(Categoria categoria, Integer id) {
        if (categoria.nome() == null || categoria.nome().isBlank()) {
            throw new IllegalArgumentException("Informe o nome da categoria.");
        }
        String nome = categoria.nome().trim();
        if (nome.length() > 100) {
            throw new IllegalArgumentException("O nome da categoria deve ter até 100 caracteres.");
        }
        BigDecimal limite = categoria.limiteDesconto();
        if (limite != null) {
            limite = limite.setScale(2, RoundingMode.HALF_UP);
            if (limite.signum() < 0 || limite.compareTo(CEM) > 0) {
                throw new IllegalArgumentException("O limite de desconto deve ficar entre 0% e 100%.");
            }
        }
        categoriaRepository.buscarPorNome(nome).filter(outra -> !outra.id().equals(id)).ifPresent(outra -> {
            throw new IllegalArgumentException("Já existe a categoria " + outra.nome() + ".");
        });
        return new Categoria(id, nome, limite, 0);
    }
}
