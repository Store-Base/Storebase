import { type ComponentProps, type FormEvent, useId, useRef, useState } from 'react'
import { EnderecosCliente } from './EnderecosCliente'
import { toast } from 'sonner'
import { useBuscaCep } from '../../hooks/useBuscaCep'
import { useConsulta } from '../../hooks/useConsulta'
import { atualizarCliente, cadastrarCliente } from '../../services/clientes'
import { listarCamposPreferencia } from '../../services/relacionamento'
import type { Cliente, ClienteEntrada } from '../../types'
import type { EmpresaCnpj } from '../../types/integracoes'
import { documentoValido, formatarDocumento, limparDocumento } from '../../utils/documento'
import {
  formatarCnae,
  formatarCodigoIbge,
  formatarUf,
  OPCOES_ATIVIDADE,
  OPCOES_FINALIDADE,
  OPCOES_INDICADOR_IE,
  OPCOES_REGIME,
} from '../../utils/fiscal'
import { formatarCep, formatarCodigo, formatarTelefone, soNumeros } from '../../utils/formatadores'
import { AvisoDdd } from './AvisoDdd'
import { BotaoCnpj } from '../integracoes/BotaoCnpj'
import { Abas, AreaTexto, Botao, CaixaMarcar, Campo, Modal, Selecao } from '../ui'

interface FormularioClienteProps {
  /** Sem cliente, o formulário cadastra um novo. */
  cliente: Cliente | null
  aoFechar: () => void
  aoSalvar: () => void
}

/** O indicador fica como texto, o valor da lista. */
type Valores = Omit<ClienteEntrada, 'indicadorIe' | 'preferencias'> & { indicadorIe: string }
type CampoTexto = Exclude<keyof Valores, 'orgaoPublico' | 'aceitaMensagens'>
type Erros = Partial<Record<CampoTexto, string>>

const CONTRIBUINTE = '1'
const ISENTO = '2'
const NA_ABA_FISCAL = ['inscricaoEstadual', 'cnae']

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
    dataNascimento: cliente?.dataNascimento ?? '',
    aceitaMensagens: cliente?.aceitaMensagens ?? true,
    indicadorIe: String(cliente?.indicadorIe ?? ''),
    inscricaoEstadual: cliente?.inscricaoEstadual ?? '',
    orgaoPublico: cliente?.orgaoPublico ?? false,
    atividade: cliente?.atividade ?? '',
    cnae: formatarCnae(cliente?.cnae ?? ''),
    regimeTributario: cliente?.regimeTributario ?? '',
    finalidadeCompra: cliente?.finalidadeCompra ?? '',
    inscricaoMunicipal: cliente?.inscricaoMunicipal ?? '',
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
  const inscricao = valores.inscricaoEstadual.replace(/[^0-9a-z]/gi, '')
  if (
    inscricao
      ? !/\d/.test(inscricao) || inscricao.length > 20
      : valores.indicadorIe === CONTRIBUINTE
  ) {
    erros.inscricaoEstadual = 'Informe o número da inscrição estadual.'
  }
  if (valores.cnae && soNumeros(valores.cnae).length !== 7) erros.cnae = 'Informe os 7 dígitos.'
  return erros
}

export function FormularioCliente({ cliente, aoFechar, aoSalvar }: FormularioClienteProps) {
  const idForm = useId()
  const refNumero = useRef<HTMLInputElement>(null)
  const [valores, setValores] = useState(() => valoresIniciais(cliente))
  const [aba, setAba] = useState<'dados' | 'preferencias' | 'fiscal'>('dados')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const documentoAtual = cliente ? limparDocumento(cliente.cpf) : undefined
  const erros = tentou ? validar(valores, documentoAtual) : {}
  const { dados: campos } = useConsulta(listarCamposPreferencia)
  /** Só o que a pessoa mexeu; o resto continua como está gravado. */
  const [preferidos, setPreferidos] = useState<Record<number, string>>({})
  const gravado = (campoId: number) =>
    cliente?.preferencias?.find((preferencia) => preferencia.campoId === campoId)?.valor ?? ''

  const buscaCep = useBuscaCep({
    textoEncontrado: 'Endereço preenchido. Confira e complete o número.',
    aoEncontrar: (endereco) => {
      setValores((atuais) => ({ ...atuais, ...endereco }))
      refNumero.current?.focus()
    },
  })

  /** O que a base não tem não apaga o que já foi digitado. */
  function preencher(empresa: EmpresaCnpj) {
    const telefone = soNumeros(empresa.telefone)
    setValores((atuais) => ({
      ...atuais,
      nome: atuais.nome.trim() ? atuais.nome : empresa.razaoSocial,
      email: empresa.email || atuais.email,
      telefone: telefone.length === 10 ? formatarTelefone(telefone) : atuais.telefone,
      celular: telefone.length === 11 ? formatarTelefone(telefone) : atuais.celular,
      cep: empresa.cep ? formatarCep(empresa.cep) : atuais.cep,
      logradouro: empresa.logradouro.slice(0, 150) || atuais.logradouro,
      numero: empresa.numero.slice(0, 10) || atuais.numero,
      complemento: empresa.complemento.slice(0, 100) || atuais.complemento,
      bairro: empresa.bairro.slice(0, 100) || atuais.bairro,
      cidade: empresa.cidade.slice(0, 100) || atuais.cidade,
      uf: empresa.uf || atuais.uf,
      codigoIbge: empresa.codigoIbge || atuais.codigoIbge,
    }))
  }

  function mudar(nome: CampoTexto, valor: string) {
    setValores((atuais) => ({ ...atuais, [nome]: valor }))
  }

  function campo(
    nome: CampoTexto,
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

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    const comErro = Object.keys(validar(valores, documentoAtual))
    if (comErro.length > 0) {
      // Mostra a aba em que está o erro.
      setAba(comErro.every((nome) => NA_ABA_FISCAL.includes(nome)) ? 'fiscal' : 'dados')
      return
    }

    const { indicadorIe, orgaoPublico, aceitaMensagens, ...textos } = valores
    const mudados = Object.entries(preferidos).map(([campoId, valor]) => ({
      campoId: Number(campoId),
      valor: valor.trim(),
    }))
    const entrada = {
      ...Object.fromEntries(Object.entries(textos).map(([nome, valor]) => [nome, valor.trim()])),
      indicadorIe: indicadorIe ? Number(indicadorIe) : null,
      orgaoPublico,
      aceitaMensagens,
      preferencias: mudados.length > 0 ? mudados : null,
    } as ClienteEntrada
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
      <form id={idForm} onSubmit={enviar} noValidate>
        <Abas
          rotulo="Partes do cadastro"
          ativa={aba}
          aoMudar={setAba}
          abas={[
            {
              id: 'dados',
              titulo: 'Dados',
              conteudo: (
                <div className="grid gap-4 sm:grid-cols-6">
                  <div className="sm:col-span-6">
                    {campo('nome', 'Nome', undefined, {
                      required: true,
                     
                      maxLength: 255,
                    })}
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
                    {campo('dataNascimento', 'Data de nascimento', undefined, { type: 'date' })}
                  </div>
                  <div className="self-end sm:col-span-3">
                    <CaixaMarcar
                      rotulo="Pode receber mensagens"
                      dica="Desmarque se a pessoa pediu para não receber."
                      checked={valores.aceitaMensagens}
                      onChange={(evento) =>
                        setValores((atuais) => ({ ...atuais, aceitaMensagens: evento.target.checked }))
                      }
                    />
                  </div>
                  <div className="empty:hidden sm:col-span-6">
                    <BotaoCnpj documento={valores.cpf} aoEncontrar={preencher} />
                  </div>
                  <div className="sm:col-span-3">
                    {campo(
                      'telefone',
                      'Telefone',
                      (texto) => formatarTelefone(soNumeros(texto).slice(0, 10)),
                      {
                        type: 'tel',
                        placeholder: '(43) 3322-0000',
                      },
                    )}
                  </div>
                  <div className="sm:col-span-3">
                    {campo('celular', 'Celular', formatarTelefone, {
                      type: 'tel',
                      placeholder: '(43) 99999-0000',
                    })}
                  </div>
                  <div className="empty:hidden sm:col-span-6">
                    <AvisoDdd telefones={[valores.telefone, valores.celular]} uf={valores.uf} />
                  </div>

                  <h3 className="border-t border-borda pt-4 font-semibold sm:col-span-6">
                    Endereço
                  </h3>
                  {soTemTexto && (
                    <p className="text-sm text-texto-suave sm:col-span-6">
                      Endereço atual: {cliente.endereco}. Ele continua valendo até você preencher os
                      campos.
                    </p>
                  )}
                  <div className="sm:col-span-2">
                    <Campo
                      rotulo="CEP"
                      value={valores.cep}
                      onChange={(evento) => {
                        mudar('cep', formatarCep(evento.target.value))
                        void buscaCep.procurar(evento.target.value)
                      }}
                      erro={erros.cep}
                      placeholder="00000-000"
                      {...numerico}
                    />
                  </div>
                  <p role="status" className="self-end pb-2 text-sm text-texto-suave sm:col-span-4">
                    {buscaCep.aviso ?? (buscaCep.desligada ? '' : 'Com o CEP completo, o endereço é preenchido sozinho.')}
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
                  <div className="sm:col-span-3">
                    {campo('bairro', 'Bairro', undefined, { maxLength: 100 })}
                  </div>
                  <div className="sm:col-span-3">
                    {campo('cidade', 'Cidade', undefined, { maxLength: 100 })}
                  </div>
                  <div className="sm:col-span-1">{campo('uf', 'UF', formatarUf)}</div>
                  <div className="sm:col-span-2">
                    {campo('codigoIbge', 'Código IBGE', formatarCodigoIbge, numerico)}
                  </div>

                  <div className="border-t border-borda pt-4 sm:col-span-6">
                    <AreaTexto
                      rotulo="Observações"
                      value={valores.observacoes}
                      onChange={(evento) => mudar('observacoes', evento.target.value)}
                      placeholder="Preferências, combinados, anotações gerais..."
                    />
                  </div>
                </div>
              ),
            },
            {
              id: 'preferencias',
              titulo: 'Preferências',
              conteudo: (
                <div className="grid gap-4 sm:grid-cols-2">
                  <p className="text-sm text-texto-suave sm:col-span-2">
                    Aparecem no pedido de venda quando o cliente é escolhido. Os campos são definidos em Configurações.
                  </p>
                  {(campos ?? [])
                    .filter((item) => item.ativo)
                    .map((item) => (
                      <Campo
                        key={item.id}
                        rotulo={item.nome}
                        maxLength={200}
                        value={preferidos[item.id] ?? gravado(item.id)}
                        onChange={(evento) =>
                          setPreferidos((atuais) => ({ ...atuais, [item.id]: evento.target.value }))
                        }
                      />
                    ))}
                </div>
              ),
            },
            {
              id: 'fiscal',
              titulo: 'Fiscal',
              conteudo: (
                <div className="grid gap-4 sm:grid-cols-2">
                  <Selecao
                    rotulo="Atividade"
                    textoVazio="Não informada"
                    opcoes={OPCOES_ATIVIDADE}
                    value={valores.atividade}
                    onChange={(evento) => mudar('atividade', evento.target.value)}
                  />
                  <Selecao
                    rotulo="Para que compra"
                    textoVazio="Não informado"
                    opcoes={OPCOES_FINALIDADE}
                    value={valores.finalidadeCompra}
                    onChange={(evento) => mudar('finalidadeCompra', evento.target.value)}
                  />
                  {campo('cnae', 'CNAE principal', formatarCnae, {
                    ...numerico,
                    placeholder: '0000-0/00',
                  })}
                  <Selecao
                    rotulo="Regime tributário"
                    textoVazio="Não informado"
                    opcoes={OPCOES_REGIME}
                    value={valores.regimeTributario}
                    onChange={(evento) => mudar('regimeTributario', evento.target.value)}
                  />
                  <Selecao
                    rotulo="Contribuinte do ICMS"
                    textoVazio="Não informado"
                    opcoes={OPCOES_INDICADOR_IE}
                    dica="Define quais CFOP e CST o pedido de venda aceita."
                    value={valores.indicadorIe}
                    onChange={(evento) =>
                      setValores((atuais) => ({
                        ...atuais,
                        indicadorIe: evento.target.value,
                        // O isento não tem número para informar.
                        inscricaoEstadual:
                          evento.target.value === ISENTO ? '' : atuais.inscricaoEstadual,
                      }))
                    }
                  />
                  {campo('inscricaoEstadual', 'Inscrição estadual', undefined, {
                    required: valores.indicadorIe === CONTRIBUINTE,
                    disabled: valores.indicadorIe === ISENTO,
                    maxLength: 25,
                  })}
                  {campo('inscricaoMunicipal', 'Inscrição municipal', undefined, {
                    maxLength: 15,
                  })}
                  <div className="sm:col-span-2">
                    <CaixaMarcar
                      rotulo="É órgão público"
                      dica="Marque para prefeituras, autarquias e outros órgãos do governo."
                      checked={valores.orgaoPublico}
                      onChange={(evento) =>
                        setValores((atuais) => ({ ...atuais, orgaoPublico: evento.target.checked }))
                      }
                    />
                  </div>
                </div>
              ),
            },
          ]}
        />
      </form>
      {cliente && <EnderecosCliente clienteId={cliente.id} />}
    </Modal>
  )
}
