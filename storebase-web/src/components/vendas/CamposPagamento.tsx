import { useId } from 'react'
import type { Divisao } from '../../hooks/useDivisao'
import type { Desconto } from '../../hooks/useDesconto'
import type { Cartoes } from '../../hooks/useCartoes'
import type { Pagamento } from '../../hooks/usePagamento'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, CaixaMarcar, Campo, Selecao } from '../ui'
import { CamposCartao } from './CamposCartao'
import { CampoDesconto } from './CampoDesconto'
import { PagamentoDividido } from './PagamentoDividido'

interface CamposPagamentoProps {
  desconto: Desconto
  pagamento: Pagamento
  mostrarErros: boolean
  /** Só na venda: o orçamento não divide nem dá troco. */
  divisao?: Divisao
  cartoes?: Cartoes
}

export function CamposPagamento({
  desconto,
  pagamento,
  mostrarErros,
  divisao,
  cartoes,
}: CamposPagamentoProps) {
  const {
    campos,
    formas,
    maximoParcelas,
    erros,
    mudarForma,
    setParcelas,
    setTaxa,
    saldoCredito,
    maximoCredito,
    soCredito,
    setCredito,
  } = pagamento
  const idDesconto = useId()
  const aPrazo = formas.find(({ codigo, aPrazo }) => codigo === campos.forma && aPrazo)

  return (
    <>
      {!desconto.porItem && (
        <div className="flex flex-col gap-1">
          <label htmlFor={idDesconto} className="text-sm font-medium">
            Desconto no total
          </label>
          <CampoDesconto
            id={idDesconto}
            nome="Desconto no total"
            valor={desconto.digitado}
            emPercentual={desconto.emPercentual}
            // O limite da categoria aparece logo, sem esperar a pessoa finalizar.
            erro={mostrarErros || desconto.digitado ? desconto.erro : undefined}
            dica={
              desconto.emPercentual && desconto.valor > 0
                ? `Equivale a ${formatarMoeda(desconto.valor)}.`
                : undefined
            }
            aoMudar={desconto.setDigitado}
            aoMudarEmPercentual={desconto.mudarEmPercentual}
          />
        </div>
      )}
      {saldoCredito > 0 && (
        <div className="flex items-start gap-2">
          <div className="flex-1">
            <Campo
              rotulo="Usar crédito do cliente (R$)"
              type="number"
              min={0}
              step={0.01}
              inputMode="decimal"
              value={campos.credito}
              onChange={(evento) => setCredito(evento.target.value)}
              erro={erros.credito}
              dica={`Saldo: ${formatarMoeda(saldoCredito)}`}
            />
          </div>
          <Botao
            variante="secundario"
            className="mt-6"
            onClick={() => setCredito(String(maximoCredito))}
          >
            Usar tudo
          </Botao>
        </div>
      )}
      {soCredito ? (
        <p className="text-sm text-texto-suave">
          O crédito cobre o pedido de venda inteiro. Não há outra forma de pagamento.
        </p>
      ) : (
        <>
          {divisao && formas.filter(({ aPrazo, ativo }) => !aPrazo && ativo).length > 1 && (
            <CaixaMarcar
              rotulo="Dividir em mais de uma forma"
              checked={divisao.partes !== undefined}
              onChange={(evento) => {
                if (!evento.target.checked) {
                  divisao.setPartes(undefined)
                  return
                }
                const aVista = formas.filter(({ aPrazo, ativo }) => !aPrazo && ativo)
                const primeira = aVista.find(({ codigo }) => codigo === campos.forma) ?? aVista[0]
                const segunda = aVista.find(({ codigo }) => codigo !== primeira.codigo)!
                setParcelas(1)
                divisao.setPartes([
                  { forma: primeira.codigo, valor: '' },
                  { forma: segunda.codigo, valor: '' },
                ])
              }}
            />
          )}
          {divisao?.partes ? (
            <PagamentoDividido divisao={divisao} formas={formas} mostrarErros={mostrarErros} />
          ) : (
            <>
          <Selecao
            rotulo="Forma de pagamento"
            opcoes={formas.map(({ codigo, nome, ativo }) => ({
              valor: codigo,
              texto: ativo ? nome : `${nome} (desativada)`,
            }))}
            value={campos.forma}
            onChange={(evento) => mudarForma(evento.target.value)}
            dica={
              aPrazo
                ? `Vira conta a receber, com a primeira parcela em ${aPrazo.diasPrazo} dias.`
                : undefined
            }
          />
          <Selecao
            rotulo="Condição de pagamento"
            opcoes={Array.from({ length: maximoParcelas }, (_, i) => ({
              valor: String(i + 1),
              texto: i === 0 ? 'À vista' : `${i + 1}x`,
            }))}
            disabled={maximoParcelas === 1}
            dica={maximoParcelas === 1 ? 'Esta forma de pagamento não parcela.' : undefined}
            value={String(campos.parcelas)}
            onChange={(evento) => setParcelas(Number(evento.target.value))}
          />
          {campos.parcelas > 1 && (
            <Campo
              rotulo="Juros por parcela (%)"
              type="number"
              min={0}
              step={0.01}
              inputMode="decimal"
              value={campos.taxa}
              onChange={(evento) => setTaxa(evento.target.value)}
              erro={mostrarErros ? erros.taxa : undefined}
            />
          )}
            </>
          )}
          {cartoes && (
            <CamposCartao
              cartoes={cartoes}
              nomeForma={(codigo) => formas.find((f) => f.codigo === codigo)?.nome ?? codigo}
            />
          )}
          {divisao && divisao.emDinheiro > 0 && (
            <>
              <Campo
                rotulo="Valor recebido em dinheiro (R$, opcional)"
                type="number"
                min={0}
                step={0.01}
                inputMode="decimal"
                value={divisao.recebido}
                onChange={(evento) => divisao.setRecebido(evento.target.value)}
                erro={divisao.erroRecebido}
              />
              {divisao.troco !== undefined && (
                <p role="status" className="text-2xl font-bold tabular-nums">
                  Troco {formatarMoeda(divisao.troco)}
                </p>
              )}
            </>
          )}
        </>
      )}
    </>
  )
}
