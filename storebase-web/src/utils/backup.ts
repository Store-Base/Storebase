import type { SituacaoBackup } from '../types'
import { formatarDataHora } from './formatadores'

/** A frase e a cor do aviso, na Configurações e no Dashboard. */
export function descreverBackup({ estado, ultimoSucesso, proximo, execucoes }: SituacaoBackup) {
  const ultimo = ultimoSucesso
    ? `Último backup que deu certo: ${formatarDataHora(ultimoSucesso)}.`
    : 'Ainda não há backup que tenha dado certo.'
  if (estado === 'FALHOU') {
    return {
      tom: 'bg-erro-fundo text-erro-texto',
      texto: `O último backup falhou: ${execucoes[0]?.erro ?? 'motivo não informado'} ${ultimo}`,
    }
  }
  if (estado === 'COPIA_FALHOU') {
    return {
      tom: 'bg-erro-fundo text-erro-texto',
      texto: `O backup foi feito, mas a segunda cópia falhou: ${execucoes[0]?.copiaErro ?? 'motivo não informado'} ${ultimo}`,
    }
  }
  if (estado === 'ATRASADO') {
    return { tom: 'bg-erro-fundo text-erro-texto', texto: `O backup está atrasado. ${ultimo}` }
  }
  if (estado === 'DESLIGADO') {
    return { tom: 'bg-aviso-fundo text-aviso-texto', texto: `O backup automático está desligado. ${ultimo}` }
  }
  return {
    tom: 'bg-sucesso-fundo text-sucesso-texto',
    texto: `${ultimo}${proximo ? ` Próximo: ${formatarDataHora(proximo)}.` : ''}`,
  }
}
