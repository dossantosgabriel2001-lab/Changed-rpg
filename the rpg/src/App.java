/*
 * ============================================================================
 * SYSTEM TERMINAL // CHARACTER SETUP
 * ============================================================================
 *
 * Criador de personagem em Java Swing, com visual de terminal monocromático.
 * A tela de jogo fica separada na classe RpgScreen.java.
 * A aplicação inicia em tela cheia sem decoração de janela.
 *
 * ORGANIZAÇÃO DO PROJETO
 *  - App.java: criação da ficha, distribuição de pontos, validação e transição.
 *  - RpgScreen.java: interface da sessão, status do jogador e histórico de eventos.
 *  - RpgScreen.CharacterSheet: cópia dos dados transferidos entre as duas telas.
 *
 * REGRAS DA FICHA
 *  - Nome obrigatório.
 *  - Idade inteira entre 20 e 50 anos.
 *  - 16 pontos de atributos devem ser distribuídos.
 *  - 4 pontos de perícia devem ser distribuídos.
 *  - Cada atributo pode receber de 0 a 5 pontos.
 *  - Cada perícia pode receber até 2 pontos, mas somente uma pode chegar a 2.
 *    Os quatro pontos podem ser distribuídos como 2+1+1 ou 1+1+1+1.
 *
 * FEEDBACK DE ERRO
 *  - Primeira tentativa inválida: o registro aparece com efeito de digitação.
 *  - Segunda tentativa inválida consecutiva: os elementos da interface piscam
 *    em vermelho e a janela dá um pequeno salto. O fundo permanece escuro.
 */

// Eventos e classes gráficas básicas do AWT.
import java.awt.AWTEvent;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Toolkit;
import java.awt.font.GlyphVector;
import java.awt.event.AWTEventListener;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Componentes Swing usados para montar a janela e seus controles.
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JWindow;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.AbstractBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

/**
 * Classe principal. É responsável pelos dados da ficha, pela interface,
 * pela validação e pelas animações de feedback do terminal.
 */
public class App {

    // ------------------------------------------------------------------------
    // 1. DADOS FIXOS DA FICHA
    // ------------------------------------------------------------------------

    /** Nomes dos atributos básicos do personagem. */
    private static final String[] STATS = {
        "Força", "Resistência", "Inteligência", "Carisma", "Destreza", "Sorte"
    };

    /** Descrições dos atributos, na mesma ordem do vetor STATS. */
    private static final String[] STAT_DESCRIPTIONS = {
        "Ajuda com atributos físicos.",
        "Ajuda com energia e pontos de vida.",
        "Ajuda a mexer com mecanismos, ler livros e obter dicas de enigmas.",
        "Ajuda a negociar com pessoas.",
        "Ajuda com agilidade e manuseio de itens.",
        "Ajuda a encontrar utilitários."
    };

    /** Nomes das perícias complementares do personagem. */
    private static final String[] SKILLS = {
        "Atletismo", "Acrobacia", "Furtividade", "Religião", "Adestrar",
        "Intuição", "Medicina", "Percepção", "Atuação", "Persuasão",
        "Autocontrole", "Pontaria"
    };

    /** Bônus exato de energia da Força de Vontade do Sujeito de Teste. */
    private static final int TEST_SUBJECT_WILL_ENERGY_BONUS = 6;

    private static final ClassOption[] CLASSES = {
        new ClassOption("Sujeito de Teste", 0, 0, TEST_SUBJECT_WILL_ENERGY_BONUS,
                "Força de Vontade (+6 de energia máxima)\nCanivete (item)"),
        new ClassOption("Cientista", 0, 1, 0,
                "Entendimento de látex (+1 em Autocontrole)\nCartão de acesso nível 2 (item)"),
        new ClassOption("Guarda", 3, 0, 0,
                "Casca dura (+3 de HP)\nBastão de choque (item)"),
        new ClassOption("Engenheiro", 0, 0, 0,
                "Chave de fenda (item)\nMini robô (item)")
    };

    private static final String[] CHARACTERISTIC_CHOICES = {
        "Selecione uma característica",
        "Persistente",
        "Sono profundo",
        "Eficiente",
        "Gambiara"
    };

    private static final String[] TRAUMA_CHOICES = {
        "Selecione um trauma",
        "Coração mole",
        "Sono leve",
        "Fraqueza",
        "Condenado",
        "Atrasado"
    };

    private static final int RESISTANCE_INDEX = 1;
    private static final int DEXTERITY_INDEX = 4;
    private static final int SELF_CONTROL_SKILL_INDEX = 10;

    /** Descrições das perícias, na mesma ordem do vetor SKILLS. */
    private static final String[] SKILL_DESCRIPTIONS = {
        "Ajuda em atividades que envolvem físico, como levantar coisas pesadas.",
        "Ajuda a pular obstáculos ou esquivar de algumas coisas.",
        "Ajuda a não ser visto com facilidade.",
        "Ajuda a conversar com pessoas cegadas pela fé.",
        "Tenta ajudar a domesticar as criaturas.",
        "Ajuda a perceber perigos ou situações que podem dar errado.",
        "Ajuda a se curar ou curar os outros.",
        "Ajuda a ver melhor as coisas ou achar utilitários melhores.",
        "Ajuda a fingir ser algo ou atuar como outra pessoa.",
        "Ajuda a enganar pessoas ou fazer elas mudarem de opinião.",
        "Ajuda a resistir contra a infecção.",
        "Ajuda a atirar e acertar coisas."
    };

    /** Cor principal da interface: todos os textos usam o mesmo verde-claro. */
    private static final Color TERMINAL_GREEN = new Color(190, 255, 196);

    /** Fundo preto-esverdeado usado em todos os painéis do terminal. */
    private static final Color TERMINAL_BLACK = new Color(3, 8, 4);

    /** Cor de bordas secundárias, um verde mais discreto que o texto. */
    private static final Color DIM_GREEN = new Color(105, 155, 110);

    private static final Color[] PRIMARY_STATUS_COLORS = {
        new Color(0, 211, 128), new Color(255, 171, 0), Color.WHITE
    };

    /** Total de pontos disponíveis para os seis atributos. */
    private static final int TOTAL_STAT_POINTS = 16;

    /** Limite de pontos que cada atributo pode receber individualmente. */
    private static final int MAX_POINTS_PER_STAT = 5;

    /** Total de pontos disponíveis para as onze perícias. */
    private static final int TOTAL_SKILL_POINTS = 4;

    /** Limite individual de pontos distribuídos em uma perícia na criação. */
    static final int MAX_POINTS_PER_SKILL = 2;

    /** Opacidade da janela de descrição: 0.90 significa 10% de transparência. */
    private static final float TOOLTIP_WINDOW_OPACITY = 0.90f;

    // ------------------------------------------------------------------------
    // 2. ESTADO E REFERÊNCIAS DOS COMPONENTES
    // ------------------------------------------------------------------------

    /** Valores atualmente distribuídos entre os seis atributos. */
    private final int[] statValues = new int[STATS.length];

    /** Valores atualmente distribuídos entre as onze perícias. */
    private final int[] skillValues = new int[SKILLS.length];

    /** Rótulos numéricos dos atributos, atualizados quando o jogador usa +/- . */
    private final JLabel[] statValueLabels = new JLabel[STATS.length];

    /** Botões que adicionam pontos aos atributos. */
    private final JButton[] statIncreaseButtons = new JButton[STATS.length];

    /** Botões que removem pontos dos atributos. */
    private final JButton[] statDecreaseButtons = new JButton[STATS.length];

    /** Rótulos numéricos das perícias. */
    private final JLabel[] skillValueLabels = new JLabel[SKILLS.length];

    /** Botões que adicionam pontos às perícias. */
    private final JButton[] skillIncreaseButtons = new JButton[SKILLS.length];

    /** Botões que removem pontos das perícias. */
    private final JButton[] skillDecreaseButtons = new JButton[SKILLS.length];

    /** Contador de pontos de atributo disponíveis. */
    private final OutlinedLabel statPointsLabel =
            new OutlinedLabel("", SwingConstants.LEFT);

    /** Contador de pontos de perícia disponíveis. */
    private final OutlinedLabel skillPointsLabel =
            new OutlinedLabel("", SwingConstants.LEFT);

    /** Valores calculados dos status principais, atualizados com a distribuição. */
    private final JLabel[] primaryStatusValueLabels = new JLabel[3];

    /** Campo de texto usado para informar o nome do personagem. */
    private final JTextField nameField = new JTextField();

    /** Campo de texto usado para informar a idade do personagem. */
    private final JTextField ageField = new JTextField();

    /** Seletor da classe e painel com suas habilidades. */
    private final JComboBox<ClassOption> classSelector = new JComboBox<>(CLASSES);

    private final JTextArea classAbilitiesText = new JTextArea(2, 20);

    /** Seletores obrigatórios de característica e trauma, com uma segunda característica opcional. */
    private final JComboBox<String> firstCharacteristicSelector =
            new JComboBox<>(CHARACTERISTIC_CHOICES);
    private final JComboBox<String> secondCharacteristicSelector =
            new JComboBox<>(CHARACTERISTIC_CHOICES);
    private final JComboBox<String> traumaSelector = new JComboBox<>(TRAUMA_CHOICES);

    private final JTextArea[] choiceDescriptionLabels = new JTextArea[3];
    private JPanel secondCharacteristicRow;
    private boolean updatingChoiceOptions;
    private JComboBox<String> lastChangedCharacteristicSelector;

    /** Área reservada ao registro de validação, dentro do terminal de perícias. */
    private final JPanel detailsArea = new JPanel(null);

    /** Cartão interno que apresenta os problemas de validação. */
    private final DetailsCardPanel detailsCard =
            new DetailsCardPanel(new BorderLayout(0, 5));

    /** Texto do registro, revelado rapidamente caractere por caractere. */
    private final JTextArea detailsText = new JTextArea();

    /** Indica se o jogador já pressionou CONTINUE pelo menos uma vez. */
    private boolean validationRequested;

    /** Deslocamento vertical usado para animar a entrada e o pequeno pulo do registro. */
    private int detailsVerticalOffset;

    /** Timer responsável pela descida e pelo pulo do registro de validação. */
    private Timer detailsAnimationTimer;

    /** Timer que revela o conteúdo do registro em pequenos blocos de caracteres. */
    private Timer typewriterTimer;

    /** Texto completo que deve aparecer no registro de validação. */
    private String detailsMessage = "";

    /** Índice do próximo caractere a ser exibido no efeito de digitação. */
    private int typewriterIndex;

    /** Indica se a animação de digitação ainda está ativa. */
    private boolean typewriterActive;

    /** Conta tentativas inválidas consecutivas, reiniciadas quando tudo é corrigido. */
    private int invalidAttemptCount;

    /** Timer que controla o alerta vermelho e o pequeno salto da janela. */
    private Timer failureFeedbackTimer;

    /** Evita sobrepor dois efeitos de falha ao mesmo tempo. */
    private boolean failureFeedbackInProgress;

    /** Evita iniciar mais de uma animação de fechamento. */
    private boolean closing;

    /** Painel raiz, que desenha o fundo e aplica o flash apenas sobre a interface. */
    private TerminalBackgroundPanel terminalBackgroundPanel;

    /** Indica que o cartão ainda está descendo; o pulo aguarda o término. */
    private boolean detailsEntranceInProgress;

    /** Janela principal do aplicativo. */
    private JFrame frame;

    /** Impede que a ficha seja transferida mais de uma vez para a sessão. */
    private boolean rpgStarted;
    private int selectedSaveSlot = 1;

    /** Referência à tela de jogo para que outros sistemas possam atualizá-la. */
    private RpgScreen rpgScreen;

    /** Janela flutuante usada para mostrar as descrições ao passar o mouse. */
    private JWindow tipWindow;

    /** Rótulo que exibe o conteúdo do tooltip. */
    private JLabel tipLabel;

    /** Descrição atualmente mostrada; null indica que nenhuma está ativa. */
    private String currentTipText;

    /** Listener global do mouse, removido quando a aplicação é encerrada. */
    private AWTEventListener tooltipMouseListener;

    // ------------------------------------------------------------------------
    // 3. INICIALIZAÇÃO E MONTAGEM DA INTERFACE
    // ------------------------------------------------------------------------

    /** Ponto de entrada: cria a interface na thread gráfica do Swing. */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new App().showWindow());
    }

    /** Dados e bônus concedidos por uma classe. */
    private static class ClassOption {
        private final String name;
        private final int hpBonus;
        private final int selfControlBonus;
        private final int energyBonus;
        private final String abilities;

        ClassOption(String name, int hpBonus, int selfControlBonus,
                int energyBonus, String abilities) {
            this.name = name;
            this.hpBonus = hpBonus;
            this.selfControlBonus = selfControlBonus;
            this.energyBonus = energyBonus;
            this.abilities = abilities;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /** Mantém o bônus de Força de Vontade do Sujeito de Teste exatamente em +6. */
    static int getClassEnergyBonus(ClassOption selectedClass) {
        if (selectedClass == null) {
            return 0;
        }
        if ("Sujeito de Teste".equalsIgnoreCase(selectedClass.name)) {
            return TEST_SUBJECT_WILL_ENERGY_BONUS;
        }
        return Math.max(0, selectedClass.energyBonus);
    }

    /** Gera a descrição da classe a partir do mesmo valor usado no cálculo de energia. */
    private String getClassAbilitiesText(ClassOption selectedClass) {
        if (selectedClass == null) {
            return "";
        }
        if ("Sujeito de Teste".equalsIgnoreCase(selectedClass.name)) {
            return "Força de Vontade (+" + getClassEnergyBonus(selectedClass)
                    + " de energia máxima)\nCanivete (item)";
        }
        return selectedClass.abilities;
    }

    /** Calcula a energia-base oficial de uma ficha, inclusive ao migrar fichas antigas. */
    static int calculateBaseEnergyForClass(String className, int[] statValues) {
        int resistance = statValues != null && statValues.length > RESISTANCE_INDEX
                ? Math.max(0, statValues[RESISTANCE_INDEX]) : 0;
        int dexterity = statValues != null && statValues.length > DEXTERITY_INDEX
                ? Math.max(0, statValues[DEXTERITY_INDEX]) : 0;
        int classBonus = 0;
        if ("Sujeito de Teste".equalsIgnoreCase(className)) {
            classBonus = TEST_SUBJECT_WILL_ENERGY_BONUS;
        } else {
            for (ClassOption option : CLASSES) {
                if (option.name.equalsIgnoreCase(className)) {
                    classBonus = getClassEnergyBonus(option);
                    break;
                }
            }
        }
        return Math.max(1, 6 + resistance * 3 + dexterity + classBonus);
    }

    /** Corrige a energia e a descrição de fichas salvas com bônus antigos incorretos. */
    private RpgScreen.CharacterSheet normalizeLoadedCharacterSheet(
            RpgScreen.CharacterSheet saved) {
        if (saved == null) {
            return null;
        }
        ClassOption selectedClass = null;
        for (ClassOption option : CLASSES) {
            if (option.name.equalsIgnoreCase(saved.className)) {
                selectedClass = option;
                break;
            }
        }
        int expectedEnergy = calculateBaseEnergyForClass(saved.className, saved.statValues);
        String correctedAbilities = selectedClass == null
                ? saved.classAbilities : getClassAbilitiesText(selectedClass);
        if (expectedEnergy == saved.maxEnergy
                && correctedAbilities.equals(saved.classAbilities)) {
            return saved;
        }
        return new RpgScreen.CharacterSheet(
                saved.name, saved.age, saved.className, correctedAbilities,
                saved.statNames, saved.statValues, saved.skillNames, saved.skillValues,
                saved.firstCharacteristic, saved.firstCharacteristicDescription,
                saved.secondCharacteristic, saved.secondCharacteristicDescription,
                saved.trauma, saved.traumaDescription, saved.maxHp,
                expectedEnergy, saved.maxInfection);
    }

    /** Cartão colorido que apresenta um dos status principais. */
    private static class PrimaryStatusCard extends JPanel {
        private static final long serialVersionUID = 1L;
        private final JLabel valueLabel;
        private final Color cardColor;
        private static final int FIXED_WIDTH = 220;
        private int shadowOffset = 5;

        PrimaryStatusCard(Color cardColor, JLabel valueLabel) {
            super(new BorderLayout());
            this.cardColor = cardColor;
            this.valueLabel = valueLabel;
            setOpaque(false);
            add(valueLabel, BorderLayout.CENTER);
            setFixedSize();
        }

        /** Mantém a largura estável; valores máximos maiores não redimensionam o cartão. */
        private void setFixedSize() {
            shadowOffset = 5;
            valueLabel.setFont(new Font("SansSerif", Font.BOLD, 18));
            setBorder(BorderFactory.createEmptyBorder(
                    0, 0, shadowOffset, shadowOffset));
            setPreferredSize(new Dimension(FIXED_WIDTH, 44));
            setMinimumSize(new Dimension(FIXED_WIDTH, 44));
            setMaximumSize(new Dimension(FIXED_WIDTH, 44));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setColor(cardColor.darker());
            g2.fillRect(shadowOffset, shadowOffset,
                    getWidth() - shadowOffset, getHeight() - shadowOffset);
            g2.setColor(cardColor);
            g2.fillRect(0, 0, getWidth() - shadowOffset,
                    getHeight() - shadowOffset);
            g2.dispose();
            super.paintComponent(graphics);
        }
    }

    /** Inicializa a janela e mostra os três slots independentes de campanha. */
    private void showWindow() {
        frame = new JFrame("SYSTEM TERMINAL // CHARACTER SETUP");
        frame.setUndecorated(true);
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.setResizable(false);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                closeWindow();
            }
        });

        Rectangle screenBounds = frame.getGraphicsConfiguration().getBounds();
        frame.setBounds(screenBounds);
        showSaveSlotsMenu();
        frame.setVisible(true);
        requestWindowForeground();
    }

    /** Menu principal: um cartão por slot. Slots vazios mostram apenas CRIAR FICHA. */
    private void showSaveSlotsMenu() {
        TerminalBackgroundPanel root = new TerminalBackgroundPanel(new BorderLayout(0, 18));
        root.setBorder(BorderFactory.createEmptyBorder(30, 34, 26, 34));

        OutlinedLabel title = new OutlinedLabel("SYSTEM TERMINAL // ARQUIVOS DE PERSONAGEM",
                SwingConstants.CENTER);
        title.setFont(new Font("Monospaced", Font.BOLD, 28));
        title.setForeground(TERMINAL_GREEN);
        root.add(title, BorderLayout.NORTH);

        JPanel slots = new JPanel(new java.awt.GridLayout(1, CharacterSave.getSlotCount(), 18, 0));
        slots.setOpaque(false);
        for (int slot = 1; slot <= CharacterSave.getSlotCount(); slot++) {
            slots.add(createSaveSlotCard(slot));
        }
        root.add(slots, BorderLayout.CENTER);

        JButton exit = new RoundedButton("> FECHAR PROGRAMA");
        exit.setFont(new Font("Monospaced", Font.BOLD, 16));
        exit.setForeground(TERMINAL_GREEN);
        exit.setPreferredSize(new Dimension(250, 44));
        exit.addActionListener(event -> closeWindow());
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.CENTER));
        footer.setOpaque(false);
        footer.add(exit);
        root.add(footer, BorderLayout.SOUTH);

        frame.setTitle("SYSTEM TERMINAL // SLOTS DE SAVE");
        frame.setContentPane(root);
        frame.revalidate();
        frame.repaint();
    }

    private JPanel createSaveSlotCard(int slot) {
        CharacterSave.setActiveSlot(slot);
        boolean occupied = CharacterSave.hasSave();
        boolean hasSession = occupied && CharacterSave.hasSession();
        TerminalPanel card = new TerminalPanel("SLOT " + slot + (occupied ? " // FICHA ENCONTRADA" : " // VAZIO"));
        // Reserva espaço abaixo do cabeçalho desenhado em TerminalPanel (linha em y=45),
        // evitando que o primeiro texto do cartão se sobreponha ao título do slot.
        card.setBorder(BorderFactory.createEmptyBorder(60, 18, 22, 18));
        card.setLayout(new BorderLayout(0, 16));

        if (!occupied) {
            JTextArea empty = new JTextArea(
                    "NENHUMA FICHA REGISTRADA\n\n"
                    + "Este espaço está livre para uma nova campanha.");
            empty.setEditable(false);
            empty.setFocusable(false);
            empty.setOpaque(false);
            empty.setForeground(TERMINAL_GREEN);
            empty.setFont(new Font("Monospaced", Font.PLAIN, 17));
            empty.setLineWrap(true);
            empty.setWrapStyleWord(true);
            card.add(empty, BorderLayout.CENTER);

            JButton create = new RoundedButton("> CRIAR FICHA");
            create.setFont(new Font("Monospaced", Font.BOLD, 18));
            create.setForeground(TERMINAL_GREEN);
            create.setPreferredSize(new Dimension(250, 54));
            create.addActionListener(event -> {
                selectedSaveSlot = slot;
                CharacterSave.setActiveSlot(slot);
                showCharacterCreator();
            });
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER));
            actions.setOpaque(false);
            actions.add(create);
            card.add(actions, BorderLayout.SOUTH);
            return card;
        }

        RpgScreen.CharacterSheet saved = normalizeLoadedCharacterSheet(CharacterSave.load());
        if (saved == null) {
            JTextArea damaged = new JTextArea("A FICHA EXISTE, MAS NÃO PÔDE SER LIDA.\n"
                    + "O arquivo foi preservado para recuperação.");
            damaged.setEditable(false);
            damaged.setFocusable(false);
            damaged.setOpaque(false);
            damaged.setForeground(new Color(255, 175, 145));
            damaged.setFont(new Font("Monospaced", Font.PLAIN, 16));
            card.add(damaged, BorderLayout.CENTER);
            JButton delete = createDeleteSlotButton(slot);
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER));
            actions.setOpaque(false);
            actions.add(delete);
            card.add(actions, BorderLayout.SOUTH);
            return card;
        }

        Map<String, String> savedSessionSummary = hasSession
                ? CharacterSave.loadSession() : Map.of();
        int displayedMaxHp = calculateSavedMaxHp(saved, savedSessionSummary);
        int displayedMaxEnergy = calculateSavedMaxEnergy(saved, savedSessionSummary);
        int displayedCurrentHp = savedSessionSummary.isEmpty()
                ? displayedMaxHp : savedSessionInt(savedSessionSummary, "currentHp", displayedMaxHp);
        int displayedCurrentEnergy = savedSessionSummary.isEmpty()
                ? displayedMaxEnergy : savedSessionInt(savedSessionSummary, "currentEnergy", displayedMaxEnergy);
        String progressionSummary = "";
        if (!savedSessionSummary.isEmpty()) {
            boolean knightReward = savedSessionBoolean(savedSessionSummary, "knightVictoryBonusGranted");
            int gymEnergy = savedSessionInt(savedSessionSummary, "gymEnergyGainPoints", 0);
            int gymHp = Math.max(0, gymEnergy) / 3;
            if (knightReward) {
                progressionSummary += "\nRECOMPENSA DO KNIGHT (MÁX.): HP +1 | ENERGIA +2";
            }
            if (gymEnergy > 0) {
                progressionSummary += "\nTREINO (MÁX.): HP +" + gymHp + " | ENERGIA +" + gymEnergy;
            }
            int resistanceBonus = savedSessionStatBonus(savedSessionSummary, "Resistência");
            int dexterityBonus = savedSessionStatBonus(savedSessionSummary, "Destreza");
            int knightHp = knightReward ? 1 : 0;
            int knightEnergy = knightReward ? 2 : 0;
            int residualPermanentHp = Math.max(0,
                    savedSessionInt(savedSessionSummary, "permanentMaxHpBonus", 0) - knightHp);
            int residualPermanentEnergy = Math.max(0,
                    savedSessionInt(savedSessionSummary, "permanentMaxEnergyBonus", 0)
                            - knightEnergy - gymEnergy);
            int otherHp = Math.max(0, resistanceBonus) * 2 + residualPermanentHp
                    + (savedSessionBoolean(savedSessionSummary, "improvisedArmorActive") ? 2 : 0);
            int otherEnergy = Math.max(0, resistanceBonus) * 3 + Math.max(0, dexterityBonus)
                    + residualPermanentEnergy
                    + savedSessionInt(savedSessionSummary, "temporaryMaxEnergyBonus", 0);
            if (otherHp > 0 || otherEnergy > 0) {
                progressionSummary += "\nOUTROS BÔNUS: HP +" + otherHp
                        + " | ENERGIA +" + otherEnergy;
            }
        }
        String summary = "NOME: " + saved.name
                + "\nIDADE: " + saved.age
                + "\nCLASSE: " + saved.className
                + "\n\nHP: " + displayedCurrentHp + " / " + displayedMaxHp
                + "\nENERGIA: " + displayedCurrentEnergy + " / " + displayedMaxEnergy
                + "\nLIMITE DE INFECÇÃO: " + saved.maxInfection
                + progressionSummary
                + "\n\nCARACTERÍSTICA: " + saved.firstCharacteristic
                + (saved.secondCharacteristic.isBlank() ? "" : " / " + saved.secondCharacteristic)
                + "\nTRAUMA: " + saved.trauma
                + (hasSession ? "\n\nCAMPANHA SALVA ENCONTRADA." : "\n\nNENHUMA CAMPANHA INICIADA.");
        JTextArea text = new JTextArea(summary);
        text.setEditable(false);
        text.setFocusable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setOpaque(false);
        text.setForeground(TERMINAL_GREEN);
        text.setFont(new Font("Monospaced", Font.PLAIN, 16));
        text.setBorder(BorderFactory.createEmptyBorder(4, 2, 4, 2));
        card.add(text, BorderLayout.CENTER);

        JButton continueButton = new RoundedButton(hasSession
                ? "> RESTAURAR CAMPANHA" : "> COMEÇAR COM ESTA FICHA");
        continueButton.setFont(new Font("Monospaced", Font.BOLD, 16));
        continueButton.setForeground(TERMINAL_GREEN);
        continueButton.setPreferredSize(new Dimension(250, 48));
        continueButton.addActionListener(event -> {
            selectedSaveSlot = slot;
            CharacterSave.setActiveSlot(slot);
            java.util.Map<String, String> savedSession = null;
            if (CharacterSave.hasSession()) {
                savedSession = CharacterSave.loadSession();
                if (savedSession.isEmpty()) {
                    JOptionPane.showMessageDialog(frame,
                            "O arquivo da campanha existe, mas não pôde ser lido.\n"
                            + "Ele foi preservado em: " + CharacterSave.getSessionPath(),
                            "ERRO AO RESTAURAR CAMPANHA", JOptionPane.ERROR_MESSAGE);
                    return;
                }
            }
            launchRpgSession(saved, savedSession);
        });
        JButton delete = createDeleteSlotButton(slot);
        JPanel actions = new JPanel(new java.awt.GridLayout(2, 1, 0, 8));
        actions.setOpaque(false);
        actions.add(continueButton);
        actions.add(delete);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private static int savedSessionInt(Map<String, String> session, String key, int fallback) {
        if (session == null) return fallback;
        try {
            return Integer.parseInt(session.getOrDefault(key, Integer.toString(fallback)).trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private static boolean savedSessionBoolean(Map<String, String> session, String key) {
        return session != null && Boolean.parseBoolean(session.getOrDefault(key, "false"));
    }

    private static int savedSessionStatBonus(Map<String, String> session, String statName) {
        int count = Math.max(0, Math.min(100, savedSessionInt(session, "statBonus.count", 0)));
        int total = 0;
        for (int index = 0; index < count; index++) {
            String name = session.get("statBonus." + index + ".name");
            if (name != null && name.equalsIgnoreCase(statName)) {
                total += savedSessionInt(session, "statBonus." + index + ".value", 0);
            }
        }
        return total;
    }

    static int calculateSavedMaxHp(RpgScreen.CharacterSheet sheet, Map<String, String> session) {
        if (sheet == null) return 0;
        if (session == null || session.isEmpty()) return sheet.maxHp;
        int resistance = Math.max(0, savedSessionStatBonus(session, "Resistência"));
        int permanentHp = savedSessionInt(session, "permanentMaxHpBonus", 0);
        int gymHp = Math.max(0, savedSessionInt(session, "gymEnergyGainPoints", 0)) / 3;
        int armorHp = savedSessionBoolean(session, "improvisedArmorActive") ? 2 : 0;
        return sheet.maxHp + resistance * 2 + permanentHp + gymHp + armorHp;
    }

    static int calculateSavedMaxEnergy(RpgScreen.CharacterSheet sheet, Map<String, String> session) {
        if (sheet == null) return 0;
        if (session == null || session.isEmpty()) return sheet.maxEnergy;
        int resistance = Math.max(0, savedSessionStatBonus(session, "Resistência"));
        int dexterity = Math.max(0, savedSessionStatBonus(session, "Destreza"));
        return sheet.maxEnergy + resistance * 3 + dexterity
                + savedSessionInt(session, "permanentMaxEnergyBonus", 0)
                + savedSessionInt(session, "temporaryMaxEnergyBonus", 0);
    }

    private JButton createDeleteSlotButton(int slot) {
        JButton delete = new RoundedButton("> APAGAR FICHA");
        delete.setFont(new Font("Monospaced", Font.BOLD, 15));
        delete.setForeground(new Color(255, 175, 145));
        delete.setPreferredSize(new Dimension(250, 42));
        delete.addActionListener(event -> {
            CharacterSave.setActiveSlot(slot);
            int choice = JOptionPane.showConfirmDialog(frame,
                    "Apagar a ficha e a campanha do SLOT " + slot + "?\n"
                    + "Essa ação não pode ser desfeita.",
                    "CONFIRMAR EXCLUSÃO", JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (choice != JOptionPane.YES_OPTION) {
                return;
            }
            boolean deleted = CharacterSave.deleteSave();
            if (!deleted) {
                JOptionPane.showMessageDialog(frame,
                        "Não foi possível apagar o slot.\n" + CharacterSave.getLastSaveError(),
                        "ERRO AO APAGAR", JOptionPane.ERROR_MESSAGE);
                return;
            }
            showSaveSlotsMenu();
        });
        return delete;
    }

    /** Monta a tela original de criação sem misturar seus componentes com a tela do RPG. */
    private void showCharacterCreator() {
        terminalBackgroundPanel = new TerminalBackgroundPanel(new BorderLayout(0, 12));
        terminalBackgroundPanel.setBorder(BorderFactory.createEmptyBorder(10, 14, 14, 14));

        JPanel sections = new JPanel(new java.awt.GridLayout(1, 3, 14, 0));
        sections.setOpaque(false);
        sections.add(createCharacterApplication());
        sections.add(createAttributeApplication());
        sections.add(createSkillApplication());
        terminalBackgroundPanel.add(sections, BorderLayout.CENTER);

        JButton continueButton = new RoundedButton("> CONTINUAR");
        continueButton.setFont(new Font("Monospaced", Font.BOLD, 19));
        continueButton.setForeground(TERMINAL_GREEN);
        continueButton.setPreferredSize(new Dimension(340, 52));
        continueButton.addActionListener(event -> continueCreation());

        JButton exitButton = new RoundedButton("> FECHAR");
        exitButton.setFont(new Font("Monospaced", Font.BOLD, 17));
        exitButton.setForeground(TERMINAL_GREEN);
        exitButton.setPreferredSize(new Dimension(180, 52));
        exitButton.addActionListener(event -> closeWindow());

        JPanel buttonArea = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 0));
        buttonArea.setOpaque(false);
        buttonArea.add(continueButton);
        buttonArea.add(exitButton);
        terminalBackgroundPanel.add(buttonArea, BorderLayout.SOUTH);

        frame.setTitle("TERMINAL DO SISTEMA // CRIAÇÃO DE PERSONAGEM");
        frame.setContentPane(terminalBackgroundPanel);
        if (tooltipMouseListener == null) {
            setupTooltip();
        }
        ((AbstractDocument) ageField.getDocument()).setDocumentFilter(
                new DigitsOnlyDocumentFilter());
        addValidationListenerOnce(nameField);
        addValidationListenerOnce(ageField);
        updateStatControls();
        updateSkillControls();
        frame.revalidate();
        frame.repaint();
        SwingUtilities.invokeLater(() -> {
            if (nameField.isShowing() && nameField.isEnabled()) {
                nameField.requestFocusInWindow();
            }
        });
    }

    private final java.util.Set<JTextField> validationListenersInstalled =
            java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    private void addValidationListenerOnce(JTextField field) {
        if (validationListenersInstalled.add(field)) {
            addValidationListener(field);
        }
    }

    /** Tenta trazer a janela para frente sem roubar o foco do campo de texto. */
    private void requestWindowForeground() {
        frame.toFront();
        frame.requestFocus();
        frame.requestFocusInWindow();
    }

    /** Fecha a aplicação sem uma animação de tela inteira. */
    private void closeWindow() {
        if (closing) {
            return;
        }
        closing = true;
        hideTooltip();
        disposeWindow();
    }

    /** Libera as janelas do aplicativo após o fechamento. */
    private void disposeWindow() {
        if (detailsAnimationTimer != null) {
            detailsAnimationTimer.stop();
        }
        if (typewriterTimer != null) {
            typewriterTimer.stop();
        }
        if (failureFeedbackTimer != null) {
            failureFeedbackTimer.stop();
        }
        if (tooltipMouseListener != null) {
            Toolkit.getDefaultToolkit().removeAWTEventListener(tooltipMouseListener);
        }
        if (tipWindow != null) {
            tipWindow.dispose();
        }
        frame.dispose();
        System.exit(0);
    }

    /** Cria a aba de identidade, classe, características e trauma. */
    private JPanel createCharacterApplication() {
        TerminalPanel terminal = new TerminalPanel("TERMINAL DO SISTEMA // PERSONAGEM");
        terminal.setBorder(BorderFactory.createEmptyBorder(62, 32, 24, 32));
        terminal.setLayout(new BorderLayout(0, 18));

        JPanel identityPanel = new JPanel(new BorderLayout(0, 12));
        identityPanel.setOpaque(false);
        JPanel identityFields = new JPanel(new java.awt.GridLayout(3, 2, 10, 8));
        identityFields.setOpaque(false);
        identityFields.add(createSectionLabel("NOME:"));
        identityFields.add(styleTextField(nameField, 21));
        identityFields.add(createSectionLabel("IDADE:"));
        identityFields.add(styleTextField(ageField, 21));
        identityFields.add(createSectionLabel("CLASSE:"));
        classSelector.setFont(new Font("Monospaced", Font.BOLD, 17));
        classSelector.setForeground(TERMINAL_GREEN);
        classSelector.setBackground(TERMINAL_BLACK);
        classSelector.addActionListener(event -> updateSelectedClass());
        classSelector.setToolTipText(formatTooltip(getClassBonusDescription(
                (ClassOption) classSelector.getSelectedItem())));
        identityFields.add(classSelector);
        terminal.add(identityFields, BorderLayout.NORTH);

        JPanel abilitiesPanel = new JPanel(new BorderLayout(0, 2));
        abilitiesPanel.setOpaque(false);
        OutlinedLabel abilitiesTitle = new OutlinedLabel("> HABILIDADES",
                SwingConstants.LEFT);
        abilitiesTitle.setFont(new Font("Monospaced", Font.BOLD, 15));
        abilitiesTitle.setForeground(TERMINAL_GREEN);
        abilitiesPanel.add(abilitiesTitle, BorderLayout.NORTH);
        classAbilitiesText.setFont(new Font("Monospaced", Font.PLAIN, 14));
        classAbilitiesText.setForeground(TERMINAL_GREEN);
        classAbilitiesText.setOpaque(false);
        classAbilitiesText.setEditable(false);
        classAbilitiesText.setLineWrap(true);
        classAbilitiesText.setWrapStyleWord(true);
        classAbilitiesText.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 0));
        classAbilitiesText.setText(getClassAbilitiesText(CLASSES[0]));
        abilitiesPanel.add(classAbilitiesText, BorderLayout.CENTER);
        JPanel selectionPanel = createCharacteristicAndTraumaPanel();
        JPanel classInfoPanel = new JPanel(new BorderLayout(0, 20));
        classInfoPanel.setOpaque(false);
        classInfoPanel.add(abilitiesPanel, BorderLayout.NORTH);
        classInfoPanel.add(selectionPanel, BorderLayout.CENTER);
        terminal.add(classInfoPanel, BorderLayout.CENTER);
        return terminal;
    }

    /** Cria a aba de atributos e os status calculados. */
    private JPanel createAttributeApplication() {
        TerminalPanel terminal = new TerminalPanel("TERMINAL DO SISTEMA // ATRIBUTOS");
        terminal.setBorder(BorderFactory.createEmptyBorder(62, 32, 24, 32));
        terminal.setLayout(new BorderLayout(0, 12));

        JPanel statsArea = new JPanel(new BorderLayout(0, 8));
        statsArea.setOpaque(false);
        statPointsLabel.setFont(new Font("Monospaced", Font.BOLD, 18));
        statPointsLabel.setForeground(TERMINAL_GREEN);
        statsArea.add(statPointsLabel, BorderLayout.NORTH);

        // GridBagLayout mantém nome, valor e setas alinhados em colunas.
        JPanel statsRows = new JPanel(new java.awt.GridBagLayout());
        statsRows.setOpaque(false);
        for (int i = 0; i < STATS.length; i++) {
            addStatRow(statsRows, i);
        }
        statsArea.add(statsRows, BorderLayout.CENTER);
        statsArea.add(createPrimaryStatusPanel(), BorderLayout.SOUTH);
        terminal.add(statsArea, BorderLayout.CENTER);
        return terminal;
    }

    /** Monta características e trauma em cartões separados e fáceis de identificar. */
    private JPanel createCharacteristicAndTraumaPanel() {
        JPanel selections = new JPanel(new java.awt.GridLayout(1, 2, 12, 0));
        selections.setOpaque(false);

        styleChoiceSelector(firstCharacteristicSelector);
        styleChoiceSelector(secondCharacteristicSelector);
        styleChoiceSelector(traumaSelector);

        firstCharacteristicSelector.addActionListener(event -> {
            if (updatingChoiceOptions) {
                return;
            }
            lastChangedCharacteristicSelector = firstCharacteristicSelector;
            updateChoiceOptions(true);
            updateChoiceTooltips();
            refreshValidationDetails();
        });
        secondCharacteristicSelector.addActionListener(event -> {
            if (updatingChoiceOptions) {
                return;
            }
            lastChangedCharacteristicSelector = secondCharacteristicSelector;
            updateChoiceOptions(true);
            updateChoiceTooltips();
            refreshValidationDetails();
        });
        traumaSelector.addActionListener(event -> {
            if (updatingChoiceOptions) {
                return;
            }
            updateTraumaSelection();
            refreshValidationDetails();
        });

        JPanel characteristicCard = createChoiceCard("> CARACTERÍSTICAS");
        characteristicCard.add(createChoiceField(
                "1ª CARACTERÍSTICA", firstCharacteristicSelector));
        secondCharacteristicRow = createChoiceField(
                "2ª CARACTERÍSTICA", secondCharacteristicSelector);
        secondCharacteristicRow.setVisible(false);
        characteristicCard.add(secondCharacteristicRow);

        JPanel traumaCard = createChoiceCard("> TRAUMA");
        traumaCard.add(createChoiceField("TRAUMA SELECIONADO", traumaSelector));

        selections.add(characteristicCard);
        selections.add(traumaCard);

        updateChoiceOptions(false);
        updateChoiceTooltips();
        return selections;
    }

    /** Cartão visual compartilhado pelas escolhas de personalidade. */
    private JPanel createChoiceCard(String titleText) {
        JPanel card = new JPanel();
        card.setLayout(new javax.swing.BoxLayout(card, javax.swing.BoxLayout.Y_AXIS));
        card.setOpaque(true);
        card.setBackground(TERMINAL_BLACK);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DIM_GREEN, 1),
                BorderFactory.createEmptyBorder(9, 11, 9, 11)));

        OutlinedLabel title = new OutlinedLabel(titleText, SwingConstants.LEFT);
        title.setFont(new Font("Monospaced", Font.BOLD, 15));
        title.setForeground(TERMINAL_GREEN);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(title);
        card.add(javax.swing.Box.createVerticalStrut(6));
        return card;
    }

    private JPanel createChoiceField(String labelText, JComboBox<String> selector) {
        JPanel field = new JPanel();
        field.setLayout(new javax.swing.BoxLayout(field, javax.swing.BoxLayout.Y_AXIS));
        field.setOpaque(false);
        field.setBorder(BorderFactory.createEmptyBorder(3, 0, 5, 0));

        OutlinedLabel label = new OutlinedLabel(labelText + ":", SwingConstants.LEFT);
        label.setFont(new Font("Monospaced", Font.BOLD, 13));
        label.setForeground(TERMINAL_GREEN);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.add(label);

        selector.setPreferredSize(new Dimension(220, 34));
        selector.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        selector.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.add(selector);

        // JTextArea com quebra automática: JLabel/HTML podia calcular uma altura
        // menor do que o texto realmente precisava e deixar a descrição cortada
        // ou visualmente escondida atrás do próximo campo.
        JTextArea descriptionLabel = new JTextArea(5, 24);
        descriptionLabel.setFont(new Font("Monospaced", Font.PLAIN, 11));
        descriptionLabel.setForeground(DIM_GREEN);
        descriptionLabel.setBackground(TERMINAL_BLACK);
        descriptionLabel.setOpaque(false);
        descriptionLabel.setEditable(false);
        descriptionLabel.setFocusable(false);
        descriptionLabel.setLineWrap(true);
        descriptionLabel.setWrapStyleWord(true);
        descriptionLabel.setBorder(BorderFactory.createEmptyBorder(3, 2, 4, 2));
        descriptionLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        descriptionLabel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 82));
        field.add(descriptionLabel);

        if (selector == firstCharacteristicSelector) {
            choiceDescriptionLabels[0] = descriptionLabel;
        } else if (selector == secondCharacteristicSelector) {
            choiceDescriptionLabels[1] = descriptionLabel;
        } else if (selector == traumaSelector) {
            choiceDescriptionLabels[2] = descriptionLabel;
        }
        return field;
    }

    /** Aplica o estilo dos campos de seleção. */
    private void styleChoiceSelector(JComboBox<String> selector) {
        selector.setFont(new Font("Monospaced", Font.BOLD, 17));
        selector.setForeground(TERMINAL_GREEN);
        selector.setBackground(TERMINAL_BLACK);
    }

    /** Mostra a segunda característica apenas com Condenado. */
    private void updateTraumaSelection() {
        boolean condemned = "Condenado".equals(traumaSelector.getSelectedItem());
        secondCharacteristicRow.setVisible(condemned);
        updateChoiceOptions(false);
        updateChoiceTooltips();
        updatePrimaryStatuses();
        secondCharacteristicRow.getParent().revalidate();
        secondCharacteristicRow.getParent().repaint();
    }

    /** Remove do menu opções incompatíveis ou já escolhidas na outra característica. */
    private void updateChoiceOptions(boolean characteristicChanged) {
        if (updatingChoiceOptions) {
            return;
        }

        updatingChoiceOptions = true;
        try {
            String first = (String) firstCharacteristicSelector.getSelectedItem();
            String second = (String) secondCharacteristicSelector.getSelectedItem();
            String trauma = (String) traumaSelector.getSelectedItem();
            String placeholder = CHARACTERISTIC_CHOICES[0];

            if (characteristicChanged && "Sono leve".equals(trauma)
                    && (isSleepCharacteristic(first) || isSleepCharacteristic(second))) {
                trauma = TRAUMA_CHOICES[0];
            } else if (!characteristicChanged && "Sono leve".equals(trauma)) {
                if (isSleepCharacteristic(first)) {
                    first = placeholder;
                }
                if (isSleepCharacteristic(second)) {
                    second = placeholder;
                }
            }

            // Nunca permite manter a mesma característica nos dois seletores.
            // Preserva a escolha que o jogador acabou de fazer e limpa a outra.
            if (!placeholder.equals(first) && first.equals(second)) {
                if (lastChangedCharacteristicSelector == secondCharacteristicSelector) {
                    first = placeholder;
                } else {
                    second = placeholder;
                }
            }

            boolean condemned = "Condenado".equals(trauma);
            if (!condemned) {
                second = placeholder;
            }

            boolean lightSleepSelected = "Sono leve".equals(trauma);
            boolean sleepCharacteristicSelected =
                    isSleepCharacteristic(first) || isSleepCharacteristic(second);

            // A primeira lista exclui a segunda escolha, e vice-versa.
            replaceChoiceOptions(firstCharacteristicSelector, first,
                    lightSleepSelected, false, second);
            replaceChoiceOptions(secondCharacteristicSelector, second,
                    lightSleepSelected, false, first);
            replaceChoiceOptions(traumaSelector, trauma,
                    false, sleepCharacteristicSelected, null);

            secondCharacteristicRow.setVisible(condemned);
            secondCharacteristicRow.getParent().revalidate();
            secondCharacteristicRow.getParent().repaint();
        } finally {
            updatingChoiceOptions = false;
        }
    }

    private void replaceChoiceOptions(JComboBox<String> selector, String selected,
            boolean blockSleepCharacteristics, boolean blockLightSleep,
            String excludedChoice) {
        boolean traumaChoice = selector == traumaSelector;
        String[] choices = traumaChoice ? TRAUMA_CHOICES : CHARACTERISTIC_CHOICES;
        String placeholder = choices[0];
        DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
        List<String> availableChoices = new ArrayList<>();
        for (int i = 1; i < choices.length; i++) {
            if (blockLightSleep && "Sono leve".equals(choices[i])) {
                continue;
            }
            if (blockSleepCharacteristics && isSleepCharacteristic(choices[i])) {
                continue;
            }
            if (excludedChoice != null && excludedChoice.equals(choices[i])) {
                continue;
            }
            availableChoices.add(choices[i]);
        }

        boolean selectedOptionAvailable = selected != null
                && !placeholder.equals(selected) && availableChoices.contains(selected);
        if (!selectedOptionAvailable) {
            model.addElement(placeholder);
            selected = placeholder;
        }
        for (String choice : availableChoices) {
            model.addElement(choice);
        }

        selector.setModel(model);
        selector.setSelectedItem(selected);
    }

    private boolean isSleepCharacteristic(String choice) {
        return "Sono profundo".equals(choice);
    }

    /** Atualiza descrições contextuais mostradas ao passar o mouse nas opções. */
    private void updateChoiceTooltips() {
        firstCharacteristicSelector.setToolTipText(
                formatTooltip(getCharacteristicDescription(
                        (String) firstCharacteristicSelector.getSelectedItem())));
        secondCharacteristicSelector.setToolTipText(
                formatTooltip(getCharacteristicDescription(
                        (String) secondCharacteristicSelector.getSelectedItem())));
        traumaSelector.setToolTipText(
                formatTooltip(getTraumaDescription(
                        (String) traumaSelector.getSelectedItem())));
        choiceDescriptionLabels[0].setText(
                getCharacteristicDescription(
                        (String) firstCharacteristicSelector.getSelectedItem()));
        choiceDescriptionLabels[1].setText(
                getCharacteristicDescription(
                        (String) secondCharacteristicSelector.getSelectedItem()));
        choiceDescriptionLabels[2].setText(
                getTraumaDescription((String) traumaSelector.getSelectedItem()));

        // Recalcula as alturas depois de mudar o conteúdo para impedir que uma
        // descrição longa ocupe a área visual do seletor ou do cartão seguinte.
        for (JTextArea description : choiceDescriptionLabels) {
            if (description != null) {
                String visibleText = description.getText();
                int estimatedRows = Math.max(3, Math.min(10, (visibleText.length() + 39) / 40));
                description.setRows(estimatedRows);
                description.setMaximumSize(new Dimension(Integer.MAX_VALUE, Math.max(82, estimatedRows * 17 + 10)));
                description.setCaretPosition(0);
                description.revalidate();
                description.repaint();
            }
        }
    }

    private String formatTooltip(String description) {
        return "<html><div style='width:280px'>"
                + escapeHtml(description).replace("\n", "<br>")
                + "</div></html>";
    }

    private String getCharacteristicDescription(String choice) {
        if ("Persistente".equals(choice)) {
            return "Permite rolar o dado novamente após dormir.";
        }
        if ("Sono profundo".equals(choice)) {
            return "Ao dormir, regenera o dobro de energia e 50% a mais de HP.";
        }
        if ("Eficiente".equals(choice)) {
            return "Em luta, a cada 2 golpes o próximo não gasta energia.";
        }
        if ("Gambiara".equals(choice)) {
            return "Ao fazer crafts ou aprimorar o mini robô, role 1d20 + Destreza: a cada 4 pontos, economiza 1 material comum; a cada 15, 1 material raro.";
        }
        return "Selecione uma característica.";
    }

    private String getTraumaDescription(String choice) {
        if ("Coração mole".equals(choice)) {
            return "Não consegue finalizar a vida de alguém humano.";
        }
        if ("Sono leve".equals(choice)) {
            return "Ao dormir, a recuperação é reduzida em 3 de energia e 2 HP.";
        }
        if ("Fraqueza".equals(choice)) {
            return "Todos os ataques causam dano reduzido em 1/3.";
        }
        if ("Condenado".equals(choice)) {
            return "Ações com d20 ou dados maiores recebem -2; dados menores que d20 "
                    + "recebem -1. Permite escolher uma segunda característica.";
        }
        if ("Atrasado".equals(choice)) {
            return "Começa a adiantar a progressão a partir do dia 14, fazendo os eventos avançarem como se 2 semanas extras tivessem se passado.";
        }
        return "Selecione um trauma.";
    }

    /** Atualiza as habilidades selecionáveis da classe e seus bônus de status. */
    private void updateSelectedClass() {
        ClassOption selectedClass = (ClassOption) classSelector.getSelectedItem();
        if (selectedClass == null) {
            return;
        }
        classAbilitiesText.setText(getClassAbilitiesText(selectedClass));
        classAbilitiesText.setCaretPosition(0);
        classSelector.setToolTipText(
                formatTooltip(getClassBonusDescription(selectedClass)));
        if (skillValueLabels[0] != null) {
            updateSkillControls();
        }
        if (primaryStatusValueLabels[0] != null) {
            updatePrimaryStatuses();
        }
        refreshValidationDetails();
    }

    /** Monta o texto de bônus exibido ao passar o mouse sobre o seletor de classe. */
    private String getClassBonusDescription(ClassOption selectedClass) {
        List<String> bonuses = new ArrayList<>();
        if (selectedClass.hpBonus > 0) {
            bonuses.add("+" + selectedClass.hpBonus + " de HP máximo");
        }
        int classEnergyBonus = getClassEnergyBonus(selectedClass);
        if (classEnergyBonus > 0) {
            bonuses.add("+" + classEnergyBonus + " de energia máxima");
        }
        if (selectedClass.selfControlBonus > 0) {
            bonuses.add("+" + selectedClass.selfControlBonus + " em Autocontrole");
        }
        if (bonuses.isEmpty()) {
            bonuses.add("Sem bônus passivo de status; possui habilidades exclusivas.");
        }
        return "Bônus de " + selectedClass.name + ":\n" + String.join("\n", bonuses);
    }

    /** Cria o painel dos status derivados dos atributos e perícias distribuídos. */
    private JPanel createPrimaryStatusPanel() {
        JPanel statusPanel = new JPanel(new java.awt.GridBagLayout());
        statusPanel.setOpaque(false);
        statusPanel.setBorder(BorderFactory.createEmptyBorder(8, 0, 4, 0));

        addPrimaryStatusCard(statusPanel, 0, 0,
                "Se chegar a 0, você morre. Abaixo de 30%, perde 2 de inteligência, "
                + "1 de destreza e 40% da energia máxima.");
        addPrimaryStatusCard(statusPanel, 1, 1,
                "Se chegar a 0, você desmaia. Abaixo de 30%, perde 2 de força, "
                + "1 de destreza e 1 de resistência.");
        addPrimaryStatusCard(statusPanel, 2, 2,
                "Ao chegar à infecção máxima, você é infectado.");
        return statusPanel;
    }

    /** Adiciona um cartão colorido para um status e associa sua descrição ao tooltip. */
    private void addPrimaryStatusCard(JPanel panel, int index, int row,
            String description) {
        JLabel valueLabel = new JLabel("", SwingConstants.CENTER);
        valueLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        valueLabel.setForeground(Color.BLACK);
        primaryStatusValueLabels[index] = valueLabel;

        PrimaryStatusCard card = new PrimaryStatusCard(
                PRIMARY_STATUS_COLORS[index], valueLabel);
        attachTooltip(card, description);
        attachTooltip(valueLabel, description);

        java.awt.GridBagConstraints constraints = new java.awt.GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = row;
        constraints.weightx = 1;
        constraints.insets = new Insets(row == 0 ? 0 : 6, 0, 0, 0);
        constraints.anchor = java.awt.GridBagConstraints.WEST;
        panel.add(card, constraints);
    }

    /** Cria a seção de perícias e o registro de validação. */
    private JPanel createSkillApplication() {
        TerminalPanel terminal = new TerminalPanel("TERMINAL DO SISTEMA // PERÍCIAS");
        terminal.setBorder(BorderFactory.createEmptyBorder(60, 22, 12, 22));
        terminal.setLayout(new BorderLayout(0, 8));

        // Cabeçalho da matriz de perícias e contador dos quatro pontos disponíveis.
        JPanel skillHeader = new JPanel(new BorderLayout(0, 5));
        skillHeader.setOpaque(false);
        OutlinedLabel heading = new OutlinedLabel("> DISTRIBUIÇÃO DE PERÍCIAS",
                SwingConstants.LEFT);
        heading.setFont(new Font("Monospaced", Font.BOLD, 18));
        heading.setForeground(TERMINAL_GREEN);
        skillHeader.add(heading, BorderLayout.NORTH);

        skillPointsLabel.setFont(new Font("Monospaced", Font.BOLD, 16));
        skillPointsLabel.setForeground(TERMINAL_GREEN);
        skillHeader.add(skillPointsLabel, BorderLayout.SOUTH);
        terminal.add(skillHeader, BorderLayout.NORTH);

        // Uma linha de seleção é criada para cada perícia.
        JPanel skillRows = new JPanel(new java.awt.GridBagLayout());
        skillRows.setOpaque(false);
        for (int i = 0; i < SKILLS.length; i++) {
            addSkillRow(skillRows, i);
        }

        // A rolagem vertical permite usar a matriz mesmo em janelas mais baixas.
        JScrollPane skillScroll = new JScrollPane(skillRows,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        skillScroll.setOpaque(false);
        skillScroll.getViewport().setOpaque(false);
        skillScroll.setBorder(BorderFactory.createEmptyBorder());
        skillScroll.getVerticalScrollBar().setUnitIncrement(18);
        skillScroll.getVerticalScrollBar().setUI(new TerminalScrollBarUI());
        skillScroll.getVerticalScrollBar().setPreferredSize(new Dimension(12, 60));
        terminal.add(skillScroll, BorderLayout.CENTER);

        // O registro de validação está embutido no rodapé do terminal de perícias.
        // Ele não ocupa mais uma terceira coluna nem uma janela independente.
        detailsArea.setOpaque(false);
        detailsArea.setPreferredSize(new Dimension(400, 166));
        detailsArea.add(detailsCard);

        detailsCard.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        OutlinedLabel detailsTitle = new OutlinedLabel("> REGISTRO DE VALIDAÇÃO",
                SwingConstants.LEFT);
        detailsTitle.setFont(new Font("Monospaced", Font.BOLD, 16));
        detailsTitle.setForeground(TERMINAL_GREEN);
        detailsCard.add(detailsTitle, BorderLayout.NORTH);

        detailsText.setFont(new Font("Monospaced", Font.BOLD, 12));
        detailsText.setForeground(TERMINAL_GREEN);
        detailsText.setCaretColor(TERMINAL_GREEN);
        detailsText.setEditable(false);
        detailsText.setLineWrap(true);
        detailsText.setWrapStyleWord(true);
        detailsText.setOpaque(false);
        detailsText.setBorder(BorderFactory.createEmptyBorder(3, 0, 0, 0));
        detailsCard.add(detailsText, BorderLayout.CENTER);
        detailsCard.setVisible(false);

        // Atualiza o tamanho e a posição do registro quando a janela muda de tamanho.
        detailsArea.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                positionDetailsCard();
            }
        });

        terminal.add(detailsArea, BorderLayout.SOUTH);
        return terminal;
    }

    // ------------------------------------------------------------------------
    // 4. CONSTRUÇÃO DAS LINHAS DE ATRIBUTOS E PERÍCIAS
    // ------------------------------------------------------------------------

    /** Cria rótulos de seção com o mesmo contorno preto dos demais textos. */
    private JLabel createSectionLabel(String text) {
        OutlinedLabel label = new OutlinedLabel(text, SwingConstants.LEFT);
        label.setFont(new Font("Monospaced", Font.BOLD, 20));
        label.setForeground(TERMINAL_GREEN);
        return label;
    }

    /** Aplica fonte monoespaçada, fundo escuro e contorno simples ao campo recebido. */
    private JTextField styleTextField(JTextField field, int fontSize) {
        field.setFont(new Font("Monospaced", Font.BOLD, fontSize));
        field.setForeground(TERMINAL_GREEN);
        field.setCaretColor(TERMINAL_GREEN);
        field.setSelectionColor(new Color(35, 70, 42));
        field.setSelectedTextColor(new Color(225, 255, 228));
        field.setPreferredSize(new Dimension(210, 42));
        // O campo precisa pintar seu próprio fundo antes do texto e do cursor.
        // A borda personalizada desenha somente o contorno; não cobre o conteúdo.
        field.setOpaque(true);
        field.setBackground(TERMINAL_BLACK);
        field.setBorder(new TerminalFieldBorder(field));
        return field;
    }

    /**
     * Monta uma linha de atributo: nome, valor, botão de adicionar e botão de remover.
     * Todos os componentes recebem a mesma descrição para que o tooltip apareça
     * independentemente de onde o mouse esteja dentro da linha.
     */
    private void addStatRow(JPanel panel, int index) {
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.gridy = index;
        c.weighty = 1;
        c.insets = new Insets(2, 0, 2, 0);
        c.fill = java.awt.GridBagConstraints.HORIZONTAL;

        OutlinedLabel nameLabel = new OutlinedLabel(STATS[index] + ":",
                SwingConstants.LEFT);
        nameLabel.setFont(new Font("Monospaced", Font.BOLD, 21));
        nameLabel.setForeground(TERMINAL_GREEN);
        nameLabel.setPreferredSize(new Dimension(190, 36));
        c.gridx = 0;
        c.weightx = 1;
        panel.add(nameLabel, c);

        statValueLabels[index] = new OutlinedLabel("0", SwingConstants.CENTER);
        statValueLabels[index].setFont(new Font("Monospaced", Font.BOLD, 21));
        statValueLabels[index].setForeground(TERMINAL_GREEN);
        statValueLabels[index].setPreferredSize(new Dimension(38, 36));
        c.gridx = 1;
        c.weightx = 0;
        panel.add(statValueLabels[index], c);

        statIncreaseButtons[index] = createSmallButton("+");
        statIncreaseButtons[index].addActionListener(event -> changeStat(index, 1));
        c.gridx = 2;
        c.insets = new Insets(2, 6, 2, 3);
        panel.add(statIncreaseButtons[index], c);

        statDecreaseButtons[index] = createSmallButton("-");
        statDecreaseButtons[index].addActionListener(event -> changeStat(index, -1));
        c.gridx = 3;
        c.insets = new Insets(2, 3, 2, 0);
        panel.add(statDecreaseButtons[index], c);

        // Registra a descrição da linha para o sistema global de tooltip.
        attachTooltip(nameLabel, STAT_DESCRIPTIONS[index]);
        attachTooltip(statValueLabels[index], STAT_DESCRIPTIONS[index]);
        attachTooltip(statIncreaseButtons[index], STAT_DESCRIPTIONS[index]);
        attachTooltip(statDecreaseButtons[index], STAT_DESCRIPTIONS[index]);
    }

    /** Monta uma linha de perícia com nome, valor e controles de distribuição. */
    private void addSkillRow(JPanel panel, int index) {
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.gridy = index;
        c.weighty = 1;
        c.insets = new Insets(1, 0, 1, 0);
        c.fill = java.awt.GridBagConstraints.HORIZONTAL;

        OutlinedLabel nameLabel = new OutlinedLabel(SKILLS[index] + ":",
                SwingConstants.LEFT);
        nameLabel.setFont(new Font("Monospaced", Font.BOLD, 15));
        nameLabel.setForeground(TERMINAL_GREEN);
        nameLabel.setPreferredSize(new Dimension(168, 29));
        c.gridx = 0;
        c.weightx = 1;
        panel.add(nameLabel, c);

        skillValueLabels[index] = new OutlinedLabel("0", SwingConstants.CENTER);
        skillValueLabels[index].setFont(new Font("Monospaced", Font.BOLD, 16));
        skillValueLabels[index].setForeground(TERMINAL_GREEN);
        skillValueLabels[index].setPreferredSize(new Dimension(32, 29));
        c.gridx = 1;
        c.weightx = 0;
        panel.add(skillValueLabels[index], c);

        skillIncreaseButtons[index] = createSmallButton("+");
        skillIncreaseButtons[index].setPreferredSize(new Dimension(31, 27));
        skillIncreaseButtons[index].setFont(new Font("Monospaced", Font.BOLD, 15));
        skillIncreaseButtons[index].addActionListener(event -> changeSkill(index, 1));
        c.gridx = 2;
        c.insets = new Insets(1, 5, 1, 3);
        panel.add(skillIncreaseButtons[index], c);

        skillDecreaseButtons[index] = createSmallButton("-");
        skillDecreaseButtons[index].setPreferredSize(new Dimension(31, 27));
        skillDecreaseButtons[index].setFont(new Font("Monospaced", Font.BOLD, 15));
        skillDecreaseButtons[index].addActionListener(event -> changeSkill(index, -1));
        c.gridx = 3;
        c.insets = new Insets(1, 3, 1, 0);
        panel.add(skillDecreaseButtons[index], c);

        // A descrição também aparece ao passar o mouse sobre o valor ou as setas.
        attachTooltip(nameLabel, SKILL_DESCRIPTIONS[index]);
        attachTooltip(skillValueLabels[index], SKILL_DESCRIPTIONS[index]);
        attachTooltip(skillIncreaseButtons[index], SKILL_DESCRIPTIONS[index]);
        attachTooltip(skillDecreaseButtons[index], SKILL_DESCRIPTIONS[index]);
    }

    /** Armazena a descrição como propriedade Swing para o observador global do mouse. */
    private void attachTooltip(Component component, String description) {
        if (component instanceof javax.swing.JComponent) {
            ((javax.swing.JComponent) component).putClientProperty(
                    "hoverDescription", description);
        }
    }

    /** Cria um botão retangular pequeno, compartilhado por atributos e perícias. */
    private JButton createSmallButton(String symbol) {
        JButton button = new RoundedButton(symbol);
        button.setFont(new Font("Monospaced", Font.BOLD, 17));
        button.setForeground(TERMINAL_GREEN);
        button.setPreferredSize(new Dimension(34, 30));
        return button;
    }

    // ------------------------------------------------------------------------
    // 5. TOOLTIP DAS DESCRIÇÕES
    // ------------------------------------------------------------------------

    /** Configura a janela translúcida que acompanha o cursor. */
    private void setupTooltip() {
        tipWindow = new JWindow(frame);
        tipWindow.setFocusableWindowState(false);
        tipWindow.setBackground(new Color(0, 0, 0, 0));

        // Usa transparência de janela quando o sistema operacional oferecer suporte.
        try {
            tipWindow.setOpacity(TOOLTIP_WINDOW_OPACITY);
        } catch (UnsupportedOperationException exception) {
            // Sem suporte a opacidade, o tooltip continua funcionando normalmente.
        }

        // O fundo é quase preto e o texto permanece verde-claro.
        tipLabel = new JLabel();
        tipLabel.setOpaque(true);
        tipLabel.setBackground(new Color(5, 12, 6, 238));
        tipLabel.setForeground(new Color(190, 255, 196, 238));
        tipLabel.setFont(new Font("Monospaced", Font.PLAIN, 13));
        tipLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DIM_GREEN, 1),
                BorderFactory.createEmptyBorder(7, 10, 7, 10)));
        tipWindow.setContentPane(tipLabel);

        // Ouvinte global: identifica quando o cursor entra, sai ou se move sobre a interface.
        tooltipMouseListener = new AWTEventListener() {
            @Override
            public void eventDispatched(AWTEvent event) {
                if (!(event instanceof MouseEvent)) {
                    return;
                }
                MouseEvent mouseEvent = (MouseEvent) event;
                int id = mouseEvent.getID();
                if (id == MouseEvent.MOUSE_MOVED || id == MouseEvent.MOUSE_ENTERED
                        || id == MouseEvent.MOUSE_DRAGGED || id == MouseEvent.MOUSE_EXITED
                        || id == MouseEvent.MOUSE_PRESSED) {
                    updateTooltip();
                }
            }
        };
        Toolkit.getDefaultToolkit().addAWTEventListener(tooltipMouseListener,
                AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
    }

    /** Descobre a descrição associada ao componente que está sob o cursor. */
    private void updateTooltip() {
        if (closing || frame == null || !frame.isShowing()
                || MouseInfo.getPointerInfo() == null) {
            hideTooltip();
            return;
        }

        // Converte a posição do mouse da tela para as coordenadas do conteúdo da janela.
        Point screenPoint = MouseInfo.getPointerInfo().getLocation();
        Point localPoint = new Point(screenPoint);
        SwingUtilities.convertPointFromScreen(localPoint, frame.getContentPane());

        Component target = SwingUtilities.getDeepestComponentAt(
                frame.getContentPane(), localPoint.x, localPoint.y);
        String description = findTooltipDescription(target);

        // Esconde a janela flutuante caso o cursor não esteja sobre um atributo ou perícia.
        if (description == null) {
            hideTooltip();
            return;
        }

        // Só recria o conteúdo se o cursor tiver mudado para outra linha.
        if (!description.equals(currentTipText)) {
            currentTipText = description;
            tipLabel.setText("<html><div style='width:270px'>"
                    + escapeHtml(description) + "</div></html>");
            tipWindow.pack();
        }

        Rectangle usableBounds = getUsableScreenBounds(screenPoint);
        int x = screenPoint.x + 16;
        if (x + tipWindow.getWidth() > usableBounds.x + usableBounds.width) {
            x = screenPoint.x - tipWindow.getWidth() - 16;
        }
        x = Math.max(usableBounds.x,
                Math.min(x, usableBounds.x + usableBounds.width - tipWindow.getWidth()));

        int y = screenPoint.y + 20;
        if (y + tipWindow.getHeight() > usableBounds.y + usableBounds.height) {
            y = screenPoint.y - tipWindow.getHeight() - 12;
        }
        y = Math.max(usableBounds.y,
                Math.min(y, usableBounds.y + usableBounds.height - tipWindow.getHeight()));

        tipWindow.setLocation(x, y);
        if (!tipWindow.isVisible()) {
            tipWindow.setVisible(true);
        }
    }

    /** Retorna a área utilizável do monitor que contém o cursor. */
    private Rectangle getUsableScreenBounds(Point screenPoint) {
        GraphicsConfiguration configuration = frame.getGraphicsConfiguration();
        for (GraphicsDevice device : GraphicsEnvironment
                .getLocalGraphicsEnvironment().getScreenDevices()) {
            for (GraphicsConfiguration candidate : device.getConfigurations()) {
                if (candidate.getBounds().contains(screenPoint)) {
                    configuration = candidate;
                    break;
                }
            }
            if (configuration.getBounds().contains(screenPoint)) {
                break;
            }
        }

        Rectangle bounds = configuration.getBounds();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);
        return new Rectangle(bounds.x + insets.left, bounds.y + insets.top,
                bounds.width - insets.left - insets.right,
                bounds.height - insets.top - insets.bottom);
    }

    /** Escapa caracteres especiais antes de inserir o texto do usuário no HTML do JLabel. */
    private String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Sobe na hierarquia de componentes até encontrar a descrição de hover. */
    private String findTooltipDescription(Component component) {
        Component current = component;
        while (current != null) {
            if (current instanceof javax.swing.JComponent) {
                Object value = ((javax.swing.JComponent) current)
                        .getClientProperty("hoverDescription");
                if (value instanceof String) {
                    return (String) value;
                }
            }
            current = current.getParent();
        }
        return null;
    }

    /** Esconde o tooltip e libera o texto atualmente selecionado. */
    private void hideTooltip() {
        currentTipText = null;
        if (tipWindow != null && tipWindow.isVisible()) {
            tipWindow.setVisible(false);
        }
    }

    // ------------------------------------------------------------------------
    // 6. DISTRIBUIÇÃO DE PONTOS
    // ------------------------------------------------------------------------

    /** Adiciona ou remove um ponto de atributo, respeitando os limites da ficha. */
    private void changeStat(int index, int amount) {
        if (index < 0 || index >= statValues.length) {
            return;
        }
        if (amount > 0 && (statValues[index] >= MAX_POINTS_PER_STAT
                || getStatPointsSpent() >= TOTAL_STAT_POINTS)) {
            return;
        }
        if (amount < 0 && statValues[index] <= 0) {
            return;
        }

        statValues[index] += amount;
        statValueLabels[index].setText(Integer.toString(statValues[index]));
        updateStatControls();
        refreshValidationDetails();
    }

    /** Adiciona ou remove um ponto respeitando a distribuição 2+1+1 ou 1+1+1+1. */
    private void changeSkill(int index, int amount) {
        if (index < 0 || index >= skillValues.length) {
            return;
        }
        if (amount > 0) {
            boolean anotherSkillHasTwo = hasOtherSkillWithTwoPoints(index);
            if (getSkillPointsSpent() >= TOTAL_SKILL_POINTS
                    || !canIncreaseSkillValue(skillValues[index], anotherSkillHasTwo)) {
                return;
            }
        }
        if (amount < 0 && skillValues[index] <= 0) {
            return;
        }

        skillValues[index] += amount;
        skillValueLabels[index].setText(Integer.toString(skillValues[index]));
        updateSkillControls();
        refreshValidationDetails();
    }

    private boolean hasOtherSkillWithTwoPoints(int ignoredIndex) {
        for (int i = 0; i < skillValues.length; i++) {
            if (i != ignoredIndex && skillValues[i] >= 2) return true;
        }
        return false;
    }

    static boolean canIncreaseSkillValue(int currentValue, boolean anotherSkillHasTwoPoints) {
        return currentValue >= 0 && currentValue < MAX_POINTS_PER_SKILL
                && (currentValue == 0 || !anotherSkillHasTwoPoints);
    }

    static boolean isValidSkillDistribution(int[] values) {
        if (values == null || values.length != SKILLS.length) return false;
        int total = 0;
        int skillsAtTwo = 0;
        for (int value : values) {
            if (value < 0 || value > MAX_POINTS_PER_SKILL) return false;
            total += value;
            if (value == 2) skillsAtTwo++;
        }
        return total == TOTAL_SKILL_POINTS && skillsAtTwo <= 1;
    }

    /** Atualiza contador e habilitação das setas dos atributos. */
    private void updateStatControls() {
        int spent = getStatPointsSpent();
        statPointsLabel.setText("> PONTOS DE ATRIBUTO DISPONÍVEIS: "
                + (TOTAL_STAT_POINTS - spent));

        for (int i = 0; i < STATS.length; i++) {
            statDecreaseButtons[i].setEnabled(statValues[i] > 0);
            statIncreaseButtons[i].setEnabled(spent < TOTAL_STAT_POINTS
                    && statValues[i] < MAX_POINTS_PER_STAT);
        }
        updatePrimaryStatuses();
    }

    /** Atualiza contador e habilitação das setas das perícias. */
    private void updateSkillControls() {
        int spent = getSkillPointsSpent();
        skillPointsLabel.setText("> PONTOS DE PERÍCIA DISPONÍVEIS: "
                + (TOTAL_SKILL_POINTS - spent));
        ClassOption selectedClass = (ClassOption) classSelector.getSelectedItem();
        int selfControlBonus = selectedClass == null
                ? 0 : selectedClass.selfControlBonus;

        for (int i = 0; i < SKILLS.length; i++) {
            int classBonus = i == SELF_CONTROL_SKILL_INDEX ? selfControlBonus : 0;
            skillValueLabels[i].setText(
                    Integer.toString(skillValues[i] + classBonus));
            skillDecreaseButtons[i].setEnabled(skillValues[i] > 0);
            skillIncreaseButtons[i].setEnabled(spent < TOTAL_SKILL_POINTS
                    && canIncreaseSkillValue(skillValues[i], hasOtherSkillWithTwoPoints(i)));
        }
        updatePrimaryStatuses();
    }

    /** Recalcula HP, energia e limite de infecção a partir dos valores atuais. */
    private void updatePrimaryStatuses() {
        int resistance = statValues[RESISTANCE_INDEX];
        int dexterity = statValues[DEXTERITY_INDEX];
        ClassOption selectedClass = (ClassOption) classSelector.getSelectedItem();
        int hpBonus = selectedClass == null ? 0 : selectedClass.hpBonus;
        int energyBonus = getClassEnergyBonus(selectedClass);
        int selfControlBonus = selectedClass == null
                ? 0 : selectedClass.selfControlBonus;
        int selfControl = skillValues[SELF_CONTROL_SKILL_INDEX] + selfControlBonus;

        int hp = 4 + resistance * 2 + hpBonus;
        int energy = calculateBaseEnergyForClass(
                selectedClass == null ? "" : selectedClass.name, statValues);
        int maxInfection = 100 + selfControl * 5 + resistance * 2;
        // Os cartões têm dimensões fixas. Aumentar HP, energia ou infecção
        // altera apenas os números exibidos, nunca reduz ou expande a interface.
        primaryStatusValueLabels[0].setText("HP: " + hp + "/" + hp);
        primaryStatusValueLabels[1].setText("Energia: " + energy + "/" + energy);
        primaryStatusValueLabels[2].setText("Infecção: 0/" + maxInfection + "%");
    }

    /** Soma os valores dos seis atributos. */
    private int getStatPointsSpent() {
        int total = 0;
        for (int value : statValues) {
            total += value;
        }
        return total;
    }

    /** Soma os valores das onze perícias. */
    private int getSkillPointsSpent() {
        int total = 0;
        for (int value : skillValues) {
            total += value;
        }
        return total;
    }

    // ------------------------------------------------------------------------
    // 7. VALIDAÇÃO DOS CAMPOS E DAS DISTRIBUIÇÕES
    // ------------------------------------------------------------------------

    /** Registra mudanças nos campos de nome e idade para atualizar o registro de erros. */
    private void addValidationListener(JTextField field) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                refreshValidationDetails();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                refreshValidationDetails();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                refreshValidationDetails();
            }
        });
    }

    /**
     * Chamado pelo botão CONTINUE. Se houver erros, mantém a tela aberta e
     * mostra o registro; se todos os requisitos forem cumpridos, cria a ficha.
     */
    private void continueCreation() {
        validationRequested = true;
        List<String> errors = collectValidationErrors();

        if (!errors.isEmpty()) {
            boolean repeatedInvalidAttempt = invalidAttemptCount > 0;
            invalidAttemptCount++;
            updateValidationDetails(errors);

            if (repeatedInvalidAttempt) {
                startFailureFeedback();
            }
            return;
        }

        invalidAttemptCount = 0;
        updateValidationDetails(errors);
        startRpgSession();
    }

    /** Transfere a ficha validada para a tela de jogo, mantida em RpgScreen.java. */
    private void startRpgSession() {
        if (rpgStarted) {
            return;
        }

        ClassOption selectedClass = (ClassOption) classSelector.getSelectedItem();
        int resistance = statValues[RESISTANCE_INDEX];
        int dexterity = statValues[DEXTERITY_INDEX];
        int selfControlBonus = selectedClass == null ? 0 : selectedClass.selfControlBonus;
        int hpBonus = selectedClass == null ? 0 : selectedClass.hpBonus;
        int energyBonus = getClassEnergyBonus(selectedClass);
        int selfControl = skillValues[SELF_CONTROL_SKILL_INDEX] + selfControlBonus;
        String firstCharacteristic =
                (String) firstCharacteristicSelector.getSelectedItem();
        String secondCharacteristic =
                (String) secondCharacteristicSelector.getSelectedItem();
        String selectedTrauma = (String) traumaSelector.getSelectedItem();

        int calculatedMaxHp = 4 + resistance * 2 + hpBonus;
        int calculatedMaxEnergy = calculateBaseEnergyForClass(
                selectedClass == null ? "" : selectedClass.name, statValues);
        int calculatedMaxInfection = 100 + selfControl * 5 + resistance * 2;

        int[] displayedSkillValues = new int[SKILLS.length];
        for (int i = 0; i < SKILLS.length; i++) {
            displayedSkillValues[i] = skillValues[i]
                    + (i == SELF_CONTROL_SKILL_INDEX ? selfControlBonus : 0);
        }

        boolean hasSecondCharacteristic =
                !CHARACTERISTIC_CHOICES[0].equals(secondCharacteristic);

        RpgScreen.CharacterSheet character = new RpgScreen.CharacterSheet(
                nameField.getText().trim(),
                ageField.getText().trim(),
                selectedClass == null ? "Sem classe" : selectedClass.name,
                selectedClass == null ? "" : selectedClass.abilities,
                STATS,
                statValues,
                SKILLS,
                displayedSkillValues,
                firstCharacteristic,
                getCharacteristicDescription(firstCharacteristic),
                hasSecondCharacteristic ? secondCharacteristic : "",
                hasSecondCharacteristic
                        ? getCharacteristicDescription(secondCharacteristic) : "",
                selectedTrauma,
                getTraumaDescription(selectedTrauma),
                calculatedMaxHp,
                calculatedMaxEnergy,
                calculatedMaxInfection);

        CharacterSave.setActiveSlot(selectedSaveSlot);
        if (!CharacterSave.save(character)) {
            JOptionPane.showMessageDialog(frame,
                    "Não foi possível salvar a ficha no disco. A sessão será iniciada, "
                    + "mas ela não aparecerá na próxima inicialização.",
                    "AVISO DE SALVAMENTO", JOptionPane.WARNING_MESSAGE);
        }
        launchRpgSession(character);
    }

    /** Abre uma ficha nova ou recuperada do arquivo local. */
    private void launchRpgSession(RpgScreen.CharacterSheet character) {
        launchRpgSession(character, null);
    }

    /** Abre o RPG e entrega ao painel o progresso salvo no último descanso. */
    private void launchRpgSession(RpgScreen.CharacterSheet character,
            java.util.Map<String, String> savedSession) {
        if (rpgStarted || character == null) {
            return;
        }
        rpgStarted = true;
        hideTooltip();
        if (tooltipMouseListener != null) {
            Toolkit.getDefaultToolkit().removeAWTEventListener(tooltipMouseListener);
            tooltipMouseListener = null;
        }
        if (tipWindow != null) {
            tipWindow.dispose();
            tipWindow = null;
        }

        frame.setTitle("SYSTEM TERMINAL // RPG");
        rpgScreen = new RpgScreen(character, this::closeWindow, savedSession);
        frame.setContentPane(rpgScreen);
        frame.revalidate();
        frame.repaint();
        requestWindowForeground();
    }

    /**
     * Retorna todas as condições ainda não atendidas.
     * São incluídos nome, idade, os 16 pontos de atributo e os 4 pontos de perícia.
     */
    private List<String> collectValidationErrors() {
        List<String> errors = new ArrayList<>();

        // Nome não pode ficar vazio.
        if (nameField.getText().trim().isEmpty()) {
            errors.add("[ENTRADA] Preencha o nome do personagem.");
        }

        // Idade precisa existir, ser inteira e ficar entre 20 e 50 anos.
        String ageText = ageField.getText().trim();
        if (ageText.isEmpty()) {
            errors.add("[ENTRADA] Preencha a idade do personagem.");
        } else {
            try {
                int age = Integer.parseInt(ageText);
                if (age < 20 || age > 50) {
                    errors.add("[LIMITE] A idade deve estar entre 20 e 50 anos.");
                }
            } catch (NumberFormatException exception) {
                errors.add("[FORMATO] A idade deve ser um número inteiro entre 20 e 50.");
            }
        }

        // O total de atributos deve chegar exatamente a quinze.
        int statPointsRemaining = TOTAL_STAT_POINTS - getStatPointsSpent();
        if (statPointsRemaining > 0) {
            errors.add("[ATRIBUTOS] Distribua os " + statPointsRemaining
                    + " pontos de atributo restantes.");
        }

        // Os quatro pontos de perícia também precisam ser utilizados por completo.
        int skillPointsRemaining = TOTAL_SKILL_POINTS - getSkillPointsSpent();
        if (skillPointsRemaining > 0) {
            errors.add("[PERÍCIAS] Distribua os " + skillPointsRemaining
                    + " pontos de perícia restantes.");
        } else if (!isValidSkillDistribution(skillValues)) {
            errors.add("[PERÍCIAS] Use uma destas distribuições: uma perícia com 2 pontos e duas com 1, "
                    + "ou quatro perícias diferentes com 1 ponto cada. Apenas uma perícia pode ter 2 pontos.");
        }

        String firstCharacteristic =
                (String) firstCharacteristicSelector.getSelectedItem();
        String secondCharacteristic =
                (String) secondCharacteristicSelector.getSelectedItem();
        String selectedTrauma = (String) traumaSelector.getSelectedItem();
        if (CHARACTERISTIC_CHOICES[0].equals(firstCharacteristic)) {
            errors.add("[CARACTERÍSTICA] Escolha uma característica.");
        }
        if (TRAUMA_CHOICES[0].equals(selectedTrauma)) {
            errors.add("[TRAUMA] Escolha um trauma.");
        }
        if (!CHARACTERISTIC_CHOICES[0].equals(secondCharacteristic)
                && !selectedTrauma.equals("Condenado")) {
            errors.add("[CARACTERÍSTICA] Uma segunda característica só pode ser "
                    + "escolhida com o trauma Condenado.");
        }
        if (!CHARACTERISTIC_CHOICES[0].equals(secondCharacteristic)
                && firstCharacteristic.equals(secondCharacteristic)) {
            errors.add("[CARACTERÍSTICA] Escolha características diferentes.");
        }
        if ("Sono leve".equals(selectedTrauma)
                && (isSleepCharacteristic(firstCharacteristic)
                || isSleepCharacteristic(secondCharacteristic))) {
            errors.add("[INCOMPATIBILIDADE] Sono leve não pode ser combinado com "
                    + "Sono profundo.");
        }

        return errors;
    }

    /** Atualiza o registro se o jogador já tiver tentado concluir a ficha. */
    private void refreshValidationDetails() {
        if (validationRequested) {
            updateValidationDetails(collectValidationErrors());
        }
    }

    /**
     * Atualiza o texto do registro de validação.
     * Se não houver erros, esconde o registro e reinicia a sequência de falhas.
     */
    private void updateValidationDetails(List<String> errors) {
        if (errors.isEmpty()) {
            stopDetailsTimers();
            detailsMessage = "";
            invalidAttemptCount = 0;
            detailsEntranceInProgress = false;
            detailsCard.setVisible(false);
            detailsVerticalOffset = 0;
            detailsArea.revalidate();
            detailsArea.repaint();
            return;
        }

        // Cada erro aparece em uma linha do registro, com espaçamento curto.
        StringBuilder builder = new StringBuilder();
        for (String error : errors) {
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append("- ").append(error);
        }
        String newMessage = builder.toString();

        // Guarda se o registro estava escondido para animar somente a primeira aparição.
        boolean firstAppearance = !detailsCard.isVisible();
        detailsCard.setVisible(true);
        detailsArea.revalidate();

        // Quando o conteúdo muda, reinicia o efeito de digitação com a nova mensagem.
        if (!newMessage.equals(detailsMessage)) {
            detailsMessage = newMessage;
            startDetailsTypewriter();
        } else if (!typewriterActive && !detailsText.getText().equals(detailsMessage)) {
            detailsText.setText(detailsMessage);
        }

        // A descida e o pequeno pulo só acontecem na primeira aparição do registro.
        if (firstAppearance) {
            startDetailsEntrance();
        } else {
            positionDetailsCard();
        }
        detailsArea.repaint();
    }

    /** Interrompe os timers do registro antes de escondê-lo ou substituir o conteúdo. */
    private void stopDetailsTimers() {
        if (detailsAnimationTimer != null) {
            detailsAnimationTimer.stop();
        }
        if (typewriterTimer != null) {
            typewriterTimer.stop();
        }
        typewriterActive = false;
        typewriterIndex = 0;
    }

    // ------------------------------------------------------------------------
    // 8. EFEITOS DO TERMINAL: DIGITAÇÃO, ENTRADA, ALERTA E SALTO
    // ------------------------------------------------------------------------

    /** Revela dois caracteres por atualização, criando uma digitação rápida. */
    private void startDetailsTypewriter() {
        if (typewriterTimer != null) {
            typewriterTimer.stop();
        }

        typewriterIndex = 0;
        typewriterActive = true;
        detailsText.setText("");

        typewriterTimer = new Timer(10, event -> {
            typewriterIndex = Math.min(detailsMessage.length(), typewriterIndex + 3);
            detailsText.setText(detailsMessage.substring(0, typewriterIndex));
            detailsText.setCaretPosition(detailsText.getDocument().getLength());

            // Para o timer quando o último caractere é exibido.
            if (typewriterIndex >= detailsMessage.length()) {
                ((Timer) event.getSource()).stop();
                typewriterActive = false;
                detailsText.setText(detailsMessage);
            }
        });
        typewriterTimer.start();
    }

    /**
     * Faz o registro deslizar para dentro da área reservada e, só depois,
     * executar um pequeno pulo para indicar que o alerta apareceu.
     */
    private void startDetailsEntrance() {
        if (detailsAnimationTimer != null) {
            detailsAnimationTimer.stop();
        }

        detailsEntranceInProgress = true;
        int cardHeight = 158;
        int startOffset = -(cardHeight + 25);
        int duration = 430;
        long startTime = System.currentTimeMillis();

        detailsVerticalOffset = startOffset;
        positionDetailsCard();

        detailsAnimationTimer = new Timer(15, event -> {
            float progress = Math.min(1f,
                    (System.currentTimeMillis() - startTime) / (float) duration);
            float eased = 1f - (float) Math.pow(1f - progress, 3);
            detailsVerticalOffset = Math.round(startOffset * (1f - eased));
            positionDetailsCard();
            detailsArea.repaint();

            if (progress >= 1f) {
                ((Timer) event.getSource()).stop();
                detailsVerticalOffset = 0;
                detailsEntranceInProgress = false;
                positionDetailsCard();
                startDetailsJump();
            }
        });
        detailsAnimationTimer.start();
    }

    /** Executa o breve pulo do registro depois que a animação de entrada termina. */
    private void startDetailsJump() {
        if (detailsEntranceInProgress || !detailsCard.isVisible()) {
            return;
        }
        if (detailsAnimationTimer != null) {
            detailsAnimationTimer.stop();
        }

        int[] offsets = {-7, 3, -1, 0};
        int[] step = {0};
        detailsAnimationTimer = new Timer(48, event -> {
            if (step[0] >= offsets.length) {
                ((Timer) event.getSource()).stop();
                detailsVerticalOffset = 0;
                positionDetailsCard();
                return;
            }
            detailsVerticalOffset = offsets[step[0]++];
            positionDetailsCard();
            detailsArea.repaint();
        });
        detailsAnimationTimer.start();
    }

    /** Posiciona o cartão de validação dentro da área reservada no terminal direito. */
    private void positionDetailsCard() {
        int width = Math.max(100, detailsArea.getWidth());
        int height = 158;
        int x = 0;
        int y = detailsVerticalOffset;
        detailsCard.setBounds(x, y, width, height);
    }

    /**
     * Pisca os elementos da interface em vermelho e movimenta a janela.
     * O fundo da janela nunca recebe a camada vermelha.
     */
    private void startFailureFeedback() {
        if (failureFeedbackInProgress || frame == null || terminalBackgroundPanel == null) {
            return;
        }

        failureFeedbackInProgress = true;
        Point originalLocation = frame.getLocation();

        // Variações rápidas de opacidade formam dois pulsos vermelhos.
        int[] redAlpha = {0, 185, 45, 205, 55, 170, 0};

        // A janela sobe, recua um pouco e retorna à posição original.
        int[] verticalOffsets = {0, -12, 4, -7, 2, 0, 0};
        int[] step = {0};

        if (failureFeedbackTimer != null) {
            failureFeedbackTimer.stop();
        }

        failureFeedbackTimer = new Timer(55, event -> {
            if (step[0] >= redAlpha.length) {
                ((Timer) event.getSource()).stop();
                terminalBackgroundPanel.setRedFlashAlpha(0);
                frame.setLocation(originalLocation);
                failureFeedbackInProgress = false;
                return;
            }

            terminalBackgroundPanel.setRedFlashAlpha(redAlpha[step[0]]);
            frame.setLocation(originalLocation.x,
                    originalLocation.y + verticalOffsets[step[0]]);
            terminalBackgroundPanel.repaint();
            step[0]++;
        });
        failureFeedbackTimer.start();
    }

    // ------------------------------------------------------------------------
    // 9. COMPONENTES VISUAIS PERSONALIZADOS
    // ------------------------------------------------------------------------

    /**
     * Borda dos campos de nome e idade. Desenha somente o contorno verde;
     * o próprio JTextField pinta o fundo e o conteúdo para manter texto e cursor visíveis.
     */
    /** Impede letras, espaços e símbolos no campo de idade, inclusive ao colar texto. */
    private static class DigitsOnlyDocumentFilter extends DocumentFilter {
        private static final long serialVersionUID = 1L;

        @Override
        public void insertString(FilterBypass bypass, int offset, String text,
                AttributeSet attributes) throws BadLocationException {
            if (text == null || text.matches("[0-9]*")) {
                super.insertString(bypass, offset, text, attributes);
            }
        }

        @Override
        public void replace(FilterBypass bypass, int offset, int length, String text,
                AttributeSet attributes) throws BadLocationException {
            if (text == null || text.matches("[0-9]*")) {
                super.replace(bypass, offset, length, text, attributes);
            }
        }
    }

    private static class TerminalFieldBorder extends AbstractBorder {
        private static final long serialVersionUID = 1L;
        private final JTextField field;

        TerminalFieldBorder(JTextField field) {
            this.field = field;
        }

        @Override
        public void paintBorder(Component component, Graphics graphics,
                int x, int y, int width, int height) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);

            // Não pintar o interior aqui: a borda é renderizada depois do texto
            // pelo Swing e um preenchimento interno esconderia caracteres e cursor.
            // Destaca o campo ativo com uma linha mais grossa.
            boolean focused = field.hasFocus();
            g2.setStroke(new BasicStroke(focused ? 2.4f : 1.4f));
            g2.setColor(focused ? TERMINAL_GREEN : DIM_GREEN);
            g2.drawRect(x + 1, y + 1, width - 3, height - 3);
            g2.dispose();
        }

        @Override
        public Insets getBorderInsets(Component component) {
            return new Insets(5, 10, 5, 10);
        }
    }

    /**
     * JLabel que desenha uma outline preta ao redor das letras antes de
     * preencher o texto com verde-claro, aumentando a legibilidade.
     */
    private static class OutlinedLabel extends JLabel {
        private static final long serialVersionUID = 1L;
        private static final float OUTLINE_WIDTH = 3.4f;

        OutlinedLabel(String text, int alignment) {
            super(text, alignment);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            String value = getText();
            if (value == null || value.isEmpty()) {
                return;
            }

            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(getFont());

            Insets insets = getInsets();
            java.awt.FontMetrics metrics = g2.getFontMetrics(getFont());
            int availableWidth = getWidth() - insets.left - insets.right;
            int textWidth = metrics.stringWidth(value);
            int x;

            // Calcula a posição horizontal conforme o alinhamento do rótulo.
            if (getHorizontalAlignment() == SwingConstants.CENTER) {
                x = insets.left + (availableWidth - textWidth) / 2;
            } else if (getHorizontalAlignment() == SwingConstants.RIGHT
                    || getHorizontalAlignment() == SwingConstants.TRAILING) {
                x = getWidth() - insets.right - textWidth;
            } else {
                x = insets.left;
            }

            int availableHeight = getHeight() - insets.top - insets.bottom;
            int baseline = insets.top + (availableHeight - metrics.getHeight()) / 2
                    + metrics.getAscent();

            // Cria uma forma vetorial do texto para desenhar a outline com precisão.
            GlyphVector glyphs = getFont().createGlyphVector(
                    g2.getFontRenderContext(), value);
            Shape textShape = glyphs.getOutline(x, baseline);

            g2.setStroke(new BasicStroke(OUTLINE_WIDTH,
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(Color.BLACK);
            g2.draw(textShape);
            g2.setColor(getForeground());
            g2.fill(textShape);
            g2.dispose();
        }
    }

    /** Cartão discreto do registro: fundo quase preto, contorno e linha superior. */
    private static class DetailsCardPanel extends JPanel {
        private static final long serialVersionUID = 1L;

        DetailsCardPanel(LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setColor(TERMINAL_BLACK);
            g2.fillRect(1, 1, getWidth() - 3, getHeight() - 3);
            g2.setStroke(new BasicStroke(1.4f));
            g2.setColor(TERMINAL_GREEN);
            g2.drawRect(1, 1, getWidth() - 3, getHeight() - 3);
            g2.drawLine(10, 32, getWidth() - 11, 32);
            g2.dispose();
        }
    }

    /** Painel que desenha a moldura e o cabeçalho de um dos terminais. */
    private static class TerminalPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private final String headerText;

        TerminalPanel(String headerText) {
            super(new BorderLayout());
            this.headerText = headerText;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setColor(TERMINAL_BLACK);
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setStroke(new BasicStroke(1.6f));
            g2.setColor(TERMINAL_GREEN);
            g2.drawRect(1, 1, getWidth() - 3, getHeight() - 3);
            g2.setFont(new Font("Monospaced", Font.BOLD, 13));
            g2.drawString(headerText, 20, 34);
            g2.drawLine(18, 45, getWidth() - 19, 45);
            g2.dispose();
        }
    }

    /** Botão retangular monocromático, sem gradiente ou efeitos decorativos. */
    private static class RoundedButton extends JButton {
        private static final long serialVersionUID = 1L;

        RoundedButton(String text) {
            super(text);
            setOpaque(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setColor(getModel().isRollover() && isEnabled()
                    ? new Color(17, 35, 19) : TERMINAL_BLACK);
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setStroke(new BasicStroke(1.4f));
            g2.setColor(isEnabled() ? TERMINAL_GREEN : new Color(75, 105, 78));
            g2.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
            g2.dispose();
            super.paintComponent(graphics);
        }
    }

    /**
     * Painel raiz. Desenha somente o fundo escuro e, durante uma falha,
     * aplica uma camada vermelha sobre as superfícies da interface, nunca
     * sobre os espaços vazios do fundo.
     */
    private static class TerminalBackgroundPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private int redFlashAlpha;

        TerminalBackgroundPanel(LayoutManager layout) {
            super(layout);
            setOpaque(true);
            setBackground(TERMINAL_BLACK);
        }

        /** Atualiza a intensidade do flash vermelho. */
        void setRedFlashAlpha(int alpha) {
            redFlashAlpha = Math.max(0, Math.min(220, alpha));
            repaint();
        }

        /** Mantém o plano de fundo sempre escuro. */
        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            graphics.setColor(TERMINAL_BLACK);
            graphics.fillRect(0, 0, getWidth(), getHeight());
        }

        /** Pinta os filhos normalmente e depois colore somente os elementos do terminal. */
        @Override
        protected void paintChildren(Graphics graphics) {
            super.paintChildren(graphics);
            if (redFlashAlpha <= 0) {
                return;
            }

            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setComposite(AlphaComposite.SrcOver.derive(redFlashAlpha / 255.0f));
            g2.setColor(Color.RED);

            for (Component child : getComponents()) {
                tintInterfaceSurface(child, g2);
            }
            g2.dispose();
        }

        /**
         * Percorre painéis transparentes até localizar uma superfície real:
         * terminal, cartão de validação ou botão. Isso evita tingir o fundo vazio.
         */
        private void tintInterfaceSurface(Component component, Graphics2D graphics) {
            if (!component.isVisible()) {
                return;
            }

            boolean surface = component instanceof TerminalPanel
                    || component instanceof DetailsCardPanel
                    || component instanceof RoundedButton;

            if (surface) {
                java.awt.Rectangle bounds = SwingUtilities.convertRectangle(
                        component.getParent(), component.getBounds(), this);
                graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
                return;
            }

            if (component instanceof Container) {
                for (Component child : ((Container) component).getComponents()) {
                    tintInterfaceSurface(child, graphics);
                }
            }
        }
    }
}
