package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.EntradaNota;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class EntradaNotaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Pela chave ou, na nota digitada, pelo fornecedor com numero e serie. */
    public Optional<Integer> buscarDuplicada(String chave, String documento, String numero, String serie) {
        return jdbcTemplate.queryForList("SELECT id FROM entrada_nota WHERE chave_acesso = ? "
                + "OR (documento_fornecedor = ? AND numero = ? AND COALESCE(serie, '') = COALESCE(?, '')) LIMIT 1",
                Integer.class, chave, documento, numero, serie).stream().findFirst();
    }

    /** O produto que entrou da ultima vez com este codigo deste fornecedor. */
    public Optional<Integer> buscarProduto(String documento, String codigoFornecedor) {
        return jdbcTemplate.queryForList("SELECT i.produto_id FROM item_entrada_nota i "
                + "JOIN entrada_nota e ON i.entrada_id = e.id "
                + "WHERE e.documento_fornecedor = ? AND i.codigo_fornecedor = ? ORDER BY i.id DESC LIMIT 1",
                Integer.class, documento, codigoFornecedor).stream().findFirst();
    }

    public int inserir(EntradaNota.Pedido nota, BigDecimal valorTotal, int fornecedorId, int funcionarioId) {
        Integer id = jdbcTemplate.queryForObject("INSERT INTO entrada_nota (numero, serie, chave_acesso, fornecedor, "
                + "documento_fornecedor, data_emissao, valor_total, fornecedor_id, usuario_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) "
                + "RETURNING id", Integer.class, nota.numero(), nota.serie(), nota.chaveAcesso(), nota.fornecedor(),
                nota.documentoFornecedor(), nota.dataEmissao() == null ? null : Date.valueOf(nota.dataEmissao()),
                valorTotal, fornecedorId, funcionarioId);
        return id == null ? 0 : id;
    }

    public void inserirItem(int entradaId, int produtoId, EntradaNota.ItemPedido item) {
        EntradaNota.Tributos t = item.tributos() == null ? new EntradaNota.Tributos(BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO) : item.tributos();
        jdbcTemplate.update("INSERT INTO item_entrada_nota (entrada_id, produto_id, codigo_fornecedor, descricao, "
                + "quantidade, valor_total, base_icms, aliq_icms, valor_icms, base_st, valor_st, valor_ipi, unidade, quantidade_nota, "
                + "fator) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", entradaId, produtoId, item.codigoFornecedor(),
                item.descricao(), item.quantidade(), item.valorTotal(), t.baseIcms(), t.aliqIcms(), t.valorIcms(),
                t.baseSt(), t.valorSt(), t.valorIpi(), item.compra() == null ? null : item.compra().unidade(),
                item.compra() == null ? null : item.compra().quantidade(),
                item.compra() == null ? null : item.compra().fator());
    }

    public Optional<String> chaveDe(int entradaId) {
        return jdbcTemplate.queryForList("SELECT chave_acesso FROM entrada_nota WHERE id = ? "
                + "AND chave_acesso IS NOT NULL", String.class, entradaId).stream().findFirst();
    }

    public record ImpostosDoItem(BigDecimal quantidade, EntradaNota.Tributos tributos) {
    }

    /** Os impostos que a nota destacou, por item da entrada. */
    public Map<Integer, ImpostosDoItem> impostos(int entradaId) {
        Map<Integer, ImpostosDoItem> mapa = new HashMap<>();
        jdbcTemplate.query("SELECT * FROM item_entrada_nota WHERE entrada_id = ?", rs -> {
            mapa.put(rs.getInt("id"), new ImpostosDoItem(Quantidade.ler(rs, "quantidade"), new EntradaNota.Tributos(
                    rs.getBigDecimal("base_icms"), rs.getBigDecimal("aliq_icms"), rs.getBigDecimal("valor_icms"),
                    rs.getBigDecimal("base_st"), rs.getBigDecimal("valor_st"), rs.getBigDecimal("valor_ipi"))));
        }, entradaId);
        return mapa;
    }

    public void guardarXml(int entradaId, String xml) {
        jdbcTemplate.update("UPDATE entrada_nota SET xml = ? WHERE id = ?", xml, entradaId);
    }

    public List<EntradaNota> listar() {
        return jdbcTemplate.query("SELECT e.*, u.nome AS funcionario FROM entrada_nota e "
                + "JOIN usuario u ON e.usuario_id = u.id ORDER BY e.id DESC", (rs, rowNum) -> {
            Date emissao = rs.getDate("data_emissao");
            return new EntradaNota(rs.getInt("id"), rs.getString("numero"), rs.getString("serie"),
                    rs.getString("chave_acesso"), rs.getString("fornecedor"), rs.getString("documento_fornecedor"),
                    emissao == null ? null : emissao.toLocalDate(), rs.getTimestamp("data_entrada").toLocalDateTime(),
                    Dinheiro.ler(rs, "valor_total"), rs.getString("funcionario"), listarItens(rs.getInt("id")));
        });
    }

    private List<EntradaNota.Item> listarItens(int entradaId) {
        return jdbcTemplate.query("SELECT i.*, p.nome, p.codigo FROM item_entrada_nota i "
                + "JOIN produto p ON i.produto_id = p.id WHERE i.entrada_id = ? ORDER BY i.id",
                (rs, rowNum) -> new EntradaNota.Item(rs.getInt("produto_id"), rs.getString("nome"),
                        rs.getString("codigo"), rs.getString("codigo_fornecedor"), rs.getString("descricao"),
                        Quantidade.ler(rs, "quantidade"), Dinheiro.ler(rs, "valor_total"), rs.getString("unidade"),
                        rs.getBigDecimal("quantidade_nota"), rs.getBigDecimal("fator")), entradaId);
    }
}
