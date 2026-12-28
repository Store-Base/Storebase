import { Car, Eye, Pencil, Plus, Settings2, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { FichaDoItem } from '../components/itens/FichaDoItem'
import { FormularioItem } from '../components/itens/FormularioItem'
import { TiposDeItem } from '../components/itens/TiposDeItem'
import { Botao, BotaoIcone, Campo, Cartao, type Coluna, Confirmacao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { excluirItem, listarItens } from '../services/itens'
import type { ItemCliente } from '../types'
import { combinaComBusca } from '../utils/busca'

const listar = () => listarItens()

/** O que os clientes trazem para o atendimento: veículos, aparelhos e o que a empresa cadastrar. */
export function ItensCliente() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listar)
  const [busca, setBusca] = useState('')
  const [aberto, setAberto] = useState<ItemCliente | 'novo'>()
  const [fichado, setFichado] = useState<number>()
  const [aExcluir, setAExcluir] = useState<ItemCliente>()
  const [tipos, setTipos] = useState(false)

  const colunas: Coluna<ItemCliente>[] = [
    { titulo: 'Item', celula: ({ descricao }) => <span className="font-medium">{descricao}</span> },
    { titulo: 'Tipo', celula: ({ tipo }) => tipo },
    {
      titulo: 'Identificação',
      celula: ({ identificacao, identificacaoRotulo }) =>
        identificacao && `${identificacaoRotulo}: ${identificacao}`,
    },
    { titulo: 'Cliente', celula: ({ cliente }) => cliente },
    {
      titulo: 'Ações',
      celula: (item) => (
        <div className="flex gap-1">
          <BotaoIcone icone={Eye} dica="Abrir" alvo={item.descricao} onClick={() => setFichado(item.id)} />
          <BotaoIcone icone={Pencil} dica="Editar" alvo={item.descricao} onClick={() => setAberto(item)} />
          <BotaoIcone icone={Trash2} dica="Excluir" alvo={item.descricao} onClick={() => setAExcluir(item)} />
        </div>
      ),
    },
  ]

  async function excluir() {
    try {
      await excluirItem(aExcluir!.id)
      toast.success('Item excluído.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setAExcluir(undefined)
    }
  }

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Buscar"
            type="search"
            placeholder="Item, placa ou número de série, cliente"
            value={busca}
            onChange={(e) => setBusca(e.target.value)}
          />
        </div>
        <Botao variante="secundario" onClick={() => setTipos(true)}>
          <Settings2 aria-hidden className="size-4" /> Tipos de item
        </Botao>
        <Botao onClick={() => setAberto('novo')}>
          <Plus aria-hidden className="size-4" /> Novo item
        </Botao>
      </div>
      <TabelaPaginada
        ajustavel
        key={busca}
        legenda="Itens do cliente"
        colunas={colunas}
        linhas={(dados ?? []).filter((i) =>
          combinaComBusca(busca, i.id, [i.descricao, i.identificacao, i.cliente, i.tipo]),
        )}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={<Vazio icone={Car} titulo={falhou ? 'Não foi possível carregar' : 'Nenhum item cadastrado'} />}
      />
      {aberto && (
        <FormularioItem
          item={aberto === 'novo' ? null : aberto}
          aoFechar={() => setAberto(undefined)}
          aoSalvar={() => {
            setAberto(undefined)
            recarregar()
          }}
        />
      )}
      {fichado !== undefined && <FichaDoItem id={fichado} aoFechar={() => setFichado(undefined)} />}
      {tipos && (
        <TiposDeItem
          aoFechar={() => {
            setTipos(false)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo="Excluir item"
        mensagem={`"${aExcluir?.descricao}" sai da lista. As ordens de serviço dele continuam.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => void excluir()}
      />
    </Cartao>
  )
}
