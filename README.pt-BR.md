# Emberpick: launcher para Fire TV sem anúncios e com recomendações

[![Licença: GPL-3.0-or-later](https://img.shields.io/badge/licen%C3%A7a-GPL--3.0--or--later-blue.svg)](LICENSE)
[![Última versão](https://img.shields.io/github/v/release/vinimvarjao/emberpick)](https://github.com/vinimvarjao/emberpick/releases/latest)

**O Emberpick é uma tela inicial gratuita e de código aberto para Amazon Fire TV e Fire TV
Stick. Não tem fileiras de anúncios nem trailers que começam sozinhos, e assume o botão
Home. Também ajuda a escolher o que assistir: mostra em quais dos seus apps um título está
disponível e sugere novos a partir do que você avaliou.** Sem root, nada é desinstalado, tudo
pode ser desfeito. [English](README.md) · Português (Brasil)

<img src="screenshots/home.jpg" alt="Tela inicial do Emberpick numa Fire TV Stick: seus apps numa fileira, depois Recomendados e Para ver depois, sem anúncios." width="800">

<img src="screenshots/cinema.jpg" alt="O jeito Cinema: uma sugestão grande no alto, com ano, nota e o motivo, e as recomendações embaixo." width="400"> <img src="screenshots/my-screen.jpg" alt="A página Minha tela, com os jeitos Estante, Cinema, Janela e Calma." width="400">

## Resumo

| | |
|---|---|
| **O que é** | Um launcher (tela inicial) para Fire TV, com desinchador (debloat) e verificação de saúde da TV |
| **Custo / licença** | Gratuito, [GPL-3.0-or-later](LICENSE), sem conta, sem análise de uso |
| **Funciona em** | Fire TV Sticks e TVs Fire TV Edition (Android 5.1 / Fire OS 5 ou superior; veja [Testes em aparelhos](#testes-em-aparelhos)) |
| **Precisa de root?** | Não. A configuração usa o ADB, pela própria TV ou por um computador |
| **Recomendações** | Avalie títulos e receba sugestões com o motivo ("Porque você amou …"); o perfil *Juntos* combina o gosto de todos |
| **Onde assistir** | Mostra quais **dos seus apps instalados** têm o título, e onde mais ele está |
| **Idiomas** | Português (Brasil), English, Français, Deutsch, Español, 繁體中文 |
| **Instalação** | Instale `emberpick.apk` da [última versão](https://github.com/vinimvarjao/emberpick/releases/latest) |

## O que o Emberpick faz?

- **Troca a tela inicial da Amazon.** Suas entradas HDMI, seus apps e mais nada: sem banner
  patrocinado, sem fileiras promovidas, sem vídeo que começa sozinho.
- **Assume o botão Home**, que o Fire OS normalmente prende ao launcher da Amazon.
- **Recomenda o que assistir.** Avalie um título como *Amei*, *Gostei* ou *Não curto*; o
  Emberpick aprende o gosto de cada perfil e sugere títulos na tela inicial, cada um com o
  motivo. *O que ver agora?* sorteia uma das sugestões.
- **Diz onde assistir.** Busque um título e veja quais dos seus apps o têm, e abra direto
  nele. Também lista onde mais ele está (assinatura, grátis com anúncios, aluguel ou compra).
- **Desinfla com segurança.** Desliga dezenas de pacotes da Amazon já avaliados, cada um com
  uma descrição simples. Nada é desinstalado e qualquer pacote pode ser religado.
- **Fecha os apps ao sair** (opcional, desligado por padrão). Cerca de dois minutos depois que
  você volta para a tela inicial, fecha os apps de vídeo que você abriu, para liberar memória.
  Logins e dados são mantidos, e dá para escolher apps que ficam abertos.
- **Confere a saúde da TV:** velocidade das animações, rastreamento de anúncios, protetor de
  tela, quais pacotes de telemetria da Amazon estão rodando, memória e armazenamento livres.

## Como funcionam as recomendações?

O Descobrir (Discover) já vem no launcher; não precisa de outro app nem de conta.

1. **Escolha quem está assistindo.** Até seis perfis, cada um com nome e ícone; crie, edite ou
   apague pelo botão do perfil, no topo. Com dois ou mais existe também o *Juntos*, que
   combina os gostos e evita o que qualquer um marcou como *Não curto*.
2. **Avalie títulos** (*Amei*, *Gostei*, *Não curto* ou *Já assisti*) ou marque para *Ver depois*. Avaliações, listas e buscas ficam na TV.
3. **Receba sugestões.** O ranking de sugestões (*Para* + o perfil) pesa o que o perfil amou e gostou, ignora o que
   já foi avaliado, inclui alguns títulos *fora do seu caminho habitual* e muda com os dias.
4. **Explore** por tipo (filmes, séries, animação, documentários), gênero e ordem.
5. **Listas** *Para ver depois* e *Para rever* ficam na tela inicial. Uma chave desliga os
   pedidos que a tela inicial faz sozinha.
6. **Continuar assistindo** mostra, por perfil, o que está em andamento, e só aparece quando há algo
   (no layout Calmo não aparece, porque ele mostra só os apps).
   Segure OK (ou Menu) num título para mover para outro perfil, marcar como terminado ou tirar da
   linha. Quando algo termina, o Emberpick pergunta o que você achou, e a resposta melhora as
   sugestões. Por padrão só conhece o que foi aberto por ele; *Reconhecer o que toca nos apps*
   (Descobrir) inclui o que começa dentro de um app, se o app informar o nome ao Android.

<img src="screenshots/title.jpg" alt="Página de um título no Emberpick: sinopse, em qual dos seus apps assistir, trailer, botões de avaliação e o motivo da sugestão." width="400"> <img src="screenshots/explore.jpg" alt="Explorar no Emberpick: filtros e lista de títulos sugeridos, cada um com o motivo." width="400">

Os títulos vêm do Cinemeta (catálogo do Stremio) e as imagens do Metahub. O *onde assistir*
vem da API **não oficial** do JustWatch, que pode quebrar sem aviso; quando isso acontece, o
TMDB assume se você der uma chave. O TMDB é opcional: salve uma chave gratuita em
`/sdcard/Emberpick/tmdb-key.txt` para ter títulos e sinopses em português e uma reserva para
o *onde assistir*. O [SECURITY.md](SECURITY.md) lista o que cada serviço vê.

## O que mais tem?

- **Minha tela** (Personalizar → Minha tela): quatro jeitos, com prévia ao passar por eles:
  **Estante** (apps primeiro), **Cinema** (uma sugestão grande no alto), **Janela** (relógio
  grande e o fundo à mostra, apps embaixo) e **Calma** (poucos blocos enormes). Tamanho, cor
  de destaque, fundo e quais fileiras aparecem também ficam ali. Cada perfil guarda o seu.
- **Planos de fundo:** *Reflexo* (o padrão) tira as cores do título ou app em foco. Há também o
  escuro do Emberpick, sete cores, oito paisagens,
  [a sua foto](README.md#your-own-background-photo) ou a imagem do dia do Bing.
- **Apps ocultos:** uma instalação nova já começa com alguns apps de sistema e lojas da Amazon
  ocultos; o bloco *Apps ocultos* abre qualquer um sem precisar trazê-lo de volta.
- **Bluetooth rápido** (botão Bluetooth no topo): um aperto conecta ou desconecta um fone ou
  caixa de som já pareado.
- **Som, por cima de qualquer app** (Configurações → Som e Bluetooth). Uma linha de luz mostra
  o volume quando é o Fire TV que o controla, como na maioria das caixas Bluetooth. Um cartão
  avisa quando uma caixa ou fone cai, e o OK reconecta; nesses segundos o controle
  responde ao cartão, a não ser com a opção de MENU ligada. Opcionalmente, segure MENU em qualquer
  lugar para escolher a saída de som; vem desligado porque passa todas as teclas pelo
  Emberpick ([SECURITY.md](SECURITY.md)). Nada disso funciona no Fire OS 6.

  <img src="screenshots/bluetooth-notice.jpg" alt="Sobre a página de um filme, um aviso no alto à direita diz que o Echo Dot desconectou e oferece reconectar com OK." width="390"> <img src="screenshots/volume-light.jpg" alt="A luz de volume: uma linha de luz laranja na parte de baixo da tela, abrindo do centro." width="390">

- **Entradas HDMI e Composite como blocos**, tile de TV ao vivo, apps na ordem de uso,
  fixar, ocultar e renomear entradas.
- **Backup das configurações** em `/sdcard/Emberpick/settings-backup.json`, que volta depois
  de reinstalar.
- **Sem computador:** o túnel ADB no aparelho liga o botão Home e concede permissões pelo
  controle remoto.
- **Atualiza sozinho**, só quando você aperta Instalar e só se a assinatura for a mesma.
- **Modo simples** para uma TV configurada para outra pessoa.

<img src="screenshots/settings.jpg" alt="Painel de Configurações do Emberpick sobre a tela inicial." width="400"> <img src="screenshots/tv-health.jpg" alt="Saúde da TV no Emberpick mostrando o redirecionamento do botão Home ativo." width="400">

## Instalação e configuração

Baixe `emberpick.apk` da [última versão](https://github.com/vinimvarjao/emberpick/releases/latest)
e instale por `adb install emberpick.apk` ou pelo app Downloader. A configuração do botão
Home, o debloat, a remoção e a compilação estão detalhados, em inglês, no
[README principal](README.md#install).

## Testes em aparelhos

Os recursos daqui (Descobrir, recomendações, perfis e o próprio launcher) são usados todo dia
pelo mantenedor na própria Fire TV (`AFTSSS`, Fire OS 7.7.1.8), da configuração ao uso diário.
O ranking também tem um teste de repetição (`tools/TestForYou.java`).

O código do launcher, do botão Home, do Debloat e da configuração vem do projeto de que o
Emberpick deriva; a tabela de aparelhos, em [Device testing](README.md#device-testing), é o que
foi relatado lá, em aparelhos reais.

## Licença, dados e créditos

GPL-3.0-or-later; veja [LICENSE](LICENSE) e [NOTICE](NOTICE). Catálogo do Cinemeta
(Stremio), imagens do Metahub, onde assistir pelo JustWatch (API não oficial, sem vínculo).
Este produto usa a API do TMDB, mas não é endossado nem certificado pelo TMDB. Amazon, Fire TV
e Fire OS são marcas da Amazon.com, Inc.; o Emberpick é independente e não tem vínculo com a
Amazon.

## Também na família Ember

[**Embercine**](https://github.com/vinimvarjao/Embercine) é um app de mídia para Android TV e
Fire TV com o visual escuro e quente do Emberpick: um fork não oficial do
[NuvioTV](https://github.com/NuvioMedia/NuvioTV), GPL-3.0, sem conteúdo incluído. É um app
separado; o Emberpick não depende dele.

## Origem e créditos

O Emberpick nasceu de uma cópia do [Homestead](https://github.com/Sarg338/Homestead), de
Sarg338 e colaboradores, licenciado GPL-3.0-or-later, e mantém seu código de launcher, botão
Home, Debloat e TV Health. Obrigado a eles. O que foi acrescentado ou mudado aqui, e quando,
está no [NOTICE](NOTICE) e no histórico deste repositório, que inclui os commits originais.
