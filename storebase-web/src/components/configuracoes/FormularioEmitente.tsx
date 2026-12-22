import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useBuscaCep } from '../../hooks/useBuscaCep'
import { salvarEmitente } from '../../services/emitente'
import type { Emitente, RegimeIbsCbs } from '../../types'
import { documentoValido, ehCnpj, formatarDocumento, limparDocumento } from '../../utils/documento'
import {
  formatarCodigoIbge,
  formatarUf,
  OPCOES_CRT,
  OPCOES_REGIME_IBS_CBS,
} from '../../utils/fiscal'
import { formatarCep } from '../../utils/formatadores'
import { Botao, Campo, Selecao } from '../ui'

function valoresIniciais(emitente: Emitente | null) {
  return {
    razaoSocial: emitente?.razaoSocial ?? '',
    cnpj: formatarDocumento(emitente?.cnpj ?? ''),
    uf: emitente?.uf ?? '',
    codigoIbge: emitente?.codigoIbge ?? '',
    crt: emitente ? String(emitente.crt) : '',
    regimeIbsCbs: emitente?.regimeIbsCbs ?? '',
  }
}

type Valores = ReturnType<typeof valoresIniciais>
type Erros = Partial<Record<keyof Valores, string>>

function validar(valores: Valores): Erros {
  const erros: Erros = {}
  if (!valores.razaoSocial.trim()) erros.razaoSocial = 'Informe a razão social.'
  if (!ehCnpj(valores.cnpj) || !documentoValido(valores.cnpj)) {
    erros.cnpj = 'Informe um CNPJ válido.'
  }
  if (valores.uf.length !== 2) erros.uf = 'Informe as 2 letras.'
  if (valores.codigoIbge.length !== 7) erros.codigoIbge = 'Informe os 7 dígitos.'
  if (!valores.crt) erros.crt = 'Escolha o regime tributário.'
  if (!valores.regimeIbsCbs) erros.regimeIbsCbs = 'Escolha como a loja recolhe IBS e CBS.'
  return erros
}

/** Sem emitente, é o primeiro cadastro. */
export function FormularioEmitente({ emitente }: { emitente: Emitente | null }) {
  const [valores, setValores] = useState(() => valoresIniciais(emitente))
  const [cep, setCep] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const erros = tentou ? validar(valores) : {}
  const buscaCep = useBuscaCep({
    textoEncontrado: 'UF e código IBGE preenchidos.',
    aoEncontrar: ({ uf, codigoIbge }) => mudar({ uf, codigoIbge }),
  })

  function mudar(novos: Partial<Valores>) {
    setValores((atuais) => ({ ...atuais, ...novos }))
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (Object.keys(validar(valores)).length > 0) return

    setSalvando(true)
    try {
      await salvarEmitente({
        razaoSocial: valores.razaoSocial.trim(),
        cnpj: limparDocumento(valores.cnpj),
        uf: valores.uf,
        codigoIbge: valores.codigoIbge,
        crt: Number(valores.crt),
        regimeIbsCbs: valores.regimeIbsCbs as RegimeIbsCbs,
      })
      toast.success('Dados da loja salvos.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <form onSubmit={enviar} noValidate className="grid gap-4 sm:grid-cols-6">
      <div className="sm:col-span-4">
        <Campo
          rotulo="Razão social"
          required
          maxLength={150}
          value={valores.razaoSocial}
          onChange={(evento) => mudar({ razaoSocial: evento.target.value })}
          erro={erros.razaoSocial}
        />
      </div>
      <div className="sm:col-span-2">
        <Campo
          rotulo="CNPJ"
          required
          placeholder="00.000.000/0000-00"
          value={valores.cnpj}
          onChange={(evento) => mudar({ cnpj: formatarDocumento(evento.target.value) })}
          erro={erros.cnpj}
        />
      </div>

      <div className="sm:col-span-2">
        <Campo
          rotulo="Buscar pelo CEP"
          inputMode="numeric"
          placeholder="00000-000"
          value={cep}
          onChange={(evento) => {
            setCep(formatarCep(evento.target.value))
            void buscaCep.procurar(evento.target.value)
          }}
        />
        <p role="status" className="mt-1 text-sm text-texto-suave">
          {buscaCep.aviso ?? 'Preenche a UF e o código IBGE. O CEP não é gravado.'}
        </p>
      </div>
      <div className="sm:col-span-2">
        <Campo
          rotulo="UF"
          required
          value={valores.uf}
          onChange={(evento) => mudar({ uf: formatarUf(evento.target.value) })}
          erro={erros.uf}
        />
      </div>
      <div className="sm:col-span-2">
        <Campo
          rotulo="Código IBGE do município"
          required
          inputMode="numeric"
          value={valores.codigoIbge}
          onChange={(evento) => mudar({ codigoIbge: formatarCodigoIbge(evento.target.value) })}
          erro={erros.codigoIbge}
        />
      </div>

      <div className="sm:col-span-3">
        <Selecao
          rotulo="Regime tributário (CRT)"
          required
          textoVazio="Escolha uma opção"
          opcoes={OPCOES_CRT}
          value={valores.crt}
          onChange={(evento) => mudar({ crt: evento.target.value })}
          erro={erros.crt}
        />
      </div>
      <div className="sm:col-span-3">
        <Selecao
          rotulo="Recolhimento de IBS e CBS"
          required
          textoVazio="Escolha uma opção"
          opcoes={OPCOES_REGIME_IBS_CBS}
          value={valores.regimeIbsCbs}
          onChange={(evento) => mudar({ regimeIbsCbs: evento.target.value as RegimeIbsCbs | '' })}
          erro={erros.regimeIbsCbs}
          dica="Na dúvida, confirme com o contador da loja."
        />
      </div>

      <div className="flex justify-end sm:col-span-6">
        <Botao type="submit" carregando={salvando}>
          Salvar dados da loja
        </Botao>
      </div>
    </form>
  )
}
