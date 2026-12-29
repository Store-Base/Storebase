import test from 'node:test'
import assert from 'node:assert/strict'
import { analisarCsvAnp } from '../src/utils/anp.ts'

const cab = 'Estado - Sigla;Município;Revenda;CNPJ da Revenda;Produto;Data da Coleta;Valor de Venda;Unidade de Medida;Nome da Rua;Numero Rua;Bairro;Cep;Bandeira'
const filtro = { uf:'PR', cidade:'CORNELIO PROCOPIO', produto:'DIESEL S10', inicio:'2026-12-01', fim:'2026-12-29' }
const linha = (nome, cnpj, data, valor, unidade='R$ / litro', cidade='CORNÉLIO PROCÓPIO', produto='DIESEL S10', uf='PR') =>
  [uf,cidade,nome,cnpj,produto,data,valor,unidade,'Rua Teste','5','Centro','00000-000','Bandeira'].join(';')

test('filtra município, produto, unidade e data; usa última coleta por CNPJ', async () => {
  const csv = [cab, linha('"Posto; ""A"""','11.111.111/0001-11','01/12/2026','6,20'), linha('Posto A','11111111000111','10/12/2026','6,10'),
    linha('Posto B','22222222000122','11/12/2026','6,30'), linha('Antigo','11111111000111','03/12/2026','5,99'),
    linha('Outra cidade','33333333000133','11/12/2026','5,10','R$ / litro','LONDRINA'),
    linha('Outro combustível','33333333000133','11/12/2026','5,10','R$ / litro','CORNÉLIO PROCÓPIO','GASOLINA'),
    linha('Fora do período','44444444000144','30/11/2026','5,10'),
    linha('Unidade errada','55555555000155','12/12/2026','6,00','R$ / m³'),
    linha('Data impossível','66666666000166','31/02/2026','6,00')].join('\r\n')
  const r = await analisarCsvAnp(new Blob([csv]), filtro)
  assert.equal(r.postos.length,2)
  assert.equal(r.postos[0].nome, 'Posto A')
  assert.equal(r.postos[0].preco, 6.1)
  assert.equal(r.coletas,4)
  assert.equal(r.ignoradas,2)
  assert.equal(r.minimo,6.1)
  assert.equal(r.maximo,6.3)
  assert.ok(Math.abs(r.media-6.2)<1e-9)
  assert.equal(r.primeira,'2026-12-01')
  assert.equal(r.ultima,'2026-12-11')
})

test('aceita Windows-1252 e aspas com quebra de linha', async () => {
  const csv=[cab,linha('"Posto\nÉrico"','11111111000111','01/12/2026','6,20')].join('\n')
  const bytes=Uint8Array.from([...csv].map(c=>c.charCodeAt(0)))
  const r=await analisarCsvAnp(new Blob([bytes]),filtro)
  assert.equal(r.postos[0].nome,'Posto\nÉrico')
})

test('rejeita cabeçalho inválido e aspas não fechadas; período sem amostra não inventa preço', async ()=>{
  await assert.rejects(analisarCsvAnp(new Blob(['estado;preco\nPR;1']),filtro),/Cabeçalho/)
  await assert.rejects(analisarCsvAnp(new Blob([cab+'\n"abc']),filtro),/aspas/)
  const r=await analisarCsvAnp(new Blob([cab+'\n']),filtro)
  assert.equal(r.media,null)
  assert.equal(r.postos.length,0)
})

test('GNV é comparado em m³ e respeita cancelamento', async ()=>{
  const csv=[cab,linha('Posto','11111111000111','01/12/2026','4,10','R$ / m³','CORNÉLIO PROCÓPIO','GNV')].join('\n')
  const r=await analisarCsvAnp(new Blob([csv]),{...filtro,produto:'GNV'})
  assert.equal(r.unidade,'m³')
  assert.equal(r.media,4.1)
  const ctrl=new AbortController();ctrl.abort()
  await assert.rejects(analisarCsvAnp(new Blob([csv]),filtro,ctrl.signal),{name:'AbortError'})
})
