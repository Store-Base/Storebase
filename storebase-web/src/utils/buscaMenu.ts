import type { Tela } from '../routes/telas'
import { semAcentos } from './busca'

/** Os nomes pelos quais a tela é procurada: o título, o nome dentro do grupo e o grupo. */
function nomes(tela: Tela): string[] {
  return [tela.titulo, tela.nomeNoGrupo ?? '', tela.grupo?.titulo ?? ''].map(semAcentos)
}

/**
 * Telas cujo nome tem todas as palavras digitadas, sem contar acento nem maiúscula. Primeiro as que
 * têm uma palavra começando pelo que foi digitado.
 */
export function buscarTelas(telas: Tela[], texto: string): Tela[] {
  const palavras = semAcentos(texto).split(/\s+/).filter(Boolean)
  if (palavras.length === 0) return []
  const comeco = (tela: Tela) =>
    nomes(tela).some((nome) => nome.split(/[\s/()]+/).some((parte) => parte.startsWith(palavras[0])))
  return telas
    .filter((tela) => {
      const junto = nomes(tela).join(' ')
      return palavras.every((palavra) => junto.includes(palavra))
    })
    .sort((a, b) => Number(comeco(b)) - Number(comeco(a)))
}
