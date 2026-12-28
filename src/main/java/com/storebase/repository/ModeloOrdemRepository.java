package com.storebase.repository;

import com.storebase.model.ModeloOrdem;
import com.storebase.model.OrdemServico;
import com.storebase.util.Dinheiro;
import com.storebase.util.Quantidade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ModeloOrdemRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<ModeloOrdem> MAPPER = (rs, n) -> new ModeloOrdem(rs.getInt("id"),
            rs.getString("nome"), rs.getString("equipamento"), rs.getString("defeito"), rs.getString("servico"),
            rs.getObject("garantia_dias", Integer.class), List.of(), List.of(), List.of());

    public List<ModeloOrdem> listar() {
        return jdbcTemplate.query("SELECT * FROM modelo_ordem WHERE ativo ORDER BY nome", MAPPER).stream()
                .map(this::completar).toList();
    }

    public Optional<ModeloOrdem> buscar(int id) {
        return jdbcTemplate.query("SELECT * FROM modelo_ordem WHERE id = ? AND ativo", MAPPER, id).stream()
                .findFirst().map(this::completar);
    }

    private ModeloOrdem completar(ModeloOrdem modelo) {
        return modelo.com(
                jdbcTemplate.query("SELECT i.produto_id, p.nome, i.quantidade, p.preco_venda FROM modelo_ordem_peca i "
                                + "JOIN produto p ON p.id = i.produto_id WHERE i.modelo_id = ? ORDER BY p.nome",
                        (rs, n) -> new ModeloOrdem.Peca(rs.getInt("produto_id"), rs.getString("nome"),
                                Quantidade.ler(rs, "quantidade"), Dinheiro.ler(rs, "preco_venda")), modelo.id()),
                jdbcTemplate.query("SELECT * FROM modelo_ordem_servico WHERE modelo_id = ? ORDER BY id",
                        (rs, n) -> new OrdemServico.ItemServico(rs.getObject("servico_id", Integer.class),
                                rs.getString("descricao"), rs.getInt("quantidade"),
                                Dinheiro.ler(rs, "preco_unitario"), rs.getString("codigo"),
                                rs.getBigDecimal("aliquota_iss")), modelo.id()),
                jdbcTemplate.queryForList("SELECT texto FROM modelo_ordem_conferencia WHERE modelo_id = ? ORDER BY id",
                        String.class, modelo.id()));
    }

    public boolean nomeUsado(String nome, int menos) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM modelo_ordem "
                + "WHERE ativo AND LOWER(nome) = LOWER(?) AND id <> ?)", Boolean.class, nome, menos));
    }

    public int inserir(ModeloOrdem m) {
        return jdbcTemplate.queryForObject("INSERT INTO modelo_ordem (nome, equipamento, defeito, servico, "
                        + "garantia_dias) VALUES (?, ?, ?, ?, ?) RETURNING id", Integer.class, m.nome(),
                m.equipamento(), m.defeito(), m.servico(), m.garantiaDias());
    }

    public int atualizar(int id, ModeloOrdem m) {
        return jdbcTemplate.update("UPDATE modelo_ordem SET nome = ?, equipamento = ?, defeito = ?, servico = ?, "
                        + "garantia_dias = ? WHERE id = ? AND ativo", m.nome(), m.equipamento(), m.defeito(),
                m.servico(), m.garantiaDias(), id);
    }

    public void gravarItens(int id, ModeloOrdem m) {
        jdbcTemplate.update("DELETE FROM modelo_ordem_peca WHERE modelo_id = ?", id);
        jdbcTemplate.update("DELETE FROM modelo_ordem_servico WHERE modelo_id = ?", id);
        jdbcTemplate.update("DELETE FROM modelo_ordem_conferencia WHERE modelo_id = ?", id);
        m.itens().forEach(peca -> jdbcTemplate.update("INSERT INTO modelo_ordem_peca (modelo_id, produto_id, "
                + "quantidade) VALUES (?, ?, ?)", id, peca.produtoId(), peca.quantidade()));
        m.servicos().forEach(s -> jdbcTemplate.update("INSERT INTO modelo_ordem_servico (modelo_id, servico_id, "
                        + "descricao, quantidade, preco_unitario, codigo, aliquota_iss) VALUES (?, ?, ?, ?, ?, ?, ?)",
                id, s.servicoId(), s.descricao(), s.quantidade(), s.precoUnitario(), s.codigo(), s.aliquotaIss()));
        m.conferencia().forEach(texto -> jdbcTemplate.update(
                "INSERT INTO modelo_ordem_conferencia (modelo_id, texto) VALUES (?, ?)", id, texto));
    }

    public int desativar(int id) {
        return jdbcTemplate.update("UPDATE modelo_ordem SET ativo = FALSE WHERE id = ? AND ativo", id);
    }

    // --- a lista de conferencia de cada ordem ---

    public List<ModeloOrdem.Conferencia> conferencia(int ordemId) {
        return jdbcTemplate.query("SELECT c.id, c.texto, c.feito_em, u.nome FROM conferencia_ordem c "
                        + "LEFT JOIN usuario u ON u.id = c.feito_por WHERE c.ordem_id = ? ORDER BY c.id",
                (rs, n) -> new ModeloOrdem.Conferencia(rs.getInt("id"), rs.getString("texto"),
                        rs.getTimestamp("feito_em") == null ? null : rs.getTimestamp("feito_em").toLocalDateTime(),
                        rs.getString("nome")), ordemId);
    }

    public void incluirConferencia(int ordemId, String texto) {
        jdbcTemplate.update("INSERT INTO conferencia_ordem (ordem_id, texto) VALUES (?, ?)", ordemId, texto);
    }

    /** @param quem nulo desmarca */
    public int marcarConferencia(int ordemId, int id, Integer quem) {
        return jdbcTemplate.update("UPDATE conferencia_ordem SET feito_por = ?, feito_em = CASE WHEN ?::int IS NULL "
                + "THEN NULL ELSE clock_timestamp() END WHERE id = ? AND ordem_id = ?", quem, quem, id, ordemId);
    }

    public int removerConferencia(int ordemId, int id) {
        return jdbcTemplate.update("DELETE FROM conferencia_ordem WHERE id = ? AND ordem_id = ?", id, ordemId);
    }
}
