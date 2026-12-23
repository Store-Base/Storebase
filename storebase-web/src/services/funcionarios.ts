import type { Credenciais, Funcionario, FuncionarioEntrada, Sessao, TrocaSenha } from '../types'
import { http } from './http'

export async function autenticar(credenciais: Credenciais): Promise<Sessao> {
  const { data } = await http.post<Sessao>('/funcionarios/autenticar', credenciais, {
    erroNaTela: true,
  })
  return data
}

/** O token antigo deixa de valer: guarde a sessão que volta. */
export async function trocarMinhaSenha(troca: TrocaSenha): Promise<Sessao> {
  return (await http.put<Sessao>('/funcionarios/minha-senha', troca)).data
}

export async function listarFuncionarios(): Promise<Funcionario[]> {
  return (await http.get<Funcionario[]>('/funcionarios')).data
}

export async function buscarFuncionario(id: number): Promise<Funcionario> {
  return (await http.get<Funcionario>(`/funcionarios/${id}`)).data
}

export async function cadastrarFuncionario(funcionario: FuncionarioEntrada): Promise<void> {
  await http.post('/funcionarios', funcionario)
}

export async function atualizarFuncionario(
  id: number,
  funcionario: FuncionarioEntrada,
): Promise<void> {
  await http.put(`/funcionarios/${id}`, funcionario)
}

export async function excluirFuncionario(id: number): Promise<void> {
  await http.delete(`/funcionarios/${id}`)
}
