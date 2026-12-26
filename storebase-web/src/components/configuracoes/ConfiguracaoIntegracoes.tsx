import { useState } from 'react'
import { toast } from 'sonner'
import { salvarIntegracoes } from '../../services/integracoes'
import type { ChavesIntegracoes } from '../../types/integracoes'
import { CaixaMarcar } from '../ui'

const OPCOES: [keyof ChavesIntegracoes, string, string][] = [
  ['cep', 'Preencher o endereço pelo CEP', 'Consulta a ViaCEP, pelo seu navegador.'],
  ['cnpj', 'Preencher o cadastro pelo CNPJ', 'Consulta a BrasilAPI. Só o número do CNPJ é enviado.'],
  ['mapas', 'Links para o Google Maps', 'Ver o endereço e traçar a rota.'],
  ['contatos', 'Salvar contatos no celular (vCard)', 'Sem CPF no arquivo.'],
  ['feriados', 'Feriados nacionais', 'Baixados da BrasilAPI e mostrados na Agenda.'],
  ['isbn', 'Buscar livro pelo ISBN', 'Consulta a BrasilAPI. Só o ISBN é enviado.'],
  ['ddd', 'Conferir o DDD do telefone', 'Consulta a BrasilAPI. Só os 2 números do DDD são enviados.'],
  ['mapaBrasil', 'Mapa do Brasil no mapa de clientes', 'O desenho é baixado do IBGE uma vez e guardado neste computador.'],
  ['expectativas', 'Expectativas da economia', 'Consulta o Banco Central. Nada seu é enviado.'],
  ['indices', 'Reajuste pelo IPCA, INPC ou IGP-M', 'Consulta o Banco Central. Nada seu é enviado.'],
]

/** Vale para o sistema todo. Desligado, o resto continua funcionando. */
export function ConfiguracaoIntegracoes({ inicial }: { inicial: ChavesIntegracoes }) {
  const [chaves, setChaves] = useState(inicial)

  async function mudar(nova: ChavesIntegracoes) {
    try {
      setChaves(await salvarIntegracoes(nova))
      toast.success('Integrações salvas.')
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <div className="flex flex-col gap-2">
      {OPCOES.map(([chave, rotulo, dica]) => (
        <CaixaMarcar
          key={chave}
          rotulo={rotulo}
          dica={dica}
          checked={chaves[chave]}
          onChange={(evento) => void mudar({ ...chaves, [chave]: evento.target.checked })}
        />
      ))}
    </div>
  )
}
