import type { Tela } from '../routes/telas'
import { semAcentos } from './busca'
import type { Idioma } from './idioma'
import { traduzirTelaTexto, traduzirTexto } from './traducoes'

/** Os nomes pelos quais a tela é procurada: no idioma atual e em português. */
function nomes(tela: Tela, idioma: Idioma): string[] {
  const base = [tela.titulo, tela.nomeNoGrupo ?? '', tela.grupo?.titulo ?? '']
  if (idioma === 'pt-BR') return base.map(semAcentos)
  return [
    ...base,
    traduzirTelaTexto(tela.caminho, tela.titulo, idioma),
    tela.nomeNoGrupo ? traduzirTelaTexto(tela.caminho, tela.nomeNoGrupo, idioma) : '',
    tela.grupo ? traduzirTexto(tela.grupo.titulo, idioma) : '',
  ].map(semAcentos)
}

/**
 * Telas cujo nome tem todas as palavras digitadas, sem contar acento nem maiúscula. Primeiro as que
 * têm uma palavra começando pelo que foi digitado.
 */
export function buscarTelas(telas: Tela[], texto: string, idioma: Idioma = 'pt-BR'): Tela[] {
  const palavras = semAcentos(texto).split(/\s+/).filter(Boolean)
  if (palavras.length === 0) return []
  const comeco = (tela: Tela) =>
    nomes(tela, idioma).some((nome) => nome.split(/[\s/()]+/).some((parte) => parte.startsWith(palavras[0])))
  return telas
    .filter((tela) => {
      const junto = nomes(tela, idioma).join(' ')
      return palavras.every((palavra) => junto.includes(palavra))
    })
    .sort((a, b) => Number(comeco(b)) - Number(comeco(a)))
}
