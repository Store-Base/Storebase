import { ArrowDown, ArrowUp, Plus, Trash2, X } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { salvarFormulas } from '../../services/plano'
import type { ContaPlano, FormulaDre, TermoDre } from '../../types/plano'
import { emArvore, nomeConta } from '../../utils/plano'
import { Botao, BotaoIcone, Campo, Selecao } from '../ui'

/** "c5" é a conta 5; "l0", a primeira linha. */
const chave = (termo: TermoDre) =>
  termo.contaId !== null ? `c${termo.contaId}` : termo.linha !== null ? `l${termo.linha}` : ''

const lerChave = (valor: string) => ({
  contaId: valor.startsWith('c') ? Number(valor.slice(1)) : null,
  linha: valor.startsWith('l') ? Number(valor.slice(1)) : null,
})

/** Troca duas linhas de lugar, acertando quem aponta para elas. Nulo se alguma passaria a usar uma de baixo. */
function trocar(formulas: FormulaDre[], a: number, b: number): FormulaDre[] | null {
  const nova = [...formulas]
  ;[nova[a], nova[b]] = [nova[b], nova[a]]
  const ajustada = nova.map((formula) => ({
    ...formula,
    termos: formula.termos.map((termo) => ({
      ...termo,
      linha: termo.linha === a ? b : termo.linha === b ? a : termo.linha,
    })),
  }))
  return ajustada.every((formula, i) =>
    formula.termos.every(({ linha }) => linha === null || linha < i),
  )
    ? ajustada
    : null
}

/** As linhas calculadas do DRE: cada uma soma e subtrai grupos, tipos ou linhas de cima. */
export function FormulasDre({ contas, inicial }: { contas: ContaPlano[]; inicial: FormulaDre[] }) {
  const [formulas, setFormulas] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const opcoes = emArvore(contas).map(({ conta, nivel }) => ({
    valor: `c${conta.id}`,
    texto: `${'   '.repeat(nivel)}${nomeConta(conta)}`,
  }))

  const mudar = (posicao: number, formula: FormulaDre) =>
    setFormulas(formulas.map((outra, i) => (i === posicao ? formula : outra)))

  function mover(a: number, b: number) {
    const nova = trocar(formulas, a, b)
    if (nova) setFormulas(nova)
    else toast.error('Uma linha só pode usar linhas que estão acima dela.')
  }

  function remover(posicao: number) {
    if (formulas.some(({ termos }) => termos.some(({ linha }) => linha === posicao))) {
      toast.error('Outra linha usa esta. Tire a parcela de lá antes.')
      return
    }
    setFormulas(
      formulas
        .filter((_, i) => i !== posicao)
        .map((formula) => ({
          ...formula,
          termos: formula.termos.map((termo) => ({
            ...termo,
            linha: termo.linha !== null && termo.linha > posicao ? termo.linha - 1 : termo.linha,
          })),
        })),
    )
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (formulas.some(({ nome, termos }) => !nome.trim() || termos.some((t) => !chave(t)))) {
      toast.error('Dê nome a cada linha e escolha todas as parcelas.')
      return
    }
    setSalvando(true)
    try {
      await salvarFormulas(formulas)
      toast.success('Linhas do DRE gravadas.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <form onSubmit={enviar} className="flex flex-col gap-4">
      {formulas.map((formula, posicao) => (
        <fieldset key={posicao} className="flex flex-col gap-3 rounded-md border border-borda p-3">
          <legend className="sr-only">Linha {posicao + 1}</legend>
          <div className="flex flex-wrap items-end gap-2">
            <div className="min-w-60 flex-1">
              <Campo
                rotulo={`Nome da linha ${posicao + 1}`}
                maxLength={80}
                value={formula.nome}
                onChange={(evento) => mudar(posicao, { ...formula, nome: evento.target.value })}
              />
            </div>
            <BotaoIcone
              icone={ArrowUp}
              dica="Subir"
              alvo={formula.nome}
              disabled={posicao === 0}
              onClick={() => mover(posicao - 1, posicao)}
            />
            <BotaoIcone
              icone={ArrowDown}
              dica="Descer"
              alvo={formula.nome}
              disabled={posicao === formulas.length - 1}
              onClick={() => mover(posicao, posicao + 1)}
            />
            <BotaoIcone
              icone={Trash2}
              dica="Excluir linha"
              alvo={formula.nome}
              onClick={() => remover(posicao)}
            />
          </div>
          {formula.termos.map((termo, i) => {
            const mudarTermo = (parte: Partial<TermoDre>) =>
              mudar(posicao, {
                ...formula,
                termos: formula.termos.map((outro, j) => (j === i ? { ...outro, ...parte } : outro)),
              })
            return (
              <div key={i} className="flex flex-wrap items-end gap-2">
                <Selecao
                  rotulo="Operação"
                  opcoes={[
                    { valor: '1', texto: 'Soma (+)' },
                    { valor: '-1', texto: 'Subtrai (−)' },
                  ]}
                  value={String(termo.sinal)}
                  onChange={(evento) => mudarTermo({ sinal: evento.target.value === '-1' ? -1 : 1 })}
                />
                <div className="min-w-60 flex-1">
                  <Selecao
                    rotulo="O quê"
                    textoVazio="Escolha"
                    opcoes={[
                      ...formulas
                        .slice(0, posicao)
                        .map(({ nome }, j) => ({ valor: `l${j}`, texto: `Linha: ${nome}` })),
                      ...opcoes,
                    ]}
                    value={chave(termo)}
                    onChange={(evento) => mudarTermo(lerChave(evento.target.value))}
                  />
                </div>
                <BotaoIcone
                  icone={X}
                  dica="Tirar parcela"
                  alvo={`${formula.nome}, parcela ${i + 1}`}
                  disabled={formula.termos.length === 1}
                  onClick={() =>
                    mudar(posicao, { ...formula, termos: formula.termos.filter((_, j) => j !== i) })
                  }
                />
              </div>
            )
          })}
          <div>
            <Botao
              variante="discreto"
              onClick={() =>
                mudar(posicao, {
                  ...formula,
                  termos: [...formula.termos, { sinal: -1, contaId: null, linha: null }],
                })
              }
            >
              <Plus aria-hidden className="size-4" /> Parcela
            </Botao>
          </div>
        </fieldset>
      ))}
      <div className="flex flex-wrap gap-2">
        <Botao
          variante="secundario"
          onClick={() =>
            setFormulas([
              ...formulas,
              { nome: '', termos: [{ sinal: 1, contaId: null, linha: null }] },
            ])
          }
        >
          <Plus aria-hidden className="size-4" /> Nova linha
        </Botao>
        <Botao type="submit" carregando={salvando}>
          Salvar linhas
        </Botao>
      </div>
    </form>
  )
}
