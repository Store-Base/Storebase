package com.storebase.repository;

import com.storebase.model.CadastroCompartilhado.Tipo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Le e grava os cadastros de todas as empresas de uma vez, sempre com o nome do esquema no SQL. A copia em si e feita
 * pelas funcoes do banco (global.sql), as mesmas que os gatilhos usam.
 */
@Repository
public class CadastroCompartilhadoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public boolean porEmpresa(Tipo tipo) {
        String coluna = tipo == Tipo.PRODUTO ? "produto_por_empresa" : "cliente_por_empresa";
        return jdbcTemplate.queryForList("SELECT " + coluna + " FROM configuracao_cadastro WHERE id = 1", Boolean.class)
                .stream().findFirst().orElse(true);
    }

    public void definirPorEmpresa(Tipo tipo, boolean porEmpresa) {
        String coluna = tipo == Tipo.PRODUTO ? "produto_por_empresa" : "cliente_por_empresa";
        jdbcTemplate.update("UPDATE configuracao_cadastro SET " + coluna + " = ? WHERE id = 1", porEmpresa);
    }

    /** Uma juncao ou separacao por vez, e sem empresa nova no meio. Solta no fim da transacao. */
    public void travar() {
        jdbcTemplate.queryForList("SELECT pg_advisory_xact_lock(hashtext('storebase.cadastro'))");
    }

    /** As copias feitas daqui ate o fim da transacao nao disparam outras. */
    public void suspenderReplicacao() {
        jdbcTemplate.queryForList("SELECT set_config('storebase.replicando', 'sim', true)");
    }

    public void retomarReplicacao() {
        jdbcTemplate.queryForList("SELECT set_config('storebase.replicando', '', true)");
    }

    /** O nome do esquema da empresa principal. */
    public String esquemaBase() {
        return jdbcTemplate.queryForObject("SELECT n.nspname FROM pg_class t JOIN pg_namespace n "
                + "ON n.oid = t.relnamespace WHERE t.oid = 'empresa'::regclass", String.class);
    }

    public List<Map<String, Object>> produtos(String esquema) {
        return jdbcTemplate.queryForList(("SELECT p.id, p.codigo AS chave, p.nome, p.categoria, p.codigo_barras, "
                + "p.marca, p.unidade_tributavel, p.casas_quantidade, p.ncm, p.cfop, p.cst, p.cest, p.origem, p.icms, "
                + "p.ipi, p.pis, p.cofins, p.incide_imposto_seletivo, p.tamanho, p.cor, p.ativo, p.kit, "
                + "(SELECT md5(f.imagem) FROM %1$s.produto_foto f WHERE f.produto_id = p.id) AS foto "
                + "FROM %1$s.produto p ORDER BY p.id").formatted(conferir(esquema)));
    }

    public List<Map<String, Object>> clientes(String esquema) {
        return jdbcTemplate.queryForList(("SELECT c.id, c.cpf AS chave, c.nome, c.email, c.endereco, c.telefone, "
                + "c.celular, c.cep, c.logradouro, c.numero, c.complemento, c.bairro, c.cidade, c.uf, c.codigo_ibge, "
                + "c.indicador_ie, c.inscricao_estadual, c.orgao_publico, c.atividade, c.cnae, c.regime_tributario, "
                + "c.finalidade_compra, c.inscricao_municipal, c.data_nascimento, c.aceita_mensagens, c.ativo "
                + "FROM %1$s.cliente c ORDER BY c.id").formatted(conferir(esquema)));
    }

    public List<Map<String, Object>> enderecos(String esquema) {
        return jdbcTemplate.queryForList(("SELECT e.id, c.cadastro_id AS dono, e.nome, e.logradouro, e.numero, "
                + "e.cep, e.ativo FROM %1$s.cliente_endereco e JOIN %1$s.cliente c ON c.id = e.cliente_id "
                + "WHERE c.cadastro_id IS NOT NULL ORDER BY e.id").formatted(conferir(esquema)));
    }

    public void trocarCodigo(String esquema, int produtoId, String codigo) {
        jdbcTemplate.update("UPDATE " + conferir(esquema) + ".produto SET codigo = ? WHERE id = ?", codigo, produtoId);
    }

    public long novoNumero() {
        return jdbcTemplate.queryForObject("SELECT nextval('cadastro_compartilhado_seq')", Long.class);
    }

    public void numerar(Tipo tipo, String esquema, int id, long numero) {
        numerar(tipo == Tipo.PRODUTO ? "produto" : "cliente", esquema, id, numero);
    }

    public void numerarEndereco(String esquema, int id, long numero) {
        numerar("cliente_endereco", esquema, id, numero);
    }

    private void numerar(String tabela, String esquema, int id, long numero) {
        jdbcTemplate.update("UPDATE " + conferir(esquema) + "." + tabela + " SET cadastro_id = ? WHERE id = ?",
                numero, id);
    }

    /** Desfaz a ligacao entre as copias: cada empresa fica com o que tem. */
    public void soltar(Tipo tipo, String esquema) {
        conferir(esquema);
        List<String> tabelas = tipo == Tipo.PRODUTO ? List.of("produto") : List.of("cliente", "cliente_endereco");
        tabelas.forEach(tabela -> jdbcTemplate.update("UPDATE " + esquema + "." + tabela
                + " SET cadastro_id = NULL WHERE cadastro_id IS NOT NULL"));
    }

    public void copiar(String tabela, String origem, String destino, long numero) {
        jdbcTemplate.queryForList("SELECT CAST(copiar_cadastro(?, ?, ?, ?) AS text)", tabela, origem, destino, numero);
    }

    public void copiarFoto(String origem, String destino, long numero) {
        jdbcTemplate.queryForList("SELECT CAST(copiar_foto_do_cadastro(?, ?, ?) AS text)", origem, destino, numero);
    }

    /** Os numeros ja em uso num esquema, para a empresa nova receber os mesmos cadastros. */
    public List<Long> numeros(String tabela, String esquema) {
        return jdbcTemplate.queryForList("SELECT cadastro_id FROM " + conferir(esquema) + "." + tabela
                + " WHERE cadastro_id IS NOT NULL ORDER BY id", Long.class);
    }

    /** Na empresa em uso. */
    public Optional<Long> numeroDe(Tipo tipo, int id) {
        String tabela = tipo == Tipo.PRODUTO ? "produto" : "cliente";
        return jdbcTemplate.queryForList("SELECT cadastro_id FROM " + tabela + " WHERE id = ? "
                + "AND cadastro_id IS NOT NULL", Long.class, id).stream().findFirst();
    }

    /** Na empresa em uso. */
    public Optional<Integer> idDe(Tipo tipo, long numero) {
        String tabela = tipo == Tipo.PRODUTO ? "produto" : "cliente";
        return jdbcTemplate.queryForList("SELECT id FROM " + tabela + " WHERE cadastro_id = ?", Integer.class, numero)
                .stream().findFirst();
    }

    private static String conferir(String esquema) {
        if (!esquema.matches("[a-z0-9_]+")) {
            throw new IllegalStateException("Nome de esquema inválido: " + esquema);
        }
        return esquema;
    }
}
