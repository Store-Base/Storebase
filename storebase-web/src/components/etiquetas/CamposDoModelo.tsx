import type { ModeloEtiquetaEntrada } from '../../types'
import { CaixaMarcar, Campo, Selecao } from '../ui'

type CampoNumerico =
  | 'largura'
  | 'altura'
  | 'colunas'
  | 'linhas'
  | 'margemSuperior'
  | 'margemEsquerda'
  | 'espacoHorizontal'
  | 'espacoVertical'
  | 'fonte'

type CampoMarcado =
  | 'mostrarLoja'
  | 'mostrarNome'
  | 'mostrarMarca'
  | 'mostrarPreco'
  | 'mostrarBarras'
  | 'mostrarCodigo'
  | 'mostrarLocalizacao'

const NUMEROS: [CampoNumerico, string][] = [
  ['largura', 'Largura (mm)'],
  ['altura', 'Altura (mm)'],
  ['colunas', 'Colunas'],
  ['linhas', 'Linhas por folha'],
  ['margemSuperior', 'Margem de cima (mm)'],
  ['margemEsquerda', 'Margem da esquerda (mm)'],
  ['espacoHorizontal', 'Entre colunas (mm)'],
  ['espacoVertical', 'Entre linhas (mm)'],
  ['fonte', 'Tamanho da letra'],
]

const MARCADOS: [CampoMarcado, string][] = [
  ['mostrarNome', 'Nome do produto'],
  ['mostrarPreco', 'Preço'],
  ['mostrarBarras', 'Código de barras'],
  ['mostrarCodigo', 'Número do código'],
  ['mostrarMarca', 'Marca'],
  ['mostrarLoja', 'Nome da loja'],
  ['mostrarLocalizacao', 'Localização'],
]

const SO_NA_FOLHA: CampoNumerico[] = ['linhas', 'espacoVertical']

/** As mesmas dos dois modelos que já vêm no sistema. */
const MEDIDAS: Record<ModeloEtiquetaEntrada['folha'], Partial<ModeloEtiquetaEntrada>> = {
  A4: {
    folha: 'A4',
    largura: 63.5,
    altura: 33.9,
    colunas: 3,
    linhas: 8,
    margemSuperior: 13,
    margemEsquerda: 7,
    espacoHorizontal: 2.5,
    espacoVertical: 0,
  },
  ROLO: {
    folha: 'ROLO',
    largura: 50,
    altura: 30,
    colunas: 1,
    linhas: 1,
    margemSuperior: 0,
    margemEsquerda: 0,
    espacoHorizontal: 0,
    espacoVertical: 0,
  },
}

export function CamposDoModelo({
  modelo,
  aoMudar,
}: {
  modelo: ModeloEtiquetaEntrada
  aoMudar: (mudanca: Partial<ModeloEtiquetaEntrada>) => void
}) {
  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-2">
        <Campo
          rotulo="Nome do modelo"
          value={modelo.nome}
          maxLength={60}
          onChange={(evento) => aoMudar({ nome: evento.target.value })}
        />
        <Selecao
          rotulo="Papel"
          opcoes={[
            { valor: 'A4', texto: 'Folha A4 de etiquetas' },
            { valor: 'ROLO', texto: 'Impressora de etiquetas (rolo)' },
          ]}
          value={modelo.folha}
          // Trocar de papel traz as medidas comuns dele, para ajustar a partir delas.
          onChange={(evento) => aoMudar(MEDIDAS[evento.target.value as 'A4' | 'ROLO'])}
        />
      </div>
      <div className="grid grid-cols-2 gap-4 sm:grid-cols-3">
        {NUMEROS.filter(([campo]) => modelo.folha === 'A4' || !SO_NA_FOLHA.includes(campo)).map(
          ([campo, rotulo]) => (
            <Campo
              key={campo}
              rotulo={rotulo}
              type="number"
              inputMode="decimal"
              step={campo === 'colunas' || campo === 'linhas' || campo === 'fonte' ? 1 : 0.1}
              value={Number.isNaN(modelo[campo]) ? '' : modelo[campo]}
              onChange={(evento) => aoMudar({ [campo]: evento.target.valueAsNumber })}
            />
          ),
        )}
      </div>
      <fieldset>
        <legend className="mb-2 text-sm font-medium">O que sai na etiqueta</legend>
        <div className="grid gap-2 sm:grid-cols-3">
          {MARCADOS.map(([campo, rotulo]) => (
            <CaixaMarcar
              key={campo}
              rotulo={rotulo}
              checked={modelo[campo]}
              onChange={(evento) => aoMudar({ [campo]: evento.target.checked })}
            />
          ))}
        </div>
      </fieldset>
      <Campo
        rotulo="Texto livre"
        dica="Sai igual em todas, como “Oferta da semana”. Opcional."
        value={modelo.texto ?? ''}
        maxLength={60}
        onChange={(evento) => aoMudar({ texto: evento.target.value || null })}
      />
    </div>
  )
}
