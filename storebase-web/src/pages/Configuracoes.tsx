import { type ReactNode, useCallback, useEffect, useRef, useState } from 'react'
import { useLocation, useSearchParams } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'
import { AreaFiscalContext, useIdioma } from '../hooks/useIdioma'
import { buscarConfiguracaoAutorizacao } from '../services/autorizacoes'
import { listarFuncionarios } from '../services/funcionarios'
import { ConfiguracaoFeriados } from '../components/configuracoes/ConfiguracaoFeriados'
import { ConfiguracaoIntegracoes } from '../components/configuracoes/ConfiguracaoIntegracoes'
import { ConfiguracaoTelegram } from '../components/configuracoes/ConfiguracaoTelegram'
import { HistoricoConfiguracoes } from '../components/configuracoes/HistoricoConfiguracoes'
import { ConfiguracaoAparencia } from '../components/configuracoes/ConfiguracaoAparencia'
import { ConfiguracaoBackup } from '../components/configuracoes/ConfiguracaoBackup'
import { ConfiguracaoPreferencias } from '../components/configuracoes/ConfiguracaoPreferencias'
import { ConfiguracaoLocalizacao } from '../components/configuracoes/ConfiguracaoLocalizacao'
import { ConfiguracaoMotivosPerda } from '../components/configuracoes/ConfiguracaoMotivosPerda'
import { ConfiguracaoCadastroCompartilhado } from '../components/configuracoes/ConfiguracaoCadastroCompartilhado'
import { buscarCadastroCompartilhado } from '../services/cadastroCompartilhado'
import { ConfiguracaoAgenda } from '../components/configuracoes/ConfiguracaoAgenda'
import { ConfiguracaoOrdemServico } from '../components/configuracoes/ConfiguracaoOrdemServico'
import { buscarConfiguracaoOrdem } from '../services/ordens'
import { ConfiguracaoAtendimento } from '../components/configuracoes/ConfiguracaoAtendimento'
import { ConfiguracaoAvisoEstoque } from '../components/configuracoes/ConfiguracaoAvisoEstoque'
import { ConfiguracaoDesconto } from '../components/configuracoes/ConfiguracaoDesconto'
import { ConfiguracaoRecursosVenda } from '../components/configuracoes/ConfiguracaoRecursosVenda'
import { buscarRecursos } from '../services/recursos'
import { ConfiguracaoImpostos } from '../components/configuracoes/ConfiguracaoImpostos'
import { ConfiguracaoPlano } from '../components/configuracoes/ConfiguracaoPlano'
import { ConfiguracaoNfce } from '../components/configuracoes/ConfiguracaoNfce'
import { ConfiguracaoDifal } from '../components/configuracoes/ConfiguracaoDifal'
import { ConfiguracaoNfe } from '../components/configuracoes/ConfiguracaoNfe'
import { ConfiguracaoNfse } from '../components/configuracoes/ConfiguracaoNfse'
import { ConfiguracaoNcm } from '../components/configuracoes/ConfiguracaoNcm'
import { ConfiguracaoRegimeCaixa } from '../components/configuracoes/ConfiguracaoRegimeCaixa'
import { ConfiguracaoSenhaGerente } from '../components/configuracoes/ConfiguracaoSenhaGerente'
import { ConfiguracaoTransferencia } from '../components/configuracoes/ConfiguracaoTransferencia'
import { FormasPagamento } from '../components/configuracoes/FormasPagamento'
import { FormularioEmitente } from '../components/configuracoes/FormularioEmitente'
import { ConfiguracaoAlertaCusto } from '../components/configuracoes/ConfiguracaoAlertaCusto'
import { MinhasPreferencias } from '../components/configuracoes/MinhasPreferencias'
import { Abas, Campo, Cartao, Confirmacao, ResultadoConsulta } from '../components/ui'
import { AlteracoesContext } from '../hooks/useNaoSalvo'
import { semAcentos } from '../utils/busca'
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
import { buscarConfiguracaoNfse } from '../services/nfse'
import { buscarConfiguracaoTributaria } from '../services/tributos'

// Loja ainda não cadastrada é uma resposta, e não uma falha da consulta.
async function consultarEmitente() {
  return { emitente: await buscarEmitente() }
}

// Só ele lista os funcionários.
async function consultarSenhaGerente() {
  const [inicial, funcionarios] = await Promise.all([
    buscarConfiguracaoAutorizacao(),
    listarFuncionarios(),
  ])
  return { inicial, funcionarios }
}

type IdAba =
  | 'geral'
  | 'vendas'
  | 'clientes'
  | 'estoque'
  | 'financeiro'
  | 'fiscal'
  | 'integracoes'
  | 'sistema'
  | 'preferencias'

const ABAS: { id: IdAba; titulo: string }[] = [
  { id: 'geral', titulo: 'Geral' },
  { id: 'vendas', titulo: 'Vendas' },
  { id: 'clientes', titulo: 'Clientes' },
  { id: 'estoque', titulo: 'Estoque' },
  { id: 'financeiro', titulo: 'Financeiro' },
  { id: 'fiscal', titulo: 'Fiscal' },
  { id: 'integracoes', titulo: 'Integrações' },
  { id: 'sistema', titulo: 'Sistema' },
  { id: 'preferencias', titulo: 'Minhas preferências' },
]

interface Bloco {
  id: string
  aba: IdAba
  titulo: string
  /** Só o administrador vê e muda. */
  administrador?: boolean
  /** Nomes dos campos do bloco, para a busca. */
  campos: string[]
  conteudo: () => ReactNode
}

function AvisoDeEstoque() {
  const [versao, setVersao] = useState(0)
  return (
    <ResultadoConsulta key={versao} consultar={buscarAvisoEstoque}>
      {(situacao) => (
        <ConfiguracaoAvisoEstoque situacao={situacao} aoSalvar={() => setVersao(versao + 1)} />
      )}
    </ResultadoConsulta>
  )
}

const BLOCOS: Bloco[] = [
  {
    id: 'cadastro',
    aba: 'geral',
    titulo: 'Cadastro entre as empresas',
    administrador: true,
    campos: ['Produto por empresa', 'Cliente por empresa', 'Cadastro único'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarCadastroCompartilhado}>
        {(inicial) => <ConfiguracaoCadastroCompartilhado inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'aparencia',
    aba: 'geral',
    titulo: 'Cor e logo desta empresa',
    campos: ['Tema de cores', 'Cor do menu e dos botões', 'Logo no alto do menu'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarAparencia}>
        {(inicial) => <ConfiguracaoAparencia inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'alertas',
    aba: 'geral',
    titulo: 'Alertas do Dashboard',
    campos: ['Contas a receber vencidas e vencendo', 'Contas a pagar vencidas e vencendo', 'Estoque crítico e baixo', 'Orçamentos perto de vencer', 'Ordens de serviço atrasadas e prontas', 'Avisar contas com antecedência de (dias)', 'Avisar orçamentos com antecedência de (dias)'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarAtendimento}>
        {({ configuracao }) => <ConfiguracaoAtendimento inicial={configuracao} parte="alertas" />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'agenda',
    aba: 'geral',
    titulo: 'Agenda',
    campos: ['Funcionários podem criar tarefas para colegas', 'Mostrar na agenda as contas a pagar e a receber', 'Mostrar na agenda as ordens de serviço previstas', 'Hora do aviso das tarefas sem horário'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarConfiguracaoAgenda}>
        {(inicial) => <ConfiguracaoAgenda inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'feriados',
    aba: 'geral',
    titulo: 'Feriados e vencimentos',
    campos: ['Passar o vencimento para o próximo dia útil', 'Contar Carnaval e Corpus Christi', 'Nome do feriado'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarFeriados}>
        {(inicial) => <ConfiguracaoFeriados inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'formas',
    aba: 'vendas',
    titulo: 'Formas de pagamento',
    campos: ['Parcelas', 'Venda a prazo (fiado)', 'Dias até cada parcela'],
    conteudo: () => (
      <FormasPagamento />
    ),
  },
  {
    id: 'recursos-venda',
    aba: 'vendas',
    titulo: 'Recursos de venda',
    campos: ['Tela do cliente (segundo monitor)', 'Venda que se repete', 'Versões do orçamento', 'Leve junto', 'Indicação de clientes'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarRecursos}>
        {(inicial) => <ConfiguracaoRecursosVenda inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'desconto',
    aba: 'vendas',
    titulo: 'Desconto',
    campos: ['Desconto por item (unitário)'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarConfiguracaoVenda}>
        {({ descontoPorItem }) => <ConfiguracaoDesconto porItemInicial={descontoPorItem} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'senha',
    aba: 'vendas',
    titulo: 'Senha do gerente',
    administrador: true,
    campos: ['Liberar desconto acima do limite', 'Cancelar pedido de venda registrado', 'Retirar um item do pedido de venda', 'Quem pode autorizar'],
    conteudo: () => (
      <ResultadoConsulta consultar={consultarSenhaGerente}>
        {({ inicial, funcionarios }) => (
          <ConfiguracaoSenhaGerente inicial={inicial} funcionarios={funcionarios} />
        )}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'ordem-servico',
    aba: 'vendas',
    titulo: 'Ordem de serviço: agenda, hora e visita',
    campos: ['Horas por dia de cada técnico', 'Valor da hora de serviço', 'Deslocamento por km', 'Taxa fixa de visita'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarConfiguracaoOrdem}>
        {(inicial) => <ConfiguracaoOrdemServico inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'motivos',
    aba: 'vendas',
    titulo: 'Motivos de venda não fechada',
    campos: ['Novo motivo', 'Venda perdida', 'Por que não fechou'],
    conteudo: () => (
      <ResultadoConsulta consultar={listarMotivosPerda}>
        {(inicial) => <ConfiguracaoMotivosPerda inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'preferencias-cliente',
    aba: 'clientes',
    titulo: 'Preferências do cliente',
    campos: ['Novo campo'],
    conteudo: () => (
      <ConfiguracaoPreferencias />
    ),
  },
  {
    id: 'mensagens',
    aba: 'clientes',
    titulo: 'Mensagens ao cliente',
    campos: ['Mensagem do orçamento', 'Mensagem do comprovante', 'Mensagem da ordem de serviço', 'Mensagem de cobrança', 'Mensagem do pedido de compra', 'WhatsApp', 'E-mail'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarAtendimento}>
        {({ configuracao }) => <ConfiguracaoAtendimento inicial={configuracao} parte="mensagens" />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'localizacao',
    aba: 'estoque',
    titulo: 'Localização dos produtos',
    campos: ['1º campo', '2º campo', '3º campo', 'Corredor', 'Prateleira', 'Gaveta'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarNomesLocalizacao}>
        {(inicial) => <ConfiguracaoLocalizacao inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'aviso-estoque',
    aba: 'estoque',
    titulo: 'Aviso de estoque por e-mail',
    campos: ['Avisar por e-mail quando houver estoque crítico', 'E-mail de quem recebe', 'Estoque crítico'],
    conteudo: () => (
      <AvisoDeEstoque />
    ),
  },
  {
    id: 'custo',
    aba: 'estoque',
    titulo: 'Alerta de custo na entrada',
    campos: ['Avisar quando o custo mudar'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarAlertaDeCusto}>
        {(inicial) => <ConfiguracaoAlertaCusto inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'transferencia',
    aba: 'estoque',
    titulo: 'Transferência entre empresas',
    campos: ['Transferir estoque desta empresa para outra'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarConfiguracaoVenda}>
        {({ transferenciaEmpresas }) => (
          <ConfiguracaoTransferencia inicial={transferenciaEmpresas} />
        )}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'regime-caixa',
    aba: 'financeiro',
    titulo: 'Regime de caixa',
    campos: ['Trabalhar em regime de caixa', 'Abertura e fechamento de caixa'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarConfiguracaoVenda}>
        {({ regimeCaixa }) => <ConfiguracaoRegimeCaixa inicial={regimeCaixa} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'plano',
    aba: 'financeiro',
    titulo: 'Tipos automáticos do plano de contas',
    campos: ['Venda à vista', 'Venda a prazo', 'Devolução de pedido de venda', 'Compra de mercadoria', 'Juros', 'Desconto dado no recebimento', 'Por forma de pagamento'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarAutomaticos}>
        {(automaticos) => <ConfiguracaoPlano inicial={automaticos} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'emitente',
    aba: 'fiscal',
    titulo: 'Dados fiscais e regime da loja',
    campos: ['Razão social', 'CNPJ', 'Regime tributário', 'Código IBGE do município', 'Buscar pelo CEP', 'UF', 'IBS e CBS'],
    conteudo: () => (
      <ResultadoConsulta consultar={consultarEmitente}>
        {({ emitente }) => <FormularioEmitente emitente={emitente} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'impostos',
    aba: 'fiscal',
    titulo: 'Impostos no pedido de venda',
    campos: ['Calcular os impostos no pedido de venda', 'Início da cobrança de IBS, CBS e Imposto Seletivo', 'Matriz tributária'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarConfiguracaoTributaria}>
        {(configuracao) => <ConfiguracaoImpostos inicial={configuracao} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'nfe',
    aba: 'fiscal',
    titulo: 'NF-e (homologação simulada)',
    campos: ['Emitir NF-e simulada', 'Série', 'Próximo número', 'Prazos de cancelamento', 'Calcular o DIFAL e o FCP'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarConfiguracaoNfe}>
        {(configuracao) => <ConfiguracaoNfe inicial={configuracao} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'nfse',
    aba: 'fiscal',
    titulo: 'NFS-e (simulada)',
    campos: ['Emitir NFS-e simulada', 'Inscrição municipal', 'Código de serviço padrão', 'Alíquota padrão do ISS'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarConfiguracaoNfse}>
        {(configuracao) => <ConfiguracaoNfse inicial={configuracao} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'nfce',
    aba: 'fiscal',
    titulo: 'NFC-e (homologação simulada)',
    campos: ['Emitir NFC-e simulada', 'Inscrição estadual', 'Rua', 'Bairro', 'Município', 'CEP', 'Série'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarConfiguracaoNfce}>
        {(configuracao) => <ConfiguracaoNfce inicial={configuracao} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'difal',
    aba: 'fiscal',
    titulo: 'DIFAL: alíquotas por estado de destino',
    campos: ['UF', 'NCM', 'Interna (%)', 'FCP (%)', 'Alíquota'],
    conteudo: () => (
      <ResultadoConsulta consultar={listarAliquotasUf}>
        {(inicial) => <ConfiguracaoDifal inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'ncm',
    aba: 'fiscal',
    titulo: 'Tabela de NCM (BrasilAPI)',
    campos: ['NCM', 'Baixar a tabela'],
    conteudo: () => (
      <ResultadoConsulta consultar={situacaoNcm}>
        {(situacao) => <ConfiguracaoNcm inicial={situacao} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'integracoes',
    aba: 'integracoes',
    titulo: 'Integrações com serviços de fora',
    administrador: true,
    campos: ['Preencher o endereço pelo CEP', 'Preencher o cadastro pelo CNPJ', 'Google Maps', 'Salvar contatos no celular (vCard)', 'Feriados nacionais', 'ViaCEP', 'BrasilAPI', 'ISBN', 'DDD do telefone', 'Mapa do Brasil', 'IBGE', 'Expectativas da economia', 'Banco Central', 'IPCA', 'IGP-M'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarIntegracoes}>
        {(inicial) => <ConfiguracaoIntegracoes inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'telegram',
    aba: 'integracoes',
    titulo: 'Avisos no Telegram',
    administrador: true,
    campos: ['Token do bot', 'Número da conversa', 'Hora do resumo', 'Enviar para o Telegram'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarTelegram}>
        {(inicial) => <ConfiguracaoTelegram inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'backup',
    aba: 'sistema',
    titulo: 'Backup automático',
    administrador: true,
    campos: ['Fazer backup automático', 'Quantos guardar', 'Pasta no computador', 'Segunda cópia', 'Google Drive', 'Teste de restauração'],
    conteudo: () => (
      <ResultadoConsulta consultar={buscarBackup}>
        {(inicial) => <ConfiguracaoBackup inicial={inicial} />}
      </ResultadoConsulta>
    ),
  },
  {
    id: 'historico',
    aba: 'sistema',
    titulo: 'Histórico das configurações',
    campos: ['Quem mudou', 'Antes e depois', 'Voltar configuração', 'Desfazer'],
    conteudo: () => <HistoricoConfiguracoes />,
  },
  {
    id: 'preferencias',
    aba: 'preferencias',
    titulo: 'Minhas preferências',
    campos: [
      'Idioma da interface',
      'Idioma',
      'Tradução',
      'Inglês',
      'Espanhol',
      'Claro ou escuro',
      'Cores',
      'Tamanho das letras',
      'Alto contraste',
      'Letra grande',
      'Modo escuro',
      'Leitura fácil',
      'Botões e linhas mais espaçados',
      'Calculadora',
    ],
    conteudo: () => (
      <MinhasPreferencias />
    ),
  },
]

interface Resultado {
  bloco: Bloco
  /** O campo que combinou. Sem ele, o que combinou foi o título. */
  campo?: string
}

/** Blocos e campos que têm todas as palavras digitadas. */
function procurar(blocos: Bloco[], texto: string): Resultado[] {
  const palavras = semAcentos(texto).split(/\s+/).filter(Boolean)
  if (palavras.length === 0) return []
  const combina = (nome: string) => palavras.every((palavra) => semAcentos(nome).includes(palavra))
  return blocos.flatMap((bloco) => {
    const campos = bloco.campos.filter(combina)
    if (campos.length > 0) return campos.map((campo) => ({ bloco, campo }))
    return combina(bloco.titulo) ? [{ bloco }] : []
  })
}

interface Alvo {
  bloco: string
  campo?: string
}

/**
 * Leva a página até o bloco e põe o cursor no campo. Os blocos chegam do servidor em tempos
 * diferentes, e por isso rola de novo enquanto a página cresce.
 */
function irAte({ bloco, campo }: Alvo): () => void {
  const elemento = document.getElementById(`config-${bloco}`)
  if (!elemento) return () => {}
  let focado = false
  function ajustar() {
    elemento!.scrollIntoView({ block: 'start' })
    if (focado || !campo) return
    const nome = semAcentos(campo)
    const rotulo = [...elemento!.querySelectorAll('label')].find((item) =>
      semAcentos(item.textContent ?? '').includes(nome),
    )
    const controle = rotulo?.control
    if (controle) {
      focado = true
      controle.focus({ preventScroll: true })
    }
  }
  const observador = new ResizeObserver(ajustar)
  observador.observe(elemento.parentElement!)
  elemento.querySelectorAll('section').forEach((secao) => observador.observe(secao))
  const fim = () => observador.disconnect()
  const prazo = setTimeout(fim, 3000)
  window.addEventListener('wheel', fim, { once: true })
  window.addEventListener('touchstart', fim, { once: true })
  return () => {
    clearTimeout(prazo)
    fim()
  }
}

export function Configuracoes() {
  const { sessao } = useAuth()
  const { idioma, avisoFiscal } = useIdioma()
  const administrador = sessao?.cargo === 'ADMINISTRADOR'
  // Sem o acesso, a pessoa só tem as próprias preferências.
  const daEmpresa = administrador || (sessao?.telas.includes('CONFIGURACOES') ?? false)
  const blocos = BLOCOS.filter(
    (bloco) =>
      bloco.aba === 'preferencias' || (daEmpresa && (administrador || !bloco.administrador)),
  )
  const abas = ABAS.filter((aba) => blocos.some((bloco) => bloco.aba === aba.id))

  const { hash } = useLocation()
  const [parametros, setParametros] = useSearchParams()
  // O aviso do Dashboard e o menu Backup chegam com #backup.
  const pedida = hash === '#backup' ? 'sistema' : parametros.get('aba')
  const ativa = abas.find((aba) => aba.id === pedida)?.id ?? abas[0].id

  const [texto, setTexto] = useState('')
  const [alvo, setAlvo] = useState<Alvo | null>(hash === '#backup' ? { bloco: 'backup' } : null)
  const [pendente, setPendente] = useState<{ aba: IdAba; alvo: Alvo | null }>()

  const alterados = useRef(new Set<string>())
  const registrar = useCallback((id: string, alterado: boolean) => {
    if (alterado) alterados.current.add(id)
    else alterados.current.delete(id)
  }, [])

  // Fechar ou recarregar o navegador também pergunta.
  useEffect(() => {
    function aoSair(evento: BeforeUnloadEvent) {
      if (alterados.current.size > 0) evento.preventDefault()
    }
    window.addEventListener('beforeunload', aoSair)
    return () => window.removeEventListener('beforeunload', aoSair)
  }, [])

  useEffect(() => (alvo ? irAte(alvo) : undefined), [alvo, ativa])

  function abrir(aba: IdAba, novoAlvo: Alvo | null) {
    setParametros({ aba }, { replace: true })
    setAlvo(novoAlvo)
    setPendente(undefined)
  }

  function pedir(aba: IdAba, novoAlvo: Alvo | null = null) {
    if (aba !== ativa && alterados.current.size > 0) setPendente({ aba, alvo: novoAlvo })
    else abrir(aba, novoAlvo)
  }

  const resultados = procurar(blocos, texto)

  return (
    <AlteracoesContext value={registrar}>
      <div className="mb-4 max-w-md print:hidden">
        <Campo
          rotulo="Procurar uma configuração"
          type="search"
          autoComplete="off"
          placeholder="Ex.: desconto"
          value={texto}
          onChange={(evento) => setTexto(evento.target.value)}
        />
        {texto.trim() && (
          <ul
            aria-label="Configurações encontradas"
            className="mt-2 max-h-72 overflow-y-auto rounded-md border border-borda bg-superficie"
          >
            {resultados.map(({ bloco, campo }) => (
              <li key={`${bloco.id}-${campo}`} className="border-b border-borda last:border-b-0">
                <button
                  type="button"
                  className="w-full px-3 py-2 text-left text-sm hover:bg-realce focus-visible:-outline-offset-2"
                  onClick={() => {
                    setTexto('')
                    // Objeto novo a cada clique, para o mesmo campo rolar de novo.
                    pedir(bloco.aba, { bloco: bloco.id, campo })
                  }}
                >
                  {campo ?? bloco.titulo}
                  <span className="block text-texto-suave">
                    {ABAS.find((aba) => aba.id === bloco.aba)!.titulo}
                    {campo && ` › ${bloco.titulo}`}
                  </span>
                </button>
              </li>
            ))}
            {resultados.length === 0 && (
              <li className="px-3 py-2 text-sm text-texto-suave">Nada encontrado.</li>
            )}
          </ul>
        )}
      </div>

      <Abas
        rotulo="Áreas das configurações"
        ativa={ativa}
        aoMudar={(aba) => pedir(aba)}
        abas={abas.map((aba) => ({
          ...aba,
          // Só a aba aberta é montada: cada uma consulta o servidor quando é vista.
          conteudo: aba.id === ativa && (
            <AreaFiscalContext value={aba.id === 'fiscal'}>
              <div className="flex flex-col gap-4">
                {aba.id === 'fiscal' && idioma !== 'pt-BR' && (
                  <p
                    role="note"
                    className="rounded-md border border-borda bg-info-fundo px-3 py-2 text-xs text-info-texto print:hidden"
                  >
                    {avisoFiscal}
                  </p>
                )}
                {blocos
                  .filter((bloco) => bloco.aba === ativa)
                  .map((bloco) => (
                    <div key={bloco.id} id={`config-${bloco.id}`} className="scroll-mt-20">
                      <Cartao titulo={bloco.titulo}>{bloco.conteudo()}</Cartao>
                    </div>
                  ))}
              </div>
            </AreaFiscalContext>
          ),
        }))}
      />

      <Confirmacao
        aberto={pendente !== undefined}
        titulo="Sair sem salvar?"
        mensagem="Há uma mudança sem salvar nesta aba. Se trocar de aba agora, ela será perdida."
        textoConfirmar="Trocar sem salvar"
        perigo
        aoConfirmar={() => {
          alterados.current.clear()
          abrir(pendente!.aba, pendente!.alvo)
        }}
        aoCancelar={() => setPendente(undefined)}
      />
    </AlteracoesContext>
  )
}
