import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { atualizarFornecedor, cadastrarFornecedor } from '../../services/fornecedores'
import type { Fornecedor } from '../../types'
import { documentoValido, formatarDocumento } from '../../utils/documento'
import { formatarCodigo, formatarTelefone } from '../../utils/formatadores'
import { AreaTexto, Botao, CaixaMarcar, Campo, Modal } from '../ui'

interface FormularioFornecedorProps {
  /** Sem fornecedor, o formulário cadastra um novo. */
  fornecedor: Fornecedor | null
  aoFechar: () => void
  aoSalvar: () => void
}

export function FormularioFornecedor({
  fornecedor,
  aoFechar,
  aoSalvar,
}: FormularioFornecedorProps) {
  const idForm = useId()
  const [valores, setValores] = useState({
    nome: fornecedor?.nome ?? '',
    documento: formatarDocumento(fornecedor?.documento ?? ''),
    contato: fornecedor?.contato ?? '',
    telefone: fornecedor?.telefone ?? '',
    email: fornecedor?.email ?? '',
    observacao: fornecedor?.observacao ?? '',
    ativo: fornecedor?.ativo ?? true,
    inscricaoEstadual: fornecedor?.inscricaoEstadual ?? '',
    cep: fornecedor?.cep ?? '',
    logradouro: fornecedor?.logradouro ?? '',
    numero: fornecedor?.numero ?? '',
    bairro: fornecedor?.bairro ?? '',
    cidade: fornecedor?.cidade ?? '',
    uf: fornecedor?.uf ?? '',
    codigoIbge: fornecedor?.codigoIbge ?? '',
  })
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const erros = {
    nome: valores.nome.trim() ? undefined : 'Informe o nome.',
    documento:
      valores.documento && !documentoValido(valores.documento) ? 'CPF ou CNPJ inválido.' : undefined,
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (Object.values(erros).some(Boolean)) return
    setSalvando(true)
    try {
      if (fornecedor) await atualizarFornecedor(fornecedor.id, valores)
      else await cadastrarFornecedor(valores)
      toast.success(fornecedor ? 'Fornecedor atualizado.' : 'Fornecedor cadastrado.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  function campo(
    nome: Exclude<keyof typeof valores, 'ativo'>,
    rotulo: string,
    formatar: (texto: string) => string = (texto) => texto,
    extras: Partial<Parameters<typeof Campo>[0]> = {},
  ) {
    return (
      <Campo
        rotulo={rotulo}
        value={valores[nome]}
        onChange={(evento) => setValores({ ...valores, [nome]: formatar(evento.target.value) })}
        erro={tentou ? erros[nome as keyof typeof erros] : undefined}
        {...extras}
      />
    )
  }

  return (
    <Modal
      aberto
      titulo={fornecedor ? `Editar fornecedor ${formatarCodigo(fornecedor.id)}` : 'Novo fornecedor'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {fornecedor ? 'Salvar alterações' : 'Cadastrar fornecedor'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="grid items-start gap-4 sm:grid-cols-2">
        <div className="sm:col-span-2">
          {campo('nome', 'Nome', undefined, { required: true, maxLength: 120 })}
        </div>
        {campo('documento', 'CPF ou CNPJ', formatarDocumento, { maxLength: 18 })}
        {campo('contato', 'Pessoa de contato', undefined, { maxLength: 80 })}
        {campo('telefone', 'Telefone', formatarTelefone, { type: 'tel' })}
        {campo('email', 'E-mail', undefined, { type: 'email', maxLength: 120 })}
        <h3 className="border-t border-borda pt-4 font-semibold sm:col-span-2">
          Endereço, usado na NF-e de devolução
        </h3>
        {campo('inscricaoEstadual', 'Inscrição estadual', undefined, { maxLength: 18 })}
        {campo('cep', 'CEP', undefined, { maxLength: 9, inputMode: 'numeric' })}
        {campo('logradouro', 'Rua', undefined, { maxLength: 60 })}
        {campo('numero', 'Número', undefined, { maxLength: 60 })}
        {campo('bairro', 'Bairro', undefined, { maxLength: 60 })}
        {campo('cidade', 'Cidade', undefined, { maxLength: 60 })}
        {campo('uf', 'UF', (texto) => texto.toUpperCase(), { maxLength: 2 })}
        {campo('codigoIbge', 'Código IBGE da cidade', undefined, {
          maxLength: 7,
          inputMode: 'numeric',
        })}
        <div className="sm:col-span-2">
          <AreaTexto
            rotulo="Observações"
            maxLength={500}
            placeholder="Prazo de entrega, condição de pagamento, pedido mínimo..."
            value={valores.observacao}
            onChange={(evento) => setValores({ ...valores, observacao: evento.target.value })}
          />
        </div>
        {fornecedor && (
          <div className="sm:col-span-2">
            <CaixaMarcar
              rotulo="Ativo"
              dica="Inativo não aparece em pedido de compra novo."
              checked={valores.ativo}
              onChange={(evento) => setValores({ ...valores, ativo: evento.target.checked })}
            />
          </div>
        )}
      </form>
    </Modal>
  )
}
