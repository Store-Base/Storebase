import { useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarConfiguracaoAutorizacao } from '../../services/autorizacoes'
import type { ConfiguracaoAutorizacao, Funcionario } from '../../types'
import { Botao, CaixaMarcar } from '../ui'

const ACOES: [keyof Omit<ConfiguracaoAutorizacao, 'autorizadores'>, string, string][] = [
  [
    'desconto',
    'Liberar desconto acima do limite da categoria',
    'Desligado, o limite bloqueia a venda.',
  ],
  [
    'cancelarVenda',
    'Deixar quem vende cancelar venda registrada',
    'Desligado, só o administrador cancela. O administrador nunca precisa da senha.',
  ],
  [
    'cancelarItem',
    'Pedir a senha para retirar um item da venda',
    'Vale na Nova Venda e no PDV.',
  ],
  [
    'descartarVenda',
    'Pedir a senha para cancelar uma venda não finalizada',
    'Cancelar a venda aberta no PDV ou descartar uma venda em espera.',
  ],
]

export function ConfiguracaoSenhaGerente({
  inicial,
  funcionarios,
}: {
  inicial: ConfiguracaoAutorizacao
  funcionarios: Funcionario[]
}) {
  const [configuracao, setConfiguracao] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo(configuracao)
  const outros = funcionarios.filter(({ cargo, ativo }) => cargo !== 'ADMINISTRADOR' && ativo)

  async function salvar() {
    setSalvando(true)
    try {
      const gravada = await salvarConfiguracaoAutorizacao(configuracao)
      setConfiguracao(gravada)
      marcarSalvo(gravada)
      toast.success('Configuração salva.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <div className="flex flex-col gap-3">
      {ACOES.map(([chave, rotulo, dica]) => (
        <CaixaMarcar
          key={chave}
          rotulo={rotulo}
          dica={dica}
          checked={configuracao[chave]}
          onChange={(evento) =>
            setConfiguracao({ ...configuracao, [chave]: evento.target.checked })
          }
        />
      ))}
      <fieldset>
        <legend className="text-sm font-semibold">Quem pode autorizar</legend>
        <p className="text-sm text-texto-suave">Os administradores sempre podem.</p>
        {outros.map(({ id, nome }) => (
          <div key={id}>
            <CaixaMarcar
              rotulo={nome}
              checked={configuracao.autorizadores.includes(id)}
              onChange={(evento) =>
                setConfiguracao({
                  ...configuracao,
                  autorizadores: evento.target.checked
                    ? [...configuracao.autorizadores, id]
                    : configuracao.autorizadores.filter((outro) => outro !== id),
                })
              }
            />
          </div>
        ))}
      </fieldset>
      <div>
        <Botao carregando={salvando} onClick={() => void salvar()}>
          Salvar
        </Botao>
      </div>
    </div>
  )
}
