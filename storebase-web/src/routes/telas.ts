import {
  Boxes,
  ChartColumn,
  FileText,
  Landmark,
  LayoutDashboard,
  type LucideIcon,
  Package,
  Settings,
  ShoppingCart,
  UserCheck,
  Users,
} from 'lucide-react'
import type { Cargo } from '../types'

export interface Tela {
  caminho: string
  titulo: string
  perfis: Cargo[]
  /** Sem ícone, a tela existe mas não aparece no menu. */
  icone?: LucideIcon
}

/**
 * Fonte única das rotas, do menu e dos perfis. Segue a tabela de perfis
 * da API; quem garante o acesso é sempre o servidor.
 */
export const TELAS: Tela[] = [
  {
    caminho: '/dashboard',
    titulo: 'Dashboard',
    perfis: ['ADMINISTRADOR', 'VENDEDOR', 'GERENTE_ESTOQUE'],
    icone: LayoutDashboard,
  },
  {
    caminho: '/produtos',
    titulo: 'Produtos',
    perfis: ['ADMINISTRADOR', 'GERENTE_ESTOQUE'],
    icone: Package,
  },
  {
    caminho: '/clientes',
    titulo: 'Clientes',
    perfis: ['ADMINISTRADOR', 'VENDEDOR'],
    icone: Users,
  },
  {
    caminho: '/funcionarios',
    titulo: 'Funcionários',
    perfis: ['ADMINISTRADOR'],
    icone: UserCheck,
  },
  {
    caminho: '/orcamentos',
    titulo: 'Orçamentos',
    perfis: ['ADMINISTRADOR', 'VENDEDOR'],
    icone: FileText,
  },
  {
    caminho: '/vendas',
    titulo: 'Vendas',
    perfis: ['ADMINISTRADOR', 'VENDEDOR'],
    icone: ShoppingCart,
  },
  {
    caminho: '/vendas/nova',
    titulo: 'Nova Venda',
    perfis: ['ADMINISTRADOR', 'VENDEDOR'],
  },
  {
    caminho: '/estoque',
    titulo: 'Estoque',
    perfis: ['ADMINISTRADOR', 'GERENTE_ESTOQUE'],
    icone: Boxes,
  },
  {
    caminho: '/relatorios',
    titulo: 'Relatórios',
    perfis: ['ADMINISTRADOR'],
    icone: ChartColumn,
  },
  {
    caminho: '/matriz-tributaria',
    titulo: 'Matriz tributária',
    perfis: ['ADMINISTRADOR'],
    icone: Landmark,
  },
  {
    caminho: '/configuracoes',
    titulo: 'Configurações',
    perfis: ['ADMINISTRADOR'],
    icone: Settings,
  },
]
