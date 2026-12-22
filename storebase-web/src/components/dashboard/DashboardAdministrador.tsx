import { FileText, ShoppingCart, TriangleAlert, Users } from 'lucide-react'
import {
  buscarResumoAdministrador,
  listarGraficoVendas,
  listarUltimasVendas,
} from '../../services/dashboard'
import { formatarMoeda } from '../../utils/formatadores'
import { Indicadores, ResultadoConsulta } from '../ui'
import { PainelFiscal } from './PainelFiscal'
import { PainelVendas } from './PainelVendas'

const consultar = () =>
  Promise.all([buscarResumoAdministrador(), listarGraficoVendas(), listarUltimasVendas()])

export function DashboardAdministrador() {
  return (
    <ResultadoConsulta consultar={consultar}>
      {([resumo, grafico, vendas]) => (
        <>
          <Indicadores
            itens={[
              {
                nome: 'Vendas hoje',
                valor: formatarMoeda(resumo.vendasHojeTotal),
                detalhe: `${resumo.vendasHojeQtd} venda(s)`,
                icone: ShoppingCart,
              },
              {
                nome: 'Total de clientes',
                valor: resumo.totalClientes,
                detalhe: `${resumo.totalFuncionarios} funcionário(s)`,
                icone: Users,
              },
              {
                nome: 'Alertas de estoque',
                valor: resumo.alertasEstoque,
                detalhe: `${resumo.alertasCriticos} crítico(s) e ${resumo.alertasBaixos} baixo(s)`,
                icone: TriangleAlert,
                tom: resumo.alertasEstoque > 0 ? 'erro' : 'neutro',
              },
              {
                nome: 'Orçamentos abertos',
                valor: resumo.orcamentosAbertos,
                detalhe: `Receita total: ${formatarMoeda(resumo.totalVendasMes)}`,
                icone: FileText,
              },
            ]}
          />
          <PainelVendas
            tituloGrafico="Vendas nos últimos 7 dias"
            grafico={grafico}
            tituloVendas="Últimas vendas"
            vendas={vendas}
          />
          <PainelFiscal />
        </>
      )}
    </ResultadoConsulta>
  )
}
