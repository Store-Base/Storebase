import { Ban, HandCoins, History, ReceiptText, Tags } from 'lucide-react'
import { type ReactNode, useState } from 'react'
import { toast } from 'sonner'
import { useParametro } from '../../hooks/useParametro'
import { cancelarConta, type Lado } from '../../services/financeiro'
import { combinaComBusca } from '../../utils/busca'
import {
  type Conta,
  descreverConta,
  etiquetaConta,
  pagaEmParte,
  resumoDasContas,
  situacaoConta,
  somarSaldos,
} from '../../utils/financeiro'
import { formatarData, formatarMoeda } from '../../utils/formatadores'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Indicadores,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../ui'
import { AlterarTipoModal } from '../plano/AlterarTipoModal'
import { BaixaModal } from './BaixaModal'
import { HistoricoBaixasModal } from './HistoricoBaixasModal'

const FILTROS = [
  { valor: 'abertas', texto: 'Em aberto e vencidas' },
  { valor: 'vencida', texto: 'Só vencidas' },
  { valor: 'parte', texto: 'Pagas em parte' },
  { valor: 'paga', texto: 'Pagas' },
  { valor: 'cancelada', texto: 'Canceladas' },
  { valor: '', texto: 'Todas' },
]

export type ContaNaTela = Conta & {
  /** Cliente ou fornecedor. */
  pessoa: string
  /** De onde veio, como "Venda 000012". */
  origem: string
  podeCancelar: boolean
}

/** A baixa a receber e a baixa a pagar são a mesma tela. */
export function TelaDeBaixa({
  lado,
  contas,
  carregando,
  falhou,
  recarregar,
  acoes,
}: {
  lado: Lado
  contas: ContaNaTela[]
  carregando: boolean
  falhou: boolean
  recarregar: () => void
  /** Botões a mais no alto da lista. */
  acoes?: ReactNode
}) {
  const [busca, setBusca] = useState(useParametro('busca'))
  const [filtro, setFiltro] = useState('abertas')
  const [marcadas, setMarcadas] = useState<number[]>([])
  const [aBaixar, setABaixar] = useState<ContaNaTela[]>()
  const [historico, setHistorico] = useState<ContaNaTela>()
  const [aCancelar, setACancelar] = useState<ContaNaTela>()
  const [aClassificar, setAClassificar] = useState<ContaNaTela>()
  const [ocupado, setOcupado] = useState(false)
  const pessoa = lado === 'receber' ? 'Cliente' : 'Fornecedor'
  const verbo = lado === 'receber' ? 'Receber' : 'Pagar'

  const encontradas = contas.filter(
    (conta) =>
      (filtro === '' ||
        (filtro === 'abertas'
          ? conta.saldo > 0
          : filtro === 'parte'
            ? pagaEmParte(conta) && !conta.cancelada
            : situacaoConta(conta) === filtro)) &&
      combinaComBusca(busca, conta.id, [conta.pessoa, conta.descricao, conta.origem]),
  )
  // Uma conta marcada que sumiu do filtro não é paga sem aparecer.
  const escolhidas = encontradas.filter(({ id, saldo }) => saldo > 0 && marcadas.includes(id))

  function concluir() {
    setABaixar(undefined)
    setMarcadas([])
    recarregar()
  }

  async function cancelar(conta: ContaNaTela) {
    setOcupado(true)
    try {
      await cancelarConta(lado, conta.id)
      toast.success('Conta cancelada.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setACancelar(undefined)
      setOcupado(false)
    }
  }

  const colunas: Coluna<ContaNaTela>[] = [
    {
      titulo: 'Marcar',
      celula: (conta) =>
        conta.saldo > 0 && (
          <input
            type="checkbox"
            className="size-4 accent-primaria"
            aria-label={`Marcar ${descreverConta(conta)} de ${conta.pessoa || 'sem fornecedor'}`}
            checked={marcadas.includes(conta.id)}
            onChange={(evento) =>
              setMarcadas(
                evento.target.checked
                  ? [...marcadas, conta.id]
                  : marcadas.filter((id) => id !== conta.id),
              )
            }
          />
        ),
    },
    { titulo: 'Vencimento', celula: ({ vencimento }) => formatarData(vencimento) },
    { titulo: pessoa, celula: (conta) => <span className="font-medium">{conta.pessoa}</span> },
    {
      titulo: 'Descrição',
      celula: (conta) => (
        <>
          {descreverConta(conta)}
          {conta.origem && <span className="block text-texto-suave">{conta.origem}</span>}
        </>
      ),
    },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    { titulo: 'Já pago', numerica: true, celula: ({ valorPago }) => formatarMoeda(valorPago) },
    { titulo: 'Saldo', numerica: true, celula: ({ saldo }) => formatarMoeda(saldo) },
    {
      titulo: 'Situação',
      celula: (conta) => {
        const { texto, tom } = etiquetaConta(conta)
        return <Etiqueta tom={tom}>{texto}</Etiqueta>
      },
    },
    {
      titulo: 'Ações',
      celula: (conta) => {
        const alvo = `${descreverConta(conta)} ${conta.pessoa}`
        return (
          <div className="flex gap-1">
            {conta.saldo > 0 && (
              <BotaoIcone
                icone={HandCoins}
                dica={verbo}
                alvo={alvo}
                onClick={() => setABaixar([conta])}
              />
            )}
            <BotaoIcone
              icone={History}
              dica="Ver baixas"
              alvo={alvo}
              onClick={() => setHistorico(conta)}
            />
            {/* A conta de venda segue o tipo da venda no DRE. */}
            {!conta.cancelada && !(lado === 'receber' && conta.origem.startsWith('Venda')) && (
              <BotaoIcone
                icone={Tags}
                dica="Tipo no plano de contas"
                alvo={alvo}
                onClick={() => setAClassificar(conta)}
              />
            )}
            {conta.podeCancelar && (
              <BotaoIcone
                icone={Ban}
                dica="Cancelar conta"
                alvo={alvo}
                onClick={() => setACancelar(conta)}
              />
            )}
          </div>
        )
      },
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Indicadores itens={resumoDasContas(contas)} />
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-4">
          <div className="min-w-60 flex-1">
            <Campo
              rotulo="Buscar"
              type="search"
              placeholder={`${pessoa}, descrição ou número`}
              value={busca}
              onChange={(evento) => setBusca(evento.target.value)}
            />
          </div>
          <Selecao
            rotulo="Situação"
            opcoes={FILTROS}
            value={filtro}
            onChange={(evento) => setFiltro(evento.target.value)}
          />
          {acoes}
          <Botao disabled={escolhidas.length === 0} onClick={() => setABaixar(escolhidas)}>
            <HandCoins aria-hidden className="size-4" />
            {escolhidas.length === 0
              ? `${verbo} marcadas`
              : `${verbo} ${formatarMoeda(somarSaldos(escolhidas))}`}
          </Botao>
        </div>

        <TabelaPaginada
          key={`${filtro}|${busca}`}
          legenda={lado === 'receber' ? 'Contas a receber' : 'Contas a pagar'}
          colunas={colunas}
          linhas={encontradas}
          chave={({ id }) => id}
          carregando={carregando}
          vazio={
            falhou ? (
              <Vazio
                titulo="Não foi possível carregar as contas"
                acao={
                  <Botao variante="secundario" onClick={recarregar}>
                    Tentar novamente
                  </Botao>
                }
              />
            ) : (
              <Vazio icone={ReceiptText} titulo="Nenhuma conta nesta situação" />
            )
          }
        />
      </Cartao>

      {aBaixar && (
        <BaixaModal
          lado={lado}
          contas={aBaixar}
          aoFechar={() => setABaixar(undefined)}
          aoBaixar={concluir}
        />
      )}
      {historico && (
        <HistoricoBaixasModal
          lado={lado}
          conta={historico}
          aoFechar={() => setHistorico(undefined)}
          aoEstornar={recarregar}
        />
      )}
      {aClassificar && (
        <AlterarTipoModal
          alvo={`contas-${lado}`}
          id={aClassificar.id}
          descricao={`${descreverConta(aClassificar)} ${aClassificar.pessoa}`}
          aoFechar={() => setAClassificar(undefined)}
        />
      )}
      <Confirmacao
        aberto={aCancelar !== undefined}
        titulo="Cancelar conta"
        mensagem={`A conta "${aCancelar ? descreverConta(aCancelar) : ''}" fica como cancelada e sai do que está em aberto.`}
        textoConfirmar="Cancelar conta"
        perigo
        carregando={ocupado}
        aoCancelar={() => setACancelar(undefined)}
        aoConfirmar={() => aCancelar && void cancelar(aCancelar)}
      />
    </div>
  )
}
