import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Shared map data and JSON persistence for the game and its map editor. */
public final class MapLayout {
    public static final String FILE_NAME = "mapa-rpg.json";
    private static final String FORMAT = "changed-rpg-map";
    private static final int CURRENT_VERSION = 12;
    private static final int MAX_ROOMS = 200;
    private static final int MAX_TITLE_LENGTH = 80;
    private static final int MAX_TEXT_LENGTH = 12000;
    private static final int MAX_BUTTONS_PER_ROOM = 50;
    public static final List<String> SKILLS = Collections.unmodifiableList(Arrays.asList(
            "Atletismo", "Acrobacia", "Furtividade", "Religião", "Adestrar",
            "Intuição", "Medicina", "Percepção", "Atuação", "Persuasão",
            "Autocontrole", "Pontaria"));
    public static final List<String> PLAYER_STATS = Collections.unmodifiableList(Arrays.asList(
            "Força", "Destreza", "Inteligência", "Resistência", "Sorte"));
    public static final List<CampaignButtonDefinition> CAMPAIGN_BUTTONS = Collections.unmodifiableList(Arrays.asList(
            campaign(1, "r1.goo.resist_first", "RESISTIR!  [3 ENERGIA]"),
            campaign(1, "r1.goo.resist_retry", "TENTAR NOVAMENTE  [5 ENERGIA]"),
            campaign(1, "r1.goo.touch", "TOCAR NA GOSMA"),
            campaign(1, "r1.goo.leave", "DEIXAR A GOSMA"),
            campaign(1, "r1.goo.confirm", "TOCAR MESMO ASSIM"),
            campaign(1, "r1.inspect.ducts", "VERIFICAR OS DUTOS"),
            campaign(1, "r1.inspect.documents", "VERIFICAR OS DOCUMENTOS"),
            campaign(1, "r1.inspect.capsule", "VERIFICAR A CÁPSULA"),
            campaign(1, "r1.inspect.camera", "VERIFICAR A MÁQUINA DE FOTOS"),
            campaign(1, "r1.inspect.goo", "VERIFICAR A GOSMA"),
            campaign(1, "r1.duct.continue", "CONTINUAR"),
            campaign(1, "r1.duct.check_again", "VERIFICAR OS DUTOS NOVAMENTE"),
            campaign(1, "r1.duct.fight", "LUTAR"),
            campaign(1, "r1.duct.third_check", "VERIFICAR O DUTO PELA TERCEIRA VEZ"),
            campaign(1, "r1.room.proceed", "PROSSEGUIR PARA A PRÓXIMA SALA"),
            campaign(1, "r1.base.read_medicine", "LER LIVRO DE MEDICINA"),
            campaign(1, "r1.base.train_weight", "TREINAR COM PESO"),
            campaign(1, "r1.base.collect_container", "PEGAR RECIPIENTE DE VIDRO"),
            campaign(1, "r1.base.remove_latex", "REMOVER LÁTEX DO CORPO"),
            campaign(1, "r1.base.clean_equipment", "LIMPAR ESCUDO / ARMADURA"),
            campaign(1, "r1.base.remove_wall_goo", "RETIRAR A GOSMA DA PAREDE"),
            campaign(1, "r1.base.clean_floor_goo", "RETIRAR VESTÍGIOS DE GOSMA DO CHÃO"),
            campaign(1, "r1.base.seal_vent", "TAMPAR A VENTILAÇÃO"),
            campaign(1, "r1.base.repair_computer", "CONCERTAR O COMPUTADOR"),
            campaign(1, "r1.base.connect_computer", "CONECTAR O COMPUTADOR"),
            campaign(1, "r1.base.open_computer", "MEXER NO COMPUTADOR"),
            campaign(1, "r1.base.upgrade_robot", "APRIMORAR O ROBÔ"),
            campaign(1, "r1.base.craft", "CRAFTAR ALGO"),
            campaign(1, "r1.base.think_idea", "PENSAR EM ALGUMA IDEIA"),
            campaign(1, "r1.base.sleep", "DORMIR"),
            campaign(2, "r2.documents.next", "PRÓXIMO DOCUMENTO"),
            campaign(2, "r2.documents.stop", "PARAR DE LER"),
            campaign(2, "r2.knight.warning.continue", "PROSSEGUIR E ABRIR A PORTA"),
            campaign(2, "r2.knight.warning.back", "VOLTAR"),
            campaign(2, "r2.knight.fight", "LUTAR"),
            campaign(2, "r2.knight.flee", "FUGIR"),
            campaign(2, "r2.knight.enter_right", "ENTRAR NA SALA À DIREITA"),
            campaign(2, "r2.knight.return_base", "VOLTAR À SUA BASE/PRIMEIRA SALA"),
            campaign(2, "r2.return.third_room", "IR À 3ª SALA / LARANJEIRA"),
            campaign(2, "r2.documents.open", "VER OS DOCUMENTOS"),
            campaign(2, "r2.scientist.take_knife", "PEGAR A FACA DA MESA"),
            campaign(2, "r2.crates.search", "PROCURAR UTILITÁRIOS NAS CAIXAS"),
            campaign(2, "r2.crates.search_again", "PROCURAR NAS CAIXAS NOVAMENTE"),
            campaign(2, "r2.crates.disassemble", "DESMONTAR AS CAIXAS DE PAPELÃO"),
            campaign(2, "r2.collect.containers", "PEGAR RECIPIENTES DE VIDRO"),
            campaign(2, "r2.door.investigate_left", "INVESTIGAR A PORTA DA ESQUERDA"),
            campaign(2, "r2.door.investigate_right", "INVESTIGAR A PORTA DA DIREITA"),
            campaign(2, "r2.door.open_right", "ABRIR A PORTA DA DIREITA"),
            campaign(2, "r2.door.open_left_code", "USAR CÓDIGO 0189 // ABRIR PORTA DA ESQUERDA"),
            campaign(2, "r2.door.enter_left", "ENTRAR NA SALA DA ESQUERDA"),
            campaign(2, "r2.return.first_room", "VOLTAR À SALA ANTERIOR"),
            campaign(3, "r3.orange.collect", "COLETAR 1 LARANJA DA ÁRVORE"),
            campaign(3, "r3.crates.search", "PROCURAR NAS CAIXAS"),
            campaign(3, "r3.crates.code_found", "CÓDIGO ENCONTRADO NA PAREDE // 0189"),
            campaign(3, "r3.crates.disassemble", "DESMONTAR AS CAIXAS DE PAPELÃO"),
            campaign(3, "r3.return.circular_room", "VOLTAR À SALA CIRCULAR"),
            campaign(4, "r4.collect.container", "PEGAR RECIPIENTE DE VIDRO"),
            campaign(4, "r4.boxes.inspect", "VER AS CAIXAS TRANCADAS"),
            campaign(4, "r4.boxes.force", "TENTAR QUEBRAR A CAIXA À FORÇA"),
            campaign(4, "r4.boxes.lockpick", "TENTAR ABRIR UMA CAIXA COM LOCKPICK"),
            campaign(4, "r4.boxes.progress", "CAIXAS ABERTAS"),
            campaign(4, "r4.boxes.complete", "CAIXAS DE FERRO // 2/2 ABERTAS"),
            campaign(4, "r4.enter.fifth_room", "IR ATÉ A 5ª SALA"),
            campaign(4, "r4.return.circular_room", "VOLTAR À SALA CIRCULAR"),
            campaign(5, "r5.enter.warehouse", "IR PARA A PORTA DA ESQUERDA"),
            campaign(5, "r5.computer.retrieve", "RETIRAR O COMPUTADOR"),
            campaign(5, "r5.computer.collected", "COMPUTADOR // JÁ LEVADO À BASE"),
            campaign(5, "r5.computer.broken", "COMPUTADOR // QUEBRADO"),
            campaign(5, "r5.crates.search", "VASCULHAR AS CAIXAS PEQUENAS"),
            campaign(5, "r5.crates.searched", "CAIXAS PEQUENAS // JÁ VASCULHADAS"),
            campaign(5, "r5.door.closed", "PORTA AO FINAL DO CORREDOR // FECHADA"),
            campaign(5, "r5.return.fourth_room", "VOLTAR À SALA 04"),
            campaign(6, "r6.computer.retrieve", "LEVAR COMPUTADOR RESERVA PARA A BASE"),
            campaign(6, "r6.crates.loot", "LOOTEAR AS CAIXAS DO ARMAZÉM"),
            campaign(6, "r6.crates.complete", "CAIXAS DO ARMAZÉM // 5/5 VASCULHADAS"),
            campaign(6, "r6.crates.disassemble", "DESMONTAR CAIXAS PARA PEGAR PAPELÃO"),
            campaign(6, "r6.crates.cardboard_complete", "PAPELÃO DO ARMAZÉM // 5/5"),
            campaign(6, "r6.return.fifth_room", "VOLTAR AO CORREDOR")));

    private static CampaignButtonDefinition campaign(int roomId, String id, String label) {
        return new CampaignButtonDefinition(roomId, id, label);
    }

    private static String defaultCampaignDescription(String id) {
        switch (id) {
            case "r1.goo.resist_first":
                return "Você tenta balançar a mão para se livrar da gosma. O resultado depende do teste de Força.";
            case "r1.goo.resist_retry":
                return "Você tenta novamente arrancar a gosma do braço. O desfecho depende do teste de Força.";
            case "r1.goo.touch":
            case "r1.goo.confirm":
                return "Ao tocar na gosma, ela gruda em sua mão e começa a se espalhar rapidamente pelo seu corpo!";
            case "r1.goo.leave":
                return "Você decide deixar a gosma em paz e se afasta dela. A sala volta a ficar como estava.";
            case "r1.inspect.ducts":
                return "Você se aproxima do duto e tenta ouvir o que há do outro lado. Você ouve algo se rastejando por lá. Por segurança, prefere se afastar.";
            case "r1.inspect.documents":
                return "Você lê algumas coisas sobre látex, criaturas gosmentas e um vírus mundial. Tudo isso é muito confuso, já que muitas páginas estão rasgadas ou danificadas. Mas uma coisa escrita com caneta vermelha chama sua atenção: **\"NÃO TOQUE NA GOSMA OU NELES DE JEITO NENHUM\"**.\n\nVocê acha aquilo meio assustador.";
            case "r1.inspect.capsule":
                return "Por sorte, seu corpo não tem nenhum arranhão. A cápsula parecia ter uma parte de vidro, mas, após verificar melhor, você percebe que é algo semelhante a plástico.";
            case "r1.inspect.camera":
                return "Você começa a mexer nela e, do completo nada, a máquina dispara um flash na sua cara. Você se sente meio desconfortável com isso. Talvez tenha alguém te assistindo?...";
            case "r1.inspect.goo":
                return "Você se aproxima da gosma. Ela começa a se mexer?...";
            case "r1.duct.continue":
                return "Você ouve algo se movendo dentro da ventilação, tem um som gosmento...";
            case "r1.duct.check_again":
                return "Você começa a observar e percebe uma gosma maior, totalmente branca, indo em sua direção. Você dá um salto para trás e a gosma segue entrando na sala.";
            case "r1.duct.fight":
                return "Uma gosma branca surge pelo duto e se prepara para atacar.";
            case "r1.duct.third_check":
                return "Após a luta, você verifica o duto pela terceira vez e encontra um botão. Você o aperta e ouve um clique na sala.";
            case "r1.room.proceed":
                return "Você passa pela porta e segue para a próxima sala, de formato circular, com caixas nos cantos e uma mesa com frascos, documentos e uma máscara rasgada.";
            case "r1.base.read_medicine":
                return "Você lê uma parte do livro e aprende procedimentos médicos úteis. Ao concluir as três partes, Medicina melhora permanentemente.";
            case "r1.base.train_weight":
                return "Você começa a levantar o peso repetidamente, sentindo seus músculos trabalharem. Depois de alguns minutos, termina o treino mais forte.";
            case "r1.base.collect_container":
                return "Você encontra um pequeno recipiente de vidro que pode servir para preparar alguma mistura.";
            case "r1.base.remove_latex":
                return "Você escolhe quanta energia gastar para remover parte da infecção acumulada no corpo.";
            case "r1.base.clean_equipment":
                return "Você limpa o látex acumulado no escudo e na armadura.";
            case "r1.base.remove_wall_goo":
                return "Você pega um material e começa a retirar a gosma da parede. O resultado do teste determina se ela cai no chão ou vai para o duto.";
            case "r1.base.clean_floor_goo":
                return "Você usa uma caixa para arrastar os vestígios da gosma até o duto. Após várias tentativas, consegue limpar o chão.";
            case "r1.base.seal_vent":
                return "Você coloca várias caixas de papelão sobre a entrada da ventilação. Espera não ter que abrir aquilo novamente...";
            case "r1.base.repair_computer":
                return "Você leva o computador destruído para a base e começa a consertá-lo. Depois de bastante tempo, ele volta a funcionar.";
            case "r1.base.connect_computer":
                return "Você conecta o computador à base e torce para que ele ligue. Por sorte, o computador inicia.";
            case "r1.base.open_computer":
                return "Você abre o computador da base para consultar os arquivos e treinamentos disponíveis.";
            case "r1.base.upgrade_robot":
                return "Você abre as opções para aprimorar o mini robô.";
            case "r1.base.craft":
                return "Você abre a bancada para consultar e criar receitas.";
            case "r1.base.think_idea":
                return "Você reflete sobre os materiais que encontrou e tenta imaginar uma forma de usá-los para criar algo.";
            case "r1.base.sleep":
                return "Você se prepara para descansar na base. O que acontece durante a noite depende das condições atuais.";
            case "r2.documents.next":
                return "Você continua a leitura do registro sobre a Pale e os acontecimentos no laboratório.";
            case "r2.documents.stop":
                return "Você encerra a leitura dos documentos.";
            case "r2.knight.warning.continue":
                return "Você decide abrir a porta apesar do pressentimento e encontra o Knight Latex no corredor.";
            case "r2.knight.warning.back":
                return "Você decide esperar antes de entrar no corredor.";
            case "r2.knight.fight":
                return "O Knight Latex bloqueia sua passagem e se prepara para atacar.";
            case "r2.knight.flee":
                return "Você corre em direção à primeira sala. O resultado depende do teste de Destreza.";
            case "r2.knight.enter_right":
                return "Olhando direito agora, você vê uma laranjeira com algumas laranjas e caixas logo atrás da árvore.";
            case "r2.knight.return_base":
            case "r2.return.first_room":
                return "Você volta à sala anterior, que agora pode ser usada como uma pequena base.";
            case "r2.return.third_room":
                return "Você retorna à sala da laranjeira e às caixas que deixou para trás.";
            case "r2.documents.open":
                return "Dia 14/04/2014 — Um novo vírus foi descoberto. O nome desse vírus é Pale. Ele é fatal e altamente contagioso. Recomenda-se a todos não saírem de casa...";
            case "r2.scientist.take_knife":
                return "Você pega a faca posicionada na mesa. Ela pode ajudar em situações perigosas.";
            case "r2.crates.search":
            case "r2.crates.search_again":
                return "Você começa a procurar entre as caixas por itens que ainda possam ser úteis.";
            case "r2.crates.disassemble":
                return "Você começa a arrancar pedaços das caixas, separando o papelão para utilizar mais tarde.";
            case "r2.collect.containers":
                return "Você encontra recipientes de vidro entre os materiais de experimento e os guarda.";
            case "r2.door.investigate_left":
                return "Você se aproxima da porta esquerda. Atrás dela há um pequeno corredor, mas a porta está trancada e não parece ceder.";
            case "r2.door.investigate_right":
                return "Você examina a porta direita. Ela dá acesso a um pequeno corredor e a fechadura parece funcionar normalmente.";
            case "r2.door.open_right":
                return "Você abre a porta direita e vê a sombra de uma criatura alta no corredor. Não parece uma boa ideia entrar despreparado.";
            case "r2.door.open_left_code":
                return "Você digita o código 0189. A porta se abre, revelando caixas de ferro e uma janela para a cidade destruída.";
            case "r2.door.enter_left":
                return "Você entra novamente na sala das caixas de ferro e da janela que dá para a cidade destruída.";
            case "r3.orange.collect":
                return "A árvore produz laranjas rapidamente, mas você pega apenas uma por dia para não acabar com todas de uma vez.";
            case "r3.crates.search":
                return "Você se aproxima das caixas atrás da árvore e começa a procurar algo útil.";
            case "r3.crates.code_found":
                return "O código 0189 está escrito na parede e pode abrir a porta trancada à esquerda da sala circular.";
            case "r3.crates.disassemble":
                return "Você começa a separar as caixas atrás da árvore, arrancando pedaços de papelão para guardar e usar mais tarde.";
            case "r3.return.circular_room":
                return "Você volta para a sala circular, levando consigo o que encontrou na sala da laranjeira.";
            case "r4.collect.container":
                return "Você encontra um recipiente de vidro intacto em uma prateleira perto da janela. Ele pode ser reutilizado para preparar suco.";
            case "r4.boxes.inspect":
                return "As caixas parecem ter coisas valiosas. Você pode tentar quebrá-las à força, mesmo com grandes chances de falhar.";
            case "r4.boxes.force":
                return "Você tenta quebrar uma caixa de ferro. O resultado do teste determina se consegue abri-la ou se se machuca.";
            case "r4.boxes.lockpick":
                return "Você tenta abrir o cadeado de uma caixa de ferro com o lockpick.";
            case "r4.boxes.progress":
                return "As caixas de ferro abertas e as tentativas realizadas são mostradas conforme seu progresso.";
            case "r4.boxes.complete":
                return "As duas caixas de metal deste corredor já foram abertas.";
            case "r4.enter.fifth_room":
                return "Você abre a porta e encontra um corredor coberto por poças de látex, caixas pequenas e computadores abandonados.";
            case "r4.return.circular_room":
                return "Você volta para a sala circular. A porta à esquerda continua destrancada.";
            case "r5.enter.warehouse":
                return "Você atravessa o corredor coberto de látex e entra em um armazém cheio de caixas.";
            case "r5.computer.retrieve":
                return "Você tenta retirar o computador e carregá-lo até a base. O resultado depende dos testes realizados no corredor e no transporte.";
            case "r5.computer.collected":
                return "Você já conseguiu levar um computador para sua base.";
            case "r5.computer.broken":
                return "O computador caiu e foi completamente destruído.";
            case "r5.crates.search":
                return "Você começa a vasculhar as pequenas caixas do corredor em busca de itens úteis.";
            case "r5.crates.searched":
                return "Essas caixas só podiam ser vasculhadas uma vez e não podem ser desmontadas.";
            case "r5.door.closed":
                return "A porta no fim do corredor ainda não pode ser aberta nesta etapa.";
            case "r5.return.fourth_room":
                return "Você retorna à sala das caixas de ferro, atravessando o corredor de látex se necessário.";
            case "r6.computer.retrieve":
                return "Você tenta levar o computador reserva do armazém até a base.";
            case "r6.crates.loot":
                return "Você decide procurar algo útil entre as caixas do armazém.";
            case "r6.crates.complete":
                return "Você já vasculhou todas as caixas do armazém.";
            case "r6.crates.disassemble":
                return "Você desmonta as caixas e separa o papelão para guardar.";
            case "r6.crates.cardboard_complete":
                return "Você já retirou todo o papelão aproveitável dessas caixas.";
            case "r6.return.fifth_room":
                return "Você consegue voltar ao corredor principal da sala 05.";
            default:
                return "";
        }
    }

    public static CampaignButtonDefinition campaignButton(String id) {
        for (CampaignButtonDefinition button : CAMPAIGN_BUTTONS) {
            if (button.id.equals(id))
                return button;
        }
        return null;
    }

    public static List<CampaignButtonDefinition> campaignButtonsForRoom(int roomId) {
        List<CampaignButtonDefinition> result = new ArrayList<>();
        for (CampaignButtonDefinition button : CAMPAIGN_BUTTONS) {
            if (button.roomId == roomId)
                result.add(button);
        }
        return result;
    }

    public final List<Room> rooms = new ArrayList<>();
    public final Set<Connection> connections = new LinkedHashSet<>();
    public final Map<String, LootTable> lootTables = new LinkedHashMap<>();
    public final Map<String, EnemyDefinition> enemies = new LinkedHashMap<>();
    public int nextId = 1;
    public int nextButtonId = 1;

    public enum Shape {
        RECTANGLE("Retangular"),
        OCTAGON("Octogonal");

        private final String label;

        Shape(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum ButtonAction {
        MESSAGE("Mostrar texto"),
        MOVE("Mover para sala"),
        INVENTORY("Modificar inventário"),
        COMBAT("Iniciar combate"),
        SKILL_CHECK("Teste de perícia"),
        CHANCE_CHECK("Teste de chance"),
        LOOT("Abrir caixa de loot");

        private final String label;

        ButtonAction(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum InventoryOperation {
        ADD("Adicionar"),
        REMOVE("Remover");

        private final String label;

        InventoryOperation(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum LootRarity {
        COMMON("Comum"),
        UNCOMMON("Incomum"),
        RARE("Raro"),
        VERY_RARE("Muito raro"),
        LEGENDARY("Lendário");

        private final String label;

        LootRarity(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public static final class LootEntry {
        public String itemName;
        public LootRarity rarity;
        public int weight;
        public int minAmount;
        public int maxAmount;

        public LootEntry(String itemName, LootRarity rarity, int weight,
                int minAmount, int maxAmount) {
            this.itemName = itemName;
            this.rarity = rarity;
            this.weight = weight;
            this.minAmount = minAmount;
            this.maxAmount = maxAmount;
        }

        @Override
        public String toString() {
            return itemName + "  ·  " + rarity + "  ·  peso " + weight
                    + "  ·  " + minAmount + "-" + maxAmount;
        }
    }

    public static final class LootTable {
        public final String id;
        public String name;
        public final List<LootEntry> entries = new ArrayList<>();
        public int energyCost;
        public int repeatEnergyCost;
        public int alternateEnergyCost;
        public int maxUses;
        public int maxItems;
        public int drawsPerUse;
        public boolean allowDuplicates;
        public String testSkillName;
        public int testDifficulty;
        public int alternateTestDifficulty;
        public int uncommonMinScore;
        public int uncommonChance;
        public int rareMinScore;
        public int rareChance;
        public int veryRareMinScore;
        public int veryRareChance;
        public int legendaryMinScore;
        public int legendaryChance;

        public LootTable(String id, String name) {
            this.id = id;
            this.name = name;
            this.maxItems = 1;
            this.drawsPerUse = 1;
            this.testSkillName = "";
            this.uncommonMinScore = 8;
            this.uncommonChance = 30;
            this.rareMinScore = 12;
            this.rareChance = 45;
            this.veryRareMinScore = 18;
            this.veryRareChance = 12;
            this.legendaryMinScore = 22;
            this.legendaryChance = 5;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public static final class EnemyDefinition {
        public final String id;
        public String name;
        public int maxHp;
        public String openingText;
        public final List<EnemyAbility> abilities = new ArrayList<>();

        public EnemyDefinition(String id, String name, int maxHp, String openingText) {
            this.id = id;
            this.name = name;
            this.maxHp = maxHp;
            this.openingText = openingText;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public static final class EnemyAbility {
        public String name;
        public int chancePercent;
        public int damage;
        public String damageDice;
        public int infection;
        public int healing;
        public String healingDice;
        public int nextActionBonus;
        public String narrative;
        public String failureDescription;
        public String deathEnding;
        public final List<String> debuffStatuses = new ArrayList<>();
        public final List<String> debuffSkills = new ArrayList<>();
        public int playerDebuffAmount;
        public int playerDebuffTurns;

        public EnemyAbility(String name) {
            this.name = name;
            this.chancePercent = 100;
            this.damageDice = "";
            this.healingDice = "";
            this.narrative = "";
            this.failureDescription = "";
            this.deathEnding = "";
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum EnemyType {
        WHITE_GOO("Gosma branca"),
        KNIGHT_LATEX("Knight Latex");

        private final String label;

        EnemyType(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum CampaignProgressRequirement {
        NONE("Nenhum"),
        SECOND_ROOM_VISITED("Visitou a sala 2"),
        THIRD_ROOM_VISITED("Visitou a sala 3"),
        FOURTH_ROOM_VISITED("Visitou a sala 4"),
        KNIGHT_DEFEATED("Derrotou o Knight Latex"),
        BASE_UNLOCKED("Liberou a base"),
        FIFTH_ROOM_VISITED("Visitou a sala 5"),
        WAREHOUSE_VISITED("Descobriu o armazém"),
        GOO_ENEMY_DEFEATED("Derrotou a gosma");

        private final String label;

        CampaignProgressRequirement(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public static final class Room {
        public final int id;
        public String title;
        public String text;
        public double x;
        public double y;
        public boolean visible;
        public Shape shape;
        public double width;
        public double height;
        public final List<RoomButton> buttons = new ArrayList<>();
        public final Map<String, CampaignButtonOverride> campaignButtonOverrides = new LinkedHashMap<>();

        public Room(int id, String title, String text, double x, double y, boolean visible) {
            this(id, title, text, x, y, visible, defaultGeometry(id));
        }

        private Room(int id, String title, String text, double x, double y,
                boolean visible, Geometry geometry) {
            this(id, title, text, x, y, visible, geometry.shape, geometry.width, geometry.height);
        }

        public Room(int id, String title, String text, double x, double y, boolean visible,
                Shape shape, double width, double height) {
            this.id = id;
            this.title = title;
            this.text = text;
            this.x = x;
            this.y = y;
            this.visible = visible;
            this.shape = shape;
            this.width = width;
            this.height = height;
            snapToGrid();
        }

        public void snapToGrid() {
            x = snapCenterToGrid(x, width);
            y = snapCenterToGrid(y, height);
        }

        @Override
        public String toString() {
            return "#" + id + " " + title;
        }
    }

    public static final class RoomButton {
        public final int id;
        public String label;
        public ButtonAction action;
        public String text;
        public int targetRoomId;
        public String itemName;
        public String lootTableId;
        public int itemQuantity;
        public InventoryOperation inventoryOperation;
        public EnemyType enemyType;
        public String enemyId;
        public String skillName;
        public int difficulty;
        public int chancePercent;
        public String failureText;
        public int energyCost;
        public String requiredItemName;
        public int requiredItemQuantity;
        public String requiredSkillName;
        public int requiredSkillValue;
        public CampaignProgressRequirement requiredProgress;
        public int hpEffect;
        public int energyEffect;
        public int infectionEffect;
        public int daysEffect;
        /** Zero means unlimited. */
        public int maxUses;

        public RoomButton(int id, String label) {
            this.id = id;
            this.label = label;
            this.action = ButtonAction.MESSAGE;
            this.text = "";
            this.itemName = "";
            this.lootTableId = "";
            this.itemQuantity = 1;
            this.inventoryOperation = InventoryOperation.ADD;
            this.enemyType = EnemyType.WHITE_GOO;
            this.enemyId = "white_goo";
            this.skillName = "Percepção";
            this.difficulty = 10;
            this.chancePercent = 50;
            this.failureText = "";
            this.requiredItemName = "";
            this.requiredItemQuantity = 1;
            this.requiredSkillName = "";
            this.requiredProgress = CampaignProgressRequirement.NONE;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public static final class CampaignButtonDefinition {
        public final int roomId;
        public final String id;
        public final String defaultLabel;
        public final String defaultDescription;

        private CampaignButtonDefinition(int roomId, String id, String defaultLabel) {
            this.roomId = roomId;
            this.id = id;
            this.defaultLabel = defaultLabel;
            this.defaultDescription = defaultCampaignDescription(id);
        }

        @Override
        public String toString() {
            return defaultLabel;
        }
    }

    public static final class CampaignButtonOverride {
        public String label;
        public boolean visible;
        public String afterClickDescription;
        public String storyOverride;

        public CampaignButtonOverride(String label, boolean visible) {
            this(label, visible, "", "");
        }

        public CampaignButtonOverride(String label, boolean visible, String afterClickDescription) {
            this(label, visible, afterClickDescription, "");
        }

        public CampaignButtonOverride(String label, boolean visible,
                String afterClickDescription, String storyOverride) {
            this.label = label;
            this.visible = visible;
            this.afterClickDescription = afterClickDescription;
            this.storyOverride = storyOverride;
        }
    }

    public static final class Connection {
        public final int fromId;
        public final int toId;
        public double corridorWidth;

        public Connection(int firstId, int secondId) {
            this(firstId, secondId, defaultCorridorWidth(firstId, secondId));
        }

        public Connection(int firstId, int secondId, double corridorWidth) {
            fromId = Math.min(firstId, secondId);
            toId = Math.max(firstId, secondId);
            this.corridorWidth = corridorWidth;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Connection))
                return false;
            Connection connection = (Connection) other;
            return fromId == connection.fromId && toId == connection.toId;
        }

        @Override
        public int hashCode() {
            return 31 * fromId + toId;
        }

        @Override
        public String toString() {
            return "#" + fromId + " <-> #" + toId + " (" + corridorWidth + " m)";
        }
    }

    public static MapLayout defaultMap() {
        MapLayout map = new MapLayout();
        map.rooms.add(new Room(1, "Sala 01 - Contenção", "", 0, -16, true));
        map.rooms.add(new Room(2, "Sala 02 - Laboratório circular", "", 0, 0, true));
        map.rooms.add(new Room(3, "Sala 03 - Laranjeira", "", 21, 0, true));
        map.rooms.add(new Room(4, "Sala 04 - Caixas de ferro", "", -16, 0, true));
        map.rooms.add(new Room(5, "Sala 05 - Corredor de látex", "", -40, 0, true));
        map.rooms.add(new Room(6, "Armazém", "", -40, 14, true));
        map.connections.add(new Connection(1, 2));
        map.connections.add(new Connection(2, 3));
        map.connections.add(new Connection(2, 4));
        map.connections.add(new Connection(4, 5));
        map.connections.add(new Connection(5, 6));
        map.nextId = 7;
        map.nextButtonId = 1;
        for (LootTable table : defaultLootTables()) {
            map.lootTables.put(table.id, table);
        }
        for (EnemyDefinition enemy : defaultEnemies()) {
            map.enemies.put(enemy.id, enemy);
        }
        return map;
    }

    public static List<EnemyDefinition> defaultEnemies() {
        List<EnemyDefinition> enemies = new ArrayList<>();
        String gooDeath = "A Gosma cobre todo seu corpo. Você sente sua pele formigar, sua visão "
                + "fica preta e você cai no chão. Ao conseguir abrir os olhos, percebe que seu "
                + "corpo está totalmente coberto pela gosma. Ao tentar removê-la, sente como se "
                + "estivesse tentando arrancar a própria pele. Uma voz estranha ecoa pela sua "
                + "cabeça; ela é bem animalesca, como se houvesse outra consciência junto com "
                + "você. As palavras que ela fala são: **\"Se deixe ser feliz, se liberte das "
                + "amarras de sua antiga raça, e juntos... podemos ser algo mais feliz...\"**\n\n"
                + "Por um momento sua cabeça se recusa a acreditar, mas na situação atual você "
                + "não tem muita opção. Quanto mais tempo passa nesse novo corpo, mais seus "
                + "pensamentos se dissipam no ar... até a última coisa que gostaria de fazer "
                + "seja dormir... **GAME OVER.**";
        String knightHpDeath = "Você se esforça para ficar de pé, mas até isso e difícil, seu corpo cai sem conseguir se sustentar, você sente o sangue escorrendo no chão criando uma poça, a criatura chega até você e te cheira, percebendo que está morrendo ela se vira, e sai da sala, te deixando para apodrecer... Game over";
        String knightInfectionDeath = "Você sente seu corpo sendo consumido pelo knight, a ultima coisa a qual você vê e a luz diminuindo até uma total escuridão, você sente dor, desconforto, e por fim seus pensamentos começam a ficar mais lento. . . até você não conseguir pensar em mais nada... Game over";
        EnemyDefinition goo = new EnemyDefinition("white_goo", "Gosma branca", 14,
                "A gosma branca se move de forma irregular e se prepara para avançar.");
        EnemyAbility gooGrab = new EnemyAbility("Grudar");
        gooGrab.infection = 10;
        gooGrab.narrative = "A gosma se joga contra você e tenta grudar no seu corpo.";
        gooGrab.deathEnding = gooDeath;
        goo.abilities.add(gooGrab);
        EnemyAbility gooSway = new EnemyAbility("Balançar");
        gooSway.narrative = "A gosma balança, reunindo força para o próximo avanço.";
        goo.abilities.add(gooSway);
        EnemyAbility gooRecover = new EnemyAbility("Recuar");
        gooRecover.healingDice = "1d2";
        gooRecover.narrative = "A gosma recua e recompõe parte do próprio corpo.";
        goo.abilities.add(gooRecover);
        enemies.add(goo);

        EnemyDefinition knight = new EnemyDefinition("knight_latex", "Knight Latex", 28,
                "O Knight Latex bloqueia sua passagem e se prepara para atacar.");
        EnemyAbility knightScratch = new EnemyAbility("Arranhar");
        knightScratch.damageDice = "1d4";
        knightScratch.narrative = "O Knight Latex avança com as garras e atinge você.";
        knightScratch.deathEnding = knightHpDeath;
        knight.abilities.add(knightScratch);
        EnemyAbility knightGrab = new EnemyAbility("Agarrar");
        knightGrab.infection = 15;
        knightGrab.narrative = "O Knight Latex tenta envolver você e espalhar látex pelo seu corpo.";
        knightGrab.deathEnding = knightInfectionDeath;
        knight.abilities.add(knightGrab);
        EnemyAbility knightCharge = new EnemyAbility("Cavalar");
        knightCharge.nextActionBonus = 2;
        knightCharge.narrative = "O Knight Latex prepara uma investida para o próximo turno.";
        knight.abilities.add(knightCharge);
        EnemyAbility knightLatex = new EnemyAbility("Lançar látex");
        knightLatex.infection = 8;
        knightLatex.narrative = "O Knight Latex lança látex na sua direção.";
        knightLatex.deathEnding = knightInfectionDeath;
        knight.abilities.add(knightLatex);
        enemies.add(knight);
        return enemies;
    }

    public static List<LootTable> defaultLootTables() {
        List<LootTable> tables = new ArrayList<>();

        LootTable room2 = lootTable("room2_crates", "Caixas da sala 02", 4, 2, 4);
        room2.repeatEnergyCost = 10;
        addCommonLoot(room2);
        addRareLoot(room2, true);
        addLoot(room2, "Desinfetante", LootRarity.VERY_RARE, 1, 1, 2);
        tables.add(room2);

        LootTable room3 = lootTable("room3_crates", "Caixas da sala 03", 4, 1, 3);
        addCommonLoot(room3);
        addRareLoot(room3, true);
        addLoot(room3, "Desinfetante", LootRarity.VERY_RARE, 1, 1, 2);
        tables.add(room3);

        LootTable ironBoxes = lootTable("room4_iron_boxes", "Caixas de ferro da sala 04", 9, 2, 5);
        ironBoxes.alternateEnergyCost = 2;
        ironBoxes.testDifficulty = 18;
        ironBoxes.alternateTestDifficulty = 12;
        ironBoxes.allowDuplicates = true;
        addLoot(ironBoxes, "Laranjas", LootRarity.COMMON, 1, 2, 6);
        addLoot(ironBoxes, "Papéis", LootRarity.COMMON, 1, 1, 8);
        addLoot(ironBoxes, "Papelão", LootRarity.COMMON, 1, 3, 8);
        addLoot(ironBoxes, "Pedaços de tecido", LootRarity.COMMON, 1, 3, 6);
        addLoot(ironBoxes, "Saco de algodão 500g", LootRarity.COMMON, 2, 1, 1);
        addLoot(ironBoxes, "Pano limpo", LootRarity.COMMON, 2, 1, 1);
        addLoot(ironBoxes, "Grampos de metal", LootRarity.COMMON, 2, 3, 6);
        addLoot(ironBoxes, "Garrafa de álcool 200g", LootRarity.COMMON, 1, 200, 300);
        addLoot(ironBoxes, "Livro de medicina", LootRarity.COMMON, 2, 1, 1);
        addLoot(ironBoxes, "Desinfetante", LootRarity.COMMON, 1, 1, 1);
        addLoot(ironBoxes, "Placa de ferro", LootRarity.COMMON, 1, 1, 1);
        tables.add(ironBoxes);

        LootTable room5 = lootTable("room5_small_crates", "Caixas pequenas da sala 05", 5, 1, 3);
        room5.testDifficulty = 8;
        room5.alternateTestDifficulty = 15;
        addCommonLoot(room5);
        addRareLoot(room5, true);
        addLoot(room5, "Desinfetante", LootRarity.VERY_RARE, 1, 1, 2);
        tables.add(room5);

        LootTable warehouse = lootTable("warehouse_crates", "Caixas do armazém", 11, 5, 6);
        warehouse.testDifficulty = 8;
        warehouse.alternateTestDifficulty = 15;
        addCommonLoot(warehouse);
        addLoot(warehouse, "Placa de ferro", LootRarity.COMMON, 1, 1, 1);
        addRareLoot(warehouse, false);
        addLoot(warehouse, "Latinha de comida lacrada", LootRarity.RARE, 1, 1, 2);
        addLoot(warehouse, "Peso de academia", LootRarity.RARE, 1, 1, 1);
        addLoot(warehouse, "Desinfetante", LootRarity.VERY_RARE, 1, 1, 2);
        tables.add(warehouse);

        return tables;
    }

    private static LootTable lootTable(String id, String name,
            int energyCost, int maxUses, int maxItems) {
        LootTable table = new LootTable(id, name);
        table.energyCost = energyCost;
        table.maxUses = maxUses;
        table.maxItems = maxItems;
        return table;
    }

    private static void addCommonLoot(LootTable table) {
        addLoot(table, "Laranjas", LootRarity.COMMON, 1, 1, 5);
        addLoot(table, "Papéis", LootRarity.COMMON, 1, 1, 8);
        addLoot(table, "Papelão", LootRarity.COMMON, 1, 2, 6);
        addLoot(table, "Pedaços de tecido", LootRarity.COMMON, 1, 2, 5);
    }

    private static void addRareLoot(LootTable table, boolean includeIron) {
        addLoot(table, "Saco de algodão 500g", LootRarity.RARE, 1, 1, 1);
        addLoot(table, "Pano limpo", LootRarity.RARE, 1, 1, 2);
        addLoot(table, "Grampos de metal", LootRarity.RARE, 1, 2, 5);
        addLoot(table, "Garrafa de álcool 200g", LootRarity.RARE, 1, 200, 300);
        addLoot(table, "Livro de medicina", LootRarity.RARE, 1, 1, 1);
        if (includeIron)
            addLoot(table, "Placa de ferro", LootRarity.RARE, 1, 1, 1);
    }

    private static void addLoot(MapLayout.LootTable table, String itemName,
            LootRarity rarity, int weight, int minAmount, int maxAmount) {
        table.entries.add(new LootEntry(itemName, rarity, weight, minAmount, maxAmount));
    }

    public Room room(int id) {
        for (Room room : rooms) {
            if (room.id == id)
                return room;
        }
        return null;
    }

    public LootTable lootTable(String id) {
        return lootTables.get(id);
    }

    public static Path findGameMapFile() {
        String configured = System.getProperty("rpg.map.file", "").trim();
        if (!configured.isEmpty()) {
            return Paths.get(configured).toAbsolutePath().normalize();
        }

        List<Path> roots = new ArrayList<>();
        roots.add(Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize());
        try {
            java.security.CodeSource codeSource = MapLayout.class.getProtectionDomain().getCodeSource();
            if (codeSource != null) {
                URI sourceUri = codeSource.getLocation().toURI();
                Path source = Paths.get(sourceUri).toAbsolutePath().normalize();
                roots.add(Files.isDirectory(source) ? source : source.getParent());
            }
        } catch (URISyntaxException | IllegalArgumentException exception) {
            System.err.println("[MAPA] Não foi possível localizar a pasta do editor: "
                    + exception.getMessage());
        }

        for (Path root : roots) {
            for (Path current = root; current != null; current = current.getParent()) {
                if (isGameFolder(current)) {
                    return current.resolve("save").resolve(FILE_NAME);
                }
                Path nestedGame = current.resolve("the rpg");
                if (isGameFolder(nestedGame)) {
                    return nestedGame.resolve("save").resolve(FILE_NAME);
                }
            }
        }

        for (Path root : roots) {
            for (Path current = root; current != null; current = current.getParent()) {
                Path nestedSave = current.resolve("the rpg").resolve("save");
                if (Files.isDirectory(nestedSave)) {
                    return nestedSave.resolve(FILE_NAME);
                }
                Path directSave = current.resolve("save");
                if (Files.isDirectory(directSave)) {
                    return directSave.resolve(FILE_NAME);
                }
            }
        }
        return Paths.get(System.getProperty("user.dir", "."))
                .toAbsolutePath().normalize().resolve("save").resolve(FILE_NAME);
    }

    private static boolean isGameFolder(Path directory) {
        return Files.isRegularFile(directory.resolve("RPG.jar"))
                || Files.isRegularFile(directory.resolve("RPG.exe"));
    }

    public static MapLayout read(Path path) throws IOException {
        return parse(Files.readString(path, StandardCharsets.UTF_8));
    }

    public static MapLayout parse(String json) {
        Object parsed = new JsonParser(json).parse();
        Map<String, Object> root = object(parsed, "documento");
        if (!FORMAT.equals(string(root.get("format"), "format"))) {
            throw invalid("Formato do mapa não reconhecido.");
        }
        int version = integer(root.get("version"), "version");
        if (version < 1 || version > CURRENT_VERSION) {
            throw invalid("Versão do mapa não suportada: " + version + ".");
        }

        List<Object> serializedRooms = array(root.get("rooms"), "rooms");
        if (serializedRooms.size() > MAX_ROOMS) {
            throw invalid("O mapa excede o limite de " + MAX_ROOMS + " salas.");
        }

        MapLayout map = new MapLayout();
        if (root.containsKey("lootTables")) {
            for (Object serializedTable : array(root.get("lootTables"), "lootTables")) {
                LootTable table = parseLootTable(object(serializedTable, "tabela de loot"));
                if (map.lootTables.put(table.id, table) != null) {
                    throw invalid("Os IDs das tabelas de loot precisam ser exclusivos.");
                }
            }
        } else {
            for (LootTable table : defaultLootTables()) {
                map.lootTables.put(table.id, table);
            }
        }
        if (root.containsKey("enemies")) {
            for (Object serializedEnemy : array(root.get("enemies"), "enemies")) {
                EnemyDefinition enemy = parseEnemyDefinition(
                        object(serializedEnemy, "inimigo"));
                if (map.enemies.put(enemy.id, enemy) != null) {
                    throw invalid("Os IDs dos inimigos precisam ser exclusivos.");
                }
            }
        } else {
            for (EnemyDefinition enemy : defaultEnemies()) {
                map.enemies.put(enemy.id, enemy);
            }
        }
        Set<Integer> ids = new LinkedHashSet<>();
        for (Object serializedRoom : serializedRooms) {
            Map<String, Object> data = object(serializedRoom, "sala");
            int id = integer(data.get("id"), "room.id");
            if (id < 1 || !ids.add(id)) {
                throw invalid("Cada sala precisa ter um ID positivo e exclusivo.");
            }
            String title = string(data.get("title"), "room.title");
            String text = string(data.get("text"), "room.text");
            if (title.length() > MAX_TITLE_LENGTH || text.length() > MAX_TEXT_LENGTH) {
                throw invalid("O título ou o texto de uma sala excede o limite permitido.");
            }
            double[] defaultPosition = defaultPosition(id);
            Geometry defaultGeometry = defaultGeometry(id);
            double x = data.containsKey("x") ? decimal(data.get("x"), "room.x") : defaultPosition[0];
            double y = data.containsKey("y") ? decimal(data.get("y"), "room.y") : defaultPosition[1];
            boolean visible = data.containsKey("visible")
                    ? bool(data.get("visible"), "room.visible")
                    : true;
            Shape shape = data.containsKey("shape")
                    ? parseShape(string(data.get("shape"), "room.shape"))
                    : defaultGeometry.shape;
            double width = data.containsKey("width")
                    ? decimal(data.get("width"), "room.width")
                    : defaultGeometry.width;
            double height = data.containsKey("height")
                    ? decimal(data.get("height"), "room.height")
                    : defaultGeometry.height;
            Room room = new Room(id, title, text, x, y, visible, shape, width, height);
            if (data.containsKey("buttons")) {
                for (Object serializedButton : array(data.get("buttons"), "room.buttons")) {
                    Map<String, Object> buttonData = object(serializedButton, "botão");
                    RoomButton button = parseRoomButton(buttonData);
                    room.buttons.add(button);
                }
            }
            if (data.containsKey("campaignButtons")) {
                for (Object serializedButton : array(
                        data.get("campaignButtons"), "room.campaignButtons")) {
                    Map<String, Object> buttonData = object(serializedButton, "botão de campanha");
                    String buttonId = string(buttonData.get("id"), "campaignButton.id");
                    String label = string(buttonData.get("label"), "campaignButton.label");
                    boolean campaignVisible = bool(buttonData.get("visible"), "campaignButton.visible");
                    String description = buttonData.containsKey("description")
                            ? string(buttonData.get("description"), "campaignButton.description")
                            : "";
                    String storyOverride = buttonData.containsKey("storyOverride")
                            ? string(buttonData.get("storyOverride"), "campaignButton.storyOverride")
                            : "";
                    if (room.campaignButtonOverrides.put(buttonId,
                            new CampaignButtonOverride(label, campaignVisible,
                                    description, storyOverride)) != null) {
                        throw invalid("Um botão de campanha foi configurado mais de uma vez.");
                    }
                }
            }
            map.rooms.add(room);
        }
        map.rooms.sort(Comparator.comparingInt(room -> room.id));

        int highestId = map.rooms.stream().mapToInt(room -> room.id).max().orElse(0);
        map.nextId = root.containsKey("nextId")
                ? integer(root.get("nextId"), "nextId")
                : highestId + 1;
        if (map.nextId <= highestId) {
            throw invalid("nextId precisa ser maior que todos os IDs das salas.");
        }
        int highestButtonId = map.rooms.stream()
                .flatMap(room -> room.buttons.stream())
                .mapToInt(button -> button.id).max().orElse(0);
        map.nextButtonId = root.containsKey("nextButtonId")
                ? integer(root.get("nextButtonId"), "nextButtonId")
                : highestButtonId + 1;
        if (map.nextButtonId <= highestButtonId) {
            throw invalid("nextButtonId precisa ser maior que todos os IDs dos botões.");
        }

        if (root.containsKey("connections")) {
            for (Object serializedConnection : array(root.get("connections"), "connections")) {
                Map<String, Object> data = object(serializedConnection, "conexão");
                int fromId = integer(data.get("from"), "connection.from");
                int toId = integer(data.get("to"), "connection.to");
                double corridorWidth = data.containsKey("corridorWidth")
                        ? decimal(data.get("corridorWidth"), "connection.corridorWidth")
                        : defaultCorridorWidth(fromId, toId);
                map.addConnection(fromId, toId, corridorWidth);
            }
        } else if (version == 1) {
            map.addDefaultConnections();
        }
        map.validate();
        return map;
    }

    private static LootTable parseLootTable(Map<String, Object> data) {
        String id = string(data.get("id"), "lootTable.id");
        LootTable table = new LootTable(id, string(data.get("name"), "lootTable.name"));
        table.energyCost = integer(data.get("energyCost"), "lootTable.energyCost");
        table.repeatEnergyCost = data.containsKey("repeatEnergyCost")
                ? integer(data.get("repeatEnergyCost"), "lootTable.repeatEnergyCost")
                : 0;
        table.alternateEnergyCost = data.containsKey("alternateEnergyCost")
                ? integer(data.get("alternateEnergyCost"), "lootTable.alternateEnergyCost")
                : 0;
        table.maxUses = integer(data.get("maxUses"), "lootTable.maxUses");
        table.maxItems = data.containsKey("maxItems")
                ? integer(data.get("maxItems"), "lootTable.maxItems")
                : 1;
        table.drawsPerUse = data.containsKey("drawsPerUse")
                ? integer(data.get("drawsPerUse"), "lootTable.drawsPerUse")
                : 1;
        table.allowDuplicates = data.containsKey("allowDuplicates")
                && bool(data.get("allowDuplicates"), "lootTable.allowDuplicates");
        table.testSkillName = data.containsKey("testSkill")
                ? string(data.get("testSkill"), "lootTable.testSkill")
                : "";
        table.testDifficulty = data.containsKey("testDifficulty")
                ? integer(data.get("testDifficulty"), "lootTable.testDifficulty")
                : 0;
        table.alternateTestDifficulty = data.containsKey("alternateTestDifficulty")
                ? integer(data.get("alternateTestDifficulty"), "lootTable.alternateTestDifficulty")
                : 0;
        table.uncommonMinScore = data.containsKey("uncommonMinScore")
                ? integer(data.get("uncommonMinScore"), "lootTable.uncommonMinScore")
                : 8;
        table.uncommonChance = data.containsKey("uncommonChance")
                ? integer(data.get("uncommonChance"), "lootTable.uncommonChance")
                : 30;
        table.rareMinScore = data.containsKey("rareMinScore")
                ? integer(data.get("rareMinScore"), "lootTable.rareMinScore")
                : 12;
        table.rareChance = data.containsKey("rareChance")
                ? integer(data.get("rareChance"), "lootTable.rareChance")
                : 45;
        table.veryRareMinScore = data.containsKey("veryRareMinScore")
                ? integer(data.get("veryRareMinScore"), "lootTable.veryRareMinScore")
                : 18;
        table.veryRareChance = data.containsKey("veryRareChance")
                ? integer(data.get("veryRareChance"), "lootTable.veryRareChance")
                : 12;
        table.legendaryMinScore = data.containsKey("legendaryMinScore")
                ? integer(data.get("legendaryMinScore"), "lootTable.legendaryMinScore")
                : 22;
        table.legendaryChance = data.containsKey("legendaryChance")
                ? integer(data.get("legendaryChance"), "lootTable.legendaryChance")
                : 5;
        for (Object serializedEntry : array(data.get("entries"), "lootTable.entries")) {
            Map<String, Object> entry = object(serializedEntry, "item de loot");
            String rarityName = string(entry.get("rarity"), "lootEntry.rarity");
            LootRarity rarity;
            try {
                rarity = LootRarity.valueOf(rarityName);
            } catch (IllegalArgumentException exception) {
                throw invalid("Raridade de loot não reconhecida: " + rarityName + ".");
            }
            table.entries.add(new LootEntry(
                    string(entry.get("item"), "lootEntry.item"),
                    rarity,
                    integer(entry.get("weight"), "lootEntry.weight"),
                    integer(entry.get("minAmount"), "lootEntry.minAmount"),
                    integer(entry.get("maxAmount"), "lootEntry.maxAmount")));
        }
        return table;
    }

    private static EnemyDefinition parseEnemyDefinition(Map<String, Object> data) {
        EnemyDefinition enemy = new EnemyDefinition(
                string(data.get("id"), "enemy.id"),
                string(data.get("name"), "enemy.name"),
                integer(data.get("maxHp"), "enemy.maxHp"),
                string(data.get("openingText"), "enemy.openingText"));
        for (Object serializedAbility : array(data.get("abilities"), "enemy.abilities")) {
            Map<String, Object> abilityData = object(serializedAbility, "habilidade");
            EnemyAbility ability = new EnemyAbility(
                    string(abilityData.get("name"), "ability.name"));
            ability.chancePercent = integer(abilityData.get("chancePercent"), "ability.chancePercent");
            ability.damage = integer(abilityData.get("damage"), "ability.damage");
            ability.damageDice = abilityData.containsKey("damageDice")
                    ? string(abilityData.get("damageDice"), "ability.damageDice")
                    : "";
            ability.infection = integer(abilityData.get("infection"), "ability.infection");
            ability.healing = integer(abilityData.get("healing"), "ability.healing");
            ability.healingDice = abilityData.containsKey("healingDice")
                    ? string(abilityData.get("healingDice"), "ability.healingDice")
                    : "";
            ability.nextActionBonus = abilityData.containsKey("nextActionBonus")
                    ? integer(abilityData.get("nextActionBonus"), "ability.nextActionBonus")
                    : 0;
            ability.narrative = string(abilityData.get("narrative"), "ability.narrative");
            ability.failureDescription = abilityData.containsKey("failureDescription")
                    ? string(abilityData.get("failureDescription"), "ability.failureDescription")
                    : "";
            ability.deathEnding = string(abilityData.get("deathEnding"), "ability.deathEnding");
            if (abilityData.containsKey("debuffStatuses")) {
                for (Object status : array(abilityData.get("debuffStatuses"), "ability.debuffStatuses")) {
                    ability.debuffStatuses.add(string(status, "ability.debuffStatus"));
                }
            }
            if (abilityData.containsKey("debuffSkills")) {
                for (Object skill : array(abilityData.get("debuffSkills"), "ability.debuffSkills")) {
                    ability.debuffSkills.add(string(skill, "ability.debuffSkill"));
                }
            }
            ability.playerDebuffAmount = abilityData.containsKey("playerDebuffAmount")
                    ? integer(abilityData.get("playerDebuffAmount"), "ability.playerDebuffAmount")
                    : 0;
            ability.playerDebuffTurns = abilityData.containsKey("playerDebuffTurns")
                    ? integer(abilityData.get("playerDebuffTurns"), "ability.playerDebuffTurns")
                    : 0;
            enemy.abilities.add(ability);
        }
        return enemy;
    }

    public void addConnection(int fromId, int toId) {
        addConnection(fromId, toId, defaultCorridorWidth(fromId, toId));
    }

    public void addConnection(int fromId, int toId, double corridorWidth) {
        if (fromId == toId || room(fromId) == null || room(toId) == null) {
            throw invalid("Uma conexão precisa ligar duas salas diferentes que existam.");
        }
        if (!Double.isFinite(corridorWidth) || corridorWidth < 0.5 || corridorWidth > 10) {
            throw invalid("A grossura do corredor precisa estar entre 0,5 e 10 metros.");
        }
        connections.add(new Connection(fromId, toId, corridorWidth));
    }

    public void validate() {
        if (rooms.size() > MAX_ROOMS)
            throw invalid("O mapa contém salas demais.");
        if (lootTables.size() > 100)
            throw invalid("O mapa contém tabelas de loot demais.");
        if (enemies.size() > 100)
            throw invalid("O mapa contém inimigos demais.");
        for (String requiredId : Arrays.asList("room2_crates", "room3_crates",
                "room4_iron_boxes", "room5_small_crates", "warehouse_crates")) {
            if (!lootTables.containsKey(requiredId)) {
                throw invalid("A tabela de loot obrigatória '" + requiredId + "' foi removida.");
            }
        }
        for (Map.Entry<String, LootTable> tableEntry : lootTables.entrySet()) {
            LootTable table = tableEntry.getValue();
            if (table == null || table.id == null || tableEntry.getKey() == null
                    || !tableEntry.getKey().equals(table.id)
                    || !table.id.matches("[A-Za-z0-9_-]{1,60}")
                    || table.name == null || table.name.isBlank()
                    || table.name.length() > MAX_TITLE_LENGTH
                    || table.entries == null || table.entries.size() > 200
                    || table.energyCost < 0 || table.energyCost > 999
                    || table.repeatEnergyCost < 0 || table.repeatEnergyCost > 999
                    || table.alternateEnergyCost < 0 || table.alternateEnergyCost > 999
                    || table.maxUses < 0 || table.maxUses > 999
                    || table.maxItems < 1 || table.maxItems > 20
                    || table.drawsPerUse < 1 || table.drawsPerUse > 20
                    || table.testSkillName == null
                    || (!table.testSkillName.isEmpty() && !SKILLS.contains(table.testSkillName))
                    || (!table.testSkillName.isEmpty() && table.testDifficulty == 0)
                    || table.testDifficulty < 0 || table.testDifficulty > 40
                    || table.alternateTestDifficulty < 0 || table.alternateTestDifficulty > 40) {
                throw invalid("A configuração de uma tabela de loot é inválida.");
            }
            validateRaritySettings(table);
            for (LootEntry item : table.entries) {
                if (item == null || item.itemName == null || item.itemName.isBlank()
                        || item.itemName.length() > MAX_TITLE_LENGTH || item.rarity == null
                        || item.weight < 1 || item.weight > 100
                        || item.minAmount < 1 || item.minAmount > 999999
                        || item.maxAmount < item.minAmount || item.maxAmount > 999999) {
                    throw invalid("Um item de uma tabela de loot é inválido.");
                }
            }
        }
        for (Map.Entry<String, EnemyDefinition> enemyEntry : enemies.entrySet()) {
            EnemyDefinition enemy = enemyEntry.getValue();
            if (enemy == null || enemy.id == null || !enemyEntry.getKey().equals(enemy.id)
                    || !enemy.id.matches("[A-Za-z0-9_-]{1,60}")
                    || enemy.name == null || enemy.name.isBlank()
                    || enemy.name.length() > MAX_TITLE_LENGTH
                    || enemy.maxHp < 1 || enemy.maxHp > 9999
                    || enemy.openingText == null || enemy.openingText.length() > MAX_TEXT_LENGTH
                    || enemy.abilities == null || enemy.abilities.isEmpty()
                    || enemy.abilities.size() > 40) {
                throw invalid("A configuração de um inimigo é inválida.");
            }
            for (EnemyAbility ability : enemy.abilities) {
                if (ability == null || ability.name == null || ability.name.isBlank()
                        || ability.name.length() > MAX_TITLE_LENGTH
                        || ability.chancePercent < 0 || ability.chancePercent > 100
                        || ability.damage < 0 || ability.damage > 999
                        || !isValidDiceNotation(ability.damageDice)
                        || ability.infection < 0 || ability.infection > 999
                        || ability.healing < 0 || ability.healing > 999
                        || !isValidDiceNotation(ability.healingDice)
                        || ability.nextActionBonus < 0 || ability.nextActionBonus > 999
                        || ability.narrative == null || ability.narrative.length() > MAX_TEXT_LENGTH
                        || ability.failureDescription == null
                        || ability.failureDescription.length() > MAX_TEXT_LENGTH
                        || ability.deathEnding == null || ability.deathEnding.length() > MAX_TEXT_LENGTH) {
                    throw invalid("Uma habilidade de inimigo possui valores inválidos.");
                }
                if (ability.debuffStatuses == null || ability.debuffSkills == null
                        || ability.debuffStatuses.size() > PLAYER_STATS.size()
                        || ability.debuffSkills.size() > SKILLS.size()
                        || new LinkedHashSet<>(ability.debuffStatuses).size() != ability.debuffStatuses.size()
                        || new LinkedHashSet<>(ability.debuffSkills).size() != ability.debuffSkills.size()
                        || ability.debuffStatuses.stream().anyMatch(status -> !PLAYER_STATS.contains(status))
                        || ability.debuffSkills.stream().anyMatch(skill -> !SKILLS.contains(skill))
                        || ability.playerDebuffAmount < 0 || ability.playerDebuffAmount > 999
                        || ability.playerDebuffTurns < 0 || ability.playerDebuffTurns > 999
                        || ((!ability.debuffStatuses.isEmpty() || !ability.debuffSkills.isEmpty())
                                && (ability.playerDebuffAmount < 1 || ability.playerDebuffTurns < 1))) {
                    throw invalid("O debuff de uma habilidade possui alvos ou duração inválidos.");
                }
            }
        }
        Set<Integer> ids = new LinkedHashSet<>();
        Set<Integer> buttonIds = new LinkedHashSet<>();
        int highestId = 0;
        for (Room room : rooms) {
            if (room == null || room.id < 1 || !ids.add(room.id)) {
                throw invalid("Os IDs das salas precisam ser positivos e exclusivos.");
            }

            if (room.title == null || room.text == null
                    || room.title.length() > MAX_TITLE_LENGTH
                    || room.text.length() > MAX_TEXT_LENGTH) {
                throw invalid("O título ou o texto de uma sala é inválido.");
            }
            if (!Double.isFinite(room.x) || !Double.isFinite(room.y)
                    || Math.abs(room.x) > 10000 || Math.abs(room.y) > 10000) {
                throw invalid("A posição de uma sala está fora do limite permitido.");
            }
            if (room.shape == null || !Double.isFinite(room.width) || !Double.isFinite(room.height)
                    || room.width < 3 || room.width > 100
                    || room.height < 3 || room.height > 100) {
                throw invalid("O formato ou as dimensões da sala são inválidos.");
            }
            if (!isGridAligned(room.x - room.width / 2)
                    || !isGridAligned(room.y - room.height / 2)) {
                throw invalid("As paredes da sala precisam coincidir com a grade de 1 metro.");
            }
            if (room.buttons == null || room.buttons.size() > MAX_BUTTONS_PER_ROOM) {
                throw invalid("Cada sala pode ter até " + MAX_BUTTONS_PER_ROOM + " botões.");
            }
            for (RoomButton button : room.buttons) {
                validateButton(room, button, buttonIds);
            }
            for (Map.Entry<String, CampaignButtonOverride> entry : room.campaignButtonOverrides.entrySet()) {
                CampaignButtonDefinition definition = campaignButton(entry.getKey());
                CampaignButtonOverride override = entry.getValue();
                if (definition == null || definition.roomId != room.id
                        || override == null || override.label == null
                        || override.afterClickDescription == null || override.storyOverride == null
                        || override.label.length() > MAX_TITLE_LENGTH
                        || override.afterClickDescription.length() > MAX_TEXT_LENGTH
                        || override.storyOverride.length() > MAX_TEXT_LENGTH) {
                    throw invalid("A configuração de um botão original da sala é inválida.");
                }
            }
            highestId = Math.max(highestId, room.id);
        }
        if (nextId <= highestId)
            throw invalid("O próximo ID precisa ser maior que os IDs existentes.");
        int highestButtonId = buttonIds.stream().mapToInt(Integer::intValue).max().orElse(0);
        if (nextButtonId <= highestButtonId) {
            throw invalid("O próximo ID de botão precisa ser maior que os IDs existentes.");
        }
        for (Connection connection : connections) {
            if (connection.fromId == connection.toId
                    || !ids.contains(connection.fromId) || !ids.contains(connection.toId)) {
                throw invalid("Uma conexão aponta para uma sala inexistente.");
            }
            if (!Double.isFinite(connection.corridorWidth)
                    || connection.corridorWidth < 0.5 || connection.corridorWidth > 10) {
                throw invalid("A grossura do corredor precisa estar entre 0,5 e 10 metros.");
            }
        }
    }

    private static boolean isValidDiceNotation(String notation) {
        if (notation == null)
            return false;
        if (notation.isEmpty())
            return true;
        if (notation.isBlank())
            return false;
        if (notation.matches("[0-9]{1,4}")) {
            return Integer.parseInt(notation) <= 9999;
        }
        if (!notation.matches("[1-9][0-9]?d[1-9][0-9]{0,2}([+-][0-9]{1,3})?")) {
            return false;
        }
        String[] parts = notation.toLowerCase().split("d", 2);
        int diceCount = Integer.parseInt(parts[0]);
        String sidesAndModifier = parts[1];
        int modifierIndex = Math.max(sidesAndModifier.indexOf('+'), sidesAndModifier.indexOf('-'));
        String sides = modifierIndex < 0
                ? sidesAndModifier
                : sidesAndModifier.substring(0, modifierIndex);
        return diceCount <= 20 && Integer.parseInt(sides) <= 1000;
    }

    private static void validateRaritySettings(LootTable table) {
        if (table.uncommonMinScore < 0 || table.uncommonMinScore > 100
                || table.rareMinScore < 0 || table.rareMinScore > 100
                || table.veryRareMinScore < 0 || table.veryRareMinScore > 100
                || table.legendaryMinScore < 0 || table.legendaryMinScore > 100
                || table.uncommonChance < 0 || table.uncommonChance > 100
                || table.rareChance < 0 || table.rareChance > 100
                || table.veryRareChance < 0 || table.veryRareChance > 100
                || table.legendaryChance < 0 || table.legendaryChance > 100) {
            throw invalid("As chances ou pontuações de raridade são inválidas.");
        }
    }

    public void write(Path path) throws IOException {
        validate();
        Path target = path.toAbsolutePath().normalize();
        Path parent = target.getParent();
        if (parent == null)
            throw new IOException("O destino do mapa não possui uma pasta válida.");
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "mapa-rpg-", ".tmp");
        try {
            Files.writeString(temporary, toJson(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public String toJson() {
        validate();
        StringBuilder json = new StringBuilder(512);
        json.append("{\n  \"format\": \"").append(FORMAT)
                .append("\",\n  \"version\": ").append(CURRENT_VERSION)
                .append(",\n  \"nextId\": ").append(nextId)
                .append(",\n  \"nextButtonId\": ").append(nextButtonId)
                .append(",\n  \"enemies\": [");
        int enemyIndex = 0;
        for (EnemyDefinition enemy : enemies.values()) {
            json.append(enemyIndex++ == 0 ? "\n" : ",\n")
                    .append("    {\"id\": \"").append(escape(enemy.id))
                    .append("\", \"name\": \"").append(escape(enemy.name))
                    .append("\", \"maxHp\": ").append(enemy.maxHp)
                    .append(", \"openingText\": \"").append(escape(enemy.openingText))
                    .append("\", \"abilities\": [");
            for (int abilityIndex = 0; abilityIndex < enemy.abilities.size(); abilityIndex++) {
                EnemyAbility ability = enemy.abilities.get(abilityIndex);
                json.append(abilityIndex == 0 ? "" : ", ")
                        .append("{\"name\": \"").append(escape(ability.name))
                        .append("\", \"chancePercent\": ").append(ability.chancePercent)
                        .append(", \"damage\": ").append(ability.damage)
                        .append(", \"damageDice\": \"").append(escape(ability.damageDice))
                        .append("\", \"infection\": ").append(ability.infection)
                        .append(", \"healing\": ").append(ability.healing)
                        .append(", \"healingDice\": \"").append(escape(ability.healingDice))
                        .append("\", \"nextActionBonus\": ").append(ability.nextActionBonus)
                        .append(", \"narrative\": \"").append(escape(ability.narrative))
                        .append("\", \"failureDescription\": \"")
                        .append(escape(ability.failureDescription))
                        .append("\", \"deathEnding\": \"").append(escape(ability.deathEnding))
                        .append("\", \"debuffStatuses\": [");
                appendStringArray(json, ability.debuffStatuses);
                json.append("], \"debuffSkills\": [");
                appendStringArray(json, ability.debuffSkills);
                json.append("], \"playerDebuffAmount\": ").append(ability.playerDebuffAmount)
                        .append(", \"playerDebuffTurns\": ").append(ability.playerDebuffTurns)
                        .append("}");
            }
            json.append("]}");
        }
        if (!enemies.isEmpty())
            json.append('\n');
        json.append("  ],\n  \"rooms\": [");
        for (int index = 0; index < rooms.size(); index++) {
            Room room = rooms.get(index);
            json.append(index == 0 ? "\n" : ",\n")
                    .append("    {\"id\": ").append(room.id)
                    .append(", \"title\": \"").append(escape(room.title))
                    .append("\", \"text\": \"").append(escape(room.text))
                    .append("\", \"x\": ").append(room.x)
                    .append(", \"y\": ").append(room.y)
                    .append(", \"visible\": ").append(room.visible)
                    .append(", \"shape\": \"").append(shapeValue(room.shape))
                    .append("\", \"width\": ").append(room.width)
                    .append(", \"height\": ").append(room.height)
                    .append(", \"buttons\": [");
            for (int buttonIndex = 0; buttonIndex < room.buttons.size(); buttonIndex++) {
                RoomButton button = room.buttons.get(buttonIndex);
                json.append(buttonIndex == 0 ? "" : ", ")
                        .append("{\"id\": ").append(button.id)
                        .append(", \"label\": \"").append(escape(button.label))
                        .append("\", \"action\": \"").append(actionValue(button.action))
                        .append("\", \"text\": \"").append(escape(button.text))
                        .append("\", \"targetRoom\": ").append(button.targetRoomId)
                        .append(", \"itemName\": \"").append(escape(button.itemName))
                        .append("\", \"lootTableId\": \"").append(escape(button.lootTableId))
                        .append("\", \"itemQuantity\": ").append(button.itemQuantity)
                        .append(", \"inventoryOperation\": \"")
                        .append(operationValue(button.inventoryOperation))
                        .append("\", \"enemy\": \"").append(escape(buttonEnemyId(button)))
                        .append("\", \"skill\": \"").append(escape(button.skillName))
                        .append("\", \"difficulty\": ").append(button.difficulty)
                        .append(", \"chancePercent\": ").append(button.chancePercent)
                        .append(", \"failureText\": \"").append(escape(button.failureText))
                        .append("\", \"maxUses\": ").append(button.maxUses)
                        .append(", \"energyCost\": ").append(button.energyCost)
                        .append(", \"requiredItemName\": \"").append(escape(button.requiredItemName))
                        .append("\", \"requiredItemQuantity\": ").append(button.requiredItemQuantity)
                        .append(", \"requiredSkillName\": \"").append(escape(button.requiredSkillName))
                        .append("\", \"requiredSkillValue\": ").append(button.requiredSkillValue)
                        .append(", \"requiredProgress\": \"").append(button.requiredProgress.name())
                        .append("\", \"hpEffect\": ").append(button.hpEffect)
                        .append(", \"energyEffect\": ").append(button.energyEffect)
                        .append(", \"infectionEffect\": ").append(button.infectionEffect)
                        .append(", \"daysEffect\": ").append(button.daysEffect).append("}");
            }
            json.append("], \"campaignButtons\": [");
            int campaignIndex = 0;
            for (Map.Entry<String, CampaignButtonOverride> entry : room.campaignButtonOverrides.entrySet()) {
                CampaignButtonOverride override = entry.getValue();
                json.append(campaignIndex++ == 0 ? "" : ", ")
                        .append("{\"id\": \"").append(escape(entry.getKey()))
                        .append("\", \"label\": \"").append(escape(override.label))
                        .append("\", \"visible\": ").append(override.visible)
                        .append(", \"description\": \"").append(escape(override.afterClickDescription))
                        .append("\", \"storyOverride\": \"").append(escape(override.storyOverride))
                        .append("\"}");
            }
            json.append("]}");
        }
        if (!rooms.isEmpty())
            json.append('\n');
        json.append("  ],\n  \"connections\": [");
        int index = 0;
        for (Connection connection : connections) {
            json.append(index++ == 0 ? "\n" : ",\n")
                    .append("    {\"from\": ").append(connection.fromId)
                    .append(", \"to\": ").append(connection.toId)
                    .append(", \"corridorWidth\": ").append(connection.corridorWidth).append("}");
        }
        if (!connections.isEmpty())
            json.append('\n');
        json.append("  ],\n  \"lootTables\": [");
        int tableIndex = 0;
        for (LootTable table : lootTables.values()) {
            json.append(tableIndex++ == 0 ? "\n" : ",\n")
                    .append("    {\"id\": \"").append(escape(table.id))
                    .append("\", \"name\": \"").append(escape(table.name))
                    .append("\", \"energyCost\": ").append(table.energyCost)
                    .append(", \"repeatEnergyCost\": ").append(table.repeatEnergyCost)
                    .append(", \"alternateEnergyCost\": ").append(table.alternateEnergyCost)
                    .append(", \"maxUses\": ").append(table.maxUses)
                    .append(", \"maxItems\": ").append(table.maxItems)
                    .append(", \"drawsPerUse\": ").append(table.drawsPerUse)
                    .append(", \"allowDuplicates\": ").append(table.allowDuplicates)
                    .append(", \"testSkill\": \"").append(escape(table.testSkillName))
                    .append("\", \"testDifficulty\": ").append(table.testDifficulty)
                    .append(", \"alternateTestDifficulty\": ").append(table.alternateTestDifficulty)
                    .append(", \"uncommonMinScore\": ").append(table.uncommonMinScore)
                    .append(", \"uncommonChance\": ").append(table.uncommonChance)
                    .append(", \"rareMinScore\": ").append(table.rareMinScore)
                    .append(", \"rareChance\": ").append(table.rareChance)
                    .append(", \"veryRareMinScore\": ").append(table.veryRareMinScore)
                    .append(", \"veryRareChance\": ").append(table.veryRareChance)
                    .append(", \"legendaryMinScore\": ").append(table.legendaryMinScore)
                    .append(", \"legendaryChance\": ").append(table.legendaryChance)
                    .append(", \"entries\": [");
            for (int itemIndex = 0; itemIndex < table.entries.size(); itemIndex++) {
                LootEntry item = table.entries.get(itemIndex);
                json.append(itemIndex == 0 ? "" : ", ")
                        .append("{\"item\": \"").append(escape(item.itemName))
                        .append("\", \"rarity\": \"").append(item.rarity.name())
                        .append("\", \"weight\": ").append(item.weight)
                        .append(", \"minAmount\": ").append(item.minAmount)
                        .append(", \"maxAmount\": ").append(item.maxAmount).append("}");
            }
            json.append("]}");
        }
        if (!lootTables.isEmpty())
            json.append('\n');
        return json.append("  ]\n}\n").toString();
    }

    private void addDefaultConnections() {
        int[][] defaults = { { 1, 2 }, { 2, 3 }, { 2, 4 }, { 4, 5 }, { 5, 6 } };
        for (int[] edge : defaults) {
            if (room(edge[0]) != null && room(edge[1]) != null) {
                connections.add(new Connection(edge[0], edge[1]));
            }
        }
    }

    private static double defaultCorridorWidth(int firstId, int secondId) {
        return firstId <= 6 && secondId <= 6 ? 2.8 : 2.0;
    }

    private static RoomButton parseRoomButton(Map<String, Object> data) {
        int id = integer(data.get("id"), "button.id");
        RoomButton button = new RoomButton(id, string(data.get("label"), "button.label"));
        button.action = parseButtonAction(string(data.get("action"), "button.action"));
        button.text = string(data.get("text"), "button.text");
        button.targetRoomId = integer(data.get("targetRoom"), "button.targetRoom");
        button.itemName = string(data.get("itemName"), "button.itemName");
        button.lootTableId = data.containsKey("lootTableId")
                ? string(data.get("lootTableId"), "button.lootTableId")
                : "";
        button.itemQuantity = integer(data.get("itemQuantity"), "button.itemQuantity");
        button.inventoryOperation = parseInventoryOperation(
                string(data.get("inventoryOperation"), "button.inventoryOperation"));
        button.enemyId = string(data.get("enemy"), "button.enemy");
        button.enemyType = "knight_latex".equals(button.enemyId)
                ? EnemyType.KNIGHT_LATEX
                : EnemyType.WHITE_GOO;
        button.skillName = data.containsKey("skill")
                ? string(data.get("skill"), "button.skill")
                : "Percepção";
        button.difficulty = data.containsKey("difficulty")
                ? integer(data.get("difficulty"), "button.difficulty")
                : 10;
        button.chancePercent = data.containsKey("chancePercent")
                ? integer(data.get("chancePercent"), "button.chancePercent")
                : 50;
        button.failureText = data.containsKey("failureText")
                ? string(data.get("failureText"), "button.failureText")
                : "";
        button.maxUses = integer(data.get("maxUses"), "button.maxUses");
        button.energyCost = data.containsKey("energyCost")
                ? integer(data.get("energyCost"), "button.energyCost")
                : 0;
        button.requiredItemName = data.containsKey("requiredItemName")
                ? string(data.get("requiredItemName"), "button.requiredItemName")
                : "";
        button.requiredItemQuantity = data.containsKey("requiredItemQuantity")
                ? integer(data.get("requiredItemQuantity"), "button.requiredItemQuantity")
                : 1;
        button.requiredSkillName = data.containsKey("requiredSkillName")
                ? string(data.get("requiredSkillName"), "button.requiredSkillName")
                : "";
        button.requiredSkillValue = data.containsKey("requiredSkillValue")
                ? integer(data.get("requiredSkillValue"), "button.requiredSkillValue")
                : 0;
        button.requiredProgress = data.containsKey("requiredProgress")
                ? parseCampaignProgressRequirement(
                        string(data.get("requiredProgress"), "button.requiredProgress"))
                : CampaignProgressRequirement.NONE;
        button.hpEffect = data.containsKey("hpEffect")
                ? signedInteger(data.get("hpEffect"), "button.hpEffect")
                : 0;
        button.energyEffect = data.containsKey("energyEffect")
                ? signedInteger(data.get("energyEffect"), "button.energyEffect")
                : 0;
        button.infectionEffect = data.containsKey("infectionEffect")
                ? signedInteger(data.get("infectionEffect"), "button.infectionEffect")
                : 0;
        button.daysEffect = data.containsKey("daysEffect")
                ? integer(data.get("daysEffect"), "button.daysEffect")
                : 0;
        return button;
    }

    private void validateButton(Room room, RoomButton button, Set<Integer> buttonIds) {
        if (button == null || button.id < 1 || !buttonIds.add(button.id)) {
            throw invalid("Os IDs dos botões precisam ser positivos e exclusivos.");
        }
        if (button.label == null || button.label.isBlank()
                || button.label.length() > MAX_TITLE_LENGTH
                || button.text == null || button.text.length() > MAX_TEXT_LENGTH
                || button.action == null || button.maxUses < 0 || button.maxUses > 999
                || button.itemQuantity < 1 || button.itemQuantity > 999
                || button.inventoryOperation == null || button.enemyType == null
                || button.enemyId == null || !enemies.containsKey(button.enemyId)
                || button.itemName == null || button.itemName.length() > MAX_TITLE_LENGTH
                || button.lootTableId == null || button.lootTableId.length() > 60
                || button.skillName == null || !SKILLS.contains(button.skillName)
                || button.difficulty < 1 || button.difficulty > 40
                || button.chancePercent < 0 || button.chancePercent > 100
                || button.failureText == null || button.failureText.length() > MAX_TEXT_LENGTH
                || button.energyCost < 0 || button.energyCost > 999
                || button.requiredItemName == null
                || button.requiredItemName.length() > MAX_TITLE_LENGTH
                || button.requiredItemQuantity < 1 || button.requiredItemQuantity > 999
                || button.requiredSkillName == null
                || (!button.requiredSkillName.isEmpty()
                        && !SKILLS.contains(button.requiredSkillName))
                || button.requiredSkillValue < 0 || button.requiredSkillValue > 40
                || (button.requiredSkillName.isEmpty() && button.requiredSkillValue != 0)
                || button.requiredProgress == null
                || button.hpEffect < -999 || button.hpEffect > 999
                || button.energyEffect < -999 || button.energyEffect > 999
                || button.infectionEffect < -999 || button.infectionEffect > 999
                || button.daysEffect < 0 || button.daysEffect > 365) {
            throw invalid("A configuração de um botão é inválida.");
        }
        if (button.action == ButtonAction.MOVE) {
            if (button.targetRoomId == room.id || room(button.targetRoomId) == null
                    || !hasConnection(room.id, button.targetRoomId)) {
                throw invalid("Um botão de movimento precisa apontar para uma sala conectada.");
            }
        }
        if (button.action == ButtonAction.INVENTORY && button.itemName.isBlank()) {
            throw invalid("Informe o nome do item para o botão de inventário.");
        }
        if (button.action == ButtonAction.SKILL_CHECK && button.skillName.isBlank()) {
            throw invalid("Selecione uma perícia para o teste do botão.");
        }
        if (button.action == ButtonAction.LOOT) {
            LootTable table = lootTables.get(button.lootTableId);
            if (table == null || table.entries.isEmpty()) {
                throw invalid("Selecione uma tabela de loot com pelo menos um item para o botão.");
            }
        }
    }

    private boolean hasConnection(int firstId, int secondId) {
        return connections.contains(new Connection(firstId, secondId));
    }

    private static ButtonAction parseButtonAction(String value) {
        for (ButtonAction action : ButtonAction.values()) {
            if (actionValue(action).equals(value))
                return action;
        }
        throw invalid("Ação de botão não reconhecida: " + value + ".");
    }

    private static String actionValue(ButtonAction action) {
        switch (action) {
            case MESSAGE:
                return "message";
            case MOVE:
                return "move";
            case INVENTORY:
                return "inventory";
            case COMBAT:
                return "combat";
            case SKILL_CHECK:
                return "skill_check";
            case CHANCE_CHECK:
                return "chance_check";
            case LOOT:
                return "loot";
            default:
                throw invalid("Ação de botão não reconhecida.");
        }
    }

    private static InventoryOperation parseInventoryOperation(String value) {
        if ("add".equals(value))
            return InventoryOperation.ADD;
        if ("remove".equals(value))
            return InventoryOperation.REMOVE;
        throw invalid("Operação de inventário não reconhecida: " + value + ".");
    }

    private static String operationValue(InventoryOperation operation) {
        return operation == InventoryOperation.REMOVE ? "remove" : "add";
    }

    private static EnemyType parseEnemyType(String value) {
        if ("white_goo".equals(value))
            return EnemyType.WHITE_GOO;
        if ("knight_latex".equals(value))
            return EnemyType.KNIGHT_LATEX;
        throw invalid("Inimigo não reconhecido: " + value + ".");
    }

    private static String enemyValue(EnemyType enemy) {
        return enemy == EnemyType.KNIGHT_LATEX ? "knight_latex" : "white_goo";
    }

    private static String buttonEnemyId(RoomButton button) {
        if ("white_goo".equals(button.enemyId)
                && button.enemyType == EnemyType.KNIGHT_LATEX) {
            return "knight_latex";
        }
        return button.enemyId;
    }

    private static CampaignProgressRequirement parseCampaignProgressRequirement(String value) {
        try {
            return CampaignProgressRequirement.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw invalid("Requisito de progresso não reconhecido: " + value + ".");
        }
    }

    private static double[] defaultPosition(int id) {
        switch (id) {
            case 1:
                return new double[] { 0, -16 };
            case 2:
                return new double[] { 0, 0 };
            case 3:
                return new double[] { 21, 0 };
            case 4:
                return new double[] { -16, 0 };
            case 5:
                return new double[] { -40, 0 };
            case 6:
                return new double[] { -40, 14 };
            default:
                int offset = Math.max(0, id - 7);
                return new double[] { 32 + (offset % 4) * 14, 18 + (offset / 4) * 14 };
        }
    }

    private static final class Geometry {
        final Shape shape;
        final double width;
        final double height;

        Geometry(Shape shape, double width, double height) {
            this.shape = shape;
            this.width = width;
            this.height = height;
        }
    }

    private static Geometry defaultGeometry(int id) {
        switch (id) {
            case 1:
                return new Geometry(Shape.RECTANGLE, 12, 11);
            case 2:
                return new Geometry(Shape.OCTAGON, 12, 10);
            case 3:
                return new Geometry(Shape.RECTANGLE, 20, 19);
            case 4:
                return new Geometry(Shape.RECTANGLE, 11, 7);
            case 5:
                return new Geometry(Shape.RECTANGLE, 26, 12);
            case 6:
                return new Geometry(Shape.RECTANGLE, 10, 12);
            default:
                return new Geometry(Shape.RECTANGLE, 12, 10);
        }
    }

    private static Shape parseShape(String value) {
        if ("rectangle".equalsIgnoreCase(value))
            return Shape.RECTANGLE;
        if ("octagon".equalsIgnoreCase(value))
            return Shape.OCTAGON;
        throw invalid("Formato de sala não reconhecido: " + value + ".");
    }

    private static String shapeValue(Shape shape) {
        return shape == Shape.OCTAGON ? "octagon" : "rectangle";
    }

    private static double snapCenterToGrid(double center, double size) {
        if (!Double.isFinite(center) || !Double.isFinite(size))
            return center;
        return Math.round(center - size / 2) + size / 2;
    }

    private static boolean isGridAligned(double edge) {
        return Double.isFinite(edge) && Math.abs(edge - Math.rint(edge)) < 0.0000001;
    }

    private static String escape(String text) {
        StringBuilder escaped = new StringBuilder(text.length() + 16);
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            switch (character) {
                case '"':
                    escaped.append("\\\"");
                    break;
                case '\\':
                    escaped.append("\\\\");
                    break;
                case '\b':
                    escaped.append("\\b");
                    break;
                case '\f':
                    escaped.append("\\f");
                    break;
                case '\n':
                    escaped.append("\\n");
                    break;
                case '\r':
                    escaped.append("\\r");
                    break;
                case '\t':
                    escaped.append("\\t");
                    break;
                default:
                    if (character < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
            }
        }
        return escaped.toString();
    }

    private static void appendStringArray(StringBuilder json, List<String> values) {
        for (int index = 0; index < values.size(); index++) {
            if (index > 0)
                json.append(", ");
            json.append('"').append(escape(values.get(index))).append('"');
        }
    }

    private static Map<String, Object> object(Object value, String field) {
        if (!(value instanceof Map))
            throw invalid(field + " deve ser um objeto.");
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) value;
        return result;
    }

    private static List<Object> array(Object value, String field) {
        if (!(value instanceof List))
            throw invalid(field + " deve ser uma lista.");
        @SuppressWarnings("unchecked")
        List<Object> result = (List<Object>) value;
        return result;
    }

    private static String string(Object value, String field) {
        if (!(value instanceof String))
            throw invalid(field + " deve ser texto.");
        return (String) value;
    }

    private static int integer(Object value, String field) {
        if (!(value instanceof Number))
            throw invalid(field + " deve ser um número inteiro.");
        double number = ((Number) value).doubleValue();
        if (!Double.isFinite(number) || number != Math.rint(number)
                || number < 0 || number > Integer.MAX_VALUE) {
            throw invalid(field + " deve ser um número inteiro positivo.");
        }
        return (int) number;
    }

    private static int signedInteger(Object value, String field) {
        if (!(value instanceof Number))
            throw invalid(field + " deve ser um número inteiro.");
        double number = ((Number) value).doubleValue();
        if (!Double.isFinite(number) || number != Math.rint(number)
                || number < Integer.MIN_VALUE || number > Integer.MAX_VALUE) {
            throw invalid(field + " deve ser um número inteiro.");
        }
        return (int) number;
    }

    private static double decimal(Object value, String field) {
        if (!(value instanceof Number))
            throw invalid(field + " deve ser um número.");
        double number = ((Number) value).doubleValue();
        if (!Double.isFinite(number) || Math.abs(number) > 10000) {
            throw invalid(field + " está fora do limite permitido.");
        }
        return number;
    }

    private static boolean bool(Object value, String field) {
        if (!(value instanceof Boolean))
            throw invalid(field + " deve ser verdadeiro ou falso.");
        return (Boolean) value;
    }

    private static IllegalArgumentException invalid(String message) {
        return new IllegalArgumentException(message);
    }

    private static final class JsonParser {
        private final String source;
        private int index;

        JsonParser(String source) {
            this.source = source == null ? "" : source;
        }

        Object parse() {
            Object value = readValue();
            skipWhitespace();
            if (index != source.length())
                fail("Conteúdo inesperado após o JSON.");
            return value;
        }

        private Object readValue() {
            skipWhitespace();
            if (index >= source.length())
                return fail("O JSON terminou inesperadamente.");
            char character = source.charAt(index);
            if (character == '{')
                return readObject();
            if (character == '[')
                return readArray();
            if (character == '"')
                return readString();
            if (character == 't')
                return readLiteral("true", Boolean.TRUE);
            if (character == 'f')
                return readLiteral("false", Boolean.FALSE);
            if (character == 'n')
                return readLiteral("null", null);
            if (character == '-' || Character.isDigit(character))
                return readNumber();
            return fail("Valor JSON inválido.");
        }

        private Map<String, Object> readObject() {
            Map<String, Object> result = new LinkedHashMap<>();
            index++;
            skipWhitespace();
            if (consume('}'))
                return result;
            while (true) {
                skipWhitespace();
                if (index >= source.length() || source.charAt(index) != '"') {
                    return fail("A chave do objeto precisa ser texto.");
                }
                String key = readString();
                skipWhitespace();
                require(':');
                if (result.containsKey(key))
                    fail("A chave " + key + " está duplicada.");
                result.put(key, readValue());
                skipWhitespace();
                if (consume('}'))
                    return result;
                require(',');
            }
        }

        private List<Object> readArray() {
            List<Object> result = new ArrayList<>();
            index++;
            skipWhitespace();
            if (consume(']'))
                return result;
            while (true) {
                result.add(readValue());
                skipWhitespace();
                if (consume(']'))
                    return result;
                require(',');
            }
        }

        private String readString() {
            require('"');
            StringBuilder result = new StringBuilder();
            while (index < source.length()) {
                char character = source.charAt(index++);
                if (character == '"')
                    return result.toString();
                if (character < 0x20)
                    return fail("O texto contém um caractere de controle inválido.");
                if (character != '\\') {
                    result.append(character);
                    continue;
                }
                if (index >= source.length())
                    return fail("Sequência de escape incompleta.");
                char escaped = source.charAt(index++);
                switch (escaped) {
                    case '"':
                        result.append('"');
                        break;
                    case '\\':
                        result.append('\\');
                        break;
                    case '/':
                        result.append('/');
                        break;
                    case 'b':
                        result.append('\b');
                        break;
                    case 'f':
                        result.append('\f');
                        break;
                    case 'n':
                        result.append('\n');
                        break;
                    case 'r':
                        result.append('\r');
                        break;
                    case 't':
                        result.append('\t');
                        break;
                    case 'u':
                        result.append(readUnicodeEscape());
                        break;
                    default:
                        return fail("Sequência de escape inválida.");
                }
            }
            return fail("Texto JSON sem aspas de fechamento.");
        }

        private char readUnicodeEscape() {
            if (index + 4 > source.length())
                return fail("Escape Unicode incompleto.");
            int value = 0;
            for (int digit = 0; digit < 4; digit++) {
                int hex = Character.digit(source.charAt(index++), 16);
                if (hex < 0)
                    return fail("Escape Unicode inválido.");
                value = value * 16 + hex;
            }
            return (char) value;
        }

        private Number readNumber() {
            int start = index;
            consume('-');
            if (!consume('0')) {
                if (index >= source.length() || !Character.isDigit(source.charAt(index))) {
                    return fail("Número JSON inválido.");
                }
                while (index < source.length() && Character.isDigit(source.charAt(index)))
                    index++;
            }
            if (consume('.')) {
                if (index >= source.length() || !Character.isDigit(source.charAt(index))) {
                    return fail("Número JSON inválido.");
                }
                while (index < source.length() && Character.isDigit(source.charAt(index)))
                    index++;
            }
            if (index < source.length() && (source.charAt(index) == 'e' || source.charAt(index) == 'E')) {
                index++;
                if (index < source.length() && (source.charAt(index) == '+' || source.charAt(index) == '-'))
                    index++;
                if (index >= source.length() || !Character.isDigit(source.charAt(index))) {
                    return fail("Expoente JSON inválido.");
                }
                while (index < source.length() && Character.isDigit(source.charAt(index)))
                    index++;
            }
            try {
                return Double.parseDouble(source.substring(start, index));
            } catch (NumberFormatException exception) {
                return fail("Número JSON inválido.");
            }
        }

        private Object readLiteral(String literal, Object value) {
            if (!source.startsWith(literal, index))
                return fail("Valor JSON inválido.");
            index += literal.length();
            return value;
        }

        private boolean consume(char expected) {
            if (index < source.length() && source.charAt(index) == expected) {
                index++;
                return true;
            }
            return false;
        }

        private void require(char expected) {
            if (!consume(expected))
                fail("Esperado '" + expected + "'.");
        }

        private void skipWhitespace() {
            while (index < source.length() && Character.isWhitespace(source.charAt(index)))
                index++;
        }

        private <T> T fail(String message) {
            throw invalid(message + " Posição " + index + ".");
        }
    }
}
