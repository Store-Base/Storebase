import { ClipboardList, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { BuscaProduto } from '../components/produtos/BuscaProduto'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Carregando,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useNomesLocalizacao } from '../hooks/useNomesLocalizacao'
import { listarCategorias } from '../services/categorias'
import {
  abrirInventario,
  aplicarInventario,
  cancelarInventario,
  contarProduto,
  detalharInventario,
  type Inventario as Registro,
  type ItemInventario,
  listarInventarios,
  removerContagem,
} from '../services/inventario'
import { formatarDataHora } from '../utils/formatadores'
import { textoLocal } from '../utils/localizacao'
import { arredondarQuantidade, formatarQuantidade, lerQuantidade } from '../utils/quantidade'

const STATUS = { ABERTO: 'Aberto', APLICADO: 'Aplicado', CANCELADO: 'Cancelado' }

export function Inventario() {
  const { dados, falhou, recarregar } = useConsulta(listarInventarios)
  const [escolhido, setEscolhido] = useState<number>()
  const aberto = dados?.find((inventario) => inventario.status === 'ABERTO')
  const mostrado = escolhido ?? aberto?.id

  const colunas: Coluna<Registro>[] = [
    { titulo: 'Nº', numerica: true, celula: ({ id }) => id },
    { titulo: 'Aberto em', celula: ({ abertoEm }) => formatarDataHora(abertoEm) },
    { titulo: 'Por', celula: ({ abertoPor }) => abertoPor },
    { titulo: 'Categoria', celula: ({ categoria }) => categoria ?? 'Todas' },
    { titulo: 'Contados', numerica: true, celula: ({ itens }) => itens },
    { titulo: 'Situação', celula: ({ status }) => STATUS[status] },
    {
      titulo: 'Ações',
      celula: ({ id }) => (
        <Botao variante="secundario" aria-label={`Ver o inventário ${id}`} onClick={() => setEscolhido(id)}>
          Ver
        </Botao>
      ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      {dados === null ? (
        falhou ? (
          <Vazio
            titulo="Não foi possível carregar os inventários"
            acao={
              <Botao variante="secundario" onClick={recarregar}>
                Tentar novamente
              </Botao>
            }
          />
        ) : (
          <Carregando />
        )
      ) : (
      <>
          {!aberto && <Abertura aoAbrir={() => { setEscolhido(undefined); recarregar() }} />}
          {mostrado !== undefined && (
            <Contagem key={mostrado} id={mostrado} aoMudar={recarregar} />
          )}
          <Cartao titulo="Inventários">
            <Tabela
              legenda="Inventários"
              colunas={colunas}
              linhas={dados}
              chave={({ id }) => id}
              vazio={<Vazio icone={ClipboardList} titulo="Nenhum inventário ainda" />}
            />
          </Cartao>
      </>
      )}
    </div>
  )
}

function Abertura({ aoAbrir }: { aoAbrir: () => void }) {
  const { dados: categorias } = useConsulta(listarCategorias)
  const [categoria, setCategoria] = useState('')
  const [observacao, setObservacao] = useState('')
  const [abrindo, setAbrindo] = useState(false)

  async function abrir(evento: FormEvent) {
    evento.preventDefault()
    setAbrindo(true)
    try {
      await abrirInventario(categoria, observacao)
      aoAbrir()
    } catch {
      setAbrindo(false)
    }
  }

  return (
    <Cartao titulo="Novo inventário">
      <form onSubmit={abrir} className="flex flex-wrap items-end gap-4">
        <Selecao
          rotulo="Contar"
          textoVazio="Todas as categorias"
          opcoes={(categorias ?? []).map(({ nome }) => ({ valor: nome, texto: nome }))}
          value={categoria}
          onChange={(evento) => setCategoria(evento.target.value)}
        />
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Observação"
            maxLength={255}
            value={observacao}
            onChange={(evento) => setObservacao(evento.target.value)}
          />
        </div>
        <Botao type="submit" carregando={abrindo}>
          Começar a contagem
        </Botao>
      </form>
    </Cartao>
  )
}

function Contagem({ id, aoMudar }: { id: number; aoMudar: () => void }) {
  const consultar = useCallback(() => detalharInventario(id), [id])
  const { dados, ultimosDados, recarregar } = useConsulta(consultar)
  const [confirmando, setConfirmando] = useState<'aplicar' | 'cancelar'>()
  const [ocupado, setOcupado] = useState(false)
  const nomes = useNomesLocalizacao()
  const detalhe = dados ?? ultimosDados
  if (!detalhe) return null
  const { inventario, itens, naoContados } = detalhe
  const aberto = inventario.status === 'ABERTO'
  const comDiferenca = itens.filter((item) => item.contado !== item.sistema).length

  async function contar(produtoId: number, quantidade: number, somar: boolean) {
    try {
      await contarProduto(id, produtoId, quantidade, somar)
      recarregar()
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  async function encerrar() {
    setOcupado(true)
    try {
      if (confirmando === 'aplicar') {
        const ajustados = await aplicarInventario(id)
        toast.success(`Inventário aplicado. ${ajustados} ${ajustados === 1 ? 'estoque ajustado' : 'estoques ajustados'}.`)
      } else {
        await cancelarInventario(id)
        toast.success('Inventário cancelado. O estoque não mudou.')
      }
      recarregar()
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
      setConfirmando(undefined)
    }
  }

  const colunas: Coluna<ItemInventario>[] = [
    { titulo: 'Referência', celula: ({ codigo }) => codigo },
    { titulo: 'Produto', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
    { titulo: 'Localização', celula: ({ local }) => textoLocal(local, nomes) },
    { titulo: 'No sistema', numerica: true, celula: ({ sistema }) => formatarQuantidade(sistema) },
    {
      titulo: 'Contado',
      numerica: true,
      celula: (item) =>
        aberto ? (
          <CampoContado
            key={item.contado}
            item={item}
            aoMudar={(quantidade) => contar(item.produtoId, quantidade, false)}
          />
        ) : (
          formatarQuantidade(item.contado)
        ),
    },
    {
      titulo: 'Diferença',
      numerica: true,
      celula: ({ contado, sistema }) => (
        <span className={contado < sistema ? 'text-erro-texto' : ''}>
          {contado > sistema ? '+' : ''}
          {formatarQuantidade(arredondarQuantidade(contado - sistema))}
        </span>
      ),
    },
    ...(aberto
      ? [
          {
            titulo: 'Ações',
            celula: ({ produtoId, nome }: ItemInventario) => (
              <BotaoIcone
                icone={Trash2}
                dica="Tirar da contagem"
                alvo={nome}
                onClick={() =>
                  removerContagem(id, produtoId).then(
                    () => {
                      recarregar()
                      aoMudar()
                    },
                    () => {},
                  )
                }
              />
            ),
          },
        ]
      : []),
  ]

  return (
    <Cartao
      titulo={`Inventário nº ${inventario.id}: ${STATUS[inventario.status]}, ${inventario.categoria ?? 'todas as categorias'}`}
    >
      {aberto && (
        <div className="mb-4">
          <BuscaProduto
            rotulo="Contar produto"
            autoFocus
            aoEscolher={(produto) => void contar(produto.id, 1, true)}
          />
          <p className="mt-1 text-sm text-texto-suave">
            Cada leitura soma 1. Para digitar o total, mude o campo Contado.
          </p>
        </div>
      )}
      <Tabela
        legenda="Produtos contados"
        colunas={colunas}
        linhas={itens}
        chave={({ produtoId }) => produtoId}
        vazio={<Vazio titulo="Nada contado ainda" />}
      />
      {aberto && naoContados.length > 0 && (
        <details className="mt-4 text-sm">
          <summary className="cursor-pointer font-medium">
            {naoContados.length} {naoContados.length === 1 ? 'produto com estoque ainda não contado' : 'produtos com estoque ainda não contados'}
          </summary>
          <p className="mt-2 text-texto-suave">
            Eles ficam como estão. Para zerar um, digite 0 nele depois de contar.
          </p>
          <ul className="mt-2 flex flex-col gap-1">
            {naoContados.map((produto) => (
              <li key={produto.produtoId} className="flex flex-wrap items-center gap-2">
                <span>
                  {produto.codigo} · {produto.nome} ({formatarQuantidade(produto.sistema)})
                  {textoLocal(produto.local, nomes) && ` · ${textoLocal(produto.local, nomes)}`}
                </span>
                <Botao
                  variante="discreto"
                  aria-label={`Contar zero: ${produto.nome}`}
                  onClick={() => void contar(produto.produtoId, 0, false)}
                >
                  Contar 0
                </Botao>
              </li>
            ))}
          </ul>
        </details>
      )}
      {aberto && (
        <div className="mt-4 flex flex-wrap justify-end gap-2">
          <Botao variante="secundario" onClick={() => setConfirmando('cancelar')}>
            Cancelar inventário
          </Botao>
          <Botao disabled={itens.length === 0} onClick={() => setConfirmando('aplicar')}>
            Aplicar no estoque
          </Botao>
        </div>
      )}
      <Confirmacao
        aberto={confirmando !== undefined}
        titulo={confirmando === 'aplicar' ? 'Aplicar inventário' : 'Cancelar inventário'}
        mensagem={
          confirmando === 'aplicar'
            ? `${comDiferenca} ${comDiferenca === 1 ? 'produto tem' : 'produtos têm'} diferença e ${comDiferenca === 1 ? 'será ajustado' : 'serão ajustados'}. Os não contados não mudam.`
            : 'A contagem é descartada e o estoque não muda.'
        }
        textoConfirmar={confirmando === 'aplicar' ? 'Aplicar' : 'Cancelar inventário'}
        perigo={confirmando === 'cancelar'}
        carregando={ocupado}
        aoCancelar={() => setConfirmando(undefined)}
        aoConfirmar={() => void encerrar()}
      />
    </Cartao>
  )
}

/** Grava ao sair do campo ou no Enter. */
function CampoContado({
  item,
  aoMudar,
}: {
  item: ItemInventario
  aoMudar: (quantidade: number) => void
}) {
  const [texto, setTexto] = useState(formatarQuantidade(item.contado))

  function gravar() {
    const numero = lerQuantidade(texto)
    if (!(numero >= 0)) setTexto(formatarQuantidade(item.contado))
    else if (numero !== item.contado) aoMudar(numero)
  }

  return (
    <input
      type="text"
      inputMode="decimal"
      aria-label={`Contado: ${item.nome}`}
      className="w-24 rounded-md border border-borda-campo bg-superficie px-2 py-1 text-right"
      value={texto}
      onChange={(evento) => setTexto(evento.target.value)}
      onBlur={gravar}
      onKeyDown={(evento) => {
        if (evento.key === 'Enter') evento.currentTarget.blur()
      }}
    />
  )
}
