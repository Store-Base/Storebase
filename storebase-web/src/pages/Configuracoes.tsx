import { useCallback, useState } from 'react'
import { useLocation } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'
import { buscarConfiguracaoAutorizacao } from '../services/autorizacoes'
import { listarFuncionarios } from '../services/funcionarios'
import { ConfiguracaoFeriados } from '../components/configuracoes/ConfiguracaoFeriados'
import { ConfiguracaoIntegracoes } from '../components/configuracoes/ConfiguracaoIntegracoes'
import { ConfiguracaoTelegram } from '../components/configuracoes/ConfiguracaoTelegram'
import { ConfiguracaoAparencia } from '../components/configuracoes/ConfiguracaoAparencia'
import { ConfiguracaoBackup } from '../components/configuracoes/ConfiguracaoBackup'
import { ConfiguracaoPreferencias } from '../components/configuracoes/ConfiguracaoPreferencias'
import { ConfiguracaoLocalizacao } from '../components/configuracoes/ConfiguracaoLocalizacao'
import { ConfiguracaoMotivosPerda } from '../components/configuracoes/ConfiguracaoMotivosPerda'
import { ConfiguracaoAgenda } from '../components/configuracoes/ConfiguracaoAgenda'
import { ConfiguracaoAtendimento } from '../components/configuracoes/ConfiguracaoAtendimento'
import { ConfiguracaoAvisoEstoque } from '../components/configuracoes/ConfiguracaoAvisoEstoque'
import { ConfiguracaoDesconto } from '../components/configuracoes/ConfiguracaoDesconto'
import { ConfiguracaoImpostos } from '../components/configuracoes/ConfiguracaoImpostos'
import { ConfiguracaoPlano } from '../components/configuracoes/ConfiguracaoPlano'
import { ConfiguracaoNfce } from '../components/configuracoes/ConfiguracaoNfce'
import { ConfiguracaoDifal } from '../components/configuracoes/ConfiguracaoDifal'
import { ConfiguracaoNfe } from '../components/configuracoes/ConfiguracaoNfe'
import { ConfiguracaoNcm } from '../components/configuracoes/ConfiguracaoNcm'
import { ConfiguracaoRegimeCaixa } from '../components/configuracoes/ConfiguracaoRegimeCaixa'
import { ConfiguracaoSenhaGerente } from '../components/configuracoes/ConfiguracaoSenhaGerente'
import { ConfiguracaoTransferencia } from '../components/configuracoes/ConfiguracaoTransferencia'
import { FormasPagamento } from '../components/configuracoes/FormasPagamento'
import { FormularioEmitente } from '../components/configuracoes/FormularioEmitente'
import { ConfiguracaoAlertaCusto } from '../components/configuracoes/ConfiguracaoAlertaCusto'
import { Cartao, ResultadoConsulta } from '../components/ui'
import { buscarAlertaDeCusto } from '../services/v45'
import { buscarAparencia } from '../services/aparencia'
import { buscarBackup } from '../services/backup'
import { buscarFeriados, buscarIntegracoes, buscarTelegram } from '../services/integracoes'
import { buscarNomesLocalizacao } from '../services/localizacao'
import { listarMotivosPerda } from '../services/vendaPerdida'
import { buscarConfiguracaoAgenda } from '../services/agenda'
import { buscarAtendimento } from '../services/atendimento'
import { buscarAvisoEstoque } from '../services/avisoEstoque'
import { buscarConfiguracaoVenda } from '../services/configuracaoVenda'
import { buscarEmitente } from '../services/emitente'
import { buscarAutomaticos } from '../services/plano'
import { buscarConfiguracaoNfce } from '../services/nfce'
import { buscarConfiguracaoNfe, listarAliquotasUf, situacaoNcm } from '../services/notas'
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
  const { hash } = useLocation()
  // O aviso do Dashboard traz direto para o backup. A ref rola quando o bloco aparece.
  const irPara = useCallback(
    (elemento: HTMLDivElement | null) => {
      if (hash === '#backup') elemento?.scrollIntoView()
    },
    [hash],
  )

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Cor e logo desta empresa">
        <ResultadoConsulta consultar={buscarAparencia}>
          {(inicial) => <ConfiguracaoAparencia inicial={inicial} />}
        </ResultadoConsulta>
      </Cartao>
      {administrador && (
        <div id="backup" ref={irPara}>
          <Cartao titulo="Backup automático">
            <ResultadoConsulta consultar={buscarBackup}>
              {(inicial) => <ConfiguracaoBackup inicial={inicial} />}
            </ResultadoConsulta>
          </Cartao>
        </div>
      )}
      {administrador && (
        <Cartao titulo="Integrações com serviços de fora">
          <ResultadoConsulta consultar={buscarIntegracoes}>
            {(inicial) => <ConfiguracaoIntegracoes inicial={inicial} />}
          </ResultadoConsulta>
        </Cartao>
      )}
      {administrador && (
        <Cartao titulo="Avisos no Telegram">
          <ResultadoConsulta consultar={buscarTelegram}>
            {(inicial) => <ConfiguracaoTelegram inicial={inicial} />}
          </ResultadoConsulta>
        </Cartao>
      )}
      <Cartao titulo="Feriados e vencimentos">
        <ResultadoConsulta consultar={buscarFeriados}>
          {(inicial) => <ConfiguracaoFeriados inicial={inicial} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Alerta de custo na entrada">
        <ResultadoConsulta consultar={buscarAlertaDeCusto}>
          {(inicial) => <ConfiguracaoAlertaCusto inicial={inicial} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Preferências do cliente">
        <ConfiguracaoPreferencias />
      </Cartao>
      <Cartao titulo="Localização dos produtos">
        <ResultadoConsulta consultar={buscarNomesLocalizacao}>
          {(inicial) => <ConfiguracaoLocalizacao inicial={inicial} />}
        </ResultadoConsulta>
      </Cartao>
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
      <Cartao titulo="Motivos de venda não fechada">
        <ResultadoConsulta consultar={listarMotivosPerda}>
          {(inicial) => <ConfiguracaoMotivosPerda inicial={inicial} />}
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
      <Cartao titulo="NF-e (homologação simulada)">
        <ResultadoConsulta consultar={buscarConfiguracaoNfe}>
          {(configuracao) => <ConfiguracaoNfe inicial={configuracao} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="DIFAL: alíquotas por estado de destino">
        <ResultadoConsulta consultar={listarAliquotasUf}>
          {(inicial) => <ConfiguracaoDifal inicial={inicial} />}
        </ResultadoConsulta>
      </Cartao>
      <Cartao titulo="Tabela de NCM (BrasilAPI)">
        <ResultadoConsulta consultar={situacaoNcm}>
          {(situacao) => <ConfiguracaoNcm inicial={situacao} />}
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
