import { BotaoHistorico } from '../components/historico/BotaoHistorico'
import { useRecente } from '../hooks/useRecente'
import { History, Package, Pencil, Plus, Power, RotateCcw, Shapes, Tag } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { EtiquetaSituacao } from '../components/estoque/EtiquetaSituacao'
import { AjustarCurva, TagCurva } from '../components/produtos/CurvaDoProduto'
import { FormularioProduto } from '../components/produtos/FormularioProduto'
import { HistoricoPrecoModal } from '../components/produtos/HistoricoPrecoModal'
import { NcmParaRevisar } from '../components/produtos/NcmParaRevisar'
import { PrecoDoProduto } from '../components/produtos/PrecoDoProduto'
import { VariacoesModal } from '../components/produtos/VariacoesModal'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Paginacao,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useParametro } from '../hooks/useParametro'
import { useConsulta } from '../hooks/useConsulta'
import { useListaPaginada } from '../hooks/useListaPaginada'
import { buscarCurva } from '../services/precos'
import {
  buscarProduto,
  inativarProduto,
  listarPaginaProdutos,
  listarPaginaProdutosInativos,
  reativarProduto,
} from '../services/produtos'
import type { FiltroPagina, Produto } from '../types'
import { formatarCodigo, formatarMoeda } from '../utils/formatadores'

export function Produtos() {
  const [inativos, setInativos] = useState(false)
  const buscaPedida = useParametro('busca')
  /** Produto em edição, ou "novo". */
  const [formulario, setFormulario] = useState<Produto | 'novo'>()
  useRecente('PRODUTO', typeof formulario === 'object' ? formulario.id : null)
  const [historico, setHistorico] = useState<Produto>()
  const [variacoes, setVariacoes] = useState<Produto>()
  const [aConfirmar, setAConfirmar] = useState<Produto>()
  const [ocupado, setOcupado] = useState(false)
  const { pode } = useAcesso()
  const navegar = useNavigate()

  const [curva, setCurva] = useState('')
  const [curvaAberta, setCurvaAberta] = useState(false)
  const listar = useCallback(
    (filtro: FiltroPagina) =>
      inativos ? listarPaginaProdutosInativos(filtro) : listarPaginaProdutos({ ...filtro, curva: curva || undefined }),
    [inativos, curva],
  )
  const { busca, setBusca, setPagina, linhas, paginacao, carregando, falhou, recarregar } = useListaPaginada(
    listar,
    buscaPedida,
  )
  const { dados: classes, recarregar: recarregarCurva } = useConsulta(buscarCurva)
  const classeDe = new Map(classes?.produtos.map((c) => [c.produtoId, c]))

  async function editar(id: number) {
    try {
      // Busca de novo: o estoque pode ter mudado desde que a lista abriu.
      setFormulario(await buscarProduto(id))
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  // A revisão antes da nota traz direto para o produto, como ?editar=12.
  const pedidoDeEdicao = Number(useParametro('editar'))
  useEffect(() => {
    if (pedidoDeEdicao > 0) {
      buscarProduto(pedidoDeEdicao)
        .then(setFormulario)
        .catch(() => {})
    }
  }, [pedidoDeEdicao])

  async function trocarSituacao(produto: Produto) {
    setOcupado(true)
    try {
      await (produto.ativo ? inativarProduto(produto.id) : reativarProduto(produto.id))
      toast.success(produto.ativo ? 'Produto inativado.' : 'Produto reativado.')
      setAConfirmar(undefined)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  const colunas: Coluna<Produto>[] = [
    {
      titulo: 'Código',
      celula: (produto) => <span className="tabular-nums">{formatarCodigo(produto.id)}</span>,
    },
    {
      titulo: 'Nome',
      celula: (produto) => (
        <>
          {classeDe.has(produto.id) && (
            <span className="float-right ml-2">
              <TagCurva classe={classeDe.get(produto.id)!} cruzada={classes!.configuracao.cruzada} />
            </span>
          )}
          <span className="block min-w-36 font-medium">{produto.nome}</span>
          <span className="block text-xs text-texto-suave">Ref. {produto.codigo}</span>
          {produto.kit && <span className="block text-xs text-texto-suave">Kit</span>}
          {produto.foraDeLinha && <Etiqueta tom="roxo">Fora de linha</Etiqueta>}
          {produto.marca && (
            <span className="block text-xs text-texto-suave">{produto.marca}</span>
          )}
        </>
      ),
    },
    { titulo: 'Categoria', celula: (produto) => produto.categoria },
    { titulo: 'Preço', numerica: true, celula: (produto) => <PrecoDoProduto produto={produto} /> },
    { titulo: 'Custo', numerica: true, celula: (produto) => formatarMoeda(produto.custo) },
    { titulo: 'Estoque', numerica: true, celula: (produto) => produto.quantidadeEstoque },
    {
      titulo: 'Situação',
      celula: (produto) => <EtiquetaSituacao situacao={produto.situacaoEstoque} />,
    },
    {
      titulo: 'Ações',
      celula: (produto) => (
        <div className="flex gap-1">
          <BotaoIcone
            icone={History}
            dica="Histórico de preço"
            alvo={produto.nome}
            onClick={() => setHistorico(produto)}
          />
          <BotaoHistorico tipo="PRODUTO" id={produto.id} nome={produto.nome} icone />
          {produto.ativo && (
            <BotaoIcone
              icone={Pencil}
              dica="Editar"
              alvo={produto.nome}
              onClick={() => editar(produto.id)}
            />
          )}
          {produto.ativo && !produto.kit && (
            <BotaoIcone
              icone={Shapes}
              dica="Variações"
              alvo={produto.nome}
              onClick={() => setVariacoes(produto)}
            />
          )}
          {produto.ativo && pode('/etiquetas') && (
            <BotaoIcone
              icone={Tag}
              dica="Fazer etiqueta"
              alvo={produto.nome}
              onClick={() => navegar(`/etiquetas?produto=${produto.id}`)}
            />
          )}
          <BotaoIcone
            icone={produto.ativo ? Power : RotateCcw}
            dica={produto.ativo ? 'Inativar' : 'Reativar'}
            alvo={produto.nome}
            onClick={() => setAConfirmar(produto)}
          />
        </div>
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Buscar"
            type="search"
            placeholder="Nome, código, referência, categoria, marca ou código de barras"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        <Selecao
          rotulo="Mostrar"
          opcoes={[
            { valor: 'ativos', texto: 'Produtos ativos' },
            { valor: 'inativos', texto: 'Produtos inativos' },
          ]}
          value={inativos ? 'inativos' : 'ativos'}
          onChange={(evento) => {
            setInativos(evento.target.value === 'inativos')
            setPagina(0)
          }}
        />
        {!inativos && (
          <Selecao
            rotulo="Curva ABC"
            textoVazio="Todas"
            opcoes={[
              { valor: 'A', texto: 'A, os que mais faturam' },
              { valor: 'B', texto: 'B' },
              { valor: 'C', texto: 'C' },
              { valor: 'D', texto: 'D, sem giro' },
              { valor: 'NOVO', texto: 'Novo' },
            ]}
            value={curva}
            onChange={(evento) => setCurva(evento.target.value)}
          />
        )}
        <Botao variante="secundario" onClick={() => setCurvaAberta(true)} disabled={!classes}>
          Ajustar curva
        </Botao>
        <NcmParaRevisar aoEditar={editar} />
        <Botao onClick={() => setFormulario('novo')}>
          <Plus aria-hidden className="size-4" /> Novo produto
        </Botao>
      </div>

      <Tabela
        ajustavel
        legenda={inativos ? 'Produtos inativos' : 'Produtos ativos'}
        colunas={colunas}
        linhas={linhas}
        chave={(produto) => produto.id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar os produtos"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio
              icone={Package}
              titulo={inativos ? 'Nenhum produto inativo encontrado' : 'Nenhum produto encontrado'}
            />
          )
        }
      />
      {paginacao && <Paginacao {...paginacao} aoMudar={setPagina} />}

      {curvaAberta && classes && (
        <AjustarCurva
          curva={classes}
          aoFechar={() => setCurvaAberta(false)}
          aoMudar={() => {
            recarregarCurva()
            recarregar()
          }}
        />
      )}
      {formulario && (
        <FormularioProduto
          produto={formulario === 'novo' ? null : formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
      {historico && (
        <HistoricoPrecoModal produto={historico} aoFechar={() => setHistorico(undefined)} />
      )}
      {variacoes && (
        <VariacoesModal
          produto={variacoes}
          aoFechar={() => setVariacoes(undefined)}
          aoMudar={recarregar}
        />
      )}
      <Confirmacao
        aberto={aConfirmar !== undefined}
        titulo={aConfirmar?.ativo ? 'Inativar produto' : 'Reativar produto'}
        mensagem={
          aConfirmar?.ativo
            ? `"${aConfirmar.nome}" sai das listas e das vendas novas. As vendas antigas não mudam, e você pode reativar o produto depois.`
            : `"${aConfirmar?.nome}" volta para as listas e pode ser vendido de novo.`
        }
        textoConfirmar={aConfirmar?.ativo ? 'Inativar' : 'Reativar'}
        perigo={aConfirmar?.ativo}
        carregando={ocupado}
        aoCancelar={() => setAConfirmar(undefined)}
        aoConfirmar={() => aConfirmar && trocarSituacao(aConfirmar)}
      />
    </Cartao>
  )
}
