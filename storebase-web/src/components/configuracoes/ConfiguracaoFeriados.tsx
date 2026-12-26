import { RefreshCw, Trash2 } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { atualizarFeriados, cadastrarFeriado, excluirFeriado, salvarVencimentos } from '../../services/integracoes'
import type { CalendarioFeriados } from '../../types/integracoes'
import { formatarData } from '../../utils/formatadores'
import { Botao, BotaoIcone, CaixaMarcar, Campo } from '../ui'

export function ConfiguracaoFeriados({ inicial }: { inicial: CalendarioFeriados }) {
  const [calendario, setCalendario] = useState(inicial)
  const [novo, setNovo] = useState({ data: '', nome: '', todoAno: true })
  const [ocupado, setOcupado] = useState(false)
  useNaoSalvo(novo)
  const { configuracao, anos, locais } = calendario

  async function fazer(acao: () => Promise<CalendarioFeriados>, mensagem: string) {
    setOcupado(true)
    try {
      setCalendario(await acao())
      toast.success(mensagem)
      return true
    } catch {
      // O http.ts já mostrou o aviso.
      return false
    } finally {
      setOcupado(false)
    }
  }

  async function cadastrar(evento: FormEvent) {
    evento.preventDefault()
    if (await fazer(() => cadastrarFeriado(novo), 'Feriado cadastrado.')) {
      setNovo({ data: '', nome: '', todoAno: true })
    }
  }

  return (
    <div className="flex flex-col items-start gap-4 text-sm">
      <p>
        {anos.length
          ? `Feriados nacionais baixados: ${anos.join(', ')}.`
          : 'Os feriados nacionais ainda não foram baixados. Precisa de internet só para baixar.'}
      </p>
      <Botao variante="secundario" carregando={ocupado} onClick={() => void fazer(atualizarFeriados, 'Feriados atualizados.')}>
        <RefreshCw aria-hidden className="size-4" /> Baixar ou atualizar
      </Botao>

      <div>
        <CaixaMarcar
          rotulo="Passar o vencimento para o próximo dia útil"
          dica="Vale para contas novas desta empresa. As que já existem e as parcelas da entrada por nota não mudam."
          checked={configuracao.adiarVencimento}
          onChange={(evento) =>
            void fazer(() => salvarVencimentos({ ...configuracao, adiarVencimento: evento.target.checked }), 'Vencimentos salvos.')
          }
        />
        <CaixaMarcar
          rotulo="Contar Carnaval e Corpus Christi como dia sem banco"
          dica="Não são feriados nacionais por lei, mas a base consultada os inclui. Confira o calendário da sua cidade e do seu banco."
          checked={configuracao.carnaval}
          onChange={(evento) =>
            void fazer(() => salvarVencimentos({ ...configuracao, carnaval: evento.target.checked }), 'Vencimentos salvos.')
          }
        />
      </div>

      <div className="w-full border-t border-borda pt-4">
        <h3 className="font-semibold">Feriados estaduais e municipais desta empresa</h3>
        {locais.length === 0 ? (
          <p className="text-texto-suave">Nenhum cadastrado.</p>
        ) : (
          <ul className="divide-y divide-borda">
            {locais.map((feriado) => (
              <li key={feriado.id} className="flex items-center justify-between gap-2 py-1">
                <span>
                  {feriado.todoAno ? formatarData(feriado.data).slice(0, 5) : formatarData(feriado.data)} · {feriado.nome}
                </span>
                <BotaoIcone
                  icone={Trash2}
                  dica="Excluir"
                  alvo={feriado.nome}
                  onClick={() => void fazer(() => excluirFeriado(feriado.id!), 'Feriado excluído.')}
                />
              </li>
            ))}
          </ul>
        )}
      </div>

      <form onSubmit={(evento) => void cadastrar(evento)} className="flex flex-wrap items-end gap-3">
        <Campo rotulo="Data" type="date" required value={novo.data} onChange={(evento) => setNovo({ ...novo, data: evento.target.value })} />
        <Campo rotulo="Nome do feriado" required maxLength={80} value={novo.nome} onChange={(evento) => setNovo({ ...novo, nome: evento.target.value })} />
        <CaixaMarcar rotulo="Todo ano" checked={novo.todoAno} onChange={(evento) => setNovo({ ...novo, todoAno: evento.target.checked })} />
        <Botao type="submit" carregando={ocupado}>
          Cadastrar
        </Botao>
      </form>
    </div>
  )
}
