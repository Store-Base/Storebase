import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarConfiguracaoNfe } from '../../services/notas'
import type { ConfiguracaoNfe as Configuracao } from '../../types'
import { Botao, CaixaMarcar, Campo } from '../ui'

export function ConfiguracaoNfe({ inicial }: { inicial: Configuracao }) {
  const [dados, setDados] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo(dados)

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarConfiguracaoNfe(dados)
      marcarSalvo()
      toast.success('Configuração da NF-e salva.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const numero = (campo: 'serie' | 'proximoNumero', rotulo: string, min: number) => (
    <Campo
      rotulo={rotulo}
      type="number"
      min={min}
      value={Number.isNaN(dados[campo]) ? '' : dados[campo]}
      onChange={(evento) => setDados({ ...dados, [campo]: evento.target.valueAsNumber })}
    />
  )

  return (
    <form onSubmit={salvar} className="flex flex-col gap-4">
      <CaixaMarcar
        rotulo="Emitir NF-e simulada"
        dica="Só para teste: monta, assina e confere o XML, mas não envia à SEFAZ. Não vale como nota fiscal."
        checked={dados.ativa}
        onChange={(evento) => setDados({ ...dados, ativa: evento.target.checked })}
      />
      <div className="grid gap-4 sm:grid-cols-2">
        {numero('serie', 'Série', 1)}
        {numero('proximoNumero', 'Próximo número', 1)}
      </div>
      <CaixaMarcar
        rotulo="Aplicar os prazos de cancelamento e de carta de correção"
        dica="Desligado, dá para cancelar e corrigir notas antigas nos testes."
        checked={dados.prazos}
        onChange={(evento) => setDados({ ...dados, prazos: evento.target.checked })}
      />
      <CaixaMarcar
        rotulo="Calcular o DIFAL e o FCP"
        dica="Diferença entre o ICMS do estado de destino e o interestadual. Entra na NF-e para consumidor não contribuinte de outro estado. Loja do Simples ou MEI não destaca."
        checked={dados.difal}
        onChange={(evento) => setDados({ ...dados, difal: evento.target.checked })}
      />
      <p className="text-sm text-texto-suave">
        O emitente e o endereço são os da NFC-e e de “Dados fiscais e regime da loja”.
      </p>
      <div>
        <Botao type="submit" carregando={salvando}>
          Salvar
        </Botao>
      </div>
    </form>
  )
}
