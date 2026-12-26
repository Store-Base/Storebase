package com.storebase.repository;

import com.storebase.model.NotaServico;
import com.storebase.model.Retencao;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class NfseRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT = "SELECT n.*, c.nome AS cliente, c.cpf AS documento FROM nfse n "
            + "JOIN cliente c ON c.id = n.cliente_id ";

    private final RowMapper<NotaServico> mapper = (rs, rowNum) -> {
        String avisos = rs.getString("avisos");
        return new NotaServico(rs.getInt("id"), rs.getObject("ordem_id", Integer.class), rs.getInt("cliente_id"),
                rs.getString("cliente"), rs.getString("documento"), rs.getInt("serie"), rs.getInt("numero"),
                rs.getString("chave"), rs.getString("descricao"), rs.getString("codigo"),
                rs.getBigDecimal("aliquota_iss"), Dinheiro.ler(rs, "valor"), Dinheiro.ler(rs, "valor_iss"),
                avisos == null || avisos.isEmpty() ? List.of() : List.of(avisos.split("\n")), rs.getString("xml"),
                rs.getObject("emitida_em", LocalDateTime.class), rs.getObject("cancelada_em", LocalDateTime.class),
                rs.getString("motivo_cancelamento"), rs.getObject("conta_receber_id", Integer.class),
                new Retencao.Retido(Dinheiro.ler(rs, "ret_irrf"), Dinheiro.ler(rs, "ret_csll"),
                        Dinheiro.ler(rs, "ret_pis"), Dinheiro.ler(rs, "ret_cofins"), Dinheiro.ler(rs, "ret_inss"),
                        Dinheiro.ler(rs, "ret_iss")));
    };

    public NotaServico.Configuracao configuracao() {
        return jdbcTemplate.queryForObject("SELECT * FROM configuracao_nfse WHERE id = 1", (rs, rowNum) ->
                new NotaServico.Configuracao(rs.getBoolean("ativa"), rs.getInt("serie"), rs.getInt("proximo_numero"),
                        rs.getString("inscricao_municipal"), rs.getString("codigo_padrao"),
                        rs.getBigDecimal("aliquota_padrao")));
    }

    public void salvarConfiguracao(NotaServico.Configuracao c) {
        jdbcTemplate.update("UPDATE configuracao_nfse SET ativa = ?, serie = ?, proximo_numero = ?, "
                        + "inscricao_municipal = ?, codigo_padrao = ?, aliquota_padrao = ? WHERE id = 1",
                c.ativa(), c.serie(), c.proximoNumero(), c.inscricaoMunicipal(), c.codigoPadrao(),
                c.aliquotaPadrao());
    }

    public int maiorNumero(int serie) {
        return jdbcTemplate.queryForObject("SELECT COALESCE(MAX(numero), 0) FROM nfse WHERE serie = ?",
                Integer.class, serie);
    }

    /** Trava a linha ate o fim da transacao: duas emissoes juntas nao pegam o mesmo numero. */
    public int reservarNumero() {
        return jdbcTemplate.queryForObject("UPDATE configuracao_nfse SET proximo_numero = proximo_numero + 1 "
                + "WHERE id = 1 RETURNING proximo_numero - 1", Integer.class);
    }

    public int inserir(NotaServico n, int funcionarioId) {
        return jdbcTemplate.queryForObject("INSERT INTO nfse (ordem_id, cliente_id, serie, numero, chave, "
                        + "descricao, codigo, aliquota_iss, valor, valor_iss, xml, avisos, funcionario_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id", Integer.class,
                n.ordemId(), n.clienteId(), n.serie(), n.numero(), n.chave(), n.descricao(), n.codigo(),
                n.aliquotaIss(), n.valor(), n.valorIss(), n.xml(), String.join("\n", n.avisos()), funcionarioId);
    }

    public void ligarConta(int id, int contaReceberId) {
        jdbcTemplate.update("UPDATE nfse SET conta_receber_id = ? WHERE id = ?", contaReceberId, id);
    }

    public Optional<NotaServico> buscar(int id) {
        return jdbcTemplate.query(SELECT + "WHERE n.id = ?", mapper, id).stream().findFirst();
    }

    public List<NotaServico> daOrdem(int ordemId) {
        return jdbcTemplate.query(SELECT + "WHERE n.ordem_id = ? ORDER BY n.id", mapper, ordemId);
    }

    public List<NotaServico> listar(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query(SELECT + "WHERE CAST(n.emitida_em AS DATE) BETWEEN ? AND ? ORDER BY n.id DESC",
                mapper, Date.valueOf(inicio), Date.valueOf(fim));
    }

    public List<NotaServico.Pendente> pendentes() {
        return jdbcTemplate.query("SELECT o.id, c.nome, o.equipamento, o.valor_servico, o.encerrada_em "
                        + "FROM ordem_servico o JOIN cliente c ON c.id = o.cliente_id WHERE o.status = 'ENTREGUE' "
                        + "AND o.valor_servico > 0 AND NOT EXISTS (SELECT 1 FROM nfse n WHERE n.ordem_id = o.id "
                        + "AND n.cancelada_em IS NULL) ORDER BY o.encerrada_em DESC",
                (rs, rowNum) -> new NotaServico.Pendente(rs.getInt("id"), rs.getString("nome"),
                        rs.getString("equipamento"), Dinheiro.ler(rs, "valor_servico"),
                        rs.getTimestamp("encerrada_em").toLocalDateTime()));
    }

    public int cancelar(int id, String motivo) {
        return jdbcTemplate.update("UPDATE nfse SET cancelada_em = clock_timestamp(), motivo_cancelamento = ? "
                + "WHERE id = ? AND cancelada_em IS NULL", motivo, id);
    }
}
