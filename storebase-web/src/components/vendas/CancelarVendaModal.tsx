import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useAuth } from '../../hooks/useAuth'
import { useCaixaAberto } from '../../hooks/useCaixaAberto'
import { cancelarVenda } from '../../services/vendas'
import type { Venda } from '../../types'
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { SenhaGerente } from '../autorizacao/SenhaGerente'
import { EscolhaFormaDevolucao } from '../caixa/EscolhaFormaDevolucao'
import { AreaTexto, Botao, Modal } from '../ui'

export function CancelarVendaModal({
  venda,
  aoFechar,
  aoCancelar,
}: {
  venda: Venda
  aoFechar: () => void
  /** Depois de cancelada. */
  aoCancelar: () => void
}) {
  const idForm = useId()
  const caixaAberto = useCaixaAberto()
  const [motivo, setMotivo] = useState('')
  const [forma, setForma] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const administrador = useAuth().sessao?.cargo === 'ADMINISTRADOR'
  const [pedindoSenha, setPedindoSenha] = useState(false)
  const pago = venda.total - venda.creditoUsado
  const comDinheiro = pago > 0

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!motivo.trim()) return
    if (administrador) void cancelar()
    else setPedindoSenha(true)
  }

  async function cancelar(autorizacaoId?: number) {
    setSalvando(true)
    try {
      await cancelarVenda(venda.id, {
        motivo: motivo.trim(),
        formaDevolucao: (caixaAberto && comDinheiro && forma) || undefined,
        autorizacaoId,
      })
      toast.success(`Pedido de venda ${formatarCodigo(venda.id)} cancelado.`)
      aoCancelar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="pequena"
      titulo={`Cancelar pedido de venda ${formatarCodigo(venda.id)}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Voltar
          </Botao>
          <Botao type="submit" form={idForm} variante="perigo" carregando={salvando}>
            Cancelar pedido de venda
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <p className="text-sm">
          Os itens voltam ao estoque, e o pedido de venda sai dos relatórios, mas continua na lista como
          cancelada. O cancelamento não pode ser desfeito.
          {comDinheiro &&
            ` Entregue ${formatarMoeda(pago)} ao cliente: o sistema registra, mas não faz o PIX nem o estorno do cartão.`}
          {venda.creditoUsado > 0 &&
            ` O crédito usado, de ${formatarMoeda(venda.creditoUsado)}, volta para o saldo do cliente.`}
        </p>
        <AreaTexto
          rotulo="Motivo"
          required
          maxLength={255}
          rows={2}
          value={motivo}
          erro={tentou && !motivo.trim() ? 'Informe o motivo.' : undefined}
          onChange={(evento) => setMotivo(evento.target.value)}
        />
        {caixaAberto && comDinheiro && (
          <EscolhaFormaDevolucao
            formaDaVenda={venda.formaPagamento}
            valor={forma}
            aoMudar={setForma}
          />
        )}
      </form>
      {pedindoSenha && (
        <SenhaGerente
          pedido={{ acao: 'CANCELAR_VENDA', vendaId: venda.id }}
          descricao={`Cancelar o pedido de venda ${formatarCodigo(venda.id)}, de ${formatarMoeda(venda.total)}`}
          motivoInicial={motivo.trim()}
          aoFechar={() => setPedindoSenha(false)}
          aoAutorizar={(autorizacao) => {
            setPedindoSenha(false)
            void cancelar(autorizacao.id)
          }}
        />
      )}
    </Modal>
  )
}
