import { Boxes, Pencil, Plus } from 'lucide-react'
import { useState } from 'react'
import { FormularioKit } from '../components/kits/FormularioKit'
import { Botao, BotaoIcone, Cartao, type Coluna, Tabela, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { type Kit, listarKits } from '../services/kits'
import { formatarMoeda } from '../utils/formatadores'
import { formatarQuantidade } from '../utils/quantidade'

export function Kits() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarKits)
  /** Kit em edição, ou "novo". */
  const [formulario, setFormulario] = useState<Kit | 'novo'>()

  const colunas: Coluna<Kit>[] = [
    { titulo: 'Referência', celula: ({ produto }) => produto.codigo },
    {
      titulo: 'Kit',
      celula: ({ produto }) => (
        <>
          <span className="font-medium">{produto.nome}</span>
          {!produto.ativo && <span className="block text-xs text-texto-suave">Inativo</span>}
        </>
      ),
    },
    {
      titulo: 'Leva',
      celula: ({ componentes }) =>
        componentes.map((item) => (
          <span key={item.produtoId} className="block">
            {formatarQuantidade(item.quantidade)} × {item.nome}
          </span>
        )),
    },
    { titulo: 'Preço', numerica: true, celula: ({ produto }) => formatarMoeda(produto.precoVenda) },
    { titulo: 'Custo', numerica: true, celula: ({ produto }) => formatarMoeda(produto.custo) },
    { titulo: 'Dá para montar', numerica: true, celula: ({ produto }) => produto.quantidadeEstoque },
    {
      titulo: 'Ações',
      celula: (kit) =>
        kit.produto.ativo && (
          <BotaoIcone
            icone={Pencil}
            dica="Editar"
            alvo={kit.produto.nome}
            onClick={() => setFormulario(kit)}
          />
        ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-4">
        <p className="max-w-prose text-sm text-texto-suave">
          O kit tem preço próprio e, no pedido de venda, baixa o estoque de cada produto. Para inativar um kit
          ou preencher os dados fiscais dele, use Produtos.
        </p>
        <Botao onClick={() => setFormulario('novo')}>
          <Plus aria-hidden className="size-4" /> Novo kit
        </Botao>
      </div>
      <Tabela
        ajustavel
        legenda="Kits e combos"
        colunas={colunas}
        linhas={dados ?? []}
        chave={({ produto }) => produto.id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar os kits"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={Boxes} titulo="Nenhum kit cadastrado" />
          )
        }
      />
      {formulario && (
        <FormularioKit
          kit={formulario === 'novo' ? null : formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
    </Cartao>
  )
}
