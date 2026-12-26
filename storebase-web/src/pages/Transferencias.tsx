import { ArrowRightLeft, Plus, Trash2 } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { BuscaProduto } from '../components/produtos/BuscaProduto'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Modal,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import {
  corresponder,
  listarDestinos,
  listarTransferencias,
  procurarNoDestino,
  transferirEstoque,
} from '../services/empresas'
import type { Correspondencia, Empresa, Produto, ProdutoDoDestino, Transferencia } from '../types'
import { formatarCodigo, formatarDataHora } from '../utils/formatadores'
import { formatarQuantidade, lerQuantidade } from '../utils/quantidade'

const COLUNAS: Coluna<Transferencia>[] = [
  {
    titulo: 'Código',
    celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
  },
  { titulo: 'Data', celula: ({ data }) => formatarDataHora(data) },
  {
    titulo: 'Movimento',
    celula: ({ enviada, outraEmpresa }) =>
      enviada ? `Enviado para ${outraEmpresa}` : `Recebido de ${outraEmpresa}`,
  },
  {
    titulo: 'Produtos',
    celula: ({ itens, observacao }) => (
      <>
        <ul>
          {itens.map((item) => (
            <li key={item.produtoId}>
              <span className="tabular-nums font-medium">{formatarQuantidade(item.quantidade)}</span> {item.produto}
            </li>
          ))}
        </ul>
        {observacao && <span className="text-texto-suave">{observacao}</span>}
      </>
    ),
  },
  { titulo: 'Funcionário', celula: ({ funcionario }) => funcionario },
]

export function Transferencias() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarTransferencias)
  const destinos = useConsulta(listarDestinos)
  const semDestino = destinos.dados?.length === 0
  const [aberto, setAberto] = useState(false)

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-4">
        <p className="max-w-prose text-sm text-texto-suave">
          {semDestino
            ? 'Para transferir é preciso ter acesso a mais de uma empresa.'
            : 'A mercadoria sai desta empresa e entra na outra na mesma hora. É só controle de estoque: não emite nota fiscal. Para desfazer, entre na outra empresa e transfira de volta.'}
        </p>
        <Botao onClick={() => setAberto(true)} disabled={!destinos.dados?.length}>
          <Plus aria-hidden className="size-4" /> Nova transferência
        </Botao>
      </div>
      <TabelaPaginada
        legenda="Transferências"
        colunas={COLUNAS}
        linhas={dados ?? []}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar as transferências"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={ArrowRightLeft} titulo="Nenhuma transferência feita" />
          )
        }
      />

      {aberto && (
        <FormularioTransferencia
          destinos={destinos.dados ?? []}
          aoFechar={() => setAberto(false)}
          aoSalvar={() => {
            setAberto(false)
            recarregar()
          }}
        />
      )}
    </Cartao>
  )
}

interface Item {
  produto: Produto
  correspondencia: Correspondencia
  quantidade: string
  /** O produto da outra empresa, "copia" para cadastrar lá, ou nada ainda. */
  destino: ProdutoDoDestino | 'copia' | null
}

function FormularioTransferencia({
  destinos,
  aoFechar,
  aoSalvar,
}: {
  destinos: Empresa[]
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [destinoId, setDestinoId] = useState(destinos.length === 1 ? String(destinos[0].id) : '')
  const [observacao, setObservacao] = useState('')
  const [itens, setItens] = useState<Item[]>([])
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const nomeDestino = destinos.find(({ id }) => String(id) === destinoId)?.nome
  const erroDoItem = (item: Item) => {
    const quantidade = lerQuantidade(item.quantidade)
    if (!(quantidade > 0)) return 'Informe a quantidade.'
    return quantidade > item.correspondencia.disponivel ? 'Mais do que há aqui.' : undefined
  }
  const mudar = (produtoId: number, mudanca: Partial<Item>) =>
    setItens((atuais) =>
      atuais.map((item) => (item.produto.id === produtoId ? { ...item, ...mudanca } : item)),
    )

  async function adicionar(produto: Produto) {
    if (!destinoId) {
      setTentou(true)
      toast.info('Escolha antes a empresa de destino.')
      return
    }
    if (itens.some((item) => item.produto.id === produto.id)) {
      toast.info(`${produto.nome} já está na lista.`)
      return
    }
    try {
      const correspondencia = await corresponder(Number(destinoId), produto.id)
      setItens((atuais) =>
        atuais.some((item) => item.produto.id === produto.id)
          ? atuais
          : [
              ...atuais,
              { produto, correspondencia, quantidade: '1', destino: correspondencia.destino },
            ],
      )
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!destinoId || itens.length === 0 || itens.some(erroDoItem)) return
    if (itens.some((item) => !item.destino)) return
    setSalvando(true)
    try {
      await transferirEstoque({
        destinoId: Number(destinoId),
        observacao: observacao.trim(),
        itens: itens.map((item) => ({
          produtoId: item.produto.id,
          quantidade: lerQuantidade(item.quantidade),
          ...(item.destino === 'copia'
            ? { cadastrar: true }
            : { destinoProdutoId: item.destino!.id }),
        })),
      })
      toast.success('Transferência feita.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo="Nova transferência"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Transferir
          </Botao>
        </>
      }
    >
      <div className="flex flex-col gap-4">
        <form id={idForm} onSubmit={enviar} noValidate className="grid gap-4 sm:grid-cols-2">
          <Selecao
            rotulo="Empresa de destino"
            required
            textoVazio="Escolha uma empresa"
            opcoes={destinos.map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
            value={destinoId}
            onChange={(evento) => {
              // Os produtos correspondentes são os daquela empresa.
              setDestinoId(evento.target.value)
              setItens([])
            }}
            erro={tentou && !destinoId ? 'Escolha a empresa.' : undefined}
          />
          <Campo
            rotulo="Observação"
            maxLength={255}
            value={observacao}
            onChange={(evento) => setObservacao(evento.target.value)}
          />
        </form>

        {/* Fora do formulário: o Enter da busca escolhe o produto, sem transferir. */}
        <BuscaProduto aoEscolher={(produto) => void adicionar(produto)} />
        {itens.length === 0 ? (
          <p className={tentou ? 'text-sm text-erro-texto' : 'text-sm text-texto-suave'}>
            Adicione ao menos um produto.
          </p>
        ) : (
          <ul className="flex flex-col gap-4">
            {itens.map((item) => (
              <li key={item.produto.id} className="flex flex-col gap-2">
                <div className="flex flex-wrap items-start gap-3">
                  <div className="min-w-40 flex-1">
                    <p className="font-medium">{item.produto.nome}</p>
                    <p className="text-sm text-texto-suave">
                      {formatarQuantidade(item.correspondencia.disponivel)} disponíveis aqui
                    </p>
                  </div>
                  <div className="w-32">
                    <Campo
                      rotulo="Quantidade"
                      type="text"
                      inputMode="decimal"
                      value={item.quantidade}
                      onChange={(evento) =>
                        mudar(item.produto.id, { quantidade: evento.target.value })
                      }
                      erro={tentou ? erroDoItem(item) : undefined}
                    />
                  </div>
                  <BotaoIcone
                    icone={Trash2}
                    dica="Tirar"
                    alvo={item.produto.nome}
                    onClick={() =>
                      setItens((atuais) =>
                        atuais.filter((outro) => outro.produto.id !== item.produto.id),
                      )
                    }
                  />
                </div>
                <NoDestino
                  destinoId={Number(destinoId)}
                  empresa={nomeDestino ?? ''}
                  produto={item.produto.nome}
                  escolhido={item.destino}
                  aoEscolher={(destino) => mudar(item.produto.id, { destino })}
                  erro={tentou && !item.destino}
                />
              </li>
            ))}
          </ul>
        )}
      </div>
    </Modal>
  )
}

/** Qual produto da outra empresa recebe a mercadoria. */
function NoDestino({
  destinoId,
  empresa,
  produto,
  escolhido,
  aoEscolher,
  erro,
}: {
  destinoId: number
  empresa: string
  produto: string
  escolhido: Item['destino']
  aoEscolher: (destino: Item['destino']) => void
  erro: boolean
}) {
  const [busca, setBusca] = useState('')
  const [achados, setAchados] = useState<ProdutoDoDestino[]>()

  async function procurar(evento: FormEvent) {
    evento.preventDefault()
    if (!busca.trim()) return
    try {
      setAchados(await procurarNoDestino(destinoId, busca.trim()))
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  if (escolhido) {
    return (
      <p className="flex flex-wrap items-center gap-3 text-sm">
        {escolhido === 'copia'
          ? `Será cadastrada uma cópia em ${empresa}.`
          : `Em ${empresa}: ${escolhido.nome} (${escolhido.codigo}).`}
        <Botao variante="secundario" onClick={() => aoEscolher(null)}>
          Trocar
        </Botao>
      </p>
    )
  }
  return (
    <div className="flex flex-col gap-2 rounded-lg bg-rebaixado p-3">
      <p className={erro ? 'text-sm text-erro-texto' : 'text-sm'}>
        Escolha o produto de {empresa} que corresponde a {produto}, ou cadastre uma cópia lá.
      </p>
      <form onSubmit={procurar} className="flex flex-wrap items-end gap-2">
        <div className="min-w-48 flex-1">
          <Campo
            rotulo={`Procurar em ${empresa}`}
            type="search"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        <Botao type="submit" variante="secundario">
          Procurar
        </Botao>
        <Botao variante="secundario" onClick={() => aoEscolher('copia')}>
          Cadastrar cópia
        </Botao>
      </form>
      {achados?.length === 0 && <p className="text-sm text-texto-suave">Nada encontrado.</p>}
      {!!achados?.length && (
        <ul className="flex flex-col items-start gap-1">
          {achados.map((achado) => (
            <li key={achado.id}>
              <Botao variante="secundario" onClick={() => aoEscolher(achado)}>
                {achado.nome} ({achado.codigo})
              </Botao>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
