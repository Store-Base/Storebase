import { FileUp, Landmark, Scale, Undo2, WandSparkles } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { SeloBandeira } from '../components/bancos/Selo'
import { SelecaoTipo } from '../components/plano/SelecaoTipo'
import {
  Botao,
  BotaoIcone,
  CaixaMarcar,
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
  conciliarAutomaticos,
  conciliarItem,
  desfazerItem,
  ignorarItem,
  importarOfx,
  lancarItem,
  buscarConciliacao,
  listarContas,
} from '../services/bancos'
import { buscarOpcoesCartao } from '../services/cartoes'
import type { Candidato, Conciliacao as Dados, Importado, ItemExtrato } from '../types/banco'
import { formatarData, formatarMoeda } from '../utils/formatadores'

export function Conciliacao() {
  const { dados: contas, carregando } = useConsulta(listarContas)
  const [escolha, setEscolha] = useState('')
  const contaId = Number(escolha) || contas?.find((c) => c.ativo)?.id

  if (!contaId) {
    return (
      <Cartao>
        {!carregando && (
          <Vazio
            icone={Landmark}
            titulo="Nenhuma conta bancária"
            descricao="Cadastre a conta em Contas bancárias antes de importar o extrato."
          />
        )}
      </Cartao>
    )
  }
  return (
    <Conferencia
      key={contaId}
      contaId={contaId}
      seletor={
        <Selecao
          rotulo="Conta"
          opcoes={(contas ?? []).filter((c) => c.ativo).map((c) => ({ valor: String(c.id), texto: c.apelido }))}
          value={String(contaId)}
          onChange={(e) => setEscolha(e.target.value)}
        />
      }
    />
  )
}

function Conferencia({ contaId, seletor }: { contaId: number; seletor: React.ReactNode }) {
  const consultar = useCallback(() => buscarConciliacao(contaId), [contaId])
  const { dados, carregando, recarregar } = useConsulta(consultar)
  const { dados: cartoes } = useConsulta(buscarOpcoesCartao)
  const [importado, setImportado] = useState<Importado>()
  const [aberto, setAberto] = useState<Dados['pendentes'][number]>()
  const [ocupado, setOcupado] = useState(false)
  const idArquivo = useId()

  async function fazer(acao: () => Promise<unknown>) {
    setOcupado(true)
    try {
      await acao()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
      recarregar()
    }
  }

  const imagem = (bandeira: string | null) => cartoes?.imagens.find((i) => i.bandeira === bandeira)?.imagem

  const feitos: Coluna<ItemExtrato>[] = [
    { titulo: 'Data', celula: ({ data }) => formatarData(data) },
    { titulo: 'Histórico', celula: ({ historico }) => historico },
    { titulo: 'Situação', celula: ({ ignorado }) => (ignorado ? 'Ignorado' : 'Conciliado') },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    {
      titulo: 'Ações',
      celula: (item) => (
        <BotaoIcone
          icone={Undo2}
          dica="Desfazer"
          alvo={item.historico}
          onClick={() => void fazer(() => desfazerItem(item.id))}
        />
      ),
    },
  ]
  const semExtrato: Coluna<Candidato>[] = [
    { titulo: 'Data', celula: ({ data }) => formatarData(data) },
    { titulo: 'Descrição', celula: ({ descricao }) => descricao },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end justify-between gap-4">
          {seletor}
          <div className="flex flex-col gap-1">
            <label htmlFor={idArquivo} className="text-sm font-medium">
              <FileUp aria-hidden className="mr-1 inline size-4" />
              Importar extrato OFX
            </label>
            <input
              id={idArquivo}
              type="file"
              accept=".ofx,application/x-ofx"
              className="max-w-full text-sm"
              disabled={ocupado}
              onChange={(evento) => {
                const arquivo = evento.target.files?.[0]
                evento.target.value = ''
                if (arquivo) void fazer(async () => setImportado(await importarOfx(contaId, arquivo)))
              }}
            />
          </div>
          {dados && (
            <p className="text-sm">
              Saldo no sistema: <strong className="tabular-nums">{formatarMoeda(dados.saldoNoSistema)}</strong>
            </p>
          )}
        </div>
        {importado && (
          <div role="status" className="mt-4 rounded-md bg-info-fundo px-3 py-2 text-sm text-info-texto">
            <p>
              {importado.novos} lançamento(s) novo(s), {importado.repetidos} já importado(s).
              {importado.saldoNoBanco !== null &&
                ` Saldo informado pelo banco${
                  importado.dataSaldo ? ` em ${formatarData(importado.dataSaldo)}` : ''
                }: ${formatarMoeda(importado.saldoNoBanco)}.`}
            </p>
            {importado.aviso && <p className="font-medium">{importado.aviso}</p>}
          </div>
        )}
      </Cartao>

      <Cartao
        titulo={`Do extrato, para conferir (${dados?.pendentes.length ?? 0})`}
        acoes={
          <Botao
            variante="secundario"
            disabled={ocupado || !dados?.pendentes.length}
            onClick={() =>
              void fazer(async () => {
                const total = await conciliarAutomaticos(contaId)
                toast.success(
                  total ? `${total} item(ns) conciliado(s).` : 'Nada com um único par. Confira um a um.',
                )
              })
            }
          >
            <WandSparkles aria-hidden className="size-4" /> Conciliar os óbvios
          </Botao>
        }
      >
        {!dados?.pendentes.length ? (
          !carregando && <Vazio icone={Scale} titulo="Nada pendente" />
        ) : (
          <ul className="divide-y divide-borda">
            {dados.pendentes.map((pendente) => {
              const { item, sugestoes } = pendente
              return (
                <li key={item.id} className="flex flex-wrap items-center justify-between gap-3 py-3">
                  <span className="min-w-0">
                    <span className="block text-sm font-medium">
                      {formatarData(item.data)} · {item.historico}
                    </span>
                    <span className="flex flex-wrap items-center gap-2 text-sm text-texto-suave">
                      {sugestoes[0] ? (
                        <>
                          Parece: {sugestoes[0].descricao}
                          <SeloBandeira bandeira={sugestoes[0].bandeira} imagem={imagem(sugestoes[0].bandeira)} />
                          {sugestoes.length > 1 && ` (e mais ${sugestoes.length - 1})`}
                        </>
                      ) : (
                        'Nada no sistema com este valor'
                      )}
                    </span>
                  </span>
                  <span className="flex items-center gap-3">
                    <strong className={`tabular-nums ${item.valor < 0 ? 'text-erro-texto' : ''}`}>
                      {formatarMoeda(item.valor)}
                    </strong>
                    <Botao variante="secundario" onClick={() => setAberto(pendente)}>
                      Conferir
                    </Botao>
                  </span>
                </li>
              )
            })}
          </ul>
        )}
      </Cartao>

      <Cartao titulo="No sistema, sem par no extrato">
        <TabelaPaginada
          legenda="Lançamentos sem extrato"
          colunas={semExtrato}
          linhas={dados?.semExtrato ?? []}
          chave={({ id }) => id}
          carregando={carregando}
          vazio={<Vazio titulo="Nenhum" />}
        />
      </Cartao>

      <Cartao titulo="Já conferidos">
        <TabelaPaginada
          legenda="Itens conferidos"
          colunas={feitos}
          linhas={dados?.feitos ?? []}
          chave={({ id }) => id}
          carregando={carregando}
          vazio={<Vazio titulo="Nenhum" />}
        />
      </Cartao>

      {aberto && dados && (
        <Conferir
          item={aberto.item}
          sugestoes={aberto.sugestoes}
          semExtrato={dados.semExtrato}
          aoFechar={() => setAberto(undefined)}
          aoFazer={(acao) => {
            setAberto(undefined)
            void fazer(acao)
          }}
        />
      )}
    </div>
  )
}

function Conferir({
  item,
  sugestoes,
  semExtrato,
  aoFechar,
  aoFazer,
}: {
  item: ItemExtrato
  sugestoes: Candidato[]
  semExtrato: Candidato[]
  aoFechar: () => void
  aoFazer: (acao: () => Promise<void>) => void
}) {
  const idForm = useId()
  const chave = (c: Candidato) => `${c.origem}-${c.id}`
  // As sugestões primeiro; depois o resto do mesmo sentido, para somar vários.
  const todos = [
    ...sugestoes,
    ...semExtrato.filter(
      (c) => c.valor * item.valor > 0 && !sugestoes.some((s) => chave(s) === chave(c)),
    ),
  ]
  const [marcados, setMarcados] = useState<string[]>(sugestoes[0] ? [chave(sugestoes[0])] : [])
  const escolhidos = todos.filter((c) => marcados.includes(chave(c)))
  const soma = escolhidos.reduce((total, c) => total + Math.round(c.valor * 100), 0) / 100
  const confere = escolhidos.length > 0 && Math.round(soma * 100) === Math.round(item.valor * 100)
  const [descricao, setDescricao] = useState(item.historico)
  const [planoContaId, setPlanoContaId] = useState<number | null>(null)

  function lancar(evento: FormEvent) {
    evento.preventDefault()
    aoFazer(() => lancarItem(item.id, { descricao, planoContaId }))
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo={`${formatarData(item.data)} · ${formatarMoeda(item.valor)}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="discreto" onClick={() => aoFazer(() => ignorarItem(item.id))}>
            Ignorar este item
          </Botao>
          <Botao
            disabled={!confere}
            onClick={() =>
              aoFazer(() =>
                conciliarItem(item.id, {
                  movimentos: escolhidos.filter((c) => c.origem === 'MOVIMENTO').map((c) => c.id),
                  recebiveis: escolhidos.filter((c) => c.origem === 'CARTAO').map((c) => c.id),
                }),
              )
            }
          >
            Conciliar
          </Botao>
        </>
      }
    >
      <p className="mb-3 text-sm">{item.historico}</p>
      {todos.length > 0 && (
        <>
          <ul className="mb-2 max-h-56 overflow-y-auto rounded-md border border-borda px-3 py-1">
            {todos.map((c) => (
              <li key={chave(c)} className="py-1">
                <CaixaMarcar
                  rotulo={`${formatarData(c.data)} · ${c.descricao} · ${formatarMoeda(c.valor)}${
                    c.origem === 'CARTAO' ? ' (a receber da maquininha)' : ''
                  }`}
                  checked={marcados.includes(chave(c))}
                  onChange={(e) =>
                    setMarcados(
                      e.target.checked
                        ? [...marcados, chave(c)]
                        : marcados.filter((m) => m !== chave(c)),
                    )
                  }
                />
              </li>
            ))}
          </ul>
          <p role="status" className="mb-4 text-sm text-texto-suave">
            Escolhido: {formatarMoeda(soma)} de {formatarMoeda(item.valor)}.
          </p>
        </>
      )}
      <form id={idForm} onSubmit={lancar} className="grid items-end gap-3 border-t border-borda pt-3 sm:grid-cols-2">
        <p className="text-sm font-medium sm:col-span-2">
          Não está no sistema? Crie o lançamento, como uma tarifa.
        </p>
        <Campo rotulo="Descrição" maxLength={255} value={descricao} onChange={(e) => setDescricao(e.target.value)} />
        <SelecaoTipo valor={planoContaId} aoMudar={setPlanoContaId} />
        <Botao type="submit" variante="secundario">
          Criar lançamento e conciliar
        </Botao>
      </form>
    </Modal>
  )
}
