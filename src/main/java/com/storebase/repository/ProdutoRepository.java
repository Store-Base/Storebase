package com.storebase.repository;

import com.storebase.util.Quantidade;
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
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
        p.setQuantidadeEstoque(Quantidade.ler(rs, "estoque_disponivel"));
        p.setIcms(Dinheiro.ler(rs, "icms"));
        p.setIpi(Dinheiro.ler(rs, "ipi"));
        p.setPis(Dinheiro.ler(rs, "pis"));
        p.setCofins(Dinheiro.ler(rs, "cofins"));
        p.setNcm(rs.getString("ncm"));
        p.setCfop(rs.getString("cfop"));
        p.setCst(rs.getString("cst"));
        p.setAtivo(rs.getBoolean("ativo")); // Mapeamento da nova coluna!
        p.setEstoqueMinimo(Quantidade.ler(rs, "estoque_minimo"));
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
        p.setCasasQuantidade(rs.getInt("casas_quantidade"));
        p.setKit(rs.getBoolean("kit"));
        p.setForaDeLinha(rs.getBoolean("fora_de_linha"));
        p.setPrecoHorario(rs.getBigDecimal("preco_horario"));
        p.setModeloId(rs.getObject("modelo_id", Integer.class));
        p.setNomeModelo(rs.getString("nome_modelo"));
        p.setTamanho(rs.getString("tamanho"));
        p.setCor(rs.getString("cor"));
        p.setCorredor(rs.getString("corredor"));
        p.setPrateleira(rs.getString("prateleira"));
        p.setGaveta(rs.getString("gaveta"));
        return p;
    };

    /** Os dados de cadastro que passam para outra empresa. Sem id, estoque, promocao, kit nem grupo de variacoes. */
    public Produto copiaPara(Produto origem) {
        Produto copia = new Produto();
        copia.setNome(origem.getNome());
        copia.setPrecoVenda(origem.getPrecoVenda());
        copia.setCusto(origem.getCusto());
        copia.setCategoria(origem.getCategoria());
        copia.setIcms(origem.getIcms());
        copia.setIpi(origem.getIpi());
        copia.setPis(origem.getPis());
        copia.setCofins(origem.getCofins());
        copia.setNcm(origem.getNcm());
        copia.setCfop(origem.getCfop());
        copia.setCst(origem.getCst());
        copia.setAtivo(true);
        copia.setEstoqueMinimo(origem.getEstoqueMinimo());
        copia.setCodigoBarras(origem.getCodigoBarras());
        copia.setCest(origem.getCest());
        copia.setOrigem(origem.getOrigem());
        copia.setUnidadeTributavel(origem.getUnidadeTributavel());
        copia.setIncideImpostoSeletivo(origem.getIncideImpostoSeletivo());
        copia.setMarca(origem.getMarca());
        copia.setCasasQuantidade(origem.getCasasQuantidade());
        return copia;
    }

    /** Entra com estoque zero e soma a quantidade em seguida, para o cadastro tambem virar movimentacao. */
    public void salvar(Produto produto) {
        String sql = "INSERT INTO produto (nome, codigo, preco_venda, custo, categoria, quantidade_estoque, icms, ipi, pis, cofins, ncm, cfop, cst, estoque_minimo, codigo_barras, cest, origem, unidade_tributavel, incide_imposto_seletivo, marca, preco_promocional, promocao_inicio, promocao_fim, kit, modelo_id, nome_modelo, tamanho, cor, corredor, prateleira, gaveta, casas_quantidade) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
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
            stmt.setBigDecimal(14, produto.getEstoqueMinimo());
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
            stmt.setBoolean(24, produto.isKit());
            stmt.setObject(25, produto.getModeloId(), Types.INTEGER);
            stmt.setString(26, produto.getNomeModelo());
            stmt.setString(27, produto.getTamanho());
            stmt.setString(28, produto.getCor());
            stmt.setString(29, produto.getCorredor());
            stmt.setString(30, produto.getPrateleira());
            stmt.setString(31, produto.getGaveta());
            stmt.setInt(32, produto.getCasasQuantidade());
            return stmt;
        }, keyHolder);
        produto.setId(keyHolder.getKey().intValue());
        if (produto.getQuantidadeEstoque().signum() != 0) {
            movimentarEstoque(produto.getId(), produto.getQuantidadeEstoque(),
                    OrigemEstoque.de(OrigemEstoque.Tipo.CADASTRO));
        }
    }

    /** Nao mexe na quantidade em estoque, para nao desfazer uma venda feita ao mesmo tempo. */
    public void atualizar(Produto produto) {
        String sql = "UPDATE produto SET nome=?, codigo=?, preco_venda=?, custo=?, categoria=?, icms=?, ipi=?, pis=?, cofins=?, ncm=?, cfop=?, cst=?, ativo=?, estoque_minimo=?, codigo_barras=?, cest=?, origem=?, unidade_tributavel=?, incide_imposto_seletivo=?, marca=?, preco_promocional=?, promocao_inicio=?, promocao_fim=?, corredor=?, prateleira=?, gaveta=?, casas_quantidade=? WHERE id=?";
        Promocao promocao = promocaoOuVazia(produto);
        jdbcTemplate.update(sql,
                produto.getNome(), produto.getCodigo(), produto.getPrecoVenda(), produto.getCusto(),
                produto.getCategoria(), produto.getIcms(), produto.getIpi(),
                produto.getPis(), produto.getCofins(), produto.getNcm(), produto.getCfop(), produto.getCst(),
                produto.isAtivo(), produto.getEstoqueMinimo(), produto.getCodigoBarras(),
                produto.getCest(), produto.getOrigem(), produto.getUnidadeTributavel(),
                produto.getIncideImpostoSeletivo(), produto.getMarca(),
                promocao.preco(), promocao.inicio(), promocao.fim(), produto.getCorredor(), produto.getPrateleira(),
                produto.getGaveta(), produto.getCasasQuantidade(), produto.getId());
    }

    private static Promocao promocaoOuVazia(Produto produto) {
        return produto.getPromocao() == null ? new Promocao(null, null, null) : produto.getPromocao();
    }

    /**
     * Soma (ou tira, se negativo) do estoque e grava a movimentacao. E o unico metodo que muda a quantidade. Devolve 0,
     * sem mudar nada, se o estoque fosse ficar negativo.
     */
    @Transactional
    public int movimentarEstoque(int produtoId, BigDecimal quantidade, OrigemEstoque origem) {
        if (ehKit(produtoId)) {
            return movimentarKit(produtoId, quantidade, origem);
        }
        return movimentarProduto(produtoId, quantidade, origem);
    }

    private int movimentarProduto(int produtoId, BigDecimal quantidade, OrigemEstoque origem) {
        return jdbcTemplate.update("WITH p AS (UPDATE produto SET quantidade_estoque = quantidade_estoque + ? "
                        + "WHERE id = ? AND quantidade_estoque + ? >= 0 "
                        // Venda, transferencia e producao nao levam o que esta reservado; o acerto de estoque pode.
                        + "AND (NOT ? OR quantidade_estoque + ? >= (SELECT COALESCE(SUM(r.quantidade), 0) "
                        + "FROM reserva_estoque r WHERE r.produto_id = produto.id)) "
                        + "RETURNING id, quantidade_estoque, custo) "
                        + "INSERT INTO movimentacao_estoque (produto_id, tipo, quantidade, saldo, custo_unitario, "
                        + "pedido_id, devolucao_id, entrada_id, usuario_id, motivo) "
                        + "SELECT p.id, ?, ?, p.quantidade_estoque, COALESCE(CAST(? AS NUMERIC), p.custo), "
                        + "CAST(? AS INT), CAST(? AS INT), CAST(? AS INT), CAST(? AS INT), ? FROM p",
                quantidade, produtoId, quantidade, respeitaReserva(quantidade, origem), quantidade,
                origem.tipo().name(), quantidade, origem.custo(),
                origem.vendaId(), origem.devolucaoId(), origem.entradaId(), UsuarioAtual.id(), origem.motivo());
    }

    private static boolean respeitaReserva(BigDecimal quantidade, OrigemEstoque origem) {
        return quantidade.signum() < 0 && (origem.tipo() == OrigemEstoque.Tipo.VENDA
                || origem.tipo() == OrigemEstoque.Tipo.TRANSFERENCIA || origem.tipo() == OrigemEstoque.Tipo.PRODUCAO
                || origem.tipo() == OrigemEstoque.Tipo.ASSINATURA);
    }

    private boolean ehKit(int produtoId) {
        return jdbcTemplate.queryForList("SELECT kit FROM produto WHERE id = ?", Boolean.class, produtoId)
                .stream().findFirst().orElse(false);
    }

    /**
     * O kit nao tem estoque: a venda, o cancelamento e a devolucao movem os componentes. Devolve 0 se faltar algum, e
     * quem chama desfaz a transacao.
     */
    private int movimentarKit(int kitId, BigDecimal quantidade, OrigemEstoque origem) {
        String nome = jdbcTemplate.queryForObject("SELECT nome FROM produto WHERE id = ?", String.class, kitId);
        if (origem.vendaId() == null) {
            throw new IllegalArgumentException(nome + " é um kit e não tem estoque próprio. "
                    + "Movimente os produtos que o formam.");
        }
        if (origem.tipo() == OrigemEstoque.Tipo.VENDA) {
            jdbcTemplate.update("INSERT INTO item_pedido_componente (pedido_id, kit_id, produto_id, quantidade) "
                    + "SELECT ?, kit_id, produto_id, quantidade FROM componente_kit WHERE kit_id = ? "
                    + "ON CONFLICT DO NOTHING", origem.vendaId(), kitId);
        }
        OrigemEstoque doKit = origem.motivo() != null ? origem : new OrigemEstoque(origem.tipo(), origem.vendaId(),
                origem.devolucaoId(), origem.entradaId(), origem.custo(), "Kit " + nome);
        List<Map.Entry<Integer, BigDecimal>> componentes = jdbcTemplate.query("SELECT produto_id, quantidade FROM item_pedido_componente "
                        + "WHERE pedido_id = ? AND kit_id = ? ORDER BY produto_id",
                (rs, rowNum) -> Map.entry(rs.getInt(1), Quantidade.ler(rs, 2)), origem.vendaId(), kitId);
        for (Map.Entry<Integer, BigDecimal> componente : componentes) {
            BigDecimal doComponente = Quantidade.normalizar(quantidade.multiply(componente.getValue()));
            if (movimentarProduto(componente.getKey(), doComponente, doKit) == 0) {
                return 0;
            }
        }
        return componentes.isEmpty() ? 0 : 1;
    }

    /** Variacao de um modelo: liga o produto ja cadastrado ao modelo. */
    public void marcarVariacao(int id, int modeloId, String nomeModelo, String nome, String tamanho, String cor) {
        jdbcTemplate.update("UPDATE produto SET modelo_id = ?, nome_modelo = ?, nome = ?, tamanho = ?, cor = ? "
                + "WHERE id = ?", modeloId, nomeModelo, nome, tamanho, cor, id);
    }

    public List<Produto> listarVariacoes(int modeloId) {
        return jdbcTemplate.query("SELECT * FROM " + EstoqueSql.produtos() + " WHERE modelo_id = ? ORDER BY cor, id",
                MAPPER, modeloId);
    }

    public Optional<Integer> buscarModeloPorNome(String nomeModelo) {
        return jdbcTemplate.queryForList("SELECT modelo_id FROM produto WHERE modelo_id IS NOT NULL "
                + "AND LOWER(nome_modelo) = LOWER(?) ORDER BY id LIMIT 1", Integer.class, nomeModelo)
                .stream().findFirst();
    }

    public void atualizarPrecos(int id, BigDecimal precoVenda, BigDecimal custo) {
        jdbcTemplate.update("UPDATE produto SET preco_venda = ?, custo = ? WHERE id = ?", precoVenda, custo, id);
    }

    /** O custo do kit e a soma do custo dos componentes. */
    public void recalcularCustoDosKits(int componenteId) {
        jdbcTemplate.update("UPDATE produto k SET custo = (SELECT SUM(c.custo * ck.quantidade) FROM componente_kit ck "
                + "JOIN produto c ON c.id = ck.produto_id WHERE ck.kit_id = k.id) "
                + "WHERE k.id IN (SELECT kit_id FROM componente_kit WHERE produto_id = ?)", componenteId);
    }

    /** Nome de um kit ativo que usa o produto. */
    public Optional<String> buscarKitAtivoCom(int produtoId) {
        return jdbcTemplate.queryForList("SELECT k.nome FROM componente_kit ck JOIN produto k ON k.id = ck.kit_id "
                + "WHERE ck.produto_id = ? AND k.ativo ORDER BY k.nome LIMIT 1", String.class, produtoId)
                .stream().findFirst();
    }

    /** Quantidade em estoque, com o produto travado ate o fim da transacao. */
    public BigDecimal travarEstoque(int produtoId) {
        jdbcTemplate.queryForList("SELECT id FROM produto WHERE id = ? FOR UPDATE", Integer.class, produtoId);
        // Num comando novo, para enxergar o que outra venda ou transferencia acabou de gravar.
        return jdbcTemplate.queryForList("SELECT " + EstoqueSql.disponivel("p") + " FROM produto p WHERE p.id = ?",
                BigDecimal.class, produtoId).stream().findFirst().map(Quantidade::normalizar).orElse(Quantidade.ZERO);
    }

    public void atualizarCusto(int produtoId, BigDecimal custo) {
        jdbcTemplate.update("UPDATE produto SET custo = ? WHERE id = ?", custo, produtoId);
    }

    public void marcarForaDeLinha(int id, boolean fora) {
        jdbcTemplate.update("UPDATE produto SET fora_de_linha = ? WHERE id = ?", fora, id);
    }

    /** O preco por horario que valia no momento dado. */
    public Optional<BigDecimal> precoNoHorario(int id, java.time.LocalDateTime momento) {
        return Optional.ofNullable(jdbcTemplate.queryForObject("SELECT "
                + EstoqueSql.precoHorario("?", "CAST(? AS timestamp)"), BigDecimal.class,
                id, momento, momento, momento));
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
        String sql = "SELECT * FROM " + EstoqueSql.produtos() + " WHERE id=?";
        return jdbcTemplate.query(sql, MAPPER, id).stream().findFirst();
    }

    public List<Produto> listarTodos() {
        // Filtro ativo = true
        return jdbcTemplate.query("SELECT * FROM " + EstoqueSql.produtos() + " WHERE ativo = true ORDER BY nome", MAPPER);
    }

    /** Procura no nome, na referencia, na categoria, na marca, no codigo automatico e no codigo de barras inteiro. */
    public Pagina<Produto> listarPagina(boolean ativo, int page, int size, String search) {
        return listarPagina(ativo, page, size, search, "");
    }

    /** @param curva A, B, C, D ou NOVO; vazio traz todas */
    public Pagina<Produto> listarPagina(boolean ativo, int page, int size, String search, String curva) {
        String filtro = "ativo = ?";
        List<Object> parametros = new ArrayList<>(List.of(ativo));
        if (!curva.isBlank()) {
            filtro += " AND id IN (SELECT produto_id FROM curva_produto WHERE classe = ?)";
            parametros.add(curva);
        }
        if (!search.isBlank()) {
            filtro += " AND (" + BuscaSql.coluna("nome") + " OR " + BuscaSql.coluna("codigo")
                    + " OR " + BuscaSql.coluna("categoria") + " OR " + BuscaSql.coluna("marca") + " OR id = ? OR codigo_barras = ?)";
            String termo = BuscaSql.contem(search);
            parametros.addAll(List.of(termo, termo, termo, termo, BuscaSql.codigo(search), search.trim()));
        }
        return Paginador.consultar(jdbcTemplate, MAPPER, EstoqueSql.produtos(), filtro, parametros, page, size);
    }

    public List<Produto> listarInativos() {
        return jdbcTemplate.query("SELECT * FROM " + EstoqueSql.produtos() + " WHERE ativo = false ORDER BY nome", MAPPER);
    }

    public List<Produto> buscarPorNome(String nome) {
        // Filtro ativo = true
        String sql = "SELECT * FROM " + EstoqueSql.produtos() + " WHERE nome ILIKE ? AND ativo = true ORDER BY nome";
        return jdbcTemplate.query(sql, MAPPER, "%" + nome + "%");
    }

    /** Traz tambem o produto inativo, porque o codigo dele continua ocupado no banco. */
    public Optional<Produto> buscarPorCodigo(String codigo) {
        String sql = "SELECT * FROM " + EstoqueSql.produtos() + " WHERE codigo=?";
        return jdbcTemplate.query(sql, MAPPER, codigo).stream().findFirst();
    }

    /** Traz tambem o produto inativo, porque o codigo de barras dele continua ocupado no banco. */
    public Optional<Produto> buscarPorCodigoBarras(String codigoBarras) {
        String sql = "SELECT * FROM " + EstoqueSql.produtos() + " WHERE codigo_barras=?";
        return jdbcTemplate.query(sql, MAPPER, codigoBarras).stream().findFirst();
    }

    public List<Produto> listarEstoqueBaixo(int limite) {
        // Filtro ativo = true
        String sql = "SELECT * FROM " + EstoqueSql.produtos() + " WHERE estoque_disponivel <= ? AND ativo = true AND NOT kit ORDER BY estoque_disponivel ASC";
        return jdbcTemplate.query(sql, MAPPER, limite);
    }
}
