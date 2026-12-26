import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { excluirAliquotaUf, listarAliquotasUf, salvarAliquotaUf } from '../../services/notas'
import type { AliquotaUf } from '../../types'
import { formatarData } from '../../utils/formatadores'
import { Botao, Campo, Selecao, Tabela } from '../ui'

interface Rascunho {
  uf: string
  ncm: string
  interna: string
  fcp: string
  fonte: string
}

const VAZIO: Rascunho = { uf: '', ncm: '', interna: '', fcp: '0', fonte: '' }

/** A alíquota interna e o FCP de cada UF de destino, com as exceções por NCM. */
export function ConfiguracaoDifal({ inicial }: { inicial: AliquotaUf[] }) {
  const [aliquotas, setAliquotas] = useState(inicial)
  const [dados, setDados] = useState(VAZIO)
  const [salvando, setSalvando] = useState(false)
  useNaoSalvo(dados)
  const ufs = [...new Set(aliquotas.map((a) => a.uf))]

  const campo = (nome: keyof Rascunho) => ({
    value: dados[nome],
    onChange: (evento: { target: { value: string } }) =>
      setDados({ ...dados, [nome]: evento.target.value }),
  })

  async function recarregar() {
    setAliquotas(await listarAliquotasUf())
  }

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarAliquotaUf({
        uf: dados.uf,
        ncm: dados.ncm,
        interna: Number(dados.interna),
        fcp: Number(dados.fcp || 0),
        fonte: dados.fonte,
        conferidoEm: new Date().toLocaleDateString('en-CA'),
      })
      toast.success('Alíquota salva.')
      setDados(VAZIO)
      await recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  async function excluir(aliquota: AliquotaUf) {
    try {
      await excluirAliquotaUf(aliquota)
      await recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <p className="text-sm text-texto-suave">
        Os valores iniciais vêm de tabelas de terceiros, não das Secretarias de Fazenda: confira antes
        de usar. A alíquota interestadual (4%, 7% ou 12%) o sistema calcula sozinho.
      </p>
      <form onSubmit={salvar} className="grid gap-3 sm:grid-cols-5">
        <Selecao
          rotulo="UF"
          textoVazio="Escolha"
          opcoes={ufs.map((uf) => ({ valor: uf, texto: uf }))}
          {...campo('uf')}
        />
        <Campo rotulo="NCM" dica="Vazio: regra geral." inputMode="numeric" {...campo('ncm')} />
        <Campo rotulo="Interna (%)" type="number" step="0.01" min={0} {...campo('interna')} />
        <Campo rotulo="FCP (%)" type="number" step="0.01" min={0} max={2} {...campo('fcp')} />
        <Campo rotulo="Fonte" maxLength={200} {...campo('fonte')} />
        <div className="sm:col-span-5">
          <Botao type="submit" carregando={salvando} disabled={!dados.uf || !dados.interna}>
            Salvar alíquota
          </Botao>
        </div>
      </form>
      <div className="max-h-96 overflow-auto">
        <Tabela<AliquotaUf>
          legenda="Alíquotas por UF"
          colunas={[
            { titulo: 'UF', celula: ({ uf }) => uf },
            { titulo: 'NCM', celula: ({ ncm }) => ncm || 'Geral' },
            { titulo: 'Interna', numerica: true, celula: ({ interna }) => `${interna.toLocaleString('pt-BR')}%` },
            { titulo: 'FCP', numerica: true, celula: ({ fcp }) => `${fcp.toLocaleString('pt-BR')}%` },
            { titulo: 'Fonte', celula: ({ fonte }) => fonte },
            { titulo: 'Conferida em', celula: ({ conferidoEm }) => formatarData(conferidoEm) },
            {
              titulo: 'Ações',
              celula: (a) => (
                <span className="flex gap-1">
                  <Botao
                    variante="discreto"
                    onClick={() =>
                      setDados({
                        uf: a.uf,
                        ncm: a.ncm,
                        interna: String(a.interna),
                        fcp: String(a.fcp),
                        fonte: a.fonte,
                      })
                    }
                  >
                    Editar
                  </Botao>
                  {a.ncm && (
                    <Botao variante="discreto" onClick={() => void excluir(a)}>
                      Excluir
                    </Botao>
                  )}
                </span>
              ),
            },
          ]}
          linhas={aliquotas}
          chave={({ uf, ncm }) => `${uf}-${ncm}`}
        />
      </div>
    </div>
  )
}
