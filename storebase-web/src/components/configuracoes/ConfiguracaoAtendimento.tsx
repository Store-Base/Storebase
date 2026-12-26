import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarAtendimento } from '../../services/atendimento'
import type { ConfiguracaoAtendimento as Configuracao } from '../../types'
import { AreaTexto, Botao, CaixaMarcar, Campo } from '../ui'

const ALERTAS = [
  ['alertaReceber', 'Contas a receber vencidas e vencendo'],
  ['alertaPagar', 'Contas a pagar vencidas e vencendo'],
  ['alertaEstoque', 'Estoque crítico e baixo'],
  ['alertaOrcamentos', 'Orçamentos perto de vencer'],
  ['alertaOrdens', 'Ordens de serviço atrasadas e prontas'],
] as const

const MENSAGENS = [
  ['mensagemOrcamento', 'Mensagem do orçamento'],
  ['mensagemVenda', 'Mensagem do comprovante'],
  ['mensagemOrdem', 'Mensagem da ordem de serviço'],
  ['mensagemCobranca', 'Mensagem de cobrança'],
  ['mensagemPedido', 'Mensagem do pedido de compra'],
] as const

/** Os alertas ficam na aba Geral, e as mensagens, na aba Clientes. As duas gravam o mesmo registro. */
export function ConfiguracaoAtendimento({
  inicial,
  parte,
}: {
  inicial: Configuracao
  parte: 'alertas' | 'mensagens'
}) {
  const [dados, setDados] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo(dados)
  const mudar = <C extends keyof Configuracao>(campo: C, valor: Configuracao[C]) =>
    setDados((atuais) => ({ ...atuais, [campo]: valor }))

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarAtendimento(dados)
      marcarSalvo()
      toast.success(parte === 'alertas' ? 'Alertas salvos.' : 'Mensagens salvas.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <form onSubmit={salvar} className="flex flex-col gap-4">
      {parte === 'alertas' ? (
        <>
          <fieldset>
            <legend className="text-sm text-texto-suave">Alertas que aparecem no Dashboard</legend>
            {ALERTAS.map(([campo, rotulo]) => (
              <CaixaMarcar
                key={campo}
                rotulo={rotulo}
                checked={dados[campo]}
                onChange={(evento) => mudar(campo, evento.target.checked)}
              />
            ))}
          </fieldset>
          <div className="grid gap-4 sm:grid-cols-2">
            <Campo
              rotulo="Avisar contas com antecedência de (dias)"
              type="number"
              min={0}
              max={90}
              required
              value={String(dados.diasContas)}
              onChange={(evento) => mudar('diasContas', Number(evento.target.value))}
            />
            <Campo
              rotulo="Avisar orçamentos com antecedência de (dias)"
              type="number"
              min={0}
              max={90}
              required
              value={String(dados.diasOrcamentos)}
              onChange={(evento) => mudar('diasOrcamentos', Number(evento.target.value))}
            />
          </div>
        </>
      ) : (
        <>
          <p className="text-sm text-texto-suave">
            Nas mensagens, {'{cliente}'}, {'{numero}'}, {'{total}'} e {'{empresa}'} são trocados pelos dados
            do documento. A cobrança aceita também {'{vencimento}'}, e o pedido usa {'{fornecedor}'}.
          </p>
          {MENSAGENS.map(([campo, rotulo]) => (
            <AreaTexto
              key={campo}
              rotulo={rotulo}
              rows={2}
              maxLength={1000}
              required
              value={dados[campo]}
              onChange={(evento) => mudar(campo, evento.target.value)}
            />
          ))}
        </>
      )}
      <Botao type="submit" className="self-start" carregando={salvando}>
        Salvar
      </Botao>
    </form>
  )
}
