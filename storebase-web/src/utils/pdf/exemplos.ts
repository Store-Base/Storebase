import type { TextosDocumento } from '../../types'
import type { Conteudo } from './modelo'

/** Dados inventados, para a prévia de quem personaliza sem um documento aberto. */
export function exemploDe(tipo: 'comprovante' | 'orcamento' | 'ordem', textos: TextosDocumento): Conteudo {
  if (tipo === 'ordem') return ordemDeExemplo(textos)
  const venda = tipo === 'comprovante'
  return {
    titulo: venda ? 'Comprovante do pedido de venda' : 'Orçamento',
    numero: '000123',
    textos,
    dados: [
      { chave: 'DATA', nome: 'Data', valor: '24/12/2026' },
      { chave: 'CLIENTE', nome: 'Cliente', valor: 'Maria de Exemplo' },
      ...(venda
        ? [
            { chave: 'DOCUMENTO', nome: 'CPF ou CNPJ', valor: '000.000.000-00' },
            { chave: 'ATENDIMENTO', nome: 'Atendimento', valor: 'Vendedor' },
          ]
        : [{ chave: 'VALIDADE', nome: 'Válido até', valor: '31/12/2026' }]),
      { chave: 'PAGAMENTO', nome: 'Pagamento', valor: 'PIX' },
    ],
    itens: [
      { nome: 'Camiseta de algodão', quantidade: 2, preco: 39.9, total: 79.8 },
      { nome: 'Calça jeans', quantidade: 1, preco: 129.9, total: 129.9 },
    ],
    totais: [{ nome: 'Total', valor: 'R$ 209,70', destaque: true }],
    observacoes: 'Exemplo de observação.',
    aviso: venda ? 'Documento sem valor fiscal.' : undefined,
  }
}

function ordemDeExemplo(textos: TextosDocumento): Conteudo {
  return {
    titulo: 'Ordem de serviço',
    numero: '000045',
    textos,
    dados: [
      { nome: 'Aberta em', valor: '24/12/2026 10:00' },
      { nome: 'Cliente', valor: 'Maria de Exemplo' },
      { nome: 'Equipamento', valor: 'Notebook' },
      { nome: 'Defeito', valor: 'Não liga' },
    ],
    itens: [{ nome: 'Fonte de 65 W', quantidade: 1, preco: 120, total: 120 }],
    totais: [
      { nome: 'Mão de obra', valor: 'R$ 80,00' },
      { nome: 'Total', valor: 'R$ 200,00', destaque: true },
    ],
    assinar: true,
    aviso: 'Documento sem valor fiscal.',
  }
}
