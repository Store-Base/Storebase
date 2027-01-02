import type { Modulo, Ramo } from '../types'

/** As partes opcionais. O que não está aqui é padrão: vale para todas as empresas. */
export const MODULOS: { codigo: Modulo; nome: string; descricao: string }[] = [
  {
    codigo: 'SERVICOS',
    nome: 'Ordens de serviço',
    descricao: 'Ordens, itens do cliente, agenda do técnico, modelos, serviços, NFS-e e relatório de serviços.',
  },
  { codigo: 'PRODUCAO', nome: 'Produção', descricao: 'Fabricar o que você vende, com o custo calculado.' },
  {
    codigo: 'RELACIONAMENTO',
    nome: 'Relacionamento',
    descricao: 'Aniversariantes e sumidos, grupos, indicações, mapa e lucro por cliente.',
  },
  {
    codigo: 'BANCOS',
    nome: 'Bancos e cartões',
    descricao: 'Contas bancárias, conciliação, maquininhas, cartão da empresa, boletos e remessa.',
  },
  {
    codigo: 'FISCAL',
    nome: 'Fiscal',
    descricao: 'Apuração, SPED, retenções, simuladores e consultas. NF-e e NFC-e continuam em Vendas.',
  },
  {
    codigo: 'AVISOS',
    nome: 'Avisos e automação',
    descricao: 'Central de avisos, automações, marcos e datas comerciais.',
  },
  {
    codigo: 'INTEGRACOES',
    nome: 'Integrações',
    descricao: 'API do StoreBase, Google Planilhas e cobranças Stripe (teste).',
  },
  {
    codigo: 'FROTA',
    nome: 'Frota',
    descricao: 'Veículos, motoristas, abastecimentos, manutenções, vencimentos, saídas, custos, mapa e ANP.',
  },
  { codigo: 'GRAFICA', nome: 'Gráfica e personalizados', descricao: 'Pedidos gráficos, aprovação da arte, prazos e fila de produção.' },
  { codigo: 'CONSTRUCAO', nome: 'Material de construção', descricao: 'Rendimento de materiais, medidas, estimativas e orçamentos por obra.' },
  { codigo: 'ACADEMIA', nome: 'Academia', descricao: 'Matrículas, frequência e aulas coletivas. Requer Assinaturas.' },
  { codigo: 'SALAO', nome: 'Salão, barbearia e estética', descricao: 'Agenda de beleza, serviços, bloqueios e retornos. Requer Serviços.' },
  { codigo: 'PADARIA', nome: 'Padaria e confeitaria', descricao: 'Agenda de fornadas, validades declaradas e encomendas ligadas aos orçamentos. Fornadas requer Produção.' },
  { codigo: 'RESTAURANTE', nome: 'Restaurante e lanchonete', descricao: 'Mesas, comandas, cardápio, fila de preparo e fechamento em venda.' },
  { codigo: 'ASSISTENCIA', nome: 'Assistência técnica', descricao: 'Equipamentos de clientes, recepção, testes e retornos em garantia. Requer Ordens de serviço.' },
  { codigo: 'OFICINA', nome: 'Oficina mecânica', descricao: 'Veículos de clientes, recepção, revisões e ordens de serviço. Requer Ordens de serviço.' },
  { codigo: 'ALUGUEIS', nome: 'Aluguéis', descricao: 'Catálogo por unidade, agenda de reservas, retiradas, devoluções e atrasos.' },
  {
    codigo: 'ASSINATURAS',
    nome: 'Assinaturas',
    descricao: 'Planos recorrentes, adesão, cobranças, uso por ciclo, pausa, inadimplência, caixa do mês e painel.',
  },
]

export const TODOS_OS_MODULOS: Modulo[] = MODULOS.map(({ codigo }) => codigo)

/** O ramo só marca os módulos que combinam. "Personalizado" é qualquer outra combinação. */
export const RAMOS: { codigo: Ramo; nome: string; modulos?: Modulo[] }[] = [
  { codigo: 'TUDO', nome: 'Um pouco de tudo', modulos: TODOS_OS_MODULOS },
  { codigo: 'LOJA', nome: 'Loja ou comércio', modulos: ['RELACIONAMENTO', 'BANCOS', 'FISCAL', 'AVISOS'] },
  {
    codigo: 'SERVICOS',
    nome: 'Prestação de serviços',
    modulos: ['SERVICOS', 'ASSINATURAS', 'RELACIONAMENTO', 'BANCOS', 'FISCAL', 'AVISOS'],
  },
  {
    codigo: 'FABRICACAO',
    nome: 'Fabricação própria',
    modulos: ['PRODUCAO', 'RELACIONAMENTO', 'BANCOS', 'FISCAL', 'AVISOS'],
  },
  { codigo: 'PERSONALIZADO', nome: 'Personalizado' },
]

export function nomeDoRamo(ramo: Ramo | null): string {
  return RAMOS.find(({ codigo }) => codigo === (ramo ?? 'TUDO'))!.nome
}
