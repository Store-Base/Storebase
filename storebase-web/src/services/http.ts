import axios from 'axios'
import { toast } from 'sonner'
import type { Bloqueio, ErroApi } from '../types'
import { empresaConsultada, lerSelecao } from '../utils/selecao'
import { apagarSessao, lerSessao } from '../utils/sessao'

declare module 'axios' {
  interface AxiosRequestConfig {
    /** A própria tela mostra o erro: não abre aviso nem encerra a sessão. */
    erroNaTela?: boolean
    /** O 404 é uma resposta esperada, como numa busca. Os outros erros abrem o aviso. */
    semAviso404?: boolean
  }
}

/** Erro de qualquer chamada à API, com a mensagem pronta para mostrar. */
export class FalhaApi extends Error {
  /** Zero quando o servidor não respondeu. */
  readonly status: number

  constructor(mensagem: string, status: number) {
    super(mensagem)
    this.name = 'FalhaApi'
    this.status = status
  }
}

let aoExpirarSessao: () => void = () => {}

/** Registra o que fazer quando o servidor recusar o token (401). */
export function definirAoExpirarSessao(acao: () => void): void {
  aoExpirarSessao = acao
}

let aoBloquear: ((bloqueio: Bloqueio) => Promise<boolean>) | null = null

/** Registra quem pede a liberação. Verdadeiro na resposta, a chamada barrada é repetida. */
export function definirAoBloquear(acao: ((bloqueio: Bloqueio) => Promise<boolean>) | null): void {
  aoBloquear = acao
}

/** O que um relatório de outra empresa pode ler. Fora daqui, e em qualquer gravação, vale a empresa atual. */
const CONSULTA_DE_RELATORIO =
  /^\/(relatorios\/|vendas\/\d|caixa\/\d|produtos|emitente$|modelo-documento$|formas-pagamento$)/

export const http = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? '/api',
})

http.interceptors.request.use((config) => {
  const sessao = lerSessao()
  if (sessao) config.headers.Authorization = `Bearer ${sessao.token}`
  // A lista que confere a escolha não pode depender dela.
  const outra = empresaConsultada()
  const selecao =
    outra && config.method === 'get' && CONSULTA_DE_RELATORIO.test(config.url ?? '')
      ? outra
      : lerSelecao()
  if (selecao && config.url !== '/empresas/minhas') {
    config.headers['X-Empresa'] = selecao.empresaId
  }
  return config
})

/** O servidor avisa no cabeçalho quando o que se acabou de fazer pode ser desfeito. */
function oferecerDesfazer(id: string) {
  toast('Dá para desfazer por 10 minutos.', {
    id: 'desfazer',
    duration: 12000,
    action: {
      label: 'Desfazer',
      onClick: () => {
        http.post(`/desfazer/${id}`).then(
          () => {
            toast.success('Desfeito. Atualizando a tela...')
            setTimeout(() => window.location.reload(), 900)
          },
          () => {},
        )
      },
    },
  })
}

http.interceptors.response.use((resposta) => {
  const desfazer: unknown = resposta.headers['x-desfazer']
  // Depois do aviso de sucesso da tela, para o botão ficar por cima dele.
  if (typeof desfazer === 'string' && desfazer) setTimeout(() => oferecerDesfazer(desfazer), 150)
  return resposta
}, (erro: unknown) => {
  if (axios.isCancel(erro) || !axios.isAxiosError<Partial<ErroApi>>(erro)) {
    return Promise.reject(erro)
  }

  const status = erro.response?.status ?? 0
  const mensagem = erro.response
    ? erro.response.data?.message || 'Erro no servidor. Tente novamente em instantes.'
    : 'Sem resposta do servidor. Confira a conexão e tente novamente.'

  const bloqueio = erro.response?.data?.bloqueio
  const original = erro.config
  if (status === 409 && bloqueio && original && aoBloquear) {
    return aoBloquear(bloqueio).then((liberado) =>
      liberado ? http.request(original) : Promise.reject(new FalhaApi(mensagem, status)),
    )
  }

  const esperado = status === 404 && erro.config?.semAviso404
  if (!erro.config?.erroNaTela && !esperado) {
    if (status === 401) {
      // Uma resposta atrasada do token antigo não pode derrubar um login novo.
      const token = lerSessao()?.token
      if (!token || erro.config?.headers.Authorization === `Bearer ${token}`) {
        apagarSessao()
        aoExpirarSessao()
      }
    }
    // O id evita avisos repetidos quando várias chamadas falham juntas.
    toast.error(mensagem, { id: mensagem })
  }

  return Promise.reject(new FalhaApi(mensagem, status))
})
