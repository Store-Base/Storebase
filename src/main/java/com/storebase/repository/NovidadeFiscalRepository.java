package com.storebase.repository;

import com.storebase.model.Simulador.NovaNovidade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class NovidadeFiscalRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public record Linha(int id, String codigo, String titulo, String resumo, LocalDate vigencia, String fonte,
                        String url, boolean oficial, LocalDate conferidoEm, String afeta, LocalDate prazo,
                        String prazoTitulo, boolean naAgenda) {
    }

    private static final String LER = "SELECT n.*, EXISTS (SELECT 1 FROM tarefa t WHERE t.id = n.tarefa_id) "
            + "AS na_agenda FROM novidade_fiscal n ";

    public List<Linha> listar() {
        return consultar(LER + "ORDER BY n.vigencia DESC NULLS LAST, n.id DESC");
    }

    public Optional<Linha> buscar(int id) {
        return consultar(LER + "WHERE n.id = ?", id).stream().findFirst();
    }

    private List<Linha> consultar(String sql, Object... argumentos) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> new Linha(rs.getInt("id"), rs.getString("codigo"),
                rs.getString("titulo"), rs.getString("resumo"), rs.getObject("vigencia", LocalDate.class),
                rs.getString("fonte"), rs.getString("url"), rs.getBoolean("oficial"),
                rs.getObject("conferido_em", LocalDate.class), rs.getString("afeta"),
                rs.getObject("prazo", LocalDate.class), rs.getString("prazo_titulo"), rs.getBoolean("na_agenda")),
                argumentos);
    }

    /** O que a propria empresa anota: sem codigo e nunca marcado como fonte oficial. */
    public int inserir(NovaNovidade n) {
        return jdbcTemplate.queryForObject("INSERT INTO novidade_fiscal (titulo, resumo, vigencia, fonte, url, "
                + "conferido_em, prazo, prazo_titulo) VALUES (?, ?, ?, ?, ?, CURRENT_DATE, ?, ?) RETURNING id",
                Integer.class, n.titulo(), n.resumo(), n.vigencia(), n.fonte(), n.url(), n.prazo(),
                n.prazo() == null ? null : n.titulo().substring(0, Math.min(120, n.titulo().length())));
    }

    public int excluirDaEmpresa(int id) {
        return jdbcTemplate.update("DELETE FROM novidade_fiscal WHERE id = ? AND codigo IS NULL", id);
    }

    public void ligarTarefa(int id, int tarefaId) {
        jdbcTemplate.update("UPDATE novidade_fiscal SET tarefa_id = ? WHERE id = ?", tarefaId, id);
    }

    public int contarProdutos(boolean soSemNcm) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM produto p WHERE p.ativo"
                + (soSemNcm ? " AND (p.ncm IS NULL OR p.ncm !~ '^[0-9]{8}$')" : ""), Integer.class);
    }

    public int contarRegras() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM matriz_tributaria", Integer.class);
    }

    public int contarEmpresasClientes() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM cliente WHERE ativo AND length("
                + "regexp_replace(cpf, '[^0-9A-Za-z]', '', 'g')) = 14", Integer.class);
    }
}
