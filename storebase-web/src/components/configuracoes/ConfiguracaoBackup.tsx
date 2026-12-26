import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { buscarBackup, fazerBackup, salvarBackup } from '../../services/backup'
import type { DiaSemana, ExecucaoBackup, SituacaoBackup } from '../../types'
import { descreverBackup } from '../../utils/backup'
import { formatarDataHora } from '../../utils/formatadores'
import { CopiaBackup } from './CopiaBackup'
import { TesteRestauracao } from './TesteRestauracao'
import { Botao, CaixaMarcar, Campo, type Coluna, Etiqueta, Tabela, Vazio } from '../ui'

const DIAS: [DiaSemana, string][] = [
  ['MONDAY', 'Seg'],
  ['TUESDAY', 'Ter'],
  ['WEDNESDAY', 'Qua'],
  ['THURSDAY', 'Qui'],
  ['FRIDAY', 'Sex'],
  ['SATURDAY', 'Sáb'],
  ['SUNDAY', 'Dom'],
]

const COLUNAS: Coluna<ExecucaoBackup>[] = [
  { titulo: 'Quando', celula: ({ inicio }) => formatarDataHora(inicio) },
  { titulo: 'Como', celula: ({ automatico, funcionario }) => (automatico ? 'Automático' : funcionario) },
  {
    titulo: 'Resultado',
    celula: ({ sucesso }) => (
      <Etiqueta tom={sucesso ? 'sucesso' : 'erro'}>{sucesso ? 'Feito' : 'Falhou'}</Etiqueta>
    ),
  },
  {
    titulo: 'Arquivo ou motivo',
    celula: ({ sucesso, arquivo, erro, tamanho, copia, copiaErro }) => (
      <span className="break-all">
        {sucesso ? `${arquivo} (${((tamanho ?? 0) / 1_048_576).toFixed(1)} MB)` : erro}
        {copia && <span className="block text-texto-suave">Segunda cópia: {copia}</span>}
        {copiaErro && <span className="block text-erro-texto">Segunda cópia falhou: {copiaErro}</span>}
      </span>
    ),
  },
]

export function ConfiguracaoBackup({ inicial }: { inicial: SituacaoBackup }) {
  const [situacao, setSituacao] = useState(inicial)
  const [dados, setDados] = useState({ ...inicial.configuracao, hora: inicial.configuracao.hora.slice(0, 5) })
  const [salvando, setSalvando] = useState(false)
  const [fazendo, setFazendo] = useState(false)
  const marcarSalvo = useNaoSalvo(dados)

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      setSituacao(await salvarBackup(dados))
      marcarSalvo()
      toast.success('Backup configurado.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  async function agora() {
    setFazendo(true)
    try {
      setSituacao(await fazerBackup())
      toast.success('Backup feito.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setFazendo(false)
    }
  }

  const { tom, texto } = descreverBackup(situacao)

  return (
    <div className="flex flex-col gap-4">
      <p role="status" className={`rounded-lg px-4 py-3 text-sm font-medium ${tom}`}>
        {texto}
      </p>
      <form onSubmit={(evento) => void salvar(evento)} className="flex flex-col items-start gap-3">
        <CaixaMarcar
          rotulo="Fazer backup automático"
          dica="Do banco inteiro, com todas as empresas. Só roda com este computador ligado; se perder a hora, faz ao ligar."
          checked={dados.ligado}
          onChange={(evento) => setDados({ ...dados, ligado: evento.target.checked })}
        />
        <fieldset>
          <legend className="text-sm font-medium">Dias</legend>
          <div className="flex flex-wrap gap-x-4">
            {DIAS.map(([dia, nome]) => (
              <CaixaMarcar
                key={dia}
                rotulo={nome}
                checked={dados.dias.includes(dia)}
                onChange={(evento) =>
                  setDados({
                    ...dados,
                    dias: evento.target.checked
                      ? [...dados.dias, dia]
                      : dados.dias.filter((outro) => outro !== dia),
                  })
                }
              />
            ))}
          </div>
        </fieldset>
        <div className="flex flex-wrap gap-4">
          <Campo
            rotulo="Hora"
            type="time"
            required
            value={dados.hora}
            onChange={(evento) => setDados({ ...dados, hora: evento.target.value })}
          />
          <Campo
            rotulo="Quantos guardar"
            type="number"
            min={1}
            max={365}
            required
            value={Number.isNaN(dados.manter) ? '' : dados.manter}
            onChange={(evento) => setDados({ ...dados, manter: evento.target.valueAsNumber })}
          />
        </div>
        <div className="w-full">
          <Campo
            rotulo="Pasta no computador do servidor"
            maxLength={500}
            placeholder="Em branco: a pasta backups do sistema"
            dica={`Hoje: ${situacao.pasta}. Prefira um HD externo ou outro disco, e guarde em lugar seguro: o arquivo tem os dados dos clientes.`}
            value={dados.pasta}
            onChange={(evento) => setDados({ ...dados, pasta: evento.target.value })}
          />
        </div>
        <div className="flex flex-wrap gap-2">
          <Botao type="submit" carregando={salvando}>
            Salvar
          </Botao>
          <Botao variante="secundario" carregando={fazendo} onClick={() => void agora()}>
            Fazer backup agora
          </Botao>
        </div>
        <p className="text-sm text-texto-suave">
          Os mais antigos que passam da quantidade são apagados. Só os feitos aqui: os do scripts\backup.ps1 ficam.
        </p>
      </form>
      <CopiaBackup situacao={situacao} aoSalvar={setSituacao} />
      <Tabela
        legenda="Últimos backups"
        colunas={COLUNAS}
        linhas={situacao.execucoes}
        chave={({ id }) => id}
        vazio={<Vazio titulo="Nenhum backup feito por aqui ainda" />}
      />
      <TesteRestauracao aoTestar={() => void buscarBackup().then(setSituacao, () => {})} />
    </div>
  )
}
