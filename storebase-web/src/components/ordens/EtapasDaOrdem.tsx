import { ArrowDown, ArrowUp, Plus, Trash2 } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { salvarEtapas } from '../../services/itens'
import type { EtapaOrdem } from '../../types'
import { SITUACOES_ORDEM } from '../../utils/ordem'
import { Botao, BotaoIcone, Campo, Modal, Selecao } from '../ui'

const SITUACOES: EtapaOrdem['situacao'][] = ['ABERTA', 'EM_ANDAMENTO', 'AGUARDANDO', 'PRONTA']

interface EtapasProps {
  etapas: EtapaOrdem[]
  aoFechar: () => void
  aoSalvar: () => void
}

/** Os passos da ordem com os nomes da empresa. */
export function EtapasDaOrdem({ etapas, aoFechar, aoSalvar }: EtapasProps) {
  const [linhas, setLinhas] = useState(etapas)

  const mudar = (indice: number, mudanca: Partial<EtapaOrdem>) =>
    setLinhas((atuais) => atuais.map((e, i) => (i === indice ? { ...e, ...mudanca } : e)))

  function trocar(indice: number, passo: number) {
    setLinhas((atuais) => {
      const novas = [...atuais]
      ;[novas[indice], novas[indice + passo]] = [novas[indice + passo], novas[indice]]
      return novas
    })
  }

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    try {
      await salvarEtapas(linhas)
      toast.success('Etapas salvas.')
      aoSalvar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <Modal aberto largura="grande" titulo="Etapas da ordem" aoFechar={aoFechar}>
      <form onSubmit={salvar} noValidate className="flex flex-col gap-3">
        <p className="text-sm text-texto-suave">
          A situação diz o que o sistema faz com a ordem. Deixe pelo menos uma etapa para cada uma das quatro.
        </p>
        {linhas.map((etapa, i) => (
          <div key={i} className="grid items-end gap-2 sm:grid-cols-[1fr_12rem_auto]">
            <Campo rotulo="Nome" maxLength={40} value={etapa.nome} onChange={(e) => mudar(i, { nome: e.target.value })} />
            <Selecao
              rotulo="Situação"
              opcoes={SITUACOES.map((s) => ({ valor: s, texto: SITUACOES_ORDEM[s].texto }))}
              value={etapa.situacao}
              onChange={(e) => mudar(i, { situacao: e.target.value as EtapaOrdem['situacao'] })}
            />
            <div className="flex gap-1">
              <BotaoIcone icone={ArrowUp} dica="Subir" alvo={etapa.nome} disabled={i === 0} onClick={() => trocar(i, -1)} />
              <BotaoIcone
                icone={ArrowDown}
                dica="Descer"
                alvo={etapa.nome}
                disabled={i === linhas.length - 1}
                onClick={() => trocar(i, 1)}
              />
              <BotaoIcone
                icone={Trash2}
                dica="Remover"
                alvo={etapa.nome}
                onClick={() => setLinhas((atuais) => atuais.filter((_, j) => j !== i))}
              />
            </div>
          </div>
        ))}
        <div className="flex justify-between gap-2">
          <Botao
            variante="secundario"
            disabled={linhas.length >= 12}
            onClick={() => setLinhas((atuais) => [...atuais, { id: 0, nome: '', situacao: 'EM_ANDAMENTO' }])}
          >
            <Plus aria-hidden className="size-4" /> Etapa
          </Botao>
          <Botao type="submit">Salvar etapas</Botao>
        </div>
      </form>
    </Modal>
  )
}
