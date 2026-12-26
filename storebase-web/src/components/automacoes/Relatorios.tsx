import { Plus } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import {
  buscarRelatoriosAgendados,
  excluirRelatorioAgendado,
  gerarRelatorioAgora,
  salvarRelatorioAgendado,
} from '../../services/avisos'
import type { Frequencia, PainelRelatorios, RelatorioAgendado } from '../../types/avisos'
import { Botao, CaixaMarcar, Campo, Carregando, Cartao, Confirmacao, Modal, Selecao, Tabela, Vazio } from '../ui'

const FREQUENCIAS: Record<Frequencia, string> = {
  DIARIO: 'Todo dia (o dia anterior)',
  SEMANAL: 'Toda semana (os últimos 7 dias)',
  MENSAL: 'Todo mês (o mês anterior)',
}
const DIAS_DA_SEMANA = ['Segunda', 'Terça', 'Quarta', 'Quinta', 'Sexta', 'Sábado', 'Domingo']

function quando(r: RelatorioAgendado): string {
  const dia =
    r.frequencia === 'DIARIO' ? 'Todo dia' : r.frequencia === 'SEMANAL' ? DIAS_DA_SEMANA[r.dia - 1] : `Dia ${r.dia}`
  return `${dia}, ${r.hora}h`
}

export function Relatorios() {
  const { dados, recarregar } = useConsulta(buscarRelatoriosAgendados)
  const [editando, setEditando] = useState<RelatorioAgendado | null>(null)
  const [excluindo, setExcluindo] = useState<RelatorioAgendado | null>(null)
  if (!dados) return <Carregando />

  const novo: RelatorioAgendado = {
    id: 0,
    nome: '',
    relatorio: dados.opcoes[0]?.relatorio ?? '',
    formato: 'PDF',
    pasta: '',
    frequencia: 'DIARIO',
    dia: 1,
    hora: 8,
    nomes: false,
    ligado: true,
    ultimoArquivo: null,
    ultimoErro: null,
  }

  return (
    <Cartao
      titulo="Relatórios gravados numa pasta"
      acoes={
        dados.administrador && (
          <Botao onClick={() => setEditando(novo)}>
            <Plus aria-hidden className="size-4" /> Novo
          </Botao>
        )
      }
    >
      <p className="mb-3 text-sm text-texto-suave">
        O arquivo sai no computador onde o sistema está ligado. O que ficou para trás com ele desligado sai quando ele
        volta. Só o administrador escolhe a pasta.
      </p>
      <Tabela
        legenda="Relatórios agendados"
        linhas={dados.relatorios}
        chave={(r) => r.id}
        vazio={<Vazio titulo="Nenhum relatório agendado" />}
        colunas={[
          { titulo: 'Nome', celula: (r) => r.nome },
          { titulo: 'Quando', celula: quando },
          { titulo: 'Formato', celula: (r) => (r.formato === 'PDF' ? 'PDF' : 'Planilha (CSV)') },
          {
            titulo: 'Último arquivo',
            celula: (r) =>
              r.ultimoErro ? (
                <span className="text-erro-texto">{r.ultimoErro}</span>
              ) : (
                <span className="break-all">{r.ultimoArquivo ?? 'Ainda não saiu'}</span>
              ),
          },
          { titulo: 'Situação', celula: (r) => (r.ligado ? 'Ligado' : 'Desligado') },
          {
            titulo: 'Ações',
            celula: (r) => (
              <div className="flex flex-wrap gap-1">
                <Botao
                  variante="secundario"
                  onClick={() => {
                    gerarRelatorioAgora(r.id).then(
                      (arquivo) => {
                        toast.success('Gravado.', { description: arquivo })
                        recarregar()
                      },
                      () => {},
                    )
                  }}
                >
                  Gerar agora
                </Botao>
                {dados.administrador && (
                  <>
                    <Botao variante="discreto" onClick={() => setEditando(r)}>
                      Alterar
                    </Botao>
                    <Botao variante="discreto" onClick={() => setExcluindo(r)}>
                      Excluir
                    </Botao>
                  </>
                )}
              </div>
            ),
          },
        ]}
      />
      {editando && (
        <Formulario
          inicial={editando}
          painel={dados}
          aoFechar={() => setEditando(null)}
          aoSalvar={() => {
            setEditando(null)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={excluindo !== null}
        titulo="Excluir relatório agendado"
        mensagem={`Excluir "${excluindo?.nome}"? Os arquivos já gravados ficam na pasta.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setExcluindo(null)}
        aoConfirmar={() => {
          excluirRelatorioAgendado(excluindo!.id).then(
            () => {
              toast.success('Excluído.')
              setExcluindo(null)
              recarregar()
            },
            () => setExcluindo(null),
          )
        }}
      />
    </Cartao>
  )
}

function Formulario({
  inicial,
  painel,
  aoFechar,
  aoSalvar,
}: {
  inicial: RelatorioAgendado
  painel: PainelRelatorios
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const [relatorio, setRelatorio] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const mudar = (parte: Partial<RelatorioAgendado>) => setRelatorio((atual) => ({ ...atual, ...parte }))

  async function salvar(e: FormEvent) {
    e.preventDefault()
    setSalvando(true)
    try {
      await salvarRelatorioAgendado(relatorio)
      toast.success('Agendamento salvo.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal aberto titulo={relatorio.id ? 'Alterar agendamento' : 'Novo agendamento'} aoFechar={aoFechar}>
      <form onSubmit={(e) => void salvar(e)} className="flex flex-col gap-3">
        <Campo rotulo="Nome" required maxLength={100} value={relatorio.nome} onChange={(e) => mudar({ nome: e.target.value })} />
        <Selecao
          rotulo="Relatório"
          opcoes={painel.opcoes.map((o) => ({ valor: o.relatorio, texto: o.titulo }))}
          value={relatorio.relatorio}
          onChange={(e) => mudar({ relatorio: e.target.value })}
        />
        <Selecao
          rotulo="Formato"
          opcoes={[
            { valor: 'PDF', texto: 'PDF' },
            { valor: 'PLANILHA', texto: 'Planilha (CSV)' },
          ]}
          value={relatorio.formato}
          onChange={(e) => mudar({ formato: e.target.value as RelatorioAgendado['formato'] })}
        />
        <Campo
          rotulo="Pasta"
          dica="Caminho completo de uma pasta que já existe, como C:\Relatorios."
          required
          maxLength={500}
          value={relatorio.pasta}
          onChange={(e) => mudar({ pasta: e.target.value })}
        />
        <Selecao
          rotulo="Frequência"
          opcoes={Object.entries(FREQUENCIAS).map(([valor, texto]) => ({ valor, texto }))}
          value={relatorio.frequencia}
          onChange={(e) => mudar({ frequencia: e.target.value as Frequencia, dia: 1 })}
        />
        {relatorio.frequencia === 'SEMANAL' && (
          <Selecao
            rotulo="Dia da semana"
            opcoes={DIAS_DA_SEMANA.map((texto, i) => ({ valor: String(i + 1), texto }))}
            value={String(relatorio.dia)}
            onChange={(e) => mudar({ dia: Number(e.target.value) })}
          />
        )}
        {relatorio.frequencia === 'MENSAL' && (
          <Campo
            rotulo="Dia do mês"
            type="number"
            min={1}
            max={28}
            required
            value={relatorio.dia}
            onChange={(e) => mudar({ dia: Number(e.target.value) })}
          />
        )}
        <Campo
          rotulo="Hora"
          type="number"
          min={0}
          max={23}
          required
          value={relatorio.hora}
          onChange={(e) => mudar({ hora: Number(e.target.value) })}
        />
        <CaixaMarcar rotulo="Incluir nomes de clientes" checked={relatorio.nomes} onChange={(e) => mudar({ nomes: e.target.checked })} />
        <CaixaMarcar rotulo="Ligado" checked={relatorio.ligado} onChange={(e) => mudar({ ligado: e.target.checked })} />
        <div className="flex justify-end">
          <Botao type="submit" carregando={salvando}>
            Salvar
          </Botao>
        </div>
      </form>
    </Modal>
  )
}
