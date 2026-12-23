import { ConfiguracaoDesconto } from '../components/configuracoes/ConfiguracaoDesconto'
import { ConfiguracaoImpostos } from '../components/configuracoes/ConfiguracaoImpostos'
import { ConfiguracaoRegimeCaixa } from '../components/configuracoes/ConfiguracaoRegimeCaixa'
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
      <Cartao titulo="Regime de caixa">
        <ResultadoConsulta consultar={buscarConfiguracaoVenda}>
          {({ regimeCaixa }) => <ConfiguracaoRegimeCaixa inicial={regimeCaixa} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Formas de pagamento">
        <FormasPagamento />
      </Cartao>
      <Cartao titulo="Dados fiscais e regime da loja">
        <ResultadoConsulta consultar={consultarEmitente}>
          {({ emitente }) => <FormularioEmitente emitente={emitente} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Impostos na venda">
        <ResultadoConsulta consultar={buscarConfiguracaoTributaria}>
          {(configuracao) => <ConfiguracaoImpostos inicial={configuracao} />}
        </ResultadoConsulta>
      </Cartao>
    </div>
  )
}
