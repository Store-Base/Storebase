import { RotateCcw, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import {
  Botao,
  Campo,
  Cartao,
  type Coluna,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { listarLixeira, restaurar } from '../services/agenda'
import type { ItemLixeira } from '../types/agenda'
import { NOME_ENTIDADE } from '../utils/auditoria'
import { combinaComBusca } from '../utils/busca'
import { formatarDataHora } from '../utils/formatadores'

export function Lixeira() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarLixeira)
  const [busca, setBusca] = useState('')
  const [tipo, setTipo] = useState('')
  const [restaurando, setRestaurando] = useState<string>()
  const chave = ({ entidade, id }: ItemLixeira) => `${entidade}-${id}`

  async function voltar(item: ItemLixeira) {
    setRestaurando(chave(item))
    try {
      await restaurar(item)
      toast.success(`${NOME_ENTIDADE[item.entidade]} "${item.descricao}" voltou.`)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setRestaurando(undefined)
    }
  }

  const tipos = [...new Set((dados ?? []).map(({ entidade }) => entidade))]
  const encontrados = (dados ?? []).filter(
    (item) =>
      (!tipo || item.entidade === tipo) && combinaComBusca(busca, item.id, [item.descricao, item.quem]),
  )

  const colunas: Coluna<ItemLixeira>[] = [
    { titulo: 'Tipo', celula: ({ entidade }) => NOME_ENTIDADE[entidade] },
    { titulo: 'Nome', celula: ({ descricao }) => <span className="font-medium">{descricao}</span> },
    { titulo: 'Excluído em', celula: ({ data }) => (data ? formatarDataHora(data) : 'Sem registro') },
    { titulo: 'Por', celula: ({ quem }) => quem ?? 'Sem registro' },
    {
      titulo: 'Ações',
      celula: (item) => (
        <Botao
          variante="secundario"
          carregando={restaurando === chave(item)}
          disabled={restaurando !== undefined}
          onClick={() => void voltar(item)}
          aria-label={`Restaurar ${item.descricao}`}
        >
          <RotateCcw aria-hidden className="size-4" /> Restaurar
        </Botao>
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Buscar"
            type="search"
            placeholder="Nome, código ou quem excluiu"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        <Selecao
          rotulo="Tipo"
          textoVazio="Todos"
          opcoes={tipos.map((valor) => ({ valor, texto: NOME_ENTIDADE[valor] }))}
          value={tipo}
          onChange={(evento) => setTipo(evento.target.value)}
        />
      </div>
      <TabelaPaginada
        ajustavel
        key={`${busca} ${tipo}`}
        legenda="Excluídos"
        colunas={colunas}
        linhas={encontrados}
        chave={chave}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar a Lixeira"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={Trash2} titulo="Nada excluído por aqui" />
          )
        }
      />
    </Cartao>
  )
}
