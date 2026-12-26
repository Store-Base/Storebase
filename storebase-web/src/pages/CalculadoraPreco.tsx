import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { BuscaProduto } from '../components/produtos/BuscaProduto'
import { Botao, Campo, Cartao, Confirmacao, Indicadores, Selecao } from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { aplicarPreco, listarTaxas } from '../services/precos'
import type { Produto } from '../types'
import { formatarMoeda } from '../utils/formatadores'
import { formatarPercentual, lerNumero } from '../utils/numeros'
import { taxaDe } from '../utils/simulacao'

const centavos = (valor: number) => Math.round(valor * 100) / 100

export default function CalculadoraPreco() {
  const [produto, setProduto] = useState<Produto>()
  const [custo, setCusto] = useState('')
  const [margem, setMargem] = useState('30')
  const [imposto, setImposto] = useState('0')
  const [cartao, setCartao] = useState('0')
  const [outras, setOutras] = useState('0')
  const [precoDigitado, setPrecoDigitado] = useState('')
  const [confirmando, setConfirmando] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const { dados: operadoras } = useConsulta(useCallback(() => listarTaxas(), []))
  const { pode } = useAcesso()
  const podeAplicar = pode('/produtos') || pode('/produtos/reajuste')

  const vCusto = lerNumero(custo)
  const percentuais = [imposto, cartao, outras].map(lerNumero)
  const vMargem = lerNumero(margem)
  const despesas = percentuais.every((v) => v !== null) ? percentuais.reduce((s, v) => s + v!, 0) : null
  const sobra = despesas !== null && vMargem !== null ? 100 - despesas - vMargem : null
  const sugerido = vCusto !== null && vCusto > 0 && sobra !== null && sobra > 0 ? centavos((vCusto * 100) / sobra) : null
  const informado = lerNumero(precoDigitado)
  /** O digitado manda; vazio, vale o sugerido. */
  const preco = precoDigitado.trim() ? informado : sugerido
  const conta =
    preco && vCusto !== null && despesas !== null
      ? (() => {
          const descontos = centavos((preco * despesas) / 100)
          const lucro = centavos(preco - vCusto - descontos)
          return { descontos, lucro, margem: (lucro / preco) * 100 }
        })()
      : null

  function percentual(rotulo: string, valor: string, mudar: (v: string) => void, dica?: string) {
    return (
      <Campo
        rotulo={rotulo}
        inputMode="decimal"
        value={valor}
        onChange={(e) => mudar(e.target.value)}
        erro={lerNumero(valor) === null ? 'Informe um número, zero ou maior.' : undefined}
        dica={dica}
      />
    )
  }

  async function aplicar() {
    setSalvando(true)
    try {
      await aplicarPreco(produto!.id, preco!)
      toast.success(`Preço de ${produto!.nome} alterado para ${formatarMoeda(preco!)}.`)
      setProduto({ ...produto!, precoVenda: preco! })
      setConfirmando(false)
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <div className="grid items-start gap-4 lg:grid-cols-2">
      <Cartao titulo="Custo e percentuais">
        <div className="flex flex-col gap-4">
          <BuscaProduto
            rotulo="Partir de um produto (opcional)"
            aoEscolher={(escolhido) => {
              setProduto(escolhido)
              setCusto(String(escolhido.custo))
              setPrecoDigitado('')
            }}
          />
          {produto && (
            <p className="text-sm">
              <strong>{produto.nome}</strong>: hoje a {formatarMoeda(produto.precoVenda)}, custo{' '}
              {formatarMoeda(produto.custo)}.
            </p>
          )}
          <Campo rotulo="Custo (R$)" inputMode="decimal" value={custo} onChange={(e) => setCusto(e.target.value)} />
          <div className="grid gap-4 sm:grid-cols-2">
            {percentual('Margem desejada (%)', margem, setMargem, 'Quanto do preço deve sobrar de lucro.')}
            {percentual('Impostos (%)', imposto, setImposto, 'Sobre o preço. Confira com o contador.')}
            {percentual('Taxa do cartão (%)', cartao, setCartao)}
            {percentual('Outras despesas (%)', outras, setOutras, 'Comissão, embalagem, frete...')}
          </div>
          {operadoras && operadoras.length > 0 && (
            <Selecao
              rotulo="Usar a taxa de uma maquininha"
              textoVazio="Escolha para preencher a taxa do cartão"
              value=""
              opcoes={operadoras.flatMap((o) =>
                [
                  ['DEBITO', 1, 'débito'],
                  ['CREDITO', 1, 'crédito à vista'],
                  ['CREDITO', 6, 'crédito em 6x'],
                  ['CREDITO', 12, 'crédito em 12x'],
                ].map(([modalidade, parcelas, nome]) => {
                  const { taxa } = taxaDe(o.taxas, String(modalidade), '', Number(parcelas))
                  return {
                    valor: `${o.id}:${modalidade}:${parcelas}:${taxa}`,
                    texto: `${o.nome}, ${nome}: ${formatarPercentual(taxa)}`,
                  }
                }),
              )}
              onChange={(e) => setCartao(e.target.value.split(':')[3] ?? '0')}
            />
          )}
        </div>
      </Cartao>

      <Cartao titulo="Resultado">
        <div className="flex flex-col gap-4">
          {sobra !== null && sobra <= 0 && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              A margem e as despesas somam 100% ou mais: nenhum preço fecha essa conta.
            </p>
          )}
          <Campo
            rotulo="Preço que você quer testar (R$)"
            inputMode="decimal"
            placeholder={sugerido ? `Sugerido: ${formatarMoeda(sugerido)}` : 'Informe o custo'}
            value={precoDigitado}
            onChange={(e) => setPrecoDigitado(e.target.value)}
            dica="Vazio usa o preço sugerido. Digite outro para ver quanto sobra."
          />
          {conta ? (
            <>
              <Indicadores
                itens={[
                  { nome: precoDigitado.trim() ? 'Preço testado' : 'Preço sugerido', valor: formatarMoeda(preco!) },
                  { nome: 'Lucro por unidade', valor: formatarMoeda(conta.lucro) },
                  { nome: 'Margem', valor: formatarPercentual(centavos(conta.margem)) },
                ]}
              />
              <p className="text-sm text-texto-suave">
                {formatarMoeda(preco!)} menos {formatarMoeda(vCusto!)} de custo e {formatarMoeda(conta.descontos)} de
                impostos, cartão e outras despesas.
              </p>
            </>
          ) : (
            <p className="text-sm text-texto-suave">Informe o custo para ver o preço.</p>
          )}
          {produto && podeAplicar && preco !== null && preco > 0 && preco !== produto.precoVenda && (
            <Botao onClick={() => setConfirmando(true)}>Usar este preço no produto</Botao>
          )}
        </div>
      </Cartao>

      <Confirmacao
        aberto={confirmando}
        titulo="Trocar o preço do produto"
        mensagem={`O preço de venda de "${produto?.nome}" passa de ${formatarMoeda(produto?.precoVenda ?? 0)} para ${formatarMoeda(preco ?? 0)}. A mudança fica no histórico de preço e na Auditoria.`}
        textoConfirmar="Trocar o preço"
        carregando={salvando}
        aoCancelar={() => setConfirmando(false)}
        aoConfirmar={() => void aplicar()}
      />
    </div>
  )
}
