import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { atualizarFuncionario, cadastrarFuncionario } from '../../services/funcionarios'
import type { Cargo, Funcionario } from '../../types'
import { NOME_CARGO } from '../../utils/cargo'
import { formatarCodigo } from '../../utils/formatadores'
import { DICA_SENHA, erroDaSenhaNova } from '../../utils/senha'
import { Botao, Campo, Modal, Selecao } from '../ui'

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
          onChange={(evento) => setCargo(evento.target.value as Cargo | '')}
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
              ? 'Deixe em branco para manter a atual. Mudar a senha ou o cargo encerra a sessão da pessoa.'
              : DICA_SENHA
          }
        />
      </form>
    </Modal>
  )
}
