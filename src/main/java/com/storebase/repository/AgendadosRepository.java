package com.storebase.repository;

import com.storebase.model.Agendados.Formato;
import com.storebase.model.Agendados.Frequencia;
import com.storebase.model.Agendados.PastaContador;
import com.storebase.model.Agendados.Relatorio;
import com.storebase.model.Agendados.TipoRelatorio;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class AgendadosRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final RowMapper<Relatorio> mapa = (rs, n) -> new Relatorio(rs.getInt("id"), rs.getString("nome"),
            TipoRelatorio.valueOf(rs.getString("relatorio")), Formato.valueOf(rs.getString("formato")),
            rs.getString("pasta"), Frequencia.valueOf(rs.getString("frequencia")), rs.getInt("dia"),
            rs.getInt("hora"), rs.getBoolean("nomes"), rs.getBoolean("ligado"),
            rs.getObject("ultimo_envio", LocalDate.class), rs.getString("ultimo_arquivo"),
            rs.getString("ultimo_erro"));

    public List<Relatorio> relatorios() {
        return jdbcTemplate.query("SELECT * FROM relatorio_agendado ORDER BY nome, id", mapa);
    }

    public Optional<Relatorio> relatorio(int id) {
        return jdbcTemplate.query("SELECT * FROM relatorio_agendado WHERE id = ?", mapa, id).stream().findFirst();
    }

    public int inserir(Relatorio r, int criadoPor) {
        return jdbcTemplate.queryForObject("INSERT INTO relatorio_agendado (nome, relatorio, formato, pasta, "
                        + "frequencia, dia, hora, nomes, ligado, criado_por, ultimo_envio) VALUES (?, ?, ?, ?, ?, ?, ?, "
                        + "?, ?, ?, ?) RETURNING id", Integer.class, r.nome(), r.relatorio().name(),
                r.formato().name(), r.pasta(), r.frequencia().name(), r.dia(), r.hora(), r.nomes(), r.ligado(),
                criadoPor, r.ultimoEnvio());
    }

    public void atualizar(int id, Relatorio r) {
        jdbcTemplate.update("UPDATE relatorio_agendado SET nome = ?, relatorio = ?, formato = ?, pasta = ?, "
                        + "frequencia = ?, dia = ?, hora = ?, nomes = ?, ligado = ?, ultimo_envio = ?, "
                        + "ultimo_erro = NULL WHERE id = ?", r.nome(), r.relatorio().name(), r.formato().name(),
                r.pasta(), r.frequencia().name(), r.dia(), r.hora(), r.nomes(), r.ligado(), r.ultimoEnvio(), id);
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM relatorio_agendado WHERE id = ?", id);
    }

    public void enviado(int id, LocalDate dia, String arquivo) {
        jdbcTemplate.update("UPDATE relatorio_agendado SET ultimo_envio = COALESCE(?, ultimo_envio), "
                + "ultimo_arquivo = ?, ultimo_erro = NULL WHERE id = ?", dia, arquivo, id);
    }

    public void falhou(int id, String erro) {
        jdbcTemplate.update("UPDATE relatorio_agendado SET ultimo_erro = ? WHERE id = ?", cortar(erro), id);
    }

    // --- o que os relatorios de agora mostram ---

    public List<Map<String, Object>> contasAPagar() {
        return jdbcTemplate.queryForList("SELECT c.vencimento, c.descricao, f.nome AS fornecedor, c.parcela, "
                + "c.parcelas, c.valor - c.valor_pago AS saldo FROM conta_pagar c LEFT JOIN fornecedor f "
                + "ON f.id = c.fornecedor_id WHERE c.cancelada_em IS NULL AND c.valor_pago < c.valor "
                + "ORDER BY c.vencimento, c.id");
    }

    public List<Map<String, Object>> contasAReceber(boolean nomes) {
        return jdbcTemplate.queryForList("SELECT c.vencimento, " + (nomes ? "k.nome AS cliente, c.descricao, " : "")
                + "c.pedido_id AS venda, c.parcela, c.parcelas, c.valor - c.valor_pago AS saldo FROM conta_receber c "
                + "JOIN cliente k ON k.id = c.cliente_id WHERE c.cancelada_em IS NULL AND c.valor_pago < c.valor "
                + "ORDER BY c.vencimento, c.id");
    }

    // --- pasta do contador ---

    public record Contador(PastaContador pasta, int usuarioId) {
    }

    public Optional<Contador> contador() {
        return jdbcTemplate.query("SELECT * FROM configuracao_pasta_contador WHERE id = 1",
                (rs, n) -> new Contador(new PastaContador(rs.getBoolean("ligado"), rs.getString("pasta"),
                        rs.getInt("dia"), rs.getBoolean("nomes"), rs.getBoolean("xml"), rs.getString("ultimo_mes"),
                        rs.getString("ultimo_arquivo"), rs.getString("ultimo_erro")), rs.getInt("usuario_id")))
                .stream().findFirst();
    }

    public void salvarContador(PastaContador p, int usuarioId) {
        jdbcTemplate.update("INSERT INTO configuracao_pasta_contador (id, ligado, pasta, dia, nomes, xml, usuario_id) "
                        + "VALUES (1, ?, ?, ?, ?, ?, ?) ON CONFLICT (id) DO UPDATE SET ligado = EXCLUDED.ligado, "
                        + "pasta = EXCLUDED.pasta, dia = EXCLUDED.dia, nomes = EXCLUDED.nomes, xml = EXCLUDED.xml, "
                        + "usuario_id = EXCLUDED.usuario_id, ultimo_erro = NULL", p.ligado(), p.pasta(), p.dia(),
                p.nomes(), p.xml(), usuarioId);
    }

    public void contadorEnviado(String mes, String arquivo) {
        jdbcTemplate.update("UPDATE configuracao_pasta_contador SET ultimo_mes = ?, ultimo_arquivo = ?, "
                + "ultimo_erro = NULL WHERE id = 1", mes, arquivo);
    }

    public void contadorFalhou(String erro) {
        jdbcTemplate.update("UPDATE configuracao_pasta_contador SET ultimo_erro = ? WHERE id = 1", cortar(erro));
    }

    private static String cortar(String texto) {
        return texto == null || texto.length() <= 500 ? texto : texto.substring(0, 500);
    }
}
