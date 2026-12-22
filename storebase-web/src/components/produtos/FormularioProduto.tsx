import { type ComponentProps, type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { atualizarProduto, cadastrarProduto } from '../../services/produtos'
import type { Produto } from '../../types'
import { formatarCodigo, formatarMargem } from '../../utils/formatadores'
import { Abas, Botao, Campo, Modal } from '../ui'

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
    precoVenda: produto ? String(produto.precoVenda) : '',
    custo: produto ? String(produto.custo) : '',
    quantidadeEstoque: String(produto?.quantidadeEstoque ?? 0),
    estoqueMinimo: String(produto?.estoqueMinimo ?? 10),
    icms: produto?.icms ? String(produto.icms) : '',
    ipi: produto?.ipi ? String(produto.ipi) : '',
    pis: produto?.pis ? String(produto.pis) : '',
    cofins: produto?.cofins ? String(produto.cofins) : '',
    ncm: produto?.ncm ?? '',
    cfop: produto?.cfop ?? '',
    cst: produto?.cst ?? '',
  }
}

type Valores = ReturnType<typeof valoresIniciais>
type Erros = Partial<Record<keyof Valores, string>>

const IMPOSTOS = ['icms', 'ipi', 'pis', 'cofins'] as const
const INTEIROS = ['quantidadeEstoque', 'estoqueMinimo'] as const

function validar(valores: Valores): Erros {
  const erros: Erros = {}
  if (!valores.nome.trim()) erros.nome = 'Informe o nome.'
  if (!valores.codigo.trim()) erros.codigo = 'Informe a referência.'
  if (!(Number(valores.precoVenda) > 0)) erros.precoVenda = 'Informe um preço maior que zero.'
  if (Number(valores.custo) < 0) erros.custo = 'O custo não pode ser negativo.'
  for (const campo of INTEIROS) {
    const numero = Number(valores[campo])
    if (valores[campo] === '' || !Number.isInteger(numero) || numero < 0) {
      erros[campo] = 'Informe um número inteiro, zero ou maior.'
    }
  }
  for (const campo of IMPOSTOS) {
    const numero = Number(valores[campo])
    if (numero < 0 || numero > 100) erros[campo] = 'Informe um percentual de 0 a 100.'
  }
  return erros
}

export function FormularioProduto({ produto, aoFechar, aoSalvar }: FormularioProdutoProps) {
  const idForm = useId()
  const [valores, setValores] = useState(() => valoresIniciais(produto))
  const [aba, setAba] = useState<'dados' | 'impostos'>('dados')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const erros = tentou ? validar(valores) : {}
  const preco = Number(valores.precoVenda)
  const custo = Number(valores.custo)

  function campo(nome: keyof Valores, rotulo: string, extras?: Partial<ComponentProps<'input'>>) {
    return (
      <Campo
        rotulo={rotulo}
        value={valores[nome]}
        onChange={(evento) => setValores({ ...valores, [nome]: evento.target.value })}
        erro={erros[nome]}
        {...extras}
      />
    )
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    const comErro = Object.keys(validar(valores))
    if (comErro.length > 0) {
      // Mostra a aba em que está o erro.
      const soImpostos = comErro.every((nome) => (IMPOSTOS as readonly string[]).includes(nome))
      setAba(soImpostos ? 'impostos' : 'dados')
      return
    }

    const entrada = {
      nome: valores.nome.trim(),
      codigo: valores.codigo.trim(),
      // Vazio apaga o código gravado; nulo faria o servidor manter.
      codigoBarras: valores.codigoBarras.trim(),
      categoria: valores.categoria.trim(),
      precoVenda: preco,
      custo,
      quantidadeEstoque: Number(valores.quantidadeEstoque),
      estoqueMinimo: Number(valores.estoqueMinimo),
      icms: Number(valores.icms),
      ipi: Number(valores.ipi),
      pis: Number(valores.pis),
      cofins: Number(valores.cofins),
      ncm: valores.ncm.trim(),
      cfop: valores.cfop.trim(),
      cst: valores.cst.trim(),
    }
    setSalvando(true)
    try {
      if (produto) await atualizarProduto(produto.id, entrada)
      else await cadastrarProduto(entrada)
      toast.success(produto ? 'Produto atualizado.' : 'Produto cadastrado.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  const dinheiro = { type: 'number', min: 0, step: 0.01, inputMode: 'decimal' } as const
  const inteiro = { type: 'number', min: 0, step: 1, inputMode: 'numeric' } as const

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
                    {campo('nome', 'Nome', { required: true, autoFocus: true, maxLength: 255 })}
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
                  <div className="sm:col-span-2">
                    {campo('categoria', 'Categoria', { maxLength: 100 })}
                  </div>
                  {campo('precoVenda', 'Preço de venda (R$)', { ...dinheiro, required: true })}
                  {campo('custo', 'Preço de custo (R$)', dinheiro)}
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
                  {campo('quantidadeEstoque', 'Quantidade em estoque', {
                    ...inteiro,
                    required: true,
                  })}
                  {campo('estoqueMinimo', 'Estoque mínimo', { ...inteiro, required: true })}
                </div>
              ),
            },
            {
              id: 'impostos',
              titulo: 'Impostos',
              conteudo: (
                <div className="grid gap-4 sm:grid-cols-2">
                  <p className="text-sm text-texto-suave sm:col-span-2">
                    Dados informativos: ainda não entram em nenhum cálculo.
                  </p>
                  {campo('icms', 'ICMS (%)', dinheiro)}
                  {campo('ipi', 'IPI (%)', dinheiro)}
                  {campo('pis', 'PIS (%)', dinheiro)}
                  {campo('cofins', 'COFINS (%)', dinheiro)}
                  {campo('ncm', 'NCM', { maxLength: 20, placeholder: 'Ex.: 8471.30.19' })}
                  {campo('cfop', 'CFOP', { maxLength: 10, placeholder: 'Ex.: 5.101' })}
                  {campo('cst', 'CST', { maxLength: 5, placeholder: 'Ex.: 00' })}
                </div>
              ),
            },
          ]}
        />
      </form>
    </Modal>
  )
}
