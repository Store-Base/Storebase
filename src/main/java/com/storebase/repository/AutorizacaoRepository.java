package com.storebase.repository;

import com.storebase.model.Autorizacao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class AutorizacaoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Vazia ate alguem salvar: vale Configuracao.PADRAO. */
    public Optional<Autorizacao.Configuracao> buscarConfiguracao() {
        List<Integer> autorizadores = autorizadores();
        return jdbcTemplate.query("SELECT * FROM configuracao_autorizacao WHERE id = 1",
                (rs, rowNum) -> new Autorizacao.Configuracao(rs.getBoolean("desconto"), rs.getBoolean("cancelar_venda"),
                        rs.getBoolean("cancelar_item"), rs.getBoolean("descartar_venda"), autorizadores))
                .stream().findFirst();
    }

    public List<Integer> autorizadores() {
        return jdbcTemplate.queryForList("SELECT usuario_id FROM autorizador ORDER BY usuario_id", Integer.class);
    }

    public void salvar(Autorizacao.Configuracao configuracao) {
        jdbcTemplate.update("INSERT INTO configuracao_autorizacao (id, desconto, cancelar_venda, cancelar_item, "
                        + "descartar_venda) VALUES (1, ?, ?, ?, ?) ON CONFLICT (id) DO UPDATE SET "
                        + "desconto = EXCLUDED.desconto, cancelar_venda = EXCLUDED.cancelar_venda, "
                        + "cancelar_item = EXCLUDED.cancelar_item, descartar_venda = EXCLUDED.descartar_venda",
                configuracao.desconto(), configuracao.cancelarVenda(), configuracao.cancelarItem(),
                configuracao.descartarVenda());
        jdbcTemplate.update("DELETE FROM autorizador");
        configuracao.autorizadores().forEach(id ->
                jdbcTemplate.update("INSERT INTO autorizador (usuario_id) VALUES (?)", id));
    }

    public int inserir(Autorizacao.Acao acao, int solicitanteId, int autorizadorId, String motivo, String detalhe,
                       String chave) {
        return jdbcTemplate.queryForObject("INSERT INTO autorizacao (acao, solicitante_id, autorizador_id, motivo, "
                        + "detalhe, chave) VALUES (?, ?, ?, ?, ?, ?) RETURNING id", Integer.class,
                acao.name(), solicitanteId, autorizadorId, motivo, detalhe, chave);
    }

    /** Zero quando nao existe, ja foi usada, venceu (30 minutos) ou era para outra coisa. */
    public int usar(int id, Autorizacao.Acao acao, int solicitanteId, String chave, Integer vendaId) {
        return jdbcTemplate.update("UPDATE autorizacao SET usada_em = clock_timestamp(), pedido_id = ? "
                        + "WHERE id = ? AND acao = ? AND solicitante_id = ? AND chave = ? AND usada_em IS NULL "
                        + "AND data > clock_timestamp() - INTERVAL '30 minutes'",
                vendaId, id, acao.name(), solicitanteId, chave);
    }
}
