import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarConfiguracaoNfse } from '../../services/nfse'
import type { ConfiguracaoNfse as Configuracao } from '../../types'
import { Botao, CaixaMarcar, Campo } from '../ui'

export function ConfiguracaoNfse({ inicial }: { inicial: Configuracao }) {
  const [dados, setDados] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo(dados)

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarConfiguracaoNfse(dados)
      marcarSalvo()
      toast.success('Configuração da NFS-e salva.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const numero = (campo: 'serie' | 'proximoNumero', rotulo: string) => (
    <Campo
      rotulo={rotulo}
      type="number"
      min={1}
      value={Number.isNaN(dados[campo]) ? '' : dados[campo]}
      onChange={(e) => setDados({ ...dados, [campo]: e.target.valueAsNumber })}
    />
  )

  return (
    <form onSubmit={salvar} className="flex flex-col gap-4">
      <CaixaMarcar
        rotulo="Emitir NFS-e simulada"
        dica="Só para teste: não envia à prefeitura nem ao ambiente nacional. Não vale como nota fiscal."
        checked={dados.ativa}
        onChange={(e) => setDados({ ...dados, ativa: e.target.checked })}
      />
      <div className="grid gap-4 sm:grid-cols-2">
        {numero('serie', 'Série')}
        {numero('proximoNumero', 'Próximo número')}
        <Campo
          rotulo="Inscrição municipal"
          maxLength={20}
          value={dados.inscricaoMunicipal ?? ''}
          onChange={(e) => setDados({ ...dados, inscricaoMunicipal: e.target.value || null })}
        />
        <Campo
          rotulo="Código de serviço padrão (LC 116)"
          maxLength={6}
          placeholder="14.01"
          value={dados.codigoPadrao ?? ''}
          onChange={(e) => setDados({ ...dados, codigoPadrao: e.target.value || null })}
        />
        <Campo
          rotulo="Alíquota padrão do ISS (%)"
          type="number"
          min={0}
          max={5}
          step="0.01"
          dica="Varia por município e serviço. Confirme com o contador."
          value={dados.aliquotaPadrao ?? ''}
          onChange={(e) => setDados({ ...dados, aliquotaPadrao: e.target.value === '' ? null : Number(e.target.value) })}
        />
      </div>
      <div>
        <Botao type="submit" carregando={salvando}>
          Salvar
        </Botao>
      </div>
    </form>
  )
}
