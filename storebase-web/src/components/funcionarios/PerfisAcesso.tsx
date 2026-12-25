import { useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { excluirPerfil, listarPerfis, type PerfilAcesso, salvarPerfil } from '../../services/perfis'
import type { CodigoTela } from '../../types'
import { PERFIS_PRONTOS } from '../../utils/telas'
import { Botao, Campo, Selecao } from '../ui'

/** Preenche as telas de uma vez, e guarda a marcação atual como um perfil da loja. */
export function PerfisAcesso({ telas, aoAplicar }: { telas: CodigoTela[]; aoAplicar: (telas: CodigoTela[]) => void }) {
  const { dados } = useConsulta(listarPerfis)
  /** Depois de salvar ou excluir, vale a lista que o servidor devolveu. */
  const [alterados, setAlterados] = useState<PerfilAcesso[]>()
  const salvos = alterados ?? dados ?? []
  const [escolhido, setEscolhido] = useState('')
  const [nome, setNome] = useState('')
  const [salvando, setSalvando] = useState(false)
  const salvo = salvos.find((perfil) => `salvo:${perfil.id}` === escolhido)

  function aplicar(valor: string) {
    setEscolhido(valor)
    const perfil =
      PERFIS_PRONTOS.find((pronto) => `pronto:${pronto.nome}` === valor) ??
      salvos.find((outro) => `salvo:${outro.id}` === valor)
    if (perfil) aoAplicar(perfil.telas)
  }

  async function executar(acao: () => Promise<PerfilAcesso[]>, mensagem: string) {
    setSalvando(true)
    try {
      setAlterados(await acao())
      setEscolhido('')
      setNome('')
      toast.success(mensagem)
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <div className="flex flex-col gap-3 rounded-md border border-borda p-3">
      <Selecao
        rotulo="Aplicar um perfil pronto"
        textoVazio="Escolha para marcar as telas"
        opcoes={[
          ...PERFIS_PRONTOS.map(({ nome }) => ({ valor: `pronto:${nome}`, texto: nome })),
          ...salvos.map(({ id, nome }) => ({ valor: `salvo:${id}`, texto: `${nome} (da loja)` })),
        ]}
        value={escolhido}
        onChange={(evento) => aplicar(evento.target.value)}
      />
      {salvo && (
        <div>
          <Botao variante="discreto" onClick={() => void executar(() => excluirPerfil(salvo.id), 'Perfil excluído.')}>
            Excluir o perfil {salvo.nome}
          </Botao>
        </div>
      )}
      <div className="flex flex-wrap items-end gap-2">
        <Campo
          rotulo="Guardar as telas marcadas como perfil"
          placeholder="Nome do perfil"
          maxLength={60}
          value={nome}
          onChange={(evento) => setNome(evento.target.value)}
          onKeyDown={(evento) => evento.key === 'Enter' && evento.preventDefault()}
        />
        <Botao
          variante="secundario"
          carregando={salvando}
          disabled={!nome.trim() || telas.length === 0}
          onClick={() => void executar(() => salvarPerfil(nome.trim(), telas), 'Perfil salvo.')}
        >
          Salvar perfil
        </Botao>
      </div>
    </div>
  )
}
