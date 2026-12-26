import { MessageCircle } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { Botao, Campo, Cartao, type Coluna, Selecao, Tabela } from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { listarTaxas } from '../services/precos'
import { formatarData, formatarMoeda } from '../utils/formatadores'
import { lerNumero } from '../utils/numeros'
import { emDias, guardarSimulacao, taxaDe } from '../utils/simulacao'

const centavos = (valor: number) => Math.round(valor * 100) / 100
const BANDEIRAS = ['VISA', 'MASTERCARD', 'ELO', 'AMEX', 'HIPERCARD', 'OUTRA']

interface Opcao {
  parcelas: number
  parcela: number
  juros: number
  total: number
  liquido: number
  taxa: number
  primeira: string
  ultima: string
}

export default function Parcelamento() {
  const [valor, setValor] = useState('')
  const [entrada, setEntrada] = useState('')
  const [quem, setQuem] = useState('loja')
  const [juros, setJuros] = useState('0')
  const [operadoraId, setOperadoraId] = useState('')
  const [modalidade, setModalidade] = useState('CREDITO')
  const [bandeira, setBandeira] = useState('')
  const [maximo, setMaximo] = useState('12')
  const { dados: operadoras } = useConsulta(useCallback(() => listarTaxas(), []))
  const { pode } = useAcesso()
  const navegar = useNavigate()

  const vValor = lerNumero(valor)
  const vEntrada = entrada.trim() ? lerNumero(entrada) : 0
  const vJuros = quem === 'cliente' ? lerNumero(juros) : 0
  const operadora =
    operadoraId === 'nenhuma'
      ? undefined
      : (operadoras?.find((o) => String(o.id) === operadoraId) ?? operadoras?.find((o) => o.padrao))
  const valido = vValor !== null && vValor > 0 && vEntrada !== null && vEntrada < vValor && vJuros !== null
  const restante = valido ? centavos(vValor - vEntrada) : 0

  const opcoes: Opcao[] = valido
    ? Array.from({ length: modalidade === 'DEBITO' ? 1 : Number(maximo) }, (_, i) => {
        const parcelas = i + 1
        // Juros simples por parcela, como na venda.
        const acrescimo = parcelas > 1 ? centavos((restante * vJuros * parcelas) / 100) : 0
        const cobrado = centavos(restante + acrescimo)
        const regra = operadora ? taxaDe(operadora.taxas, modalidade, bandeira, parcelas) : undefined
        const recebimentos = regra?.antecipado ? 1 : parcelas
        const prazo = regra?.prazoDias ?? 30
        return {
          parcelas,
          parcela: centavos(cobrado / parcelas),
          juros: acrescimo,
          total: centavos(cobrado + vEntrada),
          liquido: centavos(cobrado - (cobrado * (regra?.taxa ?? 0)) / 100 + vEntrada),
          taxa: regra?.taxa ?? 0,
          primeira: emDias(prazo),
          ultima: emDias(prazo * recebimentos),
        }
      })
    : []

  const forma = modalidade === 'DEBITO' ? 'CARTAO_DEBITO' : 'CARTAO_CREDITO'

  function usar(opcao: Opcao, destino: string) {
    guardarSimulacao({
      formaPagamento: forma,
      parcelas: opcao.parcelas,
      taxaJuros: vJuros ? String(vJuros) : '',
    })
    if (destino === '/orcamentos') toast.info('Abra um orçamento novo: a condição já vem escolhida.')
    navegar(destino)
  }

  async function copiar() {
    const linhas = opcoes.map(
      (o) =>
        `${o.parcelas}x de ${formatarMoeda(o.parcela)}${o.juros ? `, total ${formatarMoeda(o.total)}` : ' sem juros'}`,
    )
    const comEntrada = vEntrada ? `Entrada de ${formatarMoeda(vEntrada)} e o restante em:\n` : ''
    const texto = `Opções para ${formatarMoeda(vValor!)}:\n${comEntrada}${linhas.join('\n')}`
    window.open(`https://wa.me/?text=${encodeURIComponent(texto)}`, '_blank', 'noopener')
  }

  const colunas: Coluna<Opcao>[] = [
    { titulo: 'Parcelas', celula: (o) => <span className="font-medium">{o.parcelas}x</span> },
    { titulo: 'Cada uma', numerica: true, celula: (o) => formatarMoeda(o.parcela) },
    { titulo: 'Juros', numerica: true, celula: (o) => formatarMoeda(o.juros) },
    { titulo: 'Cliente paga', numerica: true, celula: (o) => formatarMoeda(o.total) },
    { titulo: 'Loja recebe', numerica: true, celula: (o) => <strong>{formatarMoeda(o.liquido)}</strong> },
    {
      titulo: 'Quando cai',
      celula: (o) =>
        o.primeira === o.ultima ? formatarData(o.primeira) : `${formatarData(o.primeira)} a ${formatarData(o.ultima)}`,
    },
    {
      titulo: 'Usar em',
      celula: (o) => (
        <div className="flex gap-1">
          {(
            [
              ['/vendas/nova', 'Pedido de venda'],
              ['/pdv', 'PDV'],
              ['/orcamentos', 'Orçamento'],
            ] as const
          )
            .filter(([caminho]) => pode(caminho))
            .map(([caminho, nome]) => (
              <Botao key={caminho} variante="secundario" onClick={() => usar(o, caminho)}>
                {nome}
              </Botao>
            ))}
        </div>
      ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Campo rotulo="Valor da compra (R$)" inputMode="decimal" value={valor} onChange={(e) => setValor(e.target.value)} />
          <Campo
            rotulo="Entrada (R$)"
            inputMode="decimal"
            value={entrada}
            onChange={(e) => setEntrada(e.target.value)}
            erro={vValor !== null && vEntrada !== null && vEntrada >= vValor && vEntrada > 0 ? 'Menor que o valor.' : undefined}
          />
          <Selecao
            rotulo="Quem paga o parcelamento"
            opcoes={[
              { valor: 'loja', texto: 'A loja (sem juros)' },
              { valor: 'cliente', texto: 'O cliente (com juros)' },
            ]}
            value={quem}
            onChange={(e) => setQuem(e.target.value)}
          />
          {quem === 'cliente' && (
            <Campo rotulo="Juros por parcela (%)" inputMode="decimal" value={juros} onChange={(e) => setJuros(e.target.value)} />
          )}
          <Selecao
            rotulo="Maquininha"
            opcoes={[
              ...(operadoras ?? []).map((o) => ({ valor: String(o.id), texto: o.nome })),
              { valor: 'nenhuma', texto: 'Sem taxa' },
            ]}
            value={operadora ? String(operadora.id) : 'nenhuma'}
            onChange={(e) => setOperadoraId(e.target.value)}
          />
          <Selecao
            rotulo="Cartão"
            opcoes={[
              { valor: 'CREDITO', texto: 'Crédito' },
              { valor: 'DEBITO', texto: 'Débito' },
            ]}
            value={modalidade}
            onChange={(e) => setModalidade(e.target.value)}
          />
          <Selecao
            rotulo="Bandeira"
            textoVazio="Qualquer"
            opcoes={BANDEIRAS.map((b) => ({ valor: b, texto: b }))}
            value={bandeira}
            onChange={(e) => setBandeira(e.target.value)}
          />
          <Selecao
            rotulo="Parcelar em até"
            opcoes={Array.from({ length: 12 }, (_, i) => ({ valor: String(i + 1), texto: `${i + 1}x` }))}
            value={maximo}
            onChange={(e) => setMaximo(e.target.value)}
          />
        </div>
        <p className="mt-3 text-sm text-texto-suave">
          As taxas vêm de Bancos e cartões, Maquininhas. Com entrada, os juros daqui são só sobre o que fica parcelado: na
          pedido de venda, lance a entrada em Dividir pagamento e confira o total antes de finalizar.
        </p>
      </Cartao>
      {opcoes.length > 0 && (
        <Cartao
          titulo="Opções"
          acoes={
            <Botao variante="secundario" onClick={() => void copiar()}>
              <MessageCircle aria-hidden className="size-4" /> Enviar no WhatsApp
            </Botao>
          }
        >
          <Tabela legenda="Opções de parcelamento" colunas={colunas} linhas={opcoes} chave={(o) => o.parcelas} />
        </Cartao>
      )}
    </div>
  )
}
