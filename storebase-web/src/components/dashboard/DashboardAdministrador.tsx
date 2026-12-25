import { FileText, ShoppingCart, TriangleAlert, Users } from 'lucide-react'
import { useState } from 'react'
import { buscarResumoAdministrador, listarUltimasVendas } from '../../services/dashboard'
import { ultimosDias } from '../../utils/datas'
import { formatarMoeda } from '../../utils/formatadores'
import { ExplicacaoModal, type Numero } from '../analise/ExplicacaoModal'
import { Indicadores, ResultadoConsulta } from '../ui'
import { CartaoBackup } from './CartaoBackup'
import { CartaoMeta } from './CartaoMeta'
import { PainelFiscal } from './PainelFiscal'
import { PainelVendas } from './PainelVendas'

const consultar = () => Promise.all([buscarResumoAdministrador(), listarUltimasVendas()])

const hoje = (titulo: string): Numero => ({
  titulo,
  origem: 'DASHBOARD',
  medida: 'liquido',
  periodo: ultimosDias(1),
})

export function DashboardAdministrador() {
  const [numero, setNumero] = useState<Numero>()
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
                aoClicar: () => setNumero(hoje('Vendas hoje')),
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
                detalhe: `Somam ${formatarMoeda(resumo.valorOrcamentosAbertos)}`,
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
          {numero && <ExplicacaoModal numero={numero} aoFechar={() => setNumero(undefined)} />}
        </>
      )}
    </ResultadoConsulta>
  )
}
