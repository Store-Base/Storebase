import { Contact, FileUser, Pencil, Plus, Trash2, Users, Wallet } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { CreditoModal } from '../components/clientes/CreditoModal'
import { EtiquetaPerfil } from '../components/clientes/EtiquetaPerfil'
import { FormularioCliente } from '../components/clientes/FormularioCliente'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Paginacao,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { LinksEndereco } from '../components/integracoes/LinksEndereco'
import { useConsulta } from '../hooks/useConsulta'
import { useIntegracoes } from '../hooks/useIntegracoes'
import { useParametro } from '../hooks/useParametro'
import { useListaPaginada } from '../hooks/useListaPaginada'
import { buscarCliente, excluirCliente, listarPaginaClientes } from '../services/clientes'
import { baixarContato } from '../services/integracoes'
import { buscarEtiquetas } from '../services/relacionamento'
import type { Cliente, FiltroPagina } from '../types'
import type { Perfil } from '../types/relacionamento'
import { ehCnpj, formatarDocumento } from '../utils/documento'
import { formatarCodigo, formatarMoeda, formatarTelefone } from '../utils/formatadores'
import { PERFIS } from '../utils/perfil'

export function Clientes() {
  /** Cliente em edição, ou "novo". */
  const [formulario, setFormulario] = useState<Cliente | 'novo'>()
  const navegar = useNavigate()
  const [credito, setCredito] = useState<Cliente>()
  const [aExcluir, setAExcluir] = useState<Cliente>()
  const [ocupado, setOcupado] = useState(false)
  const integracoes = useIntegracoes()
  const [perfil, setPerfil] = useState<Perfil | ''>('')
  const { dados: etiquetas } = useConsulta(buscarEtiquetas)
  // A função muda junto com o filtro, e a lista volta para a primeira página.
  const listar = useCallback(
    (filtro: FiltroPagina) => listarPaginaClientes(perfil ? { ...filtro, perfil } : filtro),
    [perfil],
  )
  const { busca, setBusca, setPagina, linhas, paginacao, carregando, falhou, recarregar } =
    useListaPaginada(listar, useParametro('busca'))

  async function editar(id: number) {
    try {
      setFormulario(await buscarCliente(id))
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  // A revisão antes da nota traz direto para o cliente, como ?editar=12.
  const pedidoDeEdicao = Number(useParametro('editar'))
  useEffect(() => {
    if (pedidoDeEdicao > 0) {
      buscarCliente(pedidoDeEdicao)
        .then(setFormulario)
        .catch(() => {})
    }
  }, [pedidoDeEdicao])

  async function excluir(cliente: Cliente) {
    setOcupado(true)
    try {
      await excluirCliente(cliente.id)
      toast.success('Cliente excluído.')
      setAExcluir(undefined)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  const colunas: Coluna<Cliente>[] = [
    {
      titulo: 'Código',
      celula: (cliente) => <span className="tabular-nums">{formatarCodigo(cliente.id)}</span>,
    },
    {
      titulo: 'Nome',
      celula: ({ id, nome, saldoCredito }) => (
        <>
          <Link className="font-medium hover:underline" to={`/clientes/ficha?cliente=${id}`}>
            {nome}
          </Link>
          {etiquetas?.[id] && (
            <span className="ml-2">
              <EtiquetaPerfil perfil={etiquetas[id]} />
            </span>
          )}
          {saldoCredito > 0 && (
            <span className="block text-xs whitespace-nowrap text-sucesso-texto">
              crédito {formatarMoeda(saldoCredito)}
            </span>
          )}
        </>
      ),
    },
    {
      titulo: 'CPF ou CNPJ',
      celula: (cliente) => (
        <span className="flex items-center gap-2 whitespace-nowrap tabular-nums">
          <Etiqueta tom={ehCnpj(cliente.cpf) ? 'roxo' : 'info'}>
            {ehCnpj(cliente.cpf) ? 'PJ' : 'PF'}
          </Etiqueta>
          {formatarDocumento(cliente.cpf)}
        </span>
      ),
    },
    {
      titulo: 'Contato',
      celula: (cliente) => (
        <>
          <span className="block whitespace-nowrap tabular-nums">
            {formatarTelefone(cliente.celular || cliente.telefone || '')}
          </span>
          <span className="block text-texto-suave">{cliente.email}</span>
        </>
      ),
    },
    {
      titulo: 'Endereço',
      celula: (cliente) => (
        <>
          <span className="block max-w-56 truncate" title={cliente.endereco ?? undefined}>
            {cliente.endereco}
          </span>
          {integracoes?.mapas && cliente.endereco && <LinksEndereco endereco={cliente.endereco} alvo={cliente.nome} />}
        </>
      ),
    },
    {
      titulo: 'Ações',
      celula: (cliente) => (
        <div className="flex gap-1">
          <BotaoIcone
            icone={FileUser}
            dica="Ficha do cliente"
            alvo={cliente.nome}
            onClick={() => navegar(`/clientes/ficha?cliente=${cliente.id}`)}
          />
          <BotaoIcone
            icone={Wallet}
            dica="Crédito"
            alvo={cliente.nome}
            onClick={() => setCredito(cliente)}
          />
          {integracoes?.contatos && (
            <BotaoIcone
              icone={Contact}
              dica="Salvar contato (vCard)"
              alvo={cliente.nome}
              onClick={() => void baixarContato('cliente', cliente.id)}
            />
          )}
          <BotaoIcone
            icone={Pencil}
            dica="Editar"
            alvo={cliente.nome}
            onClick={() => editar(cliente.id)}
          />
          <BotaoIcone
            icone={Trash2}
            dica="Excluir"
            alvo={cliente.nome}
            onClick={() => setAExcluir(cliente)}
          />
        </div>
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
            placeholder="Nome, código, CPF, CNPJ ou e-mail"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        <div className="w-48">
          <Selecao
            rotulo="Perfil de compra"
            textoVazio="Todos"
            opcoes={Object.entries(PERFIS).map(([valor, { texto }]) => ({ valor, texto }))}
            value={perfil}
            onChange={(evento) => setPerfil(evento.target.value as Perfil | '')}
          />
        </div>
        <Botao onClick={() => setFormulario('novo')}>
          <Plus aria-hidden className="size-4" /> Novo cliente
        </Botao>
      </div>

      <Tabela
        ajustavel
        legenda="Clientes"
        colunas={colunas}
        linhas={linhas}
        chave={(cliente) => cliente.id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar os clientes"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={Users} titulo="Nenhum cliente encontrado" />
          )
        }
      />
      {paginacao && <Paginacao {...paginacao} aoMudar={setPagina} />}

      {formulario && (
        <FormularioCliente
          cliente={formulario === 'novo' ? null : formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
      {credito && (
        <CreditoModal
          cliente={credito}
          aoFechar={() => setCredito(undefined)}
          aoMudar={recarregar}
        />
      )}
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo="Excluir cliente"
        mensagem={`"${aExcluir?.nome}" sai das listas e das vendas novas. As vendas antigas não mudam.`}
        textoConfirmar="Excluir"
        perigo
        carregando={ocupado}
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => aExcluir && excluir(aExcluir)}
      />
    </Cartao>
  )
}
