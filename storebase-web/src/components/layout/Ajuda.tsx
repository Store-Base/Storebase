import { CircleQuestionMark } from 'lucide-react'
import { useState } from 'react'
import { useLocation } from 'react-router-dom'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { listarNotasAjuda, salvarNotaAjuda } from '../../services/atendimento'
import { AJUDA, AJUDA_RELATORIOS } from '../../utils/ajuda'
import { AreaTexto, Botao, Carregando, Modal } from '../ui'

/** Explica a tela aberta. A loja pode acrescentar as próprias anotações. */
export function Ajuda({ titulo }: { titulo: string }) {
  const [aberta, setAberta] = useState(false)
  return (
    <>
      <button
        type="button"
        onClick={() => setAberta(true)}
        title="Ajuda desta tela"
        aria-label="Ajuda desta tela"
        className="rounded-md p-2 hover:bg-realce"
      >
        <CircleQuestionMark aria-hidden className="size-5" />
      </button>
      {aberta && <Janela titulo={titulo} aoFechar={() => setAberta(false)} />}
    </>
  )
}

function Janela({ titulo, aoFechar }: { titulo: string; aoFechar: () => void }) {
  const { pathname } = useLocation()
  const { pode } = useAcesso()
  const { dados, carregando } = useConsulta(listarNotasAjuda)
  const salva = dados?.find((nota) => nota.tela === pathname)?.texto ?? ''
  /** Nulo enquanto não está editando. */
  const [texto, setTexto] = useState<string | null>(null)
  const [salvando, setSalvando] = useState(false)
  const passos = pathname.startsWith('/relatorios/') ? AJUDA_RELATORIOS : (AJUDA[pathname] ?? [])

  async function salvar() {
    setSalvando(true)
    try {
      await salvarNotaAjuda({ tela: pathname, texto: texto ?? '' })
      toast.success('Anotação salva.')
      aoFechar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal aberto titulo={`Ajuda: ${titulo}`} aoFechar={aoFechar}>
      <ul className="flex list-disc flex-col gap-2 pl-5 text-sm">
        {passos.map((passo) => (
          <li key={passo}>{passo}</li>
        ))}
        <li>Ctrl+K abre a busca em tudo.</li>
      </ul>
      {carregando ? (
        <Carregando />
      ) : texto === null ? (
        <>
          {salva && (
            <p className="mt-4 rounded-md bg-info-fundo p-3 text-sm whitespace-pre-line text-info-texto">
              <strong>Anotação da loja:</strong> {salva}
            </p>
          )}
          {dados && pode('/configuracoes') && (
            <Botao className="mt-3" variante="secundario" onClick={() => setTexto(salva)}>
              {salva ? 'Editar anotação' : 'Acrescentar anotação da loja'}
            </Botao>
          )}
        </>
      ) : (
        <div className="mt-4 flex flex-col gap-2">
          <AreaTexto
            rotulo="Anotação da loja"
            rows={4}
            maxLength={2000}
            dica="Aparece para todos na ajuda desta tela. Em branco, é apagada."
            value={texto}
            onChange={(evento) => setTexto(evento.target.value)}
          />
          <Botao carregando={salvando} onClick={() => void salvar()}>
            Salvar anotação
          </Botao>
        </div>
      )}
    </Modal>
  )
}
