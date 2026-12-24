import { Download, ExternalLink, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useEffect, useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useAuth } from '../../hooks/useAuth'
import { useConsulta } from '../../hooks/useConsulta'
import * as api from '../../services/quadro'
import type { TipoVinculo } from '../../types/agenda'
import type { CartaoEntrada, CartaoTarefa, DetalheCartao, Prioridade, Quadro } from '../../types/quadro'
import { AVISOS, VINCULOS } from '../../utils/agenda'
import { emBase64, PRIORIDADES, quandoFoi } from '../../utils/quadro'
import {
  AreaTexto,
  Botao,
  BotaoIcone,
  Campo,
  CaixaMarcar,
  Carregando,
  Confirmacao,
  Modal,
  Selecao,
} from '../ui'

const ANEXO_MAXIMO = 5 * 1024 * 1024

interface Props {
  /** Nulo para um cartão novo. */
  id: number | null
  quadro: Quadro
  aoFechar: () => void
  aoMudar: () => void
}

export function CartaoAberto({ id, quadro, aoFechar, aoMudar }: Props) {
  const [detalhe, setDetalhe] = useState<DetalheCartao>()

  const recarregar = useCallback(async () => {
    if (id === null) return
    try {
      setDetalhe(await api.buscarCartao(id))
    } catch {
      aoFechar()
    }
  }, [id, aoFechar])

  useEffect(() => {
    let atual = true
    if (id !== null) {
      api.buscarCartao(id).then(
        (dados) => atual && setDetalhe(dados),
        () => atual && aoFechar(),
      )
    }
    return () => {
      atual = false
    }
  }, [id, aoFechar])

  return (
    <Modal aberto titulo={id === null ? 'Novo cartão' : 'Cartão'} aoFechar={aoFechar} largura="grande">
      {id !== null && !detalhe ? (
        <Carregando />
      ) : (
        <div className="flex flex-col gap-6">
          <Formulario cartao={detalhe?.cartao} quadro={quadro} aoFechar={aoFechar} aoMudar={aoMudar} />
          {detalhe && (
            <Dentro
              detalhe={detalhe}
              aoMudar={async () => {
                await recarregar()
                aoMudar()
              }}
            />
          )}
        </div>
      )}
    </Modal>
  )
}

function Formulario({
  cartao,
  quadro,
  aoFechar,
  aoMudar,
}: {
  cartao?: CartaoTarefa
  quadro: Quadro
  aoFechar: () => void
  aoMudar: () => void
}) {
  const sessao = useAuth().sessao
  const { pode } = useAcesso()
  const eu = sessao?.id ?? 0
  const [dados, setDados] = useState<CartaoEntrada>(() => ({
    titulo: cartao?.titulo ?? '',
    descricao: cartao?.descricao ?? null,
    colunaId: cartao?.colunaId ?? quadro.colunas.find((c) => !c.conclui)?.id ?? null,
    prioridade: cartao?.prioridade ?? 'NORMAL',
    responsavelId: cartao?.responsavelId ?? eu,
    pessoas: cartao?.pessoas ?? [],
    data: cartao?.data ?? null,
    hora: cartao?.hora?.slice(0, 5) ?? null,
    lembreteMinutos: cartao ? cartao.lembreteMinutos : 0,
    vinculoTipo: cartao?.vinculoTipo ?? null,
    vinculoId: cartao?.vinculoId ?? null,
    etiquetas: cartao?.etiquetas ?? [],
  }))
  const [nomeVinculo, setNomeVinculo] = useState(cartao?.vinculo ?? '')
  const [salvando, setSalvando] = useState(false)
  const [excluindo, setExcluindo] = useState(false)
  const mudar = (novos: Partial<CartaoEntrada>) => setDados((antes) => ({ ...antes, ...novos }))
  const alternar = (lista: number[], valor: number) =>
    lista.includes(valor) ? lista.filter((v) => v !== valor) : [...lista, valor]

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      const id = await api.salvarCartao(dados, cartao?.id)
      // A coluna muda por um caminho próprio, que conclui ou reabre a tarefa.
      if (cartao && dados.colunaId !== null && dados.colunaId !== cartao.colunaId) {
        await api.moverCartao(id, dados.colunaId, null)
      }
      toast.success('Cartão salvo.')
      aoMudar()
      aoFechar()
    } catch {
      setSalvando(false)
      aoMudar()
    }
  }

  async function excluir() {
    if (!cartao) return
    try {
      await api.excluirCartao(cartao.id)
      toast.success('Cartão enviado para a Lixeira.')
      aoMudar()
      aoFechar()
    } catch {
      setExcluindo(false)
    }
  }

  // Quem já estava no cartão continua na lista, mesmo sem poder ser escolhido de novo.
  const pessoas = [...quadro.pessoas]
  if (cartao && !pessoas.some((p) => p.id === cartao.responsavelId)) {
    pessoas.push({ id: cartao.responsavelId, nome: cartao.responsavel })
  }
  const tipos = (Object.keys(VINCULOS) as TipoVinculo[]).filter(
    (tipo) => pode(VINCULOS[tipo].caminho) || tipo === dados.vinculoTipo,
  )

  return (
    <form onSubmit={(evento) => void salvar(evento)} className="flex flex-col gap-4">
      <Campo
        rotulo="O que fazer"
        required
        maxLength={120}
        value={dados.titulo}
        onChange={(evento) => mudar({ titulo: evento.target.value })}
      />
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Selecao
          rotulo="Coluna"
          opcoes={quadro.colunas.map((c) => ({ valor: String(c.id), texto: c.nome }))}
          value={String(dados.colunaId)}
          onChange={(evento) => mudar({ colunaId: Number(evento.target.value) })}
        />
        <Selecao
          rotulo="Prioridade"
          opcoes={Object.entries(PRIORIDADES).map(([valor, { nome }]) => ({ valor, texto: nome }))}
          value={dados.prioridade}
          onChange={(evento) => mudar({ prioridade: evento.target.value as Prioridade })}
        />
        <Campo
          rotulo="Prazo"
          type="date"
          value={dados.data ?? ''}
          onChange={(evento) => mudar({ data: evento.target.value || null })}
        />
        <Campo
          rotulo="Hora"
          type="time"
          disabled={!dados.data}
          value={dados.hora ?? ''}
          onChange={(evento) => mudar({ hora: evento.target.value || null })}
        />
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        <Selecao
          rotulo="Responsável"
          opcoes={pessoas.map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
          value={String(dados.responsavelId)}
          onChange={(evento) => mudar({ responsavelId: Number(evento.target.value) })}
        />
        <Selecao
          rotulo="Aviso"
          opcoes={AVISOS}
          disabled={!dados.data}
          value={dados.lembreteMinutos?.toString() ?? ''}
          onChange={(evento) =>
            mudar({ lembreteMinutos: evento.target.value === '' ? null : Number(evento.target.value) })
          }
        />
      </div>
      {pessoas.length > 1 && (
        <fieldset>
          <legend className="text-sm font-medium">Fazem junto</legend>
          <div className="flex flex-wrap gap-x-4">
            {pessoas
              .filter((p) => p.id !== dados.responsavelId)
              .map((p) => (
                <CaixaMarcar
                  key={p.id}
                  rotulo={p.nome}
                  checked={dados.pessoas.includes(p.id)}
                  onChange={() => mudar({ pessoas: alternar(dados.pessoas, p.id) })}
                />
              ))}
          </div>
        </fieldset>
      )}
      {quadro.etiquetas.length > 0 && (
        <fieldset>
          <legend className="text-sm font-medium">Etiquetas</legend>
          <div className="flex flex-wrap gap-x-4">
            {quadro.etiquetas.map((e) => (
              <span key={e.id} className="flex items-center gap-1">
                <CaixaMarcar
                  rotulo={e.nome}
                  checked={dados.etiquetas.includes(e.id)}
                  onChange={() => mudar({ etiquetas: alternar(dados.etiquetas, e.id) })}
                />
                <span aria-hidden className="size-3 rounded-full" style={{ background: e.cor }} />
              </span>
            ))}
          </div>
        </fieldset>
      )}
      <AreaTexto
        rotulo="Descrição"
        maxLength={1000}
        value={dados.descricao ?? ''}
        onChange={(evento) => mudar({ descricao: evento.target.value })}
      />
      <Selecao
        rotulo="Ligar a"
        textoVazio="Nada"
        opcoes={tipos.map((tipo) => ({ valor: tipo, texto: VINCULOS[tipo].nome }))}
        value={dados.vinculoTipo ?? ''}
        onChange={(evento) => {
          setNomeVinculo('')
          mudar({ vinculoTipo: (evento.target.value || null) as TipoVinculo | null, vinculoId: null })
        }}
      />
      {dados.vinculoTipo &&
        (dados.vinculoId ? (
          <p className="flex flex-wrap items-center gap-2 text-sm">
            {pode(VINCULOS[dados.vinculoTipo].caminho) ? (
              <a href={VINCULOS[dados.vinculoTipo].caminho} className="font-medium underline">
                {nomeVinculo}
              </a>
            ) : (
              <span className="font-medium">{nomeVinculo}</span>
            )}
            <Botao variante="discreto" onClick={() => mudar({ vinculoId: null })}>
              Trocar
            </Botao>
          </p>
        ) : (
          <EscolhaDoVinculo
            key={dados.vinculoTipo}
            tipo={dados.vinculoTipo}
            aoEscolher={(vinculoId, nome) => {
              setNomeVinculo(nome)
              mudar({ vinculoId })
            }}
          />
        ))}
      <div className="flex flex-wrap items-center gap-2">
        {cartao?.notion && (
          <a
            href={cartao.notion}
            target="_blank"
            rel="noreferrer"
            className="inline-flex min-h-10 items-center gap-2 text-sm font-medium underline"
          >
            <ExternalLink aria-hidden className="size-4" /> Abrir no Notion
          </a>
        )}
        {cartao && (sessao?.cargo === 'ADMINISTRADOR' || sessao?.id === cartao.criadaPorId) && (
          <Botao variante="discreto" onClick={() => setExcluindo(true)}>
            <Trash2 aria-hidden className="size-4" /> Excluir
          </Botao>
        )}
        <span className="ml-auto flex gap-2">
          <Botao variante="secundario" onClick={aoFechar}>
            Fechar
          </Botao>
          <Botao type="submit" carregando={salvando}>
            Salvar
          </Botao>
        </span>
      </div>
      <Confirmacao
        aberto={excluindo}
        titulo="Excluir cartão"
        mensagem={`"${cartao?.titulo}" vai para a Lixeira, com a lista, os comentários e os anexos.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setExcluindo(false)}
        aoConfirmar={() => void excluir()}
      />
    </form>
  )
}

/** Lista, anexos, comentários e histórico: cada ação é gravada na hora. */
function Dentro({ detalhe, aoMudar }: { detalhe: DetalheCartao; aoMudar: () => Promise<void> }) {
  const sessao = useAuth().sessao
  const id = detalhe.cartao.id
  const [item, setItem] = useState('')
  const [texto, setTexto] = useState('')
  const [enviando, setEnviando] = useState(false)

  async function fazer(acao: () => Promise<void>): Promise<boolean> {
    try {
      await acao()
      await aoMudar()
      return true
    } catch {
      // O http.ts já mostrou o aviso.
      return false
    }
  }

  async function escolher(arquivo: File | undefined) {
    if (!arquivo) return
    if (arquivo.size > ANEXO_MAXIMO) {
      toast.error('O anexo pode ter até 5 MB.')
      return
    }
    setEnviando(true)
    await fazer(async () => api.anexar(id, arquivo.name, await emBase64(arquivo)))
    setEnviando(false)
  }

  async function baixar(anexo: number, nome: string) {
    try {
      const url = URL.createObjectURL(await api.baixarAnexo(id, anexo))
      const link = document.createElement('a')
      link.href = url
      link.download = nome
      link.click()
      URL.revokeObjectURL(url)
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  const feitos = detalhe.itens.filter((i) => i.feito).length

  return (
    <>
      <section className="flex flex-col gap-2 border-t border-borda pt-4">
        <h3 className="font-semibold">
          Lista {detalhe.itens.length > 0 && `(${feitos} de ${detalhe.itens.length})`}
        </h3>
        {detalhe.itens.length > 0 && (
          <progress
            aria-label="Itens feitos"
            className="h-2 w-full accent-primaria"
            max={detalhe.itens.length}
            value={feitos}
          />
        )}
        <ul>
          {detalhe.itens.map((i) => (
            <li key={i.id} className="flex items-center justify-between gap-2">
              <CaixaMarcar
                rotulo={i.texto}
                checked={i.feito}
                className={i.feito ? 'line-through' : ''}
                onChange={(evento) => void fazer(() => api.marcarItem(id, i.id, evento.target.checked))}
              />
              <BotaoIcone
                icone={Trash2}
                dica="Tirar da lista"
                alvo={i.texto}
                onClick={() => void fazer(() => api.excluirItem(id, i.id))}
              />
            </li>
          ))}
        </ul>
        <form
          className="flex items-end gap-2"
          onSubmit={(evento) => {
            evento.preventDefault()
            if (item.trim()) void fazer(() => api.adicionarItem(id, item)).then((ok) => ok && setItem(''))
          }}
        >
          <Campo rotulo="Novo item" maxLength={200} value={item} onChange={(e) => setItem(e.target.value)} />
          <Botao type="submit" variante="secundario">
            Adicionar
          </Botao>
        </form>
      </section>

      <section className="flex flex-col gap-2 border-t border-borda pt-4">
        <h3 className="font-semibold">Anexos</h3>
        <ul className="text-sm">
          {detalhe.anexos.map((a) => (
            <li key={a.id} className="flex items-center gap-2">
              <span className="min-w-0 flex-1 truncate">
                {a.nome}{' '}
                <span className="text-texto-suave">
                  ({Math.max(1, Math.round(a.tamanho / 1024))} KB, {a.autor})
                </span>
              </span>
              <BotaoIcone icone={Download} dica="Baixar" alvo={a.nome} onClick={() => void baixar(a.id, a.nome)} />
              <BotaoIcone
                icone={Trash2}
                dica="Apagar anexo"
                alvo={a.nome}
                onClick={() => void fazer(() => api.excluirAnexo(id, a.id))}
              />
            </li>
          ))}
        </ul>
        <Campo
          rotulo="Anexar arquivo (até 5 MB)"
          type="file"
          disabled={enviando}
          onChange={(evento) => {
            void escolher(evento.target.files?.[0])
            evento.target.value = ''
          }}
        />
      </section>

      <section className="flex flex-col gap-2 border-t border-borda pt-4">
        <h3 className="font-semibold">Comentários</h3>
        <ul className="flex flex-col gap-2 text-sm">
          {detalhe.comentarios.map((c) => (
            <li key={c.id} className="rounded-md bg-rebaixado p-2">
              <div className="flex items-center justify-between gap-2 text-texto-suave">
                <span>
                  {c.autor}, {quandoFoi(c.data)}
                </span>
                {(sessao?.cargo === 'ADMINISTRADOR' || sessao?.id === c.usuarioId) && (
                  <BotaoIcone
                    icone={Trash2}
                    dica="Apagar comentário"
                    alvo={c.texto.slice(0, 40)}
                    onClick={() => void fazer(() => api.excluirComentario(id, c.id))}
                  />
                )}
              </div>
              <p className="whitespace-pre-line">{c.texto}</p>
            </li>
          ))}
        </ul>
        <form
          className="flex flex-col items-start gap-2"
          onSubmit={(evento) => {
            evento.preventDefault()
            if (texto.trim()) void fazer(() => api.comentar(id, texto)).then((ok) => ok && setTexto(''))
          }}
        >
          <div className="w-full">
            <AreaTexto
              rotulo="Novo comentário"
              rows={2}
              maxLength={2000}
              value={texto}
              onChange={(e) => setTexto(e.target.value)}
            />
          </div>
          <Botao type="submit" variante="secundario">
            Comentar
          </Botao>
        </form>
      </section>

      <details className="border-t border-borda pt-4 text-sm">
        <summary className="cursor-pointer font-semibold">Histórico</summary>
        <ul className="mt-2 flex flex-col gap-1 text-texto-suave">
          {detalhe.historico.map((h, indice) => (
            <li key={indice}>
              {quandoFoi(h.data)} · {h.quem ?? 'StoreBase'}: {h.texto}
            </li>
          ))}
        </ul>
      </details>
    </>
  )
}

function EscolhaDoVinculo({
  tipo,
  aoEscolher,
}: {
  tipo: TipoVinculo
  aoEscolher: (id: number, nome: string) => void
}) {
  const [busca, setBusca] = useState('')
  const [procurado, setProcurado] = useState('')
  useEffect(() => {
    const espera = setTimeout(() => setProcurado(busca), 300)
    return () => clearTimeout(espera)
  }, [busca])
  const consultar = useCallback(() => api.listarVinculosDoQuadro(tipo, procurado), [tipo, procurado])
  const { ultimosDados } = useConsulta(consultar)

  return (
    <div className="flex flex-col gap-2">
      <Campo
        rotulo={`Procurar ${VINCULOS[tipo].nome.toLowerCase()}`}
        type="search"
        value={busca}
        onChange={(evento) => setBusca(evento.target.value)}
      />
      <ul className="max-h-40 overflow-y-auto rounded-md border border-borda text-sm">
        {(ultimosDados ?? []).map(({ id, nome }) => (
          <li key={id}>
            <button type="button" onClick={() => aoEscolher(id, nome)} className="w-full px-3 py-2 text-left hover:bg-realce">
              {nome}
            </button>
          </li>
        ))}
        {ultimosDados?.length === 0 && <li className="px-3 py-2 text-texto-suave">Nada encontrado.</li>}
      </ul>
    </div>
  )
}
