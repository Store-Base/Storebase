import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useLocal } from '../../hooks/useLocal'
import { atualizarFuncionario, cadastrarFuncionario } from '../../services/funcionarios'
import type { Cargo, Funcionario } from '../../types'
import { NOME_CARGO } from '../../utils/cargo'
import { formatarCodigo } from '../../utils/formatadores'
import { DICA_SENHA, erroDaSenhaNova } from '../../utils/senha'
import { TELAS_SUGERIDAS } from '../../utils/telas'
import { Botao, CaixaMarcar, Campo, Modal, Selecao } from '../ui'
import { PerfisAcesso } from './PerfisAcesso'
import { TelasLiberadas } from './TelasLiberadas'

interface FormularioFuncionarioProps {
  /** Sem funcionário, o formulário cadastra um novo. */
  funcionario: Funcionario | null
  aoFechar: () => void
  aoSalvar: () => void
}

const CARGOS = Object.entries(NOME_CARGO).map(([valor, texto]) => ({ valor, texto }))

export function FormularioFuncionario({
  funcionario,
  aoFechar,
  aoSalvar,
}: FormularioFuncionarioProps) {
  const idForm = useId()
  const [nome, setNome] = useState(funcionario?.nome ?? '')
  const [cargo, setCargo] = useState<Cargo | ''>(funcionario?.cargo ?? '')
  const [salario, setSalario] = useState(funcionario ? String(funcionario.salario) : '')
  const [login, setLogin] = useState(funcionario?.login ?? '')
  const [telas, setTelas] = useState(funcionario?.telas ?? [])
  // Esta tela é só do administrador, que entra em todas as empresas: a lista dele é a completa.
  const todasEmpresas = useLocal().empresas
  const [empresas, setEmpresas] = useState(funcionario?.empresas ?? [1])
  const escolheEmpresas = todasEmpresas.length > 1 && cargo !== 'ADMINISTRADOR'
  // Começa sempre vazia: a API nunca devolve a senha.
  const [senha, setSenha] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const erros = {
    nome: nome.trim() ? undefined : 'Informe o nome.',
    cargo: cargo ? undefined : 'Escolha o cargo.',
    salario: Number(salario) >= 0 ? undefined : 'O salário não pode ser negativo.',
    login: login.trim() ? undefined : 'Informe o login.',
    senha: funcionario && !senha.trim() ? undefined : erroDaSenhaNova(senha),
    empresas: escolheEmpresas && empresas.length === 0 ? 'Escolha ao menos uma empresa.' : undefined,
  }
  const erro = (campo: keyof typeof erros) => (tentou ? erros[campo] : undefined)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!cargo || Object.values(erros).some(Boolean)) return

    const entrada = {
      nome: nome.trim(),
      cargo,
      salario: Number(salario),
      login: login.trim(),
      telas,
      ...(escolheEmpresas && { empresas }),
      ...(senha.trim() && { senha }),
    }
    setSalvando(true)
    try {
      if (funcionario) await atualizarFuncionario(funcionario.id, entrada)
      else await cadastrarFuncionario(entrada)
      toast.success(funcionario ? 'Funcionário atualizado.' : 'Funcionário cadastrado.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={
        funcionario ? `Editar funcionário ${formatarCodigo(funcionario.id)}` : 'Novo funcionário'
      }
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {funcionario ? 'Salvar alterações' : 'Cadastrar funcionário'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="grid gap-4 sm:grid-cols-2">
        <div className="sm:col-span-2">
          <Campo
            rotulo="Nome"
            required
            maxLength={255}
            value={nome}
            onChange={(evento) => setNome(evento.target.value)}
            erro={erro('nome')}
          />
        </div>
        <Selecao
          rotulo="Cargo"
          required
          textoVazio="Escolha uma opção"
          opcoes={CARGOS}
          value={cargo}
          onChange={(evento) => {
            const novo = evento.target.value as Cargo | ''
            setCargo(novo)
            // O cargo só dá o ponto de partida. O administrador muda como quiser.
            setTelas(novo ? TELAS_SUGERIDAS[novo] : [])
          }}
          erro={erro('cargo')}
        />
        <Campo
          rotulo="Salário (R$)"
          type="number"
          min={0}
          step={0.01}
          inputMode="decimal"
          value={salario}
          onChange={(evento) => setSalario(evento.target.value)}
          erro={erro('salario')}
        />
        <Campo
          rotulo="Login"
          required
          maxLength={100}
          autoComplete="off"
          value={login}
          onChange={(evento) => setLogin(evento.target.value)}
          erro={erro('login')}
        />
        <Campo
          rotulo={funcionario ? 'Nova senha' : 'Senha'}
          required={!funcionario}
          type="password"
          autoComplete="new-password"
          value={senha}
          onChange={(evento) => setSenha(evento.target.value)}
          erro={erro('senha')}
          dica={
            funcionario
              ? 'Deixe em branco para manter a atual. Mudar a senha, o cargo, as telas ou as empresas encerra a sessão da pessoa.'
              : DICA_SENHA
          }
        />
        {cargo && escolheEmpresas && (
          <fieldset className="sm:col-span-2">
            <legend className="font-semibold">Empresas em que entra</legend>
            <div className="flex flex-wrap gap-x-6">
              {todasEmpresas.map(({ id, nome }) => (
                <CaixaMarcar
                  key={id}
                  rotulo={nome}
                  checked={empresas.includes(id)}
                  onChange={(evento) =>
                    setEmpresas(
                      evento.target.checked
                        ? [...empresas, id]
                        : empresas.filter((outra) => outra !== id),
                    )
                  }
                />
              ))}
            </div>
            {erro('empresas') && <p className="text-sm text-erro-texto">{erro('empresas')}</p>}
          </fieldset>
        )}
        {cargo && (
          <section aria-label="Telas liberadas" className="flex flex-col gap-3 sm:col-span-2">
            <div>
              <h3 className="font-semibold">Telas liberadas</h3>
              <p className="text-sm text-texto-suave">
                {cargo === 'ADMINISTRADOR'
                  ? 'O administrador abre todas as telas, inclusive a de Funcionários.'
                  : 'Marque o que esta pessoa pode abrir. O Dashboard é de todos, e as telas de caixa só aparecem com o regime de caixa ligado em Configurações.'}
              </p>
            </div>
            {cargo !== 'ADMINISTRADOR' && (
              <>
                <PerfisAcesso telas={telas} aoAplicar={setTelas} />
                <TelasLiberadas telas={telas} aoMudar={setTelas} />
              </>
            )}
          </section>
        )}
      </form>
    </Modal>
  )
}
