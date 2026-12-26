import { FileText, Plus, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { buscarEmitente } from '../../services/emitente'
import { buscarFotoProduto } from '../../services/produtos'
import type { Produto } from '../../types'
import type { Ficha } from '../../types/preco'
import { horarioIncompleto, type LinhaHorario } from '../../utils/horario'
import { gerarFicha } from '../../utils/pdf/ficha'
import { AreaTexto, Botao, BotaoIcone, CaixaMarcar, Campo } from '../ui'

export interface Extras {
  ficha: Ficha
  horarios: LinhaHorario[]
  foraDeLinha: boolean
}

const DIAS = ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom']

/** Aba do cadastro: fora de linha, preço por horário e a ficha técnica. */
export function FichaEPrecos({
  produto,
  extras,
  aoMudar,
}: {
  /** Nulo no cadastro novo: o PDF sai depois de salvar. */
  produto: Produto | null
  extras: Extras
  aoMudar: (extras: Extras) => void
}) {
  const [comPreco, setComPreco] = useState(true)
  const { ficha, horarios, foraDeLinha } = extras

  const mudarHorario = (i: number, parte: Partial<LinhaHorario>) =>
    aoMudar({ ...extras, horarios: horarios.map((h, outro) => (outro === i ? { ...h, ...parte } : h)) })

  async function baixar() {
    try {
      const [foto, emitente] = await Promise.all([buscarFotoProduto(produto!.id), buscarEmitente()])
      gerarFicha(produto!, ficha, foto, emitente, comPreco).save(`ficha-${produto!.codigo}.pdf`)
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <CaixaMarcar
        rotulo="Produto fora de linha"
        dica="Continua vendendo o que sobrou, mas sai dos alertas de estoque, da previsão de falta e dos pedidos de compra."
        checked={foraDeLinha}
        onChange={(e) => aoMudar({ ...extras, foraDeLinha: e.target.checked })}
      />

      <h3 className="border-t border-borda pt-4 font-semibold">Preço por horário</h3>
      <p className="text-sm text-texto-suave">
        Vale o preço da hora em que o item entrou no carrinho. Havendo promoção junto, vale o menor. A etiqueta continua
        com o preço do dia.
      </p>
      {horarios.map((h, i) => (
        <fieldset key={i} className="flex flex-col gap-2 rounded-md border border-borda p-3">
          <legend className="px-1 text-sm font-medium">Horário {i + 1}</legend>
          <div className="flex flex-wrap gap-3">
            {DIAS.map((nome, dia) => {
              const numero = String(dia + 1)
              return (
                <CaixaMarcar
                  key={nome}
                  rotulo={nome}
                  checked={h.dias.includes(numero)}
                  onChange={(e) =>
                    mudarHorario(i, {
                      dias: e.target.checked
                        ? [...h.dias, numero].sort().join('')
                        : h.dias.replace(numero, ''),
                    })
                  }
                />
              )
            })}
          </div>
          <div className="flex flex-wrap items-end gap-3">
            <Campo rotulo="Das" type="time" value={h.inicio} onChange={(e) => mudarHorario(i, { inicio: e.target.value })} />
            <Campo rotulo="Até" type="time" value={h.fim} onChange={(e) => mudarHorario(i, { fim: e.target.value })} />
            <div className="w-32">
              <Campo
                rotulo="Preço (R$)"
                type="number"
                min={0}
                step={0.01}
                value={h.preco}
                onChange={(e) => mudarHorario(i, { preco: e.target.value })}
              />
            </div>
            <BotaoIcone
              icone={Trash2}
              dica="Tirar horário"
              alvo={`horário ${i + 1}`}
              onClick={() => aoMudar({ ...extras, horarios: horarios.filter((_, outro) => outro !== i) })}
            />
          </div>
          {horarioIncompleto(h) && <p className="text-sm text-texto-suave">{horarioIncompleto(h)}</p>}
        </fieldset>
      ))}
      <Botao
        variante="secundario"
        onClick={() =>
          aoMudar({ ...extras, horarios: [...horarios, { dias: '12345', inicio: '', fim: '', preco: '' }] })
        }
      >
        <Plus aria-hidden className="size-4" /> Adicionar horário
      </Botao>

      <h3 className="border-t border-borda pt-4 font-semibold">Ficha técnica</h3>
      <AreaTexto
        rotulo="Descrição"
        rows={3}
        maxLength={2000}
        value={ficha.descricao}
        onChange={(e) => aoMudar({ ...extras, ficha: { ...ficha, descricao: e.target.value } })}
      />
      <AreaTexto
        rotulo="Especificações"
        rows={4}
        maxLength={2000}
        placeholder={'Uma por linha. Ex.:\nPeso: 1,2 kg\nVoltagem: bivolt'}
        value={ficha.especificacoes}
        onChange={(e) => aoMudar({ ...extras, ficha: { ...ficha, especificacoes: e.target.value } })}
      />
      {produto && (
        <div className="flex flex-wrap items-center gap-4">
          <Botao variante="secundario" onClick={() => void baixar()}>
            <FileText aria-hidden className="size-4" /> Ficha em PDF
          </Botao>
          <CaixaMarcar rotulo="Mostrar o preço na ficha" checked={comPreco} onChange={(e) => setComPreco(e.target.checked)} />
        </div>
      )}
    </div>
  )
}
