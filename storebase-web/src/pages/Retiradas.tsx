import { PackageCheck } from 'lucide-react'
import { useState } from 'react'
import { Botao, Carregando, Cartao, type Coluna, Tabela, Vazio } from '../components/ui'
import { RetiradaModal } from '../components/vendas/RetiradaModal'
import { useConsulta } from '../hooks/useConsulta'
import { listarRetiradas } from '../services/recursos'
import type { RetiradaAberta } from '../types/recursos'
import { formatarCodigo, formatarData } from '../utils/formatadores'

export function Retiradas() {
  const { dados, recarregar } = useConsulta(listarRetiradas)
  const [aberta, setAberta] = useState<number>()
  if (!dados) return <Carregando />

  const colunas: Coluna<RetiradaAberta>[] = [
    { titulo: 'Pedido', celula: (r) => formatarCodigo(r.vendaId) },
    { titulo: 'Cliente', celula: (r) => r.cliente ?? 'Venda avulsa' },
    { titulo: 'Data', celula: (r) => formatarData(r.data) },
    { titulo: 'Entrega', celula: (r) => (r.dataEntrega ? formatarData(r.dataEntrega) : '-') },
    { titulo: 'Comprado', numerica: true, celula: (r) => r.vendida },
    { titulo: 'Falta retirar', numerica: true, celula: (r) => r.pendente },
    {
      titulo: 'Ações',
      celula: (r) => (
        <Botao variante="secundario" onClick={() => setAberta(r.vendaId)}>
          Retirar
        </Botao>
      ),
    },
  ]

  return (
    <Cartao>
      <Tabela
        legenda="Retiradas pendentes"
        colunas={colunas}
        linhas={dados}
        chave={(r) => r.vendaId}
        vazio={
          <Vazio
            titulo="Nada para retirar"
            descricao="Marque o pedido de venda como retirada em partes ao vender, ou pelo detalhe dele."
            icone={PackageCheck}
          />
        }
      />
      {aberta !== undefined && (
        <RetiradaModal
          vendaId={aberta}
          aoFechar={() => {
            setAberta(undefined)
            recarregar()
          }}
        />
      )}
    </Cartao>
  )
}
