import { Plus, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { concluirLembrete, criarLembrete, fichaDoItem, removerLembrete } from '../../services/itens'
import { formatarCodigo, formatarData, formatarDataHora } from '../../utils/formatadores'
import { garantiaVale, SITUACOES_ORDEM } from '../../utils/ordem'
import { Botao, BotaoIcone, Campo, CaixaMarcar, Etiqueta, Modal } from '../ui'

/** O item com tudo o que já se fez nele. */
export function FichaDoItem({ id, aoFechar }: { id: number; aoFechar: () => void }) {
  const consultar = useCallback(() => fichaDoItem(id), [id])
  const { dados, recarregar } = useConsulta(consultar)
  const { pode } = useAcesso()
  const [data, setData] = useState('')
  const [texto, setTexto] = useState('')

  async function fazer(acao: Promise<void>) {
    try {
      await acao
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  async function lembrar(evento: FormEvent) {
    evento.preventDefault()
    if (!data || !texto.trim()) {
      toast.error('Informe a data e o que lembrar.')
      return
    }
    await fazer(criarLembrete(id, data, texto))
    setTexto('')
  }

  const item = dados?.item
  const detalhes: [string, string | null][] = item
    ? [
        ['Cliente', item.cliente],
        ['Tipo', item.tipo],
        [item.identificacaoRotulo, item.identificacao],
        ...item.campos.map((c): [string, string] => [c.nome, c.valor]),
        ['Observações', item.observacoes],
      ]
    : []

  return (
    <Modal aberto largura="grande" titulo={item?.descricao ?? 'Item do cliente'} aoFechar={aoFechar}>
      {dados && (
        <div className="flex flex-col gap-4 text-sm">
          <dl className="grid gap-x-4 gap-y-2 sm:grid-cols-2">
            {detalhes
              .filter(([, valor]) => valor)
              .map(([nome, valor]) => (
                <div key={nome}>
                  <dt className="text-texto-suave">{nome}</dt>
                  <dd className="whitespace-pre-line">{valor}</dd>
                </div>
              ))}
          </dl>

          <section aria-label="Atendimentos" className="border-t border-borda pt-3">
            <h3 className="mb-2 font-semibold">Atendimentos</h3>
            {!dados.atendimentos.length && <p className="text-texto-suave">Nenhuma ordem de serviço ainda.</p>}
            <ul className="flex flex-col gap-2">
              {dados.atendimentos.map((a) => (
                <li key={a.ordemId} className="rounded-md border border-borda px-3 py-2">
                  <p className="flex flex-wrap items-center gap-2">
                    {pode('/ordens-servico') ? (
                      <a className="font-medium text-destaque underline" href={`/ordens-servico?abrir=${a.ordemId}`}>
                        Ordem {formatarCodigo(a.ordemId)}
                      </a>
                    ) : (
                      <span className="font-medium">Ordem {formatarCodigo(a.ordemId)}</span>
                    )}
                    <Etiqueta tom={SITUACOES_ORDEM[a.status].tom}>{SITUACOES_ORDEM[a.status].texto}</Etiqueta>
                    {garantiaVale(a.garantiaAte) && (
                      <Etiqueta tom="aviso">Na garantia até {formatarData(a.garantiaAte!)}</Etiqueta>
                    )}
                    <span className="text-texto-suave">{formatarData(a.abertaEm.slice(0, 10))}</span>
                  </p>
                  <p>{a.servico || a.defeito}</p>
                </li>
              ))}
            </ul>
          </section>

          <section aria-label="Lembretes" className="border-t border-borda pt-3">
            <h3 className="mb-2 font-semibold">Lembretes</h3>
            <ul className="mb-2 flex flex-col gap-1">
              {dados.lembretes.map((l) => (
                <li key={l.id} className="flex items-center justify-between gap-2">
                  <CaixaMarcar
                    rotulo={`${formatarData(l.data)}: ${l.texto}${
                      l.feitoEm ? ` (feito por ${l.feitoPor} em ${formatarDataHora(l.feitoEm)})` : ''
                    }`}
                    checked={!!l.feitoEm}
                    onChange={(e) => void fazer(concluirLembrete(id, l.id, e.target.checked))}
                  />
                  <BotaoIcone
                    icone={Trash2}
                    dica="Excluir lembrete"
                    alvo={l.texto}
                    onClick={() => void fazer(removerLembrete(id, l.id))}
                  />
                </li>
              ))}
            </ul>
            <form onSubmit={lembrar} noValidate className="flex flex-wrap items-end gap-2">
              <Campo rotulo="Data" type="date" value={data} onChange={(e) => setData(e.target.value)} />
              <div className="min-w-48 flex-1">
                <Campo
                  rotulo="Lembrar de"
                  maxLength={200}
                  placeholder="Revisão, troca de óleo..."
                  value={texto}
                  onChange={(e) => setTexto(e.target.value)}
                />
              </div>
              <Botao type="submit" variante="secundario">
                <Plus aria-hidden className="size-4" /> Lembrete
              </Botao>
            </form>
          </section>
        </div>
      )}
    </Modal>
  )
}
