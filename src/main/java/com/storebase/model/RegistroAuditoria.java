package com.storebase.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Uma mudanca num cadastro, ou um acontecimento da loja (venda, estoque, credito).
 *
 * @param funcionario nulo quando foi o proprio sistema
 * @param alteracoes  vazia no cadastro e na exclusao; no acontecimento, os detalhes, quase sempre sem o "antes"
 */
public record RegistroAuditoria(long id, LocalDateTime data, String funcionario, Entidade entidade, String registroId,
                                String descricao, Acao acao, List<Alteracao> alteracoes) {

    public enum Acao { CADASTRO, ALTERACAO, INATIVACAO, REATIVACAO, EXCLUSAO,
                       FINALIZADA, CANCELADA, DEVOLVIDA, ENTRADA, SAIDA, AJUSTE, TRANSFERENCIA, AUTORIZADA, RESTAURACAO, JUNCAO,
                       FECHAMENTO, REABERTURA, PRODUZIDA, NEGADA, ABERTURA }

    public enum Entidade {
        PRODUTO("produto", "id::text", "nome"),
        CLIENTE("cliente", "id::text", "nome"),
        FUNCIONARIO("usuario", "id::text", "nome"),
        CATEGORIA("categoria", "id::text", "nome"),
        FORNECEDOR("fornecedor", "id::text", "nome"),
        CONTA_RECEBER("conta_receber", "id::text", "descricao || ' (' || parcela || '/' || parcelas || ')'"),
        ACESSO_TEMPORARIO("acesso_temporario", "id::text",
                "(SELECT u.nome FROM usuario u WHERE u.id = usuario_id) || ', tela ' || tela"),
        CONTA_PAGAR("conta_pagar", "id::text", "descricao || ' (' || parcela || '/' || parcelas || ')'"),
        FATURA("fatura", "id::text", "'Fatura ' || id"),
        PLANO_CONTA("plano_conta", "id::text", "codigo || ' ' || nome"),
        CONTA_BANCARIA("conta_bancaria", "id::text", "apelido"),
        OPERADORA_CARTAO("operadora_cartao", "id::text", "nome"),
        CARTAO_EMPRESA("cartao_empresa", "id::text", "apelido"),
        BOLETO("boleto", "id::text", "'Boleto ' || nosso_numero"),
        CONFIGURACAO_BOLETO("configuracao_boleto", "id::text", "'Condições do boleto'"),
        GRUPO_CENTRO("grupo_centro", "id::text", "nome"),
        CENTRO_CUSTO("centro_custo", "id::text", "nome"),
        CONFIGURACAO_EQUILIBRIO("configuracao_equilibrio", "id::text", "'Ponto de equilíbrio'"),
        DESPESA_FIXA("despesa_fixa", "id::text", "descricao"),
        CONFIGURACAO_PLANO("configuracao_plano", "id::text", "'Tipos automáticos do plano de contas'"),
        MODELO_ETIQUETA("modelo_etiqueta", "id::text", "nome"),
        CONFIGURACAO_NFCE("configuracao_nfce", "id::text", "'NFC-e simulada'"),
        CONFIGURACAO_NFE("configuracao_nfe", "id::text", "'NF-e simulada'"),
        MATRIZ_TRIBUTARIA("matriz_tributaria", "id::text",
                "'NCM ' || ncm || ' em ' || uf_destino || COALESCE(' (' || codigo_ibge_destino || ')', '')"),
        BENEFICIO_FISCAL("beneficio_fiscal", "id::text", "descricao || ' (' || uf || ')'"),
        FORMA_PAGAMENTO("forma_pagamento", "codigo", "nome"),
        META("meta_venda", "to_char(mes, 'YYYY-MM') || '-' || COALESCE(usuario_id::text, 'loja')",
                "'Meta de ' || to_char(mes, 'MM/YYYY') || ', ' || COALESCE((SELECT u.nome FROM usuario u "
                        + "WHERE u.id = usuario_id), 'loja')"),
        LOJA("emitente", "id::text", "razao_social"),
        EMPRESA("empresa", "id::text", "nome"),
        FILIAL("loja", "id::text", "nome"),
        CONFIGURACAO_VENDA("configuracao_venda", "id::text", "'Venda e caixa'"),
        ORCAMENTO("orcamento", "id::text", "'Orçamento ' || lpad(id::text, 6, '0')"),
        TAREFA("tarefa", "id::text", "titulo"),
        GRUPO_CLIENTE("grupo_cliente", "id::text", "nome"),
        CONFIGURACAO_RELACIONAMENTO("configuracao_relacionamento", "id::text", "'Aniversários e perfil de compra'"),
        CONFIGURACAO_AGENDA("configuracao_agenda", "id::text", "'Agenda'"),
        CONFIGURACAO_ORDEM("configuracao_ordem", "id::text", "'Ordem de serviço'"),
        CONFIGURACAO_QUADRO("configuracao_quadro", "id::text", "'Automações do quadro'"),
        CONFIGURACAO_TRIBUTARIA("configuracao_tributaria", "id::text", "'Impostos no pedido de venda'"),
        CONFIGURACAO_AVISO("configuracao_aviso", "id::text", "'Aviso de estoque'"),
        ESTOQUE_MINIMO("estoque_minimo_loja", "produto_id || '-' || loja_id",
                "(SELECT p.nome FROM produto p WHERE p.id = produto_id) || ' na ' "
                        + "|| (SELECT l.nome FROM loja l WHERE l.id = loja_id)"),
        MODELO_DOCUMENTO("modelo_documento", "id::text", "'Comprovante e orçamento'"),
        CONFIGURACAO_LOCALIZACAO("configuracao_localizacao", "id::text", "'Localização dos produtos'"),
        CONFIGURACAO_APARENCIA("configuracao_aparencia", "id::text", "'Cores e logo'"),
        CONFIGURACAO_BACKUP("configuracao_backup", "id::text", "'Backup automático'"),
        CONFIGURACAO_INTEGRACOES("configuracao_integracoes", "id::text", "'Integrações'"),
        CONFIGURACAO_TELEGRAM("configuracao_telegram", "id::text", "'Avisos no Telegram'"),
        CONFIGURACAO_FERIADOS("configuracao_feriados", "id::text", "'Feriados e vencimentos'"),
        FERIADO_LOCAL("feriado_local", "id::text", "nome"),
        EXPORTACAO("exportacao", "id::text", "descricao"),
        CONFIGURACAO_ENTRADA("configuracao_entrada", "id::text", "'Alerta de custo na entrada'"),
        RECEITA("receita", "id::text", "(SELECT p.nome FROM produto p WHERE p.id = produto_id)"),
        CONFIGURACAO_BLOQUEIO("configuracao_bloqueio", "id::text", "'Regras de bloqueio'"),
        LIMITE_FUNCIONARIO("limite_funcionario", "usuario_id::text",
                "'Limites de ' || (SELECT u.nome FROM usuario u WHERE u.id = usuario_id)"),
        EXCECAO_INADIMPLENCIA("excecao_inadimplencia", "cliente_id::text",
                "'Exceção de inadimplência: ' || (SELECT c.nome FROM cliente c WHERE c.id = cliente_id)"),
        PERFIL_ACESSO("perfil_acesso", "id::text", "nome"),
        CONFIGURACAO_ATENDIMENTO("configuracao_atendimento", "id::text", "'Alertas e mensagens'"),
        CONFIGURACAO_SENHA("configuracao_autorizacao", "id::text", "'Senha do gerente'"),
        ORDEM_SERVICO("ordem_servico", "id::text", "'Ordem de serviço ' || lpad(id::text, 6, '0')"),
        ITEM_CLIENTE("item_cliente", "id::text", "descricao"),
        TIPO_ITEM("tipo_item", "id::text", "nome"),
        PEDIDO_COMPRA("pedido_compra", "id::text", "'Pedido de compra ' || lpad(id::text, 6, '0')"),
        AUTOMACAO("automacao", "id::text", "nome"),
        TAREFA_REPETIDA("tarefa_repetida", "id::text", "titulo"),
        RELATORIO_AGENDADO("relatorio_agendado", "id::text", "nome"),
        CENTRAL_AVISO("central_aviso", "tipo", "'Aviso: ' || tipo"),
        PASTA_CONTADOR("configuracao_pasta_contador", "id::text", "'Pasta para o contador'"),
        CONFIGURACAO_RECURSOS_VENDA("configuracao_recursos_venda", "id::text", "'Recursos de venda'"),
        VENDA_REPETIDA("venda_repetida", "id::text", "nome"),
        CONSUMO_CONTA("consumo_conta", "id::text", "nome"),
        CONSUMO_LEITURA("consumo_leitura", "id::text",
                "(SELECT c.nome FROM consumo_conta c WHERE c.id = consumo_id) || ' de ' || to_char(competencia, 'MM/YYYY')"),
        MARCO("marco", "id::text", "nome"),
        DATA_COMERCIAL("data_comercial", "id::text", "nome"),
        VEICULO("frota_veiculo", "id::text", "placa"),
        MOTORISTA("frota_motorista", "id::text", "nome"),
        ABASTECIMENTO("frota_abastecimento", "id::text", "posto || ' - ' || data::text"),
        MANUTENCAO_FROTA("frota_manutencao", "id::text", "servico"),
        DOCUMENTO_VEICULO("frota_documento_veiculo", "id::text", "nome"),
        SAIDA_VEICULO("frota_saida", "id::text", "destino"),
        ENTREGA_FROTA("frota_entrega", "id::text", "destinatario"),
        POSICAO_ENTREGA("frota_entrega_posicao", "id::text", "cidade || ' - ' || uf"),
        RESERVA_VEICULO("frota_reserva", "id::text", "destino"),
        MULTA_FROTA("frota_multa", "id::text", "auto_infracao || ' - ' || orgao"),
        PNEU_FROTA("frota_pneu", "id::text", "codigo"),
        PEDIDO_GRAFICA("grafica_pedido", "id::text", "titulo"),
        ARTE_GRAFICA("grafica_arte", "id::text", "referencia"),
        MATERIAL_CONSTRUCAO("construcao_material", "produto_id::text", "produto_id::text"),
        OBRA_CONSTRUCAO("construcao_obra", "id::text", "nome"),
        ALUNO_ACADEMIA("academia_aluno", "id::text", "id::text"),
        PRESENCA_ACADEMIA("academia_presenca", "id::text", "id::text"),
        AULA_ACADEMIA("academia_aula", "id::text", "nome"),
        RESERVA_ACADEMIA("academia_reserva", "id::text", "id::text"),
        AGENDAMENTO_SALAO("salao_agendamento", "id::text", "id::text"),
        BLOQUEIO_SALAO("salao_bloqueio", "id::text", "motivo"),
        FORNADA_PADARIA("padaria_fornada", "id::text", "produto"),
        ENCOMENDA_PADARIA("padaria_encomenda", "id::text", "descricao"),
        MESA_RESTAURANTE("restaurante_mesa", "id::text", "nome"),
        CARDAPIO_RESTAURANTE("restaurante_cardapio", "produto_id::text", "categoria"),
        COMANDA_RESTAURANTE("restaurante_comanda", "id::text", "local"),
        ITEM_RESTAURANTE("restaurante_item", "id::text", "nome"),
        ENTRADA_ASSISTENCIA("assistencia_entrada", "ordem_id::text", "equipamento"),
        TESTE_ASSISTENCIA("assistencia_teste", "id::text", "resultado"),
        VEICULO_OFICINA("oficina_veiculo", "id::text", "placa || ' - ' || marca_modelo"),
        ATENDIMENTO_OFICINA("oficina_atendimento", "ordem_id::text", "placa"),
        ITEM_LOCACAO("locacao_item", "id::text", "codigo || ' - ' || nome"),
        LOCACAO("locacao", "id::text", "item_codigo || ' - ' || cliente_nome"),
        AVALIACAO_FIPE("frota_fipe_veiculo", "id::text", "mes_referencia"),
        POSICAO_FROTA("frota_posicao", "id::text", "cidade || ' - ' || uf"),
        PLANO_ASSINATURA("plano_assinatura", "id::text", "nome"),
        ASSINATURA("assinatura", "id::text",
                "(SELECT c.nome FROM cliente c WHERE c.id = cliente_id) || ' — ' || (SELECT p.nome FROM plano_assinatura p WHERE p.id = plano_id)"),
        // Gravados direto, sem fotografia.
        FECHAMENTO(null, null, null),
        PRODUCAO(null, null, null),
        // Acontecimentos: nao passam por fotografar, saem das tabelas proprias na consulta.
        VENDA(null, null, null),
        ESTOQUE(null, null, null),
        CREDITO(null, null, null),
        LIBERACAO(null, null, null),
        ACESSO(null, null, null),
        AUTORIZACAO(null, null, null);

        private final String tabela;
        private final String chave;
        private final String descricao;

        Entidade(String tabela, String chave, String descricao) {
            this.tabela = tabela;
            this.chave = chave;
            this.descricao = descricao;
        }

        public String tabela() { return tabela; }

        /** Expressao SQL com a chave em texto. */
        public String chave() { return chave; }

        /** Expressao SQL com o nome do registro. */
        public String descricao() { return descricao; }

        /** Tabelas de uma linha so: a primeira gravacao e uma escolha, e nao um cadastro. */
        public boolean ehConfiguracao() {
            return this == LOJA || this == CONFIGURACAO_VENDA || this == CONFIGURACAO_TRIBUTARIA
                    || this == CONFIGURACAO_AVISO || this == MODELO_DOCUMENTO
                    || this == CONFIGURACAO_PLANO || this == CONFIGURACAO_BOLETO || this == CONFIGURACAO_EQUILIBRIO
                    || this == CONFIGURACAO_QUADRO || this == CONFIGURACAO_AGENDA || this == CONFIGURACAO_ORDEM || this == CONFIGURACAO_LOCALIZACAO
                    || this == CONFIGURACAO_APARENCIA || this == CONFIGURACAO_BACKUP || this == CONFIGURACAO_INTEGRACOES
                    || this == CONFIGURACAO_TELEGRAM || this == CONFIGURACAO_FERIADOS || this == CONFIGURACAO_ENTRADA
                    || this == CONFIGURACAO_BLOQUEIO || this == CONFIGURACAO_ATENDIMENTO
                    || this == CONFIGURACAO_SENHA || this == CENTRAL_AVISO || this == PASTA_CONTADOR;
        }
    }

    /** Valores como estavam no banco. Na senha, os dois vem nulos. */
    public record Alteracao(String campo, Object antes, Object depois) {
    }

    /** @param texto parte do nome do registro */
    public record Filtro(Entidade entidade, Integer funcionarioId, LocalDate dataInicio,
                         LocalDate dataFim, String texto) {
    }
}
