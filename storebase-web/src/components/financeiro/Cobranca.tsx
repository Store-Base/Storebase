import { useAuth } from '../../hooks/useAuth'
import { buscarEmitente } from '../../services/emitente'
import { http } from '../../services/http'
import type { Cliente } from '../../types'
import { type Conta, descreverConta } from '../../utils/financeiro'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { numeroWhatsApp } from '../../utils/whatsapp'
import { MensagemModal } from '../envio/MensagemModal'

/** O lembrete de uma parcela em aberto, com um PDF de uma página para anexar. */
export function Cobranca({
  conta,
  clienteId,
  aoFechar,
}: {
  conta: Conta & { pessoa: string }
  clienteId: number
  aoFechar: () => void
}) {
  const { sessao } = useAuth()
  const numero = formatarCodigo(conta.id)
  const total = formatarMoeda(conta.saldo)
  const vencimento = formatarData(conta.vencimento)

  async function contato() {
    const cliente = await http
      .get<Cliente>(`/clientes/${clienteId}`, { erroNaTela: true })
      .then((resposta) => resposta.data)
      .catch(() => null)
    return { nome: conta.pessoa, email: cliente?.email ?? '', whatsapp: numeroWhatsApp(cliente) }
  }

  async function gerar() {
    const [emitente, { gerarRelatorio }] = await Promise.all([
      buscarEmitente(),
      import('../../utils/pdf/relatorio'),
    ])
    return gerarRelatorio(
      {
        titulo: `Cobrança ${numero}`,
        recorte: `Para ${conta.pessoa}`,
        indicadores: [
          { nome: 'Valor em aberto', valor: total },
          { nome: 'Vencimento', valor: vencimento },
        ],
        secoes: [
          {
            titulo: 'Conta',
            colunas: [{ titulo: 'Descrição' }, { titulo: 'Vencimento' }, { titulo: 'Em aberto', numerica: true }],
            linhas: [[descreverConta(conta), vencimento, total]],
          },
        ],
      },
      { emitente, emissor: sessao?.nome ?? '' },
    )
  }

  return (
    <MensagemModal
      titulo={`Cobrança de ${conta.pessoa}`}
      assunto={`Cobrança ${numero}, vencimento ${vencimento}`}
      modelo="mensagemCobranca"
      valores={{ numero, total, vencimento }}
      chaveNome="cliente"
      arquivo={`cobranca-${numero}`}
      contato={contato}
      gerar={gerar}
      aoFechar={aoFechar}
    />
  )
}
