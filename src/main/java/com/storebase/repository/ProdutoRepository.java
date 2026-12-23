package com.storebase.repository;

import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.Pagina;
import com.storebase.model.Produto;
import com.storebase.model.Promocao;
import com.storebase.util.BuscaSql;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class ProdutoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<Produto> MAPPER = (rs, rowNum) -> {
        Produto p = new Produto();
        p.setId(rs.getInt("id"));
        p.setNome(rs.getString("nome"));
        p.setCodigo(rs.getString("codigo"));
        p.setPrecoVenda(Dinheiro.ler(rs, "preco_venda"));
        p.setCusto(Dinheiro.ler(rs, "custo"));
        p.setCategoria(rs.getString("categoria"));
        p.setQuantidadeEstoque(rs.getInt("quantidade_estoque"));
        p.setIcms(Dinheiro.ler(rs, "icms"));
        p.setIpi(Dinheiro.ler(rs, "ipi"));
        p.setPis(Dinheiro.ler(rs, "pis"));
        p.setCofins(Dinheiro.ler(rs, "cofins"));
        p.setNcm(rs.getString("ncm"));
        p.setCfop(rs.getString("cfop"));
        p.setCst(rs.getString("cst"));
        p.setAtivo(rs.getBoolean("ativo")); // Mapeamento da nova coluna!
        p.setEstoqueMinimo(rs.getInt("estoque_minimo"));
        p.setCodigoBarras(rs.getString("codigo_barras"));
        p.setCest(rs.getString("cest"));
        p.setOrigem(rs.getInt("origem"));
        p.setUnidadeTributavel(rs.getString("unidade_tributavel"));
        p.setIncideImpostoSeletivo(rs.getBoolean("incide_imposto_seletivo"));
        p.setMarca(rs.getString("marca"));
        LocalDate inicio = rs.getObject("promocao_inicio", LocalDate.class);
        if (inicio != null) {
            p.setPromocao(new Promocao(Dinheiro.ler(rs, "preco_promocional"), inicio,
                    rs.getObject("promocao_fim", LocalDate.class)));
        }
        return p;
    };

    /** Entra com estoque zero e soma a quantidade em seguida, para o cadastro tambem virar movimentacao. */
    public void salvar(Produto produto) {
        String sql = "INSERT INTO produto (nome, codigo, preco_venda, custo, categoria, quantidade_estoque, icms, ipi, pis, cofins, ncm, cfop, cst, estoque_minimo, codigo_barras, cest, origem, unidade_tributavel, incide_imposto_seletivo, marca, preco_promocional, promocao_inicio, promocao_fim) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(conn -> {
            PreparedStatement stmt = conn.prepareStatement(sql, new String[]{"id"});
            stmt.setString(1, produto.getNome());
            stmt.setString(2, produto.getCodigo());
            stmt.setBigDecimal(3, produto.getPrecoVenda());
            stmt.setBigDecimal(4, produto.getCusto());
            stmt.setString(5, produto.getCategoria());
            stmt.setInt(6, 0);
            stmt.setBigDecimal(7, produto.getIcms());
            stmt.setBigDecimal(8, produto.getIpi());
            stmt.setBigDecimal(9, produto.getPis());
            stmt.setBigDecimal(10, produto.getCofins());
            stmt.setString(11, produto.getNcm());
            stmt.setString(12, produto.getCfop());
            stmt.setString(13, produto.getCst());
            stmt.setInt(14, produto.getEstoqueMinimo());
            stmt.setString(15, produto.getCodigoBarras());
            stmt.setString(16, produto.getCest());
            stmt.setInt(17, produto.getOrigem());
            stmt.setString(18, produto.getUnidadeTributavel());
            stmt.setBoolean(19, produto.getIncideImpostoSeletivo());
            stmt.setString(20, produto.getMarca());
            Promocao promocao = promocaoOuVazia(produto);
            stmt.setObject(21, promocao.preco(), Types.NUMERIC);
            stmt.setObject(22, promocao.inicio(), Types.DATE);
            stmt.setObject(23, promocao.fim(), Types.DATE);
            return stmt;
        }, keyHolder);
        produto.setId(keyHolder.getKey().intValue());
        if (produto.getQuantidadeEstoque() != 0) {
            movimentarEstoque(produto.getId(), produto.getQuantidadeEstoque(),
                    OrigemEstoque.de(OrigemEstoque.Tipo.CADASTRO));
        }
    }

    /** Nao mexe na quantidade em estoque, para nao desfazer uma venda feita ao mesmo tempo. */
    public void atualizar(Produto produto) {
        String sql = "UPDATE produto SET nome=?, codigo=?, preco_venda=?, custo=?, categoria=?, icms=?, ipi=?, pis=?, cofins=?, ncm=?, cfop=?, cst=?, ativo=?, estoque_minimo=?, codigo_barras=?, cest=?, origem=?, unidade_tributavel=?, incide_imposto_seletivo=?, marca=?, preco_promocional=?, promocao_inicio=?, promocao_fim=? WHERE id=?";
        Promocao promocao = promocaoOuVazia(produto);
        jdbcTemplate.update(sql,
                produto.getNome(), produto.getCodigo(), produto.getPrecoVenda(), produto.getCusto(),
                produto.getCategoria(), produto.getIcms(), produto.getIpi(),
                produto.getPis(), produto.getCofins(), produto.getNcm(), produto.getCfop(), produto.getCst(),
                produto.isAtivo(), produto.getEstoqueMinimo(), produto.getCodigoBarras(),
                produto.getCest(), produto.getOrigem(), produto.getUnidadeTributavel(),
                produto.getIncideImpostoSeletivo(), produto.getMarca(),
                promocao.preco(), promocao.inicio(), promocao.fim(), produto.getId());
    }

    private static Promocao promocaoOuVazia(Produto produto) {
        return produto.getPromocao() == null ? new Promocao(null, null, null) : produto.getPromocao();
    }

    /**
     * Unico lugar que muda a quantidade em estoque. Soma (ou tira, se negativo) do que estiver no banco e grava a
     * movimentacao no mesmo comando: uma nunca existe sem a outra. Devolve 0, sem mudar nada, se o estoque fosse
     * ficar negativo.
     */
    public int movimentarEstoque(int produtoId, int quantidade, OrigemEstoque origem) {
        return jdbcTemplate.update("WITH p AS (UPDATE produto SET quantidade_estoque = quantidade_estoque + ? "
                        + "WHERE id = ? AND quantidade_estoque + ? >= 0 RETURNING id, quantidade_estoque, custo) "
                        + "INSERT INTO movimentacao_estoque (produto_id, tipo, quantidade, saldo, custo_unitario, "
                        + "pedido_id, devolucao_id, entrada_id, usuario_id, motivo) "
                        + "SELECT p.id, ?, ?, p.quantidade_estoque, COALESCE(CAST(? AS NUMERIC), p.custo), "
                        + "CAST(? AS INT), CAST(? AS INT), CAST(? AS INT), CAST(? AS INT), ? FROM p",
                quantidade, produtoId, quantidade, origem.tipo().name(), quantidade, origem.custo(),
                origem.vendaId(), origem.devolucaoId(), origem.entradaId(), UsuarioAtual.id(), origem.motivo());
    }

    /** Quantidade atual, com o produto travado ate o fim da transacao. */
    public int travarEstoque(int produtoId) {
        return jdbcTemplate.queryForList("SELECT quantidade_estoque FROM produto WHERE id = ? FOR UPDATE",
                Integer.class, produtoId).stream().findFirst().orElse(0);
    }

    public void atualizarCusto(int produtoId, BigDecimal custo) {
        jdbcTemplate.update("UPDATE produto SET custo = ? WHERE id = ?", custo, produtoId);
    }

    public void deletar(int id) {
        // Soft delete no produto!
        jdbcTemplate.update("UPDATE produto SET ativo = false WHERE id=?", id);
    }

    public void reativar(int id) {
        jdbcTemplate.update("UPDATE produto SET ativo = true WHERE id=?", id);
    }

    /** Traz tambem o produto inativo: vendas antigas e a reativacao dependem disso. */
    public Optional<Produto> buscarPorId(int id) {
        String sql = "SELECT * FROM produto WHERE id=?";
        return jdbcTemplate.query(sql, MAPPER, id).stream().findFirst();
    }

    public List<Produto> listarTodos() {
        // Filtro ativo = true
        return jdbcTemplate.query("SELECT * FROM produto WHERE ativo = true ORDER BY nome", MAPPER);
    }

    /** Procura no nome, na referencia, na categoria, na marca, no codigo automatico e no codigo de barras inteiro. */
    public Pagina<Produto> listarPagina(boolean ativo, int page, int size, String search) {
        String filtro = "ativo = ?";
        List<Object> parametros = new ArrayList<>(List.of(ativo));
        if (!search.isBlank()) {
            filtro += " AND (" + BuscaSql.coluna("nome") + " OR " + BuscaSql.coluna("codigo")
                    + " OR " + BuscaSql.coluna("categoria") + " OR " + BuscaSql.coluna("marca") + " OR id = ? OR codigo_barras = ?)";
            String termo = BuscaSql.contem(search);
            parametros.addAll(List.of(termo, termo, termo, termo, BuscaSql.codigo(search), search.trim()));
        }
        return Paginador.consultar(jdbcTemplate, MAPPER, "produto", filtro, parametros, page, size);
    }

    public List<Produto> listarInativos() {
        return jdbcTemplate.query("SELECT * FROM produto WHERE ativo = false ORDER BY nome", MAPPER);
    }

    public List<Produto> buscarPorNome(String nome) {
        // Filtro ativo = true
        String sql = "SELECT * FROM produto WHERE nome ILIKE ? AND ativo = true ORDER BY nome";
        return jdbcTemplate.query(sql, MAPPER, "%" + nome + "%");
    }

    /** Traz tambem o produto inativo, porque o codigo dele continua ocupado no banco. */
    public Optional<Produto> buscarPorCodigo(String codigo) {
        String sql = "SELECT * FROM produto WHERE codigo=?";
        return jdbcTemplate.query(sql, MAPPER, codigo).stream().findFirst();
    }

    /** Traz tambem o produto inativo, porque o codigo de barras dele continua ocupado no banco. */
    public Optional<Produto> buscarPorCodigoBarras(String codigoBarras) {
        String sql = "SELECT * FROM produto WHERE codigo_barras=?";
        return jdbcTemplate.query(sql, MAPPER, codigoBarras).stream().findFirst();
    }

    public List<Produto> listarEstoqueBaixo(int limite) {
        // Filtro ativo = true
        String sql = "SELECT * FROM produto WHERE quantidade_estoque <= ? AND ativo = true ORDER BY quantidade_estoque ASC";
        return jdbcTemplate.query(sql, MAPPER, limite);
    }
}
