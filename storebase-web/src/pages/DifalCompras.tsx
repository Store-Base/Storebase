import { Calculator } from 'lucide-react'
import { useState } from 'react'
import { DifalCompraModal } from '../components/impostos/DifalCompraModal'
import { BotaoIcone, Cartao, type Coluna, Tabela, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { listarDifalPorMes, listarEntradasDeFora } from '../services/impostos'
import type { EntradaDeFora } from '../types/impostos'
import { formatarData, formatarMoeda } from '../utils/formatadores'

export default function DifalCompras() {
  const entradas = useConsulta(listarEntradasDeFora)
  const meses = useConsulta(listarDifalPorMes)
  const [aberta, setAberta] = useState<number>()

  const colunas: Coluna<EntradaDeFora>[] = [
    { titulo: 'Entrada', celula: ({ data }) => formatarData(data) },
    { titulo: 'Nota', celula: ({ numero }) => numero },
    { titulo: 'Fornecedor', celula: ({ fornecedor }) => <span className="font-medium">{fornecedor}</span> },
    { titulo: 'UF', celula: ({ uf }) => uf },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    {
      titulo: 'DIFAL + FCP',
      numerica: true,
      celula: ({ difal, fcp }) =>
        difal === null ? 'Sem marcação' : formatarMoeda(difal + (fcp ?? 0)),
    },
    {
      titulo: 'Ações',
      celula: ({ id, numero }) => (
        <BotaoIcone
          icone={Calculator}
          dica="Calcular o DIFAL"
          alvo={`nota ${numero}`}
          onClick={() => setAberta(id)}
        />
      ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Compras de outro estado">
        <TabelaPaginada
          legenda="Compras de outro estado"
          colunas={colunas}
          linhas={entradas.dados ?? []}
          chave={({ id }) => id}
          carregando={entradas.carregando}
          vazio={
            <Vazio
              titulo={
                entradas.falhou
                  ? 'Não foi possível carregar'
                  : 'Nenhuma entrada de fornecedor de outro estado'
              }
              descricao="A UF vem do cadastro do fornecedor."
            />
          }
        />
      </Cartao>
      {(meses.dados?.length ?? 0) > 0 && (
        <Cartao titulo="Por mês da entrada">
          <Tabela
            legenda="DIFAL das compras por mês"
            colunas={[
              { titulo: 'Mês', celula: ({ mes }) => mes.split('-').reverse().join('/') },
              { titulo: 'DIFAL', numerica: true, celula: ({ difal }) => formatarMoeda(difal) },
              { titulo: 'FCP', numerica: true, celula: ({ fcp }) => formatarMoeda(fcp) },
            ]}
            linhas={meses.dados ?? []}
            chave={({ mes }) => mes}
          />
        </Cartao>
      )}
      {aberta !== undefined && (
        <DifalCompraModal
          id={aberta}
          aoFechar={() => {
            setAberta(undefined)
            entradas.recarregar()
            meses.recarregar()
          }}
        />
      )}
    </div>
  )
}
