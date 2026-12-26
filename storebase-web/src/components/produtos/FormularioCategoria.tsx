import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { atualizarCategoria, cadastrarCategoria } from '../../services/categorias'
import type { Categoria } from '../../types'
import { Botao, Campo, Modal } from '../ui'

interface FormularioCategoriaProps {
  /** Sem categoria, o formulário cadastra uma nova. */
  categoria: Categoria | null
  aoFechar: () => void
  aoSalvar: () => void
}

export function FormularioCategoria({ categoria, aoFechar, aoSalvar }: FormularioCategoriaProps) {
  const idForm = useId()
  const [nome, setNome] = useState(categoria?.nome ?? '')
  const [limite, setLimite] = useState(String(categoria?.limiteDesconto ?? ''))
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const erros = {
    nome: nome.trim() ? undefined : 'Informe o nome.',
    limite:
      Number(limite) < 0 || Number(limite) > 100 ? 'Informe um percentual de 0 a 100.' : undefined,
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (Object.values(erros).some(Boolean)) return
    const entrada = { nome: nome.trim(), limiteDesconto: limite === '' ? null : Number(limite) }
    setSalvando(true)
    try {
      if (categoria) await atualizarCategoria(categoria.id, entrada)
      else await cadastrarCategoria(entrada)
      toast.success(categoria ? 'Categoria atualizada.' : 'Categoria cadastrada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="pequena"
      titulo={categoria ? 'Editar categoria' : 'Nova categoria'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {categoria ? 'Salvar alterações' : 'Cadastrar categoria'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <Campo
          rotulo="Nome"
          required
          maxLength={100}
          value={nome}
          onChange={(evento) => setNome(evento.target.value)}
          erro={tentou ? erros.nome : undefined}
          dica={
            categoria && categoria.produtos > 0
              ? 'O nome novo passa para os produtos da categoria.'
              : undefined
          }
        />
        <Campo
          rotulo="Limite de desconto (%)"
          type="number"
          min={0}
          max={100}
          step={0.01}
          inputMode="decimal"
          value={limite}
          onChange={(evento) => setLimite(evento.target.value)}
          erro={tentou ? erros.limite : undefined}
          dica="Vazio: sem limite. Zero: não aceita desconto. Vale no pedido de venda e no orçamento."
        />
      </form>
    </Modal>
  )
}
