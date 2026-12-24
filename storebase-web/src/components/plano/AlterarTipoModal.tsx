import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { type AlvoClassificacao, buscarClassificacao, salvarClassificacao } from '../../services/plano'
import type { Classificacao } from '../../types/plano'
import { Botao, Campo, Carregando, Modal, Vazio } from '../ui'
import { SelecaoTipo } from './SelecaoTipo'

interface AlterarTipoModalProps {
  alvo: AlvoClassificacao
  id: number
  descricao: string
  aoFechar: () => void
  aoSalvar?: () => void
}

/** Troca o tipo de um lançamento já gravado e, nas contas, o mês a que ele pertence no DRE. */
export function AlterarTipoModal({ alvo, id, descricao, aoFechar, aoSalvar }: AlterarTipoModalProps) {
  const consultar = useCallback(() => buscarClassificacao(alvo, id), [alvo, id])
  const { dados, carregando } = useConsulta(consultar)
  const idForm = useId()
  const [mudanca, setMudanca] = useState<Classificacao>()
  const [salvando, setSalvando] = useState(false)
  const atual = mudanca ?? dados

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!atual) return
    setSalvando(true)
    try {
      await salvarClassificacao(alvo, id, atual)
      toast.success('Tipo gravado.')
      aoSalvar?.()
      aoFechar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo="Tipo no plano de contas"
      aoFechar={aoFechar}
      largura="pequena"
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando} disabled={!atual}>
            Salvar
          </Botao>
        </>
      }
    >
      {carregando ? (
        <Carregando />
      ) : !atual ? (
        <Vazio titulo="Não foi possível carregar o lançamento" />
      ) : (
        <form id={idForm} onSubmit={enviar} className="flex flex-col gap-4">
          <p className="text-sm">{descricao}</p>
          <SelecaoTipo
            valor={atual.planoContaId}
            aoMudar={(planoContaId) => setMudanca({ ...atual, planoContaId })}
          />
          {alvo !== 'vendas' && (
            <Campo
              rotulo="Mês no DRE"
              type="month"
              dica={`Em branco: o mês ${alvo === 'contas-pagar' ? 'do vencimento' : 'do lançamento'}.`}
              value={atual.competencia ?? ''}
              onChange={(evento) =>
                setMudanca({ ...atual, competencia: evento.target.value || null })
              }
            />
          )}
        </form>
      )}
    </Modal>
  )
}
