import { useIdioma } from '../../hooks/useIdioma'
import { formatarDataHora } from '../../utils/formatadores'
import * as api from '../../services/grafica'

export function Especificacao({p}:{p:api.Especificacoes}){
  const {t}=useIdioma()
  return <div className="grid gap-2 text-sm sm:grid-cols-2">
    <div>{t('Tipo de trabalho')}: <strong>{t(api.TIPOS[p.tipo])}</strong></div>
    <div>{t('Tiragem')}: <strong>{p.tiragem.toLocaleString('pt-BR')}</strong></div>
    <div className="break-words">{t('Material')}: {p.material}</div>
    <div className="break-words">{t('Formato e dimensões')}: {p.formato}</div>
    <div>{t('Cores')}: {t(api.CORES[p.cores])}</div>
    <div>{t('Faces')}: {t(api.FACES[p.faces])}</div>
    {p.acabamento&&<div className="break-words">{t('Acabamento')}: {p.acabamento}</div>}
    <div>{t('Prazo de entrega')}: {formatarDataHora(p.prazo)}</div>
    {p.observacao&&<div className="break-words sm:col-span-2">{t('Observações de produção')}: {p.observacao}</div>}
  </div>
}
