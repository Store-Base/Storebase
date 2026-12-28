import { Camera, ClipboardCheck, PenLine, Pencil, Plus, Printer, Trash2, X } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import {
  assinarVistoria,
  excluirVistoria,
  fichaDoItem,
  incluirFoto,
  listarTipos,
  listarVistorias,
  removerFoto,
  salvarVistoria,
} from '../../services/itens'
import type { ItemVistoria, MomentoVistoria, OrdemServico, SituacaoVistoria, Vistoria } from '../../types'
import { formatarDataHora } from '../../utils/formatadores'
import { reduzirImagem } from '../../utils/imagem'
import { MOMENTOS, SITUACOES_VISTORIA } from '../../utils/vistoria'
import { AreaTexto, Botao, BotaoIcone, Campo, Confirmacao, Etiqueta, Modal, Selecao } from '../ui'
import { Assinatura } from './Assinatura'

/** O estado em que a coisa estava, com fotos e assinatura. */
export function VistoriasDaOrdem({ ordem, encerrada }: { ordem: OrdemServico; encerrada: boolean }) {
  const consultar = useCallback(() => listarVistorias(ordem.id), [ordem.id])
  const { dados, recarregar } = useConsulta(consultar)
  const [editando, setEditando] = useState<Vistoria | { momento: MomentoVistoria; itens: ItemVistoria[] }>()

  /** A vistoria nova começa com a lista do tipo do item; a de saída, com a mesma da entrada. */
  async function nova(momento: MomentoVistoria) {
    try {
      let textos = dados?.find((v) => v.momento === 'ENTRADA')?.itens.map((i) => i.texto) ?? []
      if (!textos.length && ordem.itemId !== null) {
        const [{ item }, tipos] = await Promise.all([fichaDoItem(ordem.itemId), listarTipos()])
        textos = tipos.find((t) => t.id === item.tipoId)?.vistoria?.split('\n') ?? []
      }
      setEditando({
        momento,
        itens: textos.filter((t) => t.trim()).map((texto) => ({ texto, situacao: 'NAO_VISTO', observacao: null })),
      })
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <section aria-label="Vistoria" className="flex flex-col gap-2 border-t border-borda pt-3 text-sm">
      <h3 className="font-semibold">Vistoria</h3>
      {dados?.map((vistoria) => (
        <CartaoVistoria
          key={vistoria.id}
          ordem={ordem}
          vistoria={vistoria}
          encerrada={encerrada}
          aoEditar={() => setEditando(vistoria)}
          aoMudar={recarregar}
        />
      ))}
      {dados && !dados.length && <p className="text-texto-suave">Nenhuma vistoria.</p>}
      {!encerrada && (
        <div className="flex flex-wrap gap-2">
          <Botao variante="secundario" onClick={() => void nova('ENTRADA')}>
            <Plus aria-hidden className="size-4" /> Vistoria de entrada
          </Botao>
          <Botao variante="secundario" onClick={() => void nova('SAIDA')}>
            <Plus aria-hidden className="size-4" /> Vistoria de saída
          </Botao>
        </div>
      )}
      {editando && (
        <FormularioVistoria
          ordemId={ordem.id}
          vistoria={editando}
          aoFechar={() => setEditando(undefined)}
          aoSalvar={() => {
            setEditando(undefined)
            recarregar()
          }}
        />
      )}
    </section>
  )
}

interface CartaoProps {
  ordem: OrdemServico
  vistoria: Vistoria
  encerrada: boolean
  aoEditar: () => void
  aoMudar: () => void
}

function CartaoVistoria({ ordem, vistoria, encerrada, aoEditar, aoMudar }: CartaoProps) {
  const [assinando, setAssinando] = useState(false)
  const [excluindo, setExcluindo] = useState(false)
  const [enviando, setEnviando] = useState(false)
  const aberta = !encerrada && !vistoria.assinadaEm
  const nome = `vistoria de ${MOMENTOS[vistoria.momento].toLowerCase()}`
  const problemas = vistoria.itens.filter((i) => i.situacao === 'PROBLEMA')

  async function fotografar(arquivos: FileList | null) {
    if (!arquivos?.length) return
    setEnviando(true)
    try {
      for (const arquivo of arquivos) {
        let imagem: string
        try {
          imagem = await reduzirImagem(arquivo, 1200, 450_000)
        } catch {
          toast.error(`Não foi possível ler ${arquivo.name} como imagem.`)
          continue
        }
        await incluirFoto(ordem.id, vistoria.id, imagem)
      }
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setEnviando(false)
      aoMudar()
    }
  }

  async function fazer(acao: Promise<void>) {
    try {
      await acao
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <article aria-label={nome} className="flex flex-col gap-2 rounded-md border border-borda p-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="flex flex-wrap items-center gap-2">
          <ClipboardCheck aria-hidden className="size-4" />
          <strong>{MOMENTOS[vistoria.momento]}</strong>
          <span className="text-texto-suave">
            {formatarDataHora(vistoria.criadaEm)}, {vistoria.criadaPor}
          </span>
          <Etiqueta tom={vistoria.assinadaEm ? 'sucesso' : 'aviso'}>
            {vistoria.assinadaEm ? `Assinada por ${vistoria.assinante}` : 'Sem assinatura'}
          </Etiqueta>
        </p>
        <div className="flex gap-1">
          {aberta && (
            <>
              <BotaoIcone icone={Pencil} dica="Editar" alvo={nome} onClick={aoEditar} />
              <BotaoIcone icone={PenLine} dica="Colher assinatura" alvo={nome} onClick={() => setAssinando(true)} />
              <BotaoIcone icone={Trash2} dica="Excluir" alvo={nome} onClick={() => setExcluindo(true)} />
            </>
          )}
          <BotaoIcone
            icone={Printer}
            dica="Baixar em PDF"
            alvo={nome}
            onClick={() => void import('../../utils/pdf/vistoria').then((m) => m.baixarVistoria(ordem, vistoria))}
          />
        </div>
      </div>
      {vistoria.itens.length > 0 && (
        <p>
          {vistoria.itens.filter((i) => i.situacao === 'OK').length} de {vistoria.itens.length} sem problema
          {problemas.length > 0 &&
            `. Com problema: ${problemas.map((i) => [i.texto, i.observacao].filter(Boolean).join(', ')).join('; ')}`}
        </p>
      )}
      {vistoria.observacoes && <p className="whitespace-pre-line">{vistoria.observacoes}</p>}
      {vistoria.fotos.length > 0 && (
        <ul aria-label="Fotos" className="flex flex-wrap gap-2">
          {vistoria.fotos.map((foto, i) => (
            <li key={foto.id} className="relative">
              <img src={foto.imagem} alt={`Foto ${i + 1} da ${nome}`} className="h-24 rounded-md border border-borda" />
              {aberta && (
                <button
                  type="button"
                  aria-label={`Remover foto ${i + 1}`}
                  className="absolute top-1 right-1 rounded-full bg-superficie p-1 shadow"
                  onClick={() => void fazer(removerFoto(ordem.id, vistoria.id, foto.id))}
                >
                  <X aria-hidden className="size-4" />
                </button>
              )}
            </li>
          ))}
        </ul>
      )}
      {vistoria.assinatura && (
        <img src={vistoria.assinatura} alt="Assinatura" className="h-16 self-start rounded-md border border-borda bg-white" />
      )}
      {aberta && (
        <label className="inline-flex min-h-10 cursor-pointer items-center gap-2 self-start rounded-md border border-borda px-3 font-medium hover:bg-realce has-focus-visible:outline-2">
          <Camera aria-hidden className="size-4" />
          {enviando ? 'Enviando...' : 'Adicionar fotos'}
          <input
            type="file"
            accept="image/*"
            multiple
            className="sr-only"
            disabled={enviando}
            onChange={(e) => {
              void fotografar(e.target.files)
              e.target.value = ''
            }}
          />
        </label>
      )}
      {assinando && (
        <Assinatura
          nome={ordem.cliente}
          aoCancelar={() => setAssinando(false)}
          aoAssinar={async (assinante, imagem) => {
            await assinarVistoria(ordem.id, vistoria.id, assinante, imagem)
            setAssinando(false)
            aoMudar()
          }}
        />
      )}
      <Confirmacao
        aberto={excluindo}
        titulo="Excluir vistoria"
        mensagem={`A ${nome} e as fotos dela serão apagadas.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setExcluindo(false)}
        aoConfirmar={() => void fazer(excluirVistoria(ordem.id, vistoria.id)).then(() => setExcluindo(false))}
      />
    </article>
  )
}

interface FormularioProps {
  ordemId: number
  vistoria: Vistoria | { momento: MomentoVistoria; itens: ItemVistoria[] }
  aoFechar: () => void
  aoSalvar: () => void
}

function FormularioVistoria({ ordemId, vistoria, aoFechar, aoSalvar }: FormularioProps) {
  const idForm = useId()
  const id = 'id' in vistoria ? vistoria.id : undefined
  const [itens, setItens] = useState<ItemVistoria[]>(vistoria.itens)
  const [observacoes, setObservacoes] = useState('observacoes' in vistoria ? (vistoria.observacoes ?? '') : '')
  const [salvando, setSalvando] = useState(false)

  const mudar = (indice: number, mudanca: Partial<ItemVistoria>) =>
    setItens((atuais) => atuais.map((item, i) => (i === indice ? { ...item, ...mudanca } : item)))

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    evento.stopPropagation()
    setSalvando(true)
    try {
      await salvarVistoria(ordemId, { momento: vistoria.momento, observacoes, itens }, id)
      toast.success('Vistoria salva. Agora dá para juntar fotos e colher a assinatura.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo={`Vistoria de ${MOMENTOS[vistoria.momento].toLowerCase()}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Salvar vistoria
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-3">
        {itens.map((item, i) => (
          <div key={i} className="grid items-end gap-2 sm:grid-cols-[1fr_10rem_1fr_auto]">
            <Campo rotulo="Conferir" maxLength={120} value={item.texto} onChange={(e) => mudar(i, { texto: e.target.value })} />
            <Selecao
              rotulo="Situação"
              opcoes={Object.entries(SITUACOES_VISTORIA).map(([valor, texto]) => ({ valor, texto }))}
              value={item.situacao}
              onChange={(e) => mudar(i, { situacao: e.target.value as SituacaoVistoria })}
            />
            <Campo
              rotulo="Observação"
              maxLength={200}
              value={item.observacao ?? ''}
              onChange={(e) => mudar(i, { observacao: e.target.value })}
            />
            <BotaoIcone
              icone={Trash2}
              dica="Remover"
              alvo={item.texto}
              onClick={() => setItens((atuais) => atuais.filter((_, j) => j !== i))}
            />
          </div>
        ))}
        <div>
          <Botao
            variante="secundario"
            onClick={() => setItens((atuais) => [...atuais, { texto: '', situacao: 'NAO_VISTO', observacao: null }])}
          >
            <Plus aria-hidden className="size-4" /> Item
          </Botao>
        </div>
        <AreaTexto rotulo="Observações" maxLength={1000} value={observacoes} onChange={(e) => setObservacoes(e.target.value)} />
      </form>
    </Modal>
  )
}
