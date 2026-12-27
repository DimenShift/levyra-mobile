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
