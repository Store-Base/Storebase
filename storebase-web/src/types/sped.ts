export interface LinhaSped {
  numero: number
  registro: string
  titulo: string
  campos: { nome: string; valor: string }[]
}

export interface ArquivoSped {
  competencia: string
  nome: string
  conteudo: string
  linhas: LinhaSped[]
  conferencias: { grave: boolean; mensagem: string }[]
}
