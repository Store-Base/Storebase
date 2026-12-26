export type Papel = 'A4' | 'A5' | 'BOBINA_80' | 'BOBINA_58'

export type Bloco =
  | 'DADOS'
  | 'ITENS'
  | 'TOTAIS'
  | 'TRIBUTOS'
  | 'OBSERVACOES'
  | 'MENSAGEM'
  | 'ASSINATURA'

export interface TextosDocumento {
  titulo: string
  mensagem: string
  rodape: string
  /** Ordem das partes só deste documento; sem ela, a geral. */
  blocos?: Bloco[] | null
  /** O que não sai só neste documento; sem ela, o geral. */
  ocultos?: string[] | null
}

/** Como o comprovante e o orçamento saem no papel. Um por empresa. */
export interface ModeloDocumento {
  nome: string
  dados: string
  logo: string | null
  posicaoLogo: 'ESQUERDA' | 'CENTRO'
  alturaLogo: number
  corPrincipal: string
  corTexto: string
  fonte: 'helvetica' | 'times' | 'courier'
  letra: 'PEQUENA' | 'NORMAL' | 'GRANDE'
  papel: Papel
  estiloTabela: 'LISTRADA' | 'GRADE' | 'SIMPLES'
  blocos: Bloco[]
  ocultos: string[]
  comprovante: TextosDocumento
  orcamento: TextosDocumento
  /** Ordem de serviço. Ausente nos modelos gravados antes dela. */
  ordem?: TextosDocumento | null
}

export interface SituacaoModelo {
  modelo: ModeloDocumento
  padrao: ModeloDocumento
  /** Vale quando o modelo não tem nome. */
  nomeEmpresa: string
}
