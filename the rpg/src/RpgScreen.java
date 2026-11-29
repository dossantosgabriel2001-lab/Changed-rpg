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
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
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
    private static final float FONT_SCALE = 1.20f;
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Pattern BOLD_MARKUP =
            Pattern.compile("\\*\\*(.+?)\\*\\*|\\*(.+?)\\*", Pattern.DOTALL);
    private static final Random RANDOM = new Random();

    private final CharacterSheet character;
    private final Runnable closeAction;
    private final Map<String, Integer> inventory = new LinkedHashMap<>();
    private final Map<String, Integer> permanentSkillBonuses = new LinkedHashMap<>();

    private int currentHp;
    private int currentEnergy;
    private int currentInfection;

    private JTextPane storyText;
    private JTextPane eventLog;
    private JPanel optionsPanel;
    private JPanel equipmentPanel;
    private JLabel equippedWeaponLabel;
    private String equippedWeapon = "Soco";
    private Runnable pendingStoryAction;
    private String lastEnemyNarrative = "";
    private JScrollPane optionsScroll;
    private JTextArea situationText;
    private JTextArea inventoryText;
    private JTextArea skillSheetText;
    private MapPanel mapPanel;
    private TerminalPanel gameplayTerminalPanel;
    private final List<JComboBox<String>> abilitySlotSelectors = new ArrayList<>();
    private final String[] assignedAbilities = {"SUPER CHUTE", "RESPIRAR", "CONVERSAR"};
    private boolean updatingAbilitySlots;
    private String currentStoryTitle = "";
    private String currentStoryBody = "";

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
    private boolean rightDoorInvestigated;
    private boolean rightDoorOpened;
    private boolean knightEnergyWarning;
    private boolean knightEncounterStarted;
    private boolean knightWaitingAtRoom2;
    private boolean knightDefeated;
    private boolean knightBypassedAwaitingEntry;
    private boolean thirdRoomCratesSearched;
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

    // Progressão por dias, ideias e receitas desbloqueadas.
    private int currentDay = 1;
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
    private boolean shieldDefendingThisTurn;

    // Teste de exaustão separado, depois do turno da gosma.
    private boolean exhaustionCheckPending;
    private int exhaustionDifficulty = 6;
    private boolean equipmentBreakNeedsAcknowledgement;

    // Pequeno intervalo entre as ações de combate para impedir cliques em sequência.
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
    private JLabel conditionLabel;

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
    private boolean infectionCheckDone;
    private int infectionGraceDays;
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
    private int medicineBookReadProgress;
    private int medicineBookBonus;
    private boolean combatTargetIsHuman;
    private CombatMenu combatMenu = CombatMenu.MAIN;
    private CombatOrigin combatOrigin = CombatOrigin.INITIAL_DUCT;

    private enum CombatOrigin {
        INITIAL_DUCT, SECOND_ROOM_CHASE, BASE_WALL, SLEEP, KNIGHT_DOOR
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
        currentEnergy = character.maxEnergy;
        currentInfection = 0;
        initializeStartingInventory();
        // Persistente começa a campanha com seu único rerrolamento disponível.
        persistentRerollAvailable = hasCharacteristic("Persistente");

        setOpaque(true);
        setBackground(TERMINAL_BLACK);
        setBorder(BorderFactory.createEmptyBorder(14, 16, 16, 16));
        add(createHeader(), BorderLayout.NORTH);
        add(createMainColumns(), BorderLayout.CENTER);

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
        }
    }

    /** Cria uma fotografia completa da campanha para salvar somente ao dormir. */
    private Map<String, String> createSessionSnapshot() {
        Map<String, String> state = new LinkedHashMap<>();
        putSessionValue(state, "currentHp", currentHp);
        putSessionValue(state, "currentEnergy", currentEnergy);
        putSessionValue(state, "currentInfection", currentInfection);
        putSessionValue(state, "equippedWeapon", equippedWeapon);
        putSessionValue(state, "currentRoom", currentRoom);

        String[] booleanFields = {
            "ductPromptPending", "ductPromptShown", "doorUnlocked", "secondRoomVisited",
            "secondRoomDocumentsViewed", "secondRoomDoorsChecked", "leftDoorInvestigated",
            "rightDoorInvestigated", "rightDoorOpened", "knightEnergyWarning",
            "knightEncounterStarted", "knightWaitingAtRoom2", "knightDefeated",
            "knightBypassedAwaitingEntry", "thirdRoomCratesSearched", "thirdRoomVisited", "knightSkillUpgradeUsed", "knightSkillUpgradePending",
            "scientistKnifeCollected",
            "baseUnlocked", "gooWallPresent", "gooWallRemoved", "floorGooPresent",
            "ventilationSealed", "firstRoomContainerCollected", "improvisedArmorActive",
            "cardboardShieldActive", "shieldDefendingThisTurn", "exhaustionCheckPending",
            "equipmentBreakNeedsAcknowledgement", "ductsChecked", "documentsChecked",
            "capsuleChecked", "cameraChecked", "thirdDuctChecked", "secondDuctChecked",
            "touchedGoo", "inCombat", "enemyTurnPending", "gameOver", "gooEnemyDefeated",
            "gooAttached", "gooAttachedToFoot", "gooAttachedThisTurn", "gooBonusNextGrab",
            "defendingThisTurn", "infectionCheckDone", "persistentRerollAvailable",
            "combatTargetIsHuman", "knightGrabbed", "knightPrecisionAgilityPenalty"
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
            "exhaustionDifficulty", "gooAttempt", "infectionGraceDays", "gooEnemyHp",
            "gooDamageSinceAttachment", "lastDieSides", "lastDieResult", "breathsUsed",
            "efficientStrikeCounter", "gooConfusedTurns", "enemyDistractedTurns", "medicineBookReadProgress", "medicineBookBonus",
            "lastOrangeTreeCollectionDay", "knightGrabDamage", "knightLastGrabInfection", "knightChargeBonus", "knightStunTurns"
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
        putSessionValue(state, "lastRollSummary", lastRollSummary);
        putSessionValue(state, "lastDamageSummary", lastDamageSummary);
        putSessionValue(state, "lastEnemyNarrative", lastEnemyNarrative);
        putSessionValue(state, "storyTitle", currentStoryTitle);
        putSessionValue(state, "storyBody", currentStoryBody);
        putSessionValue(state, "eventHistory", eventLog == null ? "" : eventLog.getText());

        putSessionValue(state, "inventory.count", inventory.size());
        int inventoryIndex = 0;
        for (Map.Entry<String, Integer> entry : inventory.entrySet()) {
            putSessionValue(state, "inventory." + inventoryIndex + ".name", entry.getKey());
            putSessionValue(state, "inventory." + inventoryIndex + ".amount", entry.getValue());
            inventoryIndex++;
        }
        saveStringSet(state, "unlockedIdeaCrafts", unlockedIdeaCrafts);
        saveStringSet(state, "crateItemTypesCollected", crateItemTypesCollected);
        putSessionValue(state, "skillBonus.count", permanentSkillBonuses.size());
        int skillBonusIndex = 0;
        for (Map.Entry<String, Integer> entry : permanentSkillBonuses.entrySet()) {
            putSessionValue(state, "skillBonus." + skillBonusIndex + ".name", entry.getKey());
            putSessionValue(state, "skillBonus." + skillBonusIndex + ".value", entry.getValue());
            skillBonusIndex++;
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
            if (value != null && !value.isBlank()) target.add(value);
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
        if (state == null || state.isEmpty() || !state.containsKey("currentHp")) {
            return false;
        }

        String[] booleanFields = {
            "ductPromptPending", "ductPromptShown", "doorUnlocked", "secondRoomVisited",
            "secondRoomDocumentsViewed", "secondRoomDoorsChecked", "leftDoorInvestigated",
            "rightDoorInvestigated", "rightDoorOpened", "knightEnergyWarning",
            "knightEncounterStarted", "knightWaitingAtRoom2", "knightDefeated",
            "knightBypassedAwaitingEntry", "thirdRoomCratesSearched", "thirdRoomVisited", "knightSkillUpgradeUsed", "knightSkillUpgradePending",
            "scientistKnifeCollected",
            "baseUnlocked", "gooWallPresent", "gooWallRemoved", "floorGooPresent",
            "ventilationSealed", "firstRoomContainerCollected", "improvisedArmorActive",
            "cardboardShieldActive", "shieldDefendingThisTurn", "exhaustionCheckPending",
            "equipmentBreakNeedsAcknowledgement", "ductsChecked", "documentsChecked",
            "capsuleChecked", "cameraChecked", "thirdDuctChecked", "secondDuctChecked",
            "touchedGoo", "inCombat", "enemyTurnPending", "gameOver", "gooEnemyDefeated",
            "gooAttached", "gooAttachedToFoot", "gooAttachedThisTurn", "gooBonusNextGrab",
            "defendingThisTurn", "infectionCheckDone", "persistentRerollAvailable",
            "combatTargetIsHuman", "knightGrabbed", "knightPrecisionAgilityPenalty"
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
            "exhaustionDifficulty", "gooAttempt", "infectionGraceDays", "gooEnemyHp",
            "gooDamageSinceAttachment", "lastDieSides", "lastDieResult", "breathsUsed",
            "efficientStrikeCounter", "gooConfusedTurns", "enemyDistractedTurns", "medicineBookReadProgress", "medicineBookBonus",
            "lastOrangeTreeCollectionDay", "knightGrabDamage", "knightLastGrabInfection", "knightChargeBonus", "knightStunTurns"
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

        currentRoom = clamp(sessionInt(state, "currentRoom", currentRoom), 1, 3);
        currentDay = Math.max(1, currentDay);
        ideaDifficulty = Math.max(10, ideaDifficulty);
        maximumBoxDisassemblies = clamp(maximumBoxDisassemblies, 2, 3);
        currentHp = clamp(sessionInt(state, "currentHp", character.maxHp), 0, getMaxHp());
        currentEnergy = clamp(sessionInt(state, "currentEnergy", character.maxEnergy), 0, character.maxEnergy);
        currentInfection = clamp(sessionInt(state, "currentInfection", 0), 0, character.maxInfection);
        equippedWeapon = sessionString(state, "equippedWeapon", "Soco");

        gooStage = sessionEnum(state, "gooStage", GooStage.class, GooStage.UNSEEN);
        combatMenu = sessionEnum(state, "combatMenu", CombatMenu.class, CombatMenu.MAIN);
        combatOrigin = sessionEnum(state, "combatOrigin", CombatOrigin.class, CombatOrigin.INITIAL_DUCT);
        lastRollSummary = sessionString(state, "lastRollSummary", "Nenhuma rolagem realizada.");
        lastDamageSummary = sessionString(state, "lastDamageSummary", "Nenhum dano registrado.");
        lastEnemyNarrative = sessionString(state, "lastEnemyNarrative", "");
        currentStoryTitle = sessionString(state, "storyTitle", "CAMPANHA // DESCANSO");
        currentStoryBody = sessionString(state, "storyBody", "Você retoma a campanha a partir do último descanso.");

        inventory.clear();
        int itemCount = clamp(sessionInt(state, "inventory.count", 0), 0, 500);
        for (int index = 0; index < itemCount; index++) {
            String itemName = state.get("inventory." + index + ".name");
            int amount = sessionInt(state, "inventory." + index + ".amount", 0);
            if (itemName != null && !itemName.isBlank() && amount > 0) {
                inventory.put(itemName, amount);
            }
        }
        restoreStringSet(state, "unlockedIdeaCrafts", unlockedIdeaCrafts);
        restoreStringSet(state, "crateItemTypesCollected", crateItemTypesCollected);
        permanentSkillBonuses.clear();
        int skillBonusCount = clamp(sessionInt(state, "skillBonus.count", 0), 0, 50);
        for (int index = 0; index < skillBonusCount; index++) {
            String skillName = state.get("skillBonus." + index + ".name");
            int bonus = sessionInt(state, "skillBonus." + index + ".value", 0);
            if (skillName != null && !skillName.isBlank() && bonus != 0) {
                permanentSkillBonuses.put(skillName, bonus);
            }
        }
        for (int index = 0; index < assignedAbilities.length; index++) {
            assignedAbilities[index] = sessionString(state, "assignedAbility." + index, assignedAbilities[index]);
        }

        if (!"Soco".equals(equippedWeapon) && !hasItem(equippedWeapon)) {
            equippedWeapon = "Soco";
        }
        if (gameOver) {
            inCombat = false;
            enemyTurnPending = false;
            exhaustionCheckPending = false;
        }
        // A trava temporária de um segundo não deve ficar presa ao reabrir o programa.
        combatInputLocked = false;
        if (!inCombat) {
            enemyTurnPending = false;
            exhaustionCheckPending = false;
        }

        String savedHistory = state.get("eventHistory");
        if (eventLog != null && savedHistory != null && !savedHistory.isEmpty()) {
            eventLog.setText(savedHistory);
            eventLog.setCaretPosition(eventLog.getDocument().getLength());
            eventsSinceLastTrim = 0;
        }
        return true;
    }

    private void saveSessionAfterSleep() {
        boolean saved = CharacterSave.saveSession(createSessionSnapshot());
        if (saved) {
            addEvent("SISTEMA // Sessão salva automaticamente após dormir. O progresso, inventário e desbloqueios foram registrados.");
            CharacterSave.saveSession(createSessionSnapshot());
        } else {
            addEvent("SISTEMA // Não foi possível salvar a sessão após dormir. Verifique a pasta save.");
        }
    }

    private String getInitialNarrative() {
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
        mapCard.add(sectionHeading("> MAPA // GRADE DE 1 x 1 METRO"), BorderLayout.NORTH);
        mapCard.add(mapPanel, BorderLayout.CENTER);
        mapCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 195));
        mapCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(mapCard);
        content.add(Box.createVerticalStrut(10));

        inventoryText = createDynamicTextArea(3);
        content.add(createInventoryCard(inventoryText));
        content.add(Box.createVerticalStrut(10));
        content.add(createConditionCard());
        content.add(Box.createVerticalStrut(8));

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

    /** Centro: cena atual, botões de ação e registro cronológico. */
    private JPanel createGameplayPanel() {
        gameplayTerminalPanel = new TerminalPanel("CENA // SALA 01 // CONTENÇÃO");
        TerminalPanel panel = gameplayTerminalPanel;
        panel.setBorder(BorderFactory.createEmptyBorder(60, 16, 14, 16));
        panel.setLayout(new BorderLayout(0, 8));

        JPanel scenePanel = new JPanel(new BorderLayout(0, 8));
        scenePanel.setOpaque(false);
        JLabel sceneTitle = sectionHeading("> SITUAÇÃO ATUAL");
        scenePanel.add(sceneTitle, BorderLayout.NORTH);

        storyText = createStyledTextPane(14);
        JScrollPane storyScroll = new JScrollPane(storyText,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        storyScroll.setBorder(BorderFactory.createLineBorder(DIM_GREEN, 1));
        storyScroll.getViewport().setBackground(TERMINAL_BLACK);
        styleTerminalScrollBar(storyScroll);
        scenePanel.add(storyScroll, BorderLayout.CENTER);

        JPanel choiceArea = new JPanel(new BorderLayout(0, 6));
        choiceArea.setOpaque(false);
        choiceArea.add(sectionHeading("> AÇÕES DISPONÍVEIS"), BorderLayout.NORTH);
        // Uma coluna mantém cada ação dentro da largura disponível; o painel rola
        // verticalmente em telas estreitas em vez de cortar os botões nas laterais.
        optionsPanel = new VerticalScrollablePanel();
        optionsPanel.setLayout(new BoxLayout(optionsPanel, BoxLayout.Y_AXIS));
        optionsPanel.setOpaque(false);
        optionsScroll = new JScrollPane(optionsPanel,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        optionsScroll.setBorder(BorderFactory.createEmptyBorder());
        optionsScroll.setOpaque(false);
        optionsScroll.getViewport().setOpaque(false);
        optionsScroll.getViewport().setBackground(TERMINAL_BLACK);
        optionsScroll.getVerticalScrollBar().setUnitIncrement(20);
        styleTerminalScrollBar(optionsScroll);
        optionsScroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                refreshActionButtonWrapping();
            }
        });
        choiceArea.add(optionsScroll, BorderLayout.CENTER);
        // Altura moderada: em telas baixas, a lista mantém rolagem própria.
        choiceArea.setPreferredSize(new Dimension(100, 180));
        scenePanel.add(choiceArea, BorderLayout.SOUTH);

        JPanel historyPanel = new JPanel(new BorderLayout(0, 6));
        historyPanel.setOpaque(false);
        historyPanel.add(sectionHeading("> HISTÓRICO DE EVENTOS"), BorderLayout.NORTH);
        eventLog = createStyledTextPane(12);
        JScrollPane historyScroll = new JScrollPane(eventLog,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        historyScroll.setBorder(BorderFactory.createLineBorder(DIM_GREEN, 1));
        historyScroll.getViewport().setBackground(TERMINAL_BLACK);
        styleTerminalScrollBar(historyScroll);
        historyPanel.add(historyScroll, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, scenePanel, historyPanel);
        split.setResizeWeight(0.70);
        split.setDividerLocation(0.70);
        split.setDividerSize(5);
        split.setBorder(BorderFactory.createEmptyBorder());
        split.setOpaque(false);
        panel.add(split, BorderLayout.CENTER);
        return panel;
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
                .append(character.firstCharacteristicDescription);
        if (!character.secondCharacteristic.isEmpty()) {
            characteristics.append("\n\n")
                    .append(character.secondCharacteristic).append('\n')
                    .append(character.secondCharacteristicDescription);
        }
        details.add(createInfoCard("> CARACTERÍSTICAS", characteristics.toString()));
        details.add(Box.createVerticalStrut(9));
        details.add(createInfoCard("> TRAUMA", character.trauma + "\n"
                + character.traumaDescription));
        details.add(Box.createVerticalStrut(9));

        StringBuilder attributes = new StringBuilder();
        for (int i = 0; i < character.statNames.length; i++) {
            int value = i < character.statValues.length ? character.statValues[i] : 0;
            attributes.append(String.format("%-16s %d%n", character.statNames[i], value));
        }
        details.add(createInfoCard("> ATRIBUTOS", attributes.toString()));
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
        tabs.addTab("EQUIPAR ARMA", equipmentScroll);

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
        JLabel hint = new JLabel("Selecione uma arma para equipar. Pode trocar durante o combate.");
        hint.setFont(rpgFont(10, Font.PLAIN));
        hint.setForeground(DIM_GREEN);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(hint);
        content.add(Box.createVerticalStrut(12));
        return content;
    }


    private String buildSkillSheetText() {
        StringBuilder skills = new StringBuilder();
        for (String skillName : character.skillNames) {
            skills.append(String.format("%-16s %d%n", skillName, getSkillValue(skillName)));
        }
        if (medicineBookBonus > 0) {
            skills.append("\nBÔNUS DO LIVRO: +").append(medicineBookBonus)
                    .append(" em Medicina (progresso atual: ")
                    .append(medicineBookReadProgress).append("/3).");
        } else if (medicineBookReadProgress > 0) {
            skills.append("\nLIVRO DE MEDICINA: progresso ")
                    .append(medicineBookReadProgress).append("/3.");
        }
        return skills.toString();
    }

    private void refreshSkillSheet() {
        if (skillSheetText != null) {
            skillSheetText.setText(buildSkillSheetText());
            skillSheetText.setCaretPosition(0);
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

        String[] choices = {"— NENHUMA —", "SUPER CHUTE", "RESPIRAR", "CONVERSAR"};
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
                if (updatingAbilitySlots) return;
                String selected = (String) selector.getSelectedItem();
                if (selected == null) return;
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
        if (abilitySlotSelectors.isEmpty()) return;
        updatingAbilitySlots = true;
        for (int index = 0; index < Math.min(abilitySlotSelectors.size(), assignedAbilities.length); index++) {
            abilitySlotSelectors.get(index).setSelectedItem(assignedAbilities[index]);
        }
        updatingAbilitySlots = false;
    }

    private void refreshEquipmentPanel() {
        if (equipmentPanel == null) return;
        equipmentPanel.removeAll();
        equippedWeaponLabel.setText("<html><b>&gt; ARMA EQUIPADA: " + equippedWeapon.toUpperCase()
                + " (1d" + getWeaponDie(equippedWeapon) + ")</b></html>");
        equipmentPanel.add(equippedWeaponLabel);
        equipmentPanel.add(Box.createVerticalStrut(12));
        JLabel hint = new JLabel("Selecione uma arma para equipar. Pode trocar durante o combate.");
        hint.setFont(rpgFont(10, Font.PLAIN));
        hint.setForeground(DIM_GREEN);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        equipmentPanel.add(hint);
        equipmentPanel.add(Box.createVerticalStrut(12));
        String[] weapons = {"Soco", "Canivete", "Faca", "Bastão de choque"};
        for (String weapon : weapons) {
            boolean available = "Soco".equals(weapon) || hasItem(weapon);
            if (!available) {
                continue; // Não exibe armas que o personagem ainda não possui.
            }

            boolean equipped = weapon.equals(equippedWeapon);
            String label = "> " + weapon.toUpperCase() + "  [1d" + getWeaponDie(weapon) + "]"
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
                    addEvent("EQUIPAMENTO // Arma equipada: **" + weapon + "** (1d" + getWeaponDie(weapon) + ").");
                    refreshEquipmentPanel();
                }
            });
            equipmentPanel.add(equip);
            equipmentPanel.add(Box.createVerticalStrut(8));
        }
        equipmentPanel.revalidate();
        equipmentPanel.repaint();
    }

    private int getWeaponDie(String weapon) {
        switch (weapon) {
            case "Bastão de choque": return 10;
            case "Faca": return 7;
            case "Canivete": return 6;
            default: return 4;
        }
    }

    private int getWeaponAttackEnergyCost() {
        return "Bastão de choque".equals(equippedWeapon) ? 2 : 1;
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
        card.add(body, BorderLayout.CENTER);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 180));
        return card;
    }

    private JPanel createConditionCard() {
        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setOpaque(true);
        card.setBackground(TERMINAL_BLACK);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DIM_GREEN, 1),
                BorderFactory.createEmptyBorder(9, 10, 9, 10)));

        JLabel title = sectionHeading("> CONDIÇÃO ATUAL");
        card.add(title, BorderLayout.NORTH);
        conditionLabel = new JLabel("ESTÁVEL");
        conditionLabel.setFont(rpgFont(13, Font.BOLD));
        conditionLabel.setForeground(TERMINAL_GREEN);
        card.add(conditionLabel, BorderLayout.CENTER);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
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

        final boolean[] expanded = {true};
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
        String location = currentRoom == 1 ? "Sala de contenção / base"
                : currentRoom == 2 ? "Sala circular / corredor direito" : "Sala 03 / laranjeira";
        StringBuilder status = new StringBuilder();
        status.append("Nome: ").append(character.name)
                .append("\nIdade: ").append(character.age)
                .append("\nClasse: ").append(character.className)
                .append("\nLocal: ").append(location)
                .append("\nEstado: ").append(gameOver ? "GAME OVER"
                        : (inCombat ? (enemyTurnPending ? "Aguardando turno da gosma" : "Em combate")
                        : (currentRoom == 1 && baseUnlocked ? "Base improvisada" : "Explorando")));
        if (gooAttached) {
            status.append("\nGosma grudada: ").append(gooAttachedToFoot ? "pé" : "mão/braço");
        }
        if (infectionGraceDays > 0) {
            status.append("\nMente resiliente: +").append(infectionGraceDays).append(" dia");
        }
        status.append("\nDia: ").append(currentDay);
        if (improvisedArmorActive) {
            status.append("\nArmadura: infecção absorvida ")
                    .append(armorInfectionAbsorbed).append("/15%, dano recebido ")
                    .append(armorPhysicalDamageTaken).append("/2.");
        }
        if (cardboardShieldActive) {
            status.append("\nEscudo: infecção absorvida ")
                    .append(shieldInfectionAbsorbed).append("/20%, dano bloqueado ")
                    .append(shieldPhysicalDamageAbsorbed).append("/3.");
        }
        if (inCombat && currentEnergy * 5 < character.maxEnergy) {
            status.append("\nExaustão: teste após turno inimigo (dificuldade > ")
                    .append(exhaustionDifficulty).append(").");
        }
        status.append("\nÚltima rolagem: ").append(lastRollSummary);
        status.append("\nÚltimo dano: ").append(lastDamageSummary);
        if (inCombat) {
            status.append("\n").append(isKnightCombat() ? "Knight Latex: " : "Gosma: ")
                    .append(gooEnemyHp).append(isKnightCombat() ? "/28 HP" : "/14 HP");
            if (knightGrabbed) {
                status.append("\nKnight Latex: agarrando você (8 de dano para soltar)");
                status.append("\nInfecção pelo agarro no último turno: +")
                        .append(knightLastGrabInfection).append("%.");
            }
            if (knightPrecisionAgilityPenalty) status.append("\nLátex nos movimentos: -1 em precisão e agilidade");
            if (knightStunTurns > 0) status.append("\nAtordoado: ").append(knightStunTurns).append(" turno");
        }
        situationText.setText(status.toString());
        situationText.setCaretPosition(0);
        if (mapPanel != null) {
            mapPanel.setMapState(currentRoom, secondRoomVisited, thirdRoomVisited,
                    leftDoorInvestigated, rightDoorInvestigated || rightDoorOpened);
        }
        if (gameplayTerminalPanel != null) {
            gameplayTerminalPanel.setHeader(currentRoom == 1
                    ? "CENA // SALA 01 // CONTENÇÃO"
                    : currentRoom == 2 ? "CENA // SALA 02 // LABORATÓRIO CIRCULAR"
                    : "CENA // SALA 03 // LARANJEIRA");
        }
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
                builder.append("Garrafa de álcool: ").append(entry.getValue()).append("g");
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

    private void addItem(String itemName, int amount) {
        if (itemName == null || itemName.isBlank() || amount <= 0) {
            return;
        }
        inventory.merge(itemName, amount, Integer::sum);
        updateInventoryDisplay();
        refreshEquipmentPanel();
    }

    private boolean hasItem(String itemName) {
        return inventory.getOrDefault(itemName, 0) > 0;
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
        updateInventoryDisplay();
        if (!hasItem(equippedWeapon) && !"Soco".equals(equippedWeapon)) {
            equippedWeapon = "Soco";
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

        JPanel itemList = new JPanel();
        itemList.setOpaque(false);
        itemList.setLayout(new BoxLayout(itemList, BoxLayout.Y_AXIS));
        if (inventory.isEmpty()) {
            itemList.add(createOptionNotice("Seu inventário está vazio.", DIM_GREEN, 2));
        } else {
            for (Map.Entry<String, Integer> entry : inventory.entrySet()) {
                itemList.add(createInventoryRow(dialog, entry.getKey(), entry.getValue(), combatContext));
                itemList.add(Box.createVerticalStrut(8));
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
        dialog.setSize(540, 500);
        dialog.setLocationRelativeTo(owner == null ? this : owner);
        dialog.setVisible(true);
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
                ? "Garrafa de álcool  [" + quantity + "g]"
                : itemName + (quantity > 1 ? "  x" + quantity : "");
        JLabel name = new JLabel(info);
        name.setFont(rpgFont(13, Font.BOLD));
        name.setForeground(TERMINAL_GREEN);
        row.add(name, BorderLayout.CENTER);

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
        detail.setRows(calculateWrappedRows(description, detail.getFontMetrics(detail.getFont()), 430));
        row.add(detail, BorderLayout.SOUTH);

        String actionLabel = null;
        Runnable action = null;
        if ("Laranjas".equals(itemName)) {
            actionLabel = "COMER";
            action = () -> useOrange(dialog, openedDuringCombat);
        } else if ("Desinfetante".equals(itemName)) {
            actionLabel = "USAR DESINFETANTE";
            action = () -> useDisinfectant(dialog, openedDuringCombat);
        } else if ("Suco de laranja".equals(itemName)) {
            actionLabel = "BEBER";
            action = () -> useOrangeJuice(dialog, openedDuringCombat);
        } else if ("Livro de medicina".equals(itemName)) {
            actionLabel = "LER UMA PARTE  [9 ENERGIA]";
            action = () -> useMedicineBook(dialog, openedDuringCombat);
        } else if ("Avião de papel".equals(itemName)) {
            actionLabel = "USAR AVIÃO DE PAPEL";
            action = () -> usePaperAirplane(dialog, openedDuringCombat);
        } else if ("Cartão de acesso nível 2".equals(itemName)
                && currentRoom == 1 && !doorUnlocked && !inCombat) {
            actionLabel = "USAR CARTÃO";
            action = () -> useAccessCard(dialog);
        }

        if (actionLabel != null) {
            JButton use = createButton("> " + actionLabel, 11);
            final Runnable inventoryAction = action;
            boolean canUseDuringCurrentCombatState = !openedDuringCombat
                    || (!enemyTurnPending && !combatInputLocked);
            boolean hasEffect = !"Desinfetante".equals(itemName) || currentInfection > 0;
            boolean enoughEnergy = !"Livro de medicina".equals(itemName) || currentEnergy > 9;
            boolean correctContext = !"Avião de papel".equals(itemName) || (openedDuringCombat && inCombat);
            use.setEnabled(canUseDuringCurrentCombatState && hasEffect && enoughEnergy && correctContext);
            if (!canUseDuringCurrentCombatState) {
                use.setToolTipText("Aguarde seu próximo turno para usar um item.");
            } else if (!hasEffect) {
                use.setToolTipText("Você não possui infecção para remover.");
            } else if (!enoughEnergy) {
                use.setToolTipText("É necessário ter mais de 9 de energia para ler.");
            } else if (!correctContext) {
                use.setToolTipText("O avião de papel só pode ser usado durante uma luta.");
            }
            use.addActionListener(event -> inventoryAction.run());
            row.add(use, BorderLayout.EAST);
        }
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        updateInventoryRowHeight(row, detail, description);

        // Recalcula a altura se a janela do inventário mudar de largura.
        row.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                int availableWidth = Math.max(180, row.getWidth() - 34);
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
        int availableWidth = row.getWidth() > 0 ? Math.max(180, row.getWidth() - 34) : 430;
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
        switch (itemName) {
            case "Laranjas": return "Comida improvisada. Recupera 5 de energia ao comer; em combate, consumir ocupa seu turno.";
            case "Lanterna": return "Uma lanterna portátil. Pode ajudar a enxergar áreas sem iluminação.";
            case "Livro de medicina": return "Um livro que pode te ajudar a cuidar melhor dos seus machucados, ou a retirar a infecção com mais facilidade. Cada leitura custa 9 de energia; progresso atual: "
                    + medicineBookReadProgress + "/3 partes para ganhar +1 em Medicina. Bônus acumulado: +" + medicineBookBonus + ".";
            case "Papéis": return "Folhas e anotações que podem servir como material para algumas receitas.";
            case "Avião de papel": return "Um avião de papel improvisado. Durante uma luta, pode distrair o inimigo por um turno. O teste usa 1d20 + Pontaria.";
            case "Papelão": return "Papelão solto, útil para manipular a gosma ou improvisar proteções simples.";
            case "Pedaços de papelão": return "Pedaços separados das caixas. Podem ser usados em crafts e estruturas improvisadas.";
            case "Cacos de plástico": return "Fragmentos rígidos da cápsula. Podem ajudar a retirar gosma ou improvisar ferramentas.";
            case "Faca": return "Uma faca de laboratório. Arma de combate que causa 1d7 de dano, além do bônus de Força.";
            case "Canivete": return "Um canivete simples. Arma de combate que causa 1d6 de dano, além do bônus de Força.";
            case "Bastão de choque": return "Um bastão elétrico. Arma de combate que causa 1d10 de dano, além do bônus de Força.";
            case "Seringa de látex": return "Uma seringa suspeita, carregada com látex. Pode ser usada para ameaçar humanos, caso ainda encontre algum.";
            case "Saco de algodão 500g": return "Um saco com meio quilo de algodão. Pode servir como travesseiro improvisado e garantir +3 de energia ao dormir.";
            case "Cartão de acesso nível 2": return "Um cartão que tem acesso a poucas salas, mas ainda pode ser útil dependendo do setor a qual você está.";
            case "Pano limpo": return "Um pano usado para limpar as coisas utilizadas em testes. Também pode servir no preparo de desinfetante.";
            case "Pedaços de tecido": return "Pedaços de roupas e panos rasgados. Dois pedaços podem substituir um pano limpo no preparo de desinfetante.";
            case "Grampos de metal": return "Provavelmente seguraram muitas páginas antes de acabar nas caixas. Podem ajudar a improvisar um lockpick.";
            case "Garrafa de álcool 200g": return "Álcool de laboratório. O Cientista consegue utilizar 50g para preparar desinfetante.";
            case "Desinfetante": return "Muito útil! Ajuda a retardar a infecção e é uma das poucas formas de removê-la. Quanto mais avançada a infecção, menor é o efeito. Autocontrole e Medicina melhoram o resultado.";
            case "Lockpick improvisado": return "Uma ferramenta frágil feita de plástico ou metal. Pode tentar abrir algumas portas ou caixas, mas o uso errado pode machucar você.";
            case "Armadura improvisada": return "Uma proteção de papelão. Concede +2 HP e absorve até 15 pontos de infecção antes de ficar inutilizável. Quebra após você receber 2 de dano físico no total.";
            case "Escudo de papelão": return "Isso pode servir por um breve período de tempo, é melhor ter do que não ter... Ao defender, bloqueia dano e infecção até absorver 3 de dano ou 20 pontos de infecção.";
            case "Cama de algodão": return "Melhor que apenas um simples travesseiro... Ao dormir nela, a energia recuperada recebe multiplicador de 1,2x e +2 adicionais; também recupera +2 HP.";
            case "Recipiente": return "Um frasco de vidro vazio, adequado para misturar e guardar uma pequena quantidade de suco.";
            case "Suco de laranja": return "Uma mistura improvisada de laranjas. Recupera entre 12 e 22 de energia, dependendo da Destreza e do resultado do preparo.";
            default: return "Item armazenado.";
        }
    }

    private void useMedicineBook(JDialog dialog, boolean openedDuringCombat) {
        if (!hasItem("Livro de medicina")) return;
        dialog.dispose();
        if (!spendEnergy(9, "ler uma parte do Livro de medicina")) return;

        medicineBookReadProgress++;
        String result;
        if (medicineBookReadProgress >= 3) {
            medicineBookReadProgress = 0;
            medicineBookBonus++;
            result = "Você termina de estudar as três partes e finalmente entende melhor algumas técnicas médicas. "
                    + "Sua perícia Medicina aumentou em **+1**! Bônus acumulado do livro: **+" + medicineBookBonus + "**.";
            addEvent("LIVRO DE MEDICINA // Três leituras concluídas. Medicina recebeu **+1** permanente. Bônus do livro: +"
                    + medicineBookBonus + ".");
        } else {
            result = "Você lê mais uma parte do livro e aprende alguns procedimentos úteis. "
                    + "Progresso para melhorar Medicina: **" + medicineBookReadProgress + "/3**. "
                    + "Ainda precisa ler " + (3 - medicineBookReadProgress) + " vez(es).";
            addEvent("LIVRO DE MEDICINA // Parte lida. Progresso: **" + medicineBookReadProgress + "/3**. Energia gasta: 9.");
        }
        refreshSkillSheet();
        updateInventoryDisplay();
        setStory("INVENTÁRIO // LIVRO DE MEDICINA", result);
        if (openedDuringCombat && inCombat) {
            finishPlayerTurn();
        } else {
            rebuildRoomOptions();
        }
    }

    private void useOrange(JDialog dialog, boolean openedDuringCombat) {
        if (!hasItem("Laranjas")) {
            return;
        }
        dialog.dispose();
        removeItem("Laranjas", 1);
        int before = currentEnergy;
        currentEnergy = clamp(currentEnergy + 5, 0, character.maxEnergy);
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

    private void useOrangeJuice(JDialog dialog, boolean openedDuringCombat) {
        if (!hasItem("Suco de laranja")) {
            return;
        }
        dialog.dispose();
        removeItem("Suco de laranja", 1);
        int die = rollDie(20);
        int dexterity = getStatModifier("Destreza");
        int rolled = die + dexterity;
        int recovery = clamp(rolled, 12, 22);
        int before = currentEnergy;
        currentEnergy = clamp(currentEnergy + recovery, 0, character.maxEnergy);
        int actual = currentEnergy - before;
        updateStatusDisplay();
        setStory("INVENTÁRIO // SUCO DE LARANJA", "Você bebe o suco improvisado. O sabor é estranho, "
                + "mas a mistura parece funcionar. Energia recuperada: **" + actual + "**.");
        addEvent("INVENTÁRIO // Suco: 1d20 (" + die + ") + modificador de Destreza (" + formatSigned(dexterity)
                + ") = " + rolled + "; recuperação ajustada para " + recovery
                + ". Energia efetivamente recuperada: **" + actual + "**.");
        if (openedDuringCombat && inCombat) {
            finishPlayerTurn();
        } else {
            rebuildRoomOptions();
        }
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
        if (success) enemyDistractedTurns = 1;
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

    private int getMaxHp() {
        return character.maxHp + (improvisedArmorActive ? 2 : 0);
    }

    private void updateStatusDisplay() {
        int maxHp = getMaxHp();
        hpValue.setText(currentHp + " / " + maxHp);
        energyValue.setText(currentEnergy + " / " + character.maxEnergy);
        infectionValue.setText(currentInfection + " / " + character.maxInfection);
        hpBar.setValue(percent(currentHp, maxHp));
        energyBar.setValue(percent(currentEnergy, character.maxEnergy));
        infectionBar.setValue(percent(currentInfection, character.maxInfection));

        String condition;
        if (currentHp <= 0) {
            condition = "MORTO";
        } else if (percent(currentHp, maxHp) <= 30) {
            condition = "FERIMENTOS CRÍTICOS";
        } else if (currentInfection > 0) {
            condition = "INFECÇÃO DETECTADA";
        } else if (percent(currentEnergy, character.maxEnergy) <= 20) {
            condition = "EXAUSTO";
        } else {
            condition = "ESTÁVEL";
        }
        conditionLabel.setText(condition);
    }

    private int percent(int value, int maximum) {
        if (maximum <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(100, (int) Math.round(value * 100.0 / maximum)));
    }

    private void setStory(String title, String body) {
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
                if (next != null) next.run();
            });
        } else if (inCombat) {
            rebuildCombatOptions();
            return;
        } else if (currentRoom == 2) {
            rebuildSecondRoomOptions();
        } else if (currentRoom == 3) {
            rebuildThirdRoomOptions();
        } else {
            rebuildFirstRoomOptions();
        }

        optionsPanel.revalidate();
        optionsPanel.repaint();
        if (optionsScroll != null) {
            optionsScroll.revalidate();
            optionsScroll.getVerticalScrollBar().setValue(0);
        }
        updateSituationDisplay();
    }

    private void rebuildFirstRoomOptions() {
        if (gooStage == GooStage.ATTACHED_FIRST) {
            addEnergyActionOption("RESISTIR!  [3 ENERGIA]", 3, this::resistGooFirstAttempt);
            return;
        }
        if (gooStage == GooStage.RETRY) {
            addEnergyActionOption("TENTAR NOVAMENTE  [5 ENERGIA]", 5, this::resistGooSecondAttempt);
            return;
        }
        if (gooStage == GooStage.OFFER) {
            addActionOption("TOCAR NA GOSMA", this::touchGoo);
            addActionOption("DEIXAR A GOSMA", this::leaveGoo);
            return;
        }
        if (gooStage == GooStage.WARNING) {
            addActionOption("TOCAR MESMO ASSIM", this::confirmGooTouch);
            addActionOption("DEIXAR A GOSMA", this::leaveGoo);
            return;
        }

        if (!gooEnemyDefeated) {
            if (!ductsChecked) addActionOption("VERIFICAR OS DUTOS", this::checkDucts);
            if (!documentsChecked) {
                String label = "Sujeito de Teste".equalsIgnoreCase(character.className)
                        ? "VERIFICAR OS PAPÉIS" : "VERIFICAR OS DOCUMENTOS";
                addActionOption(label, this::checkDocuments);
            }
            if (!capsuleChecked) addActionOption("VERIFICAR A CÁPSULA", this::checkCapsule);
            if (!cameraChecked) addActionOption("VERIFICAR A MÁQUINA DE FOTOS", this::checkCamera);
            if (gooStage == GooStage.UNSEEN) addActionOption("VERIFICAR A GOSMA", this::inspectGoo);
        }

        if (ductPromptPending) {
            addActionOption("CONTINUAR", this::showDuctPrompt);
        } else if (ductPromptShown && !secondDuctChecked && allInitialInspectionsDone()) {
            addActionOption("VERIFICAR OS DUTOS NOVAMENTE", this::checkDuctsAgain);
        } else if (secondDuctChecked && !gooEnemyDefeated) {
            addActionOption("LUTAR", () -> startCombat(CombatOrigin.INITIAL_DUCT));
        } else if (gooEnemyDefeated && !thirdDuctChecked) {
            addActionOption("VERIFICAR O DUTO PELA TERCEIRA VEZ", this::checkDuctsThirdTime);
        }

        if (doorUnlocked || thirdDuctChecked || knightWaitingAtRoom2) {
            addActionOption("PROSSEGUIR PARA A PRÓXIMA SALA", () -> enterSecondRoom(false, null));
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
        if (!firstRoomContainerCollected && unlockedIdeaCrafts.contains("Suco de laranja")) {
            addActionOption("PEGAR RECIPIENTE DE VIDRO  [1/3]", this::collectFirstRoomContainer);
        }
        if (!ventilationSealed && gooWallPresent) {
            boolean materialAvailable = hasRemovalMaterial();
            if (!materialAvailable) {
                addActionOption("RETIRAR A GOSMA DA PAREDE  [4 ENERGIA]", false,
                        "É necessário ter um caco de plástico ou pedaço de papelão.", this::removeWallGoo);
            } else {
                addEnergyActionOption("RETIRAR A GOSMA DA PAREDE  [4 ENERGIA]",
                        4, this::removeWallGoo);
            }
        }
        if (!ventilationSealed && floorGooPresent) {
            addEnergyActionOption("RETIRAR VESTÍGIOS DE GOSMA DO CHÃO  [6 ENERGIA]",
                    6, this::cleanFloorGoo);
        }
        if (!ventilationSealed) {
            boolean hasSealMaterial = canSealVentilation();
            String sealLabel = ventilationDismantlingCharges > 0
                    ? "TAMPAR A VENTILAÇÃO  [5 ENERGIA + 1 CARGA]"
                    : "TAMPAR A VENTILAÇÃO  [5 ENERGIA + 6 PAPELÃO]";
            if (!hasSealMaterial) {
                addActionOption(sealLabel, false,
                        "É necessário ter uma carga de desmontagem das caixas ou 6 pedaços de papelão.",
                        this::sealVentilation);
            } else {
                addEnergyActionOption(sealLabel, 5, this::sealVentilation);
            }
        }
        addActionOption("CRAFTAR ALGO", this::openCraftHud);
        if (hasRemainingIdeaCrafts()) {
            boolean available = currentDay - lastIdeaDay >= 2;
            addActionOption("PENSAR EM ALGUMA IDEIA  [1 USO A CADA 2 DIAS]", available,
                    available ? "Tentar desenvolver uma nova receita."
                            : "Você precisa esperar até completar dois dias desde a última tentativa.",
                    this::thinkOfIdea);
        }
        addActionOption(hasItem("Cama de algodão") ? "DORMIR NA CAMA DE ALGODÃO" : "DORMIR",
                this::sleepAtBase);
    }

    private void rebuildSecondRoomOptions() {
        if (secondRoomDocumentPage >= 0) {
            addActionOption("PRÓXIMO DOCUMENTO", this::showNextSecondRoomDocument);
            addActionOption("PARAR DE LER", () -> {
                secondRoomDocumentPage = -1;
                rebuildRoomOptions();
            });
            return;
        }
        if (knightEnergyWarning) {
            addActionOption("PROSSEGUIR E ABRIR A PORTA", this::confirmOpenRightDoor);
            addActionOption("VOLTAR", () -> {
                knightEnergyWarning = false;
                setStory("PORTA DA DIREITA // AGUARDANDO", "Você decide esperar antes de entrar no corredor.");
                rebuildRoomOptions();
            });
            return;
        }
        if (knightEncounterStarted && !knightDefeated) {
            addActionOption("LUTAR", () -> startKnightCombat(false));
            addActionOption("FUGIR", this::fleeFromKnight);
            return;
        }
        if (knightBypassedAwaitingEntry) {
            addActionOption("ENTRAR NA SALA À DIREITA", this::enterThirdRoom);
            addActionOption("VOLTAR À SUA BASE/PRIMEIRA SALA", this::returnToFirstRoom);
            return;
        }
        if (knightDefeated && thirdRoomVisited) {
            addActionOption("VOLTAR À SALA 03 // LARANJEIRA", () -> {
                currentRoom = 3;
                setStory("SALA 03 // LARANJEIRA", "Você retorna à sala da laranjeira e às caixas que deixou para trás.");
                rebuildRoomOptions();
            });
        }

        if (!secondRoomDocumentsViewed) {
            String documentLabel = documentsChecked
                    ? "VER OS DOCUMENTOS NOVAMENTE" : "VER OS DOCUMENTOS";
            addActionOption(documentLabel, this::startSecondRoomDocuments);
        }
        if ("Cientista".equalsIgnoreCase(character.className)
                && !scientistKnifeCollected) {
            addActionOption("PEGAR A FACA DA MESA", this::pickUpScientistKnife);
        }
        if (secondRoomCrateSearches == 0) {
            addEnergyActionOption("PROCURAR UTILITÁRIOS NAS CAIXAS  [4 ENERGIA]",
                    4, this::searchSecondRoomCrates);
        } else if (secondRoomCrateSearches == 1) {
            addEnergyActionOption("PROCURAR NAS CAIXAS NOVAMENTE  [10 ENERGIA]",
                    10, this::searchSecondRoomCrates);
        }
        if (secondRoomCrateSearches >= 2 && secondRoomBoxDisassemblies < maximumBoxDisassemblies) {
            addEnergyActionOption("DESMONTAR AS CAIXAS DE PAPELÃO  [3 ENERGIA]  "
                    + "(" + secondRoomBoxDisassemblies + "/" + maximumBoxDisassemblies + ")", 3, this::disassembleCardboardBoxes);
        }
        if (unlockedIdeaCrafts.contains("Suco de laranja") && secondRoomContainersCollected < 2) {
            addActionOption("PEGAR RECIPIENTES DE VIDRO  [" + (secondRoomContainersCollected + 1)
                    + "/2]", this::collectSecondRoomContainers);
        }
        if (!leftDoorInvestigated) {
            addActionOption("INVESTIGAR A PORTA DA ESQUERDA", this::investigateLeftDoor);
        }
        if (!rightDoorInvestigated) {
            addActionOption("INVESTIGAR A PORTA DA DIREITA", this::investigateRightDoor);
        }
        if (rightDoorInvestigated && !rightDoorOpened) {
            addActionOption("ABRIR A PORTA DA DIREITA", this::openRightDoor);
        }
        addActionOption(knightDefeated ? "VOLTAR À SUA BASE/PRIMEIRA SALA" : "VOLTAR À SALA ANTERIOR",
                this::returnToFirstRoom);
    }

    private void rebuildThirdRoomOptions() {
        if (lastOrangeTreeCollectionDay < currentDay) {
            addActionOption("COLETAR 1 LARANJA DA ÁRVORE", this::collectOrangeTreeOrange);
        } else {
            addActionOption("ÁRVORE DE LARANJAS // JÁ COLETADA HOJE", false,
                    "Você já pegou uma laranja hoje. Volte depois de dormir.", () -> { });
        }
        if (!thirdRoomCratesSearched) {
            addActionOption("PROCURAR NAS CAIXAS", this::searchThirdRoomCrates);
        }
        addActionOption("VOLTAR À SUA BASE/PRIMEIRA SALA", this::returnToFirstRoom);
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
        addSkillUpgradeButton(choices, dialog, "Autocontrole", "Autocontrole", "> Aprimorar autocontrole +1");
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
        if (!knightSkillUpgradePending || knightSkillUpgradeUsed) return;
        knightSkillUpgradePending = false;
        knightSkillUpgradeUsed = true;
        permanentSkillBonuses.merge(skillName, 1, Integer::sum);
        refreshSkillSheet();
        String result = "Você reflete sobre o encontro com o Knight Latex e desenvolve melhor sua "
                + displayName + ". A perícia recebeu **+1** permanentemente.";
        setStory("PROGRESSO // PERÍCIA APRIMORADA", result);
        addEvent("PROGRESSÃO // Perícia " + skillName + " recebeu +1. Bônus permanente aplicado.");
        dialog.dispose();
        rebuildRoomOptions();
    }

    private void collectOrangeTreeOrange() {
        if (currentRoom != 3 || lastOrangeTreeCollectionDay >= currentDay) return;
        lastOrangeTreeCollectionDay = currentDay;
        addItem("Laranjas", 1);
        String result = "Supreendentemente a árvore produz laranja até que rapidamente, dá para manter uma pequena dieta dessa forma, mas por disciplina você pega apenas 1 por dia, para evitar de acabar perdendo todas de uma vez";
        setStory("SALA 03 // LARANJEIRA", result);
        addEvent("INVENTÁRIO // Você coletou 1 laranja da árvore no dia " + currentDay + ".");
        rebuildRoomOptions();
    }

    private void searchThirdRoomCrates() {
        if (currentRoom != 3 || thirdRoomCratesSearched) return;
        thirdRoomCratesSearched = true;
        int die = rollDie(20);
        int luck = getStatModifier("Sorte");
        int perception = getSkillValue("Percepção");
        int total = die + luck + perception;
        int desiredTypes = Math.min(3, total <= 5 ? 1 : total <= 10 ? 2 : 3);
        List<String> available = new ArrayList<>(List.of(
                "Laranjas", "Papéis", "Papelão", "Pedaços de tecido"));
        if (total >= 12 && rollPercentage(45, "chance de encontrar itens raros nas caixas da sala 03")) {
            available.addAll(List.of("Lanterna", "Seringa de látex", "Saco de algodão 500g",
                    "Pano limpo", "Grampos de metal", "Garrafa de álcool 200g", "Livro de medicina"));
        }
        if (total >= 18 && rollPercentage(12, "chance de encontrar desinfetante muito raro nas caixas da sala 03")) {
            available.add("Desinfetante");
        }
        java.util.Collections.shuffle(available, RANDOM);
        List<String> found = new ArrayList<>();
        for (String item : available) {
            if (found.size() >= desiredTypes) break;
            found.add(item);
        }
        StringBuilder result = new StringBuilder("Você se aproxima das caixas atrás da árvore e começa a procurar algo útil.\n\n")
                .append("Teste de loot: **1d20 (").append(die).append(") + Sorte (")
                .append(formatSigned(luck)).append(") + Percepção (").append(perception)
                .append(") = ").append(total).append("**.\n\n");
        if (found.isEmpty()) {
            result.append("Você procura por um tempo, mas não encontra nada que pareça útil.");
        } else {
            for (String item : found) {
                int amount;
                switch (item) {
                    case "Laranjas": amount = randomBetween(1, 5); break;
                    case "Papéis": amount = randomBetween(5, 20); break;
                    case "Papelão": amount = randomBetween(2, 6); break;
                    case "Pedaços de tecido": amount = randomBetween(2, 5); break;
                    case "Pano limpo": amount = randomBetween(1, 2); break;
                    case "Grampos de metal": amount = randomBetween(2, 5); break;
                    case "Desinfetante": amount = randomBetween(1, 2); break;
                    case "Garrafa de álcool 200g": amount = 200; break;
                    default: amount = 1; break;
                }
                addItem(item, amount);
                result.append("- **").append(item).append(" x")
                        .append("Garrafa de álcool 200g".equals(item) ? "1" : amount).append("**\n");
            }
            result.append("\nVocê guarda tudo que conseguiu encontrar. Não há mais nada nas caixas que valha a pena procurar.");
        }
        result.append("\n\nVocê só conseguirá fazer essa busca uma vez.");
        setStory("SALA 03 // CAIXAS", result.toString());
        addEvent("EXPLORAÇÃO // Caixas da sala 03 vasculhadas. Loot: "
                + (found.isEmpty() ? "nenhum" : String.join(", ", found))
                + ". Teste: 1d20 (" + die + ") + Sorte (" + formatSigned(luck)
                + ") + Percepção (" + perception + ") = " + total + ".");
        rebuildRoomOptions();
    }

    private boolean allInitialInspectionsDone() {
        return ductsChecked && documentsChecked && capsuleChecked && cameraChecked;
    }

    private void rebuildCombatOptions() {
        optionsPanel.removeAll();
        if (combatInputLocked) {
            optionsPanel.add(createOptionNotice(
                    enemyTurnPending ? (isKnightCombat() ? "O KNIGHT LATEX ESTÁ SE MOVENDO..." : "A GOSMA ESTÁ SE MOVENDO...") : "AGUARDE...",
                    new Color(220, 240, 255), 2));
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
                        addActionOption("RESPIRAR  [REGENERA 1d2 + MEDICINA DE ENERGIA]", canBreathe,
                                breathsUsed >= 3 ? "Você já usou Respirar 3 vezes nesta luta."
                                        : "Respirar exige pelo menos 50% de HP.", this::combatBreathe);
                        break;
                    }
                    case "SUPER CHUTE": {
                        boolean canKick = !knightGrabbed;
                        addActionOption("SUPER CHUTE  [90% DE ACERTO | 6 ENERGIA]",
                                canKick && currentEnergy > 6,
                                knightGrabbed ? "Indisponível enquanto o Knight Latex mantém você agarrado."
                                        : currentEnergy <= 6 ? "É necessário ter mais de 6 de energia." : "Selecionar esta ação.",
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
            addActionOption("NADA...", this::combatDoNothing);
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
                    (isKnightCombat() ? "KNIGHT LATEX // HP: " + gooEnemyHp + "/28"
                            : "GOSMA BRANCA // HP: " + gooEnemyHp + "/14"),
                    new Color(220, 240, 255), 2));
            int attackCost = hasCharacteristic("Eficiente") && efficientStrikeCounter >= 2
                    ? 0 : getWeaponAttackEnergyCost();
            addEnergyActionOption("BATER  [" + (attackCost == 0 ? "GRÁTIS" : attackCost + " ENERGIA") + "]",
                    attackCost, this::combatBasicAttack);
            addActionOption("ESPECIAL", () -> {
                combatMenu = CombatMenu.SPECIAL;
                setStory("AÇÕES ESPECIAIS", "Você procura uma abertura para usar uma técnica diferente.");
                rebuildRoomOptions();
            });
            addActionOption("USAR ITENS", () -> openInventoryHud(true));
            addActionOption("DEFENDER  [+1 ENERGIA]", this::combatDefend);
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

    private void addActionOption(String label, boolean enabled, String tooltip, Runnable action) {
        JButton button = createButton("> " + label, 12);
        String rawButtonText = "> " + label;
        button.putClientProperty("rpg.actionText", rawButtonText);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setVerticalAlignment(SwingConstants.CENTER);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setMinimumSize(new Dimension(64, 46));
        button.setPreferredSize(new Dimension(220, 54));
        applyActionButtonWrapping(button);
        button.setEnabled(enabled);
        button.setToolTipText(tooltip);
        button.addActionListener(event -> action.run());
        optionsPanel.add(button);
    }

    private void refreshActionButtonWrapping() {
        if (optionsPanel == null) return;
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
        if (!(raw instanceof String)) return;
        int viewportWidth = optionsScroll == null ? 220
                : optionsScroll.getViewport().getWidth();
        int contentWidth = Math.max(60, viewportWidth - 32);
        String text = (String) raw;
        button.setText(wrapButtonHtml(text, contentWidth));
        java.awt.FontMetrics metrics = button.getFontMetrics(button.getFont());
        int lineCount = 1;
        for (String line : text.split("\\R", -1)) {
            lineCount += Math.max(0, (int) Math.ceil(
                    (double) metrics.stringWidth(line) / contentWidth) - 1);
        }
        int preferredHeight = Math.max(48, 16 + lineCount * (metrics.getHeight() + 2));
        button.setPreferredSize(new Dimension(Math.max(72, viewportWidth - 12), preferredHeight));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, preferredHeight));
    }

    /** Mensagem informativa com quebra de linha que acompanha a largura real da tela. */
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

    /** Redimensiona avisos para que todas as linhas fiquem visíveis em telas estreitas. */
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
        // Depois de alcançar a sala circular, a porta entre as duas áreas pode ser reutilizada.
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
        if (secondRoomCrateSearches >= 2 || currentRoom != 2) {
            return;
        }
        int energyCost = secondRoomCrateSearches == 0 ? 4 : 10;
        if (!spendEnergy(energyCost, "procurar utilitários nas caixas")) {
            return;
        }
        secondRoomCrateSearches++;

        int die = rollDie(20);
        int luck = getStatModifier("Sorte");
        int perception = getSkillValue("Percepção");
        int total = die + luck + perception;
        int desiredTypes = total <= 5 ? 1 : total <= 10 ? 2 : total <= 15 ? 3 : 4;

        List<String> available = new ArrayList<>(List.of(
                "Laranjas", "Papéis", "Papelão", "Pedaços de tecido"));
        // Itens raros aparecem somente em resultados de Sorte suficientemente altos.
        if (total >= 12 && rollPercentage(45, "chance de encontrar itens raros")) {
            available.addAll(List.of("Lanterna", "Seringa de látex", "Saco de algodão 500g",
                    "Pano limpo", "Grampos de metal", "Garrafa de álcool 200g", "Livro de medicina"));
        }
        if (total >= 18 && rollPercentage(12, "chance de encontrar desinfetante muito raro")) {
            available.add("Desinfetante");
        }
        available.removeIf(crateItemTypesCollected::contains);
        java.util.Collections.shuffle(available, RANDOM);

        List<String> found = new ArrayList<>();
        for (String item : available) {
            if (found.size() >= desiredTypes) {
                break;
            }
            found.add(item);
        }

        StringBuilder result = new StringBuilder();
        if (secondRoomCrateSearches == 1) {
            result.append("Você começa a procurar entre as caixas, gastando 4 de energia. ");
        } else {
            result.append("Você decide fazer uma última busca, gastando 10 de energia. ");
        }
        result.append("\n\nTeste de loot: **1d20 (").append(die).append(") + Sorte (")
                .append(formatSigned(luck)).append(") + Percepção (").append(perception)
                .append(") = ").append(total).append("**.\n\n");

        if (found.isEmpty()) {
            result.append("Você revira as caixas, mas não encontra nenhum tipo de item novo. ")
                    .append("Parece que tudo que ainda poderia ser útil já foi recolhido.");
        } else {
            for (String item : found) {
                int amount;
                switch (item) {
                    case "Laranjas": amount = randomBetween(1, 5); break;
                    case "Papéis": amount = randomBetween(5, 20); break;
                    case "Papelão": amount = randomBetween(2, 6); break;
                    case "Pedaços de tecido": amount = randomBetween(2, 5); break;
                    case "Pano limpo": amount = randomBetween(1, 2); break;
                    case "Grampos de metal": amount = randomBetween(2, 5); break;
                    case "Desinfetante": amount = randomBetween(1, 2); break;
                    case "Garrafa de álcool 200g": amount = 200; break;
                    default: amount = 1; break;
                }
                crateItemTypesCollected.add(item);
                addItem(item, amount);
                if ("Garrafa de álcool 200g".equals(item)) {
                    result.append("- **Garrafa de álcool 200g x1**\n");
                } else {
                    result.append("- **").append(item).append(" x").append(amount).append("**\n");
                }
            }
            result.append("\nVocê guarda o que conseguiu encontrar.");
        }
        if (secondRoomCrateSearches == 1) {
            result.append("\n\nAinda resta uma última busca, mas ela será mais cansativa.");
        } else {
            result.append("\n\nVocê não pretende revirar as caixas novamente. Agora pode desmontar as caixas de papelão até três vezes.");
        }

        setStory("CAIXAS // UTILITÁRIOS", result.toString());
        addEvent("EXPLORAÇÃO // Busca " + secondRoomCrateSearches + "/2. Loot: 1d20 (" + die
                + ") + Sorte (" + formatSigned(luck) + ") + Percepção (" + perception
                + ") = " + total + ". Tipos encontrados: " + (found.isEmpty() ? "nenhum" : String.join(", ", found))
                + ". Energia gasta: **" + energyCost + "**.");
        rebuildRoomOptions();
    }

    private void collectFirstRoomContainer() {
        if (firstRoomContainerCollected || !unlockedIdeaCrafts.contains("Suco de laranja") || currentRoom != 1) return;
        firstRoomContainerCollected = true;
        addItem("Recipiente", 1);
        setStory("EXPLORAÇÃO // RECIPIENTE", "Você encontra um pequeno recipiente de vidro que pode servir para preparar alguma mistura.");
        addEvent("INVENTÁRIO // 1 recipiente de vidro coletado na sala de contenção.");
        rebuildRoomOptions();
    }

    private void collectSecondRoomContainers() {
        if (currentRoom != 2 || !unlockedIdeaCrafts.contains("Suco de laranja") || secondRoomContainersCollected >= 2) return;
        int amount = 2 - secondRoomContainersCollected;
        secondRoomContainersCollected = 2;
        addItem("Recipiente", amount);
        setStory("EXPLORAÇÃO // RECIPIENTES", "Você encontra dois recipientes de vidro entre os materiais de experimento e os guarda.");
        addEvent("INVENTÁRIO // " + amount + " recipientes de vidro coletados na sala circular.");
        rebuildRoomOptions();
    }

    private void disassembleCardboardBoxes() {
        if (currentRoom != 2 || secondRoomCrateSearches < 2 || secondRoomBoxDisassemblies >= maximumBoxDisassemblies) return;
        if (!spendEnergy(3, "desmontar as caixas de papelão")) return;
        secondRoomBoxDisassemblies++;
        ventilationDismantlingCharges++;
        int die = rollDie(3);
        int baseAmount = die + 2;
        int luck = getStatModifier("Sorte");
        int total = Math.max(0, baseAmount + luck);
        addItem("Pedaços de papelão", total);
        String result = "Você começa a arrancar pedaço por pedaço das caixas, as separando para utilizar mais tarde...\n\n"
                + "Você conseguiu **" + total + " pedaços de papelão** (" + baseAmount
                + " + modificador de Sorte " + formatSigned(luck) + "). Ainda pode desmontar " + (maximumBoxDisassemblies - secondRoomBoxDisassemblies) + " vez(es).";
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
        if (currentRoom != 2 || !rightDoorInvestigated || rightDoorOpened || knightEncounterStarted) return;
        if (getSkillValue("Intuição") >= 1
                && currentEnergy * 100L < character.maxEnergy * 60L) {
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
        if (!knightEnergyWarning) return;
        knightEnergyWarning = false;
        revealKnightAtDoor();
    }

    private void revealKnightAtDoor() {
        rightDoorOpened = true;
        knightEncounterStarted = true;
        String result = "Ao abrir a porta você se depara com uma *criatura*, aproximadamente 2m, feita daquela gosma estranha que se assemelha a latex, ele olha para você e começa a dar um sorriso leve, acho que *não é uma boa opção fugir* agora...";
        setStory("CORREDOR // KNIGHT LATEX", result);
        addEvent("ENCONTRO // Um Knight Latex bloqueia o pequeno corredor atrás da porta direita.");
        rebuildRoomOptions();
    }

    private void fleeFromKnight() {
        if (!knightEncounterStarted || knightDefeated || currentRoom != 2 || inCombat) return;
        int die = rollDie(20);
        int dexterity = getStatModifier("Destreza") - (knightPrecisionAgilityPenalty ? 1 : 0);
        int initialTotal = die + dexterity;
        int total = maybeUsePersistentReroll(20, dexterity, 16, initialTotal, "fugir do Knight Latex");
        if (total != initialTotal) die = total - dexterity;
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
            addEvent("FUGA // Teste de Destreza: " + total + ". Você conseguiu barricar a primeira sala; o Knight espera na segunda.");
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
        if (gameOver) return;
        setStory("COMBATE // KNIGHT LATEX // AGARRADO", result + "\n\nO Knight Latex mantém você preso. É preciso causar 8 de dano para se soltar.");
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
        if (!knightBypassedAwaitingEntry || currentRoom != 2) return;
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
        if (ventilationSealed || !gooWallPresent || !hasRemovalMaterial()) return;
        if (!spendEnergy(4, "retirar a gosma da parede")) return;
        String material = hasItem("Cacos de plástico") ? "Cacos de plástico"
                : (hasItem("Pedaços de papelão") ? "Pedaços de papelão" : "Papelão");
        removeItem(material, 1);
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
            addEvent("LIMPEZA // Falha ao retirar a gosma. A criatura caiu no chão; aguarda confirmação para iniciar combate.");
            pendingStoryAction = () -> startCombat(CombatOrigin.BASE_WALL);
        }
        rebuildRoomOptions();
    }

    private void cleanFloorGoo() {
        if (ventilationSealed || !floorGooPresent || !spendEnergy(6, "limpar os vestígios de gosma")) return;
        floorGooPresent = false;
        String result = "Você pega uma das caixas e começa a usá-la para arrastar os vestígios "
                + "da gosma até o duto de ventilação. Isso te cansa, mas, após várias tentativas, "
                + "você consegue limpar o chão.";
        setStory("BASE // LIMPEZA DO CHÃO", result);
        addEvent("BASE // Vestígios de gosma removidos do chão. Energia gasta: **6**.");
        rebuildRoomOptions();
    }

    private int getFallbackVentilationCardboard() {
        if (inventory.getOrDefault("Pedaços de papelão", 0) >= 6) return 6;
        if (inventory.getOrDefault("Papelão", 0) >= 6) return 6;
        return 0;
    }

    private boolean canSealVentilation() {
        return ventilationDismantlingCharges > 0 || getFallbackVentilationCardboard() >= 6;
    }

    private void sealVentilation() {
        if (ventilationSealed) return;
        boolean usingDismantleCharge = ventilationDismantlingCharges > 0;
        int fallbackCardboard = usingDismantleCharge ? 0 : getFallbackVentilationCardboard();
        if (!usingDismantleCharge && fallbackCardboard < 6) {
            setStory("BASE // MATERIAL INSUFICIENTE",
                    "Para tampar a ventilação, você precisa de uma carga de desmontagem das caixas ou de **6 pedaços de papelão**.");
            rebuildRoomOptions();
            return;
        }
        if (!spendEnergy(5, "tampar a ventilação")) return;

        if (usingDismantleCharge) {
            ventilationDismantlingCharges--;
        } else {
            String cardboardItem = inventory.getOrDefault("Pedaços de papelão", 0) >= 6
                    ? "Pedaços de papelão" : "Papelão";
            removeItem(cardboardItem, 6);
            // Se a ventilação for bloqueada antes de a ação de desmontar caixas
            // ser liberada na segunda sala, restarão somente duas desmontagens.
            if (secondRoomCrateSearches < 2 && secondRoomBoxDisassemblies == 0) {
                maximumBoxDisassemblies = 2;
            }
        }

        ventilationSealed = true;
        String result = "Você pega várias caixas de papelão e as coloca sobre a entrada da "
                + "ventilação. Espera não ter que abrir aquilo novamente...";
        setStory("BASE // VENTILAÇÃO TAMPADA", result);
        addEvent("BASE // Ventilação bloqueada com caixas de papelão. Energia gasta: **5**. "
                + (usingDismantleCharge ? "Uma carga de desmontagem foi usada." : "Foram usados 6 pedaços de papelão."));
        rebuildRoomOptions();
    }

    private boolean hasRemainingIdeaCrafts() {
        return !unlockedIdeaCrafts.contains("Suco de laranja")
                || !unlockedIdeaCrafts.contains("Escudo de papelão")
                || !unlockedIdeaCrafts.contains("Cama de algodão")
                || !unlockedIdeaCrafts.contains("Avião de papel");
    }

    /** Só permite imaginar receitas para as quais o personagem já encontrou o material-chave. */
    private List<String> getAvailableIdeaCrafts() {
        List<String> available = new ArrayList<>();
        if (!unlockedIdeaCrafts.contains("Suco de laranja") && hasItem("Laranjas")) {
            available.add("Suco de laranja");
        }
        if (!unlockedIdeaCrafts.contains("Escudo de papelão") && hasItem("Pedaços de papelão")) {
            available.add("Escudo de papelão");
        }
        if (!unlockedIdeaCrafts.contains("Cama de algodão") && hasItem("Saco de algodão 500g")) {
            available.add("Cama de algodão");
        }
        if (!unlockedIdeaCrafts.contains("Avião de papel") && hasItem("Papéis")) {
            available.add("Avião de papel");
        }
        return available;
    }

    private void thinkOfIdea() {
        if (!hasRemainingIdeaCrafts() || currentRoom != 1 || !baseUnlocked) {
            return;
        }
        List<String> availableIdeas = getAvailableIdeaCrafts();
        if (availableIdeas.isEmpty()) {
            String message = "Você tenta pensar em algo, só que com os itens atuais você não consegue pensar em nenhuma ideia";
            setStory("IDEIA // SEM MATERIAIS", message);
            addEvent("IDEIA // Tentativa sem materiais-chave. Nenhum dado foi rolado e o intervalo de dois dias não foi consumido.");
            rebuildRoomOptions();
            return;
        }
        if (currentDay - lastIdeaDay < 2) {
            return;
        }

        // O intervalo só começa quando existe pelo menos uma ideia possível para tentar.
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
            addEvent("IDEIA // Teste falhou: 1d20 (" + die + ") + modificador de Inteligência (" + formatSigned(intelligence)
                    + ") = " + total + ". Dificuldade atual: maior que " + ideaDifficulty + ". Próxima tentativa em 2 dias.");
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
        addEvent("IDEIA // A próxima dificuldade aumentou para mais que " + ideaDifficulty + ". Você poderá pensar novamente após dois dias.");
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
                    "1 Pano limpo OU 2 Pedaços de tecido + 50g de álcool",
                    "Reduz a infecção. Autocontrole e Medicina aumentam a quantidade removida.",
                    "Uma mistura de limpeza que pode retardar a infecção e remover parte dela.", 1));
        }
        if ("Guarda".equalsIgnoreCase(character.className)) {
            recipes.add(new CraftRecipe("armor", "Armadura improvisada",
                    "5 Pedaços de papelão",
                    "+2 HP máximo; absorve até 15 pontos de infecção e quebra após 2 de dano físico recebido.",
                    "Isso realmente pode te proteger de algo?.. você espera que sim.", 4));
        }
        if (unlockedIdeaCrafts.contains("Suco de laranja")) {
            recipes.add(new CraftRecipe("orange_juice", "Suco de laranja",
                    "3 Laranjas + 1 Recipiente",
                    "Recupera entre 12 e 22 de energia, conforme 1d20 + Destreza.",
                    "Uma bebida improvisada. O gosto pode não ser dos melhores, mas parece nutritiva.", 2));
        }
        if (unlockedIdeaCrafts.contains("Escudo de papelão")) {
            recipes.add(new CraftRecipe("shield", "Escudo de papelão",
                    "4 Pedaços de papelão",
                    "Ao defender, bloqueia dano e infecção até acumular 3 de dano físico ou 20 pontos de infecção absorvidos.",
                    "Isso pode servir por um breve período de tempo, é melhor ter do que não ter...", 4));
        }
        if (unlockedIdeaCrafts.contains("Cama de algodão")) {
            recipes.add(new CraftRecipe("cotton_bed", "Cama de algodão",
                    "1 Saco de algodão 500g + 10 Pedaços de papelão",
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
        if (recipe.energyCost > 0 && currentEnergy <= recipe.energyCost) return false;
        switch (recipe.id) {
            case "lockpick": return hasItem("Cacos de plástico") && inventory.getOrDefault("Cacos de plástico", 0) >= 2
                    || hasItem("Grampos de metal");
            case "disinfectant": return hasItem("Garrafa de álcool 200g")
                    && inventory.getOrDefault("Garrafa de álcool 200g", 0) >= 50
                    && (hasItem("Pano limpo") || inventory.getOrDefault("Pedaços de tecido", 0) >= 2);
            case "armor": return !improvisedArmorActive
                    && inventory.getOrDefault("Pedaços de papelão", 0) >= 5;
            case "orange_juice": return inventory.getOrDefault("Laranjas", 0) >= 3 && hasItem("Recipiente");
            case "shield": return !cardboardShieldActive
                    && inventory.getOrDefault("Pedaços de papelão", 0) >= 4;
            case "cotton_bed": return !hasItem("Cama de algodão") && hasItem("Saco de algodão 500g")
                    && inventory.getOrDefault("Pedaços de papelão", 0) >= 10;
            case "paper_airplane": return inventory.getOrDefault("Papéis", 0) >= 1;
            default: return false;
        }
    }

    private void openCraftHud() {
        if (gameOver || inCombat || currentRoom != 1 || !baseUnlocked) return;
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
        List<CraftRecipe> recipes = buildCraftRecipes();
        if (recipes.isEmpty()) {
            list.add(createOptionNotice("Você ainda não conhece nenhuma receita. Use PENSAR EM ALGUMA IDEIA para tentar desenvolver novas formas de utilizar os materiais.", DIM_GREEN, 3));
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
            card.add(createCraftDetailLabel("CUSTO: " + recipe.cost));
            card.add(createCraftDetailLabel("ENERGIA: "
                    + (recipe.energyCost == 0 ? "Sem custo" : recipe.energyCost)));
            card.add(Box.createVerticalStrut(4));
            card.add(createCraftDetailLabel("UTILIDADE: " + recipe.utility));
            card.add(Box.createVerticalStrut(3));
            card.add(createCraftDetailLabel("DESCRIÇÃO: " + recipe.description));
            card.add(Box.createVerticalStrut(7));
            JButton craft = createButton("> CRAFTAR", 11);
            craft.setAlignmentX(Component.LEFT_ALIGNMENT);
            craft.setEnabled(canCraft(recipe));
            craft.setToolTipText(craft.isEnabled() ? "Criar este item." : "Energia ou materiais insuficientes, ou o equipamento já foi criado.");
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
        dialog.setSize(620, 620);
        dialog.setLocationRelativeTo(owner == null ? this : owner);
        dialog.setVisible(true);
    }

    private JLabel createCraftDetailLabel(String text) {
        JLabel label = new JLabel("<html><div style='width:520px; white-space:normal;'>"
                + escapeHtml(text) + "</div></html>");
        label.setFont(rpgFont(10, Font.PLAIN));
        label.setForeground(DIM_GREEN);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private String escapeHtml(String text) {
        return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }

    private void craftRecipe(CraftRecipe recipe, JDialog dialog) {
        if (!canCraft(recipe)) return;
        if (recipe.energyCost > 0 && !spendEnergy(recipe.energyCost, "craftar " + recipe.name)) return;
        switch (recipe.id) {
            case "lockpick":
                if (inventory.getOrDefault("Cacos de plástico", 0) >= 2) {
                    removeItem("Cacos de plástico", 2);
                } else {
                    removeItem("Grampos de metal", 1);
                }
                addItem("Lockpick improvisado", 1);
                break;
            case "disinfectant":
                if (hasItem("Pano limpo")) removeItem("Pano limpo", 1);
                else removeItem("Pedaços de tecido", 2);
                removeItem("Garrafa de álcool 200g", 50);
                addItem("Desinfetante", 1);
                break;
            case "armor":
                removeItem("Pedaços de papelão", 5);
                improvisedArmorActive = true;
                armorPhysicalDamageTaken = 0;
                armorInfectionAbsorbed = 0;
                currentHp = Math.min(getMaxHp(), currentHp + 2);
                addItem("Armadura improvisada", 1);
                updateStatusDisplay();
                break;
            case "orange_juice":
                removeItem("Laranjas", 3);
                removeItem("Recipiente", 1);
                addItem("Suco de laranja", 1);
                break;
            case "shield":
                removeItem("Pedaços de papelão", 4);
                cardboardShieldActive = true;
                shieldPhysicalDamageAbsorbed = 0;
                shieldInfectionAbsorbed = 0;
                addItem("Escudo de papelão", 1);
                break;
            case "cotton_bed":
                removeItem("Saco de algodão 500g", 1);
                removeItem("Pedaços de papelão", 10);
                addItem("Cama de algodão", 1);
                break;
            case "paper_airplane":
                removeItem("Papéis", 1);
                addItem("Avião de papel", 1);
                break;
            default:
                return;
        }
        if (dialog != null) dialog.dispose();
        String result = "Você termina de montar **" + recipe.name + "**. " + recipe.description;
        setStory("CRAFT // " + recipe.name.toUpperCase(), result);
        addEvent("CRAFT // Item criado: **" + recipe.name + "**. Energia gasta: **" + recipe.energyCost + "**. Custo: " + recipe.cost + ".");
        rebuildRoomOptions();
    }

    private void sleepAtBase() {
        if (gameOver || inCombat || currentRoom != 1 || !baseUnlocked || sleepTransitionActive) return;
        sleepTransitionActive = true;
        runSleepScreenTransition(() -> {
            sleepTransitionActive = false;
            resolveSleepAtBase();
        });
    }

    private String applyNightlyInfectionProgression() {
        if (currentInfection <= 0 || character.maxInfection <= 0) return "";
        double infectionPercent = currentInfection * 100.0 / character.maxInfection;
        if (infectionPercent < 30.0) {
            int reduction = Math.min(5, currentInfection);
            currentInfection -= reduction;
            updateStatusDisplay();
            addEvent("INFECÇÃO // Durante a noite, a infecção diminuiu **" + reduction + "%** por estar abaixo de 30%.");
            return "Sua infecção parece ter recuado um pouco durante a noite (-" + reduction + "%).";
        }
        if (infectionPercent > 61.0) {
            int increase = Math.min(5, character.maxInfection - currentInfection);
            currentInfection += increase;
            updateStatusDisplay();
            addEvent("INFECÇÃO // Durante a noite, a infecção avançou **" + increase + "%** por estar acima de 61%.");
            return "Você sente que a infecção está se espalhando no seu corpo... melhor ir atrás de a retirar o mais rápido possivel";
        }
        addEvent("INFECÇÃO // A infecção permaneceu estável durante a noite (faixa estável de 30% a 61%).");
        return "";
    }

    private void resolveSleepAtBase() {
        if (gameOver || inCombat || currentRoom != 1 || !baseUnlocked) return;

        boolean wokeTired = currentEnergy * 100L > character.maxEnergy * 80L;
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
        int encounterChance = !gooWallRemoved ? 30 : (ventilationSealed ? 0 : 15);
        boolean awakened = encounterChance > 0 && rollPercentage(encounterChance, "encontro durante o sono");
        boolean cottonBonus = hasItem("Saco de algodão 500g");
        boolean usingBed = hasItem("Cama de algodão");
        String tiredMessage = wokeTired
                ? "Você acorda cansado, a energia que você não gastou no seu dia anterior parece ter ido embora..."
                : "";

        if (awakened) {
            int die = rollDie(6);
            int recovery = die + 2;
            if (usingBed) recovery = (int) Math.round(recovery * 1.2) + 2;
            if (hasCharacteristic("Sono profundo")) recovery *= 2;
            if (hasTrauma("Sono leve")) recovery /= 2;
            if (cottonBonus) recovery += 3;
            int before = currentEnergy;
            currentEnergy = clamp(currentEnergy + recovery, 0, character.maxEnergy);
            int actual = currentEnergy - before;
            updateStatusDisplay();
            String infectionMessage = applyNightlyInfectionProgression();
            refreshPersistentReroll();
            if (currentInfection >= character.maxInfection) {
                triggerInfectionGameOver();
                saveSessionAfterSleep();
                return;
            }
            addEvent("DESCANSO // Você foi acordado por uma criatura. Energia: 1d6 (" + die
                    + ") + 2" + (usingBed ? ", bônus da cama" : "")
                    + (cottonBonus ? " + 3 do saco de algodão" : "")
                    + " = **" + actual + "** recuperada. Nenhum HP recuperado.");
            startCombat(CombatOrigin.SLEEP);
            String wakeNarrative = "Você sente algo rastejando em suas pernas e logo dá um pulo do chão. "
                    + "Ao olhar ao redor, percebe que a ventilação está aberta e uma nova gosma está à sua frente, prestes a pular em você.";
            if (!tiredMessage.isEmpty()) wakeNarrative += "\n\n" + tiredMessage;
            if (!infectionMessage.isEmpty()) wakeNarrative += "\n\n" + infectionMessage;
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
        String bonus = (usingBed ? " A cama de algodão melhora seu descanso (+1,2x energia, +2 energia e +2 HP)." : "")
                + (cottonBonus ? " O saco de algodão serviu como travesseiro (+3 energia)." : "");
        applySleepRecovery(hpRecovery, energyRecovery);
        String infectionMessage = applyNightlyInfectionProgression();
        if (currentInfection >= character.maxInfection) {
            triggerInfectionGameOver();
            saveSessionAfterSleep();
            return;
        }
        String wakeMessage = tiredMessage.isEmpty()
                ? "Você se acomoda na base improvisada e consegue dormir por algumas horas. Ao acordar, sente-se um pouco melhor."
                : tiredMessage;
        if (!infectionMessage.isEmpty()) wakeMessage += "\n\n" + infectionMessage;
        setStory("DESCANSO // BASE SEGURA", wakeMessage + bonus);
        addEvent("DESCANSO // Valores-base após modificadores da cama: energia 1d12 (" + energyDie + ") + 4"
                + (usingBed ? ", ×1,2 + 2" : "") + " = **" + energyRecovery
                + "**; HP 1d4 (" + hpDie + ") + Medicina (" + medicine + ")"
                + (usingBed ? " + 2 da cama" : "") + " = **" + hpRecovery
                + "**. Sono profundo/Sono leve e o saco de algodão são aplicados separadamente. Dia atual: " + currentDay + ".");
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
                if (onComplete != null) onComplete.run();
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

    /** Permite que encontros futuros informem se o alvo é humano para a habilidade Conversar. */
    private void startCombat(CombatOrigin origin, boolean targetIsHuman) {
        inCombat = true;
        combatTargetIsHuman = targetIsHuman;
        combatOrigin = origin == null ? CombatOrigin.INITIAL_DUCT : origin;
        enemyTurnPending = false;
        exhaustionCheckPending = false;
        exhaustionDifficulty = 6;
        combatInputLocked = false;
        combatMenu = CombatMenu.MAIN;
        gooEnemyHp = isKnightCombat() ? 28 : 14;
        gooConfusedTurns = 0;
        enemyDistractedTurns = 0;
        breathsUsed = 0;
        efficientStrikeCounter = 0;
        gooAttached = false;
        gooAttachedToFoot = false;
        gooAttachedThisTurn = false;
        gooBonusNextGrab = false;
        defendingThisTurn = false;
        AudioManager.playBattleMusic(isKnightCombat());
        String enemyName = targetIsHuman ? "oponente humano"
                : isKnightCombat() ? "Knight Latex" : "gosma branca";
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
            String miss = isKnightCombat()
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
        int damageBeforeWeakness = Math.max(0, damageRoll + strengthBonus);
        int damageAfterWeakness = applyWeaknessDamagePenalty(damageBeforeWeakness);
        int damage = damageAfterWeakness;
        if (knightHoldingPlayer) {
            damage = Math.max(1, (int) Math.floor(damageAfterWeakness * 0.80));
            addEvent("KNIGHT LATEX // Enquanto mantém você agarrado, a criatura recebe 20% menos dano: "
                    + damageAfterWeakness + " → **" + damage + "**.");
        }
        addDamageCalculationEvent(dieSides, damageRoll, strengthValue, strengthBonus,
                damageBeforeWeakness, damageAfterWeakness);
        gooEnemyHp = Math.max(0, gooEnemyHp - damage);
        if (gooAttached) {
            gooDamageSinceAttachment += damage;
        }
        if (isKnightCombat() && knightGrabbed) {
            knightGrabDamage += damage;
        }
        String dialogue;
        if (isKnightCombat()) {
            dialogue = "Você acerta o Knight Latex, fazendo a criatura recuar com o impacto.";
        } else if ("Guarda".equalsIgnoreCase(character.className)) {
            dialogue = "Você bate seu bastão com tudo contra a gosma, e por sorte ele parece "
                    + "ser bem efetivo contra ela.";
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
                + "**. HP do " + (isKnightCombat() ? "Knight Latex" : "gosma") + ": **"
                + gooEnemyHp + (isKnightCombat() ? "/28**." : "/14**."));
        addEvent(dialogue);
        lastDamageSummary = "Você causou " + damage + " de dano ao " + (isKnightCombat() ? "Knight Latex" : "à gosma") + ".";
        addEvent("COMBATE // Dano causado: **" + damage + "**. "
                + (isKnightCombat() ? "Knight Latex: " + gooEnemyHp + "/28 HP." : "Gosma: " + gooEnemyHp + "/14 HP."));
        if (isKnightCombat()) checkKnightGrabRelease();
        else checkAttachedGooRelease();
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
        StringBuilder calculation = new StringBuilder();
        calculation.append("DANO // 1d").append(dieSides);
        if (hasTrauma("Condenado")) {
            calculation.append(" após penalidade de Condenado: ")
                    .append(adjustedDieResult);
        } else {
            calculation.append(" = ").append(adjustedDieResult);
        }
        calculation.append(" + Força (").append(strengthValue).append(" - 3 = ")
                .append(formatSigned(strengthBonus)).append(") = ")
                .append(beforeWeakness);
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
        breathsUsed++;
        int die = rollDie(2);
        int medicine = getSkillValue("Medicina");
        int recovery = Math.max(0, die + medicine);
        currentEnergy = clamp(currentEnergy + recovery, 0, character.maxEnergy);
        updateStatusDisplay();
        String result = "Você respira fundo e tenta recuperar o fôlego. Você regenera energia com **1d2 + Medicina**. Energia recuperada: **"
                + recovery + "** (1d2 + Medicina). Usos nesta luta: " + breathsUsed + "/3.";
        setStory("ESPECIAL // RESPIRAR", result);
        addEvent("COMBATE // Respirar: 1d2 (" + die + ") + Medicina (" + medicine
                + ") = " + recovery + " de energia.");
        finishPlayerTurn();
    }

    private void combatSuperKick() {
        if (knightGrabbed) {
            showCombatNotice("SUPER CHUTE INDISPONÍVEL",
                    "Você não consegue preparar um super chute enquanto o Knight Latex mantém você agarrado.");
            return;
        }
        if (!spendEnergy(6, "usar Super chute")) {
            return;
        }
        if (gooAttached && !gooAttachedToFoot) {
            int selfDamageDie = rollDie(3);
            String selfDamageText = "Como a gosma está grudada na sua mão, você acaba acertando a si mesmo ao tentar executar o chute. Dano físico recebido: **" + selfDamageDie + "**.";
            setStory("ESPECIAL // SUPER CHUTE // GOSMA NA MÃO", selfDamageText);
            addEvent("COMBATE // A gosma estava grudada na sua mão: você se acertou ao chutar. 1d3 = **" + selfDamageDie + " de dano físico**.");
            receivePhysicalDamage(selfDamageDie);
            if (gameOver) return;
        }
        boolean knightHoldingPlayer = isKnightCombat() && knightGrabbed;
        int kickChance = isKnightCombat() && knightPrecisionAgilityPenalty ? 80 : 90;
        if (!knightHoldingPlayer && !rollPercentage(kickChance, "Super chute")) {
            if (!isKnightCombat()) {
                gooAttached = true;
                gooAttachedToFoot = true;
                gooAttachedThisTurn = true;
                gooDamageSinceAttachment = 0;
            }
            String result = isKnightCombat()
                    ? "Você tenta acertar um super chute, mas o Knight Latex se esquiva no último instante."
                    : "Você tenta acertar um super chute, mas calcula mal o movimento. A gosma se lança e gruda no seu pé!";
            setStory("ESPECIAL // FALHA CRÍTICA", result);
            addEvent(isKnightCombat()
                    ? "COMBATE // Super chute falhou; o Knight Latex se esquivou."
                    : "COMBATE // Super chute falhou; a gosma grudou no pé do jogador.");
            finishPlayerTurn();
            return;
        }

        int die = rollDie(14);
        int strengthValue = getStatValue("Força");
        int bonus = getStrengthDamageBonus();
        int damageBeforeWeakness = Math.max(0, die + bonus);
        int damageAfterWeakness = applyWeaknessDamagePenalty(damageBeforeWeakness);
        int damage = damageAfterWeakness;
        if (knightHoldingPlayer) {
            damage = Math.max(1, (int) Math.floor(damageAfterWeakness * 0.80));
            addEvent("KNIGHT LATEX // Enquanto mantém você agarrado, a criatura recebe 20% menos dano: "
                    + damageAfterWeakness + " → **" + damage + "**.");
        }
        addDamageCalculationEvent(14, die, strengthValue, bonus,
                damageBeforeWeakness, damageAfterWeakness);
        gooEnemyHp = Math.max(0, gooEnemyHp - damage);
        if (gooAttached) {
            gooDamageSinceAttachment += damage;
        }
        if (isKnightCombat() && knightGrabbed) {
            knightGrabDamage += damage;
        }
        String result = "Você concentra força no corpo e acerta um super chute contra "
                + (isKnightCombat() ? "o Knight Latex" : "a gosma") + "! Dano causado: **" + damage
                + "**. HP restante: **" + gooEnemyHp + (isKnightCombat() ? "/28**." : "/14**.");
        setStory("ESPECIAL // SUPER CHUTE", result);
        lastDamageSummary = "Super chute: " + damage + " de dano causado ao "
                + (isKnightCombat() ? "Knight Latex." : "gosma.");
        addEvent("COMBATE // Super chute: 1d14 (" + die + ") + Força (" + bonus
                + ") = **" + damage + "** de dano.");
        if (isKnightCombat()) checkKnightGrabRelease();
        else checkAttachedGooRelease();
        finishPlayerTurn();
    }

    private void combatTalk() {
        if (!inCombat || gameOver || enemyTurnPending || combatInputLocked) return;
        if (!spendEnergy(5, "tentar conversar com o oponente")) return;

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
            bonus = getSkillValue("Adestrar");
            bonusName = "Adestrar";
        }
        int total = die + bonus;
        addEvent("CONVERSA // 1d20 (" + die + ") + " + bonusName + " ("
                + formatSigned(bonus) + ") = **" + total + "**.");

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
        inCombat = false;
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        exhaustionCheckPending = false;
        combatInputLocked = false;
        if (combatDelayTimer != null) combatDelayTimer.stop();
        knightDefeated = true;
        knightSkillUpgradePending = !knightSkillUpgradeUsed;
        knightEncounterStarted = false;
        knightBypassedAwaitingEntry = true;
        knightGrabbed = false;
        knightStunTurns = 0;
        lastDamageSummary = "O Knight Latex desistiu e fugiu pela porta da esquerda.";
        String result = "Você derruba a criatura, ela se dissolve e passa por de baixo da porta a esquerda, fugindo de você... Ao menos você pode ver oque tem na sala a direita";
        setStory("COMBATE // KNIGHT LATEX // VITÓRIA", result);
        addEvent("COMBATE // Knight Latex desistiu após a conversa e fugiu por baixo da porta esquerda.");
        rebuildRoomOptions();
    }

    private boolean isKnightCombat() {
        return combatOrigin == CombatOrigin.KNIGHT_DOOR;
    }

    private void consumeKnightStun() {
        if (!inCombat || knightStunTurns <= 0 || enemyTurnPending || combatInputLocked) return;
        knightStunTurns--;
        setStory("COMBATE // ATORDOADO", "Você está atordoado pelo grito e perde este turno tentando recuperar os sentidos.");
        addEvent("COMBATE // O atordoamento impediu sua ação neste turno.");
        finishPlayerTurn();
    }

    private void gooRetreatAfterConversation() {
        inCombat = false;
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        exhaustionCheckPending = false;
        combatInputLocked = false;
        if (combatDelayTimer != null) combatDelayTimer.stop();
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

    private void combatDefend() {
        currentEnergy = clamp(currentEnergy + 1, 0, character.maxEnergy);
        defendingThisTurn = true;
        shieldDefendingThisTurn = cardboardShieldActive && hasItem("Escudo de papelão");
        updateStatusDisplay();
        lastDamageSummary = shieldDefendingThisTurn
                ? "Defesa preparada: escudo absorverá dano e infecção até sua durabilidade acabar."
                : "Defesa preparada: próximo dano e infecção serão reduzidos em 50%.";
        setStory("DEFESA", shieldDefendingThisTurn
                ? "Você ergue o escudo de papelão. Enquanto ele resistir, absorverá completamente dano físico e infecção nesta defesa. Recupera **1 de energia**."
                : "Você se protege, reduzindo em 50% o próximo dano e a próxima infecção que receber nesta rodada. Recupera **1 de energia**.");
        addEvent(shieldDefendingThisTurn
                ? "COMBATE // Defesa com escudo: absorção total dentro da durabilidade. +1 de energia."
                : "COMBATE // Defesa: redução de 50% e +1 de energia.");
        finishPlayerTurn();
    }

    private void finishPlayerTurn() {
        updateStatusDisplay();
        if (currentEnergy <= 0) {
            triggerEnergyGameOver();
            return;
        }
        if (currentInfection >= character.maxInfection) {
            triggerInfectionGameOver();
            return;
        }
        if (gooEnemyHp <= 0) {
            defeatGooEnemy();
            return;
        }

        enemyTurnPending = true;
        combatMenu = CombatMenu.MAIN;
        addEvent("COMBATE // Sua ação terminou. Aguarde o intervalo e clique em PROSSEGUIR.");
        updateSituationDisplay();
        lockCombatForOneSecond();
    }

    private void resolveEnemyTurn() {
        if (!inCombat || gameOver || !enemyTurnPending || combatInputLocked) {
            return;
        }
        enemyTurnPending = false;
        addEvent("COMBATE // PROSSEGUIR: resolvendo a ação de "
                + (isKnightCombat() ? "Knight Latex." : "gosma."));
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
        if (!inCombat || gameOver) return;
        if (!equipmentBreakNeedsAcknowledgement && !lastEnemyNarrative.isBlank()) {
            setStory(isKnightCombat() ? "KNIGHT LATEX // AÇÃO" : "INIMIGO // AÇÃO DA GOSMA", lastEnemyNarrative);
        }
        equipmentBreakNeedsAcknowledgement = false;
        if (currentEnergy * 5 < character.maxEnergy) {
            exhaustionCheckPending = true;
            enemyTurnPending = false;
            addEvent("EXAUSTÃO // Energia abaixo de 20%. Um teste separado será exigido antes do próximo turno do jogador. Dificuldade atual: maior que "
                    + exhaustionDifficulty + ".");
        } else {
            exhaustionCheckPending = false;
            addEvent("COMBATE // Turno da gosma encerrado. Você pode agir novamente.");
        }
        combatMenu = CombatMenu.MAIN;
        updateSituationDisplay();
        lockCombatForOneSecond();
    }

    private void resolveExhaustionCheck() {
        if (!inCombat || gameOver || !exhaustionCheckPending || combatInputLocked) return;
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
        if (!inCombat || gameOver || gooEnemyHp <= 0) {
            defendingThisTurn = false;
            return;
        }

        if (enemyDistractedTurns > 0) {
            enemyDistractedTurns--;
            String enemyName = isKnightCombat() ? "O Knight Latex" : "A gosma";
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
            String enemyName = combatTargetIsHuman ? "Seu oponente" : "A gosma";
            String result = combatTargetIsHuman
                    ? "Seu oponente parece ficar confuso, processando suas palavras. "
                            + "Ele não consegue agir neste turno. Turnos restantes: " + gooConfusedTurns + "."
                    : "A gosma parece ficar confusa, processando suas palavras. "
                            + "Ela não consegue agir neste turno. Turnos restantes: " + gooConfusedTurns + ".";
            lastEnemyNarrative = result;
            lastDamageSummary = enemyName + " perdeu um turno por estar confuso(a).";
            setStory(combatTargetIsHuman ? "INIMIGO // OPONENTE CONFUSO" : "INIMIGO // GOSMA CONFUSA", result);
            addEvent("INIMIGO // " + enemyName + " perdeu um turno por causa da conversa. Restantes: "
                    + gooConfusedTurns + ".");
            defendingThisTurn = false;
            shieldDefendingThisTurn = false;
            return;
        }

        if (isKnightCombat()) {
            enemyKnightTurn();
            return;
        }

        if (gooAttached) {
            if (gooAttachedThisTurn) {
                gooAttachedThisTurn = false;
                defendingThisTurn = false;
                shieldDefendingThisTurn = false;
                String result = "A gosma continua grudada no seu "
                        + (gooAttachedToFoot ? "pé" : "braço")
                        + ", mas ainda não consegue se espalhar mais neste turno.";
                lastEnemyNarrative = result;
                setStory("INIMIGO // GOSMA GRUDADA", result);
                addEvent(result);
                return;
            }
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
                    ? " (reduzida pela defesa)." : " pela gosma grudada."));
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
        String[] moveNames = {"GRUDAR", "BALANÇAR", "RECUAR"};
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

    private void enemyKnightTurn() {
        if (knightGrabbed) {
            int infectionBefore = currentInfection;
            int infection = 15;
            applyInfectionGain(infection, "O Knight Latex continua agarrando você e espalha mais látex pelo seu corpo (**+15% de infecção**).");
            knightLastGrabInfection = Math.max(0, currentInfection - infectionBefore);
            lastDamageSummary = "Knight Latex agarrando: +" + knightLastGrabInfection + "% de infecção neste turno.";
            lastEnemyNarrative = "O Knight Latex mantém os braços ao redor do seu corpo, espalhando mais látex.";
            setStory("KNIGHT LATEX // AGARRADO", lastEnemyNarrative);
            updateSituationDisplay();
            if (!gameOver) checkKnightGrabRelease();
            defendingThisTurn = false;
            shieldDefendingThisTurn = false;
            return;
        }

        int move = RANDOM.nextInt(5) + 1;
        int chargeBonus = knightChargeBonus;
        knightChargeBonus = 0;
        switch (move) {
            case 1: {
                knightChargeBonus = 2;
                lastEnemyNarrative = "A criatura começa a se preparar para avançar contra você, ganhando mais 2 de bônus no dado.";
                setStory("KNIGHT LATEX // CAVALAR", lastEnemyNarrative);
                addEvent("KNIGHT LATEX // Cavalar: o próximo movimento ofensivo recebe +2 no dado.");
                break;
            }
            case 2: {
                int grabDie = rollDie(20);
                int grabTotal = grabDie + chargeBonus;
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
                            + " = **" + grabTotal + "**. Mínimo: **9**. Sucesso.");
                    int infectionBefore = currentInfection;
                    applyInfectionGain(15, "O primeiro agarro do Knight Latex espalha **15% de infecção** imediatamente.");
                    knightLastGrabInfection = Math.max(0, currentInfection - infectionBefore);
                    lastDamageSummary = "Knight Latex agarrou você e infectou +" + knightLastGrabInfection + "% neste turno.";
                    updateSituationDisplay();
                } else {
                    knightLastGrabInfection = 0;
                    lastEnemyNarrative = "A criatura tenta envolver você em um agarro, mas não consegue firmar os braços ao seu redor.";
                    setStory("KNIGHT LATEX // AGARRAR // FALHA", lastEnemyNarrative);
                    addEvent("KNIGHT LATEX // Agarrar: 1d20 (" + grabDie + ")"
                            + (chargeBonus != 0 ? " + Cavalar (" + chargeBonus + ")" : "")
                            + " = **" + grabTotal + "**. Mínimo: **9**. Falha.");
                }
                break;
            }
            case 3: {
                int die = RANDOM.nextInt(6) + 1;
                int damage = die + 1 + chargeBonus;
                if (defendingThisTurn) damage = (int) Math.ceil(damage / 2.0);
                lastEnemyNarrative = "A criatura usa suas garras e ataca você, tentando o derrubar. Você recebe **" + damage + " de dano**.";
                setStory("KNIGHT LATEX // ARRANHAR", lastEnemyNarrative);
                addEvent("KNIGHT LATEX // Arranhar: 1d6 (" + die + ") + 1"
                        + (chargeBonus > 0 ? " + bônus de Cavalar (" + chargeBonus + ")" : "")
                        + (defendingThisTurn ? ", reduzido pela defesa" : "") + " = **" + damage + " de dano**.");
                receivePhysicalDamage(damage);
                break;
            }
            case 4: {
                knightChargeBonus = chargeBonus;
                boolean hit = RANDOM.nextInt(100) < 70;
                lastEnemyNarrative = hit
                        ? "O Knight Latex taca uma bola de látex em você, que se espalha pelo seu corpo. Sua precisão e agilidade ficam prejudicadas."
                        : "O Knight Latex taca uma bola de látex, mas ela passa raspando e acerta a parede.";
                setStory("KNIGHT LATEX // TACAR LÁTEX", lastEnemyNarrative);
                addEvent("KNIGHT LATEX // Tacar latex: " + (hit ? "acertou" : "errou") + ".");
                if (hit) {
                    applyInfectionGain(defendingThisTurn ? 4 : 8,
                            "A bola de látex acertou você e aumentou a infecção.");
                    knightPrecisionAgilityPenalty = true;
                    addEvent("KNIGHT LATEX // Penalidade aplicada: -1 em ações de precisão e agilidade durante esta luta.");
                }
                break;
            }
            default: {
                int die = RANDOM.nextInt(20) + 1 + chargeBonus;
                boolean success = die >= 14;
                lastEnemyNarrative = success
                        ? "A criatura imita o som de um grito alto, deixando você atordoado por 1 turno."
                        : "A criatura tenta imitar um grito alto, mas o som não parece forte o bastante para te atordoar.";
                setStory("KNIGHT LATEX // GRITAR", lastEnemyNarrative);
                addEvent("KNIGHT LATEX // Gritar: teste da criatura 1d20 + bônus (" + chargeBonus
                        + ") = **" + die + "**. Mínimo: **14**. " + (success ? "Sucesso: stun por 1 turno." : "Falha.") );
                if (success) knightStunTurns = 1;
                break;
            }
        }
        if (gameOver) return;
        defendingThisTurn = false;
        shieldDefendingThisTurn = false;
    }

    private void checkKnightGrabRelease() {
        if (knightGrabbed && knightGrabDamage >= 8) {
            knightGrabbed = false;
            knightGrabDamage = 0;
            knightLastGrabInfection = 0;
            lastEnemyNarrative = "O knight acaba se afastando pela própria segurança dele, te deixando com bastante latex entre o corpo";
            setStory("KNIGHT LATEX // AGARRO ROMPIDO", lastEnemyNarrative);
            addEvent("COMBATE // Você causou 8 de dano ao Knight Latex e se soltou do agarro. A criatura recuou para se proteger.");
            updateSituationDisplay();
        }
    }

    private void enemyGrab() {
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
            setStory("INIMIGO // GRUDAR", result + "\n\nInfecção recebida: **" + (defendingThisTurn ? 5 : 10) + "%** por turno.");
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
                    + location + " e cai no chão.";
            setStory("A GOSMA SE SOLTOU", result);
            addEvent("COMBATE // A gosma foi removida após sofrer 5 de dano.");
        }
    }

    private void defeatGooEnemy() {
        if (isKnightCombat()) {
            defeatKnightLatex();
            return;
        }
        inCombat = false;
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        combatInputLocked = false;
        if (combatDelayTimer != null) combatDelayTimer.stop();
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
        setStory("COMBATE // VITÓRIA", result);
        addEvent("COMBATE // Gosma derrotada. A criatura se dissolveu no chão.");
        lastDamageSummary = "Gosma derrotada; a criatura se dissolveu no chão.";
        rebuildRoomOptions();
    }

    private void defeatKnightLatex() {
        inCombat = false;
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        exhaustionCheckPending = false;
        combatInputLocked = false;
        if (combatDelayTimer != null) combatDelayTimer.stop();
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
        setStory("SALA 03 // APÓS O COMBATE", result);
        addEvent("COMBATE // Knight Latex derrotado. A massa escapou por um duto e você avançou para a terceira sala.");
        lastDamageSummary = "Knight Latex derrotado. Acesso à sala 03 liberado.";
        rebuildRoomOptions();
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

    /** Oferece o único rerrolamento de Persistente quando um teste de evento falha fora de combate. */
    private int maybeUsePersistentReroll(int dieSides, int bonus, int minimumSuccess,
            int currentTotal, String testName) {
        if (currentTotal >= minimumSuccess || !persistentRerollAvailable
                || !hasCharacteristic("Persistente") || inCombat || gameOver
                || GraphicsEnvironment.isHeadless()) {
            return currentTotal;
        }

        int choice = javax.swing.JOptionPane.showConfirmDialog(
                SwingUtilities.getWindowAncestor(this),
                "Você falhou em \"" + testName + "\". Deseja gastar seu único uso de Persistente "
                        + "para rolar o dado novamente?",
                "CARACTERÍSTICA // PERSISTENTE",
                javax.swing.JOptionPane.YES_NO_OPTION,
                javax.swing.JOptionPane.QUESTION_MESSAGE);
        if (choice != javax.swing.JOptionPane.YES_OPTION) {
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

    /** Penalidade do trauma conforme o tamanho do dado utilizado. */
    private int getCondenadoPenalty(int sides) {
        if (!hasTrauma("Condenado")) {
            return 0;
        }
        return sides >= 20 ? -2 : -1;
    }

    /** Teste percentual direto; não é tratado nem exibido como uma rolagem de d100. */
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
        if (amount <= 0 || gameOver) {
            return;
        }
        int incoming = amount;
        String equipmentBreakTitle = null;
        String equipmentBreakMessage = null;

        // O escudo só oferece proteção total de infecção quando o jogador
        // escolheu DEFENDER neste turno. A durabilidade total é 20 pontos.
        if (shieldDefendingThisTurn && cardboardShieldActive && incoming > 0) {
            int shieldRemaining = 20 - shieldInfectionAbsorbed;
            int absorbed = Math.min(incoming, Math.max(0, shieldRemaining));
            shieldInfectionAbsorbed += absorbed;
            incoming -= absorbed;
            addEvent("EQUIPAMENTO // Escudo absorveu **" + absorbed
                    + "%** de infecção (" + shieldInfectionAbsorbed + "/20).");
            if (shieldInfectionAbsorbed >= 20) {
                cardboardShieldActive = false;
                removeItem("Escudo de papelão", 1);
                equipmentBreakTitle = "EQUIPAMENTO // ESCUDO QUEBRADO";
                equipmentBreakMessage = "Seu escudo está cheio da gosma branca, deixando ele totalmente inutilizável caso não queira ser infectado.";
            }
        }

        // A armadura contém no máximo 15 pontos de infecção antes de ficar inutilizável.
        if (improvisedArmorActive && incoming > 0) {
            int armorRemaining = 15 - armorInfectionAbsorbed;
            int absorbed = Math.min(incoming, Math.max(0, armorRemaining));
            armorInfectionAbsorbed += absorbed;
            incoming -= absorbed;
            addEvent("EQUIPAMENTO // Armadura improvisada absorveu **" + absorbed
                    + "%** de infecção (" + armorInfectionAbsorbed + "/15).");
            if (armorInfectionAbsorbed >= 15) {
                improvisedArmorActive = false;
                removeItem("Armadura improvisada", 1);
                currentHp = Math.min(currentHp, character.maxHp);
                equipmentBreakTitle = "EQUIPAMENTO // ARMADURA DANIFICADA";
                equipmentBreakMessage = "Sua armadura está totalmente melecada com o látex, você tira ela para evitar que ele se espalhe por você...";
            }
        }

        int before = currentInfection;
        currentInfection = clamp(currentInfection + incoming, 0, character.maxInfection);
        updateStatusDisplay();
        if (reason != null && !reason.isBlank()) {
            addEvent(reason);
        }
        if (incoming > 0) {
            addEvent("INFECÇÃO // Entrada final após proteções: **+" + incoming + "%**.");
        }
        if (!infectionCheckDone && before == 0 && currentInfection > 0) {
            infectionCheckDone = true;
            if (hasCharacteristic("Mente resiliente")) {
                int die = rollDie(20);
                int selfControl = getSkillValue("Autocontrole");
                int total = die + selfControl;
                if (total > 15) {
                    infectionGraceDays = 1;
                    addEvent("CARACTERÍSTICA // Mente resiliente: 1d20 (" + die
                            + ") + Autocontrole (" + selfControl + ") = " + total
                            + ". Você ganhou 1 dia antes da progressão da infecção.");
                } else {
                    addEvent("CARACTERÍSTICA // Mente resiliente: teste falhou (" + total
                            + "). Você não ganhou um dia extra.");
                }
            }
        }
        if (currentInfection >= character.maxInfection) {
            triggerInfectionGameOver();
            return;
        }
        if (equipmentBreakMessage != null) {
            setStory(equipmentBreakTitle, equipmentBreakMessage);
            equipmentBreakNeedsAcknowledgement = inCombat;
            addEvent(equipmentBreakTitle + " // " + equipmentBreakMessage);
            // Se a proteção quebrou durante o turno inimigo, a ação é pausada
            // até o jogador confirmar a mensagem; depois o fluxo continua.
            pendingStoryAction = inCombat ? this::finishEnemyTurn : this::rebuildRoomOptions;
            updateSituationDisplay();
        }
    }

    /** Aplicado por futuras criaturas/armas que causarem dano físico ao jogador. */
    public void receivePhysicalDamage(int amount) {
        if (amount <= 0 || gameOver) return;
        int remaining = amount;
        if (shieldDefendingThisTurn && cardboardShieldActive) {
            int shieldRoom = 3 - shieldPhysicalDamageAbsorbed;
            int absorbed = Math.min(remaining, Math.max(0, shieldRoom));
            shieldPhysicalDamageAbsorbed += absorbed;
            remaining -= absorbed;
            addEvent("EQUIPAMENTO // Escudo bloqueou **" + absorbed + "** de dano físico ("
                    + shieldPhysicalDamageAbsorbed + "/3).");
            if (shieldPhysicalDamageAbsorbed >= 3) {
                cardboardShieldActive = false;
                removeItem("Escudo de papelão", 1);
                setStory("EQUIPAMENTO // ESCUDO QUEBRADO",
                        "Seu escudo cai no chão, com vários arranhões e buracos, não vale mais a pena usar ele...");
                equipmentBreakNeedsAcknowledgement = inCombat;
                addEvent("EQUIPAMENTO // Seu escudo quebrou por dano físico.");
                pendingStoryAction = inCombat ? this::finishEnemyTurn : this::rebuildRoomOptions;
            }
        }
        if (remaining > 0) {
            currentHp = Math.max(0, currentHp - remaining);
            if (improvisedArmorActive) {
                armorPhysicalDamageTaken += remaining;
                addEvent("EQUIPAMENTO // Armadura recebeu o registro de " + remaining
                        + " de dano físico (" + armorPhysicalDamageTaken + "/2).");
                if (armorPhysicalDamageTaken >= 2) {
                    improvisedArmorActive = false;
                    removeItem("Armadura improvisada", 1);
                    currentHp = Math.min(currentHp, character.maxHp);
                    setStory("EQUIPAMENTO // ARMADURA QUEBRADA",
                            "Sua armadura cai, totalmente danificada e inutilizável...");
                    equipmentBreakNeedsAcknowledgement = inCombat;
                    addEvent("EQUIPAMENTO // Armadura quebrou após receber 2 de dano físico.");
                    pendingStoryAction = inCombat ? this::finishEnemyTurn : this::rebuildRoomOptions;
                }
            }
        }
        updateStatusDisplay();
        lastDamageSummary = "Você recebeu " + amount + " de dano físico.";
        addEvent("DANO RECEBIDO // **" + amount + "** de dano físico; HP atual: " + currentHp + "/" + getMaxHp() + ".");
        if (currentHp <= 0) triggerHpGameOver();
        updateSituationDisplay();
        if (pendingStoryAction != null && !inCombat) {
            rebuildRoomOptions();
        }
    }

    private void triggerHpGameOver() {
        if (gameOver) return;
        gameOver = true;
        inCombat = false;
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
        exhaustionCheckPending = false;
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
        AudioManager.playExplorationMusic();
        enemyTurnPending = false;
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

    /** Efeitos de descanso prontos para quando a exploração ganhar uma ação de dormir. */
    public void applySleepRecovery(int baseHpRecovery, int baseEnergyRecovery) {
        int hpRecovery = Math.max(0, baseHpRecovery);
        int energyRecovery = Math.max(0, baseEnergyRecovery);
        if (hasCharacteristic("Sono profundo")) {
            hpRecovery = (int) Math.round(hpRecovery * 1.5);
            energyRecovery *= 2;
        }
        if (hasTrauma("Sono leve")) {
            hpRecovery /= 2;
            energyRecovery /= 2;
        }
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

    /** Chamado pelo relógio/ciclo diário quando a campanha implementar passagem de dias. */
    public void advanceDay() {
        if (gameOver) return;
        currentDay++;
        if (currentInfection <= 0) {
            updateSituationDisplay();
            addEvent("TEMPO // Um dia se passou. Dia atual: " + currentDay + ".");
            return;
        }
        if (infectionGraceDays > 0) {
            infectionGraceDays--;
        }
        if (hasCharacteristic("Mente resiliente")) {
            int die = rollDie(20);
            int selfControl = getSkillValue("Autocontrole");
            int total = die + selfControl;
            if (total > 15) {
                infectionGraceDays = 1;
                addEvent("CARACTERÍSTICA // Mente resiliente: novo teste diário (" + total
                        + "). Você ganhou mais 1 dia.");
            } else {
                addEvent("CARACTERÍSTICA // Mente resiliente: teste diário falhou (" + total + ").");
            }
        }
        addEvent("TEMPO // Um dia se passou. Dia atual: " + currentDay + ".");
        updateSituationDisplay();
    }

    /** Impede que um golpe finalize um personagem humano quando o trauma Coração mole está ativo. */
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
                return i < character.statValues.length ? character.statValues[i] : 0;
            }
        }
        return 0;
    }

    private int getSkillValue(String skillName) {
        for (int i = 0; i < character.skillNames.length; i++) {
            if (skillName.equalsIgnoreCase(character.skillNames[i])) {
                int baseValue = i < character.skillValues.length ? character.skillValues[i] : 0;
                return baseValue
                        + ("Medicina".equalsIgnoreCase(skillName) ? medicineBookBonus : 0)
                        + permanentSkillBonuses.getOrDefault(skillName, 0);
            }
        }
        return ("Medicina".equalsIgnoreCase(skillName) ? medicineBookBonus : 0)
                + permanentSkillBonuses.getOrDefault(skillName, 0);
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
        currentEnergy = clamp(currentEnergy + energyDelta, 0, character.maxEnergy);
        updateStatusDisplay();
        if (eventMessage != null && !eventMessage.trim().isEmpty()) {
            addEvent(eventMessage);
        }
        if (infectionDelta > 0) {
            applyInfectionGain(infectionDelta, null);
        } else if (infectionDelta < 0) {
            currentInfection = clamp(currentInfection + infectionDelta, 0, character.maxInfection);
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
     * Mapa esquemático em grade de 1 x 1 metro. A sala inicial é retangular.
     * A sala circular e sua ligação só aparecem depois que o jogador entra nela.
     * O mapa pode ser arrastado com o mouse para explorar as áreas já conhecidas.
     */
    private static final class MapPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        // Células ligeiramente menores deixam mais quadrados visíveis sem ampliar o cartão.
        private static final int CELL = 11;
        private static final int ROOM_TWO_CENTER_Y = 11 * CELL;
        private static final int ROOM_THREE_CENTER_X = 17 * CELL;
        private static final int SIDE_CORRIDOR_LENGTH = 5 * CELL;
        private int currentRoom = 1;
        private boolean secondRoomVisited;
        private boolean thirdRoomVisited;
        private boolean leftCorridorDiscovered;
        private boolean rightCorridorDiscovered;
        private int panX;
        private int panY;
        private int dragStartX;
        private int dragStartY;
        private int dragPanX;
        private int dragPanY;

        MapPanel() {
            setOpaque(true);
            setBackground(TERMINAL_BLACK);
            setPreferredSize(new Dimension(330, 170));
            setMinimumSize(new Dimension(220, 145));
            setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            setToolTipText("Arraste o mapa com o mouse. Corredores aparecem após investigar suas portas; salas futuras permanecem ocultas.");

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
                    if (event.getClickCount() >= 2) {
                        centerCurrentRoom();
                    }
                }
            };
            addMouseListener(dragHandler);
            addMouseMotionListener(dragHandler);
        }

        void setMapState(int room, boolean discoveredSecondRoom, boolean discoveredThirdRoom,
                boolean discoveredLeftCorridor, boolean discoveredRightCorridor) {
            boolean roomChanged = currentRoom != room;
            boolean discoveryChanged = secondRoomVisited != discoveredSecondRoom
                    || thirdRoomVisited != discoveredThirdRoom
                    || leftCorridorDiscovered != discoveredLeftCorridor
                    || rightCorridorDiscovered != discoveredRightCorridor;
            currentRoom = room;
            secondRoomVisited = discoveredSecondRoom;
            thirdRoomVisited = discoveredThirdRoom;
            leftCorridorDiscovered = discoveredLeftCorridor;
            rightCorridorDiscovered = discoveredRightCorridor;
            if (roomChanged || discoveryChanged) {
                centerCurrentRoom();
            }
        }

        private void centerCurrentRoom() {
            panX = currentRoom == 3 ? -ROOM_THREE_CENTER_X : 0;
            panY = currentRoom == 1 ? 0 : -ROOM_TWO_CENTER_Y;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int originX = getWidth() / 2 + panX;
            int originY = getHeight() / 2 + panY;
            drawGrid(g, originX, originY);

            Path2D knownRooms = new Path2D.Double();

            // Sala 01: retangular e ligeiramente maior. O jogador começa no centro,
            // na posição representada pela pequena bolinha verde.
            double firstWidth = 13.0 * CELL;
            double firstHeight = 10.0 * CELL;
            knownRooms.append(new java.awt.geom.Rectangle2D.Double(
                    originX - firstWidth / 2.0,
                    originY - firstHeight / 2.0,
                    firstWidth, firstHeight), false);

            if (secondRoomVisited) {
                // Pequena passagem entre a sala retangular e a sala circular.
                double connectorTop = originY + firstHeight / 2.0;
                double connectorBottom = originY + ROOM_TWO_CENTER_Y - 5.0 * CELL;
                knownRooms.append(new java.awt.geom.Rectangle2D.Double(
                        originX - 1.5 * CELL, connectorTop,
                        3.0 * CELL, Math.max(CELL, connectorBottom - connectorTop)), false);

                // Sala 02: salão circular/octogonal.
                Path2D circular = new Path2D.Double();
                int cy = originY + ROOM_TWO_CENTER_Y;
                circular.moveTo(originX - 4 * CELL, cy - 5 * CELL);
                circular.lineTo(originX + 4 * CELL, cy - 5 * CELL);
                circular.lineTo(originX + 6 * CELL, cy - 3 * CELL);
                circular.lineTo(originX + 6 * CELL, cy + 3 * CELL);
                circular.lineTo(originX + 4 * CELL, cy + 5 * CELL);
                circular.lineTo(originX - 4 * CELL, cy + 5 * CELL);
                circular.lineTo(originX - 6 * CELL, cy + 3 * CELL);
                circular.lineTo(originX - 6 * CELL, cy - 3 * CELL);
                circular.closePath();
                knownRooms.append(circular, false);

                // Os corredores laterais só aparecem depois que a porta
                // correspondente foi investigada. O da esquerda termina em
                // uma porta trancada; o da direita leva ao encontro com o Knight.
                double roomTwoLeft = originX - 6.0 * CELL;
                double roomTwoRight = originX + 6.0 * CELL;
                double corridorTop = cy - 1.5 * CELL;
                double corridorHeight = 3.0 * CELL;

                if (leftCorridorDiscovered) {
                    knownRooms.append(new java.awt.geom.Rectangle2D.Double(
                            roomTwoLeft - SIDE_CORRIDOR_LENGTH, corridorTop,
                            SIDE_CORRIDOR_LENGTH, corridorHeight), false);
                }

                if (rightCorridorDiscovered) {
                    knownRooms.append(new java.awt.geom.Rectangle2D.Double(
                            roomTwoRight, corridorTop,
                            SIDE_CORRIDOR_LENGTH, corridorHeight), false);
                }

                if (thirdRoomVisited) {
                    // A terceira sala é revelada somente depois de superar o Knight.
                    knownRooms.append(new java.awt.geom.Rectangle2D.Double(
                            originX + ROOM_THREE_CENTER_X - 6.0 * CELL,
                            cy - 5.0 * CELL, 12.0 * CELL, 10.0 * CELL), false);
                }
            }

            paintRoomShape(g, knownRooms);

            // Símbolos das portas dos corredores laterais.
            if (secondRoomVisited) {
                int cy = originY + ROOM_TWO_CENTER_Y;
                g.setStroke(new BasicStroke(2.2f));
                g.setFont(new Font("Monospaced", Font.BOLD, 8));
                if (leftCorridorDiscovered) {
                    int doorX = originX - 6 * CELL;
                    g.setColor(new Color(255, 115, 115));
                    g.drawLine(doorX, cy - (3 * CELL / 2), doorX, cy + (3 * CELL / 2));
                    g.setColor(new Color(255, 150, 150));
                    g.drawString("ESQ. // TRANCADO",
                            Math.max(4, doorX - 102), cy + 3 * CELL);
                }
                if (rightCorridorDiscovered) {
                    int doorX = originX + 6 * CELL;
                    g.setColor(TERMINAL_GREEN);
                    g.drawLine(doorX, cy - (3 * CELL / 2), doorX, cy + (3 * CELL / 2));
                    g.setColor(DIM_GREEN);
                    g.drawString(thirdRoomVisited ? "DIREITA // ABERTO" : "DIREITA // CORREDOR",
                            doorX + 2, cy + 3 * CELL);
                }
            }

            // Apenas um ponto sólido; sem halo ou círculo externo ao redor do jogador.
            int playerY = currentRoom == 1 ? originY : originY + ROOM_TWO_CENTER_Y;
            int playerX = currentRoom == 3 ? originX + ROOM_THREE_CENTER_X : originX;
            g.setColor(new Color(115, 255, 160));
            g.fillOval(playerX - 4, playerY - 4, 8, 8);

            g.setFont(new Font("Monospaced", Font.BOLD, 9));
            g.setColor(TERMINAL_GREEN);
            g.drawString(currentRoom == 1
                    ? "SALA 01 // CONTENÇÃO"
                    : currentRoom == 2 ? "SALA 02 // LABORATÓRIO CIRCULAR"
                    : "SALA 03 // LARANJEIRA", 7, getHeight() - 19);
            g.setColor(DIM_GREEN);
            g.drawString("ARRASTE PARA MOVER  |  1 QUADRADO = 1 METRO", 7, getHeight() - 6);
            g.dispose();
        }

        private void drawGrid(Graphics2D g, int originX, int originY) {
            g.setColor(new Color(75, 115, 82, 105));
            int startX = Math.floorMod(originX, CELL);
            int startY = Math.floorMod(originY, CELL);
            for (int x = startX; x <= getWidth(); x += CELL) {
                g.drawLine(x, 0, x, getHeight());
            }
            for (int y = startY; y <= getHeight(); y += CELL) {
                g.drawLine(0, y, getWidth(), y);
            }
        }

        private void paintRoomShape(Graphics2D g, Path2D shape) {
            g.setColor(new Color(0, 230, 110, 34));
            g.fill(shape);
            g.setColor(new Color(0, 255, 130, 48));
            g.setStroke(new BasicStroke(8f));
            g.draw(shape);
            g.setColor(new Color(110, 255, 160, 125));
            g.setStroke(new BasicStroke(3f));
            g.draw(shape);
            g.setColor(TERMINAL_GREEN);
            g.setStroke(new BasicStroke(1.8f));
            g.draw(shape);
        }
    }

    /** Coluna vertical que acompanha a largura disponível e rola somente na vertical. */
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
