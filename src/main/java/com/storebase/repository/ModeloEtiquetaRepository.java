package com.storebase.repository;

import com.storebase.model.ModeloEtiqueta;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ModeloEtiquetaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String COLUNAS = "nome, folha, largura, altura, colunas, linhas, margem_superior, "
            + "margem_esquerda, espaco_horizontal, espaco_vertical, fonte, mostrar_loja, mostrar_nome, "
            + "mostrar_marca, mostrar_preco, mostrar_barras, mostrar_codigo, texto, mostrar_localizacao";

    private static final RowMapper<ModeloEtiqueta> MAPPER = (rs, rowNum) -> new ModeloEtiqueta(rs.getInt("id"),
            rs.getString("nome"), ModeloEtiqueta.Folha.valueOf(rs.getString("folha")), rs.getBigDecimal("largura"),
            rs.getBigDecimal("altura"), rs.getInt("colunas"), rs.getInt("linhas"),
            rs.getBigDecimal("margem_superior"), rs.getBigDecimal("margem_esquerda"),
            rs.getBigDecimal("espaco_horizontal"), rs.getBigDecimal("espaco_vertical"), rs.getInt("fonte"),
            rs.getBoolean("mostrar_loja"), rs.getBoolean("mostrar_nome"), rs.getBoolean("mostrar_marca"),
            rs.getBoolean("mostrar_preco"), rs.getBoolean("mostrar_barras"), rs.getBoolean("mostrar_codigo"),
            rs.getString("texto"), rs.getBoolean("mostrar_localizacao"));

    public List<ModeloEtiqueta> listar() {
        return jdbcTemplate.query("SELECT * FROM modelo_etiqueta ORDER BY id", MAPPER);
    }

    public Optional<ModeloEtiqueta> buscarPorId(int id) {
        return jdbcTemplate.query("SELECT * FROM modelo_etiqueta WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    public int inserir(ModeloEtiqueta modelo) {
        Integer id = jdbcTemplate.queryForObject("INSERT INTO modelo_etiqueta (" + COLUNAS
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id", Integer.class,
                valores(modelo));
        return id == null ? 0 : id;
    }

    public void atualizar(int id, ModeloEtiqueta modelo) {
        Object[] valores = java.util.Arrays.copyOf(valores(modelo), 20);
        valores[19] = id;
        jdbcTemplate.update("UPDATE modelo_etiqueta SET " + COLUNAS.replace(", ", " = ?, ") + " = ? WHERE id = ?",
                valores);
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM modelo_etiqueta WHERE id = ?", id);
    }

    private static Object[] valores(ModeloEtiqueta m) {
        return new Object[]{m.nome(), m.folha().name(), m.largura(), m.altura(), m.colunas(), m.linhas(),
                m.margemSuperior(), m.margemEsquerda(), m.espacoHorizontal(), m.espacoVertical(), m.fonte(),
                m.mostrarLoja(), m.mostrarNome(), m.mostrarMarca(), m.mostrarPreco(), m.mostrarBarras(),
                m.mostrarCodigo(), m.texto(), m.mostrarLocalizacao()};
    }
}
