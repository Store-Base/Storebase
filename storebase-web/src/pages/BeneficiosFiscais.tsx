import { Pencil, Plus, Trash2 } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Modal,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { excluirBeneficio, listarBeneficios, salvarBeneficio } from '../services/impostos'
import type { Beneficio, TipoBeneficio } from '../types/impostos'
import { formatarData } from '../utils/formatadores'
import { TIPOS_BENEFICIO, UFS } from '../utils/impostos'

const NOVO: Beneficio = {
  id: null,
  codigo: '',
  descricao: '',
  tipo: 'ISENCAO',
  uf: '',
  ncm: '',
  percentual: 0,
  baseLegal: '',
  inicio: '',
  fim: null,
}

export default function BeneficiosFiscais() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarBeneficios)
  const [editando, setEditando] = useState<Beneficio>()
  const [excluindo, setExcluindo] = useState<Beneficio>()

  async function excluir() {
    try {
      await excluirBeneficio(excluindo!.id!)
      toast.success('Benefício excluído.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setExcluindo(undefined)
    }
  }

  const colunas: Coluna<Beneficio>[] = [
    { titulo: 'Descrição', celula: ({ descricao }) => <span className="font-medium">{descricao}</span> },
    { titulo: 'Tipo', celula: ({ tipo }) => TIPOS_BENEFICIO[tipo] },
    { titulo: 'UF', celula: ({ uf }) => uf },
    { titulo: 'NCM', celula: ({ ncm }) => ncm || 'Todos' },
    { titulo: 'Código', celula: ({ codigo }) => codigo },
    { titulo: 'Base legal', celula: ({ baseLegal }) => baseLegal },
    {
      titulo: 'Validade',
      celula: ({ inicio, fim }) =>
        `${formatarData(inicio)} ${fim ? `a ${formatarData(fim)}` : 'em diante'}`,
    },
    {
      titulo: 'Ações',
      celula: (beneficio) => (
        <div className="flex gap-1">
          <BotaoIcone icone={Pencil} dica="Editar" alvo={beneficio.descricao} onClick={() => setEditando(beneficio)} />
          <BotaoIcone icone={Trash2} dica="Excluir" alvo={beneficio.descricao} onClick={() => setExcluindo(beneficio)} />
        </div>
      ),
    },
  ]

  return (
    <Cartao
      titulo="Benefícios fiscais"
      acoes={
        <Botao onClick={() => setEditando(NOVO)}>
          <Plus aria-hidden className="size-4" /> Novo benefício
        </Botao>
      }
    >
      <p className="mb-4 max-w-prose text-sm text-texto-suave">
        Cadastre o que a lei do estado dá, com a base legal e a validade. Eles aparecem na consulta
        tributária e na auditoria, e não mudam o cálculo do pedido de venda.
      </p>
      <TabelaPaginada
        legenda="Benefícios fiscais"
        colunas={colunas}
        linhas={dados ?? []}
        chave={({ id }) => id!}
        carregando={carregando}
        vazio={<Vazio titulo={falhou ? 'Não foi possível carregar' : 'Nenhum benefício cadastrado'} />}
      />
      {editando && (
        <Formulario
          inicial={editando}
          aoFechar={() => setEditando(undefined)}
          aoSalvar={() => {
            setEditando(undefined)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={Boolean(excluindo)}
        titulo="Excluir benefício"
        mensagem={`Excluir "${excluindo?.descricao}"?`}
        textoConfirmar="Excluir"
        perigo
        aoConfirmar={() => void excluir()}
        aoCancelar={() => setExcluindo(undefined)}
      />
    </Cartao>
  )
}

function Formulario({
  inicial,
  aoFechar,
  aoSalvar,
}: {
  inicial: Beneficio
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const [dados, setDados] = useState(inicial)
  const [percentual, setPercentual] = useState(inicial.percentual ? String(inicial.percentual) : '')
  const [ocupado, setOcupado] = useState(false)
  const comPercentual = dados.tipo === 'REDUCAO_BASE' || dados.tipo === 'CREDITO_PRESUMIDO'
  const campo = (nome: 'codigo' | 'descricao' | 'ncm' | 'baseLegal' | 'inicio' | 'fim') => ({
    value: dados[nome] ?? '',
    onChange: (evento: { target: { value: string } }) =>
      setDados({ ...dados, [nome]: evento.target.value }),
  })

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setOcupado(true)
    try {
      await salvarBeneficio({
        ...dados,
        fim: dados.fim || null,
        percentual: Number(percentual.replace(',', '.')) || 0,
      })
      toast.success('Benefício salvo.')
      aoSalvar()
    } catch {
      // O http.ts já mostrou o aviso.
      setOcupado(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={dados.id === null ? 'Novo benefício' : 'Editar benefício'}
      aoFechar={aoFechar}
    >
      <form onSubmit={salvar} className="grid gap-3 sm:grid-cols-2">
        <div className="sm:col-span-2">
          <Campo rotulo="Descrição" required maxLength={150} {...campo('descricao')} />
        </div>
        <Selecao
          rotulo="Tipo"
          opcoes={Object.entries(TIPOS_BENEFICIO).map(([valor, texto]) => ({ valor, texto }))}
          value={dados.tipo}
          onChange={(evento) => setDados({ ...dados, tipo: evento.target.value as TipoBeneficio })}
        />
        <Selecao
          rotulo="UF"
          required
          textoVazio="Escolha"
          opcoes={UFS.map((valor) => ({ valor, texto: valor }))}
          value={dados.uf}
          onChange={(evento) => setDados({ ...dados, uf: evento.target.value })}
        />
        <Campo rotulo="NCM" maxLength={10} dica="2 a 8 dígitos. Vazio: todos." {...campo('ncm')} />
        <Campo rotulo="Código (cBenef)" maxLength={10} {...campo('codigo')} />
        {comPercentual && (
          <Campo
            rotulo="Percentual"
            inputMode="decimal"
            required
            value={percentual}
            onChange={(evento) => setPercentual(evento.target.value)}
          />
        )}
        <div className="sm:col-span-2">
          <Campo rotulo="Base legal" required maxLength={200} {...campo('baseLegal')} />
        </div>
        <Campo rotulo="Vale a partir de" type="date" required {...campo('inicio')} />
        <Campo rotulo="Vale até" type="date" dica="Vazio: sem fim." {...campo('fim')} />
        <div className="flex justify-end gap-2 sm:col-span-2">
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" carregando={ocupado}>
            Salvar
          </Botao>
        </div>
      </form>
    </Modal>
  )
}
