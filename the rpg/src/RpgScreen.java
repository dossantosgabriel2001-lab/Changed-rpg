import java.awt.BorderLayout;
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
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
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

    private int currentHp;
    private int currentEnergy;
    private int currentInfection;

    private JTextPane storyText;
    private JTextPane eventLog;
    private JPanel optionsPanel;
    private JTextArea situationText;
    private JTextArea inventoryText;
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
    private int lastDieSides;
    private int lastDieResult;
    private boolean persistentRerollAvailable;
    private boolean lastDieWasAfterSleep;
    private int breathsUsed;
    private int efficientStrikeCounter;
    private CombatMenu combatMenu = CombatMenu.MAIN;

    private enum CombatMenu {
        MAIN, SPECIAL, INVENTORY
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
        super(new BorderLayout(14, 14));
        if (character == null) {
            throw new IllegalArgumentException("A ficha do personagem não pode ser nula.");
        }
        this.character = character;
        this.closeAction = closeAction;

        currentHp = character.maxHp;
        currentEnergy = character.maxEnergy;
        currentInfection = 0;

        initializeStartingInventory();

        setOpaque(true);
        setBackground(TERMINAL_BLACK);
        setBorder(BorderFactory.createEmptyBorder(14, 16, 16, 16));
        add(createHeader(), BorderLayout.NORTH);
        add(createMainColumns(), BorderLayout.CENTER);

        updateSituationDisplay();
        updateInventoryDisplay();
        updateStatusDisplay();

        setStory("DESPERTAR // SALA DE CONTENÇÃO", getInitialNarrative());
        addEvent("SISTEMA // Ficha de " + character.name + " validada.");
        addEvent("SISTEMA // Sessão iniciada. Status restaurados.");
        addEvent("SISTEMA // O personagem acordou na sala de contenção.");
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
        } else if ("Cientista".equalsIgnoreCase(character.className)) {
            addItem("Cartão de acesso nível 2", 1);
        } else if ("Guarda".equalsIgnoreCase(character.className)) {
            addItem("Bastão de choque", 1);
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
        panel.setBorder(BorderFactory.createEmptyBorder(60, 18, 18, 18));
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        hpBar = createStatusBar(HP_COLOR);
        energyBar = createStatusBar(ENERGY_COLOR);
        infectionBar = createStatusBar(INFECTION_COLOR);
        hpValue = createStatusValueLabel();
        energyValue = createStatusValueLabel();
        infectionValue = createStatusValueLabel();

        panel.add(createStatusBlock("PONTOS DE VIDA", hpBar, hpValue));
        panel.add(Box.createVerticalStrut(15));
        panel.add(createStatusBlock("ENERGIA", energyBar, energyValue));
        panel.add(Box.createVerticalStrut(15));
        panel.add(createStatusBlock("INFECÇÃO", infectionBar, infectionValue));
        panel.add(Box.createVerticalStrut(18));

        situationText = createDynamicTextArea(4);
        panel.add(createDynamicInfoCard("> SITUAÇÃO DO JOGADOR", situationText));
        panel.add(Box.createVerticalStrut(10));

        inventoryText = createDynamicTextArea(4);
        panel.add(createDynamicInfoCard("> INVENTÁRIO", inventoryText));
        panel.add(Box.createVerticalStrut(10));
        panel.add(createConditionCard());
        panel.add(Box.createVerticalGlue());
        return panel;
    }

    /** Centro: cena atual, botões de ação e registro cronológico. */
    private JPanel createGameplayPanel() {
        TerminalPanel panel = new TerminalPanel("CENA // SALA DE CONTENÇÃO");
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
        optionsPanel = new JPanel(new GridLayout(0, 2, 8, 8));
        optionsPanel.setOpaque(false);
        choiceArea.add(optionsPanel, BorderLayout.CENTER);
        choiceArea.setPreferredSize(new Dimension(100, 190));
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
        details.setOpaque(false);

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

        StringBuilder skills = new StringBuilder();
        for (int i = 0; i < character.skillNames.length; i++) {
            int value = i < character.skillValues.length ? character.skillValues[i] : 0;
            skills.append(String.format("%-16s %d%n", character.skillNames[i], value));
        }
        details.add(createInfoCard("> PERÍCIAS", skills.toString()));

        JScrollPane scroll = new JScrollPane(details,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        styleTerminalScrollBar(scroll);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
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
        situationText.setText("Nome: " + character.name
                + "\nIdade: " + character.age
                + "\nClasse: " + character.className
                + "\nLocal: Sala de contenção"
                + "\nEstado: " + (gameOver ? "GAME OVER"
                        : (inCombat ? (enemyTurnPending ? "Aguardando ação da gosma" : "Em combate")
                        : "Acordado / nauseado"))
                + (gooAttached ? "\nGosma grudada: " + (gooAttachedToFoot ? "pé" : "mão/braço") : "")
                + (infectionGraceDays > 0 ? "\nMente resiliente: +" + infectionGraceDays + " dia" : ""));
        situationText.setCaretPosition(0);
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
            builder.append(entry.getKey());
            if (entry.getValue() > 1) {
                builder.append(" x").append(entry.getValue());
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
    }

    private void updateStatusDisplay() {
        hpValue.setText(currentHp + " / " + character.maxHp);
        energyValue.setText(currentEnergy + " / " + character.maxEnergy);
        infectionValue.setText(currentInfection + " / " + character.maxInfection);
        hpBar.setValue(percent(currentHp, character.maxHp));
        energyBar.setValue(percent(currentEnergy, character.maxEnergy));
        infectionBar.setValue(percent(currentInfection, character.maxInfection));

        String condition;
        if (currentHp <= 0) {
            condition = "MORTO";
        } else if (percent(currentHp, character.maxHp) <= 30) {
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
        } else if (inCombat) {
            rebuildCombatOptions();
            return;
        } else if (gooStage == GooStage.ATTACHED_FIRST) {
            addActionOption("RESISTIR!  [3 ENERGIA]", this::resistGooFirstAttempt);
        } else if (gooStage == GooStage.RETRY) {
            addActionOption("TENTAR NOVAMENTE  [5 ENERGIA]", this::resistGooSecondAttempt);
        } else if (gooStage == GooStage.OFFER) {
            addActionOption("TOCAR NA GOSMA", this::touchGoo);
            addActionOption("DEIXAR A GOSMA", this::leaveGoo);
        } else if (gooStage == GooStage.WARNING) {
            addActionOption("TOCAR MESMO ASSIM", this::confirmGooTouch);
            addActionOption("DEIXAR A GOSMA", this::leaveGoo);
        } else if (secondDuctChecked && !gooEnemyDefeated) {
            addActionOption("LUTAR", this::startCombat);
        } else if (gooEnemyDefeated && !thirdDuctChecked) {
            addActionOption("VERIFICAR O DUTO NOVAMENTE", this::checkDuctsThirdTime);
        } else if (!gooEnemyDefeated) {
            if (!ductsChecked) {
                addActionOption("VERIFICAR OS DUTOS", this::checkDucts);
            }
            if (!documentsChecked) {
                String label = "Sujeito de Teste".equalsIgnoreCase(character.className)
                        ? "VERIFICAR OS PAPÉIS" : "VERIFICAR OS DOCUMENTOS";
                addActionOption(label, this::checkDocuments);
            }
            if (!capsuleChecked) {
                addActionOption("VERIFICAR A CÁPSULA", this::checkCapsule);
            }
            if (!cameraChecked) {
                addActionOption("VERIFICAR A MÁQUINA DE FOTOS", this::checkCamera);
            }
            if (gooStage == GooStage.UNSEEN) {
                addActionOption("VERIFICAR A GOSMA", this::inspectGoo);
            }
            if (allInitialInspectionsDone() && !secondDuctChecked) {
                addActionOption("VERIFICAR OS DUTOS NOVAMENTE", this::checkDuctsAgain);
            }
            if (optionsPanel.getComponentCount() == 0) {
                optionsPanel.add(createOptionNotice(
                        "Nenhuma ação nova disponível nesta sala.", DIM_GREEN, 2));
            }
        } else if (thirdDuctChecked) {
            optionsPanel.add(createOptionNotice(
                    "O botão foi pressionado. Algo destravou.", TERMINAL_GREEN, 2));
        }

        optionsPanel.revalidate();
        optionsPanel.repaint();
    }

    private boolean allInitialInspectionsDone() {
        return ductsChecked && documentsChecked && capsuleChecked && cameraChecked;
    }

    private void rebuildCombatOptions() {
        optionsPanel.removeAll();
        if (enemyTurnPending) {
            optionsPanel.add(createOptionNotice(
                    "TURNO DA GOSMA // HP: " + gooEnemyHp + "/14\n"
                    + "Sua ação terminou. Clique em PROSSEGUIR para resolver o movimento "
                    + "da criatura e registrar a rolagem da situação.",
                    new Color(220, 240, 255), 3));
            addActionOption("PROSSEGUIR", this::resolveEnemyTurn);
        } else if (combatMenu == CombatMenu.SPECIAL) {
            addActionOption("RESPIRAR", this::combatBreathe);
            addActionOption("SUPER CHUTE  [90% | 8 ENERGIA]", this::combatSuperKick);
            addActionOption("NADA...", this::combatDoNothing);
            addActionOption("VOLTAR", () -> {
                combatMenu = CombatMenu.MAIN;
                rebuildRoomOptions();
            });
        } else if (combatMenu == CombatMenu.INVENTORY) {
            addInventoryCombatOptions();
            addActionOption("VOLTAR", () -> {
                combatMenu = CombatMenu.MAIN;
                rebuildRoomOptions();
            });
        } else {
            optionsPanel.add(createOptionNotice(
                    "GOSMA BRANCA // HP: " + gooEnemyHp + "/14",
                    new Color(220, 240, 255), 2));
            addActionOption("BATER  [1 ENERGIA]", this::combatBasicAttack);
            addActionOption("ESPECIAL", () -> {
                combatMenu = CombatMenu.SPECIAL;
                setStory("AÇÕES ESPECIAIS", "Você procura uma abertura para usar uma técnica diferente.");
                rebuildRoomOptions();
            });
            addActionOption("USAR ITENS", () -> {
                combatMenu = CombatMenu.INVENTORY;
                setStory("INVENTÁRIO", "Você procura algo que possa ser usado durante a luta.");
                rebuildRoomOptions();
            });
            addActionOption("DEFENDER  [+1 ENERGIA]", this::combatDefend);
            JButton run = createButton("> FUGIR  [BLOQUEADO]", 12);
            run.setHorizontalAlignment(SwingConstants.LEFT);
            run.setEnabled(false);
            run.setToolTipText("A sala está fechada. Não é possível fugir desta luta.");
            optionsPanel.add(run);
        }
        optionsPanel.revalidate();
        optionsPanel.repaint();
        updateSituationDisplay();
    }

    private void addInventoryCombatOptions() {
        optionsPanel.add(createOptionNotice(
                "Nenhum item útil para usar nesta luta.", DIM_GREEN, 2));
    }

    private void addActionOption(String label, Runnable action) {
        JButton button = createButton("> " + label, 12);
        button.setText(wrapButtonHtml("> " + label, 190));
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setVerticalAlignment(SwingConstants.CENTER);
        button.setPreferredSize(new Dimension(220, 54));
        button.setMinimumSize(new Dimension(120, 46));
        button.setToolTipText("Selecionar esta ação.");
        button.addActionListener(event -> action.run());
        optionsPanel.add(button);
    }

    /** Mensagem informativa com quebra de linha para não cortar status ou avisos. */
    private JTextArea createOptionNotice(String message, Color color, int rows) {
        int calculatedRows = estimateOptionRows(message);
        JTextArea notice = new JTextArea(message, Math.max(rows, calculatedRows), 16);
        notice.setEditable(false);
        notice.setFocusable(false);
        notice.setLineWrap(true);
        notice.setWrapStyleWord(true);
        notice.setOpaque(false);
        notice.setForeground(color);
        notice.setFont(rpgFont(12, Font.BOLD));
        notice.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        return notice;
    }

    /** Calcula linhas mínimas para mensagens dentro das células de opções. */
    private int estimateOptionRows(String message) {
        if (message == null || message.isBlank()) {
            return 1;
        }
        int rows = 0;
        for (String line : message.split("\\R", -1)) {
            rows += Math.max(1, (int) Math.ceil(line.length() / 22.0));
        }
        return Math.max(1, rows);
    }

    private String wrapButtonHtml(String text, int width) {
        String escaped = text.replace("&", "&amp;")
                .replace("<", "&lt;").replace(">", "&gt;");
        return "<html><div style='width:" + width + "px; white-space:normal;'>"
                + escaped + "</div></html>";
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
            int shards = 2 + (luck - 3);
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
        if (!allInitialInspectionsDone() || secondDuctChecked || inCombat || gameOver
                || gooStage == GooStage.OFFER || gooStage == GooStage.WARNING
                || gooStage == GooStage.ATTACHED_FIRST || gooStage == GooStage.RETRY) {
            return;
        }
        String prompt = "Você ouve algo se movendo dentro da ventilação, tem um som gosmento...";
        if (touchedGoo) {
            prompt += "\n\nIsso não te dá uma sensação boa.";
        }
        setStory("MOVIMENTO NA VENTILAÇÃO", prompt);
        addEvent(prompt);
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
        int strength = getStatValue("Força");
        int total = die + strength;
        addEvent("ROLAGEM // 1d20 (" + die + ") + Força (" + strength + ") = **"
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
        String result = "Após essa luta, você verifica o duto pela terceira vez e, dessa vez, "
                + "acaba observando um botão. Após esticar seu braço com medo até ele, "
                + "você o aperta e ouve um click na sala em que está.";
        setStory("BOTÃO OCULTO", result);
        addEvent("AÇÃO // Verificar o duto pela terceira vez.");
        addEvent(result);
        rebuildRoomOptions();
    }

    private void startCombat() {
        inCombat = true;
        enemyTurnPending = false;
        combatMenu = CombatMenu.MAIN;
        gooEnemyHp = 14;
        breathsUsed = 0;
        efficientStrikeCounter = 0;
        gooAttached = false;
        gooAttachedToFoot = false;
        gooAttachedThisTurn = false;
        gooBonusNextGrab = false;
        defendingThisTurn = false;
        setStory("COMBATE // GOSMA BRANCA", "A criatura está diante de você. Ela se move de "
                + "forma irregular, como se estivesse se preparando para atacar.");
        addEvent("COMBATE // Gosma branca encontrada. HP: 14.");
        rebuildRoomOptions();
    }

    private void combatBasicAttack() {
        boolean efficient = hasCharacteristic("Eficiente");
        boolean freeStrike = efficient && efficientStrikeCounter >= 2;
        if (freeStrike) {
            efficientStrikeCounter = 0;
            addEvent("CARACTERÍSTICA // Eficiente: este golpe não consome energia.");
        } else {
            if (!spendEnergy(1, "bater na gosma")) {
                return;
            }
        }

        int aimRoll = rollDie(20);
        int aimSkill = getSkillValue("Pontaria");
        int aim = aimRoll + aimSkill;

        if (aim < 5) {
            addEvent("TESTE DE ACERTO // 1d20 (" + aimRoll + ") + Pontaria ("
                    + aimSkill + ") = **" + aim + "**. Mínimo: **5**. Resultado: **ERROU**.");
            String miss = "Você acaba errando a gosma...";
            setStory("ATAQUE // ERROU", miss);
            addEvent(miss);
            finishPlayerTurn();
            return;
        }
        addEvent("TESTE DE ACERTO // 1d20 (" + aimRoll + ") + Pontaria ("
                + aimSkill + ") = **" + aim + "**. Mínimo: **5**. Resultado: **ACERTOU**.");
        if (efficient) {
            efficientStrikeCounter = freeStrike ? 0 : efficientStrikeCounter + 1;
        }

        int dieSides = getEquippedWeaponDamageDie();
        int damageRoll = rollDie(dieSides);
        int strengthValue = getStatValue("Força");
        int strengthBonus = getStrengthDamageBonus();
        int damageBeforeWeakness = Math.max(0, damageRoll + strengthBonus);
        int damage = applyWeaknessDamagePenalty(damageBeforeWeakness);
        addDamageCalculationEvent(dieSides, damageRoll, strengthValue, strengthBonus,
                damageBeforeWeakness, damage);
        gooEnemyHp = Math.max(0, gooEnemyHp - damage);
        if (gooAttached) {
            gooDamageSinceAttachment += damage;
        }
        String dialogue;
        if ("Guarda".equalsIgnoreCase(character.className)) {
            dialogue = "Você bate seu bastão com tudo contra a gosma, e por sorte ele parece "
                    + "ser bem efetivo contra ela.";
        } else if ("Cientista".equalsIgnoreCase(character.className)) {
            dialogue = "Você soca a gosma, mesmo sabendo que essa é a pior opção possível. "
                    + "Por sorte, ela não gruda em você e se afasta com o golpe.";
        } else {
            dialogue = "Você acerta a gosma com seu canivete, e ele só passa direto por ela, "
                    + "mas parece ter tido algum tipo de efeito nela mesmo assim.";
        }
        setStory("ATAQUE // ACERTOU", dialogue + "\n\nDano causado: **" + damage
                + "**. HP da gosma: **" + gooEnemyHp + "/14**.");
        addEvent(dialogue);
        addEvent("COMBATE // Dano causado: " + damage + ". Gosma: " + gooEnemyHp + "/14 HP.");
        checkAttachedGooRelease();
        finishPlayerTurn();
    }

    private int getEquippedWeaponDamageDie() {
        if (inventory.getOrDefault("Bastão de choque", 0) > 0) {
            return 10;
        }
        if (inventory.getOrDefault("Canivete", 0) > 0) {
            return 6;
        }
        return 4;
    }

    private int getStrengthDamageBonus() {
        return getStatValue("Força") - 3;
    }

    /**
     * Explica o dano em partes para deixar claro que o modificador de Força
     * não é uma segunda aplicação do trauma Condenado. rollDie já devolve
     * o resultado do dado depois da penalidade de Condenado.
     */
    private void addDamageCalculationEvent(int dieSides, int adjustedDieResult,
            int strengthValue, int strengthBonus, int beforeWeakness, int finalDamage) {
        StringBuilder calculation = new StringBuilder();
        calculation.append("DANO // 1d").append(dieSides)
                .append(" após Condenado: ").append(adjustedDieResult)
                .append(" + Força (").append(strengthValue).append(" - 3 = ")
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
        if (currentHp * 2 < character.maxHp) {
            showCombatNotice("HP INSUFICIENTE", "Você não consegue usar Respirar com menos de 50% de HP.");
            return;
        }
        breathsUsed++;
        int die = rollDie(2);
        int medicine = getSkillValue("Medicina");
        int recovery = Math.max(0, die + medicine);
        currentEnergy = clamp(currentEnergy + recovery, 0, character.maxEnergy);
        updateStatusDisplay();
        String result = "Você respira fundo e tenta recuperar o fôlego. Energia recuperada: **"
                + recovery + "** (1d2 + Medicina). Usos nesta luta: " + breathsUsed + "/3.";
        setStory("ESPECIAL // RESPIRAR", result);
        addEvent("COMBATE // Respirar: 1d2 (" + die + ") + Medicina (" + medicine
                + ") = " + recovery + " de energia.");
        finishPlayerTurn();
    }

    private void combatSuperKick() {
        if (!spendEnergy(8, "usar Super chute")) {
            return;
        }
        if (!rollPercentage(90, "Super chute")) {
            gooAttached = true;
            gooAttachedToFoot = true;
            gooAttachedThisTurn = true;
            gooDamageSinceAttachment = 0;
            String result = "Você tenta acertar um super chute, mas calcula mal o movimento. "
                    + "A gosma se lança e gruda no seu pé!";
            setStory("ESPECIAL // FALHA CRÍTICA", result);
            addEvent("COMBATE // Super chute falhou; a gosma grudou no pé do jogador.");
            finishPlayerTurn();
            return;
        }

        int die = rollDie(12);
        int strengthValue = getStatValue("Força");
        int bonus = getStrengthDamageBonus();
        int damageBeforeWeakness = Math.max(0, die + bonus);
        int damage = applyWeaknessDamagePenalty(damageBeforeWeakness);
        addDamageCalculationEvent(12, die, strengthValue, bonus,
                damageBeforeWeakness, damage);
        gooEnemyHp = Math.max(0, gooEnemyHp - damage);
        if (gooAttached) {
            gooDamageSinceAttachment += damage;
        }
        String result = "Você concentra força no corpo e acerta um super chute contra a gosma! "
                + "Dano causado: **" + damage + "**. HP da gosma: **" + gooEnemyHp + "/14**.";
        setStory("ESPECIAL // SUPER CHUTE", result);
        addEvent("COMBATE // Super chute: 1d12 (" + die + ") + Força (" + bonus
                + ") = " + damage + " de dano.");
        checkAttachedGooRelease();
        finishPlayerTurn();
    }

    private void combatDoNothing() {
        setStory("ESPECIAL // NADA...", "Você ainda pode aprender algo valioso no futuro para usar... "
                + "se você sobreviver, obviamente.");
        addEvent("COMBATE // Você decidiu não usar uma habilidade especial.");
        combatMenu = CombatMenu.SPECIAL;
        rebuildRoomOptions();
    }

    private void combatDefend() {
        currentEnergy = clamp(currentEnergy + 1, 0, character.maxEnergy);
        defendingThisTurn = true;
        updateStatusDisplay();
        setStory("DEFESA", "Você se protege, reduzindo em 50% o próximo dano e a próxima infecção "
                + "que receber nesta rodada. Recupera **1 de energia**.");
        addEvent("COMBATE // Defesa: redução de 50% e +1 de energia.");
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

        // Não resolve a ação da criatura automaticamente: o jogador confirma
        // quando estiver pronto para ver a rolagem e o resultado do turno dela.
        enemyTurnPending = true;
        combatMenu = CombatMenu.MAIN;
        addEvent("COMBATE // Sua ação terminou. Aguardando PROSSEGUIR para o turno da gosma.");
        updateSituationDisplay();
        rebuildRoomOptions();
    }

    private void resolveEnemyTurn() {
        if (!inCombat || gameOver || !enemyTurnPending) {
            return;
        }
        enemyTurnPending = false;
        addEvent("COMBATE // PROSSEGUIR: resolvendo a ação da gosma.");
        enemyTurn();
        if (gameOver) {
            return;
        }
        if (gooEnemyHp <= 0) {
            defeatGooEnemy();
            return;
        }
        combatMenu = CombatMenu.MAIN;
        updateSituationDisplay();
        rebuildRoomOptions();
    }

    private void enemyTurn() {
        if (!inCombat || gameOver || gooEnemyHp <= 0) {
            defendingThisTurn = false;
            return;
        }

        if (gooAttached) {
            if (gooAttachedThisTurn) {
                gooAttachedThisTurn = false;
                defendingThisTurn = false;
                String result = "A gosma continua grudada no seu "
                        + (gooAttachedToFoot ? "pé" : "braço")
                        + ", mas ainda não consegue se espalhar mais neste turno.";
                setStory("INIMIGO // GOSMA GRUDADA", result);
                addEvent(result);
                return;
            }
            int infection = defendingThisTurn ? 5 : 10;
            applyInfectionGain(infection,
                    "A gosma continua grudada em você e se espalha pelo corpo.");
            addEvent("INFECÇÃO // +" + infection + (defendingThisTurn
                    ? " (reduzida pela defesa)." : " pela gosma grudada."));
            defendingThisTurn = false;
            if (gameOver) {
                return;
            }
            checkAttachedGooRelease();
            return;
        }

        if (gooBonusNextGrab) {
            addEvent("SITUAÇÃO // A gosma preparou o avanço no turno anterior; agora usa GRUDAR.");
            enemyGrab();
            defendingThisTurn = false;
            return;
        }

        // A criatura escolhe seu movimento em uma rolagem de situação própria.
        // Condenado afeta o personagem, não os resultados da criatura.
        int situationRoll = RANDOM.nextInt(3) + 1;
        String[] moveNames = {"GRUDAR", "BALANÇAR", "RECUAR"};
        addEvent("SITUAÇÃO // 1d3 da gosma = " + situationRoll
                + " — movimento: " + moveNames[situationRoll - 1] + ".");
        int move = situationRoll - 1;
        if (move == 0) {
            enemyGrab();
        } else if (move == 1) {
            gooBonusNextGrab = true;
            String result = "A gosma fica balançando, se preparando para se jogar contra você. "
                    + "O próximo movimento de agarrar terá +2 de bônus.";
            setStory("INIMIGO // BALANÇAR", result);
            addEvent("INIMIGO // A gosma balança e prepara um avanço (+2 no próximo agarrão).");
        } else {
            gooEnemyHp = Math.min(14, gooEnemyHp + 2);
            String result = "A gosma recua por um instante, se recompondo. Ela recupera **2 HP**.";
            setStory("INIMIGO // RECUAR", result);
            addEvent("INIMIGO // A gosma recuou e recuperou 2 HP. HP atual: " + gooEnemyHp + "/14.");
        }
        if (!gooAttached) {
            defendingThisTurn = false;
        }
    }

    private void enemyGrab() {
        int dexterity = getStatValue("Destreza");
        int acrobatics = getSkillValue("Acrobacia");
        int die = rollDie(20);
        int total = die + dexterity + acrobatics;
        int difficulty = 12;
        // O balanço anterior concede +2 à gosma, tornando a esquiva mais difícil.
        if (gooBonusNextGrab) {
            difficulty += 2;
            gooBonusNextGrab = false;
        }
        addEvent("TESTE DE ESQUIVA // 1d20 (" + die + ") + Destreza (" + dexterity
                + ") + Acrobacia (" + acrobatics + ") = **" + total
                + "**. Necessário: **" + difficulty + "**.");
        if (total >= difficulty) {
            String result = "A gosma se lança em sua direção, mas você consegue se esquivar no último instante.";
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
            setStory("INIMIGO // GRUDAR", result);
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
        inCombat = false;
        enemyTurnPending = false;
        gooEnemyDefeated = true;
        gooAttached = false;
        gooAttachedToFoot = false;
        gooAttachedThisTurn = false;
        String result = "A gosma perde a forma e simplesmente se dissolve no chão, deixando "
                + "apenas uma mancha branca e viscosa.";
        setStory("COMBATE // VITÓRIA", result);
        addEvent("COMBATE // Gosma derrotada. A criatura se dissolveu no chão.");
        rebuildRoomOptions();
    }

    private void showCombatNotice(String title, String message) {
        setStory(title, message);
        addEvent(message);
        rebuildRoomOptions();
    }

    private boolean spendEnergy(int amount, String reason) {
        if (currentEnergy < amount) {
            String message = "Você não tem energia suficiente para " + reason + ". "
                    + "Energia disponível: " + currentEnergy + "; necessária: " + amount + ".";
            setStory("ENERGIA INSUFICIENTE", message);
            addEvent(message);
            if (inCombat && currentEnergy <= 0) {
                triggerEnergyGameOver();
            } else {
                rebuildRoomOptions();
            }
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
        if (persistentRerollAvailable) {
            lastDieWasAfterSleep = true;
        }
        String penalty = modifier == 0 ? ""
                : " " + modifier + " (Condenado; "
                + (safeSides >= 20 ? "d20 ou maior" : "dado menor que d20")
                + ") = " + total;
        addEvent("DADO // 1d" + safeSides + " = " + raw + penalty + ".");
        return total;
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
        addEvent("CHANCE // " + actionName + ": " + chance + "% — "
                + (success ? "SUCESSO" : "FALHA") + ".");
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
        int before = currentInfection;
        currentInfection = clamp(currentInfection + amount, 0, character.maxInfection);
        updateStatusDisplay();
        if (reason != null && !reason.isBlank()) {
            addEvent(reason);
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
        }
    }

    private void triggerEnergyGameOver() {
        if (gameOver) {
            return;
        }
        gameOver = true;
        inCombat = false;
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
        enemyTurnPending = false;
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
        changeStatus(hpRecovery, energyRecovery, 0,
                "DESCANSO // Recuperou " + hpRecovery + " HP e " + energyRecovery + " de energia.");
        if (hasCharacteristic("Persistente")) {
            persistentRerollAvailable = true;
            lastDieWasAfterSleep = false;
            addEvent("CARACTERÍSTICA // Persistente: você poderá repetir um dado depois de realizar uma nova rolagem.");
        }
    }

    /** Repetição opcional do último dado concedida por Persistente após um descanso. */
    public int rerollLastDieAfterSleep() {
        if (!persistentRerollAvailable || !lastDieWasAfterSleep || lastDieSides <= 0) {
            return lastDieResult;
        }
        persistentRerollAvailable = false;
        lastDieWasAfterSleep = false;
        int result = rollDie(lastDieSides);
        persistentRerollAvailable = false;
        addEvent("CARACTERÍSTICA // Persistente: o dado foi repetido e resultou em " + result + ".");
        return result;
    }

    /** Chamado pelo relógio/ciclo diário quando a campanha implementar passagem de dias. */
    public void advanceDay() {
        if (currentInfection <= 0 || gameOver) {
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
                addEvent("CARACTERÍSTICA // Mente resiliente: novo teste diário "
                        + "(" + total + "). Você ganhou mais 1 dia.");
            } else {
                addEvent("CARACTERÍSTICA // Mente resiliente: teste diário falhou (" + total + ").");
            }
        }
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
                return i < character.skillValues.length ? character.skillValues[i] : 0;
            }
        }
        return 0;
    }

    /** API para futuros sistemas de combate, exploração e cura. */
    public void changeStatus(int hpDelta, int energyDelta, int infectionDelta,
            String eventMessage) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> changeStatus(
                    hpDelta, energyDelta, infectionDelta, eventMessage));
            return;
        }
        currentHp = clamp(currentHp + hpDelta, 0, character.maxHp);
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
        private final String header;

        TerminalPanel(String header) {
            super(new BorderLayout());
            this.header = header;
            setOpaque(true);
            setBackground(TERMINAL_BLACK);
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
