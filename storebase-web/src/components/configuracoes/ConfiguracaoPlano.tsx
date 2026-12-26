import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarAutomaticos } from '../../services/plano'
import type { SituacaoAutomatica, TiposAutomaticos } from '../../types/plano'
import { SelecaoTipo } from '../plano/SelecaoTipo'
import { Botao } from '../ui'

const SITUACOES: [SituacaoAutomatica, string][] = [
  ['vendaVista', 'Venda à vista'],
  ['vendaPrazo', 'Venda a prazo'],
  ['devolucao', 'Devolução de pedido de venda'],
  ['custoVendido', 'Custo dos produtos vendidos'],
  ['compraMercadoria', 'Compra de mercadoria (entrada por nota)'],
  ['servico', 'Mão de obra de ordem de serviço'],
  ['contaReceber', 'Débito lançado à mão'],
  ['contaPagar', 'Conta a pagar lançada à mão'],
  ['jurosRecebidos', 'Juros recebidos na baixa'],
  ['descontoConcedido', 'Desconto dado no recebimento'],
  ['jurosPagos', 'Juros pagos na baixa'],
  ['descontoObtido', 'Desconto ganho no pagamento'],
]

export function ConfiguracaoPlano({ inicial }: { inicial: TiposAutomaticos }) {
  const [automaticos, setAutomaticos] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo(automaticos)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarAutomaticos(automaticos)
      marcarSalvo()
      toast.success('Tipos automáticos gravados.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <form onSubmit={enviar} className="flex flex-col gap-4">
      <p className="text-sm text-texto-suave">
        O tipo que cada lançamento recebe quando ninguém escolhe outro. Os tipos são criados em
        Plano de contas.
      </p>
      <div className="grid items-start gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {SITUACOES.map(([situacao, nome]) => (
          <SelecaoTipo
            key={situacao}
            rotulo={nome}
            textoVazio="Escolha"
            required
            valor={automaticos.tipos[situacao]}
            aoMudar={(id) =>
              id !== null &&
              setAutomaticos({ ...automaticos, tipos: { ...automaticos.tipos, [situacao]: id } })
            }
          />
        ))}
      </div>
      <h3 className="font-semibold">Por forma de pagamento do pedido de venda</h3>
      <div className="grid items-start gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {automaticos.formas.map((forma) => (
          <SelecaoTipo
            key={forma.forma}
            rotulo={forma.nome}
            textoVazio={forma.aPrazo ? 'O da venda a prazo' : 'O da venda à vista'}
            valor={forma.planoContaId}
            aoMudar={(planoContaId) =>
              setAutomaticos({
                ...automaticos,
                formas: automaticos.formas.map((outra) =>
                  outra.forma === forma.forma ? { ...outra, planoContaId } : outra,
                ),
              })
            }
          />
        ))}
      </div>
      <div>
        <Botao type="submit" carregando={salvando}>
          Salvar tipos automáticos
        </Botao>
      </div>
    </form>
  )
}
