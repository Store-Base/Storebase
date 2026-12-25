import { Download } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { Botao, Campo, Cartao } from '../components/ui'
import { exportarEmpresa } from '../services/exportarDados'
import { dataIso } from '../utils/datas'

export function ExportarDados() {
  const [senha, setSenha] = useState('')
  const [gerando, setGerando] = useState(false)

  async function exportar(evento: FormEvent) {
    evento.preventDefault()
    setGerando(true)
    try {
      const dados = await exportarEmpresa(senha)
      const { baixarEmpresa } = await import('../utils/planilhaEmpresa')
      const nome = dados.empresa.replace(/[^\p{Letter}\p{Number}]+/gu, '-')
      await baixarEmpresa(`${nome}-${dataIso(new Date())}`, dados)
      toast.success('Planilha baixada.')
      setSenha('')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setGerando(false)
    }
  }

  return (
    <Cartao titulo="Exportar tudo desta empresa">
      <div className="mb-4 flex max-w-2xl flex-col gap-2 text-sm text-texto-suave">
        <p>Baixa um arquivo do Excel com uma aba para cada tipo de registro da empresa em que você está.</p>
        <p>Não saem senhas, chaves de integração, o chat nem as fotos e arquivos anexados.</p>
        <p>
          O arquivo tem dados pessoais de clientes e fornecedores. Guarde em lugar seguro. A exportação fica registrada
          na Auditoria. Ela não substitui o backup, que é o que restaura o sistema.
        </p>
      </div>
      <form onSubmit={exportar} className="flex flex-wrap items-end gap-3">
        <div className="min-w-60">
          <Campo
            rotulo="Sua senha"
            type="password"
            autoComplete="current-password"
            required
            value={senha}
            onChange={(evento) => setSenha(evento.target.value)}
          />
        </div>
        <Botao type="submit" carregando={gerando} disabled={!senha}>
          <Download aria-hidden className="size-4" /> Exportar
        </Botao>
      </form>
    </Cartao>
  )
}
