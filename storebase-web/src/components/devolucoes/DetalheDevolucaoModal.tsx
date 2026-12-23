import { Download } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import type { Devolucao } from '../../types'
import { formatarCodigo, formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { Botao, type Coluna, Modal, Tabela } from '../ui'

const COLUNAS: Coluna<Devolucao['itens'][number]>[] = [
  { titulo: 'Produto', celula: ({ nome }) => nome },
  { titulo: 'Quantidade', numerica: true, celula: ({ quantidade }) => quantidade },
  {
    titulo: 'Estoque',
    celula: ({ voltouEstoque }) => (voltouEstoque ? 'Voltou' : 'Não voltou'),
  },
  { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
]

export function DetalheDevolucaoModal({
  devolucao,
  aoFechar,
}: {
  devolucao: Devolucao
  aoFechar: () => void
}) {
  const [baixando, setBaixando] = useState(false)

  async function baixar() {
    setBaixando(true)
    try {
      const { baixarComprovanteDevolucao } = await import('../../utils/pdf/devolucao')
      baixarComprovanteDevolucao(devolucao)
    } catch {
      toast.error('Não foi possível gerar o comprovante.')
    } finally {
      setBaixando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={`Devolução ${formatarCodigo(devolucao.id)}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Fechar
          </Botao>
          <Botao carregando={baixando} onClick={() => void baixar()}>
            <Download aria-hidden className="size-4" /> Baixar comprovante
          </Botao>
        </>
      }
    >
      <div className="flex flex-col gap-4">
        <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm">
          {[
            ['Data', formatarDataHora(devolucao.data)],
            ['Venda', formatarCodigo(devolucao.vendaId)],
            ['Cliente', devolucao.cliente ?? 'Avulso'],
            ['Funcionário', devolucao.funcionario],
            ['Motivo', devolucao.motivo ?? 'Não informado'],
            ...(devolucao.valorAbatido > 0
              ? [['Abatido do que devia', formatarMoeda(devolucao.valorAbatido)]]
              : []),
            ['Em dinheiro', formatarMoeda(devolucao.valorDinheiro)],
            ['Em crédito', formatarMoeda(devolucao.valorCredito)],
          ].map(([nome, valor]) => (
            <div key={nome} className="contents">
              <dt className="text-texto-suave">{nome}</dt>
              <dd>{valor}</dd>
            </div>
          ))}
        </dl>
        <Tabela
          legenda="Itens devolvidos"
          colunas={COLUNAS}
          linhas={devolucao.itens}
          chave={({ produtoId }) => produtoId}
        />
        <p className="text-right text-lg font-bold text-destaque tabular-nums">
          Total devolvido {formatarMoeda(devolucao.valorTotal)}
        </p>
      </div>
    </Modal>
  )
}
