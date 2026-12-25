package com.storebase.api;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** As chaves e o registro de acessos sao do banco todo (global.sql). */
@Repository
public class ChaveApiRepository {

    @Autowired
    private JdbcTemplate jdbc;

    private static final String CHAVES = "SELECT c.*, e.nome AS empresa, u.nome AS autor FROM chave_api c "
            + "JOIN empresa e ON e.id = c.empresa_id JOIN usuario u ON u.id = c.criada_por ";

    private static final RowMapper<ChaveApi> CHAVE = (rs, n) -> new ChaveApi(rs.getInt("id"), rs.getString("nome"),
            rs.getInt("empresa_id"), rs.getString("empresa"), rs.getString("prefixo"),
            recursos(rs.getString("recursos")), rs.getBoolean("dados_pessoais"), rs.getInt("limite_minuto"),
            rs.getObject("criada_em", LocalDateTime.class), rs.getString("autor"),
            rs.getObject("cancelada_em", LocalDateTime.class), rs.getObject("ultimo_uso", LocalDateTime.class));

    private static Set<Recurso> recursos(String texto) {
        return Arrays.stream(texto.split(",")).map(Recurso::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Recurso.class)));
    }

    public int inserir(String nome, int empresa, String prefixo, String resumo, Set<Recurso> recursos,
                       boolean dadosPessoais, int limiteMinuto, int autor) {
        return jdbc.queryForObject("INSERT INTO chave_api (nome, empresa_id, prefixo, resumo, recursos, "
                        + "dados_pessoais, limite_minuto, criada_por) VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, nome, empresa, prefixo, resumo,
                recursos.stream().map(Enum::name).collect(Collectors.joining(",")), dadosPessoais, limiteMinuto,
                autor);
    }

    public List<ChaveApi> listar(int empresa) {
        return jdbc.query(CHAVES + "WHERE c.empresa_id = ? ORDER BY c.cancelada_em IS NOT NULL, c.id DESC", CHAVE,
                empresa);
    }

    /** So chave em vigor, de empresa ativa. */
    public Optional<ChaveApi> porResumo(String resumo) {
        return jdbc.query(CHAVES + "WHERE c.resumo = ? AND c.cancelada_em IS NULL AND e.ativa", CHAVE, resumo)
                .stream().findFirst();
    }

    public boolean cancelar(int id, int empresa, int autor) {
        return jdbc.update("UPDATE chave_api SET cancelada_em = NOW(), cancelada_por = ? "
                + "WHERE id = ? AND empresa_id = ? AND cancelada_em IS NULL", autor, id, empresa) > 0;
    }

    public void registrar(int chave, String caminho, int status, String origem) {
        jdbc.update("INSERT INTO acesso_api (chave_id, caminho, status, origem) VALUES (?, ?, ?, ?)", chave,
                caminho.length() > 300 ? caminho.substring(0, 300) : caminho, status, origem);
        jdbc.update("UPDATE chave_api SET ultimo_uso = NOW() WHERE id = ?", chave);
    }

    public List<ChaveApi.Acesso> acessos(int empresa, int quantos) {
        return jdbc.query("SELECT a.*, c.nome AS chave FROM acesso_api a JOIN chave_api c ON c.id = a.chave_id "
                        + "WHERE c.empresa_id = ? ORDER BY a.quando DESC, a.id DESC LIMIT ?",
                (rs, n) -> new ChaveApi.Acesso(rs.getLong("id"), rs.getObject("quando", LocalDateTime.class),
                        rs.getString("chave"), rs.getString("caminho"), rs.getInt("status"), rs.getString("origem")),
                empresa, quantos);
    }

    public void apagarAcessosAntes(LocalDateTime limite) {
        jdbc.update("DELETE FROM acesso_api WHERE quando < ?", limite);
    }
}
