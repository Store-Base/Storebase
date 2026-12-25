import { Trash2 } from 'lucide-react'
import type { Categoria } from '../../types'
import {
  custoUnitario,
  type ErrosItem,
  type ItemEntrada,
  type ProdutoDigitado,
  produtoVazio,
} from '../../utils/entrada'
import { formatarCodigo, formatarMargem, formatarMoeda } from '../../utils/formatadores'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { Botao, BotaoIcone, Campo, Etiqueta, Selecao } from '../ui'
import { AlertaDeCusto } from './AlertaDeCusto'
import { ConversaoDoItem } from './ConversaoDoItem'

interface ItemDaEntradaProps {
  item: ItemEntrada
  erros: ErrosItem
  categorias: Categoria[]
  fornecedor: string
  aoMudar: (item: ItemEntrada) => void
  aoRemover: () => void
}

/** Um item da nota: quanto entra no estoque e em qual produto da loja. */
export function ItemDaEntrada({ item, erros, categorias, fornecedor, aoMudar, aoRemover }: ItemDaEntradaProps) {
  const { produto, novo } = item
  const nome = item.descricao || produto?.nome || novo?.nome || 'Item novo'
  const dinheiro = { type: 'number', min: 0, step: 0.01, inputMode: 'decimal' } as const
  const custo = custoUnitario(item)

  const campoNovo = (campo: keyof ProdutoDigitado, valor: string) =>
    novo && aoMudar({ ...item, novo: { ...novo, [campo]: valor } })

  return (
    <li className="rounded-md border border-borda p-4">
      <div className="mb-3 flex items-start justify-between gap-2">
        <div>
          <p className="flex flex-wrap items-center gap-2 font-medium">
            {nome}
            {novo && <Etiqueta tom="aviso">Produto novo</Etiqueta>}
            {produto && <Etiqueta tom="sucesso">Já cadastrado</Etiqueta>}
          </p>
          {item.naNota && (
            <p className="text-sm text-texto-suave">
              Na nota: {item.naNota}
              {item.codigoFornecedor && `, código ${item.codigoFornecedor} do fornecedor`}
            </p>
          )}
        </div>
        <BotaoIcone icone={Trash2} dica="Não dar entrada" alvo={nome} onClick={aoRemover} />
      </div>

      <ConversaoDoItem item={item} fornecedor={fornecedor} aoMudar={aoMudar} />

      <div className="grid items-start gap-3 sm:grid-cols-3">
        <Campo
          rotulo="Unidades que entram"
          type="number"
          min={1}
          step={1}
          inputMode="numeric"
          required
          value={item.quantidade}
          erro={erros.quantidade}
          onChange={(evento) => aoMudar({ ...item, quantidade: evento.target.value })}
        />
        <Campo
          rotulo="Valor do item na nota (R$)"
          {...dinheiro}
          required
          value={item.valorTotal}
          erro={erros.valorTotal}
          onChange={(evento) => aoMudar({ ...item, valorTotal: evento.target.value })}
        />
        <Campo
          rotulo="Custo por unidade"
          readOnly
          className="bg-rebaixado"
          value={formatarMoeda(custo)}
        />
      </div>

      <AlertaDeCusto item={item} aoMudar={aoMudar} />

      <div className="mt-3">
        {produto ? (
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-md bg-rebaixado px-3 py-2 text-sm">
            <p>
              Entra em <span className="tabular-nums">{formatarCodigo(produto.id)}</span>{' '}
              <strong>{produto.nome}</strong> ({produto.codigo})
            </p>
            <Botao variante="discreto" onClick={() => aoMudar({ ...item, produto: null, fator: undefined, lembrar: false, novoPreco: null })}>
              Trocar produto
            </Botao>
          </div>
        ) : novo ? (
          <div className="grid items-start gap-3 rounded-md bg-rebaixado p-3 sm:grid-cols-2 lg:grid-cols-4">
            <div className="sm:col-span-2">
              <Campo
                rotulo="Nome"
                required
                maxLength={255}
                value={novo.nome}
                erro={erros.nome}
                onChange={(evento) => campoNovo('nome', evento.target.value)}
              />
            </div>
            <Campo
              rotulo="Referência"
              required
              maxLength={50}
              value={novo.codigo}
              erro={erros.codigo}
              onChange={(evento) => campoNovo('codigo', evento.target.value)}
            />
            <Campo
              rotulo="Código de barras"
              maxLength={50}
              value={novo.codigoBarras}
              onChange={(evento) => campoNovo('codigoBarras', evento.target.value)}
            />
            <Selecao
              rotulo="Categoria"
              textoVazio="Sem categoria"
              opcoes={categorias.map(({ nome: valor }) => ({ valor, texto: valor }))}
              value={novo.categoria}
              onChange={(evento) => campoNovo('categoria', evento.target.value)}
            />
            <Campo
              rotulo="Preço de venda (R$)"
              {...dinheiro}
              required
              value={novo.precoVenda}
              erro={erros.precoVenda}
              dica={
                Number(novo.precoVenda) > 0
                  ? `Margem de ${formatarMargem(Number(novo.precoVenda), custo)}`
                  : undefined
              }
              onChange={(evento) => campoNovo('precoVenda', evento.target.value)}
            />
            <div className="self-center text-sm sm:col-span-2">
              <Botao variante="discreto" onClick={() => aoMudar({ ...item, novo: null })}>
                Usar um produto já cadastrado
              </Botao>
            </div>
          </div>
        ) : (
          <div className="flex flex-col gap-2">
            <BuscaProduto
              erro={erros.produto}
              aoEscolher={({ id, nome: nomeProduto, codigo }) =>
                aoMudar({ ...item, produto: { id, nome: nomeProduto, codigo } })
              }
            />
            <Botao
              variante="discreto"
              className="self-start"
              onClick={() =>
                aoMudar({
                  ...item,
                  novo: { ...produtoVazio(), nome: item.descricao ?? '' },
                })
              }
            >
              Cadastrar produto novo
            </Botao>
          </div>
        )}
      </div>
    </li>
  )
}
