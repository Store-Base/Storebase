import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import {
  Botao,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Paginacao,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import {
  aplicarReajuste,
  type LinhaReajuste,
  listarOpcoesReajuste,
  type PedidoReajuste,
  simularReajuste,
} from '../services/reajuste'
import { formatarMoeda } from '../utils/formatadores'
import { paginar } from '../utils/pagina'

const INICIAL = {
  categoria: '',
  marca: '',
  fornecedor: '',
  modelo: '',
  campo: 'VENDA',
  tipo: 'PERCENTUAL',
  valor: '',
  arredondamento: 'NENHUM',
}

export function ReajustePrecos() {
  const { dados: opcoes } = useConsulta(listarOpcoesReajuste)
  const [valores, setValores] = useState(INICIAL)
  /** A prévia e o pedido que a gerou: mudar o formulário descarta os dois. */
  const [previa, setPrevia] = useState<{ pedido: PedidoReajuste; linhas: LinhaReajuste[] }>()
  const [confirmando, setConfirmando] = useState(false)
  const [ocupado, setOcupado] = useState(false)
  const [paginaPedida, setPaginaPedida] = useState(0)

  function mudar(campo: keyof typeof INICIAL, valor: string) {
    setValores({ ...valores, [campo]: valor })
    setPrevia(undefined)
  }

  async function simular(evento: FormEvent) {
    evento.preventDefault()
    const valor = Number(valores.valor)
    if (!valores.valor || !Number.isFinite(valor) || valor === 0) {
      toast.warning('Informe de quanto é o reajuste. Use um número negativo para baixar.')
      return
    }
    const pedido = {
      filtro: {
        categoria: valores.categoria || null,
        marca: valores.marca || null,
        fornecedorId: valores.fornecedor ? Number(valores.fornecedor) : null,
        modeloId: valores.modelo ? Number(valores.modelo) : null,
      },
      campo: valores.campo,
      tipo: valores.tipo,
      valor,
      arredondamento: valores.arredondamento,
    } as PedidoReajuste
    setOcupado(true)
    try {
      setPrevia({ pedido, linhas: await simularReajuste(pedido) })
      setPaginaPedida(0)
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  const mudam =
    previa?.linhas.filter((linha) => !linha.problema && linha.atual !== linha.novo) ?? []
  const fora = previa?.linhas.filter((linha) => linha.problema).length ?? 0

  async function aplicar() {
    if (!previa) return
    setOcupado(true)
    try {
      const itens = mudam.map(({ id, atual }) => ({ id, atual }))
      const alterados = await aplicarReajuste(previa.pedido, itens)
      toast.success(`${alterados} ${alterados === 1 ? 'preço alterado' : 'preços alterados'}.`)
      setPrevia(undefined)
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
      setConfirmando(false)
    }
  }

  const colunas: Coluna<LinhaReajuste>[] = [
    { titulo: 'Referência', celula: ({ codigo }) => codigo },
    { titulo: 'Produto', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
    { titulo: 'Atual', numerica: true, celula: ({ atual }) => formatarMoeda(atual) },
    { titulo: 'Novo', numerica: true, celula: ({ novo }) => formatarMoeda(novo) },
    {
      titulo: 'Observação',
      celula: ({ problema }) => problema && <span className="text-erro-texto">{problema}</span>,
    },
  ]
  const { linhas, pagina, totalPaginas } = paginar(previa?.linhas ?? [], paginaPedida)
  const lista = (textos: string[] = []) => textos.map((texto) => ({ valor: texto, texto }))
  const itensDe = (itens: { id: number; nome: string }[] = []) =>
    itens.map(({ id, nome }) => ({ valor: String(id), texto: nome }))

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Reajuste de preços em massa">
        <form onSubmit={simular} className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Selecao
            rotulo="Categoria"
            textoVazio="Todas"
            opcoes={lista(opcoes?.categorias)}
            value={valores.categoria}
            onChange={(e) => mudar('categoria', e.target.value)}
          />
          <Selecao
            rotulo="Marca"
            textoVazio="Todas"
            opcoes={lista(opcoes?.marcas)}
            value={valores.marca}
            onChange={(e) => mudar('marca', e.target.value)}
          />
          <Selecao
            rotulo="Fornecedor"
            textoVazio="Todos"
            dica="Produtos já comprados dele."
            opcoes={itensDe(opcoes?.fornecedores)}
            value={valores.fornecedor}
            onChange={(e) => mudar('fornecedor', e.target.value)}
          />
          <Selecao
            rotulo="Modelo com variações"
            textoVazio="Todos"
            opcoes={itensDe(opcoes?.modelos)}
            value={valores.modelo}
            onChange={(e) => mudar('modelo', e.target.value)}
          />
          <Selecao
            rotulo="Reajustar"
            opcoes={[
              { valor: 'VENDA', texto: 'Preço de venda' },
              { valor: 'CUSTO', texto: 'Preço de custo' },
            ]}
            value={valores.campo}
            onChange={(e) => mudar('campo', e.target.value)}
          />
          <Selecao
            rotulo="Como"
            opcoes={[
              { valor: 'PERCENTUAL', texto: 'Percentual (%)' },
              { valor: 'VALOR', texto: 'Valor (R$)' },
            ]}
            value={valores.tipo}
            onChange={(e) => mudar('tipo', e.target.value)}
          />
          <Campo
            rotulo="Quanto"
            type="number"
            step={0.01}
            dica="Negativo baixa o preço."
            value={valores.valor}
            onChange={(e) => mudar('valor', e.target.value)}
          />
          <Selecao
            rotulo="Arredondar"
            opcoes={[
              { valor: 'NENHUM', texto: 'Não arredondar' },
              { valor: 'NOVENTA', texto: 'Terminar em ,90' },
              { valor: 'NOVENTA_E_NOVE', texto: 'Terminar em ,99' },
              { valor: 'INTEIRO', texto: 'Para o real mais próximo' },
            ]}
            value={valores.arredondamento}
            onChange={(e) => mudar('arredondamento', e.target.value)}
          />
          <div className="sm:col-span-2 lg:col-span-4">
            <Botao type="submit" carregando={ocupado && !confirmando}>
              Ver prévia
            </Botao>
          </div>
        </form>
      </Cartao>

      {previa && (
        <Cartao titulo="Prévia, nada foi gravado ainda">
          <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
            <p role="status" className="text-sm">
              Mudam: <strong>{mudam.length}</strong> · ficam de fora: <strong>{fora}</strong>
            </p>
            <Botao disabled={mudam.length === 0} onClick={() => setConfirmando(true)}>
              Aplicar reajuste
            </Botao>
          </div>
          <Tabela
            legenda="Prévia do reajuste"
            colunas={colunas}
            linhas={linhas}
            chave={({ id }) => id}
            vazio={<Vazio titulo="Nenhum produto ativo com esses filtros" />}
          />
          {previa.linhas.length > 0 && (
            <Paginacao
              pagina={pagina}
              totalPaginas={totalPaginas}
              totalItens={previa.linhas.length}
              aoMudar={setPaginaPedida}
            />
          )}
        </Cartao>
      )}

      <Confirmacao
        aberto={confirmando}
        titulo="Aplicar reajuste"
        mensagem={`O preço de ${mudam.length} ${mudam.length === 1 ? 'produto muda' : 'produtos muda'} agora, e fica no histórico de preços de cada um.`}
        textoConfirmar="Aplicar"
        carregando={ocupado}
        aoCancelar={() => setConfirmando(false)}
        aoConfirmar={() => void aplicar()}
      />
    </div>
  )
}
