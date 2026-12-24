import { useState } from 'react'
import { useAuth } from '../hooks/useAuth'
import { buscarConfiguracaoAutorizacao } from '../services/autorizacoes'
import { listarFuncionarios } from '../services/funcionarios'
import { ConfiguracaoAgenda } from '../components/configuracoes/ConfiguracaoAgenda'
import { ConfiguracaoAtendimento } from '../components/configuracoes/ConfiguracaoAtendimento'
import { ConfiguracaoAvisoEstoque } from '../components/configuracoes/ConfiguracaoAvisoEstoque'
import { ConfiguracaoDesconto } from '../components/configuracoes/ConfiguracaoDesconto'
import { ConfiguracaoImpostos } from '../components/configuracoes/ConfiguracaoImpostos'
import { ConfiguracaoPlano } from '../components/configuracoes/ConfiguracaoPlano'
import { ConfiguracaoNfce } from '../components/configuracoes/ConfiguracaoNfce'
import { ConfiguracaoRegimeCaixa } from '../components/configuracoes/ConfiguracaoRegimeCaixa'
import { ConfiguracaoSenhaGerente } from '../components/configuracoes/ConfiguracaoSenhaGerente'
import { ConfiguracaoTransferencia } from '../components/configuracoes/ConfiguracaoTransferencia'
import { FormasPagamento } from '../components/configuracoes/FormasPagamento'
import { FormularioEmitente } from '../components/configuracoes/FormularioEmitente'
import { Cartao, ResultadoConsulta } from '../components/ui'
import { buscarConfiguracaoAgenda } from '../services/agenda'
import { buscarAtendimento } from '../services/atendimento'
import { buscarAvisoEstoque } from '../services/avisoEstoque'
import { buscarConfiguracaoVenda } from '../services/configuracaoVenda'
import { buscarEmitente } from '../services/emitente'
import { buscarAutomaticos } from '../services/plano'
import { buscarConfiguracaoNfce } from '../services/nfce'
import { buscarConfiguracaoTributaria } from '../services/tributos'

// Loja ainda não cadastrada é uma resposta, e não uma falha da consulta.
async function consultarEmitente() {
  return { emitente: await buscarEmitente() }
}

// Só o administrador vê e muda, e só ele lista os funcionários.
async function consultarSenhaGerente() {
  const [inicial, funcionarios] = await Promise.all([
    buscarConfiguracaoAutorizacao(),
    listarFuncionarios(),
  ])
  return { inicial, funcionarios }
}

export function Configuracoes() {
  const administrador = useAuth().sessao?.cargo === 'ADMINISTRADOR'
  const [versaoAviso, setVersaoAviso] = useState(0)

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Desconto">
        <ResultadoConsulta consultar={buscarConfiguracaoVenda}>
          {({ descontoPorItem }) => <ConfiguracaoDesconto porItemInicial={descontoPorItem} />}
        </ResultadoConsulta>
      </Cartao>
      {administrador && (
        <Cartao titulo="Senha do gerente">
          <ResultadoConsulta consultar={consultarSenhaGerente}>
            {({ inicial, funcionarios }) => (
              <ConfiguracaoSenhaGerente inicial={inicial} funcionarios={funcionarios} />
            )}
          </ResultadoConsulta>
        </Cartao>
      )}
      <Cartao titulo="Regime de caixa">
        <ResultadoConsulta consultar={buscarConfiguracaoVenda}>
          {({ regimeCaixa }) => <ConfiguracaoRegimeCaixa inicial={regimeCaixa} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Transferência entre empresas">
        <ResultadoConsulta consultar={buscarConfiguracaoVenda}>
          {({ transferenciaEmpresas }) => (
            <ConfiguracaoTransferencia inicial={transferenciaEmpresas} />
          )}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Formas de pagamento">
        <FormasPagamento />
      </Cartao>
      <Cartao titulo="Tipos automáticos do plano de contas">
        <ResultadoConsulta consultar={buscarAutomaticos}>
          {(automaticos) => <ConfiguracaoPlano inicial={automaticos} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Aviso de estoque por e-mail">
        <ResultadoConsulta key={versaoAviso} consultar={buscarAvisoEstoque}>
          {(situacao) => (
            <ConfiguracaoAvisoEstoque
              situacao={situacao}
              aoSalvar={() => setVersaoAviso(versaoAviso + 1)}
            />
          )}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Agenda">
        <ResultadoConsulta consultar={buscarConfiguracaoAgenda}>
          {(inicial) => <ConfiguracaoAgenda inicial={inicial} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Alertas do Dashboard e mensagens ao cliente">
        <ResultadoConsulta consultar={buscarAtendimento}>
          {({ configuracao }) => <ConfiguracaoAtendimento inicial={configuracao} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Dados fiscais e regime da loja">
        <ResultadoConsulta consultar={consultarEmitente}>
          {({ emitente }) => <FormularioEmitente emitente={emitente} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="NFC-e (homologação simulada)">
        <ResultadoConsulta consultar={buscarConfiguracaoNfce}>
          {(configuracao) => <ConfiguracaoNfce inicial={configuracao} />}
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
