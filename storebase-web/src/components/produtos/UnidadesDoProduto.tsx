import { Plus, Trash2 } from 'lucide-react'
import { useConsulta } from '../../hooks/useConsulta'
import { listarFornecedores } from '../../services/fornecedores'
import { Botao, BotaoIcone, Campo, Selecao } from '../ui'

export interface LinhaConversao {
  unidade: string
  fator: string
  fornecedorId: string
}

/** Aba do cadastro: quanto cada unidade de compra vale no estoque. */
export function UnidadesDoProduto({
  linhas,
  aoMudar,
}: {
  linhas: LinhaConversao[]
  aoMudar: (linhas: LinhaConversao[]) => void
}) {
  const { dados: fornecedores } = useConsulta(listarFornecedores)
  return (
    <div className="flex flex-col gap-3">
      <p className="text-sm text-texto-suave">
        O estoque conta em unidades inteiras. Aqui vai quantas delas vêm em cada unidade de compra, como 1 CX = 12. A
        linha de um fornecedor vale no lugar da geral. Para comprar em quilo e vender em grama, a unidade do estoque é a
        grama.
      </p>
      {linhas.map((linha, i) => {
        const mudar = (parte: Partial<LinhaConversao>) => aoMudar(linhas.with(i, { ...linha, ...parte }))
        return (
          <div key={i} className="flex flex-wrap items-end gap-3 rounded-md border border-borda p-3">
            <div className="w-28">
              <Campo rotulo="Unidade" maxLength={6} placeholder="CX" value={linha.unidade} onChange={(e) => mudar({ unidade: e.target.value.toUpperCase() })} />
            </div>
            <div className="w-32">
              <Campo rotulo="Vale quantas" type="number" min={0} step="0.0001" value={linha.fator} onChange={(e) => mudar({ fator: e.target.value })} />
            </div>
            <div className="min-w-40 flex-1">
              <Selecao
                rotulo="Fornecedor"
                textoVazio="Qualquer um"
                opcoes={(fornecedores ?? []).map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
                value={linha.fornecedorId}
                onChange={(e) => mudar({ fornecedorId: e.target.value })}
              />
            </div>
            <BotaoIcone icone={Trash2} dica="Remover" alvo={linha.unidade || 'linha'} onClick={() => aoMudar(linhas.toSpliced(i, 1))} />
          </div>
        )
      })}
      <Botao variante="secundario" className="self-start" onClick={() => aoMudar([...linhas, { unidade: '', fator: '', fornecedorId: '' }])}>
        <Plus aria-hidden className="size-4" /> Adicionar unidade
      </Botao>
    </div>
  )
}
