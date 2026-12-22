import {
  Boxes,
  ChartColumn,
  FileText,
  Landmark,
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
  /** Direto no menu. Sem ícone nem grupo, a tela existe mas não aparece nele. */
  icone?: LucideIcon
  /** Item do menu que abre os caminhos dentro dele. */
  grupo?: GrupoMenu
  /** Nome dentro do grupo. */
  nomeNoGrupo?: string
}

export interface GrupoMenu {
  titulo: string
  icone: LucideIcon
}

const VENDAS: GrupoMenu = { titulo: 'Vendas', icone: ShoppingCart }
const ESTOQUE: GrupoMenu = { titulo: 'Estoque', icone: Boxes }
const PRODUTOS: GrupoMenu = { titulo: 'Produtos', icone: Package }

/**
 * Fonte única das rotas, do menu e dos perfis. Segue a tabela de perfis
 * da API; quem garante o acesso é sempre o servidor.
 */
export const TELAS: Tela[] = [
  // Fora do menu: o nome StoreBase, no alto, volta para ele.
  {
    caminho: '/dashboard',
    titulo: 'Dashboard',
    perfis: ['ADMINISTRADOR', 'VENDEDOR', 'GERENTE_ESTOQUE'],
  },
  {
    caminho: '/produtos',
    titulo: 'Produtos',
    perfis: ['ADMINISTRADOR', 'GERENTE_ESTOQUE'],
    grupo: PRODUTOS,
    nomeNoGrupo: 'Produto',
  },
  {
    caminho: '/categorias',
    titulo: 'Categorias',
    perfis: ['ADMINISTRADOR', 'GERENTE_ESTOQUE'],
    grupo: PRODUTOS,
    nomeNoGrupo: 'Categoria',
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
    grupo: VENDAS,
    nomeNoGrupo: 'Venda',
  },
  {
    caminho: '/devolucoes',
    titulo: 'Devolução de venda',
    perfis: ['ADMINISTRADOR', 'VENDEDOR'],
    grupo: VENDAS,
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
    grupo: ESTOQUE,
  },
  {
    caminho: '/entradas',
    titulo: 'Entrada por nota',
    perfis: ['ADMINISTRADOR', 'GERENTE_ESTOQUE'],
    grupo: ESTOQUE,
    nomeNoGrupo: 'Entrada',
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
