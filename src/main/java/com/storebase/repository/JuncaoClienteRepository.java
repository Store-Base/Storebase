package com.storebase.repository;

import com.storebase.model.AnaliseClientes;
import com.storebase.model.AnaliseClientes.Parte;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** A analise do cadastro e a juncao de dois clientes. */
@Repository
public class JuncaoClienteRepository {

    /** As tabelas que apontam para o cliente, com o nome que aparece na Auditoria. */
    private static final Map<String, String> TABELAS = new LinkedHashMap<>();

    static {
        TABELAS.put("pedido", "vendas");
        TABELAS.put("orcamento", "orcamentos");
        TABELAS.put("devolucao", "devolucoes");
        TABELAS.put("conta_receber", "contas_a_receber");
        TABELAS.put("fatura", "faturas");
        TABELAS.put("movimento_credito", "lancamentos_de_credito");
        TABELAS.put("ordem_servico", "ordens_de_servico");
        TABELAS.put("venda_espera", "vendas_nao_finalizadas");
        TABELAS.put("nfse", "notas_de_servico");
        TABELAS.put("nota_manual", "notas_manuais");
        TABELAS.put("venda_repetida", "vendas_que_se_repetem");
        TABELAS.put("cliente_endereco", "enderecos");
        TABELAS.put("item_cliente", "itens_do_cliente");
        TABELAS.put("agendamento_ordem", "horarios_marcados");
        TABELAS.put("assinatura", "assinaturas");
        TABELAS.put("locacao", "locacoes");
        TABELAS.put("oficina_veiculo", "veiculos_oficina");
    }

    /** As colunas de cada parte. O documento tem tratamento proprio, porque e unico no banco. */
    private static final Map<Parte, List<String>> COLUNAS = Map.of(
            Parte.NOME, List.of("nome"),
            Parte.EMAIL, List.of("email"),
            Parte.TELEFONE, List.of("telefone"),
            Parte.CELULAR, List.of("celular"),
            Parte.ENDERECO, List.of("endereco", "cep", "logradouro", "numero", "complemento", "bairro", "cidade",
                    "uf", "codigo_ibge"),
            Parte.FISCAL, List.of("indicador_ie", "inscricao_estadual", "orgao_publico", "atividade", "cnae",
                    "regime_tributario", "finalidade_compra", "inscricao_municipal"));

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<AnaliseClientes.Resumo> ativos() {
        return jdbcTemplate.query("SELECT c.id, c.nome, c.cpf, c.email, c.telefone, c.celular, "
                        + "(SELECT COUNT(*) FROM pedido p WHERE p.cliente_id = c.id) AS compras "
                        + "FROM cliente c WHERE c.ativo = true ORDER BY c.nome, c.id",
                (rs, rowNum) -> new AnaliseClientes.Resumo(rs.getInt("id"), rs.getString("nome"), rs.getString("cpf"),
                        rs.getString("email"), rs.getString("telefone"), rs.getString("celular"),
                        rs.getInt("compras")));
    }

    /** Os pares ja conferidos, no formato "menor:maior". */
    public Set<String> diferentes() {
        return jdbcTemplate.query("SELECT menor_id, maior_id FROM clientes_diferentes",
                (rs, rowNum) -> rs.getInt(1) + ":" + rs.getInt(2)).stream().collect(Collectors.toSet());
    }

    public void marcarDiferentes(int menor, int maior, int funcionarioId) {
        jdbcTemplate.update("INSERT INTO clientes_diferentes (menor_id, maior_id, usuario_id) VALUES (?, ?, ?) "
                + "ON CONFLICT DO NOTHING", menor, maior, funcionarioId);
    }

    /** Ate o fim da transacao, sempre na ordem do id, para duas juncoes nao travarem uma a outra. */
    public void travar(int um, int outro) {
        jdbcTemplate.queryForList("SELECT id FROM cliente WHERE id IN (?, ?) ORDER BY id FOR UPDATE",
                Integer.class, um, outro);
    }

    /** Copia as partes escolhidas. */
    public void copiar(int manter, int remover, List<Parte> partes) {
        String colunas = partes.stream().filter(COLUNAS::containsKey).distinct()
                .flatMap(parte -> COLUNAS.get(parte).stream())
                .map(coluna -> coluna + " = o." + coluna).collect(Collectors.joining(", "));
        if (!colunas.isEmpty()) {
            jdbcTemplate.update("UPDATE cliente c SET " + colunas + " FROM cliente o WHERE c.id = ? AND o.id = ?",
                    manter, remover);
        }
    }

    /** Os dois documentos trocam de dono: cada um continua em um cadastro so. */
    public void trocarDocumentos(int manter, int remover, String documentoMantido, String documentoRemovido) {
        jdbcTemplate.update("UPDATE cliente SET cpf = ? WHERE id = ?", "~" + remover, remover);
        jdbcTemplate.update("UPDATE cliente SET cpf = ? WHERE id = ?", documentoRemovido, manter);
        jdbcTemplate.update("UPDATE cliente SET cpf = ? WHERE id = ?", documentoMantido, remover);
    }

    /** As anotacoes dos dois ficam: nada escrito sobre o cliente se perde. */
    public void juntarObservacoes(int manter, int remover) {
        jdbcTemplate.update("UPDATE cliente c SET observacoes = NULLIF(concat_ws(E'\\n', NULLIF(c.observacoes, ''), "
                + "NULLIF(NULLIF(o.observacoes, ''), c.observacoes)), '') FROM cliente o "
                + "WHERE c.id = ? AND o.id = ?", manter, remover);
    }

    /**
     * O que o cadastro mantido nao tem vem do outro: nascimento, grupo e preferencias. Quem pediu para nao receber
     * mensagens em qualquer um dos dois continua sem receber.
     */
    public void juntarRelacionamento(int manter, int remover) {
        jdbcTemplate.update("UPDATE cliente c SET data_nascimento = COALESCE(c.data_nascimento, o.data_nascimento), "
                + "grupo_id = COALESCE(c.grupo_id, o.grupo_id), "
                + "aceita_mensagens = c.aceita_mensagens AND o.aceita_mensagens FROM cliente o "
                + "WHERE c.id = ? AND o.id = ?", manter, remover);
        jdbcTemplate.update("UPDATE cliente_preferencia p SET cliente_id = ? WHERE cliente_id = ? AND NOT EXISTS "
                + "(SELECT 1 FROM cliente_preferencia q WHERE q.cliente_id = ? AND q.campo_id = p.campo_id)",
                manter, remover, manter);
        jdbcTemplate.update("UPDATE cliente SET grupo_id = NULL WHERE id = ?", remover);
    }

    /** O credito se soma, mesmo que passe do limite do cadastro mantido. */
    public void passarCredito(int manter, int remover) {
        jdbcTemplate.update("UPDATE cliente c SET saldo_credito = c.saldo_credito + o.saldo_credito FROM cliente o "
                + "WHERE c.id = ? AND o.id = ?", manter, remover);
        jdbcTemplate.update("UPDATE cliente SET saldo_credito = 0 WHERE id = ?", remover);
    }

    /** Cada cliente tem uma indicacao so: fica a do mantido, e ninguem indica a si mesmo. */
    public void juntarIndicacoes(int manter, int remover) {
        jdbcTemplate.update("DELETE FROM indicacao WHERE (indicador_id = ? AND indicado_id = ?) "
                + "OR (indicador_id = ? AND indicado_id = ?)", manter, remover, remover, manter);
        jdbcTemplate.update("DELETE FROM indicacao WHERE indicado_id = ? AND EXISTS "
                + "(SELECT 1 FROM indicacao WHERE indicado_id = ?)", remover, manter);
        jdbcTemplate.update("UPDATE indicacao SET indicado_id = ? WHERE indicado_id = ?", manter, remover);
        jdbcTemplate.update("UPDATE indicacao SET indicador_id = ? WHERE indicador_id = ?", manter, remover);
    }

    /** @return quantos registros passaram de um cliente para o outro, por tipo, so os tipos que tinham algum */
    public Map<String, Integer> mover(int manter, int remover) {
        Map<String, Integer> movidos = new LinkedHashMap<>();
        TABELAS.forEach((tabela, nome) -> {
            int linhas = jdbcTemplate.update("UPDATE " + tabela + " SET cliente_id = ? WHERE cliente_id = ?",
                    manter, remover);
            if (linhas > 0) {
                movidos.put(nome, linhas);
            }
        });
        int tarefas = jdbcTemplate.update("UPDATE tarefa SET vinculo_id = ? WHERE vinculo_tipo = 'CLIENTE' "
                + "AND vinculo_id = ?", manter, remover);
        if (tarefas > 0) {
            movidos.put("tarefas_da_agenda", tarefas);
        }
        return movidos;
    }
}
