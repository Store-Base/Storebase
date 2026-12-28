import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { regrasDeComissao, salvarRegrasDeComissao } from '../../services/comissoes'
import type { RegrasComissao } from '../../types'
import { Botao, Campo, Cartao, Vazio } from '../ui'

/** Percentual de cada profissional e, se quiser, um próprio por serviço. */
export function Percentuais() {
  const { dados, falhou, recarregar } = useConsulta(regrasDeComissao)
  if (falhou) {
    return (
      <Vazio
        titulo="Não foi possível carregar os percentuais"
        acao={
          <Botao variante="secundario" onClick={recarregar}>
            Tentar novamente
          </Botao>
        }
      />
    )
  }
  return dados ? <Formulario regras={dados} /> : null
}

function Formulario({ regras }: { regras: RegrasComissao }) {
  const [pessoas, setPessoas] = useState(() =>
    regras.profissionais.map((p) => ({
      ...p,
      servico: String(p.percentualServico),
      peca: String(p.percentualPeca),
    })),
  )
  const [servicos, setServicos] = useState(() =>
    regras.servicos.map((s) => ({ ...s, texto: String(s.percentual ?? '') })),
  )
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarRegrasDeComissao({
        profissionais: pessoas.map(({ usuarioId, profissional, servico, peca }) => ({
          usuarioId,
          profissional,
          percentualServico: Number(servico),
          percentualPeca: Number(peca),
        })),
        servicos: servicos.map(({ servicoId, servico, texto }) => ({
          servicoId,
          servico,
          percentual: texto === '' ? null : Number(texto),
        })),
      })
      toast.success('Percentuais salvos.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const percentual = { type: 'number', min: 0, max: 100, step: '0.01' } as const

  return (
    <form onSubmit={enviar} className="flex flex-col gap-4">
      <Cartao titulo="Por profissional">
        <ul className="flex flex-col gap-3">
          {pessoas.map((pessoa, i) => (
            <li key={pessoa.usuarioId} className="grid items-end gap-3 sm:grid-cols-[1fr_12rem_12rem]">
              <span className="font-medium">{pessoa.profissional}</span>
              {(['servico', 'peca'] as const).map((campo) => (
                <Campo
                  key={campo}
                  rotulo={campo === 'servico' ? 'Serviços (%)' : 'Peças (%)'}
                  aria-label={`${campo === 'servico' ? 'Serviços' : 'Peças'} (%) de ${pessoa.profissional}`}
                  {...percentual}
                  value={pessoa[campo]}
                  onChange={(e) =>
                    setPessoas((a) => a.map((p, j) => (j === i ? { ...p, [campo]: e.target.value } : p)))
                  }
                />
              ))}
            </li>
          ))}
        </ul>
      </Cartao>
      {servicos.length > 0 && (
        <Cartao titulo="Percentual próprio por serviço">
          <p className="mb-3 text-sm text-texto-suave">Vazio, vale o percentual do profissional.</p>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {servicos.map((servico, i) => (
              <Campo
                key={servico.servicoId}
                rotulo={`${servico.servico} (%)`}
                {...percentual}
                value={servico.texto}
                onChange={(e) =>
                  setServicos((a) => a.map((s, j) => (j === i ? { ...s, texto: e.target.value } : s)))
                }
              />
            ))}
          </div>
        </Cartao>
      )}
      <div>
        <Botao type="submit" carregando={salvando}>
          Salvar percentuais
        </Botao>
      </div>
    </form>
  )
}
