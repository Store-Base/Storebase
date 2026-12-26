import { Plus, Trophy } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { Botao, Campo, Carregando, Cartao, Confirmacao, Modal, Selecao, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { cadastrarMarco, excluirMarco, listarMarcos } from '../services/avisos'
import type { Marco, TipoMarco } from '../types/avisos'
import { formatarData, formatarMoeda } from '../utils/formatadores'

const TIPOS: Record<TipoMarco, string> = {
  VENDAS_VALOR: 'Total vendido (R$)',
  VENDAS_QUANTIDADE: 'Número de vendas',
  CLIENTES: 'Número de clientes',
  DATA: 'Uma data (aniversário da loja, por exemplo)',
}

const escrever = (tipo: TipoMarco, valor: number) =>
  tipo === 'VENDAS_VALOR' ? formatarMoeda(valor) : valor.toLocaleString('pt-BR')

/** Metas próprias que avisam uma vez, quando alcançadas, e ficam no histórico. */
export function Marcos() {
  const { dados, recarregar } = useConsulta(listarMarcos)
  const [criando, setCriando] = useState(false)
  const [excluindo, setExcluindo] = useState<Marco | null>(null)
  if (!dados) return <Carregando />

  const grupo = (titulo: string, lista: Marco[], vazio: string) => (
    <Cartao titulo={titulo}>
      {lista.length === 0 ? (
        <Vazio titulo={vazio} icone={Trophy} />
      ) : (
        <ul className="divide-y divide-borda">
          {lista.map((m) => (
            <li key={m.id} className="flex flex-wrap items-center gap-3 py-3">
              <div className="min-w-0 flex-1">
                <p className="font-medium">{m.nome}</p>
                <p className="text-sm text-texto-suave">
                  {m.tipo === 'DATA'
                    ? formatarData(m.data!)
                    : `${escrever(m.tipo, m.atual ?? 0)} de ${escrever(m.tipo, m.alvo ?? 0)}`}
                  {m.atingidoEm && ` · alcançado em ${formatarData(m.atingidoEm)}`}
                </p>
                {!m.atingidoEm && m.tipo !== 'DATA' && (
                  <progress
                    aria-label={`Andamento de ${m.nome}`}
                    className="h-2 w-full max-w-md accent-primaria"
                    max={m.alvo ?? 1}
                    value={Math.min(m.atual ?? 0, m.alvo ?? 1)}
                  />
                )}
              </div>
              <Botao variante="discreto" onClick={() => setExcluindo(m)}>
                Excluir
              </Botao>
            </li>
          ))}
        </ul>
      )}
    </Cartao>
  )

  return (
    <div className="flex flex-col gap-4">
      <div className="flex justify-end">
        <Botao onClick={() => setCriando(true)}>
          <Plus aria-hidden className="size-4" /> Novo marco
        </Botao>
      </div>
      {grupo('A alcançar', dados.filter((m) => !m.atingidoEm), 'Nenhum marco em andamento')}
      {grupo('Alcançados', dados.filter((m) => m.atingidoEm), 'Nenhum ainda')}
      {criando && (
        <Formulario
          aoFechar={() => setCriando(false)}
          aoSalvar={() => {
            setCriando(false)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={excluindo !== null}
        titulo="Excluir marco"
        mensagem={`Excluir o marco "${excluindo?.nome}"?`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setExcluindo(null)}
        aoConfirmar={() => {
          excluirMarco(excluindo!.id).then(
            () => {
              toast.success('Marco excluído.')
              setExcluindo(null)
              recarregar()
            },
            () => setExcluindo(null),
          )
        }}
      />
    </div>
  )
}

function Formulario({ aoFechar, aoSalvar }: { aoFechar: () => void; aoSalvar: () => void }) {
  const [nome, setNome] = useState('')
  const [tipo, setTipo] = useState<TipoMarco>('VENDAS_VALOR')
  const [alvo, setAlvo] = useState('')
  const [data, setData] = useState('')
  const [salvando, setSalvando] = useState(false)

  async function salvar(e: FormEvent) {
    e.preventDefault()
    setSalvando(true)
    try {
      await cadastrarMarco({
        nome,
        tipo,
        alvo: tipo === 'DATA' ? null : Number(alvo),
        data: tipo === 'DATA' ? data : null,
      })
      toast.success('Marco salvo.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal aberto titulo="Novo marco" aoFechar={aoFechar}>
      <form onSubmit={(e) => void salvar(e)} className="flex flex-col gap-3">
        <Campo rotulo="Nome" required maxLength={100} value={nome} onChange={(e) => setNome(e.target.value)} />
        <Selecao
          rotulo="O que mede"
          opcoes={Object.entries(TIPOS).map(([valor, texto]) => ({ valor, texto }))}
          value={tipo}
          onChange={(e) => setTipo(e.target.value as TipoMarco)}
        />
        {tipo === 'DATA' ? (
          <Campo rotulo="Data" type="date" required value={data} onChange={(e) => setData(e.target.value)} />
        ) : (
          <Campo
            rotulo="Meta"
            type="number"
            min={tipo === 'VENDAS_VALOR' ? '0.01' : '1'}
            step={tipo === 'VENDAS_VALOR' ? '0.01' : '1'}
            required
            value={alvo}
            onChange={(e) => setAlvo(e.target.value)}
          />
        )}
        <div className="flex justify-end">
          <Botao type="submit" carregando={salvando}>
            Salvar
          </Botao>
        </div>
      </form>
    </Modal>
  )
}
