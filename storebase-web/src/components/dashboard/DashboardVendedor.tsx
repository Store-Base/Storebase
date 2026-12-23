import { FileText, ShoppingCart, Users } from 'lucide-react'
import { buscarResumoVendedor, listarMinhasVendas } from '../../services/dashboard'
import { formatarMoeda } from '../../utils/formatadores'
import { Indicadores, ResultadoConsulta } from '../ui'
import { PainelVendas } from './PainelVendas'

const consultar = () => Promise.all([buscarResumoVendedor(), listarMinhasVendas()])

export function DashboardVendedor() {
  return (
    <ResultadoConsulta consultar={consultar}>
      {([resumo, vendas]) => (
        <>
          <Indicadores
            itens={[
              {
                nome: 'Minhas vendas hoje',
                valor: formatarMoeda(resumo.vendasHojeTotal),
                detalhe: `${resumo.vendasHojeQtd} venda(s)`,
                icone: ShoppingCart,
              },
              {
                nome: 'Total de clientes',
                valor: resumo.totalClientes,
                detalhe: 'na base de dados',
                icone: Users,
              },
              {
                // A API conta os orçamentos de toda a loja, apesar do nome do campo.
                nome: 'Orçamentos abertos',
                valor: resumo.meusOrcamentosAbertos,
                detalhe: `Minhas vendas até hoje: ${formatarMoeda(resumo.totalVendasMes)}`,
                icone: FileText,
              },
            ]}
          />
          <PainelVendas
            tituloPeriodo="Minhas vendas no período"
            tituloVendas="Minhas últimas vendas"
            vendas={vendas}
          />
        </>
      )}
    </ResultadoConsulta>
  )
}
