import { Ban, Barcode, HandCoins, History, QrCode, ReceiptText, Send, Split, Tags } from 'lucide-react'
import { type ReactNode, useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { useParametro } from '../../hooks/useParametro'
import { buscarStripe, cobrarConta } from '../../services/externos'
import { listarBoletos } from '../../services/cobranca'
import { cancelarConta, type Lado } from '../../services/financeiro'
import type { CobrancaStripe } from '../../types/externos'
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
import { RatearModal } from '../centros/RatearModal'
import { EmitirBoletosModal } from '../cobranca/EmitirBoletosModal'
import { gerarPdfDosBoletos } from '../cobranca/pdfBoletos'
import { AlterarTipoModal } from '../plano/AlterarTipoModal'
import { CobrancaStripeModal } from '../stripe/CobrancaStripeModal'
import { BaixaModal } from './BaixaModal'
import { Cobranca } from './Cobranca'
import { HistoricoBaixasModal } from './HistoricoBaixasModal'

const FILTROS = [
  { valor: 'abertas', texto: 'Em aberto e vencidas' },
  { valor: 'vencida', texto: 'Só vencidas' },
  { valor: 'parte', texto: 'Pagas em parte' },
  { valor: 'paga', texto: 'Pagas' },
  { valor: 'cancelada', texto: 'Canceladas' },
  { valor: '', texto: 'Todas' },
]

/** Conta a pagar não se cobra: nem pergunta ao servidor. */
const semStripe = async () => null

export type ContaNaTela = Conta & {
  /** Cliente ou fornecedor. */
  pessoa: string
  /** De onde veio, como "Venda 000012". */
  origem: string
  podeCancelar: boolean
}

/** Conta a pagar esperando aprovação, ou negada, não se paga. */
const travada = (conta: Conta) => 'aprovacao' in conta && (conta.aprovacao === 'PENDENTE' || conta.aprovacao === 'NEGADA')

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
  const [cobranca, setCobranca] = useState<CobrancaStripe>()
  const [cobrando, setCobrando] = useState(false)
  const { dados: stripe } = useConsulta(lado === 'receber' ? buscarStripe : semStripe)
  const cobraPorStripe = Boolean(stripe?.ligado && stripe.temChave)
  const { pode } = useAcesso()
  const emiteBoleto = lado === 'receber' && pode('/boletos')
  const rateia = lado === 'pagar' && pode('/centros-custo')
  const [aEmitir, setAEmitir] = useState<ContaNaTela>()
  const [aRatear, setARatear] = useState<ContaNaTela>()
  const [aLembrar, setALembrar] = useState<ContaNaTela>()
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
  const escolhidas = encontradas.filter(
    (conta) => conta.saldo > 0 && marcadas.includes(conta.id) && !travada(conta),
  )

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

  async function cobrar(conta: ContaNaTela) {
    setCobrando(true)
    try {
      setCobranca(await cobrarConta(conta.id))
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setCobrando(false)
    }
  }

  const colunas: Coluna<ContaNaTela>[] = [
    {
      titulo: 'Marcar',
      celula: (conta) =>
        conta.saldo > 0 &&
        !travada(conta) && (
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
        return (
          <>
            <Etiqueta tom={tom}>{texto}</Etiqueta>
            {travada(conta) && !conta.cancelada && 'aprovacao' in conta && (
              <span className="mt-1 block">
                <Etiqueta tom={conta.aprovacao === 'NEGADA' ? 'erro' : 'aviso'}>
                  {conta.aprovacao === 'NEGADA' ? 'Negada' : 'Aguardando aprovação'}
                </Etiqueta>
              </span>
            )}
          </>
        )
      },
    },
    {
      titulo: 'Ações',
      celula: (conta) => {
        const alvo = `${descreverConta(conta)} ${conta.pessoa}`
        return (
          <div className="flex gap-1">
            {conta.saldo > 0 && !travada(conta) && (
              <BotaoIcone
                icone={HandCoins}
                dica={verbo}
                alvo={alvo}
                onClick={() => setABaixar([conta])}
              />
            )}
            {cobraPorStripe && conta.saldo > 0 && (
              <BotaoIcone
                icone={QrCode}
                dica="Cobrar por link ou QR Code (Stripe teste)"
                alvo={alvo}
                disabled={cobrando}
                onClick={() => void cobrar(conta)}
              />
            )}
            {emiteBoleto && conta.saldo > 0 && (
              <BotaoIcone
                icone={Barcode}
                dica="Gerar boleto simulado"
                alvo={alvo}
                onClick={() => setAEmitir(conta)}
              />
            )}
            {'clienteId' in conta && conta.saldo > 0 && (
              <BotaoIcone
                icone={Send}
                dica="Mandar cobrança por e-mail ou WhatsApp"
                alvo={alvo}
                onClick={() => setALembrar(conta)}
              />
            )}
            {rateia && !conta.cancelada && (
              <BotaoIcone
                icone={Split}
                dica="Ratear entre veículos, obras ou setores"
                alvo={alvo}
                onClick={() => setARatear(conta)}
              />
            )}
            <BotaoIcone
              icone={History}
              dica="Ver baixas"
              alvo={alvo}
              onClick={() => setHistorico(conta)}
            />
            {/* A conta de venda segue o tipo da venda no DRE. */}
            {!conta.cancelada && !(lado === 'receber' && conta.origem.startsWith('Pedido de venda')) && (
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
          ajustavel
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
      {cobranca && (
        <CobrancaStripeModal
          cobranca={cobranca}
          aoMudar={(nova) => {
            setCobranca(nova)
            // Paga: o sistema já deu a baixa.
            if (nova.situacao === 'PAGA') recarregar()
          }}
          aoFechar={() => setCobranca(undefined)}
        />
      )}
      {aEmitir && (
        <EmitirBoletosModal
          parcela={aEmitir.id}
          aoFechar={() => setAEmitir(undefined)}
          aoEmitir={async (ids) => {
            setAEmitir(undefined)
            const emitidos = await listarBoletos().catch(() => [])
            gerarPdfDosBoletos(emitidos.filter((b) => ids.includes(b.id)))
          }}
        />
      )}
      {aLembrar && 'clienteId' in aLembrar && (
        <Cobranca conta={aLembrar} clienteId={Number(aLembrar.clienteId)} aoFechar={() => setALembrar(undefined)} />
      )}
      {aRatear && (
        <RatearModal
          origem="PAGAR"
          id={aRatear.id}
          descricao={`${descreverConta(aRatear)} ${aRatear.pessoa}`}
          valor={aRatear.valor}
          aoFechar={() => setARatear(undefined)}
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
