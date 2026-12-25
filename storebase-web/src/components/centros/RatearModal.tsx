import { Plus, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarCentros, buscarRateio, salvarRateio } from '../../services/cobranca'
import type { OrigemGasto } from '../../types/cobranca'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, BotaoIcone, Campo, Modal, Selecao } from '../ui'

interface Linha {
  centroId: string
  percentual: string
}

/** Divide um gasto entre veículos, obras, setores ou o que a empresa criou. */
export function RatearModal({
  origem,
  id,
  descricao,
  valor,
  aoFechar,
  aoSalvar,
}: {
  origem: OrigemGasto
  id: number
  descricao: string
  valor: number
  aoFechar: () => void
  aoSalvar?: () => void
}) {
  const idForm = useId()
  const { dados: cadastro } = useConsulta(buscarCentros)
  const consultar = useCallback(() => buscarRateio(origem, id), [origem, id])
  const { dados: gravado } = useConsulta(consultar)
  const [alteradas, setAlteradas] = useState<Linha[]>()
  const [salvando, setSalvando] = useState(false)
  const linhas =
    alteradas ??
    (gravado?.length
      ? gravado.map((p) => ({ centroId: String(p.centroId), percentual: String(p.percentual) }))
      : [{ centroId: '', percentual: '100' }])
  const soma = linhas.reduce((total, l) => total + Math.round((Number(l.percentual) || 0) * 1e4), 0)
  const passou = soma > 1e6
  const centros = cadastro?.centros ?? []

  const mudar = (i: number, mudanca: Partial<Linha>) =>
    setAlteradas(linhas.map((l, j) => (j === i ? { ...l, ...mudanca } : l)))

  async function gravar(partes: Linha[], aviso: string) {
    setSalvando(true)
    try {
      await salvarRateio(
        origem,
        id,
        partes.map((l) => ({ centroId: Number(l.centroId), percentual: Number(l.percentual) })),
      )
      toast.success(aviso)
      aoSalvar?.()
      aoFechar()
    } catch {
      setSalvando(false)
    }
  }

  function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (linhas.some((l) => !l.centroId || !(Number(l.percentual) > 0)) || passou) {
      toast.error('Escolha o item de cada linha, com percentuais que somem no máximo 100%.')
      return
    }
    void gravar(linhas, 'Rateio gravado.')
  }

  return (
    <Modal
      aberto
      titulo="Ratear gasto"
      aoFechar={aoFechar}
      rodape={
        <>
          {!!gravado?.length && (
            <Botao
              variante="discreto"
              disabled={salvando}
              onClick={() => void gravar([], 'Rateio retirado.')}
            >
              Tirar o rateio
            </Botao>
          )}
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando} disabled={!gravado}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-3">
        <p className="text-sm">
          <span className="font-medium">{descricao}</span>, {formatarMoeda(valor)}
        </p>
        {cadastro && centros.length === 0 && (
          <p className="text-sm text-texto-suave">
            Cadastre os itens em Gastos por centro, na aba Cadastro.
          </p>
        )}
        {linhas.map((linha, i) => (
          <div key={i} className="flex items-end gap-2">
            <div className="min-w-0 flex-1">
              <Selecao
                rotulo="Onde"
                textoVazio="Escolha"
                opcoes={centros
                  .filter((c) => c.ativo || String(c.id) === linha.centroId)
                  .map((c) => ({ valor: String(c.id), texto: `${c.grupo}: ${c.nome}` }))}
                value={linha.centroId}
                onChange={(evento) => mudar(i, { centroId: evento.target.value })}
              />
            </div>
            <div className="w-28">
              <Campo
                rotulo="%"
                type="number"
                min={0.01}
                max={100}
                step="0.01"
                inputMode="decimal"
                value={linha.percentual}
                onChange={(evento) => mudar(i, { percentual: evento.target.value })}
              />
            </div>
            <BotaoIcone
              icone={Trash2}
              dica="Tirar linha"
              alvo={`linha ${i + 1}`}
              disabled={linhas.length === 1}
              onClick={() => setAlteradas(linhas.filter((_, j) => j !== i))}
            />
          </div>
        ))}
        <div className="flex flex-wrap items-center justify-between gap-2">
          <Botao
            variante="secundario"
            onClick={() =>
              setAlteradas([
                ...linhas,
                { centroId: '', percentual: String(Math.max(1e6 - soma, 0) / 1e4) },
              ])
            }
          >
            <Plus aria-hidden className="size-4" /> Dividir com outro
          </Botao>
          <p
            role="status"
            className={`text-sm ${passou ? 'text-erro-texto' : 'text-texto-suave'}`}
          >
            {passou
              ? 'Passa de 100%.'
              : soma < 1e6
                ? `${((1e6 - soma) / 1e4).toLocaleString('pt-BR')}% fica sem centro.`
                : '100% distribuído.'}
          </p>
        </div>
      </form>
    </Modal>
  )
}
