import type { Devolucao, Orcamento, OrdemServico, TextosDocumento } from '../../types'
import { formatarDocumento } from '../documento'
import { formatarCodigo, formatarData, formatarDataHora, formatarMoeda } from '../formatadores'
import type { Conteudo } from './modelo'

const SEM_TEXTOS: TextosDocumento = { titulo: '', mensagem: '', rodape: '' }

export function conteudoDoOrcamento(
  orcamento: Orcamento,
  nomePagamento: string,
  textos: TextosDocumento,
): Conteudo {
  return {
    titulo: 'Orçamento',
    numero: formatarCodigo(orcamento.id),
    textos,
    dados: [
      { chave: 'DATA', nome: 'Data', valor: orcamento.data ? formatarData(orcamento.data) : '' },
      { chave: 'CLIENTE', nome: 'Cliente', valor: orcamento.clienteNome },
      {
        chave: 'VALIDADE',
        nome: 'Válido até',
        valor: orcamento.venceEm ? formatarData(orcamento.venceEm) : '',
      },
      {
        chave: 'PAGAMENTO',
        nome: 'Pagamento',
        valor:
          nomePagamento +
          (orcamento.parcelas > 1
            ? ` em ${orcamento.parcelas}x de ${formatarMoeda(orcamento.valorParcela)}`
            : ''),
      },
    ],
    itens: orcamento.itens.map((item) => ({
      nome: item.produto.nome,
      quantidade: item.quantidade,
      preco: item.precoUnitario,
      descontoUnitario: item.descontoUnitario,
      total: item.subtotal - item.descontoUnitario * item.quantidade,
    })),
    totais: [
      ...(orcamento.desconto > 0 && orcamento.itens.every((item) => item.descontoUnitario === 0)
        ? [{ nome: 'Desconto', valor: formatarMoeda(orcamento.desconto) }]
        : []),
      ...(orcamento.impostosSomados > 0
        ? [{ nome: 'Impostos estimados', valor: formatarMoeda(orcamento.impostosSomados) }]
        : []),
      { nome: 'Total', valor: formatarMoeda(orcamento.total), destaque: true },
    ],
  }
}

/** A ordem tem textos e partes próprios; a devolução usa só o cabeçalho e o papel do modelo. */
export function conteudoDaOrdem(ordem: OrdemServico, textos?: TextosDocumento | null): Conteudo {
  return {
    titulo: 'Ordem de serviço',
    numero: formatarCodigo(ordem.id),
    textos: textos ?? SEM_TEXTOS,
    dados: [
      { nome: 'Aberta em', valor: formatarDataHora(ordem.abertaEm) },
      { nome: 'Cliente', valor: ordem.cliente },
      { nome: 'Equipamento', valor: ordem.equipamento },
      ...(ordem.detalhes.marcaModelo ? [{ nome: 'Marca e modelo', valor: ordem.detalhes.marcaModelo }] : []),
      ...(ordem.detalhes.numeroSerie ? [{ nome: 'Número de série', valor: ordem.detalhes.numeroSerie }] : []),
      ...(ordem.detalhes.acessorios ? [{ nome: 'Acessórios', valor: ordem.detalhes.acessorios }] : []),
      { nome: 'Defeito', valor: ordem.defeito },
      ...(ordem.detalhes.laudo ? [{ nome: 'Laudo', valor: ordem.detalhes.laudo }] : []),
      ...(ordem.servico ? [{ nome: 'Serviço', valor: ordem.servico }] : []),
      ...(ordem.detalhes.garantiaDias ? [{ nome: 'Garantia', valor: `${ordem.detalhes.garantiaDias} dias` }] : []),
      ...(ordem.tecnico ? [{ nome: 'Responsável', valor: ordem.tecnico }] : []),
      ...(ordem.previsao ? [{ nome: 'Previsão', valor: formatarData(ordem.previsao) }] : []),
      ...(ordem.observacoes ? [{ nome: 'Observações', valor: ordem.observacoes }] : []),
    ],
    itens: [...ordem.servicos.map((s) => ({ ...s, nome: s.descricao })), ...ordem.itens].map((item) => ({
      nome: item.nome,
      quantidade: item.quantidade,
      preco: item.precoUnitario,
      total: item.subtotal,
    })),
    totais: [
      { nome: 'Mão de obra', valor: formatarMoeda(ordem.valorServico) },
      { nome: 'Peças', valor: formatarMoeda(ordem.totalPecas) },
      { nome: 'Total', valor: formatarMoeda(ordem.total), destaque: true },
    ],
    assinar: true,
    aviso: 'Documento sem valor fiscal.',
  }
}

export function conteudoDaDevolucao(devolucao: Devolucao): Conteudo {
  return {
    titulo: 'Comprovante da devolução',
    numero: formatarCodigo(devolucao.id),
    textos: SEM_TEXTOS,
    dados: [
      { nome: 'Data', valor: formatarDataHora(devolucao.data) },
      { nome: 'Pedido de venda', valor: formatarCodigo(devolucao.vendaId) },
      { nome: 'Cliente', valor: devolucao.cliente ?? 'Avulso' },
      ...(devolucao.documento
        ? [{ nome: 'CPF ou CNPJ', valor: formatarDocumento(devolucao.documento) }]
        : []),
      { nome: 'Atendimento', valor: devolucao.funcionario },
      ...(devolucao.motivo ? [{ nome: 'Motivo', valor: devolucao.motivo }] : []),
    ],
    itens: devolucao.itens.map((item) => ({
      nome: item.nome,
      referencia: item.codigo,
      quantidade: item.quantidade,
      total: item.valor,
    })),
    totais: [
      ...(devolucao.valorAbatido > 0
        ? [{ nome: 'Abatido do que devia', valor: formatarMoeda(devolucao.valorAbatido) }]
        : []),
      { nome: 'Devolvido em dinheiro', valor: formatarMoeda(devolucao.valorDinheiro) },
      { nome: 'Virou crédito na loja', valor: formatarMoeda(devolucao.valorCredito) },
      { nome: 'Total devolvido', valor: formatarMoeda(devolucao.valorTotal), destaque: true },
    ],
    assinar: true,
    aviso: 'Documento sem valor fiscal.',
  }
}
