import { useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarConfiguracaoNfse, emitirNfseDaOrdem } from '../../services/nfse'
import { buscarConfiguracaoNfe, emitirNfeDe } from '../../services/notas'
import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import { useImpostosVenda } from '../../hooks/useImpostosVenda'
import { entregarOrdem } from '../../services/ordens'
import type { OrdemServico } from '../../types'
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { CaixaMarcar, Campo, Confirmacao, Selecao } from '../ui'

interface EntregarOrdemProps {
  ordem: OrdemServico
  aoEntregar: () => void
  aoCancelar: () => void
}

/** Quais notas estão ligadas. Sem acesso à configuração, a opção não aparece. */
const notasLigadas = () =>
  Promise.all([
    buscarConfiguracaoNfe().then(
      ({ ativa }) => ativa,
      () => false,
    ),
    buscarConfiguracaoNfse().then(
      ({ ativa }) => ativa,
      () => false,
    ),
  ]).then(([nfe, nfse]) => ({ nfe, nfse }))

/** Recebe do cliente: as peças viram uma venda e a mão de obra, uma conta a receber. */
export function EntregarOrdem({ ordem, aoEntregar, aoCancelar }: EntregarOrdemProps) {
  const { formas } = useFormasPagamento()
  const [forma, setForma] = useState('')
  const [parcelasPedidas, setParcelas] = useState(1)
  const [recebida, setRecebida] = useState(true)
  const [vencimento, setVencimento] = useState('')
  const [entregando, setEntregando] = useState(false)

  const [comNfe, setComNfe] = useState(false)
  const [comNfse, setComNfse] = useState(false)
  const { dados: notas } = useConsulta(notasLigadas)

  const temPecas = ordem.itens.length > 0
  const temServico = ordem.valorServico > 0
  const { impostos, calculando, falhou } = useImpostosVenda(
    temPecas
      ? {
          clienteId: ordem.clienteId,
          entrega: false,
          desconto: 0,
          itens: ordem.itens.map(({ produtoId, quantidade, precoUnitario }) => ({
            produtoId,
            quantidade,
            precoUnitario,
            descontoUnitario: 0,
          })),
        }
      : null,
  )
  const escolhida = formas.find((outra) => outra.codigo === forma)
  const parcelas = Math.min(parcelasPedidas, escolhida?.maximoParcelas ?? 1)
  const precisaForma = temPecas || (temServico && recebida)
  const total = ordem.total + impostos

  async function confirmar() {
    setEntregando(true)
    try {
      const entregue = await entregarOrdem(ordem.id, {
        formaPagamento: precisaForma ? forma : null,
        parcelas,
        impostosSomados: impostos,
        // Venda a prazo não recebe nada na hora.
        maoDeObraRecebida: temServico && recebida && !escolhida?.aPrazo,
        vencimento: vencimento || null,
      })
      toast.success(
        entregue.pedidoId
          ? `Ordem entregue. Peças no pedido de venda ${formatarCodigo(entregue.pedidoId)}.`
          : 'Ordem entregue.',
      )
      // A entrega já valeu: se uma nota falhar, ela pode ser emitida depois pela ficha da ordem.
      try {
        if (comNfe && entregue.pedidoId) {
          await emitirNfeDe('vendas', entregue.pedidoId, {})
          toast.success('NF-e das peças emitida em simulação.')
        }
      } catch {
        // O http.ts já mostrou o aviso.
      }
      try {
        if (comNfse) {
          await emitirNfseDaOrdem(ordem.id)
          toast.success('NFS-e do serviço emitida em simulação.')
        }
      } catch {
        // O http.ts já mostrou o aviso.
      }
      aoEntregar()
    } catch {
      // O http.ts já mostrou o aviso.
      setEntregando(false)
    }
  }

  return (
    <Confirmacao
      aberto
      titulo={`Entregar a ordem ${formatarCodigo(ordem.id)}`}
      mensagem={
        ordem.total === 0
          ? `Nada a cobrar de ${ordem.cliente}. A ordem fica como entregue e não muda mais.`
          : `${ordem.cliente} paga ${formatarMoeda(total)}.${temPecas ? ' As peças saem do estoque como em um pedido de venda.' : ''} Depois disso a ordem não muda mais.`
      }
      textoConfirmar="Entregar"
      carregando={entregando || calculando}
      bloqueado={falhou || (precisaForma && !forma)}
      aoCancelar={aoCancelar}
      aoConfirmar={() => void confirmar()}
    >
      {ordem.total > 0 && (
        <div className="flex flex-col gap-3">
          <ul className="text-sm">
            {temPecas && <li>Peças: {formatarMoeda(ordem.totalPecas + impostos)}</li>}
            {impostos > 0 && <li>Dentro das peças, {formatarMoeda(impostos)} de impostos somados.</li>}
            {temServico && <li>Mão de obra: {formatarMoeda(ordem.valorServico)}</li>}
          </ul>
          {temServico && !escolhida?.aPrazo && (
            <CaixaMarcar
              rotulo="Mão de obra recebida agora"
              dica="Desmarcada, fica em aberto em Baixa a receber."
              checked={recebida}
              onChange={(evento) => setRecebida(evento.target.checked)}
            />
          )}
          {temServico && (!recebida || escolhida?.aPrazo) && (
            <Campo
              rotulo="Vencimento da mão de obra"
              type="date"
              dica="Sem data, vence hoje."
              value={vencimento}
              onChange={(evento) => setVencimento(evento.target.value)}
            />
          )}
          {precisaForma && (
            <Selecao
              rotulo="Forma de pagamento"
              textoVazio="Escolha"
              required
              // Sem peças, o pagamento é uma baixa, que não aceita venda a prazo.
              opcoes={formas
                .filter((outra) => outra.ativo && (temPecas || !outra.aPrazo))
                .map((outra) => ({ valor: outra.codigo, texto: outra.nome }))}
              value={forma}
              onChange={(evento) => setForma(evento.target.value)}
            />
          )}
          {temPecas && (escolhida?.maximoParcelas ?? 1) > 1 && (
            <Selecao
              rotulo="Parcelas das peças"
              opcoes={Array.from({ length: escolhida!.maximoParcelas }, (_, i) => ({
                valor: String(i + 1),
                texto: `${i + 1}x`,
              }))}
              value={String(parcelas)}
              onChange={(evento) => setParcelas(Number(evento.target.value))}
            />
          )}
          {temPecas && notas?.nfe && (
            <CaixaMarcar rotulo="Emitir a NF-e das peças" checked={comNfe} onChange={(e) => setComNfe(e.target.checked)} />
          )}
          {temServico && notas?.nfse && (
            <CaixaMarcar rotulo="Emitir a NFS-e do serviço" checked={comNfse} onChange={(e) => setComNfse(e.target.checked)} />
          )}
          {falhou && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Os impostos não foram calculados. Feche e tente de novo.
            </p>
          )}
        </div>
      )}
    </Confirmacao>
  )
}
