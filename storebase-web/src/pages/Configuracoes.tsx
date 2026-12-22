import { ConfiguracaoReforma } from '../components/configuracoes/ConfiguracaoReforma'
import { FormularioEmitente } from '../components/configuracoes/FormularioEmitente'
import { Cartao, ResultadoConsulta } from '../components/ui'
import { buscarEmitente } from '../services/emitente'
import { buscarConfiguracaoTributaria } from '../services/tributos'

// Loja ainda não cadastrada é uma resposta, e não uma falha da consulta.
async function consultarEmitente() {
  return { emitente: await buscarEmitente() }
}

export function Configuracoes() {
  return (
    <div className="flex flex-col gap-4">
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
