import { FileUser, GitMerge, Pencil, UserCheck } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { FormularioCliente } from '../components/clientes/FormularioCliente'
import { JuntarClientesModal } from '../components/clientes/JuntarClientesModal'
import {
  Botao,
  BotaoIcone,
  Cartao,
  Carregando,
  Etiqueta,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { buscarCliente } from '../services/clientes'
import { analisarClientes, marcarClientesDiferentes } from '../services/fichaClientes'
import type { Cliente, ResumoClienteAnalise } from '../types'
import { formatarDocumento } from '../utils/documento'
import { formatarCodigo, formatarTelefone } from '../utils/formatadores'

function Cadastro({ cliente }: { cliente: ResumoClienteAnalise }) {
  return (
    <span className="block">
      <span className="tabular-nums text-texto-suave">{formatarCodigo(cliente.id)}</span>{' '}
      <span className="font-medium">{cliente.nome}</span>
      <span className="block text-xs text-texto-suave">
        {[
          formatarDocumento(cliente.cpf ?? ''),
          formatarTelefone(cliente.celular || cliente.telefone || ''),
          cliente.email,
          `${cliente.compras} ${cliente.compras === 1 ? 'compra' : 'compras'}`,
        ]
          .filter(Boolean)
          .join(' · ')}
      </span>
    </span>
  )
}

/** O que vale a pena arrumar no cadastro de clientes. O sistema só sugere. */
export function AnaliseClientes() {
  const { dados, falhou, recarregar } = useConsulta(analisarClientes)
  const [par, setPar] = useState<[ResumoClienteAnalise, ResumoClienteAnalise]>()
  const [editando, setEditando] = useState<Cliente>()
  const { pode } = useAcesso()
  const temClientes = pode('/clientes')

  async function saoDiferentes(um: number, outro: number) {
    try {
      await marcarClientesDiferentes(um, outro)
      toast.success('Este par não volta a ser sugerido.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  async function editar(id: number) {
    try {
      setEditando(await buscarCliente(id))
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  if (!dados) {
    if (!falhou) return <Carregando />
    return (
      <Vazio
        titulo="Não foi possível analisar o cadastro"
        acao={
          <Botao variante="secundario" onClick={recarregar}>
            Tentar novamente
          </Botao>
        }
      />
    )
  }

  return (
    <div className="flex flex-col gap-4">
      <p className="text-sm text-texto-suave">
        {dados.analisados} clientes ativos conferidos. Nada muda sem você confirmar.
      </p>

      <Cartao titulo={`Podem ser a mesma pessoa (${dados.parecidos.length})`}>
        <TabelaPaginada
          legenda="Cadastros parecidos"
          colunas={[
            { titulo: 'Cadastro', celula: ({ primeiro }) => <Cadastro cliente={primeiro} /> },
            { titulo: 'Parece com', celula: ({ segundo }) => <Cadastro cliente={segundo} /> },
            {
              titulo: 'Motivo',
              celula: ({ motivos }) => (
                <span className="flex flex-wrap gap-1">
                  {motivos.map((motivo) => (
                    <Etiqueta key={motivo} tom="aviso">
                      {motivo}
                    </Etiqueta>
                  ))}
                </span>
              ),
            },
            {
              titulo: 'Ações',
              celula: ({ primeiro, segundo }) => (
                <div className="flex gap-1">
                  <BotaoIcone
                    icone={GitMerge}
                    dica="Comparar e juntar"
                    alvo={`${primeiro.nome} e ${segundo.nome}`}
                    onClick={() => setPar([primeiro, segundo])}
                  />
                  <BotaoIcone
                    icone={UserCheck}
                    dica="São pessoas diferentes"
                    alvo={`${primeiro.nome} e ${segundo.nome}`}
                    onClick={() => saoDiferentes(primeiro.id, segundo.id)}
                  />
                </div>
              ),
            },
          ]}
          linhas={dados.parecidos}
          chave={({ primeiro, segundo }) => `${primeiro.id}-${segundo.id}`}
          vazio={<Vazio titulo="Nenhum cadastro repetido encontrado" />}
        />
      </Cartao>

      <Cartao titulo={`Cadastros incompletos (${dados.pendencias.length})`}>
        <TabelaPaginada
          legenda="Cadastros incompletos"
          colunas={[
            { titulo: 'Cliente', celula: ({ cliente }) => <Cadastro cliente={cliente} /> },
            {
              titulo: 'O que falta',
              celula: ({ problemas }) => (
                <span className="flex flex-wrap gap-1">
                  {problemas.map((problema) => (
                    <Etiqueta key={problema} tom={problema.includes('inválido') ? 'erro' : 'neutro'}>
                      {problema}
                    </Etiqueta>
                  ))}
                </span>
              ),
            },
            {
              titulo: 'Ações',
              celula: ({ cliente }) =>
                temClientes && (
                  <div className="flex items-center gap-1">
                    <BotaoIcone
                      icone={Pencil}
                      dica="Editar"
                      alvo={cliente.nome}
                      onClick={() => editar(cliente.id)}
                    />
                    <Link
                      to={`/clientes/ficha?cliente=${cliente.id}`}
                      title="Ficha do cliente"
                      aria-label={`Ficha de ${cliente.nome}`}
                      className="rounded-md p-2 hover:bg-realce"
                    >
                      <FileUser aria-hidden className="size-4" />
                    </Link>
                  </div>
                ),
            },
          ]}
          linhas={dados.pendencias}
          chave={({ cliente }) => cliente.id}
          vazio={<Vazio titulo="Todos os cadastros estão completos" />}
        />
      </Cartao>

      {par && (
        <JuntarClientesModal
          par={par}
          aoFechar={() => setPar(undefined)}
          aoJuntar={() => {
            setPar(undefined)
            recarregar()
          }}
        />
      )}
      {editando && (
        <FormularioCliente
          cliente={editando}
          aoFechar={() => setEditando(undefined)}
          aoSalvar={() => {
            setEditando(undefined)
            recarregar()
          }}
        />
      )}
    </div>
  )
}
