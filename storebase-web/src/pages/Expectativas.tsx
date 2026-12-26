import { RefreshCw, TrendingUp } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Botao, Carregando, Cartao, type Coluna, Tabela, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIntegracoes } from '../hooks/useIntegracoes'
import { buscarExpectativas } from '../services/paineis'
import type { Expectativas as Dados } from '../types/paineis'
import { formatarData, formatarDataHora } from '../utils/formatadores'

/** Nome na tela e unidade de cada indicador do boletim. */
const INDICADORES: Record<string, [string, 'PERCENTUAL' | 'REAIS']> = {
  IPCA: ['IPCA (inflação oficial), no ano', 'PERCENTUAL'],
  'IGP-M': ['IGP-M, no ano', 'PERCENTUAL'],
  Selic: ['Selic no fim do ano', 'PERCENTUAL'],
  Câmbio: ['Dólar no fim do ano', 'REAIS'],
  'PIB Total': ['Crescimento do PIB', 'PERCENTUAL'],
}

function formatar(valor: number, unidade: 'PERCENTUAL' | 'REAIS') {
  const numero = valor.toLocaleString('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
  return unidade === 'REAIS' ? `R$ ${numero}` : `${numero}%`
}

interface Linha {
  indicador: string
  valores: Record<string, number>
  data: string
}

function montar(dados: Dados) {
  const anos = [...new Set(dados.itens.map((i) => i.referencia))].sort()
  const linhas = new Map<string, Linha>()
  for (const item of dados.itens) {
    const linha = linhas.get(item.indicador) ?? { indicador: item.indicador, valores: {}, data: item.data }
    linha.valores[item.referencia] = item.mediana
    if (item.data > linha.data) linha.data = item.data
    linhas.set(item.indicador, linha)
  }
  return { anos, linhas: [...linhas.values()] }
}

export default function Expectativas() {
  const integracoes = useIntegracoes()
  if (!integracoes) return <Carregando />
  if (!integracoes.expectativas) {
    return (
      <Cartao>
        <Vazio icone={TrendingUp} titulo="Desligado em Configurações, em Integrações" />
      </Cartao>
    )
  }
  return <Boletim />
}

function Boletim() {
  const [agora, setAgora] = useState(false)
  const consultar = useCallback(() => buscarExpectativas(agora), [agora])
  const { ultimosDados: dados, carregando, falhou, recarregar } = useConsulta(consultar)

  if (carregando && !dados) return <Carregando />
  if (!dados) {
    return (
      <Cartao>
        <Vazio icone={TrendingUp} titulo={falhou ? 'Não foi possível consultar' : 'Sem dados'} />
      </Cartao>
    )
  }
  const { anos, linhas } = montar(dados)
  const colunas: Coluna<Linha>[] = [
    {
      titulo: 'Indicador',
      celula: (l) => <span className="font-medium">{INDICADORES[l.indicador]?.[0] ?? l.indicador}</span>,
    },
    ...anos.map(
      (ano): Coluna<Linha> => ({
        titulo: ano,
        numerica: true,
        celula: (l) =>
          l.valores[ano] === undefined ? '-' : formatar(l.valores[ano], INDICADORES[l.indicador]?.[1] ?? 'PERCENTUAL'),
      }),
    ),
    { titulo: 'Pesquisa de', celula: (l) => formatarData(l.data) },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-4">
        <p className="max-w-2xl text-sm text-texto-suave">
          O que instituições do mercado esperam, pela mediana do boletim Focus do Banco Central. É só informação:
          não é promessa e nada no sistema muda por causa disso. Consultado em {formatarDataHora(dados.consultadoEm)}.
        </p>
        <Botao
          variante="secundario"
          carregando={carregando}
          onClick={() => (agora ? recarregar() : setAgora(true))}
        >
          <RefreshCw aria-hidden className="size-4" /> Consultar agora
        </Botao>
      </div>
      {dados.aviso && <p className="mb-4 text-sm text-aviso-texto">{dados.aviso}</p>}
      <Tabela
        legenda="Expectativas do mercado"
        colunas={colunas}
        linhas={linhas}
        chave={(l) => l.indicador}
        vazio={<Vazio icone={TrendingUp} titulo="Sem dados" />}
      />
    </Cartao>
  )
}
