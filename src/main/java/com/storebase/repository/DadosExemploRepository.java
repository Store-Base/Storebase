package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;

@Repository
public class DadosExemploRepository {

    @Autowired
    private DataSource dataSource;

    /** Produtos e clientes de exemplo. So inclui os que faltam, entao pode rodar de novo. */
    public void carregar() {
        var script = new ResourceDatabasePopulator(new ClassPathResource("dados-exemplo.sql"));
        script.setSqlScriptEncoding("UTF-8");
        DatabasePopulatorUtils.execute(script, dataSource);
    }
}
