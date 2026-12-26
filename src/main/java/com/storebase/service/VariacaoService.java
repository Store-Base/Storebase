package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Tamanhos e cores de um produto. Cada combinacao e um produto proprio, com estoque, codigo e preco. */
@Service
public class VariacaoService {

    private static final int MAXIMO = 100;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private AuditoriaService auditoria;

    /**
     * @param atualTamanho e atualCor a combinacao que o produto ja cadastrado passa a ser, na primeira vez. O estoque e
     *                     o historico dele continuam nela.
     */
    public record Grade(List<String> tamanhos, List<String> cores, String atualTamanho, String atualCor) {
    }

    /** Vazia quando o produto ainda nao tem variacoes. */
    public List<Produto> listar(int produtoId) {
        Produto produto = produtoService.buscarPorId(produtoId);
        return produto.getModeloId() == null ? List.of() : produtoRepository.listarVariacoes(produto.getModeloId());
    }

    /** Cria as combinacoes que ainda nao existem, com estoque zero. Devolve quantas foram criadas. */
    @Transactional
    public int gerar(int produtoId, Grade grade) {
        Produto produto = produtoService.buscarAtivoPorId(produtoId);
        if (produto.isKit()) {
            throw new IllegalArgumentException("Um kit não tem variações.");
        }
        List<String> tamanhos = limpar(grade.tamanhos(), 20);
        List<String> cores = limpar(grade.cores(), 30);
        if (tamanhos.isEmpty() && cores.isEmpty()) {
            throw new IllegalArgumentException("Informe ao menos um tamanho ou uma cor.");
        }
        if (Math.max(tamanhos.size(), 1) * Math.max(cores.size(), 1) > MAXIMO) {
            throw new IllegalArgumentException("São no máximo " + MAXIMO + " combinações por vez.");
        }

        Produto origem = produto.getModeloId() == null ? produto : produtoService.buscarPorId(produto.getModeloId());
        String nomeModelo = origem.getNomeModelo() == null ? origem.getNome() : origem.getNomeModelo();
        if (origem.getModeloId() == null) {
            String tamanho = conferirAtual(grade.atualTamanho(), tamanhos, "o tamanho");
            String cor = conferirAtual(grade.atualCor(), cores, "a cor");
            AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PRODUTO, origem.getId());
            produtoRepository.marcarVariacao(origem.getId(), origem.getId(), nomeModelo,
                    nome(nomeModelo, cor, tamanho), tamanho, cor);
            auditoria.registrar(antes);
            origem.setModeloId(origem.getId());
            origem.setTamanho(tamanho);
            origem.setCor(cor);
        }

        Set<String> existentes = new HashSet<>();
        for (Produto variacao : produtoRepository.listarVariacoes(origem.getId())) {
            existentes.add(chave(variacao.getTamanho(), variacao.getCor()));
        }
        existentes.add(chave(origem.getTamanho(), origem.getCor()));

        int criadas = 0;
        for (String cor : cores.isEmpty() ? java.util.Collections.<String>singletonList(null) : cores) {
            for (String tamanho : tamanhos.isEmpty() ? java.util.Collections.<String>singletonList(null) : tamanhos) {
                if (!existentes.add(chave(tamanho, cor))) {
                    continue;
                }
                produtoService.cadastrar(copia(origem, nomeModelo, tamanho, cor));
                criadas++;
            }
        }
        return criadas;
    }

    private static Produto copia(Produto origem, String nomeModelo, String tamanho, String cor) {
        Produto novo = new Produto(nome(nomeModelo, cor, tamanho), referencia(origem.getCodigo(), cor, tamanho),
                origem.getPrecoVenda(), origem.getCusto(), origem.getCategoria(), Quantidade.ZERO);
        novo.setMarca(origem.getMarca());
        novo.setCasasQuantidade(origem.getCasasQuantidade());
        novo.setEstoqueMinimo(origem.getEstoqueMinimo());
        novo.setIcms(origem.getIcms());
        novo.setIpi(origem.getIpi());
        novo.setPis(origem.getPis());
        novo.setCofins(origem.getCofins());
        novo.setNcm(origem.getNcm());
        novo.setCest(origem.getCest());
        novo.setCfop(origem.getCfop());
        novo.setCst(origem.getCst());
        novo.setOrigem(origem.getOrigem());
        novo.setUnidadeTributavel(origem.getUnidadeTributavel());
        novo.setIncideImpostoSeletivo(origem.getIncideImpostoSeletivo());
        novo.setModeloId(origem.getId());
        novo.setNomeModelo(nomeModelo);
        novo.setTamanho(tamanho);
        novo.setCor(cor);
        return novo;
    }

    static String nome(String nomeModelo, String cor, String tamanho) {
        String nome = nomeModelo + (cor == null ? "" : " " + cor) + (tamanho == null ? "" : " " + tamanho);
        if (nome.length() > 255) {
            throw new IllegalArgumentException("O nome do produto com cor e tamanho passa de 255 caracteres.");
        }
        return nome;
    }

    /** A referencia do produto de origem com a cor e o tamanho: CAM-01-AZUL-M. */
    static String referencia(String base, String cor, String tamanho) {
        String codigo = base + (cor == null ? "" : "-" + sigla(cor)) + (tamanho == null ? "" : "-" + sigla(tamanho));
        if (codigo.length() > 50) {
            throw new IllegalArgumentException("A referência " + codigo + " passa de 50 caracteres. "
                    + "Encurte a referência do produto.");
        }
        return codigo;
    }

    private static String sigla(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "");
    }

    private static String chave(String tamanho, String cor) {
        return (tamanho == null ? "" : tamanho.toLowerCase(Locale.ROOT)) + "|"
                + (cor == null ? "" : cor.toLowerCase(Locale.ROOT));
    }

    /** Sem repetidos, sem diferenciar maiusculas. */
    private static List<String> limpar(List<String> textos, int tamanho) {
        List<String> limpos = new ArrayList<>();
        Set<String> vistos = new HashSet<>();
        for (String texto : textos == null ? List.<String>of() : textos) {
            String limpo = TextoUtil.limitar(texto, tamanho);
            if (limpo != null && vistos.add(limpo.toLowerCase(Locale.ROOT))) {
                limpos.add(limpo);
            }
        }
        return limpos;
    }

    private static String conferirAtual(String valor, List<String> opcoes, String oQue) {
        if (opcoes.isEmpty()) {
            return null;
        }
        return opcoes.stream().filter(opcao -> opcao.equalsIgnoreCase(valor == null ? "" : valor.trim())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Escolha " + oQue + " do produto já cadastrado."));
    }
}
