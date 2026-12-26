import { Ban, Eye, FileStack, HandCoins, Plus, ReceiptText } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { BaixaModal } from '../components/financeiro/BaixaModal'
import { DetalheFaturaModal } from '../components/financeiro/DetalheFaturaModal'
import { FaturasEmLoteModal } from '../components/financeiro/FaturasEmLoteModal'
import { GerarFaturaModal } from '../components/financeiro/GerarFaturaModal'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { cancelarFatura, listarFaturas } from '../services/financeiro'
import type { Fatura } from '../types'
import { combinaComBusca } from '../utils/busca'
import { dataIso } from '../utils/datas'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'

function situacao(fatura: Fatura, hoje: string) {
  if (fatura.cancelada) return { texto: 'Cancelada', tom: 'neutro' as const }
  if (fatura.saldo === 0) return { texto: 'Paga', tom: 'sucesso' as const }
  const emParte = fatura.saldo < fatura.valor
  if (fatura.vencimento < hoje) {
    return { texto: emParte ? 'Vencida, paga em parte' : 'Vencida', tom: 'erro' as const }
  }
  return { texto: emParte ? 'Paga em parte' : 'Em aberto', tom: 'aviso' as const }
}

export function Faturas() {
  const { pode } = useAcesso()
  const { dados, carregando, falhou, recarregar } = useConsulta(listarFaturas)
  const [busca, setBusca] = useState('')
  const [janela, setJanela] = useState<'nova' | 'lote'>()
  const [detalhe, setDetalhe] = useState<Fatura>()
  const [aReceber, setAReceber] = useState<Fatura>()
  const [aCancelar, setACancelar] = useState<Fatura>()
  const [ocupado, setOcupado] = useState(false)
  const [hoje] = useState(() => dataIso(new Date()))

  function concluir() {
    setJanela(undefined)
    setAReceber(undefined)
    recarregar()
  }

  async function cancelar(fatura: Fatura) {
    setOcupado(true)
    try {
      await cancelarFatura(fatura.id)
      toast.success('Fatura cancelada.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setACancelar(undefined)
      setOcupado(false)
    }
  }

  const encontradas = (dados ?? []).filter((fatura) =>
    combinaComBusca(busca, fatura.id, [fatura.cliente, situacao(fatura, hoje).texto]),
  )

  const colunas: Coluna<Fatura>[] = [
    {
      titulo: 'Código',
      celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
    },
    { titulo: 'Cliente', celula: ({ cliente }) => <span className="font-medium">{cliente}</span> },
    { titulo: 'Gerada', celula: ({ emissao }) => formatarData(emissao) },
    { titulo: 'Vencimento', celula: ({ vencimento }) => formatarData(vencimento) },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    { titulo: 'A pagar', numerica: true, celula: ({ saldo }) => formatarMoeda(saldo) },
    {
      titulo: 'Situação',
      celula: (fatura) => {
        const { texto, tom } = situacao(fatura, hoje)
        return <Etiqueta tom={tom}>{texto}</Etiqueta>
      },
    },
    {
      titulo: 'Ações',
      celula: (fatura) => {
        const alvo = `fatura ${formatarCodigo(fatura.id)}`
        return (
          <div className="flex gap-1">
            {!fatura.cancelada && (
              <BotaoIcone
                icone={Eye}
                dica="Ver e imprimir"
                alvo={alvo}
                onClick={() => setDetalhe(fatura)}
              />
            )}
            {fatura.saldo > 0 && pode('/receber') && (
              <BotaoIcone
                icone={HandCoins}
                dica="Receber"
                alvo={alvo}
                onClick={() => setAReceber(fatura)}
              />
            )}
            {!fatura.cancelada && fatura.saldo > 0 && (
              <BotaoIcone
                icone={Ban}
                dica="Cancelar fatura"
                alvo={alvo}
                onClick={() => setACancelar(fatura)}
              />
            )}
          </div>
        )
      },
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Buscar"
            type="search"
            placeholder="Cliente, situação ou código"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        <Botao variante="secundario" onClick={() => setJanela('lote')}>
          <FileStack aria-hidden className="size-4" /> Gerar em lote
        </Botao>
        <Botao onClick={() => setJanela('nova')}>
          <Plus aria-hidden className="size-4" /> Nova fatura / fechar pedidos
        </Botao>
      </div>

      <TabelaPaginada
        ajustavel
        key={busca}
        legenda="Faturas"
        colunas={colunas}
        linhas={encontradas}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar as faturas"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio
              icone={ReceiptText}
              titulo={busca ? 'Nenhuma fatura encontrada' : 'Nenhuma fatura ainda'}
            />
          )
        }
      />

      {janela === 'nova' && (
        <GerarFaturaModal aoFechar={() => setJanela(undefined)} aoGerar={concluir} />
      )}
      {janela === 'lote' && (
        <FaturasEmLoteModal aoFechar={() => setJanela(undefined)} aoGerar={concluir} />
      )}
      {detalhe && <DetalheFaturaModal fatura={detalhe} aoFechar={() => setDetalhe(undefined)} />}
      {aReceber && (
        <BaixaModal
          lado="receber"
          contas={aReceber.contas
            .filter(({ saldo }) => saldo > 0)
            .map((conta) => ({ ...conta, pessoa: conta.cliente }))}
          aoFechar={() => setAReceber(undefined)}
          aoBaixar={concluir}
        />
      )}
      <Confirmacao
        aberto={aCancelar !== undefined}
        titulo="Cancelar fatura"
        mensagem={`As contas de ${aCancelar?.cliente} voltam a ficar soltas, com os vencimentos delas.`}
        textoConfirmar="Cancelar fatura"
        perigo
        carregando={ocupado}
        aoCancelar={() => setACancelar(undefined)}
        aoConfirmar={() => aCancelar && void cancelar(aCancelar)}
      />
    </Cartao>
  )
}
