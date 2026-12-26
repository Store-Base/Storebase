import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarAvisoEstoque, testarAvisoEstoque } from '../../services/avisoEstoque'
import type { SituacaoAvisoEstoque } from '../../types'
import { formatarData } from '../../utils/formatadores'
import { Botao, CaixaMarcar, Campo, Selecao } from '../ui'

const HORAS = Array.from({ length: 24 }, (_, hora) => ({
  valor: String(hora),
  texto: `${String(hora).padStart(2, '0')}:00`,
}))

/** @param aoSalvar consulta de novo, para mostrar o que ficou gravado */
export function ConfiguracaoAvisoEstoque({
  situacao: { aviso, servidorConfigurado },
  aoSalvar,
}: {
  situacao: SituacaoAvisoEstoque
  aoSalvar: () => void
}) {
  const [ligado, setLigado] = useState(aviso.ligado)
  const [destinatarios, setDestinatarios] = useState(aviso.destinatarios)
  const [hora, setHora] = useState(String(aviso.hora))
  const [ocupado, setOcupado] = useState<'salvar' | 'testar'>()
  const marcarSalvo = useNaoSalvo([ligado, destinatarios, hora])
  const mudou =
    ligado !== aviso.ligado ||
    destinatarios !== aviso.destinatarios ||
    hora !== String(aviso.hora)

  async function executar(acao: 'salvar' | 'testar', tarefa: () => Promise<void>, texto: string) {
    setOcupado(acao)
    try {
      await tarefa()
      if (acao === 'salvar') marcarSalvo()
      toast.success(texto)
      if (acao === 'salvar') aoSalvar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(undefined)
    }
  }

  function salvar(evento: FormEvent) {
    evento.preventDefault()
    void executar(
      'salvar',
      () => salvarAvisoEstoque({ ligado, destinatarios, hora: Number(hora) }),
      'Aviso de estoque salvo.',
    )
  }

  return (
    <form onSubmit={salvar} noValidate className="flex max-w-2xl flex-col gap-4">
      {!servidorConfigurado && (
        <p role="alert" className="text-sm font-medium text-aviso-texto">
          O servidor ainda não tem os dados do e-mail, e por isso nenhum aviso sai. O README explica
          como informar.
        </p>
      )}
      <CaixaMarcar
        rotulo="Avisar por e-mail quando houver estoque crítico"
        dica="Um e-mail por dia com os produtos que estão com menos da metade do estoque mínimo. Se não houver nenhum, nada é enviado."
        checked={ligado}
        onChange={(evento) => setLigado(evento.target.checked)}
      />
      <div className="grid gap-4 sm:grid-cols-[1fr_10rem]">
        <Campo
          rotulo="E-mail de quem recebe"
          value={destinatarios}
          maxLength={500}
          onChange={(evento) => setDestinatarios(evento.target.value)}
          dica="Até 5, separados por vírgula."
        />
        <Selecao
          rotulo="A partir das"
          opcoes={HORAS}
          value={hora}
          onChange={(evento) => setHora(evento.target.value)}
        />
      </div>
      <p className="text-sm text-texto-suave">
        O envio depende de o servidor do StoreBase estar ligado. Se ele ligar depois da hora
        escolhida, o aviso sai em seguida, no mesmo dia.{' '}
        {aviso.ultimoEnvio
          ? `Último aviso em ${formatarData(aviso.ultimoEnvio)}.`
          : 'Nenhum aviso foi enviado ainda.'}
      </p>
      {aviso.ultimoErro && (
        <p role="alert" className="text-sm font-medium text-erro-texto">
          A última tentativa falhou. {aviso.ultimoErro}
        </p>
      )}
      <div className="flex flex-wrap gap-2">
        <Botao
          type="submit"
          carregando={ocupado === 'salvar'}
          disabled={!mudou || ocupado !== undefined}
        >
          Salvar
        </Botao>
        <Botao
          variante="secundario"
          carregando={ocupado === 'testar'}
          disabled={!servidorConfigurado || mudou || !aviso.destinatarios || ocupado !== undefined}
          onClick={() => void executar('testar', testarAvisoEstoque, 'E-mail de teste enviado.')}
        >
          Enviar teste
        </Botao>
      </div>
    </form>
  )
}
