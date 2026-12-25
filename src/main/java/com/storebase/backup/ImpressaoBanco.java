package com.storebase.backup;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Quantas linhas cada tabela tem e um resumo do conteudo delas, que nao depende da ordem. Dois bancos com a mesma
 * impressao tem os mesmos dados.
 */
final class ImpressaoBanco {

    private ImpressaoBanco() {}

    /** @return "esquema.tabela" para "linhas:resumo". A conexao precisa estar numa transacao. */
    static Map<String, String> de(Connection conexao) throws SQLException {
        Map<String, String> impressao = new LinkedHashMap<>();
        try (Statement comando = conexao.createStatement()) {
            // O mesmo dado vira o mesmo texto nos dois bancos.
            comando.execute("SET LOCAL timezone = 'UTC'");
            comando.execute("SET LOCAL datestyle = 'ISO, YMD'");
            comando.execute("SET LOCAL extra_float_digits = 1");
            List<String> tabelas = new ArrayList<>();
            try (ResultSet rs = comando.executeQuery("SELECT format('%I.%I', schemaname, tablename) FROM pg_tables "
                    + "WHERE schemaname NOT IN ('pg_catalog', 'information_schema') ORDER BY 1")) {
                while (rs.next()) {
                    tabelas.add(rs.getString(1));
                }
            }
            for (String tabela : tabelas) {
                try (ResultSet rs = comando.executeQuery("SELECT count(*), "
                        + "COALESCE(sum(hashtextextended(t::text, 0)::numeric), 0) FROM ONLY " + tabela + " t")) {
                    rs.next();
                    impressao.put(tabela, rs.getLong(1) + ":" + rs.getBigDecimal(2).toPlainString());
                }
            }
        }
        return impressao;
    }
}
