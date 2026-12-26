import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import {
  Botao,
  Campo,
  Cartao,
  type Coluna,
  Etiqueta,
  Indicadores,
  Modal,
  Carregando,
  Selecao,
  TabelaPaginada,
  type TomEtiqueta,
  Vazio,
} from '../components/ui'
import { CLASSE_CONTROLE } from '../components/ui/controle'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { gravarPrazoFornecedor, preverFalta } from '../services/analises'
import { listarFornecedores } from '../services/fornecedores'
import { registrarPedidoCompra } from '../services/pedidosCompra'
import type { Previsao, SituacaoPrevisao } from '../types/analise'
import { formatarData, formatarMoeda } from '../utils/formatadores'
import { formatarQuantidade } from '../utils/quantidade'

const SITUACOES: Record<SituacaoPrevisao, { nome: string; tom: TomEtiqueta }> = {
  EM_FALTA: { nome: 'Já faltou', tom: 'erro' },
  COMPRAR_JA: { nome: 'Comprar já', tom: 'erro' },
  COMPRAR_EM_BREVE: { nome: 'Comprar em breve', tom: 'aviso' },
  A_CAMINHO: { nome: 'Compra a caminho', tom: 'info' },
  TRANQUILO: { nome: 'Tranquilo', tom: 'sucesso' },
  DADOS_INSUFICIENTES: { nome: 'Dados insuficientes', tom: 'neutro' },
}

const ORIGEM_PRAZO = {
  INFORMADO: 'informado por você',
  MEDIDO: 'média dos pedidos recebidos',
  PADRAO: 'prazo padrão',
}

const numero = (valor: number) => valor.toLocaleString('pt-BR')
const dentro = (texto: string, minimo: number, maximo: number) => {
  const valor = Number(texto)
  return texto !== '' && Number.isInteger(valor) && valor >= minimo && valor <= maximo
}

export default function PrevisaoFalta() {
  const [historico, setHistorico] = useState('90')
  const [cobertura, setCobertura] = useState('30')
  const [prazo, setPrazo] = useState('7')
  const valido = dentro(cobertura, 1, 365) && dentro(prazo, 0, 365)

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end gap-4">
          <Selecao
            rotulo="Ritmo de venda dos últimos"
            opcoes={[
              { valor: '30', texto: '30 dias' },
              { valor: '90', texto: '90 dias' },
              { valor: '180', texto: '180 dias' },
              { valor: '365', texto: '12 meses' },
            ]}
            value={historico}
            onChange={(e) => setHistorico(e.target.value)}
          />
          <Campo
            rotulo="A compra deve durar (dias)"
            type="number"
            min={1}
            max={365}
            value={cobertura}
            erro={dentro(cobertura, 1, 365) ? undefined : 'De 1 a 365.'}
            onChange={(e) => setCobertura(e.target.value)}
          />
          <Campo
            rotulo="Prazo padrão de entrega (dias)"
            type="number"
            min={0}
            max={365}
            value={prazo}
            erro={dentro(prazo, 0, 365) ? undefined : 'De 0 a 365.'}
            onChange={(e) => setPrazo(e.target.value)}
          />
        </div>
        <p className="mt-3 text-sm text-texto-suave">
          É uma estimativa pelo ritmo de venda (e de uso na produção). Não prevê datas comemorativas nem promoções.
        </p>
      </Cartao>
      {valido && <Resultado periodo={Number(historico)} cobertura={Number(cobertura)} prazo={Number(prazo)} />}
    </div>
  )
}

function Resultado({ periodo, cobertura, prazo }: { periodo: number; cobertura: number; prazo: number }) {
  const consultar = useCallback(() => preverFalta(periodo, cobertura, prazo), [periodo, cobertura, prazo])
  const { dados, falhou, recarregar, ultimosDados } = useConsulta(consultar)
  const { pode } = useAcesso()
  const [filtro, setFiltro] = useState('COMPRAR')
  const [busca, setBusca] = useState('')
  const [marcados, setMarcados] = useState<number[]>([])
  const [conta, setConta] = useState<Previsao>()
  const [salvando, setSalvando] = useState(false)
  /** O fornecedor trocado na tela. Sem troca, vale o da última compra. */
  const [escolhidos, setEscolhidos] = useState<Record<number, string>>({})
  const podePedir = pode('/pedidos-compra')
  const consultarFornecedores = useCallback(
    () => (podePedir ? listarFornecedores() : Promise.resolve([])),
    [podePedir],
  )
  const { dados: fornecedores } = useConsulta(consultarFornecedores)
  const ativos = (fornecedores ?? []).filter(({ ativo }) => ativo)

  // Mantém a lista na tela enquanto recalcula, para não perder o lugar.
  const previsoes = dados ?? ultimosDados
  if (!previsoes) {
    return falhou ? <Vazio titulo="Não foi possível carregar a previsão" /> : <Carregando />
  }

  const urgente = (p: Previsao) => ['EM_FALTA', 'COMPRAR_JA', 'COMPRAR_EM_BREVE'].includes(p.situacao)
  const linhas = previsoes.filter(
    (p) =>
      (filtro === 'TODOS' || (filtro === 'COMPRAR' ? urgente(p) : p.situacao === filtro)) &&
      `${p.nome} ${p.codigo} ${p.fornecedor ?? ''}`.toLowerCase().includes(busca.trim().toLowerCase()),
  )
  const fornecedorDe = (p: Previsao) => escolhidos[p.produtoId] ?? String(p.fornecedorId ?? '')
  const comprar = (p: Previsao) => (p.comprar ?? 0) > 0 && fornecedorDe(p) !== ''
  const marcadas = previsoes.filter((p) => marcados.includes(p.produtoId) && comprar(p))

  async function gerar() {
    const doPedido = [...new Set(marcadas.map(fornecedorDe))]
    setSalvando(true)
    let criados = 0
    try {
      // Um pedido por fornecedor.
      for (const fornecedorId of doPedido) {
        const itens = marcadas.filter((p) => fornecedorDe(p) === fornecedorId)
        await registrarPedidoCompra({
          fornecedorId: Number(fornecedorId),
          previsao: null,
          observacao: 'Gerado pela previsão de falta.',
          itens: itens.map((p) => ({ produtoId: p.produtoId, quantidade: p.comprar!, custoUnitario: p.custo })),
        })
        setMarcados((atuais) => atuais.filter((id) => !itens.some((p) => p.produtoId === id)))
        criados++
      }
      toast.success(criados === 1 ? 'Pedido de compra gerado.' : `${criados} pedidos de compra gerados.`)
    } catch {
      // O http.ts já avisou; o que foi criado passa a contar como pedido.
    }
    setSalvando(false)
    recarregar()
  }

  const colunas: Coluna<Previsao>[] = [
    ...(podePedir
      ? [
          {
            titulo: 'Pedir',
            celula: (p: Previsao) => (
              <input
                type="checkbox"
                className="size-4 accent-primaria"
                aria-label={`Pedir ${p.nome}`}
                disabled={!comprar(p)}
                checked={marcados.includes(p.produtoId) && comprar(p)}
                onChange={(e) =>
                  setMarcados((atuais) =>
                    e.target.checked ? [...atuais, p.produtoId] : atuais.filter((id) => id !== p.produtoId),
                  )
                }
              />
            ),
          },
        ]
      : []),
    { titulo: 'Produto', celula: (p) => <span className="font-medium">{p.nome}</span> },
    {
      titulo: 'Situação',
      celula: (p) => <Etiqueta tom={SITUACOES[p.situacao].tom}>{SITUACOES[p.situacao].nome}</Etiqueta>,
    },
    { titulo: 'Estoque', numerica: true, celula: (p) => p.estoque },
    {
      titulo: 'Sai por dia',
      numerica: true,
      celula: (p) => (p.porDia === null ? '-' : numero(p.porDia)),
    },
    {
      titulo: 'Acaba em',
      celula: (p) =>
        p.acabaEm === null || p.estoque <= 0 ? (
          '-'
        ) : (
          <span className="whitespace-nowrap">
            {formatarData(p.acabaEm)} ({p.diasRestantes} {p.diasRestantes === 1 ? 'dia' : 'dias'})
          </span>
        ),
    },
    { titulo: 'Já pedido', numerica: true, celula: (p) => p.jaPedido },
    { titulo: 'Comprar', numerica: true, celula: (p) => (p.comprar === null ? '-' : p.comprar) },
    {
      titulo: 'Fornecedor',
      celula: (p) =>
        podePedir && (p.comprar ?? 0) > 0 ? (
          <select
            className={`${CLASSE_CONTROLE} min-w-44`}
            aria-label={`Fornecedor de ${p.nome}`}
            value={fornecedorDe(p)}
            onChange={(e) => setEscolhidos((atuais) => ({ ...atuais, [p.produtoId]: e.target.value }))}
          >
            <option value="">Escolha</option>
            {ativos.map(({ id, nome }) => (
              <option key={id} value={id}>
                {nome}
              </option>
            ))}
          </select>
        ) : (
          (p.fornecedor ?? 'Sem compra anterior')
        ),
    },
    {
      titulo: 'Conta',
      celula: (p) => (
        <button type="button" className="font-medium text-destaque underline" onClick={() => setConta(p)}>
          Ver
          <span className="sr-only"> a conta de {p.nome}</span>
        </button>
      ),
    },
  ]

  const contar = (...situacoes: SituacaoPrevisao[]) => previsoes.filter((p) => situacoes.includes(p.situacao)).length

  return (
    <>
      <Indicadores
        itens={[
          { nome: 'Já faltou', valor: contar('EM_FALTA'), tom: contar('EM_FALTA') ? 'erro' : 'neutro' },
          { nome: 'Comprar já', valor: contar('COMPRAR_JA'), tom: contar('COMPRAR_JA') ? 'erro' : 'neutro' },
          { nome: 'Comprar em breve', valor: contar('COMPRAR_EM_BREVE') },
          { nome: 'Dados insuficientes', valor: contar('DADOS_INSUFICIENTES') },
        ]}
      />
      <Cartao titulo="Produtos">
        <div className="mb-4 flex flex-wrap items-end gap-4">
          <Selecao
            rotulo="Mostrar"
            opcoes={[
              { valor: 'COMPRAR', texto: 'O que precisa comprar' },
              { valor: 'TODOS', texto: 'Todos' },
              ...Object.entries(SITUACOES).map(([valor, { nome }]) => ({ valor, texto: nome })),
            ]}
            value={filtro}
            onChange={(e) => setFiltro(e.target.value)}
          />
          <Campo rotulo="Procurar" type="search" value={busca} onChange={(e) => setBusca(e.target.value)} />
          {podePedir && (
            <div className="ml-auto">
              <Botao carregando={salvando} disabled={marcadas.length === 0} onClick={() => void gerar()}>
                Gerar pedido de compra ({marcadas.length})
              </Botao>
            </div>
          )}
        </div>
        <TabelaPaginada
          key={`${filtro}${busca}`}
          legenda="Previsão de falta por produto"
          colunas={colunas}
          linhas={linhas}
          chave={(p) => p.produtoId}
          vazio={<Vazio titulo="Nenhum produto nesta lista" />}
        />
      </Cartao>
      {conta && (
        <Conta
          previsao={conta}
          cobertura={cobertura}
          aoFechar={() => setConta(undefined)}
          aoGravar={() => {
            setConta(undefined)
            recarregar()
          }}
        />
      )}
    </>
  )
}

function Conta({
  previsao: p,
  cobertura,
  aoFechar,
  aoGravar,
}: {
  previsao: Previsao
  cobertura: number
  aoFechar: () => void
  aoGravar: () => void
}) {
  const [prazo, setPrazo] = useState(p.origemPrazo === 'INFORMADO' ? String(p.prazo) : '')
  const [salvando, setSalvando] = useState(false)

  async function gravar() {
    setSalvando(true)
    try {
      await gravarPrazoFornecedor(p.fornecedorId!, prazo === '' ? null : Number(prazo))
      toast.success('Prazo salvo.')
      aoGravar()
    } catch {
      setSalvando(false)
    }
  }

  const linhas: [string, string][] = [
    ['Saídas no período', `${formatarQuantidade(p.saidas)} em ${p.diasComSaida} ${p.diasComSaida === 1 ? 'dia' : 'dias'} com movimento`],
    ['Dias de histórico considerados', String(p.diasObservados)],
    ['Sai por dia (média)', p.porDia === null ? 'dados insuficientes' : numero(p.porDia)],
    ['Estoque hoje', formatarQuantidade(p.estoque)],
    ['Dura', p.diasRestantes === null ? '-' : `${p.diasRestantes} dias`],
    ['Prazo de entrega', `${p.prazo} dias (${ORIGEM_PRAZO[p.origemPrazo]})`],
    ['Estoque mínimo', formatarQuantidade(p.estoqueMinimo)],
    ['Já pedido e não recebido', formatarQuantidade(p.jaPedido)],
  ]

  return (
    <Modal aberto titulo={p.nome} aoFechar={aoFechar}>
      <dl className="text-sm">
        {linhas.map(([rotulo, valor]) => (
          <div key={rotulo} className="flex justify-between gap-4 border-b border-borda py-1.5">
            <dt>{rotulo}</dt>
            <dd className="text-right font-semibold tabular-nums">{valor}</dd>
          </div>
        ))}
      </dl>
      <p className="mt-3 text-sm">
        {p.comprar === null
          ? 'Dados insuficientes: a previsão precisa de saídas em pelo menos 3 dias diferentes e de 14 dias de histórico.'
          : `Comprar = o que sai em ${p.prazo} dias de entrega mais ${cobertura} dias, mais o mínimo, menos o estoque e o já pedido: ${p.comprar} un. (${formatarMoeda(p.comprar * p.custo)} ao custo atual).`}
      </p>
      {p.fornecedorId !== null && (
        <form
          className="mt-4 flex flex-wrap items-end gap-3"
          onSubmit={(e) => {
            e.preventDefault()
            void gravar()
          }}
        >
          <Campo
            rotulo={`Prazo de ${p.fornecedor} (dias)`}
            type="number"
            min={0}
            max={365}
            value={prazo}
            dica="Em branco, vale a média dos pedidos recebidos ou o prazo padrão."
            onChange={(e) => setPrazo(e.target.value)}
          />
          <Botao type="submit" variante="secundario" carregando={salvando}>
            Salvar prazo
          </Botao>
        </form>
      )}
    </Modal>
  )
}
