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
import { useLocal } from '../hooks/useLocal'
import { estoquePorLoja, listarTransferencias, transferirEstoque } from '../services/empresas'
import type { EstoqueNaLoja, Produto, Transferencia } from '../types'
import { formatarCodigo, formatarDataHora } from '../utils/formatadores'

const COLUNAS: Coluna<Transferencia>[] = [
  {
    titulo: 'Código',
    celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
  },
  { titulo: 'Data', celula: ({ data }) => formatarDataHora(data) },
  { titulo: 'De', celula: ({ origem }) => origem },
  { titulo: 'Para', celula: ({ destino }) => destino },
  {
    titulo: 'Produtos',
    celula: ({ itens, observacao }) => (
      <>
        <ul>
          {itens.map((item) => (
            <li key={item.produtoId}>
              <span className="tabular-nums font-medium">{item.quantidade}</span> {item.produto}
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
  const { lojas } = useLocal()
  const [aberto, setAberto] = useState(false)

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-4">
        <p className="max-w-prose text-sm text-texto-suave">
          {lojas.length > 1
            ? 'A mercadoria sai de uma loja e entra na outra na mesma hora. Para desfazer, transfira de volta.'
            : 'Só há uma loja. Cadastre outra em Lojas para transferir mercadoria entre elas.'}
        </p>
        <Botao onClick={() => setAberto(true)} disabled={lojas.length < 2}>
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
  naLoja: EstoqueNaLoja[]
  quantidade: string
}

function FormularioTransferencia({
  aoFechar,
  aoSalvar,
}: {
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const { lojas, lojaId } = useLocal()
  const [origem, setOrigem] = useState(String(lojaId))
  const [destino, setDestino] = useState(
    lojas.length === 2 ? String(lojas.find(({ id }) => id !== lojaId)?.id ?? '') : '',
  )
  const [observacao, setObservacao] = useState('')
  const [itens, setItens] = useState<Item[]>([])
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const opcoes = lojas.map(({ id, nome }) => ({ valor: String(id), texto: nome }))
  const disponivel = (item: Item) =>
    item.naLoja.find((loja) => String(loja.lojaId) === origem)?.quantidade ?? 0
  const erroDoItem = (item: Item) => {
    const quantidade = Number(item.quantidade)
    if (!Number.isInteger(quantidade) || quantidade <= 0) return 'Informe a quantidade.'
    return quantidade > disponivel(item) ? 'Mais do que há na origem.' : undefined
  }
  const erroDestino = !destino
    ? 'Escolha a loja.'
    : destino === origem
      ? 'Escolha uma loja diferente da origem.'
      : undefined

  async function adicionar(produto: Produto) {
    if (itens.some((item) => item.produto.id === produto.id)) {
      toast.info(`${produto.nome} já está na lista.`)
      return
    }
    try {
      const naLoja = await estoquePorLoja(produto.id)
      setItens((atuais) =>
        atuais.some((item) => item.produto.id === produto.id)
          ? atuais
          : [...atuais, { produto, naLoja, quantidade: '1' }],
      )
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (erroDestino || itens.length === 0 || itens.some(erroDoItem)) return
    setSalvando(true)
    try {
      await transferirEstoque({
        origemId: Number(origem),
        destinoId: Number(destino),
        observacao: observacao.trim(),
        itens: itens.map((item) => ({
          produtoId: item.produto.id,
          quantidade: Number(item.quantidade),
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
            rotulo="De"
            required
            opcoes={opcoes}
            value={origem}
            onChange={(evento) => setOrigem(evento.target.value)}
          />
          <Selecao
            rotulo="Para"
            required
            textoVazio="Escolha uma loja"
            opcoes={opcoes}
            value={destino}
            onChange={(evento) => setDestino(evento.target.value)}
            erro={tentou ? erroDestino : undefined}
          />
          <div className="sm:col-span-2">
            <Campo
              rotulo="Observação"
              maxLength={255}
              value={observacao}
              onChange={(evento) => setObservacao(evento.target.value)}
            />
          </div>
        </form>

        {/* Fora do formulário: o Enter da busca escolhe o produto, sem transferir. */}
        <BuscaProduto aoEscolher={(produto) => void adicionar(produto)} />
        {itens.length === 0 ? (
          <p className={tentou ? 'text-sm text-erro-texto' : 'text-sm text-texto-suave'}>
            Adicione ao menos um produto.
          </p>
        ) : (
          <ul className="flex flex-col gap-3">
            {itens.map((item) => (
              <li key={item.produto.id} className="flex flex-wrap items-start gap-3">
                <div className="min-w-40 flex-1">
                  <p className="font-medium">{item.produto.nome}</p>
                  <p className="text-sm text-texto-suave">
                    {disponivel(item)} na loja de origem
                  </p>
                </div>
                <div className="w-32">
                  <Campo
                    rotulo="Quantidade"
                    type="number"
                    min={1}
                    step={1}
                    inputMode="numeric"
                    value={item.quantidade}
                    onChange={(evento) =>
                      setItens((atuais) =>
                        atuais.map((outro) =>
                          outro.produto.id === item.produto.id
                            ? { ...outro, quantidade: evento.target.value }
                            : outro,
                        ),
                      )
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
              </li>
            ))}
          </ul>
        )}
      </div>
    </Modal>
  )
}
