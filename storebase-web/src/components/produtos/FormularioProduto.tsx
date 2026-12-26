import { type ComponentProps, type FormEvent, useEffect, useId, useState } from 'react'
import { toast } from 'sonner'
import { useIntegracoes } from '../../hooks/useIntegracoes'
import { useNomesLocalizacao } from '../../hooks/useNomesLocalizacao'
import { useConsulta } from '../../hooks/useConsulta'
import { listarCategorias } from '../../services/categorias'
import { listarCodigosFiscais } from '../../services/tributos'
import { atualizarProduto, cadastrarProduto, salvarFotoProduto } from '../../services/produtos'
import { listarConversoes, salvarConversoes } from '../../services/v45'
import type { Produto, Promocao } from '../../types'
import type { Livro } from '../../types/paineis'
import { dataIso } from '../../utils/datas'
import { formatarCest, formatarNcm, OPCOES_ORIGEM } from '../../utils/fiscal'
import { formatarCodigo, formatarMargem, soNumeros } from '../../utils/formatadores'
import { formatarQuantidade, lerQuantidade } from '../../utils/quantidade'
import { Abas, Botao, CaixaMarcar, Campo, Modal, Selecao } from '../ui'
import { BuscaIsbn } from './BuscaIsbn'
import { BuscaNcm } from './BuscaNcm'
import { CodigosDoProduto } from './CodigosDoProduto'
import { type Extras, FichaEPrecos } from './FichaEPrecos'
import { horarioIncompleto } from '../../utils/horario'
import { FotoDoProduto } from './FotoDoProduto'
import { buscarFicha, listarHorarios, marcarForaDeLinha, salvarFicha, salvarHorarios } from '../../services/precos'
import { type LinhaConversao, UnidadesDoProduto } from './UnidadesDoProduto'

interface FormularioProdutoProps {
  /** Sem produto, o formulário cadastra um novo. */
  produto: Produto | null
  aoFechar: () => void
  aoSalvar: () => void
}

/** Os campos ficam como texto enquanto a pessoa digita. */
function valoresIniciais(produto: Produto | null) {
  return {
    nome: produto?.nome ?? '',
    codigo: produto?.codigo ?? '',
    codigoBarras: produto?.codigoBarras ?? '',
    categoria: produto?.categoria ?? '',
    marca: produto?.marca ?? '',
    precoVenda: produto ? String(produto.precoVenda) : '',
    custo: produto ? String(produto.custo) : '',
    precoPromocional: produto?.promocao ? String(produto.promocao.preco) : '',
    promocaoInicio: produto?.promocao?.inicio ?? '',
    promocaoFim: produto?.promocao?.fim ?? '',
    quantidadeEstoque: formatarQuantidade(produto?.quantidadeEstoque ?? 0),
    estoqueMinimo: formatarQuantidade(produto?.estoqueMinimo ?? 10),
    casasQuantidade: String(produto?.casasQuantidade ?? 0),
    icms: produto?.icms ? String(produto.icms) : '',
    ipi: produto?.ipi ? String(produto.ipi) : '',
    pis: produto?.pis ? String(produto.pis) : '',
    cofins: produto?.cofins ? String(produto.cofins) : '',
    // Código antigo com dígitos demais aparece como está, sem ser cortado pela máscara.
    ncm: soNumeros(produto?.ncm ?? '').length > 8 ? produto!.ncm! : formatarNcm(produto?.ncm ?? ''),
    cest: formatarCest(produto?.cest ?? ''),
    origem: String(produto?.origem ?? 0),
    unidadeTributavel: produto?.unidadeTributavel ?? 'UN',
    incideImpostoSeletivo: produto?.incideImpostoSeletivo ?? false,
    cfop: produto?.cfop ?? '',
    cst: produto?.cst ?? '',
    corredor: produto?.corredor ?? '',
    prateleira: produto?.prateleira ?? '',
    gaveta: produto?.gaveta ?? '',
  }
}

type Valores = ReturnType<typeof valoresIniciais>
type CampoTexto = Exclude<keyof Valores, 'incideImpostoSeletivo'>
type Erros = Partial<Record<CampoTexto, string>>

const IMPOSTOS = ['icms', 'ipi', 'pis', 'cofins'] as const
/** Campos da aba Impostos que têm conferência. */
const NA_ABA_IMPOSTOS: readonly string[] = [...IMPOSTOS, 'ncm', 'cest', 'unidadeTributavel']
const QUANTIDADES = ['quantidadeEstoque', 'estoqueMinimo'] as const

/** As mesmas regras do servidor. A promoção que já acabou não trava o resto do cadastro. */
function validarPromocao(valores: Valores, atual: Promocao | null): Erros {
  const { precoPromocional, promocaoInicio: inicio, promocaoFim: fim } = valores
  if (!precoPromocional && !inicio && !fim) return {}
  const hoje = dataIso(new Date())
  const preco = Number(precoPromocional)
  const igual = atual?.preco === preco && atual.inicio === inicio && atual.fim === fim
  if (igual && fim < hoje) return {}

  const erros: Erros = {}
  if (!(preco > 0)) erros.precoPromocional = 'Informe o preço da promoção.'
  else if (preco >= Number(valores.precoVenda)) {
    erros.precoPromocional = 'Deve ser menor que o preço de venda.'
  }
  if (!inicio) erros.promocaoInicio = 'Informe o início.'
  if (!fim) erros.promocaoFim = 'Informe o fim.'
  else if (inicio && fim < inicio) erros.promocaoFim = 'O fim não pode ser antes do início.'
  else if (fim < hoje) erros.promocaoFim = 'Esta data já passou.'
  return erros
}

function validar(valores: Valores, ncmAtual: string, promocaoAtual: Promocao | null): Erros {
  const erros: Erros = {}
  if (!valores.nome.trim()) erros.nome = 'Informe o nome.'
  if (!valores.codigo.trim()) erros.codigo = 'Informe a referência.'
  if (!(Number(valores.precoVenda) > 0)) erros.precoVenda = 'Informe um preço maior que zero.'
  Object.assign(erros, validarPromocao(valores, promocaoAtual))
  if (Number(valores.custo) < 0) erros.custo = 'O custo não pode ser negativo.'
  const casas = Number(valores.casasQuantidade)
  for (const campo of QUANTIDADES) {
    const numero = lerQuantidade(valores[campo])
    if (!(numero >= 0) || Number(numero.toFixed(casas)) !== numero) {
      erros[campo] =
        casas === 0
          ? 'Informe um número inteiro, zero ou maior.'
          : `Informe zero ou mais, com até ${casas} ${casas === 1 ? 'casa' : 'casas'}.`
    }
  }
  for (const campo of IMPOSTOS) {
    const numero = Number(valores[campo])
    if (numero < 0 || numero > 100) erros[campo] = 'Informe um percentual de 0 a 100.'
  }
  const ncm = soNumeros(valores.ncm)
  // Como no servidor, o NCM de um cadastro antigo só é conferido quando muda.
  if (ncm && ncm.length !== 8 && ncm !== ncmAtual) erros.ncm = 'Informe os 8 dígitos.'
  if (valores.cest && soNumeros(valores.cest).length !== 7) erros.cest = 'Informe os 7 dígitos.'
  if (!valores.unidadeTributavel.trim()) erros.unidadeTributavel = 'Informe a unidade.'
  return erros
}

export function FormularioProduto({ produto, aoFechar, aoSalvar }: FormularioProdutoProps) {
  const idForm = useId()
  const [valores, setValores] = useState(() => valoresIniciais(produto))
  const nomesLocal = useNomesLocalizacao()
  const [aba, setAba] = useState<'dados' | 'impostos' | 'unidades' | 'ficha'>('dados')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  /** Indefinida enquanto a foto não muda; nula para tirar. */
  const [foto, setFoto] = useState<string | null>()
  /** Indefinidas enquanto não chegam; só são gravadas quando mudam. */
  const [conversoes, setConversoes] = useState<LinhaConversao[] | undefined>(produto ? undefined : [])
  const [mudouUnidades, setMudouUnidades] = useState(false)
  useEffect(() => {
    if (!produto) return
    listarConversoes(produto.id).then(
      (lista) =>
        setConversoes(
          lista.map((c) => ({ unidade: c.unidade, fator: String(c.fator), fornecedorId: String(c.fornecedorId ?? '') })),
        ),
      () => {},
    )
  }, [produto])
  /** Indefinidos enquanto não chegam; só são gravados quando mudam. */
  const [extras, setExtras] = useState<Extras | undefined>(
    produto ? undefined : { ficha: { descricao: '', especificacoes: '' }, horarios: [], foraDeLinha: false },
  )
  const [extrasIniciais, setExtrasIniciais] = useState<Extras | undefined>(extras)
  useEffect(() => {
    if (!produto) return
    Promise.all([buscarFicha(produto.id), listarHorarios(produto.id)]).then(
      ([ficha, horarios]) => {
        const lidos = {
          ficha,
          horarios: horarios.map((h) => ({ ...h, inicio: h.inicio.slice(0, 5), fim: h.fim.slice(0, 5), preco: String(h.preco) })),
          foraDeLinha: produto.foraDeLinha,
        }
        setExtras(lidos)
        setExtrasIniciais(lidos)
      },
      () => {},
    )
  }, [produto])
  const integracoes = useIntegracoes()

  /** O livro entra nos campos do cadastro, que ainda podem ser ajustados antes de salvar. */
  function usarLivro(livro: Livro) {
    const nome = [livro.titulo, livro.autores.join(', ')].filter(Boolean).join(' - ')
    setValores((atuais) => ({
      ...atuais,
      nome: nome.slice(0, 255),
      marca: livro.editora?.slice(0, 100) ?? atuais.marca,
      codigoBarras: livro.isbn,
    }))
    if (livro.sinopse) {
      setExtras(
        (atuais) =>
          atuais && {
            ...atuais,
            ficha: { ...atuais.ficha, descricao: atuais.ficha.descricao || livro.sinopse!.slice(0, 2000) },
          },
      )
    }
  }

  const ncmAtual = soNumeros(produto?.ncm ?? '')
  const promocaoAtual = produto?.promocao ?? null
  const temPromocao = Boolean(
    valores.precoPromocional || valores.promocaoInicio || valores.promocaoFim,
  )
  const { dados: categorias } = useConsulta(listarCategorias)
  const nomesCategorias = categorias?.map(({ nome }) => nome) ?? []
  // Até a lista chegar, a categoria do produto continua escolhida.
  if (valores.categoria && !nomesCategorias.includes(valores.categoria)) {
    nomesCategorias.unshift(valores.categoria)
  }
  const { dados: codigos } = useConsulta(listarCodigosFiscais)
  const limite = categorias?.find(({ nome }) => nome === valores.categoria)?.limiteDesconto
  const erros = tentou ? validar(valores, ncmAtual, promocaoAtual) : {}
  const preco = Number(valores.precoVenda)
  const custo = Number(valores.custo)
  // O custo e a quantidade do kit vêm dos produtos dele.
  const kit = produto?.kit ?? false

  function campo(
    nome: CampoTexto,
    rotulo: string,
    extras?: Partial<ComponentProps<typeof Campo>>,
    formatar: (texto: string) => string = (texto) => texto,
  ) {
    return (
      <Campo
        rotulo={rotulo}
        value={valores[nome]}
        onChange={(evento) => setValores({ ...valores, [nome]: formatar(evento.target.value) })}
        erro={erros[nome]}
        {...extras}
      />
    )
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    const comErro = Object.keys(validar(valores, ncmAtual, promocaoAtual))
    if (comErro.length > 0) {
      // Mostra a aba em que está o erro.
      setAba(comErro.every((nome) => NA_ABA_IMPOSTOS.includes(nome)) ? 'impostos' : 'dados')
      return
    }

    if (extras?.horarios.some(horarioIncompleto)) {
      setAba('ficha')
      return
    }

    const entrada = {
      nome: valores.nome.trim(),
      codigo: valores.codigo.trim(),
      // Vazio apaga o código gravado; nulo faria o servidor manter.
      codigoBarras: valores.codigoBarras.trim(),
      categoria: valores.categoria,
      marca: valores.marca.trim(),
      corredor: valores.corredor.trim(),
      prateleira: valores.prateleira.trim(),
      gaveta: valores.gaveta.trim(),
      precoVenda: preco,
      custo,
      promocao: {
        preco: temPromocao ? Number(valores.precoPromocional) : null,
        inicio: valores.promocaoInicio || null,
        fim: valores.promocaoFim || null,
      },
      quantidadeEstoque: lerQuantidade(valores.quantidadeEstoque),
      estoqueMinimo: lerQuantidade(valores.estoqueMinimo),
      casasQuantidade: Number(valores.casasQuantidade),
      icms: Number(valores.icms),
      ipi: Number(valores.ipi),
      pis: Number(valores.pis),
      cofins: Number(valores.cofins),
      ncm: valores.ncm.trim(),
      cest: valores.cest,
      origem: Number(valores.origem),
      unidadeTributavel: valores.unidadeTributavel.trim(),
      incideImpostoSeletivo: valores.incideImpostoSeletivo,
      cfop: valores.cfop.trim(),
      cst: valores.cst.trim(),
    }
    setSalvando(true)
    try {
      let id = produto?.id
      if (produto) {
        const quantidadeAnterior = produto.quantidadeEstoque
        await atualizarProduto(produto.id, { ...entrada, quantidadeAnterior })
      } else {
        id = await cadastrarProduto(entrada)
      }
      // O produto já está salvo: se só a foto falhar, o aviso aparece e dá para tentar na edição.
      if (foto !== undefined) await salvarFotoProduto(id!, foto).catch(() => {})
      if (mudouUnidades && conversoes) {
        await salvarConversoes(
          id!,
          conversoes
            .filter((c) => c.unidade || c.fator)
            .map((c) => ({
              unidade: c.unidade,
              fator: Number(c.fator),
              fornecedorId: c.fornecedorId ? Number(c.fornecedorId) : null,
            })),
        ).catch(() => {})
      }
      // Como a foto: o produto já está salvo, e o que falhar avisa sozinho.
      if (extras) {
        const mudou = (parte: keyof Extras) => JSON.stringify(extras[parte]) !== JSON.stringify(extrasIniciais?.[parte] ?? extras[parte])
        const novo = !produto
        if (novo ? extras.ficha.descricao || extras.ficha.especificacoes : mudou('ficha')) {
          await salvarFicha(id!, extras.ficha).catch(() => {})
        }
        if (novo ? extras.horarios.length : mudou('horarios')) {
          await salvarHorarios(id!, extras.horarios.map((h) => ({ ...h, preco: Number(h.preco) }))).catch(() => {})
        }
        if (novo ? extras.foraDeLinha : mudou('foraDeLinha')) {
          await marcarForaDeLinha(id!, extras.foraDeLinha).catch(() => {})
        }
      }
      toast.success(produto ? 'Produto atualizado.' : 'Produto cadastrado.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  const dinheiro = { type: 'number', min: 0, step: 0.01, inputMode: 'decimal' } as const
  const quantidade = { inputMode: 'decimal' } as const

  return (
    <Modal
      aberto
      titulo={produto ? `Editar produto ${formatarCodigo(produto.id)}` : 'Novo produto'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {produto ? 'Salvar alterações' : 'Cadastrar produto'}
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
                <div className="grid gap-4 sm:grid-cols-2">
                  <div className="sm:col-span-2">
                    {campo('nome', 'Nome', { required: true, maxLength: 255 })}
                  </div>
                  {campo('codigo', 'Referência', {
                    required: true,
                    maxLength: 50,
                    placeholder: 'Ex.: NB-001',
                  })}
                  {campo('codigoBarras', 'Código de barras', {
                    maxLength: 50,
                    // O leitor termina com Enter, que não pode salvar o formulário no meio.
                    onKeyDown: (evento) => {
                      if (evento.key === 'Enter') evento.preventDefault()
                    },
                  })}
                  {integracoes?.isbn && (
                    <div className="empty:hidden sm:col-span-2">
                      <BuscaIsbn codigo={valores.codigoBarras} aoUsar={usarLivro} />
                    </div>
                  )}
                  <FotoDoProduto produtoId={produto?.id} nova={foto} aoMudar={setFoto} />
                  {campo('marca', 'Marca', { maxLength: 100 })}
                  <div>
                    <Selecao
                      rotulo="Categoria"
                      textoVazio="Sem categoria"
                      opcoes={nomesCategorias.map((nome) => ({ valor: nome, texto: nome }))}
                      value={valores.categoria}
                      onChange={(evento) =>
                        setValores({ ...valores, categoria: evento.target.value })
                      }
                      dica={
                        typeof limite === 'number'
                          ? `Desconto de até ${limite.toLocaleString('pt-BR')}% no pedido de venda.`
                          : 'Para cadastrar outra, abra Produtos, Categoria no menu.'
                      }
                    />
                  </div>
                  {campo('precoVenda', 'Preço de venda (R$)', { ...dinheiro, required: true })}
                  {campo('custo', 'Preço de custo (R$)', { ...dinheiro, readOnly: kit })}
                  <div className="sm:col-span-2">
                    <Campo
                      rotulo="Margem"
                      readOnly
                      value={formatarMargem(preco, custo)}
                      dica={
                        preco > 0 && custo > preco
                          ? 'Atenção: o custo está maior que o preço de venda.'
                          : 'Calculada sobre o preço de venda.'
                      }
                      className="bg-rebaixado"
                    />
                  </div>
                  {kit ? (
                    <p className="text-sm text-texto-suave sm:col-span-2">
                      Este é um kit: o custo e o estoque vêm dos produtos dele. Para mudar o que ele
                      leva, abra Produtos, Kits.
                    </p>
                  ) : (
                    <>
                      {campo('quantidadeEstoque', 'Quantidade em estoque', {
                        ...quantidade,
                        required: true,
                      })}
                      {campo('estoqueMinimo', 'Estoque mínimo', { ...quantidade, required: true })}
                      <Selecao
                        rotulo="Vende em fração?"
                        dica="Para peso, metro ou litro. A quantidade aceita as casas escolhidas."
                        opcoes={[
                          { valor: '0', texto: 'Não, só inteiro' },
                          { valor: '1', texto: 'Sim, 1 casa (0,5)' },
                          { valor: '2', texto: 'Sim, 2 casas (0,25)' },
                          { valor: '3', texto: 'Sim, 3 casas (0,125)' },
                        ]}
                        value={valores.casasQuantidade}
                        onChange={(e) => setValores({ ...valores, casasQuantidade: e.target.value })}
                      />
                    </>
                  )}
                  <div className="grid gap-4 sm:col-span-2 sm:grid-cols-3">
                    {campo('corredor', nomesLocal.corredor, { maxLength: 20 })}
                    {campo('prateleira', nomesLocal.prateleira, { maxLength: 20 })}
                    {campo('gaveta', nomesLocal.gaveta, { maxLength: 20 })}
                  </div>
                  <div className="flex flex-wrap items-center justify-between gap-2 border-t border-borda pt-4 sm:col-span-2">
                    <h3 className="font-semibold">Promoção</h3>
                    {temPromocao && (
                      <Botao
                        variante="secundario"
                        onClick={() =>
                          setValores({
                            ...valores,
                            precoPromocional: '',
                            promocaoInicio: '',
                            promocaoFim: '',
                          })
                        }
                      >
                        Tirar promoção
                      </Botao>
                    )}
                  </div>
                  <p className="text-sm text-texto-suave sm:col-span-2">
                    Vale do início ao fim, com os dois dias incluídos. Depois, o preço de venda volta
                    sozinho. Orçamentos já feitos não mudam.
                  </p>
                  <div className="sm:col-span-2">
                    {campo('precoPromocional', 'Preço promocional (R$)', {
                      ...dinheiro,
                      dica:
                        Number(valores.precoPromocional) > 0
                          ? `Margem na promoção: ${formatarMargem(Number(valores.precoPromocional), custo)}.`
                          : undefined,
                    })}
                  </div>
                  {campo('promocaoInicio', 'Início', { type: 'date' })}
                  {campo('promocaoFim', 'Fim', { type: 'date', min: valores.promocaoInicio })}
                </div>
              ),
            },
            {
              id: 'impostos',
              titulo: 'Impostos',
              conteudo: (
                <div className="grid gap-4 sm:grid-cols-2">
                  {campo(
                    'ncm',
                    'NCM',
                    { inputMode: 'numeric', placeholder: 'Ex.: 8471.30.19' },
                    formatarNcm,
                  )}
                  <div className="sm:col-span-2">
                    <BuscaNcm
                      ncm={valores.ncm}
                      aoEscolher={(codigo) =>
                        setValores({ ...valores, ncm: formatarNcm(codigo) })
                      }
                    />
                  </div>
                  {campo(
                    'cest',
                    'CEST',
                    { inputMode: 'numeric', placeholder: '00.000.00' },
                    formatarCest,
                  )}
                  <div className="sm:col-span-2">
                    <Selecao
                      rotulo="Origem da mercadoria"
                      opcoes={OPCOES_ORIGEM}
                      value={valores.origem}
                      onChange={(evento) => setValores({ ...valores, origem: evento.target.value })}
                    />
                  </div>
                  {campo(
                    'unidadeTributavel',
                    'Unidade tributável',
                    { required: true, maxLength: 6, placeholder: 'Ex.: UN, KG, L' },
                    (texto) => texto.toUpperCase(),
                  )}
                  <div className="self-end">
                    <CaixaMarcar
                      rotulo="Incide Imposto Seletivo"
                      checked={valores.incideImpostoSeletivo}
                      onChange={(evento) =>
                        setValores({ ...valores, incideImpostoSeletivo: evento.target.checked })
                      }
                    />
                  </div>
                  <h3 className="border-t border-borda pt-4 font-semibold sm:col-span-2">
                    No pedido de venda
                  </h3>
                  <p className="text-sm text-texto-suave sm:col-span-2">
                    O pedido de venda sugere estes códigos, e dá para trocar em cada item sem mudar o cadastro.
                    {codigos?.disponivel === false &&
                      ' Para escolher numa lista, cadastre o regime da loja em Configurações.'}
                  </p>
                  {codigos?.disponivel ? (
                    <CodigosDoProduto
                      codigos={codigos}
                      cfop={valores.cfop}
                      cst={valores.cst}
                      aoMudar={(novos) => setValores({ ...valores, ...novos })}
                    />
                  ) : (
                    <>
                      {campo('cfop', 'CFOP', { maxLength: 10, placeholder: 'Ex.: 5102', dica: '5 dentro do estado, 6 para fora.' })}
                      {campo('cst', 'CST ou CSOSN', { maxLength: 5, placeholder: 'Ex.: 00', dica: 'Situação do ICMS. No Simples, é o CSOSN.' })}
                    </>
                  )}
                  <h3 className="border-t border-borda pt-4 font-semibold sm:col-span-2">
                    Dados informativos
                  </h3>
                  <p className="text-sm text-texto-suave sm:col-span-2">
                    Estes percentuais não entram em nenhum cálculo: o pedido de venda usa os da matriz
                    tributária.
                  </p>
                  {campo('icms', 'ICMS (%)', dinheiro)}
                  {campo('ipi', 'IPI (%)', dinheiro)}
                  {campo('pis', 'PIS (%)', dinheiro)}
                  {campo('cofins', 'COFINS (%)', dinheiro)}
                </div>
              ),
            },
            {
              id: 'unidades' as const,
              titulo: 'Unidades',
              conteudo: conversoes ? (
                <UnidadesDoProduto
                  linhas={conversoes}
                  aoMudar={(linhas) => {
                    setConversoes(linhas)
                    setMudouUnidades(true)
                  }}
                />
              ) : (
                <p className="text-sm text-texto-suave">Carregando...</p>
              ),
            },
            {
              id: 'ficha' as const,
              titulo: 'Ficha e horários',
              conteudo: extras ? (
                <FichaEPrecos produto={produto} extras={extras} aoMudar={setExtras} />
              ) : (
                <p className="text-sm text-texto-suave">Carregando...</p>
              ),
            },
          ]}
        />
      </form>
    </Modal>
  )
}
