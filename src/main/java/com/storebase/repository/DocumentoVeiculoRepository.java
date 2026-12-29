package com.storebase.repository;

import com.storebase.model.DocumentoVeiculo;
import com.storebase.model.DocumentoVeiculo.*;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
public class DocumentoVeiculoRepository {
    private static final String CONSULTA = """
            SELECT d.*, v.placa, v.numero_frota, v.situacao <> 'INATIVO' AS veiculo_ativo
            FROM frota_documento_veiculo d JOIN frota_veiculo v ON v.id=d.veiculo_id
            """;
    private static final RowMapper<DocumentoVeiculo> MAPEAR = DataClassRowMapper.newInstance(DocumentoVeiculo.class);
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate parametros;

    public DocumentoVeiculoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.parametros = new NamedParameterJdbcTemplate(jdbc);
    }

    public List<VeiculoOpcao> veiculos() {
        return jdbc.query("""
                SELECT id, placa, numero_frota, marca_modelo, situacao <> 'INATIVO' AS ativo
                FROM frota_veiculo ORDER BY numero_frota, placa
                """, DataClassRowMapper.newInstance(VeiculoOpcao.class));
    }

    public List<DocumentoVeiculo> listar(Integer veiculo, boolean historico) {
        return jdbc.query(CONSULTA + """
                WHERE (CAST(? AS INTEGER) IS NULL OR d.veiculo_id=?)
                    AND (? OR d.arquivado_em IS NULL)
                ORDER BY d.arquivado_em IS NOT NULL, d.vencimento NULLS LAST, v.numero_frota, d.nome, d.id DESC
                """, MAPEAR, veiculo, veiculo, historico);
    }

    public Optional<DocumentoVeiculo> buscar(int id, boolean travar) {
        return jdbc.query(CONSULTA + " WHERE d.id=?" + (travar ? " FOR UPDATE OF d" : ""), MAPEAR, id)
                .stream().findFirst();
    }

    public int inserir(Entrada e, Integer usuario, Integer renovadoDe) {
        return parametros.queryForObject("""
                INSERT INTO frota_documento_veiculo (veiculo_id, tipo, nome, chave_nome, situacao, pagamento, referencia, emissao,
                    vencimento, link, observacoes, usuario_id, renovado_de)
                VALUES (:veiculo, :tipo, :nome, :chaveNome, :situacao, :pagamento, :referencia, :emissao, :vencimento,
                    :link, :observacoes, :usuario, :renovadoDe) RETURNING id
                """, dados(e).addValue("usuario", usuario).addValue("renovadoDe", renovadoDe), Integer.class);
    }

    public void atualizar(int id, Entrada e) {
        parametros.update("""
                UPDATE frota_documento_veiculo SET tipo=:tipo, nome=:nome, chave_nome=:chaveNome, situacao=:situacao, pagamento=:pagamento,
                    referencia=:referencia, emissao=:emissao, vencimento=:vencimento, link=:link, observacoes=:observacoes,
                    revisao=revisao+1 WHERE id=:id
                """, dados(e).addValue("id", id));
    }

    public void arquivar(int id, String motivo, Integer usuario) {
        jdbc.update("""
                UPDATE frota_documento_veiculo SET arquivado_em=clock_timestamp(), arquivado_por=?,
                    motivo_arquivamento=?, revisao=revisao+1 WHERE id=?
                """, usuario, motivo, id);
    }

    private static MapSqlParameterSource dados(Entrada e) {
        return new MapSqlParameterSource().addValue("veiculo", e.veiculoId()).addValue("tipo", e.tipo().name())
                .addValue("nome", e.nome()).addValue("chaveNome", Normalizer.normalize(e.nome(), Normalizer.Form.NFC).toLowerCase(Locale.ROOT))
                .addValue("situacao", e.situacao().name()).addValue("pagamento", e.pagamento().name())
                .addValue("referencia", e.referencia()).addValue("emissao", e.emissao()).addValue("vencimento", e.vencimento())
                .addValue("link", e.link()).addValue("observacoes", e.observacoes());
    }
}
