package com.storebase.model;

import com.storebase.util.Qtd;
import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

public class Produto {

    public static final int CASAS_QUANTIDADE_PADRAO = 0;
    public static final BigDecimal ESTOQUE_MINIMO_PADRAO = BigDecimal.TEN;

    private int id;
    private String nome;
    private String codigo;
    private BigDecimal precoVenda = Dinheiro.ZERO;
    private BigDecimal custo = Dinheiro.ZERO;
    private String categoria;
    private String marca;
    private Promocao promocao; // nula quando o produto nao tem, mesmo que ja encerrada
    private BigDecimal quantidadeEstoque = BigDecimal.ZERO;
    /** Quantas casas decimais a quantidade aceita. Zero e o produto que so sai inteiro. Nulo numa chamada que nao muda. */
    private Integer casasQuantidade;

    private BigDecimal icms = Dinheiro.ZERO;      // percentual, ex: 18.0
    private BigDecimal ipi = Dinheiro.ZERO;       // percentual
    private BigDecimal pis = Dinheiro.ZERO;       // percentual
    private BigDecimal cofins = Dinheiro.ZERO;    // percentual
    private String ncm;       // 8 digitos, sem pontos
    private String cfop;      // código, ex: "5.101"
    private String cst;       // código, ex: "00"
    private String codigoBarras; // nulo quando o produto nao tem
    private boolean ativo = true;

    // Dados que identificam a tributacao. As aliquotas ficam so na matriz tributaria (D15).
    private String cest;                     // 7 digitos, sem pontos
    private Integer origem;                  // 0 a 8, campo orig da NF-e
    private String unidadeTributavel;
    private Boolean incideImpostoSeletivo;

    // Na edicao, a quantidade que estava na tela: so a diferenca entra no estoque.
    private BigDecimal quantidadeAnterior;

    private BigDecimal estoqueMinimo; // nulo quando nao foi informado ou carregado

    // Variacao: o produto de origem do modelo (inclusive nele), o nome sem tamanho e cor, e os dois.
    private Integer modeloId;
    private String nomeModelo;
    private String tamanho;
    private String cor;
    private boolean kit;
    private boolean foraDeLinha;
    private BigDecimal precoHorario; // o do horario que esta valendo, nulo fora dele

    // Onde fica nesta empresa. Nulo numa chamada que nao quer mudar; vazio apaga.
    private String corredor;
    private String prateleira;
    private String gaveta;

    public String getCorredor() { return corredor; }
    public void setCorredor(String corredor) { this.corredor = corredor; }
    public String getPrateleira() { return prateleira; }
    public void setPrateleira(String prateleira) { this.prateleira = prateleira; }
    public String getGaveta() { return gaveta; }
    public void setGaveta(String gaveta) { this.gaveta = gaveta; }

    public Integer getModeloId() { return modeloId; }
    public void setModeloId(Integer modeloId) { this.modeloId = modeloId; }
    public String getNomeModelo() { return nomeModelo; }
    public void setNomeModelo(String nomeModelo) { this.nomeModelo = nomeModelo; }
    public String getTamanho() { return tamanho; }
    public void setTamanho(String tamanho) { this.tamanho = tamanho; }
    public String getCor() { return cor; }
    public void setCor(String cor) { this.cor = cor; }
    public boolean isKit() { return kit; }
    public void setKit(boolean kit) { this.kit = kit; }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    public BigDecimal getQuantidadeAnterior() { return quantidadeAnterior; }
    public void setQuantidadeAnterior(@Qtd BigDecimal quantidadeAnterior) { this.quantidadeAnterior = quantidadeAnterior; }

    public Produto() {}

    public Produto(String nome, String codigo, BigDecimal precoVenda, BigDecimal custo,
                   String categoria, BigDecimal quantidadeEstoque) {
        this.nome = nome;
        this.codigo = codigo;
        this.precoVenda = precoVenda;
        this.custo = custo;
        this.categoria = categoria;
        this.quantidadeEstoque = quantidadeEstoque;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }

    public BigDecimal getPrecoVenda() { return precoVenda; }
    public void setPrecoVenda(BigDecimal precoVenda) { this.precoVenda = Dinheiro.aceitar(precoVenda); }

    public Promocao getPromocao() { return promocao; }
    public void setPromocao(Promocao promocao) { this.promocao = promocao; }

    /** O preco de agora: o do horario, se houver um valendo, e senao o do dia. Com promocao, fica o menor. */
    public BigDecimal getPrecoVigente() {
        if (precoHorario == null) return getPrecoDoDia();
        return emPromocao() ? precoHorario.min(promocao.preco()) : precoHorario;
    }

    /** O da promocao enquanto ela vale, e o de venda no resto do tempo. E o que vai na etiqueta. */
    public BigDecimal getPrecoDoDia() {
        return emPromocao() ? promocao.preco() : precoVenda;
    }

    private boolean emPromocao() {
        return promocao != null && !promocao.incompleta() && promocao.vigenteEm(LocalDate.now());
    }

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public BigDecimal getPrecoHorario() { return precoHorario; }
    public void setPrecoHorario(BigDecimal precoHorario) { this.precoHorario = precoHorario; }

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public boolean isForaDeLinha() { return foraDeLinha; }
    public void setForaDeLinha(boolean foraDeLinha) { this.foraDeLinha = foraDeLinha; }

    public BigDecimal getCusto() { return custo; }
    public void setCusto(BigDecimal custo) { this.custo = Dinheiro.aceitar(custo); }

    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }

    public String getMarca() { return marca; }
    public void setMarca(String marca) { this.marca = marca; }

    public BigDecimal getQuantidadeEstoque() { return quantidadeEstoque; }
    public void setQuantidadeEstoque(@Qtd BigDecimal quantidadeEstoque) {
        this.quantidadeEstoque = quantidadeEstoque;
    }

    public BigDecimal getIcms() { return icms; }
    public void setIcms(BigDecimal icms) { this.icms = Dinheiro.aceitar(icms); }

    public BigDecimal getIpi() { return ipi; }
    public void setIpi(BigDecimal ipi) { this.ipi = Dinheiro.aceitar(ipi); }

    public BigDecimal getPis() { return pis; }
    public void setPis(BigDecimal pis) { this.pis = Dinheiro.aceitar(pis); }

    public BigDecimal getCofins() { return cofins; }
    public void setCofins(BigDecimal cofins) { this.cofins = Dinheiro.aceitar(cofins); }

    public String getNcm() { return ncm; }
    public void setNcm(String ncm) { this.ncm = ncm; }

    public String getCfop() { return cfop; }
    public void setCfop(String cfop) { this.cfop = cfop; }

    public String getCst() { return cst; }
    public void setCst(String cst) { this.cst = cst; }

    public String getCodigoBarras() { return codigoBarras; }
    public void setCodigoBarras(String codigoBarras) { this.codigoBarras = codigoBarras; }

    public String getCest() { return cest; }
    public void setCest(String cest) { this.cest = cest; }

    public Integer getOrigem() { return origem; }
    public void setOrigem(Integer origem) { this.origem = origem; }

    public String getUnidadeTributavel() { return unidadeTributavel; }
    public void setUnidadeTributavel(String unidadeTributavel) { this.unidadeTributavel = unidadeTributavel; }

    public Boolean getIncideImpostoSeletivo() { return incideImpostoSeletivo; }
    public void setIncideImpostoSeletivo(Boolean incideImpostoSeletivo) {
        this.incideImpostoSeletivo = incideImpostoSeletivo;
    }

    public Integer getCasasQuantidade() { return casasQuantidade; }
    public void setCasasQuantidade(Integer casasQuantidade) { this.casasQuantidade = casasQuantidade; }

    public BigDecimal getEstoqueMinimo() { return estoqueMinimo; }
    public void setEstoqueMinimo(@Qtd BigDecimal estoqueMinimo) { this.estoqueMinimo = estoqueMinimo; }

    /** Nula quando o estoque minimo nao foi carregado, como no produto dentro do item de venda. */
    public SituacaoEstoque getSituacaoEstoque() {
        return estoqueMinimo == null ? null : SituacaoEstoque.de(quantidadeEstoque, estoqueMinimo);
    }

    @Override
    public String toString() {
        return "Produto{id=" + id + ", nome='" + nome + "', codigo='" + codigo
                + "', precoVenda=" + precoVenda + ", categoria='" + categoria
                + "', estoque=" + quantidadeEstoque + "}";
    }
}
