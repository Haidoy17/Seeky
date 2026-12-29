package mz.bam.seeky.android;

import android.content.SharedPreferences;
import android.content.pm.PackageInfo;

/** Painel "Novidades": aparece uma vez depois de cada actualização e fica em Mais. */
final class WhatsNew {
    static final String KEY = "whats_new_seen", OFFER = "bible_offer";

    private WhatsNew() {}

    /** Mostra as novidades na primeira abertura após uma actualização (nunca numa instalação nova). */
    static void maybeShow(MainActivity a) {
        SharedPreferences p = a.prefs;
        if (MainActivity.VERSION.equals(p.getString(KEY, ""))) { if (p.getBoolean(OFFER, false)) firstBible(a); return; }
        boolean updated = true;
        try {
            PackageInfo info = a.getPackageManager().getPackageInfo(a.getPackageName(), 0);
            updated = info.lastUpdateTime > info.firstInstallTime;
        } catch (Exception ignored) {}
        p.edit().putString(KEY, MainActivity.VERSION).apply();
        if (!updated) { p.edit().putBoolean(OFFER, true).apply(); firstBible(a); return; }
        a.handler.postDelayed(() -> { if (!a.isFinishing() && !a.dead) show(a); }, 700);
    }

    /**
     * Instalação nova: oferece uma vez as Bíblias livres, se ainda não houver nenhuma. Nunca por cima de outra
     * janela (autorizações, painéis): nesse caso fica para a abertura seguinte.
     */
    static void firstBible(MainActivity a) {
        PlusUi.run(a, () -> {
            boolean none;
            try (PlusStore db = new PlusStore(a)) { none = db.rows("bible_sources", null, null, null, 1).isEmpty(); }
            if (!none) { a.prefs.edit().remove(OFFER).apply(); return; }
            a.handler.postDelayed(() -> {
                java.util.Set<UiPanel> panels = UiPanel.open.get(a);
                if (a.isFinishing() || a.dead || !a.hasWindowFocus() || (panels != null && !panels.isEmpty())) return;
                a.prefs.edit().remove(OFFER).apply();
                BibleCatalog.featured(a);
            }, 700);
        });
    }

    static void show(MainActivity a) {
        UiPanel panel = new UiPanel(a, "Novidades da 5.98", "Toque numa novidade para a experimentar", "star");
        panel.section("Nesta versão");
        panel.action("scan", "Digitalizador em vidro líquido", "Barras, botões e painel de exportar em vidro; as páginas ficam inteiras dentro da moldura, com o número e o efeito por baixo", false, () -> ScanActivity.open(a));
        panel.section("Da 5.97");
        panel.action("dictionary", "Dicionários bíblicos", "Importe dicionários MyBible e procure uma palavra em todos ao mesmo tempo, sem internet", false, () -> ToolsActivity.open(a, "dictionaries"));
        panel.action("add", "Comentários e dicionários de uma vez", "Escolha vários ficheiros MyBible juntos, até misturados com Bíblias; o Seeky põe cada um no seu lugar", false, () -> a.startActivity(new android.content.Intent(a, ToolsActivity.class).putExtra("page", "home").putExtra("pick_modules", true)));
        panel.action("course", "Estudar um versículo", "Na Bíblia, toque num versículo e em Estudar: vê o que dizem todos os seus comentários e as palavras que estão nos dicionários", false, () -> BibleReaderActivity.open(a, null, 0, 0));
        panel.section("Da 5.96");
        panel.action("book", "Bíblias livres num toque", "Bíblias em português com licença livre, prontas a descarregar e a ler sem internet", false, () -> BibleCatalog.featured(a));
        panel.action("add", "Importar várias Bíblias", "Escolha todos os seus ficheiros MyBible de uma vez; cada Bíblia fica com o nome do ficheiro", false, () -> BibleCatalog.several(a));
        panel.section("Da 5.95");
        panel.action("flash", "Recentes sem ficheiros ocultos", "O Flash já não mostra nos Recentes o que está em pastas ocultas, como .Shared e .Statuses; ao pesquisar pelo nome continuam a aparecer", false, () -> FlashSettings.open(a));
        panel.section("Da 5.94");
        panel.action("flash", "Flash sem rectângulos", "Os resultados assentam directamente no vidro e saiu a moldura ténue que se via por dentro do painel", false, () -> FlashSettings.open(a));
        panel.section("Da 5.93");
        panel.action("audio", "As músicas voltam a tocar", "Tocar numa música da lista volta a reproduzi-la; na 5.92 o botão ⋮ ficava com o toque da linha inteira", false, () -> LibraryActivity.open(a, MediaLibrary.AUDIO));
        panel.action("grid", "Sem rectângulos", "Menus, livros, pastas, ficheiros e Estudos assentam directamente no fundo; os botões são cápsulas de vidro sem contorno", false, () -> a.navigate("Explorar"));
        panel.action("folder", "Listas alinhadas", "Pastas e ficheiros começam no mesmo sítio e o visto, agora redondo, passou para o fim da linha", false, () -> a.navigate("Explorar"));
        panel.section("Da 5.92");
        panel.action("audio", "Leitor sem molduras", "Capa, Letra e Fila, os comandos e as opções assentam directamente no fundo; saiu a frase da reprodução em segundo plano", false, () -> LibraryActivity.open(a, MediaLibrary.AUDIO));
        panel.action("search", "Pesquisa mais limpa", "Só a lupa e um fio fino que mostra onde tocar, em todos os ecrãs", false, () -> a.goSearch("", "Tudo"));
        panel.action("locate", "Voltar à que está a tocar", "Um botão leva-o à música que toca, mesmo noutro separador ou pesquisa; e os ⋮ de cada faixa abrem sempre", false, () -> LibraryActivity.open(a, MediaLibrary.AUDIO));
        panel.section("Da 5.91");
        panel.action("lyrics", "A letra acompanha a música", "Sem cartão: o verso cantado acende e o seguinte entra quando ele termina. Se a letra não traz tempos, toque no verso que está a ouvir para acertar o ritmo. Procurar, transcrever e colar estão no botão ⋮", false, () -> LibraryActivity.open(a, MediaLibrary.AUDIO));
        panel.action("video", "Vídeo deitado sem cortes", "Os botões ajustam-se ao espaço que existe, o de reproduzir é mais pequeno e as sombras quadradas saíram", false, () -> LibraryActivity.open(a, MediaLibrary.VIDEO));
        panel.action("book", "Livros com desenho novo", "Estante de vidro na cor do tema, com o título e o progresso por baixo de cada livro, e o cartão Continuar a ler no topo. Estante, Grelha e Lista mudam num toque", false, () -> a.navigate("Livros"));
        panel.action("contents", "Leitor com uma só barra", "Índice, Pesquisar, Ouvir, Texto e Notas numa cápsula de vidro; o resto abre em Mais. A página fica com mais espaço e sem botões por cima", false, () -> a.navigate("Livros"));
        panel.action("audio", "Notificação com capa e nome legível", "A música e o vídeo mostram a capa ou uma imagem do vídeo, um nome fácil de ler e botões próprios na área de notificações e no ecrã bloqueado", false, () -> LibraryActivity.open(a, MediaLibrary.VIDEO));
        panel.action("viewlist", "Listas de ficheiros mais limpas", "A Lista mostra só o nome e o tamanho. O caminho da pasta aparece apenas em Detalhes", false, () -> a.goSearch("", "Tudo"));
        panel.section("Da 5.90");
        panel.action("rotate", "Arrumado em qualquer telemóvel", "A hora, a rede e os botões do telemóvel já não ficam tapados, e o teclado não esconde o que escreve. Com o telemóvel deitado, os comandos do vídeo e da música aparecem inteiros", false, () -> LibraryActivity.open(a, MediaLibrary.VIDEO));
        panel.action("note", "Tabelas a sério nas notas", "A tabela vê-se como tabela enquanto escreve. Toque nela para preencher as células e juntar ou tirar linhas e colunas. As barras e o painel de formatação ficaram mais finos", false, () -> NotepadActivity.open(a));
        panel.action("palette", "Mais suave e mais leve", "O cabeçalho ficou só com o logótipo e as acções, sem o rectângulo de cor. O Início mostra só o espaço utilizado e livre, os ícones têm uma cor mais suave, acabaram as sombras quadradas e há menos trabalho para os telemóveis modestos", false, () -> ThemeSettings.show(a));
        panel.section("Da 5.89");
        panel.action("flash", "Seeky Flash em vidro, mais pequeno", "O painel do botão Flash ficou mais compacto: a pesquisa em cima, categorias e modos em barras de vidro com a lente, e linhas mais finas. A Passagem continua a um toque, mesmo com o teclado aberto", false, () -> FlashSettings.show(a));
        panel.action("share", "Opções em cada resultado do Flash", "Mantenha premido um resultado, ou toque em ⋮, para Enviar, Mostrar na pasta (o ficheiro aparece com contorno), Abrir com outra aplicação, Copiar o caminho ou ver mais opções", false, () -> FlashSettings.show(a));
        panel.action("palette", "Vidro mais fino em todo o Seeky", "Painéis e diálogos em folhas de vidro, com o fundo desfocado no Android 12 ou mais recente, bordas com reflexo e menus mais compactos", false, () -> ThemeSettings.show(a));
        panel.section("Da 5.88");
        panel.action("grid", "Exibição própria em cada lugar", "Lista, grelha ou ícones e o tamanho aplicam-se só onde os escolhe: o Início, cada categoria da Pesquisa, os Favoritos e cada pasta guardam a sua exibição. Se preferir igual em todo o lado, há Usar em todos os lugares", false, () -> a.viewDialog());
        panel.action("search", "Pesquisa com mais espaço para os ficheiros", "As categorias passaram para uma barra de vidro, e o âmbito, a ordem, os filtros e o guardar ficam num só botão ao lado da pesquisa. Os resultados seguintes chegam sozinhos ao chegar ao fim", false, () -> a.goSearch("", "Tudo"));
        panel.action("widget", "Painéis mais fluidos", "O painel Exibir é de vidro, com a lente a deslizar entre os modos, e a mudança vê-se logo por trás. Os painéis e diálogos sobem de baixo com suavidade", false, () -> a.viewDialog());
        panel.section("Da 5.87");
        panel.action("audio", "Leitor de música em vidro", "Capa, Letra e Fila numa barra de vidro com a lente que desliza; os controlos numa cápsula de vidro com o tocar numa lente, e as acções (equalizador, velocidade, temporizador, partilhar) noutra cápsula", false, () -> LibraryActivity.open(a, MediaLibrary.AUDIO));
        panel.action("video", "Vídeo com botões de vidro fumado", "Por cima do vídeo, recuar, tocar e avançar são bolhas de vidro fumado e a barra de acções é uma cápsula de vidro escuro", false, () -> LibraryActivity.open(a, MediaLibrary.VIDEO));
        panel.action("tasks", "Separadores de vidro em todo o lado", "Notas/Tarefas, os separadores da Música e dos Vídeos e os dos Estudos usam a mesma lente de vidro da barra de baixo; os botões redondos são bolhas de vidro. No computador, a barra lateral e os separadores têm a mesma lente", false, () -> NotepadActivity.open(a));
        panel.section("Da 5.86");
        panel.action("home", "Barra de vidro líquido", "A barra de baixo é agora uma cápsula de vidro ao estilo iOS: o separador escolhido fica numa lente com o ícone preenchido e o nome, e ao mudar de separador a lente desliza e estica-se como uma gota até ao novo", false, () -> a.navigate("Livros"));
        panel.action("grid", "Ícones e temas mais elegantes", "Ícones redesenhados em linha fina, numa só cor, em todo o Seeky: categorias, menus, listas de ficheiros e escolhas. Os temas clássicos perderam as ondas e o roxo de fundo: cabeçalho sóbrio com a cor do tema e texto sempre legível", false, () -> ThemeSettings.show(a));
        panel.section("Da 5.85");
        panel.action("flash", "Botão Flash sempre presente", "O botão Flash flutuante já não desaparece ao fim de alguns minutos: o Seeky vigia-o e volta a pô-lo sozinho. Para ficar firme, permita que o Seeky funcione sem restrições de bateria (o Seeky pergunta uma vez)", false, () -> FlashSettings.show(a));
        panel.action("book", "Bíblia sem tremer ao descer", "Ao ler a Bíblia e descer, a barra de cima desliza para fora em vez de desaparecer de repente, e a página já não muda de tamanho debaixo do dedo", false, () -> BibleReaderActivity.open(a, null, 0, 0));
        panel.action("star", "Menu Mais mais simples", "Saíram do Mais o Equalizador (está na Música), o Widget (em Preferências) e as Bibliotecas gratuitas e o Vocabulário (em Ferramentas de leitura e biblioteca)", false, () -> ToolsActivity.open(a, "home"));
        panel.section("Da 5.84");
        panel.action("book", "Leitura sem tremer", "Nos livros e na Bíblia, arrastar a página já não a faz tremer nem voltar ao topo, e ao abrir um livro o lugar guardado não puxa a página quando já começou a deslizar", false, () -> BibleReaderActivity.open(a, null, 0, 0));
        panel.action("note", "Teclado sai no painel de formatação", "No Bloco de notas, ao abrir o painel Aa (títulos, cores, listas) o teclado sai para não tapar nada; ao fechar o painel volta para continuar a escrever", false, () -> NotepadActivity.open(a));
        panel.section("Da 5.83");
        panel.action("check", "Botão ✓ ao escrever uma nota", "Assim que começa a escrever no Bloco de notas aparece um botão ✓ no canto: toque nele para aceitar e guardar tudo o que escreveu (o teclado sai e a nota fica para ler). Para voltar a escrever, toque duas vezes no texto", false, () -> NotepadActivity.open(a));
        panel.section("Da 5.82");
        panel.action("book", "Consultar passagem rápida, também no Flash", "Escreva Jo 3:16, Sl 23 ou umas palavras e a passagem aparece logo, sem internet, da Bíblia importada. No botão Flash há o botão Passagem. Com uma nota aberta, Guardar na nota põe a passagem nela; ao fechar sem guardar, o Seeky pergunta. Copiar, partilhar, capítulo inteiro, versões, decorar, guardar e recentes à mão. As etiquetas da nota já não ficam cortadas e as passagens na nota têm fundo próprio", false, () -> BibleLinks.query(a));
        panel.section("Da 5.81");
        panel.action("note", "Polish completo do Android", "Bloco de notas: tabelas desenhadas a sério, caixas de tarefa desenhadas, o mesmo alfinete em todas as vistas, pré-visualizações sem ☐ ☑ e ícones novos para modelos, linha divisória e sem cor. Em toda a app: filas de botões que se esbatem nas pontas, botão de pausa mais claro, marcações sem barra lateral e a acção principal dos Estudos em destaque", false, () -> NotepadActivity.open(a));
        panel.section("Da 5.80");
        panel.action("book", "Temas bíblicos", "No Estudo bíblico, 98 temas (Agradecimento, Ansiedade, Fé, Perdão, Família…) com mais de mil passagens: escolha um tema e leia todas as passagens que falam dele, na sua Bíblia, para copiar, partilhar, decorar ou abrir o capítulo. Também no computador", false, () -> BibleStudyActivity.open(a));
        panel.action("star", "Android mais acabado", "Tarefas concluídas com seta desenhada, a etiqueta Catálogo local só aparece quando há algo a dizer, e o Estudo bíblico com ícone em vez de emoji", false, () -> NotepadActivity.open(a));
        panel.section("Da 5.79");
        panel.action("star", "Seeky para Windows mais acabado", "No computador: a tabela de Ficheiros sem as linhas brancas, a música escolhida com um contorno em vez da barra de lado, botões e caixas da mesma altura, o foco do teclado na cor do tema, Continuar a ler com contorno, ícones desenhados na barra das notas e o capítulo seguinte da Bíblia com seta", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.section("Da 5.78");
        panel.action("search", "Seeky para Windows mais rápido e cómodo", "No computador: o botão Flash responde logo (painel opaco e definições sem esperar), os menus do botão direito já se lêem, os vídeos passam a ecrã inteiro (botão, duplo clique, Esc) sem o ecrã adormecer, a estante tem A ler, Por ler, Lidos e ordenação, e o leitor tem Aa (letra, tamanho, largura), zoom e Ajustar à largura no PDF e guarda o sítio exacto", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.section("Da 5.77");
        panel.action("sparkle", "Estudar com Seeky com novo visual", "Cabeçalho com o estado da IA, o material num cartão com Mudar, as acções (Resumir, Explicar, Criar perguntas, Plano de revisão, Cartões) em cartões com ícone e descrição, conversa com as suas mensagens à direita, Copiar · Guardar · Cartões em cada resposta e caixa de escrita arredondada", false, () -> a.startActivity(new android.content.Intent(a, StudyAssistantActivity.class)));
        panel.section("Da 5.76");
        panel.action("music", "Transcrição de letras que chega ao fim", "A transcrição com IA corta o áudio em partes de 2 minutos (eram 6, e o Gemini não respondia a tempo), espera até 3 minutos por cada parte e tenta de novo até 3 vezes se a resposta demorar ou a ligação cair. As tarefas antigas são cortadas de novo ao retomar", false, () -> PlusUi.toast(a, "Retome a tarefa em Tarefas ou abra a música no leitor."));
        panel.section("Da 5.75");
        panel.action("folder", "Copiar pastas das aplicações sem parar", "Em Pastas das aplicações (Shizuku), copiar uma pasta já não pára no primeiro ficheiro bloqueado com «open failed: EACCES»: copia o resto e diz quais ficaram de fora e porquê", false, () -> PlusUi.toast(a, "Em Explorar → Pastas das aplicações."));
        panel.section("Da 5.74");
        panel.action("trash", "Apagar e lixeira mais rápidos", "Enviar para a lixeira, restaurar e eliminar de vez já não percorrem o catálogo inteiro a cada ficheiro; mostram 1 de N; ficheiros que já não existiam saem da lista em vez de dar erro, e o falso «o ficheiro da lixeira mudou» acabou", false, () -> a.showTrash());
        panel.action("search", "Botão Flash do computador leve", "No Seeky para Windows o botão Flash já não congela: a pesquisa tem o seu próprio caminho (não espera pelo índice) e o botão e o painel ficaram sem sombra", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.section("Da 5.73");
        panel.action("refresh", "Actualizações do computador à vista", "No Seeky para Windows, a actualização mostra o tamanho antes de começar e depois a barra, MB de MB, a velocidade, quanto falta e Cancelar, até ficar instalada", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.section("Da 5.72");
        panel.action("share", "Envio de ficheiros à vista", "Ao enviar para o computador aparece uma janela e uma notificação com a barra, o ficheiro, «2 de 5», quanto já foi e Cancelar; o que vem do computador chega logo, também com a barra. No computador, Telemóvel › A transferir mostra o mesmo, com Parar", false, () -> PhoneSync.show(a));
        panel.section("Da 5.71");
        panel.action("phone", "Livros em leitura no computador e no telemóvel", "Ao sincronizar, os livros que está a ler passam para o outro lado (o ficheiro e a página onde ficou) e o computador encontra-se mais facilmente; no computador, Permitir na firewall resolve quando o telemóvel não o encontra", false, () -> PhoneSync.show(a));
        panel.section("Da 5.70");
        panel.action("contents", "Títulos de outra Bíblia sem perder as palavras de Jesus", "Ferramentas › Bíblias › a sua Bíblia › Carregar títulos: por exemplo, a ARA com as palavras de Jesus fica também com os títulos da ARA interlinear. E a ARA interlinear já não mostra espaços antes da pontuação", false, () -> ToolsActivity.open(a, "bibles"));
        panel.section("Da 5.69");
        panel.action("book", "Títulos e palavras de Jesus corrigidos", "Os títulos de secção das Bíblias USX e USFM passam a aparecer, e as palavras de Jesus ficam em cor mesmo quando a fala começa no início do versículo. Importe a Bíblia outra vez: no fim, o Seeky diz quantos títulos e versículos com palavras de Jesus encontrou", false, () -> ToolsActivity.open(a, "bibles"));
        panel.section("Da 5.68");
        panel.action("book", "Bíblia nova também no computador", "No Seeky para Windows: o mesmo visual (livro e capítulo numa cápsula, número grande, títulos na cor de destaque, livros em grelha) e as palavras de Jesus em cor, com a cor à escolha", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.section("Da 5.67");
        panel.action("book", "Bíblia com novo visual", "Livro e capítulo numa cápsula, número do capítulo grande, títulos na cor de destaque, letra serifada, barra ‹ Capítulo › em baixo e livros em grelha (Antigo e Novo Testamento)", false, () -> BibleReaderActivity.open(a, null, 0, 0));
        panel.action("star", "Palavras de Jesus em cor em mais Bíblias", "Também nas Bíblias USX (como ARA e ARC) e nas descarregadas do catálogo (USFM). Importe a Bíblia outra vez para as ver", false, () -> BibleReaderActivity.open(a, null, 0, 0));
        panel.section("Da 5.66");
        panel.action("book", "Importar Bíblias corrigido", "Pastas USX com cópias do Mac (._GEN.usx) já não param a importação, e versículos juntos como 73-74 (Versão Fácil de Ler) são aceites. Nas Tarefas, toque na importação parada para continuar", false, () -> ToolsActivity.open(a, "bibles"));
        panel.section("Da 5.65");
        panel.action("note", "Notas: cor, negrito e itálico corrigidos", "Seleccione o texto (ou toque numa palavra) e escolha a cor ou o estilo: aplica-se ao texto, sem {cor:…} nem ****. A nota abre para ler e trabalhar sem teclado; toque duas vezes para escrever. A barra da selecção tem Negrito, Cor, Citação, Tarefa, Encontrar passagem, Ler em voz alta e mais", false, () -> NotepadActivity.open(a));
        panel.action("settings", "Configurações da Bíblia", "Palavras de Jesus em cor, remover títulos, número do versículo, espaço inicial, 💬 dos comentários, ocultar menus ao rolar, tela ligada e tela cheia (Ler a Bíblia › ⋮ › Configurações)", false, () -> BibleReaderActivity.open(a, null, 0, 0));
        panel.action("calendar", "Versículo do dia e lembretes", "Versículo do dia à hora que escolher, lembrete do plano de leitura e passagem do domingo", false, () -> BibleReaderActivity.open(a, null, 0, 0));
        panel.section("Da 5.64");
        panel.action("audio", "Vozes do Edge gravadas em MP3 no computador", "No Seeky para Windows, sem chave do Azure: o Edge lê o capítulo e o Seeky grava o que ele diz, em tempo real (livro › Gravar em MP3)", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.section("Da 5.63");
        panel.action("tasks", "Tarefas com hora e alarme", "Ao criar uma tarefa, toque em Adicionar lembrete: data, hora e repetição (uma vez, todos os dias, segunda a sexta, todas as semanas). À hora marcada chega uma notificação com Concluída", false, () -> a.startActivity(new android.content.Intent(a, NotepadActivity.class).putExtra("tasks", true)));
        panel.action("book", "Ler a Bíblia", "Livro, capítulo e versão no topo; Opções (tamanho, alinhamento justificado, tipo de letra, versículo por versículo, modo noturno, cor da página); Ativar 2 versões; destaques em cores; ouvir o capítulo", false, () -> BibleReaderActivity.open(a, null, 0, 0));
        panel.action("edit", "Citação mais limpa nas notas", "A citação fica só em itálico, sem «», e com espaço por baixo antes do texto seguinte", false, () -> NotepadActivity.open(a));
        panel.section("Da 5.62");
        panel.action("note", "Notas com uma só aparência", "Escreve e vê logo a nota final: sem **, {cor}, > nem ---, e sem o olho de Ver / editar. Toque na caixa para marcar a tarefa e numa passagem para a ler", false, () -> NotepadActivity.open(a));
        panel.action("pdfbook", "Ligar a um livro corrigido", "Toque no livro para o escolher; Anterior e Seguinte só aparecem quando há mais páginas", false, () -> NotepadActivity.open(a));
        panel.section("Da 5.61");
        panel.action("speaker", "PDF lido sem travar no computador", "No Seeky para Windows: a voz lê o PDF como texto corrido, sem parar no fim de cada linha nem entre páginas, e sem dizer o número da página", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.section("Da 5.60");
        panel.action("search", "Encontrar a passagem por um trecho", "No Flash, escreva o que se lembra («da sua plenitude nos tem dado graça sobre graça»): aparece João 1:16; toque para a ler, com Capítulo inteiro e o versículo marcado", false, () -> BibleFind.ask(a));
        panel.action("sparkle", "Seeky IA encontra a passagem", "Por palavras suas, a Seeky IA diz o livro, o capítulo e o versículo e mostra o texto da sua Bíblia (Estudar com Seeky › Encontrar passagem)", false, () -> BibleFind.ask(a));
        panel.section("Da 5.59");
        panel.action("search", "Procurar dentro do livro no computador", "No Seeky para Windows: Ctrl+F num PDF, EPUB, Word ou TXT aberto mostra todos os resultados com a página e realça as palavras", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.action("sparkle", "Respostas da IA arrumadas no computador", "No Seeky para Windows: títulos, listas e negrito formatados, sem ##, asteriscos nem [T1], também ao guardar nas notas", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.section("Da 5.58");
        panel.action("speaker", "Leitura no computador como no telemóvel", "No Seeky para Windows: as passagens são lidas como «Salmos capítulo 13, versículo 40»; o parágrafo lido fica realçado e seguido; a página seguinte começa sem pausa", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.action("book", "Livros no computador", "No Seeky para Windows: o livro fica aberto quando muda de ecrã (Voltar à leitura), marcações com cores nos PDF e uma estante mais leve", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.section("Da 5.57");
        panel.action("note", "Notas numa só página no computador", "No Seeky para Windows: escreve e já vê a nota final, com títulos, listas, tarefas e cores, sem a página de marcas ao lado", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.action("book", "Passagens em janela no computador", "No Seeky para Windows: clique numa passagem (João 3:16) nas notas, nos livros ou num PDF e leia-a logo, sem ir à Bíblia", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.section("Da 5.56");
        panel.action("speaker", "Ouvir o livro seguido no computador", "No Seeky para Windows, Ouvir lê a página inteira e passa sozinho à seguinte até ao fim do livro, como já faz no telemóvel", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.action("audio", "Música mais leve no computador", "No Seeky para Windows: um clique selecciona a música (Ctrl ou Shift para várias), duplo clique toca, e a lista fica mais leve", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.section("Da 5.55");
        panel.action("speaker", "Leitura em voz alta sem travar", "Em PDF, Word e EPUB pode deslizar a página enquanto ouve: o Seeky deixa de a puxar para a frase lida e mostra Voltar à leitura", false, () -> PlusUi.toast(a, "Abra um livro e toque em Ouvir."));
        panel.action("forward30", "Saltar 10, 15 ou 30 segundos", "Na Música › Mais: escolha quanto recuam e avançam os botões do leitor e da notificação", false, () -> PlusUi.toast(a, "Música › Mais › Saltar."));
        panel.action("sparkle", "Seeky IA mais fácil", "Usa primeiro os modelos Gemini mais recentes e, num pico de uso, passa sozinho a outro. Quando o serviço Seeky IA estiver ligado, funciona sem chave", false, () -> PlusUi.toast(a, "Estudos › Estudar com Seeky."));
        panel.action("shield", "Seeky ligado mais seguro", "O emparelhamento com o computador foi refeito: volte a ligar o telemóvel ao Seeky para Windows com o código novo", false, () -> a.startActivity(new android.content.Intent(a, ToolsActivity.class).putExtra("open_link", true)));
        panel.section("Da 5.54");
        panel.action("speaker", "Vozes naturais do Edge no computador", "No Seeky para Windows: todas as vozes naturais do Microsoft Edge para ler em voz alta (Definições › Leitura em voz alta e áudio). No telemóvel continuam as vozes Google", false, () -> PlusUi.toast(a, "Esta novidade é do Seeky para Windows."));
        panel.section("Da 5.53");
        panel.action("speaker", "Narrações em MP3", "No livro: Ouvir › Guardar narração. Escolha MP3 (cerca de 10 vezes mais pequeno do que WAV), um ficheiro por capítulo, com título, livro e número da faixa", false, () -> PlusUi.toast(a, "Abra um livro e escolha Ouvir › Guardar narração."));
        panel.section("Da 5.52");
        panel.action("course", "Cursos, módulos e disciplinas nos dois", "Os cursos e o tipo de cada um (Módulo ou Disciplina) passam também para o Seeky para Windows, com o Seeky ligado. O plano de estudo da Seeky IA pergunta o curso e se cria um módulo ou uma disciplina", false, () -> PlusUi.toast(a, "Abra Estudos › Cursos."));
        panel.section("Da 5.51");
        panel.action("collection", "Perguntar a vários materiais", "Estudos › Estudar com Seeky: escolha até 12 materiais e pergunte. O Seeky envia os trechos mais relevantes de cada um e a resposta diz de que material vem cada ideia", false, () -> a.startActivity(new android.content.Intent(a, StudyAssistantActivity.class).putExtra("many", true)));
        panel.action("book", "Resumir um livro inteiro", "No livro: Ferramentas de leitura › Resumo por etapas › Livro inteiro. No fim, os resumos das partes são juntos num resumo geral guardado nos Estudos", false, () -> PlusUi.toast(a, "Abra o livro e escolha Ferramentas de leitura › Resumo por etapas › Livro inteiro."));
        panel.action("calendar", "Plano de estudo a partir de um tema", "A Seeky IA cria uma disciplina com sessões datadas nas tarefas, cartões de revisão e uma nota com o plano", false, () -> StudyPlanAi.ask(a, sid -> PlusUi.toast(a, "Plano guardado nos Estudos.")));
        panel.section("Da 5.50");
        panel.action("course", "Estudos também no computador", "As disciplinas, os cartões, as perguntas e as tarefas dos Estudos passam a ficar iguais no telemóvel e no Seeky para Windows (Seeky no computador). O que apagar num lado é apagado no outro", false, () -> a.startActivity(new android.content.Intent(a, ToolsActivity.class).putExtra("open_link", true)));
        panel.section("Da 5.49");
        panel.action("phone", "Seeky no computador", "Ferramentas → Seeky no computador: ligue o telemóvel ao Seeky para Windows na mesma rede Wi-Fi (código de 6 números). Notas, onde ficou a leitura, capítulos lidos, versículos para decorar, recordes e músicas favoritas ficam iguais nos dois; também envia e recebe ficheiros. Sincroniza sozinho ao abrir o Seeky", false, () -> a.startActivity(new android.content.Intent(a, ToolsActivity.class).putExtra("open_link", true)));
        panel.section("Da 5.48");
        panel.action("contents", "Comentários bíblicos MyBible", "Ferramentas → Bíblias importadas → Comentários bíblicos: carregue um ficheiro .commentaries. Na leitura, os versículos comentados levam ✎ e o comentário aparece por baixo do capítulo", false, () -> a.startActivity(new android.content.Intent(a, ToolsActivity.class).putExtra("open_bibles", true)));
        panel.action("flash", "Botão Flash no computador", "O Seeky para Windows 5.48 tem o mesmo botão flutuante de pesquisa: Flash, Completa e Pastas, com Tudo, PDF, Documentos, Imagens, Vídeos e Áudio", false, () -> { try { a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/Haidoy17/Seeky/tree/main/entrega/windows"))); } catch (Exception ignored) {} });
        panel.section("Da 5.47");
        panel.action("contents", "Títulos de secção nas Bíblias MyBible", "Ao importar um módulo MyBible, os títulos (\"A criação\", \"O Sermão do Monte\"…) aparecem antes dos versículos na leitura. Numa Bíblia já importada: Ferramentas → Bíblias importadas → a Bíblia → Carregar títulos (o módulo com títulos ou o ficheiro .subheadings)", false, () -> a.startActivity(new android.content.Intent(a, ToolsActivity.class).putExtra("open_bibles", true)));
        panel.action("pdf", "Seeky para Windows 5.47", "Música e Vídeos separados, com álbuns, artistas, anos e mais ouvidas como no telemóvel; Livros em estante, grelha ou lista com capas; Bíblia com títulos e comentários MyBible", false, () -> { try { a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/Haidoy17/Seeky/tree/main/entrega/windows"))); } catch (Exception ignored) {} });
        panel.section("Da 5.46");
        panel.action("share", "Notas entre o telemóvel e o computador", "Bloco de notas → Pastas → Enviar notas para o computador: um ficheiro .seekynotes com todas as notas, pastas e imagens, que o Seeky para Windows importa. O contrário também: Importar notas do computador. Notas repetidas não são duplicadas e as bloqueadas ficam só no telemóvel", false, () -> a.startActivity(new android.content.Intent(a, NotepadActivity.class)));
        panel.action("pdf", "Seeky para Windows (64 bits)", "O Seeky também existe para o computador, com as mesmas actualizações: Bíblia, estudo, notas com IA, livros com marcações, Foco (Pomodoro), ficheiros e música. Instalador em entrega/windows no GitHub do Seeky", false, () -> { try { a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/Haidoy17/Seeky/tree/main/entrega/windows"))); } catch (Exception ignored) {} });
        panel.section("Da 5.45");
        panel.action("book", "Bíblias com versículos agrupados", "Paráfrases como A Mensagem juntam versículos (por exemplo Génesis 1:1-2) e deixam o seguinte vazio: a importação já não pára aí. Se uma importação ficou em Precisa de atenção, abra Tarefas e toque em Retomar pendentes e falhados", false, () -> TaskService.open(a));
        panel.section("Da 5.44");
        panel.action("shield", "Pastas das aplicações (Android/data e Android/obb)", "No Explorar → Pastas das aplicações: com a aplicação gratuita Shizuku, ver, abrir, partilhar, copiar para Transferências, importar, mudar o nome e apagar nas pastas que o Android 11+ esconde. O ecrã explica os 3 passos", false, () -> AppDataActivity.open(a));
        panel.section("Da 5.43");
        panel.action("sparkle", "Gemini 4 Hydrogen", "O modelo mais recente da Google pode ser escolhido em Ligação da IA → Modelo. O Seeky pede-lhe raciocínio rápido (nível baixo); se a sua chave não tiver quota gratuita para ele, usa outro modelo e explica porquê", false, () -> SeekyAi.open(a, 0));
        panel.section("Da 5.42");
        panel.action("sparkle", "IA a funcionar com chaves novas", "O Seeky usa o gemini-3.5-flash-lite (o gemini-2.5-flash-lite já não aceita chaves novas). Em Ligação da IA pode escolher o modelo entre os que a sua chave tem; se a Google retirar um modelo, o Seeky passa sozinho ao seguinte e avisa", false, () -> SeekyAi.open(a, 0));
        panel.section("Da 5.41");
        panel.action("note", "Novos ícones nas notas", "Um conjunto próprio, em dois tons, para a lista, o editor, a barra de ferramentas e o painel Aa (listas, alinhar, recuo, citação, destaque, tabela, gravação, desenho…); nos cartões, ícones mostram tarefas, passagens, imagens, gravações, lembrete e bloqueio", false, () -> NotepadActivity.open(a));
        panel.section("Da 5.40");
        panel.action("sparkle", "Seeky IA nas notas", "Botão ✨ no editor: resumir, corrigir o texto, organizar em tópicos, perguntas de estudo, extrair tarefas, passagens relacionadas, continuar a escrever ou pedir outra coisa — na nota inteira ou só no texto seleccionado", false, () -> NotepadActivity.open(a));
        panel.action("type", "Espaçamento entre linhas", "No painel Aa da nota: Normal, 1,0, 1,15, 1,5 ou 2,0; também no PDF e no Word exportados", false, () -> NotepadActivity.open(a));
        panel.action("edit", "Bloco no painel de selecção", "Seleccione texto no PDF (também página a página), EPUB, Word ou texto e toque em Bloco: a nota do livro abre com as palavras citadas", false, () -> { a.tab = "Livros"; a.render(); });
        panel.section("Da 5.39");
        panel.action("note", "Notas renovadas", "Notas e Tarefas, secções por data (Hoje, 7 dias…), vistas em lista, cartão e grelha, pesquisa em baixo, modelos, fundos de papel (linhas, quadriculado, pontos, cores), bloquear, lembrete e pôr no ecrã inicial", false, () -> NotepadActivity.open(a));
        panel.action("type", "Texto rico nas notas", "Títulos H1–H4, negrito, itálico, sublinhado, riscado, destaque, 6 cores, alinhar, recuo, listas numeradas, tarefas, tabelas, imagens, câmara, desenhos e gravações de voz", false, () -> NotepadActivity.open(a));
        panel.action("word", "Exportar para Word e PDF", "No menu ⋮ da nota: Exportar PDF, Exportar Word (.docx), Markdown ou texto, e Partilhar como PDF ou Word — com títulos, cores, listas, tabelas e imagens", false, () -> NotepadActivity.open(a));
        panel.action("pdfbook", "Notas dentro dos livros", "No leitor, a ferramenta Notas escreve uma nota sem sair do livro (também a partir do texto seleccionado); as notas do livro aparecem ali e no Bloco de notas com o nome do livro", false, () -> { a.tab = "Livros"; a.render(); });
        panel.section("Da 5.38");
        panel.action("star", "Jogo da Bíblia: 60 s e nível Lendário", "60 s em todos os níveis; Médio e Difícil mais profundos (completar passagens, quem disse, ordem dos acontecimentos) e o novo Lendário, com perguntas para meditar e explicação", false, () -> BibleGameActivity.open(a));
        panel.action("note", "Bloco de notas", "Pastas, cores, fixar, tarefas, formatação, modelos (estudo OIA, sermão, devocional), ditar, ouvir, exportar e lixo; as passagens escritas ficam tocáveis e ligam ao estudo bíblico, aos livros e aos Estudos", false, () -> NotepadActivity.open(a));
        panel.section("Da 5.37");
        panel.action("lyrics", "Letras para todos os áudios", "A letra é procurada sozinha ao tocar cada faixa: no telefone, na LRCLIB e no Lyrics.ovh, com o nome limpo (sem \"Official Video\", números de faixa…) e só se o título, o artista e a duração coincidirem", false, () -> LibraryActivity.open(a, MediaLibrary.AUDIO));
        panel.action("mic", "Transcrever com IA", "Pregações, aulas, notas de voz e músicas sem letra na internet: o Gemini escreve o que é dito ou cantado, com os tempos, e a letra aparece aos poucos, sincronizada", false, () -> LibraryActivity.open(a, MediaLibrary.AUDIO));
        panel.action("tasks", "Letras para toda a biblioteca", "Biblioteca de música → Mais → Letras para todas as músicas: procura todas e transcreve as que faltarem (até 25 de cada vez)", false, () -> LibraryActivity.open(a, MediaLibrary.AUDIO));
        panel.section("Da 5.36");
        panel.action("book", "Estante de madeira", "Os livros ficam de pé em prateleiras, com lombada, folhas, sombras, percentagem e menu ⋮; escolha Nogueira, Carvalho, Cerejeira, Ébano ou Laca branca em Ordenar e filtrar", false, () -> { a.tab = "Livros"; a.render(); });
        panel.action("import", "Importar livros", "Uma pasta inteira (com ou sem subpastas) ou ficheiros escolhidos; formatos; tamanho mínimo; marcar como favorito e pôr numa colecção", false, () -> { a.tab = "Livros"; a.render(); if (a.books != null) a.books.pick(); });
        panel.action("document", "Novos formatos de livro", "FB2, MOBI, AZW3, PRC, ODT, RTF, MHTML e CBZ (banda desenhada) são convertidos para EPUB e abrem com todas as ferramentas do leitor", false, () -> { a.tab = "Livros"; a.render(); });
        panel.section("Da 5.35");
        panel.action("palette", "10 temas novos", "Ardósia, Sálvia, Névoa, Hortelã, Pinheiro, Menta, Petróleo, Quartzo, Folha e Produtivo — das paletas que enviou", false, () -> ThemeSettings.show(a));
        panel.section("Da 5.34");
        panel.note("Painel de selecção junto ao texto (PDF, EPUB, Word e texto): estilos Destacar, Sublinhar, Riscar e Ondulado; seis cores que mudam com o estilo; e Nota, Copiar, Dicionário, Partilhar e Mais. Toque num estilo e depois numa cor — a marcação fica logo no livro. \"Mais\" mostra o menu completo.");
        panel.note("Em ecrã cheio, um rodapé discreto mostra a bateria, a hora, o título e a página (por exemplo 341/383).");
        panel.section("Da 5.33");
        panel.note("Leitor renovado (ao segurar o telefone na vertical): barra de título com a cor da aplicação, régua de páginas numa só linha (‹ régua 341/383 ›), todas as ferramentas visíveis numa grelha — Índice, Pesquisar, Marcadores, Ouvir, Texto, Visualizar, Rodar, Marcações, Nota, Partilhar, Ecrã cheio e Mais — e, no PDF, botões redondos sobre a página para ajustar (página, largura, altura) e mudar entre rolagem vertical e página a página. À volta da página, fundo cinzento nos temas claros.");
        panel.section("Da 5.32");
        panel.action("edit", "As minhas marcações renovadas", "Citações legíveis também no tema escuro, sem falhas entre as palavras; por data ou por livro; filtros por tipo e cor; copiar, partilhar e abrir em cada cartão", false, () -> HighlightsActivity.open(a, null));
        panel.section("Da 5.31");
        panel.action("edit", "Marcar no EPUB e no Word originais", "Na vista original (também \"EPUB ajustado\"), ao seleccionar aparece a barra de cores e Destacar, Cores e mais marcas e Nota no menu; as marcas voltam a aparecer ao reabrir", false, () -> HighlightsActivity.open(a, null));
        panel.section("Da 5.30");
        panel.action("edit", "Barra de marcar ao seleccionar", "No leitor do Seeky, ao seleccionar texto (também no PDF) aparece em baixo uma barra: 6 cores, Sublinhar, Riscar e Nota, com um toque", false, () -> HighlightsActivity.open(a, null));
        panel.note("As marcações só ficam nos livros abertos no Seeky. Se ler noutra aplicação, abra o livro no Seeky (Ficheiros ou Biblioteca, ou \"Abrir com\" → Seeky).");
        panel.section("Da 5.29");
        panel.action("edit", "Marcações com cores", "Seleccione um texto (também no PDF) → Cores e mais marcas: 6 cores, sublinhar, riscar e nota", false, () -> HighlightsActivity.open(a, null));
        panel.action("bookmark", "As minhas marcações", "Todas num só lugar: procurar, ver por completo e abrir o livro na página e no sítio exactos", false, () -> HighlightsActivity.open(a, null));
        panel.action("calendar", "Estudo bíblico", "Leitura de hoje, controlo semanal, planos (Bíblia em 1 ano, NT em 3 meses…), passagens guardadas", false, () -> BibleStudyActivity.open(a));
        panel.action("cards", "Decorar versículos", "Cartões automáticos com livro, capítulo e versículo: escreva ou diga o texto, ou diga o livro", false, () -> BibleStudyActivity.open(a));
        panel.action("star", "Jogo da Bíblia", "10 perguntas, 3 níveis, tempo, ajuda 50/50, respostas por voz e Recorde com o seu nome", false, () -> BibleGameActivity.open(a));
        panel.section("Da 5.28");
        panel.action("book", "Passagens bíblicas ao toque", "Em PDF (também depois do OCR), Word, EPUB e texto: toque em \"Isaías 3.1-7, 12\", \"Jo 3,16\" ou \"Salmo 23\" e a passagem abre ali mesmo", false, () -> BibleLinks.query(a));
        panel.action("copy", "Leitura rápida da passagem", "Copiar, partilhar, ouvir, capítulo inteiro com a passagem destacada, capítulo anterior e seguinte, comparar versões, guardar e tamanho do texto", false, () -> BibleLinks.query(a));
        panel.action("bookmark", "Passagens guardadas", "As passagens que guardar ficam em Consultar passagem → Guardadas", false, () -> BibleLinks.saved(a));
        panel.note("Formatos reconhecidos: 3:16, 3.16 e 3,16; intervalos (1-7), listas (1-7, 12), vários capítulos (3.16-4.2; 5.1), \"e seguintes\" (16ss), capítulos inteiros e livros com um só capítulo (Judas 3). Seleccione um texto e use Abrir passagem bíblica para os casos restantes.");
        panel.section("Da 5.27");
        panel.action("audio", "Leitor de música reorganizado", "Capa · Letra · Fila; controlos na ordem habitual; Equalizador, Velocidade, Temporizador e Partilhar com nome; o resto no menu Mais", false, () -> LibraryActivity.open(a, MediaLibrary.AUDIO));
        panel.action("lyrics", "Letras online", "Procure e escolha a versão certa, ou copie do Google e volte: aplica-se sozinha. Copiar, colar e tamanho do texto", false, () -> LibraryActivity.open(a, MediaLibrary.AUDIO));
        panel.action("screenrotate", "Vídeo: rodar e ajustar", "Rodar o ecrã, rodar a imagem 90°, ajustar, preencher ou esticar; controlos que se escondem", false, () -> LibraryActivity.open(a, MediaLibrary.VIDEO));
        panel.action("chart", "Mais ouvidas", "Hoje, esta semana, este mês ou sempre; adicionadas e ouvidas recentemente", false, () -> LibraryActivity.open(a, MediaLibrary.AUDIO));
        panel.section("Da 5.26");
        panel.action("audio", "Leitor de música", "Biblioteca por faixas, artistas, álbuns, géneros, anos e pastas; procura automática; fila, aleatório e repetir", false, () -> LibraryActivity.open(a, MediaLibrary.AUDIO));
        panel.action("video", "Leitor de vídeo", "Vídeos por pastas, recentes, anos e favoritos", false, () -> LibraryActivity.open(a, MediaLibrary.VIDEO));
        panel.action("tune", "Equalizador tipo Poweramp", "10 bandas, pré-amplificação, graves, agudos, virtualização, volume extra e balanço", false, () -> EqualizerActivity.open(a));
        panel.note("Letras das músicas no leitor (toque em Aa): sincronizadas, do ficheiro ou da internet, e editáveis.");
        panel.action("refresh", "Aviso de novas versões", "Notificação sempre que sair uma actualização", false, () -> AppUpdates.settings(a));
        panel.section("Da 5.25");
        panel.note("Editor de fotografias: abra uma foto e toque em Editar — recortar com proporções, endireitar, perspectiva, espelhar, 12 filtros, 10 ajustes (brilho, contraste, saturação, calor, realces, sombras, nitidez, vinheta…), desenhar e escrever, desfazer e comparar com o original.");
        panel.note("Partilhar enquanto vê ou ouve: fotos, músicas (também \"o que estou a ouvir\"), vídeos (também o fotograma actual) e documentos (também a página do PDF como imagem e o texto seleccionado).");
        panel.section("Da 5.24");
        panel.action("book", "Bíblias para descarregar", "Mais de 1500 versões em 1200 línguas, incluindo português e línguas de Moçambique", false, () -> BibleCatalog.show(a));
        panel.action("scan", "Digitalizador renovado", "Efeitos, brilho, contraste, nitidez, lupa, várias páginas da câmara ou da galeria, PDF ou JPG e OCR", false, () -> ScanActivity.open(a));
        panel.action("storage", "Mapa do armazenamento renovado", "Resumo do telefone, espaço por tipo, pastas maiores e ficheiros antigos com ícones", false, () -> StorageMap.show(a));
        panel.section("Da 5.23");
        panel.action("refresh", "Actualizações sem erro de assinatura", "A actualização dentro da aplicação já reconhece a assinatura do Seeky em todos os Android", false, () -> AppUpdates.settings(a));
        panel.section("Ficheiros e PDF");
        panel.action("wifi", "Transferir por Wi-Fi", "Enviar e receber ficheiros do computador pelo navegador, sem cabo", false, () -> WifiTransfer.show(a));
        panel.action("pdf", "Ferramentas de PDF", "Juntar, extrair, rodar, comprimir e fotos para PDF", false, () -> PdfTools.show(a));
        panel.action("scan", "Digitalizar documento", "Câmara com recorte automático e filtro de documento", false, () -> ScanActivity.open(a));
        panel.action("storage", "Mapa do armazenamento", "Pastas que ocupam mais espaço e ficheiros grandes antigos", false, () -> StorageMap.show(a));
        panel.action("lock", "Pasta privada", "Esconda ficheiros com a impressão digital ou o PIN", false, () -> PrivateFolder.show(a));
        panel.section("Leitura");
        panel.action("chart", "Estatísticas e metas de leitura", "Tempo por dia, dias seguidos, meta e lembrete", false, () -> ReadingStats.show(a));
        panel.action("translate", "Dicionário e tradução", "Seleccione uma palavra no leitor; guarde-a no Vocabulário", false, () -> WordLookup.vocabulary(a));
        panel.action("globe", "Bibliotecas gratuitas", "Project Gutenberg e catálogos OPDS, directo para a biblioteca", false, () -> OpenLibraries.show(a));
        panel.note("No leitor: Exportar anotações agora também cria PDF e cartões de revisão a partir dos destaques e notas.");
        panel.section("Estudos");
        panel.action("calendar", "Provas e trabalhos", "Contagem decrescente e lembretes", false, () -> StudyAgenda.show(a));
        panel.action("clock", "Pomodoro", "Foco e pausas com o tempo de cada disciplina", false, () -> Pomodoro.show(a));
        panel.section("Ecrã inicial");
        panel.action("widget", "Widget Hoje", "Meta de leitura, Continuar, Ouvir e cartões para rever", false, () -> TodayWidget.pin(a));
        panel.note("Mantenha premido o ícone do Seeky para Pesquisar, Continuar leitura, Limpeza ou Wi-Fi. Novo tema Horário: Areia de dia, Floresta à noite.");
        panel.section("Também no Seeky");
        panel.action("trash", "Limpeza e APKs duplicados", "Cache, miniaturas, APKs repetidos ou já instalados", false, () -> StorageCleaner.show(a));
        panel.action("lock", "Bloqueio da aplicação", "Impressão digital, rosto ou PIN do telefone", false, () -> AppLock.show(a));
        panel.action("restore", "Cópia automática", "Estudos e notas guardados todos os dias ou semanas", false, () -> AutoBackup.show(a));
        panel.action("palette", "Temas com design próprio", "Areia, Floresta, Aurora, Ouro, Néon, Vidro, Gelo, Carvão, Ciano e Horário", false, () -> ThemeSettings.show(a));
        panel.show();
    }
}
