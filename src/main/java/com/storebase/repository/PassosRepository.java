package com.storebase.repository;

import com.storebase.model.LinhaDoTempo.Evento;
import com.storebase.model.LinhaDoTempo.Tipo;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** Os passos que as tabelas de cada documento ja guardam: quem criou, quem encerrou e o que foi enviado. */
@Repository
public class PassosRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Evento> orcamento(int id) {
        return consultar(Tipo.ORCAMENTO, "SELECT o.data, 'Orçamento criado' AS titulo, o.nome_comprador AS detalhe, "
                + "u.nome AS quem, o.valor_total AS valor FROM orcamento o JOIN usuario u ON u.id = o.usuario_id "
                + "WHERE o.id = ?", id);
    }

    public List<Evento> vendaDoOrcamento(int id) {
        return consultar(Tipo.VENDA, "SELECT p.data, 'Virou o pedido de venda ' || lpad(p.id::text, 6, '0') AS titulo, "
                + "NULL AS detalhe, u.nome AS quem, p.valor_total AS valor FROM orcamento o "
                + "JOIN pedido p ON p.id = o.pedido_id JOIN usuario u ON u.id = p.usuario_id WHERE o.id = ?", id);
    }

    public List<Evento> ordem(int id) {
        return consultar(Tipo.ORDEM, "SELECT s.aberta_em AS data, 'Ordem aberta' AS titulo, s.equipamento AS detalhe, "
                + "u.nome AS quem, NULL::numeric AS valor FROM ordem_servico s JOIN usuario u ON u.id = s.aberta_por "
                + "WHERE s.id = ?", id);
    }

    public List<Evento> ordemEncerrada(int id) {
        return consultar(Tipo.ORDEM, "SELECT s.encerrada_em AS data, CASE WHEN s.status = 'ENTREGUE' "
                + "THEN 'Entregue ao cliente' ELSE 'Ordem cancelada' END AS titulo, NULL AS detalhe, u.nome AS quem, "
                + "NULL::numeric AS valor FROM ordem_servico s LEFT JOIN usuario u ON u.id = s.encerrada_por "
                + "WHERE s.id = ? AND s.encerrada_em IS NOT NULL", id);
    }

    public List<Evento> pedidoCompra(int id) {
        return consultar(Tipo.CADASTRO, "SELECT p.data, 'Pedido feito' AS titulo, f.nome AS detalhe, u.nome AS quem, "
                + "NULL::numeric AS valor FROM pedido_compra p JOIN fornecedor f ON f.id = p.fornecedor_id "
                + "JOIN usuario u ON u.id = p.usuario_id WHERE p.id = ?", id);
    }

    public List<Evento> envios(String tipo, int id) {
        return consultar(Tipo.ENVIO, "SELECT e.data, 'Enviado por e-mail' AS titulo, e.destino AS detalhe, "
                + "u.nome AS quem, NULL::numeric AS valor FROM envio e JOIN usuario u ON u.id = e.usuario_id "
                + "WHERE e.tipo = ? AND e.documento_id = ?", tipo, id);
    }

    private List<Evento> consultar(Tipo tipo, String sql, Object... parametros) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> new Evento(rs.getObject("data", LocalDateTime.class), true,
                tipo, rs.getString("titulo"), rs.getString("detalhe"), rs.getString("quem"),
                rs.getBigDecimal("valor") == null ? null : Dinheiro.arredondar(rs.getBigDecimal("valor"))),
                parametros);
    }
}
