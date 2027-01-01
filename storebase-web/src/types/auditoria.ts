import type { FiltroPagina } from './comum'

export type EntidadeAuditoria =
  | 'PRODUTO'
  | 'CLIENTE'
  | 'FUNCIONARIO'
  | 'CATEGORIA'
  | 'FORNECEDOR'
  | 'CONTA_RECEBER'
  | 'ACESSO_TEMPORARIO'
  | 'CONTA_PAGAR'
  | 'FATURA'
  | 'PLANO_CONTA'
  | 'DESPESA_FIXA'
  | 'CONTA_BANCARIA'
  | 'OPERADORA_CARTAO'
  | 'CARTAO_EMPRESA'
  | 'BOLETO'
  | 'CONFIGURACAO_BOLETO'
  | 'GRUPO_CENTRO'
  | 'CENTRO_CUSTO'
  | 'CONFIGURACAO_EQUILIBRIO'
  | 'CONFIGURACAO_PLANO'
  | 'MODELO_ETIQUETA'
  | 'CONFIGURACAO_NFCE'
  | 'CONFIGURACAO_NFE'
  | 'MATRIZ_TRIBUTARIA'
  | 'BENEFICIO_FISCAL'
  | 'FORMA_PAGAMENTO'
  | 'META'
  | 'LOJA'
  | 'EMPRESA'
  | 'FILIAL'
  | 'CONFIGURACAO_VENDA'
  | 'CONFIGURACAO_TRIBUTARIA'
  | 'CONFIGURACAO_AVISO'
  | 'ESTOQUE_MINIMO'
  | 'MODELO_DOCUMENTO'
  | 'VENDA'
  | 'ESTOQUE'
  | 'CREDITO'
  | 'AUTORIZACAO'
  | 'ORCAMENTO'
  | 'TAREFA'
  | 'CONFIGURACAO_QUADRO'
  | 'CONFIGURACAO_AGENDA'
  | 'CONFIGURACAO_LOCALIZACAO'
  | 'CONFIGURACAO_APARENCIA'
  | 'CONFIGURACAO_BACKUP'
  | 'CONFIGURACAO_INTEGRACOES'
  | 'CONFIGURACAO_TELEGRAM'
  | 'CONFIGURACAO_FERIADOS'
  | 'FERIADO_LOCAL'
  | 'EXPORTACAO'
  | 'CONFIGURACAO_ENTRADA'
  | 'RECEITA'
  | 'FECHAMENTO'
  | 'PRODUCAO'
  | 'CONFIGURACAO_BLOQUEIO'
  | 'LIMITE_FUNCIONARIO'
  | 'EXCECAO_INADIMPLENCIA'
  | 'PERFIL_ACESSO'
  | 'GRUPO_CLIENTE'
  | 'CONFIGURACAO_RELACIONAMENTO'
  | 'CONFIGURACAO_ATENDIMENTO'
  | 'CONFIGURACAO_SENHA'
  | 'ORDEM_SERVICO'
  | 'ITEM_CLIENTE'
  | 'TIPO_ITEM'
  | 'PEDIDO_COMPRA'
  | 'AUTOMACAO'
  | 'TAREFA_REPETIDA'
  | 'RELATORIO_AGENDADO'
  | 'CENTRAL_AVISO'
  | 'PASTA_CONTADOR'
  | 'CONSUMO_CONTA'
  | 'CONSUMO_LEITURA'
  | 'MARCO'
  | 'DATA_COMERCIAL'
  | 'CONFIGURACAO_RECURSOS_VENDA'
  | 'VENDA_REPETIDA'
  | 'LIBERACAO'
  | 'ACESSO'
  | 'VEICULO'
  | 'MOTORISTA'
  | 'ABASTECIMENTO'
  | 'MANUTENCAO_FROTA'
  | 'DOCUMENTO_VEICULO'
  | 'SAIDA_VEICULO'
  | 'AVALIACAO_FIPE'
  | 'POSICAO_FROTA'
  | 'ENTREGA_FROTA'
  | 'POSICAO_ENTREGA'
  | 'RESERVA_VEICULO'
  | 'MULTA_FROTA'
  | 'PNEU_FROTA'
  | 'MATERIAL_CONSTRUCAO'
  | 'OBRA_CONSTRUCAO'
  | 'ALUNO_ACADEMIA'
  | 'PRESENCA_ACADEMIA'
  | 'AULA_ACADEMIA'
  | 'RESERVA_ACADEMIA'
  | 'AGENDAMENTO_SALAO'
  | 'BLOQUEIO_SALAO'
  | 'FORNADA_PADARIA'
  | 'ENCOMENDA_PADARIA'
  | 'MESA_RESTAURANTE'
  | 'CARDAPIO_RESTAURANTE'
  | 'COMANDA_RESTAURANTE'
  | 'ITEM_RESTAURANTE'
  | 'ENTRADA_ASSISTENCIA'
  | 'TESTE_ASSISTENCIA'
  | 'VEICULO_OFICINA'
  | 'ATENDIMENTO_OFICINA'
  | 'ITEM_LOCACAO'
  | 'LOCACAO'
  | 'PLANO_ASSINATURA'
  | 'ASSINATURA'

export type AcaoAuditoria =
  | 'CADASTRO'
  | 'ALTERACAO'
  | 'INATIVACAO'
  | 'REATIVACAO'
  | 'EXCLUSAO'
  | 'FINALIZADA'
  | 'CANCELADA'
  | 'DEVOLVIDA'
  | 'ENTRADA'
  | 'SAIDA'
  | 'AJUSTE'
  | 'TRANSFERENCIA'
  | 'AUTORIZADA'
  | 'RESTAURACAO'
  | 'JUNCAO'
  | 'FECHAMENTO'
  | 'REABERTURA'
  | 'PRODUZIDA'
  | 'NEGADA'
  | 'ABERTURA'

export type ValorAuditoria = string | number | boolean | null

export interface AlteracaoCampo {
  /** Nome da coluna no banco. */
  campo: string
  /** Nulo quando estava vazio. A senha vem sempre sem valor. */
  antes: ValorAuditoria
  depois: ValorAuditoria
}

export interface RegistroAuditoria {
  id: number
  data: string
  /** Nulo quando foi o próprio sistema. */
  funcionario: string | null
  entidade: EntidadeAuditoria
  registroId: string
  /** Nome do registro na hora da mudança. */
  descricao: string
  acao: AcaoAuditoria
  alteracoes: AlteracaoCampo[]
}

export interface FiltroAuditoria extends FiltroPagina {
  entidade?: EntidadeAuditoria
  dataInicio?: string
  dataFim?: string
}
