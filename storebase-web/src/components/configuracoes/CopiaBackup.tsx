import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarCopiaBackup } from '../../services/backup'
import type { SituacaoBackup } from '../../types'
import { Botao, CaixaMarcar, Campo } from '../ui'

/** A segunda cópia, numa pasta que o Google Drive (ou parecido) sincroniza. */
export function CopiaBackup({ situacao, aoSalvar }: { situacao: SituacaoBackup; aoSalvar: (nova: SituacaoBackup) => void }) {
  const [pasta, setPasta] = useState(situacao.copia.pasta)
  const [senha, setSenha] = useState('')
  const [removerSenha, setRemoverSenha] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo([pasta, senha, removerSenha])

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      aoSalvar(await salvarCopiaBackup({ pasta, senha, removerSenha }))
      marcarSalvo([pasta, '', false])
      setSenha('')
      setRemoverSenha(false)
      toast.success('Segunda cópia configurada.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <form onSubmit={(evento) => void salvar(evento)} className="flex flex-col items-start gap-3 border-t border-borda pt-4">
      <h3 className="font-semibold">Segunda cópia, para o Google Drive</h3>
      <p className="text-sm text-texto-suave">
        Instale o Google Drive para computador e escolha aqui uma pasta dentro dele. O sistema só grava o arquivo na
        pasta; quem envia é o aplicativo do Drive.
      </p>
      <div className="w-full">
        <Campo
          rotulo="Pasta da segunda cópia"
          maxLength={500}
          placeholder="Em branco: sem segunda cópia"
          dica="A pasta precisa existir no computador do servidor."
          value={pasta}
          onChange={(evento) => setPasta(evento.target.value)}
        />
      </div>
      <Campo
        rotulo={situacao.copia.temSenha ? 'Trocar a senha da cópia' : 'Senha da cópia (opcional)'}
        type="password"
        autoComplete="new-password"
        minLength={8}
        maxLength={100}
        disabled={removerSenha}
        dica={situacao.copia.temSenha ? 'Em branco: mantém a atual.' : 'De 8 a 100 caracteres. Sem ela, a cópia vai aberta.'}
        value={senha}
        onChange={(evento) => setSenha(evento.target.value)}
      />
      {situacao.copia.temSenha && (
        <CaixaMarcar rotulo="Tirar a senha" checked={removerSenha} onChange={(evento) => setRemoverSenha(evento.target.checked)} />
      )}
      <p className="text-sm text-aviso-texto">
        Anote a senha fora deste computador: sem ela, a cópia não abre. O arquivo com senha abre no 7-Zip.
      </p>
      <Botao type="submit" carregando={salvando}>
        Salvar a segunda cópia
      </Botao>
    </form>
  )
}
