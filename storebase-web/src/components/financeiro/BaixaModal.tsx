import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import { useConsulta } from '../../hooks/useConsulta'
import { opcoesDeConta } from '../../services/bancos'
import { dataIso } from '../../utils/datas'
import { darBaixa, type Lado } from '../../services/financeiro'
import { type Conta, descreverConta, distribuir, somarSaldos } from '../../utils/financeiro'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, Campo, Modal, Selecao } from '../ui'

/**
 * Paga as contas escolhidas, inteiras ou em parte. Com várias, o valor quita primeiro as que vencem
 * antes. Juros e desconto são só com uma conta.
 */
export function BaixaModal({
  lado,
  contas,
  aoFechar,
  aoBaixar,
}: {
  lado: Lado
  contas: (Conta & { pessoa: string })[]
  aoFechar: () => void
  aoBaixar: () => void
}) {
  const idForm = useId()
  const { formas } = useFormasPagamento()
  const imediatas = formas.filter(({ ativo, aPrazo }) => ativo && !aPrazo)
  const unica = contas.length === 1 ? contas[0] : null
  const [forma, setForma] = useState('DINHEIRO')
  const saldo = somarSaldos(contas)
  const { dados: bancos } = useConsulta(opcoesDeConta)
  const [contaBancariaId, setContaBancariaId] = useState('')
  const [hoje] = useState(() => dataIso(new Date()))
  const [data, setData] = useState(hoje)
  // Só o pagamento aceita outra data, e o dinheiro sai do caixa aberto, sempre hoje.
  const aceitaData = lado === 'pagar' && forma !== 'DINHEIRO'
  const erroData = aceitaData && (!data || data > hoje) ? 'Informe uma data até hoje.' : undefined
  const [valor, setValor] = useState(saldo.toFixed(2))
  const [juros, setJuros] = useState('')
  const [desconto, setDesconto] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const total =
    (Math.round(Number(valor) * 100) +
      Math.round(Number(juros) * 100) -
      Math.round(Number(desconto) * 100)) /
    100
  const erroValor = !(Number(valor) > 0 && Number(valor) <= saldo)
    ? `Informe de R$ 0,01 a ${formatarMoeda(saldo)}.`
    : undefined
  const partes = distribuir(contas, erroValor ? saldo : Number(valor))
  const resta = erroValor ? 0 : (Math.round(saldo * 100) - Math.round(Number(valor) * 100)) / 100
  const formaValida = imediatas.some(({ codigo }) => codigo === forma)
  const verbo = lado === 'receber' ? 'Receber' : 'Pagar'

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (erroValor || erroData || !formaValida || total < 0) return
    setSalvando(true)
    try {
      await darBaixa(lado, {
        formaPagamento: forma,
        contaBancariaId: forma === 'DINHEIRO' ? null : Number(contaBancariaId) || null,
        data: aceitaData && data !== hoje ? data : undefined,
        itens: unica
          ? [
              {
                contaId: unica.id,
                valor: Number(valor),
                juros: Number(juros) || 0,
                desconto: Number(desconto) || 0,
              },
            ]
          : [...partes].map(([contaId, parte]) => ({ contaId, valor: parte })),
      })
      toast.success(lado === 'receber' ? 'Recebimento registrado.' : 'Pagamento registrado.')
      aoBaixar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={lado === 'receber' ? 'Baixa a receber' : 'Baixa a pagar'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {verbo} {formatarMoeda(Math.max(total, 0))}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <ul className="max-h-48 overflow-y-auto rounded-md border border-borda text-sm">
          {contas.map((conta) => (
            <li
              key={conta.id}
              className="flex justify-between gap-4 border-b border-borda px-3 py-2 last:border-0"
            >
              <span>
                <span className="font-medium">{conta.pessoa}</span>
                {conta.pessoa && ', '}
                {descreverConta(conta)}
              </span>
              <span className="shrink-0 text-right tabular-nums">
                {formatarMoeda(conta.saldo)}
                {!unica && (partes.get(conta.id) ?? 0) < conta.saldo && (
                  <span className="block text-texto-suave">
                    {lado === 'receber' ? 'recebe' : 'paga'} {formatarMoeda(partes.get(conta.id) ?? 0)}
                  </span>
                )}
              </span>
            </li>
          ))}
        </ul>
        <Selecao
          rotulo="Forma de pagamento"
          opcoes={imediatas.map(({ codigo, nome }) => ({ valor: codigo, texto: nome }))}
          value={forma}
          onChange={(evento) => setForma(evento.target.value)}
          erro={tentou && !formaValida ? 'Escolha a forma de pagamento.' : undefined}
          dica="Em dinheiro, o valor entra na conta do caixa aberto."
        />
        {forma !== 'DINHEIRO' && !!bancos?.length && (
          <Selecao
            rotulo={lado === 'receber' ? 'Entra na conta' : 'Sai da conta'}
            textoVazio="A da forma de pagamento"
            opcoes={bancos.map((c) => ({ valor: String(c.id), texto: c.apelido }))}
            value={contaBancariaId}
            onChange={(evento) => setContaBancariaId(evento.target.value)}
          />
        )}
        {aceitaData && (
          <Campo
            rotulo="Data do pagamento"
            type="date"
            max={hoje}
            value={data}
            onChange={(evento) => setData(evento.target.value)}
            erro={tentou ? erroData : undefined}
            dica="O sistema só registra: o pagamento em si é feito no banco."
          />
        )}
        <div className="grid gap-4 sm:grid-cols-3">
          <Campo
            rotulo="Valor (R$)"
            type="number"
            step="0.01"
            min={0.01}
            inputMode="decimal"
            value={valor}
            onChange={(evento) => setValor(evento.target.value)}
            erro={tentou ? erroValor : undefined}
          />
          {unica && (
            <>
              <Campo
                rotulo="Juros e multa (R$)"
                type="number"
                step="0.01"
                min={0}
                inputMode="decimal"
                value={juros}
                onChange={(evento) => setJuros(evento.target.value)}
              />
              <Campo
                rotulo="Desconto (R$)"
                type="number"
                step="0.01"
                min={0}
                inputMode="decimal"
                value={desconto}
                onChange={(evento) => setDesconto(evento.target.value)}
                erro={total < 0 ? 'Maior que o valor.' : undefined}
              />
            </>
          )}
        </div>
        {resta > 0 && (
          <p role="status" className="text-sm text-texto-suave">
            Pagamento parcial: ficam {formatarMoeda(resta)} em aberto.
          </p>
        )}
      </form>
    </Modal>
  )
}
