import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { aprovarVersao, listarVersoes } from '../../services/recursos'
import type { Orcamento } from '../../types'
import { formatarCodigo, formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { Botao, Carregando, Etiqueta, Modal, Selecao } from '../ui'
import { formatarQuantidade } from '../../utils/quantidade'

interface Lado {
  total: number
  itens: { produtoId: number; nome: string; quantidade: number; preco: number; desconto: number }[]
}

/** Compara uma versão anterior com a que vale e marca a que o cliente aprovou. */
export function VersoesModal({
  orcamento,
  nomeForma,
  aoFechar,
  aoAprovar,
}: {
  orcamento: Orcamento
  nomeForma: (codigo: string) => string
  aoFechar: () => void
  aoAprovar: () => void
}) {
  const consultar = useCallback(() => listarVersoes(orcamento.id), [orcamento.id])
  const { dados } = useConsulta(consultar)
  const [escolhida, setEscolhida] = useState<number>()
  const [salvando, setSalvando] = useState(false)
  const anterior = dados?.find((v) => v.numero === escolhida) ?? dados?.[0]
  const convertido = orcamento.status === 'FECHADO'

  async function aprovar(numero: number) {
    setSalvando(true)
    try {
      await aprovarVersao(orcamento.id, numero)
      toast.success(`Versão ${numero} aprovada.`)
      aoAprovar()
    } catch {
      setSalvando(false)
    }
  }

  const atual: Lado = {
    total: orcamento.total,
    itens: orcamento.itens.map((i) => ({
      produtoId: i.produto.id,
      nome: i.produto.nome,
      quantidade: i.quantidade,
      preco: i.precoUnitario,
      desconto: i.descontoUnitario,
    })),
  }
  const antiga: Lado | undefined = anterior && {
    total: anterior.valorTotal,
    itens: anterior.itens.map((i) => ({ ...i, preco: i.precoUnitario, desconto: i.descontoUnitario })),
  }
  const produtos = [...new Map([...(antiga?.itens ?? []), ...atual.itens].map((i) => [i.produtoId, i.nome]))]
  const escrever = (lado: Lado, id: number) => {
    const item = lado.itens.find((i) => i.produtoId === id)
    return item ? `${formatarQuantidade(item.quantidade)} x ${formatarMoeda(item.preco - item.desconto)}` : '—'
  }

  return (
    <Modal aberto titulo={`Versões do orçamento ${formatarCodigo(orcamento.id)}`} aoFechar={aoFechar} largura="grande">
      {!dados ? (
        <Carregando />
      ) : (
        <div className="flex flex-col gap-4">
          <p className="flex flex-wrap items-center gap-2">
            Vale a versão {orcamento.versao}.
            {orcamento.versaoAprovada === orcamento.versao ? (
              <Etiqueta tom="sucesso">Aprovada pelo cliente</Etiqueta>
            ) : (
              !convertido && (
                <Botao carregando={salvando} onClick={() => void aprovar(orcamento.versao)}>
                  O cliente aprovou esta versão
                </Botao>
              )
            )}
          </p>
          {!anterior || !antiga ? (
            <p className="text-texto-suave">
              Ainda não há versão anterior. Cada mudança no orçamento guarda como ele era.
            </p>
          ) : (
            <>
              <Selecao
                rotulo="Comparar com"
                opcoes={dados.map((v) => ({
                  valor: String(v.numero),
                  texto: `Versão ${v.numero}, trocada em ${formatarDataHora(v.substituidaEm)}`,
                }))}
                value={String(anterior.numero)}
                onChange={(e) => setEscolhida(Number(e.target.value))}
              />
              <table className="w-full text-sm">
                <caption className="sr-only">Comparação entre as versões</caption>
                <thead className="text-left text-texto-suave">
                  <tr>
                    <th className="py-1">Item</th>
                    <th className="text-right">Versão {anterior.numero}</th>
                    <th className="text-right">Versão {orcamento.versao}</th>
                  </tr>
                </thead>
                <tbody className="tabular-nums">
                  {produtos.map(([id, nome]) => (
                    <tr
                      key={id}
                      className={`border-t border-borda ${escrever(antiga, id) !== escrever(atual, id) ? 'bg-realce font-semibold' : ''}`}
                    >
                      <td className="py-1">{nome}</td>
                      <td className="text-right">{escrever(antiga, id)}</td>
                      <td className="text-right">{escrever(atual, id)}</td>
                    </tr>
                  ))}
                  <tr className="border-t border-borda">
                    <td className="py-1">Pagamento</td>
                    <td className="text-right">{`${nomeForma(anterior.formaPagamento)} ${anterior.parcelas}x`}</td>
                    <td className="text-right">{`${nomeForma(orcamento.formaPagamento ?? '')} ${orcamento.parcelas}x`}</td>
                  </tr>
                  <tr className="border-t border-borda">
                    <td className="py-1">Validade em dias</td>
                    <td className="text-right">{anterior.validadeDias}</td>
                    <td className="text-right">{orcamento.validadeDias}</td>
                  </tr>
                  <tr className="border-t border-borda text-base font-bold">
                    <td className="py-1">Total</td>
                    <td className="text-right">{formatarMoeda(antiga.total)}</td>
                    <td className="text-right">{formatarMoeda(atual.total)}</td>
                  </tr>
                </tbody>
              </table>
              {!convertido && (
                <Botao
                  variante="secundario"
                  className="self-start"
                  carregando={salvando}
                  onClick={() => void aprovar(anterior.numero)}
                >
                  O cliente aprovou a versão {anterior.numero}: voltar a ela
                </Botao>
              )}
            </>
          )}
        </div>
      )}
    </Modal>
  )
}
