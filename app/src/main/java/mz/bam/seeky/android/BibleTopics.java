package mz.bam.seeky.android;

import java.text.Normalizer;
import java.util.*;

/**
 * 5.80 · Temas bíblicos: subjects (Agradecimento, Ansiedade, Perdão…) and the passages that speak of each one, for
 * the Bible study on the phone and on the computer. Only the references are kept here (they are facts, not anyone's
 * translation); the words come from the Bible the person imported, in their own version.
 */
final class BibleTopics {
    private BibleTopics() {}

    static final class Topic {
        final String name, english; final List<String> refs;
        Topic(String name, String english, List<String> refs) { this.name = name; this.english = english; this.refs = Collections.unmodifiableList(refs); }
        /** Two letters for the round badge ("Ag", "Aj"). */
        String initials() { String n = name.replaceAll("[^\\p{L}]", ""); return n.length() < 2 ? n : n.substring(0, 1).toUpperCase(Locale.ROOT) + n.substring(1, 2).toLowerCase(Locale.ROOT); }
        String name(boolean inEnglish) { return inEnglish ? english : name; }
    }

    /** Name | English name | references, in the order of how directly each passage speaks of the subject. */
    private static final String DATA = String.join("\n",
        "Agradecimento|Thanksgiving|Salmos 92:1-2; Colossenses 3:15; Salmos 50:23; 1 Tessalonicenses 5:18; Salmos 100:4-5; Salmos 107:1; Filipenses 4:6; Efésios 5:20; Colossenses 3:17; Salmos 136:1; Hebreus 13:15; Salmos 103:1-5; 1 Crónicas 16:34; Salmos 9:1; 2 Coríntios 9:15",
        "Ajuda|Help|Salmos 121:1-2; Salmos 46:1; Hebreus 4:16; Isaías 41:13; Salmos 54:4; Hebreus 13:6; Salmos 33:20; Salmos 124:8; Isaías 50:7; Salmos 30:10",
        "Ajuda ao próximo|Helping others|Gálatas 6:2; Lucas 10:33-37; Provérbios 3:27; Hebreus 13:16; Tiago 2:15-17; Mateus 25:35-40; Romanos 15:1-2; Isaías 58:10; 1 João 3:17-18; Filipenses 2:4",
        "Alegria|Joy|Neemias 8:10; Filipenses 4:4; Salmos 16:11; Romanos 15:13; João 15:11; Salmos 30:5; Tiago 1:2-3; 1 Pedro 1:8; Salmos 126:5; Isaías 61:10; Habacuque 3:17-18; Salmos 118:24; Provérbios 17:22",
        "Aliança|Covenant|Génesis 9:11-13; Génesis 17:7; Jeremias 31:31-33; Hebreus 8:10; Lucas 22:20; Êxodo 19:5; Deuteronómio 7:9; Salmos 89:34; Isaías 54:10; Hebreus 13:20-21; Génesis 15:18",
        "Amizade|Friendship|Provérbios 17:17; Provérbios 18:24; João 15:13-15; Eclesiastes 4:9-10; Provérbios 27:17; Provérbios 27:6; 1 Samuel 18:1; Provérbios 13:20; Provérbios 16:28; Jó 2:11",
        "Amor ao próximo|Loving others|Mateus 22:37-39; João 13:34-35; 1 Coríntios 13:4-7; Romanos 13:8-10; 1 João 4:7-8; 1 João 4:20; Gálatas 5:14; 1 Pedro 4:8; Colossenses 3:14; Levítico 19:18; Lucas 6:31; Romanos 12:10",
        "Amor de Deus|God's love|João 3:16; Romanos 5:8; 1 João 4:9-10; Romanos 8:38-39; Efésios 2:4-5; Jeremias 31:3; 1 João 3:1; Sofonias 3:17; Lamentações 3:22-23; Salmos 136:26; 1 João 4:16; Efésios 3:17-19",
        "Anjos|Angels|Salmos 91:11-12; Hebreus 1:14; Salmos 34:7; Hebreus 13:2; Lucas 15:10; Mateus 18:10; Salmos 103:20; Lucas 2:13-14; Mateus 26:53; Daniel 6:22",
        "Ansiedade|Anxiety|Filipenses 4:6-7; 1 Pedro 5:7; Mateus 6:34; Mateus 6:25-27; Salmos 55:22; Isaías 41:10; João 14:27; Salmos 94:19; Provérbios 12:25; Lucas 12:22-26; Salmos 46:1-2",
        "Arrependimento|Repentance|Atos 3:19; 2 Crónicas 7:14; 1 João 1:9; Lucas 15:7; Joel 2:12-13; Ezequiel 18:30-32; Salmos 51:1-4; Salmos 51:10-12; Isaías 55:7; 2 Coríntios 7:10; Mateus 4:17; Atos 2:38; Provérbios 28:13",
        "Autoridades|Authorities|Romanos 13:1-2; 1 Pedro 2:13-14; Tito 3:1; 1 Timóteo 2:1-2; Provérbios 21:1; Mateus 22:21; Daniel 2:21; Provérbios 29:2; Jeremias 29:7",
        "Batalha espiritual|Spiritual warfare|Efésios 6:11-12; Tiago 4:7; 1 Pedro 5:8-9; 2 Coríntios 10:3-5; 1 João 4:4; João 10:10; Lucas 10:19; Romanos 16:20; Apocalipse 12:11; Efésios 4:27",
        "Batismo|Baptism|Mateus 28:19; Atos 2:38; Romanos 6:3-4; Marcos 16:16; Gálatas 3:27; Colossenses 2:12; Mateus 3:16-17; Atos 8:36-38; 1 Pedro 3:21; Atos 22:16; Efésios 4:5",
        "Bênção|Blessing|Números 6:24-26; Deuteronómio 28:2-6; Salmos 1:1-3; Efésios 1:3; Provérbios 10:22; Malaquias 3:10; Génesis 12:2-3; Salmos 128:1-2; Jeremias 17:7-8; Tiago 1:17; Mateus 5:3-10",
        "Bondade|Kindness|Gálatas 5:22-23; Salmos 23:6; Salmos 34:8; Naum 1:7; Efésios 4:32; Gálatas 6:10; Salmos 100:5; Romanos 2:4; Miqueias 6:8; Lucas 6:35; Colossenses 3:12",
        "Casamento|Marriage|Génesis 2:24; Efésios 5:25; Efésios 5:33; Provérbios 18:22; Hebreus 13:4; Eclesiastes 4:12; Marcos 10:6-9; 1 Coríntios 7:3-4; Colossenses 3:18-19; 1 Pedro 3:7; Provérbios 31:10-12; Provérbios 5:18-19",
        "Céu|Heaven|João 14:2-3; Apocalipse 21:4; Filipenses 3:20; 2 Coríntios 5:1; Apocalipse 21:1-3; 1 Coríntios 2:9; Mateus 6:19-21; Hebreus 11:16; Apocalipse 22:3-5; Colossenses 3:1-2; 1 Pedro 1:3-4",
        "Compaixão|Compassion|Colossenses 3:12; Mateus 9:36; 1 Pedro 3:8; Salmos 145:8-9; Lamentações 3:22; Efésios 4:32; Zacarias 7:9; Lucas 15:20; Mateus 14:14; Isaías 49:15",
        "Confiança|Trust|Provérbios 3:5-6; Salmos 37:5; Isaías 26:3-4; Jeremias 17:7; Salmos 56:3-4; Salmos 9:10; Salmos 20:7; Salmos 62:8; Naum 1:7; Salmos 125:1; Isaías 12:2; Hebreus 13:6",
        "Consolo|Comfort|2 Coríntios 1:3-4; Mateus 5:4; Salmos 23:4; Salmos 34:18; Isaías 40:1; Isaías 66:13; João 14:16-18; Apocalipse 21:4; Salmos 147:3; Salmos 119:50; Mateus 11:28-30; Romanos 15:4",
        "Contentamento|Contentment|Filipenses 4:11-13; Hebreus 13:5; 1 Timóteo 6:6-8; Salmos 16:5-6; Provérbios 15:16; Eclesiastes 5:10; Mateus 6:25; Salmos 23:1",
        "Coragem|Courage|Josué 1:9; Deuteronómio 31:6; Isaías 41:10; Salmos 27:1; Salmos 31:24; 1 Coríntios 16:13; 2 Timóteo 1:7; João 16:33; Salmos 27:14; 1 Crónicas 28:20; Hebreus 13:6; Efésios 6:10",
        "Criação|Creation|Génesis 1:1; Génesis 1:27; Salmos 19:1; Salmos 24:1; Colossenses 1:16-17; João 1:3; Hebreus 11:3; Isaías 40:26; Salmos 139:13-14; Romanos 1:20; Apocalipse 4:11; Salmos 104:24; Neemias 9:6",
        "Cruz de Cristo|The cross|Isaías 53:4-6; 1 Coríntios 1:18; Gálatas 2:20; Gálatas 6:14; Colossenses 2:14; Filipenses 2:8; 1 Pedro 2:24; Hebreus 12:2; Marcos 8:34; João 19:30; Romanos 5:8; 2 Coríntios 5:21",
        "Cura|Healing|Jeremias 17:14; Êxodo 15:26; Isaías 53:5; Tiago 5:14-16; Salmos 103:2-3; Salmos 147:3; Mateus 9:35; 3 João 1:2; Jeremias 30:17; Salmos 30:2; Mateus 8:16-17; Marcos 5:34",
        "Descanso|Rest|Mateus 11:28-30; Salmos 23:1-3; Êxodo 33:14; Hebreus 4:9-11; Salmos 62:1-2; Salmos 4:8; Isaías 30:15; Jeremias 6:16; Salmos 127:2; Marcos 6:31; Salmos 116:7",
        "Dinheiro|Money|1 Timóteo 6:10; Hebreus 13:5; Mateus 6:24; Provérbios 22:7; Eclesiastes 5:10; Mateus 6:19-21; Lucas 12:15; Provérbios 3:9-10; Provérbios 13:11; 1 Timóteo 6:17-19; Filipenses 4:11-12; Provérbios 11:24-25",
        "Direção|Guidance|Provérbios 3:5-6; Salmos 32:8; Tiago 1:5; Provérbios 16:9; Isaías 30:21; Salmos 119:105; Provérbios 16:3; Jeremias 29:11; Salmos 37:23; Provérbios 11:14; Romanos 12:2",
        "Discipulado|Discipleship|Lucas 9:23; Lucas 14:27; João 8:31-32; Mateus 28:19-20; 2 Timóteo 2:2; João 15:8; Mateus 4:19; Lucas 14:33; João 13:35",
        "Dízimos e ofertas|Tithes and offerings|Malaquias 3:10; 2 Coríntios 9:6-7; Provérbios 3:9-10; Levítico 27:30; Lucas 6:38; Deuteronómio 14:22; Mateus 23:23; Marcos 12:41-44; Atos 20:35; Génesis 14:20",
        "Domínio próprio|Self-control|Provérbios 25:28; Gálatas 5:22-23; 2 Timóteo 1:7; Tito 2:11-12; 1 Coríntios 9:25-27; 2 Pedro 1:5-6; Provérbios 16:32; 1 Pedro 5:8; 1 Coríntios 10:13; Romanos 6:12",
        "Dons espirituais|Spiritual gifts|1 Coríntios 12:4-11; Romanos 12:6-8; 1 Pedro 4:10-11; Efésios 4:11-12; 1 Timóteo 4:14; 2 Timóteo 1:6; 1 Coríntios 14:1; Tiago 1:17",
        "Dúvida|Doubt|Tiago 1:5-6; Marcos 9:24; João 20:27-29; Judas 1:22; Mateus 14:31; Hebreus 11:6; Romanos 1:20; Isaías 45:22; Romanos 4:20-21",
        "Espírito Santo|Holy Spirit|João 14:26; Atos 1:8; Atos 2:1-4; Gálatas 5:22-23; Romanos 8:26; João 16:13; 1 Coríntios 6:19; Efésios 4:30; Romanos 8:11; 2 Coríntios 3:17; Lucas 11:13; Efésios 1:13-14; 1 Coríntios 12:7-11",
        "Esperança|Hope|Jeremias 29:11; Romanos 15:13; Romanos 5:3-5; Hebreus 11:1; Lamentações 3:21-23; Isaías 40:31; Salmos 42:11; Romanos 8:24-25; 1 Pedro 1:3; Hebreus 6:19; Salmos 39:7; Provérbios 23:18; Romanos 12:12",
        "Evangelismo|Evangelism|Mateus 28:19-20; Marcos 16:15; Atos 1:8; Romanos 10:14-15; Romanos 1:16; 1 Pedro 3:15; 2 Timóteo 4:2; Mateus 5:14-16; Isaías 52:7; 2 Coríntios 5:20; Mateus 9:37-38; Colossenses 4:5-6",
        "Família|Family|Josué 24:15; Deuteronómio 6:6-7; Provérbios 22:6; Efésios 6:1-4; Salmos 127:3-5; Colossenses 3:18-21; 1 Timóteo 5:8; Êxodo 20:12; Salmos 133:1; Atos 16:31; Provérbios 31:28; Salmos 128:3",
        "Fé|Faith|Hebreus 11:1; Hebreus 11:6; Romanos 10:17; Efésios 2:8-9; Marcos 11:22-24; Tiago 2:17; 2 Coríntios 5:7; Mateus 17:20; Romanos 1:17; Gálatas 2:20; Marcos 9:23; 1 Pedro 1:7; Habacuque 2:4",
        "Fidelidade de Deus|God's faithfulness|Lamentações 3:22-23; Deuteronómio 7:9; 1 Coríntios 10:13; 2 Timóteo 2:13; Salmos 36:5; 1 João 1:9; Hebreus 10:23; Salmos 89:1-2; 1 Tessalonicenses 5:24; Números 23:19; Salmos 100:5; 2 Tessalonicenses 3:3",
        "Filhos|Children|Salmos 127:3; Provérbios 22:6; Mateus 19:14; Efésios 6:1-4; Marcos 10:14-16; Deuteronómio 6:6-7; Provérbios 29:17; Colossenses 3:20-21; Isaías 54:13; 3 João 1:4",
        "Força|Strength|Isaías 40:29-31; Filipenses 4:13; Salmos 46:1; 2 Coríntios 12:9-10; Neemias 8:10; Salmos 28:7; Efésios 6:10; Salmos 73:26; Isaías 41:10; Habacuque 3:19; Salmos 18:32; 1 Crónicas 16:11",
        "Fruto do Espírito|Fruit of the Spirit|Gálatas 5:22-23; João 15:5; João 15:8; Mateus 7:16-20; Colossenses 1:10; Filipenses 1:11; Efésios 5:9; Tiago 3:17-18",
        "Generosidade|Generosity|Atos 20:35; 2 Coríntios 9:6-7; Provérbios 11:25; Lucas 6:38; Provérbios 19:17; 1 João 3:17; Hebreus 13:16; Provérbios 22:9; Mateus 6:3-4; Deuteronómio 15:10",
        "Graça|Grace|Efésios 2:8-9; 2 Coríntios 12:9; Tito 2:11; Romanos 3:23-24; Hebreus 4:16; João 1:16-17; Romanos 5:20; 2 Coríntios 9:8; Tiago 4:6; Romanos 6:14; 2 Pedro 3:18; 1 Pedro 5:10",
        "Honestidade|Honesty|Provérbios 12:22; Efésios 4:25; Colossenses 3:9; Provérbios 11:3; Zacarias 8:16; Provérbios 19:1; Salmos 15:1-2; Provérbios 10:9; Lucas 16:10",
        "Hospitalidade|Hospitality|Hebreus 13:2; Romanos 12:13; 1 Pedro 4:9; Mateus 25:35; Lucas 14:12-14; 3 João 1:5-8; Génesis 18:1-5",
        "Humildade|Humility|Tiago 4:10; Filipenses 2:3-4; Miqueias 6:8; 1 Pedro 5:5-6; Provérbios 22:4; Provérbios 11:2; Mateus 23:12; Provérbios 16:18-19; Colossenses 3:12; Mateus 18:4; Romanos 12:3",
        "Identidade em Cristo|Identity in Christ|2 Coríntios 5:17; Gálatas 2:20; Efésios 2:10; 1 Pedro 2:9; João 1:12; Romanos 8:1; Colossenses 3:3; Salmos 139:14; Efésios 1:4-5; 1 João 3:1",
        "Igreja|The church|Mateus 16:18; Hebreus 10:24-25; Atos 2:42-47; Efésios 4:11-13; 1 Coríntios 12:12-27; Colossenses 1:18; Efésios 5:25-27; Romanos 12:4-5; 1 Pedro 2:9; Mateus 18:20; Atos 20:28",
        "Inveja|Envy|Provérbios 14:30; Tiago 3:16; Gálatas 5:26; 1 Coríntios 13:4; Salmos 37:1; Provérbios 23:17; Êxodo 20:17; 1 Pedro 2:1; Romanos 13:13",
        "Ira|Anger|Efésios 4:26-27; Tiago 1:19-20; Provérbios 15:1; Provérbios 29:11; Colossenses 3:8; Eclesiastes 7:9; Provérbios 14:29; Salmos 37:8; Provérbios 16:32; Mateus 5:22; Efésios 4:31-32",
        "Jejum|Fasting|Mateus 6:16-18; Isaías 58:6-7; Joel 2:12; Esdras 8:23; Atos 13:2-3; Mateus 4:2; Daniel 9:3; Ester 4:16; Lucas 2:37; Mateus 9:15",
        "Jesus Cristo|Jesus Christ|João 14:6; João 1:14; Colossenses 1:15-17; Filipenses 2:9-11; Hebreus 13:8; Isaías 9:6; João 10:11; João 8:12; Mateus 16:16; 1 Timóteo 2:5; Apocalipse 1:8; João 11:25",
        "Justiça|Justice|Miqueias 6:8; Amós 5:24; Mateus 5:6; Isaías 1:17; Provérbios 21:3; Salmos 89:14; Mateus 6:33; Romanos 3:21-22; Provérbios 21:15; Deuteronómio 32:4; Salmos 37:28",
        "Juventude|Youth|1 Timóteo 4:12; Eclesiastes 12:1; Salmos 119:9; 2 Timóteo 2:22; Lamentações 3:27; Provérbios 20:29; Tito 2:6-7; Eclesiastes 11:9; 1 João 2:14; Jeremias 1:7",
        "Liberdade|Freedom|João 8:32; João 8:36; Gálatas 5:1; 2 Coríntios 3:17; Gálatas 5:13; Romanos 8:2; Isaías 61:1; Lucas 4:18; 1 Pedro 2:16; Romanos 6:22",
        "Louvor e adoração|Praise and worship|Salmos 150:6; Salmos 95:1-2; Salmos 100:1-2; João 4:23-24; Hebreus 13:15; Salmos 34:1; Romanos 12:1; Salmos 96:9; Salmos 103:1; Apocalipse 4:11; Salmos 145:3; Salmos 29:2",
        "Medo|Fear|Isaías 41:10; Salmos 23:4; 2 Timóteo 1:7; Salmos 27:1; Salmos 56:3; Josué 1:9; 1 João 4:18; Isaías 43:1; Salmos 34:4; João 14:27; Salmos 118:6; Deuteronómio 31:8; Mateus 10:31",
        "Misericórdia|Mercy|Lamentações 3:22-23; Miqueias 7:18; Salmos 103:8-12; Mateus 5:7; Efésios 2:4-5; Hebreus 4:16; Lucas 6:36; Tito 3:5; Salmos 51:1; Tiago 2:13; Salmos 145:9",
        "Morte e luto|Death and grief|João 11:25-26; 1 Tessalonicenses 4:13-14; Salmos 23:4; Apocalipse 21:4; 1 Coríntios 15:54-57; Filipenses 1:21; 2 Coríntios 5:8; Salmos 116:15; Romanos 14:8; Eclesiastes 3:1-2; Mateus 5:4; Hebreus 9:27",
        "Mulher virtuosa|The virtuous woman|Provérbios 31:10; Provérbios 31:25-30; 1 Pedro 3:3-4; Provérbios 11:16; Provérbios 14:1; Tito 2:3-5; Lucas 1:45; Rute 3:11",
        "Natal|Christmas|Isaías 7:14; Isaías 9:6; Lucas 2:10-11; Mateus 1:21-23; Miqueias 5:2; João 1:14; Lucas 1:30-33; Gálatas 4:4-5; Lucas 2:13-14; Mateus 2:1-2",
        "Obediência|Obedience|João 14:15; Deuteronómio 28:1-2; 1 Samuel 15:22; Tiago 1:22; João 14:23; Atos 5:29; 1 João 5:3; Lucas 11:28; Romanos 6:16; Hebreus 5:8-9; Josué 1:8; Salmos 119:34",
        "Oração|Prayer|Filipenses 4:6; 1 Tessalonicenses 5:17; Mateus 6:6; Mateus 6:9-13; Tiago 5:16; Jeremias 33:3; Marcos 11:24; Mateus 7:7-8; 1 João 5:14-15; Romanos 8:26; Efésios 6:18; Salmos 145:18; Lucas 18:1",
        "Orgulho|Pride|Provérbios 16:18; Provérbios 11:2; Tiago 4:6; 1 João 2:16; Provérbios 29:23; Romanos 12:16; Gálatas 6:3; Lucas 14:11; Provérbios 8:13; Jeremias 9:23-24",
        "Paciência|Patience|Romanos 12:12; Tiago 1:2-4; Gálatas 6:9; Salmos 37:7; Eclesiastes 7:8; Tiago 5:7-8; Isaías 40:31; Romanos 8:25; Colossenses 3:12; Provérbios 14:29; Salmos 27:14; Hebreus 10:36",
        "Palavra de Deus|The Word of God|2 Timóteo 3:16-17; Hebreus 4:12; Salmos 119:105; Salmos 119:11; Isaías 40:8; Mateus 4:4; Josué 1:8; João 1:1; Romanos 10:17; Mateus 24:35; Tiago 1:22; Salmos 19:7-8",
        "Palavras e língua|Words and the tongue|Provérbios 18:21; Tiago 3:5-10; Efésios 4:29; Provérbios 15:1; Provérbios 16:24; Colossenses 4:6; Mateus 12:36-37; Salmos 141:3; Provérbios 21:23; Salmos 19:14; Tiago 1:26",
        "Paz|Peace|João 14:27; Filipenses 4:7; Isaías 26:3; Romanos 5:1; Mateus 5:9; Colossenses 3:15; João 16:33; Salmos 4:8; Romanos 12:18; Hebreus 12:14; 2 Tessalonicenses 3:16; Números 6:26; Salmos 29:11",
        "Pecado|Sin|Romanos 3:23; Romanos 6:23; 1 João 1:8-9; Isaías 59:2; Salmos 51:2-3; Tiago 4:17; Romanos 6:12-14; Salmos 119:11; Hebreus 12:1; Provérbios 28:13; Isaías 1:18",
        "Pensamentos|Thoughts|Filipenses 4:8; Romanos 12:2; Isaías 26:3; 2 Coríntios 10:5; Colossenses 3:2; Provérbios 4:23; Romanos 8:6; 2 Timóteo 1:7; 1 Pedro 1:13",
        "Perdão|Forgiveness|1 João 1:9; Efésios 4:32; Colossenses 3:13; Mateus 6:14-15; Mateus 18:21-22; Salmos 103:12; Isaías 43:25; Marcos 11:25; Lucas 6:37; Miqueias 7:18-19; Atos 3:19; Salmos 32:1-2",
        "Perseverança|Perseverance|Gálatas 6:9; Hebreus 12:1-2; Tiago 1:12; Romanos 5:3-4; 1 Coríntios 15:58; Filipenses 3:13-14; 2 Timóteo 4:7; Mateus 24:13; Hebreus 10:36; Apocalipse 2:10; Tiago 1:4",
        "Pobres|The poor|Provérbios 19:17; Provérbios 14:31; Deuteronómio 15:11; Mateus 25:40; Lucas 14:13-14; Tiago 2:5; Salmos 41:1; Provérbios 22:9; Isaías 58:7; Gálatas 2:10",
        "Promessas de Deus|God's promises|2 Coríntios 1:20; Números 23:19; Josué 21:45; Hebreus 10:23; 2 Pedro 1:4; Isaías 41:10; Jeremias 29:11; Romanos 4:20-21; 2 Pedro 3:9; Salmos 145:13",
        "Proteção|Protection|Salmos 91:1-2; Salmos 91:11; Salmos 121:7-8; Provérbios 18:10; 2 Tessalonicenses 3:3; Salmos 46:1; Isaías 54:17; Salmos 34:7; Deuteronómio 31:6; Salmos 32:7; Isaías 43:2; Salmos 4:8",
        "Provisão|Provision|Filipenses 4:19; Mateus 6:31-33; Salmos 23:1; Salmos 37:25; 2 Coríntios 9:8; Salmos 34:10; Mateus 7:11; Génesis 22:14; Lucas 12:24; Salmos 84:11; Salmos 145:15-16",
        "Pureza|Purity|1 Coríntios 6:18-20; 1 Tessalonicenses 4:3-5; Hebreus 13:4; Mateus 5:28; Salmos 119:9; 2 Timóteo 2:22; Filipenses 4:8; Mateus 5:8; Jó 31:1; Provérbios 4:23",
        "Restauração|Restoration|Joel 2:25; Salmos 23:3; 1 Pedro 5:10; Jeremias 30:17; Salmos 51:12; Isaías 61:7; Atos 3:19-21; Jó 42:10; Salmos 126:1-3; 2 Coríntios 5:17",
        "Ressurreição|Resurrection|1 Coríntios 15:3-4; João 11:25; Mateus 28:5-6; Romanos 6:4-5; 1 Coríntios 15:20-22; 1 Pedro 1:3; Romanos 10:9; Filipenses 3:10-11; 1 Tessalonicenses 4:16; Lucas 24:6-7; João 20:27-29",
        "Sabedoria|Wisdom|Tiago 1:5; Provérbios 1:7; Provérbios 9:10; Provérbios 2:6; Provérbios 3:13; Colossenses 3:16; Tiago 3:17; Eclesiastes 7:12; Provérbios 4:7; Salmos 90:12; Provérbios 16:16; 1 Coríntios 1:25",
        "Salvação|Salvation|Efésios 2:8-9; Romanos 10:9-10; João 3:16; Atos 4:12; Romanos 6:23; João 14:6; Tito 3:5; Atos 16:31; 2 Coríntios 5:17; Romanos 5:8; João 1:12; Romanos 1:16; 1 Timóteo 2:4",
        "Santa Ceia|The Lord's Supper|Lucas 22:19-20; 1 Coríntios 11:23-26; Mateus 26:26-28; 1 Coríntios 10:16-17; João 6:35; Marcos 14:22-24; 1 Coríntios 11:27-29",
        "Santidade|Holiness|1 Pedro 1:15-16; Hebreus 12:14; Levítico 20:26; Romanos 12:1-2; 2 Coríntios 7:1; 1 Tessalonicenses 4:7; Efésios 1:4; Isaías 6:3; Apocalipse 4:8; 2 Timóteo 1:9",
        "Segunda vinda de Cristo|The second coming|João 14:3; Atos 1:11; 1 Tessalonicenses 4:16-17; Mateus 24:30; Mateus 24:42-44; Apocalipse 22:12; Tito 2:13; Hebreus 9:28; 2 Pedro 3:10; Apocalipse 1:7; Filipenses 3:20",
        "Servir|Serving|Marcos 10:45; Gálatas 5:13; 1 Pedro 4:10; Mateus 20:26-28; João 13:14-15; Colossenses 3:23-24; Filipenses 2:5-7; Romanos 12:11; Josué 24:15; Hebreus 6:10; Mateus 25:40",
        "Soberania de Deus|God's sovereignty|Salmos 103:19; Isaías 46:9-10; Romanos 8:28; Provérbios 19:21; Daniel 4:35; Efésios 1:11; Salmos 115:3; Jó 42:2; Isaías 55:8-9; Colossenses 1:17",
        "Sofrimento|Suffering|Romanos 8:18; Romanos 8:28; Tiago 1:2-4; 1 Pedro 4:12-13; 2 Coríntios 4:16-18; Salmos 34:19; 1 Pedro 5:10; João 16:33; Romanos 5:3-5; Salmos 46:1; Isaías 43:2; 2 Coríntios 12:9",
        "Solidão|Loneliness|Deuteronómio 31:6; Salmos 68:6; Mateus 28:20; Isaías 41:10; Salmos 25:16; Hebreus 13:5; João 14:18; Salmos 27:10; Salmos 139:7-10; Romanos 8:38-39",
        "Tentação|Temptation|1 Coríntios 10:13; Tiago 1:12-14; Mateus 26:41; Hebreus 2:18; Hebreus 4:15; Tiago 4:7; Efésios 6:11; 1 Pedro 5:8-9; Gálatas 5:16; Provérbios 1:10; 2 Pedro 2:9",
        "Trabalho|Work|Colossenses 3:23-24; Provérbios 14:23; Eclesiastes 9:10; 2 Tessalonicenses 3:10; Provérbios 16:3; Provérbios 12:11; Salmos 90:17; 1 Coríntios 15:58; Provérbios 6:6-8; Génesis 2:15; Efésios 4:28; 1 Tessalonicenses 4:11-12",
        "Tristeza|Sadness|Salmos 34:18; Salmos 42:11; Salmos 40:1-3; Isaías 41:10; Mateus 11:28; Salmos 147:3; 2 Coríntios 4:8-9; Salmos 30:5; João 16:20; Salmos 143:7-8; 1 Pedro 5:7; Isaías 61:3",
        "Unidade|Unity|Salmos 133:1; João 17:21; Efésios 4:3-6; 1 Coríntios 1:10; Romanos 12:16; Filipenses 2:2; Colossenses 3:14; 1 Pedro 3:8; Romanos 15:5-6; Gálatas 3:28",
        "Velhice|Old age|Isaías 46:4; Salmos 71:9; Salmos 71:18; Salmos 92:14; Provérbios 16:31; Jó 12:12; Tito 2:2-3; Salmos 90:12; 2 Coríntios 4:16",
        "Vida eterna|Eternal life|João 3:16; João 10:28; Romanos 6:23; 1 João 5:11-13; João 17:3; João 11:25-26; Tito 3:7; João 5:24; 1 João 2:25; Daniel 12:2; Mateus 25:46; João 6:40",
        "Vitória|Victory|1 Coríntios 15:57; Romanos 8:37; 1 João 5:4; Deuteronómio 20:4; 2 Coríntios 2:14; Provérbios 21:31; Salmos 60:12; João 16:33; Apocalipse 3:21; Isaías 54:17",
        "Vontade de Deus|God's will|Romanos 12:2; 1 Tessalonicenses 5:16-18; 1 Tessalonicenses 4:3; Mateus 6:10; 1 João 2:17; Efésios 5:17; Mateus 7:21; Miqueias 6:8; Salmos 143:10; João 6:40");

    private static List<Topic> all;
    /** Every subject, in alphabetical order (Portuguese, without accents counting). */
    static synchronized List<Topic> all() {
        if (all != null) return all;
        List<Topic> out = new ArrayList<>();
        for (String line : DATA.split("\n")) {
            String[] f = line.split("\\|"); List<String> refs = new ArrayList<>();
            for (String r : f[2].split(";")) if (!r.trim().isEmpty()) refs.add(r.trim());
            out.add(new Topic(f[0], f[1], refs));
        }
        out.sort((a, b) -> fold(a.name).compareTo(fold(b.name)));
        return all = Collections.unmodifiableList(out);
    }
    static String fold(String s) { return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim(); }
    /** Subjects whose name (Portuguese or English) has every word typed, accents ignored. */
    static List<Topic> search(String query) {
        String q = fold(query); if (q.isEmpty()) return all();
        List<Topic> out = new ArrayList<>();
        for (Topic t : all()) { String hay = fold(t.name) + " " + fold(t.english); boolean ok = true; for (String w : q.split("\\s+")) if (!hay.contains(w)) { ok = false; break; } if (ok) out.add(t); }
        return out;
    }
    static Topic named(String name) { String f = fold(name); for (Topic t : all()) if (fold(t.name).equals(f) || fold(t.english).equals(f)) return t; return null; }
    /** The first ones shown on the study screen. */
    static final String[] POPULAR = {"Agradecimento", "Ansiedade", "Fé", "Perdão", "Esperança", "Paz", "Oração", "Família", "Medo", "Força"};
    static List<Topic> popular() { List<Topic> out = new ArrayList<>(); for (String n : POPULAR) { Topic t = named(n); if (t != null) out.add(t); } return out; }
    /** The passages of a subject, as written (relevance) or in the order of the books of the Bible. */
    static List<BibleReferences.Reference> passages(Topic t, boolean bibleOrder) {
        List<BibleReferences.Reference> out = new ArrayList<>();
        for (String r : t.refs) { BibleReferences.Reference ref = BibleReferences.lookup(r); if (ref != null) out.add(ref); }
        if (bibleOrder) {
            List<String> books = BibleReferences.books(true);
            out.sort(Comparator.comparingInt((BibleReferences.Reference r) -> books.indexOf(r.book)).thenComparingInt(r -> r.chapter).thenComparingInt(r -> r.verse));
        }
        return out;
    }
    /** "Agradecimento\nSalmos 92:1-2\nBom é render graças…\n\n…" to copy or share a whole subject. */
    static String shareText(Topic t, List<String[]> titleAndText) {
        StringBuilder b = new StringBuilder(t.name).append("\n\n");
        for (String[] p : titleAndText) { b.append(p[0]).append('\n'); if (p[1] != null && !p[1].isEmpty()) b.append(p[1]).append('\n'); b.append('\n'); }
        return b.toString().trim();
    }
}
