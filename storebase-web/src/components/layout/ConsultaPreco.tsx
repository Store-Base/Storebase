import { Tag } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useAtalho } from '../../hooks/useAtalho'
import { useAtalhos } from '../../hooks/useAtalhos'
import { useAuth } from '../../hooks/useAuth'
import { useConsulta } from '../../hooks/useConsulta'
import { useIdioma } from '../../hooks/useIdioma'
import { useNomesLocalizacao } from '../../hooks/useNomesLocalizacao'
import { buscarFotoProduto } from '../../services/produtos'
import type { Produto } from '../../types'
import { formatarData, formatarMoeda } from '../../utils/formatadores'
import { textoLocal } from '../../utils/localizacao'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { Modal } from '../ui'
import { formatarQuantidade } from '../../utils/quantidade'

/** Telas cujo dono pode ler produtos (Acesso.LER_PRODUTOS, no servidor). */
const LEEM_PRODUTOS = [
  'PRODUTOS',
  'VENDAS',
  'PDV',
  'ORCAMENTOS',
  'ESTOQUE',
  'ENTRADAS',
  'PEDIDOS_COMPRA',
  'RELATORIO_KARDEX',
  'ETIQUETAS',
  'TRANSFERENCIAS',
  'KITS',
  'INVENTARIO',
  'ORDENS_SERVICO',
]

/** Consulta de preço por cima de qualquer tela, sem perder o que estava aberto. */
export function ConsultaPreco({ grande = false }: { grande?: boolean }) {
  const [aberta, setAberta] = useState(false)
  const { sessao } = useAuth()
  const { tForaFiscal } = useIdioma()
  const tecla = useAtalhos().tecla('CONSULTA_PRECO')
  const pode =
    sessao?.cargo === 'ADMINISTRADOR' ||
    !!sessao?.telas.some((tela) => LEEM_PRODUTOS.includes(tela))

  useAtalho(pode ? tecla : '', () => setAberta((atual) => !atual))

  if (!pode) return null
  return (
    <>
      <button
        type="button"
        onClick={() => setAberta(true)}
        title={`${tForaFiscal('Consultar preço')} (${tecla})`}
        aria-label={tForaFiscal('Consultar preço')}
        className="inline-flex items-center gap-2 rounded-md p-2 text-sm hover:bg-realce"
      >
        <Tag aria-hidden className="size-5" />
        <span className={grande ? '' : 'max-xl:hidden'}>
          {tForaFiscal('Preço')} ({tecla})
        </span>
      </button>
      {aberta && <Janela aoFechar={() => setAberta(false)} />}
    </>
  )
}

function Janela({ aoFechar }: { aoFechar: () => void }) {
  const [produto, setProduto] = useState<Produto>()

  return (
    <Modal aberto titulo="Consulta de preço" aoFechar={aoFechar}>
      {/* Marca a janela: os atalhos da venda por baixo não agem enquanto ela está aberta. */}
      <div data-consulta-preco className="flex flex-col gap-4">
        <BuscaProduto rotulo="Produto" autoFocus aoEscolher={setProduto} />
        {produto && <Resultado key={produto.id} produto={produto} />}
      </div>
    </Modal>
  )
}

function Resultado({ produto }: { produto: Produto }) {
  const consultar = useCallback(() => buscarFotoProduto(produto.id), [produto.id])
  const { dados: foto } = useConsulta(consultar)
  const emPromocao = produto.precoVigente < produto.precoVenda
  const local = textoLocal(produto, useNomesLocalizacao())

  return (
    <div role="status" className="flex flex-wrap items-center gap-4 border-t border-borda pt-4">
      {foto && (
        <img
          src={foto}
          alt={`Foto de ${produto.nome}`}
          className="size-32 rounded-md border border-borda bg-white object-contain"
        />
      )}
      <div className="min-w-0 flex-1">
        <p className="text-lg font-semibold">{produto.nome}</p>
        {produto.marca && <p className="text-sm text-texto-suave">{produto.marca}</p>}
        <p className="text-4xl font-bold text-destaque tabular-nums">
          {formatarMoeda(produto.precoVigente)}
        </p>
        {emPromocao && produto.promocao && (
          <p className="text-sm font-medium text-sucesso-texto">
            Promoção até {formatarData(produto.promocao.fim)}, de{' '}
            {formatarMoeda(produto.precoVenda)}
          </p>
        )}
        <p className="text-sm text-texto-suave">{formatarQuantidade(produto.quantidadeEstoque)} em estoque</p>
        {local && <p className="text-sm font-medium">{local}</p>}
      </div>
    </div>
  )
}
