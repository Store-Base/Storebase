import { useIdioma } from '../../hooks/useIdioma'
import { useTema } from '../../hooks/useTema'
import { IDIOMAS, type Idioma } from '../../utils/idioma'
import { type Leitura, type TamanhoLetra, TAMANHOS_LETRA } from '../../utils/leitura'
import { NOMES_PALETAS, type NomePaleta, PALETAS } from '../../utils/paletas'
import type { Tema } from '../../utils/tema'
import { PreferenciaDoResumo } from '../avisos/PreferenciaDoResumo'
import { Botao, CaixaMarcar, Selecao } from '../ui'

const TEMAS: { valor: Tema; texto: string }[] = [
  { valor: 'claro', texto: 'Claro' },
  { valor: 'escuro', texto: 'Escuro' },
  { valor: 'sistema', texto: 'O mesmo do computador' },
]

const CORES: { valor: string; texto: string }[] = [
  { valor: '', texto: 'As da empresa' },
  ...NOMES_PALETAS.map((nome) => ({ valor: nome as string, texto: PALETAS[nome].nome })),
]

/** Letras, espaços e contraste, com uma amostra de como fica. Vale na hora, sem botão de salvar. */
export function LeituraFacil() {
  const { leitura, mudarLeitura } = useTema()
  const mudar = (parte: Partial<Leitura>) => mudarLeitura({ ...leitura, ...parte })

  return (
    <div className="flex flex-col gap-3">
      <Selecao
        rotulo="Tamanho das letras"
        opcoes={TAMANHOS_LETRA}
        value={leitura.letra}
        onChange={(evento) => mudar({ letra: evento.target.value as TamanhoLetra })}
      />
      <CaixaMarcar
        rotulo="Botões e linhas mais espaçados"
        checked={leitura.folga === 'ampla'}
        onChange={(evento) => mudar({ folga: evento.target.checked ? 'ampla' : 'normal' })}
      />
      <CaixaMarcar
        rotulo="Alto contraste"
        checked={leitura.contraste}
        onChange={(evento) => mudar({ contraste: evento.target.checked })}
      />
      <CaixaMarcar
        rotulo="Sublinhar os links"
        checked={leitura.sublinharLinks}
        onChange={(evento) => mudar({ sublinharLinks: evento.target.checked })}
      />
      <CaixaMarcar
        rotulo="Reduzir animações"
        checked={leitura.semAnimacao}
        onChange={(evento) => mudar({ semAnimacao: evento.target.checked })}
      />
    </div>
  )
}

/** O que é só de quem está usando. Segue o login em qualquer computador. */
export function MinhasPreferencias() {
  const { tema, mudarTema, paleta, mudarPaleta, calculadora, mudarCalculadora } = useTema()
  const { idioma, mudarIdioma, avisoFiscal, t } = useIdioma()

  return (
    <div className="flex flex-col gap-6 md:flex-row md:items-start">
      <div className="flex w-full max-w-sm flex-col gap-4">
        <Selecao
          rotulo="Idioma da interface"
          opcoes={IDIOMAS}
          value={idioma}
          dica={avisoFiscal}
          onChange={(evento) => mudarIdioma(evento.target.value as Idioma)}
        />
        <Selecao
          rotulo="Claro ou escuro"
          opcoes={TEMAS}
          value={tema}
          onChange={(evento) => mudarTema(evento.target.value as Tema)}
        />
        <Selecao
          rotulo="Cores"
          opcoes={CORES}
          value={paleta ?? ''}
          onChange={(evento) => mudarPaleta((evento.target.value || null) as NomePaleta | null)}
        />
        <LeituraFacil />
        <CaixaMarcar
          rotulo="Mostrar o botão da calculadora no alto"
          checked={calculadora}
          onChange={(evento) => mudarCalculadora(evento.target.checked)}
        />
        <PreferenciaDoResumo />
        <p className="text-sm text-texto-suave">
          {t('Vale só para você e segue o seu login em qualquer computador.')}
        </p>
      </div>
      <Amostra />
    </div>
  )
}

function Amostra() {
  const { t } = useIdioma()
  return (
    <figure aria-label={t('Amostra')} className="w-full max-w-md rounded-lg border border-borda p-4">
      <figcaption className="mb-3 text-sm font-semibold text-texto-suave">{t('Como fica')}</figcaption>
      <table className="w-full text-sm">
        <thead>
          <tr className="border-b border-borda text-left">
            <th className="py-2">{t('Produto')}</th>
            <th className="py-2 text-right">{t('Preço')}</th>
          </tr>
        </thead>
        <tbody>
          <tr className="border-b border-borda">
            <td className="py-2">{t('Caderno 96 folhas')}</td>
            <td className="py-2 text-right tabular-nums">R$ 12,90</td>
          </tr>
          <tr>
            <td className="py-2">{t('Caneta azul')}</td>
            <td className="py-2 text-right tabular-nums">R$ 2,50</td>
          </tr>
        </tbody>
      </table>
      <div className="mt-3 flex flex-wrap items-center gap-3">
        <Botao>Salvar</Botao>
        <Botao variante="secundario">Cancelar</Botao>
        <a href="#conteudo" className="text-sm text-destaque">
          {t('Um link')}
        </a>
      </div>
    </figure>
  )
}
