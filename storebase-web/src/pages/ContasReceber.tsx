import { TelaDeBaixa } from '../components/financeiro/TelaDeBaixa'
import { useConsulta } from '../hooks/useConsulta'
import { listarContasReceber } from '../services/financeiro'
import { formatarCodigo } from '../utils/formatadores'

export function ContasReceber() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarContasReceber)
  const contas = (dados ?? []).map((conta) => ({
    ...conta,
    pessoa: conta.cliente,
    origem: [
      conta.vendaId ? '' : 'Débito lançado',
      conta.faturaId ? `Fatura ${formatarCodigo(conta.faturaId)}` : '',
    ]
      .filter(Boolean)
      .join(', '),
    // A conta de venda se desfaz pela própria venda.
    podeCancelar:
      !conta.cancelada && !conta.vendaId && !conta.faturaId && conta.valorPago === 0,
  }))

  return (
    <TelaDeBaixa
      lado="receber"
      contas={contas}
      carregando={carregando}
      falhou={falhou}
      recarregar={recarregar}
    />
  )
}
