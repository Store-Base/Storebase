package com.storebase.service;

import com.storebase.repository.ProdutoFotoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Pattern;

/** Foto mostrada no PDV e na consulta de preco. A tela reduz a imagem antes de enviar. */
@Service
public class ProdutoFotoService {

    private static final Pattern IMAGEM = Pattern.compile("data:image/(png|jpeg);base64,[A-Za-z0-9+/]+={0,2}");
    private static final int TAMANHO_MAXIMO = 400_000;

    @Autowired
    private ProdutoFotoRepository fotoRepository;

    @Autowired
    private ProdutoService produtoService;

    public String buscar(int produtoId) {
        return fotoRepository.buscar(produtoId).orElse(null);
    }

    /** Vazia ou nula, tira a foto. */
    @Transactional
    public void salvar(int produtoId, String imagem) {
        produtoService.buscarPorId(produtoId);
        if (imagem == null || imagem.isBlank()) {
            fotoRepository.excluir(produtoId);
            return;
        }
        if (imagem.length() > TAMANHO_MAXIMO || !IMAGEM.matcher(imagem).matches()) {
            throw new IllegalArgumentException("A foto precisa ser uma imagem PNG ou JPEG de até 300 KB.");
        }
        fotoRepository.salvar(produtoId, imagem);
    }
}
