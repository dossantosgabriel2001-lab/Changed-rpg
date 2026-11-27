/*
 * ============================================================================
 * SYSTEM TERMINAL // CHARACTER SETUP
 * ============================================================================
 *
 * Criador de personagem em Java Swing, com visual de terminal monocromático.
 *
 * ORGANIZAÇÃO DO CÓDIGO
 *  1. Dados fixos: atributos, perícias, descrições e limites de pontos.
 *  2. Estado: valores distribuídos e referências aos componentes Swing.
 *  3. Inicialização: montagem da janela e dos dois terminais principais.
 *  4. Linhas de distribuição: atributos e perícias com botões +/-.
 *  5. Tooltip: descrição que acompanha o mouse.
 *  6. Distribuição e validação: regras que precisam ser cumpridas.
 *  7. Feedback: texto digitado, entrada do registro, alerta vermelho e tremor.
 *  8. Componentes visuais: painéis, contornos e botões personalizados.
 *
 * REGRAS DA FICHA
 *  - Nome obrigatório.
 *  - Idade inteira entre 20 e 50 anos.
 *  - 15 pontos de atributos devem ser distribuídos.
 *  - 4 pontos de perícia devem ser distribuídos.
 *  - Cada atributo pode receber de 0 a 5 pontos.
 *  - Cada perícia pode receber de 0 a 4 pontos; os quatro pontos totais
 *    permitem concentrar toda a distribuição em uma única perícia, se desejado.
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
import java.util.ArrayList;
import java.util.List;

// Componentes Swing usados para montar a janela e seus controles.
import javax.swing.BorderFactory;
import javax.swing.JButton;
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
        "Ajuda com energia e HP.",
        "Ajuda a mexer com mecanismos, ler livros e obter dicas de puzzles.",
        "Ajuda a negociar com pessoas.",
        "Ajuda com agilidade e manuseio de itens.",
        "Ajuda a encontrar utilitários."
    };

    /** Nomes das perícias complementares do personagem. */
    private static final String[] SKILLS = {
        "Atletismo", "Acrobacia", "Furtividade", "Religião", "Adestrar",
        "Intuição", "Medicina", "Percepção", "Atuação", "Persuasão",
        "Auto controle"
    };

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
        "Ajuda a resistir contra a infecção."
    };

    /** Cor principal da interface: todos os textos usam o mesmo verde-claro. */
    private static final Color TERMINAL_GREEN = new Color(190, 255, 196);

    /** Fundo preto-esverdeado usado em todos os painéis do terminal. */
    private static final Color TERMINAL_BLACK = new Color(3, 8, 4);

    /** Cor de bordas secundárias, um verde mais discreto que o texto. */
    private static final Color DIM_GREEN = new Color(105, 155, 110);

    /** Total de pontos disponíveis para os seis atributos. */
    private static final int TOTAL_STAT_POINTS = 15;

    /** Limite de pontos que cada atributo pode receber individualmente. */
    private static final int MAX_POINTS_PER_STAT = 5;

    /** Total de pontos disponíveis para as onze perícias. */
    private static final int TOTAL_SKILL_POINTS = 4;

    /** Limite individual de uma perícia: até os quatro pontos totais. */
    private static final int MAX_POINTS_PER_SKILL = TOTAL_SKILL_POINTS;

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

    /** Campo de texto usado para informar o nome do personagem. */
    private final JTextField nameField = new JTextField();

    /** Campo de texto usado para informar a idade do personagem. */
    private final JTextField ageField = new JTextField();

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

    /** Painel raiz, que desenha o fundo e aplica o flash apenas sobre a interface. */
    private TerminalBackgroundPanel terminalBackgroundPanel;

    /** Indica que o cartão ainda está descendo; o pulo aguarda o término. */
    private boolean detailsEntranceInProgress;

    /** Janela principal do aplicativo. */
    private JFrame frame;

    /** Janela flutuante usada para mostrar as descrições ao passar o mouse. */
    private JWindow tipWindow;

    /** Rótulo que exibe o conteúdo do tooltip. */
    private JLabel tipLabel;

    /** Descrição atualmente mostrada; null indica que nenhuma está ativa. */
    private String currentTipText;

    // ------------------------------------------------------------------------
    // 3. INICIALIZAÇÃO E MONTAGEM DA INTERFACE
    // ------------------------------------------------------------------------

    /** Ponto de entrada: cria a interface na thread gráfica do Swing. */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new App().showWindow());
    }

    /**
     * Constrói a janela com dois terminais lado a lado:
     * atributos à esquerda e perícias/registro de validação à direita.
     */
    private void showWindow() {
        // Define as dimensões e o comportamento da janela principal.
        frame = new JFrame("SYSTEM TERMINAL // CHARACTER SETUP");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1360, 800);
        frame.setMinimumSize(new Dimension(1180, 690));
        frame.setLocationRelativeTo(null);

        // O painel raiz mantém o fundo escuro e organiza os dois terminais.
        terminalBackgroundPanel = new TerminalBackgroundPanel(
                new java.awt.GridLayout(1, 2, 22, 0));

        // Monta o terminal de atributos e o terminal de perícias separadamente.
        JPanel attributeSide = createAttributeApplication();
        JPanel skillSide = createSkillApplication();

        terminalBackgroundPanel.add(attributeSide);
        terminalBackgroundPanel.add(skillSide);
        frame.setContentPane(terminalBackgroundPanel);

        // Configura as descrições e a atualização automática das validações.
        setupTooltip();
        addValidationListener(nameField);
        addValidationListener(ageField);

        // Atualiza os contadores e os botões antes de exibir a janela.
        updateStatControls();
        updateSkillControls();
        frame.setVisible(true);
    }

    /**
     * Cria o terminal esquerdo, que reúne nome, idade, atributos e o botão
     * principal para concluir a criação do personagem.
     */
    private JPanel createAttributeApplication() {
        JPanel side = new JPanel(new BorderLayout(0, 14));
        side.setOpaque(false);
        side.setBorder(BorderFactory.createEmptyBorder(22, 38, 18, 10));

        // Painel com borda e cabeçalho do terminal de atributos.
        TerminalPanel terminal = new TerminalPanel("SYSTEM TERMINAL // ATTRIBUTES");
        terminal.setBorder(BorderFactory.createEmptyBorder(60, 24, 18, 24));
        terminal.setLayout(new BorderLayout(0, 12));

        // Campos de identidade: duas linhas com rótulo à esquerda e entrada à direita.
        JPanel identityPanel = new JPanel(new java.awt.GridLayout(2, 2, 10, 10));
        identityPanel.setOpaque(false);
        identityPanel.add(createSectionLabel("NAME:"));
        identityPanel.add(styleTextField(nameField, 21));
        identityPanel.add(createSectionLabel("AGE:"));
        identityPanel.add(styleTextField(ageField, 21));
        terminal.add(identityPanel, BorderLayout.NORTH);

        // Área que organiza o contador de pontos e as seis linhas de atributos.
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
        terminal.add(statsArea, BorderLayout.CENTER);
        side.add(terminal, BorderLayout.CENTER);

        // Botão de conclusão fica fora da moldura interna, mas no mesmo lado da tela.
        JButton continueButton = new RoundedButton("> CONTINUE");
        continueButton.setFont(new Font("Monospaced", Font.BOLD, 19));
        continueButton.setForeground(TERMINAL_GREEN);
        continueButton.setPreferredSize(new Dimension(340, 52));
        continueButton.addActionListener(event -> continueCreation());

        JPanel buttonArea = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        buttonArea.setOpaque(false);
        buttonArea.add(continueButton);
        side.add(buttonArea, BorderLayout.SOUTH);

        return side;
    }

    /**
     * Cria o terminal direito, que reúne o contador de perícias, as onze
     * perícias distribuíveis e o registro de validação no rodapé do próprio painel.
     */
    private JPanel createSkillApplication() {
        JPanel side = new JPanel(new BorderLayout());
        side.setOpaque(false);
        side.setBorder(BorderFactory.createEmptyBorder(22, 10, 18, 38));

        TerminalPanel terminal = new TerminalPanel("SYSTEM TERMINAL // SKILL MATRIX");
        terminal.setBorder(BorderFactory.createEmptyBorder(60, 22, 12, 22));
        terminal.setLayout(new BorderLayout(0, 8));

        // Cabeçalho da matriz de perícias e contador dos quatro pontos disponíveis.
        JPanel skillHeader = new JPanel(new BorderLayout(0, 5));
        skillHeader.setOpaque(false);
        OutlinedLabel heading = new OutlinedLabel("> SKILL ALLOCATION", SwingConstants.LEFT);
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
        terminal.add(skillScroll, BorderLayout.CENTER);

        // O registro de validação está embutido no rodapé do terminal de perícias.
        // Ele não ocupa mais uma terceira coluna nem uma janela independente.
        detailsArea.setOpaque(false);
        detailsArea.setPreferredSize(new Dimension(400, 166));
        detailsArea.add(detailsCard);

        detailsCard.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        OutlinedLabel detailsTitle = new OutlinedLabel("> VALIDATION LOG",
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
        side.add(terminal, BorderLayout.CENTER);
        return side;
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
        field.setOpaque(false);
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
        Toolkit.getDefaultToolkit().addAWTEventListener(new AWTEventListener() {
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
        }, AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
    }

    /** Descobre a descrição associada ao componente que está sob o cursor. */
    private void updateTooltip() {
        if (frame == null || !frame.isShowing() || MouseInfo.getPointerInfo() == null) {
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

        // Mantém o tooltip um pouco afastado do cursor para não esconder a seleção.
        tipWindow.setLocation(screenPoint.x + 16, screenPoint.y + 20);
        if (!tipWindow.isVisible()) {
            tipWindow.setVisible(true);
        }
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

    /** Adiciona ou remove um ponto de perícia, sem ultrapassar os quatro pontos totais. */
    private void changeSkill(int index, int amount) {
        if (index < 0 || index >= skillValues.length) {
            return;
        }
        if (amount > 0 && (skillValues[index] >= MAX_POINTS_PER_SKILL
                || getSkillPointsSpent() >= TOTAL_SKILL_POINTS)) {
            return;
        }
        if (amount < 0 && skillValues[index] <= 0) {
            return;
        }

        skillValues[index] += amount;
        skillValueLabels[index].setText(Integer.toString(skillValues[index]));
        updateSkillControls();
        refreshValidationDetails();
    }

    /** Atualiza contador e habilitação das setas dos atributos. */
    private void updateStatControls() {
        int spent = getStatPointsSpent();
        statPointsLabel.setText("> ATTRIBUTE POINTS AVAILABLE: "
                + (TOTAL_STAT_POINTS - spent));

        for (int i = 0; i < STATS.length; i++) {
            statDecreaseButtons[i].setEnabled(statValues[i] > 0);
            statIncreaseButtons[i].setEnabled(spent < TOTAL_STAT_POINTS
                    && statValues[i] < MAX_POINTS_PER_STAT);
        }
    }

    /** Atualiza contador e habilitação das setas das perícias. */
    private void updateSkillControls() {
        int spent = getSkillPointsSpent();
        skillPointsLabel.setText("> SKILL POINTS AVAILABLE: "
                + (TOTAL_SKILL_POINTS - spent));

        for (int i = 0; i < SKILLS.length; i++) {
            skillDecreaseButtons[i].setEnabled(skillValues[i] > 0);
            skillIncreaseButtons[i].setEnabled(spent < TOTAL_SKILL_POINTS
                    && skillValues[i] < MAX_POINTS_PER_SKILL);
        }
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

            // Na segunda tentativa consecutiva, ativa o flash e o salto da janela.
            if (repeatedInvalidAttempt) {
                startFailureFeedback();
            }
            return;
        }

        // Uma submissão válida encerra a sequência de tentativas inválidas.
        invalidAttemptCount = 0;
        updateValidationDetails(errors);

        // Cria um resumo legível com os dados de identidade, atributos e perícias.
        StringBuilder summary = new StringBuilder();
        summary.append("SUBJECT: ").append(nameField.getText().trim())
                .append("\nAGE: ").append(ageField.getText().trim())
                .append("\n\nATTRIBUTES:\n");

        for (int i = 0; i < STATS.length; i++) {
            summary.append(STATS[i]).append(": ")
                    .append(statValues[i]).append('\n');
        }

        summary.append("\nSKILLS:\n");
        for (int i = 0; i < SKILLS.length; i++) {
            summary.append(SKILLS[i]).append(": ")
                    .append(skillValues[i]).append('\n');
        }

        JOptionPane.showMessageDialog(frame, summary.toString(),
                "TERMINAL // CHARACTER RECORD", JOptionPane.INFORMATION_MESSAGE);
    }

    /**
     * Retorna todas as condições ainda não atendidas.
     * São incluídos nome, idade, os 15 pontos de atributo e os 4 pontos de perícia.
     */
    private List<String> collectValidationErrors() {
        List<String> errors = new ArrayList<>();

        // Nome não pode ficar vazio.
        if (nameField.getText().trim().isEmpty()) {
            errors.add("[INPUT] Preencha o nome do personagem.");
        }

        // Idade precisa existir, ser inteira e ficar entre 20 e 50 anos.
        String ageText = ageField.getText().trim();
        if (ageText.isEmpty()) {
            errors.add("[INPUT] Preencha a idade do personagem.");
        } else {
            try {
                int age = Integer.parseInt(ageText);
                if (age < 20 || age > 50) {
                    errors.add("[RANGE] A idade deve estar entre 20 e 50 anos.");
                }
            } catch (NumberFormatException exception) {
                errors.add("[FORMAT] A idade deve ser um número inteiro entre 20 e 50.");
            }
        }

        // O total de atributos deve chegar exatamente a quinze.
        int statPointsRemaining = TOTAL_STAT_POINTS - getStatPointsSpent();
        if (statPointsRemaining > 0) {
            errors.add("[ATTRIBUTES] Distribua os " + statPointsRemaining
                    + " ponto(s) de atributo restante(s).");
        }

        // Os quatro pontos de perícia também precisam ser utilizados por completo.
        int skillPointsRemaining = TOTAL_SKILL_POINTS - getSkillPointsSpent();
        if (skillPointsRemaining > 0) {
            errors.add("[SKILLS] Distribua os " + skillPointsRemaining
                    + " ponto(s) de perícia restante(s).");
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
     * Borda dos campos de nome e idade. Desenha o fundo escuro e um contorno
     * verde discreto, que fica um pouco mais espesso quando o campo recebe foco.
     */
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

            // Preenche a área de edição sem usar brilho ou gradiente.
            g2.setColor(TERMINAL_BLACK);
            g2.fillRect(x + 1, y + 1, width - 2, height - 2);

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
