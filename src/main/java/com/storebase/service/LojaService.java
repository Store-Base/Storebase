package com.storebase.service;

import com.storebase.model.Loja;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.LojaRepository;
import com.storebase.util.Contexto;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Lojas da empresa em que se esta trabalhando. */
@Service
public class LojaService {

    private static final int TAMANHO_NOME = 80;
    private static final int TAMANHO_ENDERECO = 255;

    @Autowired
    private LojaRepository lojaRepository;

    @Autowired
    private AuditoriaService auditoria;

    public List<Loja> listar() {
        return lojaRepository.listar();
    }

    public List<Loja> ativas() {
        return lojaRepository.listar().stream().filter(Loja::ativa).toList();
    }

    public Loja buscarAtiva(Integer id) {
        return lojaRepository.listar().stream()
                .filter(loja -> id != null && loja.id() == id && loja.ativa())
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Escolha uma loja ativa."));
    }

    @Transactional
    public int cadastrar(String nome, String endereco) {
        int id = lojaRepository.inserir(conferirNome(nome, null), TextoUtil.limitar(endereco, TAMANHO_ENDERECO));
        auditoria.registrarCadastro(Entidade.FILIAL, id);
        return id;
    }

    @Transactional
    public void atualizar(int id, String nome, String endereco, boolean ativa) {
        lojaRepository.buscar(id)
                .orElseThrow(() -> new IllegalArgumentException("Loja não encontrada com id: " + id));
        if (!ativa) {
            if (id == Contexto.LOJA_PRINCIPAL) {
                throw new IllegalArgumentException("A loja principal não pode ser desativada.");
            }
            if (id == Contexto.loja()) {
                throw new IllegalArgumentException("Troque de loja antes de desativar esta.");
            }
            if (lojaRepository.temEstoque(id)) {
                throw new IllegalArgumentException("Esta loja ainda tem estoque. Transfira para outra antes.");
            }
            if (lojaRepository.temCaixaAberto(id)) {
                throw new IllegalArgumentException("Feche o caixa desta loja antes de desativar.");
            }
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.FILIAL, id);
        lojaRepository.atualizar(id, conferirNome(nome, id), TextoUtil.limitar(endereco, TAMANHO_ENDERECO), ativa);
        auditoria.registrar(antes);
    }

    private String conferirNome(String nome, Integer id) {
        String limpo = TextoUtil.limitar(nome, TAMANHO_NOME);
        if (limpo == null) {
            throw new IllegalArgumentException("Informe o nome da loja.");
        }
        if (lojaRepository.listar().stream()
                .anyMatch(loja -> loja.nome().equalsIgnoreCase(limpo) && (id == null || loja.id() != id))) {
            throw new IllegalArgumentException("Já existe uma loja com o nome " + limpo + ".");
        }
        return limpo;
    }
}
