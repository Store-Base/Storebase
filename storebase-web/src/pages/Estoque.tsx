import {
  Boxes,
  CirclePlus,
  History,
  MapPin,
  ShoppingBag,
  SlidersHorizontal,
  TriangleAlert,
} from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { EtiquetaSituacao } from '../components/estoque/EtiquetaSituacao'
import { LocalizacaoModal } from '../components/estoque/LocalizacaoModal'
import { MovimentoModal, type TipoMovimento } from '../components/estoque/MovimentoModal'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Paginacao,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { useNomesLocalizacao } from '../hooks/useNomesLocalizacao'
import { consultarEstoque } from '../services/estoque'
import type { ItemEstoque } from '../types'
import { combinaComBusca } from '../utils/busca'
import { formatarCodigo } from '../utils/formatadores'
import { textoLocal } from '../utils/localizacao'
import { paginar } from '../utils/pagina'

export function Estoque() {
  const navegar = useNavigate()
  const { pode } = useAcesso()
  const [situacao, setSituacao] = useState('')
  const [busca, setBusca] = useState('')
  const [paginaPedida, setPaginaPedida] = useState(0)
  const [movimento, setMovimento] = useState<{ tipo: TipoMovimento; item: ItemEstoque }>()
  const [localizando, setLocalizando] = useState<ItemEstoque>()
  const nomes = useNomesLocalizacao()
  const { dados, carregando, falhou, recarregar } = useConsulta(consultarEstoque)

  const encontrados = (dados?.items ?? []).filter(
    (item) =>
      (!situacao || item.status === situacao) &&
      combinaComBusca(busca, item.produtoId, [
        item.nomeProduto,
        item.codigo,
        item.categoria,
        textoLocal(item, nomes),
      ]),
  )
  const { linhas, pagina, totalPaginas } = paginar(encontrados, paginaPedida)
  const criticos = (dados?.alertas ?? []).filter((item) => item.status === 'CRITICO')
  const baixos = (dados?.alertas ?? []).filter((item) => item.status === 'BAIXO')

  const colunas: Coluna<ItemEstoque>[] = [
    {
      titulo: 'Código',
      celula: (item) => (
        <>
          <span className="tabular-nums">{formatarCodigo(item.produtoId)}</span>
          <span className="block text-xs whitespace-nowrap text-texto-suave">{item.codigo}</span>
        </>
      ),
    },
    {
      titulo: 'Produto e lugar',
      celula: (item) => (
        <div className="min-w-40">
          <span className="font-medium">{item.nomeProduto}</span>
          <button
            type="button"
            aria-label={`Localização: ${item.nomeProduto}`}
            onClick={() => setLocalizando(item)}
            className="flex items-center gap-1 text-left text-xs text-texto-suave hover:underline"
          >
            <MapPin aria-hidden className="size-3 shrink-0" />
            {textoLocal(item, nomes) || 'Informar o lugar'}
          </button>
        </div>
      ),
    },
    { titulo: 'Categoria', celula: (item) => item.categoria },
    { titulo: 'Quantidade', numerica: true, celula: (item) => item.quantidade },
    { titulo: 'Mínimo', numerica: true, celula: (item) => item.estoqueMinimo },
    { titulo: 'Situação', celula: (item) => <EtiquetaSituacao situacao={item.status} /> },
    {
      titulo: 'Ações',
      celula: (item) => (
        <div className="flex gap-2">
          <Botao
            variante="secundario"
            aria-label={`Entrada: ${item.nomeProduto}`}
            onClick={() => setMovimento({ tipo: 'entrada', item })}
          >
            <CirclePlus aria-hidden className="size-4" /> Entrada
          </Botao>
          <Botao
            variante="secundario"
            aria-label={`Ajuste: ${item.nomeProduto}`}
            onClick={() => setMovimento({ tipo: 'ajuste', item })}
          >
            <SlidersHorizontal aria-hidden className="size-4" /> Ajuste
          </Botao>
          {item.status !== 'OK' && pode('/pedidos-compra') && (
            <BotaoIcone
              icone={ShoppingBag}
              dica="Pedir ao fornecedor"
              alvo={item.nomeProduto}
              onClick={() => navegar(`/pedidos-compra?produto=${item.produtoId}`)}
            />
          )}
          {pode('/relatorios/kardex') && (
            <BotaoIcone
              icone={History}
              dica="Kardex"
              alvo={item.nomeProduto}
              onClick={() => navegar(`/relatorios/kardex?produto=${item.produtoId}`)}
            />
          )}
        </div>
      ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Alerta itens={criticos} tom="bg-erro-fundo text-erro-texto" descricao="em estoque crítico" />
      <Alerta itens={baixos} tom="bg-aviso-fundo text-aviso-texto" descricao="com estoque baixo" />
      {criticos.length + baixos.length > 0 && pode('/pedidos-compra') && (
        <Botao className="self-start" onClick={() => navegar('/pedidos-compra?sugerir=1')}>
          <ShoppingBag aria-hidden className="size-4" /> Pedir ao fornecedor
        </Botao>
      )}

      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-4">
          <div className="min-w-60 flex-1">
            <Campo
              rotulo="Buscar"
              type="search"
              placeholder="Nome, código, referência, categoria ou lugar"
              value={busca}
              onChange={(evento) => {
                setBusca(evento.target.value)
                setPaginaPedida(0)
              }}
            />
          </div>
          <Selecao
            rotulo="Situação"
            textoVazio="Todas"
            opcoes={[
              { valor: 'OK', texto: 'OK' },
              { valor: 'BAIXO', texto: 'Baixo' },
              { valor: 'CRITICO', texto: 'Crítico' },
            ]}
            value={situacao}
            onChange={(evento) => {
              setSituacao(evento.target.value)
              setPaginaPedida(0)
            }}
          />
        </div>

        <Tabela
          ajustavel
          legenda="Posição do estoque"
          colunas={colunas}
          linhas={linhas}
          chave={(item) => item.produtoId}
          carregando={carregando}
          vazio={
            falhou ? (
              <Vazio
                titulo="Não foi possível carregar o estoque"
                acao={
                  <Botao variante="secundario" onClick={recarregar}>
                    Tentar novamente
                  </Botao>
                }
              />
            ) : (
              <Vazio icone={Boxes} titulo="Nenhum item encontrado" />
            )
          }
        />
        {encontrados.length > 0 && (
          <Paginacao
            pagina={pagina}
            totalPaginas={totalPaginas}
            totalItens={encontrados.length}
            aoMudar={setPaginaPedida}
          />
        )}
      </Cartao>

      {localizando && (
        <LocalizacaoModal
          item={localizando}
          nomes={nomes}
          aoFechar={() => setLocalizando(undefined)}
          aoSalvar={() => {
            setLocalizando(undefined)
            recarregar()
          }}
        />
      )}
      {movimento && (
        <MovimentoModal
          {...movimento}
          aoFechar={() => setMovimento(undefined)}
          aoSalvar={() => {
            setMovimento(undefined)
            recarregar()
          }}
        />
      )}
    </div>
  )
}

function Alerta({
  itens,
  tom,
  descricao,
}: {
  itens: ItemEstoque[]
  tom: string
  descricao: string
}) {
  if (itens.length === 0) return null
  return (
    <div className={`flex gap-3 rounded-lg px-4 py-3 text-sm ${tom}`}>
      <TriangleAlert aria-hidden className="mt-0.5 size-5 shrink-0" />
      <p>
        <strong>
          {itens.length} {itens.length === 1 ? 'produto' : 'produtos'} {descricao}
        </strong>
        <span className="block">{itens.map((item) => item.nomeProduto).join(', ')}</span>
      </p>
    </div>
  )
}
