package com.storebase.repository;

import com.storebase.model.Banco;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Contas bancarias, movimentos e destino de cada forma de pagamento. */
@Repository
public class BancoRepository {

    @Autowired
    private JdbcTemplate jdbc;

    private static final String SALDO = "c.saldo_inicial + COALESCE((SELECT SUM(m.valor) FROM movimento_bancario m "
            + "WHERE m.conta_id = c.id AND m.cancelado_em IS NULL AND m.data >= c.data_saldo), 0)";

    private static final String CONTAS = "SELECT c.*, " + SALDO + " AS saldo, (SELECT MAX(e.conciliado_em)::date "
            + "FROM extrato_item e WHERE e.conta_id = c.id) AS conciliada FROM conta_bancaria c ";

    private static final RowMapper<Banco.Conta> CONTA = (rs, n) -> new Banco.Conta(rs.getInt("id"),
            rs.getString("apelido"), rs.getString("tipo"), rs.getString("banco_codigo"), rs.getString("banco_nome"),
            rs.getString("agencia"), rs.getString("numero"), Dinheiro.ler(rs, "saldo_inicial"),
            rs.getDate("data_saldo").toLocalDate(), rs.getString("cor"), rs.getString("imagem"),
            rs.getBoolean("ativo"), Dinheiro.ler(rs, "saldo"), data(rs, "conciliada"));

    private static final RowMapper<Banco.Movimento> MOVIMENTO = (rs, n) -> new Banco.Movimento(rs.getLong("id"),
            rs.getInt("conta_id"), rs.getDate("data").toLocalDate(), Dinheiro.ler(rs, "valor"), rs.getString("tipo"),
            rs.getString("descricao"), rs.getObject("transferencia", Long.class),
            rs.getObject("extrato_id", Long.class), rs.getTimestamp("cancelado_em") != null);

    static LocalDate data(ResultSet rs, String coluna) throws SQLException {
        Date data = rs.getDate(coluna);
        return data == null ? null : data.toLocalDate();
    }

    public List<Banco.Conta> listar() {
        return jdbc.query(CONTAS + "ORDER BY c.ativo DESC, c.apelido", CONTA);
    }

    public Optional<Banco.Conta> buscar(int id) {
        return jdbc.query(CONTAS + "WHERE c.id = ?", CONTA, id).stream().findFirst();
    }

    public List<Banco.Opcao> opcoes() {
        return jdbc.query("SELECT id, apelido, banco_nome, cor FROM conta_bancaria WHERE ativo ORDER BY apelido",
                (rs, n) -> new Banco.Opcao(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4)));
    }

    public int inserir(Banco.Conta c) {
        return jdbc.queryForObject("INSERT INTO conta_bancaria (apelido, tipo, banco_codigo, banco_nome, agencia, "
                + "numero, saldo_inicial, data_saldo, cor, imagem) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, c.apelido(), c.tipo(), c.bancoCodigo(), c.bancoNome(), c.agencia(), c.numero(),
                c.saldoInicial(), Date.valueOf(c.dataSaldo()), c.cor(), c.imagem());
    }

    public void atualizar(int id, Banco.Conta c) {
        jdbc.update("UPDATE conta_bancaria SET apelido = ?, tipo = ?, banco_codigo = ?, banco_nome = ?, agencia = ?, "
                        + "numero = ?, saldo_inicial = ?, data_saldo = ?, cor = ?, imagem = ?, ativo = ? WHERE id = ?",
                c.apelido(), c.tipo(), c.bancoCodigo(), c.bancoNome(), c.agencia(), c.numero(), c.saldoInicial(),
                Date.valueOf(c.dataSaldo()), c.cor(), c.imagem(), c.ativo(), id);
    }

    public List<Banco.Destino> destinos() {
        return jdbc.query("SELECT codigo, nome, conta_bancaria_id, COALESCE(cartao, 'NAO') AS cartao "
                + "FROM forma_pagamento WHERE ativo ORDER BY nome", (rs, n) -> new Banco.Destino(rs.getString(1),
                rs.getString(2), rs.getObject(3, Integer.class), rs.getString(4)));
    }

    public Optional<Banco.Destino> destino(String forma) {
        return jdbc.query("SELECT codigo, nome, conta_bancaria_id, COALESCE(cartao, 'NAO') FROM forma_pagamento "
                + "WHERE codigo = ?", (rs, n) -> new Banco.Destino(rs.getString(1), rs.getString(2),
                rs.getObject(3, Integer.class), rs.getString(4)), forma).stream().findFirst();
    }

    public void salvarDestino(String forma, Integer contaId, String cartao) {
        jdbc.update("UPDATE forma_pagamento SET conta_bancaria_id = ?, cartao = ? WHERE codigo = ?", contaId, cartao,
                forma);
    }

    public void movimentar(int contaId, LocalDate data, BigDecimal valor, String tipo, String descricao,
                           String forma, Integer vendaId, Long recebivelId, Long transferencia, Integer planoContaId,
                           Long extratoId, int usuarioId) {
        jdbc.update("INSERT INTO movimento_bancario (conta_id, data, valor, tipo, descricao, forma_pagamento, "
                        + "pedido_id, recebivel_id, transferencia, plano_conta_id, extrato_id, do_extrato, usuario_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", contaId, Date.valueOf(data), valor, tipo,
                descricao.length() > 255 ? descricao.substring(0, 255) : descricao, forma, vendaId, recebivelId,
                transferencia, planoContaId, extratoId, extratoId != null, usuarioId);
    }

    public long novaTransferencia() {
        return jdbc.queryForObject("SELECT nextval('transferencia_bancaria_seq')", Long.class);
    }

    public Optional<Banco.Movimento> buscarMovimento(long id) {
        return jdbc.query("SELECT * FROM movimento_bancario WHERE id = ?", MOVIMENTO, id).stream().findFirst();
    }

    /** Os lancados a mao: o proprio e, numa transferencia, o outro lado. */
    public void cancelarMovimento(long id, Long transferencia) {
        jdbc.update("UPDATE movimento_bancario SET cancelado_em = clock_timestamp() WHERE cancelado_em IS NULL "
                + "AND (id = ? OR transferencia = ?)", id, transferencia);
    }

    /** Zero se o movimento do recebimento esta conciliado. Sem movimento, como no liquido zero, um. */
    public int cancelarDoRecebivel(long recebivelId) {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM movimento_bancario WHERE recebivel_id = ? "
                + "AND cancelado_em IS NULL AND extrato_id IS NOT NULL", Integer.class, recebivelId) > 0) {
            return 0;
        }
        return Math.max(1, jdbc.update("UPDATE movimento_bancario SET cancelado_em = clock_timestamp() "
                + "WHERE recebivel_id = ? AND cancelado_em IS NULL", recebivelId));
    }

    public List<Banco.Movimento> movimentos(int contaId, LocalDate inicio, LocalDate fim) {
        return jdbc.query("SELECT * FROM movimento_bancario WHERE conta_id = ? AND data BETWEEN ? AND ? "
                        + "AND cancelado_em IS NULL ORDER BY data, id", MOVIMENTO, contaId, Date.valueOf(inicio),
                Date.valueOf(fim));
    }

    /** O saldo no comeco do dia informado. */
    public BigDecimal saldoAntes(int contaId, LocalDate dia) {
        return jdbc.queryForObject("SELECT c.saldo_inicial + COALESCE((SELECT SUM(m.valor) FROM movimento_bancario m "
                + "WHERE m.conta_id = c.id AND m.cancelado_em IS NULL AND m.data >= c.data_saldo AND m.data < ?), 0) "
                + "FROM conta_bancaria c WHERE c.id = ?", BigDecimal.class, Date.valueOf(dia), contaId);
    }

    public Integer contaDaBaixa(long baixaId) {
        return jdbc.queryForList("SELECT conta_bancaria_id FROM baixa WHERE id = ?", Integer.class, baixaId)
                .stream().filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    public void gravarContaDaUltimaBaixa(String coluna, int contaConta, Integer contaBancariaId) {
        // coluna vem do codigo: conta_receber_id ou conta_pagar_id.
        jdbc.update("UPDATE baixa SET conta_bancaria_id = ? WHERE id = (SELECT MAX(id) FROM baixa WHERE " + coluna
                + " = ?)", contaBancariaId, contaConta);
    }

    public List<Banco.Instituicao> instituicoes() {
        return jdbc.query("SELECT * FROM banco ORDER BY codigo", (rs, n) -> new Banco.Instituicao(
                rs.getInt("codigo"), rs.getString("nome"), rs.getString("nome_completo")));
    }

    public void gravarInstituicoes(List<Banco.Instituicao> lista) {
        jdbc.batchUpdate("INSERT INTO banco (codigo, nome, nome_completo) VALUES (?, ?, ?) ON CONFLICT (codigo) "
                + "DO UPDATE SET nome = EXCLUDED.nome, nome_completo = EXCLUDED.nome_completo", lista, 200,
                (ps, banco) -> {
                    ps.setInt(1, banco.codigo());
                    ps.setString(2, banco.nome());
                    ps.setString(3, banco.nomeCompleto());
                });
    }
}
