import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarRetirada, estornarRetirada, marcarRetirada, registrarRetirada } from '../../services/recursos'
import { formatarCodigo, formatarDataHora } from '../../utils/formatadores'
import { Botao, Campo, Carregando, Modal } from '../ui'
import { formatarQuantidade, lerQuantidade } from '../../utils/quantidade'

/** O que o cliente já levou de um pedido e o que continua guardado na loja. */
export function RetiradaModal({ vendaId, aoFechar }: { vendaId: number; aoFechar: () => void }) {
  const consultar = useCallback(() => buscarRetirada(vendaId), [vendaId])
  const { dados, recarregar } = useConsulta(consultar)
  const [levando, setLevando] = useState<Record<number, string>>({})
  const [retiradoPor, setRetiradoPor] = useState('')
  const [observacao, setObservacao] = useState('')
  const [salvando, setSalvando] = useState(false)

  async function executar(acao: () => Promise<unknown>, aviso: string) {
    setSalvando(true)
    try {
      await acao()
      toast.success(aviso)
      setLevando({})
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const itens = Object.entries(levando)
    .map(([produtoId, texto]) => ({ produtoId: Number(produtoId), quantidade: lerQuantidade(texto) || 0 }))
    .filter((i) => i.quantidade > 0)
  const pendente = dados?.itens.some((i) => i.pendente > 0) ?? false

  async function imprimir(numero: number) {
    const registro = dados!.retiradas.find((r) => r.id === numero)!
    const { comprovanteDeRetirada } = await import('../../utils/pdf/retirada')
    await comprovanteDeRetirada(dados!, registro)
  }

  return (
    <Modal aberto titulo={`Retiradas do pedido ${formatarCodigo(vendaId)}`} aoFechar={aoFechar} largura="grande">
      {!dados ? (
        <Carregando />
      ) : !dados.marcada ? (
        <div className="flex flex-col gap-3">
          <p>Este pedido não está marcado para retirada em partes.</p>
          <Botao className="self-start" carregando={salvando} onClick={() => void executar(() => marcarRetirada(vendaId, true), 'Marcado.')}>
            O cliente vai retirar aos poucos
          </Botao>
        </div>
      ) : (
        <div className="flex flex-col gap-4">
          <p className="text-sm text-texto-suave">
            O estoque já saiu na venda. O que falta retirar continua fisicamente na loja, e a contagem do
            inventário vai encontrá-lo.
          </p>
          <table className="w-full text-sm">
            <caption className="sr-only">Saldo por produto</caption>
            <thead className="text-left text-texto-suave">
              <tr>
                <th className="py-1">Produto</th>
                <th className="text-right">Comprado</th>
                <th className="text-right">Levado</th>
                <th className="text-right">Devolvido</th>
                <th className="text-right">Falta</th>
                <th className="text-right">Levando agora</th>
              </tr>
            </thead>
            <tbody>
              {dados.itens.map((item) => (
                <tr key={item.produtoId} className="border-t border-borda">
                  <td className="py-2">{item.nome}</td>
                  <td className="text-right tabular-nums">{formatarQuantidade(item.vendida)}</td>
                  <td className="text-right tabular-nums">{formatarQuantidade(item.retirada)}</td>
                  <td className="text-right tabular-nums">{item.devolvida}</td>
                  <td className="text-right font-semibold tabular-nums">{formatarQuantidade(item.pendente)}</td>
                  <td className="text-right">
                    <input
                      type="text" inputMode="decimal"
                      disabled={item.pendente === 0}
                      aria-label={`Levando agora: ${item.nome}`}
                      className="w-20 rounded-md border border-borda-campo bg-superficie px-2 py-1 text-right"
                      value={levando[item.produtoId] ?? ''}
                      onChange={(e) => setLevando({ ...levando, [item.produtoId]: e.target.value })}
                    />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          {pendente && (
            <div className="grid items-end gap-3 sm:grid-cols-[1fr_1fr_auto]">
              <Campo rotulo="Quem está retirando" maxLength={120} value={retiradoPor} onChange={(e) => setRetiradoPor(e.target.value)} />
              <Campo rotulo="Observação" maxLength={255} value={observacao} onChange={(e) => setObservacao(e.target.value)} />
              <Botao
                carregando={salvando}
                disabled={itens.length === 0}
                onClick={() =>
                  void executar(() => registrarRetirada(vendaId, { retiradoPor, observacao, itens }), 'Retirada registrada.')
                }
              >
                Registrar retirada
              </Botao>
            </div>
          )}
          {dados.retiradas.length === 0 ? (
            <Botao variante="discreto" className="self-start" onClick={() => void executar(() => marcarRetirada(vendaId, false), 'Desmarcado.')}>
              Não é mais retirada em partes
            </Botao>
          ) : (
            <ul className="divide-y divide-borda border-t border-borda">
              {dados.retiradas.map((r) => (
                <li key={r.id} className="flex flex-wrap items-center gap-2 py-2 text-sm">
                  <div className={`min-w-0 flex-1 ${r.estornada ? 'line-through opacity-60' : ''}`}>
                    <p className="font-medium">
                      {formatarDataHora(r.data)} · {r.itens.map((i) => `${formatarQuantidade(i.quantidade)}x ${i.nome}`).join(', ')}
                    </p>
                    <p className="text-texto-suave">
                      Entregue por {r.funcionario}
                      {r.retiradoPor && ` a ${r.retiradoPor}`}
                      {r.observacao && ` · ${r.observacao}`}
                    </p>
                  </div>
                  {!r.estornada && (
                    <>
                      <Botao variante="secundario" onClick={() => void imprimir(r.id)}>
                        Comprovante
                      </Botao>
                      <Botao variante="discreto" onClick={() => void executar(() => estornarRetirada(r.id), 'Estornada.')}>
                        Estornar
                      </Botao>
                    </>
                  )}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </Modal>
  )
}
