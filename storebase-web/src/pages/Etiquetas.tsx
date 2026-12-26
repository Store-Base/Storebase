import { Download, Printer, Tags, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { CamposDoModelo } from '../components/etiquetas/CamposDoModelo'
import { PreviaEtiqueta } from '../components/etiquetas/PreviaEtiqueta'
import { BuscaProduto } from '../components/produtos/BuscaProduto'
import {
  Botao,
  BotaoIcone,
  Campo,
  Carregando,
  Cartao,
  type Coluna,
  Confirmacao,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useNomesLocalizacao } from '../hooks/useNomesLocalizacao'
import { buscarEmitente } from '../services/emitente'
import { listarEntradas } from '../services/entradas'
import {
  atualizarModeloEtiqueta,
  cadastrarModeloEtiqueta,
  excluirModeloEtiqueta,
  listarModelosEtiqueta,
} from '../services/etiquetas'
import { buscarProduto } from '../services/produtos'
import type { ModeloEtiqueta, Produto } from '../types'
import { desenharEtiqueta, errosDoModelo, medirTexto, posicionar } from '../utils/etiqueta'
import { formatarCodigo, formatarMoeda } from '../utils/formatadores'

interface Item {
  produto: Produto
  quantidade: number
}

const MAXIMO = 500

function limitar(quantidade: number) {
  return Math.min(Math.max(Math.trunc(quantidade) || 0, 0), MAXIMO)
}

/** Produtos que chegam escolhidos: de um produto da lista ou de uma entrada por nota. */
async function itensDoEndereco(produto: string | null, entrada: string | null): Promise<Item[]> {
  if (produto) return [{ produto: await buscarProduto(Number(produto)), quantidade: 1 }]
  if (!entrada) return []
  const achada = (await listarEntradas()).find(({ id }) => String(id) === entrada)
  const unidades = new Map<number, number>()
  for (const { produtoId, quantidade } of achada?.itens ?? []) {
    unidades.set(produtoId, (unidades.get(produtoId) ?? 0) + quantidade)
  }
  return Promise.all(
    [...unidades].map(async ([id, quantidade]) => ({
      produto: await buscarProduto(id),
      quantidade: limitar(Math.ceil(quantidade)),
    })),
  )
}

export default function Etiquetas() {
  const modelos = useConsulta(listarModelosEtiqueta)
  const emitente = useConsulta(buscarEmitente)
  const nomesLocal = useNomesLocalizacao()
  const [parametros] = useSearchParams()
  const produtoInicial = parametros.get('produto')
  const entradaInicial = parametros.get('entrada')

  const [itens, setItens] = useState<Item[]>([])
  const [escolhido, setEscolhido] = useState<number>()
  /** O modelo com as mudanças ainda não salvas. */
  const [rascunho, setRascunho] = useState<ModeloEtiqueta>()
  const [comecarNa, setComecarNa] = useState(1)
  const [ocupado, setOcupado] = useState(false)
  const [excluindo, setExcluindo] = useState(false)

  useEffect(() => {
    let vale = true
    itensDoEndereco(produtoInicial, entradaInicial)
      .then((iniciais) => {
        if (vale && iniciais.length > 0) setItens(iniciais)
      })
      // O http.ts já mostrou o aviso.
      .catch(() => {})
    return () => {
      vale = false
    }
  }, [produtoInicial, entradaInicial])

  const lista = modelos.dados ?? []
  const salvo = lista.find(({ id }) => id === escolhido) ?? lista[0]
  const modelo = rascunho ?? salvo

  if (!modelo) {
    if (modelos.carregando) return <Carregando />
    return (
      <Vazio
        icone={Tags}
        titulo="Não foi possível carregar os modelos de etiqueta"
        acao={
          <Botao variante="secundario" onClick={modelos.recarregar}>
            Tentar novamente
          </Botao>
        }
      />
    )
  }

  const loja = emitente.dados?.razaoSocial ?? ''
  const erros = errosDoModelo(modelo)
  const porEtiqueta = itens.flatMap(({ produto, quantidade }) =>
    Array.from({ length: quantidade }, () => produto),
  )
  const amostra = itens[0]?.produto
  const desenhos =
    erros.length === 0
      ? itens.map(({ produto }) => desenharEtiqueta(modelo, produto, loja, medirTexto, nomesLocal))
      : []
  const avisos = [...new Set(desenhos.flatMap((desenho) => desenho.avisos))]
  const paginas = erros.length
    ? 0
    : (posicionar(modelo, porEtiqueta.length, comecarNa).at(-1)?.pagina ?? -1) + 1
  const pronto = erros.length === 0 && porEtiqueta.length > 0

  function acrescentar(produto: Produto) {
    setItens((atuais) =>
      atuais.some((item) => item.produto.id === produto.id)
        ? atuais.map((item) =>
            item.produto.id === produto.id
              ? { ...item, quantidade: limitar(item.quantidade + 1) }
              : item,
          )
        : [...atuais, { produto, quantidade: 1 }],
    )
  }

  function mudarQuantidade(id: number, quantidade: number) {
    setItens((atuais) =>
      atuais.map((item) =>
        item.produto.id === id ? { ...item, quantidade: limitar(quantidade) } : item,
      ),
    )
  }

  async function gerar(imprimir: boolean) {
    if (!modelo) return
    // Aberta no clique, antes de esperar o PDF, para o navegador não bloquear.
    const janela = imprimir ? window.open('') : null
    setOcupado(true)
    try {
      const { gerarEtiquetas } = await import('../utils/pdf/etiquetas')
      const doc = gerarEtiquetas(modelo, porEtiqueta, loja, comecarNa, nomesLocal)
      if (janela) {
        doc.autoPrint()
        janela.location.href = String(doc.output('bloburl'))
        return
      }
      doc.save('etiquetas.pdf')
      if (imprimir) toast.info('O navegador bloqueou a janela de impressão. O PDF foi baixado.')
    } catch {
      janela?.close()
      toast.error('Não foi possível gerar as etiquetas.')
    } finally {
      setOcupado(false)
    }
  }

  async function salvar(comoNovo: boolean) {
    if (!modelo) return
    const { id, ...dados } = modelo
    // Como novo, com o mesmo nome do original, ficariam dois iguais na lista.
    if (comoNovo && lista.some((outro) => outro.nome === dados.nome.trim())) {
      dados.nome = `${dados.nome.trim().slice(0, 52)} (cópia)`
    }
    setOcupado(true)
    try {
      if (comoNovo) setEscolhido(await cadastrarModeloEtiqueta(dados))
      else await atualizarModeloEtiqueta(id, dados)
      toast.success('Modelo salvo.')
      setRascunho(undefined)
      modelos.recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  async function excluir() {
    if (!salvo) return
    setOcupado(true)
    try {
      await excluirModeloEtiqueta(salvo.id)
      toast.success('Modelo excluído.')
      setExcluindo(false)
      setRascunho(undefined)
      setEscolhido(undefined)
      modelos.recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  const colunas: Coluna<Item>[] = [
    {
      titulo: 'Produto',
      celula: ({ produto }) => (
        <>
          <span className="font-medium">{produto.nome}</span>
          <span className="block text-xs text-texto-suave">
            {formatarCodigo(produto.id)} · {produto.codigoBarras || produto.codigo}
          </span>
        </>
      ),
    },
    {
      titulo: 'Preço',
      numerica: true,
      celula: ({ produto }) => formatarMoeda(produto.precoVigente),
    },
    {
      titulo: 'Etiquetas',
      celula: ({ produto, quantidade }) => (
        <div className="flex items-center gap-2">
          <input
            type="number"
            min={0}
            max={MAXIMO}
            aria-label={`Etiquetas de ${produto.nome}`}
            className="w-20 rounded-md border border-borda bg-superficie px-2 py-1 text-sm tabular-nums"
            value={quantidade || ''}
            onChange={(evento) => mudarQuantidade(produto.id, evento.target.valueAsNumber)}
          />
          {produto.quantidadeEstoque > 0 && (
            <Botao
              variante="discreto"
              onClick={() => mudarQuantidade(produto.id, Math.ceil(produto.quantidadeEstoque))}
            >
              Usar o estoque ({produto.quantidadeEstoque})
            </Botao>
          )}
        </div>
      ),
    },
    {
      titulo: 'Ações',
      celula: ({ produto }) => (
        <BotaoIcone
          icone={Trash2}
          dica="Tirar"
          alvo={produto.nome}
          onClick={() =>
            setItens((atuais) => atuais.filter((item) => item.produto.id !== produto.id))
          }
        />
      ),
    },
  ]

  return (
    <div className="space-y-4">
      <Cartao titulo="Produtos">
        <div className="mb-4">
          <BuscaProduto aoEscolher={acrescentar} />
        </div>
        <Tabela
          legenda="Produtos que vão ganhar etiqueta"
          colunas={colunas}
          linhas={itens}
          chave={({ produto }) => produto.id}
          vazio={<Vazio icone={Tags} titulo="Escolha os produtos que vão ganhar etiqueta" />}
        />
      </Cartao>

      <div className="grid gap-4 xl:grid-cols-[minmax(0,1fr)_24rem]">
        <Cartao titulo="Modelo da etiqueta">
          <div className="mb-4 sm:max-w-sm">
            <Selecao
              rotulo="Usar o modelo"
              opcoes={lista.map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
              value={String(salvo?.id ?? '')}
              onChange={(evento) => {
                setEscolhido(Number(evento.target.value))
                setRascunho(undefined)
              }}
            />
          </div>
          <CamposDoModelo
            modelo={modelo}
            aoMudar={(mudanca) => setRascunho({ ...modelo, ...mudanca })}
          />
          <div className="mt-4 flex flex-wrap gap-2">
            <Botao
              disabled={!rascunho || erros.length > 0 || ocupado}
              onClick={() => void salvar(false)}
            >
              Salvar modelo
            </Botao>
            <Botao
              variante="secundario"
              disabled={erros.length > 0 || ocupado}
              onClick={() => void salvar(true)}
            >
              Salvar como novo
            </Botao>
            {rascunho && (
              <Botao variante="discreto" onClick={() => setRascunho(undefined)}>
                Desfazer
              </Botao>
            )}
            {lista.length > 1 && (
              <Botao variante="discreto" disabled={ocupado} onClick={() => setExcluindo(true)}>
                Excluir modelo
              </Botao>
            )}
          </div>
        </Cartao>

        <Cartao titulo="Prévia" className="self-start">
          {erros.length > 0 ? (
            <ul role="alert" className="list-disc pl-5 text-sm text-erro-texto">
              {erros.map((erro) => (
                <li key={erro}>{erro}</li>
              ))}
            </ul>
          ) : amostra && desenhos[0] ? (
            <PreviaEtiqueta desenho={desenhos[0]} largura={modelo.largura} altura={modelo.altura} />
          ) : (
            <p className="text-sm text-texto-suave">
              Escolha um produto para ver como a etiqueta sai.
            </p>
          )}
          {avisos.length > 0 && (
            <ul role="status" className="mt-3 list-disc pl-5 text-sm text-aviso-texto">
              {avisos.map((aviso) => (
                <li key={aviso}>{aviso}</li>
              ))}
            </ul>
          )}
          {modelo.folha === 'A4' && (
            <div className="mt-4">
              <Campo
                rotulo="Começar na etiqueta"
                dica="Para aproveitar uma folha já usada. Conta da esquerda para a direita."
                type="number"
                min={1}
                value={comecarNa || ''}
                onChange={(evento) => setComecarNa(limitar(evento.target.valueAsNumber))}
              />
            </div>
          )}
          <p role="status" className="mt-4 text-sm">
            {porEtiqueta.length} {porEtiqueta.length === 1 ? 'etiqueta' : 'etiquetas'}
            {pronto && ` em ${paginas} ${paginas === 1 ? 'página' : 'páginas'}`}
          </p>
          <div className="mt-2 flex flex-wrap gap-2">
            <Botao variante="secundario" disabled={!pronto || ocupado} onClick={() => void gerar(true)}>
              <Printer aria-hidden className="size-4" /> Imprimir
            </Botao>
            <Botao disabled={!pronto || ocupado} onClick={() => void gerar(false)}>
              <Download aria-hidden className="size-4" /> Baixar PDF
            </Botao>
          </div>
          <p className="mt-3 text-xs text-texto-suave">
            Na hora de imprimir, use a escala de 100% (tamanho real), sem ajustar à página.
          </p>
        </Cartao>
      </div>

      <Confirmacao
        aberto={excluindo}
        titulo="Excluir modelo"
        mensagem={`O modelo "${salvo?.nome}" deixa de existir para todos. Os outros continuam.`}
        textoConfirmar="Excluir"
        perigo
        carregando={ocupado}
        aoCancelar={() => setExcluindo(false)}
        aoConfirmar={() => void excluir()}
      />
    </div>
  )
}
