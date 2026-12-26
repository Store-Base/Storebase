import { ArrowDown, ArrowUp, Download, Printer, X } from 'lucide-react'
import { lazy, Suspense, useCallback, useState } from 'react'
import { toast } from 'sonner'
import {
  Abas,
  BotaoIcone,
  Botao,
  CaixaMarcar,
  Carregando,
  Cartao,
  DatasPeriodo,
  Etiqueta,
  Selecao,
  Vazio,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { useFormasPagamento } from '../hooks/useFormasPagamento'
import { listarImpressos, marcarImpressos, type TipoImpressao } from '../services/impressoes'
import { buscarModeloDocumento } from '../services/modeloDocumento'
import { buscarNfce } from '../services/nfce'
import { danfeDaCentral, listarNotas } from '../services/notas'
import { listarOrdens } from '../services/ordens'
import { buscarTributosVenda, buscarVenda, listarVendas } from '../services/vendas'
import type { OrigemNota, Papel } from '../types'
import { dataIso } from '../utils/datas'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'
import { imprimirOuBaixar } from '../utils/imprimir'
import { textoPagamento } from '../utils/pagamento'
import { NOME_PAPEL } from '../utils/papel'
import { conteudoDaVenda } from '../utils/pdf/comprovante'
import { conteudoDaOrdem } from '../utils/pdf/documentos'
import type { Parte } from '../utils/pdf/lote'
import { EtiquetasEnvio } from './EtiquetasEnvio'

const EtiquetasDeProduto = lazy(() => import('./Etiquetas'))

interface Item {
  tipo: TipoImpressao
  id: number
  nome: string
  detalhe: string
  /** Só nas notas: de onde vem o DANFE. */
  origem?: OrigemNota
}

type Aba = 'pedidos' | 'ordens' | 'notas' | 'envio' | 'produtos'

const PAPEIS: Papel[] = ['A4', 'A5', 'BOBINA_80', 'BOBINA_58']
const chave = (item: Item) => `${item.tipo}-${item.id}`

/** O DANFE da NF-e só existe em A4, e o da NFC-e só em bobina: num PDF só, cada papel leva o que cabe nele. */
const cabe = (tipo: TipoImpressao, papel: Papel) =>
  tipo === 'NFE' ? papel === 'A4' : tipo === 'NFCE' ? papel.startsWith('BOBINA') : true

/**
 * Junta pedidos, ordens e notas num PDF só, na ordem escolhida. As etiquetas ficam em abas próprias, com o mesmo
 * conteúdo das telas delas, e saem em arquivo separado porque o papel é outro.
 */
export function ImpressaoEmLote() {
  const { pode } = useAcesso()
  const abas: { id: Aba; titulo: string }[] = [
    ...(pode('/vendas') ? [{ id: 'pedidos' as const, titulo: 'Pedidos de venda' }] : []),
    ...(pode('/ordens-servico') ? [{ id: 'ordens' as const, titulo: 'Ordens de serviço' }] : []),
    ...(pode('/notas') ? [{ id: 'notas' as const, titulo: 'Notas' }] : []),
    ...(pode('/vendas/etiquetas-envio') ? [{ id: 'envio' as const, titulo: 'Etiquetas de envio' }] : []),
    ...(pode('/etiquetas') ? [{ id: 'produtos' as const, titulo: 'Etiquetas de produto' }] : []),
  ]
  const [escolhida, setEscolhida] = useState<Aba>()
  const aba = escolhida ?? abas[0]?.id
  const [fila, setFila] = useState<Item[]>([])
  const [papel, setPapel] = useState<Papel>('A4')
  const [ocupado, setOcupado] = useState(false)
  /** Muda depois de imprimir, para as marcas voltarem do servidor. */
  const [versao, setVersao] = useState(0)
  const { nomeForma } = useFormasPagamento()

  const etiquetas = aba === 'envio' || aba === 'produtos'
  const foraDoPapel = fila.filter((item) => !cabe(item.tipo, papel))

  function alternar(item: Item, marcar: boolean) {
    setFila((antes) =>
      marcar ? [...antes, item] : antes.filter((outro) => chave(outro) !== chave(item)),
    )
  }

  function mover(indice: number, passo: number) {
    setFila((antes) => {
      const nova = [...antes]
      const [item] = nova.splice(indice, 1)
      nova.splice(indice + passo, 0, item)
      return nova
    })
  }

  async function montar(item: Item, situacao: Awaited<ReturnType<typeof buscarModeloDocumento>>): Promise<Parte> {
    if (item.tipo === 'PEDIDO') {
      const [venda, tributos] = await Promise.all([buscarVenda(item.id), buscarTributosVenda(item.id)])
      const pagamento = textoPagamento(venda, nomeForma)
      return { tipo: 'DOCUMENTO', conteudo: conteudoDaVenda(venda, tributos, pagamento, situacao.modelo.comprovante) }
    }
    if (item.tipo === 'ORDEM') {
      const ordem = (await listarOrdens()).find(({ id }) => id === item.id)
      if (!ordem) throw new Error('A ordem não foi encontrada.')
      return { tipo: 'DOCUMENTO', conteudo: conteudoDaOrdem(ordem, situacao.modelo.ordem) }
    }
    if (item.tipo === 'NFCE') {
      // A NFC-e é guardada pelo pedido de venda.
      const nota = await buscarNfce(item.id)
      if (!nota) throw new Error('A NFC-e não foi encontrada.')
      return { tipo: 'NFCE', nota }
    }
    return { tipo: 'NFE', danfe: await danfeDaCentral(item.origem!, item.id) }
  }

  async function gerar(imprimir: boolean) {
    setOcupado(true)
    let pronto = false
    await imprimirOuBaixar(
      async () => {
        const situacao = await buscarModeloDocumento()
        const partes: Parte[] = []
        // Um por vez, para a ordem ser a da fila e o servidor não receber tudo de uma vez.
        for (const item of fila) partes.push(await montar(item, situacao))
        const doc = (await import('../utils/pdf/lote')).gerarLote(partes, situacao, papel)
        pronto = true
        return doc
      },
      `impressao-em-lote-${dataIso(new Date())}`,
      imprimir,
    )
    if (pronto) {
      try {
        for (const tipo of new Set(fila.map((item) => item.tipo))) {
          await marcarImpressos(tipo, fila.filter((item) => item.tipo === tipo).map(({ id }) => id))
        }
        toast.success(`${fila.length} documento(s) no PDF.`)
        setFila([])
        setVersao((v) => v + 1)
      } catch {
        // O http.ts já mostrou o aviso.
      }
    }
    setOcupado(false)
  }

  if (!aba) return <Vazio titulo="Nenhum documento para imprimir com o seu acesso" />

  const lista = { fila, versao, alternar }
  return (
    <div className={etiquetas ? '' : 'grid items-start gap-4 lg:grid-cols-[minmax(0,3fr)_minmax(0,2fr)]'}>
      <Abas
        rotulo="O que imprimir"
        ativa={aba}
        aoMudar={setEscolhida}
        abas={abas.map(({ id, titulo }) => ({
          id,
          titulo,
          conteudo:
            id !== aba ? null : id === 'pedidos' ? (
              <Pedidos {...lista} />
            ) : id === 'ordens' ? (
              <Ordens {...lista} />
            ) : id === 'notas' ? (
              <NotasEmitidas {...lista} />
            ) : id === 'envio' ? (
              <EtiquetasEnvio />
            ) : (
              <Suspense fallback={<Carregando />}>
                <EtiquetasDeProduto />
              </Suspense>
            ),
        }))}
      />
      {!etiquetas && (
        <Cartao>
          <div className="flex flex-col gap-3">
            <h2 className="text-lg font-semibold">Na fila: {fila.length}</h2>
            <Selecao
              rotulo="Papel"
              dica="NF-e só sai em A4, e NFC-e só em bobina."
              opcoes={PAPEIS.map((valor) => ({ valor, texto: NOME_PAPEL[valor] }))}
              value={papel}
              onChange={(evento) => setPapel(evento.target.value as Papel)}
            />
            {fila.length === 0 ? (
              <p className="text-sm text-texto-suave">Marque os documentos ao lado. Saem na ordem em que entram aqui.</p>
            ) : (
              <ol className="max-h-96 divide-y divide-borda overflow-y-auto text-sm">
                {fila.map((item, i) => (
                  <li key={chave(item)} className="flex items-center gap-2 py-1">
                    <span className="w-6 shrink-0 tabular-nums text-texto-suave">{i + 1}</span>
                    <span className="flex-1">
                      {item.nome}
                      {!cabe(item.tipo, papel) && <span className="block text-erro-texto">Não cabe neste papel.</span>}
                    </span>
                    <BotaoIcone icone={ArrowUp} dica="Subir" alvo={item.nome} disabled={i === 0} onClick={() => mover(i, -1)} />
                    <BotaoIcone
                      icone={ArrowDown}
                      dica="Descer"
                      alvo={item.nome}
                      disabled={i === fila.length - 1}
                      onClick={() => mover(i, 1)}
                    />
                    <BotaoIcone icone={X} dica="Tirar da fila" alvo={item.nome} onClick={() => alternar(item, false)} />
                  </li>
                ))}
              </ol>
            )}
            <div className="flex flex-wrap gap-2">
              <Botao
                carregando={ocupado}
                disabled={fila.length === 0 || foraDoPapel.length > 0}
                onClick={() => void gerar(true)}
              >
                <Printer aria-hidden className="size-4" /> Imprimir
              </Botao>
              <Botao
                variante="secundario"
                disabled={ocupado || fila.length === 0 || foraDoPapel.length > 0}
                onClick={() => void gerar(false)}
              >
                <Download aria-hidden className="size-4" /> Baixar PDF
              </Botao>
            </div>
          </div>
        </Cartao>
      )}
    </div>
  )
}

interface PropsLista {
  fila: Item[]
  versao: number
  alternar: (item: Item, marcar: boolean) => void
}

function mesAtual() {
  const hoje = new Date()
  return { dataInicio: dataIso(new Date(hoje.getFullYear(), hoje.getMonth(), 1)), dataFim: dataIso(hoje) }
}

function Pedidos(props: PropsLista) {
  const [periodo, setPeriodo] = useState(mesAtual)
  const consultar = useCallback(
    () =>
      listarVendas(periodo).then(({ vendas }) =>
        vendas
          .filter((venda) => !venda.cancelada)
          .map((venda): Item => ({
            tipo: 'PEDIDO',
            id: venda.id,
            nome: `Pedido ${formatarCodigo(venda.id)}`,
            detalhe: `${venda.clienteNome}, ${formatarMoeda(venda.total)}`,
          })),
      ),
    [periodo],
  )
  return (
    <Escolha {...props} tipos={['PEDIDO']} consultar={consultar}>
      <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
    </Escolha>
  )
}

function Ordens(props: PropsLista) {
  const consultar = useCallback(
    () =>
      listarOrdens().then((ordens) =>
        ordens
          .filter((ordem) => ordem.status !== 'CANCELADA')
          .map((ordem): Item => ({
            tipo: 'ORDEM',
            id: ordem.id,
            nome: `Ordem ${formatarCodigo(ordem.id)}`,
            detalhe: `${ordem.cliente}, ${ordem.equipamento}`,
          })),
      ),
    [],
  )
  return <Escolha {...props} tipos={['ORDEM']} consultar={consultar} />
}

function NotasEmitidas(props: PropsLista) {
  const [periodo, setPeriodo] = useState(mesAtual)
  const consultar = useCallback(
    () =>
      listarNotas({ inicio: periodo.dataInicio, fim: periodo.dataFim, situacao: 'VALIDA' }).then((notas) =>
        notas.flatMap((nota): Item[] => {
          const comum = { detalhe: `${nota.parceiro ?? 'Avulso'}, ${formatarData(nota.data)}, ${formatarMoeda(nota.valor)}` }
          if (nota.origem === 'NFCE' && nota.vendaId !== null) {
            return [{ ...comum, tipo: 'NFCE', id: nota.vendaId, nome: `NFC-e ${nota.numero}` }]
          }
          if (nota.origem === 'NFE' && nota.temXml) {
            return [{ ...comum, tipo: 'NFE', id: nota.id, nome: `NF-e ${nota.numero}`, origem: nota.origem }]
          }
          return []
        }),
      ),
    [periodo],
  )
  return (
    <Escolha {...props} tipos={['NFE', 'NFCE']} consultar={consultar}>
      <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
    </Escolha>
  )
}

/** A lista de uma aba, com o que já foi impresso marcado. */
function Escolha({
  tipos,
  consultar,
  fila,
  versao,
  alternar,
  children,
}: PropsLista & {
  tipos: TipoImpressao[]
  consultar: () => Promise<Item[]>
  children?: React.ReactNode
}) {
  const [soNovos, setSoNovos] = useState(false)
  const { ultimosDados, carregando, falhou } = useConsulta(consultar)
  const lista = tipos.join()
  const consultarImpressos = useCallback(
    () =>
      Promise.all(
        lista.split(',').map(async (tipo) => (await listarImpressos(tipo as TipoImpressao)).map((id) => `${tipo}-${id}`)),
      ).then((porTipo) => ({ impressos: new Set(porTipo.flat()), versao })),
    [lista, versao],
  )
  const { ultimosDados: marcas } = useConsulta(consultarImpressos)
  const impressos = marcas?.impressos ?? new Set<string>()
  const naFila = new Set(fila.map(chave))
  const itens = (ultimosDados ?? []).filter((item) => !soNovos || !impressos.has(chave(item)))
  const faltam = itens.filter((item) => !naFila.has(chave(item)))

  return (
    <Cartao>
      <div className="mb-3 flex flex-wrap items-end gap-4">
        {children}
        <CaixaMarcar rotulo="Só o que não foi impresso" checked={soNovos} onChange={(e) => setSoNovos(e.target.checked)} />
        <Botao variante="secundario" disabled={faltam.length === 0} onClick={() => faltam.forEach((i) => alternar(i, true))}>
          Marcar todos
        </Botao>
      </div>
      {itens.length === 0 ? (
        <Vazio titulo={carregando ? 'Carregando' : falhou ? 'Não foi possível carregar' : 'Nada para imprimir aqui'} />
      ) : (
        <ul className="max-h-[28rem] divide-y divide-borda overflow-y-auto text-sm">
          {itens.map((item) => (
            <li key={chave(item)}>
              <label className="flex cursor-pointer items-center gap-3 py-2">
                <input
                  type="checkbox"
                  className="size-4 shrink-0 accent-primaria"
                  checked={naFila.has(chave(item))}
                  onChange={(e) => alternar(item, e.target.checked)}
                />
                <span className="flex-1">
                  <span className="font-medium">{item.nome}</span>
                  <span className="block text-texto-suave">{item.detalhe}</span>
                </span>
                {impressos.has(chave(item)) && <Etiqueta tom="info">Impresso</Etiqueta>}
              </label>
            </li>
          ))}
        </ul>
      )}
    </Cartao>
  )
}
