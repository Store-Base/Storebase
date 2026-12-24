import { FileText, ShoppingCart, TriangleAlert, Users } from 'lucide-react'
import { buscarResumoAdministrador, listarUltimasVendas } from '../../services/dashboard'
import { formatarMoeda } from '../../utils/formatadores'
import { Indicadores, ResultadoConsulta } from '../ui'
import { CartaoBackup } from './CartaoBackup'
import { CartaoMeta } from './CartaoMeta'
import { PainelFiscal } from './PainelFiscal'
import { PainelVendas } from './PainelVendas'

const consultar = () => Promise.all([buscarResumoAdministrador(), listarUltimasVendas()])

export function DashboardAdministrador() {
  return (
    <ResultadoConsulta consultar={consultar}>
      {([resumo, vendas]) => (
        <>
          <CartaoBackup />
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
          <CartaoMeta daLoja />
          <PainelVendas
            tituloPeriodo="Vendas no período"
            tituloVendas="Últimas vendas"
            vendas={vendas}
          />
          <PainelFiscal />
        </>
      )}
    </ResultadoConsulta>
  )
}
