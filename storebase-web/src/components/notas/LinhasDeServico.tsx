import { Plus, Trash2 } from 'lucide-react'
import { useConsulta } from '../../hooks/useConsulta'
import { listarServicos } from '../../services/nfse'
import type { ItemServico } from '../../types'
import { formatarMoeda } from '../../utils/formatadores'
import { linhaDe, type LinhaServico } from '../../utils/linhaServico'
import { Botao, BotaoIcone, Campo, Selecao } from '../ui'

/** Os serviços de uma ordem ou de uma NFS-e: da tabela ou digitados. */
export function LinhasDeServico({
  linhas,
  aoMudar,
  erro,
}: {
  linhas: LinhaServico[]
  aoMudar: (linhas: LinhaServico[]) => void
  erro?: string
}) {
  const { dados: tabela } = useConsulta(listarServicos)
  const mudar = (chave: string, mudanca: Partial<LinhaServico>) =>
    aoMudar(linhas.map((l) => (l.chave === chave ? { ...l, ...mudanca } : l)))

  function adicionar(id: string) {
    const s = tabela?.find((outro) => String(outro.id) === id)
    if (s)
      aoMudar([
        ...linhas,
        linhaDe({
          servicoId: s.id,
          descricao: s.nome,
          quantidade: 1,
          precoUnitario: s.preco,
          codigo: s.codigo,
          aliquotaIss: s.aliquotaIss,
        }),
      ])
  }

  return (
    <fieldset className="flex flex-col gap-2">
      <legend className="mb-1 font-semibold">Serviços (mão de obra)</legend>
      <div className="flex flex-wrap items-end gap-2">
        <div className="min-w-60 flex-1">
          <Selecao
            rotulo="Adicionar da tabela"
            textoVazio="Escolha um serviço"
            opcoes={(tabela ?? []).map((s) => ({ valor: String(s.id), texto: `${s.nome} · ${formatarMoeda(s.preco)}` }))}
            value=""
            onChange={(e) => adicionar(e.target.value)}
          />
        </div>
        <Botao
          variante="secundario"
          onClick={() =>
            aoMudar([
              ...linhas,
              linhaDe({ servicoId: null, descricao: '', quantidade: 1, precoUnitario: 0, codigo: null, aliquotaIss: null }),
            ])
          }
        >
          <Plus aria-hidden className="size-4" /> Digitar serviço
        </Botao>
      </div>
      {linhas.map((l, i) => (
        <div key={l.chave} className="flex flex-wrap items-end gap-2 rounded-md border border-borda px-3 py-2">
          <div className="min-w-48 flex-1">
            <Campo
              rotulo={`Serviço ${i + 1}`}
              maxLength={200}
              value={l.descricao}
              onChange={(e) => mudar(l.chave, { descricao: e.target.value })}
            />
          </div>
          <div className="w-20">
            <Campo rotulo="Qtd." type="number" min={1} step={1} value={l.quantidade} onChange={(e) => mudar(l.chave, { quantidade: e.target.value })} />
          </div>
          <div className="w-28">
            <Campo rotulo="Preço (R$)" type="number" min={0} step="0.01" value={l.precoUnitario} onChange={(e) => mudar(l.chave, { precoUnitario: e.target.value })} />
          </div>
          <div className="w-24">
            <Campo rotulo="LC 116" maxLength={6} placeholder="14.01" value={l.codigo} onChange={(e) => mudar(l.chave, { codigo: e.target.value })} />
          </div>
          <div className="w-20">
            <Campo rotulo="ISS %" type="number" min={0} max={5} step="0.01" value={l.aliquotaIss} onChange={(e) => mudar(l.chave, { aliquotaIss: e.target.value })} />
          </div>
          <BotaoIcone icone={Trash2} dica="Remover" alvo={l.descricao || `serviço ${i + 1}`} onClick={() => aoMudar(linhas.filter((o) => o.chave !== l.chave))} />
        </div>
      ))}
      {erro && (
        <p role="alert" className="text-sm font-medium text-erro-texto">
          {erro}
        </p>
      )}
    </fieldset>
  )
}
