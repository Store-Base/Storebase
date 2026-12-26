import type { ItemServico } from '../types'

/** Uma linha na tela: os números ficam como texto enquanto a pessoa digita. */
export interface LinhaServico {
  chave: string
  servicoId: number | null
  descricao: string
  quantidade: string
  precoUnitario: string
  codigo: string
  aliquotaIss: string
}

export function linhaDe(item: ItemServico): LinhaServico {
  return {
    chave: crypto.randomUUID(),
    servicoId: item.servicoId,
    descricao: item.descricao,
    quantidade: String(item.quantidade),
    precoUnitario: String(item.precoUnitario),
    codigo: item.codigo ?? '',
    aliquotaIss: String(item.aliquotaIss ?? ''),
  }
}

export function itemDe(linha: LinhaServico): ItemServico {
  return {
    servicoId: linha.servicoId,
    descricao: linha.descricao,
    quantidade: Number(linha.quantidade),
    precoUnitario: Number(linha.precoUnitario),
    codigo: linha.codigo || null,
    aliquotaIss: linha.aliquotaIss === '' ? null : Number(linha.aliquotaIss),
  }
}

export const totalDosServicos = (linhas: LinhaServico[]) =>
  linhas.reduce((soma, l) => soma + Number(l.quantidade || 0) * Number(l.precoUnitario || 0), 0)

export const linhasValidas = (linhas: LinhaServico[]) =>
  linhas.every(
    (l) => l.descricao.trim() && Number.isInteger(Number(l.quantidade)) && Number(l.quantidade) > 0 && Number(l.precoUnitario) >= 0,
  )
