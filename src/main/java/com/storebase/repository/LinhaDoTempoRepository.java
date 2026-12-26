package com.storebase.repository;

import com.storebase.model.LinhaDoTempo.Evento;
import com.storebase.model.LinhaDoTempo.Tipo;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** Junta o que cada parte do sistema gravou sobre uma venda. */
@Repository
public class LinhaDoTempoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Cada consulta devolve data, tem_hora, titulo, detalhe, quem e valor, e recebe o id da venda. */
    private static final List<Fonte> FONTES = List.of(
            new Fonte(Tipo.ORCAMENTO, "SELECT o.data, TRUE AS tem_hora, "
                    + "'Orçamento ' || lpad(o.id::text, 6, '0') AS titulo, o.nome_comprador AS detalhe, u.nome AS quem, "
                    + "o.valor_total AS valor FROM orcamento o JOIN usuario u ON u.id = o.usuario_id "
                    + "WHERE o.pedido_id = ?"),
            new Fonte(Tipo.ORDEM, "SELECT s.aberta_em AS data, TRUE AS tem_hora, "
                    + "'Ordem de serviço ' || lpad(s.id::text, 6, '0') || ' aberta' AS titulo, s.equipamento AS detalhe, "
                    + "u.nome AS quem, NULL::numeric AS valor FROM ordem_servico s "
                    + "JOIN usuario u ON u.id = s.aberta_por WHERE s.pedido_id = ?"),
            new Fonte(Tipo.VENDA, "SELECT p.data, TRUE AS tem_hora, 'Pedido de venda ' || lpad(p.id::text, 6, '0') AS titulo, "
                    + "COALESCE(f.nome, p.forma_pagamento) || CASE WHEN p.parcelas > 1 THEN ' em ' || p.parcelas || 'x' "
                    + "ELSE '' END AS detalhe, u.nome AS quem, p.valor_total AS valor FROM pedido p "
                    + "JOIN usuario u ON u.id = p.usuario_id LEFT JOIN forma_pagamento f ON f.codigo = p.forma_pagamento "
                    + "WHERE p.id = ?"),
            // A venda paga na hora ja nasce com a conta quitada: o passo dela e o pagamento.
            new Fonte(Tipo.CONTA, "SELECT r.emissao::timestamp AS data, FALSE AS tem_hora, 'Conta a receber' || "
                    + "CASE WHEN r.parcelas > 1 THEN ' ' || r.parcela || '/' || r.parcelas ELSE '' END AS titulo, "
                    + "'Vence em ' || to_char(r.vencimento, 'DD/MM/YYYY') AS detalhe, NULL AS quem, r.valor "
                    + "FROM conta_receber r WHERE r.pedido_id = ? AND NOT EXISTS (SELECT 1 FROM baixa b "
                    + "WHERE b.conta_receber_id = r.id AND b.automatica)"),
            new Fonte(Tipo.FATURA, "SELECT t.emissao::timestamp AS data, FALSE AS tem_hora, "
                    + "'Fatura ' || lpad(t.id::text, 6, '0') AS titulo, "
                    + "'Vence em ' || to_char(t.vencimento, 'DD/MM/YYYY') AS detalhe, u.nome AS quem, "
                    + "NULL::numeric AS valor FROM fatura t JOIN usuario u ON u.id = t.usuario_id "
                    + "WHERE t.cancelada_em IS NULL AND EXISTS (SELECT 1 FROM conta_receber r "
                    + "WHERE r.fatura_id = t.id AND r.pedido_id = ?)"),
            new Fonte(Tipo.PAGAMENTO, "SELECT b.data, TRUE AS tem_hora, "
                    + "CASE WHEN b.automatica THEN 'Paga no pedido de venda' ELSE 'Pagamento recebido' END || "
                    + "CASE WHEN r.parcelas > 1 THEN ', parcela ' || r.parcela || '/' || r.parcelas ELSE '' END AS titulo, "
                    + "concat_ws(', ', COALESCE(f.nome, b.forma_pagamento), "
                    + "CASE WHEN b.juros > 0 THEN 'juros de R$ ' || translate(b.juros::text, '.', ',') END, "
                    + "CASE WHEN b.desconto > 0 THEN 'desconto de R$ ' || translate(b.desconto::text, '.', ',') END) "
                    + "AS detalhe, u.nome AS quem, b.valor + b.juros - b.desconto AS valor FROM baixa b "
                    + "JOIN conta_receber r ON r.id = b.conta_receber_id JOIN usuario u ON u.id = b.usuario_id "
                    + "LEFT JOIN forma_pagamento f ON f.codigo = b.forma_pagamento WHERE r.pedido_id = ?"),
            new Fonte(Tipo.ESTORNO, "SELECT b.estornada_em AS data, TRUE AS tem_hora, 'Baixa estornada' AS titulo, "
                    + "NULL AS detalhe, NULL AS quem, b.valor + b.juros - b.desconto AS valor FROM baixa b "
                    + "JOIN conta_receber r ON r.id = b.conta_receber_id "
                    + "WHERE r.pedido_id = ? AND b.estornada_em IS NOT NULL"),
            new Fonte(Tipo.DEVOLUCAO, "SELECT d.data, TRUE AS tem_hora, 'Devolução' AS titulo, "
                    + "d.motivo AS detalhe, u.nome AS quem, (SELECT SUM(i.valor) FROM item_devolucao i "
                    + "WHERE i.devolucao_id = d.id) AS valor FROM devolucao d JOIN usuario u ON u.id = d.usuario_id "
                    + "WHERE d.pedido_id = ?"),
            new Fonte(Tipo.RETIRADA, "SELECT r.data, TRUE AS tem_hora, "
                    + "CASE WHEN r.estornada_em IS NULL THEN 'Retirada de itens' ELSE 'Retirada estornada' END "
                    + "AS titulo, concat_ws(', ', (SELECT string_agg(i.quantidade || 'x ' || p.nome, ', ') "
                    + "FROM item_retirada i JOIN produto p ON p.id = i.produto_id WHERE i.retirada_id = r.id), "
                    + "'com ' || r.retirado_por) AS detalhe, u.nome AS quem, NULL::numeric AS valor FROM retirada r "
                    + "JOIN usuario u ON u.id = r.usuario_id WHERE r.pedido_id = ?"),
            new Fonte(Tipo.NOTA, "SELECT n.emitida_em AS data, TRUE AS tem_hora, "
                    + "'NFC-e simulada ' || n.numero || ' emitida' AS titulo, NULL AS detalhe, u.nome AS quem, "
                    + "NULL::numeric AS valor FROM nfce n JOIN usuario u ON u.id = n.funcionario_id "
                    + "WHERE n.venda_id = ?"),
            new Fonte(Tipo.NOTA, "SELECT n.cancelada_em AS data, TRUE AS tem_hora, "
                    + "'NFC-e simulada ' || n.numero || ' cancelada' AS titulo, NULL AS detalhe, NULL AS quem, "
                    + "NULL::numeric AS valor FROM nfce n WHERE n.venda_id = ? AND n.cancelada_em IS NOT NULL"),
            new Fonte(Tipo.CANCELAMENTO, "SELECT p.cancelada_em AS data, TRUE AS tem_hora, "
                    + "'Pedido de venda cancelado' AS titulo, p.motivo_cancelamento AS detalhe, u.nome AS quem, "
                    + "NULL::numeric AS valor FROM pedido p LEFT JOIN usuario u ON u.id = p.cancelada_por "
                    + "WHERE p.id = ? AND p.cancelada_em IS NOT NULL"),
            new Fonte(Tipo.PENDENTE, "SELECT r.vencimento::timestamp AS data, FALSE AS tem_hora, "
                    + "'Falta receber' || CASE WHEN r.parcelas > 1 THEN ', parcela ' || r.parcela || '/' || r.parcelas "
                    + "ELSE '' END AS titulo, CASE WHEN r.vencimento < CURRENT_DATE THEN 'Vencida' ELSE 'A vencer' END "
                    + "AS detalhe, NULL AS quem, r.valor - r.valor_pago AS valor FROM conta_receber r "
                    + "WHERE r.pedido_id = ? AND r.cancelada_em IS NULL AND r.valor_pago < r.valor"));

    private record Fonte(Tipo tipo, String sql) {
    }

    /** Na ordem das fontes; quem chama ordena pela data. */
    public List<Evento> eventos(int vendaId) {
        return FONTES.stream().flatMap(fonte -> jdbcTemplate.query(fonte.sql(), (rs, rowNum) -> new Evento(
                rs.getObject("data", LocalDateTime.class), rs.getBoolean("tem_hora"), fonte.tipo(),
                rs.getString("titulo"), rs.getString("detalhe"), rs.getString("quem"),
                rs.getBigDecimal("valor") == null ? null : Dinheiro.arredondar(rs.getBigDecimal("valor"))),
                vendaId).stream()).toList();
    }
}
