package com.storebase.service;

import com.storebase.model.Montador.Coluna;
import com.storebase.model.Montador.Filtro;
import com.storebase.model.Montador.Fonte;
import com.storebase.model.Montador.NovoSalvo;
import com.storebase.model.Montador.Pedido;
import com.storebase.model.Montador.Resultado;
import com.storebase.model.Montador.Salvo;
import com.storebase.model.Montador.Tipo;
import com.storebase.model.Montador.Total;
import com.storebase.repository.MontadorRepository;
import com.storebase.security.Tela;
import com.storebase.util.BuscaSql;
import com.storebase.util.Permissao;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Relatorios montados pela pessoa. Todo pedaco de SQL sai das listas abaixo: o que vem de fora so escolhe entre elas
 * ou vai como parametro. Cada fonte pede, alem do montador, a tela que ja mostra aqueles dados.
 */
@Service
public class MontadorService {

    static final int LIMITE = 5000;
    private static final int AGRUPAMENTOS = 3;
    private static final int FILTROS = 10;

    /** @param telas sem alguma delas, a coluna nao existe para a pessoa; vazio, todos */
    private record Campo(String chave, String titulo, Tipo tipo, String sql, Tela... telas) {
    }

    /** @param onde condicao fixa; data, a expressao que o periodo filtra */
    private record Origem(String chave, String titulo, String de, String onde, String data, String nomeData,
                          List<Tela> telas, List<Campo> campos) {
    }

    private static Campo texto(String chave, String titulo, String sql, Tela... telas) {
        return new Campo(chave, titulo, Tipo.TEXTO, sql, telas);
    }

    private static Campo numero(String chave, String titulo, String sql, Tela... telas) {
        return new Campo(chave, titulo, Tipo.NUMERO, sql, telas);
    }

    private static Campo dinheiro(String chave, String titulo, String sql, Tela... telas) {
        return new Campo(chave, titulo, Tipo.DINHEIRO, sql, telas);
    }

    private static Campo data(String chave, String titulo, String sql, Tela... telas) {
        return new Campo(chave, titulo, Tipo.DATA, sql, telas);
    }

    /** Custo so para quem ja ve o custo em outra tela. */
    private static final Tela[] CUSTO = {Tela.PRODUTOS, Tela.DRE};

    private static final String FORMA = "COALESCE((SELECT f.nome FROM forma_pagamento f "
            + "WHERE f.codigo = p.forma_pagamento), p.forma_pagamento)";

    private static final String SITUACAO = "CASE WHEN c.valor_pago >= c.valor THEN 'Paga' "
            + "WHEN c.vencimento < CURRENT_DATE THEN 'Vencida' ELSE 'A vencer' END";

    private static final String COMPRAS = "(SELECT %s FROM pedido p WHERE p.cliente_id = k.id "
            + "AND p.cancelada_em IS NULL)";

    private static final Map<String, Origem> ORIGENS = new LinkedHashMap<>();

    private static void origem(Origem origem) {
        ORIGENS.put(origem.chave(), origem);
    }

    static {
        origem(new Origem("VENDAS", "Vendas",
                "pedido p LEFT JOIN cliente k ON k.id = p.cliente_id JOIN usuario u ON u.id = p.usuario_id",
                "p.cancelada_em IS NULL", "CAST(p.data AS DATE)", "Data do pedido de venda", List.of(Tela.RELATORIO_VENDAS),
                List.of(numero("numero", "Pedido de venda nº", "p.id"),
                        data("data", "Data", "CAST(p.data AS DATE)"),
                        texto("mes", "Mês", "to_char(p.data, 'YYYY-MM')"),
                        texto("cliente", "Cliente", "k.nome"),
                        texto("cidade", "Cidade do cliente", "k.cidade"),
                        texto("vendedor", "Vendedor", "u.nome"),
                        texto("pagamento", "Forma de pagamento", FORMA),
                        numero("parcelas", "Parcelas", "p.parcelas"),
                        dinheiro("desconto", "Desconto", "p.desconto"),
                        dinheiro("total", "Total", "p.valor_total"),
                        dinheiro("devolvido", "Devolvido", "p.valor_devolvido"),
                        dinheiro("liquido", "Líquido", "p.valor_total - p.valor_devolvido"))));
        origem(new Origem("ITENS", "Itens vendidos",
                "item_pedido i JOIN pedido p ON p.id = i.pedido_id JOIN produto pr ON pr.id = i.produto_id "
                        + "LEFT JOIN cliente k ON k.id = p.cliente_id JOIN usuario u ON u.id = p.usuario_id",
                "p.cancelada_em IS NULL", "CAST(p.data AS DATE)", "Data do pedido de venda", List.of(Tela.RELATORIO_PRODUTOS),
                List.of(numero("numero", "Pedido de venda nº", "p.id"),
                        data("data", "Data", "CAST(p.data AS DATE)"),
                        texto("mes", "Mês", "to_char(p.data, 'YYYY-MM')"),
                        texto("codigo", "Código", "pr.codigo"),
                        texto("produto", "Produto", "pr.nome"),
                        texto("categoria", "Categoria", "pr.categoria"),
                        texto("marca", "Marca", "pr.marca"),
                        texto("tamanho", "Tamanho", "pr.tamanho"),
                        texto("cor", "Cor", "pr.cor"),
                        texto("cliente", "Cliente", "k.nome"),
                        texto("vendedor", "Vendedor", "u.nome"),
                        numero("quantidade", "Quantidade", "i.quantidade - i.quantidade_devolvida"),
                        dinheiro("preco", "Preço unitário", "i.preco_unitario"),
                        dinheiro("desconto", "Desconto unitário", "i.desconto_unitario"),
                        dinheiro("total", "Total do item",
                                "i.quantidade * (i.preco_unitario - i.desconto_unitario) - i.valor_devolvido"),
                        dinheiro("custo", "Custo",
                                "i.custo_unitario * (i.quantidade - i.quantidade_devolvida)", CUSTO))));
        origem(new Origem("CLIENTES", "Clientes", "cliente k LEFT JOIN grupo_cliente g ON g.id = k.grupo_id",
                "k.ativo", null, null, List.of(Tela.RELATORIO_CLIENTES),
                List.of(numero("codigo", "Código", "k.id"),
                        texto("nome", "Nome", "k.nome"),
                        texto("documento", "CPF ou CNPJ", "k.cpf"),
                        texto("email", "E-mail", "k.email"),
                        texto("celular", "Celular", "k.celular"),
                        texto("cidade", "Cidade", "k.cidade"),
                        texto("uf", "UF", "k.uf"),
                        texto("grupo", "Grupo", "g.nome"),
                        data("nascimento", "Nascimento", "k.data_nascimento"),
                        texto("mesAniversario", "Mês do aniversário", "to_char(k.data_nascimento, 'MM')"),
                        numero("compras", "Compras", COMPRAS.formatted("COUNT(*)")),
                        dinheiro("comprado", "Total comprado",
                                COMPRAS.formatted("COALESCE(SUM(p.valor_total - p.valor_devolvido), 0)")),
                        data("ultima", "Última compra", COMPRAS.formatted("CAST(MAX(p.data) AS DATE)")))));
        origem(new Origem("PRODUTOS", "Produtos e estoque", "produto pr", "pr.ativo", null, null,
                List.of(Tela.RELATORIO_ESTOQUE),
                List.of(texto("codigo", "Código", "pr.codigo"),
                        texto("nome", "Produto", "pr.nome"),
                        texto("categoria", "Categoria", "pr.categoria"),
                        texto("marca", "Marca", "pr.marca"),
                        texto("tamanho", "Tamanho", "pr.tamanho"),
                        texto("cor", "Cor", "pr.cor"),
                        dinheiro("preco", "Preço de venda", "pr.preco_venda"),
                        dinheiro("custo", "Custo", "pr.custo", CUSTO),
                        numero("estoque", "Em estoque", "pr.quantidade_estoque"),
                        numero("minimo", "Estoque mínimo", "pr.estoque_minimo"),
                        dinheiro("valorVenda", "Valor do estoque (venda)", "pr.quantidade_estoque * pr.preco_venda"),
                        dinheiro("valorCusto", "Valor do estoque (custo)", "pr.quantidade_estoque * pr.custo",
                                CUSTO))));
        origem(new Origem("RECEBER", "Contas a receber",
                "conta_receber c JOIN cliente k ON k.id = c.cliente_id", "c.cancelada_em IS NULL", "c.vencimento",
                "Vencimento", List.of(Tela.CONTAS_RECEBER, Tela.DEBITO_CLIENTE, Tela.FATURAS),
                List.of(texto("cliente", "Cliente", "k.nome"),
                        texto("descricao", "Descrição", "c.descricao"),
                        numero("parcela", "Parcela", "c.parcela"),
                        data("emissao", "Emissão", "c.emissao"),
                        data("vencimento", "Vencimento", "c.vencimento"),
                        texto("mes", "Mês do vencimento", "to_char(c.vencimento, 'YYYY-MM')"),
                        texto("situacao", "Situação", SITUACAO),
                        dinheiro("valor", "Valor", "c.valor"),
                        dinheiro("pago", "Recebido", "c.valor_pago"),
                        dinheiro("saldo", "Falta", "c.valor - c.valor_pago"))));
        origem(new Origem("PAGAR", "Contas a pagar",
                "conta_pagar c LEFT JOIN fornecedor f ON f.id = c.fornecedor_id "
                        + "LEFT JOIN plano_conta pc ON pc.id = c.plano_conta_id",
                "c.cancelada_em IS NULL", "c.vencimento", "Vencimento", List.of(Tela.CONTAS_PAGAR),
                List.of(texto("fornecedor", "Fornecedor", "f.nome"),
                        texto("tipo", "Tipo (plano de contas)", "pc.nome"),
                        texto("descricao", "Descrição", "c.descricao"),
                        numero("parcela", "Parcela", "c.parcela"),
                        data("emissao", "Emissão", "c.emissao"),
                        data("vencimento", "Vencimento", "c.vencimento"),
                        texto("mes", "Mês do vencimento", "to_char(c.vencimento, 'YYYY-MM')"),
                        texto("situacao", "Situação", SITUACAO),
                        dinheiro("valor", "Valor", "c.valor"),
                        dinheiro("pago", "Pago", "c.valor_pago"),
                        dinheiro("saldo", "Falta", "c.valor - c.valor_pago"))));
    }

    private static final Map<String, String> FUNCOES =
            Map.of("SOMA", "SUM", "MEDIA", "AVG", "MINIMO", "MIN", "MAXIMO", "MAX");
    private static final Map<String, String> NOME_FUNCAO =
            Map.of("SOMA", "Soma", "MEDIA", "Média", "MINIMO", "Menor", "MAXIMO", "Maior");

    @Autowired
    private MontadorRepository repository;

    @Autowired
    private ObjectMapper json;

    /** As fontes e colunas que a pessoa pode usar. */
    public List<Fonte> fontes() {
        return ORIGENS.values().stream().filter(o -> Permissao.temAlguma(o.telas().toArray(Tela[]::new)))
                .map(o -> new Fonte(o.chave(), o.titulo(), o.nomeData(), campos(o).values().stream()
                        .map(MontadorService::coluna).toList()))
                .toList();
    }

    private static Coluna coluna(Campo campo) {
        return new Coluna(campo.chave(), campo.titulo(), campo.tipo());
    }

    private static Map<String, Campo> campos(Origem origem) {
        return origem.campos().stream()
                .filter(campo -> campo.telas().length == 0 || Permissao.temAlguma(campo.telas()))
                .collect(Collectors.toMap(Campo::chave, campo -> campo, (a, b) -> a, LinkedHashMap::new));
    }

    private static Origem origemPermitida(String chave) {
        Origem origem = chave == null ? null : ORIGENS.get(chave);
        if (origem == null) {
            throw new IllegalArgumentException("Escolha de onde vêm os dados.");
        }
        if (!Permissao.temAlguma(origem.telas().toArray(Tela[]::new))) {
            throw new AccessDeniedException("Você não tem acesso aos dados de " + origem.titulo() + ".");
        }
        return origem;
    }

    private static Campo campo(Map<String, Campo> campos, String chave) {
        Campo campo = chave == null ? null : campos.get(chave);
        if (campo == null) {
            throw new IllegalArgumentException("Há uma coluna que não existe ou que você não pode ver.");
        }
        return campo;
    }

    private static <T> List<T> lista(List<T> lista) {
        return lista == null ? List.of() : lista;
    }

    /** Os nomes das colunas no SQL sao c0, c1...: nada do pedido entra no texto da consulta. */
    public Resultado executar(Pedido pedido) {
        Origem origem = origemPermitida(pedido.fonte());
        Map<String, Campo> campos = campos(origem);
        List<String> agrupar = lista(pedido.agrupar());
        List<String> escolhidas = lista(pedido.colunas());
        if (agrupar.size() > AGRUPAMENTOS) {
            throw new IllegalArgumentException("Agrupe por até " + AGRUPAMENTOS + " colunas.");
        }
        if (agrupar.isEmpty() && escolhidas.isEmpty()) {
            throw new IllegalArgumentException("Escolha pelo menos uma coluna.");
        }

        List<Object> parametros = new ArrayList<>();
        StringBuilder onde = new StringBuilder(origem.onde());
        if (origem.data() != null) {
            if (pedido.de() != null) {
                onde.append(" AND ").append(origem.data()).append(" >= ?");
                parametros.add(pedido.de());
            }
            if (pedido.ate() != null) {
                onde.append(" AND ").append(origem.data()).append(" <= ?");
                parametros.add(pedido.ate());
            }
        }
        List<Filtro> filtros = lista(pedido.filtros());
        if (filtros.size() > FILTROS) {
            throw new IllegalArgumentException("Use até " + FILTROS + " filtros.");
        }
        for (Filtro filtro : filtros) {
            Campo campo = campo(campos, filtro.coluna());
            onde.append(" AND ").append(condicao(campo, filtro, parametros));
        }

        List<String> selecao = new ArrayList<>();
        List<Coluna> colunas = new ArrayList<>();
        List<String> chaves = new ArrayList<>();
        String grupo = "";
        if (agrupar.isEmpty()) {
            for (String chave : escolhidas.stream().distinct().toList()) {
                Campo campo = campo(campos, chave);
                selecao.add(campo.sql());
                colunas.add(coluna(campo));
                chaves.add(chave);
            }
        } else {
            for (String chave : agrupar.stream().distinct().toList()) {
                Campo campo = campo(campos, chave);
                selecao.add(campo.sql());
                colunas.add(coluna(campo));
                chaves.add(chave);
            }
            grupo = " GROUP BY " + selecao.stream().map(s -> String.valueOf(selecao.indexOf(s) + 1))
                    .collect(Collectors.joining(", "));
            selecao.add("COUNT(*)");
            colunas.add(new Coluna("registros", "Registros", Tipo.NUMERO));
            chaves.add("registros");
            for (Total total : lista(pedido.totais())) {
                Campo campo = campo(campos, total.coluna());
                String funcao = total.funcao() == null ? null : FUNCOES.get(total.funcao());
                if (funcao == null || (campo.tipo() != Tipo.NUMERO && campo.tipo() != Tipo.DINHEIRO)) {
                    throw new IllegalArgumentException("Só dá para calcular sobre valores e quantidades.");
                }
                String expressao = funcao + "(" + campo.sql() + ")";
                selecao.add(funcao.equals("AVG") ? "ROUND(" + expressao + ", 2)" : expressao);
                String chave = total.funcao() + ":" + total.coluna();
                colunas.add(new Coluna(chave, NOME_FUNCAO.get(total.funcao()) + " de " + campo.titulo(),
                        campo.tipo()));
                chaves.add(chave);
            }
        }

        int posicao = pedido.ordenar() == null ? 0 : chaves.indexOf(pedido.ordenar());
        String ordem = " ORDER BY " + (Math.max(posicao, 0) + 1) + (pedido.decrescente() ? " DESC" : "")
                + " NULLS LAST";
        StringBuilder sql = new StringBuilder("SELECT ");
        for (int i = 0; i < selecao.size(); i++) {
            sql.append(i == 0 ? "" : ", ").append(selecao.get(i)).append(" AS c").append(i);
        }
        sql.append(" FROM ").append(origem.de()).append(" WHERE ").append(onde).append(grupo).append(ordem)
                .append(" LIMIT ").append(LIMITE + 1);

        List<List<Object>> linhas = repository.consultar(sql.toString(), parametros);
        boolean cortado = linhas.size() > LIMITE;
        if (cortado) {
            linhas = linhas.subList(0, LIMITE);
        }
        return new Resultado(colunas, linhas, resumo(colunas, linhas), cortado);
    }

    /** Soma o que faz sentido somar: nao soma codigo, parcela, preco unitario nem media. */
    private static List<Object> resumo(List<Coluna> colunas, List<List<Object>> linhas) {
        List<Object> resumo = new ArrayList<>(colunas.size());
        for (int i = 0; i < colunas.size(); i++) {
            Coluna coluna = colunas.get(i);
            boolean soma = (coluna.tipo() == Tipo.DINHEIRO || coluna.tipo() == Tipo.NUMERO)
                    && !List.of("numero", "codigo", "parcela", "parcelas", "preco", "minimo")
                    .contains(coluna.chave())
                    && !coluna.chave().startsWith("MEDIA:") && !coluna.chave().startsWith("MINIMO:")
                    && !coluna.chave().startsWith("MAXIMO:") && !coluna.chave().startsWith("SOMA:preco");
            if (!soma) {
                resumo.add(null);
                continue;
            }
            BigDecimal total = BigDecimal.ZERO;
            for (List<Object> linha : linhas) {
                if (linha.get(i) instanceof Number numero) {
                    total = total.add(new BigDecimal(numero.toString()));
                }
            }
            resumo.add(total);
        }
        return resumo;
    }

    private static String condicao(Campo campo, Filtro filtro, List<Object> parametros) {
        String sql = "(" + campo.sql() + ")";
        String operador = filtro.operador() == null ? "" : filtro.operador();
        if (operador.equals("VAZIO") || operador.equals("PREENCHIDO")) {
            String vazio = campo.tipo() == Tipo.TEXTO ? "COALESCE(" + sql + ", '') = ''" : sql + " IS NULL";
            return operador.equals("VAZIO") ? vazio : "NOT (" + vazio + ")";
        }
        if (filtro.valor() == null || filtro.valor().isBlank()) {
            throw new IllegalArgumentException("Informe o valor do filtro de " + campo.titulo() + ".");
        }
        if (campo.tipo() == Tipo.TEXTO) {
            return switch (operador) {
                case "CONTEM" -> {
                    parametros.add(BuscaSql.contem(filtro.valor()));
                    yield BuscaSql.coluna(sql);
                }
                case "IGUAL" -> {
                    parametros.add(filtro.valor().trim());
                    yield "LOWER(" + sql + ") = LOWER(?)";
                }
                case "DIFERENTE" -> {
                    parametros.add(filtro.valor().trim());
                    yield "LOWER(COALESCE(" + sql + ", '')) <> LOWER(?)";
                }
                default -> throw operadorInvalido(campo);
            };
        }
        String comparacao = switch (operador) {
            case "IGUAL" -> " = ?";
            case "DIFERENTE" -> " <> ?";
            case "MAIOR" -> " > ?";
            case "MENOR" -> " < ?";
            case "ENTRE" -> " BETWEEN ? AND ?";
            default -> throw operadorInvalido(campo);
        };
        parametros.add(converter(campo, filtro.valor()));
        if (operador.equals("ENTRE")) {
            if (filtro.ate() == null || filtro.ate().isBlank()) {
                throw new IllegalArgumentException("Informe os dois valores do filtro de " + campo.titulo() + ".");
            }
            parametros.add(converter(campo, filtro.ate()));
        }
        return sql + comparacao;
    }

    private static IllegalArgumentException operadorInvalido(Campo campo) {
        return new IllegalArgumentException("Comparação inválida no filtro de " + campo.titulo() + ".");
    }

    private static Object converter(Campo campo, String valor) {
        try {
            return campo.tipo() == Tipo.DATA ? LocalDate.parse(valor.trim())
                    : new BigDecimal(valor.trim().replace(",", "."));
        } catch (DateTimeParseException | NumberFormatException e) {
            throw new IllegalArgumentException("Valor inválido no filtro de " + campo.titulo() + ".");
        }
    }

    // Relatorios salvos.

    public List<Salvo> salvos(int usuario) {
        return repository.salvos(usuario);
    }

    public void salvar(Integer id, NovoSalvo novo, int usuario, boolean administrador) {
        String nome = TextoUtil.limitar(novo.nome(), 80);
        if (nome == null) {
            throw new IllegalArgumentException("Dê um nome ao relatório.");
        }
        String definicao = TextoUtil.limitar(novo.definicao(), 4000);
        if (definicao == null) {
            throw new IllegalArgumentException("O relatório está vazio.");
        }
        String fonte;
        try {
            fonte = json.readTree(definicao).path("fonte").asString("");
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Definição de relatório inválida.");
        }
        origemPermitida(fonte);
        if (id == null) {
            repository.inserir(nome, definicao, usuario, novo.compartilhado());
        } else {
            exigirDono(id, usuario, administrador);
            repository.atualizar(id, nome, definicao, novo.compartilhado());
        }
    }

    public void excluir(int id, int usuario, boolean administrador) {
        exigirDono(id, usuario, administrador);
        repository.excluir(id);
    }

    private void exigirDono(int id, int usuario, boolean administrador) {
        int dono = repository.dono(id)
                .orElseThrow(() -> new IllegalArgumentException("Relatório não encontrado."));
        if (dono != usuario && !administrador) {
            throw new IllegalArgumentException("Só quem criou o relatório muda ou apaga.");
        }
    }
}
