import { formatarQuantidade } from '../utils/quantidade'
import { Calculator, Eye, FileUp, PackagePlus, Pencil, Tags, Undo2 } from 'lucide-react'
import { type ChangeEvent, useCallback, useRef, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { FormularioEntrada } from '../components/entradas/FormularioEntrada'
import {
  Botao,
  BotaoIcone,
  Campo,
  Carregando,
  Cartao,
  type Coluna,
  Modal,
  Tabela,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { DifalCompraModal } from '../components/impostos/DifalCompraModal'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { lerXmlNota, listarEntradas } from '../services/entradas'
import { listarPedidosCompra } from '../services/pedidosCompra'
import type { EntradaNota, NotaLida } from '../types'
import { combinaComBusca } from '../utils/busca'
import { formatarDocumento } from '../utils/documento'
import {
  formatarCodigo,
  formatarData,
  formatarDataHora,
  formatarMoeda,
} from '../utils/formatadores'

export function Entradas() {
  /** A nota lida do XML, ou "manual" para digitar. */
  const [aberta, setAberta] = useState<NotaLida | 'manual'>()
  const [lendo, setLendo] = useState(false)
  const [busca, setBusca] = useState('')
  const [detalhe, setDetalhe] = useState<EntradaNota>()
  const arquivo = useRef<HTMLInputElement>(null)
  const { dados, carregando, falhou, recarregar } = useConsulta(listarEntradas)
  // Chegando por "Receber" num pedido de compra, o formulário já abre preenchido.
  const [parametros, setParametros] = useSearchParams()
  const pedidoId = parametros.get('pedido')
  const consultarPedido = useCallback(
    async () =>
      pedidoId
        ? ((await listarPedidosCompra()).find(
            ({ id, status }) => String(id) === pedidoId && status === 'ABERTO',
          ) ?? null)
        : null,
    [pedidoId],
  )
  const { dados: pedido, carregando: carregandoPedido } = useConsulta(consultarPedido)

  async function ler(evento: ChangeEvent<HTMLInputElement>) {
    const [escolhido] = evento.target.files ?? []
    // Permite escolher de novo o mesmo arquivo.
    evento.target.value = ''
    if (!escolhido) return
    setLendo(true)
    try {
      setAberta(await lerXmlNota(escolhido))
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setLendo(false)
    }
  }

  function fechar() {
    setAberta(undefined)
    setParametros({}, { replace: true })
  }

  if (pedidoId && carregandoPedido) return <Carregando />

  if (aberta || pedido) {
    return (
      <FormularioEntrada
        nota={!aberta || aberta === 'manual' ? null : aberta}
        pedido={pedido ?? undefined}
        aoVoltar={fechar}
        aoRegistrar={() => {
          fechar()
          recarregar()
        }}
      />
    )
  }

  const encontradas = (dados ?? []).filter((entrada) =>
    combinaComBusca(busca, entrada.id, [
      entrada.numero,
      entrada.fornecedor,
      entrada.documentoFornecedor,
      ...entrada.itens.map(({ nome }) => nome),
    ]),
  )

  const colunas: Coluna<EntradaNota>[] = [
    {
      titulo: 'Código',
      celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
    },
    { titulo: 'Entrada', celula: ({ dataEntrada }) => formatarDataHora(dataEntrada) },
    { titulo: 'Nota', celula: ({ numero, serie }) => numero + (serie ? `, série ${serie}` : '') },
    {
      titulo: 'Fornecedor',
      celula: ({ fornecedor }) => <span className="font-medium">{fornecedor}</span>,
    },
    { titulo: 'Itens', numerica: true, celula: ({ itens }) => itens.length },
    { titulo: 'Total', numerica: true, celula: ({ valorTotal }) => formatarMoeda(valorTotal) },
    {
      titulo: 'Ações',
      celula: (entrada) => (
        <BotaoIcone
          icone={Eye}
          dica="Ver detalhes"
          alvo={`entrada ${formatarCodigo(entrada.id)}`}
          onClick={() => setDetalhe(entrada)}
        />
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Buscar"
            type="search"
            placeholder="Fornecedor, número da nota ou produto"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        <Botao variante="secundario" onClick={() => setAberta('manual')}>
          <Pencil aria-hidden className="size-4" /> Digitar nota
        </Botao>
        <Botao carregando={lendo} onClick={() => arquivo.current?.click()}>
          <FileUp aria-hidden className="size-4" /> Importar XML
        </Botao>
        <input
          ref={arquivo}
          type="file"
          accept=".xml,text/xml,application/xml"
          aria-label="Arquivo XML da nota"
          hidden
          onChange={(evento) => void ler(evento)}
        />
      </div>

      <TabelaPaginada
        ajustavel
        key={busca}
        legenda="Entradas por nota"
        colunas={colunas}
        linhas={encontradas}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar as entradas"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio
              icone={PackagePlus}
              titulo={busca ? 'Nenhuma entrada encontrada' : 'Nenhuma nota lançada ainda'}
            />
          )
        }
      />

      {detalhe && <DetalheEntrada entrada={detalhe} aoFechar={() => setDetalhe(undefined)} />}
    </Cartao>
  )
}

const COLUNAS_ITEM: Coluna<EntradaNota['itens'][number]>[] = [
  { titulo: 'Produto', celula: ({ nome, codigo }) => `${nome} (${codigo})` },
  {
    titulo: 'Unidades',
    numerica: true,
    celula: ({ quantidade, unidade, quantidadeNota, fator }) =>
      unidade && fator
        ? `${formatarQuantidade(quantidade)} (${quantidadeNota?.toLocaleString('pt-BR')} ${unidade} de ${fator.toLocaleString('pt-BR')})`
        : quantidade,
  },
  {
    titulo: 'Custo por unidade',
    numerica: true,
    celula: ({ valorTotal, quantidade }) => formatarMoeda(valorTotal / quantidade),
  },
  { titulo: 'Total', numerica: true, celula: ({ valorTotal }) => formatarMoeda(valorTotal) },
]

function DetalheEntrada({ entrada, aoFechar }: { entrada: EntradaNota; aoFechar: () => void }) {
  const { pode } = useAcesso()
  const navegar = useNavigate()
  const [difal, setDifal] = useState(false)
  return (
    <Modal
      aberto
      largura="grande"
      titulo={`Entrada ${formatarCodigo(entrada.id)}`}
      aoFechar={aoFechar}
      rodape={
        <>
          {pode('/fiscal/difal-compras') && (
            <Botao variante="secundario" onClick={() => setDifal(true)}>
              <Calculator aria-hidden className="size-4" /> DIFAL
            </Botao>
          )}
          {pode('/devolucoes-fornecedor') && (
            <Botao
              variante="secundario"
              onClick={() => navegar(`/devolucoes-fornecedor?entrada=${entrada.id}`)}
            >
              <Undo2 aria-hidden className="size-4" /> Devolver
            </Botao>
          )}
          {pode('/etiquetas') && (
            <Botao onClick={() => navegar(`/etiquetas?entrada=${entrada.id}`)}>
              <Tags aria-hidden className="size-4" /> Fazer etiquetas destes produtos
            </Botao>
          )}
          <Botao variante="secundario" onClick={aoFechar}>
            Fechar
          </Botao>
        </>
      }
    >
      <dl className="mb-4 grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm">
        {[
          ['Fornecedor', entrada.fornecedor],
          ['CPF ou CNPJ', formatarDocumento(entrada.documentoFornecedor ?? '') || 'Não informado'],
          ['Nota', entrada.numero + (entrada.serie ? `, série ${entrada.serie}` : '')],
          ['Emissão', entrada.dataEmissao ? formatarData(entrada.dataEmissao) : 'Não informada'],
          ['Chave de acesso', entrada.chaveAcesso ?? 'Não informada'],
          ['Funcionário', entrada.funcionario],
          ['Total', formatarMoeda(entrada.valorTotal)],
        ].map(([nome, valor]) => (
          <div key={nome} className="contents">
            <dt className="text-texto-suave">{nome}</dt>
            <dd className="break-all">{valor}</dd>
          </div>
        ))}
      </dl>
      <Tabela
        legenda="Itens da entrada"
        colunas={COLUNAS_ITEM}
        linhas={entrada.itens.map((item, i) => ({ ...item, linha: i }))}
        chave={(item) => (item as typeof item & { linha: number }).linha}
      />
      {difal && <DifalCompraModal id={entrada.id} aoFechar={() => setDifal(false)} />}
    </Modal>
  )
}
