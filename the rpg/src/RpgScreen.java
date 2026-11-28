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
    private GooStage gooStage = GooStage.UNSEEN;
    private int gooAttempt = 0;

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
        title.setFont(new Font("Monospaced", Font.BOLD, 23));
        title.setForeground(TERMINAL_GREEN);
        header.add(title, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        JLabel session = new JLabel("SESSÃO ATIVA");
        session.setFont(new Font("Monospaced", Font.BOLD, 13));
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
        storyScroll.getVerticalScrollBar().setUnitIncrement(16);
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
        historyScroll.getVerticalScrollBar().setUnitIncrement(16);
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
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JTextArea createDynamicTextArea(int rows) {
        JTextArea area = new JTextArea(rows, 24);
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(new Font("Monospaced", Font.PLAIN, 12));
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
        conditionLabel.setFont(new Font("Monospaced", Font.BOLD, 13));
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
        int rows = estimateWrappedRows(safeContent, 42);
        JTextArea body = new JTextArea(safeContent, rows, 42);
        body.setEditable(false);
        body.setFocusable(false);
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        body.setFont(new Font("Monospaced", Font.PLAIN, 12));
        body.setForeground(DIM_GREEN);
        body.setBackground(TERMINAL_BLACK);
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(2, 2, 0, 2));

        JButton toggle = new JButton("[-] " + titleText);
        toggle.setFont(new Font("Monospaced", Font.BOLD, 13));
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
        label.setFont(new Font("Monospaced", Font.BOLD, 13));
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
        label.setFont(new Font("Monospaced", Font.BOLD, 13));
        label.setForeground(TERMINAL_GREEN);
        return label;
    }

    private JTextPane createStyledTextPane(int fontSize) {
        JTextPane pane = new JTextPane();
        pane.setEditable(false);
        pane.setFocusable(false);
        pane.setFont(new Font("Monospaced", Font.PLAIN, fontSize));
        pane.setForeground(TERMINAL_GREEN);
        pane.setBackground(TERMINAL_BLACK);
        pane.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        return pane;
    }

    private JButton createButton(String text, int fontSize) {
        JButton button = new JButton(text);
        button.setFont(new Font("Monospaced", Font.BOLD, fontSize));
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
                + "\nLocal: Sala de contenção\nEstado: Acordado / nauseado");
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
            StyleConstants.setFontSize(heading, 15);
            document.insertString(document.getLength(), title + "\n\n", heading);
            appendMarkedText(document, body, TERMINAL_GREEN, 14);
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
            StyleConstants.setFontSize(timestamp, 11);
            document.insertString(document.getLength(),
                    "[" + LocalTime.now().format(TIME_FORMAT) + "] ", timestamp);
            appendMarkedText(document, message.trim() + "\n\n", TERMINAL_GREEN, 12);
        } catch (BadLocationException exception) {
            // Se o documento mudar, o próximo evento será registrado normalmente.
        }
        trimEventLogIfNeeded();
        eventLog.setCaretPosition(document.getLength());
    }

    private void trimEventLogIfNeeded() {
        StyledDocument document = eventLog.getStyledDocument();
        int length = document.getLength();
        if (length <= MAX_LOG_CHARACTERS) {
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
        } catch (BadLocationException exception) {
            // A limpeza pode ser refeita quando o próximo evento for adicionado.
        }
    }

    private void rebuildRoomOptions() {
        optionsPanel.removeAll();

        if (gooStage == GooStage.ATTACHED_FIRST) {
            addActionOption("RESISTIR!  [3 ENERGIA]", this::resistGooFirstAttempt);
        } else if (gooStage == GooStage.RETRY) {
            addActionOption("TENTAR NOVAMENTE  [5 ENERGIA]", this::resistGooSecondAttempt);
        } else if (gooStage == GooStage.OFFER) {
            addActionOption("TOCAR NA GOSMA", this::touchGoo);
            addActionOption("DEIXAR A GOSMA", this::leaveGoo);
        } else if (gooStage == GooStage.WARNING) {
            addActionOption("TOCAR MESMO ASSIM", this::confirmGooTouch);
            addActionOption("DEIXAR A GOSMA", this::leaveGoo);
        } else {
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
            if (optionsPanel.getComponentCount() == 0) {
                JLabel finished = new JLabel("Nenhuma ação nova disponível nesta sala.");
                finished.setFont(new Font("Monospaced", Font.BOLD, 12));
                finished.setForeground(DIM_GREEN);
                optionsPanel.add(finished);
            }
        }

        optionsPanel.revalidate();
        optionsPanel.repaint();
    }

    private void addActionOption(String label, Runnable action) {
        JButton button = createButton("> " + label, 12);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setToolTipText("Selecionar esta ação.");
        button.addActionListener(event -> action.run());
        optionsPanel.add(button);
    }

    private void checkDucts() {
        ductsChecked = true;
        addEvent("AÇÃO // Verificar os dutos.");
        String result = "Você se aproxima do duto e tenta ouvir o que há do outro lado. "
                + "Você ouve algo se rastejando por lá. Por segurança, prefere se afastar.";
        setStory("DUTO DE VENTILAÇÃO", result);
        addEvent(result);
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
            // Sem pontos em Intuição, o aviso é ignorado e o contato acontece diretamente.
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
        rebuildRoomOptions();
    }

    private void startGooContact() {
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
        if (currentEnergy < energyCost) {
            String message = "Você não tem energia suficiente para fazer isso. "
                    + "Energia disponível: " + currentEnergy + "; energia necessária: "
                    + energyCost + ".";
            setStory("ENERGIA INSUFICIENTE", message);
            addEvent(message);
            rebuildRoomOptions();
            return;
        }

        currentEnergy -= energyCost;
        updateStatusDisplay();
        addEvent("STATUS // " + energyCost + " de energia gastos na tentativa de resistir.");

        int die = RANDOM.nextInt(20) + 1;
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
            currentInfection = clamp(currentInfection + 20, 0, character.maxInfection);
            updateStatusDisplay();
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
        currentInfection = clamp(currentInfection + infectionGain, 0, character.maxInfection);
        updateStatusDisplay();
        gooStage = GooStage.RESOLVED;
        setStory(title, result);
        addEvent("INFECÇÃO // +" + infectionGain + ".");
        addEvent(result);
        rebuildRoomOptions();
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
        currentInfection = clamp(currentInfection + infectionDelta, 0, character.maxInfection);
        updateStatusDisplay();
        if (eventMessage != null && !eventMessage.trim().isEmpty()) {
            addEvent(eventMessage);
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
            g.setFont(new Font("Monospaced", Font.BOLD, 13));
            g.drawString(header, 20, 34);
            g.drawLine(18, 45, getWidth() - 19, 45);
            g.dispose();
        }
    }
}
