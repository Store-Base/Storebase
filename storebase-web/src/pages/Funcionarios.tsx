import { Clock, Pencil, Plus, Trash2, UserCheck } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { AcessosTemporariosModal } from '../components/funcionarios/AcessosTemporariosModal'
import { FormularioFuncionario } from '../components/funcionarios/FormularioFuncionario'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Paginacao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useAuth } from '../hooks/useAuth'
import { useConsulta } from '../hooks/useConsulta'
import { buscarFuncionario, excluirFuncionario, listarFuncionarios } from '../services/funcionarios'
import type { Funcionario } from '../types'
import { combinaComBusca } from '../utils/busca'
import { NOME_CARGO } from '../utils/cargo'
import { formatarCodigo, formatarMoeda } from '../utils/formatadores'
import { paginar } from '../utils/pagina'

export function Funcionarios() {
  const { sessao } = useAuth()
  const [busca, setBusca] = useState('')
  const [paginaPedida, setPaginaPedida] = useState(0)
  /** Funcionário em edição, ou "novo". */
  const [formulario, setFormulario] = useState<Funcionario | 'novo'>()
  const [aExcluir, setAExcluir] = useState<Funcionario>()
  const [ocupado, setOcupado] = useState(false)
  const [emprestando, setEmprestando] = useState(false)
  const { dados, carregando, falhou, recarregar } = useConsulta(listarFuncionarios)

  const encontrados = (dados ?? []).filter((funcionario) =>
    combinaComBusca(busca, funcionario.id, [
      funcionario.nome,
      funcionario.login,
      NOME_CARGO[funcionario.cargo],
    ]),
  )
  const { linhas, pagina, totalPaginas } = paginar(encontrados, paginaPedida)

  async function editar(id: number) {
    try {
      setFormulario(await buscarFuncionario(id))
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  async function excluir(funcionario: Funcionario) {
    setOcupado(true)
    try {
      await excluirFuncionario(funcionario.id)
      toast.success('Funcionário excluído.')
      setAExcluir(undefined)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  const colunas: Coluna<Funcionario>[] = [
    {
      titulo: 'Código',
      celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
    },
    { titulo: 'Nome', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
    { titulo: 'Cargo', celula: ({ cargo }) => NOME_CARGO[cargo] ?? cargo },
    {
      titulo: 'Telas',
      celula: ({ cargo, telas }) => (cargo === 'ADMINISTRADOR' ? 'Todas' : telas.length),
    },
    { titulo: 'Login', celula: ({ login }) => login },
    { titulo: 'Salário', numerica: true, celula: ({ salario }) => formatarMoeda(salario) },
    {
      titulo: 'Ações',
      celula: (funcionario) => (
        <div className="flex gap-1">
          <BotaoIcone
            icone={Pencil}
            dica="Editar"
            alvo={funcionario.nome}
            onClick={() => editar(funcionario.id)}
          />
          {/* Ninguém exclui o próprio cadastro. */}
          {funcionario.id !== sessao?.id && (
            <BotaoIcone
              icone={Trash2}
              dica="Excluir"
              alvo={funcionario.nome}
              onClick={() => setAExcluir(funcionario)}
            />
          )}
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
            placeholder="Nome, código, login ou cargo"
            value={busca}
            onChange={(evento) => {
              setBusca(evento.target.value)
              setPaginaPedida(0)
            }}
          />
        </div>
        <Botao variante="secundario" onClick={() => setEmprestando(true)}>
          <Clock aria-hidden className="size-4" /> Acesso temporário
        </Botao>
        <Botao onClick={() => setFormulario('novo')}>
          <Plus aria-hidden className="size-4" /> Novo funcionário
        </Botao>
      </div>

      <Tabela
        ajustavel
        legenda="Funcionários"
        colunas={colunas}
        linhas={linhas}
        chave={(funcionario) => funcionario.id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar os funcionários"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={UserCheck} titulo="Nenhum funcionário encontrado" />
          )
        }
      />
      {encontrados.length > 0 && (
        <Paginacao
          pagina={pagina}
          totalPaginas={totalPaginas}
          totalItens={encontrados.length}
          aoMudar={setPaginaPedida}
        />
      )}

      {emprestando && <AcessosTemporariosModal funcionarios={dados ?? []} aoFechar={() => setEmprestando(false)} />}
      {formulario && (
        <FormularioFuncionario
          funcionario={formulario === 'novo' ? null : formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo="Excluir funcionário"
        mensagem={`"${aExcluir?.nome}" não consegue mais entrar no sistema e sai das listas. As vendas antigas não mudam.`}
        textoConfirmar="Excluir"
        perigo
        carregando={ocupado}
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => aExcluir && excluir(aExcluir)}
      />
    </Cartao>
  )
}
