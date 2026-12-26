import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useAuth } from '../../hooks/useAuth'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarPastaContador, salvarPastaContador } from '../../services/avisos'
import type { PastaContador } from '../../types/avisos'
import { Botao, CaixaMarcar, Campo, Carregando, Cartao } from '../ui'

/** O pacote do mês anterior gravado sozinho numa pasta, depois do fechamento. */
export function PastaDoContador() {
  const { dados, recarregar } = useConsulta(buscarPastaContador)
  if (!dados) return <Carregando />
  return <Formulario key={JSON.stringify(dados)} inicial={dados} aoSalvar={recarregar} />
}

function Formulario({ inicial, aoSalvar }: { inicial: PastaContador; aoSalvar: () => void }) {
  const { sessao } = useAuth()
  const administrador = sessao?.cargo === 'ADMINISTRADOR'
  const [pasta, setPasta] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const mudar = (parte: Partial<PastaContador>) => setPasta((atual) => ({ ...atual, ...parte }))

  async function salvar(e: FormEvent) {
    e.preventDefault()
    setSalvando(true)
    try {
      await salvarPastaContador(pasta)
      toast.success('Pasta do contador salva.')
      aoSalvar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <Cartao titulo="Gravar sozinho numa pasta">
      <form onSubmit={(e) => void salvar(e)} className="flex flex-col items-start gap-3">
        <p className="text-sm text-texto-suave">
          A partir do dia escolhido, o pacote do mês anterior é gravado na pasta, desde que o mês esteja fechado. Se
          estiver aberto, a central de avisos lembra de fechar. {!administrador && 'Só o administrador altera.'}
        </p>
        <fieldset disabled={!administrador} className="flex w-full max-w-xl flex-col items-start gap-3">
          <CaixaMarcar rotulo="Gravar sozinho" checked={pasta.ligado} onChange={(e) => mudar({ ligado: e.target.checked })} />
          <Campo
            rotulo="Pasta"
            dica="Caminho completo de uma pasta que já existe no computador do sistema."
            required={pasta.ligado}
            maxLength={500}
            value={pasta.pasta}
            onChange={(e) => mudar({ pasta: e.target.value })}
          />
          <Campo
            rotulo="A partir de que dia do mês"
            type="number"
            min={1}
            max={28}
            required
            value={pasta.dia}
            onChange={(e) => mudar({ dia: Number(e.target.value) })}
          />
          <CaixaMarcar rotulo="Incluir nomes e documentos" checked={pasta.nomes} onChange={(e) => mudar({ nomes: e.target.checked })} />
          <CaixaMarcar rotulo="Incluir os XMLs das notas" checked={pasta.xml} onChange={(e) => mudar({ xml: e.target.checked })} />
          {administrador && (
            <Botao type="submit" carregando={salvando}>
              Salvar
            </Botao>
          )}
        </fieldset>
        {pasta.ultimoArquivo && <p className="text-sm break-all">Último pacote: {pasta.ultimoArquivo}</p>}
        {pasta.ultimoErro && <p className="text-sm text-erro-texto">{pasta.ultimoErro}</p>}
      </form>
    </Cartao>
  )
}
