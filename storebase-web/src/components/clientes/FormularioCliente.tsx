import { type ComponentProps, type FormEvent, useId, useRef, useState } from 'react'
import { toast } from 'sonner'
import { buscarCep } from '../../services/cepService'
import { atualizarCliente, cadastrarCliente } from '../../services/clientes'
import type { Cliente, ClienteEntrada } from '../../types'
import { documentoValido, formatarDocumento, limparDocumento } from '../../utils/documento'
import {
  formatarCep,
  formatarCodigo,
  formatarTelefone,
  soNumeros,
} from '../../utils/formatadores'
import { AreaTexto, Botao, Campo, Modal } from '../ui'

interface FormularioClienteProps {
  /** Sem cliente, o formulário cadastra um novo. */
  cliente: Cliente | null
  aoFechar: () => void
  aoSalvar: () => void
}

type Valores = ClienteEntrada
type Erros = Partial<Record<keyof Valores, string>>

function valoresIniciais(cliente: Cliente | null): Valores {
  const telefone = soNumeros(cliente?.telefone ?? '')
  // Cadastro antigo pode ter o celular no campo do telefone.
  const trocado = !cliente?.celular && telefone.length === 11
  return {
    nome: cliente?.nome ?? '',
    cpf: formatarDocumento(cliente?.cpf ?? ''),
    email: cliente?.email ?? '',
    telefone: trocado ? '' : formatarTelefone(telefone),
    celular: formatarTelefone(trocado ? telefone : (cliente?.celular ?? '')),
    observacoes: cliente?.observacoes ?? '',
    cep: formatarCep(cliente?.cep ?? ''),
    logradouro: cliente?.logradouro ?? '',
    numero: cliente?.numero ?? '',
    complemento: cliente?.complemento ?? '',
    bairro: cliente?.bairro ?? '',
    cidade: cliente?.cidade ?? '',
    uf: cliente?.uf ?? '',
    codigoIbge: cliente?.codigoIbge ?? '',
  }
}

function validar(valores: Valores, documentoAtual: string | undefined): Erros {
  const erros: Erros = {}
  if (!valores.nome.trim()) erros.nome = 'Informe o nome.'
  const documento = limparDocumento(valores.cpf)
  if (!documento) erros.cpf = 'Informe o CPF ou CNPJ.'
  // Como no servidor, o documento de um cadastro antigo só é conferido quando muda.
  else if (documento !== documentoAtual && !documentoValido(documento)) {
    erros.cpf = 'CPF ou CNPJ inválido. Confira os caracteres digitados.'
  }
  if (valores.telefone && soNumeros(valores.telefone).length !== 10) {
    erros.telefone = 'Informe 10 dígitos, com o DDD.'
  }
  if (valores.celular && soNumeros(valores.celular).length !== 11) {
    erros.celular = 'Informe 11 dígitos, com o DDD.'
  }
  if (valores.cep && soNumeros(valores.cep).length !== 8) erros.cep = 'Informe os 8 dígitos.'
  if (valores.uf && valores.uf.length !== 2) erros.uf = 'Informe as 2 letras.'
  if (valores.codigoIbge && valores.codigoIbge.length !== 7) {
    erros.codigoIbge = 'Informe os 7 dígitos.'
  }
  if (valores.uf && !valores.codigoIbge) erros.codigoIbge = 'Informe junto com a UF.'
  if (valores.codigoIbge && !valores.uf) erros.uf = 'Informe junto com o código IBGE.'
  return erros
}

export function FormularioCliente({ cliente, aoFechar, aoSalvar }: FormularioClienteProps) {
  const idForm = useId()
  const refNumero = useRef<HTMLInputElement>(null)
  /** Último CEP digitado: uma resposta atrasada de outro CEP é ignorada. */
  const refCep = useRef('')
  const [valores, setValores] = useState(() => valoresIniciais(cliente))
  const [avisoCep, setAvisoCep] = useState<string>()
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const documentoAtual = cliente ? limparDocumento(cliente.cpf) : undefined
  const erros = tentou ? validar(valores, documentoAtual) : {}

  function mudar(nome: keyof Valores, valor: string) {
    setValores((atuais) => ({ ...atuais, [nome]: valor }))
  }

  function campo(
    nome: keyof Valores,
    rotulo: string,
    formatar: (texto: string) => string = (texto) => texto,
    extras?: Partial<ComponentProps<typeof Campo>>,
  ) {
    return (
      <Campo
        rotulo={rotulo}
        value={valores[nome]}
        onChange={(evento) => mudar(nome, formatar(evento.target.value))}
        erro={erros[nome]}
        {...extras}
      />
    )
  }

  async function mudarCep(texto: string) {
    const cep = soNumeros(texto).slice(0, 8)
    mudar('cep', formatarCep(texto))
    if (cep === refCep.current) return
    refCep.current = cep
    setAvisoCep(undefined)
    if (cep.length !== 8) return

    setAvisoCep('Buscando o endereço...')
    try {
      const endereco = await buscarCep(cep)
      if (refCep.current !== cep) return
      if (!endereco) {
        setAvisoCep('CEP não encontrado. Confira o número ou preencha o endereço à mão.')
        return
      }
      setValores((atuais) => ({ ...atuais, ...endereco }))
      setAvisoCep('Endereço preenchido. Confira e complete o número.')
      refNumero.current?.focus()
    } catch {
      if (refCep.current === cep) {
        setAvisoCep('Não foi possível buscar o CEP agora. Preencha o endereço à mão.')
      }
    }
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (Object.keys(validar(valores, documentoAtual)).length > 0) return

    const entrada = Object.fromEntries(
      Object.entries(valores).map(([nome, valor]) => [nome, valor.trim()]),
    ) as ClienteEntrada
    setSalvando(true)
    try {
      if (cliente) await atualizarCliente(cliente.id, entrada)
      else await cadastrarCliente(entrada)
      toast.success(cliente ? 'Cliente atualizado.' : 'Cliente cadastrado.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  const numerico = { inputMode: 'numeric' } as const
  const soTemTexto = cliente?.endereco && !cliente.logradouro && !cliente.cep && !cliente.cidade

  return (
    <Modal
      aberto
      titulo={cliente ? `Editar cliente ${formatarCodigo(cliente.id)}` : 'Novo cliente'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {cliente ? 'Salvar alterações' : 'Cadastrar cliente'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="grid gap-4 sm:grid-cols-6">
        <div className="sm:col-span-6">
          {campo('nome', 'Nome', undefined, { required: true, autoFocus: true, maxLength: 255 })}
        </div>
        <div className="sm:col-span-3">
          {campo('cpf', 'CPF ou CNPJ', formatarDocumento, {
            required: true,
            placeholder: '000.000.000-00',
          })}
        </div>
        <div className="sm:col-span-3">
          {campo('email', 'E-mail', undefined, { type: 'email', maxLength: 255 })}
        </div>
        <div className="sm:col-span-3">
          {campo('telefone', 'Telefone', (texto) => formatarTelefone(soNumeros(texto).slice(0, 10)), {
            type: 'tel',
            placeholder: '(43) 3322-0000',
          })}
        </div>
        <div className="sm:col-span-3">
          {campo('celular', 'Celular', formatarTelefone, {
            type: 'tel',
            placeholder: '(43) 99999-0000',
          })}
        </div>

        <h3 className="border-t border-borda pt-4 font-semibold sm:col-span-6">Endereço</h3>
        {soTemTexto && (
          <p className="text-sm text-texto-suave sm:col-span-6">
            Endereço atual: {cliente.endereco}. Ele continua valendo até você preencher os campos.
          </p>
        )}
        <div className="sm:col-span-2">
          <Campo
            rotulo="CEP"
            value={valores.cep}
            onChange={(evento) => mudarCep(evento.target.value)}
            erro={erros.cep}
            placeholder="00000-000"
            {...numerico}
          />
        </div>
        <p role="status" className="self-end pb-2 text-sm text-texto-suave sm:col-span-4">
          {avisoCep ?? 'Com o CEP completo, o endereço é preenchido sozinho.'}
        </p>
        <div className="sm:col-span-4">
          {campo('logradouro', 'Logradouro', undefined, { maxLength: 150 })}
        </div>
        <div className="sm:col-span-2">
          {campo('numero', 'Número', undefined, { maxLength: 10, ref: refNumero })}
        </div>
        <div className="sm:col-span-3">
          {campo('complemento', 'Complemento', undefined, { maxLength: 100 })}
        </div>
        <div className="sm:col-span-3">{campo('bairro', 'Bairro', undefined, { maxLength: 100 })}</div>
        <div className="sm:col-span-3">{campo('cidade', 'Cidade', undefined, { maxLength: 100 })}</div>
        <div className="sm:col-span-1">
          {campo('uf', 'UF', (texto) => texto.replace(/[^a-z]/gi, '').slice(0, 2).toUpperCase())}
        </div>
        <div className="sm:col-span-2">
          {campo('codigoIbge', 'Código IBGE', (texto) => soNumeros(texto).slice(0, 7), numerico)}
        </div>

        <div className="border-t border-borda pt-4 sm:col-span-6">
          <AreaTexto
            rotulo="Observações"
            value={valores.observacoes}
            onChange={(evento) => mudar('observacoes', evento.target.value)}
            placeholder="Preferências, combinados, anotações gerais..."
          />
        </div>
      </form>
    </Modal>
  )
}
