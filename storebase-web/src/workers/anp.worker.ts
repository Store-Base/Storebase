import { analisarCsvAnp, type FiltroAnp, type ResultadoAnp } from '../utils/anp'

export type RespostaAnpWorker = { tipo: 'progresso'; percentual: number }
  | { tipo: 'resultado'; resultado: ResultadoAnp } | { tipo: 'erro'; mensagem: string }

const contexto = self as unknown as {
  onmessage: (e: MessageEvent<{ arquivo: File; filtro: FiltroAnp }>) => void
  postMessage: (r: RespostaAnpWorker) => void
}
contexto.onmessage = async ({ data: { arquivo, filtro } }) => {
  try {
    let ultimo = -1
    const resultado = await analisarCsvAnp(arquivo, filtro, undefined, (percentual) => {
      if (percentual !== ultimo) {
        ultimo = percentual
        contexto.postMessage({ tipo: 'progresso', percentual })
      }
    })
    contexto.postMessage({ tipo: 'resultado', resultado })
  } catch (erro) {
    contexto.postMessage({ tipo: 'erro', mensagem: erro instanceof Error ? erro.message : 'Falha ao ler o CSV.' })
  }
}
