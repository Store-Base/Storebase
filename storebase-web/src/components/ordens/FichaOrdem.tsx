import { Check, FileText, X } from 'lucide-react'
import { type ReactNode, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarConfiguracaoNfse, emitirNfseDaOrdem, nfseDaOrdem } from '../../services/nfse'
import { historicoDaOrdem, responderOrdem } from '../../services/ordens'
import type { OrdemServico } from '../../types'
import { formatarCodigo, formatarData, formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { PRIORIDADES, SITUACOES_ORDEM } from '../../utils/ordem'
import { NfseEmitida } from '../notas/NfseEmitida'
import { NotasDaVenda } from '../notas/NotasDaVenda'
import { Botao, Campo, Etiqueta, Modal } from '../ui'
import { VistoriasDaOrdem } from './Vistorias'
import { CompromissosDaOrdem, ConferenciaDaOrdem, PecasEmFalta, TempoDaOrdem } from './SecoesDaOrdem'
import { formatarQuantidade } from '../../utils/quantidade'

/** Tudo da ordem em um lugar: o que entrou, o que se fez, a resposta do cliente e as duas notas. */
export function FichaOrdem({
  ordem,
  aoFechar,
  aoMudar,
}: {
  ordem: OrdemServico
  aoFechar: () => void
  aoMudar: () => void
}) {
  const { detalhes } = ordem
  const encerrada = ordem.status === 'ENTREGUE' || ordem.status === 'CANCELADA'
  const situacao = SITUACOES_ORDEM[ordem.status]
  const dados: [string, ReactNode][] = [
    ['Cliente', ordem.cliente],
    ['Equipamento', ordem.equipamento],
    ['Marca e modelo', detalhes.marcaModelo],
    ['Número de série', detalhes.numeroSerie],
    ['Acessórios', detalhes.acessorios],
    ['Prioridade', PRIORIDADES[detalhes.prioridade]],
    ['Defeito ou pedido', ordem.defeito],
    ['Laudo', detalhes.laudo],
    ['Serviço executado', ordem.servico],
    ['Responsável', ordem.tecnico],
    ['Previsão', ordem.previsao && formatarData(ordem.previsao)],
    ['Garantia', detalhes.garantiaDias && `${detalhes.garantiaDias} dias`],
    ['Observações', ordem.observacoes],
  ]
  const linhas = [
    ...ordem.servicos.map((s) => ({ ...s, nome: s.descricao, tipo: 'Serviço' })),
    ...ordem.itens.map((p) => ({ ...p, tipo: 'Peça' })),
  ]

  return (
    <Modal aberto largura="grande" titulo={`Ordem de serviço ${formatarCodigo(ordem.id)}`} aoFechar={aoFechar}>
      <div className="flex flex-col gap-4">
        <div>
          <Etiqueta tom={situacao.tom}>{situacao.texto}</Etiqueta>
        </div>
        <dl className="grid gap-x-4 gap-y-2 text-sm sm:grid-cols-2">
          {dados
            .filter(([, valor]) => valor)
            .map(([nome, valor]) => (
              <div key={nome}>
                <dt className="text-texto-suave">{nome}</dt>
                <dd className="whitespace-pre-line">{valor}</dd>
              </div>
            ))}
        </dl>
        {linhas.length > 0 && (
          <ul className="flex flex-col gap-1 border-t border-borda pt-3 text-sm">
            {linhas.map((l, i) => (
              <li key={i} className="flex justify-between gap-4">
                <span>
                  {l.tipo}: {l.nome} ({formatarQuantidade(l.quantidade)} x {formatarMoeda(l.precoUnitario)})
                </span>
                <span className="tabular-nums">{formatarMoeda(l.subtotal)}</span>
              </li>
            ))}
          </ul>
        )}
        <p className="text-right text-sm">
          Mão de obra {formatarMoeda(ordem.valorServico)} · Peças {formatarMoeda(ordem.totalPecas)} ·{' '}
          <strong>Total {formatarMoeda(ordem.total)}</strong>
        </p>
        <VistoriasDaOrdem ordem={ordem} encerrada={encerrada} />
        <ConferenciaDaOrdem ordem={ordem} encerrada={encerrada} aoMudar={aoMudar} />
        <PecasEmFalta ordem={ordem} encerrada={encerrada} aoMudar={aoMudar} />
        <TempoDaOrdem ordem={ordem} encerrada={encerrada} aoMudar={aoMudar} />
        <CompromissosDaOrdem ordem={ordem} encerrada={encerrada} aoMudar={aoMudar} />
        <Aprovacao ordem={ordem} encerrada={encerrada} aoMudar={aoMudar} />
        {ordem.status === 'ENTREGUE' && <Notas ordem={ordem} />}
        <Historico ordem={ordem} />
      </div>
    </Modal>
  )
}

function Aprovacao({ ordem, encerrada, aoMudar }: { ordem: OrdemServico; encerrada: boolean; aoMudar: () => void }) {
  const { aprovacao, aprovacaoPor, aprovacaoEm } = ordem.detalhes
  const [por, setPor] = useState(ordem.cliente)

  async function responder(aprovado: boolean) {
    try {
      await responderOrdem(ordem.id, aprovado, por)
      toast.success(aprovado ? 'Orçamento aprovado.' : 'Orçamento recusado.')
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <section aria-label="Aprovação do orçamento" className="flex flex-col gap-2 border-t border-borda pt-3 text-sm">
      <h3 className="font-semibold">Aprovação do orçamento</h3>
      <p>
        {aprovacao === 'PENDENTE'
          ? 'Sem resposta do cliente.'
          : `${aprovacao === 'APROVADO' ? 'Aprovado' : 'Recusado'} por ${aprovacaoPor}, em ${formatarDataHora(aprovacaoEm!)}.`}
      </p>
      {!encerrada && (
        <div className="flex flex-wrap items-end gap-2">
          <div className="min-w-48 flex-1">
            <Campo rotulo="Quem respondeu" maxLength={120} value={por} onChange={(e) => setPor(e.target.value)} />
          </div>
          <Botao variante="secundario" disabled={!por.trim()} onClick={() => void responder(true)}>
            <Check aria-hidden className="size-4" /> Aprovou
          </Botao>
          <Botao variante="secundario" disabled={!por.trim()} onClick={() => void responder(false)}>
            <X aria-hidden className="size-4" /> Recusou
          </Botao>
        </div>
      )}
    </section>
  )
}

/** A NF-e (ou o cupom) das peças, pela venda que a entrega gerou, e a NFS-e da mão de obra. */
function Notas({ ordem }: { ordem: OrdemServico }) {
  const { pode } = useAcesso()
  const [versao, setVersao] = useState(0)
  const [emitindo, setEmitindo] = useState(false)
  const consultar = useCallback(
    () =>
      Promise.all([nfseDaOrdem(ordem.id), buscarConfiguracaoNfse()]).then(([notas, config]) => ({
        notas,
        ativa: config.ativa,
        versao,
      })),
    [ordem.id, versao],
  )
  const { ultimosDados } = useConsulta(consultar)
  const mudou = () => setVersao((v) => v + 1)
  const temValida = ultimosDados?.notas.some((n) => !n.canceladaEm)

  async function emitir() {
    setEmitindo(true)
    try {
      await emitirNfseDaOrdem(ordem.id)
      toast.success('NFS-e emitida em simulação.')
      mudou()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setEmitindo(false)
    }
  }

  return (
    <>
      {ordem.valorServico > 0 && (
        <section aria-label="NFS-e" className="flex flex-col gap-2 border-t border-borda pt-3">
          <h3 className="font-semibold">NFS-e do serviço, simulada</h3>
          {ultimosDados?.notas.map((nota) => <NfseEmitida key={nota.id} nota={nota} aoMudar={mudou} />)}
          {!temValida &&
            (ultimosDados?.ativa ? (
              <div>
                <Botao variante="secundario" carregando={emitindo} onClick={() => void emitir()}>
                  <FileText aria-hidden className="size-4" /> Emitir NFS-e
                </Botao>
              </div>
            ) : (
              <p className="text-sm text-texto-suave">A NFS-e está desligada em Configurações.</p>
            ))}
        </section>
      )}
      {ordem.pedidoId && (pode('/vendas') || pode('/notas')) && (
        <section aria-label="Notas das peças" className="flex flex-col gap-2 border-t border-borda pt-3">
          <h3 className="font-semibold">Nota das peças, pedido de venda {formatarCodigo(ordem.pedidoId)}</h3>
          <NotasDaVenda vendaId={ordem.pedidoId} cancelada={false} semCliente={false} />
        </section>
      )}
    </>
  )
}

function Historico({ ordem }: { ordem: OrdemServico }) {
  const consultar = useCallback(
    // O objeto muda quando a lista recarrega, e o histórico vem junto.
    () => historicoDaOrdem(ordem.id),
    [ordem],
  )
  const { ultimosDados } = useConsulta(consultar)
  if (!ultimosDados?.length) return null
  return (
    <section aria-label="Histórico" className="border-t border-borda pt-3 text-sm">
      <h3 className="mb-1 font-semibold">Histórico</h3>
      <ul className="flex flex-col gap-1">
        {ultimosDados.map((h, i) => (
          <li key={i}>
            <span className="text-texto-suave">
              {formatarDataHora(h.data)}, {h.quem}:
            </span>{' '}
            {h.texto}
          </li>
        ))}
      </ul>
    </section>
  )
}
