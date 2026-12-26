import { buscarProdutoPorCodigoBarras, listarPaginaProdutos } from '../../services/produtos'
import type { Produto } from '../../types'
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { BuscaComLista } from '../ui'
import { formatarQuantidade } from '../../utils/quantidade'

interface BuscaProdutoProps {
  rotulo?: string
  erro?: string
  autoFocus?: boolean
  aoEscolher: (produto: Produto) => void
}

function ehExato(produto: Produto, termo: string): boolean {
  return (
    (/^\d+$/.test(termo) && Number(termo) === produto.id) ||
    produto.codigo.toLowerCase() === termo.toLowerCase()
  )
}

export function BuscaProduto(props: BuscaProdutoProps) {
  return (
    <BuscaComLista
      rotulo="Adicionar produto"
      placeholder="Nome, código, referência, marca ou código de barras"
      dica="Leia o código de barras ou digite e tecle Enter."
      listar={listarPaginaProdutos}
      buscarDireto={buscarProdutoPorCodigoBarras}
      ehExato={ehExato}
      descrever={(produto) => (
        <span className="flex flex-wrap justify-between gap-x-4">
          <span>
            <span className="tabular-nums text-texto-suave">{formatarCodigo(produto.id)}</span>{' '}
            <span className="font-medium">{produto.nome}</span>
            {produto.marca && <span className="text-texto-suave"> · {produto.marca}</span>}
          </span>
          <span className="tabular-nums">
            {formatarMoeda(produto.precoVigente)}
            {produto.precoVigente < produto.precoVenda && (
              <span className="font-medium text-sucesso-texto">
                {' '}
                · promoção, de {formatarMoeda(produto.precoVenda)}
              </span>
            )}
            <span className="text-texto-suave"> · {formatarQuantidade(produto.quantidadeEstoque)} em estoque</span>
          </span>
        </span>
      )}
      {...props}
    />
  )
}
