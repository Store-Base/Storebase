package com.storebase.service;

import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ExportacaoEmpresaRepository;
import com.storebase.repository.ExportacaoRepository;
import com.storebase.security.Tela;
import com.storebase.util.Contexto;
import com.storebase.util.Permissao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tudo de uma empresa, uma aba por tabela. So sai o que esta na lista: uma tabela nova precisa ser posta aqui ou em
 * FORA, e o teste cobra isso. Senhas, chaves de integracao e o chat nao saem.
 */
@Service
public class ExportarEmpresaService {

    /** Tabela e nome da aba, na ordem em que aparecem. */
    public static final Map<String, String> DENTRO = new LinkedHashMap<>();

    /** O que fica de fora de proposito: acesso, chaves, integracoes, chat, ajustes da maquina e tabelas publicas. */
    public static final Set<String> FORA = Set.of("usuario", "empresa", "mensagem_chat", "layout_lista", "perfil_acesso",
            "favorito_relatorio", "configuracao_cadastro", "configuracao_backup", "execucao_backup", "configuracao_teste_restauracao",
            "teste_restauracao", "configuracao_google", "conta_google", "configuracao_integracoes",
            "configuracao_telegram", "chave_api", "acesso_api", "integracao_notion", "tarefa_notion",
            "tarefa_google", "configuracao_stripe", "planilha_google", "configuracao_nfce", "autorizador",
            "autorizacao", "configuracao_autorizacao", "ncm", "feriado_nacional", "banco", "preferencia_usuario",
            "recente",
            "resumo_dia", "aviso", "aviso_leitura", "automacao_execucao", "configuracao_pasta_contador",
            "relatorio_agendado", "data_comercial_preparo", "dado_publico", "importacao_fiscal", "importacao_fiscal_item", "frota_link_rastreamento");

    static {
        String[] tabelas = {
                "cliente", "cliente_endereco", "grupo_cliente", "campo_preferencia", "cliente_preferencia", "clientes_diferentes",
                "movimento_credito", "produto", "categoria", "componente_kit", "conversao_unidade", "produto_foto",
                "historico_preco_produto", "produto_ficha", "preco_horario", "curva_produto", "configuracao_curva",
                "fornecedor", "pedido", "item_pedido", "item_pedido_imposto",
                "item_pedido_componente", "pagamento_venda", "venda_espera", "envio", "orcamento", "item_orcamento",
                "orcamento_versao", "item_orcamento_versao", "configuracao_recursos_venda", "venda_repetida",
                "item_venda_repetida", "indicacao", "leve_junto", "retirada_pedido", "retirada", "item_retirada",
                "motivo_perda", "motivo_devolucao", "devolucao", "item_devolucao", "ordem_servico", "item_ordem_servico",
                "modelo_ordem", "modelo_ordem_peca", "modelo_ordem_servico", "modelo_ordem_conferencia",
                "conferencia_ordem", "agendamento_ordem", "apontamento_ordem", "espera_peca_ordem", "reserva_estoque",
                "limite_tecnico", "configuracao_ordem",
                "comissao_regra", "comissao_servico", "comissao", "tipo_item", "tipo_item_campo", "item_cliente", "item_cliente_campo", "lembrete_item", "vistoria",
                "vistoria_item", "vistoria_foto", "etapa_ordem",
                "servico", "servico_ordem", "historico_ordem", "nfse", "nota_manual", "item_nota_manual",
                "pedido_compra", "item_pedido_compra", "entrada_nota", "item_entrada_nota", "devolucao_fornecedor",
                "item_devolucao_fornecedor", "credito_fornecedor", "movimentacao_estoque", "inventario",
                "item_inventario", "motivo_baixa", "configuracao_perda", "perda", "apuracao_ajuste",
                "regra_retencao", "receita", "receita_item", "producao", "producao_item", "conta_receber",
                "conta_pagar", "baixa", "fatura", "despesa_fixa", "plano_conta", "dre_linha", "dre_termo",
                "forma_pagamento", "caixa", "caixa_movimento", "cobranca_stripe", "fechamento", "meta_venda",
                "nfce", "nfe", "evento_fiscal", "inutilizacao_fiscal", "emitente", "matriz_tributaria",
                "aliquota_uf", "tarefa", "tarefa_participante", "quadro_coluna", "quadro_etiqueta",
                "tarefa_etiqueta", "tarefa_item", "tarefa_comentario", "tarefa_anexo", "tarefa_historico",
                "quadro_automacao", "loja", "estoque_loja", "estoque_minimo_loja", "transferencia_estoque",
                "item_transferencia", "transferencia_empresa", "item_transferencia_empresa", "modelo_documento",
                "modelo_etiqueta", "ajuda_nota", "atalho", "relatorio_montado", "lixeira", "auditoria",
                "acesso_dado", "exportacao", "liberacao", "excecao_inadimplencia", "limite_funcionario",
                "acesso_temporario", "regra_aprovacao_conta", "limite_aprovacao_conta", "impressao",
                "feriado_local", "configuracao_venda", "configuracao_tributaria", "configuracao_plano",
                "configuracao_atendimento", "configuracao_aviso", "configuracao_localizacao",
                "configuracao_aparencia", "configuracao_agenda", "configuracao_quadro", "configuracao_nfe", "configuracao_nfse",
                "configuracao_feriados", "configuracao_entrada", "configuracao_bloqueio",
                "configuracao_relacionamento", "conta_bancaria", "movimento_bancario", "extrato_item",
                "operadora_cartao", "taxa_cartao", "venda_cartao", "recebivel_cartao", "imagem_bandeira",
                "cartao_empresa", "compra_cartao", "parcela_cartao", "boleto", "configuracao_boleto", "remessa_cnab",
                "configuracao_equilibrio", "grupo_centro", "centro_custo", "rateio_centro", "prazo_fornecedor",
                "parametro_fiscal", "faixa_simples", "novidade_fiscal", "tabela_preco_uf", "tabela_preco_uf_item",
                "central_aviso", "automacao", "tarefa_repetida", "consumo_conta", "consumo_leitura", "marco",
                "data_comercial", "beneficio_fiscal", "difal_compra",
                "plano_assinatura", "plano_assinatura_item", "assinatura", "assinatura_evento",
                "assinatura_cobranca", "assinatura_uso", "assinatura_entrega", "assinatura_entrega_item", "frota_veiculo",
                "frota_motorista", "frota_documento", "frota_abastecimento", "frota_manutencao", "frota_documento_veiculo", "frota_saida", "frota_fipe_veiculo", "frota_posicao", "frota_entrega", "frota_entrega_evento", "frota_entrega_posicao", "frota_reserva", "frota_reserva_evento", "frota_multa", "frota_multa_evento", "frota_pneu", "frota_pneu_evento", "locacao_item", "locacao", "locacao_evento", "oficina_veiculo", "oficina_atendimento", "assistencia_entrada", "assistencia_teste", "restaurante_mesa", "restaurante_cardapio", "restaurante_comanda", "restaurante_item", "padaria_fornada", "padaria_encomenda", "salao_agendamento", "salao_servico", "salao_bloqueio", "academia_aluno", "academia_presenca", "academia_aula", "academia_reserva", "construcao_material", "construcao_obra", "construcao_item", "grafica_pedido", "grafica_arte"};
        for (String tabela : tabelas) {
            String nome = tabela.replace('_', ' ');
            nome = Character.toUpperCase(nome.charAt(0)) + nome.substring(1);
            DENTRO.put(tabela, nome.length() > 31 ? nome.substring(0, 31) : nome);
        }
    }

    @Autowired
    private ExportacaoEmpresaRepository repository;

    @Autowired
    private ExportacaoRepository exportacoes;

    @Autowired
    private FuncionarioService funcionarios;

    @Autowired
    private EmpresaService empresas;

    @Autowired
    private AuditoriaService auditoria;

    public record Aba(String nome, List<String> colunas, List<List<Object>> linhas) {
    }

    public record Exportado(String empresa, List<Aba> abas) {
    }

    /** A senha confirma que e a propria pessoa. Tudo e lido de uma vez, como estava num mesmo instante. */
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public Exportado exportar(String senha, int usuarioId) {
        funcionarios.conferirSenha(usuarioId, senha);
        List<Aba> abas = new ArrayList<>();
        int linhas = 0;
        boolean graficaPedidos = Permissao.tem(Tela.GRAFICA_PEDIDOS) && Permissao.tem(Tela.ORCAMENTOS) && empresas.graficaHabilitada();
        boolean construcaoMateriais = Permissao.tem(Tela.CONSTRUCAO_MATERIAIS) && Permissao.tem(Tela.PRODUTOS) && empresas.construcaoHabilitada();
        boolean construcaoObras = Permissao.tem(Tela.CONSTRUCAO_OBRAS) && Permissao.tem(Tela.ORCAMENTOS) && empresas.construcaoHabilitada();
        boolean academiaAlunos = Permissao.tem(Tela.ACADEMIA_ALUNOS) && Permissao.tem(Tela.ASSINATURAS) && empresas.academiaHabilitada();
        boolean academiaAulas = Permissao.tem(Tela.ACADEMIA_AULAS) && Permissao.tem(Tela.ASSINATURAS) && empresas.academiaHabilitada();
        boolean agendaSalao = Permissao.tem(Tela.SALAO_AGENDA) && Permissao.tem(Tela.ORDENS_SERVICO) && empresas.salaoHabilitado();
        boolean historicoSalao = Permissao.tem(Tela.SALAO_HISTORICO) && Permissao.tem(Tela.ORDENS_SERVICO) && empresas.salaoHabilitado();
        boolean fornadas = Permissao.tem(Tela.PADARIA_PRODUCAO) && Permissao.tem(Tela.PRODUCAO) && empresas.padariaProducaoHabilitada();
        boolean encomendas = Permissao.tem(Tela.ENCOMENDAS_PADARIA) && Permissao.tem(Tela.ORCAMENTOS) && empresas.padariaHabilitada();
        boolean restaurante = Permissao.tem(Tela.RESTAURANTE) && empresas.restauranteHabilitado();
        boolean assistencia = Permissao.tem(Tela.ASSISTENCIA) && Permissao.tem(Tela.ORDENS_SERVICO) && empresas.assistenciaHabilitada();
        boolean oficina = Permissao.tem(Tela.OFICINA) && Permissao.tem(Tela.ORDENS_SERVICO) && empresas.oficinaHabilitada();
        boolean alugueis = Permissao.tem(Tela.ALUGUEIS) && empresas.alugueisHabilitados();
        boolean rastreamento = Permissao.tem(Tela.RASTREAMENTO_FROTA) && empresas.frotaHabilitada();
        boolean reservas = Permissao.tem(Tela.RESERVAS_FROTA) && empresas.frotaHabilitada();
        boolean multas = Permissao.tem(Tela.MULTAS_FROTA) && empresas.frotaHabilitada();
        boolean pneus = Permissao.tem(Tela.PNEUS_FROTA) && empresas.frotaHabilitada();
        boolean entregas = Permissao.tem(Tela.ENTREGAS_FROTA) && empresas.frotaHabilitada();
        boolean mapaFrota = Permissao.tem(Tela.MAPA_FROTA) && empresas.frotaHabilitada();
        boolean custosFrota = Permissao.tem(Tela.CUSTOS_FROTA) && empresas.frotaHabilitada();
        boolean saidas = Permissao.tem(Tela.SAIDAS_FROTA) && empresas.frotaHabilitada();
        boolean vencimentos = Permissao.tem(Tela.VENCIMENTOS_FROTA) && empresas.frotaHabilitada();
        boolean manutencoes = Permissao.tem(Tela.MANUTENCOES_FROTA) && empresas.frotaHabilitada();
        boolean abastecimentos = Permissao.tem(Tela.ABASTECIMENTOS) && empresas.frotaHabilitada();
        boolean motoristas = Permissao.tem(Tela.MOTORISTAS) && empresas.frotaHabilitada();
        for (Map.Entry<String, String> tabela : DENTRO.entrySet()) {
            String chave = tabela.getKey();
            if (!graficaPedidos && (chave.equals("grafica_pedido") || chave.equals("grafica_arte"))) continue;
            if (!construcaoMateriais && chave.equals("construcao_material")) continue;
            if (!construcaoObras && (chave.equals("construcao_obra") || chave.equals("construcao_item"))) continue;
            if (!academiaAlunos && chave.equals("academia_presenca")) continue;
            if (!academiaAlunos && !academiaAulas && chave.equals("academia_aluno")) continue;
            if (!academiaAulas && (chave.equals("academia_aula") || chave.equals("academia_reserva"))) continue;
            if (!agendaSalao && chave.equals("salao_bloqueio")) continue;
            if (!agendaSalao && !historicoSalao && (chave.equals("salao_agendamento") || chave.equals("salao_servico"))) continue;
            if (!fornadas && chave.equals("padaria_fornada")) continue;
            if (!encomendas && chave.equals("padaria_encomenda")) continue;
            if (!restaurante && chave.startsWith("restaurante_")) continue;
            if (!assistencia && chave.startsWith("assistencia_")) continue;
            if (!oficina && chave.startsWith("oficina_")) continue;
            if (!alugueis && (chave.equals("locacao") || chave.startsWith("locacao_"))) continue;
            if (!rastreamento && chave.equals("frota_entrega_posicao")) continue;
            if (!reservas && (chave.equals("frota_reserva") || chave.equals("frota_reserva_evento"))) continue;
            if (!multas && (chave.equals("frota_multa") || chave.equals("frota_multa_evento"))) continue;
            if (!pneus && (chave.equals("frota_pneu") || chave.equals("frota_pneu_evento"))) continue;
            if (!entregas && (chave.equals("frota_entrega") || chave.equals("frota_entrega_evento"))) continue;
            if (!mapaFrota && chave.equals("frota_posicao")) continue;
            if (!custosFrota && chave.equals("frota_fipe_veiculo")) continue;
            if (!saidas && chave.equals("frota_saida")) continue;
            if (!vencimentos && chave.equals("frota_documento_veiculo")) continue;
            if (!manutencoes && chave.equals("frota_manutencao")) continue;
            if (!abastecimentos && chave.equals("frota_abastecimento")) continue;
            if (!motoristas && (chave.equals("frota_motorista") || chave.equals("frota_documento"))) continue;
            // O arquivo geral não precisa do CPF, telefone ou registro da CNH.
            String campos = chave.equals("frota_motorista") ? "id, nome, categoria, validade, ear, ativo" : "*";
            var lida = repository.ler("SELECT " + campos + " FROM " + chave + " ORDER BY 1");
            linhas += lida.linhas().size();
            abas.add(new Aba(tabela.getValue(), lida.colunas(), lida.linhas()));
        }
        // Os outros registros apontam para a pessoa pelo numero; salario, login e senha ficam de fora.
        var pessoas = repository.ler("SELECT id, nome, cargo, ativo FROM usuario ORDER BY id");
        abas.add(new Aba("Funcionários", pessoas.colunas(), pessoas.linhas()));
        int id = exportacoes.registrar(usuarioId, "Exportação de todos os dados da empresa (" + linhas + " linhas)");
        auditoria.registrarCadastro(Entidade.EXPORTACAO, id);
        String nome = empresas.listar().stream().filter(empresa -> empresa.id() == Contexto.empresa())
                .map(empresa -> empresa.nome()).findFirst().orElse("Empresa");
        return new Exportado(nome, abas);
    }
}
