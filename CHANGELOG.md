# Registo de alterações

## 5.108.0 — 2027-01-01 · Segurança e estabilidade

- **Notas bloqueadas.** Apareciam nos Estudos, nas pesquisas e nos pedidos à IA sem serem desbloqueadas. Todos os caminhos
  passam agora pelo mesmo controlo.
- **Cópia completa.** Levava as notas mas não o bloqueio, a cor, as pastas vazias, os lembretes e a lixeira; ao restaurar, uma
  nota bloqueada ficava aberta. Agora leva tudo. Com palavra-passe a cópia fica cifrada (Argon2id e AES-256-GCM); sem
  palavra-passe, as notas bloqueadas ficam de fora e o Seeky diz quantas. As cópias antigas continuam a abrir.
- **Actualizações do Windows assinadas.** O aviso de versão nova é assinado com a chave do Seeky e conferido antes de qualquer
  descarga. Se uma versão nova não abrir, o Seeky volta à anterior. A passagem para a 5.108 ainda é feita pela versão antiga.
- **Ligar o telemóvel ao computador.** Um código errado revelava uma parte do código certo e podia tentar-se cinco vezes.
  Agora cada código serve para uma tentativa e vale 5 minutos. O computador limita as ligações de desconhecidos.
- **Organizar páginas.** Cada PDF novo é aberto e conferido antes de ser entregue; dividir guarda todas as partes ou nenhuma; o
  original é reconhecido mesmo por outro nome; acções perigosas (programas, scripts, envio de formulários) não passam para o
  PDF novo; formulários que não se conseguem fixar são avisados. Uma página em branco tinha às vezes o tamanho errado.
  Windows: o que ficou por guardar volta depois de fechar.
- **Apagar páginas não é tornar secreto.** O Seeky tira do PDF novo o que pertence só às páginas apagadas, mas um PDF pode
  guardar restos de outras formas. Para dados confidenciais, confirme o ficheiro antes de o enviar.
- **Bloqueio do Seeky (Android).** No Android 9 a aplicação fechava-se ao pedir o PIN. A impressão digital e o rosto passam a
  ser pedidos directamente.
- **Arquivos ZIP, 7z e TAR.** Param antes de encher o telemóvel e recusam os que crescem de forma anormal.
- **Componentes.** SQLite, PDFBox e Commons Lang actualizados por causa de falhas conhecidas; inventário em
  `docs/sbom.cdx.json`.

## 5.107.0 — 2026-12-31

- **Organizar as páginas de um PDF (Android e Windows).** Miniaturas de todas as páginas: arrastar para mudar a ordem, mover
  para uma posição, rodar, duplicar, apagar, pôr pela ordem contrária, com anular e refazer. Escolhem-se à mão, por
  intervalo (1-3, 7), ímpares ou pares.
- **Substituir e inserir páginas.** Por páginas de outro PDF (escolhidas nas miniaturas), por fotografias ou por uma página
  em branco. No Windows também se podem largar ficheiros na janela.
- **Extrair, dividir e numerar.** As páginas escolhidas para um PDF novo, o documento em vários ficheiros, e números de
  página ao guardar.
- **O original nunca é alterado.** Guarda-se sempre um PDF novo, montado só com as páginas que ficam. Apagar
  páginas não serve para esconder dados confidenciais (ver 5.108.0). O índice e as ligações acompanham as páginas; os formulários ficam preenchidos como
  estão, sem campos para escrever.
- **Digitalizador (Android).** «Fotografar de novo» substitui uma página já digitalizada, no mesmo lugar.
- **Onde está.** Android: Ferramentas de PDF, menu do ficheiro e menu do leitor. Windows: Ficheiros, menu do livro e barra do
  leitor de PDF. Só PDF: um documento do Word tem de ser guardado primeiro como PDF.

## 5.106.0 — 2026-12-30

- **Marcações sincronizadas (Android e Windows).** Destaques, sublinhados, riscados e notas dos livros (PDF, EPUB, Word e
  texto) e os versículos coloridos da Bíblia passam entre o telemóvel e o computador na mesma rede Wi-Fi, com mudanças e
  marcas apagadas. A marca vai pelas palavras, por isso encontra o lugar mesmo com linhas partidas de outra forma. O livro
  tem de existir nos dois lados; se ainda não existir, a marca espera por ele.
- **Bíblia no Windows.** Os versículos podem ser coloridos, com as cores do telemóvel.
- **Marcas no Windows.** Sublinhado, ondulado e riscado aparecem como tal, e há mais uma cor (laranja).
- **Músicas mais ouvidas.** Cada sincronização voltava a contar as mesmas audições; já não.
- **Sincronizar pela Internet: preparado, ainda desligado.** Notas, marcações, estudos e leitura entre um telemóvel e um
  computador já ligados, em redes diferentes e sem estarem abertos ao mesmo tempo. Sem conta; tudo cifrado nos aparelhos
  (AES-256-GCM, chaves tiradas do emparelhamento). As notas bloqueadas não saem do telemóvel. A opção só aparece quando
  `entrega/online.json` indicar um servidor activo; o servidor está em `backend/online.sql`.

## 5.105.0 — 2026-12-30

- **Pontas em fumo, em toda a aplicação (Android).** Ao rolar, o que passa para cima ou para baixo desfaz-se devagar no
  fundo em vez de ser cortado por uma linha recta: ecrãs principais, painéis, janelas, listas, notas, Bíblia, leitor e Flash.
- **Vidro líquido em toda a aplicação (Android).** Botões, cartões, campos, etiquetas e janelas que ainda eram lisos têm o
  mesmo vidro da barra de navegação, e os ecrãs principais, Música, Estudar com Seeky, Marcações, Ferramentas e o bloqueio
  têm as luzes ténues por trás. As páginas de leitura, as cores para escolher e as barras de progresso ficam lisas.
- **Notas deste livro.** «Abrir no Bloco de notas» já não aparece cortado; os dois botões têm sempre a mesma altura.
- **Índice dos PDF sem avisos.** O índice é lido por trás; se demorar, abre-se logo «Ir para página».
- **Flash.** O campo de pesquisa diz apenas «Seeky».

## 5.104.0 — 2026-12-30

- **Flash: a escritura pela frase, logo (Android).** Escrever um bocado de um versículo no botão Flash mostra a passagem de
  imediato, como no computador, com até três passagens. Antes a Bíblia inteira só começava a ser preparada à primeira frase,
  sem nada no ecrã; agora a base de dados responde logo, a preparação começa ao abrir o Flash e é cerca de 4 vezes mais leve
  (resultados iguais). Diz também quando ainda não há nenhuma Bíblia no telemóvel. «Consultar passagem» ganha o mesmo.
- **Capa como no telemóvel (Windows).** Sem quadrado: a imagem desfaz-se no fundo e as cores dela continuam até aos lados.
- **Letra e fila com o espaço todo (Windows).** A capa já não aparece ao lado da letra nem da fila.

## 5.103.1 — 2026-12-30 (Windows; Android só o número)

- **Flash com cantos redondos (Windows).** O painel que o botão Flash abre tem agora os quatro cantos arredondados. É o
  próprio Windows que recorta a janela, por isso continua opaca e tão rápida como antes.
- **Leitor de música sem fundo escuro (Windows).** O leitor tem a mesma cor do resto da janela, em todos os temas, com os
  separadores e os comandos em vidro. Os botões ligados (aleatório, repetir…) ficam marcados.
- **Capas (Windows).** Cantos redondos e imagem nítida até à borda; as barras lisas das capas tiradas de vídeos são cortadas.
- **Letra (Windows).** Os versos por cantar lêem-se melhor.

## 5.103.0 — 2026-12-30 (Windows; Android sem alterações visíveis)

- **Música em duas partes (Windows).** À esquerda a biblioteca (Início, Faixas, Álbuns, Artistas, Pastas, Géneros, Anos e
  Favoritas); à direita o leitor, sempre à vista. A divisão arrasta-se. Numa janela estreita aparece uma parte de cada vez.
- **Capas.** Da própria música (ID3 ou M4A) ou da imagem na pasta (cover.jpg, folder.jpg…): nas faixas, nos álbuns, nos
  artistas, na fila e em grande no leitor, sobre uma cópia desfocada dela. Sem capa, um disco que roda enquanto toca.
- **Letra em grande.** O verso cantado acende palavra a palavra e fica ao centro; um clique num verso salta para lá; A− e
  A+ mudam o tamanho. Procura-se no Seeky, no ficheiro .lrc ao lado, dentro da música e na internet; pode escolher-se outra
  versão, colar, editar ou procurar no Google.
- **Transcrever com IA (Windows).** Como no telemóvel, com a chave Gemini da pessoa e depois de ela autorizar: o som vai em
  partes de 2 minutos, os versos aparecem aos poucos, já com os tempos, e continua-se de onde parou.
- **Equalizador (Windows).** Curva de dez bandas que se arrasta, predefinições, graves, agudos, balanço e protecção contra
  distorção. Também velocidade, temporizador, fila que se ordena a arrastar e teclas (espaço, setas, Ctrl+setas).
- Letras, curva do equalizador e transcrição passam a ser o mesmo código no Android e no Windows.

## 5.102.0 — 2026-12-30 (Android e Windows)

- **Citações da Bíblia nas notas.** Só o livro, o capítulo, os versículos e a versão ficam em negrito e itálico; o texto do
  versículo fica direito. Vale a escrever, no PDF e no Word, e também para as notas já guardadas, que não são alteradas.
  Uma citação que não é da Bíblia continua em itálico.
- **Correcção (Android).** Uma passagem com o nome da versão em duas linhas ficava com espaço a mais entre elas.

## 5.101.0 — 2026-12-29 (Android; Windows com a correcção das notas)

- **Leitor de música.** A capa deixa de estar num quadrado: aparece inteira, a toda a largura, e as bordas desfazem-se no
  fundo, que é a própria capa desfocada. O véu escuro mede-se por cada capa para o texto se ler sempre. Um áudio sem capa
  mostra um disco. Deslizar a capa muda de faixa; a barra de posição mostra o caminho por andar; um nome comprido
  desaparece aos poucos nas pontas; e o artista já não aparece duas vezes.
- **Letra.** Versos claros e mais legíveis, repartidos a meio quando ocupam duas linhas; opções ao lado do nome da música,
  avisos dentro da zona da letra (tapavam os botões) e ecrã aceso enquanto a música toca.
- **Equalizador.** A linha passa pelos pontos que se arrastam (antes ficava deslocada pela pré-amplificação); mexer em
  qualquer comando liga-o; cada predefinição mostra a sua forma; duas novas (Marrabenta e Amapiano); as suas apagam-se com
  um toque longo. Botões rotativos com o valor livre do ponteiro.
- **Som do equalizador.** A curva vai para o Android em 20 faixas em vez de 10 degraus, com janelas maiores para os graves;
  ao reforçar, o nível desce um pouco («Volume equilibrado») e o limitador larga mais devagar, para a batida não ficar
  esmagada; ouve-se a mudança enquanto se arrasta; e a sessão de áudio é a mesma em todas as faixas.
- **Barras ao ritmo da música (opcional).** Precisam da autorização do microfone, que o Android exige; nada é gravado.
- **Biblioteca de música.** Número de faixas e duração em duas linhas, períodos com o nome inteiro, e capa e progresso na
  barra do que está a tocar.
- **Flash.** A pesquisa de versículos aceita uma só palavra ou um bocado do versículo, marca o que encontrou e tem
  «Passagens parecidas»; o botão Passagem leva o que já estava escrito.
- **Notas (Android e Windows).** Uma tabela na lista de notas, nos lembretes e no texto exportado lê-se pelas células, sem
  barras nem traços.

## 5.100.0 — 2026-12-29 (Android e Windows)

- **Encontrar versículos por qualquer trecho.** Serve uma palavra ou o começo dela, uma expressão de palavras pequenas
  («eu sou»), um bocado do versículo ou um texto comprido que apanha vários versículos (dá, por exemplo, João 3:14-16).
  Tolera falta de acentos, erros de escrita e palavras de outra tradução, e dá prioridade a quem tem as palavras pela
  mesma ordem. No Windows e no Flash o motor é o mesmo.
- **Menu Inserir/Consultar passagem (Android).** Etiqueta da nota, campo e textos alinhados; o trecho comprido vê-se em
  várias linhas; as palavras encontradas ficam marcadas; «Mostrar mais» e «Voltar aos resultados».
- **Correcção (Android).** As etiquetas pequenas com fundo próprio perdiam as margens dentro dos diálogos.

## 5.99.0 — 2026-12-29 (Android; Windows com a mesma versão)

- **Bloco de notas em vidro líquido.** Fundo com duas luzes ténues da cor do tema, pesquisa e modelos numa doca de vidro
  solta, painel Formatar, etiquetas e botões em vidro.
- **Notas mais bem organizadas.** Pastas e filtros numa faixa por cima das notas, com quantas há em cada um; a primeira
  fotografia ao lado do texto; barra do que falta nas tarefas; e o menu da nota dividido em Esta nota, Organizar, e
  Exportar e partilhar.
- **Índice da nota (novo).** Com dois ou mais títulos aparece «Índice» por cima da nota; um toque leva ao título.
- **Estudo bíblico em vidro líquido.** Cartões, cápsulas, temas e a secção Mais juntos em vidro sobre a cor do tema.
- **Fotografias.** Ficam inteiras entre barras de vidro, com cantos redondos e sobre a própria cor desfocada; deslizar passa
  para as outras da mesma pasta; um toque esconde as barras; a informação mostra data, câmara e exposição.
- **Documentos.** Folha de cantos redondos com sombra macia sobre a mesa e barras de vidro soltas, em PDF, livros e texto.

## 5.98.0 — 2026-12-29 (Android; Windows com a mesma versão)

- **Digitalizador em vidro líquido.** Barras, botões, efeitos e painel de exportar em vidro, com a cor do tema.
- **As imagens não passam da borda.** Cantos arredondados na própria imagem; o número e o efeito de cada página passam para
  baixo dela em vez de saírem da moldura; o espaço que sobra enche-se com a página desfocada.
- **Recorte automático 1 % mais justo**, para não ficar uma lasca do fundo na borda da folha.
- **Exportar** com escolhas em cápsula de vidro e Guardar e partilhar em destaque; a fila de efeitos mostra o escolhido.

## 5.97.0 — 2026-12-29 (Android e Windows)

- **Vários comentários e dicionários MyBible de uma vez.** Podem ser escolhidos juntos e até misturados com Bíblias; cada
  ficheiro vai para o seu lugar pelo nome ou, no ecrã dos comentários e dicionários, pelo conteúdo. Um ficheiro com erro
  não pára os outros, e importar outra vez o mesmo módulo substitui a cópia anterior.
- **Dicionários bíblicos (novo).** Procura sem internet em todos os dicionários importados, sem ligar a acentos nem ao
  plural, e pelos números de Strong (G26, H430).
- **Estudar um versículo.** Junta o que todos os comentários dizem dele e as palavras que estão nos dicionários.
- **Correcção (Android).** Ao importar vários ficheiros de uma vez, só o primeiro começava; os outros ficavam em pausa nas
  Tarefas até serem retomados à mão.

## 5.96.0 — 2026-12-29 (Android e Windows)

- **Bíblias livres em português num toque.** Bíblia Livre, Biblica® Open Nova Bíblia Viva 2007, Bíblia Portuguesa Mundial e
  Bíblia Livre Para Todos (NT), do eBible.org, com a licença à vista. No Android aparecem uma vez numa instalação nova
  sem Bíblias; no Windows, no ecrã da Bíblia enquanto não houver nenhuma. O Windows passa a descarregar Bíblias.
- **Importar várias Bíblias de uma vez (Android e Windows).** O nome vem do ficheiro; comentários, dicionários e índices
  do MyBible ficam de fora e, no Windows, um ficheiro com erro não pára os outros.
- **Módulos MyBible da Septuaginta.** Canção dos Três Jovens, Suzana, Bel e o Dragão e Oração de Manassés, que o Seeky
  não tem, ficam de fora e o resto da Bíblia é importado em vez de falhar.
- **Versões autorizadas.** `entrega/biblias.json` junta à lista as traduções que uma editora autorizar por escrito,
  descarregadas de `entrega/biblias/` e verificadas por SHA-256. Está vazia.

## Serviço Seeky IA — 2026-12-27 (servidor, sem nova versão das aplicações)

- **Painel com 9 espaços para chaves do Gemini** em `/painel`, com palavra-passe. Cada chave é testada antes de ser guardada.
- Os pedidos são repartidos pelas chaves; uma chave sem quota descansa e a seguinte responde.
- Publicação por botão no Cloudflare. As contagens passam do KV (1000 gravações por dia no plano gratuito, três por
  pedido) para um Durable Object, com uma gravação por pedido.

## 5.95.0 — 2026-12-26 (Android e Windows)

- **Android: Recentes do Flash sem ficheiros ocultos.** Ficam de fora os que estão em pastas começadas por ponto (como
  `.Shared` e `.Statuses`), também dentro de cada categoria. A pesquisa pelo nome continua a encontrá-los.
- **Windows:** mesma versão; o índice do Flash já deixava de fora as pastas ocultas.

## 5.94.0 — 2026-12-26 (Android e Windows)

- **Android: Seeky Flash sem rectângulos.** Resultados em linhas soltas sobre o vidro, com o efeito do toque; «Passagem»
  sem fundo de cor. Sai a elevação do painel: num fundo translúcido, a sombra aparecia como um segundo rectângulo.
- **Windows: Flash.** Ícones e ⋮ dos resultados sem caixa e janela sem a moldura da cor do tema.

## 5.93.0 — 2026-12-26 (Android e Windows)

- **Android: tocar numa música volta a reproduzi-la.** Regressão da 5.92: o ⋮ passou a ser focável e uma linha com um
  filho focável não recebe o toque da lista. O mesmo defeito existia nas linhas de «As minhas marcações».
- **Android: sem rectângulos.** Menus (Mais e todos os painéis), Ferramentas, Estudos, Livros, Explorar, Pesquisa e
  escolhas em diálogos ficam em linhas soltas, sem caixa nem contorno. Os cartões que restam são vidro sem moldura
  (ThemeStyle.soft) e os botões cápsulas (ThemeStyle.pill).
- **Android: listas de ficheiros.** Visto redondo no fim da linha (RoundCheck), para pastas e ficheiros alinharem; o
  texto de «Filtrar nesta pasta» deixa de encostar à lupa.
- **Windows.** Cartões, botões e listas sem contorno; o contorno só aparece com o foco do teclado.

## 5.92.0 — 2026-12-26 (Android e Windows)

- **Android: leitor de música e vídeo sem molduras.** Capa · Letra · Fila só com os nomes e um traço no escolhido;
  comandos e opções directamente no fundo; reproduzir na cor do tema. Sai «Reprodução em segundo plano»: a linha só
  aparece ao preparar ou quando há um erro. A biblioteca de música e o mini-leitor seguem o mesmo desenho.
- **Android: ⋮ das músicas.** Nas listas longas a barra de deslocação rápida ficava com todos os toques à direita, e o
  redesenho da lista a cada segundo cancelava os restantes. Agora tocar abre o menu e arrastar desloca (TrackList).
- **Voltar à que está a tocar (Android e Windows).** Botão na biblioteca, que só aparece quando a faixa não está à
  vista, e na Fila; no Windows, na barra do leitor. Funciona a partir de outro separador, grupo ou pesquisa.
- **Android: pesquisa.** Sem cápsula: a lupa e um fio fino (SearchLine) em Início, Pesquisa, Explorar, Flash, Notas,
  Marcações, Temas bíblicos, Música e pastas de aplicações.
- **Windows.** O mesmo na barra do leitor e nos campos de pesquisa (DeskSearch).

## 5.91.0 — 2026-12-26 (Android e Windows)

- **Android: Livros refeito.** Estante de vidro na cor do tema (as madeiras continuam em Ordenar e filtrar), com título,
  progresso e ⋮ por baixo de cada livro; cartão «Continuar a ler» no topo em vez do botão sobre as capas; troca directa
  entre Estante, Grelha e Lista; grelha e lista em cartões de vidro, com a capa livre de botões e percentagens.
- **Android: leitor com uma só barra.** Índice, Pesquisar, Ouvir, Texto, Notas e Mais numa cápsula de vidro; as outras
  ferramentas abrem em Mais. Barra do título na cor do fundo, com a página por baixo do nome; saem os dois botões
  redondos que tapavam a página e as passagens bíblicas.
- **Android: notificação de música, vídeo e leitura em voz alta.** Capa, fotograma do vídeo ou arte do tema; nomes da
  câmara e do WhatsApp escritos de forma legível; ícones próprios; no Android 13+ recuar/avançar quando não há fila.
- **Android: listas de ficheiros.** O caminho só aparece em Detalhes; a Lista mostra o nome e o tamanho; as caixas por
  marcar ficam discretas.
- **Android: notas.** Cartões, grelha e lista em vidro, tingido pela cor escolhida para a nota.
- **Android: letra que acompanha a música.** Sem cartão: o verso cantado acende da esquerda para a direita e o seguinte
  entra quando ele termina. As letras sem tempos seguem um ritmo calculado pela duração da faixa (LyricFlow), que se
  acerta tocando no verso que se está a ouvir. Origem, transcrição, pesquisa, colar e tamanho passam para o botão ⋮.
- **Android: leitor de música e vídeo.** Os comandos do vídeo medem o espaço real da janela e encolhem em vez de serem
  cortados; botão de reproduzir mais pequeno; sombras da capa e das lentes de vidro sem cantos quadrados.
- **Windows: letra.** Versos sem caixas, com o mesmo ritmo e o mesmo acerto por toque; opções num só botão.
- **Windows: estante.** Prateleiras finas na cor do tema, com o título e o progresso por baixo de cada livro.

## 5.90.0 — 2026-12-26 (Android e Windows)

- **Android: nada por baixo da hora, da rede ou dos botões.** `SystemBars` reserva num só sítio o espaço das barras do
  sistema, do recorte da câmara e do teclado (Android 15+ desenha por baixo delas) em todos os ecrãs, e escolhe símbolos
  claros ou escuros conforme a cor.
- **Android: telemóvel deitado.** Vídeo com barras curtas e os botões do meio inteiros; música com a capa à esquerda e
  os comandos à direita, mantendo a página aberta; cabeçalho do Início mais baixo.
- **Android: notas.** Tabelas desenhadas como tabelas também a escrever, com editor de células (`TableSheet`) para juntar
  ou tirar linhas e colunas; apagar junto dela não a desfaz; ícones mais suaves e finos, barras e painel de formatação
  mais baixos, sem sombras cortadas; «Sem pasta» deixa de se repetir em cada nota.
- **Android: cabeçalho novo.** Sem o rectângulo de cor nem a descrição: o logótipo assenta directamente no fundo, na cor
  do texto do tema, e as acções juntam-se numa cápsula de vidro à direita, igual em Início, Explorar, Livros e Estudos.
- **Android: Início.** Só o espaço utilizado e livre, sem cartão de cor nem o aviso da detecção; barra e assinatura mais
  em baixo; nomes das categorias sempre numa linha.
- **Android: temas, sombras e fluidez.** Temas três por linha; diálogos, separadores e botão Flash sem sombra quadrada;
  revisão de espaçamentos limitada (80 ms), brilhos do vidro guardados e desfoque desligado em telemóveis modestos.
- **Android e Windows: tarefas.** Uma caixa ainda sem texto já não aparece nem conta como tarefa.

## 5.89.0 — 2026-12-26 (Android e Windows)

- **Android: Seeky Flash refeito em vidro e mais pequeno.** Pesquisa em cima com definições e fechar ao lado;
  categorias e modos (Flash, Completa, Pastas) em barras de vidro com a lente (GlassStrip); linhas finas com o nome,
  o tamanho e a pasta; Passagem sempre à vista. Abrir Seeky fica em baixo; desligar o flutuante, tamanhos e
  transparência ficam nas definições do painel.
- **Android: opções num resultado do Flash.** Manter premido ou tocar em ⋮: Abrir, Enviar, Mostrar na pasta, Abrir com…,
  Copiar caminho e Mais opções, numa folha dentro do próprio painel (FlashFiles). «Mostrar na pasta» abre a pasta,
  desce até ao ficheiro e contorna-o.
- **Android: vidro mais fino.** Painéis e diálogos são folhas de vidro (fundo desfocado no Android 12+, quase opacas
  sem desfoque), rebordo com reflexo na diagonal, barras e menus mais baixos.
- **Windows: Flash mais compacto**, com a lente nas categorias e nos modos e um botão ⋮ em cada resultado (abrir, enviar
  para o telemóvel, mostrar na pasta, abrir no Windows, copiar o caminho).
- Testes: Flash589Test; FlashDesignTest passa a verificar as barras de vidro.

## 5.88.0 — 2026-12-25 (Android e Windows)

- **Exibição por lugar.** O modo (lista, detalhes, conteúdos, grelha, blocos, ícones) e o tamanho aplicam-se só onde
  são escolhidos: Início, cada categoria da Pesquisa, Favoritos e cada pasta (ViewPlaces). Um lugar sem escolha usa
  a geral de antes; «Usar em todos os lugares» volta a pôr tudo igual.
- **Painel Exibir em vidro.** Os seis modos numa grelha com ícone e nome e uma lente que desliza nas duas direcções
  (GlassGrid), tamanhos numa barra de vidro; aplica-se logo, com a mudança à vista por trás, e só a lista é trocada
  (mantém ficheiros e posição). O tamanho do botão Flash fica em Preferências › Ícones e botão Flash.
- **Pesquisa com mais espaço.** Cabeçalho mais baixo, categorias numa barra de vidro, e âmbito, organizar, filtros
  avançados e guardar num só botão (com um ponto quando há algo activo). Saiu «Procurar também fora do catálogo».
  Os resultados seguintes carregam sozinhos perto do fim da lista; cartões da grelha mais compactos.
- **Explorar.** A fila «Nova pasta · Exibir · Actualizar» saiu: Nova pasta está ao lado do caminho, Exibir e
  Actualizar no cabeçalho.
- **Painéis e diálogos** sobem de baixo com travagem suave; texto da pesquisa do Início alinhado com o ícone.
- **Windows: menu lateral e vidro juntos.** A lente de vidro vive agora no menu que alarga: segue a entrada escolhida ao
  alargar, recolher, deslizar e abrir grupos, e há uma também para as entradas do fundo.
- **Windows: correcção da 5.87.** A lente não chegava a aparecer nos separadores da Música e dos Vídeos; agora aparece
  logo e desliza do separador anterior. `--nav-test` passa a verificar a lente (29 verificações).
- Testes: View588Test; Layout5151 e ReferenceDesign5150 passam a verificar a exibição por lugar.

## 5.87.0 — 2026-12-25 (Android e Windows)

- **Android: vidro líquido em todo o app.** A barra de vidro passou a ser reutilizável (GlassNav.tabs) e está agora
  em Notas/Tarefas, nos separadores da Música e dos Vídeos (Início, Faixas, Álbuns…), nos separadores dos Estudos e
  em Capa/Letra/Fila do leitor; cada barra lembra-se de onde estava a lente para a fazer deslizar. Os botões
  redondos do Bloco de notas e da biblioteca são bolhas de vidro (GlassDrawable).
- **Android: leitor de música** com os controlos numa cápsula de vidro, o tocar/pausa numa lente de vidro (ícone
  escuro, como no iOS) e as acções (equalizador, velocidade, temporizador, partilhar) noutra cápsula.
- **Android: leitor de vídeo** com recuar/avançar/faixas em bolhas de vidro fumado, o tocar numa lente clara e a
  barra de acções numa cápsula de vidro escuro.
- **Windows: o mesmo design.** Lente de vidro na barra lateral que desliza e estica entre secções com a mesma mola
  do telemóvel (DeskGlass), separadores da Música/Vídeos numa cápsula de vidro com lente, controlos do leitor numa
  cápsula com o tocar numa lente, botões redondos em vidro, barra «a tocar» em vidro, ícones com traço mais fino
  e cores de vidro em todos os temas (claros e escuros). Capturas podem escolher o tema (--theme).
- Testes: Glass587Test; autoteste do Windows verifica a curva da lente.
- **Windows: menu lateral que alarga.** O menu passa a uma barra estreita de ícones e deixa mais espaço para o
  conteúdo. Com o rato em cima (ou com o Tab) alarga por cima do ecrã e mostra os nomes, sem nada mudar de sítio; o
  botão ☰ mantém-no aberto ao lado do ecrã, e o Seeky lembra-se dessa escolha.
- **Windows: grupos que abrem no próprio menu.** Bíblia (Estudo bíblico, Temas bíblicos, Jogo da Bíblia) e Livros (As
  minhas marcações) abrem e fecham com a seta. Em janelas baixas o menu desliza e Definições fica sempre à vista.
- Testes: `--nav-test` (23 verificações numa janela verdadeira), corrido por `tools/build_desktop.py` quando há `xvfb-run`.


## 5.86.0 — 2026-12-22 (Android; Windows só o número)

- **Chave de assinatura nova.** A chave anterior perdeu-se; a 5.86.0 vem assinada com uma chave nova
  (certificado `6a5f4caa…6cef`). O Android não deixa instalar por cima de uma versão assinada com outra chave:
  faça uma cópia das notas e estudos, desinstale o Seeky uma vez, instale a 5.86.0 e restaure a cópia. Daqui em
  diante as actualizações voltam a instalar por cima.
- **Android: barra de navegação em vidro líquido (estilo iOS).** Cápsula de vidro fosco com rebordo claro e
  sombra suave; os separadores mostram só o ícone e o escolhido fica numa lente de vidro com o ícone preenchido e o
  nome. Ao mudar de separador a lente desliza do anterior para o novo, a borda da frente adianta-se com um pequeno
  efeito de mola, estica-se como uma gota, achata um pouco e fica mais transparente a meio; o nome aparece no fim.
  Respeita «Animações» desligadas e a poupança de energia.
- **Android: ícones redesenhados em linha fina monocromática.** Um só traço fino (1,45 na grelha de 24) em todos os
  temas e uma só cor (a tinta do tema, suavizada). Família de ficheiros com o mesmo contorno de folha dobrada
  (PDF, documentos, Word, Excel, apresentações, ZIP com fecho), caixa para APKs, formas para «Outros», disco novo
  para o armazenamento, vídeo e grelha refeitos; o Jogo da Bíblia deixa de usar a estrela dos Favoritos.
- **Categorias, menus, listas de ficheiros e escolhas** usam o mesmo ícone de linha numa caixa neutra, sem sombra e
  com contorno fino; as setas dos menus ficam em tom neutro. Os ícones coloridos de gradiente dos temas clássicos
  e as cores por tipo de ficheiro saíram.
- **Temas clássicos mais sóbrios:** sem ondas no fundo e no cabeçalho, mesmo cabeçalho arredondado dos temas
  modernos e gradiente feito só com a cor do tema (antes misturava roxo e magenta fixos). O cabeçalho escurece até
  o texto branco ter contraste ≥ 7:1 (Noite, Escuro, Jade e Grafite ficavam pálidos).
- Testes: Design586Test (folha de ícones, início nos 35 temas com contraste verificado, menus).

## 5.85.0 — 2026-12-18 (Android; Windows só o número)

- **Android: o botão Flash flutuante já não desaparece.** Telefones que poupam bateria paravam o Seeky em segundo
  plano e a bolha só voltava ao abrir a app. Agora uma vigia (a cada 15 minutos e depois de reiniciar o telefone)
  volta a ligar o Flash se estiver ligado nas preferências; no Android 15 a bolha aparece antes de o serviço
  arrancar, como o sistema exige; ao abrir o Seeky o Flash é retomado; e o Seeky pede uma vez para funcionar sem
  restrições de bateria («Manter o botão Flash»).
- **Android: Bíblia sem tremer ao descer.** A barra de cima escondia-se com GONE e a página mudava de altura
  debaixo do dedo, o que fazia tremer. A barra passa a flutuar por cima do texto e desliza para fora/para dentro
  só depois de 24 dp de movimento claro num sentido.
- **Android: menu Mais mais simples.** Saem do Mais: Equalizador e efeitos (continua na Música e no leitor),
  Widget no ecrã inicial (agora em Preferências), Bibliotecas gratuitas e Vocabulário (agora em Ferramentas de
  leitura e biblioteca). Nada foi apagado.

## 5.84.0 — 2026-12-13 (Android; Windows só o número)

- **Android: leitura sem tremer.** Nos livros (EPUB, Word, TXT…) e na Bíblia, arrastar a página fazia-a tremer e
  voltar ao topo: o texto seleccionável recebia o foco ao toque e o Android «mostrava o cursor», que estava no início.
  A página (CalmScrollView) passa a mover-se só com o dedo; o cursor só puxa a página enquanto se seleccionam
  palavras (as pegas continuam a levar a página). Ao abrir um livro, o lugar guardado já não puxa a página se o
  leitor já começou a deslizar.
- **Android: Bloco de notas.** Ao abrir o painel de formatação (Aa: títulos, cores, listas…) o teclado sai para não
  tapar o painel; a selecção mantém-se e, ao fechar o painel, o teclado volta se estava a escrever. O ✓ também
  fecha o painel.

## 5.83.0 — 2026-12-13 (Android; Windows só o número)

- **Android: botão ✓ ao escrever uma nota.** Assim que começa a escrever no Bloco de notas (no texto ou no título)
  aparece no canto da barra um botão redondo ✓ na cor do tema. Ao tocar, tudo o que foi escrito é aceite e guardado
  logo, o teclado sai e a nota fica para ler; o botão desaparece. Para voltar a escrever, toque duas vezes no texto
  (a dica aparece nas três primeiras vezes).

## 5.82.0 — 2026-12-13 (Android; Windows só o número)

- **Android: Consultar passagem rápida, para o culto.** Ao escrever «Jo 3:16», «Sl 23», «1 Co 13:4-7» ou umas
  palavras do versículo, a passagem aparece logo (sem botão Abrir), da Bíblia importada, sem internet.
  - Botão **Passagem** no painel do botão Flash (e no Flash do Android Go); uma referência escrita no Flash abre
    também esta consulta.
  - **Nota em uso**: com uma nota aberta no Bloco de notas, «Guardar na nota «…»» põe a passagem nela (no cursor se
    estiver a escrever, no fim se estiver a ler; se a nota estiver fechada, no fim da nota guardada). Ao fechar a
    consulta sem guardar, o Seeky pergunta «Guardar na nota?» (Guardar / Não guardar). Sem nota em uso: «Nova nota
    com a passagem».
  - No mesmo painel: Copiar, Partilhar, Capítulo inteiro, Mais opções (versões lado a lado, ouvir, comentários,
    tamanho da letra), Decorar, Guardar, Nova nota, Ler na Bíblia, escolher a versão, consultas recentes e Guardadas;
    um trecho mostra os versículos de onde vem.
  - No Bloco de notas, o botão Passagem usa esta consulta e insere no cursor.
- **Android: nota.** As etiquetas do cabeçalho (pasta, livro, lembrete, fixada) passam para a linha seguinte em vez de
  serem cortadas, mais altas, e o título já não fica por cima delas; as passagens citadas numa nota têm fundo
  próprio, além da barra.

## 5.81.0 — 2026-12-13 (Android; Windows só o número)

- **Android: polish completo do design.**
  - Bloco de notas:
    - as tabelas aparecem desenhadas a sério no modo de leitura (células, linhas e cabeçalho com cor), em vez de
      caracteres «│» em letra fixa;
    - em Tarefas, caixas de marcar desenhadas (quadrado arredondado, com visto quando feita) em vez de ☐ ☑;
    - na grelha, o mesmo alfinete das outras vistas para as notas fixadas (era uma fita);
    - as pré-visualizações das notas juntam as linhas com «·» e deixam de mostrar ☐ ☑;
    - ícones redesenhados: Modelos (parecia o de copiar), Linha divisória (parecia um menu) e Sem cor.
  - Em toda a app, as filas de botões que deslizam na horizontal esbatem-se nas pontas em vez de cortarem um
    botão a meio (passagens, Decorar, Flash, música, leitor, digitalizador, editor de fotos…).
  - O ícone de pausa passou a duas barras arredondadas (duas linhas finas pareciam «| |»).
  - As minhas marcações: a citação tem a cor da marcação em fundo e contorno, sem a barra de um lado.
  - Estudos: em «O seu estudo de hoje» e nos outros cartões de estudo, a primeira acção (Rever agora…) fica em
    destaque, preenchida.

## 5.80.0 — 2026-12-13 (Android e Windows)

- **Temas bíblicos (Android e Windows).** No Estudo bíblico há agora 98 temas (Agradecimento, Ajuda, Alegria,
  Ansiedade, Fé, Família, Perdão, Paz, Oração…) com 1069 passagens. A lista vai de A a Z com o círculo das iniciais e
  procura sem acentos (também em inglês); ao escolher um tema abrem-se todas as passagens que falam dele, com as
  palavras da Bíblia importada: copiar, partilhar, decorar (cria o cartão) ou abrir o capítulo; «Copiar tudo» e
  ordem «mais directas primeiro» ou «ordem bíblica». Sem Bíblia importada vêem-se as referências e o botão para
  descarregar uma. No computador: lista à esquerda e passagens à direita. Só as referências vêm com o Seeky (não
  é copiada nenhuma tradução); as palavras são as da Bíblia de cada pessoa.
- **Android: polish do design.** Em Tarefas, «Concluídas» com uma seta desenhada (era um símbolo de texto) e área
  de toque maior; no Início, a etiqueta «Catálogo local» só aparece quando há um estado a mostrar; no Estudo
  bíblico, a sequência de dias com um ícone em vez de emoji.

## 5.79.0 — 2026-12-12 (Windows; Android só o número e as Novidades)

- **Windows: polish do design (mesmo visual, mais acabado).**
  - Ficheiros: a tabela perdeu as linhas brancas entre colunas; cabeçalhos alinhados à esquerda com o conteúdo,
    linhas mais altas, realce ao passar e linhas vazias sem faixa.
  - Música e Vídeos: as faixas escolhidas têm um contorno na cor do tema em vez da barra de um lado (a linha já não
    salta para a direita).
  - Botões, caixas de escolha, menus e campos com a mesma altura (38 px) quando ficam lado a lado.
  - Anel de foco do teclado e selecções na cor do tema, em vez do azul do Windows.
  - «Continuar a ler» / «Voltar à leitura» na barra lateral com contorno, para não parecer o ecrã escolhido.
  - Ligações alinhadas com o texto (sem recuo), sublinhadas só ao passar o rato.
  - Bloco de notas: ícones desenhados (listas, tarefa, citação, alinhar, recuo, cor) em vez de símbolos de texto;
    «Cor» à altura dos outros botões.
  - Bíblia: capítulo seguinte com seta, como o anterior.

## 5.78.0 — 2026-12-10 (Windows; Android só o número e as Novidades)

- **Windows: botão Flash sem congelar.** O painel de pesquisa é agora uma janela opaca (a transparente era
  redesenhada pelo processador a cada tecla e a cada lista de resultados), o tema só é reaplicado quando muda, e as
  definições ficam em memória: lê-las já não espera pela base de dados enquanto outra tarefa a usa (o botão, a
  janela e o leitor congelavam aí); gravar vai para um escritor próprio, por ordem.
- **Windows: menus do botão direito legíveis.** Os menus de contexto, submenus, listas das caixas de escolha e
  dicas usam as cores do Seeky (antes: fundo branco com o texto claro, invisível, e só a barra azul ao passar).
- **Windows: vídeo em ecrã inteiro.** Botão no canto do vídeo e na barra, ou duplo clique; controlos que se escondem
  ao fim de 2,5 s; Esc, F ou duplo clique para sair; espaço pausa, ← → saltam, ↑ ↓ volume.
- **Windows: o ecrã já não adormece a meio de um vídeo.** Enquanto um vídeo toca, o Seeky pede ao Windows que
  mantenha o ecrã ligado (seeky-captura.exe --awake, SetThreadExecutionState); em pausa, no fim ou com música, deixa
  de pedir.
- **Windows: estante.** Filtros Todos · A ler · Por ler · Lidos, ordenação (lidos recentemente, título, adicionados,
  formato, progresso), no menu de cada livro Marcar como lido / por ler e Mudar o título, e «Tirar da estante os
  ficheiros em falta».
- **Windows: leitor.** Nos livros de texto (EPUB, Word, TXT, FB2, MOBI, AZW3, ODT, RTF…) botão Aa com tamanho,
  letra (serifa, sem serifa, fixa), largura das linhas e espaço entre linhas; Ctrl + / Ctrl − / Ctrl 0; ← → mudam de
  capítulo; o livro abre no sítio exacto onde parou dentro do capítulo; TXT antigos em Windows-1252 ou UTF-16 já não
  mostram «Ã§». No PDF: zoom guardado, Ctrl + roda do rato, Ajustar à largura, Início/Fim e clicar em «3 / 120» para
  ir a uma página.

## 5.77.0 — 2026-12-05 (Android; Windows só o número)

- **Android: Estudar com Seeky com novo visual.**
  - Cabeçalho com o título e o estado da IA numa linha («Gemini · usa o material escolhido…» ou «Configure a
    ligação da IA para começar»).
  - O material num cartão (ícone, nome, tipo e «Mudar») em vez de um botão de texto.
  - No início, as acções em cartões com ícone e uma linha de explicação; durante a conversa, em chips com ícone.
  - As suas mensagens à direita; as do Seeky com o ícone da IA; em cada resposta, Copiar · Guardar · Cartões.
  - Caixa de escrita arredondada com o botão Enviar preenchido.
  - Saiu o rodapé fixo «Seeky 5.14.3 · …» (versão antiga escrita à mão); fica o aviso de que as respostas
    da IA podem ter erros.
## 5.76.0 — 2026-12-05 (Android; Windows só o número)

- **Android: a transcrição de letras com IA chega ao fim.**
  - O áudio era enviado em partes de 6 minutos e o Seeky só esperava 75 s pela resposta: o Gemini demorava
    mais e a tarefa ficava parada em «0 / 2» ou terminava com «Não foi possível concluir». Agora as partes
    têm 2 minutos e cada uma pode esperar até 3 minutos.
  - Resposta lenta, ligação que cai ou servidor ocupado (5xx): a mesma parte é pedida de novo (até 3 vezes),
    com «nova tentativa 2 de 3» nas Tarefas; o que já foi transcrito fica guardado.
  - Tarefas antigas, ainda em partes de 6 minutos e sem nada transcrito, são cortadas de novo ao retomar.
  - Quando o som do ficheiro não se deixa preparar, a mensagem diz porquê (antes: só «Não foi possível concluir»).
## 5.75.0 — 2026-12-04 (Android; Windows só o número)

- **Android: copiar uma pasta das aplicações (Android/data, Shizuku) já não pára com «open failed: EACCES».**
  Alguns ficheiros que as aplicações criam (por exemplo as bases de dados do MyBible) ficam só para elas: o
  Android não os abre a mais ninguém, nem ao Shizuku (que tem as permissões do modo de depuração, não de root).
  Antes a cópia parava no primeiro e deixava a pasta a meio; agora copia todos os outros, não deixa meio
  ficheiro e mostra «Copiado em parte» com a lista dos que ficaram de fora e porquê, em português.
## 5.74.0 — 2026-12-04 (Android e Windows)

- **Android: apagar e lixeira mais rápidos e sem erros.**
  - Cada ficheiro enviado para a lixeira percorria o catálogo inteiro (com o texto dos documentos): agora sai
    pelo índice, numa só transacção, e a lista de volumes é lida uma vez por operação (não várias por ficheiro).
  - O aviso ao sistema (MediaScanner) e o registo de actividade são feitos uma vez no fim, não ficheiro a ficheiro.
  - Preparar a confirmação e abrir a Lixeira têm fila própria: já não esperam pela pesquisa ou pela indexação.
  - Progresso «A enviar para lixeira · 3 de 40», também ao restaurar e eliminar definitivamente.
  - Ficheiros que já não existiam saem da lista em vez de dar erro.
  - Corrigido o falso «O ficheiro da lixeira mudou» (alguns Androids arredondam a hora do ficheiro ao segundo).
  - As janelas de confirmação mostram o total e os primeiros 20 (antes listavam milhares de linhas).
- **Windows: o botão Flash já não congela.** A pesquisa e o índice têm caminhos próprios (antes partilhavam os
  3 do Seeky e uma pesquisa podia ficar atrás da indexação do disco); só corre a última pesquisa escrita;
  o botão deixou de abrir a base de dados no ecrã. **Sem sombra** no botão e no painel, e sem a animação
  que redesenhava a janela transparente a cada fotograma.
## 5.73.0 — 2026-11-30 (Windows; Android só o número e as Novidades)

- **Windows: a actualização à vista, como no telemóvel.** Antes de começar diz o tamanho; depois uma janela
  mostra a barra, MB de MB, a percentagem, a velocidade e quanto falta, e os passos até ao fim
  (descarregar, verificar o pacote, instalar N de M ficheiros), com **Cancelar** (nada fica instalado).
  Como é o Seeky que já está no computador que descarrega a versão seguinte, a nova janela aparece a
  partir da actualização depois da 5.73.
## 5.72.0 — 2026-11-30 (Android e Windows)

- **Envio de ficheiros à vista, nos dois lados.** No telemóvel, ao enviar para o computador aparece uma
  janela (Esconder deixa-a na notificação) e uma notificação com a barra, o nome do ficheiro, «2 de 5»,
  quanto já foi, a velocidade e **Cancelar**; ao receber do computador (ficheiros e livros), a notificação
  mostra o mesmo; no fim diz como correu. No computador, **Telemóvel › A transferir** mostra cada ficheiro
  e livro que vai ou chega, com a barra, a velocidade e **Parar**, e a barra de estado avisa em qualquer
  página. Cancelar ou Parar não deixa cópias partidas.
- **Os ficheiros que o computador envia chegam logo**: com o Seeky aberto no telemóvel, ele vê a cada minuto
  se há ficheiros à espera e recebe-os com a barra, sem esperar pela sincronização seguinte.
## 5.71.0 — 2026-11-30 (Android e Windows)

- **Windows: o Seeky já não fecha sozinho ao enviar ficheiros para o telemóvel.** A base de dados do
  computador era usada ao mesmo tempo pelo ecrã e pelas ligações do telemóvel (até 4 em paralelo), o que
  podia derrubar o programa; agora é usada uma vez de cada vez. Um erro em qualquer parte fica escrito em
  `%APPDATA%\\Seeky\\erros.txt` e o Seeky continua aberto; nada que um telemóvel envie o faz fechar.
- **Emparelhar mais fácil.** Quando o router não deixa passar a procura (UDP), o telemóvel pergunta a cada
  endereço da rede Wi-Fi se é um Seeky (TCP, em paralelo, poucos segundos). No computador, *Permitir na
  firewall do Windows* (uma vez, com confirmação do Windows) abre só para a rede local, também em redes
  marcadas como "Públicas". O código vale 30 minutos.
- **Livros em leitura dos dois lados.** Ao sincronizar, os livros lidos nos últimos 60 dias que faltam do
  outro lado vão com o ficheiro e a página onde ficou (até 5 de cada vez, até 300 MB cada): os do telemóvel
  ficam no computador em Documentos\\Seeky\\Livros, na estante; os do computador ficam no telemóvel em
  Transferências/Seeky/Livros e entram na estante (Livros) com a página onde ficou.
- **Windows: Continuar onde parou**, como no telemóvel: no Início, um cartão com o último livro (capa,
  capítulo/página e %), e na barra lateral *Continuar a ler* mesmo depois de fechar e abrir o Seeky.
## 5.70.0 — 2026-11-30 (Android e Windows)

- **Carregar títulos já não apaga as palavras de Jesus.** Pode-se juntar a uma Bíblia os títulos de outro
  módulo MyBible da mesma tradução — por exemplo, a ARA (1959, com as palavras de Jesus) com os títulos da
  ARA interlinear — e a Bíblia fica com os dois. As palavras de Jesus só são trocadas se o outro módulo
  também as tiver.
- **Bíblias com números de Strong (ARA interlinear)**: ao tirar os números ficavam espaços antes da
  pontuação ("Jesus : Eu sou o caminho , e"); agora o texto fica normal.
- Verificado com módulos MyBible reais: ARA 1959 (2055 versículos com palavras de Jesus), ARA interlinear
  (2783 títulos) e Almeida Século 21 (2594 títulos).
## 5.69.0 — 2026-11-29 (Android e Windows)

- **Palavras de Jesus corrigidas.** Quando a fala de Jesus começava logo no início do versículo (o caso
  mais comum), a limpeza dos espaços (`trim()`) apagava também a marca do início e o versículo ficava sem
  cor — em MyBible, USX e USFM, no telemóvel e no computador. Agora fica marcado.
- **Títulos de secção das Bíblias USX e USFM** (`<para style="s1">`, `\\s1`): antes eram deitados fora
  (só os MyBible tinham títulos); agora ficam antes do versículo certo, sem entrar no texto.
- No fim de importar, o Seeky diz quantos títulos e versículos com palavras de Jesus encontrou — ou que a
  tradução não marca as palavras de Jesus.
- É preciso importar outra vez as Bíblias já importadas.
## 5.68.0 — 2026-11-29 (Windows; Android só o número e as Novidades)

- **Windows: Bíblia com o visual do telemóvel.** Livro e capítulo numa só cápsula (com grelha de livros
  — Antigo e Novo Testamento — e de capítulos), o livro em maiúsculas espaçadas e o número do capítulo
  grande na cor de destaque, "Capítulo x de y" com uma linha de progresso e títulos de secção na cor de
  destaque.
- **Windows: palavras de Jesus em cor** (MyBible `<J>`, USX `wj`, USFM `\\wj`), guardadas ao importar.
  Em *Títulos e comentários*: *Palavras de Jesus em cor* e *Cor das palavras de Jesus* (Vermelho clássico,
  Vinho, Azul, Verde-azulado, Roxo). Uma Bíblia já importada precisa de ser importada outra vez.
## 5.67.0 — 2026-11-29 (Android; Windows só o número)

- **Ler a Bíblia com novo visual**: livro e capítulo numa só cápsula e a versão num botão contornado; uma
  linha fina mostra em que capítulo do livro está; o livro em maiúsculas espaçadas e o número do capítulo
  grande na cor de destaque; títulos de secção na cor de destaque; letra serifada e mais espaço entre
  linhas; em baixo, uma barra flutuante ‹ Capítulo 14 de 21 › (toque no meio para escolher o capítulo);
  os livros escolhem-se numa grelha com Antigo e Novo Testamento.
- **Palavras de Jesus em cor também nas Bíblias USX e USFM.** Até aqui só as MyBible (`<J>`) as tinham;
  agora também `<char style="wj">` (USX, como ARA e ARC) e `\\wj … \\wj*` (USFM, as do catálogo). A
  cor escolhe-se em Configurações. Uma Bíblia já importada precisa de ser importada outra vez.
## 5.66.0 — 2026-11-29 (Android e Windows)

- **Importar Bíblias USX (ARC, ARA…) já não pára a meio.** As pastas e ZIP copiados de um Mac trazem, ao
  lado de cada livro, uma cópia oculta `._GEN.usx` que não é XML; ao chegar a ela a importação parava com
  "USX inválido: At line 1, column 0: not well-formed". Agora esses ficheiros (e `__MACOSX`, ficheiros
  ocultos e tudo o que não for USX) são ignorados. Nas Tarefas, toque na importação parada para continuar
  de onde ficou (70 / 138).
- **Versículos juntos em USFM** ("\\v 73-74", "76a"), como na *Versão Fácil de Ler*: antes davam
  "For input string: 73-74"; agora o texto fica em cada um dos versículos do intervalo (como já acontecia
  em USX).
- Windows: o mesmo ao importar USFM e ZIP USX.
## 5.65.0 — 2026-11-29 (Android; Windows só o número)

- **Notas: cor, negrito e itálico corrigidos.** Ao escolher uma cor ou um estilo, a selecção perdia-se pelo
  caminho e ficavam marcas vazias à vista (`{cor:azul}{/cor}`, `****`). Agora o Seeky lembra-se da
  selecção; sem selecção, formata a palavra onde está o cursor; nunca deixa marcas vazias, e as que notas
  antigas já tinham desaparecem ao abrir.
- **Notas: abrir para ler.** Uma nota existente abre sem teclado — pode seleccionar, formatar, marcar
  tarefas e abrir passagens; **toque duas vezes** no texto para escrever nesse ponto. Ao voltar à nota,
  volta a ficar só para ler.
- **Notas: mais na barra da selecção** (junto a Cortar/Copiar/Partilhar): Negrito, Itálico, Sublinhar,
  Realçar, Cor…, Riscar, Citação, Tarefa, Lista, Título, Limpar formato, Encontrar passagem, Procurar na
  nota, Ler em voz alta e Criar tarefa.
- **Bíblia › ⋮ › Configurações**: remover espaço inicial, número do versículo sobrescrito ou do tamanho do
  texto, remover títulos, **palavras de Jesus em cor** (vermelho clássico, vinho, azul, verde-azulado,
  roxo — nas Bíblias MyBible que as marcam; uma Bíblia já importada precisa de ser importada outra vez),
  ícone 💬 dos comentários, ocultar menus ao rolar, tela ligada e tela cheia.
- **Notificações da Bíblia**: versículo do dia à hora escolhida, lembrete do plano de leitura (20h00, com os
  capítulos de hoje) e passagem do domingo de manhã; tocar abre Ler a Bíblia no versículo.
- Windows: só o número da versão.
## 5.64.0 — 2026-11-29 (Windows; Android só o número e as Novidades)

- **Windows: gravar com as vozes do Edge em MP3, sem chave do Azure.** Em *livro › Gravar em MP3* com uma voz
  do Edge escolhe-se **Gravar em tempo real**: o Edge lê o capítulo (a mesma voz natural da leitura) e o
  Seeky grava o que ele diz, capítulo a capítulo, em MP3 com título, livro e número da faixa. No Windows 10
  21H2+ e no Windows 11 grava só o som do Edge (outros sons do computador não entram); em Windows mais
  antigos grava o som do computador, por isso convém não tocar outros sons. As pausas da leitura ficam;
  o silêncio antes da primeira palavra não. Demora o mesmo que a leitura. O Azure Speech continua opcional,
  para gravar mais depressa. O gravador (`seeky-captura.exe`, WASAPI) vem dentro do Seeky e só usa o Windows.
## 5.63.0 — 2026-11-29 (Android; Windows: citação nas notas e o número)

- **Android: tarefas com hora e alarme.** Ao criar uma tarefa (ou tocando numa tarefa já criada) há
  *Adicionar lembrete*: data, hora e repetição — uma vez, todos os dias, segunda a sexta ou todas as
  semanas. À hora marcada chega uma notificação (mesmo com o Seeky fechado e depois de reiniciar o
  telemóvel) com o botão **Concluída**, que marca a tarefa na nota. Debaixo de cada tarefa aparece a hora
  em vermelho ("quinta, 26/11/2026 12:56 · Segunda a sexta"). Novo menu *Ordenar por mais recente* /
  *Ordenar por hora do lembrete*; a secção *Concluídas* recolhe-se com um toque. Tocar numa tarefa permite
  editá-la, mudar ou tirar o lembrete, abrir a nota ou apagá-la. No Android 12+ o Seeky pede uma vez a
  permissão *Alarmes e lembretes* para tocar à hora exacta.
- **Android: Ler a Bíblia**, como numa aplicação de Bíblia: no topo o livro, o capítulo e a versão (cada um
  abre a sua lista), *Ouvir* e ⋮ com **Opções** (tamanho da letra, alinhamento à esquerda/centro/direita/
  justificado, tipo de letra, versículo por versículo ou parágrafos clássicos, modo noturno e cor da
  página) e **Ativar 2 versões** (o ecrã divide-se, a segunda versão por baixo). Títulos de secção,
  botões ‹ › para mudar de capítulo, destaques em cores ao tocar num versículo (com Copiar, Partilhar,
  Anotar e Ouvir daqui) e o sítio onde ficou é lembrado. Abre-se em *Mais › Ler a Bíblia*, no Estudo
  bíblico, nas Bíblias das Ferramentas e com *Ler na Bíblia* na janela de uma passagem (abre no versículo,
  marcado).
- **Notas: citação** só em itálico, sem «», com espaço antes e por baixo do bloco (Android e Windows); as
  notas antigas com «» também deixam de os mostrar.
## 5.62.0 — 2026-11-29 (Android; Windows só o número)

- **Android: notas com uma só aparência**, como no Windows. As marcas (`{cor:azul}`, `**`, `> `, `## `,
  `---`, `[ ]`) deixam de aparecer ao escrever: ficam escondidas e a nota é desenhada já como fica — títulos,
  negrito, cores, citações com barra, listas com •, caixas ☐/☑, linha separadora, imagens e passagens
  sublinhadas. Saiu o olho *Ver / editar* e a nota já não abre num modo de leitura à parte. Na própria nota:
  tocar na caixa marca a tarefa, numa gravação toca-a, numa passagem mostra-a; apagar uma marca escondida
  apaga-a inteira. A nota continua guardada no mesmo formato (Windows, Word, PDF).
- **Android: Ligar a um livro** — cada livro é uma linha para tocar e escolher; *Anterior* / *Seguinte ›*
  só aparecem quando há mais de uma página e ficam apagados nos extremos (antes *Seguinte* parecia activo
  sem haver mais livros).
- Windows: só o número da versão.

## 5.61.0 — 2026-11-27 (Windows; Android só o número)

- **Windows: PDF lido sem travar e com voz natural.** Um PDF quebra cada linha, mesmo a meio de uma frase,
  e desde a 5.58 o texto ia para a voz linha a linha — a voz parava no fim de cada linha e recomeçava com
  entoação de início de frase (soava robótica). Agora a página é texto corrido: as linhas de um parágrafo
  juntam-se (palavras cortadas com hífen no fim da linha também), os parágrafos continuam separados
  (PDFBox com fim de parágrafo) e o número da página sozinho no início ou no fim não é lido.
- **Sem paragem entre páginas:** a frase que continua na página seguinte passa a ser lida de uma vez com
  essa página, em vez de ser cortada a meio.
- O mesmo na gravação em MP3 de um PDF.
- Android: só o número da versão e as Novidades.

## 5.60.0 — 2026-11-27 (Android e Windows)

- **Encontrar a passagem a partir de um trecho** (Android e Windows). Escreva no **Flash** o que se lembra
  — «da sua plenitude nos tem dado graça sobre graça» — e aparece **João 1:16**, com o texto da sua
  Bíblia; um toque/clique abre a janela da passagem com as opções (copiar, ouvir, guardar, nota, comparar…)
  e a leitura completa: no telemóvel *Capítulo inteiro*, no computador *Abrir na Bíblia*, com o versículo
  **marcado e trazido à vista**. Novo `BibleFinder` (partilhado): índice das palavras de cada versículo,
  sem acentos, maiúsculas, plurais nem palavras pequenas, com mais peso às palavras raras — encontra o
  versículo noutra tradução ou com as palavras noutra ordem.
- **Seeky IA encontra a passagem por palavras simples**: quando as palavras não chegam, a Seeky IA diz o
  livro, o capítulo e o versículo, e o texto mostrado é sempre o da Bíblia do aparelho (a escrita correcta).
  Android: *Estudar com Seeky › Encontrar passagem*, *Consultar passagem* (aceita um trecho) e
  *Perguntar à Seeky IA que passagem é* no Flash. Windows: separador *Seeky IA › Encontrar passagem*, a
  mesma linha no Flash e a procura da Bíblia.
- Windows: a janela da passagem ganhou *Ouvir* e *Nota*; o Flash mostra passagens também no modo rápido.

## 5.59.0 — 2026-11-27 (Android e Windows)

- **Windows: procurar dentro do livro aberto** (PDF, EPUB, Word, TXT…): botão da lupa ou **Ctrl+F**. Todas
  as páginas/capítulos são procurados em segundo plano (sem contar acentos nem maiúsculas), os resultados
  aparecem com a página e as palavras à volta; um clique vai lá com as palavras realçadas (no PDF por cima
  da página, nos outros no texto) e a página desloca-se até ao resultado; Enter / Shift+Enter: seguinte /
  anterior.
- **Windows: respostas da Seeky IA arrumadas.** Já não aparecem `##`, `-`, `*` nem as etiquetas `[T1]`:
  títulos, listas com marcas, negrito e itálico formatados, citações, passagens clicáveis (abrem a janela da
  passagem) e "conhecimento geral" discreto. Vale para *Explicar/Resumir/Perguntas* nos livros, a IA nas
  notas, a conversa da Seeky IA, o resumo do livro inteiro e o plano de estudo; *Copiar* copia o texto limpo e
  o que vai para as notas já não leva as etiquetas.
- Android: só o número da versão e as Novidades.

## 5.58.0 — 2026-11-27 (Android e Windows)

- **Windows: passagens lidas como no telemóvel.** O texto passa pela mesma preparação do Android
  (`SpeechText.forVoice`): "Salmos 13:40" é lido "Salmos capítulo 13, versículo 40" (antes a voz dizia
  "13 horas e 40 minutos"); também na gravação em MP3.
- **Windows: leitura sem paragens entre páginas e com o parágrafo realçado.** Enquanto uma página é lida, a
  seguinte já está preparada e (com o Edge ou as vozes do Windows) entregue à voz, por isso virar a página
  não faz pausa. O Edge recebe partes maiores (até ~2400 letras) e diz que parágrafo está a ler; nos livros
  EPUB/Word/TXT esse parágrafo fica realçado e a página acompanha-o; ao deslizar, o acompanhamento pára
  10 s e aparece *Voltar à leitura* (como no telemóvel). As vozes do Windows passam a ser uma só leitura
  contínua, parágrafo a parágrafo.
- **Windows: o livro fica aberto.** Ao ir para outro ecrã e voltar a Livros, o livro aparece onde estava;
  *Voltar à leitura* no menu lateral e na estante (com *Fechar o livro*); o PDF anterior é fechado ao abrir
  outro (antes ficava aberto em memória).
- **Windows: marcações nos PDF.** Arraste sobre o texto da página (duplo clique: uma palavra) e escolha a
  cor, *Nota*, *Copiar*, *Ouvir* ou *Explicar*; as marcações aparecem pintadas por cima da página e abrem com
  um clique; *Marcar página* continua para a página inteira; Esc limpa e Ctrl+C copia a selecção.
- **Windows: estante mais leve.** Cada prateleira (e cada capa na grelha e na lista) é desenhada uma vez e
  guardada como imagem enquanto desliza; saiu a sombra interior que cobria a estante inteira.
- Android: só o número da versão e as Novidades.

## 5.57.0 — 2026-11-27 (Android e Windows)

- **Windows: notas numa só página.** A página de marcas (`**`, `#`, `- `…) e a pré-visualização ao lado
  deram lugar a uma página única onde se escreve e se vê logo a nota final: títulos, negrito, itálico,
  sublinhado, riscado, destaque, cores, listas, tarefas (clique na caixa), citações, alinhamento, recuo,
  tabelas, linhas, imagens e passagens. A nota continua guardada no mesmo formato, por isso fica igual no
  telemóvel, no Word e no PDF (teste de ida e volta no autoteste). Colar cola só o texto.
- **Windows: passagens bíblicas numa janela**, sem ir à Bíblia: nas notas (marcadas enquanto escreve),
  nos livros EPUB/Word/TXT e **nos PDF** — o Seeky lê o texto de cada página com a posição de cada letra e
  põe uma marca clicável por cima de cada passagem (como no telemóvel). A janela mostra os versículos
  numerados, com *Copiar* e *Abrir na Bíblia*. Antes, nos livros, as passagens com acentos (João) não
  abriam porque o endereço do link vinha codificado.
- **Windows: barra de rolagem visível** à direita de listas, páginas, livros e notas (mais larga, com cor
  do tema, realçada ao passar o rato).
- **Windows: Sair do Seeky** nas Definições (no topo e no fim): fecha a janela, o botão Flash, o ícone
  junto ao relógio e a leitura em voz alta.
- **Windows: Reiniciar agora depois de actualizar** corrigido: o Seeky novo abre logo com
  `--after=<processo antigo>` e espera que o antigo feche de verdade (antes esperava 2 s fixos; se o
  antigo ainda estivesse a fechar, o novo entregava-se a ele e nada abria). Ensaiado no Windows real (CI).
- Android: só o número da versão e as Novidades.

## 5.56.0 — 2026-11-27 (Android e Windows)

- **Windows: ouvir o livro seguido.** *Ouvir* lê a página inteira do PDF (ou o capítulo do EPUB/Word/TXT)
  e, quando acaba, mostra a página seguinte e continua a ler, até ao fim do livro. Páginas sem texto
  (imagens) são saltadas. Parar: tocar outra vez em *Ouvir*. Desligar: Definições › Leitura em voz alta e
  áudio. No telemóvel isto já acontecia (Acompanhar leitura por voz).
- **Windows: leitor de música.**
  - um clique **selecciona** a música (Ctrl ou Shift para várias, com realce bem visível) e já não começa a
    tocar; **duplo clique** ou **Enter** toca; barra *Tocar · Tocar a seguir · Adicionar à fila · Limpar
    selecção* para as seleccionadas; o menu do botão direito também age sobre a selecção;
  - mais leve: cada linha da lista é construída uma vez e só muda o texto ao deslizar (antes criava botões,
    dicas e menus de novo para cada linha); aleatório, repetir e letra já não reconstroem o ecrã todo; o
    relógio da música é redesenhado 4 vezes por segundo em vez de em cada fotograma; a pesquisa espera
    uma pausa na escrita.
- Android: só o número da versão e as Novidades (para ficar igual ao Windows).

## 5.55.1 — 2026-11-27 (Windows; Android só o número)

- **Leitura em voz alta mais fluida no Windows**, sem a paragem no fim de cada frase:
  - vozes naturais do Edge: o texto vai em partes grandes (parágrafos inteiros, até ~1800 letras,
    cortadas no fim de uma frase), todas postas em fila de uma vez — o Edge já tem a parte seguinte
    enquanto lê (antes: pedaços de ~280 letras, um de cada vez, à espera do anterior);
  - vozes Piper: reserva de 4 s de som, que começa a tocar com cerca de 1 s guardado, e pausa entre
    frases mais curta (0,2 s).

## 5.55.0 — 2026-11-26 (Android e Windows)

- **Segurança (revisão com os mecanismos de segurança do Claude)**: o emparelhamento do *Seeky ligado*
  usava o código de 6 números como chave AES; quem captasse um emparelhamento na rede podia testar o
  milhão de códigos fora da ligação e ler ou alterar a sincronização. Agora: troca ECDH P-256 efémera,
  código confirmado bit a bit com compromissos (como o Bluetooth), chave própria do computador guardada
  no telemóvel e chaves novas em cada sessão. **É preciso voltar a ligar o telemóvel ao computador.**
- **Leitura em voz alta sem travar** (Android, PDF/Word/EPUB): ao tocar ou deslizar, o Seeky deixa de
  puxar a página para a frase lida durante 10 s e mostra *Voltar à leitura*; o realce é actualizado no
  máximo 4 vezes por segundo e só a página lida é redesenhada.
- **Leitor de música**: Android — saltar 10, 15 ou 30 s (Música › Mais), também na notificação;
  Windows — aleatório, repetir (tudo/esta faixa), recuar e avançar 10/15/30 s (Definições), anterior volta
  ao início da faixa, e *Editar letra* (corrigir, marcar o tempo de cada linha, apagar).
- **Windows: avisos com o estilo do Seeky** (sem a barra branca do Windows, cantos arredondados, cores
  do tema); *Actualização pronta* com **Reiniciar agora**.
- **Seeky IA**: modelos Gemini mais recentes primeiro; num pico de uso (429/5xx) passa logo ao modelo
  seguinte e deixa o ocupado para o fim durante 2 minutos. **Seeky IA sem chave**: serviço próprio
  (`server/seeky-ia`, Cloudflare Worker) com a chave como segredo e limites diários; as aplicações usam-no
  sozinhas quando `entrega/seeky-ia.json` estiver ligado. A chave nunca vai dentro da aplicação.

## 5.54.0 — 2026-11-25 (Android e Windows)

- **Windows: todas as vozes naturais do Microsoft Edge** para ler em voz alta (livros, Bíblia, notas):
  o Seeky abre o próprio Edge escondido numa página local que usa a Web Speech API do navegador e lista
  todas as vozes "Online (Natural)" que o Edge oferece (portuguesas primeiro). Gratuito, sem chave;
  precisa de Internet. Ligação só em 127.0.0.1, com código aleatório no endereço e verificação do Host.
- **Gravar em MP3 com as vozes do Edge**: pela via oficial da Microsoft, o **Azure Speech** (as mesmas
  vozes neurais, p. ex. pt-PT-RaquelNeural), com a chave do utilizador (plano gratuito de 500 000
  caracteres por mês), guardada protegida pelo Windows. Sem chave, o Seeky explica e permite gravar com
  Piper ou com as vozes do Windows.
- Android: só o número da versão (e a novidade no ecrã Novidades); as vozes continuam as do Google.

## 5.53.0 — 2026-11-25 (Android e Windows)

- **MP3 nos dois** com o mesmo codificador (LAME em Java, `jump3r` 1.0.5, LGPL 2.1): 64 kbit/s mono
  para voz (cerca de 30 MB por hora), etiquetas ID3 com o capítulo, o livro, o autor e a faixa (n/total).
- **Android**: *Guardar narração* passa a ter *Tipo de ficheiro*: MP3 (predefinido) ou WAV, para o livro
  inteiro, um intervalo de capítulos/páginas ou a selecção, um ficheiro por parte ou um só. A conversão
  é feita no fim de cada parte e retoma como antes.
- **Windows**:
  - *Gravar em MP3* no menu de cada livro e na barra do leitor (EPUB, Word, TXT, PDF por grupos de 10
    páginas): escolher do capítulo X ao Y, a pasta (Música\Seeky\livro por omissão), um MP3 por
    capítulo; no fim pode juntar a pasta à Música do Seeky.
  - **Vozes naturais Piper** (gratuitas, sem Internet depois de descarregadas): motor de 22 MB e vozes
    de 63 MB — Português de Portugal (Tugão), Português do Brasil (Faber), Espanhol, Francês e Inglês
    (EUA e Reino Unido), todas com licença aberta. Descarregadas só a pedido, de endereços fixos, e
    usadas só se o SHA-256 for o esperado. Lêem em voz alta (o som sai enquanto é gerado) e gravam MP3.
  - As vozes do Windows também gravam capítulos (System.Speech para WAV, depois MP3); texto com acentos
    enviado em UTF-8.

## 5.52.0 — 2026-11-25 (Android e Windows)

- **Estudos no Windows organizados como no telemóvel: Curso › Módulo ou Disciplina.**
  - Novo separador *Cursos* (antes das disciplinas): cada curso com descrição, número de módulos e
    disciplinas e cartões para rever; *Sem curso* junta o que ainda não tem curso.
  - Página do curso com *Módulos* e *Disciplinas* em separado; *Criar › Curso…* e
    *Criar › Módulo ou disciplina…* (nome, tipo e curso, ou um curso novo).
  - Cada módulo/disciplina mostra o caminho (Curso › Módulo) e pode mudar de nome, tipo ou curso.
  - O curso escrito à mão na 5.50 passa automaticamente a um curso a sério.
- **Seeky ligado** leva os cursos (com descrição), o curso de cada módulo/disciplina e o tipo, nos dois
  sentidos; apagar um curso num lado apaga-o no outro (os módulos e disciplinas ficam, sem curso).
- **Plano de estudo da Seeky IA** (Android e Windows): escolha o curso (ou crie um) e se cria um módulo
  ou uma disciplina.

## 5.51.0 — 2026-11-25 (Android e Windows)

- **Seeky IA mais forte**, com o mesmo núcleo nos dois (`SeekyAiDeep`):
  - **Perguntar a vários documentos** (até 12): o Seeky escolhe no aparelho os trechos que respondem à
    pergunta (pelas palavras, sem acentos, com a pergunta anterior) e envia só esses; a resposta cita
    `[D1·T4]` e indica de que documento vem cada ideia. Documentos sem nada relevante são indicados.
  - **Resumir um livro inteiro**: cada parte é resumida e os resumos são juntos, em uma ou mais etapas,
    num resumo geral (visão geral, ideias por partes, conceitos e nomes, perguntas de revisão).
    Retoma onde parou se a quota acabar.
  - **Plano de estudo a partir de um tema**: nível, semanas, sessões por semana e minutos; cria uma
    disciplina com as sessões datadas nas tarefas, cartões de revisão e uma nota com o plano.
- **Windows**: novo ecrã *Seeky IA* (menu, Início, botão *Plano com IA* nos Estudos e *Resumir o livro
  inteiro* / *Perguntar a este livro* no menu de cada livro). Espera e tenta de novo quando o Gemini
  pede para abrandar.
- **Android**: *Estudar com Seeky* passa a abrir um menu com conversa, vários materiais, plano de estudo e
  resumo de livro; *Resumo por etapas* ganha *Livro inteiro* (até 60 pedidos por execução) e o resumo geral.

## 5.50.0 — 2026-11-25 (Android e Windows)

- **Estudos no Seeky para Windows**, como no telemóvel:
  - *Hoje*: cartões para rever, tarefas de hoje e atrasadas, tempo de estudo, próximos prazos;
  - *Disciplinas* com cor; dentro de cada uma: Cartões, Perguntas, Materiais (ficheiros ou livros da
    estante, abrir no leitor), Tarefas e Notas (ficam no Bloco de notas); estudar com o Foco;
  - *Cartões* com a mesma revisão espaçada do telemóvel (Outra vez, Difícil, Recordei, Fácil);
  - *Perguntas* de escolha múltipla ou de resposta livre, com resultado guardado;
  - *Agenda* de tarefas com prazo e prioridade; *Progresso* por disciplina;
  - **Seeky IA** cria cartões e perguntas de escolha múltipla a partir de um material ou de um texto.
- **Seeky ligado com Estudos** (Android e Windows): disciplinas, cartões, perguntas e tarefas ficam iguais
  nos dois (a versão mais recente de cada; o que se apaga num lado é apagado no outro).

## 5.49.1 — 2026-11-24 (Android e Windows)

- **Seeky para Windows rápido com muitos livros**: depois de importar uma pasta grande, a estante e o
  programa ficavam lentos. Agora:
  - a estante e a grelha mostram 40 livros de cada vez (a lista 80), com Anterior/Seguinte;
  - as capas preparam-se só para a página à vista, uma de cada vez, e as pendentes de outra página são
    canceladas; PDF acima de 150 MB ficam com a capa desenhada; os PDF abrem-se sem ocupar a memória;
  - a procura de livros é feita na base de dados e espera que acabe de escrever;
  - a importação de pastas grava tudo numa só vez e mostra o progresso.
  - Prova: 3009 livros na estante, o mesmo tempo de abertura que com poucos.
- Android: sem mudanças (o mesmo número de versão nos dois).

## 5.49.0 — 2026-11-24 (Android e Windows)

- **Seeky ligado — o telemóvel e o computador juntos, na mesma rede Wi-Fi, sem internet nem conta**:
  - ligar uma vez com o código de 6 números que aparece no computador (Seeky → Telemóvel); no
    telemóvel: Ferramentas → Seeky no computador → Ligar ao computador (o computador é encontrado
    sozinho, ou escreve-se o endereço);
  - ficam iguais nos dois: notas (a versão mais recente de cada uma, com pastas, cores e imagens; as
    apagadas ficam apagadas; as bloqueadas nunca saem do telemóvel), onde ficou a leitura de cada livro
    (o mesmo ficheiro), capítulos lidos, versículos para decorar, recordes do jogo, músicas favoritas e
    audições (mais ouvidas);
  - ficheiros: do telemóvel para o computador (Transferências\Seeky) e do computador para o telemóvel
    (Enviar para o telemóvel em Ficheiros, no Flash ou no ecrã Telemóvel → Transferências/Seeky);
  - o telemóvel sincroniza sozinho ao abrir o Seeky (no máximo a cada 10 minutos) e com Sincronizar
    agora; se o endereço do computador mudar, volta a encontrá-lo;
  - tudo cifrado (AES-GCM) numa ligação própria; só telemóveis emparelhados sincronizam; o computador
    pode desligar um telemóvel.

## 5.48.0 — 2026-11-24 (Android e Windows)

- **Modo Flash no Seeky para Windows**, como no telemóvel: um botão redondo por cima das outras janelas
  (arrasta-se, encosta à margem, menu com o botão direito) que abre o painel de pesquisa:
  - *Flash* (instantâneo, pelo índice dos nomes das pastas do utilizador), *Completa* (também notas,
    livros, marcações, músicas e a Bíblia, incluindo passagens como "João 3:16") e *Pastas* (procura
    agora no disco); filtros Tudo, PDF, Documentos, Imagens, Vídeos e Áudio; Recentes quando está vazio;
  - abrir no Seeky (livros, música, vídeo) ou no Windows, abrir a pasta, copiar o caminho;
  - continua com a janela fechada (ícone junto ao relógio: Abrir Seeky, Pesquisar, Sair), pode
    iniciar com o Windows só com o botão, abre com Ctrl+K e um segundo arranque mostra o Seeky aberto;
  - Definições → Botão Flash: tamanho, margem, índice (pastas a juntar, actualizar agora).
- **Comentários bíblicos MyBible no telemóvel** (Ferramentas → Bíblias importadas → Comentários
  bíblicos): versículos comentados com ✎ e o comentário por baixo do capítulo; vários comentários,
  escolher, esconder e remover.

## 5.47.0 — 2026-11-24 (Android e Windows)

- **Títulos de secção nas Bíblias MyBible** (Android e Windows): ao importar um módulo MyBible, os
  títulos das tabelas `stories`/`subheadings` ("A criação", "O Sermão do Monte"…) aparecem antes dos
  versículos na leitura, em vez de texto corrido. Numa Bíblia já importada, *Carregar títulos (MyBible)*
  lê o módulo com títulos ou o ficheiro `.subheadings.SQLite3` (Android: Ferramentas → Bíblias
  importadas → a Bíblia; Windows: Bíblia → Títulos e comentários).
- **Seeky para Windows**:
  - *Comentários MyBible* (`.commentaries.SQLite3`): carregados ao lado da Bíblia (ou à parte), com ✎
    junto aos versículos e um painel com o comentário, Copiar e Nota; vários comentários à escolha;
  - *Música* e *Vídeos* separados, como no telemóvel: pastas adicionadas (procuradas outra vez
    sozinhas), Início com adicionadas recentemente, mais ouvidas (hoje, esta semana, este mês, sempre),
    ouvidas recentemente e favoritas; Faixas, Álbuns, Artistas, Pastas, Géneros e Anos (etiquetas ID3 e
    M4A); barra "a tocar" com fila e letra; vídeos que o Java não toca (MKV, AVI…) abrem no leitor do
    Windows;
  - *Livros* como no telemóvel: Estante de madeira, Grelha e Lista, capas (EPUB, CBZ, primeira página do
    PDF, ou desenhadas com o título), Importar livros e Importar pasta e subpastas, procurar.

## 5.46.0 — 2026-11-24 (Android e Windows)

- **Notas entre o telemóvel e o computador**: um ficheiro `.seekynotes` com as notas, as pastas, a
  cor, o espaçamento, o livro e as imagens. No Android: Bloco de notas → Pastas → *Enviar notas para o
  computador* (partilhar ou guardar num ficheiro) e *Importar notas do computador*. No Windows: Bloco
  de notas → Telemóvel. As notas que já existem não são repetidas; as bloqueadas ficam só no telemóvel;
  uma imagem com o mesmo nome e outro conteúdo recebe um nome novo.
- **Seeky para Windows — 2.ª etapa**:
  - janela própria nas cores do Seeky, com minimizar, maximizar e fechar, arrastar, duplo clique para
    maximizar e redimensionar pelas margens (lembra se estava maximizada);
  - ecrãs limpos: sem "para Windows", sem o texto por baixo de "Boa tarde" e sem a barra com o caminho
    da pasta; os avisos aparecem num canto e desaparecem sozinhos;
  - mais fluido: transição entre ecrãs, deslocamento suave, cartões que se adaptam à largura (1 a 3
    colunas) e barras de deslocamento finas;
  - os temas do telemóvel (Areia, Floresta, Aurora, Ouro, Néon, Vidro, Gelo, Carvão, Ciano e as dez
    paletas) e Horário;
  - marcações nos livros: seleccionar texto mostra cores, Nota, Copiar, Ouvir e Explicar; páginas
    marcadas nos PDF; *As minhas marcações* com procura e filtro por cor;
  - Seeky IA nos livros: resumir o capítulo ou a página, explicar a selecção, perguntas de estudo e
    perguntas livres, com *Guardar como nota*;
  - Foco: Pomodoro (25 + 5, 50 + 10, 15 + 3) por disciplina, que continua enquanto usa o resto do
    Seeky e aparece na barra da janela, com o tempo de cada dia e de cada disciplina na semana.
- O instalador do Windows só é trocado quando o Java, o `Seeky.exe` ou o instalador mudam; quem o
  instalar recebe logo a versão nova pelo pacote de actualização (`entrega/windows/latest.json`).

## Seeky para Windows 5.45.0 — 2026-11-24

- **Primeira versão do Seeky para Windows (64 bits)**, com o mesmo número de versão do Android e o mesmo
  núcleo (Bíblias, referências, estudo, jogo, formato das notas, Word, IA, livros):
  - Bíblia (importar MyBible, USX, USFM, CSV/TSV, texto e EPUB; ler, procurar, copiar, ouvir);
  - Estudo bíblico (planos, leitura de hoje, sequência, decorar versículos) e Jogo da Bíblia (4 níveis);
  - Bloco de notas com pré-visualização, passagens, Word, PDF, Markdown e Seeky IA;
  - Livros (PDF, EPUB, Word, FB2, MOBI, AZW3, ODT, RTF, MHTML, CBZ, TXT) com estante e progresso;
  - Ficheiros (discos, procurar, copiar, mover, Reciclagem) e Música e vídeo com letras;
  - leitura em voz alta com as vozes do Windows; temas escuro e claro.
- Instalador por utilizador (`entrega/windows/Seeky-Setup-5.45.0-x64.exe`, com Java incluído) e
  actualizações automáticas pelo próprio programa (`entrega/windows/latest.json`).
- Ver `docs/WINDOWS.md`.

## 5.45.0 — 2026-11-23

- **Importar Bíblias com versículos agrupados**: paráfrases como *A Mensagem* juntam versículos
  (por exemplo Génesis 1:1-2 num só) e deixam o seguinte sem texto. A importação parava com
  "Versículo inválido: Génesis 1:2"; agora os versículos vazios são saltados (o texto está no
  anterior) em MyBible, CSV/TSV, USFM e texto simples. Números de livro, capítulo ou versículo
  errados e versículos demasiado longos continuam a parar a importação.
- Uma importação que ficou em "Precisa de atenção" pode ser repetida em Tarefas → Retomar
  pendentes e falhados.

## 5.44.0 — 2026-11-23

- **Pastas das aplicações (Android/data e Android/obb)** no Explorar, para o Android 11 e mais
  recentes, que as escondem de todas as aplicações mesmo com acesso a todos os ficheiros:
  - funciona com a aplicação gratuita **Shizuku** (sem root): o ecrã guia os 3 passos — instalar
    (Google Play ou GitHub), iniciar (depuração sem fios) e autorizar o Seeky — e verifica cada um;
  - navegar pelas pastas de cada aplicação (com o nome da aplicação quando o Android o mostra),
    filtrar, abrir, partilhar, copiar ficheiros ou pastas inteiras para Download/Seeky, importar
    ficheiros para lá, criar pastas, mudar o nome e apagar (com confirmação);
  - um pequeno serviço do Seeky corre dentro do Shizuku e só aceita caminhos em Android/data e
    Android/obb (verificado no Seeky e outra vez no serviço); as duas pastas em si não podem ser
    apagadas nem mudar de nome.
- Biblioteca Shizuku-API 13.1.5 (Apache 2.0) incluída em `app/libs`, com origem e SHA-256 em
  `docs/third_party.json`.

## 5.43.0 — 2026-11-23

- **Gemini 4 Hydrogen** (`gemini-4-hydrogen`, o modelo mais recente da Google) no Seeky:
  - aparece em **Ligação da IA → Modelo** como "Gemini 4 Hydrogen · mais recente" (antes do primeiro
    teste, e depois sempre que a lista da chave o tiver);
  - entra na lista de alternativas automáticas, a seguir a `gemini-3.5-flash-lite` e `gemini-3.5-flash`;
  - os modelos Gemini 4 recebem `thinkingConfig.thinkingLevel = LOW` e espaço de pelo menos 2048
    tokens, para o raciocínio não esgotar a resposta (o nível por defeito do Hydrogen é HIGH);
  - se a API recusar a definição de raciocínio (HTTP 400), o pedido repete-se uma vez sem ela;
  - se a chave não tiver quota gratuita para o modelo (HTTP 429 com "limit: 0"), o Seeky usa o
    modelo seguinte e explica: "O Gemini 4 Hydrogen não tem quota gratuita nesta chave…". Um limite
    de pedidos normal (429) continua a parar sem trocar de modelo.
- O modelo automático continua a ser `gemini-3.5-flash-lite` (mais rápido e com mais quota gratuita).

## 5.42.0 — 2026-11-23

- **IA (Gemini) a funcionar com chaves novas**: o modelo `gemini-2.5-flash-lite`, que estava fixo no
  código, já não aceita chaves criadas agora (HTTP 404). O modelo por defeito passa a
  `gemini-3.5-flash-lite`.
- O modelo deixa de estar fixo:
  - **Ligação da IA** tem um seletor "Modelo" ("Automático (recomendado)" ou um modelo concreto);
  - **Testar e guardar** pergunta à API (`GET /v1beta/models`, chave no cabeçalho) quais modelos a
    chave tem e oferece só os que fazem `generateContent` (sem voz, imagem nem embeddings);
  - se um modelo der 404 (ou 400 "não encontrado/não suportado"), o Seeky tenta o seguinte
    automaticamente (`gemini-3.5-flash-lite` → `gemini-3.5-flash` → os da lista da chave) e passa a
    usar o que funcionou;
  - mensagem clara em vez do texto em bruto da Google: "O modelo … foi descontinuado ou não está
    disponível para esta chave. O Seeky mudou para o …".
- Vale para o assistente, os resumos, a IA nas notas e a transcrição de letras.
- O relatório "Copiar erro" passa a indicar a versão real do Seeky e o modelo usado.

## 5.41.0 — 2026-11-22

- **Novos ícones nas notas**: um conjunto próprio, em dois tons (contorno com preenchimento
  suave), desenhado para o bloco de notas — lista, cartões e grelha, pastas, modelos, nova nota,
  pesquisa, desfazer/refazer, ver, Seeky IA, formatar, imagem, câmara, desenho, tarefas, passagem,
  tabela, gravar voz, ditar e data.
- O painel Aa troca os símbolos de texto (⫷ ≡ ⫸ ❝ ▬) por ícones claros para listas, alinhamento,
  recuo, citação, destaque, linha divisória e tirar a cor.
- Nos cartões, os emojis dão lugar a ícones para tarefas feitas, passagens, imagens, gravações,
  lembrete e nota bloqueada.

## 5.40.0 — 2026-11-22

- **Seeky IA nas notas** (botão ✨ no editor e no menu ⋮), com a chave Gemini do utilizador:
  resumir, corrigir o texto, organizar em tópicos, perguntas de estudo, extrair tarefas,
  passagens bíblicas relacionadas, continuar a escrever e pedido livre. Funciona na nota inteira
  ou só no texto seleccionado; mostra a resposta antes de a inserir ou substituir, pode-se
  desfazer, e as imagens e gravações da nota ficam sempre.
- **Espaçamento entre linhas** no painel Aa (Normal, 1,0, 1,15, 1,5, 2,0), guardado em cada nota
  e aplicado também na exportação para PDF e Word.
- **Bloco** no painel de selecção do leitor (PDF página a página, EPUB e Word originais e texto):
  abre o painel "Notas deste livro" com as palavras seleccionadas citadas.

## 5.39.0 — 2026-11-22

- **Bloco de notas renovado** (inspirado nas referências enviadas, adaptado ao Seeky):
  - separadores **Notas** e **Tarefas** (todas as tarefas de todas as notas, para marcar ali);
  - secções por data (Fixadas, Hoje, Ontem, 7 dias anteriores, 30 dias anteriores, meses);
  - vistas em **lista**, **cartão** e **grelha** (com fita nas fixadas e miniatura da imagem);
  - barra flutuante em baixo com pesquisa, **Modelos** e lápis para nova nota; pastas e lixo;
  - editor com voltar, desfazer/refazer, ver/editar e menu ⋮; data, pasta, livro e lembrete à vista;
  - barra de ferramentas flutuante: formatar (Aa), imagem, câmara, desenho, tarefa, passagem,
    tabela, gravar voz, ditar e data.
- **Texto rico**: títulos H1–H4, negrito, itálico, sublinhado, riscado, destaque, 6 cores,
  alinhar à esquerda/centro/direita, recuo, listas numeradas e com marcas, tarefas, citações,
  linhas divisórias e tabelas — formatado enquanto escreve.
- **Imagens, desenhos e voz** dentro das notas (galeria, câmara, desenho à mão com cores e
  borracha, gravação de áudio que toca na leitura).
- Menu ⋮: fixar, **bloquear** (impressão digital/PIN do telefone), **fundo** (papel, linhas,
  quadriculado, pontos, amarelo, lilás, céu, menta, noite), **lembrete** com notificação,
  **adicionar ao ecrã inicial**, mover para pasta, ligar a livro ou módulo, etiquetas.
- **Exportar e partilhar** como **PDF** e **Word (.docx)** — com títulos, cores, listas,
  tabelas e imagens —, além de Markdown e texto.
- **Notas dentro dos livros**: no leitor, a ferramenta **Notas** abre um painel para escrever
  sem sair do livro (com formatação rápida, página/capítulo e o texto seleccionado), mostra as
  notas desse livro e acrescenta a uma nota existente; na estante, ⋮ do livro → "Notas do livro"
  e "Escrever uma nota sobre o livro"; no Bloco de notas, as notas aparecem com o nome do livro.
- Jogo da Bíblia: as etiquetas "Passagem · livro" e "Referência · passagem" já não mostram um
  símbolo estranho no lugar da seta.

## 5.38.0 — 2026-11-22

- **Jogo da Bíblia renovado**:
  - 60 segundos por pergunta em todos os níveis; a dificuldade está no conteúdo;
  - Médio passa a ter o conteúdo do antigo Difícil (qualquer versículo, livro e capítulo,
    respostas escritas ou faladas);
  - Difícil: completar passagens (escolha da palavra), "quem disse?", ordem dos acontecimentos
    bíblicos e perguntas que pedem raciocínio, sempre com explicação e referência;
  - novo nível **Lendário** (300 pontos): perguntas para meditar — tipologia (serpente de
    bronze, cordeiro pascal), citações do Antigo no Novo Testamento, Paulo e Tiago sobre a fé,
    nova aliança —, escrever a palavra que falta e "o último" de acontecimentos próximos.
- **Bloco de notas** (novo):
  - lista com procura, filtros (fixadas, tarefas, com passagens, ligadas a livros, pastas),
    ordenação, cores e fixar; lixo com restaurar;
  - editor com gravação automática, desfazer/refazer, negrito, itálico, títulos, listas,
    tarefas, destaque, data, ditado por voz, ouvir a nota, partilhar, copiar e exportar (.md/.txt);
  - modelos: estudo bíblico (OIA), sermão, devocional, lista de tarefas e resumo de livro;
  - as passagens escritas (João 3:16, Rm 8.28, Salmo 23…) são reconhecidas: ficam tocáveis na
    leitura, aparecem em "Passagens nesta nota", podem trazer o texto da Bíblia importada para a
    nota e ser guardadas no estudo bíblico;
  - ligação a livros (abre o livro) e a módulos dos Estudos — as notas aparecem também em
    Estudos → Anotações; "Anotar" na leitura rápida de passagens e "Bloco de notas" no menu de
    selecção do leitor.

## 5.37.0 — 2026-11-22

- **Letras para todos os áudios** do leitor de música:
  - a letra é procurada sozinha ao abrir o leitor e a cada faixa nova (antes só ao abrir o
    separador Letra);
  - nomes limpos para a pesquisa (números de faixa, "Official Video", "[Lyric Video]", sites,
    sublinhados, "feat."), várias tentativas (etiquetas, "Artista - Título" e o inverso) e
    escolha segura: título, artista e duração têm de coincidir;
  - segunda fonte: Lyrics.ovh (texto simples) quando a LRCLIB não tem.
- **Transcrição com IA (Gemini)** quando não há letra — pregações, cultos, aulas, notas de voz e
  músicas sem letra na internet:
  - o som é descodificado no telefone, convertido para mono 16 kHz e enviado em partes de 6 min
    (AAC 32 kb/s, cerca de 0,25 MB por minuto; WAV se o telefone não tiver codificador AAC);
  - o Gemini escreve o que é dito ou cantado com os tempos; a letra fica sincronizada e aparece
    aos poucos, parte a parte; corre em segundo plano (Tarefas) e pausa se a quota acabar;
  - autorização pedida uma vez (Sempre automático / Só esta vez); modo Automático, Perguntar ou
    Desligado e "só em Wi-Fi" no menu da biblioteca de música; nova tentativa automática no
    máximo uma vez por dia por faixa.
- **Letras para todas as músicas** (biblioteca de música → Mais): procura todas em segundo plano
  e envia para transcrição as que faltarem (até 25 de cada vez).

## 5.36.0 — 2026-11-21

- **Estante de madeira** (inspirada no modelo enviado), agora o modo normal dos Livros:
  - prateleiras com tábuas de fundo, veios, juntas, sombras da prateleira de cima, postes laterais
    e frente da prateleira iluminada; as prateleiras vazias continuam até ao fundo do ecrã;
  - livros de pé com lombada, bloco de folhas à direita, brilho suave e sombra; capas geradas
    mostram o título mesmo nos livros estreitos; percentagem, menu ⋮ e estrela de favorito;
  - madeiras: Nogueira, Carvalho, Cerejeira, Ébano e Laca branca (Ordenar e filtrar);
  - 30 livros por página, com botões Anterior/Seguinte dentro da estante; seta ao lado de
    "Todos os livros" para escolher grupos.
- **Importar livros** (como no modelo enviado):
  - Uma pasta (com ou sem subpastas, com caminho tipo /sdcard/Livros, pastas sugeridas —
    Transferências, Documentos, WhatsApp, Telegram — e recentes, ou um navegador de pastas) ou
    Escolher ficheiros;
  - formatos a incluir, tamanho mínimo do ficheiro (20 KB por omissão), Favorito e Colecção;
  - a pasta é verificada e importada logo, em segundo plano, sem passo extra; repetidos ignorados.
- **Novos formatos de livro**, convertidos para EPUB ao importar ou ao abrir dos Ficheiros:
  FB2 (também .fbz/.fb2.zip, com capa, notas e codificações antigas), MOBI/AZW/AZW3/PRC (sem DRM,
  com compressão PalmDOC ou Huffman, imagens e capa), ODT, RTF, MHTML (páginas web guardadas) e CBZ
  (banda desenhada, uma página por imagem). Livros com DRM mostram uma mensagem clara.
  DJVU, CHM, UMD e CBR não são suportados.

## 5.35.0 — 2026-11-20

- **10 temas novos**, criados a partir das paletas enviadas pelo autor:
  - **Ardósia** (ardósia e coral, escuro), **Sálvia** (#f0efe6, #5f7e7b, #c3c1af, #405a5c),
    **Névoa** (#6E7F9A, #93B5C6, #C9CCD5, #E4D8DC, #FFE3E3), **Hortelã** (#2C6975, #68B2A0,
    #CDE0C9, #E0ECDE), **Pinheiro** (#00412E, #96BF8A, #E8EAE5), **Menta** (#40916C, #D8F3DC,
    #74C69D, #1B4332), **Petróleo** (petróleo escuro e pêssego), **Quartzo** (verde-quartzo e
    rosado), **Folha** (verde-folha claro) e **Produtivo** (azul-petróleo e laranja);
  - cada tema tem cabeçalho, cartões, raio, estilo de ícones e cores das capas próprios, e passa
    nas regras de legibilidade (texto ≥ 7:1, texto secundário ≥ 4,5:1, botões ≥ 4,5:1);
  - os tons que não eram legíveis como estão nas imagens foram ajustados (por exemplo o laranja
    do Produtivo leva texto escuro nos botões).
- **Selector de cores com miniaturas**: cada tema aparece com a sua pré-visualização (página,
  cabeçalho, cartão e botão), agrupado em Novos, Modernos, Automáticos e Clássicos.

## 5.34.0 — 2026-11-20

- **Painel de selecção junto ao texto** (inspirado no modelo enviado), em PDF, EPUB/Word
  originais e texto:
  - estilos: Destacar, Sublinhar, Riscar e Ondulado (novo), cada um com 6 cores — tons suaves
    para destacar e cores fortes para as linhas;
  - toque num estilo e depois numa cor: a marcação fica logo no livro e em As minhas
    marcações; o estilo e a cor ficam lembrados;
  - Nota, Copiar, Dicionário, Partilhar e Mais (mostra o menu completo do Seeky);
  - fica por cima das palavras seleccionadas (ou por baixo quando não há espaço) e acompanha os
    selectores; o menu do sistema deixa de se sobrepor.
- Sublinhados, riscados e ondulados com cor no PDF (desenhados na página), na vista original
  (CSS) e no texto; filtros "Ondulados" e por cor em As minhas marcações.
- **Rodapé de leitura em ecrã cheio**: bateria, hora, título e página (ex.: 341/383).

## 5.33.0 — 2026-11-20

- **Leitor renovado** (inspirado no modelo de leitor de PDF enviado), na vertical:
  - barra de título com a cor da aplicação, título maior e menu ⋮ (Ferramentas de leitura); a
    barra de estado acompanha a cor;
  - régua de páginas numa só linha, entre as setas, com o número da página (‹ régua 341/383 ›);
  - todas as ferramentas visíveis numa grelha de 2 linhas, sem deslizar: Índice, Pesquisar,
    Marcadores, Ouvir, Texto, Visualizar, Rodar, Marcações (deste livro), Nota, Partilhar, Ecrã
    cheio e Mais (Estudar com Seeky, Definições, Organizar, Ferramentas de leitura, Passagens
    bíblicas, Estudo bíblico);
  - no PDF, dois botões redondos sobre a página: ajustar (página → largura → altura) e rolagem
    vertical / página a página;
  - fundo cinzento claro à volta da página nos temas claros (escuro nos temas escuros).
- Na horizontal mantém-se a barra única compacta, com as mesmas ferramentas.

## 5.32.0 — 2026-11-20

- **As minhas marcações renovadas**:
  - cada marcação é um cartão de citação: barra e fundo suave da cor, texto em serifa na cor do
    tema (legível no tema escuro), etiqueta com o tipo e a cor, página/capítulo e data;
  - acções em cada cartão: copiar, partilhar e Abrir (no livro, no sítio exacto); toque para ver
    por completo;
  - ordenar por data (Recentes) ou agrupar por livro, com o número de marcações de cada livro;
  - filtros por tipo (só os que existem) e por cor (círculos), pesquisa por texto, nota ou livro
    sem contar acentos, com botão para limpar;
  - partilhar todas as marcações agrupadas por livro e página (botão junto à contagem).
- **Texto das marcações limpo**: o texto extraído de alguns PDF traz tabulações e caracteres
  invisíveis entre as palavras, que apareciam como falhas escuras ou blocos; passam a espaços
  simples e as palavras partidas no fim da linha ("atendi-/mento") voltam a juntar-se.
- Vista completa de uma marcação redesenhada (etiqueta, livro, citação, nota e acções).

## 5.31.0 — 2026-11-20

- **Marcações na vista original do EPUB e do Word** (incluindo "EPUB ajustado"): antes a
  selecção só mostrava "Copiar · Selecionar tudo" do sistema e não era possível marcar.
  - ao seleccionar aparece a barra de marcar (6 cores, Sublinhar, Riscar, Nota) e o menu ganha
    Destacar, Cores e mais marcas e Nota;
  - as marcas ficam guardadas por capítulo e voltam a aparecer ao reabrir, ao mudar o tamanho
    da letra ou ao ajustar o EPUB; mantêm-se mesmo quando o texto está em negrito ou numa
    ligação bíblica;
  - um toque numa marca mostra-a por completo (copiar, partilhar, mudar cor, eliminar);
  - aparecem em As minhas marcações e "Abrir no livro" volta à vista original, ao capítulo e
    às palavras marcadas.
- O menu de selecção da vista original passa a aparecer junto às palavras seleccionadas (antes
  podia ficar por cima da barra de baixo).

## 5.30.0 — 2026-11-20

- **Barra de marcar ao seleccionar**: no leitor do Seeky, ao seleccionar texto (páginas de
  texto e páginas PDF) aparece em baixo uma barra com as 6 cores, Sublinhar, Riscar e Nota.
  Um toque marca a selecção, que fica logo pintada no livro e em As minhas marcações. Antes, as
  cores estavam escondidas no menu "Cores e mais marcas" do menu de selecção.
- As marcações funcionam nos livros abertos no Seeky; noutras aplicações de leitura usa-se o
  menu dessas aplicações. Para abrir no Seeky: Ficheiros/Biblioteca, ou "Abrir com" → Seeky.

## 5.29.0 — 2026-11-20

- **Marcações com cores** no texto e nas páginas PDF:
  - seleccionar → Destacar (amarelo) ou **Cores e mais marcas**: 6 cores, sublinhar, riscar e
    nota;
  - no PDF as marcas ficam desenhadas na página (efeito de marcador nas páginas claras) e um
    toque na marca mostra-a por completo;
  - o caderno de leitura passa a aceitar as cores novas e o riscado (antes rejeitava-os como
    "Anotação inválida").
- **As minhas marcações** (Mais, página inicial e menu do leitor → Marcações deste livro):
  - todas as marcações de todos os livros, com pesquisa e filtros (destaques, sublinhados,
    riscados, notas e cada cor);
  - toque para ver por completo (copiar, partilhar, mudar cor, eliminar);
  - toque longo ou "Abrir no livro" abre o livro na página e no sítio exactos (as palavras
    ficam seleccionadas no texto);
  - partilhar todas as marcações agrupadas por livro.
- **Estudo bíblico** (novo menu):
  - sequência de dias, leitura de hoje com marcar como lido (também para quem lê na sua Bíblia
    em PDF ou papel) e "Ler" dentro do Seeky;
  - controlo semanal (capítulos por dia, cartões e jogos) com meta da semana;
  - planos: Bíblia em 1 ano, Novo Testamento em 3 meses, Evangelhos em 30 dias, Salmos e
    Provérbios em 2 meses, um capítulo por dia;
  - passagens guardadas: ler, decorar ou remover.
- **Decorar** com cartões de repetição espaçada:
  - na leitura rápida, "Decorar" cria o cartão com livro, capítulo, versículo e texto;
  - modos: escrever ou dizer o versículo (com pista das iniciais e as palavras em falta a
    vermelho), dizer o livro, ou misto;
  - Errei / Difícil / Bom / Fácil marcam a próxima revisão; aos 21 dias fica decorado.
- **Jogo da Bíblia** (novo menu fora dos livros):
  - 10 perguntas, 3 níveis (30, 25 e 20 s), pontos com bónus de tempo e de sequência;
  - passagem → livro, referência → passagem, livro e capítulo, resposta escrita ou falada,
    histórias, ordem dos livros, grupos, autores, capítulos e factos;
  - ajuda 50/50, responder por voz (nome do livro ou letra);
  - resultado com estrelas e revisão das respostas; guardar o nome no Recorde (10 melhores por
    nível);
  - sem Bíblia importada, joga com histórias, livros e factos.
- A leitura rápida ganhou "Decorar" e, no capítulo inteiro, "Marcar como lido".

## 5.28.0 — 2026-11-20

- **Passagens bíblicas reconhecidas como se escrevem em português** (`BibleReferences` reescrito):
  - capítulo e versículo com dois pontos, ponto ou vírgula: `Jo 3:16`, `Isaías 3.1-7, 12`,
    `Jo 3,16-18.20`;
  - intervalos, listas, vários capítulos (`Is 3.1-4.2`, `Is 3.1-7, 12.3`, `Mt 5:3-12; 6:1`),
    "e seguintes" (`2Tm 3.16s`), meio versículo (`Gn 1.1a`);
  - capítulos inteiros (`Salmo 23`, `Isaías 53-55`) e livros de um só capítulo (`Judas 3`);
  - texto de OCR sem espaço (`Isaías3.1`) e quebras de linha de PDF entre livro e capítulo;
  - limites de capítulos e versículos por livro evitam falsos positivos ("Os 3,5 milhões",
    "na 2.1 secção", "Ne 2.3.1", "João 3 vezes", "Na 2,3 g");
  - a leitura em voz alta passa a dizer também "Isaías capítulo 3, versículos 1 a 7 e 12";
  - mais rápido do que o reconhecedor anterior.
- **Tocar na referência em todos os formatos**:
  - PDF: as referências da página ficam sublinhadas e abrem com um toque (o resto da página
    continua a mostrar/esconder a barra); um botão "N passagens bíblicas" lista as da página,
    também em páginas digitalizadas depois do OCR;
  - Word (vista original) e EPUB: as referências ficam ligadas mesmo quando o livro e o
    capítulo estão em formatações diferentes;
  - texto (TXT, Word/EPUB em texto, página PDF em texto, OCR) e o texto do digitalizador;
  - seleccionar um texto → "Abrir passagem bíblica" (PDF e texto).
- **Leitura rápida da passagem**, por cima do livro:
  - versões importadas em botões (a escolhida fica lembrada);
  - Copiar (com referência e versão), Partilhar, Ouvir, Guardar, A−/A+;
  - Capítulo inteiro com a passagem destacada e capítulo anterior/seguinte;
  - Comparar versões lado a lado;
  - sem Bíblia importada: Descarregar uma Bíblia, Importar ficheiro ou Copiar referência.
- **Passagens guardadas** em Consultar passagem → Guardadas, em Ferramentas → Bíblias e no menu
  do leitor; o leitor também permite desactivar as ligações bíblicas.
- Consulta escrita mais tolerante: `is 53`, `isaias 3.1-7, 12`.

## 5.27.0 — 2026-11-20

- **Leitor de música reorganizado** (`MediaActivity` reescrito):
  - lugares fixos: cabeçalho (voltar · "A reproduzir" e "Faixa N de M" · Mais) e separadores
    Capa · Letra · Fila (a fila passa a estar no próprio ecrã);
  - título, artista e favorita (coração);
  - controlos na ordem habitual: aleatório · anterior · reproduzir · seguinte · repetir (com "1"
    em repetir uma);
  - barra de acções com nome: Equalizador · Velocidade · Temporizador · Partilhar;
  - menu Mais por secções: Reprodução (−10 s, +10 s, temporizador, velocidade, capítulos),
    Esta faixa (favorita, letra, fila, partilhar, detalhes, abrir fora) e Biblioteca
    (biblioteca, equalizador, parar).
- **Ícones**: anterior/seguinte cheios, coração, letra, fila, temporizador, rodar ecrã, ajuste,
  colar; o mini-leitor usava setas e o botão Aleatório usava o ícone de repetir — corrigido.
- **Letras**:
  - Procurar online (pesquisa LRCLIB editável, com lista de resultados sincronizados ou em
    texto; o escolhido aplica-se logo);
  - Google: abre a pesquisa e, ao voltar, a letra copiada é aplicada automaticamente (ignora
    endereços e textos curtos);
  - Colar, Copiar (toque longo copia uma linha), Editar ou Remover, tamanho do texto A−/A+,
    partilhar a letra.
- **Vídeo**:
  - ecrã inteiro com controlos que se escondem sozinhos;
  - rodar o ecrã (automático, horizontal, vertical) e rodar a imagem 90° (vídeos gravados de
    lado);
  - ajuste Ajustar / Preencher / Esticar; velocidade, fotograma e partilhar;
  - rodar o telefone já não reinicia o ecrã.
- **Biblioteca de música e vídeo**: novo separador Início com:
  - adicionadas recentemente;
  - mais ouvidas Hoje / Esta semana / Este mês / Sempre (histórico de reproduções, com o
    número de vezes);
  - ouvidas recentemente e favoritas, cada uma com "Ver todas".
- `Media5270Test` (4 testes); testes da 5.26 actualizados.

## 5.26.0 — 2026-11-20

- **Aviso de novas versões** (`UpdateJob`): uma tarefa em segundo plano (de 6 em 6 horas, só
  com rede) mostra uma notificação quando sai uma versão nova, uma vez por versão. Toque para
  actualizar. Ligar e desligar em Mais → Actualizações.
- **Leitor de música** (`LibraryActivity`, `MediaLibrary`, Mais → Multimédia → Música):
  - procura automática no telefone (MediaStore, memória interna e cartão SD; ao abrir, no
    máximo de 12 em 12 horas); adicionar pasta (com subpastas) e adicionar músicas soltas;
  - separadores Faixas, Artistas, Álbuns, Géneros, Anos, Pastas, Favoritas, Recentes e Mais
    ouvidas, com pesquisa, ordenação e entrada em cada artista ou álbum;
  - tocar tudo e aleatório; tocar a seguir e adicionar à fila; partilhar, detalhes e remover;
  - mini-leitor no fundo do ecrã.
- **Leitor de vídeo**: a mesma biblioteca para vídeos (pastas, recentes, anos, favoritos, mais
  vistos), com miniaturas.
- **Fila de reprodução** (`MediaQueue`): faixa anterior e seguinte (no leitor, na notificação e
  nos auscultadores), aleatório, repetir (desligado, tudo, uma) e lista da fila; passa sozinha
  à faixa seguinte.
- **Equalizador ao estilo Poweramp** (`EqualizerActivity`, `AudioEffects`):
  - 10 bandas de 31 Hz a 16 kHz (±15 dB) com curva de resposta e pré-amplificação
    (`DynamicsProcessing` no Android 9+; equalizador do aparelho no Android 8);
  - 15 predefinições, incluindo Gospel, Voz falada e Kizomba, e predefinições do utilizador;
  - botões rotativos de graves, agudos, virtualização e volume extra; volume do sistema,
    balanço e limitador.
- **Letras** (`Lyrics`), no leitor (botão Aa):
  - procura pela ordem: letra guardada, ficheiro .lrc ao lado da música, letra incorporada
    (ID3, FLAC, M4A) e LRCLIB na internet (envia só título, artista, álbum e duração; pode
    desligar-se);
  - letras sincronizadas que se destacam e avançam com a música; tocar numa linha salta para
    esse momento; colar ou editar a letra.
- `Media5260Test` (11 testes).

## 5.25.0 — 2026-11-20

- **Editor de fotografias** (`PhotoEditorActivity`, `PhotoEdit`), a partir do visualizador de
  imagens (Editar):
  - Recortar: proporções Livre, Original, 1:1, 4:3, 3:4, 16:9 e 9:16, com grelha;
  - endireitar ±45° com zoom automático (sem cantos vazios), perspectiva vertical e horizontal;
  - rodar e espelhar;
  - 12 filtros com intensidade;
  - 10 ajustes (brilho, contraste, saturação, calor, matiz, realces, sombras, nitidez, vinheta,
    grão) e Automático;
  - desenho com pincel e marcador; texto com cor, tamanho e fundo, que se arrasta;
  - desfazer e refazer; manter premido mostra o original;
  - guardar como cópia (ao lado do original ou em Imagens/Seeky), substituir o original (com
    confirmação) ou partilhar. Até 3200 px, com nova tentativa mais pequena se faltar memória.
- **Partilhar nos leitores** (`ShareTools`):
  - foto aberta: Partilhar e Abrir noutra aplicação;
  - música: botão no cabeçalho, com "o que estou a ouvir" em texto;
  - vídeo: também o fotograma actual;
  - documentos: botão na barra do leitor; nos PDF, também a página actual como imagem; texto
    seleccionado com Partilhar selecção.
- Editor e digitalizador aclaram a cor de destaque nos temas claros, para se ler no fundo escuro.
- `PhotoEditor5250Test` (6 testes); `Viewers5190Test` verifica os novos botões.

## 5.24.0 — 2026-11-20

- **Bíblias para descarregar** (`BibleCatalog`): catálogo do eBible.org com mais de 1500
  traduções em mais de 1200 línguas (incluindo português — Bíblia Livre, Bíblia Portuguesa
  Mundial, Nova Bíblia Viva — e línguas de Moçambique), pesquisa por nome ou língua, licença e
  conteúdo (Bíblia completa, NT…) de cada versão. O ZIP USFM é juntado num só ficheiro sem notas,
  referências cruzadas nem atributos Strong e entra pela importação de Bíblias existente
  (servido pelo `ScanProvider`, só leitura). Testado com a Bíblia Livre real: 66 livros e
  31 102 versículos. Versões com direitos de autor continuam a importar-se do ficheiro do
  utilizador (MyBible, USX, USFM).
- **Digitalizador renovado** (`ScanActivity`, `ScanFilters`): três passos (Recortar, Melhorar,
  Páginas); detecção da folha com três candidatos (clara, escura, cor diferente da mesa); lupa
  ao arrastar os cantos; efeitos com miniaturas (Documento sem sombras, Melhorar, Sem sombras,
  Cinzento, Preto e branco, Vívido, Original); brilho, contraste e nitidez; rotação; várias
  fotos da galeria de uma vez; reordenar, duplicar e apagar páginas; exportar PDF (A4, Carta ou
  tamanho da foto) ou JPG em três qualidades, guardar e partilhar, e extrair texto por OCR. O
  botão Flash deixa de aparecer por cima.
- **Mapa do armazenamento renovado** (`StorageMap`, `UiRows`): resumo do telefone (usado, livre,
  total), espaço por tipo com barra colorida, volumes com nomes (Memória interna, Cartão SD),
  pastas maiores com barras, ficheiros grandes e antigos com ícone, tamanho, idade e pasta
  abreviada; "Analisar o arquivo" abre este mapa. Estatísticas de leitura e Pomodoro usam as
  mesmas linhas com barras.
- `Features5240Test` (11 testes).

## 5.23.0 — 2026-11-20

- **Actualização sem erro de assinatura** (`AppUpdates.verifyPackage`): no Android 9–12 o
  certificado de um APK descarregado só é devolvido quando se pede também `GET_SIGNATURES`;
  pedir apenas `GET_SIGNING_CERTIFICATES` dava uma lista vazia e a actualização era recusada
  como "não assinada". O certificado é agora lido por três vias (SigningInfo, Signature[] e
  assinatura v1 do JAR); se nenhuma funcionar, decide o instalador do Android, que recusa
  sempre outra chave. O APK é assinado com v1 + v2 + v3 (`tools/sign_release.sh` repete a assinatura com o apksigner). A mensagem de chave
  diferente mostra as impressões digitais. **Quem tem a 5.22 instala esta versão uma vez à mão;
  a partir daí, as actualizações dentro da aplicação funcionam.**
- **Transferir por Wi-Fi** (`WifiTransfer`): servidor local na porta 8080 com código de 6
  dígitos, sessão HttpOnly/SameSite=Strict, bloqueio após 5 códigos errados e desligar após 20,
  envios com cabeçalho próprio, caminhos confinados à pasta partilhada, desliga-se ao fechar ou
  após 15 min sem uso.
- **Ferramentas de PDF** (`PdfTools`): juntar, extrair páginas, rodar, comprimir imagens e fotos
  para PDF (A4, rotação EXIF); também no menu de cada PDF.
- **Digitalizar documento** (`ScanActivity`, `ScanProvider`): câmara ou galeria, detecção
  automática da folha (Otsu + maior região clara), cantos ajustáveis, correcção de perspectiva,
  filtros Documento/Cores/Original e várias páginas num PDF.
- **Mapa do armazenamento** (`StorageMap`): pastas por tamanho com barras e navegação, e
  ficheiros com mais de 50 MB sem alterações há 6 meses (para a lixeira com confirmação).
- **Pasta privada** (`PrivateFolder`, `Auth`): ficheiros na área interna do Seeky, abertos só
  com impressão digital, rosto, PIN ou padrão; restaurar, abrir ou apagar.
- **Estatísticas e metas de leitura** (`ReadingStats`): tempo por dia, dias seguidos, semana,
  mês, livros com mais tempo, meta diária e lembrete.
- **Dicionário e tradução** (`WordLookup`) na selecção do leitor (texto e PDF), com Vocabulário
  e cartões de revisão.
- **Anotações**: exportar para PDF e criar cartões de revisão a partir de destaques e notas
  (`AnnotationTools`).
- **Bibliotecas gratuitas** (`OpenLibraries`): Project Gutenberg e catálogos OPDS (incluindo
  Calibre na rede local); os livros entram directamente na biblioteca.
- **Provas e trabalhos** (`StudyAgenda`) com contagem decrescente e lembretes; **Pomodoro**
  (`Pomodoro`) sobre o temporizador de estudo, com o tempo por disciplina.
- **Tema Horário** (Areia de dia, Floresta à noite), **widget Hoje** (`TodayWidget`) e
  **atalhos do ícone** (`AppShortcuts`). Audiolivro: já existia em Ler em voz alta → Livro inteiro.
- `Features5230Test` (18 testes).

## 5.22.1 — 2026-11-20

- **Títulos em negrito** em todos os temas (pedido do autor): Areia e Floresta em serifa negrito;
  Aurora, Ouro, Néon, Vidro, Carvão e Ciano em sans-serif negrito (deixam de usar as versões
  finas/médias); Gelo mantém a condensada negrito. Inclui o valor do armazenamento e os títulos
  das capas geradas. `BoldTitles5221Test`; 392 testes Robolectric passam.

## 5.22.0 — 2026-11-19

- **Categorias certas** (`Rules.category`, regras v2): vídeos reconhecidos pela extensão (mkv,
  avi, webm, 3gp…), PDF e APK também pelo MIME, mais arquivos (zst, iso, cab…), APKs (apkm) e
  documentos (rtf, ods, odp, mobi, azw3, fb2, djvu, usx, srt…). O catálogo existente é
  reclassificado uma vez, em segundo plano. `CategoryRulesTest` (36 verificações).
- **Limpeza** (`StorageCleaner`, Mais → Armazenamento e limpeza): cache do Seeky (preserva o
  que está em uso), miniaturas da galeria, APKs duplicados (mesmo pacote e versão) ou já
  instalados — enviados para a lixeira com confirmação —, ficheiros duplicados e atalhos do
  Android para libertar espaço e para a cache de outras aplicações.
- **Widget "Seeky"** (`SeekyWidget`): barra de pesquisa e atalhos para PDF, Imagens, Vídeos,
  Áudio e Limpeza, nas cores do tema; volta a pintar-se ao mudar de tema. "Widget no ecrã
  inicial" permite escolher entre este e o de continuar leitura.
- A verificação automática de actualizações não corre quando o Seeky não consegue ler a própria
  versão (evita oferecer uma "actualização" sem termo de comparação).
- `Cleanup5220Test`; 390 testes Robolectric passam.

## 5.21.1 — 2026-11-19

- **Cabeçalho sem barra** (`AppPalette.bare`) em Areia, Floresta, Néon, Vidro e Gelo: só o
  logótipo, a legenda e os botões sobre o fundo, na cor do texto do tema; barra de estado na
  cor do fundo. Aurora, Ouro, Carvão e Ciano mantêm a barra.
- **Hierarquia e alinhamento**: margem única (16 dp) para logótipo, títulos, contagens e
  cartões; títulos de página 24 sp, secções 20 sp com subtítulo 13 sp e espaçamento fixo;
  legendas em maiúsculas espaçadas (O SEU ARQUIVO, ARMAZENAMENTO, N LIVROS); cartão de
  armazenamento alinhado à esquerda com valor 26 sp em escrita normal.
- Retirados efeitos que cortavam o fundo (Vidro) e tapavam texto (Aurora/Ouro).

## 5.21.0 — 2026-11-19

Design por tema, a partir das novas referências do autor.

- **9 temas modernos** (`AppPalette.MODERN`): Areia, Floresta, Aurora, Ouro, Néon, Vidro, Gelo,
  Carvão, Ciano — cada um com `style`, cor secundária, raio dos cartões e estilo de ícone
  (quadrado tingido, contorno, sem caixa, círculo). Selector de cores com descrição de cada tema.
- **`ThemeStyle`**: tipografia dos títulos por tema (serifa, maiúsculas espaçadas finas,
  condensada, média com brilho néon), caixas dos ícones, textura de papel (ruído em cache),
  quadrados inclinados, grelha em perspectiva, traço néon e brilho radial.
- **`BrandSurface`**: cabeçalhos, cartão de destaque e fundos próprios por tema (cartões
  empilhados com papel, grelha + linha néon, brilho violeta, padrão de quadrados, círculos).
  Corrigido o alfa herdado da sombra que deixava o bloco translúcido.
- **`BookCoverArt`**: capas geradas por tema (editorial, rótulo empilhado em papel, moldura
  néon, vidro, minimalista, quadrados, degradê); título e autor fora da zona do menu e do selo.
- `Modern5200Test` captura Início e Livros nos 9 temas e verifica o contraste de todos.

## 5.20.1 — 2026-11-19

- **Actualizações dentro da aplicação** (`AppUpdates`): ao abrir, no máximo uma vez por dia, o
  Seeky lê `entrega/latest.json` no ramo `main` do GitHub e, se houver versão mais recente,
  oferece "Actualizar agora". Descarga só por HTTPS de anfitriões do GitHub; o APK só chega ao
  instalador se o tamanho e o SHA-256 baterem certo e se for o mesmo pacote, mais recente e
  assinado com o mesmo certificado instalado. "Mais tarde" adia 3 dias; verificação automática
  pode ser desligada em Mais → Actualizações.
- `tools/publish_update.py` publica uma versão (APK + `latest.json` + SHA256SUMS).
- `Updates5201Test`; 387 testes Robolectric passam.

## 5.20.0 — 2026-11-19

Visual moderno, a partir das referências enviadas pelo autor.

- **Temas Areia, Floresta e Carvão** (`AppPalette.modern`): Areia é a nova predefinição
  (quem usava o antigo "Claro" passa uma vez para Areia; os temas clássicos mantêm-se);
  "Sistema" alterna entre Areia e Floresta. Contraste verificado (texto ≥ 7:1, secundário ≥ 4,5:1).
- **Cabeçalhos limpos** (`BrandSurface.modern`): bloco de cor com cantos arredondados, sem ondas.
- **Tipografia** (`AppFonts`): títulos em serifa (Noto Serif) nos temas modernos.
- **Ícones**: traço mais fino; categorias do Início em cartões com ícones de linha; ícones
  dos painéis seguem a cor do tema.
- **Menus** (`UiDialog`): ícone próprio por opção (~90 palavras-chave), cartões com contorno e
  seta; listas de escolha sem ícone.
- **Capas geradas** (`BookCoverArt`) para livros sem imagem: tom natural por título, título em
  serifa, moldura e autor; inicial nas capas pequenas (sem sobrepor o selo de progresso).
- Ícones novos: olho, movimento, alfinete, ponto, tarefas, importar, colecções, widget, escudo,
  ajustes, dicionário, caderno.
- `Modern5200Test` com capturas dos ecrãs nos três temas.

## 5.19.2 — 2026-11-19

- **Logótipo original reposto** como ícone do Seeky e do Seeky Flash (pedido do autor);
  o ícone adaptativo da 5.19.1 foi retirado. O atalho das Definições Rápidas mantém um
  ícone monocromático, como o Android exige.
- **Ícones dentro da aplicação**: Ferramentas e ecrãs de trabalho com o ícone de cada
  funcionalidade num quadrado arredondado tingido (estilo do painel Mais), texto centrado,
  seta "›" e botão de voltar com ícone em vez de "‹". Ícones próprios para Tarefas,
  Importação, Colecções, Motores de voz, Widget, Desempenho, Dicionário, Armazenamento,
  Caderno PDF, Cópia, Licenças e Formato.
- Versão 5.19.2 (5004302).

## 5.19.1 — 2026-11-19

- Ícone adaptativo experimental (retirado na 5.19.2 a pedido do autor); ícone monocromático
  para o atalho das Definições Rápidas.
- **Leitor de música/vídeo** redesenhado: capa e metadados incorporados (título, artista, álbum),
  fundo tingido pela cor da capa, controlos com ícones (recuar/avançar 10 s, reproduzir circular),
  velocidade, repetir, temporizador de sono, capítulos e tempo restante.
- **Visualizador de imagens**: fundo escuro, descodificação até 3584 px conforme a memória,
  detalhes (formato, píxeis, megapíxeis, tamanho), controlos com ícones e partilha.
- **Vozes**: 15 idiomas na leitura em voz alta, frase de amostra em cada um, vozes da mesma
  região numeradas ("Voz 1", "Voz 2"…). Etiqueta "TTS" passa a "Ouvir".
- Versão 5.19.1 (5004301), assinada com a chave do autor.

## 5.19.0 — 2026-11-19

### Novas funcionalidades
- **Bloqueio da aplicação** (Mais → Bloqueio da aplicação): impressão digital, rosto, PIN ou
  padrão do Android, sem o Seeky guardar códigos. Pede autenticação ao abrir e ao voltar
  após 30 s, 1, 5 ou 15 min em segundo plano; protege também o painel do botão Flash e oculta
  a pré-visualização nas aplicações recentes (Android 13+).
- **Cópia automática** (Mais → Cópia automática): estudos, notas, marcadores, leitura e
  preferências guardados diária ou semanalmente numa pasta à escolha (cartão SD, Download,
  Google Drive…), mantendo as últimas 3 cópias automáticas. "Fazer cópia agora" com
  resultado nas notificações.
- **Tom de voz** ajustável em Ler em voz alta, aplicado à leitura, amostras e gravação WAV.
- **Novidades**: painel mostrado uma vez após a actualização e disponível em Mais.
- A versão de depuração chama-se **"Seeky (teste)"** para não se confundir com a instalada.
- **Botão Flash recolhe-se sozinho**: após 10 s sem uso fica meio escondido na margem, com a
  lupa deslocada para a parte visível e ligeiramente translúcido. Ligado por omissão; o tempo
  (3–30 s) e a posição continuam ajustáveis em Ícones e botão Flash.
- **Vozes naturais do Google** substituem o módulo Seeky Vozes Naturais, que foi retirado
  (ponte `voicebridge`, permissão e testes). O ecrã "Vozes naturais do Google" escolhe entre
  online (mais naturais) e offline, baixa as vozes e ajuda a remover o módulo antigo. Quem
  usava o módulo passa automaticamente para as vozes online do Google.
- **APK assinado no GitHub Actions** quando os segredos da chave estão configurados.


### Segurança
- **Recepção de ficheiros (corrigido).** A actividade de partilha/abertura é exportada e
  aceitava URIs `file://` da área privada da aplicação e URIs `content://` dos providers
  internos do Seeky. Uma aplicação maliciosa podia levar o Seeky a copiar bases de dados,
  preferências ou materiais privados para a biblioteca ou para uma pasta pública ("confused
  deputy"). Novo `IncomingUris` recusa ambos; `ImportWork` recusa `file://` fora do
  armazenamento autorizado.
- **Lançador exportado.** O pedido de extracção (`archive_uri`) só é aceite quando o Intent
  foi assinado pelo próprio Seeky (token secreto por aparelho, comparação em tempo constante).
- **Transferência entre aparelhos (Android 12+).** `allowBackup="false"` não a impedia;
  `data_extraction_rules` exclui os cofres cifrados e o token interno, e desactiva a cópia
  na nuvem.

### Voz
- `SpeechNormalizer`: abreviaturas lidas por extenso (pt/en), numerais romanos de
  capítulos/partes/séculos em árabes, URLs lidos pelo domínio, pontos-guia de índices,
  marcadores, pontuação repetida, títulos em MAIÚSCULAS, `%`, `§`, `°C`. O destaque no ecrã
  continua alinhado com o original e o dicionário pessoal tem prioridade.
- Selecção automática da variante regional em empate de qualidade: Moçambique, Angola e
  restantes países lusófonos africanos → pt-PT (e en-GB); Brasil → pt-BR.

### Flash e aparência
- Botão Flash com resposta física: encolhe ao premir, levanta com anel ao arrastar, mola ao
  soltar, vibrações curtas; lançamento rápido escolhe a margem; toque longo abre os ajustes.
- Mosaico "Seeky Flash" das Definições Rápidas reflecte o estado real e liga/desliga o botão.
- Novo tema **Sistema** que segue o modo claro/escuro do Android em tempo real.

### Estrutura
- Projecto Android na raiz do repositório; scripts em `tools/`; documentação histórica em
  `docs/historico/`.
- Build Gradle funcional (AGP 8.13, wrapper 8.14.3); versão e identidade numa só fonte
  (`app/build.gradle`), partilhada pelo build offline.
- CI no GitHub Actions: compilação e testes do núcleo.

## 5.18.0 e anteriores

Ver `docs/historico/` e `docs/validacao/5.18.0/`.
