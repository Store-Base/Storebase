import { HandCoins } from 'lucide-react'
import { useCallback, useState } from 'react'
import {
  Cartao,
  type Coluna,
  DatasPeriodo,
  Etiqueta,
  Indicadores,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { listarLucroClientes } from '../services/paineis'
import type { Periodo } from '../types'
import type { LucroCliente } from '../types/paineis'
import { erroPeriodo, ultimosDias } from '../utils/datas'
import { formatarMoeda } from '../utils/formatadores'

const porCento = (valor: number) => `${valor.toLocaleString('pt-BR', { maximumFractionDigits: 1 })}%`

export default function LucroClientes() {
  const [periodo, setPeriodo] = useState<Periodo>(() => ultimosDias(90))
  const erro = erroPeriodo(periodo)
  const consultar = useCallback(
    () => (erro ? Promise.resolve([]) : listarLucroClientes(periodo)),
    [periodo, erro],
  )
  const { dados, carregando } = useConsulta(consultar)
  const linhas = dados ?? []
  const soma = (campo: 'faturado' | 'custo' | 'lucro' | 'semCusto') =>
    linhas.reduce((total, linha) => total + linha[campo], 0)

  const colunas: Coluna<LucroCliente>[] = [
    { titulo: 'Cliente', celula: (l) => <span className="font-medium">{l.nome ?? 'Vendas avulsas'}</span> },
    { titulo: 'Pedidos', numerica: true, celula: (l) => l.vendas },
    { titulo: 'Vendido', numerica: true, celula: (l) => formatarMoeda(l.faturado) },
    { titulo: 'Custo', numerica: true, celula: (l) => formatarMoeda(l.custo) },
    {
      titulo: 'Lucro',
      numerica: true,
      celula: (l) => <span className={l.lucro < 0 ? 'text-erro-texto' : ''}>{formatarMoeda(l.lucro)}</span>,
    },
    { titulo: 'Margem', numerica: true, celula: (l) => (l.margem === null ? '-' : porCento(l.margem)) },
    {
      titulo: 'Aviso',
      celula: (l) => (l.semCusto > 0 ? <Etiqueta tom="aviso">{`${l.semCusto} sem custo`}</Etiqueta> : ''),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
        {erro && <p className="mt-2 text-sm text-erro-texto">{erro}</p>}
      </Cartao>
      <Indicadores
        itens={[
          { nome: 'Vendido', valor: formatarMoeda(soma('faturado')) },
          { nome: 'Custo', valor: formatarMoeda(soma('custo')) },
          { nome: 'Lucro', valor: formatarMoeda(soma('lucro')) },
        ]}
      />
      <Cartao>
        <p className="mb-4 text-sm text-texto-suave">
          Lucro sobre o custo dos produtos, antes de impostos, taxas e despesas. Entram os pedidos de venda, já sem
          as devoluções; a mão de obra de ordem de serviço não entra.
          {soma('semCusto') > 0 &&
            ' Há itens sem custo cadastrado, por isso o lucro aparece maior do que é.'}
        </p>
        <TabelaPaginada
          ajustavel
          legenda="Lucro por cliente"
          colunas={colunas}
          linhas={linhas}
          chave={(l) => l.clienteId ?? 0}
          carregando={carregando}
          vazio={<Vazio icone={HandCoins} titulo="Nenhuma venda no período" />}
        />
      </Cartao>
    </div>
  )
}
