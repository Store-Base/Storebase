import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { atualizarRegra, cadastrarRegra } from '../../services/tributos'
import type { RegraTributaria } from '../../types'
import { formatarCodigoIbge, formatarNcm, formatarUf } from '../../utils/fiscal'
import { soNumeros } from '../../utils/formatadores'
import { Botao, Campo, Modal } from '../ui'

interface FormularioRegraProps {
  /** Sem regra, o formulário cadastra uma nova. */
  regra: RegraTributaria | null
  aoFechar: () => void
  aoSalvar: () => void
}

const ALIQUOTAS = [
  { campo: 'aliqCbs', rotulo: 'CBS (%)', maximo: 100 },
  { campo: 'aliqIbsUf', rotulo: 'IBS da UF (%)', maximo: 100 },
  { campo: 'aliqIbsMun', rotulo: 'IBS do município (%)', maximo: 100 },
  {
    campo: 'percReducao',
    rotulo: 'Redução (%)',
    maximo: 100,
    dica: 'Abate a mesma parte da CBS e do IBS.',
  },
  // O Imposto Seletivo e o IPI podem passar de 100%.
  { campo: 'aliqIs', rotulo: 'Imposto Seletivo (%)', maximo: 999.9999 },
  { campo: 'valorIsUnitario', rotulo: 'Seletivo por unidade (R$)', maximo: 99_999_999.9999 },
] as const

const LEGADO = [
  { cst: 'cstIcms', aliquota: 'aliqIcms', nome: 'ICMS', digitos: 3, maximo: 100 },
  { cst: 'cstIpi', aliquota: 'aliqIpi', nome: 'IPI', digitos: 2, maximo: 999.9999 },
] as const

const SUBSTITUICAO = [
  {
    campo: 'percReducaoIcms',
    rotulo: 'Redução da base do ICMS (%)',
    maximo: 100,
    dica: 'Só nos CST com redução, como 20 e 70.',
  },
  { campo: 'mvaSt', rotulo: 'MVA do ICMS-ST (%)', maximo: 999.9999 },
  {
    campo: 'aliqIcmsSt',
    rotulo: 'ICMS-ST (%)',
    maximo: 100,
    dica: 'Alíquota interna do estado de destino.',
  },
] as const

function valoresIniciais(regra: RegraTributaria | null) {
  const numero = (valor?: number) => (valor ? String(valor) : '')
  return {
    ncm: formatarNcm(regra?.ncm ?? ''),
    ufDestino: regra?.ufDestino ?? '',
    codigoIbgeDestino: regra?.codigoIbgeDestino ?? '',
    vigenciaInicio: regra?.vigenciaInicio ?? '',
    vigenciaFim: regra?.vigenciaFim ?? '',
    cstIbsCbs: regra?.cstIbsCbs ?? '',
    cClassTrib: regra?.cClassTrib ?? '',
    aliqCbs: numero(regra?.aliqCbs),
    aliqIbsUf: numero(regra?.aliqIbsUf),
    aliqIbsMun: numero(regra?.aliqIbsMun),
    percReducao: numero(regra?.percReducao),
    aliqIs: numero(regra?.aliqIs),
    valorIsUnitario: numero(regra?.valorIsUnitario),
    cstIcms: regra?.cstIcms ?? '',
    aliqIcms: numero(regra?.aliqIcms),
    cstIpi: regra?.cstIpi ?? '',
    aliqIpi: numero(regra?.aliqIpi),
    percReducaoIcms: numero(regra?.percReducaoIcms),
    mvaSt: numero(regra?.mvaSt),
    aliqIcmsSt: numero(regra?.aliqIcmsSt),
  }
}

type Valores = ReturnType<typeof valoresIniciais>
type Erros = Partial<Record<keyof Valores, string>>

/** Vigência sobreposta e UF inexistente ficam com o servidor. */
function validar(valores: Valores): Erros {
  const erros: Erros = {}
  if (soNumeros(valores.ncm).length !== 8) erros.ncm = 'Informe os 8 dígitos.'
  if (valores.ufDestino.length !== 2) erros.ufDestino = 'Informe as 2 letras.'
  if (valores.codigoIbgeDestino && valores.codigoIbgeDestino.length !== 7) {
    erros.codigoIbgeDestino = 'Informe os 7 dígitos ou deixe em branco.'
  }
  if (!valores.vigenciaInicio) erros.vigenciaInicio = 'Informe a data.'
  if (valores.vigenciaFim && valores.vigenciaFim < valores.vigenciaInicio) {
    erros.vigenciaFim = 'O fim não pode ser antes do início.'
  }
  if (valores.cstIbsCbs.length !== 3) erros.cstIbsCbs = 'Informe os 3 dígitos.'
  if (valores.cClassTrib.length !== 6) erros.cClassTrib = 'Informe os 6 dígitos.'
  else if (!valores.cClassTrib.startsWith(valores.cstIbsCbs)) {
    erros.cClassTrib = 'Precisa começar com o CST.'
  }
  for (const { campo, maximo } of [
    ...ALIQUOTAS,
    ...SUBSTITUICAO,
    ...LEGADO.map(({ aliquota, maximo }) => ({ campo: aliquota, maximo })),
  ]) {
    const valor = Number(valores[campo])
    if (valor < 0 || valor > maximo) {
      erros[campo] = `Informe de 0 a ${maximo.toLocaleString('pt-BR', { maximumFractionDigits: 4 })}.`
    }
  }
  return erros
}

export function FormularioRegra({ regra, aoFechar, aoSalvar }: FormularioRegraProps) {
  const idForm = useId()
  const [valores, setValores] = useState(() => valoresIniciais(regra))
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const erros = tentou ? validar(valores) : {}

  function mudar(novos: Partial<Valores>) {
    setValores((atuais) => ({ ...atuais, ...novos }))
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (Object.keys(validar(valores)).length > 0) return

    const entrada = {
      ncm: soNumeros(valores.ncm),
      ufDestino: valores.ufDestino,
      codigoIbgeDestino: valores.codigoIbgeDestino || null,
      vigenciaInicio: valores.vigenciaInicio,
      vigenciaFim: valores.vigenciaFim || null,
      cstIbsCbs: valores.cstIbsCbs,
      cClassTrib: valores.cClassTrib,
      aliqCbs: Number(valores.aliqCbs),
      aliqIbsUf: Number(valores.aliqIbsUf),
      aliqIbsMun: Number(valores.aliqIbsMun),
      percReducao: Number(valores.percReducao),
      aliqIs: Number(valores.aliqIs),
      valorIsUnitario: Number(valores.valorIsUnitario),
      cstIcms: valores.cstIcms || null,
      aliqIcms: Number(valores.aliqIcms),
      cstIpi: valores.cstIpi || null,
      aliqIpi: Number(valores.aliqIpi),
      percReducaoIcms: Number(valores.percReducaoIcms),
      mvaSt: Number(valores.mvaSt),
      aliqIcmsSt: Number(valores.aliqIcmsSt),
    }
    setSalvando(true)
    try {
      if (regra) await atualizarRegra(regra.id, entrada)
      else await cadastrarRegra(entrada)
      toast.success(regra ? 'Regra atualizada.' : 'Regra cadastrada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  const campoNumero = (campo: keyof Valores, rotulo: string, maximo: number, dica?: string) => (
    <Campo
      key={campo}
      rotulo={rotulo}
      type="number"
      min={0}
      max={maximo}
      step={0.0001}
      inputMode="decimal"
      placeholder="0"
      value={valores[campo]}
      onChange={(evento) => mudar({ [campo]: evento.target.value })}
      erro={erros[campo]}
      dica={dica}
    />
  )

  return (
    <Modal
      aberto
      largura="grande"
      titulo={regra ? 'Editar regra tributária' : 'Nova regra tributária'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {regra ? 'Salvar alterações' : 'Cadastrar regra'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-6">
        <fieldset className="grid gap-4 sm:grid-cols-3">
          <legend className="mb-2 font-semibold">Onde e quando vale</legend>
          <Campo
            rotulo="NCM"
            required
            inputMode="numeric"
            placeholder="0000.00.00"
            value={valores.ncm}
            onChange={(evento) => mudar({ ncm: formatarNcm(evento.target.value) })}
            erro={erros.ncm}
          />
          <Campo
            rotulo="UF de destino"
            required
            value={valores.ufDestino}
            onChange={(evento) => mudar({ ufDestino: formatarUf(evento.target.value) })}
            erro={erros.ufDestino}
          />
          <Campo
            rotulo="Código IBGE do município"
            inputMode="numeric"
            value={valores.codigoIbgeDestino}
            onChange={(evento) =>
              mudar({ codigoIbgeDestino: formatarCodigoIbge(evento.target.value) })
            }
            erro={erros.codigoIbgeDestino}
            dica="Em branco, vale para a UF inteira."
          />
          <Campo
            rotulo="Início da vigência"
            required
            type="date"
            value={valores.vigenciaInicio}
            onChange={(evento) => mudar({ vigenciaInicio: evento.target.value })}
            erro={erros.vigenciaInicio}
          />
          <Campo
            rotulo="Fim da vigência"
            type="date"
            value={valores.vigenciaFim}
            onChange={(evento) => mudar({ vigenciaFim: evento.target.value })}
            erro={erros.vigenciaFim}
            dica="Em branco, vale até ser encerrada."
          />
        </fieldset>

        <fieldset className="grid gap-4 sm:grid-cols-3">
          <legend className="mb-2 font-semibold">IBS, CBS e Imposto Seletivo</legend>
          <Campo
            rotulo="CST do IBS e da CBS"
            required
            inputMode="numeric"
            value={valores.cstIbsCbs}
            onChange={(evento) =>
              mudar({ cstIbsCbs: soNumeros(evento.target.value).slice(0, 3) })
            }
            erro={erros.cstIbsCbs}
          />
          <Campo
            rotulo="cClassTrib"
            required
            inputMode="numeric"
            value={valores.cClassTrib}
            onChange={(evento) =>
              mudar({ cClassTrib: soNumeros(evento.target.value).slice(0, 6) })
            }
            erro={erros.cClassTrib}
            dica="Os 3 primeiros dígitos são o CST."
          />
          <p className="self-center text-sm text-texto-suave">
            Copie os códigos e as alíquotas da tabela oficial em vigor.
          </p>
          {ALIQUOTAS.map((aliquota) =>
            campoNumero(
              aliquota.campo,
              aliquota.rotulo,
              aliquota.maximo,
              'dica' in aliquota ? aliquota.dica : undefined,
            ),
          )}
        </fieldset>

        <fieldset className="grid gap-4 sm:grid-cols-4">
          <legend className="mb-2 font-semibold">ICMS e IPI</legend>
          {LEGADO.map(({ cst, aliquota, nome, digitos, maximo }) => [
            <Campo
              key={cst}
              rotulo={`CST do ${nome}`}
              inputMode="numeric"
              value={valores[cst]}
              onChange={(evento) =>
                mudar({ [cst]: soNumeros(evento.target.value).slice(0, digitos) })
              }
            />,
            campoNumero(aliquota, `${nome} (%)`, maximo),
          ])}
          <p className="text-sm text-texto-suave sm:col-span-4">
            O IPI soma ao total com o CST 49, 50 ou 99, e só fora do Simples. O ICMS já está no
            preço. No pedido de venda, vale o CST do ICMS do item, e o daqui só é usado sem ele.
          </p>
        </fieldset>

        <fieldset className="grid gap-4 sm:grid-cols-3">
          <legend className="mb-2 font-semibold">Substituição tributária (ICMS-ST)</legend>
          {SUBSTITUICAO.map((item) =>
            campoNumero(
              item.campo,
              item.rotulo,
              item.maximo,
              'dica' in item ? item.dica : undefined,
            ),
          )}
          <p className="text-sm text-texto-suave sm:col-span-3">
            Só é cobrado quando o CFOP do pedido de venda é o de quem recolhe o ICMS-ST, como 5401 e 5403.
          </p>
        </fieldset>
      </form>
    </Modal>
  )
}
