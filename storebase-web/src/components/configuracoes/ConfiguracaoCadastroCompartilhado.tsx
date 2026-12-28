import { useState } from 'react'
import { toast } from 'sonner'
import { separarCadastro } from '../../services/cadastroCompartilhado'
import type { ConfiguracaoCadastro, TipoCadastro } from '../../types/cadastro'
import { CaixaMarcar, Confirmacao } from '../ui'
import { ConferenciaCadastroUnico } from './ConferenciaCadastroUnico'

/** Marcada, cada empresa tem o seu cadastro. Desmarcar passa pela conferência antes de juntar. */
export function ConfiguracaoCadastroCompartilhado({ inicial }: { inicial: ConfiguracaoCadastro }) {
  const [configuracao, setConfiguracao] = useState(inicial)
  const [conferindo, setConferindo] = useState<TipoCadastro>()
  const [separando, setSeparando] = useState<TipoCadastro>()
  const [ocupado, setOcupado] = useState(false)
  const umaSo = configuracao.empresas < 2

  function marcar(tipo: TipoCadastro, porEmpresa: boolean) {
    setConfiguracao((atual) =>
      tipo === 'PRODUTO' ? { ...atual, produtoPorEmpresa: porEmpresa } : { ...atual, clientePorEmpresa: porEmpresa },
    )
  }

  async function separar() {
    setOcupado(true)
    try {
      await separarCadastro(separando!)
      marcar(separando!, true)
      toast.success('Cada empresa voltou a ter o seu cadastro.')
      setSeparando(undefined)
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  return (
    <div className="flex flex-col gap-3">
      <CaixaMarcar
        rotulo="Produto por empresa"
        dica="Marcado: cada empresa tem os próprios produtos. Desmarcado: nome, código, foto e dados fiscais são os mesmos em todas; estoque, custo, preço e localização continuam de cada uma. Kits continuam por empresa."
        checked={configuracao.produtoPorEmpresa}
        onChange={(evento) => (evento.target.checked ? setSeparando : setConferindo)('PRODUTO')}
      />
      <CaixaMarcar
        rotulo="Cliente por empresa"
        dica="Marcado: cada empresa tem os próprios clientes. Desmarcado: o cadastro e os endereços são os mesmos em todas; crédito, limite, grupo, observações e histórico continuam de cada uma."
        checked={configuracao.clientePorEmpresa}
        onChange={(evento) => (evento.target.checked ? setSeparando : setConferindo)('CLIENTE')}
      />
      {umaSo && (
        <p className="text-sm text-texto-suave">
          Há uma empresa só. A escolha passa a valer quando você criar outra em Empresas.
        </p>
      )}

      {conferindo && (
        <ConferenciaCadastroUnico
          tipo={conferindo}
          aoFechar={() => setConferindo(undefined)}
          aoUnificar={() => {
            marcar(conferindo, false)
            setConferindo(undefined)
          }}
        />
      )}
      <Confirmacao
        aberto={separando !== undefined}
        titulo="Voltar a ter um cadastro por empresa?"
        mensagem="Nada é apagado: cada empresa fica com a cópia que tem hoje. Daqui em diante, mudar numa não muda nas outras."
        textoConfirmar="Separar"
        carregando={ocupado}
        aoConfirmar={() => void separar()}
        aoCancelar={() => setSeparando(undefined)}
      />
    </div>
  )
}
