import { useRef, useState } from 'react'
import { buscarCep, type EnderecoDoCep } from '../services/cepService'
import { soNumeros } from '../utils/formatadores'
import { useIntegracoes } from './useIntegracoes'

interface BuscaCep {
  aoEncontrar: (endereco: EnderecoDoCep) => void
  textoEncontrado: string
}

/** Busca o endereço quando o CEP fica completo. O aviso é o texto para mostrar perto do campo. */
export function useBuscaCep({ aoEncontrar, textoEncontrado }: BuscaCep) {
  /** Último CEP digitado: uma resposta atrasada de outro CEP é ignorada. */
  const refCep = useRef('')
  const [aviso, setAviso] = useState<string>()
  const desligada = useIntegracoes()?.cep === false

  async function procurar(texto: string) {
    if (desligada) return
    const cep = soNumeros(texto).slice(0, 8)
    if (cep === refCep.current) return
    refCep.current = cep
    setAviso(undefined)
    if (cep.length !== 8) return

    setAviso('Buscando o endereço...')
    try {
      const endereco = await buscarCep(cep)
      if (refCep.current !== cep) return
      if (!endereco) {
        setAviso('CEP não encontrado. Confira o número ou preencha os campos à mão.')
        return
      }
      setAviso(textoEncontrado)
      aoEncontrar(endereco)
    } catch {
      if (refCep.current === cep) {
        setAviso('Não foi possível buscar o CEP agora. Preencha os campos à mão.')
      }
    }
  }

  return { aviso, procurar, desligada }
}
