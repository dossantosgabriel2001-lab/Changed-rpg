// AWT fornece cores, fontes, dimensoes e os gerenciadores de layout da interface.
import java.awt.BorderLayout;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
// Utilitarios de texto e listas ajudam a montar e validar as mensagens de erro.
import java.util.ArrayList;
import java.util.List;
// Swing fornece janelas, paineis, campos, botoes, textos e a animacao por Timer.
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.ToolTipManager;
// Eventos do documento detectam quando o usuario altera os campos de texto.
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

public class App {
    // Cada nome e icone corresponde ao atributo na mesma posicao dos outros arrays.
    private static final String[] STATS = {
        "Força", "Resistência", "Inteligência", "Carisma", "Destreza", "Sorte"
    };
    private static final String[] STAT_DESCRIPTIONS = {
        "Ajuda com atributos físicos.",
        "Ajuda com energia e HP.",
        "Ajuda a mexer com mecanismos, ler livros e obter dicas de puzzles.",
        "Ajuda a negociar com pessoas.",
        "Ajuda com agilidade e manuseio de itens.",
        "Ajuda a encontrar utilitários."
    };
    // A cor do nome e do valor identifica visualmente cada atributo.
    private static final Color[] STAT_COLORS = {
        new Color(92, 48, 25),   // Força: marrom escuro
        new Color(30, 95, 155),  // Resistência: azul
        new Color(115, 55, 150), // Inteligência: roxo
        new Color(165, 45, 45),  // Carisma: vermelho
        new Color(30, 120, 65),  // Destreza: verde
        new Color(170, 125, 0)   // Sorte: dourado
    };

    // Regras para a distribuicao: 15 pontos no total e no maximo 5 por atributo.
    private static final int TOTAL_POINTS = 15;
    private static final int MAX_POINTS_PER_STAT = 5;

    // Guarda os valores e controles de cada atributo na mesma posicao do array.
    private final int[] statValues = new int[STATS.length];
    private final JLabel[] statValueLabels = new JLabel[STATS.length];
    private final JButton[] decreaseButtons = new JButton[STATS.length];
    private final JButton[] increaseButtons = new JButton[STATS.length];

    // Campos, indicador de pontos e componentes do painel de erros.
    private final JLabel pointsRemainingLabel = new JLabel();
    private final JTextField nameField = new JTextField();
    private final JTextField ageField = new JTextField();
    private final JPanel detailsArea = new JPanel(null);
    private final JPanel detailsCard = new JPanel(new BorderLayout(0, 12));
    private final JTextArea detailsText = new JTextArea();

    // A validacao so aparece depois da primeira tentativa de prosseguir.
    private boolean validationRequested;
    private int detailsVerticalOffset;
    private Timer detailsAnimationTimer;

    public static void main(String[] args) {
        // Swing cria a janela na fila de eventos propria da interface.
        SwingUtilities.invokeLater(() -> new App().showWindow());
    }

    // Monta a tela ampla, com a ficha a esquerda e os detalhes a direita.
    private void showWindow() {
        // Mostra dicas rapidamente e mantem tempo suficiente para serem lidas.
        ToolTipManager.sharedInstance().setInitialDelay(300);
        ToolTipManager.sharedInstance().setDismissDelay(6000);

        JFrame frame = new JFrame("Criar personagem");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1224, 685);
        frame.setMinimumSize(new Dimension(1000, 600));
        frame.setLocationRelativeTo(null);

        GradientPanel content = new GradientPanel(new GridLayout(1, 2, 0, 0));
        JPanel leftPanel = new JPanel(new BorderLayout(0, 22));
        leftPanel.setOpaque(false);
        leftPanel.setBorder(BorderFactory.createEmptyBorder(42, 68, 28, 22));

        // Linhas dos dados pessoais, com texto grande e campos para digitar.
        JPanel identityPanel = new JPanel(new GridLayout(2, 2, 12, 12));
        identityPanel.setOpaque(false);
        identityPanel.add(createSectionLabel("Nome:"));
        identityPanel.add(styleTextField(nameField, 28));
        identityPanel.add(createSectionLabel("Idade:"));
        identityPanel.add(styleTextField(ageField, 28));
        leftPanel.add(identityPanel, BorderLayout.NORTH);

        // Exibe os pontos disponiveis acima das seis linhas de atributos.
        JPanel statsSection = new JPanel(new BorderLayout(0, 8));
        statsSection.setOpaque(false);
        pointsRemainingLabel.setFont(new Font("SansSerif", Font.BOLD, 29));
        pointsRemainingLabel.setForeground(new Color(190, 125, 0));
        statsSection.add(pointsRemainingLabel, BorderLayout.NORTH);

        JPanel statsPanel = new JPanel(new GridLayout(STATS.length, 1, 0, 2));
        statsPanel.setOpaque(false);
        for (int i = 0; i < STATS.length; i++) {
            statsPanel.add(createStatRow(i));
        }
        statsSection.add(statsPanel, BorderLayout.CENTER);
        leftPanel.add(statsSection, BorderLayout.CENTER);

        // Botao principal da ficha.
        JButton continueButton = new RoundedButton(
                "Prosseguir", new Color(255, 195, 55), 30);
        continueButton.setFont(new Font("SansSerif", Font.BOLD, 22));
        continueButton.setForeground(Color.BLACK);
        continueButton.setBorder(BorderFactory.createEmptyBorder(12, 30, 12, 30));
        continueButton.setPreferredSize(new Dimension(420, 68));
        continueButton.addActionListener(event -> continueCreation());

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        buttonPanel.setOpaque(false);
        buttonPanel.add(continueButton);
        leftPanel.add(buttonPanel, BorderLayout.SOUTH);

        // O painel fica reservado a direita, mas so mostra o cartao quando ha erros.
        detailsArea.setOpaque(false);
        detailsArea.add(detailsCard);
        detailsCard.setBackground(new Color(238, 238, 238));
        detailsCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.BLACK, 2),
                BorderFactory.createEmptyBorder(18, 20, 18, 20)));
        JLabel detailsTitle = new JLabel("Detalhes", SwingConstants.CENTER);
        detailsTitle.setFont(new Font("SansSerif", Font.BOLD, 32));
        detailsTitle.setForeground(new Color(170, 20, 20));
        detailsCard.add(detailsTitle, BorderLayout.NORTH);

        detailsText.setFont(new Font("SansSerif", Font.BOLD, 20));
        detailsText.setEditable(false);
        detailsText.setLineWrap(true);
        detailsText.setWrapStyleWord(true);
        detailsText.setOpaque(false);
        detailsCard.add(detailsText, BorderLayout.CENTER);
        detailsCard.setVisible(false);

        detailsArea.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                positionDetailsCard();
            }
        });

        content.add(leftPanel);
        content.add(detailsArea);
        frame.setContentPane(content);

        // Se a pessoa corrigir dados depois de tentar, a lista de erros se atualiza.
        addValidationListener(nameField);
        addValidationListener(ageField);
        updatePointControls();
        frame.setVisible(true);
    }

    // Cria um rotulo consistente para nome e idade.
    private JLabel createSectionLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", Font.BOLD, 34));
        return label;
    }

    // Define tamanho e fonte dos campos de texto.
    private JTextField styleTextField(JTextField field, int fontSize) {
        field.setFont(new Font("SansSerif", Font.PLAIN, fontSize));
        field.setPreferredSize(new Dimension(240, 48));
        return field;
    }

    // Cria o rotulo e os botoes de adicionar/remover de um atributo.
    private JPanel createStatRow(int index) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 1));
        row.setOpaque(false);
        row.setToolTipText(STAT_DESCRIPTIONS[index]);

        JLabel nameLabel = new JLabel(STATS[index] + ":");
        nameLabel.setFont(new Font("SansSerif", Font.BOLD, 30));
        nameLabel.setForeground(STAT_COLORS[index]);
        nameLabel.setToolTipText(STAT_DESCRIPTIONS[index]);
        ToolTipManager.sharedInstance().registerComponent(nameLabel);
        nameLabel.setPreferredSize(new Dimension(300, 47));
        statValueLabels[index] = new JLabel("0", SwingConstants.CENTER);
        statValueLabels[index].setFont(new Font("SansSerif", Font.BOLD, 25));
        statValueLabels[index].setForeground(STAT_COLORS[index]);
        statValueLabels[index].setPreferredSize(new Dimension(32, 40));
        statValueLabels[index].setToolTipText(STAT_DESCRIPTIONS[index]);
        ToolTipManager.sharedInstance().registerComponent(statValueLabels[index]);

        increaseButtons[index] = createStatButton("↑", new Color(35, 205, 95));
        increaseButtons[index].setToolTipText(STAT_DESCRIPTIONS[index]);
        ToolTipManager.sharedInstance().registerComponent(increaseButtons[index]);
        increaseButtons[index].addActionListener(event -> changeStat(index, 1));
        decreaseButtons[index] = createStatButton("↓", new Color(240, 50, 50));
        decreaseButtons[index].setToolTipText(STAT_DESCRIPTIONS[index]);
        ToolTipManager.sharedInstance().registerComponent(decreaseButtons[index]);
        decreaseButtons[index].addActionListener(event -> changeStat(index, -1));

        row.add(nameLabel);
        row.add(statValueLabels[index]);
        row.add(increaseButtons[index]);
        row.add(decreaseButtons[index]);
        return row;
    }

    // Estiliza uma seta de atributo com sua cor e tamanho.
    private JButton createStatButton(String text, Color color) {
        JButton button = new RoundedButton(text, color, 14);
        button.setFont(new Font("SansSerif", Font.BOLD, 20));
        button.setForeground(Color.BLACK);
        button.setPreferredSize(new Dimension(42, 40));
        return button;
    }

    // Altera um atributo e recalcula os pontos e os erros visiveis.
    private void changeStat(int index, int amount) {
        statValues[index] += amount;
        statValueLabels[index].setText(Integer.toString(statValues[index]));
        updatePointControls();
        refreshValidationDetails();
    }

    // Atualiza o total e desativa setas que ultrapassariam os limites permitidos.
    private void updatePointControls() {
        int pointsSpent = getPointsSpent();
        pointsRemainingLabel.setText("Pontos disponíveis: " + (TOTAL_POINTS - pointsSpent));

        for (int i = 0; i < STATS.length; i++) {
            decreaseButtons[i].setEnabled(statValues[i] > 0);
            increaseButtons[i].setEnabled(
                    pointsSpent < TOTAL_POINTS && statValues[i] < MAX_POINTS_PER_STAT);
        }
    }

    // Soma os valores dos atributos para saber quantos pontos ja foram gastos.
    private int getPointsSpent() {
        int pointsSpent = 0;
        for (int value : statValues) {
            pointsSpent += value;
        }
        return pointsSpent;
    }

    // Registra alteracoes nos campos e atualiza os erros depois da primeira tentativa.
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

    // Confere os campos e a distribuicao e mostra um resumo se tudo estiver correto.
    private void continueCreation() {
        validationRequested = true;
        List<String> errors = collectValidationErrors();
        updateValidationDetails(errors);
        if (!errors.isEmpty()) {
            // Cada tentativa repete o pulo; a animacao anterior e reiniciada no mesmo ponto.
            startDetailsJump();
            return;
        }

        String name = nameField.getText().trim();
        int age = Integer.parseInt(ageField.getText().trim());
        StringBuilder summary = new StringBuilder();
        summary.append("Personagem: ").append(name)
                .append("\nIdade: ").append(age).append("\n\nAtributos:\n");
        for (int i = 0; i < STATS.length; i++) {
            summary.append(STATS[i]).append(": ").append(statValues[i]).append('\n');
        }
        JOptionPane.showMessageDialog(null, summary.toString(), "Ficha criada",
                JOptionPane.INFORMATION_MESSAGE);
    }

    // Junta todos os problemas para que aparecam de uma vez no painel Detalhes.
    private List<String> collectValidationErrors() {
        List<String> errors = new ArrayList<>();
        if (nameField.getText().trim().isEmpty()) {
            errors.add("Preencha o nome do personagem.");
        }

        String ageText = ageField.getText().trim();
        if (ageText.isEmpty()) {
            errors.add("Preencha a idade do personagem.");
        } else {
            try {
                int age = Integer.parseInt(ageText);
                if (age < 20 || age > 50) {
                    errors.add("A idade deve estar entre 20 e 50 anos.");
                }
            } catch (NumberFormatException exception) {
                errors.add("A idade deve ser um número inteiro entre 20 e 50.");
            }
        }

        int pointsRemaining = TOTAL_POINTS - getPointsSpent();
        if (pointsRemaining > 0) {
            errors.add("Distribua os " + pointsRemaining + " ponto(s) restante(s).");
        }
        return errors;
    }

    // Mantem o painel de detalhes escondido ate a primeira tentativa de prosseguir.
    private void refreshValidationDetails() {
        if (validationRequested) {
            updateValidationDetails(collectValidationErrors());
        }
    }

    // Exibe apenas os erros existentes; o pulo e acionado pelo botao Prosseguir.
    private void updateValidationDetails(List<String> errors) {
        if (errors.isEmpty()) {
            detailsCard.setVisible(false);
            detailsVerticalOffset = 0;
            if (detailsAnimationTimer != null) {
                detailsAnimationTimer.stop();
            }
            detailsArea.revalidate();
            detailsArea.repaint();
            return;
        }

        StringBuilder message = new StringBuilder();
        for (String error : errors) {
            if (message.length() > 0) {
                message.append("\n\n");
            }
            message.append("• ").append(error);
        }
        detailsText.setText(message.toString());
        detailsCard.setVisible(true);
        positionDetailsCard();
        detailsArea.revalidate();
        detailsArea.repaint();
    }

    // Faz um pulo curto; reiniciar o timer impede que cliques repetidos acumulem deslocamento.
    private void startDetailsJump() {
        if (detailsAnimationTimer != null) {
            detailsAnimationTimer.stop();
        }
        detailsVerticalOffset = 0;
        positionDetailsCard();

        int[] offsets = {-7, 3, -1, 0};
        int[] step = {0};
        detailsAnimationTimer = new Timer(55, event -> {
            if (step[0] >= offsets.length) {
                ((Timer) event.getSource()).stop();
                return;
            }
            detailsVerticalOffset = offsets[step[0]++];
            positionDetailsCard();
        });
        detailsAnimationTimer.start();
    }

    // Botao customizado que pinta fundo e borda arredondados com antialiasing.
    private static class RoundedButton extends JButton {
        private final Color buttonColor;
        private final int cornerRadius;

        RoundedButton(String text, Color buttonColor, int cornerRadius) {
            super(text);
            this.buttonColor = buttonColor;
            this.cornerRadius = cornerRadius;
            setOpaque(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D graphics2D = (Graphics2D) graphics.create();
            graphics2D.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            Color fill = buttonColor;
            if (!isEnabled()) {
                fill = buttonColor.brighter();
            } else if (getModel().isRollover()) {
                fill = buttonColor.brighter();
            }

            int inset = 1;
            graphics2D.setColor(fill);
            graphics2D.fillRoundRect(
                    inset, inset, getWidth() - inset * 2, getHeight() - inset * 2,
                    cornerRadius, cornerRadius);
            graphics2D.setStroke(new BasicStroke(1.5f));
            graphics2D.setColor(buttonColor.darker());
            graphics2D.drawRoundRect(
                    inset, inset, getWidth() - inset * 2, getHeight() - inset * 2,
                    cornerRadius, cornerRadius);
            graphics2D.dispose();

            super.paintComponent(graphics);
        }
    }

    // Centraliza o cartao na area direita aplicando o deslocamento da animacao.
    private void positionDetailsCard() {
        int width = Math.min(420, Math.max(240, detailsArea.getWidth() - 60));
        int height = 250;
        int x = (detailsArea.getWidth() - width) / 2;
        int y = 95 + detailsVerticalOffset;
        detailsCard.setBounds(x, y, width, height);
    }

    // Pinta o fundo em degradê horizontal semelhante ao da imagem de referencia.
    private static class GradientPanel extends JPanel {
        GradientPanel(LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D graphics2D = (Graphics2D) graphics.create();
            graphics2D.setRenderingHint(
                    RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics2D.setPaint(new GradientPaint(
                    0, 0, new Color(250, 250, 250),
                    getWidth(), getHeight(), new Color(165, 165, 165)));
            graphics2D.fillRect(0, 0, getWidth(), getHeight());
            graphics2D.dispose();
        }
    }
}
