import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarConfiguracaoNfce } from '../../services/nfce'
import type { ConfiguracaoNfce as Configuracao } from '../../types'
import { Botao, CaixaMarcar, Campo } from '../ui'

type CampoTexto = 'inscricaoEstadual' | 'logradouro' | 'numero' | 'bairro' | 'municipio' | 'cep'
type CampoNumero = 'serie' | 'proximoNumero'

const TEXTOS: [CampoTexto, string, number][] = [
  ['inscricaoEstadual', 'Inscrição estadual', 18],
  ['logradouro', 'Rua', 60],
  ['numero', 'Número', 60],
  ['bairro', 'Bairro', 60],
  ['municipio', 'Município', 60],
  ['cep', 'CEP', 9],
]

export function ConfiguracaoNfce({ inicial }: { inicial: Configuracao }) {
  const [dados, setDados] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo(dados)

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarConfiguracaoNfce(dados)
      marcarSalvo()
      toast.success(
        dados.ativa
          ? 'NFC-e simulada ligada. O botão de emitir aparece no detalhe de cada pedido de venda.'
          : 'Configuração da NFC-e salva.',
      )
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const numero = (campo: CampoNumero, rotulo: string) => (
    <Campo
      rotulo={rotulo}
      type="number"
      min={1}
      value={Number.isNaN(dados[campo]) ? '' : dados[campo]}
      onChange={(evento) => setDados({ ...dados, [campo]: evento.target.valueAsNumber })}
    />
  )

  return (
    <form onSubmit={salvar} className="flex flex-col gap-4">
      <CaixaMarcar
        rotulo="Emitir NFC-e simulada"
        dica="Só para teste: monta, assina e confere o XML, mas não envia à SEFAZ. Não vale como nota fiscal."
        checked={dados.ativa}
        onChange={(evento) => setDados({ ...dados, ativa: evento.target.checked })}
      />
      <p className="text-sm text-texto-suave">
        O CNPJ, a razão social, a UF e o município (código IBGE) vêm de “Dados fiscais e regime da
        loja”. Enquanto eles não forem preenchidos, a nota sai com uma loja fictícia.
      </p>
      <div className="grid gap-4 sm:grid-cols-3">
        {TEXTOS.map(([campo, rotulo, maximo]) => (
          <Campo
            key={campo}
            rotulo={rotulo}
            maxLength={maximo}
            value={dados[campo]}
            onChange={(evento) => setDados({ ...dados, [campo]: evento.target.value })}
          />
        ))}
        {numero('serie', 'Série')}
        {numero('proximoNumero', 'Próximo número')}
      </div>
      <div>
        <Botao type="submit" carregando={salvando}>
          Salvar NFC-e
        </Botao>
      </div>
    </form>
  )
}
