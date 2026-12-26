import { Milestone } from 'lucide-react'
import { useCallback, useState } from 'react'
import { buscarHistorico } from '../../services/recentes'
import type { TipoRegistro } from '../../types'
import { Botao, BotaoIcone, Modal } from '../ui'
import { Passos } from './Passos'

interface BotaoHistoricoProps {
  tipo: TipoRegistro
  id: number
  /** O nome do registro, para o título da janela e o rótulo do botão. */
  nome: string
  /** Só o ícone, para as linhas de tabela. */
  icone?: boolean
}

export function BotaoHistorico({ tipo, id, nome, icone = false }: BotaoHistoricoProps) {
  const [aberto, setAberto] = useState(false)
  const rotulo = `Linha do tempo de ${nome}`

  return (
    <>
      {icone ? (
        <BotaoIcone dica="Linha do tempo" alvo={nome} icone={Milestone} onClick={() => setAberto(true)} />
      ) : (
        <Botao variante="secundario" onClick={() => setAberto(true)}>
          <Milestone aria-hidden className="size-4" />
          Linha do tempo
        </Botao>
      )}
      {aberto && (
        <Modal aberto titulo={rotulo} aoFechar={() => setAberto(false)}>
          <Conteudo tipo={tipo} id={id} />
        </Modal>
      )}
    </>
  )
}

function Conteudo({ tipo, id }: { tipo: TipoRegistro; id: number }) {
  const consultar = useCallback(() => buscarHistorico(tipo, id), [tipo, id])
  return <Passos consultar={consultar} />
}
