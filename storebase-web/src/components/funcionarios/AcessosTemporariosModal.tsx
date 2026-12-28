import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { encerrarAcesso, liberarAcesso, listarAcessos } from '../../services/acessos'
import type { CodigoTela, Funcionario } from '../../types'
import { formatarDataHora } from '../../utils/formatadores'
import { GRUPOS_TELAS, nomeDaTela } from '../../utils/telas'
import { Botao, Campo, Etiqueta, Modal, Selecao } from '../ui'

const TEMPOS = [
  { valor: '30', texto: '30 minutos' },
  { valor: '60', texto: '1 hora' },
  { valor: '120', texto: '2 horas' },
  { valor: '240', texto: '4 horas' },
  { valor: '480', texto: '8 horas' },
  { valor: '1440', texto: '1 dia' },
  { valor: '10080', texto: '7 dias' },
]

/** A central de liberações e o chat não se emprestam: o servidor recusa. */
const NAO_EMPRESTA: CodigoTela[] = ['LIBERACOES', 'CHAT']

/** Empresta uma tela a alguém por um tempo. Fecha sozinha, e fica na Auditoria. */
export function AcessosTemporariosModal({
  funcionarios,
  aoFechar,
}: {
  funcionarios: Funcionario[]
  aoFechar: () => void
}) {
  const idForm = useId()
  const { dados: acessos, recarregar } = useConsulta(listarAcessos)
  const [funcionarioId, setFuncionarioId] = useState('')
  const [tela, setTela] = useState('')
  const [minutos, setMinutos] = useState('60')
  const [motivo, setMotivo] = useState('')
  const [salvando, setSalvando] = useState(false)

  const escolhido = funcionarios.find(({ id }) => String(id) === funcionarioId)
  // Só o que a pessoa ainda não tem.
  const telas = GRUPOS_TELAS.flatMap(({ telas: doGrupo }) => doGrupo).filter(
    ([codigo]) => !NAO_EMPRESTA.includes(codigo) && !escolhido?.telas.includes(codigo),
  )

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await liberarAcesso({
        funcionarioId: Number(funcionarioId),
        tela: tela as CodigoTela,
        minutos: Number(minutos),
        motivo: motivo.trim(),
      })
      toast.success('Acesso liberado.')
      setTela('')
      setMotivo('')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  async function encerrar(id: number) {
    try {
      await encerrarAcesso(id)
      toast.success('Acesso encerrado.')
    } catch {
      // O http.ts já mostrou o aviso.
    }
    recarregar()
  }

  return (
    <Modal
      aberto
      titulo="Acesso temporário a uma tela"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Fechar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando} disabled={!funcionarioId || !tela || !motivo.trim()}>
            Liberar
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <p className="text-sm text-texto-suave">
          A tela fecha sozinha no fim do tempo, e a pessoa é avisada 5 minutos antes. O menu dela muda em até 30
          segundos.
        </p>
        <Selecao
          rotulo="Funcionário"
          textoVazio="Escolha"
          opcoes={funcionarios
            .filter(({ ativo, cargo }) => ativo && cargo !== 'ADMINISTRADOR')
            .map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
          value={funcionarioId}
          onChange={(evento) => {
            setFuncionarioId(evento.target.value)
            setTela('')
          }}
        />
        <div className="grid gap-4 sm:grid-cols-2">
          <Selecao
            rotulo="Tela"
            textoVazio="Escolha"
            opcoes={telas.map(([codigo, nome]) => ({ valor: codigo, texto: nome }))}
            value={tela}
            onChange={(evento) => setTela(evento.target.value)}
          />
          <Selecao rotulo="Por quanto tempo" opcoes={TEMPOS} value={minutos} onChange={(e) => setMinutos(e.target.value)} />
        </div>
        <Campo rotulo="Motivo" maxLength={255} value={motivo} onChange={(e) => setMotivo(e.target.value)} />
      </form>
      {!!acessos?.length && (
        <ul className="mt-4 max-h-60 divide-y divide-borda overflow-y-auto border-t border-borda text-sm">
          {acessos.map((acesso) => (
            <li key={acesso.id} className="flex items-center justify-between gap-3 py-2">
              <span>
                <span className="font-medium">{acesso.funcionario}</span>: {nomeDaTela(acesso.tela)}
                <span className="block text-texto-suave">
                  {formatarDataHora(acesso.inicio)} até {formatarDataHora(acesso.encerradoEm ?? acesso.fim)}, por{' '}
                  {acesso.liberadoPor}. {acesso.motivo}
                </span>
              </span>
              {acesso.valendo ? (
                <Botao variante="secundario" onClick={() => void encerrar(acesso.id)}>
                  Encerrar
                </Botao>
              ) : (
                <Etiqueta tom="info">Encerrado</Etiqueta>
              )}
            </li>
          ))}
        </ul>
      )}
    </Modal>
  )
}
