import type { ReactNode } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { Botao } from './Botao'
import { Carregando } from './Carregando'
import { Vazio } from './Vazio'

interface ResultadoConsultaProps<T> {
  /** Função estável, como no useConsulta. */
  consultar: () => Promise<T>
  children: (dados: T) => ReactNode
}

/** Para a tela que só mostra o que veio da API: cuida da espera e da falha. */
export function ResultadoConsulta<T>({ consultar, children }: ResultadoConsultaProps<T>) {
  const { dados, falhou, recarregar } = useConsulta(consultar)
  if (dados !== null) return children(dados)
  if (!falhou) return <Carregando />
  return (
    <Vazio
      titulo="Não foi possível carregar os dados"
      acao={
        <Botao variante="secundario" onClick={recarregar}>
          Tentar novamente
        </Botao>
      }
    />
  )
}
