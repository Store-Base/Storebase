import { useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { listarMudancas, voltarMudanca } from '../../services/desfazer'
import type { EntidadeAuditoria, MudancaConfiguracao } from '../../types'
import { formatarValorAuditoria, nomeCampo, NOME_ENTIDADE } from '../../utils/auditoria'
import { formatarDataHora } from '../../utils/formatadores'
import { Botao, Campo, Carregando, Modal, Vazio } from '../ui'

/** O nome que o servidor manda é o do registro; a maioria já é o da configuração. */
function nomeConfiguracao(texto: string): string {
  return NOME_ENTIDADE[texto as EntidadeAuditoria] ?? texto
}

/** Antes e agora de cada mudança nas configurações. Voltar pede o motivo e não muda o que já foi vendido. */
export function HistoricoConfiguracoes() {
  const { dados, carregando, recarregar } = useConsulta(listarMudancas)
  const [voltando, setVoltando] = useState<MudancaConfiguracao | null>(null)

  if (!dados) return carregando ? <Carregando /> : <Vazio titulo="Não foi possível carregar o histórico" />
  if (dados.length === 0) return <Vazio titulo="Nenhuma mudança registrada ainda" />

  return (
    <>
      <p className="mb-3 text-sm text-texto-suave">
        As 100 mudanças mais recentes desta empresa. Voltar não altera pedidos de venda já feitos.
      </p>
      <ul className="flex max-h-[32rem] flex-col gap-3 overflow-y-auto">
        {dados.map((mudanca) => (
          <li key={mudanca.id} className="rounded-md border border-borda p-3 text-sm">
            <p className="flex flex-wrap items-baseline justify-between gap-2">
              <span className="font-semibold">{nomeConfiguracao(mudanca.configuracao)}</span>
              <span className="text-texto-suave">
                {formatarDataHora(mudanca.data)}
                {mudanca.funcionario && ` · ${mudanca.funcionario}`}
              </span>
            </p>
            <ul className="mt-1">
              {mudanca.campos.map((campo) => (
                <li key={campo.campo} className="break-words">
                  <span className="font-medium">{nomeCampo(campo.campo)}:</span>{' '}
                  {campo.secreto ? (
                    'alterada'
                  ) : (
                    <>
                      antes {formatarValorAuditoria(campo.campo, campo.antes)}, depois{' '}
                      {formatarValorAuditoria(campo.campo, campo.depois)}
                    </>
                  )}
                </li>
              ))}
            </ul>
            {mudanca.motivo && <p className="mt-1 text-texto-suave">Motivo: {mudanca.motivo}</p>}
            {mudanca.podeVoltar && (
              <Botao variante="secundario" className="mt-2" onClick={() => setVoltando(mudanca)}>
                Voltar ao que era
              </Botao>
            )}
          </li>
        ))}
      </ul>
      {voltando && (
        <Voltar
          mudanca={voltando}
          aoFechar={() => setVoltando(null)}
          aoVoltar={() => {
            setVoltando(null)
            recarregar()
          }}
        />
      )}
    </>
  )
}

function Voltar({
  mudanca,
  aoFechar,
  aoVoltar,
}: {
  mudanca: MudancaConfiguracao
  aoFechar: () => void
  aoVoltar: () => void
}) {
  const [motivo, setMotivo] = useState('')
  const [salvando, setSalvando] = useState(false)

  async function confirmar() {
    setSalvando(true)
    try {
      await voltarMudanca(mudanca.id, motivo.trim())
      toast.success('A configuração voltou ao que era. Recarregue a página para ver nas outras telas.')
      aoVoltar()
    } catch {
      // O http.ts já mostrou o aviso.
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={`Voltar ${nomeConfiguracao(mudanca.configuracao)}`}
      aoFechar={aoFechar}
      largura="pequena"
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao disabled={!motivo.trim()} carregando={salvando} onClick={() => void confirmar()}>
            Voltar ao que era
          </Botao>
        </>
      }
    >
      <Campo rotulo="Motivo" maxLength={255} value={motivo} onChange={(evento) => setMotivo(evento.target.value)} />
    </Modal>
  )
}
