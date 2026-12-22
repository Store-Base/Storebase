import { Download } from 'lucide-react'
import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarVenda } from '../../services/vendas'
import type { ItemVenda, Venda } from '../../types'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { NOME_FORMA_PAGAMENTO, resumoDaVenda } from '../../utils/pagamento'
import { Botao, Carregando, type Coluna, Modal, Tabela, Vazio } from '../ui'
import { ResumoPagamento } from './ResumoPagamento'

const COLUNAS: Coluna<ItemVenda>[] = [
  { titulo: 'Produto', celula: (item) => item.nomeProduto },
  { titulo: 'Quantidade', numerica: true, celula: (item) => item.quantidade },
  { titulo: 'Preço', numerica: true, celula: (item) => formatarMoeda(item.precoUnitario) },
  { titulo: 'Total', numerica: true, celula: (item) => formatarMoeda(item.subtotal) },
]

interface DetalheVendaModalProps {
  id: number
  titulo?: string
  aoFechar: () => void
}

export function DetalheVendaModal({
  id,
  titulo = `Venda ${formatarCodigo(id)}`,
  aoFechar,
}: DetalheVendaModalProps) {
  const consultar = useCallback(() => buscarVenda(id), [id])
  const { dados: venda, carregando } = useConsulta(consultar)
  const [baixando, setBaixando] = useState(false)

  async function baixar(vendaCarregada: Venda) {
    setBaixando(true)
    try {
      // Só aqui, porque a biblioteca de PDF é grande.
      const { baixarComprovante } = await import('../../utils/pdf/comprovante')
      baixarComprovante(vendaCarregada)
    } catch {
      toast.error('Não foi possível gerar o comprovante.')
    } finally {
      setBaixando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={titulo}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Fechar
          </Botao>
          {venda && (
            <Botao carregando={baixando} onClick={() => void baixar(venda)}>
              <Download aria-hidden className="size-4" /> Baixar comprovante
            </Botao>
          )}
        </>
      }
    >
      {carregando ? (
        <Carregando />
      ) : !venda ? (
        <Vazio titulo="Não foi possível carregar a venda" />
      ) : (
        <div className="flex flex-col gap-4">
          <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm">
            {[
              ['Data', formatarData(venda.data)],
              ['Cliente', venda.clienteNome],
              ['Funcionário', venda.funcionarioNome],
              [
                'Pagamento',
                venda.formaPagamento
                  ? NOME_FORMA_PAGAMENTO[venda.formaPagamento]
                  : 'Não informado',
              ],
            ].map(([nome, valor]) => (
              <div key={nome} className="contents">
                <dt className="text-texto-suave">{nome}</dt>
                <dd>{valor}</dd>
              </div>
            ))}
          </dl>
          <Tabela
            legenda="Itens da venda"
            colunas={COLUNAS}
            linhas={venda.itens}
            chave={(item) => item.produto.id}
          />
          {venda.observacoes && (
            <p className="rounded-md bg-rebaixado p-3 text-sm whitespace-pre-line">
              <strong>Observações:</strong> {venda.observacoes}
            </p>
          )}
          <ResumoPagamento {...resumoDaVenda(venda)} />
        </div>
      )}
    </Modal>
  )
}
