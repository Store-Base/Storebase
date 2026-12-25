package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSetMetaData;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** Le tabelas inteiras da empresa atual para a exportacao. */
@Repository
public class ExportacaoEmpresaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public record Tabela(List<String> colunas, List<List<Object>> linhas) {
    }

    /** @param sql montado so com nomes fixos do ExportarEmpresaService */
    public Tabela ler(String sql) {
        return jdbcTemplate.query(sql, rs -> {
            ResultSetMetaData meta = rs.getMetaData();
            List<String> colunas = new ArrayList<>();
            List<Integer> posicoes = new ArrayList<>();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                String nome = meta.getColumnLabel(i);
                if (!segredo(nome, meta.getColumnType(i), meta.getColumnTypeName(i))) {
                    colunas.add(nome);
                    posicoes.add(i);
                }
            }
            List<List<Object>> linhas = new ArrayList<>();
            while (rs.next()) {
                List<Object> linha = new ArrayList<>(posicoes.size());
                for (int i : posicoes) {
                    Object valor = rs.getObject(i);
                    linha.add(valor == null || valor instanceof Number || valor instanceof Boolean
                            ? valor : rs.getString(i));
                }
                linhas.add(linha);
            }
            return new Tabela(colunas, linhas);
        });
    }

    /** Senhas, chaves e arquivos nunca saem, mesmo que apareçam numa tabela liberada. */
    static boolean segredo(String coluna, int tipo, String nomeDoTipo) {
        return tipo == Types.BINARY || tipo == Types.VARBINARY || tipo == Types.LONGVARBINARY
                || "bytea".equals(nomeDoTipo)
                || coluna.matches("(?i).*(senha|token|segredo|secret|certificado|hash|api_key).*")
                || coluna.equals("chave");
    }
}
