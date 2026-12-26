import { CalendarPlus, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import {
  AreaTexto,
  Botao,
  Campo,
  Carregando,
  Cartao,
  Confirmacao,
  Etiqueta,
  Modal,
  Vazio,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import {
  agendarNovidadeFiscal,
  anotarNovidadeFiscal,
  excluirNovidadeFiscal,
  listarNovidadesFiscais,
} from '../services/simuladores'
import type { NovidadeFiscal } from '../types/simulador'
import { formatarData } from '../utils/formatadores'
import { formatarQuantidade } from '../utils/quantidade'

export default function NovidadesFiscais() {
  const { dados, ultimosDados, falhou, recarregar } = useConsulta(listarNovidadesFiscais)
  const { pode } = useAcesso()
  const [anotando, setAnotando] = useState(false)
  const [excluir, setExcluir] = useState<NovidadeFiscal>()
  const [ocupado, setOcupado] = useState<number>()
  const novidades = dados ?? ultimosDados

  if (!novidades) return falhou ? <Vazio titulo="Não foi possível carregar as novidades" /> : <Carregando />

  async function fazer(id: number, acao: () => Promise<void>, aviso: string) {
    setOcupado(id)
    try {
      await acao()
      toast.success(aviso)
      recarregar()
    } catch {
      // O http.ts já avisou.
    }
    setOcupado(undefined)
    setExcluir(undefined)
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-center justify-between gap-3">
          <p className="max-w-3xl text-sm text-texto-suave">
            A lista vem com o sistema e é atualizada a cada versão: nada é buscado sozinho na internet. A lei pode ter
            mudado depois da data de conferência; confirme na fonte e com o contador.
          </p>
          <Botao variante="secundario" onClick={() => setAnotando(true)}>
            Anotar uma novidade
          </Botao>
        </div>
      </Cartao>
      {novidades.map((n) => (
        <Cartao
          key={n.id}
          titulo={n.titulo}
          acoes={
            <Etiqueta tom={n.daEmpresa ? 'neutro' : n.oficial ? 'sucesso' : 'aviso'}>
              {n.daEmpresa ? 'Anotação da empresa' : n.oficial ? 'Fonte oficial' : 'Fonte não oficial'}
            </Etiqueta>
          }
        >
          <p className="text-sm">{n.resumo}</p>
          <p className="mt-2 text-sm text-texto-suave">
            {n.vigencia && `Vale a partir de ${formatarData(n.vigencia)}. `}
            Fonte:{' '}
            {n.url ? (
              <a className="text-destaque underline" href={n.url} target="_blank" rel="noreferrer">
                {n.fonte}
              </a>
            ) : (
              n.fonte
            )}
            {n.conferidoEm && ` (${n.daEmpresa ? 'anotado' : 'conferido'} em ${formatarData(n.conferidoEm)})`}
          </p>
          {n.afetados.length > 0 && (
            <div className="mt-3">
              <p className="text-sm font-medium">Cadastros para olhar</p>
              <ul className="flex flex-wrap gap-x-4 text-sm">
                {n.afetados.map((a) => (
                  <li key={a.codigo}>
                    {pode(a.caminho) ? (
                      <Link className="text-destaque underline" to={a.caminho}>
                        {a.nome}
                      </Link>
                    ) : (
                      a.nome
                    )}
                    {a.quantidade !== null && `: ${formatarQuantidade(a.quantidade)}`}
                  </li>
                ))}
              </ul>
            </div>
          )}
          <div className="mt-3 flex flex-wrap items-center gap-3">
            {n.prazo && (
              <span className="text-sm font-medium">
                Prazo sugerido: {formatarData(n.prazo)}, {n.prazoTitulo}
              </span>
            )}
            {n.prazo &&
              (n.naAgenda ? (
                <Etiqueta tom="info">Na Agenda</Etiqueta>
              ) : (
                pode('/agenda') && (
                  <Botao
                    variante="secundario"
                    carregando={ocupado === n.id}
                    onClick={() => void fazer(n.id, () => agendarNovidadeFiscal(n.id), 'Prazo posto na sua Agenda.')}
                  >
                    <CalendarPlus aria-hidden className="size-4" /> Pôr prazo na Agenda
                  </Botao>
                )
              ))}
            {n.daEmpresa && (
              <Botao variante="discreto" onClick={() => setExcluir(n)}>
                <Trash2 aria-hidden className="size-4" /> Excluir
              </Botao>
            )}
          </div>
        </Cartao>
      ))}
      {anotando && (
        <Anotacao
          aoFechar={() => setAnotando(false)}
          aoSalvar={() => {
            setAnotando(false)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={excluir !== undefined}
        titulo="Excluir anotação"
        mensagem={`Excluir "${excluir?.titulo}"?`}
        textoConfirmar="Excluir"
        perigo
        carregando={ocupado !== undefined}
        aoConfirmar={() => void fazer(excluir!.id, () => excluirNovidadeFiscal(excluir!.id), 'Anotação excluída.')}
        aoCancelar={() => setExcluir(undefined)}
      />
    </div>
  )
}

function Anotacao({ aoFechar, aoSalvar }: { aoFechar: () => void; aoSalvar: () => void }) {
  const [titulo, setTitulo] = useState('')
  const [resumo, setResumo] = useState('')
  const [fonte, setFonte] = useState('')
  const [url, setUrl] = useState('')
  const [vigencia, setVigencia] = useState('')
  const [prazo, setPrazo] = useState('')
  const [salvando, setSalvando] = useState(false)

  async function salvar() {
    setSalvando(true)
    try {
      await anotarNovidadeFiscal({
        titulo,
        resumo,
        fonte,
        url: url || null,
        vigencia: vigencia || null,
        prazo: prazo || null,
      })
      toast.success('Novidade anotada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo="Anotar uma novidade"
      aoFechar={aoFechar}
      rodape={
        <Botao
          carregando={salvando}
          disabled={!titulo.trim() || !resumo.trim() || !fonte.trim()}
          onClick={() => void salvar()}
        >
          Salvar
        </Botao>
      }
    >
      <div className="flex flex-col gap-3">
        <Campo rotulo="Título" required maxLength={160} value={titulo} onChange={(e) => setTitulo(e.target.value)} />
        <AreaTexto rotulo="O que mudou" required maxLength={600} value={resumo} onChange={(e) => setResumo(e.target.value)} />
        <Campo rotulo="Fonte" required maxLength={200} value={fonte} onChange={(e) => setFonte(e.target.value)} />
        <Campo rotulo="Endereço da fonte" type="url" value={url} onChange={(e) => setUrl(e.target.value)} />
        <Campo rotulo="Vale a partir de" type="date" value={vigencia} onChange={(e) => setVigencia(e.target.value)} />
        <Campo rotulo="Prazo para providenciar" type="date" value={prazo} onChange={(e) => setPrazo(e.target.value)} />
      </div>
    </Modal>
  )
}
