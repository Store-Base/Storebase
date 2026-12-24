/**
 * Reduz a imagem escolhida e devolve em data URL. O PNG mantém a transparência; se ficar grande demais, como uma
 * foto, vira JPEG.
 */
export async function reduzirImagem(arquivo: File, lado = 600, maximo = 350_000): Promise<string> {
  const imagem = await createImageBitmap(arquivo)
  const escala = Math.min(1, lado / Math.max(imagem.width, imagem.height))
  const tela = document.createElement('canvas')
  tela.width = Math.max(1, Math.round(imagem.width * escala))
  tela.height = Math.max(1, Math.round(imagem.height * escala))
  const contexto = tela.getContext('2d')!
  contexto.drawImage(imagem, 0, 0, tela.width, tela.height)
  const png = tela.toDataURL('image/png')
  if (png.length <= maximo) return png
  // O JPEG não tem transparência: o fundo vazio sairia preto.
  contexto.globalCompositeOperation = 'destination-over'
  contexto.fillStyle = '#ffffff'
  contexto.fillRect(0, 0, tela.width, tela.height)
  return tela.toDataURL('image/jpeg', 0.85)
}
