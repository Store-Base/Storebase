package com.storebase.repository;

import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.Cliente;
import com.storebase.model.Pagina;
import com.storebase.util.BuscaSql;
import com.storebase.util.DocumentoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
public class ClienteRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<Cliente> MAPPER = (rs, rowNum) -> {
        Cliente c = new Cliente();
        c.setId(rs.getInt("id"));
        c.setNome(rs.getString("nome"));
        c.setCpf(rs.getString("cpf"));
        c.setEmail(rs.getString("email"));
        c.setEndereco(rs.getString("endereco"));
        c.setTelefone(rs.getString("telefone"));
        c.setCelular(rs.getString("celular"));
        c.setCep(rs.getString("cep"));
        c.setLogradouro(rs.getString("logradouro"));
        c.setNumero(rs.getString("numero"));
        c.setComplemento(rs.getString("complemento"));
        c.setBairro(rs.getString("bairro"));
        c.setCidade(rs.getString("cidade"));
        c.setUf(rs.getString("uf"));
        c.setCodigoIbge(rs.getString("codigo_ibge"));
        c.setIndicadorIe(rs.getObject("indicador_ie", Integer.class));
        c.setInscricaoEstadual(rs.getString("inscricao_estadual"));
        c.setOrgaoPublico(rs.getBoolean("orgao_publico"));
        c.setAtividade(rs.getString("atividade"));
        c.setCnae(rs.getString("cnae"));
        c.setRegimeTributario(rs.getString("regime_tributario"));
        c.setFinalidadeCompra(rs.getString("finalidade_compra"));
        c.setInscricaoMunicipal(rs.getString("inscricao_municipal"));
        c.setObservacoes(rs.getString("observacoes"));
        c.setDataNascimento(rs.getString("data_nascimento"));
        c.setAceitaMensagens(rs.getBoolean("aceita_mensagens"));
        c.setGrupoId(rs.getObject("grupo_id", Integer.class));
        c.setSaldoCredito(Dinheiro.ler(rs, "saldo_credito"));
        c.setLimiteCredito(rs.getBigDecimal("limite_credito"));
        c.setAtivo(rs.getBoolean("ativo")); // Mapeando o status do banco para o objeto!
        return c;
    };

    public void salvar(Cliente cliente) {
        String sql = "INSERT INTO cliente (nome, cpf, email, endereco, telefone, observacoes, celular, "
                + "cep, logradouro, numero, complemento, bairro, cidade, uf, codigo_ibge, "
                + "indicador_ie, inscricao_estadual, orgao_publico, atividade, cnae, "
                + "regime_tributario, finalidade_compra, inscricao_municipal, data_nascimento, aceita_mensagens) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS DATE), ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(conn -> {
            PreparedStatement stmt = conn.prepareStatement(sql, new String[]{"id"});
            stmt.setString(1, cliente.getNome());
            stmt.setString(2, cliente.getCpf());
            stmt.setString(3, cliente.getEmail());
            stmt.setString(4, cliente.getEndereco());
            stmt.setString(5, cliente.getTelefone());
            stmt.setString(6, cliente.getObservacoes());
            stmt.setString(7, cliente.getCelular());
            stmt.setString(8, cliente.getCep());
            stmt.setString(9, cliente.getLogradouro());
            stmt.setString(10, cliente.getNumero());
            stmt.setString(11, cliente.getComplemento());
            stmt.setString(12, cliente.getBairro());
            stmt.setString(13, cliente.getCidade());
            stmt.setString(14, cliente.getUf());
            stmt.setString(15, cliente.getCodigoIbge());
            stmt.setObject(16, cliente.getIndicadorIe(), Types.SMALLINT);
            stmt.setString(17, cliente.getInscricaoEstadual());
            stmt.setBoolean(18, cliente.getOrgaoPublico());
            stmt.setString(19, cliente.getAtividade());
            stmt.setString(20, cliente.getCnae());
            stmt.setString(21, cliente.getRegimeTributario());
            stmt.setString(22, cliente.getFinalidadeCompra());
            stmt.setString(23, cliente.getInscricaoMunicipal());
            stmt.setString(24, cliente.getDataNascimento());
            stmt.setBoolean(25, cliente.getAceitaMensagens() == null || cliente.getAceitaMensagens());
            return stmt;
        }, keyHolder);
        cliente.setId(keyHolder.getKey().intValue());
    }

    public void atualizar(Cliente cliente) {
        String sql = "UPDATE cliente SET nome = ?, cpf = ?, email = ?, endereco = ?, telefone = ?, observacoes = ?, celular = ?, "
                + "cep = ?, logradouro = ?, numero = ?, complemento = ?, bairro = ?, cidade = ?, uf = ?, codigo_ibge = ?, "
                + "indicador_ie = ?, inscricao_estadual = ?, orgao_publico = ?, atividade = ?, cnae = ?, "
                + "regime_tributario = ?, finalidade_compra = ?, inscricao_municipal = ?, data_nascimento = CAST(? AS DATE), "
                + "aceita_mensagens = ?, ativo = ? WHERE id = ?";
        jdbcTemplate.update(sql,
                cliente.getNome(), cliente.getCpf(), cliente.getEmail(),
                cliente.getEndereco(), cliente.getTelefone(), cliente.getObservacoes(),
                cliente.getCelular(), cliente.getCep(), cliente.getLogradouro(), cliente.getNumero(),
                cliente.getComplemento(), cliente.getBairro(), cliente.getCidade(), cliente.getUf(),
                cliente.getCodigoIbge(), cliente.getIndicadorIe(), cliente.getInscricaoEstadual(),
                cliente.getOrgaoPublico(), cliente.getAtividade(), cliente.getCnae(), cliente.getRegimeTributario(),
                cliente.getFinalidadeCompra(), cliente.getInscricaoMunicipal(),
                cliente.getDataNascimento(), cliente.getAceitaMensagens(), cliente.isAtivo(), cliente.getId());
    }

    // Mantivemos o método deletar, mas agora ele faz o Soft Delete direto no banco por segurança!
    public void deletar(int id) {
        jdbcTemplate.update("UPDATE cliente SET ativo = false WHERE id=?", id);
    }

    public Optional<Cliente> buscarPorId(int id) {
        String sql = "SELECT * FROM cliente WHERE id=? AND ativo = true";
        return jdbcTemplate.query(sql, MAPPER, id).stream().findFirst();
    }

    public List<Cliente> listarTodos() {
        return jdbcTemplate.query("SELECT * FROM cliente WHERE ativo = true", MAPPER);
    }

    /** Procura no nome, no e-mail, no documento (com ou sem mascara) e no codigo automatico. */
    public Pagina<Cliente> listarPagina(int page, int size, String search) {
        return listarPagina(page, size, search, null);
    }

    /** @param apenas os ids que podem aparecer; nulo, todos */
    public Pagina<Cliente> listarPagina(int page, int size, String search, Collection<Integer> apenas) {
        String filtro = "ativo = true";
        List<Object> parametros = new ArrayList<>();
        if (!search.isBlank()) {
            filtro += " AND (" + BuscaSql.coluna("nome") + " OR " + BuscaSql.coluna("email") + " OR id = ?";
            String termo = BuscaSql.contem(search);
            parametros.addAll(List.of(termo, termo, BuscaSql.codigo(search)));
            String documento = DocumentoUtil.limpar(search);
            if (!documento.isEmpty()) {
                filtro += " OR cpf LIKE ?";
                parametros.add("%" + documento + "%");
            }
            filtro += ")";
        }
        if (apenas != null) {
            if (apenas.isEmpty()) {
                filtro += " AND FALSE";
            } else {
                filtro += " AND id IN (" + String.join(", ", Collections.nCopies(apenas.size(), "?")) + ")";
                parametros.addAll(apenas);
            }
        }
        return Paginador.consultar(jdbcTemplate, MAPPER, "cliente", filtro, parametros, page, size);
    }

    public List<Cliente> buscarPorNome(String nome) {
        String sql = "SELECT * FROM cliente WHERE nome ILIKE ? AND ativo = true ORDER BY nome";
        return jdbcTemplate.query(sql, MAPPER, "%" + nome + "%");
    }

    /** Traz tambem o cliente excluido, porque o documento dele continua ocupado no banco. */
    public Optional<Cliente> buscarPorCpf(String cpf) {
        String sql = "SELECT * FROM cliente WHERE cpf=?";
        return jdbcTemplate.query(sql, MAPPER, cpf).stream().findFirst();
    }
}
