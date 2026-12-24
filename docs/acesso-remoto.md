# Acessar o StoreBase de fora, pelo seu computador

O sistema e o banco continuam no seu computador. Celular e outros computadores chegam até ele pelo
[Tailscale](https://tailscale.com), uma rede privada só com os aparelhos que você autorizar. Não se abre porta no
roteador e não existe link público. O plano Personal é gratuito para uso não comercial: confira em
<https://tailscale.com/pricing> se o seu caso se encaixa.

O computador precisa estar ligado, sem estar suspenso, e com o seu usuário do Windows já conectado.

## Uma vez só

1. Faça um backup: `powershell -ExecutionPolicy Bypass -File scripts\backup.ps1`.
2. Monte e ligue o sistema: `powershell -ExecutionPolicy Bypass -File scripts\instalar.ps1`.
   Confira em <http://localhost:8080>.
3. Instale o Tailscale no computador e no celular e entre com a mesma conta nos dois.
4. Na administração do Tailscale, em DNS, ligue o MagicDNS e o HTTPS Certificates. O nome do computador passa a
   aparecer no registro público de certificados: troque antes se ele tiver algo pessoal. O acesso continua só
   para os seus aparelhos.
5. No computador, publique o sistema dentro da rede: `tailscale serve --bg 8080`. O comando mostra o endereço
   `https://...ts.net`. **Não use `tailscale funnel`**, que abre para a internet inteira.
6. Ligue o sistema de novo, para ele aceitar esse endereço: rode outra vez o `instalar.ps1`.
7. No celular, com o Tailscale ligado, abra o endereço.

## Depois de cada atualização

Backup, `git pull` e `instalar.ps1`.

## Desligar

`scripts\instalar.ps1 -Remover` para o sistema e tira da inicialização. `tailscale serve reset` tira o endereço.
