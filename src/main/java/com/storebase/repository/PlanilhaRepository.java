package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** A ligacao da empresa com a planilha do Google, e as linhas que vao para ela. */
@Repository
public class PlanilhaRepository {

    @Autowired
    private JdbcTemplate jdbc;

    /** @param token cifrado; nulo, sem conta ligada */
    public record Gravada(byte[] token, String planilhaId, boolean vendas, boolean estoque, boolean nomes, int meses,
                          String frequencia, int hora, LocalDateTime ultimaTentativa, LocalDateTime ultimoEnvio,
                          String ultimoErro) {
    }

    public Optional<Gravada> buscar() {
        return jdbc.query("SELECT * FROM planilha_google WHERE id = 1", (rs, n) -> new Gravada(rs.getBytes("token"),
                rs.getString("planilha_id"), rs.getBoolean("vendas"), rs.getBoolean("estoque"),
                rs.getBoolean("nomes"), rs.getInt("meses"), rs.getString("frequencia"), rs.getInt("hora"),
                rs.getObject("ultima_tentativa", LocalDateTime.class),
                rs.getObject("ultimo_envio", LocalDateTime.class), rs.getString("ultimo_erro"))).stream()
                .findFirst();
    }

    private void criarLinha() {
        jdbc.update("INSERT INTO planilha_google (id) VALUES (1) ON CONFLICT (id) DO NOTHING");
    }

    public void salvarOpcoes(boolean vendas, boolean estoque, boolean nomes, int meses, String frequencia, int hora) {
        criarLinha();
        jdbc.update("UPDATE planilha_google SET vendas = ?, estoque = ?, nomes = ?, meses = ?, frequencia = ?, "
                + "hora = ? WHERE id = 1", vendas, estoque, nomes, meses, frequencia, hora);
    }

    /** Outra conta nao enxerga a planilha da anterior: a proxima vez cria uma nova. */
    public void ligar(byte[] token) {
        criarLinha();
        jdbc.update("UPDATE planilha_google SET token = ?, planilha_id = NULL, ultimo_erro = NULL WHERE id = 1",
                token);
    }

    public void desligar() {
        jdbc.update("UPDATE planilha_google SET token = NULL, planilha_id = NULL, ultimo_envio = NULL, "
                + "ultima_tentativa = NULL, ultimo_erro = NULL WHERE id = 1");
    }

    public void definirPlanilha(String id) {
        jdbc.update("UPDATE planilha_google SET planilha_id = ? WHERE id = 1", id);
    }

    public void registrar(LocalDateTime quando, String erro) {
        jdbc.update("UPDATE planilha_google SET ultima_tentativa = ?, ultimo_erro = ?, "
                        + "ultimo_envio = COALESCE(?, ultimo_envio) WHERE id = 1", quando,
                erro == null || erro.length() <= 500 ? erro : erro.substring(0, 500), erro == null ? quando : null);
    }

    public List<List<Object>> vendas(LocalDate desde, boolean nomes) {
        List<String> titulos = new ArrayList<>(List.of("Pedido de venda", "Data", "Situação", "Forma de pagamento",
                "Parcelas", "Unidades", "Desconto", "Total", "Devolvido"));
        if (nomes) {
            titulos.add("Cliente");
        }
        List<List<Object>> linhas = new ArrayList<>();
        linhas.add(new ArrayList<>(titulos));
        linhas.addAll(jdbc.query("SELECT v.id, to_char(v.data, 'YYYY-MM-DD HH24:MI'), "
                + "CASE WHEN v.cancelada_em IS NOT NULL THEN 'Cancelada' ELSE 'Feita' END, "
                + "COALESCE(f.nome, v.forma_pagamento, ''), v.parcelas, "
                + "(SELECT COALESCE(SUM(i.quantidade), 0) FROM item_pedido i WHERE i.pedido_id = v.id), "
                + "v.desconto, v.valor_total, v.valor_devolvido" + (nomes ? ", c.nome" : "")
                + " FROM pedido v JOIN cliente c ON c.id = v.cliente_id "
                + "LEFT JOIN forma_pagamento f ON f.codigo = v.forma_pagamento "
                + "WHERE v.data >= ? ORDER BY v.id", (rs, n) -> linha(rs, titulos.size()), desde));
        return linhas;
    }

    public List<List<Object>> estoque() {
        List<List<Object>> linhas = new ArrayList<>();
        linhas.add(new ArrayList<>(Arrays.asList("Código", "Produto", "Categoria", "Quantidade", "Mínimo",
                "Preço de venda", "Abaixo do mínimo")));
        linhas.addAll(jdbc.query("SELECT codigo, nome, COALESCE(categoria, ''), quantidade_estoque, estoque_minimo, "
                + "preco_venda, CASE WHEN NOT fora_de_linha AND quantidade_estoque <= estoque_minimo THEN 'Sim' ELSE 'Não' END "
                + "FROM produto WHERE ativo AND NOT kit ORDER BY nome", (rs, n) -> linha(rs, 7)));
        return linhas;
    }

    private static List<Object> linha(java.sql.ResultSet rs, int colunas) throws java.sql.SQLException {
        List<Object> valores = new ArrayList<>(colunas);
        for (int i = 1; i <= colunas; i++) {
            Object valor = rs.getObject(i);
            valores.add(valor == null ? "" : valor);
        }
        return valores;
    }
}
