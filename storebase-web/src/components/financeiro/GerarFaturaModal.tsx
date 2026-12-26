import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { gerarFatura, listarContasReceber } from '../../services/financeiro'
import { descreverConta, erroVencimento, porPedido, somarSaldos } from '../../utils/financeiro'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { CampoCliente, type ClienteEscolhido } from '../clientes/CampoCliente'
import { Botao, Campo, Modal } from '../ui'

/** Fecha os pedidos e débitos escolhidos de um cliente em uma cobrança só. O pedido entra inteiro ou fica fora. */
export function GerarFaturaModal({
  aoFechar,
  aoGerar,
}: {
  aoFechar: () => void
  aoGerar: () => void
}) {
  const idForm = useId()
  const { dados } = useConsulta(listarContasReceber)
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(null)
  const [fora, setFora] = useState<number[]>([])
  const [vencimento, setVencimento] = useState('')
  const [observacao, setObservacao] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const abertas = (dados ?? []).filter(
    (conta) => conta.clienteId === cliente?.id && conta.saldo > 0 && !conta.faturaId,
  )
  const escolhidas = abertas.filter(({ id }) => !fora.includes(id))
  const grupos = porPedido(abertas)
  const pedidos = porPedido(escolhidas).filter(({ vendaId }) => vendaId !== null).length

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!cliente || escolhidas.length === 0 || erroVencimento(vencimento)) return
    setSalvando(true)
    try {
      await gerarFatura({
        clienteId: cliente.id,
        contas: escolhidas.map(({ id }) => id),
        vencimento,
        observacao: observacao.trim() || null,
      })
      toast.success(`Fatura de ${cliente.nome} gerada.`)
      aoGerar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo="Nova fatura: fechar pedidos"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Gerar fatura de {formatarMoeda(somarSaldos(escolhidas))}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <CampoCliente
          required
          cliente={cliente}
          aoMudar={(escolhido) => {
            setCliente(escolhido)
            setFora([])
          }}
          erro={tentou && !cliente ? 'Escolha o cliente.' : undefined}
        />
        {cliente &&
          (abertas.length === 0 ? (
            <p className="text-sm text-texto-suave">
              Este cliente não tem pedido nem conta em aberto fora de fatura.
            </p>
          ) : (
            <fieldset>
              <legend className="mb-1 text-sm font-medium">
                O que entra: {pedidos} pedido(s) e {escolhidas.length} conta(s)
              </legend>
              <ul className="max-h-56 overflow-y-auto rounded-md border border-borda text-sm">
                {grupos.map((grupo) => {
                  const ids = grupo.contas.map(({ id }) => id)
                  const [primeira] = grupo.contas
                  const nome =
                    grupo.vendaId === null
                      ? descreverConta(primeira)
                      : `Pedido ${formatarCodigo(grupo.vendaId)}${ids.length > 1 ? `, ${ids.length} parcelas` : ''}`
                  return (
                    <li key={grupo.chave} className="border-b border-borda last:border-0">
                      <label className="flex cursor-pointer items-center gap-2 px-3 py-2">
                        <input
                          type="checkbox"
                          className="size-4 shrink-0 accent-primaria"
                          checked={!ids.some((id) => fora.includes(id))}
                          onChange={(evento) =>
                            setFora(
                              evento.target.checked
                                ? fora.filter((id) => !ids.includes(id))
                                : [...fora, ...ids],
                            )
                          }
                        />
                        <span className="flex-1">
                          {nome}, vence em {formatarData(primeira.vencimento)}
                        </span>
                        <span className="tabular-nums">{formatarMoeda(somarSaldos(grupo.contas))}</span>
                      </label>
                    </li>
                  )
                })}
              </ul>
            </fieldset>
          ))}
        <Campo
          rotulo="Vencimento da fatura"
          type="date"
          required
          value={vencimento}
          onChange={(evento) => setVencimento(evento.target.value)}
          erro={tentou ? erroVencimento(vencimento) : undefined}
        />
        <Campo
          rotulo="Observação"
          maxLength={500}
          value={observacao}
          onChange={(evento) => setObservacao(evento.target.value)}
        />
      </form>
    </Modal>
  )
}
