import { useCallback, useState } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarPainelTributos } from '../../services/dashboard'
import { buscarConfiguracaoTributaria } from '../../services/tributos'
import type { PainelTributos, Periodo } from '../../types'
import { dataIso, erroPeriodo } from '../../utils/datas'
import { formatarMoeda } from '../../utils/formatadores'
import { GraficoRosca } from '../graficos/GraficoRosca'
import { Cartao, DatasPeriodo, Indicadores, ResultadoConsulta, Vazio } from '../ui'

/** Receita e tributos gravados nas vendas do período. Só aparece com o cálculo dos impostos ligado. */
export function PainelFiscal() {
  const { dados: configuracao } = useConsulta(buscarConfiguracaoTributaria)
  const [periodo, setPeriodo] = useState<Periodo>(() => {
    const hoje = dataIso(new Date())
    return { dataInicio: `${hoje.slice(0, 7)}-01`, dataFim: hoje }
  })

  if (!configuracao?.reformaAtiva) return null
  const erro = erroPeriodo(periodo)

  return (
    <Cartao titulo="Painel fiscal">
      <div className="flex flex-col gap-4">
        <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
        {erro ? <Vazio titulo={erro} /> : <Resultado {...periodo} />}
      </div>
    </Cartao>
  )
}

function Resultado({ dataInicio, dataFim }: Periodo) {
  const consultar = useCallback(
    () => buscarPainelTributos({ dataInicio, dataFim }),
    [dataInicio, dataFim],
  )
  return (
    <ResultadoConsulta consultar={consultar}>
      {(painel) => <Valores {...painel} />}
    </ResultadoConsulta>
  )
}

function Valores(painel: PainelTributos) {
  const partes = [
    { nome: 'CBS', valor: painel.valorCbs, cor: 'azul' },
    { nome: 'IBS (UF e município)', valor: painel.valorIbsUf + painel.valorIbsMun, cor: 'laranja' },
    { nome: 'Imposto Seletivo', valor: painel.valorIs, cor: 'verde' },
    { nome: 'ICMS e ICMS-ST', valor: painel.valorIcms + painel.valorIcmsSt, cor: 'amarelo' },
    { nome: 'IPI', valor: painel.valorIpi, cor: 'roxo' },
  ] as const
  const comValor = partes.filter(({ valor }) => valor > 0)
  const descricao = comValor.map(({ nome, valor }) => `${nome}: ${formatarMoeda(valor)}`).join('; ')

  return (
    <>
      <Indicadores
        itens={[
          {
            nome: 'Receita líquida',
            valor: formatarMoeda(painel.receitaLiquida),
            detalhe: `${formatarMoeda(painel.receitaComTributo)} com tributo gravado`,
          },
          {
            nome: 'Tributos da Reforma',
            valor: formatarMoeda(painel.totalReforma),
            detalhe: 'CBS, IBS e IS, somados ou não',
          },
          {
            nome: 'ICMS e IPI',
            valor: formatarMoeda(painel.totalLegado),
            detalhe: 'com o ICMS-ST, somados ou não',
          },
          {
            nome: 'Somado às vendas',
            valor: formatarMoeda(painel.totalSomado),
            detalhe: 'cobrado do cliente, por fora do preço',
          },
        ]}
      />
      {comValor.length === 0 ? (
        <Vazio
          titulo="Nenhum tributo gravado no período"
          descricao="Os tributos são gravados nas vendas feitas com o cálculo ligado e com regra na matriz."
        />
      ) : (
        <GraficoRosca
          descricao={`Composição dos tributos. ${descricao}`}
          nomeTotal="Total de tributos"
          partes={comValor}
        />
      )}
      <p className="text-sm text-texto-suave">
        Receita com o desconto, sem os juros e sem os impostos somados. Os valores não servem para apuração.
      </p>
    </>
  )
}
