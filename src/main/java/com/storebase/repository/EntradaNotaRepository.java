package com.storebase.repository;

import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.EntradaNota;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.util.List;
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
        jdbcTemplate.update("INSERT INTO item_entrada_nota (entrada_id, produto_id, codigo_fornecedor, descricao, "
                + "quantidade, valor_total) VALUES (?, ?, ?, ?, ?, ?)", entradaId, produtoId, item.codigoFornecedor(),
                item.descricao(), item.quantidade(), item.valorTotal());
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
                        rs.getInt("quantidade"), Dinheiro.ler(rs, "valor_total")), entradaId);
    }
}
