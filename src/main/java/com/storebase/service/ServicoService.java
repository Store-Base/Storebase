package com.storebase.service;

import com.storebase.model.Servico;
import com.storebase.repository.ServicoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** A tabela de servicos, usada na ordem de servico e na NFS-e. */
@Service
public class ServicoService {

    private static final BigDecimal MAIOR_PRECO = new BigDecimal("99999999.99");
    /** A LC 116/2003 (art. 8) e a LC 157/2016 limitam o ISS a 5%; a minima e de 2%, com excecoes. */
    private static final BigDecimal MAIOR_ALIQUOTA = new BigDecimal("5");

    @Autowired
    private ServicoRepository repository;

    public List<Servico> listar() {
        return repository.listar();
    }

    public int criar(Servico servico) {
        return repository.inserir(preparar(servico, 0));
    }

    public void atualizar(int id, Servico servico) {
        if (repository.atualizar(id, preparar(servico, id)) == 0) {
            throw new IllegalArgumentException("Serviço não encontrado.");
        }
    }

    public void excluir(int id) {
        if (repository.desativar(id) == 0) {
            throw new IllegalArgumentException("Serviço não encontrado.");
        }
    }

    private Servico preparar(Servico s, int id) {
        String nome = TextoUtil.limitar(s.nome(), 120);
        if (nome == null) {
            throw new IllegalArgumentException("Informe o nome do serviço.");
        }
        if (repository.nomeUsado(nome, id)) {
            throw new IllegalArgumentException("Já existe um serviço com este nome.");
        }
        BigDecimal preco = Dinheiro.arredondar(s.preco());
        if (preco.signum() < 0 || preco.compareTo(MAIOR_PRECO) > 0) {
            throw new IllegalArgumentException("Preço inválido.");
        }
        if (s.minutos() != null && (s.minutos() <= 0 || s.minutos() > 100_000)) {
            throw new IllegalArgumentException("O tempo em minutos deve ser maior que zero.");
        }
        return new Servico(id, nome, preco, s.minutos(), codigo(s.codigo()), aliquota(s.aliquotaIss()));
    }

    /** Item da lista da LC 116, gravado como 00.00; aceita 1401, 14.01 e 7.02. */
    static String codigo(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String texto = valor.trim();
        if (!texto.matches("\\d{1,2}\\.\\d{2}|\\d{3,4}")) {
            throw new IllegalArgumentException("O código do serviço é o item da lista da LC 116, como 14.01.");
        }
        String numeros = texto.replace(".", "");
        numeros = numeros.length() == 3 ? "0" + numeros : numeros;
        return numeros.substring(0, 2) + "." + numeros.substring(2);
    }

    static BigDecimal aliquota(BigDecimal valor) {
        if (valor == null) {
            return null;
        }
        if (valor.signum() < 0 || valor.compareTo(MAIOR_ALIQUOTA) > 0) {
            throw new IllegalArgumentException("A alíquota do ISS vai de 0 a 5%.");
        }
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
