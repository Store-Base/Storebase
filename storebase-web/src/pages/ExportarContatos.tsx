import { Download } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { Botao, CaixaMarcar, Cartao, ResultadoConsulta } from '../components/ui'
import { useIntegracoes } from '../hooks/useIntegracoes'
import { exportarContatos, quantosContatos } from '../services/integracoes'

export function ExportarContatos() {
  const integracoes = useIntegracoes()
  const [pedido, setPedido] = useState({ clientes: true, fornecedores: false, endereco: false })
  const [baixando, setBaixando] = useState(false)

  async function baixar() {
    setBaixando(true)
    try {
      await exportarContatos(pedido)
      toast.success('Arquivo de contatos baixado.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setBaixando(false)
    }
  }

  if (integracoes && !integracoes.contatos) {
    return (
      <Cartao>
        <p>A exportação de contatos está desligada em Configurações.</p>
      </Cartao>
    )
  }

  return (
    <Cartao>
      <ResultadoConsulta consultar={quantosContatos}>
        {(quantos) => (
          <div className="flex flex-col items-start gap-3">
            <p className="text-sm text-texto-suave">
              Gera um arquivo .vcf para importar na agenda do celular. Leva nome, telefone e e-mail; nunca o CPF. Só
              cadastros ativos com telefone ou e-mail. A exportação fica registrada na Auditoria.
            </p>
            <CaixaMarcar
              rotulo={`Clientes (${quantos.clientes})`}
              checked={pedido.clientes}
              onChange={(evento) => setPedido({ ...pedido, clientes: evento.target.checked })}
            />
            <CaixaMarcar
              rotulo={`Fornecedores (${quantos.fornecedores})`}
              checked={pedido.fornecedores}
              onChange={(evento) => setPedido({ ...pedido, fornecedores: evento.target.checked })}
            />
            <CaixaMarcar
              rotulo="Incluir o endereço"
              checked={pedido.endereco}
              onChange={(evento) => setPedido({ ...pedido, endereco: evento.target.checked })}
            />
            <Botao carregando={baixando} disabled={!pedido.clientes && !pedido.fornecedores} onClick={() => void baixar()}>
              <Download aria-hidden className="size-4" /> Baixar contatos
            </Botao>
          </div>
        )}
      </ResultadoConsulta>
    </Cartao>
  )
}
