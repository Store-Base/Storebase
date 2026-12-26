import { Trash2 } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { listarCategorias } from '../../services/categorias'
import { atualizarKit, cadastrarKit, type Kit } from '../../services/kits'
import { formatarMoeda } from '../../utils/formatadores'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { Botao, BotaoIcone, Campo, Modal, Selecao } from '../ui'
import { formatarQuantidade, lerQuantidade } from '../../utils/quantidade'

interface FormularioKitProps {
  kit: Kit | null
  aoFechar: () => void
  aoSalvar: () => void
}

export function FormularioKit({ kit, aoFechar, aoSalvar }: FormularioKitProps) {
  const idForm = useId()
  const [nome, setNome] = useState(kit?.produto.nome ?? '')
  const [codigo, setCodigo] = useState(kit?.produto.codigo ?? '')
  const [preco, setPreco] = useState(kit ? String(kit.produto.precoVenda) : '')
  const [categoria, setCategoria] = useState(kit?.produto.categoria ?? '')
  const [codigoBarras, setCodigoBarras] = useState(kit?.produto.codigoBarras ?? '')
  const [itens, setItens] = useState(
    kit?.componentes.map((item) => ({ ...item, quantidade: formatarQuantidade(item.quantidade) })) ?? [],
  )
  const [salvando, setSalvando] = useState(false)
  const { dados: categorias } = useConsulta(listarCategorias)

  const somar = (campo: 'custo' | 'precoVenda') =>
    itens.reduce((total, item) => total + item[campo] * (lerQuantidade(item.quantidade) || 0), 0)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!nome.trim() || !codigo.trim() || !(Number(preco) > 0) || itens.length === 0) {
      toast.warning('Informe o nome, a referência, o preço e os produtos do kit.')
      return
    }
    const entrada = {
      nome: nome.trim(),
      codigo: codigo.trim(),
      precoVenda: Number(preco),
      categoria: categoria || null,
      codigoBarras: codigoBarras.trim(),
      componentes: itens.map(({ produtoId, quantidade }) => ({
        produtoId,
        quantidade: lerQuantidade(quantidade),
      })),
    }
    setSalvando(true)
    try {
      await (kit ? atualizarKit(kit.produto.id, entrada) : cadastrarKit(entrada))
      toast.success(kit ? 'Kit atualizado.' : 'Kit cadastrado.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={kit ? 'Editar kit' : 'Novo kit'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {kit ? 'Salvar alterações' : 'Cadastrar kit'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="grid gap-4 sm:grid-cols-2">
        <div className="sm:col-span-2">
          <Campo rotulo="Nome" required maxLength={255} value={nome} onChange={(e) => setNome(e.target.value)} />
        </div>
        <Campo rotulo="Referência" required maxLength={50} value={codigo} onChange={(e) => setCodigo(e.target.value)} />
        <Campo
          rotulo="Código de barras"
          maxLength={50}
          value={codigoBarras}
          onChange={(e) => setCodigoBarras(e.target.value)}
          // O leitor termina com Enter, que não pode salvar no meio.
          onKeyDown={(e) => e.key === 'Enter' && e.preventDefault()}
        />
        <Campo
          rotulo="Preço de venda (R$)"
          required
          type="number"
          min={0}
          step={0.01}
          value={preco}
          onChange={(e) => setPreco(e.target.value)}
          dica={
            itens.length > 0
              ? `Separados: ${formatarMoeda(somar('precoVenda'))}. Custo: ${formatarMoeda(somar('custo'))}.`
              : undefined
          }
        />
        <Selecao
          rotulo="Categoria"
          textoVazio="Sem categoria"
          opcoes={(categorias ?? []).map(({ nome: opcao }) => ({ valor: opcao, texto: opcao }))}
          value={categoria}
          onChange={(e) => setCategoria(e.target.value)}
        />
        <div className="sm:col-span-2">
          <BuscaProduto
            rotulo="Produto do kit"
            aoEscolher={(produto) => {
              if (produto.kit) {
                toast.warning('Um kit não pode ter outro kit dentro.')
                return
              }
              setItens((atuais) =>
                atuais.some((item) => item.produtoId === produto.id)
                  ? atuais.map((item) =>
                      item.produtoId === produto.id
                        ? { ...item, quantidade: formatarQuantidade((lerQuantidade(item.quantidade) || 0) + 1) }
                        : item,
                    )
                  : [
                      ...atuais,
                      {
                        produtoId: produto.id,
                        nome: produto.nome,
                        codigo: produto.codigo,
                        quantidade: '1',
                        custo: produto.custo,
                        precoVenda: produto.precoVenda,
                        estoque: produto.quantidadeEstoque,
                      },
                    ],
              )
            }}
          />
          <ul className="mt-3 flex flex-col gap-2">
            {itens.map((item) => (
              <li key={item.produtoId} className="flex items-center gap-3 text-sm">
                <input
                  type="text" inputMode="decimal"
                  aria-label={`Quantidade: ${item.nome}`}
                  className="w-20 rounded-md border border-borda-campo bg-superficie px-2 py-1 text-right"
                  value={item.quantidade}
                  onChange={(e) =>
                    setItens((atuais) =>
                      atuais.map((outro) =>
                        outro.produtoId === item.produtoId
                          ? { ...outro, quantidade: e.target.value }
                          : outro,
                      ),
                    )
                  }
                />
                <span className="flex-1">
                  {item.nome} <span className="text-texto-suave">({formatarQuantidade(item.estoque)} em estoque)</span>
                </span>
                <BotaoIcone
                  icone={Trash2}
                  dica="Tirar do kit"
                  alvo={item.nome}
                  onClick={() =>
                    setItens((atuais) => atuais.filter((outro) => outro.produtoId !== item.produtoId))
                  }
                />
              </li>
            ))}
          </ul>
        </div>
      </form>
    </Modal>
  )
}
