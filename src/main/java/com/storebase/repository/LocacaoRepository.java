package com.storebase.repository;

import com.storebase.model.Locacao;
import com.storebase.model.Locacao.*;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class LocacaoRepository {
    private static final String ITENS = """
            SELECT i.*, EXISTS (SELECT 1 FROM locacao l WHERE l.item_id=i.id AND l.situacao='RETIRADA') AS ocupado
            FROM locacao_item i
            """;
    private final JdbcTemplate jdbc;
    public LocacaoRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Item> itens() {
        return jdbc.query(ITENS + " ORDER BY i.ativo DESC,i.nome,i.codigo", DataClassRowMapper.newInstance(Item.class));
    }

    public Optional<Item> item(int id, boolean travar) {
        return jdbc.query(ITENS + " WHERE i.id=?" + (travar ? " FOR UPDATE OF i" : ""),
                DataClassRowMapper.newInstance(Item.class), id).stream().findFirst();
    }

    public int inserirItem(EntradaItem e) {
        return jdbc.queryForObject("""
                INSERT INTO locacao_item(codigo,nome,categoria,descricao,diaria,ativo) VALUES (?,?,?,?,?,?) RETURNING id
                """, Integer.class, e.codigo(), e.nome(), e.categoria(), e.descricao(), e.diaria(), e.ativo());
    }

    public void atualizarItem(int id, EntradaItem e) {
        jdbc.update("""
                UPDATE locacao_item SET nome=?,categoria=?,descricao=?,diaria=?,ativo=?,revisao=revisao+1 WHERE id=?
                """, e.nome(), e.categoria(), e.descricao(), e.diaria(), e.ativo(), id);
    }

    public boolean temLocacaoAberta(int id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM locacao WHERE item_id=? AND situacao IN ('RESERVADA','RETIRADA'))
                """, Boolean.class, id));
    }

    public List<ClienteOpcao> clientes() {
        return jdbc.query("SELECT id,nome FROM cliente WHERE ativo=TRUE ORDER BY nome,id",
                DataClassRowMapper.newInstance(ClienteOpcao.class));
    }

    public Optional<ClienteOpcao> cliente(int id) {
        return jdbc.query("SELECT id,nome FROM cliente WHERE id=? AND ativo=TRUE",
                DataClassRowMapper.newInstance(ClienteOpcao.class), id).stream().findFirst();
    }

    // Intervalos [inicio,fim); um item fisicamente retirado em atraso bloqueia novos compromissos.
    private static final String CONFLITO = """
            l.situacao IN ('RESERVADA','RETIRADA') AND
            ((l.inicio < ? AND l.fim > ?) OR (l.situacao='RETIRADA' AND l.fim <= ?))
            """;

    public List<Disponibilidade> disponibilidade(LocalDate inicio, LocalDate fim, LocalDate hoje) {
        return jdbc.query("""
                SELECT i.id,i.codigo,i.nome,i.diaria,
                  i.ativo AND NOT EXISTS(SELECT 1 FROM locacao l WHERE l.item_id=i.id AND
                """ + CONFLITO + ") AS disponivel FROM locacao_item i WHERE i.ativo ORDER BY i.nome,i.codigo",
                DataClassRowMapper.newInstance(Disponibilidade.class), fim, inicio, hoje);
    }

    public boolean conflito(int item, int ignorar, LocalDate inicio, LocalDate fim, LocalDate hoje) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM locacao l WHERE l.item_id=? AND l.id<>? AND " + CONFLITO + ")",
                Boolean.class, item, ignorar, fim, inicio, hoje));
    }

    public Optional<Locacao> buscar(int id, boolean travar) {
        return jdbc.query("SELECT * FROM locacao WHERE id=?" + (travar ? " FOR UPDATE" : ""),
                DataClassRowMapper.newInstance(Locacao.class), id).stream().findFirst();
    }

    public List<Locacao> painel(LocalDate inicio, LocalDate fim) {
        return jdbc.query("""
                SELECT * FROM locacao WHERE situacao IN ('RESERVADA','RETIRADA') OR encerrada_em BETWEEN ? AND ?
                ORDER BY CASE situacao WHEN 'RETIRADA' THEN 0 WHEN 'RESERVADA' THEN 1 ELSE 2 END,fim,id DESC
                """, DataClassRowMapper.newInstance(Locacao.class), inicio, fim);
    }

    public int inserir(Entrada e, Item item, ClienteOpcao cliente, Integer usuario) {
        return jdbc.queryForObject("""
                INSERT INTO locacao(item_id,cliente_id,item_codigo,item_nome,cliente_nome,inicio,fim,diaria,caucao,observacoes,usuario_id)
                VALUES (?,?,?,?,?,?,?,?,?,?,?) RETURNING id
                """, Integer.class, item.id(), cliente.id(), item.codigo(), item.nome(), cliente.nome(),
                e.inicio(), e.fim(), item.diaria(), e.caucao(), e.observacoes(), usuario);
    }

    public void reagendar(int id, LocalDate inicio, LocalDate fim) {
        jdbc.update("UPDATE locacao SET inicio=?,fim=?,revisao=revisao+1 WHERE id=?", inicio, fim, id);
    }

    public void andamento(int id, Situacao situacao, LocalDate retirada, LocalDate encerramento, BigDecimal adicional) {
        jdbc.update("""
                UPDATE locacao SET situacao=?,retirada_em=?,encerrada_em=?,valor_adicional=?,revisao=revisao+1 WHERE id=?
                """, situacao.name(), retirada, encerramento, adicional, id);
    }

    public void evento(Locacao l, Acao acao, String detalhe, Integer usuario) {
        jdbc.update("""
                INSERT INTO locacao_evento(locacao_id,acao,situacao,inicio,fim,detalhe,valor_adicional,usuario_id)
                VALUES (?,?,?,?,?,?,?,?)
                """, l.id(), acao.name(), l.situacao().name(), l.inicio(), l.fim(), detalhe, l.valorAdicional(), usuario);
    }

    public List<Evento> historico(int id) {
        return jdbc.query("""
                SELECT e.id,e.acao,e.situacao,e.inicio,e.fim,e.detalhe,e.valor_adicional,e.registrada_em,u.nome AS usuario
                FROM locacao_evento e LEFT JOIN usuario u ON u.id=e.usuario_id WHERE e.locacao_id=? ORDER BY e.id DESC
                """, DataClassRowMapper.newInstance(Evento.class), id);
    }
}
