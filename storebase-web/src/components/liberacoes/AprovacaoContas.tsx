import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { listarFuncionarios } from '../../services/funcionarios'
import { buscarAprovacaoDeContas, salvarLimiteDeAprovacao, salvarRegraDeAprovacao } from '../../services/liberacoes'
import type { RegrasAprovacao } from '../../types'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, Campo, CaixaMarcar, Cartao, Carregando, Selecao } from '../ui'

const paraNumero = (texto: string): number | null => (texto.trim() === '' ? null : Number(texto.replace(',', '.')))

/** A partir de quanto uma conta a pagar lançada espera aprovação antes de poder ser paga. */
export function AprovacaoContas() {
  const { ultimosDados, recarregar } = useConsulta(buscarAprovacaoDeContas)
  return ultimosDados ? <Formulario regras={ultimosDados} recarregar={recarregar} /> : <Carregando />
}

function Formulario({ regras, recarregar }: { regras: RegrasAprovacao; recarregar: () => void }) {
  const { ultimosDados: funcionarios } = useConsulta(listarFuncionarios)
  const [limite, setLimite] = useState(regras.geral.limite === null ? '' : String(regras.geral.limite))
  const [propria, setPropria] = useState(regras.geral.propriaProibida)
  const [id, setId] = useState('')
  const [dela, setDela] = useState('')
  const [salvando, setSalvando] = useState(false)

  async function gravar(acao: () => Promise<void>, mensagem: string) {
    setSalvando(true)
    try {
      await acao()
      toast.success(mensagem)
      setId('')
      setDela('')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  function salvar(evento: FormEvent) {
    evento.preventDefault()
    void gravar(
      () => salvarRegraDeAprovacao({ limite: paraNumero(limite), propriaProibida: propria }),
      'Regra salva.',
    )
  }

  return (
    <Cartao>
      <div className="flex flex-col gap-4">
        <h3 className="text-sm font-semibold">Contas a pagar com aprovação</h3>
        <form onSubmit={salvar} noValidate className="flex flex-col gap-4">
          <Campo
            rotulo="Precisa de aprovação acima de (R$)"
            dica="Vazio: nenhuma conta precisa. Vale para a conta lançada à mão e a gerada pela entrada."
            inputMode="decimal"
            value={limite}
            onChange={(evento) => setLimite(evento.target.value)}
          />
          <CaixaMarcar
            rotulo="Quem lançou a conta não pode aprovar"
            checked={propria}
            onChange={(evento) => setPropria(evento.target.checked)}
          />
          <div>
            <Botao type="submit" carregando={salvando}>
              Salvar aprovação
            </Botao>
          </div>
        </form>
        <Selecao
          rotulo="Limite diferente para uma pessoa"
          textoVazio="Escolha"
          opcoes={(funcionarios ?? [])
            .filter((funcionario) => funcionario.ativo && funcionario.cargo !== 'ADMINISTRADOR')
            .map((funcionario) => ({ valor: String(funcionario.id), texto: funcionario.nome }))}
          value={id}
          onChange={(evento) => {
            setId(evento.target.value)
            const atual = regras.pessoas.find((p) => String(p.funcionarioId) === evento.target.value)
            setDela(atual ? String(atual.limite) : '')
          }}
        />
        {id && (
          <div className="flex flex-wrap items-end gap-4">
            <Campo
              rotulo="Lança sem aprovação até (R$)"
              inputMode="decimal"
              value={dela}
              onChange={(evento) => setDela(evento.target.value)}
            />
            <Botao
              carregando={salvando}
              disabled={dela.trim() === ''}
              onClick={() => void gravar(() => salvarLimiteDeAprovacao(Number(id), paraNumero(dela)), 'Limite salvo.')}
            >
              Salvar limite
            </Botao>
          </div>
        )}
        <ul className="divide-y divide-borda text-sm">
          {regras.pessoas.map((pessoa) => (
            <li key={pessoa.funcionarioId} className="flex flex-wrap items-center justify-between gap-2 py-2">
              <span>
                <span className="font-medium">{pessoa.nome}</span>: até {formatarMoeda(pessoa.limite)}
              </span>
              <Botao
                variante="discreto"
                onClick={() =>
                  void gravar(() => salvarLimiteDeAprovacao(pessoa.funcionarioId, null), 'Voltou ao limite da empresa.')
                }
              >
                Voltar ao geral
              </Botao>
            </li>
          ))}
        </ul>
      </div>
    </Cartao>
  )
}
