import { ConfiguracaoDesconto } from '../components/configuracoes/ConfiguracaoDesconto'
import { ConfiguracaoReforma } from '../components/configuracoes/ConfiguracaoReforma'
import { FormasPagamento } from '../components/configuracoes/FormasPagamento'
import { FormularioEmitente } from '../components/configuracoes/FormularioEmitente'
import { Cartao, ResultadoConsulta } from '../components/ui'
import { buscarConfiguracaoVenda } from '../services/configuracaoVenda'
import { buscarEmitente } from '../services/emitente'
import { buscarConfiguracaoTributaria } from '../services/tributos'

// Loja ainda não cadastrada é uma resposta, e não uma falha da consulta.
async function consultarEmitente() {
  return { emitente: await buscarEmitente() }
}

export function Configuracoes() {
  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Desconto">
        <ResultadoConsulta consultar={buscarConfiguracaoVenda}>
          {({ descontoPorItem }) => <ConfiguracaoDesconto porItemInicial={descontoPorItem} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Formas de pagamento">
        <FormasPagamento />
      </Cartao>
      <Cartao titulo="Reforma Tributária">
        <ResultadoConsulta consultar={buscarConfiguracaoTributaria}>
          {({ reformaAtiva }) => <ConfiguracaoReforma ativaInicial={reformaAtiva} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Dados fiscais da loja">
        <ResultadoConsulta consultar={consultarEmitente}>
          {({ emitente }) => <FormularioEmitente emitente={emitente} />}
        </ResultadoConsulta>
      </Cartao>
    </div>
  )
}
