# Meu IPTV — player de listas M3U para Fire TV Stick

App Android feito para TV (funciona no Fire TV Stick, Android TV e celular).

## O que ele faz
- Carrega uma lista **M3U / M3U8** por URL e guarda a última lista (abre rápido na próxima vez)
- Coluna de **grupos** (`group-title`) + lista de **canais** com logo (`tvg-logo`)
- **Busca** por nome do canal
- **Favoritos**: segure o botão OK do controle em um canal
- Player **ExoPlayer (Media3)**: toca HLS (.m3u8), MPEG-TS (.ts), MP4 e outros
- Respeita `#EXTVLCOPT:http-user-agent` e `http-referrer` da lista
- Streams HTTP (sem HTTPS) liberados

## Controle remoto no player
| Botão | Ação |
|---|---|
| ▲ / ▼ (ou CH+/CH−) | Canal anterior / próximo |
| OK | Mostra o nome do canal |
| ◀ ou Voltar | Volta para a lista |
| Play/Pause | Pausa |

---

## Como gerar o APK (sem instalar nada no computador)

1. Crie uma conta no **github.com** (grátis) e um repositório novo, **público**, chamado `MeuIPTV`.
2. Envie todos os arquivos desta pasta para o repositório (botão **Add file → Upload files**;
   dá para arrastar a pasta inteira, incluindo a pasta `.github`).
   > Se o upload pelo navegador ignorar a pasta `.github`, crie o arquivo manualmente em
   > **Add file → Create new file** com o nome `.github/workflows/build.yml` e cole o conteúdo.
3. Abra a aba **Actions**. O build "Gerar APK" roda sozinho (uns 3–5 minutos).
4. Quando terminar, o APK fica em **Releases**. O link direto é:
   `https://github.com/SEU_USUARIO/MeuIPTV/releases/latest/download/MeuIPTV.apk`

### Alternativa: Android Studio
Abra a pasta no Android Studio → **Build → Build APK(s)**.

---

## Como instalar no Fire TV Stick

1. No Fire Stick: **Configurações → Minha Fire TV → Sobre** → clique 7 vezes em
   *Fire TV Stick* para ativar as **Opções do desenvolvedor**.
2. Instale o app **Downloader** (da AFTVnews) pela loja da Amazon.
3. Em **Opções do desenvolvedor → Instalar apps desconhecidos**, ative para o **Downloader**.
4. Abra o Downloader, digite o link direto do APK (acima) e instale.
   Dica: encurte o link (ex.: bit.ly) para digitar menos no controle.
5. O **Meu IPTV** aparece em **Seus apps e canais**.

**Dica para digitar a URL da lista:** use o app **Amazon Fire TV** no celular como teclado.

---

## Botão "Atualizações"
O app procura versões novas nos **Releases** do seu repositório no GitHub
(o repositório precisa ser **público**).

- Ao abrir o app, ele checa sozinho; se houver versão nova, o botão vira **Atualizar ●**.
- Clicando no botão: mostra a versão nova, baixa o APK e abre o instalador.
- Na primeira atualização o Fire Stick pede para **permitir instalar apps desta fonte**
  para o Meu IPTV. Ative e volte ao app: a instalação continua sozinha.

**Como lançar uma atualização:** altere qualquer arquivo no GitHub e salve (commit).
O Actions gera um APK novo com número maior (v2, v3…) e publica o release. Pronto.

Detalhe técnico: todas as versões são assinadas com a mesma chave (`app/meuiptv.keystore`),
senão o Android recusaria instalar por cima. Como o repositório é público, essa chave também é;
para um app pessoal isso é aceitável. Se perder essa chave, será preciso desinstalar e instalar de novo.

## Listas
Use apenas listas que você tem direito de assistir: canais abertos e gratuitos
(por exemplo, as listas públicas do projeto *iptv-org* no GitHub) ou serviços que você assina
oficialmente. Exemplo para testar:
`https://iptv-org.github.io/iptv/countries/br.m3u`

## Ideias para evoluir
- Guia de programação (EPG / XMLTV)
- Várias listas salvas
- Login Xtream Codes (usuário/senha do provedor)
