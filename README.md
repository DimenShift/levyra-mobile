# Levyra mobile

Versao de celular do Levyra (Dimension), companheira das versoes de TV
(Android TV, LG webOS e Samsung Tizen).

- Tocar musica com fila, aleatorio, repetir, radio e player em segundo
  plano (notificacao + tela apagada)
- Busca de musicas, artistas e albuns; home com prateleiras
- Letras sincronizadas (karaoke) com toque pra pular pro trecho
- Biblioteca: favoritos, historico, downloads offline, fila e, com o
  Google conectado, curtidas/playlists/albuns/artistas do YouTube Music
- Conta Dimension (e-mail/senha) sincronizando perfis, favoritos,
  historico e o login do YouTube com as TVs (Supabase levyra_sync)
- Google so sincroniza a biblioteca do YouTube no perfil — nunca e o
  login da conta Dimension
- Modo festa: entra na sala da TV pelo codigo, pede musica, vota e
  controla (anterior/tocar/proxima)

Usa a mesma ponte das TVs (levyra-ponte). Pacote
com.dimension.levyra.mobile, Android 8+.

## 1.3.0

- 9 estilos de player (Aurora, verde streaming, vermelho music, vidro,
  vinil, canvas tela cheia, Portal Dimension, fita cassete, minimalista)
  e 8 estilos de mini player, selecionaveis com previa
- Home personalizada: saudacao, humores, atalhos rapidos, mix do dia,
  favoritos/mais tocadas/festa/downloads, playlists, artistas, top 10
- Biblioteca em grade de quadrados (ou lista), playlists locais,
  ordenar A-Z, mais tocadas, fila editavel (subir/descer/tirar)
- Dimen: pontos Dimension sincronizados na conta (doc dimen:<perfil>),
  karaoke com microfone e pontuacao, conquistas, check-in com sequencia,
  missoes semanais, niveis, medalhas, roleta diaria, transferencia
  entre perfis, loja de skins (molduras animadas, fundos vivos, nome
  brilhante, pets, sons de play raros), passe Dimension, caixa
  misteriosa semanal, sorteio semanal, emblema de fundador e troca
  de temas entre amigos por codigo
- Anuncios Dimension no fim da playlist (aleatorio, com pular e
  ligar/desligar), fonte editavel por manifesto JSON remoto
  (padrao dimenshift.pages.dev/levyra-ads.json, com lista embutida)
- Widgets: tocando agora, controles e atalhos
- Timer de sono, velocidade, equalizador com presets, pular silencio,
  gestos na capa (arrastar troca, toque duplo +-10s), compartilhar,
  baixar favoritos sozinho, busca com filtros
