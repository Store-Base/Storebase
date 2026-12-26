package com.storebase.repository;

import com.storebase.model.RecursosVenda;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** A tabela tem no maximo uma linha, com id 1. */
@Repository
public class RecursosVendaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<RecursosVenda> buscar() {
        return jdbcTemplate.query("SELECT * FROM configuracao_recursos_venda WHERE id = 1",
                (rs, rowNum) -> new RecursosVenda(rs.getBoolean("tela_cliente"),
                        rs.getString("mensagem_tela_cliente"), rs.getBoolean("foto_tela_cliente"),
                        rs.getBoolean("venda_repetida"), rs.getBoolean("versoes_orcamento"),
                        rs.getBoolean("indicacao"), Dinheiro.ler(rs, "indicacao_valor"),
                        Dinheiro.ler(rs, "indicacao_compra_minima"), rs.getBoolean("leve_junto")))
                .stream().findFirst();
    }

    public void salvar(RecursosVenda r) {
        jdbcTemplate.update("INSERT INTO configuracao_recursos_venda (id, tela_cliente, mensagem_tela_cliente, "
                        + "foto_tela_cliente, venda_repetida, versoes_orcamento, indicacao, indicacao_valor, "
                        + "indicacao_compra_minima, leve_junto) VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                        + "ON CONFLICT (id) DO UPDATE SET tela_cliente = EXCLUDED.tela_cliente, "
                        + "mensagem_tela_cliente = EXCLUDED.mensagem_tela_cliente, "
                        + "foto_tela_cliente = EXCLUDED.foto_tela_cliente, venda_repetida = EXCLUDED.venda_repetida, "
                        + "versoes_orcamento = EXCLUDED.versoes_orcamento, indicacao = EXCLUDED.indicacao, "
                        + "indicacao_valor = EXCLUDED.indicacao_valor, "
                        + "indicacao_compra_minima = EXCLUDED.indicacao_compra_minima, "
                        + "leve_junto = EXCLUDED.leve_junto",
                r.telaCliente(), r.mensagemTelaCliente(), r.fotoTelaCliente(), r.vendaRepetida(),
                r.versoesOrcamento(), r.indicacao(), r.indicacaoValor(), r.indicacaoCompraMinima(), r.leveJunto());
    }
}
