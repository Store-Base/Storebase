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
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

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

    /** Devolve o id do registro. */
    public Long inserir(Integer funcionarioId, Entidade entidade, String id, String descricao, Acao acao,
                        List<Alteracao> alteracoes) {
        return jdbcTemplate.queryForObject("INSERT INTO auditoria (usuario_id, entidade, registro_id, descricao, "
                + "acao, alteracoes) VALUES (?, ?, ?, ?, ?, ?::jsonb) RETURNING id", Long.class, funcionarioId,
                entidade.name(), id, descricao, acao.name(), objectMapper.writeValueAsString(alteracoes));
    }

    /** Um registro gravado, com quem o fez: o que e preciso para desfazer. */
    public record Gravado(long id, LocalDateTime data, Integer usuarioId, String funcionario, Entidade entidade,
                          String registroId, String descricao, Acao acao, List<Alteracao> alteracoes) {
    }

    private static final String GRAVADOS = "SELECT a.id, a.data, a.usuario_id, u.nome, a.entidade, a.registro_id, "
            + "a.descricao, a.acao, a.alteracoes::text AS alteracoes FROM auditoria a "
            + "LEFT JOIN usuario u ON u.id = a.usuario_id ";

    private Gravado gravado(ResultSet rs, int rowNum) throws SQLException {
        return new Gravado(rs.getLong("id"), rs.getObject("data", LocalDateTime.class),
                rs.getObject("usuario_id", Integer.class), rs.getString("nome"),
                Entidade.valueOf(rs.getString("entidade")), rs.getString("registro_id"), rs.getString("descricao"),
                Acao.valueOf(rs.getString("acao")),
                List.of(objectMapper.readValue(rs.getString("alteracoes"), Alteracao[].class)));
    }

    public Optional<Gravado> buscar(long id) {
        return jdbcTemplate.query(GRAVADOS + "WHERE a.id = ?", this::gravado, id).stream().findFirst();
    }

    /** O historico de um registro, do mais antigo para o mais novo. */
    public List<Gravado> doRegistro(Entidade entidade, String registroId) {
        return jdbcTemplate.query(GRAVADOS + "WHERE a.entidade = ? AND a.registro_id = ? ORDER BY a.id",
                this::gravado, entidade.name(), registroId);
    }

    /** As mudancas nestas entidades, da mais nova para a mais antiga. */
    public List<Gravado> recentes(List<Entidade> entidades, int limite) {
        String marcas = String.join(", ", entidades.stream().map(e -> "?").toList());
        List<Object> parametros = new ArrayList<>(entidades.stream().map(Entidade::name).toList());
        parametros.add(limite);
        return jdbcTemplate.query(GRAVADOS + "WHERE a.entidade IN (" + marcas + ") ORDER BY a.id DESC LIMIT ?",
                this::gravado, parametros.toArray());
    }

    /** Volta estes campos do cadastro aos valores dados. Os outros ficam como estao. */
    public void escrever(Entidade entidade, String id, Map<String, Object> campos) {
        List<String> colunas = jdbcTemplate.queryForList("SELECT attname FROM pg_attribute "
                + "WHERE attrelid = to_regclass(?) AND attnum > 0 AND NOT attisdropped ORDER BY attnum",
                String.class, entidade.tabela());
        // So nomes de coluna que existem entram no SQL.
        String atribuicoes = colunas.stream().filter(campos::containsKey)
                .map(coluna -> coluna + " = p." + coluna).collect(Collectors.joining(", "));
        if (atribuicoes.isEmpty()) {
            throw new IllegalArgumentException("Não há o que desfazer neste registro.");
        }
        jdbcTemplate.update("UPDATE " + entidade.tabela() + " AS alvo SET " + atribuicoes
                + " FROM jsonb_populate_record(NULL::" + entidade.tabela() + ", ?::jsonb) p WHERE alvo.ctid IN "
                + "(SELECT ctid FROM " + entidade.tabela() + " WHERE " + entidade.chave() + " = ?)",
                objectMapper.writeValueAsString(campos), id);
    }

    /**
     * Os cadastros, gravados em auditoria, mais o que ja tem historico proprio: vendas, cancelamentos, devolucoes,
     * estoque e credito. Nada e copiado, entao o que aconteceu antes desta consulta existir tambem aparece. O id
     * ganha um digito por origem para nao repetir. A baixa de estoque da venda fica dentro da linha da venda.
     */
    private static final String REGISTROS = """
            (SELECT r.*, u.nome AS funcionario FROM (
                SELECT id * 10 AS id, data, usuario_id, entidade, registro_id, descricao, acao, alteracoes
                FROM auditoria
                UNION ALL
                SELECT p.id * 10 + 1, p.data, p.usuario_id, 'VENDA', p.id::text,
                    'Pedido de venda ' || lpad(p.id::text, 6, '0') || ', ' || COALESCE(c.nome, 'Avulso'), 'FINALIZADA',
                    jsonb_build_array(
                        jsonb_build_object('campo', 'valor', 'depois', p.valor_total),
                        jsonb_build_object('campo', 'forma', 'depois', CASE WHEN p.forma_pagamento = 'VARIAS'
                            THEN (SELECT string_agg(COALESCE(f.nome, g.forma_pagamento), ' + ' ORDER BY 1)
                                FROM pagamento_venda g LEFT JOIN forma_pagamento f ON f.codigo = g.forma_pagamento
                                WHERE g.pedido_id = p.id)
                            ELSE COALESCE((SELECT f.nome FROM forma_pagamento f
                                WHERE f.codigo = p.forma_pagamento), p.forma_pagamento) END),
                        jsonb_build_object('campo', 'itens', 'depois', (SELECT string_agg(i.quantidade || 'x ' || pr.nome,
                            ', ' ORDER BY pr.nome) FROM item_pedido i JOIN produto pr ON pr.id = i.produto_id
                            WHERE i.pedido_id = p.id)))
                FROM pedido p LEFT JOIN cliente c ON c.id = p.cliente_id
                UNION ALL
                SELECT p.id * 10 + 2, p.cancelada_em, p.cancelada_por, 'VENDA', p.id::text,
                    'Pedido de venda ' || lpad(p.id::text, 6, '0') || ', ' || COALESCE(c.nome, 'Avulso'), 'CANCELADA',
                    jsonb_build_array(
                        jsonb_build_object('campo', 'valor', 'depois', p.valor_total),
                        jsonb_build_object('campo', 'motivo', 'depois', p.motivo_cancelamento))
                FROM pedido p LEFT JOIN cliente c ON c.id = p.cliente_id WHERE p.cancelada_em IS NOT NULL
                UNION ALL
                SELECT d.id * 10 + 3, d.data, d.usuario_id, 'VENDA', d.pedido_id::text,
                    'Pedido de venda ' || lpad(d.pedido_id::text, 6, '0') || ', ' || COALESCE(c.nome, 'Avulso'), 'DEVOLVIDA',
                    jsonb_build_array(
                        jsonb_build_object('campo', 'valor', 'depois',
                            d.valor_dinheiro + d.valor_credito + d.valor_abatido),
                        jsonb_build_object('campo', 'itens', 'depois', (SELECT string_agg(i.quantidade || 'x ' || pr.nome
                            || CASE WHEN i.voltou_estoque THEN '' ELSE ' (não voltou ao estoque)' END,
                            ', ' ORDER BY pr.nome) FROM item_devolucao i JOIN produto pr ON pr.id = i.produto_id
                            WHERE i.devolucao_id = d.id)),
                        jsonb_build_object('campo', 'motivo', 'depois', d.motivo))
                FROM devolucao d LEFT JOIN cliente c ON c.id = d.cliente_id
                UNION ALL
                SELECT m.id * 10 + 4, m.data, m.usuario_id, 'ESTOQUE', m.produto_id::text, pr.nome,
                    CASE WHEN m.tipo = 'TRANSFERENCIA' THEN 'TRANSFERENCIA'
                        WHEN m.tipo IN ('AJUSTE', 'EDICAO') THEN 'AJUSTE'
                        WHEN m.quantidade < 0 THEN 'SAIDA' ELSE 'ENTRADA' END,
                    jsonb_build_array(
                        jsonb_build_object('campo', 'quantidade', 'depois', m.quantidade),
                        -- a transferencia entre lojas, das versoes anteriores, nao mudava o total
                        jsonb_build_object('campo', 'estoque_total',
                            'antes', CASE WHEN m.transferencia_id IS NOT NULL THEN NULL ELSE m.saldo - m.quantidade END,
                            'depois', CASE WHEN m.transferencia_id IS NOT NULL THEN NULL ELSE m.saldo END),
                        jsonb_build_object('campo', 'motivo', 'depois', COALESCE(m.motivo,
                            CASE m.tipo WHEN 'CADASTRO' THEN 'Cadastro do produto' WHEN 'ENTRADA_NOTA' THEN
                                'Entrada por nota' END)))
                FROM movimentacao_estoque m JOIN produto pr ON pr.id = m.produto_id
                WHERE m.tipo NOT IN ('INICIAL', 'VENDA', 'CANCELAMENTO', 'DEVOLUCAO')
                UNION ALL
                SELECT m.id * 10 + 5, m.data, m.usuario_id, 'CREDITO', m.cliente_id::text, c.nome,
                    CASE WHEN m.valor < 0 THEN 'SAIDA' ELSE 'ENTRADA' END,
                    jsonb_build_array(
                        jsonb_build_object('campo', 'valor', 'depois', abs(m.valor)),
                        jsonb_build_object('campo', 'motivo', 'depois', concat_ws(': ',
                            CASE m.tipo WHEN 'VENDA' THEN 'Usado na venda ' || lpad(m.pedido_id::text, 6, '0')
                                WHEN 'DEVOLUCAO' THEN 'Devolução da venda ' || lpad(m.pedido_id::text, 6, '0')
                                WHEN 'CANCELAMENTO' THEN 'Cancelamento da venda ' || lpad(m.pedido_id::text, 6, '0')
                                ELSE 'Lançado à mão' END,
                            m.observacao)))
                FROM movimento_credito m JOIN cliente c ON c.id = m.cliente_id
                UNION ALL
                SELECT a.id * 10 + 6, a.data, a.solicitante_id, 'AUTORIZACAO', a.id::text,
                    CASE a.acao WHEN 'DESCONTO' THEN 'Desconto acima do limite'
                        WHEN 'CANCELAR_VENDA' THEN 'Cancelamento de venda registrada'
                        WHEN 'CANCELAR_ITEM' THEN 'Retirada de item da venda'
                        ELSE 'Cancelamento de venda não finalizada' END
                        || COALESCE(', venda ' || lpad(a.pedido_id::text, 6, '0'), ''), 'AUTORIZADA',
                    jsonb_build_array(
                        jsonb_build_object('campo', 'autorizador', 'depois', g.nome),
                        jsonb_build_object('campo', 'motivo', 'depois', a.motivo),
                        jsonb_build_object('campo', 'detalhe', 'depois', a.detalhe))
                FROM autorizacao a JOIN usuario g ON g.id = a.autorizador_id
                UNION ALL
                SELECT l.id * 10 + 7, l.decidida_em, l.solicitante_id, 'LIBERACAO', l.id::text,
                    CASE l.tipo WHEN 'ABAIXO_CUSTO' THEN 'Venda abaixo do custo'
                        WHEN 'INADIMPLENCIA' THEN 'Cliente com conta vencida'
                        WHEN 'LIMITE_CANCELAMENTOS' THEN 'Limite de cancelamentos'
                        WHEN 'LIMITE_DESCONTO' THEN 'Limite de desconto'
                        ELSE 'Limite de sangria' END,
                    CASE WHEN l.situacao = 'NEGADA' THEN 'NEGADA' ELSE 'AUTORIZADA' END,
                    jsonb_build_array(
                        jsonb_build_object('campo', 'autorizador', 'depois', g.nome),
                        jsonb_build_object('campo', 'motivo', 'depois', l.motivo),
                        jsonb_build_object('campo', 'resposta', 'depois', l.resposta),
                        jsonb_build_object('campo', 'detalhe', 'depois', l.descricao))
                FROM liberacao l JOIN usuario g ON g.id = l.decidida_por
                UNION ALL
                SELECT a.id * 10 + 8, a.quando, a.usuario_id, 'ACESSO', a.cliente_id::text, a.nome, 'ABERTURA',
                    jsonb_build_array(jsonb_build_object('campo', 'tela', 'depois', a.tela))
                FROM acesso_dado a
            ) r LEFT JOIN usuario u ON u.id = r.usuario_id) registros""";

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
        return Paginador.consultar(jdbcTemplate, (rs, rowNum) -> new RegistroAuditoria(rs.getLong("id"),
                rs.getObject("data", LocalDateTime.class), rs.getString("funcionario"),
                Entidade.valueOf(rs.getString("entidade")), rs.getString("registro_id"), rs.getString("descricao"),
                Acao.valueOf(rs.getString("acao")),
                List.of(objectMapper.readValue(rs.getString("alteracoes"), Alteracao[].class))),
                REGISTROS, String.join(" AND ", condicoes), "data DESC, id DESC", parametros, page, size);
    }
}
