package com.storebase.repository;

import com.storebase.model.Agenda.Vinculo;
import com.storebase.model.Quadro.Anexo;
import com.storebase.model.Quadro.Automacoes;
import com.storebase.model.Quadro.Cartao;
import com.storebase.model.Quadro.Coluna;
import com.storebase.model.Quadro.Comentario;
import com.storebase.model.Quadro.Entrada;
import com.storebase.model.Quadro.Etiqueta;
import com.storebase.model.Quadro.Item;
import com.storebase.model.Quadro.Prioridade;
import com.storebase.model.Quadro.Registro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** As tarefas vistas como cartoes, com tudo o que so o quadro tem. */
@Repository
public class QuadroRepository {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AgendaRepository agenda;

    public record Arquivo(String nome, byte[] conteudo) {
    }

    // --- colunas e etiquetas ---

    public List<Coluna> colunas() {
        return jdbc.query("SELECT * FROM quadro_coluna ORDER BY ordem, id", (rs, n) -> new Coluna(rs.getInt("id"),
                rs.getString("nome"), rs.getString("cor"), rs.getInt("ordem"), rs.getObject("limite", Integer.class),
                rs.getBoolean("conclui")));
    }

    public int inserirColuna(String nome, String cor, Integer limite, boolean conclui) {
        return jdbc.queryForObject("INSERT INTO quadro_coluna (nome, cor, ordem, limite, conclui) VALUES (?, ?, "
                + "(SELECT COALESCE(MAX(ordem), 0) + 1 FROM quadro_coluna), ?, ?) RETURNING id", Integer.class,
                nome, cor, limite, conclui);
    }

    public void atualizarColuna(int id, String nome, String cor, Integer limite, boolean conclui) {
        jdbc.update("UPDATE quadro_coluna SET nome = ?, cor = ?, limite = ?, conclui = ? WHERE id = ?", nome, cor,
                limite, conclui, id);
    }

    public void ordenarColuna(int id, int ordem) {
        jdbc.update("UPDATE quadro_coluna SET ordem = ? WHERE id = ?", ordem, id);
    }

    public void excluirColuna(int id, int destino) {
        jdbc.update("UPDATE tarefa SET coluna_id = ? WHERE coluna_id = ?", destino, id);
        jdbc.update("DELETE FROM quadro_coluna WHERE id = ?", id);
    }

    public List<Etiqueta> etiquetas() {
        return jdbc.query("SELECT * FROM quadro_etiqueta ORDER BY LOWER(nome)",
                (rs, n) -> new Etiqueta(rs.getInt("id"), rs.getString("nome"), rs.getString("cor")));
    }

    public int inserirEtiqueta(String nome, String cor) {
        return jdbc.queryForObject("INSERT INTO quadro_etiqueta (nome, cor) VALUES (?, ?) RETURNING id",
                Integer.class, nome, cor);
    }

    public void atualizarEtiqueta(int id, String nome, String cor) {
        jdbc.update("UPDATE quadro_etiqueta SET nome = ?, cor = ? WHERE id = ?", nome, cor, id);
    }

    public void excluirEtiqueta(int id) {
        jdbc.update("DELETE FROM tarefa_etiqueta WHERE etiqueta_id = ?", id);
        jdbc.update("DELETE FROM quadro_etiqueta WHERE id = ?", id);
    }

    /**
     * Deixa cada cartao numa coluna que combina com ele: a tarefa concluida pela Agenda vai para a coluna que conclui,
     * a reaberta volta, e a que nasceu fora do quadro entra na primeira.
     */
    public void arrumar() {
        jdbc.update("UPDATE tarefa t SET coluna_id = (SELECT c.id FROM quadro_coluna c "
                + "WHERE c.conclui = (t.concluida_em IS NOT NULL) ORDER BY c.ordem, c.id LIMIT 1) "
                + "WHERE NOT EXISTS (SELECT 1 FROM quadro_coluna c WHERE c.id = t.coluna_id "
                + "AND c.conclui = (t.concluida_em IS NOT NULL))");
    }

    // --- cartoes ---

    private static final String SELECT = """
            SELECT t.*, r.nome AS responsavel,
              ARRAY(SELECT usuario_id FROM tarefa_participante p WHERE p.tarefa_id = t.id ORDER BY 1) AS pessoas,
              ARRAY(SELECT etiqueta_id FROM tarefa_etiqueta e WHERE e.tarefa_id = t.id ORDER BY 1) AS etiquetas,
              (SELECT COUNT(*) FROM tarefa_item i WHERE i.tarefa_id = t.id) AS itens,
              (SELECT COUNT(*) FROM tarefa_item i WHERE i.tarefa_id = t.id AND i.feito) AS feitos,
              (SELECT COUNT(*) FROM tarefa_comentario c WHERE c.tarefa_id = t.id) AS comentarios,
              (SELECT COUNT(*) FROM tarefa_anexo a WHERE a.tarefa_id = t.id) AS anexos,
              (SELECT n.url FROM tarefa_notion n WHERE n.tarefa_id = t.id AND NOT n.removida) AS notion,
              EXISTS (SELECT 1 FROM tarefa_google g WHERE g.tarefa_id = t.id AND g.usuario_id = ?
                      AND NOT g.removida) AS google
            FROM tarefa t JOIN usuario r ON r.id = t.responsavel_id
            """;

    /**
     * @param usuario quem esta olhando
     * @param todos   falso: so os cartoes que a pessoa faz ou criou
     */
    public List<Cartao> cartoes(int usuario, boolean todos) {
        return consultar("WHERE ? OR ? IN (t.responsavel_id, t.criada_por) OR EXISTS (SELECT 1 FROM "
                + "tarefa_participante p WHERE p.tarefa_id = t.id AND p.usuario_id = ?) "
                + "ORDER BY t.posicao, t.id", usuario, todos, usuario, usuario);
    }

    public Optional<Cartao> cartao(int id, int usuario) {
        return consultar("WHERE t.id = ?", usuario, id).stream().findFirst();
    }

    private List<Cartao> consultar(String resto, int usuario, Object... valores) {
        Object[] parametros = new Object[valores.length + 1];
        parametros[0] = usuario;
        System.arraycopy(valores, 0, parametros, 1, valores.length);
        return jdbc.query(SELECT + resto, (rs, n) -> {
            String tipo = rs.getString("vinculo_tipo");
            Vinculo vinculo = tipo == null ? null : Vinculo.valueOf(tipo);
            Integer vinculoId = rs.getObject("vinculo_id", Integer.class);
            return new Cartao(rs.getInt("id"), rs.getString("titulo"), rs.getString("descricao"),
                    rs.getInt("coluna_id"), rs.getDouble("posicao"), Prioridade.valueOf(rs.getString("prioridade")),
                    rs.getInt("responsavel_id"), rs.getString("responsavel"),
                    Arrays.asList((Integer[]) rs.getArray("pessoas").getArray()), rs.getInt("criada_por"),
                    rs.getObject("data", LocalDate.class), rs.getObject("hora", LocalTime.class),
                    rs.getObject("lembrete_minutos", Integer.class), vinculo, vinculoId,
                    vinculo == null ? null : agenda.nomeDoVinculo(vinculo, vinculoId).orElse(null),
                    Arrays.asList((Integer[]) rs.getArray("etiquetas").getArray()), rs.getInt("itens"),
                    rs.getInt("feitos"), rs.getInt("comentarios"), rs.getInt("anexos"),
                    rs.getObject("concluida_em") != null, rs.getObject("concluida_em", LocalDateTime.class),
                    rs.getString("notion"), rs.getBoolean("google"));
        }, parametros);
    }

    /** Entra no fim da coluna. A conclusao e acertada por {@link #mover}. */
    public int inserir(Entrada e, int criadaPor) {
        return jdbc.queryForObject("INSERT INTO tarefa (titulo, descricao, responsavel_id, criada_por, data, hora, "
                + "lembrete_minutos, vinculo_tipo, vinculo_id, prioridade, coluna_id, posicao) VALUES (?, ?, ?, ?, ?, "
                + "?, ?, ?, ?, ?, ?, (SELECT COALESCE(MAX(posicao), 0) + 1 FROM tarefa)) RETURNING id", Integer.class,
                e.titulo(), e.descricao(), e.responsavelId(), criadaPor, e.data(), e.hora(), e.lembreteMinutos(),
                e.vinculoTipo() == null ? null : e.vinculoTipo().name(), e.vinculoId(), e.prioridade().name(),
                e.colunaId());
    }

    public void atualizar(int id, Entrada e) {
        jdbc.update("UPDATE tarefa SET titulo = ?, descricao = ?, responsavel_id = ?, data = ?, hora = ?, "
                + "lembrete_minutos = ?, vinculo_tipo = ?, vinculo_id = ?, prioridade = ?, "
                + "alterada_em = clock_timestamp() WHERE id = ?", e.titulo(), e.descricao(), e.responsavelId(),
                e.data(), e.hora(), e.lembreteMinutos(), e.vinculoTipo() == null ? null : e.vinculoTipo().name(),
                e.vinculoId(), e.prioridade().name(), id);
    }

    public void definirPessoas(int id, List<Integer> pessoas) {
        jdbc.update("DELETE FROM tarefa_participante WHERE tarefa_id = ?", id);
        pessoas.forEach(p -> jdbc.update("INSERT INTO tarefa_participante VALUES (?, ?)", id, p));
    }

    public void definirEtiquetas(int id, List<Integer> etiquetas) {
        jdbc.update("DELETE FROM tarefa_etiqueta WHERE tarefa_id = ?", id);
        etiquetas.forEach(e -> jdbc.update("INSERT INTO tarefa_etiqueta SELECT ?, id FROM quadro_etiqueta "
                + "WHERE id = ?", id, e));
    }

    /** Poe o cartao na coluna, antes de outro ou no fim, e conclui ou reabre conforme a coluna. */
    public void mover(int id, Coluna coluna, Integer antesDe, Integer quem) {
        Double depois = antesDe == null ? null : jdbc.queryForList("SELECT posicao FROM tarefa WHERE id = ? "
                + "AND coluna_id = ?", Double.class, antesDe, coluna.id()).stream().findFirst().orElse(null);
        double posicao;
        if (depois == null) {
            posicao = jdbc.queryForObject("SELECT COALESCE(MAX(posicao), 0) + 1 FROM tarefa WHERE id <> ?",
                    Double.class, id);
        } else {
            Double anterior = jdbc.queryForObject("SELECT MAX(posicao) FROM tarefa WHERE coluna_id = ? AND id <> ? "
                    + "AND posicao < ?", Double.class, coluna.id(), id, depois);
            posicao = anterior == null ? depois - 1 : (anterior + depois) / 2;
        }
        // Mudar so a ordem nao conta como alteracao para a sincronizacao.
        jdbc.update("UPDATE tarefa SET posicao = ?, alterada_em = CASE WHEN coluna_id IS DISTINCT FROM ? "
                + "THEN clock_timestamp() ELSE alterada_em END, coluna_id = ? WHERE id = ?", posicao, coluna.id(),
                coluna.id(), id);
        if (coluna.conclui()) {
            jdbc.update("UPDATE tarefa SET concluida_em = clock_timestamp(), concluida_por = ? "
                    + "WHERE id = ? AND concluida_em IS NULL", quem, id);
        } else {
            jdbc.update("UPDATE tarefa SET concluida_em = NULL, concluida_por = NULL WHERE id = ?", id);
        }
    }

    // --- dentro do cartao ---

    public List<Item> itens(int tarefa) {
        return jdbc.query("SELECT * FROM tarefa_item WHERE tarefa_id = ? ORDER BY id",
                (rs, n) -> new Item(rs.getInt("id"), rs.getString("texto"), rs.getBoolean("feito")), tarefa);
    }

    public void inserirItem(int tarefa, String texto) {
        jdbc.update("INSERT INTO tarefa_item (tarefa_id, texto) VALUES (?, ?)", tarefa, texto);
    }

    public void marcarItem(int tarefa, int item, boolean feito) {
        jdbc.update("UPDATE tarefa_item SET feito = ? WHERE id = ? AND tarefa_id = ?", feito, item, tarefa);
    }

    public void excluirItem(int tarefa, int item) {
        jdbc.update("DELETE FROM tarefa_item WHERE id = ? AND tarefa_id = ?", item, tarefa);
    }

    public List<Comentario> comentarios(int tarefa) {
        return jdbc.query("SELECT c.*, u.nome FROM tarefa_comentario c JOIN usuario u ON u.id = c.usuario_id "
                + "WHERE tarefa_id = ? ORDER BY c.id", (rs, n) -> new Comentario(rs.getInt("id"),
                rs.getInt("usuario_id"), rs.getString("nome"), rs.getObject("data", LocalDateTime.class),
                rs.getString("texto")), tarefa);
    }

    public void comentar(int tarefa, int usuario, String texto) {
        jdbc.update("INSERT INTO tarefa_comentario (tarefa_id, usuario_id, texto) VALUES (?, ?, ?)", tarefa, usuario,
                texto);
    }

    /** @param autor nulo para apagar o de qualquer pessoa */
    public boolean excluirComentario(int tarefa, int comentario, Integer autor) {
        return jdbc.update("DELETE FROM tarefa_comentario WHERE id = ? AND tarefa_id = ? "
                + "AND (?::int IS NULL OR usuario_id = ?)", comentario, tarefa, autor, autor) > 0;
    }

    public List<Anexo> anexos(int tarefa) {
        return jdbc.query("SELECT a.id, a.nome, a.tamanho, a.data, u.nome AS autor FROM tarefa_anexo a "
                + "JOIN usuario u ON u.id = a.usuario_id WHERE tarefa_id = ? ORDER BY a.id", (rs, n) -> new Anexo(
                rs.getInt("id"), rs.getString("nome"), rs.getInt("tamanho"), rs.getString("autor"),
                rs.getObject("data", LocalDateTime.class)), tarefa);
    }

    public void anexar(int tarefa, int usuario, String nome, byte[] conteudo) {
        jdbc.update("INSERT INTO tarefa_anexo (tarefa_id, usuario_id, nome, tamanho, conteudo) "
                + "VALUES (?, ?, ?, ?, ?)", tarefa, usuario, nome, conteudo.length, conteudo);
    }

    public Optional<Arquivo> arquivo(int tarefa, int anexo) {
        return jdbc.query("SELECT nome, conteudo FROM tarefa_anexo WHERE id = ? AND tarefa_id = ?",
                (rs, n) -> new Arquivo(rs.getString("nome"), rs.getBytes("conteudo")), anexo, tarefa).stream()
                .findFirst();
    }

    public void excluirAnexo(int tarefa, int anexo) {
        jdbc.update("DELETE FROM tarefa_anexo WHERE id = ? AND tarefa_id = ?", anexo, tarefa);
    }

    public List<Registro> historico(int tarefa) {
        return jdbc.query("SELECT h.data, h.texto, u.nome FROM tarefa_historico h LEFT JOIN usuario u "
                + "ON u.id = h.usuario_id WHERE tarefa_id = ? ORDER BY h.id DESC LIMIT 50", (rs, n) -> new Registro(
                rs.getString("nome"), rs.getObject("data", LocalDateTime.class), rs.getString("texto")), tarefa);
    }

    public void registrar(int tarefa, Integer usuario, String texto) {
        jdbc.update("INSERT INTO tarefa_historico (tarefa_id, usuario_id, texto) VALUES (?, ?, ?)", tarefa, usuario,
                texto.length() > 600 ? texto.substring(0, 600) : texto);
    }

    // --- automacoes ---

    public Automacoes automacoes() {
        return jdbc.query("SELECT * FROM configuracao_quadro", (rs, n) -> new Automacoes(
                rs.getBoolean("concluir_os"), rs.getBoolean("concluir_conta"), rs.getBoolean("concluir_pedido"),
                rs.getBoolean("concluir_checklist"), rs.getBoolean("cartao_para_os"))).stream().findFirst()
                .orElse(new Automacoes(true, true, true, false, false));
    }

    /** os_desde marca a partir de quando as ordens novas viram cartao. */
    public void salvarAutomacoes(Automacoes a) {
        jdbc.update("INSERT INTO configuracao_quadro VALUES (1, ?, ?, ?, ?, ?, CASE WHEN ? THEN clock_timestamp() "
                + "END) ON CONFLICT (id) DO UPDATE SET concluir_os = EXCLUDED.concluir_os, "
                + "concluir_conta = EXCLUDED.concluir_conta, concluir_pedido = EXCLUDED.concluir_pedido, "
                + "concluir_checklist = EXCLUDED.concluir_checklist, cartao_para_os = EXCLUDED.cartao_para_os, "
                + "os_desde = CASE WHEN EXCLUDED.cartao_para_os THEN COALESCE(configuracao_quadro.os_desde, "
                + "EXCLUDED.os_desde) END", a.concluirOs(), a.concluirConta(), a.concluirPedido(),
                a.concluirChecklist(), a.cartaoParaOs(), a.cartaoParaOs());
    }

    /**
     * Cartoes abertos cuja regra ja se cumpriu e ainda nao agiu. Marca cada um, para nao repetir.
     *
     * @param regra OS, PAGAR, RECEBER, PEDIDO ou LISTA
     */
    public List<Integer> aConcluir(String regra) {
        String condicao = switch (regra) {
            case "OS" -> "t.vinculo_tipo = 'ORDEM_SERVICO' AND EXISTS (SELECT 1 FROM ordem_servico o "
                    + "WHERE o.id = t.vinculo_id AND o.status = 'ENTREGUE')";
            case "PAGAR" -> "t.vinculo_tipo = 'CONTA_PAGAR' AND EXISTS (SELECT 1 FROM conta_pagar o "
                    + "WHERE o.id = t.vinculo_id AND o.cancelada_em IS NULL AND o.valor_pago >= o.valor)";
            case "RECEBER" -> "t.vinculo_tipo = 'CONTA_RECEBER' AND EXISTS (SELECT 1 FROM conta_receber o "
                    + "WHERE o.id = t.vinculo_id AND o.cancelada_em IS NULL AND o.valor_pago >= o.valor)";
            case "PEDIDO" -> "t.vinculo_tipo = 'PEDIDO_COMPRA' AND EXISTS (SELECT 1 FROM pedido_compra o "
                    + "WHERE o.id = t.vinculo_id AND o.status = 'RECEBIDO')";
            case "LISTA" -> "EXISTS (SELECT 1 FROM tarefa_item i WHERE i.tarefa_id = t.id) AND NOT EXISTS "
                    + "(SELECT 1 FROM tarefa_item i WHERE i.tarefa_id = t.id AND NOT i.feito)";
            default -> throw new IllegalArgumentException("Regra desconhecida.");
        };
        return jdbc.queryForList("INSERT INTO quadro_automacao SELECT t.id, ? FROM tarefa t "
                + "WHERE t.concluida_em IS NULL AND " + condicao + " ON CONFLICT DO NOTHING RETURNING tarefa_id",
                Integer.class, regra);
    }

    /** Cria o cartao de cada ordem de servico aberta depois que a regra foi ligada e que ainda nao tem um. */
    public void criarDasOrdens() {
        jdbc.update("INSERT INTO tarefa (titulo, responsavel_id, criada_por, data, vinculo_tipo, vinculo_id, posicao) "
                + "SELECT left('OS ' || lpad(o.id::text, 6, '0') || ', ' || o.equipamento, 120), "
                + "COALESCE(o.tecnico_id, o.aberta_por), o.aberta_por, o.previsao, 'ORDEM_SERVICO', o.id, "
                + "(SELECT COALESCE(MAX(posicao), 0) FROM tarefa) + o.id * 0.000001 + 1 "
                + "FROM ordem_servico o, configuracao_quadro q WHERE q.cartao_para_os AND o.aberta_em >= q.os_desde "
                + "AND o.status NOT IN ('ENTREGUE', 'CANCELADA') "
                + "AND NOT EXISTS (SELECT 1 FROM quadro_automacao a JOIN tarefa t ON t.id = a.tarefa_id "
                + "WHERE a.regra = 'NOVA_OS' AND t.vinculo_id = o.id) "
                + "AND NOT EXISTS (SELECT 1 FROM tarefa t WHERE t.vinculo_tipo = 'ORDEM_SERVICO' "
                + "AND t.vinculo_id = o.id) "
                + "AND NOT EXISTS (SELECT 1 FROM lixeira x WHERE x.entidade = 'TAREFA' "
                + "AND x.dados -> 'linha' ->> 'vinculo_tipo' = 'ORDEM_SERVICO' "
                + "AND (x.dados -> 'linha' ->> 'vinculo_id')::int = o.id)");
    }
}
