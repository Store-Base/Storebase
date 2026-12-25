import { useConsulta } from '../../hooks/useConsulta'
import { listarAlertas } from '../../services/liberacoes'
import type { AlertaConduta } from '../../types'
import { formatarMoeda } from '../../utils/formatadores'
import { Cartao, type Coluna, Etiqueta, Tabela, type TomEtiqueta, Vazio } from '../ui'

const NIVEIS: Record<AlertaConduta['nivel'], [string, TomEtiqueta]> = {
  NO_LIMITE: ['No limite', 'erro'],
  PERTO: ['Perto do limite', 'aviso'],
  FORA_DO_NORMAL: ['Fora do normal', 'info'],
}

function quantia(valor: number | null, dinheiro: boolean): string {
  if (valor === null) return ''
  return dinheiro ? formatarMoeda(valor) : valor.toLocaleString('pt-BR', { maximumFractionDigits: 1 })
}

const COLUNAS: Coluna<AlertaConduta>[] = [
  { titulo: 'Quem', celula: ({ funcionario }) => <span className="font-medium">{funcionario}</span> },
  { titulo: 'O quê', celula: ({ assunto }) => assunto },
  { titulo: 'Situação', celula: ({ nivel }) => <Etiqueta tom={NIVEIS[nivel][1]}>{NIVEIS[nivel][0]}</Etiqueta> },
  { titulo: 'Hoje', numerica: true, celula: ({ hoje, dinheiro }) => quantia(hoje, dinheiro) },
  { titulo: 'Limite', numerica: true, celula: ({ limite, dinheiro }) => quantia(limite, dinheiro) },
  { titulo: 'Média nos dias anteriores', numerica: true, celula: ({ normal, dinheiro }) => quantia(normal, dinheiro) },
]

/** O que chama atenção no movimento de hoje. Só avisa: quem bloqueia é o limite. */
export function Alertas() {
  const { ultimosDados, carregando } = useConsulta(listarAlertas)
  return (
    <Cartao>
      <Tabela
        legenda="Alertas de hoje"
        colunas={COLUNAS}
        linhas={ultimosDados ?? []}
        chave={({ funcionario, assunto, nivel }) => `${funcionario}-${assunto}-${nivel}`}
        carregando={carregando && !ultimosDados}
        vazio={<Vazio titulo="Nada fora do comum hoje" />}
      />
    </Cartao>
  )
}
