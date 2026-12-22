import { FormularioEmitente } from '../components/configuracoes/FormularioEmitente'
import { Cartao, ResultadoConsulta } from '../components/ui'
import { buscarEmitente } from '../services/emitente'

// Loja ainda não cadastrada é uma resposta, e não uma falha da consulta.
async function consultarEmitente() {
  return { emitente: await buscarEmitente() }
}

export function Configuracoes() {
  return (
    <Cartao titulo="Dados fiscais da loja">
      <ResultadoConsulta consultar={consultarEmitente}>
        {({ emitente }) => <FormularioEmitente emitente={emitente} />}
      </ResultadoConsulta>
    </Cartao>
  )
}
