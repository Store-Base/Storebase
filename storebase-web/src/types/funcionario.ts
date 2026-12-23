export type Cargo = 'ADMINISTRADOR' | 'VENDEDOR' | 'GERENTE_ESTOQUE'

/** A senha nunca volta da API. */
export interface Funcionario {
  id: number
  nome: string
  cargo: Cargo
  login: string
  salario: number
  ativo: boolean
}

export interface FuncionarioEntrada {
  nome: string
  cargo: Cargo
  login: string
  salario: number
  /** Obrigatória no cadastro. Na edição, sem ela o servidor mantém a senha atual. */
  senha?: string
}

export interface Credenciais {
  login: string
  senha: string
}

/** Resposta do login, guardada no navegador enquanto a pessoa está no sistema. */
export interface Sessao {
  id: number
  nome: string
  cargo: Cargo
  token: string
  /** Senha de demonstração, conhecida por todos: o servidor só aceita a troca dela. */
  trocarSenha: boolean
}

export interface TrocaSenha {
  senhaAtual: string
  novaSenha: string
}
