import type { AcaoAuditoria, Cargo, EntidadeAuditoria, ValorAuditoria } from '../types'
import { NOME_CARGO } from './cargo'
import { formatarData, formatarMoeda } from './formatadores'
import { nomeTela } from './telas'

export const NOME_ENTIDADE: Record<EntidadeAuditoria, string> = {
  VENDA: 'Venda',
  ESTOQUE: 'Estoque',
  CREDITO: 'Crédito do cliente',
  PRODUTO: 'Produto',
  CLIENTE: 'Cliente',
  FUNCIONARIO: 'Funcionário',
  CATEGORIA: 'Categoria',
  FORNECEDOR: 'Fornecedor',
  CONTA_RECEBER: 'Conta a receber',
  CONTA_PAGAR: 'Conta a pagar',
  FATURA: 'Fatura',
  MODELO_ETIQUETA: 'Modelo de etiqueta',
  CONFIGURACAO_NFCE: 'NFC-e simulada',
  MATRIZ_TRIBUTARIA: 'Matriz tributária',
  FORMA_PAGAMENTO: 'Forma de pagamento',
  META: 'Meta de venda',
  LOJA: 'Dados da loja',
  EMPRESA: 'Empresa',
  FILIAL: 'Loja',
  CONFIGURACAO_VENDA: 'Configuração de venda e caixa',
  CONFIGURACAO_TRIBUTARIA: 'Configuração de impostos',
  CONFIGURACAO_AVISO: 'Aviso de estoque por e-mail',
  ESTOQUE_MINIMO: 'Estoque mínimo por loja',
  MODELO_DOCUMENTO: 'Modelo do comprovante e do orçamento',
}

export const NOME_ACAO: Record<AcaoAuditoria, string> = {
  CADASTRO: 'Cadastro',
  ALTERACAO: 'Alteração',
  INATIVACAO: 'Inativação',
  REATIVACAO: 'Reativação',
  EXCLUSAO: 'Exclusão',
  FINALIZADA: 'Finalizada',
  CANCELADA: 'Cancelada',
  DEVOLVIDA: 'Devolução',
  ENTRADA: 'Entrada',
  SAIDA: 'Saída',
  AJUSTE: 'Ajuste',
  TRANSFERENCIA: 'Transferência',
}

/** Acontecimentos da loja: trazem detalhes, e não a comparação de um cadastro. */
export const EH_ACONTECIMENTO: EntidadeAuditoria[] = ['VENDA', 'ESTOQUE', 'CREDITO']

/** As colunas do banco. A que não estiver aqui aparece com o próprio nome. */
const NOME_CAMPO: Record<string, string> = {
  estoque_total: 'Estoque',
  forma: 'Pagamento',
  itens: 'Itens',
  loja: 'Loja',
  motivo: 'Motivo',
  quantidade: 'Quantidade',
  altura: 'Altura (mm)',
  ativa: 'Ativa',
  colunas: 'Colunas',
  espaco_horizontal: 'Espaço entre colunas (mm)',
  espaco_vertical: 'Espaço entre linhas (mm)',
  folha: 'Papel',
  fonte: 'Tamanho da letra',
  largura: 'Largura (mm)',
  linhas: 'Linhas por folha',
  margem_esquerda: 'Margem da esquerda (mm)',
  margem_superior: 'Margem de cima (mm)',
  mostrar_barras: 'Mostra o código de barras',
  mostrar_codigo: 'Mostra o número do código',
  mostrar_loja: 'Mostra o nome da loja',
  mostrar_marca: 'Mostra a marca',
  mostrar_nome: 'Mostra o nome do produto',
  mostrar_preco: 'Mostra o preço',
  municipio: 'Município',
  proximo_numero: 'Próximo número',
  serie: 'Série',
  texto: 'Texto livre',
  aliq_cbs: 'Alíquota da CBS',
  aliq_ibs_mun: 'Alíquota do IBS municipal',
  aliq_ibs_uf: 'Alíquota do IBS estadual',
  aliq_icms: 'Alíquota do ICMS',
  aliq_icms_st: 'Alíquota do ICMS-ST',
  aliq_ipi: 'Alíquota do IPI',
  aliq_is: 'Alíquota do IS',
  atividade: 'Atividade',
  a_prazo: 'Venda a prazo',
  ativo: 'Ativo',
  aviso_ligado: 'Aviso ligado',
  bairro: 'Bairro',
  c_class_trib: 'cClassTrib',
  cancelada_em: 'Cancelada em',
  cargo: 'Cargo',
  categoria: 'Categoria',
  celular: 'Celular',
  cep: 'CEP',
  cest: 'CEST',
  cfop: 'CFOP',
  cidade: 'Cidade',
  cnae: 'CNAE',
  cnpj: 'CNPJ',
  codigo: 'Referência',
  codigo_barras: 'Código de barras',
  codigo_ibge: 'Código do município (IBGE)',
  codigo_ibge_destino: 'Município de destino (IBGE)',
  cofins: 'COFINS',
  complemento: 'Complemento',
  contato: 'Pessoa de contato',
  cpf: 'CPF ou CNPJ',
  crt: 'CRT',
  cst: 'CST',
  cst_ibs_cbs: 'CST do IBS e da CBS',
  cst_icms: 'CST do ICMS',
  cst_ipi: 'CST do IPI',
  custo: 'Custo',
  desconto_por_item: 'Desconto por item',
  descricao: 'Descrição',
  destinatarios: 'E-mail de quem recebe',
  dias_prazo: 'Dias de prazo',
  emissao: 'Lançamento',
  documento: 'CPF ou CNPJ',
  email: 'E-mail',
  empresas: 'Empresas',
  endereco: 'Endereço',
  estoque_minimo: 'Estoque mínimo',
  finalidade_compra: 'Finalidade da compra',
  hora: 'Hora do envio',
  icms: 'ICMS',
  incide_imposto_seletivo: 'Incide Imposto Seletivo',
  indicador_ie: 'Indicador da inscrição estadual',
  inicio_cobranca: 'Início da cobrança',
  inscricao_estadual: 'Inscrição estadual',
  inscricao_municipal: 'Inscrição municipal',
  ipi: 'IPI',
  limite_credito: 'Limite de crédito',
  limite_desconto: 'Limite de desconto (%)',
  login: 'Login',
  logradouro: 'Logradouro',
  marca: 'Marca',
  maximo_parcelas: 'Máximo de parcelas',
  minimo: 'Estoque mínimo da loja',
  mva_st: 'MVA do ICMS-ST',
  ncm: 'NCM',
  nome: 'Nome',
  numero: 'Número',
  observacao: 'Observação',
  observacoes: 'Observações',
  orgao_publico: 'Órgão público',
  origem: 'Origem',
  perc_reducao: 'Redução do IBS e da CBS (%)',
  perc_reducao_icms: 'Redução da base do ICMS (%)',
  pis: 'PIS',
  preco_promocional: 'Preço promocional',
  preco_venda: 'Preço de venda',
  promocao_fim: 'Fim da promoção',
  promocao_inicio: 'Início da promoção',
  razao_social: 'Razão social',
  reforma_ativa: 'Reforma Tributária ativa',
  regime_caixa: 'Regime de caixa',
  transferencia_empresas: 'Transferência entre empresas',
  regime_ibs_cbs: 'Regime do IBS e da CBS',
  regime_tributario: 'Regime tributário',
  revisao: 'Versão do modelo',
  salario: 'Salário',
  senha: 'Senha',
  telas: 'Telas liberadas',
  telefone: 'Telefone',
  uf: 'UF',
  uf_destino: 'UF de destino',
  unidade_tributavel: 'Unidade tributável',
  valor: 'Valor',
  valor_is_unitario: 'IS por unidade',
  valor_pago: 'Valor pago',
  vencimento: 'Vencimento',
  vigencia_fim: 'Fim da vigência',
  vigencia_inicio: 'Início da vigência',
}

const EM_REAIS = [
  'custo',
  'limite_credito',
  'preco_promocional',
  'preco_venda',
  'salario',
  'valor',
  'valor_is_unitario',
  'valor_pago',
]

export function nomeCampo(campo: string): string {
  return NOME_CAMPO[campo] ?? campo
}

export function formatarValorAuditoria(campo: string, valor: ValorAuditoria): string {
  // Sem escolha própria, valem as telas do cargo.
  if (campo === 'telas' && valor === null) return 'as sugeridas para o cargo'
  if (campo === 'telas') {
    return String(valor).split(',').filter(Boolean).map(nomeTela).join(', ') || 'nenhuma'
  }
  if (campo === 'empresas') {
    return valor === null ? 'só a primeira' : String(valor).split(',').join(', ') || 'nenhuma'
  }
  if (valor === null || valor === '') return 'vazio'
  if (typeof valor === 'boolean') return valor ? 'Sim' : 'Não'
  if (typeof valor === 'number') {
    return EM_REAIS.includes(campo) ? formatarMoeda(valor) : valor.toLocaleString('pt-BR')
  }
  if (campo === 'cargo') return NOME_CARGO[valor as Cargo] ?? valor
  return /^\d{4}-\d{2}-\d{2}$/.test(valor) ? formatarData(valor) : valor
}
