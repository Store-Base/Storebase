package com.storebase.repository;

import com.storebase.model.Pagina;
import com.storebase.model.RegistroAuditoria;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.util.BuscaSql;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import java.sql.Date;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class AuditoriaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    /** A linha do cadastro como esta no banco. */
    public record Linha(String descricao, Map<String, Object> campos) {
    }

    public Optional<Linha> ler(Entidade entidade, String id) {
        String sql = "SELECT " + entidade.descricao() + " AS descricao_registro, to_jsonb(t) AS campos FROM "
                + entidade.tabela() + " t WHERE " + entidade.chave() + " = ?";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> campos = new LinkedHashMap<>();
            objectMapper.readTree(rs.getString("campos")).properties()
                    .forEach(campo -> campos.put(campo.getKey(), objectMapper.convertValue(campo.getValue(), Object.class)));
            return new Linha(rs.getString("descricao_registro"), campos);
        }, id).stream().findFirst();
    }

    public void inserir(Integer funcionarioId, Entidade entidade, String id, String descricao, Acao acao,
                        List<Alteracao> alteracoes) {
        jdbcTemplate.update("INSERT INTO auditoria (usuario_id, entidade, registro_id, descricao, acao, alteracoes) "
                + "VALUES (?, ?, ?, ?, ?, ?::jsonb)", funcionarioId, entidade.name(), id, descricao, acao.name(),
                objectMapper.writeValueAsString(alteracoes));
    }

    /** Do mais novo para o mais antigo. */
    public Pagina<RegistroAuditoria> listar(RegistroAuditoria.Filtro filtro, int page, int size) {
        List<String> condicoes = new ArrayList<>(List.of("TRUE"));
        List<Object> parametros = new ArrayList<>();
        if (filtro.entidade() != null) {
            condicoes.add("entidade = ?");
            parametros.add(filtro.entidade().name());
        }
        if (filtro.funcionarioId() != null) {
            condicoes.add("usuario_id = ?");
            parametros.add(filtro.funcionarioId());
        }
        if (filtro.dataInicio() != null) {
            condicoes.add("DATE(data) >= ?");
            parametros.add(Date.valueOf(filtro.dataInicio()));
        }
        if (filtro.dataFim() != null) {
            condicoes.add("DATE(data) <= ?");
            parametros.add(Date.valueOf(filtro.dataFim()));
        }
        if (filtro.texto() != null && !filtro.texto().isBlank()) {
            condicoes.add(BuscaSql.coluna("descricao"));
            parametros.add(BuscaSql.contem(filtro.texto()));
        }
        String tabela = "(SELECT a.*, u.nome AS funcionario FROM auditoria a LEFT JOIN usuario u ON u.id = a.usuario_id) r";
        return Paginador.consultar(jdbcTemplate, (rs, rowNum) -> new RegistroAuditoria(rs.getLong("id"),
                rs.getObject("data", LocalDateTime.class), rs.getString("funcionario"),
                Entidade.valueOf(rs.getString("entidade")), rs.getString("registro_id"), rs.getString("descricao"),
                Acao.valueOf(rs.getString("acao")),
                List.of(objectMapper.readValue(rs.getString("alteracoes"), Alteracao[].class))),
                tabela, String.join(" AND ", condicoes), "id DESC", parametros, page, size);
    }
}
