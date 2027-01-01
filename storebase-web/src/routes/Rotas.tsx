import { type ComponentType, lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { Layout, Provedores } from '../components/layout/Layout'
import { Carregando } from '../components/ui'
import { Automacoes } from '../pages/Automacoes'
import { Avisos } from '../pages/Avisos'
import { Consumo } from '../pages/Consumo'
import { DatasComerciais } from '../pages/DatasComerciais'
import { Marcos } from '../pages/Marcos'
import { Agenda } from '../pages/Agenda'
import { Atalhos } from '../pages/Atalhos'
import { Lixeira } from '../pages/Lixeira'
import { Liberacoes } from '../pages/Liberacoes'
import { Auditoria } from '../pages/Auditoria'
import { Caixa } from '../pages/Caixa'
import { Categorias } from '../pages/Categorias'
import { CentralNotas } from '../pages/CentralNotas'
import { NotasDeProduto } from '../pages/NotasDeProduto'
import { NotasDeServico } from '../pages/NotasDeServico'
import { Servicos } from '../pages/Servicos'
import { DevolucoesFornecedor } from '../pages/DevolucoesFornecedor'
import { Chat } from '../pages/Chat'
import { ExportarContatos } from '../pages/ExportarContatos'
import { PacoteContador } from '../pages/PacoteContador'
import { AnaliseClientes } from '../pages/AnaliseClientes'
import { Clientes } from '../pages/Clientes'
import { FichaCliente } from '../pages/FichaCliente'
import { ExportarDados } from '../pages/ExportarDados'
import { GruposClientes } from '../pages/GruposClientes'
import { Montador } from '../pages/Montador'
import { Relacionamento } from '../pages/Relacionamento'
import { Configuracoes } from '../pages/Configuracoes'
import { Adiantamentos } from '../pages/Adiantamentos'
import { ContasPagar } from '../pages/ContasPagar'
import { ContasReceber } from '../pages/ContasReceber'
import { Debitos } from '../pages/Debitos'
import { DespesasFixas } from '../pages/DespesasFixas'
import { CartaoEmpresa } from '../pages/CartaoEmpresa'
import { Boletos } from '../pages/Boletos'
import { CentrosCusto } from '../pages/CentrosCusto'
import { Cnab } from '../pages/Cnab'
import { Conciliacao } from '../pages/Conciliacao'
import { ContasBancarias } from '../pages/ContasBancarias'
import { Maquininhas } from '../pages/Maquininhas'
import { PlanoContas } from '../pages/PlanoContas'
import { Devolucoes } from '../pages/Devolucoes'
import { Empresas } from '../pages/Empresas'
import { Entradas } from '../pages/Entradas'
import { Estoque } from '../pages/Estoque'
import { Faturas } from '../pages/Faturas'
import { ImpressaoEmLote } from '../pages/ImpressaoEmLote'
import { Fornecedores } from '../pages/Fornecedores'
import { Inventario } from '../pages/Inventario'
import { Kits } from '../pages/Kits'
import { ReajustePrecos } from '../pages/ReajustePrecos'
import { Funcionarios } from '../pages/Funcionarios'
import { Login } from '../pages/Login'
import { MatrizTributaria } from '../pages/MatrizTributaria'
import { Metas } from '../pages/Metas'
import { NaoEncontrada } from '../pages/NaoEncontrada'
import { NovaVenda } from '../pages/NovaVenda'
import { Orcamentos } from '../pages/Orcamentos'
import { EtiquetasEnvio } from '../pages/EtiquetasEnvio'
import { Indicacoes } from '../pages/Indicacoes'
import { LeveJunto } from '../pages/LeveJunto'
import { Retiradas } from '../pages/Retiradas'
import { TelaCliente } from '../pages/TelaCliente'
import { VendasRepetidas } from '../pages/VendasRepetidas'
import { Pdv } from '../pages/Pdv'
import { Comissoes } from '../pages/Comissoes'
import { ItensCliente } from '../pages/ItensCliente'
import { OrdensServico } from '../pages/OrdensServico'
import { AgendaTecnico } from '../pages/AgendaTecnico'
import { ModelosOrdem } from '../pages/ModelosOrdem'
import { PedidosCompra } from '../pages/PedidosCompra'
import { QuadroGoogle } from '../pages/QuadroGoogle'
import { ApiStoreBase } from '../pages/ApiStoreBase'
import { CobrancasStripe } from '../pages/CobrancasStripe'
import { PlanilhasGoogle } from '../pages/PlanilhasGoogle'
import { PlanilhasRetorno } from '../pages/PlanilhasRetorno'
import { Produtos } from '../pages/Produtos'
import { Transferencias } from '../pages/Transferencias'
import { Vendas } from '../pages/Vendas'
import { VendasEspera } from '../pages/VendasEspera'
import { Atualizacao } from '../pages/Atualizacao'
import { Fechamento } from '../pages/Fechamento'
import { Novidades } from '../pages/Novidades'
import { Producao } from '../pages/Producao'
import { Saude } from '../pages/Saude'
import { Assinaturas } from '../pages/Assinaturas'
import { CaixaAssinatura } from '../pages/CaixaAssinatura'
import { PlanosAssinatura } from '../pages/PlanosAssinatura'
import { PrimeiroRelatorio } from './PrimeiroRelatorio'
import { RotaPorTela } from './RotaPorTela'
import { RotaProtegida } from './RotaProtegida'
import { TELAS } from './telas'

// Fora do desenvolvimento a página de exemplo nem entra no pacote.
const Componentes = import.meta.env.DEV ? lazy(() => import('../pages/Componentes')) : null

// Em pacotes à parte, por causa da biblioteca de gráficos.
const Dashboard = lazy(() => import('../pages/Dashboard'))
const Abastecimentos = lazy(() => import('../pages/Abastecimentos'))
const ManutencoesFrota = lazy(() => import('../pages/ManutencoesFrota'))
const VencimentosFrota = lazy(() => import('../pages/VencimentosFrota'))
const SaidasFrota = lazy(() => import('../pages/SaidasFrota'))
const CustosFrota = lazy(() => import('../pages/CustosFrota'))
const RastreamentoFrota = lazy(() => import('../pages/RastreamentoFrota'))
const AcompanharEntrega = lazy(() => import('../pages/AcompanharEntrega'))
const EntregasFrota = lazy(() => import('../pages/EntregasFrota'))
const ReservasFrota = lazy(() => import('../pages/ReservasFrota'))
const MultasFrota = lazy(() => import('../pages/MultasFrota'))
const PneusFrota = lazy(() => import('../pages/PneusFrota'))
const GraficaPedidos = lazy(() => import('../pages/GraficaPedidos'))
const GraficaFila = lazy(() => import('../pages/GraficaFila'))
const ConstrucaoMateriais = lazy(() => import('../pages/ConstrucaoMateriais'))
const ConstrucaoObras = lazy(() => import('../pages/ConstrucaoObras'))
const AcademiaAlunos = lazy(() => import('../pages/AcademiaAlunos'))
const AcademiaAulas = lazy(() => import('../pages/AcademiaAulas'))
const SalaoAgenda = lazy(() => import('../pages/SalaoAgenda'))
const SalaoHistorico = lazy(() => import('../pages/SalaoHistorico'))
const PadariaProducao = lazy(() => import('../pages/PadariaProducao'))
const EncomendasPadaria = lazy(() => import('../pages/EncomendasPadaria'))
const Restaurante = lazy(() => import('../pages/Restaurante'))
const CozinhaRestaurante = lazy(() => import('../pages/CozinhaRestaurante'))
const Assistencia = lazy(() => import('../pages/Assistencia'))
const Oficina = lazy(() => import('../pages/Oficina'))
const Alugueis = lazy(() => import('../pages/Alugueis'))
const MapaFrota = lazy(() => import('../pages/MapaFrota'))
const Motoristas = lazy(() => import('../pages/Motoristas'))
const Veiculos = lazy(() => import('../pages/Veiculos'))
const PainelAssinaturas = lazy(() => import('../pages/PainelAssinaturas'))
const Relatorios = lazy(() => import('../pages/Relatorios'))
const Comparativo = lazy(() => import('../pages/Comparativo'))
const Dre = lazy(() => import('../pages/Dre'))
const CalculadoraPreco = lazy(() => import('../pages/CalculadoraPreco'))
const Parcelamento = lazy(() => import('../pages/Parcelamento'))
const ProdutosRepetidos = lazy(() => import('../pages/ProdutosRepetidos'))
const PrevisaoFalta = lazy(() => import('../pages/PrevisaoFalta'))
const SimuladorRegime = lazy(() => import('../pages/SimuladorRegime'))
const SimuladorReforma = lazy(() => import('../pages/SimuladorReforma'))
const PrecoUf = lazy(() => import('../pages/PrecoUf'))
const NovidadesFiscais = lazy(() => import('../pages/NovidadesFiscais'))
const ConsultaTributaria = lazy(() => import('../pages/ConsultaTributaria'))
const BeneficiosFiscais = lazy(() => import('../pages/BeneficiosFiscais'))
const AuditoriaFiscal = lazy(() => import('../pages/AuditoriaFiscal'))
const ImportarFiscal = lazy(() => import('../pages/ImportarFiscal'))
const DifalCompras = lazy(() => import('../pages/DifalCompras'))
const CalendarioFinanceiro = lazy(() => import('../pages/CalendarioFinanceiro'))
const NotaFornecedores = lazy(() => import('../pages/NotaFornecedores'))
const VendasPerdidas = lazy(() => import('../pages/VendasPerdidas'))
const PainelTv = lazy(() => import('../pages/PainelTv'))
const MapaClientes = lazy(() => import('../pages/MapaClientes'))
const LucroClientes = lazy(() => import('../pages/LucroClientes'))
const MotivosDevolucao = lazy(() => import('../pages/MotivosDevolucao'))
const Perdas = lazy(() => import('../pages/Perdas'))
const Apuracao = lazy(() => import('../pages/Apuracao'))
const Sped = lazy(() => import('../pages/Sped'))
const Retencoes = lazy(() => import('../pages/Retencoes'))
const Expectativas = lazy(() => import('../pages/Expectativas'))
// Em pacote à parte, por causa da biblioteca de arrastar.
const Quadro = lazy(() => import('../pages/Quadro'))
// Em pacote à parte, por causa da biblioteca de código de barras.
const Etiquetas = lazy(() => import('../pages/Etiquetas'))
// Em pacote à parte, por causa da biblioteca que lê planilhas.
const ImportarProdutos = lazy(() => import('../pages/ImportarProdutos'))

/** Uma página para cada caminho de TELAS. */
const PAGINAS: Record<string, ComponentType> = {
  '/dashboard': Dashboard,
  '/quadro': Quadro,
  '/quadro/google': QuadroGoogle,
  '/produtos': Produtos,
  '/categorias': Categorias,
  '/etiquetas': Etiquetas,
  '/calculadora-preco': CalculadoraPreco,
  '/parcelamento': Parcelamento,
  '/produtos/repetidos': ProdutosRepetidos,
  '/kits': Kits,
  '/importar-produtos': ImportarProdutos,
  '/reajuste-precos': ReajustePrecos,
  '/inventario': Inventario,
  '/perdas': Perdas,
  '/fiscal/apuracao': Apuracao,
  '/fiscal/sped': Sped,
  '/fiscal/retencoes': Retencoes,
  '/clientes': Clientes,
  '/clientes/ficha': FichaCliente,
  '/clientes/mapa': MapaClientes,
  '/clientes/lucro': LucroClientes,
  '/devolucoes/motivos': MotivosDevolucao,
  '/painel-tv': PainelTv,
  '/expectativas': Expectativas,
  '/clientes/analise': AnaliseClientes,
  '/clientes/relacionamento': Relacionamento,
  '/clientes/grupos': GruposClientes,
  '/relatorios/montador': Montador,
  '/exportar-dados': ExportarDados,
  '/fornecedores': Fornecedores,
  '/notas-fornecedor': NotaFornecedores,
  '/previsao-falta': PrevisaoFalta,
  '/fiscal/simulador-regime': SimuladorRegime,
  '/fiscal/simulador-reforma': SimuladorReforma,
  '/fiscal/preco-uf': PrecoUf,
  '/fiscal/novidades': NovidadesFiscais,
  '/fiscal/consulta': ConsultaTributaria,
  '/fiscal/beneficios': BeneficiosFiscais,
  '/fiscal/auditoria': AuditoriaFiscal,
  '/fiscal/importar': ImportarFiscal,
  '/fiscal/difal-compras': DifalCompras,
  '/calendario-financeiro': CalendarioFinanceiro,
  '/funcionarios': Funcionarios,
  '/orcamentos': Orcamentos,
  '/ordens-servico': OrdensServico,
  '/comissoes': Comissoes,
  '/itens-cliente': ItensCliente,
  '/agenda-tecnico': AgendaTecnico,
  '/modelos-ordem': ModelosOrdem,
  '/vendas': Vendas,
  '/vendas/nova': NovaVenda,
  '/vendas/repetidas': VendasRepetidas,
  '/vendas/retiradas': Retiradas,
  '/vendas/etiquetas-envio': EtiquetasEnvio,
  '/tela-cliente': TelaCliente,
  '/clientes/indicacoes': Indicacoes,
  '/produtos/leve-junto': LeveJunto,
  '/pdv': Pdv,
  '/vendas/nao-finalizadas': VendasEspera,
  '/devolucoes': Devolucoes,
  '/devolucoes-fornecedor': DevolucoesFornecedor,
  '/notas': CentralNotas,
  '/notas/nfe': NotasDeProduto,
  '/notas/nfce': NotasDeProduto,
  '/notas/nfse': NotasDeServico,
  '/servicos': Servicos,
  '/caixa': Caixa,
  '/receber': ContasReceber,
  '/debitos': Debitos,
  '/pagar': ContasPagar,
  '/adiantamentos': Adiantamentos,
  '/faturas': Faturas,
  '/impressao-lote': ImpressaoEmLote,
  '/despesas-fixas': DespesasFixas,
  '/contas-bancarias': ContasBancarias,
  '/conciliacao': Conciliacao,
  '/maquininhas': Maquininhas,
  '/cartao-empresa': CartaoEmpresa,
  '/boletos': Boletos,
  '/cnab': Cnab,
  '/centros-custo': CentrosCusto,
  '/plano-contas': PlanoContas,
  '/dre': Dre,
  '/estoque': Estoque,
  '/entradas': Entradas,
  '/pedidos-compra': PedidosCompra,
  '/transferencias': Transferencias,
  // A mesma página em todos: o período escolhido continua ao trocar de relatório.
  '/relatorios/vendas': Relatorios,
  '/relatorios/servicos': Relatorios,
  '/relatorios/faturamento': Relatorios,
  '/relatorios/clientes': Relatorios,
  '/relatorios/estoque': Relatorios,
  '/relatorios/movimentacao-estoque': Relatorios,
  '/relatorios/kardex': Relatorios,
  '/relatorios/produtos': Relatorios,
  '/relatorios/mais-vendidos': Relatorios,
  '/relatorios/curva-abc': Relatorios,
  '/relatorios/horarios': Relatorios,
  '/relatorios/retrospectiva': Relatorios,
  '/relatorios/caixa': Relatorios,
  '/relatorios/comparativo': Comparativo,
  '/relatorios/vendas-perdidas': VendasPerdidas,
  '/metas': Metas,
  '/matriz-tributaria': MatrizTributaria,
  '/empresas': Empresas,
  '/configuracoes': Configuracoes,
  '/auditoria': Auditoria,
  '/liberacoes': Liberacoes,
  '/atalhos': Atalhos,
  '/agenda': Agenda,
  '/chat': Chat,
  '/contatos': ExportarContatos,
  '/pacote-contador': PacoteContador,
  '/api-storebase': ApiStoreBase,
  '/planilhas': PlanilhasGoogle,
  '/planilhas/google': PlanilhasRetorno,
  '/cobrancas-stripe': CobrancasStripe,
  '/frota/abastecimentos': Abastecimentos,
  '/frota/manutencoes': ManutencoesFrota,
  '/frota/vencimentos': VencimentosFrota,
  '/frota/saidas': SaidasFrota,
  '/frota/custos': CustosFrota,
  '/frota/mapa': MapaFrota,
  '/frota/entregas': EntregasFrota,
  '/frota/rastreamento': RastreamentoFrota,
  '/frota/reservas': ReservasFrota,
  '/frota/multas': MultasFrota,
  '/frota/pneus': PneusFrota,
  '/grafica/pedidos': GraficaPedidos,
  '/grafica/fila': GraficaFila,
  '/construcao/materiais': ConstrucaoMateriais,
  '/construcao/obras': ConstrucaoObras,
  '/academia/alunos': AcademiaAlunos,
  '/academia/aulas': AcademiaAulas,
  '/salao/agenda': SalaoAgenda,
  '/salao/historico': SalaoHistorico,
  '/padaria/fornadas': PadariaProducao,
  '/padaria/encomendas': EncomendasPadaria,
  '/restaurante': Restaurante,
  '/restaurante/cozinha': CozinhaRestaurante,
  '/assistencia': Assistencia,
  '/oficina': Oficina,
  '/alugueis': Alugueis,
  '/frota/motoristas': Motoristas,
  '/frota/veiculos': Veiculos,
  '/assinaturas': Assinaturas,
  '/assinaturas/planos': PlanosAssinatura,
  '/assinaturas/caixa-mes': CaixaAssinatura,
  '/assinaturas/painel': PainelAssinaturas,
  '/lixeira': Lixeira,
  '/fechamento': Fechamento,
  '/producao': Producao,
  '/saude': Saude,
  '/atualizacao': Atualizacao,
  '/novidades': Novidades,
  '/avisos': Avisos,
  '/automacoes': Automacoes,
  '/marcos': Marcos,
  '/datas-comerciais': DatasComerciais,
  '/consumo': Consumo,
  '/backup': () => <Navigate to="/configuracoes#backup" replace />,
}

/** O PDV ocupa a tela toda: sem menu nem cabeçalho. */
const TELA_PDV = TELAS.find((tela) => tela.caminho === '/pdv')!
const TELA_CLIENTE = TELAS.find((tela) => tela.caminho === '/tela-cliente')!

export function Rotas() {
  return (
    <Suspense>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/acompanhar-entrega" element={<AcompanharEntrega />} />
        {Componentes && <Route path="/componentes" element={<Componentes />} />}
        <Route element={<RotaProtegida />}>
          <Route path="/" element={<Navigate to="/dashboard" replace />} />
          <Route
            path="/pdv"
            element={
              <Provedores>
                <RotaPorTela tela={TELA_PDV}>
                  <Pdv />
                </RotaPorTela>
              </Provedores>
            }
          />
          {/* A tela do cliente também ocupa a janela toda. */}
          <Route
            path="/tela-cliente"
            element={
              <Provedores>
                <RotaPorTela tela={TELA_CLIENTE}>
                  <TelaCliente />
                </RotaPorTela>
              </Provedores>
            }
          />
          <Route element={<Layout />}>
            <Route path="/relatorios" element={<PrimeiroRelatorio />} />
            {TELAS.filter((tela) => tela !== TELA_PDV && tela !== TELA_CLIENTE).map((tela) => {
              const { caminho } = tela
              const Pagina = PAGINAS[caminho]
              return (
                <Route
                  key={caminho}
                  path={caminho}
                  element={
                    <RotaPorTela tela={tela}>
                      <Suspense fallback={<Carregando />}>
                        <Pagina />
                      </Suspense>
                    </RotaPorTela>
                  }
                />
              )
            })}
            <Route path="*" element={<NaoEncontrada />} />
          </Route>
        </Route>
      </Routes>
    </Suspense>
  )
}
