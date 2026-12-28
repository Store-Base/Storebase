package com.storebase.repository;

import com.storebase.model.Cliente;
import com.storebase.model.Endereco;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ClienteEnderecoRepository {

    private static final RowMapper<Endereco> MAPPER = (rs, n) -> new Endereco(rs.getInt("id"), rs.getString("nome"),
            rs.getString("cep"), rs.getString("logradouro"), rs.getString("numero"), rs.getString("complemento"),
            rs.getString("bairro"), rs.getString("cidade"), rs.getString("uf"), rs.getString("codigo_ibge"));

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Endereco> listar(int clienteId) {
        return jdbcTemplate.query("SELECT * FROM cliente_endereco WHERE cliente_id = ? AND ativo ORDER BY nome, id",
                MAPPER, clienteId);
    }

    public Optional<Endereco> buscar(int clienteId, int id) {
        return jdbcTemplate.query("SELECT * FROM cliente_endereco WHERE id = ? AND cliente_id = ? AND ativo", MAPPER,
                id, clienteId).stream().findFirst();
    }

    public int inserir(int clienteId, Endereco e) {
        return jdbcTemplate.queryForObject("INSERT INTO cliente_endereco (cliente_id, nome, cep, logradouro, numero, "
                + "complemento, bairro, cidade, uf, codigo_ibge) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, clienteId, e.nome(), e.cep(), e.logradouro(), e.numero(), e.complemento(), e.bairro(),
                e.cidade(), e.uf(), e.codigoIbge());
    }

    public void atualizar(int id, Endereco e) {
        jdbcTemplate.update("UPDATE cliente_endereco SET nome = ?, cep = ?, logradouro = ?, numero = ?, "
                + "complemento = ?, bairro = ?, cidade = ?, uf = ?, codigo_ibge = ? WHERE id = ?", e.nome(), e.cep(),
                e.logradouro(), e.numero(), e.complemento(), e.bairro(), e.cidade(), e.uf(), e.codigoIbge(), id);
    }

    public void excluir(int id) {
        jdbcTemplate.update("UPDATE cliente_endereco SET ativo = FALSE WHERE id = ?", id);
    }

    /**
     * O cliente com o endereco escolhido no lugar do principal, para impostos e notas. Vale tambem o endereco ja
     * excluido: o pedido antigo continua apontando para ele.
     */
    public Cliente aplicar(Cliente cliente, Integer enderecoId) {
        if (cliente == null || enderecoId == null) {
            return cliente;
        }
        jdbcTemplate.query("SELECT * FROM cliente_endereco WHERE id = ? AND cliente_id = ?", MAPPER, enderecoId,
                cliente.getId()).stream().findFirst().ifPresent(e -> {
            cliente.setCep(e.cep());
            cliente.setLogradouro(e.logradouro());
            cliente.setNumero(e.numero());
            cliente.setComplemento(e.complemento());
            cliente.setBairro(e.bairro());
            cliente.setCidade(e.cidade());
            cliente.setUf(e.uf());
            cliente.setCodigoIbge(e.codigoIbge());
            cliente.setEndereco(String.join(", ", java.util.stream.Stream.of(e.logradouro(), e.numero(),
                    e.bairro(), e.cidade(), e.uf()).filter(parte -> parte != null).toList()));
        });
        return cliente;
    }
}
