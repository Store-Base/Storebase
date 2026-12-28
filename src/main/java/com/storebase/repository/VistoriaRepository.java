package com.storebase.repository;

import com.storebase.model.Vistoria;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;

/** As vistorias de um atendimento, identificado pela origem (como ORDEM) e pelo numero nela. */
@Repository
public class VistoriaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Vistoria> listar(String origem, int origemId) {
        return jdbcTemplate.query("SELECT v.*, u.nome AS quem FROM vistoria v JOIN usuario u ON u.id = v.criada_por "
                + "WHERE v.origem = ? AND v.origem_id = ? ORDER BY v.id", (rs, n) -> {
            Timestamp assinada = rs.getTimestamp("assinada_em");
            return new Vistoria(rs.getInt("id"), Vistoria.Momento.valueOf(rs.getString("momento")),
                    rs.getString("observacoes"), rs.getTimestamp("criada_em").toLocalDateTime(), rs.getString("quem"),
                    rs.getString("assinante"), rs.getString("assinatura"),
                    assinada == null ? null : assinada.toLocalDateTime(), List.of(), List.of());
        }, origem, origemId).stream().map(v -> v.com(itens(v.id()), fotos(v.id()))).toList();
    }

    private List<Vistoria.Item> itens(int vistoriaId) {
        return jdbcTemplate.query("SELECT * FROM vistoria_item WHERE vistoria_id = ? ORDER BY id",
                (rs, n) -> new Vistoria.Item(rs.getString("texto"),
                        Vistoria.Situacao.valueOf(rs.getString("situacao")), rs.getString("observacao")), vistoriaId);
    }

    private List<Vistoria.Foto> fotos(int vistoriaId) {
        return jdbcTemplate.query("SELECT * FROM vistoria_foto WHERE vistoria_id = ? ORDER BY id",
                (rs, n) -> new Vistoria.Foto(rs.getInt("id"), rs.getString("imagem"), rs.getString("legenda")),
                vistoriaId);
    }

    public int inserir(String origem, int origemId, Vistoria.Entrada vistoria, int usuario) {
        return jdbcTemplate.queryForObject("INSERT INTO vistoria (origem, origem_id, momento, observacoes, criada_por) "
                        + "VALUES (?, ?, ?, ?, ?) RETURNING id", Integer.class, origem, origemId,
                vistoria.momento().name(), vistoria.observacoes(), usuario);
    }

    public void atualizar(int id, Vistoria.Entrada vistoria) {
        jdbcTemplate.update("UPDATE vistoria SET momento = ?, observacoes = ? WHERE id = ?",
                vistoria.momento().name(), vistoria.observacoes(), id);
    }

    public void gravarItens(int id, List<Vistoria.Item> itens) {
        jdbcTemplate.update("DELETE FROM vistoria_item WHERE vistoria_id = ?", id);
        itens.forEach(i -> jdbcTemplate.update("INSERT INTO vistoria_item (vistoria_id, texto, situacao, observacao) "
                + "VALUES (?, ?, ?, ?)", id, i.texto(), i.situacao().name(), i.observacao()));
    }

    public void incluirFoto(int id, String imagem, String legenda) {
        jdbcTemplate.update("INSERT INTO vistoria_foto (vistoria_id, imagem, legenda) VALUES (?, ?, ?)", id, imagem,
                legenda);
    }

    public int removerFoto(int id, int fotoId) {
        return jdbcTemplate.update("DELETE FROM vistoria_foto WHERE id = ? AND vistoria_id = ?", fotoId, id);
    }

    public void assinar(int id, String assinante, String assinatura) {
        jdbcTemplate.update("UPDATE vistoria SET assinante = ?, assinatura = ?, assinada_em = clock_timestamp() "
                + "WHERE id = ?", assinante, assinatura, id);
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM vistoria WHERE id = ?", id);
    }
}
