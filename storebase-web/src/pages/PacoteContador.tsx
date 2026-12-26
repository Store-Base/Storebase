import { Download } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { PastaDoContador } from '../components/avisos/PastaDoContador'
import { Botao, CaixaMarcar, Campo, Cartao } from '../components/ui'
import { baixarPacoteContador } from '../services/integracoes'
import { mesAnterior } from '../utils/datas'
import { mesAtual } from '../utils/plano'

export function PacoteContador() {
  const [pedido, setPedido] = useState(() => ({ mes: mesAnterior(mesAtual()), nomes: false, xml: true }))
  const [baixando, setBaixando] = useState(false)

  async function baixar(evento: FormEvent) {
    evento.preventDefault()
    setBaixando(true)
    try {
      await baixarPacoteContador(pedido)
      toast.success('Pacote baixado.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setBaixando(false)
    }
  }

  return (
    <div className="flex flex-col gap-4">
    <Cartao>
      <form onSubmit={(evento) => void baixar(evento)} className="flex flex-col items-start gap-3">
        <p className="text-sm text-texto-suave">
          Um .zip da empresa atual com vendas, notas e despesas do mês em planilhas .csv. As notas deste sistema são
          simuladas, sem valor fiscal. A geração fica registrada na Auditoria.
        </p>
        <Campo
          rotulo="Mês"
          type="month"
          required
          value={pedido.mes}
          onChange={(evento) => setPedido({ ...pedido, mes: evento.target.value })}
        />
        <CaixaMarcar
          rotulo="Incluir nomes e documentos de clientes e fornecedores"
          dica="Marque só se o contador precisar."
          checked={pedido.nomes}
          onChange={(evento) => setPedido({ ...pedido, nomes: evento.target.checked })}
        />
        <CaixaMarcar
          rotulo="Incluir os XMLs das notas"
          dica="Os XMLs levam os dados do destinatário."
          checked={pedido.xml}
          onChange={(evento) => setPedido({ ...pedido, xml: evento.target.checked })}
        />
        <Botao type="submit" carregando={baixando} disabled={!pedido.mes}>
          <Download aria-hidden className="size-4" /> Baixar pacote
        </Botao>
      </form>
    </Cartao>
      <PastaDoContador />
    </div>
  )
}
