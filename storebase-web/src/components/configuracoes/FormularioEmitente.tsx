import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useBuscaCep } from '../../hooks/useBuscaCep'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarEmitente } from '../../services/emitente'
import type { Emitente, RegimeIbsCbs, RegimeTributario } from '../../types'
import { documentoValido, ehCnpj, formatarDocumento, limparDocumento } from '../../utils/documento'
import {
  formatarCodigoIbge,
  formatarUf,
  OPCOES_REGIME,
  OPCOES_REGIME_IBS_CBS,
  REGIMES,
} from '../../utils/fiscal'
import { formatarCep } from '../../utils/formatadores'
import { BotaoCnpj } from '../integracoes/BotaoCnpj'
import { Botao, Campo, Selecao } from '../ui'

function valoresIniciais(emitente: Emitente | null) {
  return {
    razaoSocial: emitente?.razaoSocial ?? '',
    cnpj: formatarDocumento(emitente?.cnpj ?? ''),
    uf: emitente?.uf ?? '',
    codigoIbge: emitente?.codigoIbge ?? '',
    regimeTributario: (emitente?.regimeTributario ?? '') as RegimeTributario | '',
    regimeIbsCbs: emitente?.regimeIbsCbs ?? '',
  }
}

type Valores = ReturnType<typeof valoresIniciais>

function regimeDe({ regimeTributario }: Valores) {
  return regimeTributario ? REGIMES[regimeTributario] : undefined
}

type Erros = Partial<Record<keyof Valores, string>>

function validar(valores: Valores): Erros {
  const erros: Erros = {}
  if (!valores.razaoSocial.trim()) erros.razaoSocial = 'Informe a razão social.'
  if (!ehCnpj(valores.cnpj) || !documentoValido(valores.cnpj)) {
    erros.cnpj = 'Informe um CNPJ válido.'
  }
  if (valores.uf.length !== 2) erros.uf = 'Informe as 2 letras.'
  if (valores.codigoIbge.length !== 7) erros.codigoIbge = 'Informe os 7 dígitos.'
  if (!valores.regimeTributario) erros.regimeTributario = 'Escolha o regime tributário.'
  if (regimeDe(valores)?.escolheIbsCbs && !valores.regimeIbsCbs) erros.regimeIbsCbs = 'Escolha como a loja recolhe IBS e CBS.'
  return erros
}

/** Sem emitente, é o primeiro cadastro. */
export function FormularioEmitente({ emitente }: { emitente: Emitente | null }) {
  const [valores, setValores] = useState(() => valoresIniciais(emitente))
  const [cep, setCep] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo(valores)
  const erros = tentou ? validar(valores) : {}
  const regime = regimeDe(valores)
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
        regimeTributario: valores.regimeTributario as RegimeTributario,
        // Fora do Simples não há escolha, e o servidor grava a única opção do regime.
        regimeIbsCbs: (valores.regimeIbsCbs || 'REGULAR') as RegimeIbsCbs,
      })
      marcarSalvo()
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

      <div className="empty:hidden sm:col-span-6">
        <BotaoCnpj
          documento={valores.cnpj}
          aoEncontrar={(empresa) =>
            setValores((atuais) => ({
              ...atuais,
              razaoSocial: empresa.razaoSocial.slice(0, 150) || atuais.razaoSocial,
              uf: empresa.uf || atuais.uf,
              codigoIbge: empresa.codigoIbge || atuais.codigoIbge,
            }))
          }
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
          rotulo="Regime tributário"
          required
          textoVazio="Escolha uma opção"
          opcoes={OPCOES_REGIME}
          value={valores.regimeTributario}
          onChange={(evento) => 
            mudar({ regimeTributario: evento.target.value as RegimeTributario | '' })
          }
          erro={erros.regimeTributario}
          dica={
            emitente && !emitente.regimeTributario
              ? `A loja está com o CRT ${emitente.crt}. Escolha qual dos regimes é o dela.`
              : 'Na dúvida, confirme com o contador da loja.'
          }
        />
      </div>
      {regime?.escolheIbsCbs && (
        <div className="sm:col-span-3">
          <Selecao
            rotulo="Recolhimento de IBS e CBS"
            required
            textoVazio="Escolha uma opção"
            opcoes={OPCOES_REGIME_IBS_CBS}
            value={valores.regimeIbsCbs}
            onChange={(evento) => mudar({ regimeIbsCbs: evento.target.value as RegimeIbsCbs | '' })}
            erro={erros.regimeIbsCbs}
            dica="Só o Simples Nacional escolhe."
          />
        </div>
      )}
      {regime && (
        <div className="rounded-md bg-rebaixado p-4 text-sm sm:col-span-6">
          <p className="mb-1 font-semibold">O que muda no pedido de venda com {regime.nome}</p>
          <ul className="flex list-disc flex-col gap-1 pl-5 text-texto-suave">
            {regime.muda.map((texto) => (
              <li key={texto}>{texto}</li>
            ))}
          </ul>
        </div>
      )}

      <div className="flex justify-end sm:col-span-6">
        <Botao type="submit" carregando={salvando}>
          Salvar dados da loja
        </Botao>
      </div>
    </form>
  )
}
