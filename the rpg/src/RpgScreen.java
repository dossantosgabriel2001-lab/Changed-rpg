import java.awt.BorderLayout;
import java.awt.BasicStroke;
import java.awt.Dialog;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.Cursor;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JWindow;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JOptionPane;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTabbedPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.LineBorder;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Tela principal do RPG e primeiro segmento jogável.
 *
 * Esta classe recebe uma cópia imutável da ficha produzida em App.java.
 * A exploração da sala, o inventário, os testes e o estado da gosma ficam
 * inteiramente separados do criador de personagem.
 */
@SuppressWarnings("serial")
public final class RpgScreen extends JPanel {
    private static final Color TERMINAL_GREEN = new Color(190, 255, 196);
    private static final Color TERMINAL_BLACK = new Color(3, 8, 4);
    private static final Color DIM_GREEN = new Color(105, 155, 110);
    private static final Color HP_COLOR = new Color(0, 211, 128);
    private static final Color ENERGY_COLOR = new Color(70, 175, 255);
    private static final Color INFECTION_COLOR = new Color(225, 175, 55);
    private static final int MAX_LOG_CHARACTERS = 40_000;
    private static final int CARDBOARD_SHIELD_PHYSICAL_CAPACITY = 6;
    private static final int CARDBOARD_SHIELD_INFECTION_CAPACITY = 20;
    private static final int IRON_SHIELD_PHYSICAL_CAPACITY = 12;
    private static final int IRON_SHIELD_INFECTION_CAPACITY = 35;
    private static final int CARDBOARD_CHESTPLATE_PHYSICAL_CAPACITY = 5;
    private static final int CARDBOARD_CHESTPLATE_INFECTION_CAPACITY = 20;
    private static final int IMPROVISED_ARMOR_PHYSICAL_CAPACITY = 2;
    private static final int IMPROVISED_ARMOR_INFECTION_CAPACITY = 15;
    private static final float FONT_SCALE = 1.20f;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Pattern BOLD_MARKUP = Pattern.compile("\\*\\*(.+?)\\*\\*|\\*(.+?)\\*", Pattern.DOTALL);
    private static final Pattern ENEMY_DICE = Pattern.compile(
            "^(?:([0-9]{1,4})|([1-9][0-9]?)d([1-9][0-9]{0,2})([+-][0-9]{1,3})?)$");
    private static final Random RANDOM = new Random();

    private final CharacterSheet character;
    private final Runnable closeAction;
    private final Map<String, Integer> inventory = new LinkedHashMap<>();
    private final Map<String, Integer> permanentSkillBonuses = new LinkedHashMap<>();
    private final Map<String, Integer> permanentStatBonuses = new LinkedHashMap<>();
    private final Set<String> playerDebuffedStatuses = new LinkedHashSet<>();
    private final Set<String> playerDebuffedSkills = new LinkedHashSet<>();
    private int activePlayerDebuffAmount;
    private int playerDebuffTurnsRemaining;
    private boolean playerDebuffAppliedThisEnemyTurn;
    private final Map<Integer, Integer> customButtonUses = new LinkedHashMap<>();
    /** Botões que já foram acionados, inclusive os de uso ilimitado. */
    private final Set<Integer> activatedCustomButtons = new LinkedHashSet<>();
    private Map<Integer, MapButtonVisibilityRules.Rule> mapButtonVisibilityRules = Map.of();
    /** Regras de custo e recompensa das trocas configuradas nos botões do mapa. */
    private Map<Integer, MapButtonTradeRules.TradeRule> mapButtonTradeRules = Map.of();
    private Map<Integer, MapButtonStatusCheckRules.Rule> mapButtonStatusCheckRules = Map.of();
    private Map<String, Map<Integer, Integer>> mapEnemyNextAbilityRules = Map.of();
    private Map<String, Map<Integer, Boolean>> mapEnemyDefendibleRules = Map.of();
    private Map<String, Map<Integer, MapEnemyAbilityRules.AbilityConfig>> mapEnemyAbilityConfigs = Map.of();
    private Map<String, List<MapEnemyAbilityRules.DayBuffConfig>> mapEnemyDayBuffConfigs = Map.of();
    private Map<Integer, Integer> mapButtonRetryCooldownDays = Map.of();
    /** Cooldown em dias aplicado quando um botão é acionado. */
    private Map<Integer, Integer> mapButtonUseCooldownDays = Map.of();
    private final Map<Integer, Integer> customButtonUseCooldownUntilDay = new LinkedHashMap<>();
    private final Set<String> activeMapEnemyDayBuffKeys = new LinkedHashSet<>();
    private final Map<String, Integer> lastMapEnemyDayBuffRollDays = new LinkedHashMap<>();
    private final Map<Integer, Integer> customButtonNextAttemptDay = new LinkedHashMap<>();
    private Map<String, String> mapEnemyVictoryDialogues = Map.of();
    private Map<String, MapEnemyAbilityRules.ConversationConfig> mapEnemyConversationConfigs = Map.of();
    /** Requisitos dos botões ligados à derrota de perfis de inimigos personalizados. */
    private Map<Integer, String> mapButtonEnemyProgressRequirements = Map.of();
    /** IDs de perfis já derrotados nesta campanha; persistidos junto do save. */
    private final Set<String> defeatedMapEnemyIds = new LinkedHashSet<>();
    /** Reputação independente por NPC, persistida no save da campanha; padrão 0. */
    private final Map<String, Integer> mapNpcReputation = new LinkedHashMap<>();
    private final Set<Integer> visitedCustomRooms = new LinkedHashSet<>();
    /**
     * Energia exata de cada frasco; valores são consumidos na ordem em que foram
     * preparados.
     */
    private final Map<String, List<Integer>> orangeJuiceRecoveryValues = new LinkedHashMap<>();

    private int currentHp;
    private int currentEnergy;
    private int currentInfection;

    private JTextPane storyText;
    private JTextPane eventLog;
    private JPanel optionsPanel;
    private JPanel equipmentPanel;
    private JPanel defensiveEquipmentPanel;
    private JLabel equippedWeaponLabel;
    private String equippedWeapon = "Soco";
    private String equippedArmor = "";
    private String equippedShield = "";
    private Runnable pendingStoryAction;
    private String lastEnemyNarrative = "";
    private JScrollPane optionsScroll;
    private JTextArea situationText;
    private JTextArea inventoryText;
    private JTextArea attributeSheetText;
    private JTextArea skillSheetText;
    private MapPanel mapPanel;
    private TerminalPanel gameplayTerminalPanel;
    private final List<JComboBox<String>> abilitySlotSelectors = new ArrayList<>();
    private final String[] assignedAbilities = { "SUPER CHUTE", "RESPIRAR", "CONVERSAR" };
    private boolean updatingAbilitySlots;
    private String currentStoryTitle = "";
    private String currentStoryBody = "";
    private String activeCampaignStoryOverride;
    private Set<String> activeCampaignOriginalStoryBodies;

    // Navegação e exploração entre a sala de contenção e a sala circular.
    private int currentRoom = 1;
    private boolean ductPromptPending;
    private boolean ductPromptShown;
    private boolean doorUnlocked;
    private boolean secondRoomVisited;
    private boolean secondRoomDocumentsViewed;
    private int secondRoomDocumentPage = -1;
    private int secondRoomCrateSearches;
    private final Set<String> crateItemTypesCollected = new LinkedHashSet<>();
    private boolean secondRoomDoorsChecked;
    private boolean leftDoorInvestigated;
    private boolean leftDoorCodeFound;
    private boolean leftDoorUnlocked;
    private boolean fourthRoomVisited;
    private boolean fourthRoomBoxesInspected;
    private int fourthRoomBoxAttempts;
    private int fourthRoomLootCollected;
    private boolean fourthRoomContainerCollected;
    private int fourthRoomForceDifficulty = 18;
    private boolean rightDoorInvestigated;
    private boolean rightDoorOpened;
    private boolean knightEnergyWarning;
    private boolean knightEncounterStarted;
    private boolean knightWaitingAtRoom2;
    private boolean knightDefeated;
    private boolean knightVictoryBonusGranted;
    private boolean knightBypassedAwaitingEntry;
    private boolean thirdRoomCratesSearched;
    private int thirdRoomCrateSearches;
    private int thirdRoomBoxDisassemblies;
    private boolean thirdRoomVisited;
    private boolean knightSkillUpgradeUsed;
    private boolean knightSkillUpgradePending;
    private boolean knightSkillUpgradeDialogOpen;
    private boolean scientistKnifeCollected;
    private int lastOrangeTreeCollectionDay;
    private boolean baseUnlocked;
    private boolean gooWallPresent = true;
    private boolean gooWallRemoved;
    private boolean floorGooPresent;
    private boolean ventilationSealed;
    private boolean craftMenuOpen;
    private boolean sleepTransitionActive;
    private boolean firstWeekWakeMessageShown;
    private boolean firstMonthWakeMessageShown;
    private boolean secondRoomRandomGooPending;
    private boolean secondRoomRandomKnightPending;
    private int lastKnightRandomEncounterDay = -100;
    private boolean room5Visited;
    private boolean room5WarehouseVisited;
    private boolean room5SmallCratesSearched;
    private int room5SmallCrateSearches;
    private boolean room5ComputerCollected;
    private boolean room5ComputerBroken;
    private boolean room5BackupComputerFound;
    private boolean room5BackupComputerAttempted;
    private boolean baseComputerConnected;
    private boolean computerFilesViewed;
    private boolean computerTrainingWatched;
    private boolean computerTraining2Found;
    private boolean computerTraining2Watched;
    private int autocontrolTrainingProgress;
    private boolean room5ActionTaken;
    private boolean room5LatexInfectionCause;
    private boolean gymWeightUpgradePending;
    private boolean gymWeightUpgradeDialogOpen;

    // Módulos e estado do mini robô exclusivo do Engenheiro.
    private boolean robotTurnPending;
    private int robotAttackModuleLevel;
    private int robotDisinfectionModuleLevel;
    private int robotLatexStorageLevel;
    private int robotRefrigerationModuleLevel;
    private boolean robotItemModuleUnlocked;
    private int robotStoredLatex;
    private int robotTurnCount;
    private int robotOverheat = 1;
    private int robotTotalUpgrades;
    private boolean robotBroken;

    // Progressão por dias, ideias e receitas desbloqueadas.
    private int currentDay = 1;
    private int permanentMaxHpBonus;
    private int permanentMaxEnergyBonus;
    private int temporaryMaxEnergyBonus;
    private int temporaryMaxEnergyBonusExpiresDay;
    private int room5WarehouseCrateSearches;
    private int room5WarehouseBoxDisassemblies;
    private int gymWeightUses; // contador legado, conservado apenas para migrar saves antigos
    private int gymEnergyGainPoints;
    private int gymTrainingUsesProgress;
    /** Quantas sessões de treino foram feitas no dia registrado. */
    private int gymTrainingUsesToday;
    private int gymTrainingTrackedDay = 1;
    /** Dia em que o jogador ainda estará descansando após treinar 2+ vezes no dia anterior. */
    private int gymRecoveryBlockedDay;
    private boolean gymStrengthBonusGranted;
    private int lastIdeaDay = -100;
    private int ideaDifficulty = 10;
    private final Set<String> unlockedIdeaCrafts = new LinkedHashSet<>();
    private boolean firstRoomContainerCollected;
    private int secondRoomContainersCollected;
    private int secondRoomBoxDisassemblies;
    private int maximumBoxDisassemblies = 3;
    private int ventilationDismantlingCharges;

    // Equipamentos defensivos e seus limites de durabilidade.
    private boolean improvisedArmorActive;
    private int armorPhysicalDamageTaken;
    private int armorInfectionAbsorbed;
    private boolean cardboardShieldActive;
    private int shieldPhysicalDamageAbsorbed;
    private int shieldInfectionAbsorbed;
    private int improvedShieldPhysicalDamageTaken;
    private int improvedShieldInfectionAbsorbed;
    private boolean shieldDefendingThisTurn;

    // Teste de exaustão separado, depois do turno da gosma.
    private boolean exhaustionCheckPending;
    private int exhaustionDifficulty = 6;
    private boolean equipmentBreakNeedsAcknowledgement;

    // Pequeno intervalo entre as ações de combate para impedir cliques em
    // sequência.
    private boolean combatInputLocked;
    private Timer combatDelayTimer;
    private String lastRollSummary = "Nenhuma rolagem realizada.";
    private String lastDamageSummary = "Nenhum dano registrado.";
    private JProgressBar hpBar;
    private JProgressBar energyBar;
    private JProgressBar infectionBar;
    private JLabel hpValue;
    private JLabel energyValue;
    private JLabel infectionValue;

    private boolean ductsChecked;
    private boolean documentsChecked;
    private boolean capsuleChecked;
    private boolean cameraChecked;
    private boolean thirdDuctChecked;
    private GooStage gooStage = GooStage.UNSEEN;
    private int gooAttempt = 0;
    private int eventsSinceLastTrim;

    private boolean secondDuctChecked;
    private boolean touchedGoo;
    private boolean inCombat;
    /** A ação do jogador terminou; o turno da gosma aguarda o botão PROSSEGUIR. */
    private boolean enemyTurnPending;
    private boolean gameOver;
    private boolean gooEnemyDefeated;
    private boolean gooAttached;
    private boolean gooAttachedToFoot;
    private boolean gooAttachedThisTurn;
    private boolean gooBonusNextGrab;
    private boolean defendingThisTurn;
    /** Acréscimo acumulado do custo dos próximos ataques durante a luta atual. */
    private int combatAttackCostIncrease;
    /** Marca se a ação que acabou de terminar foi um ataque do jogador. */
    private boolean combatAttackActionThisTurn;
    private int gooEnemyHp = 14;
    private int gooDamageSinceAttachment;
    private boolean knightGrabbed;
    private int knightGrabDamage;
    private int knightLastGrabInfection;
    private int knightChargeBonus;
    private boolean knightPrecisionAgilityPenalty;
    private int knightStunTurns;
    private int lastDieSides;
    private int lastDieResult;
    private boolean persistentRerollAvailable;
    private int breathsUsed;
    private int efficientStrikeCounter;
    private int gooConfusedTurns;
    private int enemyDistractedTurns;
    private int configuredEnemyActionBonus;
    /** Turno inimigo atual da luta personalizada (usado para cooldowns). */
    private int customEnemyTurnCounter;
    /** Último turno em que cada habilidade foi usada na luta atual. */
    private final Map<Integer, Integer> customEnemyAbilityLastUsedTurn = new LinkedHashMap<>();
    /** Quantidade de usos de cada habilidade na luta atual. */
    private final Map<Integer, Integer> customEnemyAbilityUses = new LinkedHashMap<>();
    /** Índice da habilidade que o inimigo deve usar no próximo turno. */
    private int configuredEnemyForcedAbilityIndex = -1;
    /** Estado contínuo de agarrão iniciado por uma habilidade de inimigo personalizado. */
    private boolean customEnemyGrabActive;
    private int customEnemyGrabAbilityIndex = -1;
    private int customEnemyGrabDamageTaken;
    /** Leituras feitas no livro atual (3 na primeira cópia, 5 na segunda). */
    private int medicineBookReadProgress;
    /** Bônus permanente já recebido dos dois livros, limitado a +2. */
    private int medicineBookBonus;
    /** Total de cópias de Livro de medicina já obtidas durante a campanha. */
    private int medicineBooksAcquired;
    /** Livros adicionais obtidos depois de Medicina +1, ainda disponíveis para leitura de Inteligência. */
    private int medicineBooksAvailableForIntelligence;
    /** Exemplares já lidos que continuam no inventário e podem ser desmontados em páginas. */
    private int medicineBooksReadAndKept;
    /** Quantidade de livros completos lidos para ganhar +1 de Inteligência (limite 5). */
    private int intelligenceBooksRead;
    /** Impede conceder novamente o ponto de Inteligência ao restaurar uma campanha. */
    private boolean intelligenceBookBonusGranted;
    /** Primeiro livro concluído: metade do bônus de Medicina já foi estudada. */
    private boolean medicineBookHalfProgress;
    private boolean combatTargetIsHuman;
    private CombatMenu combatMenu = CombatMenu.MAIN;
    private CombatOrigin combatOrigin = CombatOrigin.INITIAL_DUCT;
    private String activeEnemyProfileId = "";
    private String pendingEnemyDeathEnding = "";

    private enum CombatOrigin {
        INITIAL_DUCT, SECOND_ROOM_CHASE, SECOND_ROOM_RANDOM, BASE_WALL, SLEEP, KNIGHT_DOOR,
        CUSTOM_GOO, CUSTOM_KNIGHT, CUSTOM_PROFILE
    }

    private enum CombatMenu {
        MAIN, SPECIAL, INVENTORY
    }

    private static final class CraftRecipe {
        final String id;
        final String name;
        final String cost;
        final String utility;
        final String description;
        final int energyCost;

        CraftRecipe(String id, String name, String cost, String utility,
                String description, int energyCost) {
            this.id = id;
            this.name = name;
            this.cost = cost;
            this.utility = utility;
            this.description = description;
            this.energyCost = energyCost;
        }
    }

    private static final class RobotUpgrade {
        final String id;
        final String name;
        final String cost;
        final String utility;
        final int energyCost;

        RobotUpgrade(String id, String name, String cost, String utility, int energyCost) {
            this.id = id;
            this.name = name;
            this.cost = cost;
            this.utility = utility;
            this.energyCost = energyCost;
        }
    }

    private enum MaterialRarity {
        COMMON, RARE
    }

    /** Material consumido por uma receita ou aprimoramento. */
    private static final class CraftMaterialCost {
        final String key;
        final String displayName;
        final int amount;
        final MaterialRarity rarity;

        CraftMaterialCost(String key, String displayName, int amount, MaterialRarity rarity) {
            this.key = key;
            this.displayName = displayName;
            this.amount = amount;
            this.rarity = rarity;
        }
    }

    /** Resultado da característica Gambiara para um craft específico. */
    private static final class CraftSavings {
        final Map<String, Integer> savedAmounts;
        final String description;
        final String rollDescription;

        CraftSavings(Map<String, Integer> savedAmounts, String description,
                String rollDescription) {
            this.savedAmounts = savedAmounts == null
                    ? new LinkedHashMap<>()
                    : new LinkedHashMap<>(savedAmounts);
            this.description = description == null ? "" : description;
            this.rollDescription = rollDescription == null ? "" : rollDescription;
        }

        int saved(String key) {
            return savedAmounts.getOrDefault(key, 0);
        }
    }

    private static final String CARDBOARD_COST_KEY = "__PAPELAO_AGREGADO__";

    private enum GooStage {
        UNSEEN,
        OFFER,
        WARNING,
        ATTACHED_FIRST,
        RETRY,
        RESOLVED
    }

    public RpgScreen(CharacterSheet character, Runnable closeAction) {
        this(character, closeAction, null);
    }

    /** Cria a sessão e, quando houver, restaura o último ponto de descanso. */
    public RpgScreen(CharacterSheet character, Runnable closeAction,
            Map<String, String> savedSession) {
        super(new BorderLayout(14, 14));
        if (character == null) {
            throw new IllegalArgumentException("A ficha do personagem não pode ser nula.");
        }
        this.character = character;
        this.closeAction = closeAction;
        AudioManager.playExplorationMusic();

        currentHp = character.maxHp;
        currentEnergy = getMaxEnergy();
        currentInfection = 0;
        initializeStartingInventory();
        // Persistente começa a campanha com seu único rerrolamento disponível.
        persistentRerollAvailable = hasCharacteristic("Persistente");

        setOpaque(true);
        setBackground(TERMINAL_BLACK);
        setBorder(BorderFactory.createEmptyBorder(14, 16, 16, 16));
        add(createHeader(), BorderLayout.NORTH);
        add(createMainColumns(), BorderLayout.CENTER);
        mapButtonVisibilityRules = MapButtonVisibilityRules.load(MapLayout.findGameMapFile());
        mapButtonTradeRules = MapButtonTradeRules.load(MapLayout.findGameMapFile());
        mapButtonStatusCheckRules = MapButtonStatusCheckRules.load(MapLayout.findGameMapFile());
        mapEnemyNextAbilityRules = MapEnemyAbilityRules.load(MapLayout.findGameMapFile());
        mapEnemyDefendibleRules = MapEnemyAbilityRules.loadDefendibleRules(MapLayout.findGameMapFile());
        mapEnemyAbilityConfigs = MapEnemyAbilityRules.loadAbilityConfigs(MapLayout.findGameMapFile());
        mapEnemyDayBuffConfigs = MapEnemyAbilityRules.loadDayBuffConfigs(MapLayout.findGameMapFile());
        mapButtonRetryCooldownDays = MapEnemyAbilityRules.loadButtonRetryCooldownDays(MapLayout.findGameMapFile());
        mapButtonUseCooldownDays = MapButtonUseCooldownRules.load(MapLayout.findGameMapFile());
        mapEnemyVictoryDialogues = MapEnemyAbilityRules.loadVictoryDialogues(
                MapLayout.findGameMapFile());
        mapEnemyConversationConfigs = MapEnemyAbilityRules.loadConversationConfigs(
                MapLayout.findGameMapFile());
        mapButtonEnemyProgressRequirements = MapEnemyAbilityRules
                .loadButtonEnemyProgressRequirements(MapLayout.findGameMapFile());

        boolean restored = restoreSession(savedSession);
        updateSituationDisplay();
        updateInventoryDisplay();
        updateStatusDisplay();
        refreshEquipmentPanel();
        refreshAbilitySlots();
        refreshSkillSheet();

        if (restored) {
            setStory(currentStoryTitle, currentStoryBody);
            addEvent("SISTEMA // Campanha restaurada a partir do último descanso salvo.");
        } else {
            setStory("DESPERTAR // SALA DE CONTENÇÃO", getInitialNarrative());
            addEvent("SISTEMA // Ficha de " + character.name + " validada.");
            addEvent("SISTEMA // Sessão iniciada. Status restaurados.");
            addEvent("SISTEMA // O personagem acordou na sala de contenção.");
        }
        if (mapPanel != null && !mapPanel.getLoadError().isEmpty()) {
            addEvent("MAPA // O mapa editado não pôde ser carregado; usando o mapa padrão. "
                    + mapPanel.getLoadError());
        }
        rebuildRoomOptions();
    }

    /** Dados imutáveis transferidos pelo App.java após a validação da ficha. */
    public static final class CharacterSheet {
        public final String name;
        public final String age;
        public final String className;
        public final String classAbilities;
        public final String[] statNames;
        public final int[] statValues;
        public final String[] skillNames;
        public final int[] skillValues;
        public final String firstCharacteristic;
        public final String firstCharacteristicDescription;
        public final String secondCharacteristic;
        public final String secondCharacteristicDescription;
        public final String trauma;
        public final String traumaDescription;
        public final int maxHp;
        public final int maxEnergy;
        public final int maxInfection;

        public CharacterSheet(
                String name,
                String age,
                String className,
                String classAbilities,
                String[] statNames,
                int[] statValues,
                String[] skillNames,
                int[] skillValues,
                String firstCharacteristic,
                String firstCharacteristicDescription,
                String secondCharacteristic,
                String secondCharacteristicDescription,
                String trauma,
                String traumaDescription,
                int maxHp,
                int maxEnergy,
                int maxInfection) {
            this.name = safe(name);
            this.age = safe(age);
            this.className = safe(className);
            this.classAbilities = safe(classAbilities);
            this.statNames = statNames == null ? new String[0] : statNames.clone();
            this.statValues = statValues == null ? new int[0] : statValues.clone();
            this.skillNames = skillNames == null ? new String[0] : skillNames.clone();
            this.skillValues = skillValues == null ? new int[0] : skillValues.clone();
            this.firstCharacteristic = safe(firstCharacteristic);
            this.firstCharacteristicDescription = safe(firstCharacteristicDescription);
            this.secondCharacteristic = safe(secondCharacteristic);
            this.secondCharacteristicDescription = safe(secondCharacteristicDescription);
            this.trauma = safe(trauma);
            this.traumaDescription = safe(traumaDescription);
            this.maxHp = Math.max(1, maxHp);
            this.maxEnergy = Math.max(1, maxEnergy);
            this.maxInfection = Math.max(1, maxInfection);
        }

        private static String safe(String value) {
            return value == null ? "" : value;
        }
    }

    private void initializeStartingInventory() {
        if ("Sujeito de Teste".equalsIgnoreCase(character.className)) {
            addItem("Canivete", 1);
            equippedWeapon = "Canivete";
        } else if ("Cientista".equalsIgnoreCase(character.className)) {
            addItem("Cartão de acesso nível 2", 1);
        } else if ("Guarda".equalsIgnoreCase(character.className)) {
            addItem("Bastão de choque", 1);
            equippedWeapon = "Bastão de choque";
        } else if (isEngineer()) {
            addItem("Chave de fenda", 1);
            equippedWeapon = "Chave de fenda";
            addItem("Mini robô", 1);
        }
    }

    /** Cria uma fotografia completa da campanha para salvar somente ao dormir. */
    private Map<String, String> createSessionSnapshot() {
        Map<String, String> state = new LinkedHashMap<>();
        putSessionValue(state, "currentHp", currentHp);
        putSessionValue(state, "currentEnergy", currentEnergy);
        putSessionValue(state, "currentInfection", currentInfection);
        putSessionValue(state, "equippedWeapon", equippedWeapon);
        putSessionValue(state, "equippedArmor", equippedArmor);
        putSessionValue(state, "equippedShield", equippedShield);
        putSessionValue(state, "currentRoom", currentRoom);

        String[] booleanFields = {
                "ductPromptPending", "ductPromptShown", "doorUnlocked", "secondRoomVisited",
                "secondRoomDocumentsViewed", "secondRoomDoorsChecked", "leftDoorInvestigated",
                "leftDoorCodeFound", "leftDoorUnlocked", "fourthRoomVisited", "fourthRoomBoxesInspected",
                "fourthRoomContainerCollected",
                "rightDoorInvestigated", "rightDoorOpened", "knightEnergyWarning",
                "knightEncounterStarted", "knightWaitingAtRoom2", "knightDefeated", "knightVictoryBonusGranted",
                "knightBypassedAwaitingEntry", "thirdRoomCratesSearched", "thirdRoomVisited", "knightSkillUpgradeUsed",
                "knightSkillUpgradePending",
                "scientistKnifeCollected",
                "baseUnlocked", "gooWallPresent", "gooWallRemoved", "floorGooPresent",
                "ventilationSealed", "firstRoomContainerCollected", "improvisedArmorActive",
                "cardboardShieldActive", "shieldDefendingThisTurn", "exhaustionCheckPending",
                "equipmentBreakNeedsAcknowledgement", "ductsChecked", "documentsChecked",
                "capsuleChecked", "cameraChecked", "thirdDuctChecked", "secondDuctChecked",
                "touchedGoo", "inCombat", "enemyTurnPending", "gameOver", "gooEnemyDefeated",
                "firstWeekWakeMessageShown", "firstMonthWakeMessageShown",
                "secondRoomRandomGooPending", "secondRoomRandomKnightPending",
                "room5Visited", "room5WarehouseVisited", "room5SmallCratesSearched",
                "room5ComputerCollected", "room5ComputerBroken", "room5BackupComputerFound",
                "room5BackupComputerAttempted",
                "baseComputerConnected", "computerFilesViewed", "computerTrainingWatched", "computerTraining2Found",
                "computerTraining2Watched", "room5ActionTaken", "room5LatexInfectionCause", "gymWeightUpgradePending",
                "robotTurnPending", "robotItemModuleUnlocked", "robotBroken",
                "medicineBookHalfProgress", "gymStrengthBonusGranted", "intelligenceBookBonusGranted",
                "combatAttackActionThisTurn",
                "gooAttached", "gooAttachedToFoot", "gooAttachedThisTurn", "gooBonusNextGrab",
                "defendingThisTurn", "persistentRerollAvailable",
                "combatTargetIsHuman", "knightGrabbed", "knightPrecisionAgilityPenalty",
                "playerDebuffAppliedThisEnemyTurn", "customEnemyGrabActive"
        };
        for (String field : booleanFields) {
            try {
                java.lang.reflect.Field reflected = RpgScreen.class.getDeclaredField(field);
                reflected.setAccessible(true);
                putSessionValue(state, field, reflected.getBoolean(this));
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Não foi possível salvar o campo " + field, exception);
            }
        }

        String[] integerFields = {
                "secondRoomDocumentPage", "secondRoomCrateSearches", "currentDay", "lastIdeaDay",
                "ideaDifficulty", "secondRoomContainersCollected", "secondRoomBoxDisassemblies",
                "maximumBoxDisassemblies", "ventilationDismantlingCharges", "armorPhysicalDamageTaken",
                "armorInfectionAbsorbed", "shieldPhysicalDamageAbsorbed", "shieldInfectionAbsorbed",
                "improvedShieldPhysicalDamageTaken", "improvedShieldInfectionAbsorbed",
                "exhaustionDifficulty", "gooAttempt", "gooEnemyHp",
                "gooDamageSinceAttachment", "lastDieSides", "lastDieResult", "breathsUsed",
                "efficientStrikeCounter", "gooConfusedTurns", "enemyDistractedTurns",
                "configuredEnemyActionBonus", "configuredEnemyForcedAbilityIndex",
                "customEnemyTurnCounter", "customEnemyGrabAbilityIndex", "customEnemyGrabDamageTaken", "activePlayerDebuffAmount",
                "playerDebuffTurnsRemaining", "medicineBookReadProgress",
                "medicineBookBonus", "medicineBooksAcquired", "medicineBooksAvailableForIntelligence",
                "medicineBooksReadAndKept", "intelligenceBooksRead", "combatAttackCostIncrease",
                "lastOrangeTreeCollectionDay", "knightGrabDamage", "knightLastGrabInfection", "knightChargeBonus",
                "knightStunTurns",
                "fourthRoomBoxAttempts", "fourthRoomLootCollected", "fourthRoomForceDifficulty",
                "thirdRoomBoxDisassemblies", "thirdRoomCrateSearches", "room5SmallCrateSearches",
                "permanentMaxHpBonus", "permanentMaxEnergyBonus",
                "temporaryMaxEnergyBonus", "temporaryMaxEnergyBonusExpiresDay",
                "room5WarehouseCrateSearches", "room5WarehouseBoxDisassemblies", "gymWeightUses",
                "gymEnergyGainPoints", "gymTrainingUsesProgress",
                "gymTrainingUsesToday", "gymTrainingTrackedDay", "gymRecoveryBlockedDay",
                "autocontrolTrainingProgress",
                "robotAttackModuleLevel", "robotDisinfectionModuleLevel", "robotLatexStorageLevel",
                "robotRefrigerationModuleLevel", "robotStoredLatex", "robotTurnCount",
                "robotOverheat", "robotTotalUpgrades", "lastKnightRandomEncounterDay"
        };
        for (String field : integerFields) {
            try {
                java.lang.reflect.Field reflected = RpgScreen.class.getDeclaredField(field);
                reflected.setAccessible(true);
                putSessionValue(state, field, reflected.getInt(this));
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Não foi possível salvar o campo " + field, exception);
            }
        }

        putSessionValue(state, "gooStage", gooStage.name());
        putSessionValue(state, "combatMenu", combatMenu.name());
        putSessionValue(state, "combatOrigin", combatOrigin.name());
        putSessionValue(state, "activeEnemyProfileId", activeEnemyProfileId);
        putSessionValue(state, "pendingEnemyDeathEnding", pendingEnemyDeathEnding);
        putSessionValue(state, "lastRollSummary", lastRollSummary);
        putSessionValue(state, "lastDamageSummary", lastDamageSummary);
        putSessionValue(state, "lastEnemyNarrative", lastEnemyNarrative);
        putSessionValue(state, "storyTitle", currentStoryTitle);
        putSessionValue(state, "storyBody", currentStoryBody);
        putSessionValue(state, "eventHistory", eventLog == null ? "" : eventLog.getText());
        putSessionValue(state, "customButtonUse.count", customButtonUses.size());
        int customButtonUseIndex = 0;
        for (Map.Entry<Integer, Integer> entry : customButtonUses.entrySet()) {
            putSessionValue(state, "customButtonUse." + customButtonUseIndex + ".id", entry.getKey());
            putSessionValue(state, "customButtonUse." + customButtonUseIndex + ".used", entry.getValue());
            customButtonUseIndex++;
        }
        putSessionValue(state, "activatedCustomButton.count", activatedCustomButtons.size());
        int activatedButtonIndex = 0;
        for (Integer buttonId : activatedCustomButtons) {
            putSessionValue(state, "activatedCustomButton." + activatedButtonIndex++, buttonId);
        }
        putSessionValue(state, "customButtonCooldown.count", customButtonNextAttemptDay.size());
        int cooldownIndex = 0;
        for (Map.Entry<Integer, Integer> entry : customButtonNextAttemptDay.entrySet()) {
            putSessionValue(state, "customButtonCooldown." + cooldownIndex + ".id", entry.getKey());
            putSessionValue(state, "customButtonCooldown." + cooldownIndex + ".day", entry.getValue());
            cooldownIndex++;
        }
        putSessionValue(state, "customButtonUseCooldown.count", customButtonUseCooldownUntilDay.size());
        int useCooldownIndex = 0;
        for (Map.Entry<Integer, Integer> entry : customButtonUseCooldownUntilDay.entrySet()) {
            putSessionValue(state, "customButtonUseCooldown." + useCooldownIndex + ".id", entry.getKey());
            putSessionValue(state, "customButtonUseCooldown." + useCooldownIndex + ".day", entry.getValue());
            useCooldownIndex++;
        }
        saveStringSet(state, "activeMapEnemyDayBuffs", activeMapEnemyDayBuffKeys);
        putSessionValue(state, "mapEnemyDayBuffRoll.count", lastMapEnemyDayBuffRollDays.size());
        int dailyBuffRollIndex = 0;
        for (Map.Entry<String, Integer> entry : lastMapEnemyDayBuffRollDays.entrySet()) {
            putSessionValue(state, "mapEnemyDayBuffRoll." + dailyBuffRollIndex + ".key", entry.getKey());
            putSessionValue(state, "mapEnemyDayBuffRoll." + dailyBuffRollIndex + ".day", entry.getValue());
            dailyBuffRollIndex++;
        }
        putSessionValue(state, "customEnemyAbilityState.count", customEnemyAbilityUses.size());
        int abilityStateIndex = 0;
        for (Map.Entry<Integer, Integer> entry : customEnemyAbilityUses.entrySet()) {
            int abilityIndex = entry.getKey();
            String prefix = "customEnemyAbilityState." + abilityStateIndex++ + ".";
            putSessionValue(state, prefix + "abilityIndex", abilityIndex);
            putSessionValue(state, prefix + "uses", entry.getValue());
            putSessionValue(state, prefix + "lastUsedTurn",
                    customEnemyAbilityLastUsedTurn.getOrDefault(abilityIndex, -1));
        }
        putSessionValue(state, "visitedCustomRoom.count", visitedCustomRooms.size());
        int visitedRoomIndex = 0;
        for (Integer roomId : visitedCustomRooms) {
            putSessionValue(state, "visitedCustomRoom." + visitedRoomIndex++, roomId);
        }

        putSessionValue(state, "inventory.count", inventory.size());
        int inventoryIndex = 0;
        for (Map.Entry<String, Integer> entry : inventory.entrySet()) {
            putSessionValue(state, "inventory." + inventoryIndex + ".name", entry.getKey());
            putSessionValue(state, "inventory." + inventoryIndex + ".amount", entry.getValue());
            inventoryIndex++;
        }
        putSessionValue(state, "orangeJuiceRecovery.count", orangeJuiceRecoveryValues.size());
        int juiceIndex = 0;
        for (Map.Entry<String, List<Integer>> entry : orangeJuiceRecoveryValues.entrySet()) {
            putSessionValue(state, "orangeJuiceRecovery." + juiceIndex + ".name", entry.getKey());
            putSessionValue(state, "orangeJuiceRecovery." + juiceIndex + ".values",
                    entry.getValue().stream().map(String::valueOf)
                            .collect(java.util.stream.Collectors.joining(",")));
            juiceIndex++;
        }
        saveStringSet(state, "unlockedIdeaCrafts", unlockedIdeaCrafts);
        saveStringSet(state, "crateItemTypesCollected", crateItemTypesCollected);
        saveStringSet(state, "playerDebuffedStatuses", playerDebuffedStatuses);
        saveStringSet(state, "playerDebuffedSkills", playerDebuffedSkills);
        saveStringSet(state, "defeatedMapEnemyIds", defeatedMapEnemyIds);
        putSessionValue(state, "mapNpcReputation.count", mapNpcReputation.size());
        int reputationIndex = 0;
        for (Map.Entry<String, Integer> entry : mapNpcReputation.entrySet()) {
            putSessionValue(state, "mapNpcReputation." + reputationIndex + ".npc", entry.getKey());
            putSessionValue(state, "mapNpcReputation." + reputationIndex + ".value", entry.getValue());
            reputationIndex++;
        }
        putSessionValue(state, "skillBonus.count", permanentSkillBonuses.size());
        int skillBonusIndex = 0;
        for (Map.Entry<String, Integer> entry : permanentSkillBonuses.entrySet()) {
            putSessionValue(state, "skillBonus." + skillBonusIndex + ".name", entry.getKey());
            putSessionValue(state, "skillBonus." + skillBonusIndex + ".value", entry.getValue());
            skillBonusIndex++;
        }
        putSessionValue(state, "statBonus.count", permanentStatBonuses.size());
        int statBonusIndex = 0;
        for (Map.Entry<String, Integer> entry : permanentStatBonuses.entrySet()) {
            putSessionValue(state, "statBonus." + statBonusIndex + ".name", entry.getKey());
            putSessionValue(state, "statBonus." + statBonusIndex + ".value", entry.getValue());
            statBonusIndex++;
        }
        for (int index = 0; index < assignedAbilities.length; index++) {
            putSessionValue(state, "assignedAbility." + index, assignedAbilities[index]);
        }
        return state;
    }

    private static void putSessionValue(Map<String, String> state, String key, Object value) {
        state.put(key, String.valueOf(value));
    }

    private static void saveStringSet(Map<String, String> state, String key, Set<String> values) {
        putSessionValue(state, key + ".count", values.size());
        int index = 0;
        for (String value : values) {
            putSessionValue(state, key + "." + index, value);
            index++;
        }
    }

    private static String sessionString(Map<String, String> state, String key, String fallback) {
        return state.getOrDefault(key, fallback);
    }

    private static int sessionInt(Map<String, String> state, String key, int fallback) {
        try {
            return Integer.parseInt(state.getOrDefault(key, Integer.toString(fallback)).trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private static boolean sessionBoolean(Map<String, String> state, String key, boolean fallback) {
        String value = state.get(key);
        return value == null ? fallback : Boolean.parseBoolean(value);
    }

    private void restoreStringSet(Map<String, String> state, String key, Set<String> target) {
        target.clear();
        int count = clamp(sessionInt(state, key + ".count", 0), 0, 500);
        for (int index = 0; index < count; index++) {
            String value = state.get(key + "." + index);
            if (value != null && !value.isBlank())
                target.add(value);
        }
    }

    private void restoreCustomMapProgress(Map<String, String> state) {
        visitedCustomRooms.clear();
        activatedCustomButtons.clear();
        int visitedCount = clamp(sessionInt(state, "visitedCustomRoom.count", 0), 0, 200);
        for (int index = 0; index < visitedCount; index++) {
            int roomId = sessionInt(state, "visitedCustomRoom." + index, 0);
            if (roomId > 6 && mapLayout().room(roomId) != null)
                visitedCustomRooms.add(roomId);
        }

        customButtonUses.clear();
        int useCount = clamp(sessionInt(state, "customButtonUse.count", 0), 0, 10000);
        for (int index = 0; index < useCount; index++) {
            int buttonId = sessionInt(state, "customButtonUse." + index + ".id", 0);
            int used = Math.max(0, sessionInt(state, "customButtonUse." + index + ".used", 0));
            MapLayout.RoomButton button = findMapButton(buttonId);
            if (button == null)
                continue;
            customButtonUses.put(buttonId,
                    button.maxUses == 0 ? used : clamp(used, 0, button.maxUses));
            if (used > 0) activatedCustomButtons.add(buttonId);
        }
        int activatedCount = clamp(sessionInt(state, "activatedCustomButton.count", 0), 0, 10000);
        for (int index = 0; index < activatedCount; index++) {
            int buttonId = sessionInt(state, "activatedCustomButton." + index, 0);
            if (findMapButton(buttonId) != null) activatedCustomButtons.add(buttonId);
        }
        customButtonNextAttemptDay.clear();
        int cooldownCount = clamp(sessionInt(state, "customButtonCooldown.count", 0), 0, 10000);
        for (int index = 0; index < cooldownCount; index++) {
            int buttonId = sessionInt(state, "customButtonCooldown." + index + ".id", 0);
            int nextDay = sessionInt(state, "customButtonCooldown." + index + ".day", 0);
            if (buttonId > 0 && nextDay > 0 && findMapButton(buttonId) != null)
                customButtonNextAttemptDay.put(buttonId, nextDay);
        }
        customButtonUseCooldownUntilDay.clear();
        int useCooldownCount = clamp(sessionInt(state, "customButtonUseCooldown.count", 0), 0, 10000);
        for (int index = 0; index < useCooldownCount; index++) {
            int buttonId = sessionInt(state, "customButtonUseCooldown." + index + ".id", 0);
            int nextDay = sessionInt(state, "customButtonUseCooldown." + index + ".day", 0);
            if (buttonId > 0 && nextDay > 0 && findMapButton(buttonId) != null)
                customButtonUseCooldownUntilDay.put(buttonId, nextDay);
        }
    }

    private <T extends Enum<T>> T sessionEnum(Map<String, String> state, String key,
            Class<T> type, T fallback) {
        try {
            return Enum.valueOf(type, state.getOrDefault(key, fallback.name()));
        } catch (IllegalArgumentException exception) {
            return fallback;
        }
    }

    private boolean restoreSession(Map<String, String> state) {
        if (state == null || state.isEmpty()) {
            return false;
        }
        // Saves antigos podem não ter currentHp, mas ainda possuem outros
        // marcadores de progresso. Não os trate como uma campanha nova.
        boolean hasRecognizableProgress = state.containsKey("currentHp")
                || state.containsKey("currentRoom")
                || state.containsKey("currentDay")
                || state.containsKey("inventory.count")
                || state.containsKey("eventHistory")
                || state.containsKey("storyTitle")
                || state.containsKey("room5Visited")
                || state.containsKey("unlockedIdeaCrafts.count");
        if (!hasRecognizableProgress) {
            return false;
        }

        String[] booleanFields = {
                "ductPromptPending", "ductPromptShown", "doorUnlocked", "secondRoomVisited",
                "secondRoomDocumentsViewed", "secondRoomDoorsChecked", "leftDoorInvestigated",
                "leftDoorCodeFound", "leftDoorUnlocked", "fourthRoomVisited", "fourthRoomBoxesInspected",
                "fourthRoomContainerCollected",
                "rightDoorInvestigated", "rightDoorOpened", "knightEnergyWarning",
                "knightEncounterStarted", "knightWaitingAtRoom2", "knightDefeated", "knightVictoryBonusGranted",
                "knightBypassedAwaitingEntry", "thirdRoomCratesSearched", "thirdRoomVisited", "knightSkillUpgradeUsed",
                "knightSkillUpgradePending",
                "scientistKnifeCollected",
                "baseUnlocked", "gooWallPresent", "gooWallRemoved", "floorGooPresent",
                "ventilationSealed", "firstRoomContainerCollected", "improvisedArmorActive",
                "cardboardShieldActive", "shieldDefendingThisTurn", "exhaustionCheckPending",
                "equipmentBreakNeedsAcknowledgement", "ductsChecked", "documentsChecked",
                "capsuleChecked", "cameraChecked", "thirdDuctChecked", "secondDuctChecked",
                "touchedGoo", "inCombat", "enemyTurnPending", "gameOver", "gooEnemyDefeated",
                "firstWeekWakeMessageShown", "firstMonthWakeMessageShown",
                "secondRoomRandomGooPending", "secondRoomRandomKnightPending",
                "room5Visited", "room5WarehouseVisited", "room5SmallCratesSearched",
                "room5ComputerCollected", "room5ComputerBroken", "room5BackupComputerFound",
                "room5BackupComputerAttempted",
                "baseComputerConnected", "computerFilesViewed", "computerTrainingWatched", "computerTraining2Found",
                "computerTraining2Watched", "room5ActionTaken", "room5LatexInfectionCause", "gymWeightUpgradePending",
                "robotTurnPending", "robotItemModuleUnlocked", "robotBroken",
                "medicineBookHalfProgress", "gymStrengthBonusGranted", "intelligenceBookBonusGranted",
                "combatAttackActionThisTurn",
                "gooAttached", "gooAttachedToFoot", "gooAttachedThisTurn", "gooBonusNextGrab",
                "defendingThisTurn", "persistentRerollAvailable",
                "combatTargetIsHuman", "knightGrabbed", "knightPrecisionAgilityPenalty",
                "playerDebuffAppliedThisEnemyTurn", "customEnemyGrabActive"
        };
        for (String field : booleanFields) {
            try {
                java.lang.reflect.Field reflected = RpgScreen.class.getDeclaredField(field);
                reflected.setAccessible(true);
                boolean defaultValue = reflected.getBoolean(this);
                reflected.setBoolean(this, sessionBoolean(state, field, defaultValue));
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Não foi possível restaurar o campo " + field, exception);
            }
        }

        String[] integerFields = {
                "secondRoomDocumentPage", "secondRoomCrateSearches", "currentDay", "lastIdeaDay",
                "ideaDifficulty", "secondRoomContainersCollected", "secondRoomBoxDisassemblies",
                "maximumBoxDisassemblies", "ventilationDismantlingCharges", "armorPhysicalDamageTaken",
                "armorInfectionAbsorbed", "shieldPhysicalDamageAbsorbed", "shieldInfectionAbsorbed",
                "improvedShieldPhysicalDamageTaken", "improvedShieldInfectionAbsorbed",
                "exhaustionDifficulty", "gooAttempt", "gooEnemyHp",
                "gooDamageSinceAttachment", "lastDieSides", "lastDieResult", "breathsUsed",
                "efficientStrikeCounter", "gooConfusedTurns", "enemyDistractedTurns",
                "configuredEnemyActionBonus", "configuredEnemyForcedAbilityIndex",
                "customEnemyTurnCounter", "customEnemyGrabAbilityIndex", "customEnemyGrabDamageTaken", "activePlayerDebuffAmount",
                "playerDebuffTurnsRemaining", "medicineBookReadProgress",
                "medicineBookBonus", "medicineBooksAcquired", "medicineBooksAvailableForIntelligence",
                "medicineBooksReadAndKept", "intelligenceBooksRead", "combatAttackCostIncrease",
                "lastOrangeTreeCollectionDay", "knightGrabDamage", "knightLastGrabInfection", "knightChargeBonus",
                "knightStunTurns",
                "fourthRoomBoxAttempts", "fourthRoomLootCollected", "fourthRoomForceDifficulty",
                "thirdRoomBoxDisassemblies", "thirdRoomCrateSearches", "room5SmallCrateSearches",
                "permanentMaxHpBonus", "permanentMaxEnergyBonus",
                "temporaryMaxEnergyBonus", "temporaryMaxEnergyBonusExpiresDay",
                "room5WarehouseCrateSearches", "room5WarehouseBoxDisassemblies", "gymWeightUses",
                "gymEnergyGainPoints", "gymTrainingUsesProgress",
                "gymTrainingUsesToday", "gymTrainingTrackedDay", "gymRecoveryBlockedDay",
                "autocontrolTrainingProgress",
                "robotAttackModuleLevel", "robotDisinfectionModuleLevel", "robotLatexStorageLevel",
                "robotRefrigerationModuleLevel", "robotStoredLatex", "robotTurnCount",
                "robotOverheat", "robotTotalUpgrades", "lastKnightRandomEncounterDay"
        };
        for (String field : integerFields) {
            try {
                java.lang.reflect.Field reflected = RpgScreen.class.getDeclaredField(field);
                reflected.setAccessible(true);
                int defaultValue = reflected.getInt(this);
                reflected.setInt(this, sessionInt(state, field, defaultValue));
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Não foi possível restaurar o campo " + field, exception);
            }
        }

        customEnemyAbilityLastUsedTurn.clear();
        customEnemyAbilityUses.clear();
        int abilityStateCount = clamp(sessionInt(state, "customEnemyAbilityState.count", 0), 0, 500);
        for (int entry = 0; entry < abilityStateCount; entry++) {
            String prefix = "customEnemyAbilityState." + entry + ".";
            int abilityIndex = sessionInt(state, prefix + "abilityIndex", entry);
            int uses = Math.max(0, sessionInt(state, prefix + "uses", 0));
            int lastUsed = sessionInt(state, prefix + "lastUsedTurn", -1);
            if (abilityIndex >= 0 && uses > 0) {
                customEnemyAbilityUses.put(abilityIndex, uses);
                if (lastUsed >= 0) customEnemyAbilityLastUsedTurn.put(abilityIndex, lastUsed);
            }
        }
        // Saves criados antes do contador detalhado de habilidades continuam válidos.
        // A chave antiga usa o próprio índice da habilidade como sufixo.
        int restoredRoom = sessionInt(state, "currentRoom", currentRoom);
        currentRoom = restoredRoom >= 1 && restoredRoom <= 6 ? restoredRoom
                : mapLayout().room(restoredRoom) != null ? restoredRoom : 1;
        if (!state.containsKey("thirdRoomCrateSearches") && thirdRoomCratesSearched) {
            thirdRoomCrateSearches = 1;
        }
        if (!state.containsKey("room5SmallCrateSearches") && room5SmallCratesSearched) {
            room5SmallCrateSearches = 1;
        }
        restoreCustomMapProgress(state);
        currentDay = Math.max(1, currentDay);
        ideaDifficulty = Math.max(10, ideaDifficulty);
        maximumBoxDisassemblies = clamp(maximumBoxDisassemblies, 2, 3);
        fourthRoomLootCollected = clamp(fourthRoomLootCollected, 0, 999);
        fourthRoomForceDifficulty = clamp(fourthRoomForceDifficulty, 1, 40);
        thirdRoomCrateSearches = clamp(thirdRoomCrateSearches, 0, 999);
        room5SmallCrateSearches = clamp(room5SmallCrateSearches, 0, 999);
        thirdRoomBoxDisassemblies = clamp(thirdRoomBoxDisassemblies, 0, 2);
        room5WarehouseCrateSearches = clamp(room5WarehouseCrateSearches, 0, 999);
        room5WarehouseBoxDisassemblies = clamp(room5WarehouseBoxDisassemblies, 0, 5);
        gymWeightUses = clamp(gymWeightUses, 0, 4);
        // Não existe limite de progressão para o peso. Mantém apenas a proteção
        // contra valores negativos ao restaurar saves antigos ou editados.
        gymEnergyGainPoints = Math.max(0, gymEnergyGainPoints);
        gymTrainingUsesProgress = clamp(gymTrainingUsesProgress, 0,
                gymWeightUsesRequired(gymEnergyGainPoints) - 1);
        gymTrainingUsesToday = clamp(gymTrainingUsesToday, 0, 1000);
        if (!state.containsKey("gymTrainingTrackedDay")) {
            gymTrainingTrackedDay = currentDay;
            gymTrainingUsesToday = 0;
        } else {
            gymTrainingTrackedDay = Math.max(1, gymTrainingTrackedDay);
            if (gymTrainingTrackedDay != currentDay) {
                gymTrainingTrackedDay = currentDay;
                gymTrainingUsesToday = 0;
            }
        }
        gymRecoveryBlockedDay = Math.max(0, gymRecoveryBlockedDay);
        // O peso deixou de quebrar e não concede mais escolha de bônus de atributo.
        gymWeightUses = 0;
        robotAttackModuleLevel = clamp(robotAttackModuleLevel, 0, 4);
        robotDisinfectionModuleLevel = clamp(robotDisinfectionModuleLevel, 0, 3);
        robotLatexStorageLevel = clamp(robotLatexStorageLevel, 0, 3);
        robotRefrigerationModuleLevel = clamp(robotRefrigerationModuleLevel, 0, 2);
        robotStoredLatex = clamp(robotStoredLatex, 0, getRobotLatexCapacity());
        robotTurnCount = Math.max(0, robotTurnCount);
        robotOverheat = clamp(robotOverheat, 0, 100);
        if (!state.containsKey("robotTotalUpgrades")) {
            robotTotalUpgrades = robotAttackModuleLevel + robotDisinfectionModuleLevel
                    + robotLatexStorageLevel + robotRefrigerationModuleLevel
                    + (robotItemModuleUnlocked ? 1 : 0);
        }
        robotTotalUpgrades = Math.max(0, robotTotalUpgrades);
        robotBroken = robotBroken || robotOverheat >= 100;
        configuredEnemyActionBonus = clamp(configuredEnemyActionBonus, 0, 999);
        activePlayerDebuffAmount = clamp(activePlayerDebuffAmount, 0, 999);
        playerDebuffTurnsRemaining = clamp(playerDebuffTurnsRemaining, 0, 999);
        // A regra atual limita o bônus dos livros a um único ponto. Saves antigos
        // que receberam +2 na regra anterior são migrados para o novo máximo.
        medicineBookBonus = normalizeMedicineBookBonus(medicineBookBonus);
        if (medicineBookBonus >= 1) {
            medicineBookHalfProgress = false;
            medicineBookReadProgress = 0;
        } else {
            medicineBookReadProgress = medicineBookHalfProgress
                    ? clamp(medicineBookReadProgress, 0, 4)
                    : clamp(medicineBookReadProgress, 0, 2);
        }
        combatAttackCostIncrease = Math.max(0, combatAttackCostIncrease);
        temporaryMaxEnergyBonus = Math.max(0, temporaryMaxEnergyBonus);
        temporaryMaxEnergyBonusExpiresDay = Math.max(0, temporaryMaxEnergyBonusExpiresDay);
        currentHp = clamp(sessionInt(state, "currentHp", character.maxHp), 0, getMaxHp());
        // Energia e infecção são limitadas após restaurar os bônus de perícia/atributo.
        equippedWeapon = sessionString(state, "equippedWeapon", "Soco");
        equippedArmor = sessionString(state, "equippedArmor",
                hasItem("Peitoral de papelão") ? "Peitoral de papelão"
                        : hasItem("Armadura improvisada") ? "Armadura improvisada" : "");
        equippedShield = sessionString(state, "equippedShield",
                hasItem("Escudo aprimorado") ? "Escudo aprimorado"
                        : hasItem("Escudo de papelão") ? "Escudo de papelão" : "");

        gooStage = sessionEnum(state, "gooStage", GooStage.class, GooStage.UNSEEN);
        combatMenu = sessionEnum(state, "combatMenu", CombatMenu.class, CombatMenu.MAIN);
        combatOrigin = sessionEnum(state, "combatOrigin", CombatOrigin.class, CombatOrigin.INITIAL_DUCT);
        activeEnemyProfileId = sessionString(state, "activeEnemyProfileId", "");
        pendingEnemyDeathEnding = sessionString(state, "pendingEnemyDeathEnding", "");
        customEnemyGrabDamageTaken = Math.max(0, customEnemyGrabDamageTaken);
        if (customEnemyGrabActive) {
            MapEnemyAbilityRules.AbilityConfig restoredGrab = getCustomAbilityConfig(
                    activeEnemyProfileId, customEnemyGrabAbilityIndex);
            if (combatOrigin != CombatOrigin.CUSTOM_PROFILE || !restoredGrab.grabEnabled
                    || customEnemyGrabAbilityIndex < 0) {
                customEnemyGrabActive = false;
                customEnemyGrabAbilityIndex = -1;
                customEnemyGrabDamageTaken = 0;
            }
        } else {
            customEnemyGrabAbilityIndex = -1;
            customEnemyGrabDamageTaken = 0;
        }
        lastRollSummary = sessionString(state, "lastRollSummary", "Nenhuma rolagem realizada.");
        lastDamageSummary = sessionString(state, "lastDamageSummary", "Nenhum dano registrado.");
        lastEnemyNarrative = sessionString(state, "lastEnemyNarrative", "");
        currentStoryTitle = sessionString(state, "storyTitle", "");
        currentStoryBody = sessionString(state, "storyBody", "");
        boolean staleOpeningStory = "DESPERTAR // SALA DE CONTENÇÃO".equalsIgnoreCase(currentStoryTitle.trim());
        if (currentStoryTitle.isBlank() || currentStoryBody.isBlank() || staleOpeningStory) {
            currentStoryTitle = "DESCANSO // CAMPANHA RESTAURADA";
            currentStoryBody = "Você acorda após o último descanso e reconhece o local onde havia adormecido. "
                    + "Por alguns instantes, tenta organizar as lembranças do que aconteceu antes de dormir.\n\n"
                    + "Sua campanha foi restaurada com o progresso, inventário e descobertas preservados.";
        }

        boolean legacyGymWeightWasBroken = gymWeightUpgradePending;
        gymWeightUpgradePending = false;
        inventory.clear();
        int itemCount = clamp(sessionInt(state, "inventory.count", 0), 0, 500);
        for (int index = 0; index < itemCount; index++) {
            String itemName = state.get("inventory." + index + ".name");
            int amount = sessionInt(state, "inventory." + index + ".amount", 0);
            if (itemName != null && !itemName.isBlank() && amount > 0) {
                inventory.put(itemName, amount);
            }
        }
        // Saves antigos podiam consumir/quebrar o peso após cinco sessões. A nova
        // regra mantém o equipamento, então devolvemos uma unidade nos saves que
        // estavam aguardando a antiga escolha de atributo após a quebra.
        if (legacyGymWeightWasBroken && inventory.getOrDefault("Peso de academia", 0) <= 0)
            inventory.put("Peso de academia", 1);
        // Migração de campanhas antigas: cada bônus já concluído representa uma
        // cópia lida e consumida; somamos também as cópias ainda no inventário.
        int booksStillInInventory = inventory.getOrDefault("Livro de medicina", 0);
        if (!state.containsKey("medicineBooksAcquired")) {
            medicineBooksAcquired = Math.max(medicineBookBonus, booksStillInInventory);
        } else {
            medicineBooksAcquired = Math.max(medicineBooksAcquired, booksStillInInventory);
        }
        medicineBooksAcquired = clamp(medicineBooksAcquired, 0, 999);
        if (!state.containsKey("intelligenceBooksRead")) {
            intelligenceBooksRead = medicineBookBonus >= 1 ? 2 : medicineBookHalfProgress ? 1 : 0;
        }
        intelligenceBooksRead = clamp(intelligenceBooksRead, 0, 5);
        if (!state.containsKey("medicineBooksAvailableForIntelligence")) {
            medicineBooksAvailableForIntelligence = medicineBookBonus >= 1
                    ? Math.max(0, Math.min(booksStillInInventory, medicineBooksAcquired - 2)) : 0;
        }
        medicineBooksReadAndKept = clamp(medicineBooksReadAndKept, 0, booksStillInInventory);
        if (!state.containsKey("medicineBooksReadAndKept")) {
            medicineBooksReadAndKept = medicineBookBonus >= 1
                    ? Math.min(2, booksStillInInventory) : 0;
        }
        medicineBooksAvailableForIntelligence = clamp(
                medicineBooksAvailableForIntelligence, 0,
                Math.max(0, booksStillInInventory - medicineBooksReadAndKept));
        if (!state.containsKey("medicineBooksAvailableForIntelligence") && medicineBookBonus >= 1) {
            medicineBooksAvailableForIntelligence = Math.max(0,
                    booksStillInInventory - medicineBooksReadAndKept);
        }
        orangeJuiceRecoveryValues.clear();
        int juiceCount = clamp(sessionInt(state, "orangeJuiceRecovery.count", 0), 0, 20);
        for (int index = 0; index < juiceCount; index++) {
            String itemName = state.get("orangeJuiceRecovery." + index + ".name");
            String values = state.getOrDefault("orangeJuiceRecovery." + index + ".values", "");
            if (itemName == null || !isOrangeJuiceItem(itemName))
                continue;
            List<Integer> parsedValues = new ArrayList<>();
            for (String value : values.split(",")) {
                try {
                    parsedValues.add(clamp(Integer.parseInt(value.trim()), 14, 20));
                } catch (NumberFormatException ignored) {
                }
            }
            if (!parsedValues.isEmpty())
                orangeJuiceRecoveryValues.put(itemName, parsedValues);
        }
        migrateLegacyOrangeJuiceInventory();
        restoreStringSet(state, "unlockedIdeaCrafts", unlockedIdeaCrafts);
        // Saves antigos que já registravam o treinamento 1 concluem o desbloqueio que faltava.
        if (computerTrainingWatched) {
            // Corrige saves em que o vídeo foi marcado como concluído, mas a
            // receita não chegou a ser registrada. A migração é idempotente.
            unlockedIdeaCrafts.add("Peitoral de papelão");
        }
        restoreStringSet(state, "crateItemTypesCollected", crateItemTypesCollected);
        restoreStringSet(state, "playerDebuffedStatuses", playerDebuffedStatuses);
        restoreStringSet(state, "playerDebuffedSkills", playerDebuffedSkills);
        restoreStringSet(state, "defeatedMapEnemyIds", defeatedMapEnemyIds);
        mapNpcReputation.clear();
        int reputationCount = clamp(sessionInt(state, "mapNpcReputation.count", 0), 0, 1000);
        for (int index = 0; index < reputationCount; index++) {
            String npcId = state.get("mapNpcReputation." + index + ".npc");
            int value = sessionInt(state, "mapNpcReputation." + index + ".value", 0);
            if (npcId != null && !npcId.isBlank()) mapNpcReputation.put(npcId, value);
        }
        restoreStringSet(state, "activeMapEnemyDayBuffs", activeMapEnemyDayBuffKeys);
        lastMapEnemyDayBuffRollDays.clear();
        int dailyBuffRollCount = clamp(sessionInt(state, "mapEnemyDayBuffRoll.count", 0), 0, 10000);
        for (int index = 0; index < dailyBuffRollCount; index++) {
            String key = state.get("mapEnemyDayBuffRoll." + index + ".key");
            int day = sessionInt(state, "mapEnemyDayBuffRoll." + index + ".day", 0);
            if (key != null && !key.isBlank() && day > 0)
                lastMapEnemyDayBuffRollDays.put(key, day);
        }
        playerDebuffedStatuses.removeIf(status -> !MapLayout.PLAYER_STATS.contains(status));
        playerDebuffedSkills.removeIf(skill -> !MapLayout.SKILLS.contains(skill));
        if (activePlayerDebuffAmount == 0 || playerDebuffTurnsRemaining == 0
                || playerDebuffedStatuses.isEmpty() && playerDebuffedSkills.isEmpty()) {
            clearPlayerDebuff();
        }

        // Migração de saves anteriores à persistência do código 0189.
        // A busca da sala 03 sempre revelava o código; portanto, se o save já
        // registra a busca, a sala 04 ou a porta esquerda aberta, restaura-se
        // o código sem obrigar o jogador a refazer a exploração.
        String savedHistoryForMigration = state.getOrDefault("eventHistory", "");
        boolean historyConfirmsThirdRoomSearch = savedHistoryForMigration.contains("Caixas da sala 03 vasculhadas")
                || savedHistoryForMigration.contains("caixas atrás da árvore")
                || savedHistoryForMigration.contains("Código 0189 encontrado");
        if (thirdRoomCratesSearched || fourthRoomVisited || leftDoorUnlocked
                || currentRoom == 4 || historyConfirmsThirdRoomSearch) {
            thirdRoomCratesSearched = true;
            leftDoorCodeFound = true;
        }
        if (room5WarehouseVisited || room5SmallCratesSearched || room5ComputerCollected || room5ComputerBroken
                || room5WarehouseCrateSearches > 0 || room5WarehouseBoxDisassemblies > 0
                || savedHistoryForMigration.contains("MOVIMENTO PERIGOSO //")) {
            room5ActionTaken = true;
        }

        permanentSkillBonuses.clear();
        int skillBonusCount = clamp(sessionInt(state, "skillBonus.count", 0), 0, 50);
        for (int index = 0; index < skillBonusCount; index++) {
            String skillName = state.get("skillBonus." + index + ".name");
            int bonus = sessionInt(state, "skillBonus." + index + ".value", 0);
            if (skillName != null && !skillName.isBlank() && bonus != 0) {
                permanentSkillBonuses.put(skillName, bonus);
            }
        }
        permanentStatBonuses.clear();
        int statBonusCount = clamp(sessionInt(state, "statBonus.count", 0), 0, 50);
        for (int index = 0; index < statBonusCount; index++) {
            String statName = state.get("statBonus." + index + ".name");
            int bonus = sessionInt(state, "statBonus." + index + ".value", 0);
            if (statName != null && !statName.isBlank() && bonus != 0) {
                permanentStatBonuses.put(statName, bonus);
            }
        }
        if (!state.containsKey("gymStrengthBonusGranted")
                && permanentStatBonuses.getOrDefault("Força", 0) > 0) {
            gymStrengthBonusGranted = true;
        }
        if (intelligenceBooksRead >= 5 && !intelligenceBookBonusGranted) {
            permanentStatBonuses.merge("Inteligência", 1, Integer::sum);
            intelligenceBookBonusGranted = true;
        }
        // Restaura os valores atuais somente depois dos bônus de Autocontrole e
        // Resistência, preservando energia acima do valor-base em saves antigos.
        currentEnergy = clamp(sessionInt(state, "currentEnergy", character.maxEnergy), 0, getMaxEnergy());
        currentInfection = clamp(sessionInt(state, "currentInfection", 0), 0, getMaxInfection());
        for (int index = 0; index < assignedAbilities.length; index++) {
            assignedAbilities[index] = sessionString(state, "assignedAbility." + index, assignedAbilities[index]);
        }

        if (!"Soco".equals(equippedWeapon) && !hasItem(equippedWeapon)) {
            equippedWeapon = "Soco";
        }
        if (!("Armadura improvisada".equals(equippedArmor)
                || "Peitoral de papelão".equals(equippedArmor))
                || !hasItem(equippedArmor) || !improvisedArmorActive) {
            equippedArmor = "";
        }
        if (!("Escudo de papelão".equals(equippedShield) && cardboardShieldActive && hasItem("Escudo de papelão"))
                && !("Escudo aprimorado".equals(equippedShield) && hasItem("Escudo aprimorado"))) {
            equippedShield = "";
        }
        improvedShieldPhysicalDamageTaken = clamp(improvedShieldPhysicalDamageTaken, 0,
                IRON_SHIELD_PHYSICAL_CAPACITY);
        improvedShieldInfectionAbsorbed = clamp(improvedShieldInfectionAbsorbed, 0,
                IRON_SHIELD_INFECTION_CAPACITY);
        if (gameOver) {
            inCombat = false;
        resetCombatAttackCostEscalation();
            enemyTurnPending = false;
            robotTurnPending = false;
            exhaustionCheckPending = false;
        }
        // A trava temporária de um segundo não deve ficar presa ao reabrir o programa.
        combatInputLocked = false;
        if (!inCombat) {
            enemyTurnPending = false;
            robotTurnPending = false;
            exhaustionCheckPending = false;
        }

        String savedHistory = state.get("eventHistory");
        if (eventLog != null && savedHistory != null && !savedHistory.isEmpty()) {
            eventLog.setText(savedHistory);
            eventLog.setCaretPosition(eventLog.getDocument().getLength());
            eventsSinceLastTrim = 0;
        }
        // Saves antigos que já tinham vencido o Knight recebem a recompensa uma vez.
        if (knightDefeated && !state.containsKey("knightVictoryBonusGranted")) {
            grantKnightVictoryBonus();
            addEvent("MIGRAÇÃO // Recompensa permanente do Knight aplicada a uma campanha anterior.");
        }
        return true;
    }

    private void saveSessionAfterSleep() {
        try {
            boolean saved = CharacterSave.saveSession(createSessionSnapshot());
            if (!saved) {
                addEvent("SISTEMA // FALHA AO SALVAR A SESSÃO. "
                        + CharacterSave.getLastSaveError()
                        + " Caminho esperado: " + CharacterSave.getSessionPath());
                return;
            }

            addEvent("SISTEMA // Sessão salva automaticamente após dormir. "
                    + "Progresso, inventário e desbloqueios registrados em: "
                    + CharacterSave.getSessionPath());

            // A segunda gravação registra também a mensagem de confirmação no histórico.
            if (!CharacterSave.saveSession(createSessionSnapshot())) {
                addEvent("SISTEMA // O progresso foi salvo, mas não foi possível atualizar o histórico: "
                        + CharacterSave.getLastSaveError());
            }
        } catch (RuntimeException exception) {
            exception.printStackTrace();
            addEvent("SISTEMA // ERRO AO PREPARAR O SAVE: " + exception.getClass().getSimpleName()
                    + ": " + exception.getMessage());
        }
    }

    private String getInitialNarrative() {
        if (isEngineer()) {
            return "Você acorda nauseado, sendo que a ultima coisa que se lembra era de estar "
                    + "concertando um computador, e do nada ser desmaiado com um mata leão.\n\n"
                    + "Agora você está dentro de uma sala totalmente de metal, com chão de azulejos. "
                    + "**Uma cápsula quebrada** parece indicar que você acabou de sair dela. Ao lado "
                    + "inferior da cápsula há um **duto de ventilação**.\n\n"
                    + "À sua frente há uma **mesa com folhas espalhadas e pesquisas**, junto com uma "
                    + "xícara de café vazia. Longe da mesa há uma parede com várias coisas: uma "
                    + "**gosma grudada**, que parece gelatina, uma **máquina que parece tirar fotos** "
                    + "e, por fim, próximo ao chão, um cone de trânsito. Ao seu lado tem uma espécie "
                    + "de **robô**, ele é um quadrado com os lados suavizados e uma hélice, parece "
                    + "ter uma espécie de câmera também.";
        }
        if ("Sujeito de Teste".equalsIgnoreCase(character.className)) {
            return "Você acorda nauseado, dentro de uma sala estranha. A última coisa "
                    + "de que se lembra era de estar andando na rua para fazer compras e, "
                    + "do nada, ser desmaiado e sequestrado.\n\n"
                    + "Agora você está dentro de uma sala totalmente de metal, com chão "
                    + "de azulejos. **Uma cápsula quebrada** parece indicar que você acabou "
                    + "de sair dela. Ao lado inferior da cápsula há um **duto de ventilação**.\n\n"
                    + "À sua frente há uma **mesa com folhas espalhadas e pesquisas**, junto "
                    + "com uma xícara de café vazia. Longe da mesa, há uma parede com várias "
                    + "coisas: uma **gosma grudada**, que parece gelatina, uma **máquina que "
                    + "parece tirar fotos** e, por fim, próximo ao chão, um cone de trânsito.";
        }
        if ("Cientista".equalsIgnoreCase(character.className)) {
            return "Você acorda nauseado, dentro de uma sala familiar. A última coisa "
                    + "de que se lembra era de ter entrado em uma sala enquanto fugia do "
                    + "outbreak que aconteceu e, depois, ela se encher de gás e você desmaiar.\n\n"
                    + "Suas memórias anteriores ainda estão meio cinzentas, mas de uma coisa "
                    + "você sabe: por sorte, você não está infectado. Na sala você vê uma "
                    + "**mesa cheia de documentos**; atrás dela, uma **cápsula de contenção**; "
                    + "ao seu lado inferior, um **duto de ventilação**.\n\n"
                    + "Na parede da cápsula há uma **gosma branca**... você sabe que é látex, "
                    + "então prefere evitar. Por fim, há uma **máquina de fotos**.";
        }
        if ("Guarda".equalsIgnoreCase(character.className)) {
            return "Você acorda nauseado, dentro de uma sala estranha. A última coisa "
                    + "de que se lembra era de ter visto seu chefe chegando até você, "
                    + "injetando algo estranho e, logo depois, seu corpo capotar. As últimas "
                    + "palavras que você ouviu foram: **\"Isso é pro seu próprio bem\"**.\n\n"
                    + "Você ainda está bem confuso sobre o que aconteceu. Seu antigo bastão "
                    + "de plástico foi trocado por um elétrico, que está jogado ao lado do "
                    + "seu corpo.\n\n"
                    + "De qualquer forma, a sala atual tem **uma mesa à sua frente, com vários "
                    + "documentos**. Atrás dela há uma **cápsula quebrada**, provavelmente onde "
                    + "você estava contido. Ao lado inferior da cápsula há um **duto de "
                    + "ventilação**; no outro lado da cápsula, há uma gosma gelatinosa na "
                    + "parede e, por fim, uma **máquina de tirar fotos**.";
        }
        return "Você acorda em uma sala desconhecida. O ambiente está silencioso, "
                + "e você não reconhece o lugar onde está.";
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);

        JLabel title = new JLabel("SYSTEM TERMINAL // RPG SESSION");
        title.setFont(rpgFont(23, Font.BOLD));
        title.setForeground(TERMINAL_GREEN);
        header.add(title, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        JLabel session = new JLabel("SESSÃO ATIVA");
        session.setFont(rpgFont(13, Font.BOLD));
        session.setForeground(DIM_GREEN);
        actions.add(session);

        JButton exit = createButton("> ENCERRAR", 14);
        exit.addActionListener((ActionEvent event) -> {
            if (closeAction != null) {
                closeAction.run();
            }
        });
        actions.add(exit);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JPanel createMainColumns() {
        JPanel columns = new JPanel(new GridLayout(1, 3, 14, 0));
        columns.setOpaque(false);
        columns.add(createHudPanel());
        columns.add(createGameplayPanel());
        columns.add(createCharacterPanel());
        return columns;
    }

    private JPanel createHudPanel() {
        TerminalPanel panel = new TerminalPanel("STATUS // JOGADOR");
        panel.setBorder(BorderFactory.createEmptyBorder(60, 12, 12, 12));
        panel.setLayout(new BorderLayout());

        JPanel content = new VerticalScrollablePanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(true);
        content.setBackground(TERMINAL_BLACK);

        hpBar = createStatusBar(HP_COLOR);
        energyBar = createStatusBar(ENERGY_COLOR);
        infectionBar = createStatusBar(INFECTION_COLOR);
        hpValue = createStatusValueLabel();
        energyValue = createStatusValueLabel();
        infectionValue = createStatusValueLabel();

        content.add(createStatusBlock("PONTOS DE VIDA", hpBar, hpValue));
        content.add(Box.createVerticalStrut(15));
        content.add(createStatusBlock("ENERGIA", energyBar, energyValue));
        String exhaustionDescription = "Durante uma luta, se a energia ficar abaixo de 20%, "
                + "após o turno do inimigo será necessário passar em 1d20 + Resistência. "
                + "O resultado precisa ser maior que 6; a dificuldade aumenta em 1 a cada novo teste. "
                + "Falhar causa desmaio por exaustão.";
        energyBar.setToolTipText(exhaustionDescription);
        energyValue.setToolTipText(exhaustionDescription);
        content.add(Box.createVerticalStrut(15));
        content.add(createStatusBlock("INFECÇÃO", infectionBar, infectionValue));
        content.add(Box.createVerticalStrut(18));

        situationText = createDynamicTextArea(7);
        content.add(createDynamicInfoCard("> SITUAÇÃO DO JOGADOR", situationText));
        content.add(Box.createVerticalStrut(10));

        mapPanel = new MapPanel();
        JPanel mapCard = new JPanel(new BorderLayout(0, 5));
        mapCard.setOpaque(true);
        mapCard.setBackground(TERMINAL_BLACK);
        mapCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DIM_GREEN, 1),
                BorderFactory.createEmptyBorder(7, 8, 7, 8)));
        JPanel mapHeader = new JPanel(new BorderLayout(6, 0));
        mapHeader.setOpaque(false);
        mapHeader.add(sectionHeading("> MAPA // GRADE DE 1 x 1 METRO"), BorderLayout.CENTER);
        JPanel mapControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 0));
        mapControls.setOpaque(false);
        JButton zoomOut = createButton("−", 10);
        JButton zoomIn = createButton("+", 10);
        JButton zoomReset = createButton("1:1", 8);
        for (JButton control : List.of(zoomOut, zoomIn, zoomReset)) {
            control.setMargin(new Insets(1, 5, 1, 5));
            control.setPreferredSize(new Dimension(29, 22));
        }
        zoomOut.setToolTipText("Diminuir o zoom do mapa");
        zoomIn.setToolTipText("Aumentar o zoom do mapa");
        zoomReset.setToolTipText("Restaurar o zoom 1:1");
        zoomOut.addActionListener(event -> mapPanel.zoomOut());
        zoomIn.addActionListener(event -> mapPanel.zoomIn());
        zoomReset.addActionListener(event -> mapPanel.resetZoom());
        mapControls.add(zoomOut);
        mapControls.add(zoomIn);
        mapControls.add(zoomReset);
        mapHeader.add(mapControls, BorderLayout.EAST);
        mapCard.add(mapHeader, BorderLayout.NORTH);
        mapCard.add(mapPanel, BorderLayout.CENTER);
        mapCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 222));
        mapCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(mapCard);
        content.add(Box.createVerticalStrut(10));

        inventoryText = createDynamicTextArea(3);
        content.add(createInventoryCard(inventoryText));
        content.add(Box.createVerticalStrut(10));

        JScrollPane hudScroll = new JScrollPane(content,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        hudScroll.setBorder(BorderFactory.createEmptyBorder());
        hudScroll.setOpaque(false);
        hudScroll.getViewport().setOpaque(false);
        hudScroll.getViewport().setBackground(TERMINAL_BLACK);
        hudScroll.getVerticalScrollBar().setUnitIncrement(22);
        styleTerminalScrollBar(hudScroll);
        panel.add(hudScroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createInventoryCard(JTextArea body) {
        JPanel card = new JPanel(new BorderLayout(0, 5));
        card.setOpaque(true);
        card.setBackground(TERMINAL_BLACK);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DIM_GREEN, 1),
                BorderFactory.createEmptyBorder(8, 9, 8, 9)));

        JPanel titleRow = new JPanel(new BorderLayout(8, 0));
        titleRow.setOpaque(false);
        titleRow.add(sectionHeading("> INVENTÁRIO"), BorderLayout.CENTER);
        JButton open = createButton("ABRIR", 10);
        open.setMargin(new Insets(3, 8, 3, 8));
        open.setToolTipText("Abrir o inventário completo.");
        open.addActionListener(event -> openInventoryHud(false));
        titleRow.add(open, BorderLayout.EAST);
        card.add(titleRow, BorderLayout.NORTH);

        JScrollPane itemsScroll = new JScrollPane(body,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        itemsScroll.setBorder(BorderFactory.createEmptyBorder());
        itemsScroll.setOpaque(false);
        itemsScroll.getViewport().setOpaque(false);
        itemsScroll.setPreferredSize(new Dimension(100, 56));
        styleTerminalScrollBar(itemsScroll);
        card.add(itemsScroll, BorderLayout.CENTER);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 125));
        return card;
    }

    /** Centro: cena, ações acima do histórico e registro cronológico. */
    private JPanel createGameplayPanel() {
        gameplayTerminalPanel = new TerminalPanel("CENA // SALA 01 // CONTENÇÃO");
        TerminalPanel panel = gameplayTerminalPanel;
        panel.setBorder(BorderFactory.createEmptyBorder(60, 16, 12, 16));
        panel.setLayout(new BorderLayout(0, 7));

        JPanel scenePanel = new JPanel(new BorderLayout(0, 6));
        scenePanel.setOpaque(false);
        scenePanel.setMinimumSize(new Dimension(0, 145));
        scenePanel.add(sectionHeading("> SITUAÇÃO ATUAL"), BorderLayout.NORTH);

        storyText = createStyledTextPane(14);
        JScrollPane storyScroll = new JScrollPane(storyText,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        storyScroll.setBorder(BorderFactory.createLineBorder(DIM_GREEN, 1));
        storyScroll.getViewport().setBackground(TERMINAL_BLACK);
        storyScroll.setMinimumSize(new Dimension(0, 0));
        styleTerminalScrollBar(storyScroll);
        scenePanel.add(storyScroll, BorderLayout.CENTER);

        // As ações voltam para o miolo da tela, imediatamente acima do histórico.
        // A altura reserva espaço para pelo menos cinco botões comuns sem rolagem.
        JPanel choiceArea = new JPanel(new BorderLayout(0, 4));
        choiceArea.setOpaque(false);
        choiceArea.add(sectionHeading("> AÇÕES DISPONÍVEIS"), BorderLayout.NORTH);

        optionsPanel = new VerticalScrollablePanel();
        optionsPanel.setLayout(new BoxLayout(optionsPanel, BoxLayout.Y_AXIS));
        optionsPanel.setOpaque(false);
        optionsPanel.setBorder(BorderFactory.createEmptyBorder(1, 2, 2, 2));
        optionsScroll = new JScrollPane(optionsPanel,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        optionsScroll.setBorder(BorderFactory.createEmptyBorder());
        optionsScroll.setOpaque(false);
        optionsScroll.getViewport().setOpaque(false);
        optionsScroll.getViewport().setBackground(TERMINAL_BLACK);
        optionsScroll.getVerticalScrollBar().setUnitIncrement(20);
        optionsScroll.setMinimumSize(new Dimension(0, 0));
        styleTerminalScrollBar(optionsScroll);
        optionsScroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                refreshActionButtonWrapping();
            }
        });
        choiceArea.add(optionsScroll, BorderLayout.CENTER);
        choiceArea.setPreferredSize(new Dimension(100, 320));
        choiceArea.setMinimumSize(new Dimension(0, 310));
        choiceArea.setMaximumSize(new Dimension(Integer.MAX_VALUE, 350));

        JPanel historyPanel = new JPanel(new BorderLayout(0, 5));
        historyPanel.setOpaque(false);
        historyPanel.setMinimumSize(new Dimension(0, 82));
        historyPanel.add(sectionHeading("> HISTÓRICO DE EVENTOS"), BorderLayout.NORTH);
        eventLog = createStyledTextPane(12);
        JScrollPane historyScroll = new JScrollPane(eventLog,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        historyScroll.setBorder(BorderFactory.createLineBorder(DIM_GREEN, 1));
        historyScroll.getViewport().setBackground(TERMINAL_BLACK);
        historyScroll.setMinimumSize(new Dimension(0, 0));
        styleTerminalScrollBar(historyScroll);
        historyPanel.add(historyScroll, BorderLayout.CENTER);

        // A metade inferior contém ações primeiro e histórico logo abaixo.
        JPanel actionAndHistory = new JPanel(new BorderLayout(0, 6));
        actionAndHistory.setOpaque(false);
        actionAndHistory.setMinimumSize(new Dimension(0, 398));
        actionAndHistory.add(choiceArea, BorderLayout.NORTH);
        actionAndHistory.add(historyPanel, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                scenePanel, actionAndHistory);
        split.setResizeWeight(0.42);
        split.setDividerLocation(0.42);
        split.setDividerSize(4);
        split.setBorder(BorderFactory.createEmptyBorder());
        split.setOpaque(false);
        split.setMinimumSize(new Dimension(0, 0));
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private String getDisplayedCharacteristicDescription(String characteristicName,
            String savedDescription) {
        if ("Persistente".equalsIgnoreCase(characteristicName)) {
            return "Caso uma ação dê errado você pode rolar novamente o dado, apenas 1 vez por dia";
        }
        if ("Mente resiliente".equalsIgnoreCase(characteristicName)) {
            return "Característica removida nesta versão; não concede mais efeitos. Escolha Gambiara em uma nova ficha para usar a economia de materiais.";
        }
        return savedDescription == null ? "" : savedDescription;
    }

    private JPanel createCharacterPanel() {
        TerminalPanel panel = new TerminalPanel("FICHA // PERSONAGEM");
        panel.setBorder(BorderFactory.createEmptyBorder(60, 15, 14, 15));
        panel.setLayout(new BorderLayout());

        JPanel details = new JPanel();
        details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));
        details.setOpaque(true);
        details.setBackground(TERMINAL_BLACK);

        details.add(createInfoCard("> CLASSE E HABILIDADES",
                character.className + "\n" + character.classAbilities));
        details.add(Box.createVerticalStrut(9));

        StringBuilder characteristics = new StringBuilder();
        characteristics.append(character.firstCharacteristic).append('\n')
                .append(getDisplayedCharacteristicDescription(character.firstCharacteristic,
                        character.firstCharacteristicDescription));
        if (!character.secondCharacteristic.isEmpty()) {
            characteristics.append("\n\n")
                    .append(character.secondCharacteristic).append('\n')
                    .append(getDisplayedCharacteristicDescription(character.secondCharacteristic,
                            character.secondCharacteristicDescription));
        }
        details.add(createInfoCard("> CARACTERÍSTICAS", characteristics.toString()));
        details.add(Box.createVerticalStrut(9));
        details.add(createInfoCard("> TRAUMA", character.trauma + "\n"
                + character.traumaDescription));
        details.add(Box.createVerticalStrut(9));

        attributeSheetText = createDynamicTextArea(Math.max(3, character.statNames.length));
        attributeSheetText.setText(buildAttributeSheetText());
        details.add(createDynamicInfoCard("> ATRIBUTOS", attributeSheetText));
        details.add(Box.createVerticalStrut(9));

        skillSheetText = createDynamicTextArea(Math.max(3, character.skillNames.length));
        skillSheetText.setText(buildSkillSheetText());
        details.add(createDynamicInfoCard("> PERÍCIAS", skillSheetText));

        JScrollPane scroll = new JScrollPane(details,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(true);
        scroll.setBackground(TERMINAL_BLACK);
        scroll.getViewport().setOpaque(true);
        scroll.getViewport().setBackground(TERMINAL_BLACK);
        styleTerminalScrollBar(scroll);
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(rpgFont(11, Font.BOLD));
        tabs.setOpaque(true);
        tabs.setBackground(TERMINAL_BLACK);
        tabs.setForeground(TERMINAL_GREEN);
        tabs.addTab("FICHA", scroll);
        defensiveEquipmentPanel = createDefensiveEquipmentPanel();
        equipmentPanel = createEquipmentPanel();
        JScrollPane equipmentScroll = new JScrollPane(equipmentPanel,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        equipmentScroll.setBorder(BorderFactory.createEmptyBorder());
        equipmentScroll.setOpaque(true);
        equipmentScroll.setBackground(TERMINAL_BLACK);
        equipmentScroll.getViewport().setOpaque(true);
        equipmentScroll.getViewport().setBackground(TERMINAL_BLACK);
        styleTerminalScrollBar(equipmentScroll);
        tabs.addTab("EQUIPAR ITENS", equipmentScroll);

        JPanel abilities = createAbilitiesPanel();
        JScrollPane abilitiesScroll = new JScrollPane(abilities,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        abilitiesScroll.setBorder(BorderFactory.createEmptyBorder());
        abilitiesScroll.setOpaque(true);
        abilitiesScroll.setBackground(TERMINAL_BLACK);
        abilitiesScroll.getViewport().setOpaque(true);
        abilitiesScroll.getViewport().setBackground(TERMINAL_BLACK);
        styleTerminalScrollBar(abilitiesScroll);
        tabs.addTab("HABILIDADES", abilitiesScroll);

        // A aba selecionada recebe fundo claro e texto preto; as demais ficam verdes.
        tabs.addChangeListener(event -> updateTabColors(tabs));
        updateTabColors(tabs);
        panel.add(tabs, BorderLayout.CENTER);
        refreshEquipmentPanel();
        refreshAbilitySlots();
        return panel;
    }

    private JPanel createEquipmentPanel() {
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(true);
        content.setBackground(TERMINAL_BLACK);
        equippedWeaponLabel = new JLabel();
        equippedWeaponLabel.setFont(rpgFont(13, Font.BOLD));
        equippedWeaponLabel.setForeground(TERMINAL_GREEN);
        equippedWeaponLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(equippedWeaponLabel);
        content.add(Box.createVerticalStrut(12));
        JLabel hint = new JLabel("Selecione um item ofensivo para equipar. Pode trocar durante o combate.");
        hint.setFont(rpgFont(10, Font.PLAIN));
        hint.setForeground(DIM_GREEN);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(hint);
        content.add(Box.createVerticalStrut(12));
        return content;
    }

    private JPanel createDefensiveEquipmentPanel() {
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(true);
        content.setBackground(TERMINAL_BLACK);
        return content;
    }

    private String buildSkillSheetText() {
        StringBuilder skills = new StringBuilder();
        for (String skillName : character.skillNames) {
            skills.append(String.format("%-16s %d%n", skillName, getSkillValue(skillName)));
        }
        if (medicineBookBonus >= 1) {
            skills.append("\nBÔNUS DOS LIVROS: +").append(medicineBookBonus)
                    .append(" em Medicina (concluído).");
        } else {
            int stage = medicineBookHalfProgress ? 1 : 0;
            int requiredReads = medicineBookReadsRequired(stage);
            skills.append("\nPROGRESSO DOS LIVROS: ")
                    .append(medicineBookHalfProgress ? "50%" : "0%")
                    .append(" do ponto de Medicina; livro atual: ")
                    .append(medicineBookReadProgress).append("/").append(requiredReads)
                    .append(" leituras.");
        }
        if (autocontrolTrainingProgress > 0) {
            skills.append("\nPROGRESSO DE AUTOCONTROLE: ")
                    .append(autocontrolTrainingProgress).append("% para o próximo ponto.");
        }
        return skills.toString();
    }

    private String buildAttributeSheetText() {
        StringBuilder attributes = new StringBuilder();
        for (int i = 0; i < character.statNames.length; i++) {
            String statName = character.statNames[i];
            attributes.append(String.format("%-16s %d", statName, getStatValue(statName)));
            if ("Inteligência".equalsIgnoreCase(statName)) {
                if (intelligenceBooksRead < 5) {
                    attributes.append(" (").append(intelligenceBooksRead)
                            .append("/5 Livros para ganhar 1 em inteligência)");
                } else {
                    attributes.append(" (5/5 livros lidos; bônus de Inteligência recebido)");
                }
            }
            attributes.append(System.lineSeparator());
        }
        return attributes.toString();
    }

    private void refreshSkillSheet() {
        if (skillSheetText != null) {
            skillSheetText.setText(buildSkillSheetText());
            skillSheetText.setCaretPosition(0);
        }
        if (attributeSheetText != null) {
            attributeSheetText.setText(buildAttributeSheetText());
            attributeSheetText.setCaretPosition(0);
        }
    }

    private void updateTabColors(JTabbedPane tabs) {
        int selected = tabs.getSelectedIndex();
        for (int index = 0; index < tabs.getTabCount(); index++) {
            boolean active = index == selected;
            tabs.setBackgroundAt(index, active ? TERMINAL_GREEN : TERMINAL_BLACK);
            tabs.setForegroundAt(index, active ? Color.BLACK : TERMINAL_GREEN);
        }
    }

    private JPanel createAbilitiesPanel() {
        // A viewport responsiva impede que a aba fique mais larga que a coluna
        // e que o conteúdo seja desenhado parcialmente fora da área visível.
        JPanel content = new VerticalScrollablePanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(true);
        content.setBackground(TERMINAL_BLACK);
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel heading = new JLabel("> SLOTS DE HABILIDADES ESPECIAIS");
        heading.setFont(rpgFont(12, Font.BOLD));
        heading.setForeground(TERMINAL_GREEN);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(heading);
        content.add(Box.createVerticalStrut(8));

        JTextArea explanation = createDynamicTextArea(5);
        explanation.setColumns(1); // usa toda a largura disponível e quebra as linhas corretamente
        explanation.setAlignmentX(Component.LEFT_ALIGNMENT);
        explanation.setText("Escolha quais habilidades ficarão disponíveis no menu ESPECIAL durante o combate. "
                + "As três habilidades iniciais são Super chute, Respirar e Conversar.");
        // O BoxLayout não deve esticar a explicação para ocupar todo o espaço
        // vertical livre, empurrando os seletores para o rodapé da aba.
        explanation.setMaximumSize(new Dimension(Integer.MAX_VALUE,
                explanation.getPreferredSize().height));
        content.add(explanation);
        content.add(Box.createVerticalStrut(10));

        String[] choices = { "— NENHUMA —", "SUPER CHUTE", "RESPIRAR", "CONVERSAR" };
        for (int slot = 0; slot < assignedAbilities.length; slot++) {
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(true);
            row.setBackground(new Color(7, 16, 9));
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(DIM_GREEN, 1),
                    BorderFactory.createEmptyBorder(8, 8, 8, 8)));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel label = new JLabel("SLOT " + (slot + 1));
            label.setFont(rpgFont(11, Font.BOLD));
            label.setForeground(TERMINAL_GREEN);
            row.add(label, BorderLayout.WEST);

            JComboBox<String> selector = new JComboBox<>(choices);
            selector.setFont(rpgFont(11, Font.BOLD));
            selector.setBackground(new Color(8, 18, 10));
            selector.setForeground(TERMINAL_GREEN);
            selector.setSelectedItem(assignedAbilities[slot]);
            final int slotIndex = slot;
            selector.addActionListener(event -> {
                if (updatingAbilitySlots)
                    return;
                String selected = (String) selector.getSelectedItem();
                if (selected == null)
                    return;
                if (!"— NENHUMA —".equals(selected)) {
                    for (int other = 0; other < assignedAbilities.length; other++) {
                        if (other != slotIndex && selected.equals(assignedAbilities[other])) {
                            updatingAbilitySlots = true;
                            selector.setSelectedItem(assignedAbilities[slotIndex]);
                            updatingAbilitySlots = false;
                            showCombatNotice("HABILIDADE JÁ DESIGNADA",
                                    "Cada habilidade só pode ocupar um slot por vez.");
                            return;
                        }
                    }
                }
                assignedAbilities[slotIndex] = selected;
                addEvent("HABILIDADES // SLOT " + (slotIndex + 1) + " definido para " + selected + ".");
            });
            row.add(selector, BorderLayout.CENTER);
            abilitySlotSelectors.add(selector);
            content.add(row);
            content.add(Box.createVerticalStrut(8));
        }

        JTextArea note = createDynamicTextArea(2);
        note.setColumns(1);
        note.setFont(rpgFont(10, Font.ITALIC));
        note.setText("Slots vazios não exibem uma ação no combate.");
        note.setAlignmentX(Component.LEFT_ALIGNMENT);
        note.setMaximumSize(new Dimension(Integer.MAX_VALUE, note.getPreferredSize().height));
        content.add(note);
        return content;
    }

    private void refreshAbilitySlots() {
        if (abilitySlotSelectors.isEmpty())
            return;
        updatingAbilitySlots = true;
        for (int index = 0; index < Math.min(abilitySlotSelectors.size(), assignedAbilities.length); index++) {
            abilitySlotSelectors.get(index).setSelectedItem(assignedAbilities[index]);
        }
        updatingAbilitySlots = false;
    }

    private void refreshEquipmentPanel() {
        if (equipmentPanel == null)
            return;
        equipmentPanel.removeAll();
        equippedWeaponLabel.setText("<html><b>&gt; ARMA EQUIPADA: " + equippedWeapon.toUpperCase()
                + " (" + getWeaponDamageDisplay(equippedWeapon) + ")</b></html>");
        equipmentPanel.add(equippedWeaponLabel);
        equipmentPanel.add(Box.createVerticalStrut(12));
        JLabel hint = new JLabel("Selecione um item ofensivo para equipar. Pode trocar durante o combate.");
        hint.setFont(rpgFont(10, Font.PLAIN));
        hint.setForeground(DIM_GREEN);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        equipmentPanel.add(hint);
        equipmentPanel.add(Box.createVerticalStrut(12));
        String[] weapons = { "Soco", "Canivete", "Faca", "Bastão de choque", "Chave de fenda" };
        for (String weapon : weapons) {
            boolean available = "Soco".equals(weapon) || hasItem(weapon);
            if (!available) {
                continue; // Não exibe armas que o personagem ainda não possui.
            }

            boolean equipped = weapon.equals(equippedWeapon);
            String label = "> " + weapon.toUpperCase() + "  [" + getWeaponDamageDisplay(weapon) + "]"
                    + (equipped ? "  (EQUIPADA)" : "");
            JButton equip = createButton(label, 11);
            equip.setAlignmentX(Component.LEFT_ALIGNMENT);
            equip.setFont(rpgFont(11, equipped ? Font.BOLD : Font.PLAIN));
            equip.setText(equipped
                    ? "<html><b>" + label + "</b></html>"
                    : label);
            equip.setEnabled(!equipped);
            equip.setToolTipText(equipped ? "Esta arma já está equipada." : "Equipar " + weapon);
            equip.addActionListener(event -> {
                if ("Soco".equals(weapon) || hasItem(weapon)) {
                    equippedWeapon = weapon;
                    addEvent("EQUIPAMENTO // Arma equipada: **" + weapon + "** (" + getWeaponDamageDisplay(weapon)
                            + ").");
                    refreshEquipmentPanel();
                }
            });
            equipmentPanel.add(equip);
            equipmentPanel.add(Box.createVerticalStrut(8));
        }
        // A mesma aba reúne armas, armadura e escudo; isso evita alternar abas
        // para trocar qualquer parte do equipamento.
        refreshDefensiveEquipmentPanel();
        equipmentPanel.add(Box.createVerticalStrut(14));
        JLabel defensiveDivider = sectionHeading("> DEFESA // ARMADURA E ESCUDO");
        defensiveDivider.setFont(rpgFont(13, Font.BOLD));
        defensiveDivider.setAlignmentX(Component.LEFT_ALIGNMENT);
        equipmentPanel.add(defensiveDivider);
        equipmentPanel.add(Box.createVerticalStrut(8));
        Component[] defensiveComponents = defensiveEquipmentPanel.getComponents();
        for (Component component : defensiveComponents) {
            defensiveEquipmentPanel.remove(component);
            equipmentPanel.add(component);
        }
        equipmentPanel.revalidate();
        equipmentPanel.repaint();
    }

    private boolean hasCardboardArmor() {
        return hasItem("Peitoral de papelão") || hasItem("Armadura improvisada");
    }

    private boolean isCardboardArmorItem(String itemName) {
        return "Peitoral de papelão".equals(itemName)
                || "Armadura improvisada".equals(itemName);
    }

    private boolean isCardboardArmorEquipped() {
        return improvisedArmorActive && isCardboardArmorItem(equippedArmor)
                && hasItem(equippedArmor);
    }

    private int getArmorPhysicalCapacity(String itemName) {
        return "Peitoral de papelão".equals(itemName)
                ? CARDBOARD_CHESTPLATE_PHYSICAL_CAPACITY
                : IMPROVISED_ARMOR_PHYSICAL_CAPACITY;
    }

    private int getArmorInfectionCapacity(String itemName) {
        return "Peitoral de papelão".equals(itemName)
                ? CARDBOARD_CHESTPLATE_INFECTION_CAPACITY
                : IMPROVISED_ARMOR_INFECTION_CAPACITY;
    }

    private String availableCardboardArmorName() {
        return hasItem("Peitoral de papelão") ? "Peitoral de papelão"
                : hasItem("Armadura improvisada") ? "Armadura improvisada" : "";
    }

    private void refreshDefensiveEquipmentPanel() {
        if (defensiveEquipmentPanel == null)
            return;
        defensiveEquipmentPanel.removeAll();
        JLabel armorHeader = sectionHeading("> ARMADURA EQUIPADA: "
                + (equippedArmor.isEmpty() ? "NENHUMA" : equippedArmor.toUpperCase()));
        armorHeader.setFont(rpgFont(13, Font.BOLD));
        armorHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        defensiveEquipmentPanel.add(armorHeader);
        defensiveEquipmentPanel.add(Box.createVerticalStrut(8));
        JLabel armorHint = new JLabel("A armadura protege contra infecção e dano físico quando equipada.");
        armorHint.setFont(rpgFont(10, Font.PLAIN));
        armorHint.setForeground(DIM_GREEN);
        armorHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        defensiveEquipmentPanel.add(armorHint);
        defensiveEquipmentPanel.add(Box.createVerticalStrut(8));
        if (hasCardboardArmor() && improvisedArmorActive) {
            String armorName = availableCardboardArmorName();
            addDefensiveEquipButton(defensiveEquipmentPanel, armorName, true,
                    armorPhysicalDamageTaken + "/" + getArmorPhysicalCapacity(armorName)
                            + " dano físico | " + armorInfectionAbsorbed + "/"
                            + getArmorInfectionCapacity(armorName) + "% infecção");
        } else {
            defensiveEquipmentPanel.add(createOptionNotice("Nenhuma armadura disponível.", DIM_GREEN, 1));
        }
        JButton removeArmor = createButton(wrapButtonHtml("> DESEQUIPAR ARMADURA", 280), 11);
        removeArmor.setAlignmentX(Component.LEFT_ALIGNMENT);
        removeArmor.setMaximumSize(new Dimension(Integer.MAX_VALUE, removeArmor.getPreferredSize().height));
        removeArmor.setEnabled(!equippedArmor.isEmpty());
        removeArmor.addActionListener(event -> {
            equippedArmor = "";
            addEvent("EQUIPAMENTO // Armadura desequipada.");
            refreshEquipmentPanel();
            updateSituationDisplay();
        });
        defensiveEquipmentPanel.add(Box.createVerticalStrut(6));
        defensiveEquipmentPanel.add(removeArmor);

        defensiveEquipmentPanel.add(Box.createVerticalStrut(18));
        JLabel shieldHeader = sectionHeading("> ESCUDO EQUIPADO: "
                + (equippedShield.isEmpty() ? "NENHUM" : equippedShield.toUpperCase()));
        shieldHeader.setFont(rpgFont(13, Font.BOLD));
        shieldHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        defensiveEquipmentPanel.add(shieldHeader);
        defensiveEquipmentPanel.add(Box.createVerticalStrut(8));
        JLabel shieldHint = new JLabel("O escudo é usado automaticamente quando você escolhe DEFENDER.");
        shieldHint.setFont(rpgFont(10, Font.PLAIN));
        shieldHint.setForeground(DIM_GREEN);
        shieldHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        defensiveEquipmentPanel.add(shieldHint);
        defensiveEquipmentPanel.add(Box.createVerticalStrut(8));
        boolean hasAnyShield = false;
        if (hasItem("Escudo de papelão") && cardboardShieldActive) {
            addDefensiveEquipButton(defensiveEquipmentPanel, "Escudo de papelão", false,
                    shieldPhysicalDamageAbsorbed + "/" + CARDBOARD_SHIELD_PHYSICAL_CAPACITY
                            + " dano físico | " + shieldInfectionAbsorbed + "/"
                            + CARDBOARD_SHIELD_INFECTION_CAPACITY + "% infecção");
            hasAnyShield = true;
        }
        if (hasItem("Escudo aprimorado")) {
            String status = improvedShieldPhysicalDamageTaken + "/" + IRON_SHIELD_PHYSICAL_CAPACITY
                    + " dano físico | " + improvedShieldInfectionAbsorbed + "/"
                    + IRON_SHIELD_INFECTION_CAPACITY + "% infecção";
            if (improvedShieldInfectionAbsorbed >= IRON_SHIELD_INFECTION_CAPACITY)
                status += " | SATURADO - LIMPE NA BASE";
            addDefensiveEquipButton(defensiveEquipmentPanel, "Escudo aprimorado", false, status);
            hasAnyShield = true;
        }
        if (!hasAnyShield) {
            defensiveEquipmentPanel.add(createOptionNotice("Nenhum escudo disponível.", DIM_GREEN, 1));
        }
        JButton removeShield = createButton(wrapButtonHtml("> DESEQUIPAR ESCUDO", 280), 11);
        removeShield.setAlignmentX(Component.LEFT_ALIGNMENT);
        removeShield.setMaximumSize(new Dimension(Integer.MAX_VALUE, removeShield.getPreferredSize().height));
        removeShield.setEnabled(!equippedShield.isEmpty());
        removeShield.addActionListener(event -> {
            equippedShield = "";
            shieldDefendingThisTurn = false;
            addEvent("EQUIPAMENTO // Escudo desequipado.");
            refreshEquipmentPanel();
            updateSituationDisplay();
        });
        defensiveEquipmentPanel.add(Box.createVerticalStrut(6));
        defensiveEquipmentPanel.add(removeShield);
        defensiveEquipmentPanel.revalidate();
        defensiveEquipmentPanel.repaint();
    }

    private void addDefensiveEquipButton(JPanel panel, String itemName, boolean armor, String status) {
        boolean equipped = itemName.equals(armor ? equippedArmor : equippedShield);
        boolean usable = !"Escudo aprimorado".equals(itemName)
                || improvedShieldInfectionAbsorbed < IRON_SHIELD_INFECTION_CAPACITY;
        String buttonLabel = "> " + itemName.toUpperCase() + "  [" + status + "]"
                + (equipped ? "  (EQUIPADO)" : "");
        JButton button = createButton(wrapButtonHtml(buttonLabel, 280), 11);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setMinimumSize(new Dimension(0, button.getPreferredSize().height));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, button.getPreferredSize().height));
        button.setEnabled(!equipped && usable);
        button.setToolTipText(!usable
                ? "O escudo está saturado. Remova o látex na base até ficar abaixo de 35%."
                : equipped ? "Este item já está equipado." : "Equipar " + itemName + ".");
        button.addActionListener(event -> {
            if (armor)
                equippedArmor = itemName;
            else
                equippedShield = itemName;
            addEvent("EQUIPAMENTO // " + itemName + " equipado.");
            refreshEquipmentPanel();
            updateSituationDisplay();
        });
        panel.add(button);
        panel.add(Box.createVerticalStrut(7));
    }

    private int getWeaponDie(String weapon) {
        switch (weapon) {
            case "Bastão de choque":
                return 8;
            case "Faca":
                return 7;
            case "Canivete":
                return 6;
            case "Chave de fenda":
                return 5;
            default:
                return 4;
        }
    }

    private String getWeaponDamageDisplay(String weapon) {
        return "1d" + getWeaponDie(weapon);
    }

    static int combatAttackEnergyCost(int baseCost, int increase) {
        int minimum = Math.max(1, baseCost);
        return minimum + Math.max(0, increase);
    }

    static int combatAttackIncreaseAfterAttack(int currentIncrease) {
        return Math.max(0, currentIncrease) + 1;
    }

    static int combatAttackIncreaseAfterNonAttack(int currentIncrease) {
        return Math.max(0, Math.max(0, currentIncrease) - 2);
    }

    private int getWeaponAttackEnergyCost() {
        int baseCost = "Bastão de choque".equals(equippedWeapon) ? 2 : 1;
        return combatAttackEnergyCost(baseCost, combatAttackCostIncrease);
    }

    private int getSuperKickEnergyCost() {
        return combatAttackEnergyCost(6, combatAttackCostIncrease);
    }

    private void registerCombatAttackAction(String actionName) {
        combatAttackActionThisTurn = true;
        int before = combatAttackCostIncrease;
        combatAttackCostIncrease = combatAttackIncreaseAfterAttack(combatAttackCostIncrease);
        addEvent("COMBATE // " + actionName + " realizado. O custo adicional dos próximos ataques aumentou de "
                + before + " para " + combatAttackCostIncrease + " de energia.");
    }

    private void applyNonAttackCombatActionRecovery() {
        if (combatAttackActionThisTurn) {
            combatAttackActionThisTurn = false;
            return;
        }
        int before = combatAttackCostIncrease;
        combatAttackCostIncrease = combatAttackIncreaseAfterNonAttack(combatAttackCostIncrease);
        if (combatAttackCostIncrease < before) {
            addEvent("COMBATE // Ação sem ataque: o custo adicional dos próximos ataques diminuiu de "
                    + before + " para " + combatAttackCostIncrease + " de energia.");
        }
    }

    private void resetCombatAttackCostEscalation() {
        combatAttackCostIncrease = 0;
        combatAttackActionThisTurn = false;
    }

    private void styleTerminalScrollBar(JScrollPane scroll) {
        scroll.getVerticalScrollBar().setUI(new TerminalScrollBarUI());
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(12, 60));
        scroll.getVerticalScrollBar().setBackground(TERMINAL_BLACK);
        scroll.getHorizontalScrollBar().setUI(new TerminalScrollBarUI());
        scroll.getHorizontalScrollBar().setUnitIncrement(18);
        scroll.getHorizontalScrollBar().setPreferredSize(new Dimension(12, 12));
        scroll.getHorizontalScrollBar().setBackground(TERMINAL_BLACK);
    }

    private JTextArea createDynamicTextArea(int rows) {
        JTextArea area = new JTextArea(rows, 24);
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(rpgFont(12, Font.PLAIN));
        area.setForeground(DIM_GREEN);
        area.setBackground(TERMINAL_BLACK);
        area.setOpaque(false);
        area.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        return area;
    }

    private JPanel createDynamicInfoCard(String titleText, JTextArea body) {
        JPanel card = new JPanel(new BorderLayout(0, 5));
        card.setOpaque(true);
        card.setBackground(TERMINAL_BLACK);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DIM_GREEN, 1),
                BorderFactory.createEmptyBorder(8, 9, 8, 9)));
        card.add(sectionHeading(titleText), BorderLayout.NORTH);

        if (titleText != null && titleText.contains("SITUAÇÃO DO JOGADOR")) {
            JScrollPane bodyScroll = new JScrollPane(body,
                    JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                    JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            bodyScroll.setBorder(BorderFactory.createEmptyBorder());
            bodyScroll.setOpaque(false);
            bodyScroll.getViewport().setOpaque(false);
            bodyScroll.getViewport().setBackground(TERMINAL_BLACK);
            bodyScroll.setPreferredSize(new Dimension(100, 112));
            bodyScroll.setMinimumSize(new Dimension(0, 84));
            bodyScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 112));
            styleTerminalScrollBar(bodyScroll);
            card.add(bodyScroll, BorderLayout.CENTER);
            card.setPreferredSize(new Dimension(100, 155));
            card.setMinimumSize(new Dimension(0, 135));
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 180));
        } else if (titleText != null && titleText.contains("PERÍCIAS")) {
            JScrollPane skillsScroll = new JScrollPane(body,
                    JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                    JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            skillsScroll.setBorder(BorderFactory.createEmptyBorder());
            skillsScroll.setOpaque(false);
            skillsScroll.getViewport().setOpaque(false);
            skillsScroll.getViewport().setBackground(TERMINAL_BLACK);
            skillsScroll.setPreferredSize(new Dimension(100, 220));
            skillsScroll.setMinimumSize(new Dimension(0, 190));
            styleTerminalScrollBar(skillsScroll);
            card.add(skillsScroll, BorderLayout.CENTER);
            card.setPreferredSize(new Dimension(100, 258));
            card.setMinimumSize(new Dimension(0, 230));
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 280));
        } else {
            card.add(body, BorderLayout.CENTER);
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 180));
        }
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        return card;
    }


    /** Cartão recolhível com altura calculada pelo texto já quebrado em linhas. */
    private JPanel createInfoCard(String titleText, String content) {
        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setOpaque(true);
        card.setBackground(TERMINAL_BLACK);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DIM_GREEN, 1),
                BorderFactory.createEmptyBorder(6, 9, 8, 9)));

        String safeContent = content == null ? "" : content;
        int rows = estimateWrappedRows(safeContent, 36);
        JTextArea body = new JTextArea(safeContent, rows, 42);
        body.setEditable(false);
        body.setFocusable(false);
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        body.setFont(rpgFont(12, Font.PLAIN));
        body.setForeground(DIM_GREEN);
        body.setBackground(TERMINAL_BLACK);
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(2, 2, 0, 2));

        JButton toggle = new JButton("[-] " + titleText);
        toggle.setFont(rpgFont(13, Font.BOLD));
        toggle.setForeground(TERMINAL_GREEN);
        toggle.setBackground(TERMINAL_BLACK);
        toggle.setHorizontalAlignment(SwingConstants.LEFT);
        toggle.setFocusPainted(false);
        toggle.setContentAreaFilled(false);
        toggle.setOpaque(false);
        toggle.setBorder(BorderFactory.createEmptyBorder(3, 2, 5, 2));
        toggle.setToolTipText("Clique para minimizar ou maximizar esta seção.");

        final boolean[] expanded = { true };
        toggle.addActionListener(event -> {
            expanded[0] = !expanded[0];
            body.setVisible(expanded[0]);
            toggle.setText((expanded[0] ? "[-] " : "[+] ") + titleText);
            card.revalidate();
            card.repaint();
            if (card.getParent() != null) {
                card.getParent().revalidate();
                card.getParent().repaint();
            }
        });

        card.add(toggle, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height + 8));
        return card;
    }

    private int estimateWrappedRows(String text, int charsPerLine) {
        if (text == null || text.isEmpty()) {
            return 1;
        }
        int rows = 0;
        String[] lines = text.split("\\R", -1);
        for (String line : lines) {
            rows += Math.max(1, (int) Math.ceil(line.length() / (double) charsPerLine));
        }
        return Math.max(1, Math.min(18, rows));
    }

    private JPanel createStatusBlock(String titleText, JProgressBar bar, JLabel value) {
        JPanel block = new JPanel(new BorderLayout(0, 5));
        block.setOpaque(false);
        JLabel title = sectionHeading(titleText);
        block.add(title, BorderLayout.NORTH);
        block.add(bar, BorderLayout.CENTER);
        block.add(value, BorderLayout.SOUTH);
        block.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        block.setAlignmentX(Component.LEFT_ALIGNMENT);
        return block;
    }

    private JLabel sectionHeading(String text) {
        JLabel label = new JLabel(text);
        label.setFont(rpgFont(13, Font.BOLD));
        label.setForeground(TERMINAL_GREEN);
        return label;
    }

    private JProgressBar createStatusBar(Color color) {
        JProgressBar bar = new JProgressBar(0, 100);
        bar.setValue(100);
        bar.setForeground(color);
        bar.setBackground(TERMINAL_BLACK);
        bar.setBorder(BorderFactory.createLineBorder(DIM_GREEN, 1));
        bar.setPreferredSize(new Dimension(250, 18));
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        bar.setStringPainted(false);
        bar.setOpaque(true);
        return bar;
    }

    private JLabel createStatusValueLabel() {
        JLabel label = new JLabel("0 / 0");
        label.setFont(rpgFont(13, Font.BOLD));
        label.setForeground(TERMINAL_GREEN);
        return label;
    }

    private static Font rpgFont(int baseSize, int style) {
        return new Font("Monospaced", style, Math.max(1, Math.round(baseSize * FONT_SCALE)));
    }

    private JTextPane createStyledTextPane(int fontSize) {
        JTextPane pane = new WrappedTextPane();
        pane.setEditable(false);
        pane.setFocusable(false);
        pane.setFont(rpgFont(fontSize, Font.PLAIN));
        pane.setForeground(TERMINAL_GREEN);
        pane.setBackground(TERMINAL_BLACK);
        pane.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        return pane;
    }

    private JButton createButton(String text, int fontSize) {
        JButton button = new JButton(text);
        button.setFont(rpgFont(fontSize, Font.BOLD));
        button.setForeground(TERMINAL_GREEN);
        button.setBackground(TERMINAL_BLACK);
        button.setBorder(new LineBorder(TERMINAL_GREEN, 1));
        button.setFocusPainted(false);
        button.setContentAreaFilled(true);
        button.setMargin(new Insets(7, 10, 7, 10));
        return button;
    }

    private void updateSituationDisplay() {
        if (situationText == null) {
            return;
        }
        MapLayout.Room mapRoom = mapLayout().room(currentRoom);
        String location = currentRoom == 1 ? "Sala de contenção / base"
                : currentRoom == 2 ? "Sala circular / corredores"
                        : currentRoom == 3 ? "Sala 03 / laranjeira"
                                : currentRoom == 4 ? "Sala 04 / caixas de ferro e janela"
                                        : currentRoom == 5 ? "Sala 05 / corredor com látex"
                                                : currentRoom == 6 ? "Sala 05 / armazém"
                                                        : mapRoom == null ? "Local desconhecido" : mapRoom.title;
        StringBuilder status = new StringBuilder();
        status.append("Nome: ").append(character.name)
                .append("\nIdade: ").append(character.age)
                .append("\nClasse: ").append(character.className)
                .append("\nLocal: ").append(location)
                .append("\nEstado: ").append(gameOver ? "GAME OVER"
                        : (inCombat ? (enemyTurnPending ? "Aguardando turno de " + currentEnemyName()
                                : "Em combate")
                                : (currentRoom == 1 && baseUnlocked ? "Base improvisada" : "Explorando")));
        if (gooAttached) {
            status.append("\nGosma grudada: ").append(gooAttachedToFoot ? "pé" : "mão/braço");
        }
        if (leftDoorCodeFound && !leftDoorUnlocked) {
            status.append("\nCódigo da porta esquerda: 0189");
        }
        if (currentRoom == 4 && fourthRoomBoxesInspected) {
            int maxUses = mapLayout().lootTable("room4_iron_boxes").maxUses;
            status.append("\nCaixas de ferro: ").append(fourthRoomLootCollected)
                    .append("/").append(maxUses == 0 ? "ilimitado" : maxUses)
                    .append(" abertas; ").append(fourthRoomBoxAttempts).append(" tentativas");
        }
        if (currentRoom == 5) {
            MapLayout.LootTable table = mapLayout().lootTable("room5_small_crates");
            status.append("\nCaixas pequenas: ").append(room5SmallCrateSearches).append("/")
                    .append(table.maxUses == 0 ? "ilimitado" : table.maxUses);
            status.append("\nComputador: ")
                    .append(room5ComputerCollected ? "retirado" : room5ComputerBroken ? "quebrado" : "disponível");
        }
        if (currentRoom == 6) {
            MapLayout.LootTable table = mapLayout().lootTable("warehouse_crates");
            status.append("\nBusca do armazém: ").append(room5WarehouseCrateSearches).append("/")
                    .append(table.maxUses == 0 ? "ilimitado" : table.maxUses);
            status.append("\nPapelão do armazém: ").append(room5WarehouseBoxDisassemblies).append("/5");
        }
        if (temporaryMaxEnergyBonus > 0) {
            status.append("\nEnergia máxima temporária: +").append(temporaryMaxEnergyBonus)
                    .append(" até o Dia ").append(temporaryMaxEnergyBonusExpiresDay).append(".");
        }
        if (playerDebuffTurnsRemaining > 0) {
            status.append("\nDEBUFF // -").append(activePlayerDebuffAmount)
                    .append(" por ").append(playerDebuffTurnsRemaining).append(" turno(s): ");
            List<String> debuffedTargets = new ArrayList<>(playerDebuffedStatuses);
            debuffedTargets.addAll(playerDebuffedSkills);
            status.append(String.join(", ", debuffedTargets));
        }
        status.append("\nDia: ").append(currentDay);
        if (improvisedArmorActive) {
            String armorStatusName = equippedArmor.isBlank()
                    ? availableCardboardArmorName() : equippedArmor;
            status.append("\n").append(armorStatusName)
                    .append(" (" + (isCardboardArmorEquipped() ? "equipada" : "guardada")
                            + "): infecção absorvida ")
                    .append(armorInfectionAbsorbed).append("/")
                    .append(getArmorInfectionCapacity(armorStatusName)).append("%, dano físico absorvido ")
                    .append(armorPhysicalDamageTaken).append("/")
                    .append(getArmorPhysicalCapacity(armorStatusName)).append(".");
        } else if (armorInfectionAbsorbed != 0 || armorPhysicalDamageTaken != 0) {
            armorInfectionAbsorbed = 0;
            armorPhysicalDamageTaken = 0;
        }
        if (cardboardShieldActive) {
            status.append("\nEscudo de papelão")
                    .append(" (" + ("Escudo de papelão".equals(equippedShield) ? "equipado" : "guardado")
                            + "): infecção absorvida ")
                    .append(shieldInfectionAbsorbed).append("/")
                    .append(CARDBOARD_SHIELD_INFECTION_CAPACITY).append("%, dano bloqueado ")
                    .append(shieldPhysicalDamageAbsorbed).append("/")
                    .append(CARDBOARD_SHIELD_PHYSICAL_CAPACITY).append(".");
        }
        if (hasItem("Escudo aprimorado")) {
            status.append("\nEscudo aprimorado")
                    .append(" (" + ("Escudo aprimorado".equals(equippedShield) ? "equipado" : "guardado")
                            + "): infecção ")
                    .append(improvedShieldInfectionAbsorbed).append("/")
                    .append(IRON_SHIELD_INFECTION_CAPACITY).append("%, dano físico ")
                    .append(improvedShieldPhysicalDamageTaken).append("/")
                    .append(IRON_SHIELD_PHYSICAL_CAPACITY)
                    .append(improvedShieldInfectionAbsorbed >= IRON_SHIELD_INFECTION_CAPACITY
                            ? " - SATURADO" : "").append(".");
        }
        if (inCombat && currentEnergy * 5 < getMaxEnergy()) {
            status.append("\nExaustão: teste após turno inimigo (dificuldade > ")
                    .append(exhaustionDifficulty).append(").");
        }
        status.append("\nÚltima rolagem: ").append(lastRollSummary == null ? ""
                : lastRollSummary.replaceAll("\\b[1-9][0-9]*d[1-9][0-9]*\\s*", ""));
        status.append("\nÚltimo dano: ").append(lastDamageSummary);
        if (inCombat) {
            status.append("\n").append(currentEnemyName()).append(": ")
                    .append(gooEnemyHp).append("/").append(getCombatEnemyMaxHp()).append(" HP");
            if (isKnightCombat()) {
                int woundBonus = getKnightWoundDiceBonus();
                if (woundBonus > 0) {
                    status.append("\nBônus dos ferimentos do Knight: +").append(woundBonus).append(" no ataque");
                }
            }
            if (knightGrabbed) {
                status.append("\nKnight Latex: agarrando você (8 de dano para soltar)");
                status.append("\nInfecção pelo agarro no último turno: +")
                        .append(knightLastGrabInfection).append("%.");
            }
            if (knightPrecisionAgilityPenalty)
                status.append("\nLátex nos movimentos: -1 em precisão e agilidade");
            if (knightStunTurns > 0)
                status.append("\nAtordoado: ").append(knightStunTurns).append(" turno");
        }
        situationText.setText(status.toString());
        situationText.setCaretPosition(0);
        if (mapPanel != null) {
            mapPanel.setMapState(currentRoom, secondRoomVisited, thirdRoomVisited,
                    leftDoorInvestigated, rightDoorInvestigated || rightDoorOpened, leftDoorUnlocked,
                    room5Visited, room5WarehouseVisited, visitedCustomRooms);
        }
        if (gameplayTerminalPanel != null) {
            gameplayTerminalPanel.setHeader(currentRoom == 1
                    ? "CENA // SALA 01 // CONTENÇÃO"
                    : currentRoom == 2 ? "CENA // SALA 02 // LABORATÓRIO CIRCULAR"
                            : currentRoom == 3 ? "CENA // SALA 03 // LARANJEIRA"
                                    : currentRoom == 4 ? "CENA // SALA 04 // CAIXAS DE FERRO"
                                            : currentRoom == 5 ? "CENA // SALA 05 // CORREDOR DE LÁTEX"
                                                    : currentRoom == 6 ? "CENA // SALA 05 // ARMAZÉM DE CAIXAS"
                                                            : "LOCAL // " + (mapRoom == null ? "SALA PERSONALIZADA"
                                                                    : mapRoom.title));
        }
    }

    private MapLayout mapLayout() {
        return mapPanel == null ? MapLayout.defaultMap() : mapPanel.getMapLayout();
    }

    private String currentEnemyName() {
        if (combatOrigin == CombatOrigin.CUSTOM_PROFILE) {
            MapLayout.EnemyDefinition enemy = mapLayout().enemies.get(activeEnemyProfileId);
            if (enemy != null)
                return enemy.name;
        }
        return isKnightCombat() ? "Knight Latex" : "Gosma branca";
    }

    /** Nome de exibição respeitando o nome configurado para inimigos personalizados. */
    private String enemyDisplayName(String normalGooName) {
        if (combatOrigin == CombatOrigin.CUSTOM_PROFILE)
            return currentEnemyName();
        if (isKnightCombat())
            return "Knight Latex";
        return normalGooName;
    }

    private String enemySubjectName() {
        if (combatOrigin == CombatOrigin.CUSTOM_PROFILE)
            return currentEnemyName();
        return isKnightCombat() ? "O Knight Latex" : "A gosma";
    }

    private void updateInventoryDisplay() {
        // O inventário também é preenchido antes da montagem visual da tela.
        // Nesse momento ainda não existe área de texto para receber a atualização.
        if (inventoryText == null) {
            return;
        }
        if (inventory.isEmpty()) {
            inventoryText.setText("(vazio)");
            return;
        }
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, Integer> entry : inventory.entrySet()) {
            if (builder.length() > 0) {
                builder.append('\n');
            }
            if ("Garrafa de álcool 200g".equals(entry.getKey())) {
                builder.append("Álcool: ").append(entry.getValue()).append("ml");
            } else if ("Saco de algodão 500g".equals(entry.getKey())) {
                builder.append(formatCottonWeight(entry.getValue()));
            } else {
                builder.append(entry.getKey());
                if (entry.getValue() > 1) {
                    builder.append(" x").append(entry.getValue());
                }
            }
        }
        inventoryText.setText(builder.toString());
        inventoryText.setCaretPosition(0);
    }

    private String formatCottonWeight(int bags) {
        int grams = Math.max(0, bags) * 500;
        if (grams >= 1000 && grams % 1000 == 0) {
            return "Saco de algodão " + (grams / 1000) + "Kg";
        }
        if (grams >= 1000) {
            return "Saco de algodão " + (grams / 1000) + "," + ((grams % 1000) / 100) + "Kg";
        }
        return "Saco de algodão " + grams + "g";
    }

    private void addItem(String itemName, int amount) {
        if (itemName == null || itemName.isBlank() || amount <= 0) {
            return;
        }
        inventory.merge(itemName, amount, Integer::sum);
        if ("Livro de medicina".equals(itemName)) {
            medicineBooksAcquired = Math.min(999, medicineBooksAcquired + amount);
            if (medicineBookBonus >= 1) {
                medicineBooksAvailableForIntelligence = Math.min(999,
                        medicineBooksAvailableForIntelligence + amount);
            }
        }
        updateInventoryDisplay();
        refreshEquipmentPanel();
    }

    private boolean hasItem(String itemName) {
        return inventory.getOrDefault(itemName, 0) > 0;
    }

    /** Soma as duas formas de papelão para qualquer receita ou melhoria. */
    private int getTotalCardboardMaterials() {
        return inventory.getOrDefault("Papelão", 0)
                + inventory.getOrDefault("Pedaços de papelão", 0);
    }

    private boolean hasCardboardMaterials(int amount) {
        return amount >= 0 && getTotalCardboardMaterials() >= amount;
    }

    /**
     * Consome primeiro os pedaços separados e completa com papelão comum, se
     * necessário.
     */
    private void consumeCardboardMaterials(int amount) {
        if (amount <= 0 || !hasCardboardMaterials(amount))
            return;
        int pieces = Math.min(amount, inventory.getOrDefault("Pedaços de papelão", 0));
        if (pieces > 0)
            removeItem("Pedaços de papelão", pieces);
        int remaining = amount - pieces;
        if (remaining > 0)
            removeItem("Papelão", remaining);
    }

    private void removeItem(String itemName, int amount) {
        int current = inventory.getOrDefault(itemName, 0);
        if (amount <= 0 || current < amount) {
            return;
        }
        if (current == amount) {
            inventory.remove(itemName);
        } else {
            inventory.put(itemName, current - amount);
        }
        if ("Livro de medicina".equals(itemName) && medicineBookBonus >= 1) {
            int remainingToRemove = amount;
            int completedCopiesRemoved = Math.min(medicineBooksReadAndKept, remainingToRemove);
            medicineBooksReadAndKept -= completedCopiesRemoved;
            remainingToRemove -= completedCopiesRemoved;
            if (remainingToRemove > 0) {
                medicineBooksAvailableForIntelligence = Math.max(0,
                        medicineBooksAvailableForIntelligence - remainingToRemove);
            }
        }
        updateInventoryDisplay();
        if (!hasItem(equippedWeapon) && !"Soco".equals(equippedWeapon)) {
            equippedWeapon = "Soco";
        }
        if (isCardboardArmorItem(itemName) && !hasItem(itemName)
                && itemName.equals(equippedArmor)) {
            equippedArmor = "";
        }
        if (("Escudo de papelão".equals(itemName) || "Escudo aprimorado".equals(itemName))
                && !hasItem(itemName) && itemName.equals(equippedShield)) {
            equippedShield = "";
            shieldDefendingThisTurn = false;
        }
        refreshEquipmentPanel();
    }

    /** Abre o inventário como uma HUD central, independente dos botões de ação. */
    private void openInventoryHud(boolean openedDuringCombat) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner);
        dialog.setUndecorated(true);
        dialog.setModalityType(Dialog.ModalityType.APPLICATION_MODAL);

        boolean combatContext = openedDuringCombat || inCombat;
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(TERMINAL_BLACK);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(TERMINAL_GREEN, 2),
                BorderFactory.createEmptyBorder(12, 14, 14, 14)));

        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        JLabel title = sectionHeading("> INVENTÁRIO DO JOGADOR");
        title.setFont(rpgFont(18, Font.BOLD));
        header.add(title, BorderLayout.CENTER);
        JButton close = createButton("X", 16);
        close.setPreferredSize(new Dimension(42, 38));
        close.addActionListener(event -> dialog.dispose());
        header.add(close, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);

        Rectangle usableScreen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int dialogWidth = Math.max(320, Math.min(960, usableScreen.width - 32));
        int dialogHeight = Math.max(360, Math.min(720, usableScreen.height - 48));
        int columns = dialogWidth >= 760 ? 2 : 1;
        GridLayout inventoryGrid = new GridLayout(0, columns, 8, 8);
        JPanel itemList = new JPanel(inventoryGrid);
        itemList.setOpaque(false);
        int visibleItems = 0;
        if (inventory.isEmpty()) {
            itemList.add(createOptionNotice("Seu inventário está vazio.", DIM_GREEN, 2));
        } else {
            for (Map.Entry<String, Integer> entry : inventory.entrySet()) {
                if (combatContext && !isCombatHelpfulInventoryItem(entry.getKey()))
                    continue;
                itemList.add(createInventoryRow(dialog, entry.getKey(), entry.getValue(), combatContext));
                visibleItems++;
            }
            if (combatContext && visibleItems == 0) {
                itemList.add(createOptionNotice(
                        "Nenhum item do inventário pode ajudar nesta luta no momento.", DIM_GREEN, 2));
            }
        }
        JScrollPane scroll = new JScrollPane(itemList,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createLineBorder(DIM_GREEN, 1));
        scroll.getViewport().setBackground(TERMINAL_BLACK);
        styleTerminalScrollBar(scroll);
        root.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setOpaque(false);
        JLabel note = new JLabel("Itens passivos e materiais aparecem sem botão de uso.");
        note.setFont(rpgFont(11, Font.PLAIN));
        note.setForeground(DIM_GREEN);
        footer.add(note, BorderLayout.CENTER);
        JButton back = createButton("> VOLTAR", 12);
        back.addActionListener(event -> dialog.dispose());
        footer.add(back, BorderLayout.EAST);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setMinimumSize(new Dimension(320, 360));
        dialog.setSize(dialogWidth, dialogHeight);
        dialog.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                int nextColumns = dialog.getWidth() >= 760 ? 2 : 1;
                if (inventoryGrid.getColumns() != nextColumns) {
                    inventoryGrid.setColumns(nextColumns);
                    itemList.revalidate();
                    itemList.repaint();
                }
            }
        });
        dialog.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent event) {
                // A lista sempre começa pelo primeiro item, mesmo quando os cartões
                // ajustam a altura após a janela calcular o tamanho definitivo.
                SwingUtilities.invokeLater(() -> scroll.getVerticalScrollBar().setValue(0));
            }
        });
        dialog.setLocationRelativeTo(owner == null ? this : owner);
        dialog.setVisible(true);
    }

    private boolean isCombatHelpfulInventoryItem(String itemName) {
        if (!inCombat || enemyTurnPending || robotTurnPending || combatInputLocked || gameOver
                || itemName == null || itemName.isBlank() || !hasItem(itemName))
            return false;
        if ("Laranjas".equals(itemName))
            return currentEnergy < getMaxEnergy();
        if ("Desinfetante".equals(itemName))
            return currentInfection > 0;
        if ("Bandagem".equals(itemName))
            return currentHp < getMaxHp();
        if (isOrangeJuiceItem(itemName))
            return currentEnergy < getMaxEnergy();
        if ("Latinha de comida lacrada".equals(itemName))
            return true; // Também aumenta temporariamente a energia máxima.
        if ("Avião de papel".equals(itemName))
            return inCombat && enemyDistractedTurns <= 0 && gooEnemyHp > 0;
        return false;
    }

    private JPanel createInventoryRow(JDialog dialog, String itemName,
            int quantity, boolean openedDuringCombat) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(true);
        row.setBackground(new Color(7, 16, 9));
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DIM_GREEN, 1),
                BorderFactory.createEmptyBorder(9, 10, 9, 10)));

        String info = "Garrafa de álcool 200g".equals(itemName)
                ? "Álcool  [" + quantity + "ml]"
                : "Saco de algodão 500g".equals(itemName) ? formatCottonWeight(quantity)
                        : itemName + (quantity > 1 ? "  x" + quantity : "");
        JLabel name = new JLabel(info);
        name.setFont(rpgFont(13, Font.BOLD));
        name.setForeground(TERMINAL_GREEN);
        row.add(name, BorderLayout.NORTH);

        String description = inventoryDescription(itemName);
        JTextArea detail = new JTextArea(description);
        detail.setFont(rpgFont(10, Font.PLAIN));
        detail.setForeground(DIM_GREEN);
        detail.setBackground(row.getBackground());
        detail.setEditable(false);
        detail.setFocusable(false);
        detail.setLineWrap(true);
        detail.setWrapStyleWord(true);
        detail.setOpaque(false);
        detail.setBorder(BorderFactory.createEmptyBorder(3, 0, 0, 0));
        detail.setRows(calculateWrappedRows(description, detail.getFontMetrics(detail.getFont()), 320));
        row.add(detail, BorderLayout.CENTER);

        JPanel actionPanel = new JPanel();
        actionPanel.setOpaque(false);
        actionPanel.setLayout(new BoxLayout(actionPanel, BoxLayout.Y_AXIS));
        boolean canUseDuringCurrentCombatState = !openedDuringCombat
                || (!enemyTurnPending && !combatInputLocked);
        if ("Livro de medicina".equals(itemName)
                && currentRoom == 1 && baseUnlocked && !inCombat) {
            if (medicineBookBonus < 1) {
                int stage = medicineBookHalfProgress ? 1 : 0;
                if (stage == 0 || canReadSecondMedicineBookCopy(quantity)) {
                    int cost = medicineBookEnergyCost(stage);
                    addInventoryAction(actionPanel, "LER LIVRO  [" + cost + " ENERGIA]",
                            () -> useMedicineBook(dialog, false), currentEnergy > cost,
                            "É necessário ter mais de " + cost + " de energia.");
                }
            } else {
                addInventoryAction(actionPanel, "SEPARAR AS PÁGINAS  [1d8]",
                        this::separateMedicineBookPages, true, "Retira as páginas e consome este exemplar.");
            }
        } else if ("Laranjas".equals(itemName)) {
            addInventoryAction(actionPanel, "COMER", () -> useOrange(dialog, openedDuringCombat),
                    canUseDuringCurrentCombatState, "Aguarde seu próximo turno para usar um item.");
        } else if ("Desinfetante".equals(itemName)) {
            addInventoryAction(actionPanel, "USAR DESINFETANTE",
                    () -> useDisinfectant(dialog, openedDuringCombat),
                    canUseDuringCurrentCombatState && currentInfection > 0,
                    "Você não possui infecção para remover ou precisa aguardar seu turno.");
        } else if ("Bandagem".equals(itemName)) {
            addInventoryAction(actionPanel, "USAR BANDAGEM  [+8 HP]",
                    () -> useBandage(dialog, openedDuringCombat),
                    canUseDuringCurrentCombatState && currentHp < getMaxHp(),
                    "Você já está com HP máximo ou precisa aguardar seu turno.");
        } else if (isOrangeJuiceItem(itemName)) {
            addInventoryAction(actionPanel, "BEBER",
                    () -> useOrangeJuice(dialog, openedDuringCombat, itemName),
                    canUseDuringCurrentCombatState, "Aguarde seu próximo turno para usar um item.");
        } else if ("Avião de papel".equals(itemName)) {
            addInventoryAction(actionPanel, "USAR AVIÃO DE PAPEL",
                    () -> usePaperAirplane(dialog, openedDuringCombat),
                    openedDuringCombat && inCombat && canUseDuringCurrentCombatState
                            && enemyDistractedTurns <= 0 && gooEnemyHp > 0,
                    "Só pode ser usado no seu turno e enquanto o inimigo não estiver distraído.");
        } else if ("Latinha de comida lacrada".equals(itemName)) {
            addInventoryAction(actionPanel, "ABRIR E CONSUMIR",
                    () -> useCannedFood(dialog, openedDuringCombat),
                    canUseDuringCurrentCombatState, "Aguarde seu próximo turno para usar um item.");
        } else if ("Cartão de acesso nível 2".equals(itemName)
                && currentRoom == 1 && !doorUnlocked && !inCombat) {
            addInventoryAction(actionPanel, "USAR CARTÃO", () -> useAccessCard(dialog), true, "");
        }
        if (actionPanel.getComponentCount() > 0) {
            actionPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.add(actionPanel, BorderLayout.SOUTH);
        }
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        updateInventoryRowHeight(row, detail, description);

        // Recalcula a altura se a janela do inventário mudar de largura.
        row.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                int availableWidth = Math.max(150, row.getWidth() - 24);
                int requiredRows = calculateWrappedRows(
                        description, detail.getFontMetrics(detail.getFont()), availableWidth);
                if (detail.getRows() != requiredRows) {
                    detail.setRows(requiredRows);
                    updateInventoryRowHeight(row, detail, description);
                    row.revalidate();
                    row.repaint();
                    if (row.getParent() != null) {
                        row.getParent().revalidate();
                    }
                }
            }
        });
        return row;
    }

    private void addInventoryAction(JPanel panel, String label, Runnable action,
            boolean enabled, String tooltip) {
        JButton button = createButton("> " + label, 11);
        button.setEnabled(enabled);
        if (tooltip != null && !tooltip.isBlank()) button.setToolTipText(tooltip);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, button.getPreferredSize().height));
        button.addActionListener(event -> action.run());
        panel.add(button);
        panel.add(Box.createVerticalStrut(4));
    }

    /**
     * Calcula quantas linhas a descrição precisa ocupar, sem reduzir a fonte.
     * A largura é medida em pixels usando a própria fonte do componente.
     */
    private int calculateWrappedRows(String text, java.awt.FontMetrics metrics, int availableWidth) {
        int width = Math.max(120, availableWidth);
        int lines = 1;
        int currentLineWidth = 0;
        for (String word : text.split("\\s+")) {
            int wordWidth = metrics.stringWidth(word);
            int separatorWidth = currentLineWidth == 0 ? 0 : metrics.charWidth(' ');
            if (currentLineWidth > 0 && currentLineWidth + separatorWidth + wordWidth > width) {
                lines++;
                currentLineWidth = wordWidth;
            } else {
                currentLineWidth += separatorWidth + wordWidth;
            }
        }
        return Math.max(1, lines);
    }

    /** Expande o cartão de item conforme a altura real da descrição. */
    private void updateInventoryRowHeight(JPanel row, JTextArea detail, String description) {
        int availableWidth = row.getWidth() > 0 ? Math.max(150, row.getWidth() - 24) : 320;
        int rows = calculateWrappedRows(description,
                detail.getFontMetrics(detail.getFont()), availableWidth);
        if (detail.getRows() != rows) {
            detail.setRows(rows);
        }
        Dimension preferred = row.getPreferredSize();
        int requiredHeight = Math.max(58, preferred.height + 4);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, requiredHeight));
    }

    private String inventoryDescription(String itemName) {
        if (isOrangeJuiceItem(itemName))
            return describeOrangeJuice(itemName);
        switch (itemName) {
            case "Laranjas":
                return "Comida improvisada. Recupera 5 de energia ao comer; em combate, consumir ocupa seu turno.";
            case "Lanterna":
                return "Uma lanterna portátil. Pode ajudar a enxergar áreas sem iluminação.";
            case "Livro de medicina":
                if (medicineBookBonus >= 1)
                    return "O estudo já garantiu +1 permanente em Medicina. Não é possível reler livros para ganhar Inteligência; este exemplar pode ser desmontado para obter 1d8 páginas.";
                if (medicineBookHalfProgress)
                    return "Segundo livro: exige 5 leituras de 10 de energia cada. Progresso: "
                            + medicineBookReadProgress + "/5. Ao concluir, você completa o ponto inteiro de Medicina.";
                return "Primeiro livro: exige 3 leituras de 9 de energia cada. Progresso: "
                        + medicineBookReadProgress + "/3. Ao concluir, você recebe 50% do progresso necessário para +1 em Medicina.";
            case "Papéis":
                return "Folhas e anotações que podem servir como material para algumas receitas.";
            case "Avião de papel":
                return "Um avião de papel improvisado. Durante uma luta, pode distrair o inimigo por um turno. O teste usa 1d20 + Pontaria.";
            case "Papelão":
                return "Papelão solto, útil para manipular a gosma ou improvisar proteções simples.";
            case "Pedaços de papelão":
                return "Pedaços separados das caixas. Podem ser usados em crafts e estruturas improvisadas.";
            case "Cacos de plástico":
                return "Fragmentos rígidos da cápsula. Podem ajudar a retirar gosma ou improvisar ferramentas.";
            case "Faca":
                return "Uma faca de laboratório. Arma de combate que causa 1d7 de dano, além do bônus de Força.";
            case "Chave de fenda":
                return "Uma ferramenta antiga que você usava para concertar as coisas nesse laboratorio. Causa 1d5 de dano, além do bônus de Força.";
            case "Mini robô":
                return "É um objeto que deixaram junto com você na hora de acordar, talvez você possa usar para sua propria vantagem. O robô pode atacar, retirar látex do seu corpo e, após aprimoramentos, utilizar itens.";
            case "Canivete":
                return "Um canivete simples. Arma de combate que causa 1d6 de dano, além do bônus de Força.";
            case "Bastão de choque":
                return "Um bastão elétrico. Arma de combate que causa 1d8 de dano, além do bônus de Força.";
            case "Seringa de látex":
                return "Uma seringa suspeita, carregada com látex. Pode ser usada para ameaçar humanos, caso ainda encontre algum.";
            case "Saco de algodão 500g":
                return "Cada saco contém 500g de algodão. O total aparece somado no inventário; quando usado como travesseiro, garante +3 de energia ao dormir.";
            case "Latinha de comida lacrada":
                return "Ao abrir e consumir, recupera 14 de energia e concede +3 de energia máxima pelos próximos 3 dias.";
            case "Peso de academia":
                return "Pode ser usado somente na base e não quebra. Cada treino gasta energia e contribui para aumentar a energia máxima: a cada 3 pontos ganhos, o próximo ciclo exige mais um uso e custa +1 de energia por sessão. Ao acumular 10 pontos de energia máxima pelo treino, concede +1 de Força permanente uma única vez.";
            case "Computador":
                return "Um computador reserva encontrado no armazém depois que o primeiro foi destruído. Você ainda precisa levá-lo até sua base.";
            case "Chip de computador básico":
                return "Algo provavelmente era usado para programar máquinas pequenas e únicas desse lugar.";
            case "Placa de ferro":
                return "Um material resistente, provavelmente usado para vários experimentos diferentes nesse lugar.";
            case "Pedaço de metal":
                return "Um fragmento de metal irregular recuperado de dentro de uma criatura. Pode ser útil em trabalhos futuros.";
            case "Computador de laboratório":
                return baseComputerConnected
                        ? "Computador conectado e funcionando na sua base. Permite acessar os arquivos e o treinamento do laboratório."
                        : "Um computador retirado do laboratório e levado até sua base. Precisa ser conectado antes de ser utilizado.";
            case "Cartão de acesso nível 2":
                return "Um cartão que tem acesso a poucas salas, mas ainda pode ser útil dependendo do setor a qual você está.";
            case "Pano limpo":
                return "Um pano usado para limpar as coisas utilizadas em testes. Também pode servir no preparo de desinfetante.";
            case "Pedaços de tecido":
                return "Pedaços de roupas e panos rasgados. Dois pedaços podem substituir um pano limpo no preparo de desinfetante.";
            case "Grampos de metal":
                return "Provavelmente seguraram muitas páginas antes de acabar nas caixas. Podem ajudar a improvisar um lockpick.";
            case "Garrafa de álcool 200g":
                return "Álcool de laboratório. O Cientista consegue utilizar 50ml para preparar desinfetante.";
            case "Desinfetante":
                return "Muito útil! Ajuda a retardar a infecção e é uma das poucas formas de removê-la. Quanto mais avançada a infecção, menor é o efeito. Autocontrole e Medicina melhoram o resultado.";
            case "Bandagem":
                return "Uma bandagem limpa para tratar ferimentos. Pode ser usada durante o combate para recuperar até 8 HP.";
            case "Lockpick improvisado":
                return "Uma ferramenta frágil feita de plástico ou metal. Pode tentar abrir algumas portas ou caixas, mas o uso errado pode machucar você.";
            case "Armadura improvisada":
                return "Uma proteção de papelão. Concede +2 HP e absorve até 15 pontos de infecção antes de ficar inutilizável. Quebra após você receber 2 de dano físico no total.";
            case "Peitoral de papelão":
                return "Um peitoral feito com várias camadas de papelão. Concede +2 HP máximo, absorve até 5 de dano físico antes de quebrar e também absorve até " + CARDBOARD_CHESTPLATE_INFECTION_CAPACITY + "% de infecção.";
            case "Escudo de papelão":
                return "Isso pode servir por um breve período de tempo, é melhor ter do que não ter... Ao defender, bloqueia até 6 de dano físico ou absorve até 20% de infecção antes de quebrar.";
            case "Escudo aprimorado":
                return "Escudo de papelão reforçado com placas de ferro. Ao defender, absorve até 12 de dano físico e 35% de infecção. Se acumular 35% de látex, fica inutilizável até ser limpo na base. Dano físico acumulado: "
                        + improvedShieldPhysicalDamageTaken + "/" + IRON_SHIELD_PHYSICAL_CAPACITY
                        + "; látex: " + improvedShieldInfectionAbsorbed + "/"
                        + IRON_SHIELD_INFECTION_CAPACITY + "%.";
            case "Cama de algodão":
                return "Melhor que apenas um simples travesseiro... Ao dormir nela, a energia recuperada pelo dado recebe multiplicador de 1,2x e +2 adicionais; também recupera +2 HP.";
            case "Recipiente":
                return "Um frasco de vidro vazio, adequado para misturar e guardar uma pequena quantidade de suco.";
            default:
                return "Item armazenado.";
        }
    }

    private void useMedicineBook(JDialog dialog, boolean openedDuringCombat) {
        if (!hasItem("Livro de medicina") || currentRoom != 1 || !baseUnlocked || inCombat)
            return;
        if (dialog != null) dialog.dispose();

        boolean studyingMedicine = medicineBookBonus < 1;
        if (!studyingMedicine) {
            setStory("BASE // LIVRO DE MEDICINA",
                    "Você já concluiu os dois livros de Medicina. Não é possível relê-los para ganhar Inteligência; você ainda pode separar as páginas.");
            rebuildRoomOptions();
            return;
        }

        int stage = medicineBookHalfProgress ? 1 : 0;
        if (studyingMedicine && stage == 1
                && !canReadSecondMedicineBookCopy(inventory.getOrDefault("Livro de medicina", 0))) {
            setStory("BASE // LIVRO DE MEDICINA",
                    "Você já estudou uma cópia por inteiro e recebeu 50% do progresso. "
                            + "É necessário encontrar uma segunda cópia antes de continuar.");
            addEvent("LIVRO DE MEDICINA // Segunda etapa bloqueada: outra cópia ainda não foi encontrada.");
            rebuildRoomOptions();
            return;
        }

        int energyCost = medicineBookEnergyCost(stage);
        int requiredReads = medicineBookReadsRequired(stage);
        String bookDescription = (stage == 0 ? "primeiro" : "segundo") + " Livro de medicina";
        if (energyCost <= 0 || requiredReads <= 0
                || !spendEnergy(energyCost, "ler o " + bookDescription))
            return;

        medicineBookReadProgress++;
        String result;
        if (medicineBookReadProgress >= requiredReads) {
            medicineBookReadProgress = 0;
            if (studyingMedicine) {
                boolean alreadyHasHalfProgress = medicineBookHalfProgress;
                boolean completedFirstHalf = !alreadyHasHalfProgress;
                medicineBookBonus = medicineBookBonusAfterCompletedCopy(
                        medicineBookBonus, alreadyHasHalfProgress);
                medicineBookHalfProgress = completedFirstHalf;
                if (completedFirstHalf) {
                    result = "Você termina de estudar este livro. O conhecimento adquirido representa **50% do progresso** necessário para melhorar Medicina. "
                            + "Você precisará encontrar outro Livro de medicina e estudá-lo por inteiro para receber **+1 ponto**.";
                    addEvent("LIVRO DE MEDICINA // Primeira cópia concluída: progresso de 50% para +1 Medicina.");
                } else {
                    medicineBookHalfProgress = false;
                    // As duas primeiras cópias foram concluídas e permanecem no inventário.
                    // As cópias acima dessas duas ficam disponíveis para o progresso de Inteligência.
                    int booksInInventory = inventory.getOrDefault("Livro de medicina", 0);
                    medicineBooksReadAndKept = Math.min(2, booksInInventory);
                    medicineBooksAvailableForIntelligence = Math.max(0,
                            booksInInventory - medicineBooksReadAndKept);
                    result = "Você termina de estudar o segundo livro. Somando o conhecimento das duas cópias, "
                            + "sua perícia Medicina aumenta em **+1 ponto permanente**. "
                            + "A partir de agora, todos os exemplares podem ser desmontados para recuperar páginas, "
                            + "e livros adicionais ainda não lidos podem contribuir para +1 de Inteligência a cada 5 livros completos.";
                    addEvent("LIVRO DE MEDICINA // Segunda cópia concluída: Medicina +1 permanente; exemplares extras podem ser desmontados para obter páginas.");
                }
                registerCompletedBookForIntelligence("Livro de medicina");
            } else {
                medicineBooksAvailableForIntelligence = Math.max(0,
                        medicineBooksAvailableForIntelligence - 1);
                medicineBooksReadAndKept = Math.min(
                        inventory.getOrDefault("Livro de medicina", 0), medicineBooksReadAndKept + 1);
                registerCompletedBookForIntelligence("Livro de medicina");
                result = "Você termina de ler mais um Livro de medicina. Este exemplar contribui para seu conhecimento geral. "
                        + "Progresso de Inteligência: **" + intelligenceBooksRead + "/5 livros completos**. "
                        + "O livro continua no inventário e ainda pode ter suas páginas separadas.";
                addEvent("LEITURA // Livro de medicina completo para Inteligência. Progresso: "
                        + intelligenceBooksRead + "/5.");
            }
        } else {
            String studyName = studyingMedicine
                    ? (stage == 0 ? "primeiro" : "segundo") + " livro"
                    : "livro adicional";
            result = "Você lê mais uma parte do " + studyName + " e aprende alguns procedimentos úteis. "
                    + "Progresso desta leitura: **" + medicineBookReadProgress
                    + "/" + requiredReads + "**. Ainda precisa ler mais "
                    + (requiredReads - medicineBookReadProgress) + " vez(es). "
                    + "Energia gasta nesta leitura: " + energyCost + ".";
            addEvent("LIVRO DE MEDICINA // " + studyName + ": "
                    + medicineBookReadProgress + "/" + requiredReads
                    + " leituras. Energia gasta: " + energyCost + ".");
        }
        refreshSkillSheet();
        updateStatusDisplay();
        updateInventoryDisplay();
        setStory("BASE // LIVRO DE MEDICINA", result);
        rebuildRoomOptions();
    }

    static int intelligenceBooksProgressAfterCompletedBook(int currentProgress) {
        return Math.min(5, Math.max(0, currentProgress) + 1);
    }

    static boolean shouldGrantIntelligenceBookBonus(int completedBooks, boolean alreadyGranted) {
        return !alreadyGranted && completedBooks >= 5;
    }

    private void registerCompletedBookForIntelligence(String bookName) {
        intelligenceBooksRead = intelligenceBooksProgressAfterCompletedBook(intelligenceBooksRead);
        if (shouldGrantIntelligenceBookBonus(intelligenceBooksRead, intelligenceBookBonusGranted)) {
            permanentStatBonuses.merge("Inteligência", 1, Integer::sum);
            intelligenceBookBonusGranted = true;
            addEvent("LEITURA // Você concluiu 5 livros. Inteligência recebe +1 permanente.");
        } else {
            addEvent("LEITURA // " + bookName + " concluído. Progresso para Inteligência: "
                    + intelligenceBooksRead + "/5 livros.");
        }
    }

    private void separateMedicineBookPages() {
        if (gameOver || inCombat || currentRoom != 1 || !baseUnlocked
                || medicineBookBonus < 1 || !hasItem("Livro de medicina"))
            return;
        int pages = rollDie(8);
        removeItem("Livro de medicina", 1);
        addItem("Papéis", pages);
        String result = "Você retira as páginas do livro, já que ele se tornou \"inútil\" de certa forma a você. "
                + "Você obtém **" + pages + " páginas** (1d8).";
        setStory("BASE // DESMONTAR LIVRO DE MEDICINA", result);
        addEvent("LIVRO DE MEDICINA // Exemplar desmontado após concluir o ponto de Medicina. 1d8 = "
                + pages + " páginas adicionadas como Papéis.");
        updateInventoryDisplay();
        rebuildRoomOptions();
    }

    private void useOrange(JDialog dialog, boolean openedDuringCombat) {
        if (!hasItem("Laranjas")) {
            return;
        }
        dialog.dispose();
        removeItem("Laranjas", 1);
        int before = currentEnergy;
        currentEnergy = clamp(currentEnergy + 5, 0, getMaxEnergy());
        int recovered = currentEnergy - before;
        updateStatusDisplay();
        String result = "Você descasca a laranja e come alguns pedaços. Ela tem um gosto "
                + "meio artificial, mas mesmo assim é comida. Você recupera **" + recovered
                + " de energia**.";
        setStory("INVENTÁRIO // LARANJA", result);
        addEvent("INVENTÁRIO // Laranja consumida. Energia recuperada: **" + recovered + "**.");
        if (openedDuringCombat && inCombat) {
            finishPlayerTurn();
        } else {
            rebuildRoomOptions();
        }
    }

    private void useBandage(JDialog dialog, boolean openedDuringCombat) {
        if (!hasItem("Bandagem") || currentHp >= getMaxHp()) return;
        dialog.dispose();
        removeItem("Bandagem", 1);
        int before = currentHp;
        currentHp = Math.min(getMaxHp(), currentHp + 8);
        int recovered = currentHp - before;
        updateStatusDisplay();
        String result = "Você limpa o ferimento e aplica a bandagem com cuidado. Você recupera **"
                + recovered + " HP**.";
        setStory("INVENTÁRIO // BANDAGEM", result);
        addEvent("INVENTÁRIO // Bandagem usada durante "
                + (openedDuringCombat ? "o combate" : "a exploração")
                + ". HP recuperado: **" + recovered + "/8**.");
        if (openedDuringCombat && inCombat) finishPlayerTurn();
        else rebuildRoomOptions();
    }

    private void useDisinfectant(JDialog dialog, boolean openedDuringCombat) {
        if (!hasItem("Desinfetante") || currentInfection <= 0) {
            return;
        }
        dialog.dispose();
        removeItem("Desinfetante", 1);
        int rate;
        if (currentInfection <= 50) {
            rate = 25;
        } else if (currentInfection <= 100) {
            rate = 15;
        } else {
            rate = 5;
        }
        int baseRemoval = (int) Math.ceil(currentInfection * rate / 100.0);
        int selfControl = getSkillValue("Autocontrole");
        int medicine = getSkillValue("Medicina");
        int totalRemoval = Math.min(currentInfection, baseRemoval + selfControl + medicine);
        currentInfection = Math.max(0, currentInfection - totalRemoval);
        if (currentInfection == 0)
            room5LatexInfectionCause = false;
        updateStatusDisplay();
        String result = "Você utiliza o desinfetante com cuidado. Ele remove **" + totalRemoval
                + "% de infecção** (" + rate + "% da infecção atual + Autocontrole "
                + selfControl + " + Medicina " + medicine + ").";
        setStory("INVENTÁRIO // DESINFETANTE", result);
        addEvent("INVENTÁRIO // Desinfetante usado: infecção -" + totalRemoval
                + "%. Base: " + rate + "% + Autocontrole (" + selfControl
                + ") + Medicina (" + medicine + ").");
        if (openedDuringCombat && inCombat) {
            finishPlayerTurn();
        } else {
            rebuildRoomOptions();
        }
    }

    private static final String[] ORANGE_JUICE_TYPES = {
            "Suco de laranja I", "Suco de laranja II", "Suco de laranja III",
            "Suco de laranja IV", "Suco de laranja V", "Suco de laranja VI"
    };

    private boolean isOrangeJuiceItem(String itemName) {
        if (itemName == null)
            return false;
        if ("Suco de laranja".equals(itemName))
            return true; // nome antigo, migrado ao carregar.
        for (String type : ORANGE_JUICE_TYPES)
            if (type.equals(itemName))
                return true;
        return false;
    }

    private String orangeJuiceTypeForRecovery(int recovery) {
        int tier = recovery <= 15 ? 0 : recovery - 15;
        return ORANGE_JUICE_TYPES[clamp(tier, 0, ORANGE_JUICE_TYPES.length - 1)];
    }

    private void addPreparedOrangeJuice(int recovery) {
        int exactRecovery = clamp(recovery, 14, 20);
        String type = orangeJuiceTypeForRecovery(exactRecovery);
        orangeJuiceRecoveryValues.computeIfAbsent(type, ignored -> new ArrayList<>()).add(exactRecovery);
        addItem(type, 1);
    }

    private void migrateLegacyOrangeJuiceInventory() {
        int legacyAmount = inventory.getOrDefault("Suco de laranja", 0);
        if (legacyAmount <= 0)
            return;
        inventory.remove("Suco de laranja");
        String migratedType = ORANGE_JUICE_TYPES[2];
        List<Integer> values = orangeJuiceRecoveryValues.computeIfAbsent(
                migratedType, ignored -> new ArrayList<>());
        int alreadyStored = values.size();
        for (int index = alreadyStored; index < alreadyStored + legacyAmount; index++)
            values.add(17);
        inventory.merge(migratedType, legacyAmount, Integer::sum);
    }

    private int peekOrangeJuiceRecovery(String itemName) {
        List<Integer> values = orangeJuiceRecoveryValues.get(itemName);
        if (values != null && !values.isEmpty())
            return values.get(0);
        if (ORANGE_JUICE_TYPES[0].equals(itemName))
            return 14;
        if (ORANGE_JUICE_TYPES[1].equals(itemName))
            return 16;
        if (ORANGE_JUICE_TYPES[2].equals(itemName))
            return 17;
        if (ORANGE_JUICE_TYPES[3].equals(itemName))
            return 18;
        if (ORANGE_JUICE_TYPES[4].equals(itemName))
            return 19;
        return 20;
    }

    private int takeOrangeJuiceRecovery(String itemName) {
        List<Integer> values = orangeJuiceRecoveryValues.get(itemName);
        int recovery = peekOrangeJuiceRecovery(itemName);
        if (values != null && !values.isEmpty()) {
            values.remove(0);
            if (values.isEmpty())
                orangeJuiceRecoveryValues.remove(itemName);
        }
        return recovery;
    }

    private String describeOrangeJuice(String itemName) {
        List<Integer> values = orangeJuiceRecoveryValues.get(itemName);
        if (values == null || values.isEmpty()) {
            return "Suco preparado. Recupera " + peekOrangeJuiceRecovery(itemName) + " de energia.";
        }
        String stored = values.stream().map(String::valueOf)
                .collect(java.util.stream.Collectors.joining(", "));
        return "Suco preparado. Recuperação guardada em cada frasco, na ordem de consumo: "
                + stored + " de energia. Cada preparo mantém seu próprio resultado.";
    }

    private void useOrangeJuice(JDialog dialog, boolean openedDuringCombat, String itemName) {
        if (!isOrangeJuiceItem(itemName) || !hasItem(itemName))
            return;
        if (dialog != null)
            dialog.dispose();
        int recovery = takeOrangeJuiceRecovery(itemName);
        removeItem(itemName, 1);
        addItem("Recipiente", 1);
        int before = currentEnergy;
        currentEnergy = clamp(currentEnergy + recovery, 0, getMaxEnergy());
        int actual = currentEnergy - before;
        updateStatusDisplay();
        setStory("INVENTÁRIO // SUCO DE LARANJA", "Você bebe o suco improvisado. O sabor é estranho, "
                + "mas a mistura parece funcionar. Este frasco estava preparado para recuperar **"
                + recovery + " de energia**. Você recuperou efetivamente **" + actual
                + "** e guardou o recipiente vazio para reutilizá-lo.");
        addEvent("INVENTÁRIO // " + itemName + " consumido. Recuperação guardada: " + recovery
                + ". Energia efetivamente recuperada: **" + actual + "**. O recipiente vazio voltou ao inventário.");
        if (openedDuringCombat && inCombat)
            finishPlayerTurn();
        else
            rebuildRoomOptions();
    }

    private void useCannedFood(JDialog dialog, boolean openedDuringCombat) {
        if (!hasItem("Latinha de comida lacrada") || gameOver)
            return;
        if (openedDuringCombat && (!inCombat || enemyTurnPending || combatInputLocked))
            return;
        if (dialog != null)
            dialog.dispose();
        removeItem("Latinha de comida lacrada", 1);
        int beforeEnergy = currentEnergy;
        temporaryMaxEnergyBonus += 3;
        temporaryMaxEnergyBonusExpiresDay = Math.max(
                temporaryMaxEnergyBonusExpiresDay, currentDay + 3);
        currentEnergy = clamp(currentEnergy + 14, 0, getMaxEnergy());
        int recovered = currentEnergy - beforeEnergy;
        updateStatusDisplay();
        updateSituationDisplay();
        String result = "Você abre a latinha com cuidado e encontra comida ainda bem conservada. "
                + "Depois de comer, você recupera **" + recovered + " de energia** e sente seu corpo "
                + "mais disposto. Sua energia máxima recebe **+3 pelos próximos 3 dias**."
                + "\n\nA comida parece simples, mas é uma das melhores coisas que você encontrou aqui.";
        setStory("INVENTÁRIO // LATINHA DE COMIDA", result);
        addEvent("INVENTÁRIO // Latinha de comida consumida. Energia recuperada: " + recovered
                + "; energia máxima temporária +3 até o fim do Dia "
                + temporaryMaxEnergyBonusExpiresDay + ".");
        if (openedDuringCombat && inCombat)
            finishPlayerTurn();
        else
            rebuildRoomOptions();
    }

    static int normalizeGymEnergyGainPoints(int energyGainPoints) {
        // Progressão sem teto de jogo; o limite restante é o tipo numérico int.
        return Math.max(0, energyGainPoints);
    }

    static int gymWeightEnergyCost(int energyGainPoints) {
        return 6 + normalizeGymEnergyGainPoints(energyGainPoints) / 3;
    }

    static int gymMaxHpBonus(int energyGainPoints) {
        return normalizeGymEnergyGainPoints(energyGainPoints) / 3;
    }

    static boolean isGymTrainingBlocked(int blockedDay, int currentDay) {
        return blockedDay > 0 && blockedDay == currentDay;
    }

    static int nextGymRecoveryBlockedDay(int currentDay, int usesToday) {
        return usesToday >= 2 ? currentDay + 1 : 0;
    }

    static String gymRecoveryMessage() {
        return "Você olha ao peso, seus músculos ainda dói um pouco do treino do dia de ontem, "
                + "melhor deixar para amanhã continuar treinando, por enquanto e melhor gastar essa energia em outras coisas";
    }

    static int gymWeightUsesRequired(int energyGainPoints) {
        return 1 + normalizeGymEnergyGainPoints(energyGainPoints) / 3;
    }

    static boolean shouldGrantGymStrengthBonus(int energyGainPoints, boolean alreadyGranted) {
        return !alreadyGranted && energyGainPoints >= 10;
    }

    private void useGymWeight(JDialog dialog) {
        if (currentRoom != 1 || !baseUnlocked || inCombat || gameOver
                || !hasItem("Peso de academia"))
            return;
        if (dialog != null)
            dialog.dispose();
        if (isGymTrainingBlocked(gymRecoveryBlockedDay, currentDay)) {
            setStory("BASE // DESCANSO DO TREINO", gymRecoveryMessage());
            addEvent("TREINO // O peso de academia foi deixado de lado para recuperação muscular neste dia.");
            rebuildRoomOptions();
            return;
        }
        if (gymTrainingTrackedDay != currentDay) {
            gymTrainingTrackedDay = currentDay;
            gymTrainingUsesToday = 0;
        }
        int energyCost = gymWeightEnergyCost(gymEnergyGainPoints);
        int requiredUses = gymWeightUsesRequired(gymEnergyGainPoints);
        if (!spendEnergy(energyCost, "treinar com o peso de academia"))
            return;
        gymTrainingUsesToday++;
        if (gymTrainingUsesToday >= 2) {
            gymRecoveryBlockedDay = Math.max(gymRecoveryBlockedDay,
                    nextGymRecoveryBlockedDay(currentDay, gymTrainingUsesToday));
        }
        gymTrainingUsesProgress++;
        String result;
        if (gymTrainingUsesProgress >= requiredUses) {
            gymTrainingUsesProgress = 0;
            gymEnergyGainPoints++;
            permanentMaxEnergyBonus++;
            boolean forceGrantedNow = shouldGrantGymStrengthBonus(
                    gymEnergyGainPoints, gymStrengthBonusGranted);
            if (forceGrantedNow) {
                permanentStatBonuses.merge("Força", 1, Integer::sum);
                gymStrengthBonusGranted = true;
            }
            result = "Você conclui o ciclo de treino com o peso de academia. "
                    + "Sua **energia máxima aumenta em +1** (total obtido com o peso: **"
                    + gymEnergyGainPoints + " pontos**). O equipamento permanece intacto.";
            if (gymEnergyGainPoints % 3 == 0) {
                result += " Seu **HP máximo também aumenta em +1** pelo progresso acumulado no treino.";
            }
            if (forceGrantedNow)
                result += " Como você já acumulou 10 pontos de energia máxima com o treino, "
                        + "sua **Força aumenta em +1 permanentemente**. Este bônus só é concedido uma vez.";
            addEvent("TREINO // Ciclo concluído. Energia máxima +1; total acumulado: "
                    + gymEnergyGainPoints + "." + (forceGrantedNow ? " Força +1 permanente." : ""));
        } else {
            result = "Você continua o treino com o peso de academia. Ainda precisa completar **"
                    + gymTrainingUsesProgress + "/" + requiredUses + " usos** neste ciclo para ganhar +1 de energia máxima. "
                    + "Custo por uso neste ciclo: **" + energyCost + " de energia**. "
                    + "Energia máxima já obtida com o peso: **" + gymEnergyGainPoints + "**.";
            addEvent("TREINO // Sessão registrada: " + gymTrainingUsesProgress + "/"
                    + requiredUses + ". Energia gasta: " + energyCost + ".");
        }
        refreshSkillSheet();
        updateStatusDisplay();
        updateSituationDisplay();
        setStory("BASE // TREINO COM PESO", result);
        updateInventoryDisplay();
        rebuildRoomOptions();
    }

    private void usePaperAirplane(JDialog dialog, boolean openedDuringCombat) {
        if (!openedDuringCombat || !inCombat || !hasItem("Avião de papel")
                || enemyTurnPending || combatInputLocked || gameOver) {
            return;
        }
        dialog.dispose();
        removeItem("Avião de papel", 1);
        String opening = "Você pega o seu avião de papel e taca para o outro lado da sala, tentando distrair a criatura";
        int die = rollDie(20);
        int precision = getSkillValue("Pontaria");
        int penalty = isKnightCombat() && knightPrecisionAgilityPenalty ? 1 : 0;
        int total = die + precision - penalty;
        int minimum = isKnightCombat() ? 12 : 6;
        boolean success = total >= minimum;
        String result = success
                ? "A criatura acompanha o avião com o olhar e se distrai, perdendo o próximo turno."
                : "A criatura não se distrai com o avião e continua focada em você.";
        if (success)
            enemyDistractedTurns = 1;
        setStory("COMBATE // AVIÃO DE PAPEL", opening + "\n\n" + result);
        addEvent("COMBATE // Avião de papel: 1d20 (" + die + ") + Pontaria (" + precision + ")"
                + (penalty > 0 ? " - penalidade do látex (1)" : "")
                + " = **" + total + "**. Mínimo: **" + minimum + "**. "
                + (success ? "Sucesso: inimigo perde 1 turno." : "Falha: o inimigo não foi distraído."));
        lastDamageSummary = success ? "Inimigo distraído; perdeu o próximo turno."
                : "Tentativa de distração falhou.";
        finishPlayerTurn();
    }

    private void useAccessCard(JDialog dialog) {
        if (!hasItem("Cartão de acesso nível 2") || currentRoom != 1 || inCombat || doorUnlocked) {
            return;
        }
        dialog.dispose();
        removeItem("Cartão de acesso nível 2", 1);
        doorUnlocked = true;
        String opening = "Você se lembra que tem um cartão de acesso. Ao olhar seu bolso, "
                + "ele ainda está lá. Talvez eles tenham sido burros o bastante para não "
                + "removê-lo? De qualquer forma, ao passar o cartão na porta, ela se abre "
                + "para a próxima sala.";
        addEvent("INVENTÁRIO // Cartão de acesso nível 2 utilizado e consumido.");
        enterSecondRoom(true, opening);
    }

    /**
     * A ficha inicial já contém a fórmula base de HP. Cada ponto de Resistência
     * adquirido durante a campanha acrescenta mais 2 ao máximo; recompensas
     * permanentes e bônus de armadura continuam sendo aplicados separadamente.
     */
    private int getMaxHp() {
        int resistanceUpgrades = permanentStatBonuses.getOrDefault("Resistência", 0);
        return character.maxHp + Math.max(0, resistanceUpgrades) * 2
                + permanentMaxHpBonus + gymMaxHpBonus(gymEnergyGainPoints)
                + (improvisedArmorActive ? 2 : 0);
    }

    /**
     * A ficha inicial já inclui 6 + (Resistência * 3) + Destreza + bônus da
     * progressão. Aqui entram somente os pontos de atributo ganhos depois que
     * a campanha começou, além das recompensas permanentes/temporárias.
     */
    private int getMaxEnergy() {
        int resistanceUpgrades = permanentStatBonuses.getOrDefault("Resistência", 0);
        int dexterityUpgrades = permanentStatBonuses.getOrDefault("Destreza", 0);
        return character.maxEnergy + Math.max(0, resistanceUpgrades) * 3
                + Math.max(0, dexterityUpgrades) + permanentMaxEnergyBonus
                + temporaryMaxEnergyBonus;
    }

    /**
     * Trauma Atrasado adianta a linha de progressão em 14 dias a partir do dia 14.
     */
    private int getProgressionDay() {
        return hasTrauma("Atrasado") && currentDay >= 14 ? currentDay + 14 : currentDay;
    }

    /**
     * A ficha inicial já inclui 100 + (Autocontrole * 5) + (Resistência * 2).
     * Aprimoramentos feitos durante a campanha acrescentam apenas a diferença,
     * evitando contar novamente os atributos originais da criação.
     */
    private int getMaxInfection() {
        int selfControlUpgrades = permanentSkillBonuses.getOrDefault("Autocontrole", 0);
        int resistanceUpgrades = permanentStatBonuses.getOrDefault("Resistência", 0);
        return character.maxInfection + Math.max(0, selfControlUpgrades) * 5
                + Math.max(0, resistanceUpgrades) * 2;
    }

    private String grantKnightVictoryBonus() {
        if (knightVictoryBonusGranted)
            return "";
        knightVictoryBonusGranted = true;
        permanentMaxHpBonus += 1;
        permanentMaxEnergyBonus += 2;
        currentHp = clamp(currentHp + 1, 0, getMaxHp());
        currentEnergy = clamp(currentEnergy + 2, 0, getMaxEnergy());
        updateStatusDisplay();
        updateSituationDisplay();
        String reward = "\n\n**RECOMPENSA PERMANENTE:** seu corpo ficou mais resistente após o confronto. "
                + "HP máximo **+1** e energia máxima **+2**. Você também recuperou 1 HP e 2 de energia.";
        addEvent("RECOMPENSA // Após superar o Knight: HP máximo permanente +1; energia máxima permanente +2. "
                + "Também recuperou 1 HP e 2 de energia.");
        return reward;
    }

    private void updateStatusDisplay() {
        int maxHp = getMaxHp();
        hpValue.setText(currentHp + " / " + maxHp);
        energyValue.setText(currentEnergy + " / " + getMaxEnergy());
        infectionValue.setText(currentInfection + " / " + getMaxInfection());
        hpBar.setValue(percent(currentHp, maxHp));
        energyBar.setValue(percent(currentEnergy, getMaxEnergy()));
        infectionBar.setValue(percent(currentInfection, getMaxInfection()));

    }

    private int percent(int value, int maximum) {
        if (maximum <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(100, (int) Math.round(value * 100.0 / maximum)));
    }

    private void appendStorySection(String heading, String body) {
        String section = "**" + (heading == null ? "" : heading) + "**\n" + (body == null ? "" : body);
        String combined = currentStoryBody == null || currentStoryBody.isBlank()
                ? section
                : currentStoryBody + "\n\n" + section;
        setStory(currentStoryTitle, combined);
    }

    private void setStory(String title, String body) {
        if (activeCampaignStoryOverride != null) {
            activeCampaignOriginalStoryBodies.add(body == null ? "" : body);
            body = activeCampaignStoryOverride;
        }
        currentStoryTitle = title == null ? "" : title;
        currentStoryBody = body == null ? "" : body;
        if (storyText == null) {
            return;
        }
        StyledDocument document = storyText.getStyledDocument();
        try {
            document.remove(0, document.getLength());
            SimpleAttributeSet heading = new SimpleAttributeSet();
            StyleConstants.setBold(heading, true);
            StyleConstants.setForeground(heading, TERMINAL_GREEN);
            StyleConstants.setFontFamily(heading, "Monospaced");
            StyleConstants.setFontSize(heading, Math.round(15 * FONT_SCALE));
            document.insertString(document.getLength(), title + "\n\n", heading);
            appendMarkedText(document, body, TERMINAL_GREEN, Math.round(14 * FONT_SCALE));
        } catch (BadLocationException exception) {
            // Uma falha na apresentação do texto não deve interromper a sessão.
        }
        storyText.setCaretPosition(0);
    }

    /**
     * Interpreta **texto** e *texto* como negrito. O formato simples permite
     * escrever os diálogos sem depender de HTML ou de arquivos externos.
     */
    private void appendMarkedText(StyledDocument document, String text,
            Color color, int fontSize) throws BadLocationException {
        String safeText = text == null ? "" : text;
        Matcher matcher = BOLD_MARKUP.matcher(safeText);
        int cursor = 0;
        while (matcher.find()) {
            if (matcher.start() > cursor) {
                insertStyled(document, safeText.substring(cursor, matcher.start()),
                        color, fontSize, false);
            }
            String boldText = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            insertStyled(document, boldText, color, fontSize, true);
            cursor = matcher.end();
        }
        if (cursor < safeText.length()) {
            insertStyled(document, safeText.substring(cursor), color, fontSize, false);
        }
    }

    private void insertStyled(StyledDocument document, String text,
            Color color, int fontSize, boolean bold) throws BadLocationException {
        SimpleAttributeSet attributes = new SimpleAttributeSet();
        StyleConstants.setForeground(attributes, color);
        StyleConstants.setFontFamily(attributes, "Monospaced");
        StyleConstants.setFontSize(attributes, fontSize);
        StyleConstants.setBold(attributes, bold);
        document.insertString(document.getLength(), text, attributes);
    }

    public void addEvent(String message) {
        if (message == null || message.trim().isEmpty() || eventLog == null) {
            return;
        }
        if (activeCampaignOriginalStoryBodies != null
                && activeCampaignOriginalStoryBodies.contains(message.trim())) {
            return;
        }
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> addEvent(message));
            return;
        }
        StyledDocument document = eventLog.getStyledDocument();
        try {
            SimpleAttributeSet timestamp = new SimpleAttributeSet();
            StyleConstants.setForeground(timestamp, DIM_GREEN);
            StyleConstants.setFontFamily(timestamp, "Monospaced");
            StyleConstants.setFontSize(timestamp, Math.round(11 * FONT_SCALE));
            document.insertString(document.getLength(),
                    "[" + LocalTime.now().format(TIME_FORMAT) + "] ", timestamp);
            appendMarkedText(document, message.trim() + "\n\n", TERMINAL_GREEN, Math.round(12 * FONT_SCALE));
        } catch (BadLocationException exception) {
            // Se o documento mudar, o próximo evento será registrado normalmente.
        }
        eventsSinceLastTrim++;
        trimEventLogIfNeeded();
        eventLog.setCaretPosition(document.getLength());
    }

    private void trimEventLogIfNeeded() {
        StyledDocument document = eventLog.getStyledDocument();
        int length = document.getLength();
        if (length <= MAX_LOG_CHARACTERS || eventsSinceLastTrim < 5) {
            return;
        }
        int removeCount = length - MAX_LOG_CHARACTERS + 2_000;
        try {
            String leading = document.getText(0, Math.min(removeCount, length));
            int lastBreak = leading.lastIndexOf("\n\n");
            if (lastBreak >= 0) {
                removeCount = lastBreak + 2;
            }
            document.remove(0, Math.max(1, Math.min(removeCount, document.getLength())));
            eventsSinceLastTrim = 0;
        } catch (BadLocationException exception) {
            // A limpeza pode ser refeita quando o próximo evento for adicionado.
        }
    }

    private void rebuildRoomOptions() {
        optionsPanel.removeAll();

        if (gameOver) {
            optionsPanel.add(createOptionNotice(
                    "FIM DE SESSÃO // GAME OVER", new Color(255, 120, 120), 2));
        } else if (knightSkillUpgradePending) {
            optionsPanel.add(createOptionNotice(
                    "APRIMORAMENTO OBRIGATÓRIO // Escolha uma perícia para receber +1 e continuar.",
                    TERMINAL_GREEN, 2));
            if (!knightSkillUpgradeDialogOpen) {
                SwingUtilities.invokeLater(this::openKnightSkillUpgradeDialog);
            }
        } else if (pendingStoryAction != null) {
            addActionOption("PROSSEGUIR", () -> {
                Runnable next = pendingStoryAction;
                pendingStoryAction = null;
                if (next != null)
                    next.run();
            });
        } else if (inCombat) {
            rebuildCombatOptions();
            return;
        } else if (currentRoom == 2) {
            rebuildSecondRoomOptions();
        } else if (currentRoom == 3) {
            rebuildThirdRoomOptions();
        } else if (currentRoom == 4) {
            rebuildFourthRoomOptions();
        } else if (currentRoom == 5) {
            rebuildFifthRoomOptions();
        } else if (currentRoom == 6) {
            rebuildWarehouseOptions();
        } else if (currentRoom > 6) {
            rebuildCustomRoomOptions();
        } else {
            rebuildFirstRoomOptions();
        }

        if (!gameOver && !inCombat && pendingStoryAction == null
                && !knightSkillUpgradePending) {
            appendMapRoomOptions();
        }
        optionsPanel.revalidate();
        optionsPanel.repaint();
        if (optionsScroll != null) {
            optionsScroll.revalidate();
            optionsScroll.getVerticalScrollBar().setValue(0);
        }
        updateSituationDisplay();
    }

    private void rebuildCustomRoomOptions() {
        MapLayout.Room room = mapLayout().room(currentRoom);
        if (room == null) {
            optionsPanel.add(createOptionNotice(
                    "SALA PERSONALIZADA INDISPONÍVEL // Confira o mapa aplicado ao jogo.",
                    new Color(255, 170, 100), 2));
            return;
        }
        if (room.buttons.isEmpty() && !hasConnectedMapRoom(currentRoom)) {
            optionsPanel.add(createOptionNotice(
                    "Esta sala ainda não tem botões ou conexões configurados.",
                    DIM_GREEN, 2));
        }
    }

    private void appendMapRoomOptions() {
        MapLayout map = mapLayout();
        MapLayout.Room current = map.room(currentRoom);
        if (current == null)
            return;
        for (MapLayout.Connection connection : map.connections) {
            int targetId = connection.fromId == currentRoom ? connection.toId
                    : connection.toId == currentRoom ? connection.fromId : -1;
            if (targetId < 1 || (connection.fromId <= 6 && connection.toId <= 6))
                continue;
            if (hasConfiguredMoveButton(current, targetId))
                continue;
            MapLayout.Room target = map.room(targetId);
            if (target == null)
                continue;
            String label = currentRoom > 6
                    ? (targetId > 6 ? "IR PARA: " : "SAIR PARA: ")
                    : "ENTRAR NA SALA: ";
            boolean available = canEnterMapRoom(targetId);
            addActionOption(label + target.title, available,
                    available ? "Usa a conexão entre as salas #" + currentRoom + " e #" + targetId + "."
                            : mapRoomAccessRequirement(targetId),
                    () -> moveToMapRoom(targetId, ""));
        }
        for (MapLayout.RoomButton button : current.buttons) {
            int used = customButtonUses.getOrDefault(button.id, 0);
            int maxUses = mapButtonMaxUses(button);
            MapButtonVisibilityRules.Rule visibilityRule = mapButtonVisibilityRules.get(button.id);
            if (visibilityRule != null) {
                if (visibilityRule.hideWhenUsedUp && maxUses > 0 && used >= maxUses)
                    continue;
                if (visibilityRule.visibleAfterButtonId > 0
                        && !activatedCustomButtons.contains(visibilityRule.visibleAfterButtonId))
                    continue;
                if (visibilityRule.visibleAfterButtonId2 > 0
                        && !activatedCustomButtons.contains(visibilityRule.visibleAfterButtonId2))
                    continue;
                if (visibilityRule.hideAfterButtonId > 0
                        && activatedCustomButtons.contains(visibilityRule.hideAfterButtonId)
                        && (visibilityRule.hideAfterButtonId2 <= 0
                                || activatedCustomButtons.contains(visibilityRule.hideAfterButtonId2)))
                    continue;
                if (!visibilityRule.hideAfterEnemyId.isBlank()
                        && defeatedMapEnemyIds.contains(visibilityRule.hideAfterEnemyId))
                    continue;
            }
            MapReputationRules.ButtonRule reputationRule = MapReputationRules.getButtonRule(
                    MapLayout.findGameMapFile(), button.id);
            int currentNpcReputation = reputationRule.affectedEnemyId == null
                    ? 0 : mapNpcReputation.getOrDefault(reputationRule.affectedEnemyId, 0);
            boolean npcSelectedForReputation = reputationRule.affectedEnemyId != null
                    && !reputationRule.affectedEnemyId.isBlank();
            if (!MapReputationRules.isVisibleAtReputation(
                    reputationRule, currentNpcReputation, npcSelectedForReputation))
                continue;
            if (isOrangeJuiceContainerPickup(button)
                    && !unlockedIdeaCrafts.contains("Suco de laranja"))
                continue;
            int energyCost = mapButtonEnergyCost(button, used);
            String unavailableReason = mapButtonUnavailableReason(button, used);
            boolean requiredItemFailure = isMapButtonBlockedOnlyByRequiredItem(button, used);
            boolean available = unavailableReason == null || requiredItemFailure;
            String label = button.label + (maxUses == 0
                    ? ""
                    : " [" + used + "/" + maxUses + "]")
                    + (energyCost == 0 ? "" : " [" + energyCost + " ENERGIA]");
            String tooltip = unavailableReason == null
                    ? maxUses == 0 ? "Uso ilimitado."
                            : "Usado " + used + " de " + maxUses + " vez(es)."
                    : requiredItemFailure && !button.failureText.isBlank()
                            ? button.failureText
                            : unavailableReason;
            addActionOption(label, available, tooltip, () -> performRoomButton(button));
        }
    }

    private boolean isOrangeJuiceContainerPickup(MapLayout.RoomButton button) {
        return button != null
                && button.action == MapLayout.ButtonAction.INVENTORY
                && button.inventoryOperation == MapLayout.InventoryOperation.ADD
                && "Recipiente".equalsIgnoreCase(button.itemName);
    }

    static int nextMapButtonUseAvailableDay(int currentDay, int cooldownDays) {
        return cooldownDays <= 0 ? 0 : currentDay + cooldownDays;
    }

    static boolean isMapButtonUseCooldownActive(int nextUseDay, int currentDay) {
        return nextUseDay > currentDay;
    }

    private String mapButtonUnavailableReason(MapLayout.RoomButton button, int used) {
        return mapButtonUnavailableReason(button, used, true);
    }

    private String mapButtonUnavailableReason(
            MapLayout.RoomButton button, int used, boolean checkRequiredItem) {
        int useCooldownUntilDay = customButtonUseCooldownUntilDay.getOrDefault(button.id, 0);
        if (isMapButtonUseCooldownActive(useCooldownUntilDay, currentDay)) {
            return "Este botão já foi utilizado e poderá ser usado novamente no dia "
                    + useCooldownUntilDay + ".";
        }
        int nextAttemptDay = customButtonNextAttemptDay.getOrDefault(button.id, 0);
        if (nextAttemptDay > currentDay) {
            return "Este botão falhou recentemente e estará disponível novamente no dia "
                    + nextAttemptDay + ".";
        }
        int maxUses = mapButtonMaxUses(button);
        if (maxUses > 0 && used >= maxUses) {
            return "Este botão já foi usado todas as vezes configuradas (" + maxUses + ").";
        }
        int energyCost = mapButtonEnergyCost(button, used);
        if (energyCost > 0 && currentEnergy <= energyCost) {
            return "É necessário possuir mais de " + energyCost
                    + " de energia; energia disponível: " + currentEnergy + ".";
        }
        if (checkRequiredItem) {
            String requiredItemReason = mapButtonRequiredItemUnavailableReason(button);
            if (requiredItemReason != null)
                return requiredItemReason;
        }
        if (!button.requiredSkillName.isBlank()
                && getSkillValue(button.requiredSkillName) < button.requiredSkillValue) {
            return "É necessário ter " + button.requiredSkillValue + " ou mais em "
                    + button.requiredSkillName + ".";
        }
        if (!mapButtonProgressRequirementMet(button.requiredProgress)) {
            return mapButtonProgressRequirementDescription(button.requiredProgress);
        }
        String enemyProgressReason = mapButtonEnemyProgressRequirementDescription(button);
        if (enemyProgressReason != null) {
            return enemyProgressReason;
        }
        if (button.action == MapLayout.ButtonAction.MOVE) {
            if (!mapLayout().connections.contains(
                    new MapLayout.Connection(currentRoom, button.targetRoomId))) {
                return "O destino não está conectado à sala atual.";
            }
            if (!canEnterMapRoom(button.targetRoomId)) {
                return mapRoomAccessRequirement(button.targetRoomId);
            }
        }
        if (button.action == MapLayout.ButtonAction.INVENTORY) {
            MapButtonTradeRules.TradeRule trade = mapButtonTradeRules.get(button.id);
            if (trade != null) {
                if (!trade.isConfigured()) {
                    return "Esta troca ainda não possui itens retirados e itens de recompensa configurados.";
                }
                for (Map.Entry<String, Integer> cost : trade.costs.entrySet()) {
                    int held = inventory.getOrDefault(cost.getKey(), 0);
                    if (held < cost.getValue()) {
                        return "Faltam " + cost.getValue() + "x " + cost.getKey()
                                + " (você tem " + held + ").";
                    }
                }
            }
        }
        if (button.action == MapLayout.ButtonAction.INVENTORY
                && button.inventoryOperation == MapLayout.InventoryOperation.REMOVE
                && inventory.getOrDefault(button.itemName, 0) < button.itemQuantity) {
            return "Inventário insuficiente: é necessário ter "
                    + button.itemQuantity + "x " + button.itemName + ".";
        }
        if (button.action == MapLayout.ButtonAction.COMBAT && inCombat) {
            return "Não é possível iniciar outro combate enquanto você já está lutando.";
        }
        return null;
    }

    private String mapButtonRequiredItemUnavailableReason(MapLayout.RoomButton button) {
        if (!button.requiredItemName.isBlank()
                && inventory.getOrDefault(button.requiredItemName, 0) < button.requiredItemQuantity) {
            return "É necessário ter " + button.requiredItemQuantity + "x "
                    + button.requiredItemName + ".";
        }
        return null;
    }

    private boolean isMapButtonBlockedOnlyByRequiredItem(
            MapLayout.RoomButton button, int used) {
        return mapButtonRequiredItemUnavailableReason(button) != null
                && mapButtonUnavailableReason(button, used, false) == null;
    }

    private String mapButtonEnemyProgressRequirementDescription(MapLayout.RoomButton button) {
        if (button == null) return null;
        String requiredEnemyId = mapButtonEnemyProgressRequirements.getOrDefault(button.id, "");
        if (requiredEnemyId == null || requiredEnemyId.isBlank()
                || defeatedMapEnemyIds.contains(requiredEnemyId)) {
            return null;
        }
        MapLayout.EnemyDefinition requiredEnemy = mapLayout().enemies.get(requiredEnemyId);
        String enemyName = requiredEnemy == null ? requiredEnemyId : requiredEnemy.name;
        return "É necessário derrotar " + enemyName + " para liberar esta ação.";
    }

    private boolean mapButtonProgressRequirementMet(
            MapLayout.CampaignProgressRequirement requirement) {
        switch (requirement) {
            case NONE:
                return true;
            case SECOND_ROOM_VISITED:
                return secondRoomVisited;
            case THIRD_ROOM_VISITED:
                return thirdRoomVisited;
            case FOURTH_ROOM_VISITED:
                return fourthRoomVisited;
            case KNIGHT_DEFEATED:
                return knightDefeated;
            case BASE_UNLOCKED:
                return baseUnlocked;
            case FIFTH_ROOM_VISITED:
                return room5Visited;
            case WAREHOUSE_VISITED:
                return room5WarehouseVisited;
            case GOO_ENEMY_DEFEATED:
                return gooEnemyDefeated;
            default:
                return false;
        }
    }

    private String mapButtonProgressRequirementDescription(
            MapLayout.CampaignProgressRequirement requirement) {
        switch (requirement) {
            case SECOND_ROOM_VISITED:
                return "É necessário visitar a sala 2.";
            case THIRD_ROOM_VISITED:
                return "É necessário visitar a sala 3.";
            case FOURTH_ROOM_VISITED:
                return "É necessário visitar a sala 4.";
            case KNIGHT_DEFEATED:
                return "É necessário derrotar o Knight Latex.";
            case BASE_UNLOCKED:
                return "É necessário liberar a base.";
            case FIFTH_ROOM_VISITED:
                return "É necessário visitar a sala 5.";
            case WAREHOUSE_VISITED:
                return "É necessário descobrir o armazém.";
            case GOO_ENEMY_DEFEATED:
                return "É necessário derrotar a gosma.";
            default:
                return "";
        }
    }

    private boolean hasConnectedMapRoom(int roomId) {
        for (MapLayout.Connection connection : mapLayout().connections) {
            if (connection.fromId == roomId || connection.toId == roomId)
                return true;
        }
        return false;
    }

    private boolean hasConfiguredMoveButton(MapLayout.Room room, int targetRoomId) {
        for (MapLayout.RoomButton button : room.buttons) {
            if (button.action == MapLayout.ButtonAction.MOVE
                    && button.targetRoomId == targetRoomId)
                return true;
        }
        return false;
    }

    private boolean canEnterMapRoom(int roomId) {
        switch (roomId) {
            case 2:
                return secondRoomVisited;
            case 3:
                return thirdRoomVisited || knightBypassedAwaitingEntry;
            case 4:
                return fourthRoomVisited;
            case 5:
                return room5Visited;
            case 6:
                return room5WarehouseVisited;
            default:
                return true;
        }
    }

    private String mapRoomAccessRequirement(int roomId) {
        switch (roomId) {
            case 2:
                return "É necessário entrar na sala 02 pela campanha antes de usar esta conexão.";
            case 3:
                return "É necessário liberar a passagem à direita na campanha.";
            case 4:
                return "É necessário entrar na sala 04 pela campanha antes de usar esta conexão.";
            case 5:
                return "É necessário alcançar a sala 05 pela campanha.";
            case 6:
                return "É necessário descobrir o armazém pela campanha.";
            default:
                return "A passagem ainda não foi liberada.";
        }
    }

    private MapLayout.RoomButton findMapButton(int buttonId) {
        if (buttonId < 1)
            return null;
        for (MapLayout.Room room : mapLayout().rooms) {
            for (MapLayout.RoomButton button : room.buttons) {
                if (button.id == buttonId)
                    return button;
            }
        }
        return null;
    }

    private void consumeRoomButtonUse(MapLayout.RoomButton button) {
        if (button == null) return;
        activatedCustomButtons.add(button.id);
        if (mapButtonMaxUses(button) > 0) {
            customButtonUses.merge(button.id, 1, Integer::sum);
        }
        applyMapButtonUseCooldown(button);
    }

    private void applyMapButtonUseCooldown(MapLayout.RoomButton button) {
        if (button == null) return;
        int days = mapButtonUseCooldownDays.getOrDefault(button.id, 0);
        if (days <= 0) return;
        int nextDay = nextMapButtonUseAvailableDay(currentDay, days);
        if (nextDay <= 0) return;
        customButtonUseCooldownUntilDay.put(button.id, nextDay);
        addEvent("BOTÃO // " + button.label + " entrou em cooldown de uso por " + days
                + " dia(s). Poderá ser usado novamente no dia " + nextDay + ".");
    }

    private int mapButtonMaxUses(MapLayout.RoomButton button) {
        if (button.action != MapLayout.ButtonAction.LOOT)
            return button.maxUses;
        MapLayout.LootTable table = mapLayout().lootTable(button.lootTableId);
        if (table == null || table.maxUses == 0)
            return button.maxUses;
        return button.maxUses == 0 ? table.maxUses : Math.min(button.maxUses, table.maxUses);
    }

    private int mapButtonEnergyCost(MapLayout.RoomButton button, int used) {
        if (button.action != MapLayout.ButtonAction.LOOT || button.energyCost > 0) {
            return button.energyCost;
        }
        MapLayout.LootTable table = mapLayout().lootTable(button.lootTableId);
        if (table == null)
            return button.energyCost;
        return used > 0 && table.repeatEnergyCost > 0
                ? table.repeatEnergyCost
                : table.energyCost;
    }

    private int campaignLootEnergyCost(
            MapLayout.LootTable table, int completedUses, boolean alternate) {
        if (alternate && table.alternateEnergyCost > 0)
            return table.alternateEnergyCost;
        if (completedUses > 0 && table.repeatEnergyCost > 0)
            return table.repeatEnergyCost;
        return table.energyCost;
    }

    private void applyMapButtonReputation(MapLayout.RoomButton button, boolean success) {
        if (button == null) return;
        MapReputationRules.ButtonRule rule = MapReputationRules.getButtonRule(
                MapLayout.findGameMapFile(), button.id);
        if (rule.affectedEnemyId == null || rule.affectedEnemyId.isBlank()) return;
        int before = mapNpcReputation.getOrDefault(rule.affectedEnemyId, 0);
        int after = success ? MapReputationRules.applySuccessfulUse(rule, before)
                : MapReputationRules.applyFailedUse(rule, before);
        mapNpcReputation.put(rule.affectedEnemyId, after);
        if (after != before) {
            String npcName = mapLayout().enemies.containsKey(rule.affectedEnemyId)
                    ? mapLayout().enemies.get(rule.affectedEnemyId).name : rule.affectedEnemyId;
            addEvent("REPUTAÇÃO // " + npcName + ": " + before + " → " + after + ".");
        }
    }

    private void performRoomButton(MapLayout.RoomButton button) {
        if (button == null || mapLayout().room(currentRoom) == null
                || !mapLayout().room(currentRoom).buttons.contains(button))
            return;
        int used = customButtonUses.getOrDefault(button.id, 0);
        String unavailableReason = mapButtonUnavailableReason(button, used);
        if (unavailableReason != null) {
            String message = isMapButtonBlockedOnlyByRequiredItem(button, used)
                    && !button.failureText.isBlank()
                            ? button.failureText
                            : unavailableReason;
            showMapActionError(button, message);
            return;
        }
            MapButtonStatusCheckRules.Rule statusRule = MapButtonStatusCheckRules.get(
                mapButtonStatusCheckRules, button.id);
            if (statusRule.enabled) {
                int die = rollDie(20);
                int modifier = getStatModifier(statusRule.statusName);
                int total = die + modifier;
                int rerolled = maybeUsePersistentReroll(20, modifier,
                    statusRule.difficulty, total, button.label);
                if (rerolled != total) {
                total = rerolled;
                die = total - modifier;
                }
                boolean success = MapButtonStatusCheckRules.isSuccess(
                        die, modifier, statusRule.difficulty);
                String checkResult = "Teste de " + statusRule.statusName + ": 1d20 (" + die
                    + ") + " + formatSigned(modifier) + " = " + total + " (CD "
                    + statusRule.difficulty + "). " + (success ? "SUCESSO." : "FALHA.");
                if (!success) {
                if (statusRule.consumeUseOnFailure) consumeRoomButtonUse(button);
                String failure = button.failureText.isBlank()
                    ? "Você não conseguiu passar no teste de status."
                    : button.failureText;
                setStory("TESTE DE STATUS // FALHA — " + button.label,
                    failure + "\n\n" + checkResult);
                addEvent("BOTÃO // " + button.label + " falhou no teste de status. " + checkResult);
                applyMapButtonRetryCooldown(button);
                applyMapButtonReputation(button, false);
                rebuildRoomOptions();
                return;
                }
                addEvent("BOTÃO // " + button.label + " passou no teste de status. " + checkResult);
            }
        int buttonEnergyCost = mapButtonEnergyCost(
                button, customButtonUses.getOrDefault(button.id, 0));
        if (buttonEnergyCost > 0
                && !spendEnergy(buttonEnergyCost, "acionar " + button.label))
            return;

        switch (button.action) {
            case MESSAGE:
                consumeRoomButtonUse(button);
                String message = button.text.isBlank()
                        ? "Você aciona o botão, mas não há texto configurado para exibir."
                        : button.text;
                setStory("AÇÃO // " + button.label, message);
                addEvent("BOTÃO // " + button.label + " acionado.");
                applyMapButtonEffects(button);
                rebuildRoomOptions();
                break;
            case MOVE:
                consumeRoomButtonUse(button);
                moveToMapRoom(button.targetRoomId, button.text);
                applyMapButtonEffects(button);
                applyMapButtonReputation(button, true);
                rebuildRoomOptions();
                break;
            case INVENTORY:
                MapButtonTradeRules.TradeRule trade = mapButtonTradeRules.get(button.id);
                if (trade != null) {
                    performMapButtonTrade(button, trade);
                    break;
                }
                if (button.inventoryOperation == MapLayout.InventoryOperation.REMOVE) {
                    removeItem(button.itemName, button.itemQuantity);
                } else {
                    addItem(button.itemName, button.itemQuantity);
                }
                consumeRoomButtonUse(button);
                String operation = button.inventoryOperation == MapLayout.InventoryOperation.ADD
                        ? "adicionado(s)"
                        : "removido(s)";
                String inventoryResult = button.itemQuantity + "x " + button.itemName
                        + " " + operation + ".";
                if (!button.text.isBlank())
                    inventoryResult = button.text + "\n\n" + inventoryResult;
                setStory("INVENTÁRIO // " + button.label, inventoryResult);
                addEvent("BOTÃO // " + button.label + ": " + inventoryResult);
                applyMapButtonEffects(button);
                applyMapButtonReputation(button, true);
                rebuildRoomOptions();
                break;
            case COMBAT:
                consumeRoomButtonUse(button);
                startCustomCombat(button.enemyId, button.text);
                applyMapButtonEffects(button);
                applyMapButtonReputation(button, true);
                rebuildRoomOptions();
                break;
            case SKILL_CHECK: {
                int die = rollDie(20);
                int bonus = getSkillValue(button.skillName);
                int total = die + bonus;
                total = maybeUsePersistentReroll(20, bonus, button.difficulty, total,
                        button.label);
                boolean success = total >= button.difficulty;
                consumeRoomButtonUse(button);
                String result = "Teste de " + button.skillName + ": 1d20 + "
                        + formatSigned(bonus) + " = " + total + " (dificuldade "
                        + button.difficulty + "). "
                        + (success ? "SUCESSO." : "FALHA.");
                String outcome = success
                        ? (button.text.isBlank() ? "Você conseguiu." : button.text)
                        : (button.failureText.isBlank() ? "Você não conseguiu." : button.failureText);
                setStory((success ? "TESTE // SUCESSO" : "TESTE // FALHA")
                        + " // " + button.label, outcome + "\n\n" + result);
                addEvent("BOTÃO // " + button.label + ": " + result);
                if (success) applyMapButtonEffects(button);
                else applyMapButtonRetryCooldown(button);
                applyMapButtonReputation(button, success);
                rebuildRoomOptions();
                break;
            }
            case CHANCE_CHECK: {
                int roll = RANDOM.nextInt(100) + 1;
                boolean success = roll <= button.chancePercent;
                consumeRoomButtonUse(button);
                String result = "Chance configurada: " + button.chancePercent
                        + "%; resultado " + roll + " em 100. "
                        + (success ? "SUCESSO." : "FALHA.");
                String outcome = success
                        ? (button.text.isBlank() ? "Você conseguiu." : button.text)
                        : (button.failureText.isBlank()
                                ? "Você não conseguiu."
                                : button.failureText);
                setStory((success ? "TESTE // SUCESSO" : "TESTE // FALHA")
                        + " // " + button.label, outcome + "\n\n" + result);
                addEvent("BOTÃO // " + button.label + ": " + result);
                if (success) applyMapButtonEffects(button);
                else applyMapButtonRetryCooldown(button);
                applyMapButtonReputation(button, success);
                rebuildRoomOptions();
                break;
            }
            case LOOT:
                performLootButton(button);
                break;
            default:
                showMapActionError(button, "A ação configurada não é reconhecida.");
        }
    }

    private void performMapButtonTrade(MapLayout.RoomButton button,
            MapButtonTradeRules.TradeRule trade) {
        if (trade == null || !trade.isConfigured()) {
            showMapActionError(button,
                    "Esta troca ainda não possui itens retirados e itens de recompensa configurados.");
            return;
        }
        // Valida todos os custos antes de retirar qualquer item.
        for (Map.Entry<String, Integer> cost : trade.costs.entrySet()) {
            int held = inventory.getOrDefault(cost.getKey(), 0);
            if (held < cost.getValue()) {
                showMapActionError(button, "Faltam " + cost.getValue() + "x " + cost.getKey()
                        + " (você tem " + held + ").");
                return;
            }
        }
        for (Map.Entry<String, Integer> cost : trade.costs.entrySet()) {
            removeItem(cost.getKey(), cost.getValue());
        }
        for (Map.Entry<String, Integer> reward : trade.rewards.entrySet()) {
            addItem(reward.getKey(), reward.getValue());
        }
        consumeRoomButtonUse(button);
        StringBuilder result = new StringBuilder();
        if (!button.text.isBlank()) {
            result.append(button.text.trim()).append("\n\n");
        }
        result.append("Você entregou:");
        appendTradeItems(result, trade.costs);
        result.append(".\nVocê recebeu:");
        appendTradeItems(result, trade.rewards);
        result.append('.');
        setStory("INVENTÁRIO // " + button.label, result.toString());
        addEvent("BOTÃO // Troca: " + button.label);
        applyMapButtonEffects(button);
        applyMapButtonReputation(button, true);
        rebuildRoomOptions();
    }

    private void appendTradeItems(StringBuilder output, Map<String, Integer> items) {
        boolean first = true;
        for (Map.Entry<String, Integer> item : items.entrySet()) {
            if (!first) output.append(", ");
            output.append(item.getValue()).append('x').append(item.getKey());
            first = false;
        }
    }

    private void applyMapButtonRetryCooldown(MapLayout.RoomButton button) {
        if (button == null) return;
        int days = mapButtonRetryCooldownDays.getOrDefault(button.id, 0);
        if (days <= 0) return;
        int nextDay = currentDay + days;
        customButtonNextAttemptDay.put(button.id, nextDay);
        addEvent("BOTÃO // " + button.label + " entrou em cooldown por " + days
                + " dia(s). Próxima tentativa disponível no dia " + nextDay + ".");
    }

    private void performLootButton(MapLayout.RoomButton button) {
        MapLayout.LootTable table = mapLayout().lootTable(button.lootTableId);
        if (table == null) {
            showMapActionError(button, "A tabela de loot configurada não existe mais.");
            return;
        }

        int die = rollDie(20);
        int luck = getStatModifier("Sorte");
        int perception = getSkillValue("Percepção");
        int configuredSkillBonus = table.testSkillName.isBlank()
                || "Percepção".equalsIgnoreCase(table.testSkillName)
                        ? 0
                        : getSkillValue(table.testSkillName);
        int totalModifier = luck + perception + configuredSkillBonus;
        int score = die + totalModifier;
        boolean hasSkillTest = !table.testSkillName.isBlank();
        boolean success = !hasSkillTest || score >= table.testDifficulty;
        if (hasSkillTest && !success) {
            int rerolled = maybeUsePersistentReroll(20, totalModifier,
                    table.testDifficulty, score, button.label);
            if (rerolled != score) {
                score = rerolled;
                die = score - totalModifier;
                success = score >= table.testDifficulty;
            }
        }
        StringBuilder test = new StringBuilder("Teste de loot: 1d20 (").append(die)
                .append(") + Sorte (").append(formatSigned(luck))
                .append(") + Percepção (").append(perception).append(")");
        if (configuredSkillBonus != 0) {
            test.append(" + ").append(table.testSkillName).append(" (")
                    .append(formatSigned(configuredSkillBonus)).append(")");
        }
        test.append(" = ").append(score);
        if (hasSkillTest)
            test.append(" (dificuldade ").append(table.testDifficulty).append(")");
        test.append(".");
        String testResult = test.toString();

        consumeRoomButtonUse(button);
        if (!success) {
            String failure = button.failureText.isBlank()
                    ? "Você não conseguiu abrir a caixa."
                    : button.failureText;
            failure += "\n\n" + testResult;
            setStory("LOOT // FALHA — " + button.label, failure);
            addEvent("LOOT // " + button.label + " falhou. " + testResult);
            applyMapButtonRetryCooldown(button);
            applyMapButtonReputation(button, false);
            rebuildRoomOptions();
            return;
        }

        List<MapLayout.LootEntry> found = chooseLootItems(table, score, table.drawsPerUse,
                Collections.emptySet(), "caixa personalizada: " + table.name);
        StringBuilder result = new StringBuilder();
        if (!button.text.isBlank())
            result.append(button.text).append("\n\n");
        result.append(testResult).append("\n\n");
        if (found.isEmpty()) {
            result.append("A caixa estava vazia ou não tinha itens disponíveis nesta raridade.");
        } else {
            result.append("Você encontrou:\n\n");
            for (MapLayout.LootEntry entry : found) {
                int amount = randomBetween(entry.minAmount, entry.maxAmount);
                addItem(entry.itemName, amount);
                result.append("- **").append(formatLootItem(entry.itemName, amount)).append("**\n");
            }
        }
        setStory("LOOT // " + button.label, result.toString());
        addEvent("LOOT // " + button.label + ": "
                + (found.isEmpty() ? "nenhum item" : found.size() + " item(ns) encontrado(s)")
                + ". " + testResult);
        applyMapButtonEffects(button);
        applyMapButtonReputation(button, true);
        rebuildRoomOptions();
    }

    /** Impede loot repetido depois que a quantidade-alvo já foi obtida. */
    private boolean isLootItemSuppressedByCollectionState(String itemName) {
        return shouldSuppressLootItem(itemName, medicineBooksAcquired,
                inventory.getOrDefault("Cartão de acesso nível 2", 0));
    }

    static boolean shouldSuppressLootItem(String itemName, int medicineBooksAcquired,
            int level2CardsInInventory) {
        if ("Livro de medicina".equals(itemName))
            return medicineBooksAcquired >= 999;
        if ("Cartão de acesso nível 2".equals(itemName))
            return level2CardsInInventory >= 1;
        return false;
    }

    /** Máximo de cópias extras que ainda podem sair numa mesma busca de loot. */
    static int remainingCollectionLootCopies(String itemName, int medicineBooksAcquired,
            int level2CardsInInventory) {
        if ("Livro de medicina".equals(itemName))
            return Math.max(0, 999 - Math.max(0, medicineBooksAcquired));
        if ("Cartão de acesso nível 2".equals(itemName))
            return level2CardsInInventory >= 1 ? 0 : 1;
        return Integer.MAX_VALUE;
    }

    static int normalizeMedicineBookBonus(int savedBonus) {
        return Math.max(0, Math.min(1, savedBonus));
    }

    static boolean canReadSecondMedicineBookCopy(int booksInInventory) {
        return booksInInventory >= 1;
    }

    static int medicineBookBonusAfterCompletedCopy(int currentBonus, boolean alreadyHasHalfProgress) {
        int normalized = normalizeMedicineBookBonus(currentBonus);
        if (normalized >= 1)
            return normalized;
        return alreadyHasHalfProgress ? 1 : 0;
    }

    static boolean medicineBookHalfProgressAfterCompletedCopy(int currentBonus,
            boolean alreadyHasHalfProgress) {
        return currentBonus < 1 && !alreadyHasHalfProgress;
    }

    static int medicineBookReadsRequired(int completedBookBonuses) {
        return completedBookBonuses <= 0 ? 3 : completedBookBonuses == 1 ? 5 : 0;
    }

    static int medicineBookEnergyCost(int completedBookBonuses) {
        return completedBookBonuses <= 0 ? 9 : completedBookBonuses == 1 ? 10 : 0;
    }

    private List<MapLayout.LootEntry> chooseLootItems(MapLayout.LootTable table, int score,
            int count, Set<String> excludedItemNames, String context) {
        List<MapLayout.LootEntry> candidates = new ArrayList<>();
        for (MapLayout.LootEntry entry : table.entries) {
            if (entry.rarity == MapLayout.LootRarity.COMMON)
                candidates.add(entry);
        }
        addLootRarityCandidates(table, candidates, score, MapLayout.LootRarity.UNCOMMON,
                table.uncommonMinScore, table.uncommonChance, context);
        addLootRarityCandidates(table, candidates, score, MapLayout.LootRarity.RARE,
                table.rareMinScore, table.rareChance, context);
        addLootRarityCandidates(table, candidates, score, MapLayout.LootRarity.VERY_RARE,
                table.veryRareMinScore, table.veryRareChance, context);
        addLootRarityCandidates(table, candidates, score, MapLayout.LootRarity.LEGENDARY,
                table.legendaryMinScore, table.legendaryChance, context);
        candidates.removeIf(entry ->
                (excludedItemNames != null && excludedItemNames.contains(entry.itemName))
                        || isLootItemSuppressedByCollectionState(entry.itemName));
        List<MapLayout.LootEntry> result = drawWeightedLoot(table, candidates, count);
        boolean hasRareOrBetter = result.stream().anyMatch(entry -> entry.rarity == MapLayout.LootRarity.RARE
                || entry.rarity == MapLayout.LootRarity.VERY_RARE
                || entry.rarity == MapLayout.LootRarity.LEGENDARY);
        if (score >= 20 && count > 0 && !hasRareOrBetter) {
            MapLayout.LootRarity guaranteedRarity = highestEligibleRareLootRarity(
                    table, score, excludedItemNames);
            if (guaranteedRarity != null) {
                List<MapLayout.LootEntry> guaranteed = new ArrayList<>();
                for (MapLayout.LootEntry entry : table.entries) {
                    if (entry.rarity == guaranteedRarity
                            && (excludedItemNames == null || !excludedItemNames.contains(entry.itemName))
                            && !isLootItemSuppressedByCollectionState(entry.itemName)) {
                        guaranteed.add(entry);
                    }
                }
                if (!guaranteed.isEmpty()) {
                    if (!result.isEmpty())
                        result.remove(result.size() - 1);
                    Map<String, Integer> alreadySelected = new LinkedHashMap<>();
                    for (MapLayout.LootEntry selected : result) {
                        alreadySelected.merge(selected.itemName, 1, Integer::sum);
                    }
                    result.addAll(drawWeightedLoot(table, guaranteed, 1, alreadySelected));
                    addEvent("LOOT // Resultado alto (" + score + "): garantia de pelo menos um item "
                            + guaranteedRarity.toString().toLowerCase() + ".");
                }
            }
        }
        return result;
    }

    private MapLayout.LootRarity highestEligibleRareLootRarity(MapLayout.LootTable table,
            int score, Set<String> excludedItemNames) {
        MapLayout.LootRarity[] rarities = {
                MapLayout.LootRarity.LEGENDARY, MapLayout.LootRarity.VERY_RARE,
                MapLayout.LootRarity.RARE
        };
        int[] minimumScores = {
                table.legendaryMinScore, table.veryRareMinScore, table.rareMinScore
        };
        for (int index = 0; index < rarities.length; index++) {
            final MapLayout.LootRarity rarity = rarities[index];
            if (score < minimumScores[index])
                continue;
            boolean available = table.entries.stream().anyMatch(entry -> entry.rarity == rarity
                    && (excludedItemNames == null || !excludedItemNames.contains(entry.itemName))
                    && !isLootItemSuppressedByCollectionState(entry.itemName));
            if (rarity == MapLayout.LootRarity.RARE && isComputerChipLootTable(table)
                    && (excludedItemNames == null || !excludedItemNames.contains("Chip de computador básico"))) {
                available = true;
            }
            if (available)
                return rarity;
        }
        // Um 20 no teste deve garantir pelo menos RARO, mesmo quando a tabela
        // configurou um limiar acima disso para a chance aleatória.
        for (MapLayout.LootRarity rarity : new MapLayout.LootRarity[] {
                MapLayout.LootRarity.RARE, MapLayout.LootRarity.VERY_RARE,
                MapLayout.LootRarity.LEGENDARY }) {
            boolean available = table.entries.stream().anyMatch(entry -> entry.rarity == rarity
                    && (excludedItemNames == null || !excludedItemNames.contains(entry.itemName))
                    && !isLootItemSuppressedByCollectionState(entry.itemName));
            if (rarity == MapLayout.LootRarity.RARE && isComputerChipLootTable(table)
                    && (excludedItemNames == null || !excludedItemNames.contains("Chip de computador básico"))) {
                available = true;
            }
            if (available)
                return rarity;
        }
        return null;
    }

    private boolean isComputerChipLootTable(MapLayout.LootTable table) {
        return table != null && "warehouse_crates".equals(table.id);
    }

    private void addLootRarityCandidates(MapLayout.LootTable table,
            List<MapLayout.LootEntry> candidates, int score, MapLayout.LootRarity rarity,
            int minimumScore, int chance, String context) {
        boolean computerChipCandidate = rarity == MapLayout.LootRarity.RARE
                && isComputerChipLootTable(table);
        if (score < minimumScore
                || (table.entries.stream().noneMatch(entry -> entry.rarity == rarity)
                        && !computerChipCandidate))
            return;
        int effectiveChance = computerChipCandidate ? Math.max(5, chance) : chance;
        if (!rollPercentage(effectiveChance, "chance de encontrar itens " + rarity.toString().toLowerCase()
                + " em " + context))
            return;
        for (MapLayout.LootEntry entry : table.entries) {
            if (entry.rarity == rarity)
                candidates.add(entry);
        }
        if (computerChipCandidate) {
            candidates.add(new MapLayout.LootEntry(
                    "Chip de computador básico", MapLayout.LootRarity.RARE, 1, 1, 1));
        }
    }

    private List<MapLayout.LootEntry> drawWeightedLoot(MapLayout.LootTable table,
            List<MapLayout.LootEntry> candidates, int count) {
        return drawWeightedLoot(table, candidates, count, Map.of());
    }

    private List<MapLayout.LootEntry> drawWeightedLoot(MapLayout.LootTable table,
            List<MapLayout.LootEntry> candidates, int count,
            Map<String, Integer> alreadySelected) {
        List<MapLayout.LootEntry> available = new ArrayList<>(candidates);
        List<MapLayout.LootEntry> result = new ArrayList<>();
        Map<String, Integer> selectedThisDraw = new LinkedHashMap<>();
        for (int draw = 0; draw < count && !available.isEmpty(); draw++) {
            int totalWeight = available.stream().mapToInt(entry -> entry.weight).sum();
            int selection = RANDOM.nextInt(totalWeight);
            MapLayout.LootEntry selected = null;
            for (MapLayout.LootEntry entry : available) {
                selection -= entry.weight;
                if (selection < 0) {
                    selected = entry;
                    break;
                }
            }
            if (selected == null)
                throw new IllegalStateException("Loot weight selection failed.");
            result.add(selected);
            String selectedName = selected.itemName;
            int totalSelected = alreadySelected.getOrDefault(selectedName, 0)
                    + selectedThisDraw.merge(selectedName, 1, Integer::sum);
            int maximumCollectionCopies = remainingCollectionLootCopies(selectedName,
                    medicineBooksAcquired,
                    inventory.getOrDefault("Cartão de acesso nível 2", 0));
            if (!table.allowDuplicates || totalSelected >= maximumCollectionCopies) {
                available.removeIf(entry -> entry.itemName.equals(selectedName));
            }
        }
        return result;
    }

    private static String formatLootItem(String itemName, int amount) {
        if ("Garrafa de álcool 200g".equals(itemName))
            return "Álcool: " + amount + "ml";
        return itemName + (amount > 1 ? " x" + amount : "");
    }

    private void applyMapButtonEffects(MapLayout.RoomButton button) {
        if (button.hpEffect != 0 || button.energyEffect != 0 || button.infectionEffect != 0) {
            StringBuilder event = new StringBuilder("BOTÃO // EFEITOS: ");
            if (button.hpEffect != 0) {
                event.append("HP ").append(formatSigned(button.hpEffect)).append("; ");
            }
            if (button.energyEffect != 0) {
                event.append("energia ").append(formatSigned(button.energyEffect)).append("; ");
            }
            if (button.infectionEffect != 0) {
                event.append("infecção ").append(formatSigned(button.infectionEffect)).append("%; ");
            }
            changeStatus(button.hpEffect, button.energyEffect, button.infectionEffect,
                    event.substring(0, event.length() - 2) + ".");
            if (inCombat && button.energyEffect < 0 && currentEnergy <= 0) {
                triggerEnergyGameOver();
            }
        }
        for (int day = 0; day < button.daysEffect && !gameOver; day++) {
            advanceDay();
        }
        if (!gameOver)
            updateSituationDisplay();
    }

    private void showMapActionError(MapLayout.RoomButton button, String message) {
        setStory("AÇÃO // NÃO CONCLUÍDA", message);
        addEvent("BOTÃO // " + button.label + " não foi concluído: " + message);
        rebuildRoomOptions();
    }

    private void moveToMapRoom(int targetRoomId, String customText) {
        MapLayout.Room target = mapLayout().room(targetRoomId);
        if (target == null || !mapLayout().connections.contains(
                new MapLayout.Connection(currentRoom, targetRoomId))) {
            setStory("NAVEGAÇÃO // DESTINO INVÁLIDO",
                    "A conexão não está mais disponível no mapa aplicado.");
            rebuildRoomOptions();
            return;
        }
        if (!canEnterMapRoom(targetRoomId)) {
            setStory("NAVEGAÇÃO // PASSAGEM BLOQUEADA",
                    mapRoomAccessRequirement(targetRoomId));
            rebuildRoomOptions();
            return;
        }
        if (targetRoomId == 2) {
            enterSecondRoom(false, null);
            if (!inCombat && customText != null && !customText.isBlank()) {
                setStory("LOCAL // " + target.title, customText);
                rebuildRoomOptions();
            }
            return;
        }
        if (targetRoomId == 1 && currentRoom == 2 && secondRoomVisited) {
            returnToFirstRoom();
            if (customText != null && !customText.isBlank()) {
                setStory("LOCAL // " + target.title, customText);
                rebuildRoomOptions();
            }
            return;
        }
        currentRoom = targetRoomId;
        if (targetRoomId > 6)
            visitedCustomRooms.add(targetRoomId);
        if (targetRoomId == 3) {
            if (knightBypassedAwaitingEntry) {
                knightBypassedAwaitingEntry = false;
                enterThirdRoomAfterKnight();
            }
            thirdRoomVisited = true;
        }
        if (targetRoomId == 4)
            fourthRoomVisited = true;
        if (targetRoomId == 5)
            room5Visited = true;
        if (targetRoomId == 6)
            room5WarehouseVisited = true;
        String narrative = customText == null || customText.isBlank() ? target.text : customText;
        if (narrative == null || narrative.isBlank()) {
            narrative = "Você atravessa a conexão e chega a " + target.title + ".";
        }
        setStory("LOCAL // " + target.title, narrative);
        addEvent("LOCAL // Você entrou em " + target.title + " pela conexão do mapa.");
        updateSituationDisplay();
        rebuildRoomOptions();
    }

    private void startCustomCombat(String enemyId, String openingText) {
        MapLayout.EnemyDefinition enemy = mapLayout().enemies.get(enemyId);
        if (enemy == null)
            enemy = mapLayout().enemies.get("white_goo");
        if (enemy == null)
            return;
        activeEnemyProfileId = enemy.id;
        resolveEligibleMapEnemyDayBuffs(enemy);
        pendingEnemyDeathEnding = "";
        configuredEnemyActionBonus = 0;
        configuredEnemyForcedAbilityIndex = -1;
        customEnemyTurnCounter = 0;
        customEnemyAbilityLastUsedTurn.clear();
        customEnemyAbilityUses.clear();
        customEnemyGrabActive = false;
        customEnemyGrabAbilityIndex = -1;
        customEnemyGrabDamageTaken = 0;
        combatOrigin = CombatOrigin.CUSTOM_PROFILE;
        knightGrabbed = false;
        knightGrabDamage = 0;
        knightLastGrabInfection = 0;
        knightChargeBonus = 0;
        knightPrecisionAgilityPenalty = false;
        knightStunTurns = 0;
        startCombat(combatOrigin, false);
        String narrative = openingText == null || openingText.isBlank()
                ? enemy.openingText
                : openingText;
        if (narrative != null && !narrative.isBlank()) {
            setStory("COMBATE // " + enemy.name.toUpperCase(), narrative);
        }
        addEvent("COMBATE // Encontro personalizado: " + enemy.name + ".");
        rebuildRoomOptions();
    }

    private void rebuildFirstRoomOptions() {
        if (gooStage == GooStage.ATTACHED_FIRST) {
            addCampaignEnergyActionOption("r1.goo.resist_first",
                    "RESISTIR!  [3 ENERGIA]", 3, this::resistGooFirstAttempt);
            return;
        }
        if (gooStage == GooStage.RETRY) {
            addCampaignEnergyActionOption("r1.goo.resist_retry",
                    "TENTAR NOVAMENTE  [5 ENERGIA]", 5, this::resistGooSecondAttempt);
            return;
        }
        if (gooStage == GooStage.OFFER) {
            addCampaignActionOption("r1.goo.touch", "TOCAR NA GOSMA", this::touchGoo);
            addCampaignActionOption("r1.goo.leave", "DEIXAR A GOSMA", this::leaveGoo);
            return;
        }
        if (gooStage == GooStage.WARNING) {
            addCampaignActionOption("r1.goo.confirm", "TOCAR MESMO ASSIM", this::confirmGooTouch);
            addCampaignActionOption("r1.goo.leave", "DEIXAR A GOSMA", this::leaveGoo);
            return;
        }

        if (!gooEnemyDefeated) {
            if (!ductsChecked) {
                addCampaignActionOption("r1.inspect.ducts", "VERIFICAR OS DUTOS", this::checkDucts);
            }
            if (!documentsChecked) {
                String label = "Sujeito de Teste".equalsIgnoreCase(character.className)
                        ? "VERIFICAR OS PAPÉIS"
                        : "VERIFICAR OS DOCUMENTOS";
                addCampaignActionOption("r1.inspect.documents", label, this::checkDocuments);
            }
            if (!capsuleChecked) {
                addCampaignActionOption("r1.inspect.capsule", "VERIFICAR A CÁPSULA", this::checkCapsule);
            }
            if (!cameraChecked) {
                addCampaignActionOption("r1.inspect.camera",
                        "VERIFICAR A MÁQUINA DE FOTOS", this::checkCamera);
            }
            if (gooStage == GooStage.UNSEEN) {
                addCampaignActionOption("r1.inspect.goo", "VERIFICAR A GOSMA", this::inspectGoo);
            }
        }

        if (ductPromptPending) {
            addCampaignActionOption("r1.duct.continue", "CONTINUAR", this::showDuctPrompt);
        } else if (ductPromptShown && !secondDuctChecked && allInitialInspectionsDone()) {
            addCampaignActionOption("r1.duct.check_again",
                    "VERIFICAR OS DUTOS NOVAMENTE", this::checkDuctsAgain);
        } else if (secondDuctChecked && !gooEnemyDefeated) {
            addCampaignActionOption("r1.duct.fight", "LUTAR",
                    () -> startCombat(CombatOrigin.INITIAL_DUCT));
        } else if (gooEnemyDefeated && !thirdDuctChecked) {
            addCampaignActionOption("r1.duct.third_check",
                    "VERIFICAR O DUTO PELA TERCEIRA VEZ", this::checkDuctsThirdTime);
        }

        if (doorUnlocked || thirdDuctChecked || knightWaitingAtRoom2) {
            addCampaignActionOption("r1.room.proceed", "PROSSEGUIR PARA A PRÓXIMA SALA",
                    () -> enterSecondRoom(false, null));
        }

        if (baseUnlocked) {
            addBaseOptions();
        }

        if (optionsPanel.getComponentCount() == 0) {
            optionsPanel.add(createOptionNotice(
                    "Nenhuma ação nova disponível nesta sala.", DIM_GREEN, 2));
        }
    }

    private void addBaseOptions() {
        if (hasItem("Livro de medicina")) {
            if (medicineBookBonus < 1) {
                int stage = medicineBookHalfProgress ? 1 : 0;
                if (stage == 1 && !canReadSecondMedicineBookCopy(
                inventory.getOrDefault("Livro de medicina", 0))) {
                    optionsPanel.add(createOptionNotice(
                            "Você já concluiu uma cópia. Encontre outro Livro de medicina para completar os 50% restantes.",
                            DIM_GREEN, 2));
                } else {
                    int energyCost = medicineBookEnergyCost(stage);
                    int requiredReads = medicineBookReadsRequired(stage);
                    addCampaignEnergyActionOption("r1.base.read_medicine",
                            "LER LIVRO DE MEDICINA " + (stage + 1) + "/2  ["
                                    + energyCost + " ENERGIA]  (" + medicineBookReadProgress
                                    + "/" + requiredReads + ")",
                            energyCost, () -> useMedicineBook(null, false));
                }
            } else {
                addCampaignActionOption("r1.base.separate_medicine_pages",
                        "SEPARAR AS PÁGINAS DO LIVRO DE MEDICINA  [1d8]",
                        this::separateMedicineBookPages);
            }
        }
        if (hasItem("Peso de academia")) {
            int trainingCost = gymWeightEnergyCost(gymEnergyGainPoints);
            int requiredUses = gymWeightUsesRequired(gymEnergyGainPoints);
            String trainingLabel = "TREINAR COM PESO  [" + trainingCost + " ENERGIA]  ("
                    + gymTrainingUsesProgress + "/" + requiredUses + "; energia máxima +"
                    + gymEnergyGainPoints + ")";
            if (isGymTrainingBlocked(gymRecoveryBlockedDay, currentDay)) {
                // O botão permanece acionável no dia de descanso para mostrar a mensagem de recuperação,
                // mesmo que o jogador não tenha energia suficiente para uma sessão normal.
                addCampaignActionOption("r1.base.train_weight", trainingLabel,
                        () -> useGymWeight(null));
            } else {
                addCampaignEnergyActionOption("r1.base.train_weight", trainingLabel,
                        trainingCost, () -> useGymWeight(null));
            }
        }
        if (!firstRoomContainerCollected && unlockedIdeaCrafts.contains("Suco de laranja")) {
            addCampaignActionOption("r1.base.collect_container",
                    "PEGAR RECIPIENTE DE VIDRO  [1/3]", this::collectFirstRoomContainer);
        }
        if (currentInfection > 0) {
            boolean canRemoveBodyLatex = currentEnergy > 1;
            addCampaignActionOption("r1.base.remove_latex",
                    "REMOVER LÁTEX DO CORPO  [3 ENERGIA / 2% + MEDICINA]",
                    canRemoveBodyLatex,
                    canRemoveBodyLatex
                            ? "Escolha no pop-up quanto de energia deseja gastar (de 1 até "
                                    + (currentEnergy - 1)
                                    + "). Cada 3 de energia removem aproximadamente 2% de infecção. Medicina só concede bônus se gastar pelo menos 30% da energia máxima ("
                                    + Math.ceil(getMaxEnergy() * 0.30) + " de energia)."
                            : "É necessário ter pelo menos 2 de energia para gastar 1 e manter 1 ponto restante.",
                    this::removeLatexAtBase);
        }
        if ((improvisedArmorActive && armorInfectionAbsorbed > 0)
                || (cardboardShieldActive && shieldInfectionAbsorbed > 0)
                || (hasItem("Escudo aprimorado") && improvedShieldInfectionAbsorbed > 0)) {
            boolean canCleanEquipment = currentEnergy >= 4;
            addCampaignActionOption("r1.base.clean_equipment",
                    "LIMPAR ESCUDO / ARMADURA  [2 ENERGIA / 1%]",
                    canCleanEquipment,
                    canCleanEquipment
                            ? "Remove o látex acumulado no escudo e na armadura, usando no máximo metade da energia atual."
                            : "É necessário ter pelo menos 4 de energia para remover 1% de látex.",
                    this::cleanDefensiveEquipment);
        }
        if (!ventilationSealed && gooWallPresent) {
            boolean materialAvailable = hasRemovalMaterial();
            if (!materialAvailable) {
                addCampaignActionOption("r1.base.remove_wall_goo",
                        "RETIRAR A GOSMA DA PAREDE  [4 ENERGIA]", false,
                        "É necessário ter um caco de plástico ou pedaço de papelão.", this::removeWallGoo);
            } else {
                addCampaignEnergyActionOption("r1.base.remove_wall_goo",
                        "RETIRAR A GOSMA DA PAREDE  [4 ENERGIA]",
                        4, this::removeWallGoo);
            }
        }
        if (!ventilationSealed && floorGooPresent) {
            addCampaignEnergyActionOption("r1.base.clean_floor_goo",
                    "RETIRAR VESTÍGIOS DE GOSMA DO CHÃO  [6 ENERGIA]",
                    6, this::cleanFloorGoo);
        }
        if (!ventilationSealed) {
            boolean hasSealMaterial = getFallbackVentilationCardboard() >= 6;
            String sealLabel = "TAMPAR A VENTILAÇÃO  [5 ENERGIA + 6 PAPELÃO]";
            if (!hasSealMaterial) {
                addCampaignActionOption("r1.base.seal_vent", sealLabel, false,
                        "É necessário ter 6 pedaços de papelão.", this::sealVentilation);
            } else {
                addCampaignEnergyActionOption("r1.base.seal_vent",
                        sealLabel, 5, this::sealVentilation);
            }
        }
        if (isEngineer() && room5ComputerBroken && !room5ComputerCollected) {
            addCampaignEnergyActionOption("r1.base.repair_computer",
                    "CONCERTAR O COMPUTADOR  [15 ENERGIA]", 15, this::repairRoom5Computer);
        }
        if (room5ComputerCollected && !baseComputerConnected) {
            addCampaignEnergyActionOption("r1.base.connect_computer",
                    "CONECTAR O COMPUTADOR  [3 ENERGIA]", 3, this::connectBaseComputer);
        } else if (baseComputerConnected) {
            addCampaignActionOption("r1.base.open_computer", "MEXER NO COMPUTADOR",
                    this::openComputerHud);
        }
        if (isEngineer() && hasItem("Mini robô")) {
            if (robotBroken) {
                int repairCost = robotRepairPlateCost(robotTotalUpgrades);
                boolean canRepair = inventory.getOrDefault("Placa de ferro", 0) >= repairCost;
                addCampaignActionOption("r1.base.repair_robot",
                        "REPARAR O MINI ROBÔ  [" + repairCost + " PLACA(S) DE FERRO]",
                        canRepair,
                        canRepair ? "Substituir as peças danificadas e reiniciar o OverHeat."
                                : "São necessárias " + repairCost + " placa(s) de ferro para reparar o robô.",
                        this::repairRobot);
            }
            addCampaignActionOption("r1.base.upgrade_robot", "APRIMORAR O ROBÔ",
                    this::openRobotUpgradeHud);
        }
        boolean hasCraftAvailable = buildCraftRecipes().stream().anyMatch(this::canCraft);
        addCampaignActionOption("r1.base.craft", "CRAFTAR ALGO", true,
                hasCraftAvailable ? "Há pelo menos uma receita disponível para craftar."
                        : "Nenhuma receita pode ser craftada com os materiais e energia atuais.",
                this::openCraftHud, hasCraftAvailable);
        if (hasRemainingIdeaCrafts()) {
            boolean available = currentDay - lastIdeaDay >= 2;
            addCampaignActionOption("r1.base.think_idea",
                    "PENSAR EM ALGUMA IDEIA  [1 USO A CADA 2 DIAS]", available,
                    available ? "Tentar desenvolver uma nova receita."
                            : "Você precisa esperar até completar dois dias desde a última tentativa.",
                    this::thinkOfIdea);
        }
        addCampaignActionOption("r1.base.sleep",
                hasItem("Cama de algodão") ? "DORMIR NA CAMA DE ALGODÃO" : "DORMIR",
                this::sleepAtBase);
    }

    private void repairRoom5Computer() {
        if (currentRoom != 1 || !baseUnlocked || !isEngineer()
                || !room5ComputerBroken || room5ComputerCollected)
            return;
        if (!spendEnergy(15, "consertar o computador destruído"))
            return;
        room5ComputerBroken = false;
        room5ComputerCollected = true;
        baseUnlocked = true;
        baseComputerConnected = true;
        addItem("Computador de laboratório", 1);
        String result = "Você pega o computador, o leva para sua base e começa a concertar ele, "
                + "e após bastante tempo você finalmente concerta ele, deixando o computador "
                + "utilizável novamente.";
        setStory("BASE // COMPUTADOR CONSERTADO", result);
        addEvent("COMPUTADOR // O Engenheiro consertou e reconectou o computador. Ele está utilizável novamente.");
        rebuildRoomOptions();
    }

    private void connectBaseComputer() {
        if (currentRoom != 1 || !baseUnlocked || !room5ComputerCollected || baseComputerConnected)
            return;
        if (!spendEnergy(3, "conectar o computador na base"))
            return;
        baseComputerConnected = true;
        setStory("BASE // COMPUTADOR CONECTADO",
                "Você pega as coisas do computador e o conecta na sua base, e começa a desejar no fundo da sua alma para que ele dê vídeo. . . E por muita sorte o computador liga");
        addEvent("COMPUTADOR // Conectado à base. O sistema iniciou normalmente.");
        rebuildRoomOptions();
    }

    private void openComputerHud() {
        if (currentRoom != 1 || !baseComputerConnected || inCombat)
            return;
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner);
        dialog.setUndecorated(true);
        dialog.setModalityType(Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(10, 12));
        root.setBackground(TERMINAL_BLACK);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(TERMINAL_GREEN, 2),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));
        JLabel title = sectionHeading("> COMPUTADOR // LAB_SETOR2");
        title.setFont(rpgFont(17, Font.BOLD));
        root.add(title, BorderLayout.NORTH);

        String initialComputerText;
        if (computerTraining2Watched) {
            initialComputerText = "TREINAMENTOS PRIMÁRIOS // CONCLUÍDOS\n\nVocê já assistiu aos dois vídeos primários para cientistas. O segundo treinamento concedeu +1 em Autocontrole.";
        } else if (computerTraining2Found) {
            initialComputerText = "ARQUIVO ENCONTRADO:\nTreinamento Número 2 Para Cientistas - Oque fazer nos seus primeiros dias\n\nDuração: 20 minutos\n\nO vídeo foi marcado para assistir depois.";
        } else if (computerTrainingWatched) {
            initialComputerText = "TREINAMENTO N°1 // CONCLUÍDO\n\nVocê já assistiu ao primeiro treinamento. Volte a garimpar os arquivos do computador para procurar outros materiais.";
        } else if (computerFilesViewed) {
            initialComputerText = "ARQUIVO ENCONTRADO:\nTreinamento Número 1° Para Cientistas - Precauções e Preparos\n\nDuração: 16 minutos\n\nO vídeo foi marcado para assistir depois.";
        } else {
            initialComputerText = "O computador está ligado. A área de trabalho exibe alguns atalhos e arquivos do laboratório.";
        }
        JTextArea description = new JTextArea(initialComputerText);
        description.setEditable(false);
        description.setFocusable(false);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setOpaque(false);
        description.setForeground(TERMINAL_GREEN);
        description.setFont(rpgFont(13, Font.PLAIN));
        description.setBorder(BorderFactory.createEmptyBorder(8, 2, 8, 2));
        JScrollPane descriptionScroll = new JScrollPane(description);
        descriptionScroll.setBorder(BorderFactory.createLineBorder(DIM_GREEN, 1));
        descriptionScroll.setBackground(TERMINAL_BLACK);
        descriptionScroll.getViewport().setBackground(TERMINAL_BLACK);
        descriptionScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        descriptionScroll.getVerticalScrollBar().setUnitIncrement(18);
        root.add(descriptionScroll, BorderLayout.CENTER);

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.Y_AXIS));
        JScrollPane actionsScroll = new JScrollPane(actions);
        actionsScroll.setBorder(BorderFactory.createEmptyBorder());
        actionsScroll.setOpaque(false);
        actionsScroll.getViewport().setOpaque(false);
        actionsScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        actionsScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        actionsScroll.getVerticalScrollBar().setUnitIncrement(18);
        JLabel computerStatus = new JLabel("Energia atual: " + currentEnergy + " | Dia " + currentDay);
        computerStatus.setFont(rpgFont(10, Font.PLAIN));
        computerStatus.setForeground(DIM_GREEN);

        JButton internet = createButton("> TENTAR ACESSAR INTERNET", 12);
        internet.setAlignmentX(Component.CENTER_ALIGNMENT);
        internet.addActionListener(event -> {
            String narrative = "Você tenta acessar mas não tem conexão a internet... e isso lhe faz pensar um pouco, já faz décadas que você está congelado (provavelmente) nesse laboratório, e mesmo assim tem energia nesse local, deve ter alguma criatura ou ser humano que esteja vivo mantendo esse lugar de pé, você não sabe se isso te deixa preocupado ou animado, mas de qualquer forma, você clica no símbolo de internet, e lá está, uma rede de pé chamada \"Lab_Setor2\", você tenta conectar mas acaba pedindo senha... Será que é uma boa ideia tentar conectar e revelar que ainda tem alguma alma viva nesse laboratório?";
            description.setText(narrative
                    + "\n\nREDE WI-FI: Lab_Setor2\nSTATUS: Conexão protegida por senha.\n\nNenhuma conexão foi estabelecida.");
            description.setCaretPosition(0);
        });

        JButton files = createButton("> OLHAR OS ARQUIVOS DO COMPUTADOR", 12);
        files.setAlignmentX(Component.CENTER_ALIGNMENT);
        JButton back = createButton("> VOLTAR", 12);
        back.setAlignmentX(Component.CENTER_ALIGNMENT);

        files.addActionListener(event -> {
            computerFilesViewed = true;
            String narrative;
            if (computerTrainingWatched && !computerTraining2Found) {
                computerTraining2Found = true;
                narrative = "Você volta a mexer nos arquivos e depois de mais um pouco de trabalho você acha o vídeo de treinamento N°2, você pode assistir ele depois";
                description.setText(narrative
                        + "\n\nARQUIVO ENCONTRADO: Treinamento Número 2 Para Cientistas - Oque fazer nos seus primeiros dias"
                        + "\nDURAÇÃO: 20 minutos\nSTATUS: Disponível para assistir.");
                if (!hasComputerTraining2Button(actions)) {
                    int backIndex = actions.getComponentZOrder(back);
                    if (backIndex < 0)
                        backIndex = actions.getComponentCount();
                    actions.add(Box.createVerticalStrut(7), backIndex);
                    actions.add(createComputerTraining2Button(
                            description, actions, actionsScroll, computerStatus), backIndex + 1);
                }
            } else if (computerTraining2Found) {
                narrative = "Você volta a consultar os arquivos e encontra novamente o segundo vídeo de treinamento.";
                description.setText(narrative
                        + "\n\nARQUIVO: Treinamento Número 2 Para Cientistas - Oque fazer nos seus primeiros dias"
                        + "\nDURAÇÃO: 20 minutos\nSTATUS: "
                        + (computerTraining2Watched ? "Concluído." : "Disponível para assistir."));
                if (!hasComputerTraining2Button(actions)) {
                    int backIndex = actions.getComponentZOrder(back);
                    if (backIndex < 0)
                        backIndex = actions.getComponentCount();
                    actions.add(Box.createVerticalStrut(7), backIndex);
                    actions.add(createComputerTraining2Button(
                            description, actions, actionsScroll, computerStatus), backIndex + 1);
                }
            } else {
                narrative = "Cientista".equalsIgnoreCase(character.className)
                        ? "Você começa a garimpar os arquivos do computador, acha muitas coisas cientificas e de estudos, mas um dos arquivos acha sua atenção, ele se chama \"Treinamento Número 1° Para Cientistas - Precauções e Preparos\", você acaba sentido uma onda de nostalgia, já que foi o 1° video de treinamento que te passaram, e acaba decidindo re-assistir o vídeo depois, já que ele tem 16 minutos de duração"
                        : "Você começa a garimpar os arquivos do computador, acha muitas coisas cientificas e de estudos, mas um dos arquivos acha sua atenção, ele se chama \"Treinamento Número 1° Para Cientistas - Precauções e Preparos\", você decide assistir o vídeo depois, já que ele tem 16 minutos de duração";
                description.setText(narrative
                        + "\n\nARQUIVO: Treinamento Número 1° Para Cientistas - Precauções e Preparos\nDURAÇÃO: 16 minutos\nSTATUS: "
                        + (computerTrainingWatched ? "Concluído." : "Disponível para assistir."));
                if (!hasComputerTrainingButton(actions)) {
                    int backIndex = actions.getComponentZOrder(back);
                    if (backIndex < 0)
                        backIndex = actions.getComponentCount();
                    actions.add(Box.createVerticalStrut(7), backIndex);
                    actions.add(createComputerTrainingButton(
                            description, actions, actionsScroll, computerStatus), backIndex + 1);
                }
            }
            refreshComputerActionButtons(actions, actionsScroll, computerStatus);
            description.setCaretPosition(0);
        });

        back.addActionListener(event -> {
            description.setText("Você sai do computador, decidindo fazer alguma outra coisa por enquanto.");
            description.setCaretPosition(0);
            for (Component component : actions.getComponents())
                component.setEnabled(false);
            Timer closeTimer = new Timer(1100, closeEvent -> {
                dialog.dispose();
                rebuildRoomOptions();
            });
            closeTimer.setRepeats(false);
            closeTimer.start();
        });

        actions.add(internet);
        actions.add(Box.createVerticalStrut(7));
        actions.add(files);
        if (computerTraining2Found) {
            actions.add(Box.createVerticalStrut(7));
            actions.add(createComputerTraining2Button(
                    description, actions, actionsScroll, computerStatus));
        } else if (computerFilesViewed && !computerTrainingWatched) {
            actions.add(Box.createVerticalStrut(7));
            actions.add(createComputerTrainingButton(
                    description, actions, actionsScroll, computerStatus));
        }
        actions.add(Box.createVerticalStrut(7));
        actions.add(back);
        refreshComputerActionButtons(actions, actionsScroll, computerStatus);

        actionsScroll.setPreferredSize(new Dimension(680, 158));
        JPanel computerControls = new JPanel(new BorderLayout(0, 4));
        computerControls.setOpaque(false);
        computerControls.add(actionsScroll, BorderLayout.CENTER);
        computerControls.add(computerStatus, BorderLayout.SOUTH);
        root.add(computerControls, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        Rectangle usableScreen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        dialog.setSize(Math.max(320, Math.min(760, usableScreen.width - 32)),
                Math.max(420, Math.min(560, usableScreen.height - 48)));
        dialog.setLocationRelativeTo(owner == null ? this : owner);
        dialog.setVisible(true);
    }

    private void refreshComputerActionButtons(
            JPanel actions, JScrollPane actionsScroll, JLabel computerStatus) {
        for (Component component : actions.getComponents()) {
            if (!(component instanceof JButton button))
                continue;
            String text = button.getText();
            if (text.contains("TREINAMENTO N°1")) {
                button.setText(computerTrainingWatched
                        ? "> TREINAMENTO N°1 // CONCLUÍDO"
                        : "> ASSISTIR AO TREINAMENTO N°1  [12 ENERGIA]");
                button.setEnabled(!computerTrainingWatched && currentEnergy > 12);
            } else if (text.contains("TREINAMENTO N°2")) {
                button.setText(computerTraining2Watched
                        ? "> TREINAMENTO N°2 // CONCLUÍDO"
                        : "> ASSISTIR AO TREINAMENTO N°2  [14 ENERGIA]");
                button.setEnabled(!computerTraining2Watched && computerTrainingWatched
                        && computerTraining2Found && currentEnergy > 14);
            }
        }
        computerStatus.setText("Energia atual: " + currentEnergy + " | Dia " + currentDay);
        actions.revalidate();
        actions.repaint();
        actionsScroll.revalidate();
        actionsScroll.repaint();
    }

    private boolean hasComputerTrainingButton(JPanel actions) {
        for (Component component : actions.getComponents()) {
            if (component instanceof JButton button
                    && button.getText().contains("TREINAMENTO N°1"))
                return true;
        }
        return false;
    }

    private boolean hasComputerTraining2Button(JPanel actions) {
        for (Component component : actions.getComponents()) {
            if (component instanceof JButton button
                    && button.getText().contains("TREINAMENTO N°2"))
                return true;
        }
        return false;
    }

    private JButton createComputerTrainingButton(JTextArea description,
            JPanel actions, JScrollPane actionsScroll, JLabel computerStatus) {
        JButton training = createButton(computerTrainingWatched
                ? "> TREINAMENTO N°1 // CONCLUÍDO"
                : "> ASSISTIR AO TREINAMENTO N°1  [12 ENERGIA]", 12);
        training.setAlignmentX(Component.CENTER_ALIGNMENT);
        training.setEnabled(!computerTrainingWatched && currentEnergy > 12);
        training.addActionListener(videoEvent -> {
            if (computerTrainingWatched || !spendEnergy(12, "assistir ao treinamento científico nº 1"))
                return;
            computerTrainingWatched = true;
            autocontrolTrainingProgress = Math.min(100, autocontrolTrainingProgress + 50);
            boolean cardboardChestplateUnlocked = unlockedIdeaCrafts.add("Peitoral de papelão");
            String video = "Você entra nos arquivos e dá play no vídeo, ele explica sobre a base do látex, método de propagação e prevenções contra ele, nisso você acaba aprendendo bastante sobre essas coisas, sendo que usar varias camadas de proteção são a melhor forma de não ser infectado mais rápido, isso até lhe dá uma ideia de peitoral de papelão";
            video += ", por fim você ouve algo meio assustador no vídeo, " + (char) 34
                    + "Caso alguma dessas criaturas consiga manter contato com você por muito tempo, elas podem começar a mudar o seu Dna, a partir dessa etapa da infecção a pessoa não tem mais salvação, e é recomendado descartar o infectado"
                    + (char) 34
                    + ", você acaba encerrando o vídeo por ali. (Progresso para um ponto em Autocontrole: 50%)";
            description.setText("TREINAMENTO N°1 // CONCLUÍDO\n\n" + video
                    + "\n\nENERGIA GASTA: 12\nPROGRESSO DE AUTOCONTROLE: 50%");
            description.setCaretPosition(0);
            refreshSkillSheet();
            if (cardboardChestplateUnlocked) {
                addEvent("TREINAMENTO // Nova receita desbloqueada: **Peitoral de papelão** (8 papelões ou pedaços de papelão).");
            } else {
                addEvent("TREINAMENTO // Receita confirmada: **Peitoral de papelão** já consta entre suas receitas conhecidas.");
            }
            // Atualiza os botões da sala/base imediatamente após o desbloqueio.
            rebuildRoomOptions();
            refreshComputerActionButtons(actions, actionsScroll, computerStatus);
        });
        return training;
    }

    private JButton createComputerTraining2Button(JTextArea description,
            JPanel actions, JScrollPane actionsScroll, JLabel computerStatus) {
        JButton training = createButton(computerTraining2Watched
                ? "> TREINAMENTO N°2 // CONCLUÍDO"
                : "> ASSISTIR AO TREINAMENTO N°2  [14 ENERGIA]", 12);
        training.setAlignmentX(Component.CENTER_ALIGNMENT);
        training.setEnabled(!computerTraining2Watched && computerTrainingWatched
                && computerTraining2Found && currentEnergy > 14);
        training.addActionListener(videoEvent -> {
            if (!computerTrainingWatched || !computerTraining2Found || computerTraining2Watched
                    || !spendEnergy(14, "assistir ao treinamento científico nº 2"))
                return;

            computerTraining2Watched = true;
            autocontrolTrainingProgress = 0;
            permanentSkillBonuses.merge("Autocontrole", 1, Integer::sum);

            String video = "Você aperta play ao 2° vídeo de treinamento, ele começa falando o básico do trabalho de cientista, mexer na matéria do látex e modificação do dna, falando as combinações que mais tem chances de sucessões contra a Pale, junto eles mostram um Test subject sendo a vitima do teste, e depois de injetarem uma seringa nele, ele lentamente vira látex, é desconfortável vendo ele resistir e batendo no vídeo, e em contraste os cientistas falando que pequenos sacrifícios são necessários para \"Salvar a humanidade\", junto eles reforçam passos de segurança para não ser infectado, mas em 1 trecho do vídeo você percebe algo interessante, escrito em um quadro tem escrito: \"Lab_Setor2 | Senha: 67134832\", Você rapidamente anota em um bloco de notas é continua o vídeo até o final...";
            String result = "TREINAMENTO N°2 // CONCLUÍDO\n\n" + video
                    + "\n\nENERGIA GASTA: 14\nAUTOCONTROLE: +1\n\nVocê concluiu a saga dos dois vídeos primários de treinamento.";
            description.setText(result);
            description.setCaretPosition(0);

            refreshSkillSheet();
            updateStatusDisplay();
            updateSituationDisplay();
            addEvent(
                    "TREINAMENTO // Vídeo científico nº 2 concluído. Autocontrole +1. Senha anotada: Lab_Setor2 / 67134832.");

            refreshComputerActionButtons(actions, actionsScroll, computerStatus);
        });
        return training;
    }

    private void cleanDefensiveEquipment() {
        if (currentRoom != 1 || !baseUnlocked)
            return;
        int cleanableArmorLatex = improvisedArmorActive ? armorInfectionAbsorbed : 0;
        int cleanableCardboardShieldLatex = cardboardShieldActive ? shieldInfectionAbsorbed : 0;
        int cleanableImprovedShieldLatex = hasItem("Escudo aprimorado") ? improvedShieldInfectionAbsorbed : 0;
        int cleanableShieldLatex = cleanableCardboardShieldLatex + cleanableImprovedShieldLatex;
        int totalStoredLatex = cleanableArmorLatex + cleanableShieldLatex;
        int energyBudget = currentEnergy / 2;
        int energyCost = Math.min(energyBudget, totalStoredLatex * 2);
        energyCost -= energyCost % 2;
        int removedLatex = energyCost / 2;
        if (removedLatex <= 0) {
            showCombatNotice("ENERGIA INSUFICIENTE",
                    "Você precisa de pelo menos 4 de energia para remover 1% de látex do equipamento.");
            return;
        }
        if (!spendEnergy(energyCost, "limpar o escudo e a armadura"))
            return;
        int remainingToRemove = removedLatex;
        int improvedShieldRemoved = Math.min(cleanableImprovedShieldLatex, remainingToRemove);
        if (hasItem("Escudo aprimorado"))
            improvedShieldInfectionAbsorbed -= improvedShieldRemoved;
        remainingToRemove -= improvedShieldRemoved;
        int cardboardShieldRemoved = Math.min(cleanableCardboardShieldLatex, remainingToRemove);
        if (cardboardShieldActive)
            shieldInfectionAbsorbed -= cardboardShieldRemoved;
        remainingToRemove -= cardboardShieldRemoved;
        int armorRemoved = Math.min(cleanableArmorLatex, remainingToRemove);
        if (improvisedArmorActive)
            armorInfectionAbsorbed -= armorRemoved;
        int shieldRemoved = improvedShieldRemoved + cardboardShieldRemoved;
        String result = "Você pega e começa a arrancar o latex de seu escudo/armadura, deixando ele mais limpo e pronto para a próxima batalha, quantidade retirada: **"
                + removedLatex + "%**.\n\n"
                + "- Látex retirado da armadura: **" + armorRemoved + "%**\n"
                + "- Látex retirado do escudo: **" + shieldRemoved + "%**"
                + (hasItem("Escudo aprimorado") || cleanableImprovedShieldLatex > 0
                        ? "\n  - Escudo aprimorado: **" + improvedShieldRemoved + "%**"
                        : "")
                + "\n- Energia gasta: **" + energyCost + "**.";
        setStory("BASE // LIMPEZA DO EQUIPAMENTO", result);
        addEvent("BASE // Você removeu " + removedLatex + "% de látex dos equipamentos (armadura: "
                + armorRemoved + "%, escudo: " + shieldRemoved + "%). Energia gasta: " + energyCost + ".");
        updateStatusDisplay();
        updateSituationDisplay();
        refreshEquipmentPanel();
        rebuildRoomOptions();
    }

    private int getMinimumEnergyToClearInfection(int availableEnergy) {
        if (currentInfection <= 0 || availableEnergy <= 0)
            return 1;
        int medicineThreshold = (int) Math.ceil(getMaxEnergy() * 0.30);
        int medicine = Math.max(0, getSkillValue("Medicina"));
        for (int energy = 1; energy <= availableEnergy; energy++) {
            int guaranteedEnergyRemoval = (energy * 2) / 3;
            int medicineBonus = energy >= medicineThreshold ? medicine : 0;
            if (guaranteedEnergyRemoval + medicineBonus >= currentInfection) {
                return energy;
            }
        }
        // A quantidade de energia disponível não basta para zerar tudo;
        // nesse caso, o máximo continua sendo a energia que pode ser gasta.
        return availableEnergy;
    }

    private void removeLatexAtBase() {
        if (currentRoom != 1 || !baseUnlocked || currentInfection <= 0)
            return;
        int availableEnergy = Math.max(0, currentEnergy - 1);
        int minimumNeeded = getMinimumEnergyToClearInfection(availableEnergy);
        int maximumSpend = Math.min(availableEnergy, minimumNeeded);
        if (maximumSpend < 1 || GraphicsEnvironment.isHeadless()) {
            showCombatNotice("ENERGIA INSUFICIENTE",
                    "É necessário ter pelo menos 2 de energia para gastar 1 e manter 1 ponto restante.");
            return;
        }

        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner);
        dialog.setUndecorated(true);
        dialog.setModalityType(Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(TERMINAL_BLACK);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(TERMINAL_GREEN, 2),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)));

        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        JLabel title = sectionHeading("> REMOÇÃO DE LÁTEX // BASE");
        title.setFont(rpgFont(17, Font.BOLD));
        header.add(title, BorderLayout.CENTER);
        JLabel close = new JLabel("X", SwingConstants.CENTER);
        close.setFont(rpgFont(14, Font.BOLD));
        close.setForeground(DIM_GREEN);
        close.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        close.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        close.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                dialog.dispose();
            }
        });
        header.add(close, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        JLabel explanation = new JLabel("Escolha quanta energia deseja utilizar:");
        explanation.setFont(rpgFont(12, Font.PLAIN));
        explanation.setForeground(TERMINAL_GREEN);
        explanation.setAlignmentX(Component.LEFT_ALIGNMENT);
        center.add(explanation);
        center.add(Box.createVerticalStrut(12));

        JLabel selectedValue = new JLabel();
        selectedValue.setFont(rpgFont(20, Font.BOLD));
        selectedValue.setForeground(ENERGY_COLOR);
        selectedValue.setAlignmentX(Component.CENTER_ALIGNMENT);
        center.add(selectedValue);
        center.add(Box.createVerticalStrut(7));

        JSlider energySlider = new JSlider(1, maximumSpend, Math.min(maximumSpend,
                Math.max(1, (int) Math.ceil(getMaxEnergy() * 0.30))));
        energySlider.setOpaque(false);
        energySlider.setForeground(TERMINAL_GREEN);
        energySlider.setMajorTickSpacing(Math.max(1, maximumSpend / 5));
        energySlider.setMinorTickSpacing(1);
        energySlider.setPaintTicks(true);
        energySlider.setPaintLabels(false);
        energySlider.setSnapToTicks(true);
        energySlider.setFocusable(false);
        energySlider.setAlignmentX(Component.LEFT_ALIGNMENT);
        energySlider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        center.add(energySlider);

        JPanel limits = new JPanel(new BorderLayout());
        limits.setOpaque(false);
        JLabel minimum = new JLabel("1 energia");
        minimum.setFont(rpgFont(10, Font.PLAIN));
        minimum.setForeground(DIM_GREEN);
        JLabel maximum = new JLabel(maximumSpend + " energia");
        maximum.setFont(rpgFont(10, Font.PLAIN));
        maximum.setForeground(DIM_GREEN);
        limits.add(minimum, BorderLayout.WEST);
        limits.add(maximum, BorderLayout.EAST);
        limits.setAlignmentX(Component.LEFT_ALIGNMENT);
        center.add(limits);
        center.add(Box.createVerticalStrut(12));

        JLabel estimate = new JLabel();
        estimate.setFont(rpgFont(11, Font.PLAIN));
        estimate.setForeground(DIM_GREEN);
        estimate.setAlignmentX(Component.LEFT_ALIGNMENT);
        center.add(estimate);

        int medicineThreshold = (int) Math.ceil(getMaxEnergy() * 0.30);
        JLabel medicineStatus = new JLabel();
        medicineStatus.setFont(rpgFont(11, Font.BOLD));
        medicineStatus.setForeground(DIM_GREEN);
        medicineStatus.setAlignmentX(Component.LEFT_ALIGNMENT);
        center.add(Box.createVerticalStrut(5));
        center.add(medicineStatus);

        Runnable updatePreview = () -> {
            int spend = energySlider.getValue();
            int baseLow = (spend * 2) / 3;
            int baseHigh = (spend * 2 + 2) / 3;
            selectedValue.setText("ENERGIA: " + spend + " / " + currentEnergy);
            estimate.setText("Remoção pela energia: aproximadamente " + baseLow
                    + (baseHigh > baseLow ? "–" + baseHigh : "") + "%");
            boolean eligible = spend >= medicineThreshold;
            medicineStatus.setText(eligible
                    ? "MEDICINA ATIVA  //  +" + Math.max(0, getSkillValue("Medicina")) + "%"
                    : "MEDICINA INATIVA  //  exige " + medicineThreshold + " energia (30% do máximo)");
            medicineStatus.setForeground(eligible ? TERMINAL_GREEN : DIM_GREEN);
        };
        energySlider.addChangeListener(event -> updatePreview.run());
        updatePreview.run();
        root.add(center, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        footer.setOpaque(false);
        JButton cancel = createButton("> CANCELAR", 11);
        cancel.addActionListener(event -> dialog.dispose());
        JButton confirm = createButton("> REMOVER LÁTEX", 11);
        confirm.addActionListener(event -> {
            int selectedEnergy = energySlider.getValue();
            dialog.dispose();
            applyLatexRemoval(selectedEnergy);
        });
        footer.add(cancel);
        footer.add(confirm);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setSize(540, 300);
        dialog.setLocationRelativeTo(owner == null ? this : owner);
        dialog.setVisible(true);
    }

    private void applyLatexRemoval(int energyCost) {
        if (currentRoom != 1 || !baseUnlocked || currentInfection <= 0)
            return;
        int maximumSpend = Math.max(0, currentEnergy - 1);
        if (energyCost < 1 || energyCost > maximumSpend)
            return;
        if (!spendEnergy(energyCost, "remover o látex do próprio corpo"))
            return;

        // Conversão proporcional com arredondamento estocástico: 3 energia ≈ 2%.
        int numerator = energyCost * 2;
        int energyRemoval = numerator / 3;
        int remainder = numerator % 3;
        boolean roundedUp = remainder > 0 && RANDOM.nextInt(3) < remainder;
        if (roundedUp)
            energyRemoval++;

        int medicineThreshold = (int) Math.ceil(getMaxEnergy() * 0.30);
        boolean medicineEligible = energyCost >= medicineThreshold;
        int medicineBonus = medicineEligible ? Math.max(0, getSkillValue("Medicina")) : 0;
        int totalRemoval = Math.min(currentInfection, energyRemoval + medicineBonus);
        currentInfection = Math.max(0, currentInfection - totalRemoval);
        if (currentInfection == 0)
            room5LatexInfectionCause = false;

        String result = "Você começa a retirar o látex do próprio corpo, limpando aos poucos as partes afetadas.\n\n"
                + "- Energia gasta: **" + energyCost + "**\n"
                + "- Remoção pela energia: **" + energyRemoval + "%**"
                + (roundedUp ? " (arredondamento para cima)" : "") + "\n"
                + "- Bônus de Medicina: **+" + medicineBonus + "%**"
                + (medicineEligible ? " (limite de 30% atingido)"
                        : " (não aplicado: gasto abaixo de 30% da energia máxima; mínimo " + medicineThreshold + ")")
                + "\n"
                + "- Infecção removida no total: **" + totalRemoval + "%**.";
        setStory("BASE // REMOÇÃO DE LÁTEX", result);
        addEvent("BASE // Remoção de látex: energia " + energyCost + " → " + energyRemoval
                + "% (3 energia ≈ 2%; arredondamento " + (roundedUp ? "para cima" : "para baixo")
                + ") + Medicina (" + medicineBonus + (medicineEligible
                        ? "; aplicado (mínimo de " + medicineThreshold + " energia atingido)"
                        : "; não aplicado (exigia pelo menos " + medicineThreshold + " energia, 30% do máximo)")
                + ") = **" + totalRemoval + "%** removidos. Infecção restante: " + currentInfection + "%.");
        updateSituationDisplay();
        updateStatusDisplay();
        rebuildRoomOptions();
    }

    private void rebuildSecondRoomOptions() {
        if (secondRoomDocumentPage >= 0) {
            addCampaignActionOption("r2.documents.next", "PRÓXIMO DOCUMENTO",
                    this::showNextSecondRoomDocument);
            addCampaignActionOption("r2.documents.stop", "PARAR DE LER", () -> {
                secondRoomDocumentPage = -1;
                rebuildRoomOptions();
            });
            return;
        }
        if (knightEnergyWarning) {
            addCampaignActionOption("r2.knight.warning.continue",
                    "PROSSEGUIR E ABRIR A PORTA", this::confirmOpenRightDoor);
            addCampaignActionOption("r2.knight.warning.back", "VOLTAR", () -> {
                knightEnergyWarning = false;
                setStory("PORTA DA DIREITA // AGUARDANDO", "Você decide esperar antes de entrar no corredor.");
                rebuildRoomOptions();
            });
            return;
        }
        if (knightEncounterStarted && !knightDefeated) {
            addCampaignActionOption("r2.knight.fight", "LUTAR", () -> startKnightCombat(false));
            addCampaignActionOption("r2.knight.flee", "FUGIR", this::fleeFromKnight);
            return;
        }
        if (knightBypassedAwaitingEntry) {
            addCampaignActionOption("r2.knight.enter_right", "ENTRAR NA SALA À DIREITA",
                    this::enterThirdRoom);
            addCampaignActionOption("r2.knight.return_base",
                    "VOLTAR À SUA BASE/PRIMEIRA SALA", this::returnToFirstRoom);
            return;
        }
        if (knightDefeated && thirdRoomVisited) {
            addCampaignActionOption("r2.return.third_room", "IR À 3ª SALA / LARANJEIRA", () -> {
                currentRoom = 3;
                setStory("SALA 03 // LARANJEIRA",
                        "Você retorna à sala da laranjeira e às caixas que deixou para trás.");
                rebuildRoomOptions();
            });
        }

        if (!secondRoomDocumentsViewed) {
            String documentLabel = documentsChecked
                    ? "VER OS DOCUMENTOS NOVAMENTE"
                    : "VER OS DOCUMENTOS";
            addCampaignActionOption("r2.documents.open", documentLabel,
                    this::startSecondRoomDocuments);
        }
        if ("Cientista".equalsIgnoreCase(character.className)
                && !scientistKnifeCollected) {
            addCampaignActionOption("r2.scientist.take_knife", "PEGAR A FACA DA MESA",
                    this::pickUpScientistKnife);
        }
        MapLayout.LootTable room2Loot = mapLayout().lootTable("room2_crates");
        if (room2Loot.maxUses == 0 || secondRoomCrateSearches < room2Loot.maxUses) {
            int cost = campaignLootEnergyCost(room2Loot, secondRoomCrateSearches, false);
            addCampaignEnergyActionOption(secondRoomCrateSearches == 0
                    ? "r2.crates.search"
                    : "r2.crates.search_again",
                    (secondRoomCrateSearches == 0
                            ? "PROCURAR UTILITÁRIOS NAS CAIXAS  ["
                            : "PROCURAR NAS CAIXAS NOVAMENTE  [")
                            + cost + " ENERGIA]",
                    cost, this::searchSecondRoomCrates);
        }
        if (room2Loot.maxUses > 0 && secondRoomCrateSearches >= room2Loot.maxUses
                && secondRoomBoxDisassemblies < maximumBoxDisassemblies) {
            addCampaignEnergyActionOption("r2.crates.disassemble",
                    "DESMONTAR AS CAIXAS DE PAPELÃO  [3 ENERGIA]  "
                            + "(" + secondRoomBoxDisassemblies + "/" + maximumBoxDisassemblies + ")",
                    3, this::disassembleCardboardBoxes);
        }
        if (unlockedIdeaCrafts.contains("Suco de laranja") && secondRoomContainersCollected < 2) {
            addCampaignActionOption("r2.collect.containers",
                    "PEGAR RECIPIENTES DE VIDRO  [" + (secondRoomContainersCollected + 1)
                            + "/2]",
                    this::collectSecondRoomContainers);
        }
        if (!leftDoorInvestigated) {
            addCampaignActionOption("r2.door.investigate_left",
                    "INVESTIGAR A PORTA DA ESQUERDA", this::investigateLeftDoor);
        }
        if (!rightDoorInvestigated) {
            addCampaignActionOption("r2.door.investigate_right",
                    "INVESTIGAR A PORTA DA DIREITA", this::investigateRightDoor);
        }
        if (rightDoorInvestigated && !rightDoorOpened) {
            addCampaignActionOption("r2.door.open_right",
                    "ABRIR A PORTA DA DIREITA", this::openRightDoor);
        }
        if (leftDoorCodeFound && !leftDoorUnlocked) {
            addCampaignActionOption("r2.door.open_left_code",
                    "USAR CÓDIGO 0189 // ABRIR PORTA DA ESQUERDA", this::openLeftDoorWithCode);
        } else if (leftDoorUnlocked) {
            addCampaignActionOption("r2.door.enter_left",
                    "ENTRAR NA SALA DA ESQUERDA", this::enterFourthRoom);
        }
        addCampaignActionOption("r2.return.first_room",
                knightDefeated ? "VOLTAR À SUA BASE/PRIMEIRA SALA" : "VOLTAR À SALA ANTERIOR",
                this::returnToFirstRoom);
    }

    private void rebuildThirdRoomOptions() {
        if (lastOrangeTreeCollectionDay < currentDay) {
            addCampaignActionOption("r3.orange.collect", "COLETAR 1 LARANJA DA ÁRVORE",
                    this::collectOrangeTreeOrange);
        } else {
            addCampaignActionOption("r3.orange.collect",
                    "ÁRVORE DE LARANJAS // JÁ COLETADA HOJE", false,
                    "Você já pegou uma laranja hoje. Volte depois de dormir.", () -> {
                    });
        }
        MapLayout.LootTable room3Loot = mapLayout().lootTable("room3_crates");
        if (room3Loot.maxUses == 0 || thirdRoomCrateSearches < room3Loot.maxUses) {
            addCampaignEnergyActionOption("r3.crates.search",
                    "PROCURAR NAS CAIXAS  ["
                            + campaignLootEnergyCost(room3Loot, thirdRoomCrateSearches, false)
                            + " ENERGIA]",
                    campaignLootEnergyCost(room3Loot, thirdRoomCrateSearches, false),
                    this::searchThirdRoomCrates);
        }
        if (thirdRoomCratesSearched) {
            addCampaignActionOption("r3.crates.code_found",
                    "CÓDIGO ENCONTRADO NA PAREDE // 0189", false,
                    "O código pode ser usado na porta trancada à esquerda da sala circular.", () -> {
                    });
            if (room3Loot.maxUses > 0 && thirdRoomCrateSearches >= room3Loot.maxUses
                    && thirdRoomBoxDisassemblies < 2) {
                addCampaignEnergyActionOption("r3.crates.disassemble",
                        "DESMONTAR AS CAIXAS DE PAPELÃO  [3 ENERGIA]  ("
                                + thirdRoomBoxDisassemblies + "/2)",
                        3, this::disassembleThirdRoomCardboardBoxes);
            } else if (room3Loot.maxUses > 0
                    && thirdRoomCrateSearches >= room3Loot.maxUses) {
                addCampaignActionOption("r3.crates.disassemble",
                        "CAIXAS DESMONTADAS // 2/2", false,
                        "Você já retirou todos os pedaços de papelão que conseguia dessas caixas.", () -> {
                        });
            }
        }
        addCampaignActionOption("r3.return.circular_room",
                "VOLTAR À SALA CIRCULAR", this::returnToCircularRoomFromThird);
    }

    private void rebuildFourthRoomOptions() {
        MapLayout.LootTable ironLoot = mapLayout().lootTable("room4_iron_boxes");
        if (unlockedIdeaCrafts.contains("Suco de laranja") && !fourthRoomContainerCollected) {
            addCampaignActionOption("r4.collect.container",
                    "PEGAR RECIPIENTE DE VIDRO  [0/1]", this::collectFourthRoomContainer);
        }
        if (!fourthRoomBoxesInspected) {
            addCampaignActionOption("r4.boxes.inspect",
                    "VER AS CAIXAS TRANCADAS", this::inspectFourthRoomBoxes);
        } else if (ironLoot.maxUses == 0 || fourthRoomLootCollected < ironLoot.maxUses) {
            int forceCost = campaignLootEnergyCost(ironLoot, fourthRoomBoxAttempts, false);
            addCampaignEnergyActionOption("r4.boxes.force",
                    "TENTAR QUEBRAR A CAIXA À FORÇA  [" + forceCost
                            + " ENERGIA]  [DIFICULDADE: " + fourthRoomForceDifficulty + "]",
                    forceCost, this::forceOpenFourthRoomBox);
            if (hasItem("Lockpick improvisado")) {
                int lockpickCost = campaignLootEnergyCost(
                        ironLoot, fourthRoomBoxAttempts, true);
                addCampaignEnergyActionOption("r4.boxes.lockpick",
                        "TENTAR ABRIR UMA CAIXA COM LOCKPICK  ["
                                + lockpickCost + " ENERGIA]",
                        lockpickCost, this::lockpickFourthRoomBox);
            }
            String maxLabel = ironLoot.maxUses == 0 ? "ilimitado" : String.valueOf(ironLoot.maxUses);
            addCampaignActionOption("r4.boxes.progress",
                    "CAIXAS ABERTAS // " + fourthRoomLootCollected + "/" + maxLabel, false,
                    "Tentativas realizadas: " + fourthRoomBoxAttempts + ".", () -> {
                    });
        } else {
            addCampaignActionOption("r4.boxes.complete",
                    "CAIXAS DE FERRO // " + ironLoot.maxUses + "/" + ironLoot.maxUses
                            + " ABERTAS",
                    false,
                    "Todas as caixas configuradas deste corredor já foram abertas.", () -> {
                    });
        }
        addCampaignActionOption("r4.enter.fifth_room", "IR ATÉ A 5ª SALA",
                this::attemptNextRoomFourthWall);
        addCampaignActionOption("r4.return.circular_room", "VOLTAR À SALA CIRCULAR",
                this::returnToCircularRoomFromFourth);
    }

    private void rebuildFifthRoomOptions() {
        MapLayout.LootTable room5Loot = mapLayout().lootTable("room5_small_crates");
        addCampaignActionOption("r5.enter.warehouse", "IR PARA A PORTA DA ESQUERDA",
                this::enterRoom5Warehouse);
        if (!room5ComputerCollected && !room5ComputerBroken) {
            addCampaignEnergyActionOption("r5.computer.retrieve",
                    "RETIRAR O COMPUTADOR  [8 ENERGIA]", 8, this::retrieveRoom5Computer);
        } else if (room5ComputerCollected) {
            addCampaignActionOption("r5.computer.collected",
                    "COMPUTADOR // JÁ LEVADO À BASE", false,
                    "Você já conseguiu levar um computador para sua base.", () -> {
                    });
        } else {
            addCampaignActionOption("r5.computer.broken", "COMPUTADOR // QUEBRADO", false,
                    "O computador caiu e foi completamente destruído.", () -> {
                    });
        }
        if (room5Loot.maxUses == 0 || room5SmallCrateSearches < room5Loot.maxUses) {
            int cost = campaignLootEnergyCost(room5Loot, room5SmallCrateSearches, false);
            addCampaignEnergyActionOption("r5.crates.search",
                    "VASCULHAR AS CAIXAS PEQUENAS  [" + cost + " ENERGIA]  ("
                            + room5SmallCrateSearches + "/"
                            + (room5Loot.maxUses == 0 ? "ilimitado" : room5Loot.maxUses) + ")",
                    cost, this::searchRoom5SmallCrates);
        } else {
            addCampaignActionOption("r5.crates.searched",
                    "CAIXAS PEQUENAS // JÁ VASCULHADAS", false,
                    "Essas caixas já atingiram o limite de buscas configurado.", () -> {
                    });
        }
        addCampaignActionOption("r5.door.closed",
                "PORTA AO FINAL DO CORREDOR // FECHADA", false,
                "A porta no fim do corredor ainda não pode ser aberta nesta etapa.", () -> {
                });
        addCampaignActionOption("r5.return.fourth_room", "VOLTAR À SALA 04",
                this::returnToFourthFromRoom5);
    }

    private void rebuildWarehouseOptions() {
        MapLayout.LootTable warehouseLoot = mapLayout().lootTable("warehouse_crates");
        if (room5BackupComputerFound && hasItem("Computador")) {
            addCampaignEnergyActionOption("r6.computer.retrieve",
                    "LEVAR COMPUTADOR RESERVA PARA A BASE  [8 ENERGIA]",
                    8, this::retrieveBackupComputer);
        }
        if (warehouseLoot.maxUses == 0 || room5WarehouseCrateSearches < warehouseLoot.maxUses) {
            String maxLabel = warehouseLoot.maxUses == 0
                    ? "ilimitado"
                    : String.valueOf(warehouseLoot.maxUses);
            int cost = campaignLootEnergyCost(
                    warehouseLoot, room5WarehouseCrateSearches, false);
            addCampaignEnergyActionOption("r6.crates.loot",
                    "LOOTEAR AS CAIXAS DO ARMAZÉM  [" + cost
                            + " ENERGIA]  (" + room5WarehouseCrateSearches + "/" + maxLabel + ")",
                    cost, this::searchRoom5WarehouseBoxes);
        } else {
            addCampaignActionOption("r6.crates.complete",
                    "CAIXAS DO ARMAZÉM // " + warehouseLoot.maxUses + "/"
                            + warehouseLoot.maxUses + " VASCULHADAS",
                    false,
                    "Você já vasculhou todas as caixas do armazém.", () -> {
                    });
        }
        if (warehouseLoot.maxUses > 0
                && room5WarehouseCrateSearches >= warehouseLoot.maxUses
                && room5WarehouseBoxDisassemblies < 5) {
            addCampaignEnergyActionOption("r6.crates.disassemble",
                    "DESMONTAR CAIXAS PARA PEGAR PAPELÃO  [3 ENERGIA]  ("
                            + room5WarehouseBoxDisassemblies + "/5)",
                    3, this::disassembleRoom5WarehouseBoxes);
        } else if (warehouseLoot.maxUses > 0
                && room5WarehouseCrateSearches >= warehouseLoot.maxUses) {
            addCampaignActionOption("r6.crates.cardboard_complete",
                    "PAPELÃO DO ARMAZÉM // 5/5", false,
                    "Você já retirou todo o papelão aproveitável dessas caixas.", () -> {
                    });
        }
        addCampaignActionOption("r6.return.fifth_room", "VOLTAR AO CORREDOR",
                this::returnToRoom5Corridor);
    }

    private void returnToCircularRoomFromThird() {
        if (currentRoom != 3)
            return;
        currentRoom = 2;
        setStory("SALA CIRCULAR // RETORNO",
                "Você volta para a sala circular, levando consigo o que encontrou na sala da laranjeira.");
        addEvent("LOCAL // Você retornou da terceira sala para a sala circular.");
        rebuildRoomOptions();
    }

    private void openLeftDoorWithCode() {
        if (currentRoom != 2 || !leftDoorCodeFound || leftDoorUnlocked)
            return;
        leftDoorInvestigated = true;
        leftDoorUnlocked = true;
        fourthRoomVisited = true;
        currentRoom = 4;
        String result = "Você coloca o código na porta e ela se abre, revelando uma nova sala, nessa sala se tem algumas *caixas de ferro com cadeados*, uma outra porta que leva reto, e por fim uma janela, deixando você ver o mundo exterior... e a visão é devastadora, quase tudo está destruído, musgo está lentamente subindo pelas casas e a natureza está adentrando a cidade, vários carros quebrados, e algumas daquelas criaturas andando lá de baixo, você estima que está no 18° Andar... isso te desmotiva, é uma longa jornada para descer, e não só isso, a sociedade que você conhecia está totalmente destruída, a melhor opção é realmente seguir em frente?..";
        setStory("SALA 04 // JANELA PARA O EXTERIOR", result);
        addEvent("LOCAL // Código 0189 aceito. A porta esquerda da sala circular foi aberta.");
        updateSituationDisplay();
        rebuildRoomOptions();
    }

    private void enterFourthRoom() {
        if (currentRoom != 2 || !leftDoorUnlocked)
            return;
        currentRoom = 4;
        fourthRoomVisited = true;
        setStory("SALA 04 // JANELA PARA O EXTERIOR",
                "Você entra novamente na sala das caixas de ferro e da janela que dá para a cidade destruída.");
        rebuildRoomOptions();
    }

    private void returnToCircularRoomFromFourth() {
        if (currentRoom != 4)
            return;
        currentRoom = 2;
        setStory("SALA CIRCULAR // RETORNO",
                "Você volta para a sala circular. A porta à esquerda continua destrancada.");
        addEvent("LOCAL // Você retornou da quarta sala para a sala circular.");
        rebuildRoomOptions();
    }

    private void collectFourthRoomContainer() {
        if (currentRoom != 4 || fourthRoomContainerCollected
                || !unlockedIdeaCrafts.contains("Suco de laranja"))
            return;
        fourthRoomContainerCollected = true;
        addItem("Recipiente", 1);
        String result = "Você encontra um último recipiente de vidro em uma prateleira perto da janela. "
                + "Ele parece estar intacto e pode ser reutilizado para preparar suco. "
                + "\n\nRecipientes recolhidos nesta sala: **1/1**.";
        setStory("SALA 04 // RECIPIENTE DE VIDRO", result);
        addEvent("SALA 04 // Último recipiente de vidro recolhido: **1/1**.");
        rebuildRoomOptions();
    }

    private void inspectFourthRoomBoxes() {
        if (currentRoom != 4)
            return;
        fourthRoomBoxesInspected = true;
        String result = "Elas parecem ter bastante coisas valiosas, você pode tentar quebrar elas a força, mesmo que tenha altas chances de não dar certo";
        setStory("SALA 04 // CAIXAS DE FERRO", result);
        addEvent("EXPLORAÇÃO // Você examinou as caixas de ferro trancadas.");
        rebuildRoomOptions();
    }

    private void forceOpenFourthRoomBox() {
        MapLayout.LootTable table = mapLayout().lootTable("room4_iron_boxes");
        if (currentRoom != 4 || !fourthRoomBoxesInspected
                || (table.maxUses > 0 && fourthRoomLootCollected >= table.maxUses))
            return;
        int energyCost = campaignLootEnergyCost(table, fourthRoomBoxAttempts, false);
        if (!spendEnergy(energyCost, "tentar arrombar uma caixa de ferro"))
            return;
        fourthRoomBoxAttempts++;
        int die = rollDie(20);
        int strength = getStatModifier("Força");
        int athletics = getSkillValue("Atletismo");
        int total = die + strength + athletics;
        int baseDifficulty = table.testDifficulty > 0 ? table.testDifficulty : 18;
        if (fourthRoomBoxAttempts == 1) {
            fourthRoomForceDifficulty = baseDifficulty;
        } else {
            fourthRoomForceDifficulty = Math.min(fourthRoomForceDifficulty, baseDifficulty);
        }
        int difficulty = fourthRoomForceDifficulty;
        addEvent("CAIXA DE FERRO // Força: 1d20 (" + die + ") + Força ("
                + formatSigned(strength) + ") + Atletismo (" + athletics + ") = " + total
                + ". Necessário: maior que " + difficulty + ".");
        if (total > difficulty) {
            String loot = rewardFourthRoomIronBox("Você consegue quebrar a caixa, dentro dela você encontra:");
            fourthRoomForceDifficulty = baseDifficulty;
            setStory("SALA 04 // CAIXA ABERTA", loot);
        } else {
            fourthRoomForceDifficulty = Math.max(1, fourthRoomForceDifficulty - 2);
            int damage = rollDieWithoutCondenado(3, "dano físico recebido ao tentar arrombar a caixa");
            receivePhysicalDamage(damage);
            if (gameOver)
                return;
            String result = "Você chuta e joga a caixa, fazendo bastante barulho, mas ela não cede. Alguns dos seus chutes te machucam, causando "
                    + damage + " de dano físico. A dificuldade para tentar novamente caiu para **"
                    + fourthRoomForceDifficulty + "**.";
            setStory("SALA 04 // CAIXA RESISTENTE", result);
            addEvent("CAIXA DE FERRO // Falha ao forçar a caixa. Dano recebido: " + damage
                    + " (1d3). A dificuldade foi reduzida em 2 e agora é " + fourthRoomForceDifficulty + ".");
        }
        updateSituationDisplay();
        rebuildRoomOptions();
    }

    private void lockpickFourthRoomBox() {
        MapLayout.LootTable table = mapLayout().lootTable("room4_iron_boxes");
        if (currentRoom != 4 || !fourthRoomBoxesInspected || !hasItem("Lockpick improvisado")
                || (table.maxUses > 0 && fourthRoomLootCollected >= table.maxUses))
            return;
        int energyCost = campaignLootEnergyCost(table, fourthRoomBoxAttempts, true);
        if (!spendEnergy(energyCost, "usar um lockpick em uma caixa de ferro"))
            return;
        fourthRoomBoxAttempts++;
        removeItem("Lockpick improvisado", 1);
        int die = rollDie(20);
        int dexterity = getStatModifier("Destreza");
        int total = die + dexterity;
        int difficulty = table.alternateTestDifficulty > 0
                ? table.alternateTestDifficulty
                : 12;
        addEvent("CAIXA DE FERRO // Lockpick: 1d20 (" + die + ") + Destreza ("
                + formatSigned(dexterity) + ") = " + total + ". Necessário: " + difficulty + ".");
        if (total >= difficulty) {
            String loot = rewardFourthRoomIronBox("Você consegue abrir o cadeado. Dentro da caixa você encontra:");
            fourthRoomForceDifficulty = table.testDifficulty > 0 ? table.testDifficulty : 18;
            setStory("SALA 04 // CADEADO ABERTO", loot);
        } else if (total >= Math.max(1, difficulty - 2)) {
            String result = "Você acaba quebrando o lockpick dentro da caixa... que merda";
            setStory("SALA 04 // LOCKPICK QUEBRADO", result);
            addEvent("CAIXA DE FERRO // O lockpick quebrou dentro do cadeado.");
        } else {
            int damage = rollDieWithoutCondenado(2, "dano físico recebido após a falha do lockpick");
            receivePhysicalDamage(damage);
            if (gameOver)
                return;
            String result = "Você força o lockpick, mas ele acaba quebrando e você machuca a mão no processo, recebendo "
                    + damage + " de dano físico";
            setStory("SALA 04 // FALHA NO CADEADO", result);
            addEvent("CAIXA DE FERRO // O lockpick quebrou e você recebeu " + damage + " de dano físico (1d2).");
        }
        updateSituationDisplay();
        rebuildRoomOptions();
    }

    private String rewardFourthRoomIronBox(String intro) {
        MapLayout.LootTable table = mapLayout().lootTable("room4_iron_boxes");
        fourthRoomLootCollected++;
        int die = rollDie(20);
        int luck = getStatModifier("Sorte");
        int perception = getSkillValue("Percepção");
        int total = die + luck + perception;
        int lootDraws = Math.min(table.maxItems,
                total <= 5 ? 1 : total <= 9 ? 2 : total <= 13 ? 3 : total <= 17 ? 4 : 5);
        List<MapLayout.LootEntry> foundEntries = chooseLootItems(table, total, lootDraws,
                Collections.emptySet(), "caixas de ferro da sala 04");

        StringBuilder result = new StringBuilder(intro)
                .append("\n\nTeste de loot: **1d20 (").append(die).append(") + Sorte (")
                .append(formatSigned(luck)).append(") + Percepção (").append(perception)
                .append(") = ").append(total).append("**. Você encontrou ")
                .append(foundEntries.size()).append(" item(ns):\n\n");
        List<String> foundItems = new ArrayList<>();
        for (MapLayout.LootEntry entry : foundEntries) {
            int amount = randomBetween(entry.minAmount, entry.maxAmount);
            addItem(entry.itemName, amount);
            String display = formatLootItem(entry.itemName, amount);
            foundItems.add(display);
            result.append("- **").append(display).append("**\n");
        }
        result.append("\nVocê já abriu **").append(fourthRoomLootCollected).append("/")
                .append(table.maxUses == 0 ? "ilimitado" : table.maxUses)
                .append("** caixas de ferro.");
        addEvent("LOOT // Caixa de ferro " + fourthRoomLootCollected + "/"
                + (table.maxUses == 0 ? "ilimitado" : table.maxUses) + ". Teste: 1d20 (" + die
                + ") + Sorte (" + formatSigned(luck) + ") + Percepção (" + perception + ") = "
                + total + ". Quantidade de itens: " + foundEntries.size() + ". Encontrados: "
                + String.join(", ", foundItems) + ".");
        return result.toString();
    }

    private void attemptNextRoomFourthWall() {
        if (currentRoom != 4)
            return;
        enterFifthRoom();
    }

    private void enterFifthRoom() {
        if (currentRoom != 4)
            return;
        currentRoom = 5;
        room5Visited = true;
        String intro = "Você abre a porta, e se depara com um corredor *cheio de poças de látex no chão*, andar nele parece arriscado, mas é uma das únicas formas de prosseguir, junto se tem *pequenas caixas na sala*, uma porta seguindo reto, e outra na parede da esquerda, e algumas mesas com... *COMPUTADORES NELAS?!*, Você precisa pegar um deles e levar até sua base urgentemente... Só que o *único problema nessa sala* é que qualquer ação que você for fazer de se movimentar vai ser perigosa...";
        setStory("SALA 05 // CORREDOR DE LÁTEX", intro);
        addEvent(
                "LOCAL // Você abriu a porta da sala 05 e encontrou um corredor coberto por poças de látex e computadores abandonados.");
        rebuildRoomOptions();
    }

    /**
     * Teste de deslocamento pelo corredor da sala 05.
     * A sala 06 (armazém) é segura e não deve gerar rolagem de movimento.
     * Em caso de falha, as penalidades são aplicadas, mas a ação solicitada
     * continua.
     */
    private String room5MovementTest(String actionName) {
        if (gameOver)
            return null;
        if (currentRoom == 6)
            return "";
        if (currentRoom != 5)
            return null;
        room5ActionTaken = true;
        int die = rollDie(20);
        int dexterity = getStatModifier("Destreza");
        int acrobatics = getSkillValue("Acrobacia");
        int stealth = getSkillValue("Furtividade");
        int total = die + dexterity + acrobatics + stealth;
        MapLayout.LootTable movementTable = mapLayout().lootTable("room5_small_crates");
        int dangerThreshold = movementTable.testDifficulty > 0
                ? movementTable.testDifficulty
                : 8;
        int safeThreshold = movementTable.alternateTestDifficulty > 0
                ? Math.max(dangerThreshold, movementTable.alternateTestDifficulty)
                : 15;
        lastRollSummary = "Movimento na sala 05: 1d20 (" + die + ") + Destreza ("
                + formatSigned(dexterity) + ") + Acrobacia (" + acrobatics
                + ") + Furtividade (" + stealth + ") = " + total;
        addEvent("MOVIMENTO PERIGOSO // " + actionName + ": 1d20 (" + die
                + ") + Destreza (" + formatSigned(dexterity) + ") + Acrobacia ("
                + acrobatics + ") + Furtividade (" + stealth + ") = **" + total + "**.");
        updateSituationDisplay();

        if (total <= dangerThreshold) {
            int energyLost = rollDieWithoutCondenado(8, "quantidade de energia perdida ao se soltar do látex");
            currentEnergy = Math.max(0, currentEnergy - energyLost);
            updateStatusDisplay();
            addEvent("SALA 05 // Você perdeu " + energyLost + " de energia ao tentar se soltar das poças.");
            applyInfectionGain(15,
                    "SALA 05 // A poça de látex subiu pela sua perna; você conseguiu se soltar após muito esforço.");
            if (gameOver)
                return null;
            String result = "Enquanto você caminha pela sala, você acaba pisando em uma das poças, e ela rapidamente começa a subir pela sua perna, você começa a chutar para baixo a gosma e retirar a perna, e depois de muito esforço você consegue, mas sua infecção aumentou em 15% e você perdeu "
                    + energyLost + " de energia.\n\nTeste de movimento: **" + total
                    + "** (resultado menor ou igual a " + dangerThreshold + ").";
            if (currentEnergy <= 0) {
                triggerEnergyGameOver();
                return null;
            }
            // Falhar no teste não cancela a ação: o chamador continua e executa
            // a busca, desmontagem, deslocamento ou outra ação solicitada.
            return result;
        }

        if (total <= safeThreshold) {
            applyInfectionGain(5, "SALA 05 // Um respingo de látex atingiu você durante o deslocamento.");
            if (gameOver)
                return null;
            return "Enquanto você passa pela sala, você pisa em uma das poças, mas rapidamente tira o pé, só que infelizmente um pouco do latex respinga em você, aumentando sua infecção em 5%.\n\nTeste de movimento: **"
                    + total + "** (resultado entre " + (dangerThreshold + 1)
                    + " e " + safeThreshold + ").";
        }
        return "Você consegue passar pela sala com facilidade, sem pisar em nenhuma das poças.\n\nTeste de movimento: **"
                + total + "** (resultado acima de " + safeThreshold + ").";
    }

    private void enterRoom5Warehouse() {
        if (currentRoom != 5)
            return;
        String movement = room5MovementTest("ir até a porta da esquerda");
        if (movement == null || gameOver)
            return;
        currentRoom = 6;
        room5WarehouseVisited = true;
        setStory("SALA 05 // ARMAZÉM", movement
                + "\n\nVocê chega até a porta e entra na sala, está sala é cheia de caixas, parece um armazém, e pelo visto tem coisas diferentes nessas caixas, pode ser cansativo mas vai valer a pena tentar retirar o loot delas");
        addEvent("LOCAL // Você entrou no armazém pela porta da esquerda do corredor de látex.");
        rebuildRoomOptions();
    }

    private void returnToRoom5Corridor() {
        if (currentRoom != 6)
            return;
        String movement = room5MovementTest("voltar do armazém ao corredor");
        if (movement == null || gameOver)
            return;
        currentRoom = 5;
        setStory("SALA 05 // RETORNO AO CORREDOR",
                movement + "\n\nVocê consegue voltar ao corredor principal da sala 05.");
        addEvent("LOCAL // Você saiu do armazém e voltou ao corredor de látex.");
        rebuildRoomOptions();
    }

    private void returnToFourthFromRoom5() {
        if (currentRoom != 5)
            return;
        String movement;
        if (!room5ActionTaken) {
            movement = "Você percebe que não chegou a fazer nada no corredor e consegue retornar pela porta sem atravessar as poças.";
        } else {
            movement = room5MovementTest("voltar à sala 04");
            if (movement == null || gameOver)
                return;
        }
        currentRoom = 4;
        setStory("SALA 04 // RETORNO", movement + "\n\nVocê consegue voltar para a sala das caixas de ferro.");
        addEvent("LOCAL // Você retornou da sala 05 para a sala 04. "
                + (room5ActionTaken ? "Foi necessário atravessar o corredor perigoso."
                        : "Nenhuma ação foi feita na sala 05; nenhum teste foi necessário."));
        rebuildRoomOptions();
    }

    private void retrieveRoom5Computer() {
        if (currentRoom != 5 || room5ComputerCollected || room5ComputerBroken)
            return;
        if (!spendEnergy(8, "retirar e carregar o computador até a base"))
            return;
        String movement = room5MovementTest("se deslocar com o computador pela sala");
        if (movement == null || gameOver)
            return;
        int die = rollDie(20);
        int strength = getStatModifier("Força");
        int athletics = getSkillValue("Atletismo");
        int total = die + strength + athletics;
        String test = "\n\nTeste para retirar o computador: **1d20 (" + die + ") + Força ("
                + formatSigned(strength) + ") + Atletismo (" + athletics + ") = " + total
                + "**. Necessário: **14 ou mais**.";
        addEvent("COMPUTADOR // 1d20 (" + die + ") + Força (" + formatSigned(strength)
                + ") + Atletismo (" + athletics + ") = **" + total + "**. Necessário: 14. Energia gasta: 8.");
        if (total >= 14) {
            room5ComputerCollected = true;
            baseUnlocked = true;
            currentRoom = 1;
            addItem("Computador de laboratório", 1);
            setStory("SALA 05 // COMPUTADOR RECUPERADO", movement + test
                    + "\n\nVocê retira o computador da tomada e arruma ele para leva-lo em sua base, por sorte e muita dedicação você consegue passar pela sala com o computador, e deixa ele na sua base, provavelmente vai dar um trabalho para montar ele, mas ao menos ele está aqui");
            addEvent("INVENTÁRIO // Computador de laboratório levado para a base. Ainda não possui função.");
        } else {
            room5ComputerBroken = true;
            String brokenComputerNarrative = "Você retira o computador da tomada e o coloca em seus braços, e começa a levar ele até sua base, só que por azar você acaba desequilibrando e derrubando ele no chão, o quebrando completamente... você reza para que tenha outra oportunidade dessas no futuro";
            if (isEngineer()) {
                // O Engenheiro consegue trazer o equipamento avariado até a base
                // e pode usar a ação exclusiva de consertá-lo.
                baseUnlocked = true;
                currentRoom = 1;
                brokenComputerNarrative += "\n\nMesmo danificado, você consegue levar o computador até sua base. Como Engenheiro, talvez consiga consertá-lo.";
                setStory("BASE // COMPUTADOR QUEBRADO", movement + test + "\n\n" + brokenComputerNarrative);
                addEvent(
                        "LOCAL // O Engenheiro voltou à base levando o computador quebrado; agora pode tentar consertá-lo.");
            } else {
                setStory("SALA 05 // COMPUTADOR DESTRUÍDO", movement + test + "\n\n" + brokenComputerNarrative);
            }
            addEvent("COMPUTADOR // O computador foi derrubado e destruído durante o transporte.");
        }
        rebuildRoomOptions();
    }

    private void retrieveBackupComputer() {
        if (currentRoom != 6 || !room5BackupComputerFound || !hasItem("Computador")
                || room5BackupComputerAttempted || room5ComputerCollected)
            return;
        if (!spendEnergy(8, "levar o computador reserva até a base"))
            return;
        String movement = room5MovementTest("se deslocar pelo armazém carregando o computador reserva");
        if (movement == null || gameOver)
            return;
        int die = rollDie(20);
        int strength = getStatModifier("Força");
        int athletics = getSkillValue("Atletismo");
        int total = die + strength + athletics;
        String test = "\n\nTeste para levar o computador reserva: **1d20 (" + die + ") + Força ("
                + formatSigned(strength) + ") + Atletismo (" + athletics + ") = " + total
                + "**. Necessário: **14 ou mais**.";
        room5BackupComputerFound = false;
        room5BackupComputerAttempted = true;
        removeItem("Computador", 1);
        addEvent("COMPUTADOR RESERVA // 1d20 (" + die + ") + Força (" + formatSigned(strength)
                + ") + Atletismo (" + athletics + ") = **" + total + "**. Necessário: 14. Energia gasta: 8.");
        if (total >= 14) {
            room5ComputerCollected = true;
            baseUnlocked = true;
            currentRoom = 1;
            addItem("Computador de laboratório", 1);
            setStory("SALA 05 // COMPUTADOR RESERVA RECUPERADO", movement + test
                    + "\n\nVocê consegue apoiar o computador com cuidado e levá-lo até sua base."
                    + " Apesar do azar com o primeiro, dessa vez você conseguiu recuperar outro equipamento funcional.");
            addEvent(
                    "INVENTÁRIO // Computador reserva levado para a base e adicionado ao inventário como Computador de laboratório.");
        } else {
            setStory("SALA 05 // COMPUTADOR RESERVA DESTRUÍDO", movement + test
                    + "\n\nVocê tenta atravessar o armazém com o computador nos braços, mas acaba tropeçando e ele cai no chão."
                    + " O equipamento se quebra completamente. Parece que essa era sua última oportunidade.");
            addEvent("COMPUTADOR RESERVA // O computador encontrado no armazém foi destruído durante o transporte.");
        }
        rebuildRoomOptions();
    }

    private void searchRoom5SmallCrates() {
        MapLayout.LootTable table = mapLayout().lootTable("room5_small_crates");
        if (currentRoom != 5 || (table.maxUses > 0
                && room5SmallCrateSearches >= table.maxUses))
            return;
        int energyCost = campaignLootEnergyCost(table, room5SmallCrateSearches, false);
        if (!spendEnergy(energyCost, "vasculhar as caixas pequenas do corredor"))
            return;
        String movement = room5MovementTest("se aproximar das caixas pequenas do corredor");
        if (movement == null || gameOver)
            return;
        room5SmallCratesSearched = true;
        room5SmallCrateSearches++;
        String loot = generateRoom5Loot(table.maxItems, false,
                "Você começa a vasculhar as pequenas caixas do corredor.");
        setStory("SALA 05 // CAIXAS PEQUENAS", movement + "\n\n" + loot
                + "\n\nBusca " + room5SmallCrateSearches + "/"
                + (table.maxUses == 0 ? "ilimitado" : table.maxUses) + ".");
        addEvent("SALA 05 // Busca das caixas pequenas "
                + room5SmallCrateSearches + "/"
                + (table.maxUses == 0 ? "ilimitado" : table.maxUses)
                + " concluída. Energia gasta: " + energyCost + ".");
        rebuildRoomOptions();
    }

    private void searchRoom5WarehouseBoxes() {
        MapLayout.LootTable table = mapLayout().lootTable("warehouse_crates");
        if (currentRoom != 6 || (table.maxUses > 0
                && room5WarehouseCrateSearches >= table.maxUses))
            return;
        int energyCost = campaignLootEnergyCost(
                table, room5WarehouseCrateSearches, false);
        if (!spendEnergy(energyCost, "vasculhar as caixas do armazém"))
            return;
        String movement = room5MovementTest("caminhar entre as caixas do armazém");
        if (movement == null || gameOver)
            return;
        room5WarehouseCrateSearches++;
        String loot = generateRoom5Loot(table.maxItems, true,
                "Você decide procurar algo útil entre as caixas do armazém.");
        String remaining = table.maxUses == 0 || room5WarehouseCrateSearches < table.maxUses
                ? "\n\nAinda pode vasculhar as caixas mais "
                        + (table.maxUses == 0 ? "vezes ilimitadas."
                                : (table.maxUses - room5WarehouseCrateSearches) + " vez(es).")
                : "\n\nVocê terminou as buscas configuradas. Agora pode desmontar as caixas para retirar o papelão, até cinco vezes.";
        setStory("SALA 05 // LOOT DO ARMAZÉM", movement + "\n\n" + loot + remaining);
        addEvent("ARMAZÉM // Busca " + room5WarehouseCrateSearches + "/"
                + (table.maxUses == 0 ? "ilimitado" : table.maxUses)
                + " concluída. Energia gasta: " + energyCost + ".");
        rebuildRoomOptions();
    }

    private String generateRoom5Loot(int maximumItems, boolean warehouse, String intro) {
        MapLayout.LootTable table = mapLayout().lootTable(
                warehouse ? "warehouse_crates" : "room5_small_crates");
        int die = rollDie(20);
        int luck = getStatModifier("Sorte");
        int perception = getSkillValue("Percepção");
        int total = die + luck + perception;
        int desiredTypes = Math.min(Math.min(maximumItems, table.maxItems),
                total <= 5 ? 1
                        : total <= 10 ? 2
                                : total <= 13 ? 3 : total <= 15 ? 4 : total <= 17 ? 5 : 6);
        boolean backupComputerAppears = warehouse && room5ComputerBroken
                && !room5BackupComputerFound && !room5BackupComputerAttempted
                && !hasItem("Computador")
                && rollPercentage(5, "chance muito rara de encontrar um computador reserva no armazém");
        int regularDesiredTypes = Math.max(0, desiredTypes - (backupComputerAppears ? 1 : 0));
        List<MapLayout.LootEntry> found = chooseLootItems(table, total, regularDesiredTypes,
                Collections.emptySet(), warehouse ? "caixas do armazém" : "caixas da sala 05");
        if (backupComputerAppears) {
            found.add(new MapLayout.LootEntry("Computador", MapLayout.LootRarity.COMMON,
                    1, 1, 1));
            room5BackupComputerFound = true;
        }
        StringBuilder result = new StringBuilder(intro)
                .append("\n\nTeste de loot: **1d20 (").append(die).append(") + Sorte (")
                .append(formatSigned(luck)).append(") + Percepção (").append(perception)
                .append(") = ").append(total).append("**. Quantidade de tipos encontrados: **")
                .append(found.size()).append("**.\n\n");
        if (found.isEmpty()) {
            result.append("Você revira as caixas, mas não encontra nenhum item útil.");
        } else {
            for (MapLayout.LootEntry entry : found) {
                int amount = randomBetween(entry.minAmount, entry.maxAmount);
                addItem(entry.itemName, amount);
                String display = formatLootItem(entry.itemName, amount);
                result.append("- **").append(display).append("**\n");
            }
            result.append("\nVocê guarda tudo o que encontrou.");
        }
        return result.toString();
    }

    private void disassembleRoom5WarehouseBoxes() {
        MapLayout.LootTable table = mapLayout().lootTable("warehouse_crates");
        if (currentRoom != 6 || table.maxUses == 0
                || room5WarehouseCrateSearches < table.maxUses
                || room5WarehouseBoxDisassemblies >= 5)
            return;
        if (!spendEnergy(3, "desmontar caixas do armazém"))
            return;
        String movement = room5MovementTest("se movimentar para desmontar caixas do armazém");
        if (movement == null || gameOver)
            return;
        room5WarehouseBoxDisassemblies++;
        int die = rollDie(3);
        int baseAmount = die + 2;
        int luck = getStatModifier("Sorte");
        int total = Math.max(0, baseAmount + luck);
        addItem("Pedaços de papelão", total);
        setStory("SALA 05 // PAPELÃO DO ARMAZÉM", movement
                + "\n\nVocê começa a desmontar as caixas e separar o papelão para guardar.\n\n"
                + "Papelão obtido: **" + total + "** (1d3: " + die + " + 2 + Sorte: "
                + formatSigned(luck) + "). Restam **" + (5 - room5WarehouseBoxDisassemblies) + "** desmontagens.");
        addEvent("ARMAZÉM // Desmontagem " + room5WarehouseBoxDisassemblies
                + "/5. Papelão: 1d3 (" + die + ") + 2 + Sorte (" + formatSigned(luck)
                + ") = **" + total + "**. Energia gasta: 3.");
        rebuildRoomOptions();
    }

    /** HUD modal obrigatório: a campanha não pode prosseguir antes da escolha. */
    private void openKnightSkillUpgradeDialog() {
        if (!knightSkillUpgradePending || knightSkillUpgradeUsed
                || knightSkillUpgradeDialogOpen || GraphicsEnvironment.isHeadless()) {
            return;
        }
        knightSkillUpgradeDialogOpen = true;
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner);
        dialog.setUndecorated(true);
        dialog.setModalityType(Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(10, 12));
        root.setBackground(TERMINAL_BLACK);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(TERMINAL_GREEN, 2),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)));

        JTextArea title = new JTextArea(
                "Você passou por essa luta, e ela lhe fortaleceu de alguma forma");
        title.setEditable(false);
        title.setFocusable(false);
        title.setLineWrap(true);
        title.setWrapStyleWord(true);
        title.setOpaque(false);
        title.setForeground(TERMINAL_GREEN);
        title.setFont(rpgFont(17, Font.BOLD));
        title.setBorder(BorderFactory.createEmptyBorder(2, 2, 10, 2));
        root.add(title, BorderLayout.NORTH);

        JPanel choices = new JPanel();
        choices.setOpaque(false);
        choices.setLayout(new BoxLayout(choices, BoxLayout.Y_AXIS));
        JLabel instruction = sectionHeading("> ESCOLHA UMA PERÍCIA PARA APRIMORAR EM +1");
        instruction.setFont(rpgFont(11, Font.PLAIN));
        instruction.setForeground(DIM_GREEN);
        instruction.setAlignmentX(Component.LEFT_ALIGNMENT);
        choices.add(instruction);
        choices.add(Box.createVerticalStrut(12));

        addSkillUpgradeButton(choices, dialog, "Pontaria", "Pontaria", "> Aprimorar pontaria +1");
        addSkillUpgradeButton(choices, dialog, "Furtividade", "Furtividade", "> Aprimorar furtividade +1");
        addSkillUpgradeButton(choices, dialog, "Intuição", "Intuição", "> Aprimorar intuição +1");
        addSkillUpgradeButton(choices, dialog, "Percepção", "Percepção", "> Aprimorar percepção +1");
        addSkillUpgradeButton(choices, dialog, "Autocontrole", "Autocontrole",
                "> Aprimorar autocontrole +1 (Infecção máxima +5)");
        root.add(choices, BorderLayout.CENTER);

        JLabel mandatory = new JLabel("Esta escolha é obrigatória para continuar.");
        mandatory.setFont(rpgFont(10, Font.ITALIC));
        mandatory.setForeground(DIM_GREEN);
        root.add(mandatory, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setSize(570, 500);
        dialog.setLocationRelativeTo(owner == null ? this : owner);
        dialog.setVisible(true);
        knightSkillUpgradeDialogOpen = false;
    }

    private void addSkillUpgradeButton(JPanel parent, JDialog dialog,
            String skillName, String displayName, String label) {
        JButton button = createButton(label, 13);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        button.addActionListener(event -> applyKnightSkillUpgrade(
                skillName, displayName, dialog));
        parent.add(button);
        parent.add(Box.createVerticalStrut(8));
    }

    private void applyKnightSkillUpgrade(String skillName, String displayName, JDialog dialog) {
        if (!knightSkillUpgradePending || knightSkillUpgradeUsed)
            return;
        knightSkillUpgradePending = false;
        knightSkillUpgradeUsed = true;
        permanentSkillBonuses.merge(skillName, 1, Integer::sum);
        refreshSkillSheet();
        updateStatusDisplay();
        updateSituationDisplay();
        String extraCapacity = "Autocontrole".equals(skillName)
                ? " Seu limite máximo de infecção aumentou em **5 pontos**."
                : "";
        String result = "Você reflete sobre o encontro com o Knight Latex e desenvolve melhor sua "
                + displayName + ". A perícia recebeu **+1** permanentemente." + extraCapacity;
        setStory("PROGRESSO // PERÍCIA APRIMORADA", result);
        addEvent("PROGRESSÃO // Perícia " + skillName + " recebeu +1. Bônus permanente aplicado."
                + ("Autocontrole".equals(skillName) ? " Infecção máxima +5." : ""));
        dialog.dispose();
        rebuildRoomOptions();
    }

    private void collectOrangeTreeOrange() {
        if (currentRoom != 3 || lastOrangeTreeCollectionDay >= currentDay)
            return;
        lastOrangeTreeCollectionDay = currentDay;
        addItem("Laranjas", 1);
        String result = "Supreendentemente a árvore produz laranja até que rapidamente, dá para manter uma pequena dieta dessa forma, mas por disciplina você pega apenas 1 por dia, para evitar de acabar perdendo todas de uma vez";
        setStory("SALA 03 // LARANJEIRA", result);
        addEvent("INVENTÁRIO // Você coletou 1 laranja da árvore no dia " + currentDay + ".");
        rebuildRoomOptions();
    }

    private void searchThirdRoomCrates() {
        MapLayout.LootTable table = mapLayout().lootTable("room3_crates");
        if (currentRoom != 3 || (table.maxUses > 0
                && thirdRoomCrateSearches >= table.maxUses))
            return;
        int energyCost = campaignLootEnergyCost(table, thirdRoomCrateSearches, false);
        if (!spendEnergy(energyCost, "procurar nas caixas da sala 03"))
            return;
        thirdRoomCratesSearched = true;
        thirdRoomCrateSearches++;
        leftDoorCodeFound = true;
        int die = rollDie(20);
        int luck = getStatModifier("Sorte");
        int perception = getSkillValue("Percepção");
        int total = die + luck + perception;
        int desiredTypes = Math.min(table.maxItems, total <= 5 ? 1 : total <= 10 ? 2 : 3);
        List<MapLayout.LootEntry> found = chooseLootItems(table, total, desiredTypes, Collections.emptySet(),
                "caixas da sala 03");
        StringBuilder result = new StringBuilder(
                "Você se aproxima das caixas atrás da árvore e começa a procurar algo útil.\n\n")
                .append("Teste de loot: **1d20 (").append(die).append(") + Sorte (")
                .append(formatSigned(luck)).append(") + Percepção (").append(perception)
                .append(") = ").append(total).append("**.\n\n");
        if (found.isEmpty()) {
            result.append("Você procura por um tempo, mas não encontra nada que pareça útil.");
        } else {
            for (MapLayout.LootEntry entry : found) {
                int amount = randomBetween(entry.minAmount, entry.maxAmount);
                addItem(entry.itemName, amount);
                result.append("- **");
                if ("Garrafa de álcool 200g".equals(entry.itemName)) {
                    result.append("Álcool: ").append(amount).append("ml");
                } else {
                    result.append(entry.itemName).append(" x").append(amount);
                }
                result.append("**\n");
            }
            result.append(
                    "\nVocê guarda tudo que conseguiu encontrar. Não há mais nada nas caixas que valha a pena procurar.");
        }
        if (table.maxUses > 0 && thirdRoomCrateSearches >= table.maxUses) {
            result.append("\n\nVocê atingiu o limite de buscas configurado para estas caixas.");
        } else {
            result.append("\n\nVocê ainda pode fazer ")
                    .append(table.maxUses == 0 ? "outras buscas."
                            : (table.maxUses - thirdRoomCrateSearches) + " busca(s).");
        }
        result.append(
                "\n\nAo terminar de vasculhar as caixas, você percebe um código escrito na parede: **0189**. Talvez ele abra a porta trancada à esquerda da sala circular.");
        setStory("SALA 03 // CAIXAS E CÓDIGO", result.toString());
        addEvent(
                "EXPLORAÇÃO // Código 0189 encontrado na parede da sala 03. A porta esquerda da sala circular pode ser aberta.");
        List<String> foundNames = new ArrayList<>();
        for (MapLayout.LootEntry entry : found)
            foundNames.add(entry.itemName);
        addEvent("EXPLORAÇÃO // Caixas da sala 03 vasculhadas. Loot: "
                + (found.isEmpty() ? "nenhum" : String.join(", ", foundNames))
                + ". Teste: 1d20 (" + die + ") + Sorte (" + formatSigned(luck)
                + ") + Percepção (" + perception + ") = " + total + ".");
        rebuildRoomOptions();
    }

    private void disassembleThirdRoomCardboardBoxes() {
        MapLayout.LootTable table = mapLayout().lootTable("room3_crates");
        if (currentRoom != 3 || !thirdRoomCratesSearched || table.maxUses == 0
                || thirdRoomCrateSearches < table.maxUses || thirdRoomBoxDisassemblies >= 2)
            return;
        if (!spendEnergy(3, "desmontar as caixas de papelão da sala 03"))
            return;
        thirdRoomBoxDisassemblies++;
        int die = rollDie(3);
        int baseAmount = die + 2;
        int luck = getStatModifier("Sorte");
        int total = Math.max(0, baseAmount + luck);
        addItem("Pedaços de papelão", total);
        String result = "Você começa a separar as caixas atrás da árvore, arrancando pedaço por pedaço do papelão para guardar e utilizar mais tarde...\n\n"
                + "Você conseguiu **" + total + " pedaços de papelão** (" + baseAmount
                + " + modificador de Sorte " + formatSigned(luck) + "). Ainda pode desmontar **"
                + (2 - thirdRoomBoxDisassemblies) + " vez(es)**.";
        setStory("SALA 03 // DESMONTAR CAIXAS", result);
        addEvent("EXPLORAÇÃO // Caixas de papelão da sala 03 desmontadas "
                + thirdRoomBoxDisassemblies + "/2. Papelão: 1d3 (" + die + ") + 2 = " + baseAmount
                + " + modificador de Sorte (" + formatSigned(luck) + ") = **" + total
                + "**. Energia gasta: **3**.");
        rebuildRoomOptions();
    }

    private boolean allInitialInspectionsDone() {
        return ductsChecked && documentsChecked && capsuleChecked && cameraChecked;
    }

    private void rebuildCombatOptions() {
        optionsPanel.removeAll();
        // A barra pertence ao painel de comandos do robô; não deve aparecer
        // durante as ações do jogador nem durante o turno do inimigo.
        if (hasEngineerRobot() && robotTurnPending) {
            optionsPanel.add(createRobotOverheatCard());
            optionsPanel.add(Box.createVerticalStrut(5));
        }
        if (combatInputLocked) {
            optionsPanel.add(createOptionNotice(
                    robotTurnPending ? "O MINI ROBÔ ESTÁ SE PREPARANDO..."
                            : enemyTurnPending
                                    ? (isKnightCombat() ? "O KNIGHT LATEX ESTÁ SE MOVENDO..."
                                            : "A GOSMA ESTÁ SE MOVENDO...")
                                    : "AGUARDE...",
                    new Color(220, 240, 255), 2));
        } else if (robotTurnPending) {
            String attackText = getRobotAttackDescription();
            optionsPanel.add(createOptionNotice("MINI ROBÔ // AGUARDANDO COMANDO", new Color(220, 240, 255), 2));
            addActionOption("ATACAR  [" + attackText + "]", this::robotAttack);
            int capacity = getRobotLatexCapacity();
            boolean canRemoveLatex = currentInfection > 0 && robotStoredLatex < capacity;
            addActionOption("REMOVER LÁTEX  [" + getRobotDisinfectionDescription() + "]",
                    canRemoveLatex,
                    canRemoveLatex ? "O robô remove uma pequena quantidade da infecção e armazena o látex até atingir "
                            + capacity + "%."
                            : robotStoredLatex >= capacity
                                    ? "O compartimento está cheio. Esvazie-o antes de remover mais infecção."
                                    : "Você não possui infecção para remover.",
                    this::robotRemoveLatex);
            int cooling = robotCoolingAmount(robotRefrigerationModuleLevel);
            addActionOption("RESFRIAR  [-" + cooling + "% OVERHEAT]", robotOverheat > 0,
                    robotOverheat > 0 ? "O módulo de refrigeração reduz a temperatura sem risco de falha por OverHeat."
                            : "O OverHeat já está no mínimo.",
                    this::robotCoolDown);
            boolean canEmptyLatex = robotStoredLatex > 0;
            addActionOption("LIMPAR COMPARTIMENTO  [LÁTEX " + robotStoredLatex + "%]", canEmptyLatex,
                    canEmptyLatex ? "Retirar o látex armazenado de dentro do robô. Esta ação não aumenta o OverHeat."
                            : "O compartimento está vazio.", this::robotEmptyLatex);
            boolean canUseItem = robotItemModuleUnlocked && hasUsableRobotItem();
            addActionOption("USAR ITEM", robotItemModuleUnlocked && canUseItem,
                    !robotItemModuleUnlocked ? "É necessário desbloquear o módulo de uso de itens na base."
                            : canUseItem ? "O robô pode usar um item do seu inventário em você ou no inimigo."
                                    : "Você não possui itens que o robô consiga utilizar neste combate.",
                    this::openRobotItemDialog);
        } else if (enemyTurnPending) {
            addActionOption("PROSSEGUIR", this::resolveEnemyTurn);
        } else if (exhaustionCheckPending) {
            addActionOption("PROSSEGUIR // TESTE DE EXAUSTÃO", this::resolveExhaustionCheck);
        } else if (isKnightCombat() && knightStunTurns > 0) {
            addActionOption("RECUPERAR-SE // ATORDOADO", this::consumeKnightStun);
        } else if (combatMenu == CombatMenu.SPECIAL) {
            for (String ability : assignedAbilities) {
                switch (ability) {
                    case "RESPIRAR": {
                        boolean canBreathe = breathsUsed < 3 && currentHp * 2 >= getMaxHp();
                        addActionOption("RESPIRAR  [REGENERA 1d4 + MEDICINA DE ENERGIA]", canBreathe,
                                breathsUsed >= 3 ? "Você já usou Respirar 3 vezes nesta luta."
                                        : "Respirar exige pelo menos 50% de HP.",
                                this::combatBreathe);
                        break;
                    }
                    case "SUPER CHUTE": {
                        boolean canKick = !knightGrabbed;
                        int kickCost = getSuperKickEnergyCost();
                        addActionOption("SUPER CHUTE  [90% DE ACERTO | " + kickCost + " ENERGIA]",
                                canKick && currentEnergy > kickCost,
                                knightGrabbed ? "Indisponível enquanto o Knight Latex mantém você agarrado."
                                        : currentEnergy <= kickCost ? "É necessário ter mais de " + kickCost + " de energia."
                                                : "Selecionar esta ação.",
                                this::combatSuperKick);
                        break;
                    }
                    case "CONVERSAR":
                        addEnergyActionOption("CONVERSAR  [5 ENERGIA]", 5, this::combatTalk);
                        break;
                    default:
                        break;
                }
            }
            // "NADA..." só fica disponível quando pelo menos um slot de habilidade
            // está vazio. Se todos os slots tiverem uma habilidade equipada, a
            // opção não deve aparecer no menu ESPECIAL.
            boolean hasEmptyAbilitySlot = false;
            for (String assignedAbility : assignedAbilities) {
                if (assignedAbility == null || assignedAbility.isBlank()
                        || "— NENHUMA —".equals(assignedAbility)) {
                    hasEmptyAbilitySlot = true;
                    break;
                }
            }
            if (hasEmptyAbilitySlot) {
                addActionOption("NADA...", this::combatDoNothing);
            }
            addActionOption("VOLTAR", () -> {
                combatMenu = CombatMenu.MAIN;
                rebuildRoomOptions();
            });
        } else if (combatMenu == CombatMenu.INVENTORY) {
            addActionOption("ABRIR INVENTÁRIO", () -> openInventoryHud(true));
            addActionOption("VOLTAR", () -> {
                combatMenu = CombatMenu.MAIN;
                rebuildRoomOptions();
            });
        } else {
            optionsPanel.add(createOptionNotice(
                    currentEnemyName().toUpperCase() + " // HP: " + gooEnemyHp
                            + "/" + getCombatEnemyMaxHp(),
                    new Color(220, 240, 255), 2));
            int attackCost = hasCharacteristic("Eficiente") && efficientStrikeCounter >= 2
                    ? 0
                    : getWeaponAttackEnergyCost();
            addEnergyActionOption("BATER  [" + (attackCost == 0 ? "GRÁTIS" : attackCost + " ENERGIA") + "]",
                    attackCost, this::combatBasicAttack);
            addActionOption("ESPECIAL", () -> {
                combatMenu = CombatMenu.SPECIAL;
                setStory("AÇÕES ESPECIAIS", "Você procura uma abertura para usar uma técnica diferente.");
                rebuildRoomOptions();
            });
            addActionOption("USAR ITENS", () -> openInventoryHud(true));
            boolean canDefend = !(isKnightCombat() && knightGrabbed);
            addActionOption("DEFENDER  [1d2 ENERGIA + 1d2 HP]", canDefend,
                    canDefend
                            ? "Recupera 1d2 de energia e 1d2 HP. Com escudo, bloqueia dano e infecção até a durabilidade acabar."
                            : "Você não consegue erguer a guarda enquanto o Knight Latex mantém você agarrado.",
                    this::combatDefend);
            JButton run = createButton("> FUGIR  [BLOQUEADO]", 12);
            run.setHorizontalAlignment(SwingConstants.LEFT);
            run.setAlignmentX(Component.LEFT_ALIGNMENT);
            run.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
            run.setPreferredSize(new Dimension(220, 52));
            run.setEnabled(false);
            run.setToolTipText("A criatura bloqueia o corredor. Não é possível fugir durante o combate.");
            optionsPanel.add(run);
        }
        optionsPanel.revalidate();
        optionsPanel.repaint();
        if (optionsScroll != null) {
            optionsScroll.revalidate();
            optionsScroll.getVerticalScrollBar().setValue(0);
        }
        updateSituationDisplay();
    }

    private void addInventoryCombatOptions() {
        optionsPanel.add(createOptionNotice(
                "Abra o inventário pelo botão na seção INVENTÁRIO da HUD.", DIM_GREEN, 2));
    }

    private void addActionOption(String label, Runnable action) {
        addActionOption(label, true, "Selecionar esta ação.", action);
    }

    private void addEnergyActionOption(String label, int energyCost, Runnable action) {
        // A energia precisa ser MAIOR que o custo. Igualar o custo deixaria
        // o jogador com 0 de energia e acionaria Game Over ao fim da ação.
        boolean enabled = currentEnergy > energyCost;
        String reason = enabled ? "Selecionar esta ação."
                : "Ação indisponível: é necessário ter mais de " + energyCost
                        + " de energia. Energia atual: " + currentEnergy + ".";
        addActionOption(label, enabled, reason, action);
    }

    private void addCampaignActionOption(String id, String label, Runnable action) {
        addCampaignActionOption(id, label, true, "Selecionar esta ação.", action);
    }

    private void addCampaignActionOption(String id, String label, boolean enabled,
            String tooltip, Runnable action) {
        addCampaignActionOption(id, label, enabled, tooltip, action, true);
    }

    private void addCampaignActionOption(String id, String label, boolean enabled,
            String tooltip, Runnable action, boolean emphasize) {
        MapLayout.CampaignButtonOverride override = campaignButtonOverride(id);
        if (override != null && !override.visible)
            return;
        String displayLabel = override != null && !override.label.isBlank()
                ? override.label
                : label;
        addActionOption(displayLabel, enabled, tooltip,
                () -> {
                    runCampaignAction(id, action);
                    if (override != null && !override.afterClickDescription.isBlank()) {
                        addEvent(override.afterClickDescription);
                    }
                }, emphasize);
    }

    private void runCampaignAction(String id, Runnable action) {
        MapLayout.CampaignButtonOverride override = campaignButtonOverride(id);
        String description = override == null ? "" : override.storyOverride;
        if (description.isBlank()) {
            action.run();
            return;
        }
        String previousOverride = activeCampaignStoryOverride;
        Set<String> previousOriginalBodies = activeCampaignOriginalStoryBodies;
        Set<String> originalBodies = new LinkedHashSet<>();
        activeCampaignStoryOverride = description;
        activeCampaignOriginalStoryBodies = originalBodies;
        if (!"r1.base.remove_latex".equals(id)) {
            SwingUtilities.invokeLater(() -> {
                if (activeCampaignOriginalStoryBodies == originalBodies) {
                    activeCampaignStoryOverride = previousOverride;
                    activeCampaignOriginalStoryBodies = previousOriginalBodies;
                }
            });
        }
        try {
            action.run();
        } finally {
            if (activeCampaignOriginalStoryBodies == originalBodies) {
                activeCampaignStoryOverride = previousOverride;
                activeCampaignOriginalStoryBodies = previousOriginalBodies;
            }
        }
    }

    private void addCampaignEnergyActionOption(String id, String label, int energyCost,
            Runnable action) {
        boolean enabled = currentEnergy > energyCost;
        String reason = enabled ? "Selecionar esta ação."
                : "Ação indisponível: é necessário ter mais de " + energyCost
                        + " de energia. Energia atual: " + currentEnergy + ".";
        addCampaignActionOption(id, label, enabled, reason, action);
    }

    private MapLayout.CampaignButtonOverride campaignButtonOverride(String id) {
        MapLayout.Room room = mapLayout().room(currentRoom);
        return room == null ? null : room.campaignButtonOverrides.get(id);
    }

    private void addActionOption(String label, boolean enabled, String tooltip, Runnable action) {
        addActionOption(label, enabled, tooltip, action, true);
    }

    private void addActionOption(String label, boolean enabled, String tooltip,
            Runnable action, boolean emphasize) {
        JButton button = createButton("> " + label, 12);
        button.setFont(rpgFont(12, emphasize ? Font.BOLD : Font.PLAIN));
        String rawButtonText = "> " + label;
        button.putClientProperty("rpg.actionText", rawButtonText);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setVerticalAlignment(SwingConstants.CENTER);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setMinimumSize(new Dimension(0, 44));
        button.setPreferredSize(new Dimension(220, 50));
        applyActionButtonWrapping(button);
        button.setEnabled(enabled);
        button.setToolTipText(tooltip);
        button.addActionListener(event -> action.run());
        optionsPanel.add(button);
        optionsPanel.add(Box.createVerticalStrut(5));
        javax.swing.SwingUtilities.invokeLater(this::refreshActionButtonWrapping);
    }

    private void refreshActionButtonWrapping() {
        if (optionsPanel == null)
            return;
        int viewportWidth = optionsScroll == null ? 220 : optionsScroll.getViewport().getWidth();
        for (Component component : optionsPanel.getComponents()) {
            if (component instanceof JButton) {
                applyActionButtonWrapping((JButton) component);
            } else if (component instanceof JTextArea) {
                JTextArea notice = (JTextArea) component;
                Object noticeText = notice.getClientProperty("rpg.noticeText");
                if (noticeText instanceof String) {
                    applyOptionNoticeWrapping(notice, (String) noticeText, viewportWidth);
                }
            }
        }
        optionsPanel.revalidate();
        optionsPanel.repaint();
    }

    private void applyActionButtonWrapping(JButton button) {
        Object raw = button.getClientProperty("rpg.actionText");
        if (!(raw instanceof String))
            return;
        int viewportWidth = optionsScroll == null ? 220
                : optionsScroll.getViewport().getExtentSize().width;
        if (viewportWidth <= 0)
            viewportWidth = optionsScroll == null
                    ? 220
                    : optionsScroll.getWidth() - 16;
        viewportWidth = Math.max(100, viewportWidth);

        int textWidth = Math.max(48, viewportWidth - 42);
        java.awt.FontMetrics metrics = button.getFontMetrics(button.getFont());
        List<String> wrappedLines = wrapActionText((String) raw, metrics, textWidth);
        StringBuilder html = new StringBuilder("<html><div>");
        for (int i = 0; i < wrappedLines.size(); i++) {
            if (i > 0)
                html.append("<br>");
            html.append(wrappedLines.get(i).replace("&", "&amp;")
                    .replace("<", "&lt;").replace(">", "&gt;"));
        }
        html.append("</div></html>");
        button.setText(html.toString());

        int height = Math.max(44, 16 + wrappedLines.size() * (metrics.getHeight() + 1));
        int width = Math.max(72, viewportWidth - 2);
        button.setMinimumSize(new Dimension(0, height));
        button.setPreferredSize(new Dimension(width, height));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
    }

    private List<String> wrapActionText(String text, java.awt.FontMetrics metrics, int maxWidth) {
        List<String> result = new ArrayList<>();
        for (String paragraph : text.split("\\R", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split("\\s+")) {
                if (word.isEmpty())
                    continue;
                String candidate = line.length() == 0 ? word : line + " " + word;
                if (line.length() > 0 && metrics.stringWidth(candidate) > maxWidth) {
                    result.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                } else {
                    if (line.length() > 0)
                        line.append(' ');
                    line.append(word);
                }
            }
            result.add(line.toString());
        }
        if (result.isEmpty())
            result.add("");
        return result;
    }

    /**
     * Mensagem informativa com quebra de linha que acompanha a largura real da
     * tela.
     */
    private JTextArea createOptionNotice(String message, Color color, int rows) {
        JTextArea notice = new JTextArea(message, Math.max(1, rows), 16);
        notice.putClientProperty("rpg.noticeText", message);
        notice.setEditable(false);
        notice.setFocusable(false);
        notice.setLineWrap(true);
        notice.setWrapStyleWord(true);
        notice.setOpaque(false);
        notice.setForeground(color);
        notice.setFont(rpgFont(12, Font.BOLD));
        notice.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        notice.setAlignmentX(Component.LEFT_ALIGNMENT);
        int viewportWidth = optionsScroll == null ? 220 : optionsScroll.getViewport().getWidth();
        applyOptionNoticeWrapping(notice, message, viewportWidth);
        return notice;
    }

    /**
     * Redimensiona avisos para que todas as linhas fiquem visíveis em telas
     * estreitas.
     */
    private void applyOptionNoticeWrapping(JTextArea notice, String message, int viewportWidth) {
        int availableWidth = Math.max(54, viewportWidth - 24);
        java.awt.FontMetrics metrics = notice.getFontMetrics(notice.getFont());
        int lineHeight = Math.max(1, metrics.getHeight());
        int rows = 0;
        for (String line : message.split("\\R", -1)) {
            int width = metrics.stringWidth(line);
            rows += Math.max(1, (int) Math.ceil(width / (double) availableWidth));
        }
        rows = Math.max(1, rows);
        notice.setRows(rows);
        int height = rows * lineHeight + 12;
        notice.setPreferredSize(new Dimension(Math.max(60, viewportWidth - 10), height));
        notice.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
    }

    private String wrapButtonHtml(String text, int width) {
        String escaped = text.replace("&", "&amp;")
                .replace("<", "&lt;").replace(">", "&gt;");
        return "<html><div style='width:" + width + "px; white-space:normal;'>"
                + escaped + "</div></html>";
    }

    private void enterSecondRoom(boolean byAccessCard, String cardNarrative) {
        // Se o aviso do duto já apareceu e o jogador usa o cartão para sair,
        // a criatura segue o personagem e inicia a luta imediatamente na sala 02.
        boolean followedFromVent = byAccessCard && ductPromptShown
                && !secondDuctChecked && !gooEnemyDefeated;

        currentRoom = 2;
        secondRoomVisited = true;
        secondRoomDocumentPage = -1;
        updateSituationDisplay();

        if (knightWaitingAtRoom2) {
            knightWaitingAtRoom2 = false;
            rightDoorOpened = true;
            knightEncounterStarted = true;
            String waiting = "Você destranca a passagem e retorna à sala circular. Os passos pesados param por um instante... o Knight Latex ainda está esperando no corredor.";
            addEvent("LOCAL // Você saiu da primeira sala. O Knight Latex continua aguardando na segunda.");
            startKnightCombat(false);
            setStory("COMBATE // KNIGHT LATEX // À ESPERA", waiting);
            return;
        }

        if (followedFromVent) {
            secondDuctChecked = true;
            String chase = "Você passa para a próxima sala e ouve algo te seguindo. "
                    + "Ao olhar para trás, há uma gosma branca se preparando para pular em você...";
            addEvent("LOCAL // Você entrou na sala circular, mas algo veio seguindo você pelo duto.");
            startCombat(CombatOrigin.SECOND_ROOM_CHASE);
            setStory("PERSEGUIÇÃO // SALA 02", chase);
            addEvent(chase);
            return;
        }

        if (secondRoomRandomKnightPending && !knightEncounterStarted) {
            secondRoomRandomKnightPending = false;
            String randomKnightScene = "Você entra na sala circular e percebe que algo grande está se movimentando perto das portas. O Knight Latex estava investigando o local e, ao notar sua presença, vira lentamente na sua direção e se prepara para avançar...";
            addEvent(
                    "LOCAL // O Knight Latex encontrou você na sala circular após começar a investigar o laboratório.");
            startKnightCombat(false);
            setStory("ENCONTRO // SALA 02 // KNIGHT LATEX", randomKnightScene);
            return;
        }

        if (secondRoomRandomGooPending && !knightEncounterStarted) {
            secondRoomRandomGooPending = false;
            String randomGooScene = "Você sai da sua base, e por azar do destino tem uma gosma na sala, ela parece estar investigando o local, e logo após te encontrar ela já fica animada e preparada para te infectar...";
            startCombat(CombatOrigin.SECOND_ROOM_RANDOM);
            setStory("ENCONTRO // SALA 02 // GOSMA", randomGooScene);
            addEvent(
                    "LOCAL // A gosma que estava investigando a sala circular percebeu sua presença e iniciou um confronto.");
            return;
        }

        String roomNarrative = byAccessCard
                ? cardNarrative + "\n\n" + "A sala seguinte tem um formato mais circular. Há uma mesa no meio "
                        + "com alguns frascos, uma faca e uma máscara rasgada. Junto dela existem "
                        + "duas portas, uma à esquerda e outra à direita, além de várias caixas "
                        + "espalhadas pelos cantos."
                : "Você passa pela porta e segue para a próxima sala. Ela tem um formato "
                        + "mais circular, com várias caixas nos cantos, duas portas — uma à "
                        + "esquerda e outra à direita — e, no centro, uma mesa com frascos de "
                        + "vidro para experimentos, mais documentos e uma máscara rasgada.";
        setStory("SALA 02 // LABORATÓRIO CIRCULAR", roomNarrative);
        addEvent("LOCAL // Você entrou na sala circular.");
        rebuildRoomOptions();
    }

    private void returnToFirstRoom() {
        currentRoom = 1;
        baseUnlocked = true;
        // Depois de alcançar a sala circular, a porta entre as duas áreas pode ser
        // reutilizada.
        doorUnlocked = true;
        secondRoomDocumentPage = -1;
        setStory("SALA 01 // BASE IMPROVISADA", "Você volta à sala anterior... talvez não seja tão ruim "
                + "fazer deste lugar uma mini base.");
        addEvent("LOCAL // Você voltou à sala de contenção. A área agora pode ser usada como base.");
        rebuildRoomOptions();
    }

    private void pickUpScientistKnife() {
        if (!"Cientista".equalsIgnoreCase(character.className)
                || currentRoom != 2 || scientistKnifeCollected) {
            return;
        }
        scientistKnifeCollected = true;
        addItem("Faca", 1);
        String result = "Você pega essa faca posicionada convenientemente na mesa, ela pode te ajudar em casos perigosos";
        setStory("INVENTÁRIO // FACA", result);
        addEvent("INVENTÁRIO // Faca coletada. Arma: **1d7 de dano**.");
        rebuildRoomOptions();
    }

    private void startSecondRoomDocuments() {
        secondRoomDocumentPage = 0;
        showNextSecondRoomDocument();
    }

    private void showNextSecondRoomDocument() {
        String[] documents = {
                "Dia 14/04/2014 — Um novo vírus foi descoberto. O nome desse vírus é Pale. "
                        + "Ele é estupidamente fatal e altamente contagioso. Recomenda-se a todos "
                        + "não saírem de casa...",
                "Dia 16/05/2014 — O vírus já matou no total 314.725 pessoas, mas uma nova "
                        + "esperança se ergue. Uma empresa científica está testando uma vacina "
                        + "em animais. Todos os animais que tomaram a vacina se tornaram mais "
                        + "resistentes à doença, com poucos efeitos colaterais visíveis.",
                "Dia 04/08/2014 — Muitas regiões urbanas estão infectadas com a Pale... ela se "
                        + "espalhou pelo ar e deixou muitas zonas inabitáveis. Enquanto isso, o "
                        + "laboratório de pesquisa responsável pela vacina está tendo dificuldades. "
                        + "Eles não revelaram os motivos, mas há suspeitas de que foram descobertos "
                        + "efeitos colaterais envolvendo derretimento das células e comprometimento do DNA.",
                "Dia 19/01/2015 — Já não bastava a Pale, agora há um novo vírus vindo do laboratório "
                        + "que era nossa última esperança, e ele é bem mais brutal. Animais "
                        + "antropomórficos estão andando pelas ruas, consumindo e transformando "
                        + "qualquer um que veem pela frente. Se alguém está lendo este documento, "
                        + "desejo sorte, pois acho que aqui será o fim da humanidade..."
        };
        if (secondRoomDocumentPage < 0) {
            return;
        }
        int page = secondRoomDocumentPage;
        if (page >= documents.length) {
            secondRoomDocumentPage = -1;
            secondRoomDocumentsViewed = true;
            setStory("DOCUMENTOS // FIM DO REGISTRO", "Que merda... você nem sabe que ano é agora. "
                    + "Você apenas deseja que ainda exista alguma forma de sair daqui.");
            addEvent("DOCUMENTOS // Você terminou de ler os quatro registros sobre a Pale e o novo vírus.");
            rebuildRoomOptions();
            return;
        }
        secondRoomDocumentPage++;
        setStory("DOCUMENTO " + (page + 1) + "/4", documents[page]);
        addEvent("DOCUMENTOS // Leitura do registro " + (page + 1) + "/4.");
        rebuildRoomOptions();
    }

    private void searchSecondRoomCrates() {
        MapLayout.LootTable table = mapLayout().lootTable("room2_crates");
        if ((table.maxUses > 0 && secondRoomCrateSearches >= table.maxUses)
                || currentRoom != 2) {
            return;
        }
        int energyCost = campaignLootEnergyCost(table, secondRoomCrateSearches, false);
        if (!spendEnergy(energyCost, "procurar utilitários nas caixas")) {
            return;
        }
        secondRoomCrateSearches++;

        int die = rollDie(20);
        int luck = getStatModifier("Sorte");
        int perception = getSkillValue("Percepção");
        int total = die + luck + perception;
        int desiredTypes = Math.min(table.maxItems,
                total <= 5 ? 1 : total <= 10 ? 2 : total <= 15 ? 3 : 4);
        List<MapLayout.LootEntry> found = chooseLootItems(table, total, desiredTypes,
                crateItemTypesCollected, "caixas da sala 02");

        StringBuilder result = new StringBuilder();
        if (secondRoomCrateSearches == 1) {
            result.append("Você começa a procurar entre as caixas, gastando ")
                    .append(energyCost).append(" de energia. ");
        } else {
            result.append("Você decide fazer outra busca, gastando ")
                    .append(energyCost).append(" de energia. ");
        }
        result.append("\n\nTeste de loot: **1d20 (").append(die).append(") + Sorte (")
                .append(formatSigned(luck)).append(") + Percepção (").append(perception)
                .append(") = ").append(total).append("**.\n\n");

        if (found.isEmpty()) {
            result.append("Você revira as caixas, mas não encontra nenhum tipo de item novo. ")
                    .append("Parece que tudo que ainda poderia ser útil já foi recolhido.");
        } else {
            for (MapLayout.LootEntry entry : found) {
                int amount = randomBetween(entry.minAmount, entry.maxAmount);
                crateItemTypesCollected.add(entry.itemName);
                addItem(entry.itemName, amount);
                if ("Garrafa de álcool 200g".equals(entry.itemName)) {
                    result.append("- **Álcool: ").append(amount).append("ml**\n");
                } else {
                    result.append("- **").append(entry.itemName).append(" x")
                            .append(amount).append("**\n");
                }
            }
            result.append("\nVocê guarda o que conseguiu encontrar.");
        }
        if (table.maxUses == 0 || secondRoomCrateSearches < table.maxUses) {
            result.append("\n\nAinda pode procurar nas caixas mais ")
                    .append(table.maxUses == 0 ? "vezes ilimitadas."
                            : (table.maxUses - secondRoomCrateSearches) + " vez(es).");
        } else {
            result.append("\n\nVocê não pretende revirar as caixas novamente. Agora pode desmontá-las.");
        }

        setStory("CAIXAS // UTILITÁRIOS", result.toString());
        List<String> foundNames = new ArrayList<>();
        for (MapLayout.LootEntry entry : found)
            foundNames.add(entry.itemName);
        addEvent("EXPLORAÇÃO // Busca " + secondRoomCrateSearches + "/"
                + (table.maxUses == 0 ? "ilimitado" : table.maxUses) + ". Loot: 1d20 (" + die
                + ") + Sorte (" + formatSigned(luck) + ") + Percepção (" + perception
                + ") = " + total + ". Tipos encontrados: "
                + (found.isEmpty() ? "nenhum" : String.join(", ", foundNames))
                + ". Energia gasta: **" + energyCost + "**.");
        rebuildRoomOptions();
    }

    private void collectFirstRoomContainer() {
        if (firstRoomContainerCollected || !unlockedIdeaCrafts.contains("Suco de laranja") || currentRoom != 1)
            return;
        firstRoomContainerCollected = true;
        addItem("Recipiente", 1);
        setStory("EXPLORAÇÃO // RECIPIENTE",
                "Você encontra um pequeno recipiente de vidro que pode servir para preparar alguma mistura.");
        addEvent("INVENTÁRIO // 1 recipiente de vidro coletado na sala de contenção.");
        rebuildRoomOptions();
    }

    private void collectSecondRoomContainers() {
        if (currentRoom != 2 || !unlockedIdeaCrafts.contains("Suco de laranja") || secondRoomContainersCollected >= 2)
            return;
        int amount = 2 - secondRoomContainersCollected;
        secondRoomContainersCollected = 2;
        addItem("Recipiente", amount);
        setStory("EXPLORAÇÃO // RECIPIENTES",
                "Você encontra dois recipientes de vidro entre os materiais de experimento e os guarda.");
        addEvent("INVENTÁRIO // " + amount + " recipientes de vidro coletados na sala circular.");
        rebuildRoomOptions();
    }

    private void disassembleCardboardBoxes() {
        MapLayout.LootTable table = mapLayout().lootTable("room2_crates");
        if (currentRoom != 2 || table.maxUses == 0
                || secondRoomCrateSearches < table.maxUses
                || secondRoomBoxDisassemblies >= maximumBoxDisassemblies)
            return;
        if (!spendEnergy(3, "desmontar as caixas de papelão"))
            return;
        secondRoomBoxDisassemblies++;
        int die = rollDie(3);
        int baseAmount = die + 2;
        int luck = getStatModifier("Sorte");
        int total = Math.max(0, baseAmount + luck);
        addItem("Pedaços de papelão", total);
        String result = "Você começa a arrancar pedaço por pedaço das caixas, as separando para utilizar mais tarde...\n\n"
                + "Você conseguiu **" + total + " pedaços de papelão** (" + baseAmount
                + " + modificador de Sorte " + formatSigned(luck) + "). Ainda pode desmontar "
                + (maximumBoxDisassemblies - secondRoomBoxDisassemblies) + " vez(es).";
        setStory("EXPLORAÇÃO // DESMONTAR CAIXAS", result);
        addEvent("EXPLORAÇÃO // Caixas desmontadas " + secondRoomBoxDisassemblies + "/"
                + maximumBoxDisassemblies + ". Papelão: 1d3 (" + die + ") + 2 = " + baseAmount
                + " + modificador de Sorte (" + formatSigned(luck) + ") = **" + total
                + "**. Energia gasta: **3**.");
        rebuildRoomOptions();
    }

    private int randomBetween(int minimum, int maximum) {
        return RANDOM.nextInt(maximum - minimum + 1) + minimum;
    }

    private void investigateLeftDoor() {
        leftDoorInvestigated = true;
        secondRoomDoorsChecked = true;
        String result = "Você se aproxima da porta da esquerda. Atrás dela existe um pequeno corredor, "
                + "mas a própria porta está trancada e não parece ceder. Por enquanto, não há como passar.";
        setStory("PORTA DA ESQUERDA // TRANCADA", result);
        addEvent("EXPLORAÇÃO // A porta da esquerda leva a um pequeno corredor, mas permanece trancada.");
        rebuildRoomOptions();
    }

    private void investigateRightDoor() {
        rightDoorInvestigated = true;
        secondRoomDoorsChecked = true;
        String result = "Você examina a porta da direita. Ela dá acesso a um pequeno corredor, "
                + "e a fechadura parece funcionar normalmente. Não dá para enxergar o que existe lá dentro.";
        setStory("PORTA DA DIREITA // CORREDOR", result);
        addEvent("EXPLORAÇÃO // A porta da direita leva a um pequeno corredor e pode ser aberta.");
        rebuildRoomOptions();
    }

    private void openRightDoor() {
        if (currentRoom != 2 || !rightDoorInvestigated || rightDoorOpened || knightEncounterStarted)
            return;
        if (getSkillValue("Intuição") >= 1
                && currentEnergy * 100L < getMaxEnergy() * 60L) {
            knightEnergyWarning = true;
            setStory("PORTA DA DIREITA // PRESSENTIMENTO",
                    "Você sente que é melhor entrar na sala quando estiver bem descansado...");
            addEvent("INTUIÇÃO // Seu pressentimento sugere descansar antes de abrir a porta da direita.");
            rebuildRoomOptions();
            return;
        }
        revealKnightAtDoor();
    }

    private void confirmOpenRightDoor() {
        if (!knightEnergyWarning)
            return;
        knightEnergyWarning = false;
        revealKnightAtDoor();
    }

    private void revealKnightAtDoor() {
        rightDoorOpened = true;
        knightEncounterStarted = true;
        String result = "Você se esgueira na porta a direita, você tenta abrir ela e supreendentemente, ela abre, você vê pelo pequeno vão que ela abriu uma sombra de 2 metros de altura... Não parece uma boa ideia entrar despreparado";
        setStory("CORREDOR // KNIGHT LATEX", result);
        addEvent("ENCONTRO // Um Knight Latex bloqueia o pequeno corredor atrás da porta direita.");
        rebuildRoomOptions();
    }

    private void fleeFromKnight() {
        if (!knightEncounterStarted || currentRoom != 2 || inCombat)
            return;
        int die = rollDie(20);
        int dexterity = getStatModifier("Destreza") - (knightPrecisionAgilityPenalty ? 1 : 0);
        int initialTotal = die + dexterity;
        int total = maybeUsePersistentReroll(20, dexterity, 16, initialTotal, "fugir do Knight Latex");
        if (total != initialTotal)
            die = total - dexterity;
        addEvent("FUGA // 1d20 (" + die + ") + modificador de Destreza ("
                + formatSigned(dexterity) + ") = **" + total + "**. Necessário: **16**.");
        if (total >= 16) {
            currentRoom = 1;
            baseUnlocked = true;
            knightWaitingAtRoom2 = true;
            knightEncounterStarted = false;
            knightEnergyWarning = false;
            String result = "Você começa a correr e ouve passos pesados atrás de você, depois de quase ter um infarto você entra na sala e barrica a porta com a mesa que fica ao lado dela, a criatura começa a bater com tudo tentando abrir a porta mas não consegue... você sabe que se for sair para fora você ira ter que enfrentar ela...";
            setStory("FUGA // PORTA BARRICADA", result);
            addEvent("FUGA // Teste de Destreza: " + total
                    + ". Você conseguiu barricar a primeira sala; o Knight espera na segunda.");
            rebuildRoomOptions();
            return;
        }

        String result = "Você começa a correr em direção a primeira sala que você entrou, mas de repente você sente 2 braços te segurando, como se fosse um abraço, e rapidamente a gosma começa a sair dos braços e se espalhar no seu corpo, aumentando sua infecção em 20%";
        setStory("FUGA // CAPTURADO", result);
        addEvent("FUGA // Teste de Destreza: " + total + ". Você foi alcançado e agarrado pelo Knight Latex.");
        startKnightCombat(true);
        int infectionBeforeCapture = currentInfection;
        applyInfectionGain(20, "A captura durante a fuga aumentou a infecção em **20%**.");
        knightLastGrabInfection = Math.max(0, currentInfection - infectionBeforeCapture);
        updateSituationDisplay();
        if (gameOver)
            return;
        setStory("COMBATE // KNIGHT LATEX // AGARRADO",
                result + "\n\nO Knight Latex mantém você preso. É preciso causar 8 de dano para se soltar.");
        rebuildRoomOptions();
    }

    private void startKnightCombat(boolean startGrabbed) {
        knightEncounterStarted = true;
        startCombat(CombatOrigin.KNIGHT_DOOR, false);
        gooEnemyHp = 28;
        knightGrabbed = startGrabbed;
        knightGrabDamage = 0;
        knightLastGrabInfection = 0;
        knightChargeBonus = 0;
        knightPrecisionAgilityPenalty = false;
        knightStunTurns = 0;
        updateSituationDisplay();
        setStory(startGrabbed ? "COMBATE // KNIGHT LATEX // AGARRADO" : "COMBATE // KNIGHT LATEX",
                startGrabbed ? "O Knight Latex mantém você agarrado; cause 8 de dano para conseguir se soltar."
                        : "O Knight Latex bloqueia sua passagem e se prepara para atacar.");
        addEvent("COMBATE // Knight Latex encontrado. HP: 28.");
    }

    private void enterThirdRoom() {
        if (!knightBypassedAwaitingEntry || currentRoom != 2)
            return;
        knightBypassedAwaitingEntry = false;
        enterThirdRoomAfterKnight();
        String result = "Olhando direito agora, você vê uma laranjeira com algumas laranjas nela, e algumas caixas logo atrás da árvore, hora de aproveitar o loot novo";
        setStory("SALA 03 // LARANJEIRA", result);
        addEvent("LOCAL // Você entrou na terceira sala pela passagem à direita.");
        rebuildRoomOptions();
    }

    private void enterThirdRoomAfterKnight() {
        currentRoom = 3;
        thirdRoomVisited = true;
        lastOrangeTreeCollectionDay = Math.min(lastOrangeTreeCollectionDay, currentDay - 1);
        updateSituationDisplay();
    }

    private boolean hasRemovalMaterial() {
        return hasItem("Cacos de plástico") || hasItem("Pedaços de papelão") || hasItem("Papelão");
    }

    private void removeWallGoo() {
        if (ventilationSealed || !gooWallPresent || !hasRemovalMaterial())
            return;
        if (!spendEnergy(4, "retirar a gosma da parede"))
            return;
        String material = hasItem("Cacos de plástico") ? "Cacos de plástico"
                : (inventory.getOrDefault("Pedaços de papelão", 0) > 0 ? "Pedaços de papelão" : "Papelão");
        if ("Cacos de plástico".equals(material))
            removeItem(material, 1);
        else
            consumeCardboardMaterials(1);
        int die = rollDie(20);
        int luck = getStatModifier("Sorte");
        int total = die + luck;
        if (total < 15) {
            total = maybeUsePersistentReroll(20, luck, 15, total, "retirar a gosma da parede");
            die = total - luck;
        }
        gooWallPresent = false;
        gooWallRemoved = true;
        addEvent("AÇÃO // Você usou 1 " + material + " e gastou **4 de energia** para retirar a gosma.");
        if (total >= 15) {
            String result = "Você pega um pedaço de " + material.toLowerCase()
                    + " e começa a retirar a gosma da parede. Com cuidado, consegue removê-la "
                    + "facilmente e a joga dentro do duto de ventilação. Você só consegue ouvir "
                    + "ela rastejando para longe...";
            floorGooPresent = false;
            setStory("LIMPEZA // SUCESSO", result + "\n\nTeste: **1d20 (" + die
                    + ") + modificador de Sorte (" + formatSigned(luck) + ") = " + total + "**. Necessário: **15**.");
            addEvent("LIMPEZA // Sucesso ao retirar a gosma da parede.");
            pendingStoryAction = this::rebuildRoomOptions;
        } else {
            String result = "Você consegue retirar a gosma da parede, mas ela cai no chão e "
                    + "parece estar interessada em você agora...";
            floorGooPresent = true;
            setStory("LIMPEZA // FALHA", result + "\n\nTeste: **1d20 (" + die
                    + ") + modificador de Sorte (" + formatSigned(luck) + ") = " + total + "**. Necessário: **15**.");
            addEvent(
                    "LIMPEZA // Falha ao retirar a gosma. A criatura caiu no chão; aguarda confirmação para iniciar combate.");
            pendingStoryAction = () -> startCombat(CombatOrigin.BASE_WALL);
        }
        rebuildRoomOptions();
    }

    private void cleanFloorGoo() {
        if (ventilationSealed || !floorGooPresent || !spendEnergy(6, "limpar os vestígios de gosma"))
            return;
        floorGooPresent = false;
        String result = "Você pega uma das caixas e começa a usá-la para arrastar os vestígios "
                + "da gosma até o duto de ventilação. Isso te cansa, mas, após várias tentativas, "
                + "você consegue limpar o chão.";
        setStory("BASE // LIMPEZA DO CHÃO", result);
        addEvent("BASE // Vestígios de gosma removidos do chão. Energia gasta: **6**.");
        rebuildRoomOptions();
    }

    private int getFallbackVentilationCardboard() {
        return Math.min(6, getTotalCardboardMaterials());
    }

    private boolean canSealVentilation() {
        return getFallbackVentilationCardboard() >= 6;
    }

    private void sealVentilation() {
        if (ventilationSealed)
            return;
        if (getFallbackVentilationCardboard() < 6) {
            setStory("BASE // MATERIAL INSUFICIENTE",
                    "Para tampar a ventilação, você precisa de **6 unidades somando Papelão e Pedaços de papelão**.");
            rebuildRoomOptions();
            return;
        }
        if (!spendEnergy(5, "tampar a ventilação"))
            return;
        consumeCardboardMaterials(6);
        MapLayout.LootTable room2Loot = mapLayout().lootTable("room2_crates");
        if ((room2Loot.maxUses == 0 || secondRoomCrateSearches < room2Loot.maxUses)
                && secondRoomBoxDisassemblies == 0) {
            maximumBoxDisassemblies = 2;
        }
        ventilationSealed = true;
        String result = "Você pega várias caixas de papelão e as coloca sobre a entrada da "
                + "ventilação. Espera não ter que abrir aquilo novamente...";
        setStory("BASE // VENTILAÇÃO TAMPADA", result);
        addEvent("BASE // Ventilação bloqueada com 6 unidades de papelão. Energia gasta: **5**.");
        rebuildRoomOptions();
    }

    private boolean hasRemainingIdeaCrafts() {
        return !unlockedIdeaCrafts.contains("Suco de laranja")
                || !unlockedIdeaCrafts.contains("Escudo de papelão")
                || !unlockedIdeaCrafts.contains("Cama de algodão")
                || !unlockedIdeaCrafts.contains("Avião de papel")
                || !unlockedIdeaCrafts.contains("Escudo aprimorado");
    }

    /**
     * Só permite imaginar receitas para as quais o personagem já encontrou o
     * material-chave.
     */
    private List<String> getAvailableIdeaCrafts() {
        List<String> available = new ArrayList<>();
        if (!unlockedIdeaCrafts.contains("Suco de laranja") && hasItem("Laranjas")) {
            available.add("Suco de laranja");
        }
        if (!unlockedIdeaCrafts.contains("Escudo de papelão") && hasCardboardMaterials(1)) {
            available.add("Escudo de papelão");
        }
        if (!unlockedIdeaCrafts.contains("Escudo aprimorado")
                && unlockedIdeaCrafts.contains("Escudo de papelão")
                && hasItem("Escudo de papelão") && inventory.getOrDefault("Placa de ferro", 0) >= 1) {
            available.add("Escudo aprimorado");
        }
        if (!unlockedIdeaCrafts.contains("Cama de algodão") && hasItem("Saco de algodão 500g")) {
            available.add("Cama de algodão");
        }
        if (!unlockedIdeaCrafts.contains("Avião de papel") && hasPaperForAirplaneIdea()) {
            available.add("Avião de papel");
        }
        return available;
    }

    private boolean hasPaperForAirplaneIdea() {
        return inventory.getOrDefault("Papéis", 0) > 0 || inventory.getOrDefault("Papel", 0) > 0;
    }

    private void thinkOfIdea() {
        if (!hasRemainingIdeaCrafts() || currentRoom != 1 || !baseUnlocked) {
            return;
        }
        List<String> availableIdeas = getAvailableIdeaCrafts();
        if (availableIdeas.isEmpty()) {
            String message = "Você tenta pensar em algo, só que com os itens atuais você não consegue pensar em nenhuma ideia";
            setStory("IDEIA // SEM MATERIAIS", message);
            addEvent(
                    "IDEIA // Tentativa sem materiais-chave. Nenhum dado foi rolado e o intervalo de dois dias não foi consumido.");
            rebuildRoomOptions();
            return;
        }
        if (currentDay - lastIdeaDay < 2) {
            return;
        }

        // O intervalo só começa quando existe pelo menos uma ideia possível para
        // tentar.
        lastIdeaDay = currentDay;
        int die = rollDie(20);
        int intelligence = getStatModifier("Inteligência");
        int total = die + intelligence;
        if (total <= ideaDifficulty) {
            total = maybeUsePersistentReroll(20, intelligence, ideaDifficulty + 1,
                    total, "pensar em uma nova receita");
            die = total - intelligence;
        }
        if (total <= ideaDifficulty) {
            String failure = "Você tenta pensar em alguma utilidade para os materiais, mas não consegue chegar a uma ideia boa o bastante.";
            setStory("IDEIA // SEM RESULTADO", failure + "\n\nTeste: **1d20 (" + die
                    + ") + modificador de Inteligência (" + formatSigned(intelligence) + ") = " + total
                    + "**. Necessário: **mais que " + ideaDifficulty + "**. Tente novamente após dois dias.");
            addEvent("IDEIA // Teste falhou: 1d20 (" + die + ") + modificador de Inteligência ("
                    + formatSigned(intelligence)
                    + ") = " + total + ". Dificuldade atual: maior que " + ideaDifficulty
                    + ". Próxima tentativa em 2 dias.");
            rebuildRoomOptions();
            return;
        }

        String unlocked = availableIdeas.get(RANDOM.nextInt(availableIdeas.size()));
        unlockedIdeaCrafts.add(unlocked);
        String explanation;
        switch (unlocked) {
            case "Suco de laranja":
                explanation = "Você fica pensando, e ao ver a laranja em sua mão acaba cogitando em uma ideia, pegar algum dos frascos de vidros espalhados e usar como recipiente para fazer um suco de laranja...";
                break;
            case "Escudo de papelão":
                explanation = "Você se senta no chão e fica pensando, após a luta contra uma daquelas coisas você prefere fazer um escudo, então pensa em fazer um de papelão... infelizmente é o único material que tem aqui...";
                break;
            case "Escudo aprimorado":
                explanation = "Sentado no chão você observa seu escudo meio básico, e ao ver as placas de ferro pensa em moldar elas ao redor do escudo para oferecer proteção extra, vai demorar? Sim, Vai dar trabalho? Sim, mas vale a pena";
                break;
            case "Cama de algodão":
                explanation = "Ao se sentar no chão duro você fica observando as coisas que coletou... e teve uma ideia, fazer uma base de papelão e colocar o algodão em cima, para fazer uma espécie de cama para dormir melhor...";
                break;
            default:
                explanation = "Você fica olhando para os papeis, e decidi criar aviões de papeis para tentar distrair seus inimigos, é uma ideia boba, mas dependendo da inteligência das criaturas, talvez dê certo";
                break;
        }
        setStory("IDEIA // NOVA RECEITA", explanation + "\n\n**Receita desbloqueada: " + unlocked + "**.");
        addEvent("IDEIA // Sucesso: 1d20 (" + die + ") + modificador de Inteligência (" + formatSigned(intelligence)
                + ") = **" + total + "** > " + ideaDifficulty + ". Receita desbloqueada: **" + unlocked + "**.");
        ideaDifficulty += 2;
        addEvent("IDEIA // A próxima dificuldade aumentou para mais que " + ideaDifficulty
                + ". Você poderá pensar novamente após dois dias.");
        rebuildRoomOptions();
    }

    private List<CraftRecipe> buildCraftRecipes() {
        List<CraftRecipe> recipes = new ArrayList<>();
        if ("Sujeito de Teste".equalsIgnoreCase(character.className)) {
            recipes.add(new CraftRecipe("lockpick", "Lockpick improvisado",
                    "2 Cacos de plástico OU 1 Grampo de metal",
                    "Pode tentar abrir algumas portas ou caixas; o método errado pode machucar você.",
                    "Uma ferramenta improvisada, frágil, mas melhor do que usar as próprias mãos.", 3));
        }
        if ("Cientista".equalsIgnoreCase(character.className)) {
            recipes.add(new CraftRecipe("disinfectant", "Desinfetante",
                    "1 Pano limpo OU 2 Pedaços de tecido + 50ml de álcool",
                    "Reduz a infecção. Autocontrole e Medicina aumentam a quantidade removida.",
                    "Uma mistura de limpeza que pode retardar a infecção e remover parte dela.", 1));
        }
        if ("Guarda".equalsIgnoreCase(character.className)) {
            recipes.add(new CraftRecipe("armor", "Armadura improvisada",
                    "5 Papelão ou Pedaços de papelão",
                    "+2 HP máximo; absorve até 15 pontos de infecção e quebra após 2 de dano físico recebido.",
                    "Isso realmente pode te proteger de algo?.. você espera que sim.", 4));
        }
        if (unlockedIdeaCrafts.contains("Peitoral de papelão")) {
            recipes.add(new CraftRecipe("cardboard_chestplate", "Peitoral de papelão",
                    "8 Papelão ou Pedaços de papelão",
                    "+2 HP máximo; absorve até 20% de infecção e absorve até 5 de dano físico antes de quebrar.",
                    "Com o que aprendeu no treinamento, você reforça várias camadas de papelão para proteger o tronco.", 4));
        }
        if (unlockedIdeaCrafts.contains("Suco de laranja")) {
            recipes.add(new CraftRecipe("orange_juice", "Suco de laranja",
                    "3 Laranjas + 1 Recipiente",
                    "Recupera de 14 a 20 de energia. O valor é definido no preparo por 1d20 + bônus de Destreza e fica salvo no frasco.",
                    "Uma bebida improvisada. O gosto pode não ser dos melhores, mas parece nutritiva.", 2));
        }
        if (unlockedIdeaCrafts.contains("Escudo de papelão")) {
            recipes.add(new CraftRecipe("shield", "Escudo de papelão",
                    "4 Papelão ou Pedaços de papelão",
                    "Ao defender, bloqueia até 6 de dano físico ou absorve até 20% de infecção antes de quebrar.",
                    "Isso pode servir por um breve período de tempo, é melhor ter do que não ter...", 4));
        }
        if (unlockedIdeaCrafts.contains("Escudo aprimorado")) {
            recipes.add(new CraftRecipe("improved_shield", "Escudo aprimorado",
                    "2 Placas de ferro + 1 Escudo de papelão",
                    "Ao defender, absorve até 12 de dano físico e 35% de infecção. Se acumular 35% de látex, fica inutilizável até ser limpo na base.",
                    "Se usando o escudo de papelão como base você pega as placas de ferro e com MUITO esforço, molda elas para cercarem o escudo de papelão",
                    12));
        }
        if (unlockedIdeaCrafts.contains("Cama de algodão")) {
            recipes.add(new CraftRecipe("cotton_bed", "Cama de algodão",
                    "1 Saco de algodão 500g + 10 Papelão ou Pedaços de papelão",
                    "Ao dormir nela: energia recuperada ×1,2 +2; HP recuperado +2.",
                    "Melhor que apenas um simples travesseiro...", 3));
        }
        if (unlockedIdeaCrafts.contains("Avião de papel")) {
            recipes.add(new CraftRecipe("paper_airplane", "Avião de papel",
                    "1 Papel",
                    "Durante a luta, pode distrair o inimigo por 1 turno. Teste: 1d20 + Pontaria; mínimo 6 para gosma e 12 para Knight Latex.",
                    "Um avião de papel improvisado para chamar a atenção da criatura.", 1));
        }
        return recipes;
    }

    private boolean canCraft(CraftRecipe recipe) {
        if (recipe.energyCost > 0 && currentEnergy <= recipe.energyCost)
            return false;
        switch (recipe.id) {
            case "lockpick":
                return hasItem("Cacos de plástico") && inventory.getOrDefault("Cacos de plástico", 0) >= 2
                        || hasItem("Grampos de metal");
            case "disinfectant":
                return hasItem("Garrafa de álcool 200g")
                        && inventory.getOrDefault("Garrafa de álcool 200g", 0) >= 50
                        && (hasItem("Pano limpo") || inventory.getOrDefault("Pedaços de tecido", 0) >= 2);
            case "armor":
                return !improvisedArmorActive && hasCardboardMaterials(5);
            case "cardboard_chestplate":
                return !improvisedArmorActive && !hasCardboardArmor() && hasCardboardMaterials(8);
            case "orange_juice":
                return inventory.getOrDefault("Laranjas", 0) >= 3 && hasItem("Recipiente");
            case "shield":
                return !cardboardShieldActive && !hasItem("Escudo aprimorado")
                        && hasCardboardMaterials(4);
            case "improved_shield":
                return hasItem("Escudo de papelão")
                        && inventory.getOrDefault("Placa de ferro", 0) >= 2
                        && !hasItem("Escudo aprimorado");
            case "cotton_bed":
                return !hasItem("Cama de algodão") && hasItem("Saco de algodão 500g")
                        && hasCardboardMaterials(10);
            case "paper_airplane":
                return hasPaperForAirplaneIdea();
            default:
                return false;
        }
    }

    /**
     * Materiais efetivamente escolhidos para a receita, já resolvendo alternativas.
     */
    private List<CraftMaterialCost> getCraftMaterialCosts(CraftRecipe recipe) {
        List<CraftMaterialCost> costs = new ArrayList<>();
        switch (recipe.id) {
            case "lockpick":
                if (inventory.getOrDefault("Cacos de plástico", 0) >= 2) {
                    costs.add(new CraftMaterialCost("Cacos de plástico", "Cacos de plástico",
                            2, MaterialRarity.COMMON));
                } else {
                    costs.add(new CraftMaterialCost("Grampos de metal", "Grampos de metal",
                            1, MaterialRarity.RARE));
                }
                break;
            case "disinfectant":
                if (hasItem("Pano limpo")) {
                    costs.add(new CraftMaterialCost("Pano limpo", "Pano limpo",
                            1, MaterialRarity.COMMON));
                } else {
                    costs.add(new CraftMaterialCost("Pedaços de tecido", "Pedaços de tecido",
                            2, MaterialRarity.COMMON));
                }
                costs.add(new CraftMaterialCost("Garrafa de álcool 200g", "Álcool",
                        50, MaterialRarity.COMMON));
                break;
            case "armor":
                costs.add(new CraftMaterialCost(CARDBOARD_COST_KEY,
                        "Papelão/Pedaços de papelão", 5, MaterialRarity.COMMON));
                break;
            case "cardboard_chestplate":
                costs.add(new CraftMaterialCost(CARDBOARD_COST_KEY,
                        "Papelão/Pedaços de papelão", 8, MaterialRarity.COMMON));
                break;
            case "orange_juice":
                costs.add(new CraftMaterialCost("Laranjas", "Laranjas",
                        3, MaterialRarity.COMMON));
                costs.add(new CraftMaterialCost("Recipiente", "Recipiente de vidro",
                        1, MaterialRarity.RARE));
                break;
            case "shield":
                costs.add(new CraftMaterialCost(CARDBOARD_COST_KEY,
                        "Papelão/Pedaços de papelão", 4, MaterialRarity.COMMON));
                break;
            case "improved_shield":
                costs.add(new CraftMaterialCost("Escudo de papelão", "Escudo de papelão",
                        1, MaterialRarity.COMMON));
                costs.add(new CraftMaterialCost("Placa de ferro", "Placa de ferro",
                        2, MaterialRarity.RARE));
                break;
            case "cotton_bed":
                costs.add(new CraftMaterialCost(CARDBOARD_COST_KEY, "Papelão/Pedaços de papelão",
                        10, MaterialRarity.COMMON));
                costs.add(new CraftMaterialCost("Saco de algodão 500g", "Saco de algodão 500g",
                        1, MaterialRarity.RARE));
                break;
            case "paper_airplane":
                String paper = hasItem("Papéis") ? "Papéis" : "Papel";
                costs.add(new CraftMaterialCost(paper, paper, 1, MaterialRarity.COMMON));
                break;
            default:
                break;
        }
        return costs;
    }

    private List<CraftMaterialCost> getRobotUpgradeMaterialCosts(RobotUpgrade upgrade) {
        List<CraftMaterialCost> costs = new ArrayList<>();
        switch (upgrade.id) {
            case "attack1":
                costs.add(new CraftMaterialCost("Grampos de metal", "Grampos de metal", 6, MaterialRarity.COMMON));
                break;
            case "attack2":
                costs.add(new CraftMaterialCost("Placa de ferro", "Placa de ferro", 1, MaterialRarity.RARE));
                break;
            case "attack3":
                costs.add(new CraftMaterialCost("Placa de ferro", "Placa de ferro", 2, MaterialRarity.RARE));
                costs.add(new CraftMaterialCost("Grampos de metal", "Grampos de metal", 12, MaterialRarity.COMMON));
                break;
            case "attack4":
                costs.add(new CraftMaterialCost("Chip de computador básico", "Chip de computador básico", 2, MaterialRarity.RARE));
                costs.add(new CraftMaterialCost("Placa de ferro", "Placa de ferro", 3, MaterialRarity.RARE));
                costs.add(new CraftMaterialCost("Peso de academia", "Peso de academia", 1, MaterialRarity.RARE));
                break;
            case "disinfect1":
                costs.add(new CraftMaterialCost("Pano limpo", "Pano limpo", 2, MaterialRarity.COMMON));
                break;
            case "disinfect2":
                costs.add(new CraftMaterialCost("Garrafa de álcool 200g", "Álcool", 200, MaterialRarity.COMMON));
                costs.add(new CraftMaterialCost("Pano limpo", "Pano limpo", 3, MaterialRarity.COMMON));
                break;
            case "disinfect3":
                costs.add(new CraftMaterialCost("Garrafa de álcool 200g", "Álcool", 400, MaterialRarity.COMMON));
                costs.add(new CraftMaterialCost("Pano limpo", "Pano limpo", 6, MaterialRarity.COMMON));
                break;
            case "storage1":
                costs.add(new CraftMaterialCost(CARDBOARD_COST_KEY,
                        "Papelão/Pedaços de papelão", 8, MaterialRarity.COMMON));
                break;
            case "storage2":
                costs.add(new CraftMaterialCost(CARDBOARD_COST_KEY,
                        "Papelão/Pedaços de papelão", 12, MaterialRarity.COMMON));
                costs.add(new CraftMaterialCost("Placa de ferro", "Placa de ferro", 2, MaterialRarity.RARE));
                break;
            case "storage3":
                costs.add(new CraftMaterialCost(CARDBOARD_COST_KEY,
                        "Papelão/Pedaços de papelão", 20, MaterialRarity.COMMON));
                costs.add(new CraftMaterialCost("Placa de ferro", "Placa de ferro", 3, MaterialRarity.RARE));
                break;
            case "items":
                costs.add(new CraftMaterialCost("Placa de ferro", "Placa de ferro", 2, MaterialRarity.RARE));
                costs.add(new CraftMaterialCost("Livro de medicina", "Livro de medicina", 1, MaterialRarity.RARE));
                break;
            case "refrigeration1":
                costs.add(new CraftMaterialCost("Placa de ferro", "Placa de ferro", 2, MaterialRarity.RARE));
                costs.add(new CraftMaterialCost("Chip de computador básico", "Chip de computador básico", 1, MaterialRarity.RARE));
                break;
            case "refrigeration2":
                costs.add(new CraftMaterialCost("Placa de ferro", "Placa de ferro", 2, MaterialRarity.RARE));
                costs.add(new CraftMaterialCost("Chip de computador básico", "Chip de computador básico", 3, MaterialRarity.RARE));
                break;
            default:
                break;
        }
        return costs;
    }

    /**
     * Gambiara: a cada 4 pontos no resultado final economiza 1 unidade comum;
     * a cada 15 pontos economiza 1 unidade rara. A devolução máxima de cada material
     * é metade do custo (arredondada para baixo); custos de 1 unidade nunca devolvem item.
     */
    static int maximumGambiarraRefund(int originalCost) {
        return Math.max(0, originalCost) / 2;
    }

    private CraftSavings rollGambiarraSavings(String craftName,
            List<CraftMaterialCost> materialCosts) {
        Map<String, Integer> saved = new LinkedHashMap<>();
        if (!hasCharacteristic("Gambiara")) {
            return new CraftSavings(saved, "", "");
        }

        int die = rollDie(20);
        int dexterity = getStatModifier("Destreza");
        int total = die + dexterity;
        int commonRemaining = Math.max(0, total) / 4;
        int rareRemaining = Math.max(0, total) / 15;
        List<String> savedDescriptions = new ArrayList<>();

        for (MaterialRarity rarity : MaterialRarity.values()) {
            int remaining = rarity == MaterialRarity.COMMON ? commonRemaining : rareRemaining;
            for (CraftMaterialCost cost : materialCosts) {
                if (remaining <= 0)
                    break;
                if (cost.rarity != rarity)
                    continue;
                int alreadySaved = saved.getOrDefault(cost.key, 0);
                int maximumRefund = maximumGambiarraRefund(cost.amount);
                int availableToSave = Math.max(0,
                        Math.min(cost.amount - alreadySaved, maximumRefund - alreadySaved));
                int amount = Math.min(remaining, availableToSave);
                if (amount <= 0)
                    continue;
                saved.merge(cost.key, amount, Integer::sum);
                remaining -= amount;
                savedDescriptions.add(amount + " unidade(s) de " + cost.displayName);
            }
        }

        String roll = "Gambiara em " + craftName + ": 1d20 (" + die + ") + Destreza ("
                + formatSigned(dexterity) + ") = " + total + ".";
        String description = savedDescriptions.isEmpty()
                ? "Gambiara: nenhum material foi economizado neste craft."
                : "Gambiara economizou: " + String.join("; ", savedDescriptions) + ".";
        addEvent("CARACTERÍSTICA // " + roll + " " + description);
        return new CraftSavings(saved, description, roll);
    }

    private void consumeCraftMaterial(String itemName, int amount, CraftSavings savings) {
        int saved = savings == null ? 0 : savings.saved(itemName);
        int consume = Math.max(0, amount - saved);
        if (consume > 0)
            removeItem(itemName, consume);
    }

    private void consumeCraftCardboard(int amount, CraftSavings savings) {
        int saved = savings == null ? 0 : savings.saved(CARDBOARD_COST_KEY);
        consumeCardboardMaterials(Math.max(0, amount - saved));
    }

    private String getCraftSavingsNarrative(CraftSavings savings) {
        if (savings == null || savings.description.isEmpty())
            return "";
        return "\n\n" + savings.rollDescription + " " + savings.description;
    }

    private void openCraftHud() {
        if (gameOver || inCombat || currentRoom != 1 || !baseUnlocked)
            return;
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner);
        dialog.setUndecorated(true);
        dialog.setModalityType(Dialog.ModalityType.APPLICATION_MODAL);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(TERMINAL_BLACK);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(TERMINAL_GREEN, 2),
                BorderFactory.createEmptyBorder(12, 14, 14, 14)));
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        JLabel title = sectionHeading("> BANCADA // RECEITAS CONHECIDAS");
        title.setFont(rpgFont(17, Font.BOLD));
        header.add(title, BorderLayout.CENTER);
        JButton close = createButton("X", 15);
        close.setPreferredSize(new Dimension(40, 36));
        close.addActionListener(event -> dialog.dispose());
        header.add(close, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);

        JPanel list = new JPanel();
        list.setOpaque(true);
        list.setBackground(TERMINAL_BLACK);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        Rectangle usableScreen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int dialogWidth = Math.max(320, Math.min(620, usableScreen.width - 32));
        int dialogHeight = Math.max(360, Math.min(620, usableScreen.height - 48));
        int detailWidth = Math.max(180, dialogWidth - 100);
        List<CraftRecipe> recipes = buildCraftRecipes();
        if (recipes.isEmpty()) {
            list.add(createOptionNotice(
                    "Você ainda não conhece nenhuma receita. Use PENSAR EM ALGUMA IDEIA para tentar desenvolver novas formas de utilizar os materiais.",
                    DIM_GREEN, 3));
        }
        for (CraftRecipe recipe : recipes) {
            JPanel card = new JPanel();
            card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
            card.setOpaque(true);
            card.setBackground(new Color(7, 16, 9));
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(DIM_GREEN, 1),
                    BorderFactory.createEmptyBorder(9, 10, 9, 10)));
            JLabel name = sectionHeading("> " + recipe.name.toUpperCase());
            name.setFont(rpgFont(13, Font.BOLD));
            card.add(name);
            card.add(Box.createVerticalStrut(5));
            card.add(createCraftDetailLabel("CUSTO: " + recipe.cost, detailWidth));
            card.add(createCraftDetailLabel("ENERGIA: "
                    + (recipe.energyCost == 0 ? "Sem custo" : recipe.energyCost), detailWidth));
            card.add(Box.createVerticalStrut(4));
            card.add(createCraftDetailLabel("UTILIDADE: " + recipe.utility, detailWidth));
            card.add(Box.createVerticalStrut(3));
            card.add(createCraftDetailLabel("DESCRIÇÃO: " + recipe.description, detailWidth));
            card.add(Box.createVerticalStrut(7));
            boolean craftAvailable = canCraft(recipe);
            JButton craft = createButton("> CRAFTAR", 11);
            craft.setAlignmentX(Component.LEFT_ALIGNMENT);
            craft.setFont(rpgFont(11, craftAvailable ? Font.BOLD : Font.PLAIN));
            craft.setEnabled(craftAvailable);
            craft.setToolTipText(craft.isEnabled() ? "Criar este item."
                    : "Energia ou materiais insuficientes, ou o equipamento já foi criado.");
            craft.addActionListener(event -> craftRecipe(recipe, dialog));
            card.add(craft);
            card.setAlignmentX(Component.LEFT_ALIGNMENT);
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
            list.add(card);
            list.add(Box.createVerticalStrut(9));
        }
        JScrollPane scroll = new JScrollPane(list,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createLineBorder(DIM_GREEN, 1));
        scroll.getViewport().setBackground(TERMINAL_BLACK);
        styleTerminalScrollBar(scroll);
        root.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        JLabel status = new JLabel("Energia atual: " + currentEnergy + " | Dia " + currentDay);
        status.setFont(rpgFont(10, Font.PLAIN));
        status.setForeground(DIM_GREEN);
        footer.add(status, BorderLayout.CENTER);
        JButton back = createButton("> VOLTAR", 11);
        back.addActionListener(event -> dialog.dispose());
        footer.add(back, BorderLayout.EAST);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setSize(dialogWidth, dialogHeight);
        dialog.setLocationRelativeTo(owner == null ? this : owner);
        dialog.setVisible(true);
    }

    private JLabel createCraftDetailLabel(String text, int width) {
        JLabel label = new JLabel("<html><div style='width:" + width + "px; white-space:normal;'>"
                + escapeHtml(text) + "</div></html>");
        label.setFont(rpgFont(10, Font.PLAIN));
        label.setForeground(DIM_GREEN);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private String escapeHtml(String text) {
        return text == null ? ""
                : text.replace("&", "&amp;").replace("<", "&lt;")
                        .replace(">", "&gt;").replace("\"", "&quot;");
    }

    private void craftRecipe(CraftRecipe recipe, JDialog dialog) {
        if (!canCraft(recipe))
            return;
        if (recipe.energyCost > 0 && !spendEnergy(recipe.energyCost, "craftar " + recipe.name))
            return;
        CraftSavings savings = rollGambiarraSavings(recipe.name, getCraftMaterialCosts(recipe));
        String customStoryTitle = null;
        String customStoryBody = null;
        switch (recipe.id) {
            case "lockpick":
                if (inventory.getOrDefault("Cacos de plástico", 0) >= 2) {
                    consumeCraftMaterial("Cacos de plástico", 2, savings);
                } else {
                    consumeCraftMaterial("Grampos de metal", 1, savings);
                }
                addItem("Lockpick improvisado", 1);
                break;
            case "disinfectant":
                if (hasItem("Pano limpo"))
                    consumeCraftMaterial("Pano limpo", 1, savings);
                else
                    consumeCraftMaterial("Pedaços de tecido", 2, savings);
                consumeCraftMaterial("Garrafa de álcool 200g", 50, savings);
                addItem("Desinfetante", 1);
                break;
            case "armor":
                consumeCraftCardboard(5, savings);
                improvisedArmorActive = true;
                armorPhysicalDamageTaken = 0;
                armorInfectionAbsorbed = 0;
                currentHp = Math.min(getMaxHp(), currentHp + 2);
                addItem("Armadura improvisada", 1);
                equippedArmor = "Armadura improvisada";
                updateStatusDisplay();
                break;
            case "cardboard_chestplate":
                consumeCraftCardboard(8, savings);
                improvisedArmorActive = true;
                armorPhysicalDamageTaken = 0;
                armorInfectionAbsorbed = 0;
                currentHp = Math.min(getMaxHp(), currentHp + 2);
                addItem("Peitoral de papelão", 1);
                equippedArmor = "Peitoral de papelão";
                updateStatusDisplay();
                break;
            case "orange_juice": {
                consumeCraftMaterial("Laranjas", 3, savings);
                consumeCraftMaterial("Recipiente", 1, savings);
                int die = rollDie(20);
                int dexterity = getStatModifier("Destreza");
                int total = die + dexterity;
                int recovery = clamp(total, 14, 20);
                String juiceType = orangeJuiceTypeForRecovery(recovery);
                addPreparedOrangeJuice(recovery);
                customStoryTitle = "CRAFT // SUCO DE LARANJA";
                customStoryBody = "Você espreme as laranjas e guarda a mistura no recipiente. "
                        + "O preparo resulta em **" + juiceType + "**, que recuperará **" + recovery
                        + " de energia** quando for consumido.\n\nTeste: **1d20 (" + die
                        + ") + Destreza (" + formatSigned(dexterity) + ") = " + total
                        + "**; resultado limitado ao intervalo 14–20."
                        + getCraftSavingsNarrative(savings);
                addEvent("CRAFT // " + juiceType + " preparado. 1d20 (" + die + ") + Destreza ("
                        + formatSigned(dexterity) + ") = " + total + ". Recuperação armazenada no frasco: **"
                        + recovery + " de energia**.");
                break;
            }
            case "shield":
                consumeCraftCardboard(4, savings);
                cardboardShieldActive = true;
                shieldPhysicalDamageAbsorbed = 0;
                shieldInfectionAbsorbed = 0;
                addItem("Escudo de papelão", 1);
                equippedShield = "Escudo de papelão";
                break;
            case "improved_shield":
                consumeCraftMaterial("Placa de ferro", 2, savings);
                consumeCraftMaterial("Escudo de papelão", 1, savings);
                cardboardShieldActive = false;
                shieldPhysicalDamageAbsorbed = 0;
                shieldInfectionAbsorbed = 0;
                improvedShieldPhysicalDamageTaken = 0;
                improvedShieldInfectionAbsorbed = 0;
                addItem("Escudo aprimorado", 1);
                equippedShield = "Escudo aprimorado";
                refreshEquipmentPanel();
                break;
            case "cotton_bed":
                consumeCraftMaterial("Saco de algodão 500g", 1, savings);
                consumeCraftCardboard(10, savings);
                addItem("Cama de algodão", 1);
                break;
            case "paper_airplane":
                consumeCraftMaterial(hasItem("Papéis") ? "Papéis" : "Papel", 1, savings);
                addItem("Avião de papel", 1);
                break;
            default:
                return;
        }
        if (dialog != null)
            dialog.dispose();
        String result = "Você termina de montar **" + recipe.name + "**. " + recipe.description;
        result += getCraftSavingsNarrative(savings);
        if (customStoryBody != null)
            setStory(customStoryTitle, customStoryBody);
        else
            setStory("CRAFT // " + recipe.name.toUpperCase(), result);
        addEvent("CRAFT // Item criado: **" + recipe.name + "**. Energia gasta: **" + recipe.energyCost + "**. Custo: "
                + recipe.cost + ".");
        rebuildRoomOptions();
    }

    private void sleepAtBase() {
        if (gameOver || inCombat || currentRoom != 1 || !baseUnlocked || sleepTransitionActive)
            return;

        // Confirmação obrigatória quando ainda há bastante energia disponível:
        // acima de 50% do máximo E acima de 15 pontos absolutos.
        boolean energyAboveHalf = currentEnergy * 2L > getMaxEnergy();
        if (currentEnergy > 15 && energyAboveHalf) {
            showSleepConfirmation();
            return;
        }
        beginSleepAtBase();
    }

    /** Janela de confirmação no visual verde/escuro do terminal do RPG. */
    private void showSleepConfirmation() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner);
        dialog.setUndecorated(true);
        dialog.setModalityType(Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(12, 14));
        root.setBackground(TERMINAL_BLACK);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(TERMINAL_GREEN, 2),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)));

        JLabel title = sectionHeading("> AVISO // DESCANSO ANTECIPADO");
        title.setFont(rpgFont(17, Font.BOLD));
        root.add(title, BorderLayout.NORTH);

        JTextArea message = new JTextArea(
                "Você tem certeza que quer dormir agora? Ao passar dos dias as coisas em sua volta ficam mais difíceis, então tente aproveitar cada dia ao seu máximo");
        message.setEditable(false);
        message.setFocusable(false);
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        message.setOpaque(false);
        message.setForeground(TERMINAL_GREEN);
        message.setFont(rpgFont(14, Font.PLAIN));
        message.setBorder(BorderFactory.createEmptyBorder(8, 2, 8, 2));
        root.add(message, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        JButton later = createButton("> DEIXAR PARA DEPOIS", 12);
        later.addActionListener(event -> dialog.dispose());
        JButton sleep = createButton("> DORMIR", 12);
        sleep.addActionListener(event -> {
            dialog.dispose();
            beginSleepAtBase();
        });
        buttons.add(later);
        buttons.add(sleep);
        root.add(buttons, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setSize(590, 245);
        dialog.setLocationRelativeTo(owner == null ? this : owner);
        dialog.setVisible(true);
    }

    /** Inicia a transição somente depois de o jogador confirmar o descanso. */
    private void beginSleepAtBase() {
        if (gameOver || inCombat || currentRoom != 1 || !baseUnlocked || sleepTransitionActive)
            return;
        sleepTransitionActive = true;
        runSleepScreenTransition(() -> {
            sleepTransitionActive = false;
            resolveSleepAtBase();
        });
    }

    private String applyNightlyInfectionProgression() {
        if (currentInfection <= 0 || getMaxInfection() <= 0)
            return "";
        double infectionPercent = currentInfection * 100.0 / getMaxInfection();
        if (infectionPercent < 30.0) {
            int reduction = Math.min(5, currentInfection);
            currentInfection -= reduction;
            updateStatusDisplay();
            addEvent(
                    "INFECÇÃO // Durante a noite, a infecção diminuiu **" + reduction + "%** por estar abaixo de 30%.");
            return "Sua infecção parece ter recuado um pouco durante a noite (-" + reduction + "%).";
        }
        if (infectionPercent > 61.0) {
            int increase = Math.min(5, getMaxInfection() - currentInfection);
            currentInfection += increase;
            updateStatusDisplay();
            addEvent("INFECÇÃO // Durante a noite, a infecção avançou **" + increase + "%** por estar acima de 61%.");
            return "Você sente que a infecção está se espalhando no seu corpo... melhor ir atrás de a retirar o mais rápido possivel";
        }
        addEvent("INFECÇÃO // A infecção permaneceu estável durante a noite (faixa estável de 30% a 61%).");
        return "";
    }

    private void resolveSleepAtBase() {
        if (gameOver || inCombat || currentRoom != 1 || !baseUnlocked)
            return;

        boolean wokeTired = currentEnergy * 100L > getMaxEnergy() * 80L;
        int energyLostToFatigue = 0;
        if (wokeTired) {
            int beforeFatigue = currentEnergy;
            currentEnergy /= 2;
            energyLostToFatigue = beforeFatigue - currentEnergy;
            updateStatusDisplay();
            addEvent("DESCANSO // Você foi dormir com mais de 80% de energia e perdeu metade da energia não gasta: **-"
                    + energyLostToFatigue + "**.");
        }

        advanceDay();
        String firstWeekMessage = "";
        String firstMonthMessage = "";
        int progressionDay = getProgressionDay();
        boolean firstWeekWake = !firstWeekWakeMessageShown && progressionDay >= 8;
        boolean firstMonthWake = !firstMonthWakeMessageShown && progressionDay >= 30;
        if (firstWeekWake) {
            firstWeekWakeMessageShown = true;
            firstWeekMessage = "Você se levanta, já se faz uma semana desde que você está nesse laboratório, suas esperanças começam a diminuir dia por dia, mas mesmo assim você quer acreditar que ainda exista humanos vivos... Junto você começou a perceber que algumas vezes, as salas que você visitou tiveram pequenas mudanças, como pedaços de latex novos, ou a mesa sendo movimentada, você acha que as criaturas já começaram a perceber que você está aqui...";
            addEvent(
                    "TEMPO // Uma semana se passou desde o início da campanha. As salas parecem estar mudando e as criaturas podem ter percebido sua presença.");
        }
        if (firstMonthWake) {
            firstMonthWakeMessageShown = true;
            firstMonthMessage = "Você se levanta, já faz um mês que você está aqui?... mas que merda, você sente como se cada dia sua vida estive-se em um perigo diferente, mas ao menos você está vivo, se isso realmente importa a esse nível do campeonato...";
            addEvent(
                    "TEMPO // Um mês se passou desde o início da campanha. Os encontros na sala circular podem se tornar mais perigosos.");
        }
        if (progressionDay >= 8) {
            boolean knightCanReappear = knightDefeated && progressionDay >= 21
                    && !knightEncounterStarted && !secondRoomRandomKnightPending
                    && currentDay - lastKnightRandomEncounterDay >= 3;
            boolean knightScheduled = false;
            if (knightCanReappear) {
                int knightChance = progressionDay > 28 ? 20 : 10;
                if (rollPercentage(knightChance,
                        "chance de reencontro com o Knight na sala 02 (dia de progressão " + progressionDay + ")")) {
                    secondRoomRandomKnightPending = true;
                    secondRoomRandomGooPending = false;
                    lastKnightRandomEncounterDay = currentDay;
                    knightScheduled = true;
                    addEvent("ENCONTRO // O Knight Latex voltou a investigar a sala circular. Chance: "
                            + knightChance + "%. Dia real: " + currentDay + "; dia de progressão: "
                            + progressionDay + ". Ele aguardará sua próxima entrada na sala 02.");
                }
            }

            // Antes de derrotar o Knight, este evento só pode gerar uma gosma.
            // Depois da vitória, a gosma continua podendo aparecer mesmo durante
            // o intervalo de 3 dias do Knight.
            if (!knightScheduled && !secondRoomRandomGooPending) {
                boolean weeklyProgressionMilestone = (progressionDay - 8) % 7 == 0;
                int gooChance = weeklyProgressionMilestone ? 100 : 10;
                if (rollPercentage(gooChance,
                        weeklyProgressionMilestone
                                ? "evento semanal garantido de progressão: gosma na sala 02"
                                : "chance de encontrar uma gosma na sala 02 ao acordar")) {
                    secondRoomRandomGooPending = true;
                    addEvent(
                            "ENCONTRO // Uma gosma começou a investigar a sala circular. Ela aguardará sua próxima entrada na sala 02."
                                    + (weeklyProgressionMilestone ? " Evento semanal de progressão: garantido." : ""));
                }
            }
        }
        int encounterChance = !gooWallRemoved ? 30 : (ventilationSealed ? 0 : 15);
        boolean awakened = encounterChance > 0 && rollPercentage(encounterChance, "encontro durante o sono");
        boolean usingBed = hasItem("Cama de algodão");
        boolean usingCottonPillow = hasItem("Saco de algodão 500g");
        String sleepEquipmentBonusMessage = buildSleepEquipmentBonusMessage(usingBed, usingCottonPillow);
        String tiredMessage = wokeTired
                ? "Você acorda cansado, a energia que você não gastou no seu dia anterior parece ter ido embora..."
                : "";

        if (awakened) {
            int die = rollDie(6);
            int recovery = die + 2;
            if (usingBed)
                recovery = (int) Math.round(recovery * 1.2) + 2;
            if (hasCharacteristic("Sono profundo"))
                recovery = (int) Math.round(recovery * 1.5);
            if (hasTrauma("Sono leve"))
                recovery = Math.max(0, recovery - 3);
            if (usingCottonPillow)
                recovery += 3;
            int before = currentEnergy;
            currentEnergy = clamp(currentEnergy + recovery, 0, getMaxEnergy());
            int actual = currentEnergy - before;
            updateStatusDisplay();
            String infectionMessage = applyNightlyInfectionProgression();
            refreshPersistentReroll();
            if (currentInfection >= getMaxInfection()) {
                triggerInfectionGameOver();
                saveSessionAfterSleep();
                return;
            }
            addEvent("DESCANSO // Você foi acordado por uma criatura. Energia: 1d6 (" + die
                    + ") + 2" + (usingBed ? ", bônus da cama" : "")
                    + (usingCottonPillow ? " + 3 do travesseiro de algodão" : "")
                    + " = **" + actual + "** recuperada. Nenhum HP recuperado.");
            startCombat(CombatOrigin.SLEEP);
            String wakeNarrative = "Você sente algo rastejando em suas pernas e logo dá um pulo do chão. "
                    + "Ao olhar ao redor, percebe que a ventilação está aberta e uma nova gosma está à sua frente, prestes a pular em você.";
            if (!firstWeekMessage.isEmpty())
                wakeNarrative += "\n\n" + firstWeekMessage;
            if (!firstMonthMessage.isEmpty())
                wakeNarrative += "\n\n" + firstMonthMessage;
            if (!sleepEquipmentBonusMessage.isEmpty())
                wakeNarrative += "\n\n" + sleepEquipmentBonusMessage;
            if (!tiredMessage.isEmpty())
                wakeNarrative += "\n\n" + tiredMessage;
            if (!infectionMessage.isEmpty())
                wakeNarrative += "\n\n" + infectionMessage;
            setStory("DESCANSO // ATAQUE NOTURNO", wakeNarrative);
            saveSessionAfterSleep();
            return;
        }

        int energyDie = rollDie(12);
        int hpDie = rollDie(4);
        int medicine = getSkillValue("Medicina");
        int energyRecovery = energyDie + 4;
        int hpRecovery = hpDie + medicine;
        if (usingBed) {
            energyRecovery = (int) Math.round(energyRecovery * 1.2) + 2;
            hpRecovery += 2;
        }
        String bonus = sleepEquipmentBonusMessage.isEmpty() ? "" : "\n\n" + sleepEquipmentBonusMessage;
        applySleepRecovery(hpRecovery, energyRecovery);
        String infectionMessage = applyNightlyInfectionProgression();
        if (currentInfection >= getMaxInfection()) {
            triggerInfectionGameOver();
            saveSessionAfterSleep();
            return;
        }
        String wakeMessage = !firstMonthMessage.isEmpty() ? firstMonthMessage
                : (!firstWeekMessage.isEmpty() ? firstWeekMessage
                        : (tiredMessage.isEmpty()
                                ? "Você se acomoda na base improvisada e consegue dormir por algumas horas. Ao acordar, sente-se um pouco melhor."
                                : tiredMessage));
        if ((!firstWeekMessage.isEmpty() || !firstMonthMessage.isEmpty()) && !tiredMessage.isEmpty()) {
            wakeMessage += "\n\n" + tiredMessage;
        }
        if (!infectionMessage.isEmpty())
            wakeMessage += "\n\n" + infectionMessage;
        setStory("DESCANSO // BASE SEGURA", wakeMessage + bonus);
        addEvent("DESCANSO // Valores-base após modificadores da cama: energia 1d12 (" + energyDie + ") + 4"
                + (usingBed ? ", ×1,2 + 2" : "") + " = **" + energyRecovery
                + "**; HP 1d4 (" + hpDie + ") + Medicina (" + medicine + ")"
                + (usingBed ? " + 2 da cama" : "") + " = **" + hpRecovery
                + "**. Sono profundo/Sono leve e o saco de algodão são aplicados separadamente. Dia atual: "
                + currentDay + ".");
        rebuildRoomOptions();
        saveSessionAfterSleep();
    }

    /**
     * Simula a tela desligando, permanecendo preta por 3 segundos e ligando
     * novamente. A transição usa uma janela sobreposta e timers Swing, sem
     * bloquear a thread gráfica.
     */
    private void runSleepScreenTransition(Runnable onComplete) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JWindow curtain = owner == null ? new JWindow() : new JWindow(owner);
        Rectangle bounds = owner != null ? owner.getBounds()
                : GraphicsEnvironment.getLocalGraphicsEnvironment()
                        .getDefaultScreenDevice().getDefaultConfiguration().getBounds();
        curtain.setBounds(bounds);
        curtain.setFocusableWindowState(false);
        curtain.setAlwaysOnTop(true);
        // A janela e o painel precisam ser transparentes para que a borda
        // preta cubra a tela progressivamente, em vez de ocultá-la de imediato.
        curtain.setBackground(new Color(0, 0, 0, 0));

        SleepCurtainPanel animation = new SleepCurtainPanel();
        curtain.setContentPane(animation);
        curtain.setVisible(true);
        animateSleepCurtain(curtain, animation, false, () -> {
            animation.setFullyBlack(true);
            Timer blackPause = new Timer(3000, event -> {
                ((Timer) event.getSource()).stop();
                animation.setFullyBlack(false);
                animateSleepCurtain(curtain, animation, true, () -> {
                    curtain.dispose();
                    if (onComplete != null) {
                        SwingUtilities.invokeLater(onComplete);
                    }
                });
            });
            blackPause.setRepeats(false);
            blackPause.start();
        });
    }

    private void animateSleepCurtain(JWindow curtain, SleepCurtainPanel panel,
            boolean opening, Runnable onComplete) {
        long started = System.nanoTime();
        final long duration = 450_000_000L;
        Timer timer = new Timer(16, event -> {
            double progress = Math.min(1.0, (System.nanoTime() - started) / (double) duration);
            panel.setTransitionProgress(progress, opening);
            if (progress >= 1.0) {
                ((Timer) event.getSource()).stop();
                if (onComplete != null)
                    onComplete.run();
            }
        });
        timer.start();
    }

    private static final class SleepCurtainPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private double progress;
        private boolean opening;
        private boolean fullyBlack;

        SleepCurtainPanel() {
            setOpaque(false);
            setBackground(new Color(0, 0, 0, 0));
        }

        void setTransitionProgress(double progress, boolean opening) {
            this.progress = Math.max(0.0, Math.min(1.0, progress));
            this.opening = opening;
            this.fullyBlack = false;
            repaint();
        }

        void setFullyBlack(boolean fullyBlack) {
            this.fullyBlack = fullyBlack;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);

            int width = getWidth();
            int height = getHeight();
            if (width <= 0 || height <= 0) {
                g.dispose();
                return;
            }

            if (fullyBlack) {
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, width, height);
                g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 25));
                g.setColor(Color.WHITE);
                String message = "Dormindo . . .";
                java.awt.FontMetrics metrics = g.getFontMetrics();
                int x = (width - metrics.stringWidth(message)) / 2;
                int y = (height - metrics.getHeight()) / 2 + metrics.getAscent();
                g.drawString(message, x, y);
                g.dispose();
                return;
            }

            // Durante o fechamento, a cobertura preta cresce a partir das
            // quatro bordas. Na abertura, o mesmo movimento acontece ao contrário.
            double coverage = opening ? 1.0 - progress : progress;
            double eased = coverage * coverage * (3.0 - 2.0 * coverage);
            double visibleFraction = 1.0 - eased;
            int visibleWidth = Math.max(0,
                    (int) Math.round(width * visibleFraction));
            int visibleHeight = Math.max(0,
                    (int) Math.round(height * visibleFraction));

            g.setColor(Color.BLACK);
            if (visibleWidth <= 0 || visibleHeight <= 0) {
                g.fillRect(0, 0, width, height);
            } else if (visibleWidth < width || visibleHeight < height) {
                int left = (width - visibleWidth) / 2;
                int top = (height - visibleHeight) / 2;
                int right = left + visibleWidth;
                int bottom = top + visibleHeight;

                // Faixas superior e inferior.
                if (top > 0) {
                    g.fillRect(0, 0, width, top);
                }
                if (bottom < height) {
                    g.fillRect(0, bottom, width, height - bottom);
                }
                // Faixas laterais, limitadas ao retângulo central restante.
                if (left > 0) {
                    g.fillRect(0, top, left, visibleHeight);
                }
                if (right < width) {
                    g.fillRect(right, top, width - right, visibleHeight);
                }
            }
            g.dispose();
        }
    }

    private void checkDucts() {
        ductsChecked = true;
        addEvent("AÇÃO // Verificar os dutos.");
        String result = "Você se aproxima do duto e tenta ouvir o que há do outro lado. "
                + "Você ouve algo se rastejando por lá. Por segurança, prefere se afastar.";
        setStory("DUTO DE VENTILAÇÃO", result);
        addEvent(result);
        maybeShowDuctPrompt();
        rebuildRoomOptions();
    }

    private void checkDocuments() {
        documentsChecked = true;
        addEvent("AÇÃO // Verificar os documentos.");
        String result = "Você lê algumas coisas sobre látex, criaturas gosmentas e um "
                + "vírus mundial. Tudo isso é muito confuso, já que muitas páginas estão "
                + "rasgadas ou danificadas. Mas uma coisa escrita com caneta vermelha chama "
                + "sua atenção: **\"NÃO TOQUE NA GOSMA OU NELES DE JEITO NENHUM\"**.\n\n"
                + "Você acha aquilo meio assustador.";
        setStory("DOCUMENTOS E PESQUISAS", result);
        addEvent(result);
        maybeShowDuctPrompt();
        rebuildRoomOptions();
    }

    private void checkCapsule() {
        capsuleChecked = true;
        addEvent("AÇÃO // Verificar a cápsula.");
        int luck = getStatValue("Sorte");
        String result;
        if (luck <= 1) {
            result = "Por sorte, seu corpo não tem nenhum arranhão. A cápsula parecia ter "
                    + "uma parte de vidro, mas, após verificar melhor, você percebe que é "
                    + "algo semelhante a plástico.";
        } else {
            int shards = 2 + getStatModifier("Sorte");
            shards = Math.max(1, shards);
            addItem("Cacos de plástico", shards);
            String shardLabel = shards == 1 ? "caco de plástico" : "cacos de plástico";
            result = "Por sorte, seu corpo não tem nenhum arranhão. A cápsula parecia ter "
                    + "uma parte de vidro, mas, após verificar melhor, você percebe que é "
                    + "algo semelhante a plástico. Talvez isso possa te ajudar.\n\n"
                    + "Você recolhe **" + shards + " " + shardLabel + "** e guarda no inventário.";
            addEvent("INVENTÁRIO // " + shards + " caco(s) de plástico obtidos.");
        }
        setStory("CÁPSULA DE CONTENÇÃO", result);
        addEvent(result);
        maybeShowDuctPrompt();
        rebuildRoomOptions();
    }

    private void checkCamera() {
        cameraChecked = true;
        addEvent("AÇÃO // Verificar a máquina de fotos.");
        String result = "Você começa a mexer nela e, do completo nada, a máquina dispara "
                + "um flash na sua cara. Você se sente meio desconfortável com isso. "
                + "Talvez tenha alguém te assistindo?...";
        setStory("MÁQUINA DE FOTOS", result);
        addEvent(result);
        maybeShowDuctPrompt();
        rebuildRoomOptions();
    }

    private void maybeShowDuctPrompt() {
        if (!allInitialInspectionsDone() || secondDuctChecked || ductPromptShown
                || ductPromptPending || inCombat || gameOver
                || gooStage == GooStage.OFFER || gooStage == GooStage.WARNING
                || gooStage == GooStage.ATTACHED_FIRST || gooStage == GooStage.RETRY) {
            return;
        }
        // Não substitui a descrição da última ação. O jogador avança explicitamente.
        ductPromptPending = true;
    }

    private void showDuctPrompt() {
        if (!ductPromptPending || gameOver) {
            return;
        }
        ductPromptPending = false;
        ductPromptShown = true;
        String prompt = "Você ouve algo se movendo dentro da ventilação, tem um som gosmento...";
        if (touchedGoo) {
            prompt += "\n\nIsso não te dá uma sensação boa.";
        }
        setStory("MOVIMENTO NA VENTILAÇÃO", prompt);
        addEvent(prompt);
        rebuildRoomOptions();
    }

    private void checkDuctsAgain() {
        if (secondDuctChecked || !allInitialInspectionsDone()) {
            return;
        }
        secondDuctChecked = true;
        String result = "Você começa a observar e percebe uma gosma maior, totalmente branca, "
                + "indo em sua direção. Você dá um salto para trás e a gosma segue entrando na sala.";
        setStory("ALGO SAIU DO DUTO", result);
        addEvent("AÇÃO // Verificar os dutos novamente.");
        addEvent(result);
        rebuildRoomOptions();
    }

    private void inspectGoo() {
        gooStage = GooStage.OFFER;
        addEvent("AÇÃO // Verificar a gosma.");
        String result;
        if ("Cientista".equalsIgnoreCase(character.className)) {
            result = "Você se lembra de que a gosma é algo perigoso. Ela começa a se "
                    + "mexer, quase como se estivesse convidando você a tocar nela...";
        } else {
            result = "Você se aproxima da gosma. Ela começa a se mexer?...";
        }
        setStory("MATERIAL GELATINOSO", result);
        addEvent(result);
        rebuildRoomOptions();
    }

    private void touchGoo() {
        if (getSkillValue("Intuição") >= 1) {
            gooStage = GooStage.WARNING;
            String warning = "Você tem um belo de um mau pressentimento ao aproximar "
                    + "sua mão dela. Tem certeza de que quer continuar?...";
            setStory("PRESSENTIMENTO", warning);
            addEvent(warning);
            rebuildRoomOptions();
        } else {
            startGooContact();
        }
    }

    private void confirmGooTouch() {
        startGooContact();
    }

    private void leaveGoo() {
        gooStage = GooStage.RESOLVED;
        String result = "Você decide deixar a gosma em paz e se afasta dela. "
                + "A sala volta a ficar como estava.";
        setStory("AFASTAR-SE DA GOSMA", result);
        addEvent("AÇÃO // Você decidiu não tocar na gosma.");
        addEvent(result);
        maybeShowDuctPrompt();
        rebuildRoomOptions();
    }

    private void startGooContact() {
        touchedGoo = true;
        // Ao tocar, a pequena porção da parede se desprende e passa a estar no jogador.
        gooWallPresent = false;
        gooWallRemoved = true;
        gooStage = GooStage.ATTACHED_FIRST;
        gooAttempt = 1;
        String result = "Ao tocar na gosma, ela gruda em sua mão e começa a se espalhar "
                + "rapidamente pelo seu corpo!";
        setStory("CONTATO COM O LÁTEX", result);
        addEvent("AÇÃO // Você tocou na gosma.");
        addEvent(result);
        rebuildRoomOptions();
    }

    private void resistGooFirstAttempt() {
        performGooResistance(3, 14, false);
    }

    private void resistGooSecondAttempt() {
        performGooResistance(5, 16, true);
    }

    private void performGooResistance(int energyCost, int difficulty, boolean secondAttempt) {
        if (!spendEnergy(energyCost, "resistir à gosma")) {
            return;
        }
        int die = rollDie(20);
        int strength = getStatModifier("Força");
        int total = die + strength;
        if (total < difficulty) {
            total = maybeUsePersistentReroll(20, strength, difficulty, total, "resistir à gosma");
            die = total - strength;
        }
        addEvent("ROLAGEM // 1d20 (" + die + ") + modificador de Força (" + formatSigned(strength) + ") = **"
                + total + "**. Dificuldade: **" + difficulty + "**.");

        if (total >= difficulty) {
            if (secondAttempt) {
                finishGooEncounter(10,
                        "Após uma luta intensa contra aquela geleca, ela finalmente se "
                                + "solta do seu braço e corre para dentro do duto. Ainda há grandes "
                                + "rastros dela no seu braço, fazendo sua infecção aumentar em 10%.",
                        "SUCESSO // SEGUNDA TENTATIVA");
            } else {
                finishGooEncounter(5,
                        "Você começa a balançar a mão e a gosma cai. Você a chuta para longe, "
                                + "ficando meio assustado com a situação. Seu braço ainda tem pequenas "
                                + "partes de gosma, e sua infecção aumenta em 5%.",
                        "SUCESSO // RESISTÊNCIA");
            }
        } else if (secondAttempt) {
            finishGooEncounter(30,
                    "Você tenta de todas as formas possíveis tirar a gosma do seu braço, "
                            + "mas ela não sai de modo nenhum. Em pânico, você coloca o braço no duto "
                            + "de ventilação e o fecha com tudo, puxando com força. Por muita sorte, "
                            + "a gosma acaba saindo parcialmente. Seu braço ainda está coberto com "
                            + "um líquido gelatinoso estranho, mas ao menos ele não está mais se "
                            + "espalhando. Sua infecção aumenta em 30%.",
                    "FALHA // SEGUNDA TENTATIVA");
        } else {
            applyInfectionGain(20, "A falha na resistência fez a infecção aumentar em 20%.");
            if (gameOver) {
                return;
            }
            gooStage = GooStage.RETRY;
            String failure = "Você tenta com todo o esforço retirar a gosma de sua mão, "
                    + "mas ela se espalha mais e mais, aumentando sua infecção em 20%.";
            setStory("FALHA // PRIMEIRA TENTATIVA", failure);
            addEvent("INFECÇÃO // +20.");
            addEvent(failure);
            rebuildRoomOptions();
        }
    }

    private void finishGooEncounter(int infectionGain, String result, String title) {
        gooStage = GooStage.RESOLVED;
        if ("SUCESSO // RESISTÊNCIA".equals(title)) {
            floorGooPresent = true;
        } else {
            // Nos demais desfechos, a gosma escapa ou é empurrada para a ventilação.
            floorGooPresent = false;
        }
        setStory(title, result);
        addEvent("INFECÇÃO // +" + infectionGain + ".");
        addEvent(result);
        applyInfectionGain(infectionGain, null);
        if (gameOver) {
            return;
        }
        maybeShowDuctPrompt();
        rebuildRoomOptions();
    }

    private void checkDuctsThirdTime() {
        if (!gooEnemyDefeated || thirdDuctChecked) {
            return;
        }
        thirdDuctChecked = true;
        String result;
        if (doorUnlocked) {
            result = "Você olha pela tubulação e encontra um botão. Você o aperta e... "
                    + "nada acontece. A porta já estava destrancada.";
        } else {
            result = "Após essa luta, você verifica o duto pela terceira vez e, dessa vez, "
                    + "acaba observando um botão. Após esticar seu braço com medo até ele, "
                    + "você o aperta e ouve um click na sala em que está.";
            doorUnlocked = true;
        }
        setStory("BOTÃO OCULTO", result);
        addEvent("AÇÃO // Verificar o duto pela terceira vez.");
        addEvent(result);
        rebuildRoomOptions();
    }

    private void startCombat() {
        startCombat(CombatOrigin.INITIAL_DUCT);
    }

    private void startCombat(CombatOrigin origin) {
        startCombat(origin, false);
    }

    /**
     * Permite que encontros futuros informem se o alvo é humano para a habilidade
     * Conversar.
     */
    private void startCombat(CombatOrigin origin, boolean targetIsHuman) {
        inCombat = true;
        resetCombatAttackCostEscalation();
        combatTargetIsHuman = targetIsHuman;
        combatOrigin = origin == null ? CombatOrigin.INITIAL_DUCT : origin;
        enemyTurnPending = false;
        robotTurnPending = false;
        robotTurnCount = 0;
        exhaustionCheckPending = false;
        exhaustionDifficulty = 6;
        combatInputLocked = false;
        combatMenu = CombatMenu.MAIN;
        gooEnemyHp = getCombatEnemyMaxHp();
        gooConfusedTurns = 0;
        enemyDistractedTurns = 0;
        breathsUsed = 0;
        efficientStrikeCounter = 0;
        gooAttached = false;
        gooAttachedToFoot = false;
        gooAttachedThisTurn = false;
        gooBonusNextGrab = false;
        defendingThisTurn = false;
        if (isSnowFight()) {
            SnowFightAudio.play("snow_fight.wav");
        } else {
            AudioManager.playBattleMusic(isKnightCombat());
        }
        String enemyName = targetIsHuman ? "oponente humano" : currentEnemyName();
        setStory("COMBATE // " + enemyName.toUpperCase(), "A criatura está diante de você. Ela se move de "
                + "forma irregular, como se estivesse se preparando para atacar.");
        addEvent("COMBATE // " + (targetIsHuman ? "Oponente humano" : enemyName)
                + " encontrado. HP: " + gooEnemyHp + ".");
        lockCombatForOneSecond();
    }

    private void combatBasicAttack() {
        boolean efficient = hasCharacteristic("Eficiente");
        boolean freeStrike = efficient && efficientStrikeCounter >= 2;
        if (freeStrike) {
            efficientStrikeCounter = 0;
            addEvent("CARACTERÍSTICA // Eficiente: este golpe não consome energia.");
        } else {
            int energyCost = getWeaponAttackEnergyCost();
            if (!spendEnergy(energyCost, "atacar com " + equippedWeapon)) {
                return;
            }
        }
        registerCombatAttackAction("BATER");

        boolean knightHoldingPlayer = isKnightCombat() && knightGrabbed;
        int aimRoll = knightHoldingPlayer ? 0 : rollDie(20);
        int aimSkill = getSkillValue("Pontaria");
        int precisionPenalty = isKnightCombat() && knightPrecisionAgilityPenalty ? 1 : 0;
        int aim = aimRoll + aimSkill - precisionPenalty;
        int minimumAim = isKnightCombat() ? 7 : 5;

        if (!knightHoldingPlayer && aim < minimumAim) {
            addEvent("TESTE DE ACERTO // 1d20 (" + aimRoll + ") + Pontaria ("
                    + aimSkill + ")" + (precisionPenalty > 0 ? " - penalidade do látex (1)" : "")
                    + " = **" + aim + "**. Mínimo: **" + minimumAim + "**. Resultado: **ERROU**.");
            lastDamageSummary = "Nenhum dano causado; o ataque errou.";
            String miss = combatOrigin == CombatOrigin.CUSTOM_PROFILE
                    ? "Você acaba errando " + currentEnemyName() + "..."
                    : isKnightCombat()
                            ? "Você tenta acertar a criatura, mas ela esquiva de você"
                            : "Você acaba errando a gosma...";
            setStory("ATAQUE // ERROU", miss);
            addEvent(miss);
            finishPlayerTurn();
            return;
        }
        if (knightHoldingPlayer) {
            addEvent("TESTE DE ACERTO // Acerto automático: o Knight está agarrando você e não consegue esquivar.");
        } else {
            addEvent("TESTE DE ACERTO // 1d20 (" + aimRoll + ") + Pontaria ("
                    + aimSkill + ")" + (precisionPenalty > 0 ? " - penalidade do látex (1)" : "")
                    + " = **" + aim + "**. Mínimo: **" + minimumAim + "**. Resultado: **ACERTOU**.");
        }
        if (efficient) {
            efficientStrikeCounter = freeStrike ? 0 : efficientStrikeCounter + 1;
        }

        int dieSides = getEquippedWeaponDamageDie();
        int damageRoll = rollDie(dieSides);
        int strengthValue = getStatValue("Força");
        int strengthBonus = getStrengthDamageBonus();
        int weaponFlatBonus = 0;
        int damageBeforeWeakness = Math.max(0, damageRoll + strengthBonus + weaponFlatBonus);
        int damageAfterWeakness = applyWeaknessDamagePenalty(damageBeforeWeakness);
        int damage = damageAfterWeakness;
        if (knightHoldingPlayer) {
            damage = Math.max(1, (int) Math.floor(damageAfterWeakness * 0.80));
            addEvent("KNIGHT LATEX // Enquanto mantém você agarrado, a criatura recebe 20% menos dano: "
                    + damageAfterWeakness + " → **" + damage + "**.");
        }
        addDamageCalculationEvent(dieSides, damageRoll, strengthValue, strengthBonus,
                damageBeforeWeakness, damageAfterWeakness, weaponFlatBonus,
                weaponFlatBonus == 0 ? "" : "bônus da chave de fenda");
        gooEnemyHp = Math.max(0, gooEnemyHp - damage);
        String customGrabEscapeNotice = registerCustomEnemyGrabDamage(damage);
        if (gooAttached) {
            gooDamageSinceAttachment += damage;
        }
        if (isKnightCombat() && knightGrabbed) {
            knightGrabDamage += damage;
        }
        String dialogue;
        if (combatOrigin == CombatOrigin.CUSTOM_PROFILE) {
            String enemy = currentEnemyName();
            if ("Guarda".equalsIgnoreCase(character.className)) {
                dialogue = "Você golpeia " + enemy + " com o bastão de choque.";
            } else if ("Chave de fenda".equals(equippedWeapon)) {
                dialogue = "Você usa a chave de fenda para golpear " + enemy + ".";
            } else if ("Faca".equals(equippedWeapon)) {
                dialogue = "Você usa a faca para golpear " + enemy + ".";
            } else if ("Soco".equals(equippedWeapon)) {
                dialogue = "Você soca " + enemy + ".";
            } else {
                dialogue = "Você acerta " + enemy + " com seu canivete.";
            }
        } else if (isKnightCombat()) {
            dialogue = "Você acerta o Knight Latex, fazendo a criatura recuar com o impacto.";
        } else if ("Guarda".equalsIgnoreCase(character.className)) {
            dialogue = "Você bate seu bastão com tudo contra a gosma, e por sorte ele parece "
                    + "ser bem efetivo contra ela.";
        } else if ("Chave de fenda".equals(equippedWeapon)) {
            dialogue = "Você usa a chave de fenda para golpear a gosma, acertando uma parte mais firme do corpo viscoso.";
        } else if ("Faca".equals(equippedWeapon)) {
            dialogue = "Você usa a faca para golpear a gosma. A lâmina atravessa parte do "
                    + "corpo viscoso, mas parece ter tido algum efeito nela mesmo assim.";
        } else if ("Soco".equals(equippedWeapon)) {
            dialogue = "Você soca a gosma, mesmo sabendo que essa é a pior opção possível. "
                    + "Por sorte, ela não gruda em você e se afasta com o golpe.";
        } else {
            dialogue = "Você acerta a gosma com seu canivete, e ele só passa direto por ela, "
                    + "mas parece ter tido algum tipo de efeito nela mesmo assim.";
        }
        setStory("ATAQUE // ACERTOU", dialogue + "\n\nDano causado: **" + damage
                + "**. HP de " + currentEnemyName() + ": **"
                + gooEnemyHp + "/" + getCombatEnemyMaxHp() + "**." + customGrabEscapeNotice);
        addEvent(dialogue);
        lastDamageSummary = "Você causou " + damage + " de dano a " + currentEnemyName()
                + ".";
        addEvent("COMBATE // Dano causado: **" + damage + "**. "
                + currentEnemyName() + ": " + gooEnemyHp + "/" + getCombatEnemyMaxHp() + " HP.");
        if (isKnightCombat())
            checkKnightGrabRelease();
        else
            checkAttachedGooRelease();
        finishPlayerTurn();
    }

    private int getEquippedWeaponDamageDie() {
        return getWeaponDie(equippedWeapon);
    }

    private int getStrengthDamageBonus() {
        return getStatModifier("Força");
    }

    /**
     * Explica o dano em partes para deixar claro que o modificador de Força
     * não é uma segunda aplicação do trauma Condenado. rollDie já devolve
     * o resultado do dado depois da penalidade de Condenado.
     */
    private void addDamageCalculationEvent(int dieSides, int adjustedDieResult,
            int strengthValue, int strengthBonus, int beforeWeakness, int finalDamage) {
        addDamageCalculationEvent(dieSides, adjustedDieResult, strengthValue,
                strengthBonus, beforeWeakness, finalDamage, 0, "");
    }

    private void addDamageCalculationEvent(int dieSides, int adjustedDieResult,
            int strengthValue, int strengthBonus, int beforeWeakness, int finalDamage,
            int flatBonus) {
        addDamageCalculationEvent(dieSides, adjustedDieResult, strengthValue,
                strengthBonus, beforeWeakness, finalDamage, flatBonus,
                flatBonus == 0 ? "" : "bônus fixo");
    }

    private void addDamageCalculationEvent(int dieSides, int adjustedDieResult,
            int strengthValue, int strengthBonus, int beforeWeakness, int finalDamage,
            int flatBonus, String flatBonusLabel) {
        StringBuilder calculation = new StringBuilder();
        calculation.append("DANO // 1d").append(dieSides);
        if (hasTrauma("Condenado")) {
            calculation.append(" após penalidade de Condenado: ")
                    .append(adjustedDieResult);
        } else {
            calculation.append(" = ").append(adjustedDieResult);
        }
        calculation.append(" + Força (").append(strengthValue).append(" - 3 = ")
                .append(formatSigned(strengthBonus)).append(")");
        if (flatBonus != 0) {
            calculation.append(" + ").append(flatBonusLabel == null || flatBonusLabel.isBlank()
                    ? "bônus fixo"
                    : flatBonusLabel)
                    .append(" (").append(formatSigned(flatBonus)).append(")");
        }
        calculation.append(" = ").append(beforeWeakness);
        if (hasTrauma("Fraqueza")) {
            calculation.append("; Fraqueza reduz 1/3: ").append(finalDamage);
        }
        calculation.append(" de dano final.");
        addEvent(calculation.toString());
    }

    private String formatSigned(int value) {
        return value > 0 ? "+" + value : Integer.toString(value);
    }

    private int applyWeaknessDamagePenalty(int damage) {
        if (hasTrauma("Fraqueza")) {
            return Math.max(0, (int) Math.floor(damage * (2.0 / 3.0)));
        }
        return damage;
    }

    private void combatBreathe() {
        if (breathsUsed >= 3) {
            showCombatNotice("LIMITE ATINGIDO", "Você já usou Respirar três vezes nesta luta.");
            return;
        }
        if (currentHp * 2 < getMaxHp()) {
            showCombatNotice("HP INSUFICIENTE", "Você não consegue usar Respirar com menos de 50% de HP.");
            return;
        }
        // Respirar não é uma ação defensiva. Se algum estado de defesa antigo
        // tiver sobrevivido a uma transição interrompida, ele não pode bloquear
        // os debuffs do próximo ataque inimigo.
        defendingThisTurn = false;
        shieldDefendingThisTurn = false;
        breathsUsed++;
        int die = rollDie(4);
        int medicine = getSkillValue("Medicina");
        int recovery = Math.max(0, die + medicine);
        currentEnergy = clamp(currentEnergy + recovery, 0, getMaxEnergy());
        updateStatusDisplay();
        String result = "Você respira fundo e tenta recuperar o fôlego. Você regenera energia com **1d4 + Medicina**. Energia recuperada: **"
                + recovery + "** (1d4 + Medicina). Usos nesta luta: " + breathsUsed + "/3.";
        setStory("ESPECIAL // RESPIRAR", result);
        addEvent("COMBATE // Respirar: 1d4 (" + die + ") + Medicina (" + medicine
                + ") = " + recovery + " de energia.");
        finishPlayerTurn();
    }

    private void combatSuperKick() {
        if (knightGrabbed) {
            showCombatNotice("SUPER CHUTE INDISPONÍVEL",
                    "Você não consegue preparar um super chute enquanto o Knight Latex mantém você agarrado.");
            return;
        }
        int superKickCost = getSuperKickEnergyCost();
        if (!spendEnergy(superKickCost, "usar Super chute")) {
            return;
        }
        registerCombatAttackAction("SUPER CHUTE");
        if (gooAttached && !gooAttachedToFoot) {
            int selfDamageDie = rollDieWithoutCondenado(3, "dano físico recebido pelo próprio jogador");
            String selfDamageText = "Como a gosma está grudada na sua mão, você acaba acertando a si mesmo ao tentar executar o chute. Dano físico recebido: **"
                    + selfDamageDie + "**.";
            setStory("ESPECIAL // SUPER CHUTE // GOSMA NA MÃO", selfDamageText);
            addEvent("COMBATE // A gosma estava grudada na sua mão: você se acertou ao chutar. 1d3 = **" + selfDamageDie
                    + " de dano físico**.");
            receivePhysicalDamage(selfDamageDie);
            if (gameOver)
                return;
        }
        boolean knightHoldingPlayer = isKnightCombat() && knightGrabbed;
        int kickChance = isKnightCombat() && knightPrecisionAgilityPenalty ? 80 : 90;
        if (!knightHoldingPlayer && !rollPercentage(kickChance, "Super chute")) {
            boolean customEnemy = combatOrigin == CombatOrigin.CUSTOM_PROFILE;
            if (!isKnightCombat() && !customEnemy) {
                gooAttached = true;
                gooAttachedToFoot = true;
                gooAttachedThisTurn = false;
                gooDamageSinceAttachment = 0;
            }
            String result = customEnemy
                    ? "Você tenta acertar um super chute, mas " + currentEnemyName()
                            + " consegue se esquivar no último instante."
                    : isKnightCombat()
                            ? "Você tenta acertar um super chute, mas o Knight Latex se esquiva no último instante."
                            : "Você tenta acertar um super chute, mas calcula mal o movimento. A gosma se lança e gruda no seu pé!";
            setStory("ESPECIAL // FALHA CRÍTICA", result);
            addEvent(customEnemy
                    ? "COMBATE // Super chute falhou; " + currentEnemyName() + " se esquivou."
                    : isKnightCombat()
                            ? "COMBATE // Super chute falhou; o Knight Latex se esquivou."
                            : "COMBATE // Super chute falhou; a gosma grudou no pé do jogador.");
            finishPlayerTurn();
            return;
        }

        int die = rollDie(8);
        int strengthValue = getStatValue("Força");
        int bonus = getStrengthDamageBonus();
        int superKickBonus = 2;
        int damageBeforeWeakness = Math.max(0, die + bonus + superKickBonus);
        int damageAfterWeakness = applyWeaknessDamagePenalty(damageBeforeWeakness);
        int damage = damageAfterWeakness;
        if (knightHoldingPlayer) {
            damage = Math.max(1, (int) Math.floor(damageAfterWeakness * 0.80));
            addEvent("KNIGHT LATEX // Enquanto mantém você agarrado, a criatura recebe 20% menos dano: "
                    + damageAfterWeakness + " → **" + damage + "**.");
        }
        addDamageCalculationEvent(8, die, strengthValue, bonus,
                damageBeforeWeakness, damageAfterWeakness, superKickBonus, "bônus de Super Chute");
        gooEnemyHp = Math.max(0, gooEnemyHp - damage);
        String customGrabEscapeNotice = registerCustomEnemyGrabDamage(damage);
        if (gooAttached) {
            gooDamageSinceAttachment += damage;
        }
        if (isKnightCombat() && knightGrabbed) {
            knightGrabDamage += damage;
        }
        String result = "Você concentra força no corpo e acerta um super chute contra "
                + currentEnemyName() + "! Dano causado: **" + damage
                + "**. HP restante: **" + gooEnemyHp + "/" + getCombatEnemyMaxHp() + "**."
                + customGrabEscapeNotice;
        setStory("ESPECIAL // SUPER CHUTE", result);
        lastDamageSummary = "Super chute: " + damage + " de dano causado a "
                + currentEnemyName() + ".";
        addEvent("COMBATE // Super chute: 1d8 (" + die + ") + Força (" + bonus
                + ") + bônus do golpe (+2) = **" + damage + "** de dano final.");
        if (isKnightCombat())
            checkKnightGrabRelease();
        else
            checkAttachedGooRelease();
        finishPlayerTurn();
    }

    private void combatTalk() {
        if (!inCombat || gameOver || enemyTurnPending || combatInputLocked)
            return;
        if (!spendEnergy(5, "tentar conversar com o oponente"))
            return;

        String opening = "Você tenta conversar com seu oponente, tentando o convencer de não te infectar (ou matar se for humano).";
        setStory("ESPECIAL // CONVERSAR", opening);
        addEvent("COMBATE // " + opening);

        int die = rollDie(20);
        int bonus;
        String bonusName;
        if (combatTargetIsHuman) {
            bonus = getStatModifier("Carisma");
            bonusName = "modificador de Carisma";
        } else {
            bonus = getSkillValue("Adestrar") + getStatModifier("Carisma");
            bonusName = "Adestrar + modificador de Carisma";
        }
        int total = die + bonus;
        addEvent("CONVERSA // 1d20 (" + die + ") + " + bonusName + " ("
                + formatSigned(bonus) + ") = **" + total + "**.");

        if (combatOrigin == CombatOrigin.CUSTOM_PROFILE && !activeEnemyProfileId.isBlank()) {
            MapLayout.EnemyDefinition customEnemy = mapLayout().enemies.get(activeEnemyProfileId);
            MapEnemyAbilityRules.ConversationConfig config =
                    MapEnemyAbilityRules.getConversationConfig(
                            mapEnemyConversationConfigs, activeEnemyProfileId);
            String enemyName = customEnemy == null ? "O inimigo" : customEnemy.name;
            if (total >= config.minToEndFight) {
                String result = config.endFightText == null || config.endFightText.isBlank()
                        ? enemyName + " parece entender suas palavras e decide encerrar a luta, recuando."
                        : config.endFightText;
                setStory("ESPECIAL // CONVERSA // COMBATE ENCERRADO", opening + "\n\n" + result);
                addEvent("CONVERSA // Resultado " + total + " atingiu o mínimo "
                        + config.minToEndFight + ". O combate personalizado terminou por conversa.");
                finishCustomCombat(true, result);
                return;
            }
            if (total >= config.minToWork) {
                gooConfusedTurns = 2;
                String result = config.successText == null || config.successText.isBlank()
                        ? enemyName + " parece ficar confuso, processando suas palavras. Perderá os próximos 2 turnos."
                        : config.successText;
                setStory("ESPECIAL // CONVERSA // SUCESSO", opening + "\n\n" + result);
                addEvent("CONVERSA // Sucesso: " + total + " >= " + config.minToWork
                        + ". O inimigo ficará sem agir por 2 turnos.");
            } else {
                String result = config.failureText == null || config.failureText.isBlank()
                        ? enemyName + " não parece convencido e continua decidido a lutar."
                        : config.failureText;
                setStory("ESPECIAL // CONVERSA // FALHA", opening + "\n\n" + result);
                addEvent("CONVERSA // Falha: " + total + " < " + config.minToWork + ".");
            }
            finishPlayerTurn();
            return;
        }

        if (isKnightCombat()) {
            if (total >= 24) {
                String result = "O Knight Latex parece ter entendido suas vontades e decide ir embora da luta...";
                setStory("ESPECIAL // CONVERSA // SUCESSO CRÍTICO", opening + "\n\n" + result);
                addEvent("CONVERSA // Sucesso crítico (mínimo 24). O Knight Latex desistiu da luta.");
                knightRetreatAfterConversation();
                return;
            }
            if (total >= 18) {
                gooConfusedTurns = 2;
                String result = "A criatura parece ficar confusa, processando suas palavras";
                setStory("ESPECIAL // CONVERSA // SUCESSO", opening + "\n\n" + result
                        + "\n\nEla perderá os próximos 2 turnos.");
                addEvent("CONVERSA // Sucesso. Knight Latex ficará sem agir pelos próximos 2 turnos.");
            } else {
                String result = "A criatura simplesmente não liga para suas palavras...";
                setStory("ESPECIAL // CONVERSA // FALHA", opening + "\n\n" + result);
                addEvent("CONVERSA // Falha. Knight Latex ignorou sua tentativa.");
            }
            finishPlayerTurn();
            return;
        }

        if (!combatTargetIsHuman && total >= 22) {
            String result = "A gosma parece ter entendido suas vontade e decide ir embora da luta...";
            setStory("ESPECIAL // CONVERSA // SUCESSO CRÍTICO", opening + "\n\n" + result);
            addEvent("CONVERSA // Sucesso crítico (mínimo 22). A gosma desistiu e fugiu da luta.");
            gooRetreatAfterConversation();
            return;
        }
        if (total >= 16) {
            gooConfusedTurns = 2;
            String result = combatTargetIsHuman
                    ? "Seu oponente hesita, tentando processar o que você disse. Ele perderá os próximos 2 turnos."
                    : "A gosma parece ficar confusa, processando suas palavras";
            setStory("ESPECIAL // CONVERSA // SUCESSO", opening + "\n\n" + result
                    + (combatTargetIsHuman ? "" : "\n\nEla perderá os próximos 2 turnos."));
            addEvent("CONVERSA // Sucesso. O oponente ficará sem agir pelos próximos 2 turnos.");
        } else {
            String result = combatTargetIsHuman
                    ? "Seu oponente não parece convencido e continua decidido a lutar..."
                    : "A gosma simplesmente não liga para suas palavras...";
            setStory("ESPECIAL // CONVERSA // FALHA", opening + "\n\n" + result);
            addEvent("CONVERSA // Falha. O oponente ignorou sua tentativa.");
        }
        finishPlayerTurn();
    }

    private void knightRetreatAfterConversation() {
        if (isCustomCombat()) {
            finishCustomCombat(true);
            return;
        }
        inCombat = false;
        resetCombatAttackCostEscalation();
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        exhaustionCheckPending = false;
        combatInputLocked = false;
        if (combatDelayTimer != null)
            combatDelayTimer.stop();
        knightDefeated = true;
        knightSkillUpgradePending = !knightSkillUpgradeUsed;
        knightEncounterStarted = false;
        knightBypassedAwaitingEntry = true;
        knightGrabbed = false;
        knightStunTurns = 0;
        lastDamageSummary = "O Knight Latex desistiu e fugiu pela porta da esquerda.";
        String result = "Você derruba a criatura, ela se dissolve e passa por de baixo da porta a esquerda, fugindo de você... Ao menos você pode ver oque tem na sala a direita";
        result += grantKnightVictoryBonus();
        setStory("COMBATE // KNIGHT LATEX // VITÓRIA", result);
        addEvent("COMBATE // Knight Latex desistiu após a conversa e fugiu por baixo da porta esquerda.");
        rebuildRoomOptions();
    }

    private boolean isEngineer() {
        return "Engenheiro".equalsIgnoreCase(character.className);
    }

    private boolean hasEngineerRobot() {
        return isEngineer() && hasItem("Mini robô");
    }

    private boolean isKnightCombat() {
        return combatOrigin == CombatOrigin.KNIGHT_DOOR
                || combatOrigin == CombatOrigin.CUSTOM_KNIGHT;
    }

    private boolean isCustomCombat() {
        return combatOrigin == CombatOrigin.CUSTOM_GOO
                || combatOrigin == CombatOrigin.CUSTOM_KNIGHT
                || combatOrigin == CombatOrigin.CUSTOM_PROFILE;
    }

    private boolean isSnowFight() {
        if (combatOrigin != CombatOrigin.CUSTOM_PROFILE)
            return false;
        String id = activeEnemyProfileId == null ? "" : activeEnemyProfileId;
        String name = currentEnemyName();
        return id.toLowerCase(java.util.Locale.ROOT).contains("snow")
                || name.toLowerCase(java.util.Locale.ROOT).contains("snow");
    }

    private void finishCustomCombat(boolean retreated) {
        finishCustomCombat(retreated, "");
    }

    private void finishCustomCombat(boolean retreated, String retreatDialogue) {
        String defeatedEnemyId = activeEnemyProfileId;
        String enemy = currentEnemyName();
        String customVictoryDialogue = !retreated && combatOrigin == CombatOrigin.CUSTOM_PROFILE
                ? mapEnemyVictoryDialogues.getOrDefault(activeEnemyProfileId, "") : "";
        boolean newlyDefeatedMapEnemy = !retreated
                && combatOrigin == CombatOrigin.CUSTOM_PROFILE
                && defeatedEnemyId != null && !defeatedEnemyId.isBlank()
                && defeatedMapEnemyIds.add(defeatedEnemyId);
        inCombat = false;
        resetCombatAttackCostEscalation();
        activeEnemyProfileId = "";
        configuredEnemyForcedAbilityIndex = -1;
        configuredEnemyActionBonus = 0;
        customEnemyGrabActive = false;
        customEnemyGrabAbilityIndex = -1;
        customEnemyGrabDamageTaken = 0;
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        robotTurnPending = false;
        exhaustionCheckPending = false;
        combatInputLocked = false;
        if (combatDelayTimer != null)
            combatDelayTimer.stop();
        gooAttached = false;
        gooAttachedToFoot = false;
        gooAttachedThisTurn = false;
        gooConfusedTurns = 0;
        knightGrabbed = false;
        knightGrabDamage = 0;
        knightStunTurns = 0;
        clearPlayerDebuff();
        lastDamageSummary = retreated
                ? enemy + " recuou; o combate personalizado terminou."
                : enemy + " derrotado no encontro personalizado.";
        String result = retreated
                ? retreatDialogue == null || retreatDialogue.isBlank()
                        ? enemy + " recua e deixa a sala. O encontro personalizado terminou."
                        : retreatDialogue
                : customVictoryDialogue.isBlank()
                        ? "Você derrotou " + enemy + ". O encontro personalizado terminou."
                        : customVictoryDialogue;
        setStory(retreated ? "COMBATE // INIMIGO AFASTADO" : "COMBATE // VITÓRIA", result);
        addEvent("COMBATE // " + lastDamageSummary);
        if (newlyDefeatedMapEnemy) {
            addEvent("PROGRESSO // Perfil de inimigo derrotado registrado: "
                    + enemy + ". Botões que exigem esta vitória foram liberados.");
        }
        if (!retreated && !customVictoryDialogue.isBlank()) {
            addEvent("COMBATE // Diálogo personalizado de vitória exibido para " + enemy + ".");
        }
        updateSituationDisplay();
        rebuildRoomOptions();
    }

    private void consumeKnightStun() {
        if (!inCombat || knightStunTurns <= 0 || enemyTurnPending || combatInputLocked)
            return;
        knightStunTurns--;
        setStory("COMBATE // ATORDOADO",
                "Você está atordoado pelo grito e perde este turno tentando recuperar os sentidos.");
        addEvent("COMBATE // O atordoamento impediu sua ação neste turno.");
        finishPlayerTurn();
    }

    private void gooRetreatAfterConversation() {
        inCombat = false;
        resetCombatAttackCostEscalation();
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        exhaustionCheckPending = false;
        combatInputLocked = false;
        if (combatDelayTimer != null)
            combatDelayTimer.stop();
        if (combatOrigin == CombatOrigin.INITIAL_DUCT
                || combatOrigin == CombatOrigin.SECOND_ROOM_CHASE) {
            gooEnemyDefeated = true;
        }
        gooAttached = false;
        gooAttachedToFoot = false;
        gooAttachedThisTurn = false;
        gooConfusedTurns = 0;
        lastDamageSummary = "A gosma foi convencida a fugir; o combate terminou sem derrotá-la.";
        addEvent("COMBATE // A gosma foi embora após a conversa. Nenhum dano foi causado.");
        rebuildRoomOptions();
    }

    private void combatDoNothing() {
        // "Nada..." é apenas uma resposta narrativa: não consome energia,
        // não encerra o turno e não entrega uma ação à gosma.
        if (!inCombat || gameOver || enemyTurnPending || combatInputLocked) {
            return;
        }
        enemyTurnPending = false;
        combatMenu = CombatMenu.SPECIAL;
        setStory("ESPECIAL // NADA...", "Você ainda pode aprender algo valioso no futuro para usar... "
                + "se você sobreviver, obviamente.");
        addEvent("COMBATE // Você escolheu Nada... Nenhum turno foi consumido; a gosma não age.");
        rebuildCombatOptions();
    }

    private boolean hasUsableEquippedShield() {
        if ("Escudo aprimorado".equals(equippedShield)) {
            return hasItem("Escudo aprimorado")
                    && improvedShieldPhysicalDamageTaken < IRON_SHIELD_PHYSICAL_CAPACITY
                    && improvedShieldInfectionAbsorbed < IRON_SHIELD_INFECTION_CAPACITY;
        }
        if ("Escudo de papelão".equals(equippedShield)) {
            return cardboardShieldActive && hasItem("Escudo de papelão")
                    && shieldPhysicalDamageAbsorbed < CARDBOARD_SHIELD_PHYSICAL_CAPACITY
                    && shieldInfectionAbsorbed < CARDBOARD_SHIELD_INFECTION_CAPACITY;
        }
        return false;
    }

    private void combatDefend() {
        if (isKnightCombat() && knightGrabbed) {
            showCombatNotice("NÃO É POSSÍVEL DEFENDER",
                    "O Knight Latex está mantendo você agarrado. Você precisa se soltar antes de conseguir erguer a guarda.");
            return;
        }
        int energyDie = rollDie(2);
        int hpDie = rollDie(2);
        int energyBefore = currentEnergy;
        int hpBefore = currentHp;
        currentEnergy = clamp(currentEnergy + energyDie, 0, getMaxEnergy());
        currentHp = clamp(currentHp + hpDie, 0, getMaxHp());
        int energyRecovered = currentEnergy - energyBefore;
        int hpRecovered = currentHp - hpBefore;
        defendingThisTurn = true;
        shieldDefendingThisTurn = hasUsableEquippedShield();
        updateStatusDisplay();
        lastDamageSummary = shieldDefendingThisTurn
                ? "Você levanta seu escudo e fica em posição de defesa, se protegendo 100% de dano ou infecção (até onde o seu escudo aguentar). Recupera "
                        + energyRecovered + " de energia e " + hpRecovered + " de HP."
                : "Você se protege, reduzindo em 50% o próximo dano e a próxima infecção desta rodada. Recupera "
                        + energyRecovered + " de energia e " + hpRecovered + " de HP.";
        setStory("DEFESA", shieldDefendingThisTurn
                ? "Você levanta seu escudo e fica em posição de defesa, se protegendo 100% de dano ou infecção (até onde o seu escudo aguentar). Junto, recupera **"
                        + energyRecovered + " de energia** e **" + hpRecovered + " de HP** (1d2 cada)."
                : "Você se protege, reduzindo em 50% o próximo dano e a próxima infecção que receber nesta rodada. Recupera **"
                        + energyRecovered + " de energia** e **" + hpRecovered + " de HP** (1d2 cada).");
        addEvent(shieldDefendingThisTurn
                ? "COMBATE // Defesa com escudo: absorção total dentro da durabilidade. Energia: 1d2 = +"
                        + energyRecovered + "; HP: 1d2 = +" + hpRecovered + "."
                : "COMBATE // Defesa: redução de 50%. Energia: 1d2 = +" + energyRecovered
                        + "; HP: 1d2 = +" + hpRecovered + ".");
        updateSituationDisplay();
        finishPlayerTurn();
    }

    private int getCombatEnemyMaxHp() {
        if (combatOrigin == CombatOrigin.CUSTOM_PROFILE) {
            MapLayout.EnemyDefinition enemy = mapLayout().enemies.get(activeEnemyProfileId);
            if (enemy != null)
                return enemy.maxHp + getActiveMapEnemyDayBuffTotal(enemy.id, "hp");
        }
        return isKnightCombat() ? 28 : 14;
    }

    static int robotAttackOverheatChange(int moduleLevel) {
        return 5 + Math.max(0, Math.min(4, moduleLevel)) * 5;
    }

    static int robotDisinfectionOverheatChange(int moduleLevel) {
        switch (moduleLevel) {
            case 1: return 0;
            case 2: return 5;
            case 3: return 10;
            default: return -5;
        }
    }

    static int robotCleaningOverheatChange() {
        return 0;
    }

    static int robotItemOverheatChange() {
        return 20;
    }

    static int robotCoolingAmount(int refrigerationLevel) {
        switch (refrigerationLevel) {
            case 1: return 15;
            case 2: return 20;
            default: return 10;
        }
    }

    static int robotOverheatFailureChance(int heat) {
        if (heat > 90) return 100;
        if (heat > 60) return 50;
        if (heat > 30) return 20;
        return 0;
    }

    static int applyRobotOverheatDelta(int currentHeat, int delta) {
        return Math.max(0, Math.min(100, currentHeat + delta));
    }

    static boolean robotShouldBeBroken(int heat) {
        return heat >= 100;
    }

    static int robotRepairPlateCost(int upgradesMade) {
        return 1 + Math.max(0, upgradesMade) / 3;
    }

    private JPanel createRobotOverheatCard() {
        JPanel card = new JPanel(new BorderLayout(0, 5));
        card.setOpaque(true);
        card.setBackground(TERMINAL_BLACK);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(robotBroken ? new Color(220, 75, 65) : DIM_GREEN, 1),
                BorderFactory.createEmptyBorder(7, 9, 7, 9)));
        JLabel title = sectionHeading(robotBroken
                ? "> MINI ROBÔ // OVERHEAT — QUEBRADO"
                : "> MINI ROBÔ // OVERHEAT");
        title.setForeground(robotBroken ? new Color(255, 120, 110) : TERMINAL_GREEN);
        card.add(title, BorderLayout.NORTH);
        JProgressBar bar = new JProgressBar(0, 100);
        bar.setValue(clamp(robotOverheat, 0, 100));
        bar.setStringPainted(true);
        bar.setString(robotBroken ? "QUEBRADO // 100%" : robotOverheat + "% / 100%");
        // Azul representa temperatura baixa; as cores avançam para amarelo,
        // laranja e vermelho conforme o risco de superaquecimento aumenta.
        bar.setForeground(robotBroken || robotOverheat > 90
                ? new Color(220, 65, 55)
                : robotOverheat > 60 ? new Color(225, 145, 50)
                : robotOverheat > 30 ? new Color(205, 190, 65)
                : new Color(75, 155, 220));
        bar.setBackground(new Color(18, 28, 20));
        bar.setBorder(BorderFactory.createLineBorder(DIM_GREEN, 1));
        bar.setPreferredSize(new Dimension(120, 19));
        card.add(bar, BorderLayout.CENTER);
        int failureChance = robotOverheatFailureChance(robotOverheat);
        String refrigerationName = robotRefrigerationModuleLevel == 0
                ? "Base" : "V" + robotRefrigerationModuleLevel;
        JLabel detail = new JLabel(robotBroken
                ? "Turnos do robô pulados. Repare-o na base."
                : "Risco de falha na próxima ação: " + failureChance + "% | Refrigeração: "
                        + refrigerationName + " (−" + robotCoolingAmount(robotRefrigerationModuleLevel) + "%).");
        detail.setFont(rpgFont(10, Font.PLAIN));
        detail.setForeground(robotBroken ? new Color(255, 120, 110) : DIM_GREEN);
        card.add(detail, BorderLayout.SOUTH);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 88));
        return card;
    }

    private boolean checkRobotActionOverheat(String action, int heatDelta) {
        if (robotBroken || robotShouldBeBroken(robotOverheat)) {
            robotBroken = true;
            appendStorySection("MINI ROBÔ // QUEBRADO",
                    "Seu robô cai no chão, sem responder aos comandos. Leve-o à base para repará-lo.");
            addEvent("MINI ROBÔ // Ação bloqueada: o robô está quebrado.");
            finishRobotTurn();
            return false;
        }
        int chance = robotOverheatFailureChance(robotOverheat);
        if (chance <= 0)
            return true;
        boolean failed = RANDOM.nextDouble() * 100.0 < chance;
        lastRollSummary = "MINI ROBÔ // OverHeat " + robotOverheat + "%: risco de falha "
                + chance + "% → " + (failed ? "FALHA" : "SUCESSO");
        addEvent("MINI ROBÔ // " + action + ": OverHeat em " + robotOverheat
                + "%, chance de falha " + chance + "%. Resultado: "
                + (failed ? "ação falhou." : "ação executada.") );
        updateSituationDisplay();
        if (failed) {
            applyRobotOverheatChange(heatDelta, action);
            String message = robotBroken
                    ? "Seu robô cai no chão, sem responder aos comandos. Será necessário repará-lo na base."
                    : "Seu robô tenta ajudar na luta, mas acaba apenas tremendo inutilmente por causa do calor.";
            appendStorySection("MINI ROBÔ // FALHA POR OVERHEAT", message);
            finishRobotTurn();
            return false;
        }
        return true;
    }

    private void applyRobotOverheatChange(int delta, String action) {
        int before = robotOverheat;
        robotOverheat = applyRobotOverheatDelta(robotOverheat, delta);
        addEvent("MINI ROBÔ // OverHeat após " + action + ": " + before + "% → "
                + robotOverheat + "% (" + formatSigned(delta) + ").");
        if (!robotBroken && robotShouldBeBroken(robotOverheat)) {
            robotBroken = true;
            addEvent("MINI ROBÔ // SOBREAQUECIMENTO CRÍTICO: o robô atingiu 100% e quebrou. "
                    + "Os próximos turnos serão pulados até o conserto na base.");
            appendStorySection("MINI ROBÔ // QUEBRADO",
                    "Seu robô cai no chão, sem responder aos comandos. Seus turnos serão pulados até que seja reparado na base.");
        }
        updateSituationDisplay();
    }

    private void robotCoolDown() {
        if (!inCombat || !robotTurnPending || combatInputLocked || gameOver || robotBroken)
            return;
        int amount = robotCoolingAmount(robotRefrigerationModuleLevel);
        int before = robotOverheat;
        robotOverheat = Math.max(0, robotOverheat - amount);
        int cooled = before - robotOverheat;
        appendStorySection("MINI ROBÔ // RESFRIAMENTO",
                "Seu robô fica parado, dissipando o calor dele ao ar, perdendo **" + cooled + "% de calor**. "
                        + "OverHeat: " + before + "% → " + robotOverheat + "%. "
                        + "O resfriamento não passa pelo teste de falha por calor.");
        addEvent("MINI ROBÔ // Resfriamento usado. OverHeat: " + before + "% → "
                + robotOverheat + "%; módulo de refrigeração V" + robotRefrigerationModuleLevel + ".");
        updateSituationDisplay();
        finishRobotTurn();
    }

    private void repairRobot() {
        if (gameOver || inCombat || currentRoom != 1 || !baseUnlocked
                || !isEngineer() || !hasItem("Mini robô") || !robotBroken)
            return;
        int cost = robotRepairPlateCost(robotTotalUpgrades);
        if (inventory.getOrDefault("Placa de ferro", 0) < cost) {
            setStory("BASE // REPARO DO MINI ROBÔ",
                    "Você não possui placas de ferro suficientes. São necessárias **" + cost + "**.");
            rebuildRoomOptions();
            return;
        }
        removeItem("Placa de ferro", cost);
        robotBroken = false;
        robotOverheat = 1;
        setStory("BASE // MINI ROBÔ REPARADO",
                "Você substitui as peças queimadas e reorganiza os circuitos do mini robô. "
                        + "Ele volta a funcionar com OverHeat em **1%**. Placas de ferro utilizadas: **" + cost + "**.");
        addEvent("MINI ROBÔ // Reparo concluído na base. Custo: " + cost
                + " placa(s) de ferro. OverHeat reiniciado em 1%.");
        updateInventoryDisplay();
        rebuildRoomOptions();
    }

    private int getRobotLatexCapacity() {
        switch (robotLatexStorageLevel) {
            case 1:
                return 15;
            case 2:
                return 30;
            case 3:
                return 50;
            default:
                return 5;
        }
    }

    private String getRobotAttackDescription() {
        switch (robotAttackModuleLevel) {
            case 1:
                return "1d2+1";
            case 2:
                return "2d2+1";
            case 3:
                return "3d2";
            case 4:
                return "1d2+1d4+2";
            default:
                return "1d2";
        }
    }

    private String getRobotDisinfectionDescription() {
        switch (robotDisinfectionModuleLevel) {
            case 1:
                return "1d4";
            case 2:
                return "1d4+2";
            case 3:
                return "1d6+3";
            default:
                return "1d2";
        }
    }

    private int rollRobotDie(int sides, String reason) {
        int result = RANDOM.nextInt(Math.max(1, sides)) + 1;
        lastDieSides = Math.max(1, sides);
        lastDieResult = result;
        lastRollSummary = "MINI ROBÔ // 1d" + sides + " = " + result;
        addEvent("MINI ROBÔ // Rolagem 1d" + sides + " = " + result + " (" + reason + ").");
        updateSituationDisplay();
        return result;
    }

    private void robotAttack() {
        if (!inCombat || !robotTurnPending || combatInputLocked || gameOver)
            return;
        int heatChange = robotAttackOverheatChange(robotAttackModuleLevel);
        if (!checkRobotActionOverheat("ataque", heatChange))
            return;
        int damage;
        String calculation;
        if (robotAttackModuleLevel == 0) {
            int die = rollRobotDie(2, "ataque base do mini robô");
            damage = die;
            calculation = "1d2 = " + die + ".";
        } else if (robotAttackModuleLevel == 1) {
            int die = rollRobotDie(2, "módulo de ataque V1");
            damage = die + 1;
            calculation = "1d2 (" + die + ") + 1 = " + damage + ".";
        } else if (robotAttackModuleLevel == 2) {
            int die1 = rollRobotDie(2, "primeiro dado do módulo de ataque V2");
            int die2 = rollRobotDie(2, "segundo dado do módulo de ataque V2");
            damage = die1 + die2 + 1;
            calculation = "2d2 (" + die1 + " + " + die2 + ") + 1 = " + damage + ".";
        } else if (robotAttackModuleLevel == 3) {
            int die1 = rollRobotDie(2, "primeiro dado do módulo de ataque V3");
            int die2 = rollRobotDie(2, "segundo dado do módulo de ataque V3");
            int die3 = rollRobotDie(2, "terceiro dado do módulo de ataque V3");
            damage = die1 + die2 + die3;
            calculation = "3d2 (" + die1 + " + " + die2 + " + " + die3 + ") = " + damage + ".";
        } else {
            int die2 = rollRobotDie(2, "dado d2 do módulo de ataque V4");
            int die4 = rollRobotDie(4, "dado d4 do módulo de ataque V4");
            damage = die2 + die4 + 2;
            calculation = "1d2 (" + die2 + ") + 1d4 (" + die4 + ") + 2 = " + damage + ".";
        }

        String enemyName = combatTargetIsHuman ? "seu oponente"
                : enemyDisplayName("a gosma branca");
        String enemyPreposition = combatTargetIsHuman ? "contra "
                : isKnightCombat() ? "contra o " : "contra ";
        String enemyObject = combatTargetIsHuman ? "seu oponente"
                : enemyDisplayName("gosma branca");
        String enemyObjectPreposition = combatTargetIsHuman ? "contra "
                : isKnightCombat() ? "contra o " : "contra ";
        gooEnemyHp = Math.max(0, gooEnemyHp - damage);
        String customGrabEscapeNotice = registerCustomEnemyGrabDamage(damage);
        if (gooAttached)
            gooDamageSinceAttachment += damage;
        if (isKnightCombat() && knightGrabbed)
            knightGrabDamage += damage;
        int enemyMaxHp = getCombatEnemyMaxHp();
        lastDamageSummary = "O mini robô causou " + damage + " de dano "
                + enemyObjectPreposition + enemyObject + ". HP restante: "
                + gooEnemyHp + "/" + enemyMaxHp + ".";
        String result = "Seu robo bate com tudo " + enemyPreposition + enemyName + " Dando "
                + damage + " de dano. HP restante do inimigo: **" + gooEnemyHp + "/"
                + enemyMaxHp + " HP**." + customGrabEscapeNotice;
        if (isKnightCombat())
            checkKnightGrabRelease();
        else
            checkAttachedGooRelease();
        if (gooEnemyHp <= 0) {
            applyRobotOverheatChange(heatChange, "ataque");
            defeatGooEnemy();
            return;
        }
        appendStorySection("MINI ROBÔ // ATAQUE", result);
        addEvent("MINI ROBÔ // " + result + " " + calculation
                + " HP restante: " + gooEnemyHp + "/" + enemyMaxHp + ".");
        applyRobotOverheatChange(heatChange, "ataque");
        finishRobotTurn();
    }

    private void robotRemoveLatex() {
        if (!inCombat || !robotTurnPending || combatInputLocked || gameOver)
            return;
        int capacity = getRobotLatexCapacity();
        if (robotStoredLatex >= capacity) {
            robotEmptyLatex();
            return;
        }
        int heatChange = robotDisinfectionOverheatChange(robotDisinfectionModuleLevel);
        if (!checkRobotActionOverheat("remoção de infecção", heatChange))
            return;
        if (currentInfection <= 0) {
            showCombatNotice("MINI ROBÔ // NADA PARA REMOVER", "Você não possui infecção para o robô retirar.");
            return;
        }

        int rolled;
        String calculation;
        switch (robotDisinfectionModuleLevel) {
            case 1: {
                rolled = rollRobotDie(4, "módulo de desinfecção V1");
                calculation = "1d4 = " + rolled;
                break;
            }
            case 2: {
                int die = rollRobotDie(4, "módulo de desinfecção V2");
                rolled = die + 2;
                calculation = "1d4 (" + die + ") + 2 = " + rolled;
                break;
            }
            case 3: {
                int die = rollRobotDie(6, "módulo de desinfecção V3");
                rolled = die + 3;
                calculation = "1d6 (" + die + ") + 3 = " + rolled;
                break;
            }
            default: {
                rolled = rollRobotDie(2, "módulo de desinfecção básico");
                calculation = "1d2 = " + rolled;
                break;
            }
        }
        int availableCapacity = Math.max(0, capacity - robotStoredLatex);
        int removed = Math.min(currentInfection, Math.min(rolled, availableCapacity));
        currentInfection = Math.max(0, currentInfection - removed);
        robotStoredLatex += removed;
        if (currentInfection == 0)
            room5LatexInfectionCause = false;
        updateStatusDisplay();
        String result = "O robo se aproxima de você e Começa a usar uma pá para retirar uma parte "
                + "da infecção que está grudada em você. Ele remove **" + removed
                + "%** de infecção e armazena o látex (" + robotStoredLatex + "/" + capacity + "%).";
        appendStorySection("MINI ROBÔ // DESINFECÇÃO", result);
        addEvent("MINI ROBÔ // " + calculation + ". Infecção removida: " + removed
                + "%. Látex armazenado: " + robotStoredLatex + "/" + capacity + "%.");
        applyRobotOverheatChange(heatChange, "remoção de infecção");
        finishRobotTurn();
    }

    private void robotEmptyLatex() {
        if (!inCombat || !robotTurnPending || combatInputLocked || gameOver)
            return;
        if (!checkRobotActionOverheat("limpeza do compartimento", robotCleaningOverheatChange()))
            return;
        if (robotStoredLatex <= 0) {
            showCombatNotice("MINI ROBÔ // COMPARTIMENTO VAZIO", "O robô não possui látex armazenado.");
            return;
        }
        int deposited = robotStoredLatex;
        robotStoredLatex = 0;
        String result = "O robo vai para longe e deposita o latex que coletou de você no chão.";
        appendStorySection("MINI ROBÔ // DESCARTE", result);
        addEvent("MINI ROBÔ // O robô depositou " + deposited + "% de látex no chão. Compartimento vazio.");
        applyRobotOverheatChange(robotCleaningOverheatChange(), "limpeza do compartimento");
        finishRobotTurn();
    }

    private void finishRobotTurn() {
        if (!inCombat || gameOver)
            return;
        if (currentEnergy <= 0) {
            triggerEnergyGameOver();
            return;
        }
        if (currentInfection >= getMaxInfection()) {
            triggerInfectionGameOver();
            return;
        }
        if (gooEnemyHp <= 0) {
            defeatGooEnemy();
            return;
        }
        robotTurnPending = false;
        enemyTurnPending = true;
        combatMenu = CombatMenu.MAIN;
        addEvent(robotBroken
                ? "MINI ROBÔ // Unidade quebrada por OverHeat; os próximos turnos serão pulados."
                : "MINI ROBÔ // Ação concluída. Agora é a vez do inimigo.");
        updateSituationDisplay();
        lockCombatForOneSecond();
    }

    private boolean hasUsableRobotItem() {
        return hasItem("Laranjas") || hasItem("Desinfetante") && currentInfection > 0
                || inventory.keySet().stream().anyMatch(this::isOrangeJuiceItem)
                || hasItem("Latinha de comida lacrada") || hasItem("Avião de papel");
    }

    private void openRobotItemDialog() {
        if (!inCombat || !robotTurnPending || combatInputLocked || gameOver
                || !robotItemModuleUnlocked || !hasUsableRobotItem())
            return;

        List<String> availableItems = new ArrayList<>();
        if (hasItem("Laranjas"))
            availableItems.add("Laranjas");
        if (hasItem("Desinfetante") && currentInfection > 0)
            availableItems.add("Desinfetante");
        for (String itemName : inventory.keySet()) {
            if (isOrangeJuiceItem(itemName))
                availableItems.add(itemName);
        }
        if (hasItem("Latinha de comida lacrada"))
            availableItems.add("Latinha de comida lacrada");
        if (hasItem("Avião de papel"))
            availableItems.add("Avião de papel");

        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner);
        dialog.setUndecorated(true);
        dialog.setModalityType(Dialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout(10, 12));
        root.setBackground(TERMINAL_BLACK);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(TERMINAL_GREEN, 2),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));

        JLabel title = sectionHeading("> MINI ROBÔ // USAR ITEM");
        title.setFont(rpgFont(15, Font.BOLD));
        root.add(title, BorderLayout.NORTH);

        JPanel fields = new JPanel(new GridLayout(2, 2, 8, 10));
        fields.setOpaque(false);
        JLabel itemLabel = sectionHeading("ITEM:");
        itemLabel.setFont(rpgFont(11, Font.BOLD));
        JComboBox<String> itemSelector = new JComboBox<>(availableItems.toArray(new String[0]));
        itemSelector.setFont(rpgFont(11, Font.BOLD));
        itemSelector.setForeground(TERMINAL_GREEN);
        itemSelector.setBackground(TERMINAL_BLACK);
        JLabel targetLabel = sectionHeading("ALVO:");
        targetLabel.setFont(rpgFont(11, Font.BOLD));
        JComboBox<String> targetSelector = new JComboBox<>();
        targetSelector.setFont(rpgFont(11, Font.BOLD));
        targetSelector.setForeground(TERMINAL_GREEN);
        targetSelector.setBackground(TERMINAL_BLACK);
        Runnable updateTarget = () -> {
            targetSelector.removeAllItems();
            String selected = (String) itemSelector.getSelectedItem();
            targetSelector.addItem("Avião de papel".equals(selected) ? "Inimigo" : "Jogador");
        };
        itemSelector.addActionListener(event -> updateTarget.run());
        updateTarget.run();
        fields.add(itemLabel);
        fields.add(itemSelector);
        fields.add(targetLabel);
        fields.add(targetSelector);
        root.add(fields, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(1, 2, 8, 0));
        actions.setOpaque(false);
        JButton use = createButton("> UTILIZAR", 11);
        JButton cancel = createButton("> CANCELAR", 11);
        use.addActionListener(event -> {
            String item = (String) itemSelector.getSelectedItem();
            String target = (String) targetSelector.getSelectedItem();
            dialog.dispose();
            executeRobotItem(item, target);
        });
        cancel.addActionListener(event -> dialog.dispose());
        actions.add(use);
        actions.add(cancel);
        root.add(actions, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setSize(520, 210);
        dialog.setLocationRelativeTo(owner == null ? this : owner);
        dialog.setVisible(true);
    }

    private void executeRobotItem(String item, String target) {
        if (!inCombat || !robotTurnPending || combatInputLocked || gameOver
                || !robotItemModuleUnlocked || item == null)
            return;
        if (!checkRobotActionOverheat("uso de item", robotItemOverheatChange()))
            return;
        String effect;
        if ("Jogador".equals(target) && "Laranjas".equals(item) && hasItem(item)) {
            removeItem(item, 1);
            int before = currentEnergy;
            currentEnergy = clamp(currentEnergy + 5, 0, getMaxEnergy());
            effect = "você recupera " + (currentEnergy - before) + " de energia";
        } else if ("Jogador".equals(target) && "Desinfetante".equals(item)
                && hasItem(item) && currentInfection > 0) {
            removeItem(item, 1);
            int rate = currentInfection <= 50 ? 25 : currentInfection <= 100 ? 15 : 5;
            int baseRemoval = (int) Math.ceil(currentInfection * rate / 100.0);
            int selfControl = getSkillValue("Autocontrole");
            int medicine = getSkillValue("Medicina");
            int totalRemoval = Math.min(currentInfection, baseRemoval + selfControl + medicine);
            currentInfection = Math.max(0, currentInfection - totalRemoval);
            if (currentInfection == 0)
                room5LatexInfectionCause = false;
            effect = "remove " + totalRemoval + "% de infecção";
        } else if ("Jogador".equals(target) && isOrangeJuiceItem(item) && hasItem(item)) {
            int recovery = takeOrangeJuiceRecovery(item);
            removeItem(item, 1);
            addItem("Recipiente", 1);
            int before = currentEnergy;
            currentEnergy = clamp(currentEnergy + recovery, 0, getMaxEnergy());
            effect = "você recupera " + (currentEnergy - before) + " de energia (frasco preparado para "
                    + recovery + ") e o recipiente vazio retorna ao inventário";
        } else if ("Jogador".equals(target) && "Latinha de comida lacrada".equals(item) && hasItem(item)) {
            removeItem(item, 1);
            temporaryMaxEnergyBonus += 3;
            temporaryMaxEnergyBonusExpiresDay = Math.max(temporaryMaxEnergyBonusExpiresDay, currentDay + 3);
            int before = currentEnergy;
            currentEnergy = clamp(currentEnergy + 14, 0, getMaxEnergy());
            effect = "você recupera " + (currentEnergy - before)
                    + " de energia e recebe +3 de energia máxima por 3 dias";
        } else if ("Inimigo".equals(target) && "Avião de papel".equals(item) && hasItem(item)) {
            removeItem(item, 1);
            int die = rollRobotDie(20, "teste do avião de papel usado pelo mini robô");
            int precision = getSkillValue("Pontaria");
            int penalty = isKnightCombat() && knightPrecisionAgilityPenalty ? 1 : 0;
            int total = die + precision - penalty;
            int minimum = isKnightCombat() ? 12 : 6;
            boolean success = total >= minimum;
            if (success)
                enemyDistractedTurns = 1;
            effect = success ? "a criatura se distrai e perde o próximo turno"
                    : "a criatura não se distrai e continua focada em você";
            addEvent("MINI ROBÔ // Avião de papel: 1d20 (" + die + ") + Pontaria (" + precision
                    + ")" + (penalty > 0 ? " - penalidade do látex (1)" : "")
                    + " = " + total + ". Necessário: " + minimum + ". "
                    + (success ? "Sucesso." : "Falha."));
        } else {
            showCombatNotice("MINI ROBÔ // ITEM INDISPONÍVEL",
                    "O item selecionado não pode ser utilizado nesse alvo ou não está mais no inventário.");
            return;
        }

        updateStatusDisplay();
        updateSituationDisplay();
        String result = "O robo usa " + item + " Fazendo " + effect + ".";
        appendStorySection("MINI ROBÔ // ITEM UTILIZADO", result);
        addEvent("MINI ROBÔ // " + result);
        lastDamageSummary = result;
        applyRobotOverheatChange(robotItemOverheatChange(), "uso de item");
        finishRobotTurn();
    }

    private List<RobotUpgrade> buildRobotUpgrades() {
        List<RobotUpgrade> upgrades = new ArrayList<>();
        if (robotAttackModuleLevel == 0) {
            upgrades.add(new RobotUpgrade("attack1", "Módulo de ataque V1",
                    "6 Grampos de metal", "Dano do robô: 1d2+1.", 3));
        } else if (robotAttackModuleLevel == 1) {
            upgrades.add(new RobotUpgrade("attack2", "Módulo de ataque V2",
                    "1 Placa de ferro", "Dano do robô: 2d2+1.", 5));
        } else if (robotAttackModuleLevel == 2) {
            upgrades.add(new RobotUpgrade("attack3", "Módulo de ataque V3",
                    "2 Placas de ferro + 12 Grampos de metal", "Dano do robô: 3d2.", 8));
        } else if (robotAttackModuleLevel == 3) {
            upgrades.add(new RobotUpgrade("attack4", "Módulo de ataque V4",
                    "2 Chips de computador básicos + 3 Placas de ferro + 1 Peso de academia",
                    "Dano do robô: 1d2+1d4+2. OverHeat por ataque: +25%.", 10));
        }

        if (robotDisinfectionModuleLevel == 0) {
            upgrades.add(new RobotUpgrade("disinfect1", "Módulo de desinfecção V1",
                    "2 Panos limpos", "Remove 1d4 de infecção por ação.", 3));
        } else if (robotDisinfectionModuleLevel == 1) {
            upgrades.add(new RobotUpgrade("disinfect2", "Módulo de desinfecção V2",
                    "200ml de álcool + 3 Panos limpos", "Remove 1d4+2 de infecção por ação.", 5));
        } else if (robotDisinfectionModuleLevel == 2) {
            upgrades.add(new RobotUpgrade("disinfect3", "Módulo de desinfecção V3",
                    "400ml de álcool + 6 Panos limpos", "Remove 1d6+3 de infecção por ação.", 8));
        }

        if (robotLatexStorageLevel == 0) {
            upgrades.add(new RobotUpgrade("storage1", "Armazenamento de látex V1",
                    "8 Papelão ou Pedaços de papelão", "Capacidade de armazenamento: 15%.", 3));
        } else if (robotLatexStorageLevel == 1) {
            upgrades.add(new RobotUpgrade("storage2", "Armazenamento de látex V2",
                    "12 Papelão ou Pedaços de papelão + 2 Placas de ferro", "Capacidade de armazenamento: 30%.", 5));
        } else if (robotLatexStorageLevel == 2) {
            upgrades.add(new RobotUpgrade("storage3", "Armazenamento de látex V3",
                    "20 Papelão ou Pedaços de papelão + 3 Placas de ferro", "Capacidade de armazenamento: 50%.", 8));
        }

        if (!robotItemModuleUnlocked) {
            upgrades.add(new RobotUpgrade("items", "Módulo de uso de itens",
                    "2 Placas de ferro + 1 Livro de medicina",
                    "Permite que o robô utilize itens do inventário no jogador ou no inimigo.", 10));
        }
        if (robotRefrigerationModuleLevel == 0) {
            upgrades.add(new RobotUpgrade("refrigeration1", "Módulo de refrigeração V1",
                    "2 Placas de ferro + 1 Chip de computador básico",
                    "Resfria o OverHeat em 15% por ação.", 4));
        } else if (robotRefrigerationModuleLevel == 1) {
            upgrades.add(new RobotUpgrade("refrigeration2", "Módulo de refrigeração V2",
                    "2 Placas de ferro + 3 Chips de computador básico",
                    "Resfria o OverHeat em 20% por ação.", 8));
        }
        return upgrades;
    }

    private boolean canUpgradeRobot(RobotUpgrade upgrade) {
        if (upgrade.energyCost > 0 && currentEnergy <= upgrade.energyCost)
            return false;
        switch (upgrade.id) {
            case "attack1":
                return inventory.getOrDefault("Grampos de metal", 0) >= 6;
            case "attack2":
                return inventory.getOrDefault("Placa de ferro", 0) >= 1;
            case "attack3":
                return inventory.getOrDefault("Placa de ferro", 0) >= 2
                        && inventory.getOrDefault("Grampos de metal", 0) >= 12;
            case "attack4":
                return inventory.getOrDefault("Chip de computador básico", 0) >= 2
                        && inventory.getOrDefault("Placa de ferro", 0) >= 3
                        && hasItem("Peso de academia");
            case "disinfect1":
                return inventory.getOrDefault("Pano limpo", 0) >= 2;
            case "disinfect2":
                return inventory.getOrDefault("Garrafa de álcool 200g", 0) >= 200
                        && inventory.getOrDefault("Pano limpo", 0) >= 3;
            case "disinfect3":
                return inventory.getOrDefault("Garrafa de álcool 200g", 0) >= 400
                        && inventory.getOrDefault("Pano limpo", 0) >= 6;
            case "storage1":
                return hasCardboardMaterials(8);
            case "storage2":
                return hasCardboardMaterials(12)
                        && inventory.getOrDefault("Placa de ferro", 0) >= 2;
            case "storage3":
                return hasCardboardMaterials(20)
                        && inventory.getOrDefault("Placa de ferro", 0) >= 3;
            case "items":
                return inventory.getOrDefault("Placa de ferro", 0) >= 2
                        && hasItem("Livro de medicina");
            case "refrigeration1":
                return inventory.getOrDefault("Placa de ferro", 0) >= 2
                        && inventory.getOrDefault("Chip de computador básico", 0) >= 1;
            case "refrigeration2":
                return inventory.getOrDefault("Placa de ferro", 0) >= 2
                        && inventory.getOrDefault("Chip de computador básico", 0) >= 3;
            default:
                return false;
        }
    }

    private void openRobotUpgradeHud() {
        if (gameOver || inCombat || currentRoom != 1 || !baseUnlocked || !isEngineer())
            return;
        if (robotBroken) {
            setStory("BASE // MINI ROBÔ QUEBRADO",
                    "Repare o mini robô antes de instalar novos módulos.");
            rebuildRoomOptions();
            return;
        }
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner);
        dialog.setUndecorated(true);
        dialog.setModalityType(Dialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(TERMINAL_BLACK);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(TERMINAL_GREEN, 2),
                BorderFactory.createEmptyBorder(12, 14, 14, 14)));
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        JLabel title = sectionHeading("> BANCADA // APRIMORAR O MINI ROBÔ");
        title.setFont(rpgFont(17, Font.BOLD));
        header.add(title, BorderLayout.CENTER);
        JButton close = createButton("X", 15);
        close.setPreferredSize(new Dimension(40, 36));
        close.addActionListener(event -> dialog.dispose());
        header.add(close, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);

        JPanel list = new JPanel();
        list.setOpaque(true);
        list.setBackground(TERMINAL_BLACK);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        Rectangle usableScreen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int dialogWidth = Math.max(320, Math.min(640, usableScreen.width - 32));
        int dialogHeight = Math.max(360, Math.min(620, usableScreen.height - 48));
        int detailWidth = Math.max(180, dialogWidth - 100);
        List<RobotUpgrade> upgrades = buildRobotUpgrades();
        if (upgrades.isEmpty()) {
            list.add(createOptionNotice("Todos os módulos do mini robô já estão no nível máximo.", DIM_GREEN, 2));
        }
        for (RobotUpgrade upgrade : upgrades) {
            JPanel card = new JPanel();
            card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
            card.setOpaque(true);
            card.setBackground(new Color(7, 16, 9));
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(DIM_GREEN, 1),
                    BorderFactory.createEmptyBorder(9, 10, 9, 10)));
            JLabel name = sectionHeading("> " + upgrade.name.toUpperCase());
            name.setFont(rpgFont(13, Font.BOLD));
            card.add(name);
            card.add(Box.createVerticalStrut(5));
            card.add(createCraftDetailLabel("CUSTO: " + upgrade.cost, detailWidth));
            card.add(createCraftDetailLabel("ENERGIA: "
                    + (upgrade.energyCost == 0 ? "Sem custo" : upgrade.energyCost), detailWidth));
            card.add(Box.createVerticalStrut(4));
            card.add(createCraftDetailLabel("EFEITO: " + upgrade.utility, detailWidth));
            card.add(Box.createVerticalStrut(7));
            boolean available = canUpgradeRobot(upgrade);
            JButton improve = createButton("> APRIMORAR", 11);
            improve.setAlignmentX(Component.LEFT_ALIGNMENT);
            improve.setEnabled(available);
            improve.setToolTipText(available ? "Instalar este aprimoramento."
                    : "Energia ou materiais insuficientes.");
            improve.addActionListener(event -> applyRobotUpgrade(upgrade, dialog));
            card.add(improve);
            card.setAlignmentX(Component.LEFT_ALIGNMENT);
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
            list.add(card);
            list.add(Box.createVerticalStrut(9));
        }
        JScrollPane scroll = new JScrollPane(list,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createLineBorder(DIM_GREEN, 1));
        scroll.getViewport().setBackground(TERMINAL_BLACK);
        styleTerminalScrollBar(scroll);
        root.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        JLabel status = new JLabel("Energia: " + currentEnergy + " | Dia " + currentDay
                + " | OverHeat: " + robotOverheat + "%" + (robotBroken ? " (QUEBRADO)" : "")
                + " | Upgrades: " + robotTotalUpgrades
                + " | Látex: " + robotStoredLatex + "/" + getRobotLatexCapacity() + "%");
        status.setFont(rpgFont(10, Font.PLAIN));
        status.setForeground(DIM_GREEN);
        footer.add(status, BorderLayout.CENTER);
        JButton back = createButton("> VOLTAR", 11);
        back.addActionListener(event -> dialog.dispose());
        footer.add(back, BorderLayout.EAST);
        root.add(footer, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setSize(dialogWidth, dialogHeight);
        dialog.setLocationRelativeTo(owner == null ? this : owner);
        dialog.setVisible(true);
    }

    private void applyRobotUpgrade(RobotUpgrade upgrade, JDialog dialog) {
        if (!canUpgradeRobot(upgrade))
            return;
        if (upgrade.energyCost > 0 && !spendEnergy(upgrade.energyCost, "aprimorar o mini robô"))
            return;
        CraftSavings savings = rollGambiarraSavings(upgrade.name,
                getRobotUpgradeMaterialCosts(upgrade));
        switch (upgrade.id) {
            case "attack1":
                consumeCraftMaterial("Grampos de metal", 6, savings);
                robotAttackModuleLevel = 1;
                break;
            case "attack2":
                consumeCraftMaterial("Placa de ferro", 1, savings);
                robotAttackModuleLevel = 2;
                break;
            case "attack3":
                consumeCraftMaterial("Placa de ferro", 2, savings);
                consumeCraftMaterial("Grampos de metal", 12, savings);
                robotAttackModuleLevel = 3;
                break;
            case "attack4":
                consumeCraftMaterial("Chip de computador básico", 2, savings);
                consumeCraftMaterial("Placa de ferro", 3, savings);
                consumeCraftMaterial("Peso de academia", 1, savings);
                robotAttackModuleLevel = 4;
                break;
            case "disinfect1":
                consumeCraftMaterial("Pano limpo", 2, savings);
                robotDisinfectionModuleLevel = 1;
                break;
            case "disinfect2":
                consumeCraftMaterial("Garrafa de álcool 200g", 200, savings);
                consumeCraftMaterial("Pano limpo", 3, savings);
                robotDisinfectionModuleLevel = 2;
                break;
            case "disinfect3":
                consumeCraftMaterial("Garrafa de álcool 200g", 400, savings);
                consumeCraftMaterial("Pano limpo", 6, savings);
                robotDisinfectionModuleLevel = 3;
                break;
            case "storage1":
                consumeCraftCardboard(8, savings);
                robotLatexStorageLevel = 1;
                break;
            case "storage2":
                consumeCraftCardboard(12, savings);
                consumeCraftMaterial("Placa de ferro", 2, savings);
                robotLatexStorageLevel = 2;
                break;
            case "storage3":
                consumeCraftCardboard(20, savings);
                consumeCraftMaterial("Placa de ferro", 3, savings);
                robotLatexStorageLevel = 3;
                break;
            case "items":
                consumeCraftMaterial("Placa de ferro", 2, savings);
                consumeCraftMaterial("Livro de medicina", 1, savings);
                robotItemModuleUnlocked = true;
                break;
            case "refrigeration1":
                consumeCraftMaterial("Placa de ferro", 2, savings);
                consumeCraftMaterial("Chip de computador básico", 1, savings);
                robotRefrigerationModuleLevel = 1;
                break;
            case "refrigeration2":
                consumeCraftMaterial("Placa de ferro", 2, savings);
                consumeCraftMaterial("Chip de computador básico", 3, savings);
                robotRefrigerationModuleLevel = 2;
                break;
            default:
                return;
        }
        robotTotalUpgrades++;
        if (dialog != null)
            dialog.dispose();
        String result = "Você termina de instalar **" + upgrade.name + "** no mini robô. "
                + upgrade.utility + getCraftSavingsNarrative(savings);
        setStory("MINI ROBÔ // APRIMORAMENTO", result);
        addEvent("MINI ROBÔ // Aprimoramento instalado: " + upgrade.name
                + ". Energia gasta: " + upgrade.energyCost + ". Custo: " + upgrade.cost + ".");
        rebuildRoomOptions();
    }

    private void finishPlayerTurn() {
        applyNonAttackCombatActionRecovery();
        updateStatusDisplay();
        if (currentEnergy <= 0) {
            triggerEnergyGameOver();
            return;
        }
        if (currentInfection >= getMaxInfection()) {
            triggerInfectionGameOver();
            return;
        }
        if (gooEnemyHp <= 0) {
            defeatGooEnemy();
            return;
        }

        if (hasEngineerRobot() && !robotBroken && !robotShouldBeBroken(robotOverheat)) {
            robotTurnPending = true;
            enemyTurnPending = false;
            robotTurnCount++;
            String robotMessage = robotTurnCount == 1
                    ? "O robo começa a usar uma de suas helices e fica voando ao seu lado parecendo querer ajudar"
                    : "O robo está esperando seu comando para ajudar";
            appendStorySection("MINI ROBÔ // TURNO", robotMessage);
            addEvent("COMBATE // " + robotMessage + ".");
        } else {
            if (hasEngineerRobot() && (robotBroken || robotShouldBeBroken(robotOverheat))) {
                robotBroken = true;
                robotTurnPending = false;
                appendStorySection("MINI ROBÔ // TURNO PULADO",
                        "Seu robô cai no chão, sem responder aos comandos. Ele precisa ser reparado na base.");
                addEvent("COMBATE // Turno do mini robô pulado: unidade quebrada por OverHeat.");
            }
            enemyTurnPending = true;
            addEvent("COMBATE // Sua ação terminou. Aguarde o intervalo e clique em PROSSEGUIR.");
        }
        combatMenu = CombatMenu.MAIN;
        updateSituationDisplay();
        lockCombatForOneSecond();
    }

    private void resolveEnemyTurn() {
        if (!inCombat || gameOver || !enemyTurnPending || combatInputLocked) {
            return;
        }
        enemyTurnPending = false;
        addEvent("COMBATE // PROSSEGUIR: resolvendo a ação de "
                + currentEnemyName() + ".");
        lastEnemyNarrative = "";
        enemyTurn();
        if (gameOver) {
            return;
        }
        if (gooEnemyHp <= 0) {
            defeatGooEnemy();
            return;
        }
        // Uma quebra de equipamento interrompe a cena; o botão PROSSEGUIR
        // retoma o fechamento do turno inimigo e, depois, verifica exaustão.
        if (pendingStoryAction != null) {
            rebuildRoomOptions();
            return;
        }
        finishEnemyTurn();
    }

    private void finishEnemyTurn() {
        if (!inCombat || gameOver)
            return;
        if (!equipmentBreakNeedsAcknowledgement && !lastEnemyNarrative.isBlank()) {
            setStory("INIMIGO // " + currentEnemyName().toUpperCase() + " // AÇÃO", lastEnemyNarrative);
        }
        equipmentBreakNeedsAcknowledgement = false;
        advancePlayerDebuffRound();
        // A defesa vale somente para o ataque inimigo que acabou de ser resolvido.
        // Limpa aqui (e não em finishPlayerTurn), pois o turno do Mini Robô pode
        // acontecer entre a ação do jogador e o ataque do inimigo.
        defendingThisTurn = false;
        shieldDefendingThisTurn = false;
        if (currentEnergy * 5 < getMaxEnergy()) {
            exhaustionCheckPending = true;
            enemyTurnPending = false;
            addEvent(
                    "EXAUSTÃO // Energia abaixo de 20%. Um teste separado será exigido antes do próximo turno do jogador. Dificuldade atual: maior que "
                            + exhaustionDifficulty + ".");
        } else {
            exhaustionCheckPending = false;
            addEvent("COMBATE // Turno de " + currentEnemyName()
                    + " encerrado. Você pode agir novamente.");
        }
        combatMenu = CombatMenu.MAIN;
        updateSituationDisplay();
        lockCombatForOneSecond();
    }

    private void resolveExhaustionCheck() {
        if (!inCombat || gameOver || !exhaustionCheckPending || combatInputLocked)
            return;
        exhaustionCheckPending = false;
        int die = rollDie(20);
        int resistance = getStatModifier("Resistência");
        int total = die + resistance;
        int difficulty = exhaustionDifficulty;
        exhaustionDifficulty++;
        addEvent("TESTE DE EXAUSTÃO // 1d20 (" + die + ") + modificador de Resistência (" + formatSigned(resistance)
                + ") = **" + total + "**. Necessário: **maior que " + difficulty + "**.");
        if (total > difficulty) {
            String result = "Seu corpo está no limite, mas você consegue se manter de pé e continuar lutando.";
            setStory("EXAUSTÃO // RESISTIU", result + "\n\nTeste: **" + total
                    + "**, dificuldade: maior que **" + difficulty + "**.");
            addEvent("EXAUSTÃO // Sucesso. A dificuldade do próximo teste aumentou para " + exhaustionDifficulty + ".");
            combatMenu = CombatMenu.MAIN;
            lockCombatForOneSecond();
        } else {
            addEvent("EXAUSTÃO // Falha. Você não conseguiu permanecer de pé.");
            triggerEnergyGameOver();
        }
    }

    private void lockCombatForOneSecond() {
        if (!inCombat || gameOver) {
            rebuildRoomOptions();
            return;
        }
        if (combatDelayTimer != null) {
            combatDelayTimer.stop();
        }
        combatInputLocked = true;
        rebuildRoomOptions();
        combatDelayTimer = new Timer(1000, event -> {
            ((Timer) event.getSource()).stop();
            combatInputLocked = false;
            if (inCombat && !gameOver) {
                rebuildRoomOptions();
            }
        });
        combatDelayTimer.setRepeats(false);
        combatDelayTimer.start();
    }

    private void enemyTurn() {
        // Em saves antigos, o marcador do pé pode existir mesmo se o marcador
        // geral tiver sido perdido. A posição no pé sempre significa que está grudada.
        if (gooAttachedToFoot)
            gooAttached = true;
        if (!inCombat || gameOver || gooEnemyHp <= 0) {
            defendingThisTurn = false;
            return;
        }

        if (combatOrigin == CombatOrigin.CUSTOM_PROFILE) {
            customEnemyTurnCounter++;
        }

        if (combatOrigin == CombatOrigin.CUSTOM_PROFILE && customEnemyGrabActive) {
            continueCustomEnemyGrab();
            return;
        }

        if (enemyDistractedTurns > 0) {
            enemyDistractedTurns--;
            String enemyName = enemySubjectName();
            String result = enemyName + " acompanha o avião de papel com o olhar e perde este turno, distraído.";
            lastEnemyNarrative = result;
            lastDamageSummary = enemyName + " perdeu um turno por causa do avião de papel.";
            setStory("INIMIGO // DISTRAÍDO", result);
            addEvent("INIMIGO // " + enemyName + " foi distraído pelo avião de papel e perdeu este turno.");
            defendingThisTurn = false;
            shieldDefendingThisTurn = false;
            return;
        }

        if (gooConfusedTurns > 0) {
            gooConfusedTurns--;
            String enemyName = combatTargetIsHuman ? "Seu oponente" : enemySubjectName();
            String result = combatTargetIsHuman
                    ? "Seu oponente parece ficar confuso, processando suas palavras. "
                            + "Ele não consegue agir neste turno. Turnos restantes: " + gooConfusedTurns + "."
                    : enemyName + " parece ficar confuso, processando suas palavras. "
                            + "Não consegue agir neste turno. Turnos restantes: " + gooConfusedTurns + ".";
            lastEnemyNarrative = result;
            lastDamageSummary = enemyName + " perdeu um turno por estar confuso(a).";
            setStory(combatTargetIsHuman ? "INIMIGO // OPONENTE CONFUSO"
                    : "INIMIGO // " + enemyName.toUpperCase() + " CONFUSO", result);
            addEvent("INIMIGO // " + enemyName + " perdeu um turno por causa da conversa. Restantes: "
                    + gooConfusedTurns + ".");
            defendingThisTurn = false;
            shieldDefendingThisTurn = false;
            return;
        }

        if (combatOrigin == CombatOrigin.CUSTOM_PROFILE) {
            configuredEnemyTurn();
            return;
        }

        if (isKnightCombat()) {
            enemyKnightTurn();
            return;
        }

        if (gooAttached) {
            // A infecção começa na primeira ação inimiga depois que ela gruda.
            gooAttachedThisTurn = false;
            int infection = defendingThisTurn ? 5 : 10;
            lastDamageSummary = "Você recebeu **" + infection + "%** de infecção da gosma grudada.";
            String attachedResult = "A gosma continua grudada no seu "
                    + (gooAttachedToFoot ? "pé" : "braço")
                    + " e se espalha mais um pouco pelo seu corpo, causando **" + infection + "% de infecção**.";
            lastEnemyNarrative = attachedResult;
            setStory("INIMIGO // GOSMA GRUDADA", attachedResult);
            applyInfectionGain(infection,
                    "A gosma continua grudada em você e se espalha pelo corpo.");
            addEvent("INFECÇÃO // **+" + infection + "%**" + (defendingThisTurn
                    ? " (reduzida pela defesa)."
                    : " pela gosma grudada."));
            defendingThisTurn = false;
            shieldDefendingThisTurn = false;
            if (gameOver || pendingStoryAction != null) {
                return;
            }
            checkAttachedGooRelease();
            return;
        }

        if (gooBonusNextGrab) {
            addEvent("SITUAÇÃO // A gosma preparou o avanço no turno anterior; agora usa GRUDAR.");
            enemyGrab();
            if (!gooAttached) {
                defendingThisTurn = false;
                shieldDefendingThisTurn = false;
            }
            return;
        }

        // A criatura escolhe seu movimento em uma rolagem de situação própria.
        // Condenado afeta o personagem, não os resultados da criatura.
        int situationRoll = RANDOM.nextInt(3) + 1;
        String[] moveNames = { "GRUDAR", "BALANÇAR", "RECUAR" };
        addEvent("SITUAÇÃO // 1d3 da gosma = " + situationRoll
                + " — movimento: " + moveNames[situationRoll - 1] + ".");
        int move = situationRoll - 1;
        lastRollSummary = "1d3 da gosma = " + situationRoll + " → " + moveNames[situationRoll - 1];
        if (move == 0) {
            enemyGrab();
        } else if (move == 1) {
            lastDamageSummary = "A gosma se preparou; nenhum dano recebido neste turno.";
            gooBonusNextGrab = true;
            String result = "A gosma fica balançando, se preparando para se jogar contra você. "
                    + "O próximo movimento de agarrar terá +2 de bônus.";
            lastEnemyNarrative = result;
            setStory("INIMIGO // BALANÇAR", result);
            addEvent("INIMIGO // A gosma balança e prepara um avanço (+2 no próximo agarrão).");
        } else {
            lastDamageSummary = "A gosma recuou e recuperou 2 HP; nenhum dano recebido.";
            gooEnemyHp = Math.min(14, gooEnemyHp + 2);
            String result = "A gosma recua por um instante, se recompondo. Ela recupera **2 HP**.";
            lastEnemyNarrative = result;
            setStory("INIMIGO // RECUAR", result);
            addEvent("INIMIGO // A gosma recuou e recuperou 2 HP. HP atual: " + gooEnemyHp + "/14.");
        }
        if (!gooAttached) {
            defendingThisTurn = false;
            shieldDefendingThisTurn = false;
        }
    }

    private String mapEnemyDayBuffKey(String enemyId, int index,
            MapEnemyAbilityRules.DayBuffConfig buff) {
        return enemyId + "|" + index + "|" + buff.afterDay + "|" + buff.roomId
                + "|" + buff.chancePercent + "|" + buff.hpBonus + "|" + buff.damageBonus
                + "|" + buff.infectionBonusPercent;
    }

    static boolean shouldRollMapEnemyDayBuff(int progressionDay, int lastRollDay,
            boolean alreadyActive, int afterDay, int configuredRoomId, int currentRoomId) {
        return !alreadyActive && progressionDay >= Math.max(1, afterDay)
                && (configuredRoomId <= 0 || configuredRoomId == currentRoomId)
                && lastRollDay < progressionDay;
    }

    static boolean mapEnemyDayBuffChanceSucceeds(int roll, int chancePercent) {
        return roll >= 1 && roll <= 100 && roll <= Math.max(0, Math.min(100, chancePercent));
    }

    private void resolveEligibleMapEnemyDayBuffs(MapLayout.EnemyDefinition enemy) {
        if (enemy == null) return;
        List<MapEnemyAbilityRules.DayBuffConfig> buffs =
                MapEnemyAbilityRules.getDayBuffConfigs(mapEnemyDayBuffConfigs, enemy.id);
        int progressionDay = getProgressionDay();
        for (int index = 0; index < buffs.size(); index++) {
            MapEnemyAbilityRules.DayBuffConfig buff = buffs.get(index);
            String key = mapEnemyDayBuffKey(enemy.id, index, buff);
            if (!shouldRollMapEnemyDayBuff(progressionDay,
                    lastMapEnemyDayBuffRollDays.getOrDefault(key, 0),
                    activeMapEnemyDayBuffKeys.contains(key), buff.afterDay, buff.roomId, currentRoom))
                continue;
            lastMapEnemyDayBuffRollDays.put(key, progressionDay);
            int roll = RANDOM.nextInt(100) + 1;
            if (mapEnemyDayBuffChanceSucceeds(roll, buff.chancePercent)) {
                activeMapEnemyDayBuffKeys.add(key);
                addEvent("BUFF DIÁRIO // " + enemy.name + " recebeu um fortalecimento permanente "
                        + "após o dia " + buff.afterDay + " (rolagem " + roll + "/100): HP +"
                        + buff.hpBonus + ", dano +" + buff.damageBonus + ", infecção +"
                        + buff.infectionBonusPercent + "%. Os buffs anteriores permanecem acumulados.");
            } else {
                addEvent("BUFF DIÁRIO // " + enemy.name + " não recebeu o fortalecimento do dia "
                        + progressionDay + " (chance " + buff.chancePercent + "%, rolagem " + roll
                        + "). Poderá tentar novamente em outro dia, ao encontrá-lo na sala configurada.");
            }
        }
    }

    private int getActiveMapEnemyDayBuffTotal(String enemyId, String type) {
        if (enemyId == null || enemyId.isBlank()) return 0;
        List<MapEnemyAbilityRules.DayBuffConfig> buffs =
                MapEnemyAbilityRules.getDayBuffConfigs(mapEnemyDayBuffConfigs, enemyId);
        int total = 0;
        for (int index = 0; index < buffs.size(); index++) {
            MapEnemyAbilityRules.DayBuffConfig buff = buffs.get(index);
            if (!activeMapEnemyDayBuffKeys.contains(mapEnemyDayBuffKey(enemyId, index, buff)))
                continue;
            switch (type) {
                case "hp" -> total += buff.hpBonus;
                case "damage" -> total += buff.damageBonus;
                case "infection" -> total += buff.infectionBonusPercent;
                default -> { }
            }
        }
        return total;
    }

    private MapEnemyAbilityRules.AbilityConfig getCustomAbilityConfig(String enemyId, int abilityIndex) {
        return MapEnemyAbilityRules.getAbilityConfig(mapEnemyAbilityConfigs, enemyId, abilityIndex);
    }

    /**
     * HP mínimo é limite inferior (HP atual >= valor); HP máximo é limite superior
     * (HP atual <= valor). Um sufixo % usa o HP máximo correspondente como base.
     */
    private boolean matchesConfiguredHpLimit(String rawLimit, int currentHpValue,
            int maximumHpValue, boolean minimum) {
        if (rawLimit == null || rawLimit.isBlank()) return true;
        String value = rawLimit.trim().replace(',', '.');
        boolean percentage = value.endsWith("%");
        if (percentage) value = value.substring(0, value.length() - 1).trim();
        try {
            double parsed = Double.parseDouble(value);
            if (!Double.isFinite(parsed) || parsed < 0) return true;
            double threshold = percentage ? maximumHpValue * parsed / 100.0 : parsed;
            return minimum ? currentHpValue + 0.000001 >= threshold
                    : currentHpValue <= threshold + 0.000001;
        } catch (NumberFormatException ignored) {
            // Uma condição digitada incorretamente é ignorada para não travar o inimigo.
            return true;
        }
    }

    private boolean isCustomEnemyAbilityEligible(MapLayout.EnemyDefinition enemy, int abilityIndex) {
        MapEnemyAbilityRules.AbilityConfig config = getCustomAbilityConfig(enemy.id, abilityIndex);
        int uses = customEnemyAbilityUses.getOrDefault(abilityIndex, 0);
        int lastUsedTurn = customEnemyAbilityLastUsedTurn.getOrDefault(abilityIndex, -1);
        boolean cooldownReady = lastUsedTurn < 0
                || customEnemyTurnCounter - lastUsedTurn > Math.max(0, config.cooldownTurns);
        boolean usesRemain = config.usesPerFight <= 0 || uses < config.usesPerFight;
        return cooldownReady && usesRemain
                && matchesConfiguredHpLimit(config.minEnemyHp, gooEnemyHp, enemy.maxHp, true)
                && matchesConfiguredHpLimit(config.maxEnemyHp, gooEnemyHp, enemy.maxHp, false)
                && matchesConfiguredHpLimit(config.minPlayerHp, currentHp, getMaxHp(), true)
                && matchesConfiguredHpLimit(config.maxPlayerHp, currentHp, getMaxHp(), false);
    }

    /** Registra dano acumulado contra o inimigo enquanto o jogador está agarrado. */
    private String registerCustomEnemyGrabDamage(int damage) {
        if (!customEnemyGrabActive || combatOrigin != CombatOrigin.CUSTOM_PROFILE || damage <= 0
                || gooEnemyHp <= 0) return "";
        customEnemyGrabDamageTaken = Math.min(Integer.MAX_VALUE - damage,
                customEnemyGrabDamageTaken) + damage;
        MapEnemyAbilityRules.AbilityConfig config = getCustomAbilityConfig(
                activeEnemyProfileId, customEnemyGrabAbilityIndex);
        int requiredDamage = Math.max(1, config.grabReleaseDamage);
        if (customEnemyGrabDamageTaken >= requiredDamage) {
            customEnemyGrabActive = false;
            customEnemyGrabAbilityIndex = -1;
            String message = "Você causou dano suficiente (**" + customEnemyGrabDamageTaken
                    + "/" + requiredDamage + "**) e conseguiu se soltar!";
            addEvent("AGARRÃO // " + message);
            return "\n\n**AGARRÃO //** " + message;
        }
        return "\n\n**AGARRÃO //** Dano para se soltar: **" + customEnemyGrabDamageTaken
                + "/" + requiredDamage + "**.";
    }

    /** Mantém a habilidade de agarrão ativa e repete sua infecção a cada turno inimigo. */
    private void continueCustomEnemyGrab() {
        MapLayout.EnemyDefinition enemy = mapLayout().enemies.get(activeEnemyProfileId);
        if (enemy == null || customEnemyGrabAbilityIndex < 0
                || customEnemyGrabAbilityIndex >= enemy.abilities.size()) {
            customEnemyGrabActive = false;
            customEnemyGrabAbilityIndex = -1;
            defendingThisTurn = false;
            shieldDefendingThisTurn = false;
            updateSituationDisplay();
            return;
        }
        MapLayout.EnemyAbility ability = enemy.abilities.get(customEnemyGrabAbilityIndex);
        MapEnemyAbilityRules.AbilityConfig config = getCustomAbilityConfig(
                enemy.id, customEnemyGrabAbilityIndex);
        if (!config.grabEnabled) {
            customEnemyGrabActive = false;
            customEnemyGrabAbilityIndex = -1;
            customEnemyGrabDamageTaken = 0;
            configuredEnemyTurn();
            return;
        }

        int infection = Math.max(0, config.grabPerTurnInfection)
                + getActiveMapEnemyDayBuffTotal(enemy.id, "infection");
        if (defendingThisTurn) infection = (int) Math.ceil(infection / 2.0);
        String narrative = config.grabHeldText == null || config.grabHeldText.isBlank()
                ? enemy.name + " continua mantendo você agarrado, dificultando seus movimentos."
                : config.grabHeldText;
        if (infection > 0) {
            narrative += " Infecção neste turno: **+" + infection + "%**.";
            lastDamageSummary = enemy.name + " manteve o agarrão e causou +" + infection + "% de infecção.";
            pendingEnemyDeathEnding = ability.deathEnding;
            addEvent("AGARRÃO // " + enemy.name + " continuou prendendo o jogador; infecção: +"
                    + infection + "%.");
            applyInfectionGain(infection, enemy.name + " continuou mantendo o jogador agarrado.");
            if (gameOver || pendingStoryAction != null) return;
        } else {
            lastDamageSummary = enemy.name + " manteve o jogador agarrado; sem infecção adicional neste turno.";
            addEvent("AGARRÃO // " + enemy.name + " continuou mantendo o jogador agarrado.");
        }
        lastEnemyNarrative = narrative;
        setStory("INIMIGO // " + enemy.name.toUpperCase() + " // AGARRÃO", narrative);
        defendingThisTurn = false;
        shieldDefendingThisTurn = false;
        updateSituationDisplay();
    }

    private void configuredEnemyTurn() {
        MapLayout.EnemyDefinition enemy = mapLayout().enemies.get(activeEnemyProfileId);
        if (enemy == null || enemy.abilities.isEmpty()) {
            finishCustomCombat(false);
            return;
        }

        List<Integer> eligibleIndexes = new ArrayList<>();
        List<Integer> randomEligibleIndexes = new ArrayList<>();
        for (int index = 0; index < enemy.abilities.size(); index++) {
            if (isCustomEnemyAbilityEligible(enemy, index)) {
                eligibleIndexes.add(index);
                if (MapEnemyAbilityRules.isAbilityRandomEligible(
                        MapLayout.findGameMapFile(), enemy.id, index))
                    randomEligibleIndexes.add(index);
            }
        }
        if (eligibleIndexes.isEmpty()) {
            String result = enemy.name + " procura uma abertura, mas nenhuma habilidade está disponível neste turno."
                    + " As condições de HP, cooldown ou limite de usos podem estar impedindo as ações.";
            lastEnemyNarrative = result;
            lastDamageSummary = enemy.name + " não encontrou uma habilidade elegível (HP/cooldown/usos).";
            addEvent("INIMIGO // " + enemy.name + " não encontrou habilidade elegível: condições de HP, cooldown ou limite de usos.");
            setStory("INIMIGO // " + enemy.name.toUpperCase() + " // AGUARDANDO", result);
            defendingThisTurn = false;
            shieldDefendingThisTurn = false;
            updateSituationDisplay();
            return;
        }

        int forcedAbilityIndex = configuredEnemyForcedAbilityIndex;
        configuredEnemyForcedAbilityIndex = -1;
        int chosenIndex;
        if (forcedAbilityIndex >= 0 && forcedAbilityIndex < enemy.abilities.size()
                && eligibleIndexes.contains(forcedAbilityIndex)) {
            chosenIndex = forcedAbilityIndex;
            addEvent("INIMIGO // Sequência programada: " + enemy.name
                    + " deve usar " + enemy.abilities.get(chosenIndex).name + " neste turno.");
        } else {
            if (forcedAbilityIndex >= 0) {
                addEvent("INIMIGO // A habilidade programada não atende às condições de HP; outra habilidade elegível será escolhida.");
            }
            if (randomEligibleIndexes.isEmpty()) {
                String result = enemy.name + " não possui habilidades disponíveis para seleção aleatória; configure uma habilidade inicial ou marque alguma como aleatória.";
                lastEnemyNarrative = result;
                lastDamageSummary = "Nenhuma habilidade aleatória elegível.";
                addEvent("INIMIGO // " + result);
                setStory("INIMIGO // " + enemy.name.toUpperCase() + " // AGUARDANDO", result);
                defendingThisTurn = false;
                shieldDefendingThisTurn = false;
                updateSituationDisplay();
                return;
            }
            chosenIndex = randomEligibleIndexes.get(RANDOM.nextInt(randomEligibleIndexes.size()));
        }
        MapLayout.EnemyAbility ability = enemy.abilities.get(chosenIndex);
        MapEnemyAbilityRules.AbilityConfig config = getCustomAbilityConfig(enemy.id, chosenIndex);
        // A tentativa consome um uso e inicia o cooldown mesmo quando a chance da ação falha.
        customEnemyAbilityUses.merge(chosenIndex, 1, Integer::sum);
        customEnemyAbilityLastUsedTurn.put(chosenIndex, customEnemyTurnCounter);

        if (ability.chancePercent < 100 && RANDOM.nextInt(100) >= ability.chancePercent) {
            pendingEnemyDeathEnding = "";
            String failure = ability.failureDescription.isBlank()
                    ? enemy.name + " tenta " + ability.name + ", mas não consegue completar a ação."
                    : ability.failureDescription;
            if (configuredEnemyActionBonus > 0) {
                failure += " O bônus +" + configuredEnemyActionBonus
                        + " continua guardado para a próxima ação bem-sucedida.";
            }
            lastEnemyNarrative = failure;
            lastDamageSummary = enemy.name + " // " + ability.name + " falhou.";
            setStory("INIMIGO // " + enemy.name.toUpperCase() + " // FALHA", failure);
            addEvent("INIMIGO // " + enemy.name + " falhou ao usar " + ability.name + ".");
            defendingThisTurn = false;
            shieldDefendingThisTurn = false;
            updateSituationDisplay();
            return;
        }

        int damage = rollConfiguredEnemyDice(
                ability.damageDice, ability.damage, ability.name + " // dano");
        int healing = rollConfiguredEnemyDice(
                ability.healingDice, ability.healing, ability.name + " // cura");
        int infection = Math.max(0, ability.infection)
                + (config.grabEnabled ? Math.max(0, config.grabStartInfection) : 0);
        if (combatOrigin == CombatOrigin.CUSTOM_PROFILE) {
            damage += getActiveMapEnemyDayBuffTotal(enemy.id, "damage");
            infection += getActiveMapEnemyDayBuffTotal(enemy.id, "infection");
        }
        int nextActionBonus = configuredEnemyActionBonus;
        configuredEnemyActionBonus = 0;
        if (damage > 0) {
            damage += nextActionBonus;
        } else if (healing > 0) {
            healing += nextActionBonus;
        } else if (infection > 0) {
            infection += nextActionBonus;
        }
        if (defendingThisTurn) {
            damage = (int) Math.ceil(damage / 2.0);
            infection = (int) Math.ceil(infection / 2.0);
        }
        pendingEnemyDeathEnding = damage > 0 || infection > 0 ? ability.deathEnding : "";
        String narrative = config.grabEnabled && config.grabStartText != null
                && !config.grabStartText.isBlank()
                        ? config.grabStartText
                        : ability.narrative.isBlank()
                                ? enemy.name + " usa " + ability.name + "."
                                : ability.narrative;
        if (damage > 0) {
            narrative += " Você recebe **" + damage + " de dano**.";
            lastDamageSummary = enemy.name + " // " + ability.name + ": " + damage + " de dano.";
            addEvent("INIMIGO // " + enemy.name + " usou " + ability.name
                    + " e causou " + damage + " de dano.");
            receivePhysicalDamage(damage);
            if (gameOver) return;
        }
        if (infection > 0) {
            narrative += " Infecção: **+" + infection + "%**.";
            lastDamageSummary = enemy.name + " // " + ability.name + ": +" + infection + "% de infecção.";
            addEvent("INIMIGO // " + enemy.name + " usou " + ability.name
                    + " e causou " + infection + "% de infecção.");
            applyInfectionGain(infection, enemy.name + " usou " + ability.name + ".");
            if (gameOver || pendingStoryAction != null) return;
        }
        if (healing > 0) {
            gooEnemyHp = Math.min(getCombatEnemyMaxHp(), gooEnemyHp + healing);
            narrative += " " + enemy.name + " recupera **" + healing + " HP**.";
            addEvent("INIMIGO // " + enemy.name + " recuperou " + healing
                    + " HP ao usar " + ability.name + ".");
        }
        if (nextActionBonus > 0) {
            narrative += " O bônus pendente +" + nextActionBonus + " foi aplicado.";
        }
        if (ability.nextActionBonus > 0) {
            configuredEnemyActionBonus = clamp(
                    configuredEnemyActionBonus + ability.nextActionBonus, 0, 999);
            narrative += " Prepara +" + ability.nextActionBonus + " para a próxima ação.";
            addEvent("INIMIGO // " + enemy.name + " preparou bônus +"
                    + ability.nextActionBonus + " para a próxima ação.");
        }

        boolean attackWasDefended = defendingThisTurn
                && MapEnemyAbilityRules.isAbilityDefendible(
                        mapEnemyDefendibleRules, enemy.id, chosenIndex);
        String debuffNarrative = applyEnemyPlayerDebuff(ability, attackWasDefended);
        if (!debuffNarrative.isEmpty()) narrative += " " + debuffNarrative;

        if (config.grabEnabled) {
            customEnemyGrabActive = true;
            customEnemyGrabAbilityIndex = chosenIndex;
            customEnemyGrabDamageTaken = 0;
            if (config.grabPerTurnInfection > 0 && !ability.deathEnding.isBlank()) {
                pendingEnemyDeathEnding = ability.deathEnding;
            }
            int requiredDamage = Math.max(1, config.grabReleaseDamage);
            narrative += " **AGARRÃO:** você precisará causar pelo menos **" + requiredDamage
                    + " de dano** à criatura para se soltar.";
            addEvent("AGARRÃO // " + enemy.name + " agarrou o jogador. Dano necessário para escapar: "
                    + requiredDamage + ".");
        }

        int nextAbilityIndex = MapEnemyAbilityRules.getNextAbilityIndex(
                mapEnemyNextAbilityRules, enemy.id, chosenIndex);
        if (nextAbilityIndex >= 0 && nextAbilityIndex < enemy.abilities.size()) {
            configuredEnemyForcedAbilityIndex = nextAbilityIndex;
            String nextAbilityName = enemy.abilities.get(nextAbilityIndex).name;
            narrative += " **Próximo turno:** a criatura se prepara para usar "
                    + nextAbilityName + ".";
            addEvent("INIMIGO // " + enemy.name + " usará " + nextAbilityName
                    + " obrigatoriamente no próximo turno.");
        }
        lastEnemyNarrative = narrative;
        setStory("INIMIGO // " + enemy.name.toUpperCase() + " // " + ability.name.toUpperCase(), narrative);
        defendingThisTurn = false;
        shieldDefendingThisTurn = false;
        updateSituationDisplay();
    }

    private String applyEnemyPlayerDebuff(MapLayout.EnemyAbility ability, boolean blockedByDefense) {
        if (ability.playerDebuffAmount < 1 || ability.playerDebuffTurns < 1
                || ability.debuffStatuses.isEmpty() && ability.debuffSkills.isEmpty()) {
            return "";
        }
        if (blockedByDefense) {
            StringBuilder blockedTargets = new StringBuilder();
            if (!ability.debuffStatuses.isEmpty()) {
                blockedTargets.append(String.join(", ", ability.debuffStatuses));
            }
            if (!ability.debuffSkills.isEmpty()) {
                if (blockedTargets.length() > 0) blockedTargets.append("; ");
                blockedTargets.append(String.join(", ", ability.debuffSkills));
            }
            addEvent("DEBUFF // Defesa bem-sucedida bloqueou os efeitos negativos: "
                    + blockedTargets + ".");
            return "Como você defendeu um ataque defensível, os debuffs foram bloqueados.";
        }
        playerDebuffedStatuses.addAll(ability.debuffStatuses);
        playerDebuffedSkills.addAll(ability.debuffSkills);
        activePlayerDebuffAmount = Math.max(activePlayerDebuffAmount, ability.playerDebuffAmount);
        playerDebuffTurnsRemaining = Math.max(playerDebuffTurnsRemaining, ability.playerDebuffTurns);
        playerDebuffAppliedThisEnemyTurn = true;
        StringBuilder targets = new StringBuilder();
        if (!ability.debuffStatuses.isEmpty()) {
            targets.append(String.join(", ", ability.debuffStatuses));
        }
        if (!ability.debuffSkills.isEmpty()) {
            if (targets.length() > 0)
                targets.append("; ");
            targets.append(String.join(", ", ability.debuffSkills));
        }
        String message = "Debuff aplicado: " + targets + " -" + activePlayerDebuffAmount
                + " por " + playerDebuffTurnsRemaining + " turno(s).";
        addEvent("DEBUFF // " + message);
        refreshSkillSheet();
        return message;
    }

    private void advancePlayerDebuffRound() {
        if (playerDebuffAppliedThisEnemyTurn) {
            playerDebuffAppliedThisEnemyTurn = false;
            return;
        }
        if (playerDebuffTurnsRemaining <= 0)
            return;
        playerDebuffTurnsRemaining--;
        if (playerDebuffTurnsRemaining == 0) {
            clearPlayerDebuff();
            addEvent("DEBUFF // Os efeitos temporários no jogador terminaram.");
        } else {
            addEvent("DEBUFF // Restam " + playerDebuffTurnsRemaining + " turno(s).");
        }
        refreshSkillSheet();
    }

    private int rollConfiguredEnemyDice(String notation, int fallback, String actionName) {
        if (notation == null || notation.isBlank())
            return Math.max(0, fallback);
        Matcher matcher = ENEMY_DICE.matcher(notation.trim());
        if (!matcher.matches())
            return Math.max(0, fallback);
        if (matcher.group(1) != null) {
            int fixedValue = Integer.parseInt(matcher.group(1));
            addEvent("DADO // " + actionName + ": valor fixo " + fixedValue + ".");
            return fixedValue;
        }
        int diceCount = Integer.parseInt(matcher.group(2));
        int sides = Integer.parseInt(matcher.group(3));
        int modifier = matcher.group(4) == null ? 0 : Integer.parseInt(matcher.group(4));
        int total = modifier;
        for (int die = 0; die < diceCount; die++) {
            total += RANDOM.nextInt(sides) + 1;
        }
        addEvent("DADO // " + actionName + ": " + notation + " = " + total + ".");
        return Math.max(0, total);
    }

    /** +1 no dado a cada 5 HP perdidos pelo Knight (28 HP iniciais). */
    private int getKnightWoundDiceBonus() {
        if (!isKnightCombat())
            return 0;
        int lostHp = Math.max(0, 28 - Math.min(28, gooEnemyHp));
        return lostHp / 5;
    }

    private void enemyKnightTurn() {
        if (knightGrabbed) {
            int infectionBefore = currentInfection;
            int infection = 15;
            applyInfectionGain(infection,
                    "O Knight Latex continua agarrando você e espalha mais látex pelo seu corpo (**+15% de infecção**).");
            knightLastGrabInfection = Math.max(0, currentInfection - infectionBefore);
            lastDamageSummary = "Knight Latex agarrando: +" + knightLastGrabInfection + "% de infecção neste turno.";
            lastEnemyNarrative = "O Knight Latex mantém os braços ao redor do seu corpo, espalhando mais látex.";
            setStory("KNIGHT LATEX // AGARRADO", lastEnemyNarrative);
            updateSituationDisplay();
            if (!gameOver)
                checkKnightGrabRelease();
            defendingThisTurn = false;
            shieldDefendingThisTurn = false;
            return;
        }

        int chargeBonus = knightChargeBonus;
        boolean intelligenceAForcesGrab = chargeBonus > 0;
        boolean infectionFocus = currentHp * 2L < getMaxHp();
        int move = intelligenceAForcesGrab ? 2 : RANDOM.nextInt(5) + 1;
        if (infectionFocus) {
            move = chargeBonus > 0 || RANDOM.nextBoolean() ? 2 : 4;
            addEvent(
                    "KNIGHT LATEX // O jogador está abaixo de 50% de HP; a criatura prioriza agarrar ou lançar látex para infectar, evitando ataques físicos.");
        } else if (intelligenceAForcesGrab) {
            addEvent(
                    "KNIGHT LATEX // INTELIGÊNCIA A: após preparar o avanço, escolheu AGARRAR para aproveitar o bônus.");
        }
        int woundBonus = getKnightWoundDiceBonus();
        int totalDiceBonus = chargeBonus + woundBonus;
        knightChargeBonus = 0;
        if (woundBonus > 0) {
            addEvent("KNIGHT LATEX // Ferimentos: perdeu " + (28 - gooEnemyHp)
                    + " HP e recebe +" + woundBonus + " no dado.");
        }
        switch (move) {
            case 1: {
                knightChargeBonus = 2;
                lastEnemyNarrative = "A criatura começa a se preparar para avançar contra você, reunindo força para tentar te agarrar no próximo movimento. O agarrão receberá mais 2 de bônus no dado."
                        + (woundBonus > 0
                                ? " Seus ferimentos também deixam seus movimentos mais agressivos (+" + woundBonus
                                        + ")."
                                : "");
                setStory("KNIGHT LATEX // CAVALAR", lastEnemyNarrative);
                addEvent("KNIGHT LATEX // Cavalar: prepara um AGARRAR no próximo turno (+2 no dado).");
                break;
            }
            case 2: {
                if (defendingThisTurn && shieldDefendingThisTurn && hasUsableEquippedShield()) {
                    resolveKnightGrabParry();
                    return;
                }
                int grabDie = rollDieWithoutCondenado(20, "rolagem de agarrão do Knight Latex");
                int grabTotal = grabDie + totalDiceBonus;
                boolean grabSuccess = grabTotal >= 9;
                knightChargeBonus = 0;
                if (grabSuccess) {
                    knightGrabbed = true;
                    knightGrabDamage = 0;
                    knightLastGrabInfection = 15;
                    lastEnemyNarrative = "A criatura consegue te agarrar, você sente o latex se espalhando, tente dar dano nela para se soltar";
                    setStory("KNIGHT LATEX // AGARRAR", lastEnemyNarrative);
                    addEvent("KNIGHT LATEX // Agarrar: 1d20 (" + grabDie + ")"
                            + (chargeBonus != 0 ? " + Cavalar (" + chargeBonus + ")" : "")
                            + (woundBonus != 0 ? " + Ferimentos (" + woundBonus + ")" : "")
                            + " = **" + grabTotal + "**. Mínimo: **9**. Sucesso.");
                    int infectionBefore = currentInfection;
                    applyInfectionGain(15,
                            "O primeiro agarro do Knight Latex espalha **15% de infecção** imediatamente.");
                    knightLastGrabInfection = Math.max(0, currentInfection - infectionBefore);
                    lastDamageSummary = "Knight Latex agarrou você e infectou +" + knightLastGrabInfection
                            + "% neste turno.";
                    updateSituationDisplay();
                } else {
                    knightLastGrabInfection = 0;
                    lastEnemyNarrative = "A criatura tenta envolver você em um agarro, mas não consegue firmar os braços ao seu redor.";
                    setStory("KNIGHT LATEX // AGARRAR // FALHA", lastEnemyNarrative);
                    addEvent("KNIGHT LATEX // Agarrar: 1d20 (" + grabDie + ")"
                            + (chargeBonus != 0 ? " + Cavalar (" + chargeBonus + ")" : "")
                            + (woundBonus != 0 ? " + Ferimentos (" + woundBonus + ")" : "")
                            + " = **" + grabTotal + "**. Mínimo: **9**. Falha.");
                }
                break;
            }
            case 3: {
                int die = rollDieWithoutCondenado(4, "dano do ataque físico do Knight Latex");
                int damage = die;
                if (defendingThisTurn)
                    damage = (int) Math.ceil(damage / 2.0);
                lastEnemyNarrative = "A criatura usa suas garras e ataca você, tentando o derrubar. Você recebe **"
                        + damage + " de dano**.";
                setStory("KNIGHT LATEX // ARRANHAR", lastEnemyNarrative);
                addEvent("KNIGHT LATEX // Arranhar: 1d4 (" + die + ")"
                        + (defendingThisTurn ? ", reduzido pela defesa" : "")
                        + " = **" + damage + " de dano**. Bônus de ferimentos não aumenta mais o dano físico.");
                receivePhysicalDamage(damage);
                break;
            }
            case 4: {
                knightChargeBonus = chargeBonus;
                int die = rollDieWithoutCondenado(20, "teste de acerto do ataque de látex do Knight Latex");
                int total = die + totalDiceBonus;
                boolean hit = total >= 7; // 70% de chance base, escalando com os ferimentos.
                lastEnemyNarrative = hit
                        ? "O Knight Latex taca uma bola de látex em você, que se espalha pelo seu corpo. Sua precisão e agilidade ficam prejudicadas."
                        : "O Knight Latex taca uma bola de látex, mas ela passa raspando e acerta a parede.";
                setStory("KNIGHT LATEX // TACAR LÁTEX", lastEnemyNarrative);
                addEvent("KNIGHT LATEX // Tacar latex: 1d20 (" + die + ")"
                        + (chargeBonus != 0 ? " + Cavalar (" + chargeBonus + ")" : "")
                        + (woundBonus != 0 ? " + Ferimentos (" + woundBonus + ")" : "")
                        + " = **" + total + "**. Mínimo: **7**. " + (hit ? "Acertou." : "Errou."));
                if (hit) {
                    applyInfectionGain(defendingThisTurn ? 4 : 8,
                            "A bola de látex acertou você e aumentou a infecção.");
                    knightPrecisionAgilityPenalty = true;
                    addEvent(
                            "KNIGHT LATEX // Penalidade aplicada: -1 em ações de precisão e agilidade durante esta luta.");
                }
                break;
            }
            default: {
                int die = rollDieWithoutCondenado(20, "teste do grito do Knight Latex");
                int total = die + totalDiceBonus;
                boolean success = total >= 14;
                lastEnemyNarrative = success
                        ? "A criatura imita o som de um grito alto, deixando você atordoado por 1 turno."
                        : "A criatura tenta imitar um grito alto, mas o som não parece forte o bastante para te atordoar.";
                setStory("KNIGHT LATEX // GRITAR", lastEnemyNarrative);
                addEvent("KNIGHT LATEX // Gritar: 1d20 (" + die + ")"
                        + (chargeBonus != 0 ? " + Cavalar (" + chargeBonus + ")" : "")
                        + (woundBonus != 0 ? " + Ferimentos (" + woundBonus + ")" : "")
                        + " = **" + total + "**. Mínimo: **14**. "
                        + (success ? "Sucesso: stun por 1 turno." : "Falha."));
                if (success)
                    knightStunTurns = 1;
                break;
            }
        }
        if (gameOver)
            return;
        defendingThisTurn = false;
        shieldDefendingThisTurn = false;
    }

    private void resolveKnightGrabParry() {
        knightChargeBonus = 0;
        int physicalAbsorbed = 1;
        int infectionImpact = 10;
        int infectionAbsorbed;
        int infectionSpill;
        boolean shieldBroken = false;
        boolean shieldSaturated = false;
        String shieldName = equippedShield;
        String breakDescription = "";

        if ("Escudo aprimorado".equals(shieldName)) {
            improvedShieldPhysicalDamageTaken = Math.min(IRON_SHIELD_PHYSICAL_CAPACITY,
                    improvedShieldPhysicalDamageTaken + physicalAbsorbed);
            int infectionCapacity = Math.max(0,
                    IRON_SHIELD_INFECTION_CAPACITY - improvedShieldInfectionAbsorbed);
            infectionAbsorbed = Math.min(infectionImpact, infectionCapacity);
            improvedShieldInfectionAbsorbed += infectionAbsorbed;
            infectionSpill = infectionImpact - infectionAbsorbed;
            if (improvedShieldPhysicalDamageTaken >= IRON_SHIELD_PHYSICAL_CAPACITY) {
                shieldBroken = true;
                breakDescription = "As placas de ferro do seu escudo se soltam totalmente danificadas, enquanto a parte de papelão que estava dentro dele está destruída. Você o joga para longe, já que está sem utilidade.";
                removeItem("Escudo aprimorado", 1);
                improvedShieldPhysicalDamageTaken = 0;
                improvedShieldInfectionAbsorbed = 0;
            } else if (improvedShieldInfectionAbsorbed >= IRON_SHIELD_INFECTION_CAPACITY) {
                shieldSaturated = true;
                breakDescription = "Seu escudo está cheio de látex, você o deixa de canto para retirar o látex depois, pois o material dele é bem valioso para jogar fora.";
            }
            addEvent("EQUIPAMENTO // Escudo de ferro recebeu **1 de dano físico** ("
                    + improvedShieldPhysicalDamageTaken + "/" + IRON_SHIELD_PHYSICAL_CAPACITY
                    + ") durante o PARRY.");
            addEvent("EQUIPAMENTO // Escudo de ferro absorveu **" + infectionAbsorbed
                    + "% de infecção** (" + improvedShieldInfectionAbsorbed + "/"
                    + IRON_SHIELD_INFECTION_CAPACITY + ").");
        } else {
            int physicalRoom = Math.max(0,
                    CARDBOARD_SHIELD_PHYSICAL_CAPACITY - shieldPhysicalDamageAbsorbed);
            physicalAbsorbed = Math.min(1, physicalRoom);
            shieldPhysicalDamageAbsorbed += physicalAbsorbed;
            int infectionCapacity = Math.max(0,
                    CARDBOARD_SHIELD_INFECTION_CAPACITY - shieldInfectionAbsorbed);
            infectionAbsorbed = Math.min(infectionImpact, infectionCapacity);
            shieldInfectionAbsorbed += infectionAbsorbed;
            infectionSpill = infectionImpact - infectionAbsorbed;
            if (shieldPhysicalDamageAbsorbed >= CARDBOARD_SHIELD_PHYSICAL_CAPACITY
                    || shieldInfectionAbsorbed >= CARDBOARD_SHIELD_INFECTION_CAPACITY) {
                shieldBroken = true;
                breakDescription = "O escudo de papelão não resiste ao impacto e se quebra.";
                cardboardShieldActive = false;
                removeItem("Escudo de papelão", 1);
            }
            addEvent("EQUIPAMENTO // Escudo de papelão recebeu **" + physicalAbsorbed
                    + " de dano físico** (" + shieldPhysicalDamageAbsorbed + "/"
                    + CARDBOARD_SHIELD_PHYSICAL_CAPACITY + ") durante o PARRY.");
            addEvent("EQUIPAMENTO // Escudo de papelão absorveu **" + infectionAbsorbed
                    + "% de infecção** (" + shieldInfectionAbsorbed + "/"
                    + CARDBOARD_SHIELD_INFECTION_CAPACITY + ").");
        }

        // O ataque foi aparado; qualquer infecção além da capacidade do escudo
        // ainda alcança o jogador.
        shieldDefendingThisTurn = false;
        defendingThisTurn = false;
        if (infectionSpill > 0) {
            applyInfectionGain(infectionSpill,
                    "O impacto do PARRY ultrapassou a proteção restante do escudo e parte do látex atingiu você.");
        }
        if (gameOver)
            return;

        lastEnemyNarrative = "PARRY! Você ergue o escudo no momento em que o Knight Latex tenta agarrar você. "
                + "O impacto é desviado e a criatura recua, sem conseguir completar o agarrão. "
                + "O escudo absorveu " + physicalAbsorbed + " de dano físico e " + infectionAbsorbed + "% de infecção.";
        if (shieldBroken) {
            lastEnemyNarrative += " " + breakDescription;
            equipmentBreakNeedsAcknowledgement = true;
            pendingStoryAction = this::finishEnemyTurn;
        } else if (shieldSaturated) {
            lastEnemyNarrative += " " + breakDescription
                    + " O escudo permanece no inventário, mas não pode ser usado até que o látex seja removido na base.";
            equipmentBreakNeedsAcknowledgement = true;
            pendingStoryAction = this::finishEnemyTurn;
        }
        setStory("KNIGHT LATEX // PARRY", lastEnemyNarrative);
        addEvent("KNIGHT LATEX // PARRY! O agarrão foi interrompido pelo escudo e o Knight recuou.");
        updateStatusDisplay();
        updateSituationDisplay();
        refreshEquipmentPanel();
    }

    private void checkKnightGrabRelease() {
        if (knightGrabbed && knightGrabDamage >= 8) {
            knightGrabbed = false;
            knightGrabDamage = 0;
            knightLastGrabInfection = 0;
            lastEnemyNarrative = "O Knight acaba se afastando pela própria segurança dele, te deixando com bastante látex entre o corpo.\n\nDano causado no ataque que rompeu o agarro: **"
                    + lastDamageSummary + "**";
            appendStorySection("KNIGHT LATEX // AGARRO ROMPIDO", lastEnemyNarrative);
            addEvent(
                    "COMBATE // Você causou 8 de dano ao Knight Latex e se soltou do agarro. A criatura recuou para se proteger.");
            updateSituationDisplay();
        }
    }

    private void enemyGrab() {
        if (gooAttached || gooAttachedToFoot) {
            gooAttached = true;
            String result = "A gosma continua grudada no seu "
                    + (gooAttachedToFoot ? "pé" : "braço")
                    + " e não consegue se lançar novamente.";
            lastEnemyNarrative = result;
            setStory("INIMIGO // GOSMA GRUDADA", result);
            addEvent(result);
            return;
        }
        int dexterity = getStatModifier("Destreza");
        int acrobatics = getSkillValue("Acrobacia");
        int die = rollDie(20);
        int total = die + dexterity + acrobatics;
        int difficulty = 12;
        // O balanço anterior concede +2 à gosma, tornando a esquiva mais difícil.
        if (gooBonusNextGrab) {
            difficulty += 2;
            gooBonusNextGrab = false;
        }
        addEvent("TESTE DE ESQUIVA // 1d20 (" + die + ") + modificador de Destreza (" + formatSigned(dexterity)
                + ") + Acrobacia (" + acrobatics + ") = **" + total
                + "**. Necessário: **" + difficulty + "**.");
        if (total >= difficulty) {
            String result = "A gosma se lança em sua direção, mas você consegue se esquivar no último instante.";
            lastEnemyNarrative = result;
            setStory("INIMIGO // GRUDAR", result);
            addEvent(result);
        } else {
            gooAttached = true;
            gooAttachedToFoot = false;
            gooAttachedThisTurn = false;
            gooDamageSinceAttachment = 0;
            String location = "mão";
            String result = "A gosma se lança contra você e consegue grudar em sua " + location
                    + ". Ela começa a se espalhar rapidamente!";
            lastEnemyNarrative = result + "\n\nInfecção recebida: **" + (defendingThisTurn ? 5 : 10) + "%** por turno.";
            setStory("INIMIGO // GRUDAR",
                    result + "\n\nInfecção recebida: **" + (defendingThisTurn ? 5 : 10) + "%** por turno.");
            lastDamageSummary = "A gosma grudou em você; pode causar **10%** de infecção por turno.";
            addEvent(result);
        }
    }

    private void checkAttachedGooRelease() {
        if (!gooAttached) {
            return;
        }
        if (gooDamageSinceAttachment >= 5) {
            gooAttached = false;
            gooAttachedThisTurn = false;
            defendingThisTurn = false;
            String location = gooAttachedToFoot ? "pé" : "braço";
            gooAttachedToFoot = false;
            String result = "Depois de causar 5 ou mais de dano à gosma, ela finalmente se solta do seu "
                    + location + " e cai no chão.\n\nDano causado no ataque que a fez se soltar: **"
                    + lastDamageSummary + "**.";
            appendStorySection("A GOSMA SE SOLTOU", result);
            addEvent("COMBATE // A gosma foi removida após sofrer 5 de dano.");
        }
    }

    private void defeatGooEnemy() {
        if (isCustomCombat()) {
            finishCustomCombat(false);
            return;
        }
        if (isKnightCombat()) {
            defeatKnightLatex();
            return;
        }
        inCombat = false;
        resetCombatAttackCostEscalation();
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        robotTurnPending = false;
        combatInputLocked = false;
        if (combatDelayTimer != null)
            combatDelayTimer.stop();
        if (combatOrigin == CombatOrigin.INITIAL_DUCT
                || combatOrigin == CombatOrigin.SECOND_ROOM_CHASE) {
            gooEnemyDefeated = true;
        }
        if (combatOrigin != CombatOrigin.SECOND_ROOM_CHASE) {
            floorGooPresent = true;
        }
        gooAttached = false;
        gooAttachedToFoot = false;
        gooAttachedThisTurn = false;
        String result = "A gosma perde a forma e simplesmente se dissolve no chão, deixando "
                + "apenas uma mancha branca e viscosa.";
        result += rollCreatureLootDrop("Gosma", 25, 3, 1);
        setStory("COMBATE // VITÓRIA", result);
        addEvent("COMBATE // Gosma derrotada. A criatura se dissolveu no chão.");
        lastDamageSummary = "Gosma derrotada; a criatura se dissolveu no chão.";
        rebuildRoomOptions();
    }

    private void defeatKnightLatex() {
        if (isCustomCombat()) {
            finishCustomCombat(false);
            return;
        }
        inCombat = false;
        resetCombatAttackCostEscalation();
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        robotTurnPending = false;
        exhaustionCheckPending = false;
        combatInputLocked = false;
        if (combatDelayTimer != null)
            combatDelayTimer.stop();
        knightDefeated = true;
        knightSkillUpgradePending = !knightSkillUpgradeUsed;
        knightEncounterStarted = false;
        knightBypassedAwaitingEntry = false;
        knightWaitingAtRoom2 = false;
        knightGrabbed = false;
        knightGrabDamage = 0;
        knightStunTurns = 0;
        gooAttached = false;
        gooAttachedToFoot = false;
        gooAttachedThisTurn = false;
        enterThirdRoomAfterKnight();
        String result = "Você consegue derrubar a criatura, ela se dissolve e a sua massa entra em um duto na parede e foge de você, a sua frente agora tem uma laranjeira, talvez isso possa te ajudar a não passar fome nesse lugar... E por fim, atrás da arvore você vê algumas caixas, talvez tenha algo bom lá tambem?";
        result += rollCreatureLootDrop("Knight Latex", 50, 4, 2);
        result += grantKnightVictoryBonus();
        setStory("SALA 03 // APÓS O COMBATE", result);
        addEvent("COMBATE // Knight Latex derrotado. A massa escapou por um duto e você avançou para a terceira sala.");
        lastDamageSummary = "Knight Latex derrotado. Acesso à sala 03 liberado.";
        rebuildRoomOptions();
    }

    /**
     * A gosma deixa cair objetos que engoliu. Quantidades empilháveis são reduzidas
     * pela metade; o Knight pode deixar até dois tipos/itens no mesmo combate.
     */
    private String rollCreatureLootDrop(String creatureName, int baseChance, int luckMultiplier,
            int maximumDrops) {
        int luck = getStatModifier("Sorte");
        int chance = clamp(baseChance + luck * luckMultiplier, 0, 100);
        if (!rollPercentage(chance, "chance de loot da criatura " + creatureName)) {
            addEvent("LOOT // " + creatureName + " não deixou nenhum item ao morrer.");
            return "\n\nA criatura não deixou nada aproveitável entre o que havia consumido.";
        }

        List<String> weightedItems = new ArrayList<>(List.of(
                "Papéis", "Papéis", "Papéis", "Papéis", "Papéis", "Papéis",
                "Papelão", "Papelão", "Papelão", "Papelão", "Papelão",
                "Pedaços de tecido", "Pedaços de tecido", "Pedaços de tecido", "Pedaços de tecido",
                "Cacos de plástico", "Cacos de plástico", "Cacos de plástico",
                "Pano limpo", "Pano limpo", "Pano limpo",
                "Grampos de metal", "Grampos de metal",
                "Garrafa de álcool 200g", "Garrafa de álcool 200g",
                "Placa de ferro", "Pedaço de metal"));
        int drops = maximumDrops <= 1 ? 1 : randomBetween(1, maximumDrops);
        List<String> found = new ArrayList<>();
        for (int index = 0; index < drops && !weightedItems.isEmpty(); index++) {
            String item = weightedItems.remove(RANDOM.nextInt(weightedItems.size()));
            // Outros exemplares do mesmo tipo saem da tabela para evitar duas cópias do
            // mesmo tipo.
            weightedItems.removeIf(item::equals);
            int originalAmount;
            switch (item) {
                case "Papéis":
                    originalAmount = randomBetween(1, 8);
                    break;
                case "Papelão":
                    originalAmount = randomBetween(2, 8);
                    break;
                case "Pedaços de tecido":
                    originalAmount = randomBetween(2, 6);
                    break;
                case "Cacos de plástico":
                    originalAmount = randomBetween(2, 4);
                    break;
                case "Pano limpo":
                    originalAmount = randomBetween(1, 2);
                    break;
                case "Grampos de metal":
                    originalAmount = randomBetween(2, 6);
                    break;
                case "Garrafa de álcool 200g":
                    originalAmount = randomBetween(200, 300);
                    break;
                default:
                    originalAmount = 1;
                    break;
            }
            int amount = "Garrafa de álcool 200g".equals(item)
                    ? originalAmount
                    : originalAmount > 1 ? Math.max(1, originalAmount / 2) : 1;
            addItem(item, amount);
            found.add("Garrafa de álcool 200g".equals(item)
                    ? "Álcool: " + amount + "ml"
                    : item + (amount > 1 ? " x" + amount : ""));
        }
        addEvent("LOOT // " + creatureName + " deixou: " + String.join(", ", found)
                + ". Chance considerada: " + chance + "% (base " + baseChance + "% + Sorte "
                + formatSigned(luck) + " × " + luckMultiplier
                + "). Quantidades empilháveis reduzidas à metade, exceto o álcool (200–300ml).");
        return "\n\n**LOOT RECUPERADO:**\n" + String.join("\n", found.stream()
                .map(item -> "- **" + item + "**").toList());
    }

    private void showCombatNotice(String title, String message) {
        setStory(title, message);
        addEvent(message);
        rebuildRoomOptions();
    }

    private boolean spendEnergy(int amount, String reason) {
        // É necessário que reste pelo menos 1 ponto após a ação.
        if (amount < 0 || currentEnergy <= amount) {
            String message = "Você não tem energia suficiente para " + reason + ". "
                    + "É necessário possuir mais de " + amount
                    + " de energia; energia disponível: " + currentEnergy + ".";
            setStory("ENERGIA INSUFICIENTE", message);
            addEvent(message);
            rebuildRoomOptions();
            return false;
        }
        currentEnergy -= amount;
        updateStatusDisplay();
        addEvent("STATUS // -" + amount + " de energia: " + reason + ".");
        if (inCombat && currentEnergy <= 0) {
            triggerEnergyGameOver();
            return false;
        }
        return true;
    }

    private int rollDie(int sides) {
        int safeSides = Math.max(1, sides);
        int raw = RANDOM.nextInt(safeSides) + 1;
        int modifier = getCondenadoPenalty(safeSides);
        int total = raw + modifier;
        lastDieSides = safeSides;
        lastDieResult = total;
        String penalty = modifier == 0 ? ""
                : " " + modifier + " (Condenado; "
                        + (safeSides >= 20 ? "d20 ou maior" : "dado menor que d20")
                        + ") = " + total;
        lastRollSummary = "1d" + safeSides + " = " + raw
                + (modifier == 0 ? "" : " (Condenado " + modifier + ")")
                + " → " + total;
        addEvent("DADO // 1d" + safeSides + " = " + raw + penalty + ".");
        updateSituationDisplay();
        return total;
    }

    /**
     * Rola um dado sem Condenado quando um resultado menor reduziria dano,
     * perda de recursos ou a eficácia de uma criatura. Isso impede que o trauma
     * transforme uma consequência negativa em benefício para o jogador.
     */
    private int rollDieWithoutCondenado(int sides, String reason) {
        int safeSides = Math.max(1, sides);
        int result = RANDOM.nextInt(safeSides) + 1;
        lastDieSides = safeSides;
        lastDieResult = result;
        lastRollSummary = "1d" + safeSides + " = " + result + " (sem Condenado: " + reason + ")";
        addEvent("DADO // 1d" + safeSides + " = " + result
                + ". Condenado não se aplica: " + reason + ".");
        updateSituationDisplay();
        return result;
    }

    /**
     * Confirmação de Persistente desenhada no mesmo terminal verde/preto do RPG.
     */
    private boolean showPersistentRerollPrompt(String testName) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner);
        dialog.setUndecorated(true);
        dialog.setModalityType(Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(10, 12));
        root.setBackground(TERMINAL_BLACK);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(TERMINAL_GREEN, 2),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));

        JLabel title = sectionHeading("> CARACTERÍSTICA // PERSISTENTE");
        title.setFont(rpgFont(15, Font.BOLD));
        root.add(title, BorderLayout.NORTH);

        JTextArea message = new JTextArea("Você falhou em \"" + testName + "\".\n\n"
                + "Deseja gastar seu único uso de Persistente para rolar o dado novamente?");
        message.setEditable(false);
        message.setFocusable(false);
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        message.setOpaque(false);
        message.setForeground(TERMINAL_GREEN);
        message.setFont(rpgFont(12, Font.PLAIN));
        message.setBorder(BorderFactory.createEmptyBorder(5, 2, 5, 2));
        root.add(message, BorderLayout.CENTER);

        boolean[] accepted = { false };
        JPanel actions = new JPanel(new GridLayout(1, 2, 10, 0));
        actions.setOpaque(false);
        JButton yes = createButton("> SIM // REPETIR DADO", 11);
        JButton no = createButton("> NÃO // MANTER RESULTADO", 11);
        yes.addActionListener(event -> {
            accepted[0] = true;
            dialog.dispose();
        });
        no.addActionListener(event -> dialog.dispose());
        actions.add(yes);
        actions.add(no);
        root.add(actions, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setSize(520, 230);
        dialog.setLocationRelativeTo(owner == null ? this : owner);
        dialog.getRootPane().setDefaultButton(yes);
        dialog.setVisible(true);
        return accepted[0];
    }

    /**
     * Oferece o único rerrolamento de Persistente quando um teste de evento falha
     * fora de combate.
     */
    private int maybeUsePersistentReroll(int dieSides, int bonus, int minimumSuccess,
            int currentTotal, String testName) {
        if (currentTotal >= minimumSuccess || !persistentRerollAvailable
                || !hasCharacteristic("Persistente") || inCombat || gameOver
                || GraphicsEnvironment.isHeadless()) {
            return currentTotal;
        }

        if (!showPersistentRerollPrompt(testName)) {
            return currentTotal;
        }

        persistentRerollAvailable = false;
        addEvent("CARACTERÍSTICA // Persistente: você escolheu repetir o dado após falhar em "
                + testName + ". Uso consumido até o próximo descanso.");
        int newDie = rollDie(dieSides);
        int newTotal = newDie + bonus;
        addEvent("PERSISTENTE // Nova tentativa: 1d" + dieSides + " (" + newDie + ") + bônus ("
                + formatSigned(bonus) + ") = **" + newTotal + "**. Resultado: "
                + (newTotal >= minimumSuccess ? "SUCESSO" : "FALHA") + ".");
        updateSituationDisplay();
        return newTotal;
    }

    /**
     * Penalidade do trauma conforme o tamanho do dado utilizado. Este método
     * é usado nos testes e ações do jogador em que resultados maiores ajudam;
     * danos recebidos e rolagens de criaturas usam rollDieWithoutCondenado.
     */
    private int getCondenadoPenalty(int sides) {
        if (!hasTrauma("Condenado")) {
            return 0;
        }
        return sides >= 20 ? -2 : -1;
    }

    /**
     * Teste percentual direto; não é tratado nem exibido como uma rolagem de d100.
     */
    private boolean rollPercentage(int chancePercent, String actionName) {
        int chance = clamp(chancePercent, 0, 100);
        boolean success = RANDOM.nextDouble() * 100.0 < chance;
        // Probabilidade direta: não é uma rolagem de d100 e não recebe
        // a penalidade de Condenado, que só afeta rolagens de dados.
        lastRollSummary = actionName + ": **" + chance + "% de chance** → "
                + (success ? "SUCESSO" : "FALHA");
        addEvent("CHANCE // " + actionName + ": **" + chance + "% de chance** — "
                + (success ? "SUCESSO" : "FALHA") + ".");
        updateSituationDisplay();
        return success;
    }

    private boolean hasCharacteristic(String name) {
        return name.equalsIgnoreCase(character.firstCharacteristic)
                || name.equalsIgnoreCase(character.secondCharacteristic);
    }

    private boolean hasTrauma(String name) {
        return name.equalsIgnoreCase(character.trauma);
    }

    private void applyInfectionGain(int amount, String reason) {
        if (amount <= 0 || gameOver)
            return;
        int incoming = amount;
        String equipmentBreakTitle = null;
        String equipmentBreakMessage = null;

        // O escudo só absorve infecção quando está equipado e o jogador escolheu DEFENDER.
        if (shieldDefendingThisTurn && incoming > 0 && hasUsableEquippedShield()) {
            if ("Escudo aprimorado".equals(equippedShield)) {
                int shieldRemaining = IRON_SHIELD_INFECTION_CAPACITY - improvedShieldInfectionAbsorbed;
                int absorbed = Math.min(incoming, Math.max(0, shieldRemaining));
                improvedShieldInfectionAbsorbed += absorbed;
                incoming -= absorbed;
                addEvent("EQUIPAMENTO // Escudo de ferro absorveu **" + absorbed
                        + "%** de infecção (" + improvedShieldInfectionAbsorbed + "/"
                        + IRON_SHIELD_INFECTION_CAPACITY + ").");
                if (improvedShieldInfectionAbsorbed >= IRON_SHIELD_INFECTION_CAPACITY) {
                    equipmentBreakTitle = "EQUIPAMENTO // ESCUDO DE FERRO SATURADO";
                    equipmentBreakMessage = "Seu escudo está cheio de látex, você o deixa de canto para retirar o látex depois, pois o material dele é bem valioso para jogar fora.";
                }
            } else {
                int shieldRemaining = CARDBOARD_SHIELD_INFECTION_CAPACITY - shieldInfectionAbsorbed;
                int absorbed = Math.min(incoming, Math.max(0, shieldRemaining));
                shieldInfectionAbsorbed += absorbed;
                incoming -= absorbed;
                addEvent("EQUIPAMENTO // Escudo de papelão absorveu **" + absorbed
                        + "%** de infecção (" + shieldInfectionAbsorbed + "/"
                        + CARDBOARD_SHIELD_INFECTION_CAPACITY + ").");
                if (shieldInfectionAbsorbed >= CARDBOARD_SHIELD_INFECTION_CAPACITY) {
                    cardboardShieldActive = false;
                    removeItem("Escudo de papelão", 1);
                    equipmentBreakTitle = "EQUIPAMENTO // ESCUDO QUEBRADO";
                    equipmentBreakMessage = "Seu escudo está cheio da gosma branca, deixando ele totalmente inutilizável caso não queira ser infectado.";
                }
            }
        }

        // O peitoral absorve até 20%; a armadura improvisada mantém seus 15% antigos.
        if (isCardboardArmorEquipped() && incoming > 0) {
            String armorItemName = equippedArmor;
            int armorCapacity = getArmorInfectionCapacity(armorItemName);
            int armorRemaining = armorCapacity - armorInfectionAbsorbed;
            int absorbed = Math.min(incoming, Math.max(0, armorRemaining));
            armorInfectionAbsorbed += absorbed;
            incoming -= absorbed;
            addEvent("EQUIPAMENTO // " + armorItemName + " absorveu **" + absorbed
                    + "%** de infecção (" + armorInfectionAbsorbed + "/" + armorCapacity + ").");
            if (armorInfectionAbsorbed >= armorCapacity) {
                improvisedArmorActive = false;
                armorInfectionAbsorbed = 0;
                armorPhysicalDamageTaken = 0;
                removeItem(armorItemName, 1);
                currentHp = Math.min(currentHp, getMaxHp());
                equipmentBreakTitle = "EQUIPAMENTO // ARMADURA DANIFICADA";
                equipmentBreakMessage = "Sua proteção de papelão está totalmente coberta de látex e se torna inutilizável.";
            }
        }

        if (incoming > 0 && reason != null && reason.contains("SALA 05 //"))
            room5LatexInfectionCause = true;
        currentInfection = clamp(currentInfection + incoming, 0, getMaxInfection());
        updateStatusDisplay();
        if (reason != null && !reason.isBlank())
            addEvent(reason);
        if (incoming > 0)
            addEvent("INFECÇÃO // Entrada final após proteções: **+" + incoming + "%**.");
        if (currentInfection >= getMaxInfection()) {
            triggerInfectionGameOver();
            return;
        }
        refreshEquipmentPanel();
        if (equipmentBreakMessage != null) {
            appendStorySection(equipmentBreakTitle, equipmentBreakMessage);
            equipmentBreakNeedsAcknowledgement = inCombat;
            addEvent(equipmentBreakTitle + " // " + equipmentBreakMessage);
            pendingStoryAction = inCombat ? this::finishEnemyTurn : this::rebuildRoomOptions;
            updateSituationDisplay();
        }
    }

    /** Aplicado por futuras criaturas/armas que causarem dano físico ao jogador. */
    public void receivePhysicalDamage(int amount) {
        if (amount <= 0 || gameOver)
            return;
        int remaining = amount;

        // Escudos absorvem dano físico somente quando o jogador escolheu DEFENDER.
        if (shieldDefendingThisTurn && hasUsableEquippedShield()) {
            if ("Escudo aprimorado".equals(equippedShield)) {
                int shieldRoom = IRON_SHIELD_PHYSICAL_CAPACITY - improvedShieldPhysicalDamageTaken;
                int absorbed = Math.min(remaining, Math.max(0, shieldRoom));
                improvedShieldPhysicalDamageTaken += absorbed;
                remaining -= absorbed;
                addEvent("EQUIPAMENTO // Escudo de ferro bloqueou **" + absorbed
                        + "** de dano físico (" + improvedShieldPhysicalDamageTaken + "/"
                        + IRON_SHIELD_PHYSICAL_CAPACITY + ").");
                if (improvedShieldPhysicalDamageTaken >= IRON_SHIELD_PHYSICAL_CAPACITY) {
                    String breakMessage = "As placas de ferro do seu escudo se soltam totalmente danificadas, enquanto a parte de papelão que estava dentro dele está destruída. Você o joga para longe, já que está sem utilidade.";
                    removeItem("Escudo aprimorado", 1);
                    improvedShieldPhysicalDamageTaken = 0;
                    improvedShieldInfectionAbsorbed = 0;
                    appendStorySection("EQUIPAMENTO // ESCUDO DE FERRO QUEBRADO", breakMessage);
                    equipmentBreakNeedsAcknowledgement = inCombat;
                    addEvent("EQUIPAMENTO // " + breakMessage);
                    pendingStoryAction = inCombat ? this::finishEnemyTurn : this::rebuildRoomOptions;
                }
            } else {
                int shieldRoom = CARDBOARD_SHIELD_PHYSICAL_CAPACITY - shieldPhysicalDamageAbsorbed;
                int absorbed = Math.min(remaining, Math.max(0, shieldRoom));
                shieldPhysicalDamageAbsorbed += absorbed;
                remaining -= absorbed;
                addEvent("EQUIPAMENTO // Escudo de papelão bloqueou **" + absorbed
                        + "** de dano físico (" + shieldPhysicalDamageAbsorbed + "/"
                        + CARDBOARD_SHIELD_PHYSICAL_CAPACITY + ").");
                if (shieldPhysicalDamageAbsorbed >= CARDBOARD_SHIELD_PHYSICAL_CAPACITY) {
                    cardboardShieldActive = false;
                    removeItem("Escudo de papelão", 1);
                    appendStorySection("EQUIPAMENTO // ESCUDO QUEBRADO",
                            "Seu escudo cai no chão, com vários arranhões e buracos; não vale mais a pena usar ele...");
                    equipmentBreakNeedsAcknowledgement = inCombat;
                    addEvent("EQUIPAMENTO // Seu escudo de papelão quebrou por dano físico.");
                    pendingStoryAction = inCombat ? this::finishEnemyTurn : this::rebuildRoomOptions;
                }
            }
        }

        // O peitoral absorve até 5 pontos antes de quebrar; o excedente do golpe
        // continua e atinge o HP do personagem.
        if (remaining > 0 && isCardboardArmorEquipped()
                && "Peitoral de papelão".equals(equippedArmor)) {
            String armorItemName = equippedArmor;
            int armorRoom = CARDBOARD_CHESTPLATE_PHYSICAL_CAPACITY - armorPhysicalDamageTaken;
            int absorbed = Math.min(remaining, Math.max(0, armorRoom));
            armorPhysicalDamageTaken += absorbed;
            remaining -= absorbed;
            addEvent("EQUIPAMENTO // Peitoral de papelão absorveu **" + absorbed
                    + "** de dano físico (" + armorPhysicalDamageTaken + "/"
                    + CARDBOARD_CHESTPLATE_PHYSICAL_CAPACITY + ").");
            if (armorPhysicalDamageTaken >= CARDBOARD_CHESTPLATE_PHYSICAL_CAPACITY) {
                improvisedArmorActive = false;
                armorInfectionAbsorbed = 0;
                armorPhysicalDamageTaken = 0;
                removeItem(armorItemName, 1);
                currentHp = Math.min(currentHp, getMaxHp());
                appendStorySection("EQUIPAMENTO // PEITORAL DE PAPELÃO QUEBRADO",
                        "O peitoral recebe impactos demais, as camadas de papelão se rompem e deixam de proteger seu corpo.");
                equipmentBreakNeedsAcknowledgement = inCombat;
                addEvent("EQUIPAMENTO // O peitoral de papelão quebrou após absorver 5 de dano físico.");
                pendingStoryAction = inCombat ? this::finishEnemyTurn : this::rebuildRoomOptions;
            }
        }

        if (remaining > 0) {
            currentHp = Math.max(0, currentHp - remaining);
            // A armadura improvisada antiga mantém sua regra: o dano atinge HP e
            // também conta para a durabilidade; o peitoral novo é que absorve.
            if (isCardboardArmorEquipped()
                    && "Armadura improvisada".equals(equippedArmor)) {
                String armorItemName = equippedArmor;
                armorPhysicalDamageTaken += remaining;
                addEvent("EQUIPAMENTO // Armadura improvisada recebeu o registro de " + remaining
                        + " de dano físico (" + armorPhysicalDamageTaken + "/"
                        + IMPROVISED_ARMOR_PHYSICAL_CAPACITY + ").");
                if (armorPhysicalDamageTaken >= IMPROVISED_ARMOR_PHYSICAL_CAPACITY) {
                    improvisedArmorActive = false;
                    armorInfectionAbsorbed = 0;
                    armorPhysicalDamageTaken = 0;
                    removeItem(armorItemName, 1);
                    currentHp = Math.min(currentHp, getMaxHp());
                    appendStorySection("EQUIPAMENTO // ARMADURA QUEBRADA",
                            "Sua armadura cai, totalmente danificada e inutilizável...");
                    equipmentBreakNeedsAcknowledgement = inCombat;
                    addEvent("EQUIPAMENTO // Armadura improvisada quebrou após receber 2 de dano físico.");
                    pendingStoryAction = inCombat ? this::finishEnemyTurn : this::rebuildRoomOptions;
                }
            }
        }

        updateStatusDisplay();
        refreshEquipmentPanel();
        lastDamageSummary = "Você recebeu " + amount + " de dano físico.";
        addEvent("DANO RECEBIDO // **" + amount + "** de dano físico; HP atual: "
                + currentHp + "/" + getMaxHp() + ".");
        if (currentHp <= 0)
            triggerHpGameOver();
        updateSituationDisplay();
        if (pendingStoryAction != null && !inCombat)
            rebuildRoomOptions();
    }

    private void triggerHpGameOver() {
        if (gameOver)
            return;
        gameOver = true;
        inCombat = false;
        resetCombatAttackCostEscalation();
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        exhaustionCheckPending = false;
        if (combatOrigin == CombatOrigin.CUSTOM_PROFILE && !pendingEnemyDeathEnding.isBlank()) {
            setStory("GAME OVER // " + currentEnemyName().toUpperCase(), pendingEnemyDeathEnding);
            addEvent("GAME OVER // " + currentEnemyName()
                    + " derrotou o jogador com o ataque configurado.");
            rebuildRoomOptions();
            return;
        }
        String deathScene = isKnightCombat()
                ? "Você se esforça para ficar de pé, mas até isso e difícil, seu corpo cai sem conseguir se sustentar, você sente o sangue escorrendo no chão criando uma poça, a criatura chega até você e te cheira, percebendo que está morrendo ela se vira, e sai da sala, te deixando para apodrecer... Game over"
                : "A dor finalmente supera sua capacidade de continuar. Seu corpo cede e você perde a consciência... **GAME OVER.**";
        setStory("GAME OVER // FERIMENTOS", deathScene);
        addEvent("GAME OVER // Os pontos de vida chegaram a zero.");
        rebuildRoomOptions();
    }

    private void triggerEnergyGameOver() {
        if (gameOver) {
            return;
        }
        gameOver = true;
        inCombat = false;
        resetCombatAttackCostEscalation();
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        String text = "Você desmaia no chão... Ao acordar após 2... 5...? Você nem sabe "
                + "quantas horas se passaram, mas seu corpo está diferente. Sua cabeça está "
                + "doendo, seu corpo está totalmente peludo e gosmento. É nojento. Você tenta "
                + "retirar a gosma, mas ela parece ser sua pele... e sua mente parece se recusar "
                + "a seguir com essa opção... Lentamente, seus pensamentos vão se esvaindo da "
                + "sua cabeça, até você ficar em um ponto onde a única coisa que resta é existir "
                + "até achar um humano e infectá-lo... **GAME OVER.**";
        setStory("GAME OVER // EXAUSTÃO", text);
        addEvent("GAME OVER // A energia acabou durante a luta.");
        rebuildRoomOptions();
    }

    private void triggerInfectionGameOver() {
        if (gameOver) {
            return;
        }
        gameOver = true;
        inCombat = false;
        resetCombatAttackCostEscalation();
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        if (combatOrigin == CombatOrigin.CUSTOM_PROFILE && !pendingEnemyDeathEnding.isBlank()) {
            setStory("GAME OVER // " + currentEnemyName().toUpperCase(), pendingEnemyDeathEnding);
            addEvent("GAME OVER // " + currentEnemyName()
                    + " derrotou o jogador com infecção causada pelo ataque configurado.");
            rebuildRoomOptions();
            return;
        }
        if (room5LatexInfectionCause) {
            String gooEnding = "As poças do corredor finalmente tomam conta de você. O látex que antes subia apenas pela sua perna agora cobre seu corpo inteiro, prendendo seus movimentos. Você tenta se arrastar para longe, mas a gosma já está se espalhando rápido demais. A última coisa que consegue fazer é estender a mão, antes de ser completamente consumido... **GAME OVER.**";
            setStory("GAME OVER // CONSUMIDO PELAS POÇAS", gooEnding);
            addEvent("GAME OVER // A infecção chegou ao limite após o contato com as poças de látex da Sala 05.");
            rebuildRoomOptions();
            return;
        }
        if (isKnightCombat()) {
            String knightDeath = "Você sente seu corpo sendo consumido pelo knight, a ultima coisa a qual você vê e a luz diminuindo até uma total escuridão, você sente dor, desconforto, e por fim seus pensamentos começam a ficar mais lento. . . até você não conseguir pensar em mais nada... Game over";
            setStory("GAME OVER // INFECÇÃO MÁXIMA", knightDeath);
            addEvent("GAME OVER // A infecção chegou ao limite durante o combate contra o Knight Latex.");
            rebuildRoomOptions();
            return;
        }
        String text = "A Gosma cobre todo seu corpo. Você sente sua pele formigar, sua visão "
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
        setStory("GAME OVER // INFECÇÃO MÁXIMA", text);
        addEvent("GAME OVER // A infecção chegou ao limite.");
        rebuildRoomOptions();
    }

    /** Texto do bônus de descanso conforme a combinação de cama e travesseiro. */
    private String buildSleepEquipmentBonusMessage(boolean usingBed, boolean usingCottonPillow) {
        if (usingBed && usingCottonPillow) {
            return "Você dormiu na cama e usou 500g de algodão como travesseiro, lhe garantindo 1.2x de bônus na energia recuperada pelo dado, mais 5 de energia, e 2 de HP";
        }
        if (usingBed) {
            return "Você dormiu na cama, lhe garantindo 1.2x de bônus na energia recuperada pelo dado, mais 2 de energia e HP";
        }
        if (usingCottonPillow) {
            return "Você usou o saco de algodão como travesseiro, lhe garantindo 3 de energia a mais";
        }
        return "";
    }

    /**
     * Efeitos de descanso prontos para quando a exploração ganhar uma ação de
     * dormir.
     */
    public void applySleepRecovery(int baseHpRecovery, int baseEnergyRecovery) {
        int hpRecovery = Math.max(0, baseHpRecovery);
        int energyRecovery = Math.max(0, baseEnergyRecovery);
        if (hasCharacteristic("Sono profundo")) {
            hpRecovery = (int) Math.round(hpRecovery * 1.5);
            energyRecovery = (int) Math.round(energyRecovery * 1.5);
        }
        if (hasTrauma("Sono leve")) {
            hpRecovery = Math.max(0, hpRecovery - 2);
            energyRecovery = Math.max(0, energyRecovery - 3);
        }
        // O saco só concede +3 quando está disponível como travesseiro.
        // A cama concede seu próprio +2, aplicado antes desta rotina.
        if (hasItem("Saco de algodão 500g")) {
            energyRecovery += 3;
        }
        changeStatus(hpRecovery, energyRecovery, 0,
                "DESCANSO // Recuperou **" + hpRecovery + " HP** e **" + energyRecovery + " de energia**.");
        refreshPersistentReroll();
    }

    private void refreshPersistentReroll() {
        if (hasCharacteristic("Persistente")) {
            persistentRerollAvailable = true;
            addEvent("CARACTERÍSTICA // Persistente: seu único rerrolamento foi recuperado após dormir.");
        }
    }

    /**
     * Método legado mantido por compatibilidade. Persistente agora só oferece
     * o rerrolamento automaticamente quando um teste de evento falha fora de luta.
     */
    @Deprecated
    public int rerollLastDieAfterSleep() {
        return lastDieResult;
    }

    /**
     * Chamado pelo relógio/ciclo diário quando a campanha implementar passagem de
     * dias.
     */
    public void advanceDay() {
        if (gameOver)
            return;
        currentDay++;
        gymTrainingTrackedDay = currentDay;
        gymTrainingUsesToday = 0;
        if (hasEngineerRobot()) {
            int beforeOverheat = robotOverheat;
            robotOverheat = Math.max(0, robotOverheat - 50);
            int reduction = beforeOverheat - robotOverheat;
            if (reduction > 0) {
                addEvent("MINI ROBÔ // Após um dia, o OverHeat diminuiu em 50 pontos percentuais: "
                        + beforeOverheat + "% → " + robotOverheat + "%." );
            }
        }
        if (temporaryMaxEnergyBonus > 0 && currentDay > temporaryMaxEnergyBonusExpiresDay) {
            int expiredBonus = temporaryMaxEnergyBonus;
            temporaryMaxEnergyBonus = 0;
            temporaryMaxEnergyBonusExpiresDay = 0;
            currentEnergy = Math.min(currentEnergy, getMaxEnergy());
            updateStatusDisplay();
            addEvent("STATUS // O bônus temporário de energia máxima expirou (-" + expiredBonus + ").");
        }
        if (currentInfection <= 0) {
            updateSituationDisplay();
            addEvent("TEMPO // Um dia se passou. Dia atual: " + currentDay + ".");
            return;
        }
        addEvent("TEMPO // Um dia se passou. Dia atual: " + currentDay + ".");
        updateSituationDisplay();
    }

    /**
     * Impede que um golpe finalize um personagem humano quando o trauma Coração
     * mole está ativo.
     */
    public boolean canDeliverLethalBlow(boolean targetIsHuman) {
        if (targetIsHuman && hasTrauma("Coração mole")) {
            addEvent("TRAUMA // Coração mole impediu você de finalizar a vida de alguém humano.");
            return false;
        }
        return true;
    }

    /** Modificador padrão de atributo: valor distribuído menos 3. */
    private int getStatModifier(String statName) {
        return getStatValue(statName) - 3;
    }

    private int getStatValue(String statName) {
        for (int i = 0; i < character.statNames.length; i++) {
            if (statName.equalsIgnoreCase(character.statNames[i])) {
                int value = (i < character.statValues.length ? character.statValues[i] : 0)
                        + permanentStatBonuses.getOrDefault(statName, 0);
                return Math.max(0, value - (playerDebuffedStatuses.contains(statName)
                        ? activePlayerDebuffAmount
                        : 0));
            }
        }
        return Math.max(0, permanentStatBonuses.getOrDefault(statName, 0)
                - (playerDebuffedStatuses.contains(statName) ? activePlayerDebuffAmount : 0));
    }

    private int getSkillValue(String skillName) {
        for (int i = 0; i < character.skillNames.length; i++) {
            if (skillName.equalsIgnoreCase(character.skillNames[i])) {
                int baseValue = i < character.skillValues.length ? character.skillValues[i] : 0;
                int value = baseValue
                        + ("Medicina".equalsIgnoreCase(skillName) ? medicineBookBonus : 0)
                        + permanentSkillBonuses.getOrDefault(skillName, 0);
                return Math.max(0, value - (playerDebuffedSkills.contains(skillName)
                        ? activePlayerDebuffAmount
                        : 0));
            }
        }
        int value = ("Medicina".equalsIgnoreCase(skillName) ? medicineBookBonus : 0)
                + permanentSkillBonuses.getOrDefault(skillName, 0);
        return Math.max(0, value - (playerDebuffedSkills.contains(skillName)
                ? activePlayerDebuffAmount
                : 0));
    }

    private void clearPlayerDebuff() {
        playerDebuffedStatuses.clear();
        playerDebuffedSkills.clear();
        activePlayerDebuffAmount = 0;
        playerDebuffTurnsRemaining = 0;
        playerDebuffAppliedThisEnemyTurn = false;
    }

    /** API para futuros sistemas de combate, exploração e cura. */
    public void changeStatus(int hpDelta, int energyDelta, int infectionDelta,
            String eventMessage) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> changeStatus(
                    hpDelta, energyDelta, infectionDelta, eventMessage));
            return;
        }
        if (hpDelta < 0) {
            receivePhysicalDamage(-hpDelta);
        } else if (hpDelta > 0) {
            currentHp = clamp(currentHp + hpDelta, 0, getMaxHp());
        }
        currentEnergy = clamp(currentEnergy + energyDelta, 0, getMaxEnergy());
        updateStatusDisplay();
        if (eventMessage != null && !eventMessage.trim().isEmpty()) {
            addEvent(eventMessage);
        }
        if (infectionDelta > 0) {
            applyInfectionGain(infectionDelta, null);
        } else if (infectionDelta < 0) {
            currentInfection = clamp(currentInfection + infectionDelta, 0, getMaxInfection());
            if (currentInfection == 0)
                room5LatexInfectionCause = false;
            updateStatusDisplay();
        }
    }

    public int getCurrentHp() {
        return currentHp;
    }

    public int getCurrentEnergy() {
        return currentEnergy;
    }

    public int getCurrentInfection() {
        return currentInfection;
    }

    private int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    /**
     * Mapa visual editável; salas adicionadas não alteram a navegação da campanha.
     */
    private static final class MapPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final double BASE_CELL = 8.0;
        private static final double DEFAULT_ZOOM = 0.50;
        private final MapLayout layout;
        private final String loadError;
        private final Set<Integer> discoveredCustomRooms = new LinkedHashSet<>();
        private int currentRoom = 1;
        private boolean secondRoomVisited;
        private boolean thirdRoomVisited;
        private boolean leftCorridorDiscovered;
        private boolean rightCorridorDiscovered;
        private boolean fourthRoomDiscovered;
        private boolean room5Discovered;
        private boolean warehouseDiscovered;
        private double zoom = DEFAULT_ZOOM;
        private int panX;
        private int panY;
        private int dragStartX;
        private int dragStartY;
        private int dragPanX;
        private int dragPanY;

        MapPanel() {
            MapLayout loadedLayout;
            String error = "";
            java.nio.file.Path mapFile = CharacterSave.getRootSaveDirectory()
                    .resolve(MapLayout.FILE_NAME);
            try {
                loadedLayout = java.nio.file.Files.isRegularFile(mapFile)
                        ? MapLayout.read(mapFile)
                        : MapLayout.defaultMap();
            } catch (java.io.IOException | IllegalArgumentException exception) {
                loadedLayout = MapLayout.defaultMap();
                error = exception.getMessage() == null
                        ? exception.getClass().getSimpleName()
                        : exception.getMessage();
                System.err.println("[MAPA] Não foi possível carregar " + mapFile + ": " + error);
            }
            layout = loadedLayout;
            loadError = error;
            setOpaque(true);
            setBackground(TERMINAL_BLACK);
            setPreferredSize(new Dimension(330, 170));
            setMinimumSize(new Dimension(220, 145));
            setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            setToolTipText(
                    "Arraste para mover o mapa. Use + e − para alterar o zoom; duplo clique centraliza a sala atual.");
            MouseAdapter dragHandler = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent event) {
                    dragStartX = event.getX();
                    dragStartY = event.getY();
                    dragPanX = panX;
                    dragPanY = panY;
                }

                @Override
                public void mouseDragged(MouseEvent event) {
                    panX = dragPanX + event.getX() - dragStartX;
                    panY = dragPanY + event.getY() - dragStartY;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent event) {
                    if (event.getClickCount() >= 2)
                        centerCurrentRoom();
                }
            };
            addMouseListener(dragHandler);
            addMouseMotionListener(dragHandler);
            SwingUtilities.invokeLater(this::centerCurrentRoom);
        }

        void zoomIn() {
            zoom = Math.min(1.25, zoom + 0.10);
            centerCurrentRoom();
        }

        void zoomOut() {
            zoom = Math.max(0.30, zoom - 0.10);
            centerCurrentRoom();
        }

        void resetZoom() {
            zoom = DEFAULT_ZOOM;
            centerCurrentRoom();
        }

        String getLoadError() {
            return loadError;
        }

        MapLayout getMapLayout() {
            return layout;
        }

        @Override
        public String getToolTipText(MouseEvent event) {
            int ox = getWidth() / 2 + panX, oy = getHeight() / 2 + panY;
            for (MapLayout.Room room : layout.rooms) {
                if (!isRoomVisible(room))
                    continue;
                double[] size = roomSize(room);
                int x = sx(room.x - size[0] / 2, ox), y = sy(room.y - size[1] / 2, oy);
                int width = Math.max(2, (int) Math.round(size[0] * cell()));
                int height = Math.max(2, (int) Math.round(size[1] * cell()));
                if (event.getX() >= x && event.getX() <= x + width
                        && event.getY() >= y && event.getY() <= y + height) {
                    StringBuilder tooltip = new StringBuilder("<html><b>")
                            .append(escapeTooltip(room.title)).append("</b>");
                    if (room.text != null && !room.text.isEmpty()) {
                        String text = room.text.length() > 600
                                ? room.text.substring(0, 600) + "..."
                                : room.text;
                        tooltip.append("<br>").append(escapeTooltip(text).replace("\n", "<br>"));
                    }
                    return tooltip.append("</html>").toString();
                }
            }
            return "Arraste para mover o mapa. Use + e − para alterar o zoom; duplo clique centraliza a sala atual.";
        }

        private String escapeTooltip(String text) {
            return text.replace("&", "&amp;").replace("<", "&lt;")
                    .replace(">", "&gt;").replace("\"", "&quot;");
        }

        void setMapState(int room, boolean discoveredSecondRoom, boolean discoveredThirdRoom,
                boolean discoveredLeftCorridor, boolean discoveredRightCorridor,
                boolean discoveredFourthRoom, boolean discoveredRoom5,
                boolean discoveredWarehouse, Set<Integer> discoveredCustom) {
            boolean changed = currentRoom != room
                    || secondRoomVisited != discoveredSecondRoom
                    || thirdRoomVisited != discoveredThirdRoom
                    || leftCorridorDiscovered != discoveredLeftCorridor
                    || rightCorridorDiscovered != discoveredRightCorridor
                    || fourthRoomDiscovered != discoveredFourthRoom
                    || room5Discovered != discoveredRoom5
                    || warehouseDiscovered != discoveredWarehouse
                    || !discoveredCustomRooms.equals(discoveredCustom);
            currentRoom = room;
            secondRoomVisited = discoveredSecondRoom;
            thirdRoomVisited = discoveredThirdRoom;
            leftCorridorDiscovered = discoveredLeftCorridor;
            rightCorridorDiscovered = discoveredRightCorridor;
            fourthRoomDiscovered = discoveredFourthRoom;
            room5Discovered = discoveredRoom5;
            warehouseDiscovered = discoveredWarehouse;
            discoveredCustomRooms.clear();
            discoveredCustomRooms.addAll(discoveredCustom);
            if (changed)
                centerCurrentRoom();
            else
                repaint();
        }

        private double cell() {
            return BASE_CELL * zoom;
        }

        private double[] roomCenter(int room) {
            MapLayout.Room found = layout.room(room);
            return found == null ? new double[] { 0, 0 } : new double[] { found.x, found.y };
        }

        private void centerCurrentRoom() {
            double[] center = roomCenter(currentRoom);
            panX = (int) Math.round(-center[0] * cell());
            panY = (int) Math.round(-center[1] * cell());
            repaint();
        }

        private int sx(double worldX, int originX) {
            return (int) Math.round(originX + worldX * cell());
        }

        private int sy(double worldY, int originY) {
            return (int) Math.round(originY + worldY * cell());
        }

        private double[] roomSize(MapLayout.Room room) {
            return new double[] { room.width, room.height };
        }

        private java.awt.Shape roomShape(MapLayout.Room room, int ox, int oy) {
            double[] size = roomSize(room);
            int x = sx(room.x - size[0] / 2, ox), y = sy(room.y - size[1] / 2, oy);
            int width = Math.max(2, (int) Math.round(size[0] * cell()));
            int height = Math.max(2, (int) Math.round(size[1] * cell()));
            if (room.shape != MapLayout.Shape.OCTAGON) {
                return new java.awt.geom.Rectangle2D.Double(x, y, width, height);
            }
            Path2D octagon = new Path2D.Double();
            int cutX = Math.max(1, width / 5), cutY = Math.max(1, height / 5);
            int[][] points = { { x + cutX, y }, { x + width - cutX, y },
                    { x + width, y + cutY }, { x + width, y + height - cutY },
                    { x + width - cutX, y + height }, { x + cutX, y + height },
                    { x, y + height - cutY }, { x, y + cutY } };
            for (int index = 0; index < points.length; index++) {
                if (index == 0)
                    octagon.moveTo(points[index][0], points[index][1]);
                else
                    octagon.lineTo(points[index][0], points[index][1]);
            }
            octagon.closePath();
            return octagon;
        }

        private void drawRoom(Graphics2D g, int ox, int oy, MapLayout.Room room, boolean active) {
            double[] size = roomSize(room);
            int x = sx(room.x - size[0] / 2, ox), y = sy(room.y - size[1] / 2, oy);
            int w = Math.max(2, (int) Math.round(size[0] * cell()));
            int h = Math.max(2, (int) Math.round(size[1] * cell()));
            java.awt.Shape shape = roomShape(room, ox, oy);
            paintMapShape(g, shape, active);
            drawRoomTitle(g, room, x, y, w, h);
        }

        private void drawRoomTitle(Graphics2D g, MapLayout.Room room,
                int x, int y, int width, int height) {
            if (room.title == null || room.title.trim().isEmpty() || width < 18 || height < 16)
                return;
            String title = room.title.trim().toUpperCase(java.util.Locale.ROOT);
            int largestFont = Math.max(4, Math.min(8, (int) (8 * zoom / DEFAULT_ZOOM)));
            int maxWidth = width - 8;
            for (int fontSize = largestFont; fontSize >= 4; fontSize--) {
                g.setFont(new Font("Monospaced", Font.BOLD, fontSize));
                FontMetrics metrics = g.getFontMetrics();
                List<String> lines = wrapMapLabel(title, maxWidth, metrics);
                int totalHeight = lines.size() * metrics.getHeight();
                if (!lines.isEmpty() && totalHeight <= height - 4) {
                    g.setColor(TERMINAL_GREEN);
                    int baseline = y + (height - totalHeight) / 2 + metrics.getAscent();
                    for (String line : lines) {
                        g.drawString(line, x + (width - metrics.stringWidth(line)) / 2, baseline);
                        baseline += metrics.getHeight();
                    }
                    return;
                }
            }
        }

        private List<String> wrapMapLabel(String text, int maxWidth, FontMetrics metrics) {
            List<String> lines = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : text.split("\\s+")) {
                if (line.length() > 0) {
                    String candidate = line + " " + word;
                    if (metrics.stringWidth(candidate) <= maxWidth) {
                        line.append(' ').append(word);
                        continue;
                    }
                    lines.add(line.toString());
                    line.setLength(0);
                }
                if (metrics.stringWidth(word) <= maxWidth) {
                    line.append(word);
                    continue;
                }
                for (int start = 0; start < word.length();) {
                    int end = start + 1;
                    while (end <= word.length()
                            && metrics.stringWidth(word.substring(start, end)) <= maxWidth) {
                        end++;
                    }
                    end = Math.max(start + 1, end - 1);
                    String fragment = word.substring(start, end);
                    if (end < word.length()) {
                        lines.add(fragment);
                    } else {
                        line.append(fragment);
                    }
                    start = end;
                }
            }
            if (line.length() > 0)
                lines.add(line.toString());
            return lines;
        }

        private boolean isRoomVisible(MapLayout.Room room) {
            if (room == null)
                return false;
            if (room.id == currentRoom)
                return true;
            if (!room.visible)
                return false;
            if (room.id > 6)
                return discoveredCustomRooms.contains(room.id);
            switch (room.id) {
                case 1:
                    return secondRoomVisited;
                case 2:
                    return secondRoomVisited;
                case 3:
                    return thirdRoomVisited;
                case 4:
                    return fourthRoomDiscovered;
                case 5:
                    return room5Discovered;
                case 6:
                    return warehouseDiscovered;
                default:
                    return true;
            }
        }

        private boolean isConnectionVisible(MapLayout.Connection connection) {
            MapLayout.Room from = layout.room(connection.fromId);
            MapLayout.Room to = layout.room(connection.toId);
            if (from == null || to == null || !from.visible || !to.visible)
                return false;
            if (connection.fromId == 1 && connection.toId == 2)
                return secondRoomVisited;
            if (connection.fromId == 2 && connection.toId == 3) {
                return rightCorridorDiscovered || thirdRoomVisited;
            }
            if (connection.fromId == 2 && connection.toId == 4) {
                return leftCorridorDiscovered || fourthRoomDiscovered;
            }
            if (connection.fromId == 4 && connection.toId == 5)
                return room5Discovered;
            if (connection.fromId == 5 && connection.toId == 6)
                return warehouseDiscovered;
            return isRoomVisible(from) && isRoomVisible(to);
        }

        private void drawConnection(Graphics2D g, int ox, int oy, MapLayout.Connection connection) {
            MapLayout.Room from = layout.room(connection.fromId);
            MapLayout.Room to = layout.room(connection.toId);
            double dx = to.x - from.x, dy = to.y - from.y;
            if (Math.hypot(dx, dy) < 0.001)
                return;
            double[] fromSize = roomSize(from), toSize = roomSize(to);
            double startX = from.x, startY = from.y, endX = to.x, endY = to.y;
            double elbowX, elbowY;
            if (Math.abs(dx) >= Math.abs(dy)) {
                double direction = Math.signum(dx);
                startX += direction * fromSize[0] / 2;
                endX -= direction * toSize[0] / 2;
                elbowX = endX;
                elbowY = startY;
            } else {
                double direction = Math.signum(dy);
                startY += direction * fromSize[1] / 2;
                endY -= direction * toSize[1] / 2;
                elbowX = startX;
                elbowY = endY;
            }
            if (Math.hypot(startX - endX, startY - endY) < 0.001)
                return;
            Path2D path = new Path2D.Double();
            path.moveTo(sx(startX, ox), sy(startY, oy));
            path.lineTo(sx(elbowX, ox), sy(elbowY, oy));
            path.lineTo(sx(endX, ox), sy(endY, oy));
            float strokeWidth = (float) Math.max(1.0, connection.corridorWidth * cell());
            java.awt.geom.Area corridor = new java.awt.geom.Area(
                    new BasicStroke(strokeWidth, BasicStroke.CAP_BUTT,
                            BasicStroke.JOIN_ROUND).createStrokedShape(path));
            java.awt.geom.Rectangle2D corridorBounds = corridor.getBounds2D();
            for (MapLayout.Room room : layout.rooms) {
                if (!isRoomVisible(room))
                    continue;
                java.awt.Shape shape = roomShape(room, ox, oy);
                if (corridorBounds.intersects(shape.getBounds2D())) {
                    corridor.subtract(new java.awt.geom.Area(shape));
                }
            }
            g.setColor(new Color(45, 205, 105, 125));
            g.fill(corridor);
        }

        /** Mesmo acabamento verde luminoso do mapa anterior. */
        private void paintMapShape(Graphics2D g, java.awt.Shape shape, boolean active) {
            g.setColor(new Color(0, 230, 110, active ? 62 : 34));
            g.fill(shape);
            g.setStroke(new BasicStroke(active ? 7.0f : 5.5f,
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(0, 255, 130, active ? 92 : 48));
            g.draw(shape);
            g.setStroke(new BasicStroke(active ? 3.0f : 2.4f,
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(110, 255, 160, active ? 175 : 125));
            g.draw(shape);
            g.setStroke(new BasicStroke(active ? 2.0f : 1.5f,
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(active ? TERMINAL_GREEN : new Color(105, 205, 130));
            g.draw(shape);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int ox = getWidth() / 2 + panX, oy = getHeight() / 2 + panY;
            drawGrid(g, ox, oy);

            for (MapLayout.Connection connection : layout.connections) {
                if (isConnectionVisible(connection))
                    drawConnection(g, ox, oy, connection);
            }
            for (MapLayout.Room room : layout.rooms) {
                if (isRoomVisible(room))
                    drawRoom(g, ox, oy, room, currentRoom == room.id);
            }

            MapLayout.Room room5 = layout.room(5);
            if (room5 != null && isRoomVisible(room5)) {
                // Computadores/mesas em traços discretos; sem ornamentos roxos.
                for (int i = 0; i < 3; i++) {
                    double px = room5.x - 7.0 + i * 7.0, py = room5.y - 2.5 + (i % 2) * 5.0;
                    int x = sx(px, ox), y = sy(py, oy);
                    g.setColor(new Color(68, 75, 73));
                    g.fillRect(x - 4, y - 2, 8, 4);
                    g.setColor(new Color(25, 70, 95));
                    g.fillRect(x - 2, y - 3, 4, 2);
                }
            }

            double[] pc = roomCenter(currentRoom);
            int px = sx(pc[0], ox), py = sy(pc[1], oy);
            g.setColor(new Color(115, 255, 160));
            g.fillOval(px - 3, py - 3, 6, 6);
            g.setColor(TERMINAL_GREEN);
            g.drawOval(px - 3, py - 3, 6, 6);
            g.dispose();
        }

        private void drawGrid(Graphics2D g, int ox, int oy) {
            g.setColor(new Color(75, 115, 82, 105));
            for (double worldX = Math.ceil(-ox / cell()); sx(worldX, ox) <= getWidth(); worldX++) {
                int x = sx(worldX, ox);
                g.drawLine(x, 0, x, getHeight());
            }
            for (double worldY = Math.ceil(-oy / cell()); sy(worldY, oy) <= getHeight(); worldY++) {
                int y = sy(worldY, oy);
                g.drawLine(0, y, getWidth(), y);
            }
        }
    }

    /**
     * Coluna vertical que acompanha a largura disponível e rola somente na
     * vertical.
     */
    private static final class VerticalScrollablePanel extends JPanel
            implements javax.swing.Scrollable {
        private static final long serialVersionUID = 1L;

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle visibleRect,
                int orientation, int direction) {
            return 22;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle visibleRect,
                int orientation, int direction) {
            return Math.max(22, visibleRect.height - 22);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    /** JTextPane que sempre acompanha a largura da viewport e quebra linhas. */
    private static final class WrappedTextPane extends JTextPane {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }
    }

    private static final class TerminalPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private String header;

        TerminalPanel(String header) {
            super(new BorderLayout());
            this.header = header;
            setOpaque(true);
            setBackground(TERMINAL_BLACK);
        }

        void setHeader(String header) {
            this.header = header == null ? "" : header;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setColor(TERMINAL_GREEN);
            g.drawRect(1, 1, getWidth() - 3, getHeight() - 3);
            g.setFont(rpgFont(13, Font.BOLD));
            g.drawString(header, 20, 34);
            g.drawLine(18, 45, getWidth() - 19, 45);
            g.dispose();
        }
    }
}
