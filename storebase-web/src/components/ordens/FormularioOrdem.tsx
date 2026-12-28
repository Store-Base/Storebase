import { Trash2 } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { abrirOrdem, atualizarOrdem, listarModelos, listarTecnicos } from '../../services/ordens'
import type { ItemCliente, OrdemServico, Produto } from '../../types'
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { CampoCliente, type ClienteEscolhido } from '../clientes/CampoCliente'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { LinhasDeServico } from '../notas/LinhasDeServico'
import { itemDe, linhaDe, type LinhaServico, linhasValidas, totalDosServicos } from '../../utils/linhaServico'
import { PRIORIDADES } from '../../utils/ordem'
import { ItemDaOrdem } from './ItemDaOrdem'
import type { Prioridade } from '../../types'
import { AreaTexto, Botao, BotaoIcone, Campo, Modal, Selecao } from '../ui'
import { formatarQuantidade, lerQuantidade, quantidadeValida } from '../../utils/quantidade'

interface FormularioOrdemProps {
  /** Sem ordem, abre uma nova. */
  ordem: OrdemServico | null
  aoFechar: () => void
  aoSalvar: () => void
}

interface Linha {
  produtoId: number
  nome: string
  precoUnitario: number
  quantidade: string
}

export function FormularioOrdem({ ordem, aoFechar, aoSalvar }: FormularioOrdemProps) {
  const idForm = useId()
  const { dados: tecnicos } = useConsulta(listarTecnicos)
  const { dados: modelos } = useConsulta(listarModelos)
  const [modeloId, setModeloId] = useState('')
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(
    ordem ? { id: ordem.clienteId, nome: ordem.cliente } : null,
  )
  const [campos, setCampos] = useState({
    equipamento: ordem?.equipamento ?? '',
    defeito: ordem?.defeito ?? '',
    servico: ordem?.servico ?? '',
    observacoes: ordem?.observacoes ?? '',
    tecnicoId: String(ordem?.tecnicoId ?? ''),
    previsao: ordem?.previsao ?? '',
    valorServico: ordem ? String(ordem.valorServico) : '',
    marcaModelo: ordem?.detalhes.marcaModelo ?? '',
    numeroSerie: ordem?.detalhes.numeroSerie ?? '',
    acessorios: ordem?.detalhes.acessorios ?? '',
    prioridade: ordem?.detalhes.prioridade ?? 'NORMAL',
    garantiaDias: String(ordem?.detalhes.garantiaDias ?? ''),
    laudo: ordem?.detalhes.laudo ?? '',
  })
  const [servicos, setServicos] = useState<LinhaServico[]>(ordem?.servicos.map(linhaDe) ?? [])
  const [pecas, setPecas] = useState<Linha[]>(
    ordem?.itens.map((peca) => ({ ...peca, quantidade: formatarQuantidade(peca.quantidade) })) ?? [],
  )
  const [itemId, setItemId] = useState(ordem?.itemId ?? null)
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const campo = (nome: keyof typeof campos) => ({
    value: campos[nome],
    onChange: (evento: { target: { value: string } }) =>
      setCampos((atuais) => ({ ...atuais, [nome]: evento.target.value })),
  })

  // Com serviços na lista, a mão de obra é a soma deles.
  const valor = servicos.length ? totalDosServicos(servicos) : Number(campos.valorServico || 0)
  const total =
    valor + pecas.reduce((soma, peca) => soma + peca.precoUnitario * (lerQuantidade(peca.quantidade) || 0), 0)
  const erros = {
    cliente: cliente ? undefined : 'Escolha um cliente.',
    equipamento: campos.equipamento.trim() ? undefined : 'Informe o equipamento ou o serviço.',
    defeito: campos.defeito.trim() ? undefined : 'Descreva o que precisa ser feito.',
    valorServico: valor >= 0 ? undefined : 'O valor não pode ser negativo.',
    pecas: pecas.every((peca) => quantidadeValida(peca.quantidade))
      ? undefined
      : 'A quantidade de cada peça deve ser um número inteiro maior que zero.',
    servicos: linhasValidas(servicos) ? undefined : 'Cada serviço precisa de descrição, quantidade e preço.',
  }
  const visiveis: Partial<typeof erros> = tentou ? erros : {}

  function adicionar(produto: Produto) {
    setPecas((atuais) =>
      atuais.some((peca) => peca.produtoId === produto.id)
        ? atuais.map((peca) =>
            peca.produtoId === produto.id
              ? { ...peca, quantidade: formatarQuantidade((lerQuantidade(peca.quantidade) || 0) + 1) }
              : peca,
          )
        : [
            ...atuais,
            {
              produtoId: produto.id,
              nome: produto.nome,
              precoUnitario: produto.precoVigente,
              quantidade: '1',
            },
          ],
    )
  }

  /** Preenche a ordem nova com o que o modelo tem; tudo continua ajustável. */
  function aplicarModelo(id: string) {
    setModeloId(id)
    const modelo = modelos?.find((m) => String(m.id) === id)
    if (!modelo) return
    setCampos((atuais) => ({
      ...atuais,
      equipamento: modelo.equipamento ?? atuais.equipamento,
      defeito: modelo.defeito ?? atuais.defeito,
      servico: modelo.servico ?? atuais.servico,
      garantiaDias: String(modelo.garantiaDias ?? atuais.garantiaDias),
    }))
    setServicos(modelo.servicos.map(linhaDe))
    setPecas(modelo.itens.map((p) => ({ ...p, quantidade: formatarQuantidade(p.quantidade) })))
  }

  /** O item preenche o que a ordem pede sobre ele; tudo continua ajustável. */
  function escolherItem(item: ItemCliente | null) {
    setItemId(item?.id ?? null)
    if (!item) return
    const marcaModelo = item.campos
      .filter((c) => ['Marca', 'Modelo'].includes(c.nome))
      .map((c) => c.valor)
      .join(' ')
    setCampos((atuais) => ({
      ...atuais,
      equipamento: item.descricao,
      numeroSerie: item.identificacao ?? '',
      marcaModelo: marcaModelo || atuais.marcaModelo,
    }))
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!cliente || Object.values(erros).some(Boolean)) return
    const entrada = {
      ...campos,
      clienteId: cliente.id,
      tecnicoId: campos.tecnicoId ? Number(campos.tecnicoId) : null,
      previsao: campos.previsao || null,
      valorServico: valor,
      prioridade: campos.prioridade as Prioridade,
      garantiaDias: campos.garantiaDias ? Number(campos.garantiaDias) : null,
      servicos: servicos.map(itemDe),
      itens: pecas.map(({ produtoId, quantidade }) => ({ produtoId, quantidade: lerQuantidade(quantidade) })),
      modeloId: modeloId ? Number(modeloId) : null,
      itemId,
    }
    setSalvando(true)
    try {
      if (ordem) await atualizarOrdem(ordem.id, entrada)
      else await abrirOrdem(entrada)
      toast.success(ordem ? 'Ordem atualizada.' : 'Ordem de serviço aberta.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo={ordem ? `Ordem de serviço ${formatarCodigo(ordem.id)}` : 'Nova ordem de serviço'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {ordem ? 'Salvar alterações' : 'Abrir ordem'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        {!ordem && !!modelos?.length && (
          <Selecao
            rotulo="Modelo de ordem"
            textoVazio="Sem modelo"
            opcoes={modelos.map((m) => ({ valor: String(m.id), texto: m.nome }))}
            value={modeloId}
            onChange={(e) => aplicarModelo(e.target.value)}
          />
        )}
        <CampoCliente
          required
          autoFocus={!cliente}
          cliente={cliente}
          erro={visiveis.cliente}
          aoMudar={(novo) => {
            setCliente(novo)
            if (novo?.id !== cliente?.id) setItemId(null)
          }}
        />
        {cliente && <ItemDaOrdem key={cliente.id} cliente={cliente} itemId={itemId} aoEscolher={escolherItem} />}
        <Campo
          rotulo="Equipamento ou serviço"
          required
          maxLength={160}
          placeholder="Notebook Dell, instalação de ar-condicionado..."
          erro={visiveis.equipamento}
          {...campo('equipamento')}
        />
        <div className="grid gap-4 sm:grid-cols-3">
          <Campo rotulo="Marca e modelo" maxLength={120} {...campo('marcaModelo')} />
          <Campo rotulo="Número de série ou placa" maxLength={60} {...campo('numeroSerie')} />
          <Selecao
            rotulo="Prioridade"
            opcoes={Object.entries(PRIORIDADES).map(([valor, texto]) => ({ valor, texto }))}
            {...campo('prioridade')}
          />
        </div>
        <Campo rotulo="Acessórios entregues junto" maxLength={300} {...campo('acessorios')} />
        <AreaTexto
          rotulo="Defeito ou pedido do cliente"
          required
          maxLength={1000}
          erro={visiveis.defeito}
          {...campo('defeito')}
        />
        <AreaTexto rotulo="Laudo técnico" maxLength={1000} {...campo('laudo')} />
        <AreaTexto rotulo="Serviço executado" maxLength={1000} {...campo('servico')} />
        <div className="grid gap-4 sm:grid-cols-3">
          <Selecao
            rotulo="Responsável"
            textoVazio="Ninguém ainda"
            opcoes={(tecnicos ?? []).map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
            {...campo('tecnicoId')}
          />
          <Campo rotulo="Previsão de entrega" type="date" {...campo('previsao')} />
          <Campo
            rotulo="Mão de obra (R$)"
            type="number"
            min={0}
            step="0.01"
            inputMode="decimal"
            erro={visiveis.valorServico}
            {...campo('valorServico')}
            disabled={servicos.length > 0}
            value={servicos.length ? valor.toFixed(2) : campos.valorServico}
          />
          <Campo rotulo="Garantia (dias)" type="number" min={0} step={1} {...campo('garantiaDias')} />
        </div>
        <LinhasDeServico linhas={servicos} aoMudar={setServicos} erro={visiveis.servicos} />
        <BuscaProduto rotulo="Adicionar peça" erro={visiveis.pecas} aoEscolher={adicionar} />
        {pecas.length > 0 && (
          <ul aria-label="Peças" className="flex flex-col gap-2">
            {pecas.map((peca) => (
              <li
                key={peca.produtoId}
                className="flex flex-wrap items-end justify-between gap-2 rounded-md border border-borda px-3 py-2"
              >
                <p className="min-w-40 flex-1 text-sm">
                  <span className="block font-medium">{peca.nome}</span>
                  <span className="text-texto-suave">{formatarMoeda(peca.precoUnitario)} cada</span>
                </p>
                <div className="w-24">
                  <Campo
                    rotulo="Qtd."
                    type="text" inputMode="decimal"
                    value={peca.quantidade}
                    onChange={(evento) =>
                      setPecas((atuais) =>
                        atuais.map((outra) =>
                          outra.produtoId === peca.produtoId
                            ? { ...outra, quantidade: evento.target.value }
                            : outra,
                        ),
                      )
                    }
                  />
                </div>
                <BotaoIcone
                  icone={Trash2}
                  dica="Remover"
                  alvo={peca.nome}
                  onClick={() =>
                    setPecas((atuais) => atuais.filter((outra) => outra.produtoId !== peca.produtoId))
                  }
                />
              </li>
            ))}
          </ul>
        )}
        <AreaTexto rotulo="Observações" maxLength={1000} {...campo('observacoes')} />
        <p className="text-right text-lg font-semibold">Total {formatarMoeda(total)}</p>
      </form>
    </Modal>
  )
}
