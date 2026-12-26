import { FileText, ShoppingCart, Users } from 'lucide-react'
import { useState } from 'react'
import { buscarResumoVendedor, listarMinhasVendas } from '../../services/dashboard'
import { dataIso, ultimosDias } from '../../utils/datas'
import { formatarMoeda } from '../../utils/formatadores'
import { ExplicacaoModal, type Numero } from '../analise/ExplicacaoModal'
import { ValorClicavel } from '../analise/ValorClicavel'
import { Indicadores, ResultadoConsulta } from '../ui'
import { PainelVendas } from './PainelVendas'

const consultar = () => Promise.all([buscarResumoVendedor(), listarMinhasVendas()])

export function DashboardVendedor() {
  const [numero, setNumero] = useState<Numero>()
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
                aoClicar: () =>
                  setNumero({ titulo: 'Minhas vendas hoje', origem: 'DASHBOARD', medida: 'liquido', periodo: ultimosDias(1) }),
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
                detalhe: (
                  <>
                    Minhas vendas até hoje:{' '}
                    <ValorClicavel
                      rotulo={`Ver de onde veio o total até hoje: ${formatarMoeda(resumo.totalVendasMes)}`}
                      onClick={() =>
                        setNumero({
                          titulo: 'Minhas vendas até hoje',
                          origem: 'DASHBOARD',
                          medida: 'liquido',
                          periodo: { dataInicio: '2000-01-01', dataFim: dataIso(new Date()) },
                        })
                      }
                    >
                      {formatarMoeda(resumo.totalVendasMes)}
                    </ValorClicavel>
                  </>
                ),
                icone: FileText,
              },
            ]}
          />
          <PainelVendas
            tituloPeriodo="Minhas vendas no período"
            tituloVendas="Minhas últimas vendas"
            vendas={vendas}
          />
          {numero && <ExplicacaoModal numero={numero} aoFechar={() => setNumero(undefined)} />}
        </>
      )}
    </ResultadoConsulta>
  )
}
