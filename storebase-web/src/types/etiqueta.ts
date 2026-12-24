/** Como a etiqueta sai no papel. Medidas em milímetros. */
export interface ModeloEtiqueta {
  id: number
  nome: string
  /** A4, com várias linhas por página, ou rolo, em que cada página é uma linha da bobina. */
  folha: 'A4' | 'ROLO'
  largura: number
  altura: number
  colunas: number
  linhas: number
  margemSuperior: number
  margemEsquerda: number
  espacoHorizontal: number
  espacoVertical: number
  /** Tamanho da letra, em pontos. */
  fonte: number
  mostrarLoja: boolean
  mostrarNome: boolean
  mostrarMarca: boolean
  mostrarPreco: boolean
  mostrarBarras: boolean
  mostrarCodigo: boolean
  /** Corredor, prateleira e gaveta do produto. */
  mostrarLocalizacao: boolean
  /** Linha livre, igual em todas as etiquetas. */
  texto: string | null
}

export type ModeloEtiquetaEntrada = Omit<ModeloEtiqueta, 'id'>
