import { Plus } from 'lucide-react'
import { useCallback, useState } from 'react'
import { createPortal } from 'react-dom'
import { useConsulta } from '../../hooks/useConsulta'
import { fichaDoItem, listarItens } from '../../services/itens'
import type { ItemCliente } from '../../types'
import { formatarData } from '../../utils/formatadores'
import { garantiaVale } from '../../utils/ordem'
import type { ClienteEscolhido } from '../clientes/CampoCliente'
import { FormularioItem } from '../itens/FormularioItem'
import { Botao, Selecao } from '../ui'

interface ItemDaOrdemProps {
  cliente: ClienteEscolhido
  itemId: number | null
  aoEscolher: (item: ItemCliente | null) => void
}

/** Qual item do cliente veio para o atendimento, com o aviso da garantia que ainda vale. */
export function ItemDaOrdem({ cliente, itemId, aoEscolher }: ItemDaOrdemProps) {
  const consultar = useCallback(() => listarItens(cliente.id), [cliente.id])
  const { ultimosDados, recarregar } = useConsulta(consultar)
  const [cadastrando, setCadastrando] = useState(false)

  return (
    <div className="flex flex-col gap-2">
      <div className="flex flex-wrap items-end gap-2">
        <div className="min-w-60 flex-1">
          <Selecao
            rotulo="Item do cliente"
            textoVazio="Nenhum"
            opcoes={(ultimosDados ?? []).map((i) => ({
              valor: String(i.id),
              texto: [i.descricao, i.identificacao].filter(Boolean).join(', '),
            }))}
            value={String(itemId ?? '')}
            onChange={(e) => aoEscolher(ultimosDados?.find((i) => String(i.id) === e.target.value) ?? null)}
          />
        </div>
        <Botao variante="secundario" onClick={() => setCadastrando(true)}>
          <Plus aria-hidden className="size-4" /> Novo item
        </Botao>
      </div>
      {itemId !== null && <Garantia key={itemId} id={itemId} />}
      {cadastrando &&
        // Fora do formulário da ordem: um formulário não pode ficar dentro de outro.
        createPortal(
          <FormularioItem
            item={null}
            cliente={cliente}
            aoFechar={() => setCadastrando(false)}
            aoSalvar={(id) => {
              setCadastrando(false)
              recarregar()
              void listarItens(cliente.id).then((itens) => aoEscolher(itens.find((i) => i.id === id) ?? null))
            }}
          />,
          document.body,
        )}
    </div>
  )
}

function Garantia({ id }: { id: number }) {
  const consultar = useCallback(() => fichaDoItem(id), [id])
  const { dados } = useConsulta(consultar)
  const vigente = dados?.atendimentos.find((a) => garantiaVale(a.garantiaAte))
  if (!vigente) return null
  return (
    <p role="status" className="rounded-md bg-aviso-fundo px-3 py-2 text-sm text-aviso-texto">
      Este item tem garantia até {formatarData(vigente.garantiaAte!)}, da ordem {vigente.ordemId}.
    </p>
  )
}
