package com.storebase.repository;

import com.storebase.model.Lixeira.Item;
import com.storebase.model.RegistroAuditoria.Entidade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

@Repository
public class LixeiraRepository {

    /** As tabelas de itens que vao junto com o registro apagado, e a coluna que aponta para ele. */
    private static final Map<Entidade, Map<String, String>> FILHOS =
            Map.of(Entidade.ORCAMENTO, Map.of("item_orcamento", "orcamento_id",
                    "orcamento_versao", "orcamento_id", "item_orcamento_versao", "orcamento_id"),
                    Entidade.TAREFA, Map.of("tarefa_participante", "tarefa_id", "tarefa_etiqueta", "tarefa_id",
                            "tarefa_item", "tarefa_id", "tarefa_comentario", "tarefa_id", "tarefa_anexo", "tarefa_id",
                            "tarefa_historico", "tarefa_id"));

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Copia o registro e os itens dele. Deve ser chamado antes de apagar, na mesma transacao. */
    public void guardar(Entidade entidade, int id, Integer usuarioId) {
        StringJoiner filhos = new StringJoiner(", ", "jsonb_build_object(", "");
        filhos.setEmptyValue("jsonb_build_object(");
        FILHOS.getOrDefault(entidade, Map.of()).forEach((tabela, coluna) -> filhos.add("'" + tabela
                + "', (SELECT COALESCE(jsonb_agg(to_jsonb(f)), '[]'::jsonb) FROM " + tabela + " f WHERE f." + coluna
                + " = t.id)"));
        jdbcTemplate.update("INSERT INTO lixeira (entidade, registro_id, descricao, dados, usuario_id) "
                + "SELECT ?, t.id, " + entidade.descricao() + ", jsonb_build_object('linha', to_jsonb(t), 'filhos', "
                + filhos + ")), ? FROM " + entidade.tabela() + " t WHERE t.id = ? "
                + "ON CONFLICT (entidade, registro_id) DO UPDATE SET descricao = EXCLUDED.descricao, "
                + "dados = EXCLUDED.dados, usuario_id = EXCLUDED.usuario_id, data = clock_timestamp()",
                entidade.name(), usuarioId, id);
    }

    public List<Item> guardados(Entidade entidade) {
        return jdbcTemplate.query("SELECT l.registro_id, l.descricao, l.data, u.nome FROM lixeira l "
                + "LEFT JOIN usuario u ON u.id = l.usuario_id WHERE l.entidade = ?", (rs, rowNum) -> new Item(entidade,
                rs.getInt("registro_id"), rs.getString("descricao"), rs.getObject("data", LocalDateTime.class),
                rs.getString("nome")), entidade.name());
    }

    /** Os que so ficaram inativos. Quem e quando vem da ultima inativacao na Auditoria. */
    public List<Item> inativos(Entidade entidade) {
        return jdbcTemplate.query("SELECT t.id, t.nome, a.data, u.nome AS quem FROM " + entidade.tabela() + " t "
                + "LEFT JOIN LATERAL (SELECT data, usuario_id FROM auditoria WHERE entidade = ? "
                + "AND registro_id = t.id::text AND acao IN ('INATIVACAO', 'EXCLUSAO') ORDER BY id DESC LIMIT 1) a "
                + "ON TRUE LEFT JOIN usuario u ON u.id = a.usuario_id WHERE t.ativo = FALSE",
                (rs, rowNum) -> new Item(entidade, rs.getInt("id"), rs.getString("nome"),
                        rs.getObject("data", LocalDateTime.class), rs.getString("quem")), entidade.name());
    }

    public boolean reativar(Entidade entidade, int id) {
        // O funcionario que volta entra de novo: os acessos abertos antes da exclusao nao valem.
        String sessao = entidade == Entidade.FUNCIONARIO ? ", versao_sessao = versao_sessao + 1" : "";
        return jdbcTemplate.update("UPDATE " + entidade.tabela() + " SET ativo = TRUE" + sessao
                + " WHERE id = ? AND ativo = FALSE", id) > 0;
    }

    public Optional<String> dados(Entidade entidade, int id) {
        return jdbcTemplate.queryForList("SELECT dados::text FROM lixeira WHERE entidade = ? AND registro_id = ? "
                + "FOR UPDATE", String.class, entidade.name(), id).stream().findFirst();
    }

    /** Regrava o registro e os itens como estavam. Colunas criadas depois ficam com o valor padrao. */
    public void regravar(Entidade entidade, int id, String dados) {
        inserir(entidade.tabela(), "SELECT ?::jsonb -> 'linha' AS linha", dados);
        FILHOS.getOrDefault(entidade, Map.of()).keySet().forEach(tabela -> inserir(tabela,
                "SELECT jsonb_array_elements(?::jsonb -> 'filhos' -> '" + tabela + "') AS linha", dados));
        jdbcTemplate.update("DELETE FROM lixeira WHERE entidade = ? AND registro_id = ?", entidade.name(), id);
    }

    private void inserir(String tabela, String origem, String dados) {
        List<String> colunas = jdbcTemplate.queryForList("SELECT attname FROM pg_attribute "
                + "WHERE attrelid = to_regclass(?) AND attnum > 0 AND NOT attisdropped "
                + "AND jsonb_exists((SELECT linha FROM (" + origem + ") o LIMIT 1), attname) ORDER BY attnum",
                String.class, tabela, dados);
        if (colunas.isEmpty()) {
            return; // registro sem itens
        }
        String lista = String.join(", ", colunas);
        jdbcTemplate.update("INSERT INTO " + tabela + " (" + lista + ") SELECT " + lista + " FROM (" + origem
                + ") o CROSS JOIN LATERAL jsonb_populate_record(NULL::" + tabela + ", o.linha)", dados);
    }
}
