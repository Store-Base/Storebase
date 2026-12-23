package com.storebase.config;

import com.storebase.util.Contexto;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DelegatingDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Cada conexao sai apontada para as tabelas da empresa da chamada, pelo search_path do PostgreSQL. O SQL dos
 * repositorios nao muda de empresa para empresa; o que nao existe no esquema dela (usuario e empresa) e o comum.
 */
@Configuration
public class RoteamentoEmpresaConfig {

    @Bean
    static BeanPostProcessor roteamentoPorEmpresa() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String nome) {
                return bean instanceof DataSource banco && !(bean instanceof PorEmpresa) ? new PorEmpresa(banco) : bean;
            }
        };
    }

    static final class PorEmpresa extends DelegatingDataSource {

        PorEmpresa(DataSource banco) {
            super(banco);
        }

        @Override
        public Connection getConnection() throws SQLException {
            Connection conexao = super.getConnection();
            // A conexao volta do pool como foi deixada: e sempre redefinida, mesmo para a empresa principal.
            try (Statement comando = conexao.createStatement()) {
                comando.execute("RESET search_path");
                String esquema = Contexto.atual().esquema();
                if (esquema != null) {
                    comando.execute("SELECT set_config('search_path', '" + conferir(esquema)
                            + ", ' || current_setting('search_path'), false)");
                }
            } catch (SQLException | RuntimeException e) {
                conexao.close();
                throw e;
            }
            return conexao;
        }

        private static String conferir(String esquema) {
            if (!esquema.matches("[a-z0-9_]+")) {
                throw new IllegalStateException("Nome de esquema inválido: " + esquema);
            }
            return esquema;
        }
    }
}
