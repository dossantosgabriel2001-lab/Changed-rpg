import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.JTextComponent;

public final class MapEditor extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final Color BACKGROUND = new Color(16, 20, 18);
    private static final Color PANEL = new Color(27, 33, 30);
    private static final Color GREEN = new Color(132, 255, 164);
    private static final Color DIM_GREEN = new Color(78, 145, 96);
    private static final Color GRID = new Color(42, 57, 47);
    private static final Color FIELD = new Color(18, 24, 21);
    private static final Color BORDER = new Color(60, 91, 67);
    private static final Color TEXT = new Color(225, 238, 228);
    private static final Color MUTED = new Color(145, 174, 151);
    private static final List<ItemInfo> GAME_ITEMS = Collections.unmodifiableList(Arrays.asList(
            item("Laranjas", "Comida", "Recuperam energia ao serem consumidas."),
            item("Latinha de comida lacrada", "Comida", "Recupera energia e aumenta temporariamente a energia máxima."),
            item("Suco de laranja I", "Comida", "Suco preparado; o valor exato de energia é definido ao preparar."),
            item("Suco de laranja II", "Comida", "Suco preparado; o valor exato de energia é definido ao preparar."),
            item("Suco de laranja III", "Comida", "Suco preparado; o valor exato de energia é definido ao preparar."),
            item("Suco de laranja IV", "Comida", "Suco preparado; o valor exato de energia é definido ao preparar."),
            item("Suco de laranja V", "Comida", "Suco preparado; o valor exato de energia é definido ao preparar."),
            item("Suco de laranja VI", "Comida", "Suco preparado; o valor exato de energia é definido ao preparar."),
            item("Saco de algodão 500g", "Material", "Ao dormir, pode ser usado como travesseiro para recuperar energia adicional."),
            item("Livro de medicina", "Utilitário", "Pode aprimorar Medicina depois de ser lido."),
            item("Peso de academia", "Utilitário", "Permite treinar na base."),
            item("Cama de algodão", "Utilitário", "Melhora os benefícios de dormir na base."),
            item("Mini robô", "Utilitário", "Companheiro que pode auxiliar em combate."),
            item("Computador de laboratório", "Utilitário", "Permite acessar os arquivos do laboratório na base."),
            item("Computador", "Utilitário", "Computador reserva encontrado no armazém."),
            item("Cartão de acesso nível 2", "Utilitário", "Cartão de acesso para algumas áreas."),
            item("Recipiente", "Material", "Frasco vazio usado para preparar suco."),
            item("Papéis", "Material", "Folhas e anotações úteis em algumas receitas."),
            item("Papelão", "Material", "Material para improvisar proteções e estruturas."),
            item("Pedaços de papelão", "Material", "Pedaços usados em receitas e estruturas."),
            item("Cacos de plástico", "Material", "Fragmentos rígidos usados em receitas e ferramentas."),
            item("Pedaço de metal", "Material", "Fragmento metálico recuperado de uma criatura."),
            item("Placa de ferro", "Material", "Material resistente usado em receitas."),
            item("Pano limpo", "Material", "Pano usado em limpeza e preparo de desinfetante."),
            item("Pedaços de tecido", "Material", "Dois pedaços podem substituir um pano limpo."),
            item("Grampos de metal", "Material", "Podem ajudar a improvisar um lockpick."),
            item("Garrafa de álcool 200g", "Material", "Álcool de laboratório usado no preparo de desinfetante."),
            item("Avião de papel", "Combate", "Pode distrair um inimigo durante a luta."),
            item("Faca", "Arma", "Arma de combate."),
            item("Canivete", "Arma", "Arma de combate."),
            item("Chave de fenda", "Arma", "Ferramenta que também pode ser usada em combate."),
            item("Bastão de choque", "Arma", "Arma de combate."),
            item("Desinfetante", "Consumível", "Ajuda a reduzir a infecção."),
            item("Lockpick improvisado", "Ferramenta", "Pode tentar abrir portas ou caixas."),
            item("Armadura improvisada", "Equipamento", "Proteção que absorve dano e infecção."),
            item("Escudo de papelão", "Equipamento", "Bloqueia dano e infecção enquanto estiver íntegro."),
            item("Escudo aprimorado", "Equipamento", "Escudo reforçado com placas de ferro.")
    ));

    private Path gameMapFile;
    private Path currentFile;
    private MapLayout layout;
    private int selectedId = -1;
    private int selectedButtonId = -1;
    private boolean updatingFields;
    private String startupError = "";
    private final MapCanvas canvas = new MapCanvas();
    private final JTextField titleField = new JTextField();
    private final JTextArea textArea = new JTextArea(9, 20);
    private final JComboBox<MapLayout.Shape> shapeCombo = new JComboBox<>(MapLayout.Shape.values());
    private final JSpinner widthSpinner = new JSpinner(new SpinnerNumberModel(12.0, 3.0, 100.0, 1.0));
    private final JSpinner heightSpinner = new JSpinner(new SpinnerNumberModel(10.0, 3.0, 100.0, 1.0));
    private final JCheckBox visibleCheck = new JCheckBox("Mostrar no mapa do jogador");
    private final JLabel selectedLabel = new JLabel("Nenhuma sala selecionada");
    private final JLabel statusLabel = new JLabel(" ");
    private final JLabel pathLabel = new JLabel();
    private final JComboBox<MapLayout.Room> fromRoom = new JComboBox<>();
    private final JComboBox<MapLayout.Room> toRoom = new JComboBox<>();
    private final DefaultListModel<MapLayout.Connection> connectionModel = new DefaultListModel<>();
    private final JList<MapLayout.Connection> connectionList = new JList<>(connectionModel);
    private final JSpinner corridorWidthSpinner =
            new JSpinner(new SpinnerNumberModel(2.8, 0.5, 10.0, 0.5));
    private final DefaultListModel<MapLayout.RoomButton> buttonModel = new DefaultListModel<>();
    private final JList<MapLayout.RoomButton> buttonList = new JList<>(buttonModel);
    private final JTextField buttonLabelField = new JTextField();
    private final JComboBox<MapLayout.ButtonAction> buttonActionCombo =
            new JComboBox<>(MapLayout.ButtonAction.values());
    private final JComboBox<MapLayout.LootTable> buttonLootTable = new JComboBox<>();
    private final JTextArea buttonTextArea = new JTextArea(4, 20);
    private final JComboBox<MapLayout.Room> buttonTargetRoom = new JComboBox<>();
    private final JComboBox<String> buttonItemName = new JComboBox<>();
    private final JSpinner buttonItemQuantity =
            new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    private final JComboBox<MapLayout.InventoryOperation> buttonInventoryOperation =
            new JComboBox<>(MapLayout.InventoryOperation.values());
    private final JComboBox<MapLayout.EnemyType> buttonEnemyCombo =
            new JComboBox<>(MapLayout.EnemyType.values());
    private final JComboBox<String> buttonSkillCombo =
            new JComboBox<>(MapLayout.SKILLS.toArray(new String[0]));
    private final JSpinner buttonDifficultySpinner =
            new JSpinner(new SpinnerNumberModel(10, 1, 40, 1));
    private final JSpinner buttonChanceSpinner =
            new JSpinner(new SpinnerNumberModel(50, 0, 100, 1));
    private final JTextArea buttonFailureTextArea = new JTextArea(3, 20);
    private final JSpinner buttonMaxUses = new JSpinner(new SpinnerNumberModel(0, 0, 999, 1));
    private final JSpinner buttonEnergyCost = new JSpinner(new SpinnerNumberModel(0, 0, 999, 1));
    private final JComboBox<String> buttonRequiredItemName = new JComboBox<>();
    private final JSpinner buttonRequiredItemQuantity =
            new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    private final JComboBox<String> buttonRequiredSkillCombo = new JComboBox<>();
    private final JSpinner buttonRequiredSkillValue =
            new JSpinner(new SpinnerNumberModel(1, 1, 40, 1));
    private final JComboBox<MapLayout.CampaignProgressRequirement> buttonRequiredProgress =
            new JComboBox<>(MapLayout.CampaignProgressRequirement.values());
    private final JSpinner buttonHpEffect = new JSpinner(new SpinnerNumberModel(0, -999, 999, 1));
    private final JSpinner buttonEnergyEffect =
            new JSpinner(new SpinnerNumberModel(0, -999, 999, 1));
    private final JSpinner buttonInfectionEffect =
            new JSpinner(new SpinnerNumberModel(0, -999, 999, 1));
    private final JSpinner buttonDaysEffect = new JSpinner(new SpinnerNumberModel(0, 0, 365, 1));
    private final DefaultListModel<ItemInfo> itemCatalogModel = new DefaultListModel<>();
    private final JList<ItemInfo> itemCatalogList = new JList<>(itemCatalogModel);
    private final JTextArea itemDetailsArea = new JTextArea(4, 20);
    private final DefaultListModel<MapLayout.LootTable> lootTableModel = new DefaultListModel<>();
    private final JList<MapLayout.LootTable> lootTableList = new JList<>(lootTableModel);
    private final DefaultListModel<MapLayout.LootEntry> lootEntryModel = new DefaultListModel<>();
    private final JList<MapLayout.LootEntry> lootEntryList = new JList<>(lootEntryModel);
    private final JLabel lootTableDetails = new JLabel("Selecione uma tabela de loot.");
    private final DefaultListModel<MapLayout.CampaignButtonDefinition> campaignButtonModel =
            new DefaultListModel<>();
    private final JList<MapLayout.CampaignButtonDefinition> campaignButtonList =
            new JList<>(campaignButtonModel);
    private final JTextField campaignButtonLabelField = new JTextField();
    private final JTextArea campaignButtonDescriptionArea = new JTextArea(4, 20);
    private final JCheckBox campaignButtonVisibleCheck = new JCheckBox("Exibir esta opção no jogo");
    private String selectedCampaignButtonId;

    private static ItemInfo item(String name, String category, String description) {
        return new ItemInfo(name, category, description);
    }

    private static final class ItemInfo {
        final String name;
        final String category;
        final String description;

        ItemInfo(String name, String category, String description) {
            this.name = name;
            this.category = category;
            this.description = description;
        }

        @Override public String toString() { return name + "  ·  " + category; }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MapEditor().setVisible(true));
    }

    private MapEditor() {
        super("Changed RPG - Editor de mapa");
        gameMapFile = MapLayout.findGameMapFile();
        currentFile = gameMapFile;
        Path initialMapFile = gameMapFile;
        Path workspaceMapFile = Paths.get(System.getProperty("user.dir", "."))
                .toAbsolutePath().normalize().resolve("save").resolve(MapLayout.FILE_NAME);
        boolean foundWorkspaceMap = !workspaceMapFile.equals(gameMapFile)
                && !Files.isRegularFile(gameMapFile) && Files.isRegularFile(workspaceMapFile);
        if (foundWorkspaceMap) {
            initialMapFile = workspaceMapFile;
            currentFile = workspaceMapFile;
        }
        try {
            layout = Files.isRegularFile(initialMapFile)
                    ? MapLayout.read(initialMapFile) : MapLayout.defaultMap();
            if (foundWorkspaceMap) {
                statusLabel.setText("Mapa antigo encontrado em " + workspaceMapFile
                        + "; use SALVAR NO JOGO para aplicá-lo.");
            } else if (!Files.isRegularFile(initialMapFile)) {
                statusLabel.setText("Mapa padrão carregado; use SALVAR NO JOGO para aplicá-lo.");
            } else {
                statusLabel.setText("Mapa carregado do arquivo do jogo.");
            }
        } catch (IOException | IllegalArgumentException exception) {
            layout = MapLayout.defaultMap();
            startupError = "Não foi possível carregar " + initialMapFile + ":\n"
                    + exception.getMessage() + "\nO mapa padrão foi aberto; o arquivo original não foi alterado.";
            statusLabel.setText("Falha ao carregar o mapa; o original foi preservado.");
        }

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(950, 600));
        setSize(1220, 760);
        setLocationRelativeTo(null);
        getContentPane().setBackground(BACKGROUND);
        getContentPane().setLayout(new BorderLayout(8, 8));
        ((JPanel) getContentPane()).setBorder(BorderFactory.createEmptyBorder(10, 10, 8, 10));

        add(createToolbar(), BorderLayout.NORTH);
        add(createWorkspace(), BorderLayout.CENTER);
        add(createFooter(), BorderLayout.SOUTH);
        applyEditorTheme(getContentPane());
        statusLabel.setForeground(GREEN);
        pathLabel.setForeground(MUTED);
        installFieldListeners();
        refreshAll();
        if (!startupError.isEmpty()) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, startupError,
                    "Erro ao abrir o mapa", JOptionPane.ERROR_MESSAGE));
        }
    }

    private JPanel createToolbar() {
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        toolbar.setOpaque(false);
        JLabel heading = new JLabel("MAPA  /  EDITOR");
        heading.setForeground(GREEN);
        heading.setFont(new Font(Font.MONOSPACED, Font.BOLD, 14));
        toolbar.add(heading);
        JButton add = button("+ NOVA SALA");
        add.addActionListener(event -> addRoom());
        JButton delete = button("APAGAR SALA");
        delete.addActionListener(event -> deleteSelectedRoom());
        JButton open = button("ABRIR JSON...");
        open.addActionListener(event -> openMap());
        JButton save = button("SALVAR ARQUIVO...");
        save.addActionListener(event -> saveAs());
        JButton apply = button("SALVAR NO JOGO");
        apply.addActionListener(event -> saveToGame());
        JButton chooseGame = button("LOCALIZAR JOGO...");
        chooseGame.addActionListener(event -> chooseGameFolder());
        toolbar.add(add);
        toolbar.add(delete);
        toolbar.add(open);
        toolbar.add(save);
        toolbar.add(apply);
        toolbar.add(chooseGame);
        return toolbar;
    }

    private JSplitPane createWorkspace() {
        JScrollPane mapScroll = new JScrollPane(canvas);
        mapScroll.getViewport().setBackground(BACKGROUND);
        mapScroll.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(BORDER), "MAPA VISUAL  ·  GRADE DE 1 M"));
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, mapScroll, createInspector());
        split.setResizeWeight(0.72);
        split.setDividerLocation(810);
        split.setBorder(null);
        split.setOpaque(false);
        return split;
    }

    private JPanel createInspector() {
        JPanel inspector = new JPanel(new BorderLayout(8, 8));
        inspector.setBackground(PANEL);
        inspector.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DIM_GREEN),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));
        JPanel roomPanel = new JPanel(new BorderLayout(6, 8));
        roomPanel.setOpaque(true);
        roomPanel.setBackground(PANEL);
        roomPanel.add(selectedLabel, BorderLayout.NORTH);
        selectedLabel.setForeground(GREEN);
        selectedLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        JPanel fields = new JPanel(new GridLayout(0, 1, 4, 4));
        fields.setOpaque(false);
        fields.add(new JLabel("Título / rótulo"));
        fields.add(titleField);
        fields.add(new JLabel("Formato"));
        fields.add(shapeCombo);
        JPanel dimensions = new JPanel(new GridLayout(0, 2, 4, 4));
        dimensions.setOpaque(false);
        dimensions.add(new JLabel("Largura (m)"));
        dimensions.add(widthSpinner);
        dimensions.add(new JLabel("Altura (m)"));
        dimensions.add(heightSpinner);
        fields.add(dimensions);
        fields.add(new JLabel("Texto da sala"));
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        JScrollPane textScroll = new JScrollPane(textArea);
        textScroll.setPreferredSize(new Dimension(270, 180));
        fields.add(textScroll);
        fields.add(visibleCheck);
        roomPanel.add(fields, BorderLayout.CENTER);
        JPanel connections = createConnectionPanel();
        JPanel buttons = createButtonPanel();
        JPanel campaignButtons = createCampaignButtonPanel();
        JPanel items = createItemsPanel();
        JPanel loot = createLootPanel();
        javax.swing.JTabbedPane tabs = new javax.swing.JTabbedPane();
        tabs.addTab("Sala", roomPanel);
        tabs.addTab("Conexões", connections);
        tabs.addTab("Botões", buttons);
        tabs.addTab("Ações do jogo", campaignButtons);
        tabs.addTab("Itens", items);
        tabs.addTab("Loot", loot);
        inspector.add(tabs, BorderLayout.CENTER);
        return inspector;
    }

    private JPanel createConnectionPanel() {
        JPanel panel = new JPanel(new BorderLayout(6, 8));
        panel.setOpaque(true);
        panel.setBackground(PANEL);
        JPanel addPanel = new JPanel(new GridLayout(0, 1, 4, 4));
        addPanel.setOpaque(false);
        addPanel.add(new JLabel("Conectar sala"));
        addPanel.add(fromRoom);
        addPanel.add(new JLabel("com"));
        addPanel.add(toRoom);
        JButton connect = button("CRIAR CONEXÃO");
        connect.addActionListener(event -> addConnection());
        addPanel.add(connect);
        panel.add(addPanel, BorderLayout.NORTH);
        connectionList.setBackground(PANEL);
        connectionList.setForeground(GREEN);
        connectionList.setSelectionBackground(new Color(50, 90, 60));
        panel.add(new JScrollPane(connectionList), BorderLayout.CENTER);
        JPanel controls = new JPanel(new GridLayout(0, 1, 4, 4));
        controls.setOpaque(false);
        controls.add(new JLabel("Grossura do corredor (m)"));
        controls.add(corridorWidthSpinner);
        JButton remove = button("REMOVER CONEXÃO");
        remove.addActionListener(event -> removeConnection());
        controls.add(remove);
        panel.add(controls, BorderLayout.SOUTH);
        connectionList.addListSelectionListener(event -> updateSelectedConnectionFields());
        corridorWidthSpinner.addChangeListener(event -> updateConnectionWidth());
        return panel;
    }

    private JPanel createCampaignButtonPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setOpaque(true);
        panel.setBackground(PANEL);
        JLabel heading = new JLabel("OPÇÕES ORIGINAIS DA CAMPANHA");
        heading.setForeground(GREEN);
        heading.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
        panel.add(heading, BorderLayout.NORTH);
        campaignButtonList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        campaignButtonList.setBackground(FIELD);
        campaignButtonList.setForeground(TEXT);
        campaignButtonList.setSelectionBackground(new Color(42, 83, 54));
        campaignButtonList.setSelectionForeground(GREEN);
        campaignButtonList.setFixedCellHeight(28);
        panel.add(new JScrollPane(campaignButtonList), BorderLayout.CENTER);

        JPanel fields = new JPanel();
        fields.setLayout(new javax.swing.BoxLayout(fields, javax.swing.BoxLayout.Y_AXIS));
        fields.setOpaque(true);
        fields.setBackground(PANEL);
        fields.add(new JLabel("Rótulo exibido no jogo"));
        fields.add(campaignButtonLabelField);
        fields.add(javax.swing.Box.createVerticalStrut(6));
        fields.add(campaignButtonVisibleCheck);
        fields.add(javax.swing.Box.createVerticalStrut(6));
        fields.add(new JLabel("Narrativa original da ação (edite para substituir)"));
        campaignButtonDescriptionArea.setLineWrap(true);
        campaignButtonDescriptionArea.setWrapStyleWord(true);
        JScrollPane descriptionScroll = new JScrollPane(campaignButtonDescriptionArea);
        descriptionScroll.setPreferredSize(new Dimension(270, 90));
        descriptionScroll.setMinimumSize(new Dimension(0, 75));
        fields.add(descriptionScroll);
        fields.add(javax.swing.Box.createVerticalStrut(6));
        JButton restoreDescription = button("RESTAURAR NARRATIVA ORIGINAL");
        restoreDescription.addActionListener(event -> {
            MapLayout.CampaignButtonDefinition selected = campaignButtonList.getSelectedValue();
            if (selected != null) {
                campaignButtonDescriptionArea.setText(selected.defaultDescription);
            }
        });
        fields.add(restoreDescription);
        JTextArea help = new JTextArea(
                "O campo mostra uma referência da narrativa; algumas variam conforme o resultado. "
                + "Editar substitui o texto da cena, mas custos, rolagens, itens e resultados "
                + "continuam no histórico. Restaurar mantém a narrativa dinâmica original.");
        help.setRows(2);
        help.setEditable(false);
        help.setFocusable(false);
        help.setLineWrap(true);
        help.setWrapStyleWord(true);
        help.setOpaque(true);
        help.setBackground(FIELD);
        help.setForeground(TEXT);
        help.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(7, 8, 7, 8)));
        fields.add(help);
        panel.add(fields, BorderLayout.SOUTH);

        campaignButtonList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) loadSelectedCampaignButtonFields();
        });
        campaignButtonLabelField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { updateCampaignButtonFields(); }
            @Override public void removeUpdate(DocumentEvent event) { updateCampaignButtonFields(); }
            @Override public void changedUpdate(DocumentEvent event) { updateCampaignButtonFields(); }
        });
        campaignButtonDescriptionArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { updateCampaignButtonFields(); }
            @Override public void removeUpdate(DocumentEvent event) { updateCampaignButtonFields(); }
            @Override public void changedUpdate(DocumentEvent event) { updateCampaignButtonFields(); }
        });
        campaignButtonVisibleCheck.addActionListener(event -> updateCampaignButtonFields());
        return panel;
    }

    private JPanel createButtonPanel() {
        JPanel panel = new JPanel(new BorderLayout(6, 8));
        panel.setOpaque(true);
        panel.setBackground(PANEL);
        JPanel listControls = new JPanel(new GridLayout(1, 2, 4, 4));
        listControls.setOpaque(false);
        JButton add = button("NOVO BOTÃO");
        add.addActionListener(event -> addRoomButton());
        JButton remove = button("APAGAR BOTÃO");
        remove.addActionListener(event -> removeRoomButton());
        listControls.add(add);
        listControls.add(remove);
        panel.add(listControls, BorderLayout.NORTH);
        buttonList.setBackground(PANEL);
        buttonList.setForeground(GREEN);
        buttonList.setSelectionBackground(new Color(50, 90, 60));
        panel.add(new JScrollPane(buttonList), BorderLayout.CENTER);

        JPanel fields = new JPanel(new GridLayout(0, 2, 4, 4));
        fields.setOpaque(false);
        fields.add(new JLabel("Texto do botão"));
        fields.add(buttonLabelField);
        fields.add(new JLabel("Ação"));
        fields.add(buttonActionCombo);
        fields.add(new JLabel("Tabela de loot"));
        fields.add(buttonLootTable);
        fields.add(new JLabel("Destino conectado"));
        fields.add(buttonTargetRoom);
        fields.add(new JLabel("Item"));
        buttonItemName.setEditable(true);
        buttonItemName.setMaximumRowCount(12);
        for (ItemInfo item : GAME_ITEMS) buttonItemName.addItem(item.name);
        fields.add(buttonItemName);
        fields.add(new JLabel("Operação"));
        fields.add(buttonInventoryOperation);
        fields.add(new JLabel("Quantidade"));
        fields.add(buttonItemQuantity);
        fields.add(new JLabel("Inimigo"));
        fields.add(buttonEnemyCombo);
        fields.add(new JLabel("Perícia do teste"));
        fields.add(buttonSkillCombo);
        fields.add(new JLabel("Dificuldade (CD)"));
        fields.add(buttonDifficultySpinner);
        fields.add(new JLabel("Chance de sucesso (%)"));
        fields.add(buttonChanceSpinner);
        fields.add(new JLabel("Usos máximos (0 = ilimitado / herdar no loot)"));
        fields.add(buttonMaxUses);
        fields.add(new JLabel("Narrativa ao ativar / sucesso"));
        buttonTextArea.setLineWrap(true);
        buttonTextArea.setWrapStyleWord(true);
        fields.add(new JScrollPane(buttonTextArea));
        fields.add(new JLabel("Texto em caso de falha (teste ou item faltante)"));
        buttonFailureTextArea.setLineWrap(true);
        buttonFailureTextArea.setWrapStyleWord(true);
        buttonFailureTextArea.setToolTipText(
                "Em movimentos, aparece se faltar o item obrigatório; em testes, se falhar.");
        fields.add(new JScrollPane(buttonFailureTextArea));
        fields.add(new JLabel("Custo de energia (0 = usar custo da tabela no loot)"));
        fields.add(buttonEnergyCost);
        fields.add(new JLabel("Item obrigatório"));
        buttonRequiredItemName.setEditable(true);
        buttonRequiredItemName.addItem("");
        buttonRequiredItemName.setToolTipText(
                "A ação exige este item no inventário; o item não é consumido.");
        for (ItemInfo item : GAME_ITEMS) buttonRequiredItemName.addItem(item.name);
        fields.add(buttonRequiredItemName);
        fields.add(new JLabel("Quantidade do item obrigatório"));
        fields.add(buttonRequiredItemQuantity);
        fields.add(new JLabel("Perícia mínima (Nenhuma = sem requisito)"));
        buttonRequiredSkillCombo.addItem("Nenhuma");
        for (String skill : MapLayout.SKILLS) buttonRequiredSkillCombo.addItem(skill);
        fields.add(buttonRequiredSkillCombo);
        fields.add(new JLabel("Valor mínimo da perícia"));
        fields.add(buttonRequiredSkillValue);
        fields.add(new JLabel("Progresso da campanha exigido"));
        fields.add(buttonRequiredProgress);
        fields.add(new JLabel("Efeito de HP (+cura / -dano)"));
        fields.add(buttonHpEffect);
        fields.add(new JLabel("Efeito de energia (+recupera / -gasta)"));
        fields.add(buttonEnergyEffect);
        fields.add(new JLabel("Efeito de infecção (+aumenta / -reduz)"));
        fields.add(buttonInfectionEffect);
        fields.add(new JLabel("Dias avançados após sucesso"));
        fields.add(buttonDaysEffect);
        JScrollPane fieldScroll = new JScrollPane(fields);
        fieldScroll.setPreferredSize(new Dimension(280, 350));
        panel.add(fieldScroll, BorderLayout.SOUTH);

        buttonList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) loadSelectedButtonFields();
        });
        buttonLabelField.getDocument().addDocumentListener(buttonFieldListener());
        buttonTextArea.getDocument().addDocumentListener(buttonFieldListener());
        buttonFailureTextArea.getDocument().addDocumentListener(buttonFieldListener());
        JTextField itemEditor = (JTextField) buttonItemName.getEditor().getEditorComponent();
        itemEditor.getDocument().addDocumentListener(buttonFieldListener());
        JTextField requiredItemEditor =
                (JTextField) buttonRequiredItemName.getEditor().getEditorComponent();
        requiredItemEditor.getDocument().addDocumentListener(buttonFieldListener());
        buttonActionCombo.addActionListener(event -> updateSelectedButtonFields());
        buttonLootTable.addActionListener(event -> updateSelectedButtonFields());
        buttonTargetRoom.addActionListener(event -> updateSelectedButtonFields());
        buttonItemQuantity.addChangeListener(event -> updateSelectedButtonFields());
        buttonInventoryOperation.addActionListener(event -> updateSelectedButtonFields());
        buttonEnemyCombo.addActionListener(event -> updateSelectedButtonFields());
        buttonSkillCombo.addActionListener(event -> updateSelectedButtonFields());
        buttonDifficultySpinner.addChangeListener(event -> updateSelectedButtonFields());
        buttonChanceSpinner.addChangeListener(event -> updateSelectedButtonFields());
        buttonMaxUses.addChangeListener(event -> updateSelectedButtonFields());
        buttonEnergyCost.addChangeListener(event -> updateSelectedButtonFields());
        buttonRequiredItemName.addActionListener(event -> updateSelectedButtonFields());
        buttonRequiredItemQuantity.addChangeListener(event -> updateSelectedButtonFields());
        buttonRequiredSkillCombo.addActionListener(event -> updateSelectedButtonFields());
        buttonRequiredSkillValue.addChangeListener(event -> updateSelectedButtonFields());
        buttonRequiredProgress.addActionListener(event -> updateSelectedButtonFields());
        buttonHpEffect.addChangeListener(event -> updateSelectedButtonFields());
        buttonEnergyEffect.addChangeListener(event -> updateSelectedButtonFields());
        buttonInfectionEffect.addChangeListener(event -> updateSelectedButtonFields());
        buttonDaysEffect.addChangeListener(event -> updateSelectedButtonFields());
        return panel;
    }

    private JPanel createItemsPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setOpaque(true);
        panel.setBackground(PANEL);
        JLabel heading = new JLabel("CATÁLOGO DE ITENS DO JOGO");
        heading.setForeground(GREEN);
        heading.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
        panel.add(heading, BorderLayout.NORTH);

        for (ItemInfo item : GAME_ITEMS) itemCatalogModel.addElement(item);
        itemCatalogList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        itemCatalogList.setBackground(FIELD);
        itemCatalogList.setForeground(TEXT);
        itemCatalogList.setSelectionBackground(new Color(42, 83, 54));
        itemCatalogList.setSelectionForeground(GREEN);
        itemCatalogList.setFixedCellHeight(28);
        JScrollPane listScroll = new JScrollPane(itemCatalogList);
        listScroll.setBorder(BorderFactory.createLineBorder(BORDER));
        panel.add(listScroll, BorderLayout.CENTER);

        JPanel details = new JPanel(new BorderLayout(6, 6));
        details.setOpaque(false);
        itemDetailsArea.setEditable(false);
        itemDetailsArea.setLineWrap(true);
        itemDetailsArea.setWrapStyleWord(true);
        itemDetailsArea.setOpaque(true);
        itemDetailsArea.setBackground(FIELD);
        itemDetailsArea.setForeground(TEXT);
        itemDetailsArea.setBorder(BorderFactory.createEmptyBorder(8, 9, 8, 9));
        details.add(new JScrollPane(itemDetailsArea), BorderLayout.CENTER);
        JButton useItem = button("USAR NO BOTÃO SELECIONADO");
        useItem.addActionListener(event -> applyCatalogItemToButton());
        details.add(useItem, BorderLayout.SOUTH);
        panel.add(details, BorderLayout.SOUTH);

        itemCatalogList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                ItemInfo selected = itemCatalogList.getSelectedValue();
                itemDetailsArea.setText(selected == null ? "" : selected.description);
            }
        });
        return panel;
    }

    private JPanel createLootPanel() {
        JPanel panel = new JPanel(new BorderLayout(6, 8));
        panel.setOpaque(true);
        panel.setBackground(PANEL);
        JPanel tables = new JPanel(new BorderLayout(4, 4));
        tables.setOpaque(false);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        controls.setOpaque(false);
        JButton addTable = button("NOVA TABELA");
        addTable.addActionListener(event -> addLootTable());
        JButton removeTable = button("APAGAR TABELA");
        removeTable.addActionListener(event -> removeLootTable());
        JButton settings = button("CONFIGURAR");
        settings.addActionListener(event -> editLootTableSettings());
        controls.add(addTable);
        controls.add(removeTable);
        controls.add(settings);
        tables.add(controls, BorderLayout.NORTH);
        lootTableList.setBackground(FIELD);
        lootTableList.setForeground(GREEN);
        lootTableList.setSelectionBackground(new Color(50, 90, 60));
        lootTableList.setVisibleRowCount(4);
        tables.add(new JScrollPane(lootTableList), BorderLayout.CENTER);
        lootTableDetails.setForeground(MUTED);
        tables.add(lootTableDetails, BorderLayout.SOUTH);
        panel.add(tables, BorderLayout.NORTH);

        JPanel entries = new JPanel(new BorderLayout(4, 4));
        entries.setOpaque(false);
        JLabel heading = new JLabel("ITENS, RARIDADES E QUANTIDADES");
        heading.setForeground(GREEN);
        entries.add(heading, BorderLayout.NORTH);
        lootEntryList.setBackground(FIELD);
        lootEntryList.setForeground(TEXT);
        lootEntryList.setSelectionBackground(new Color(50, 90, 60));
        entries.add(new JScrollPane(lootEntryList), BorderLayout.CENTER);
        JPanel entryControls = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        entryControls.setOpaque(false);
        JButton addEntry = button("ADICIONAR ITEM");
        addEntry.addActionListener(event -> editLootEntry(null));
        JButton editEntry = button("EDITAR ITEM");
        editEntry.addActionListener(event -> editLootEntry(lootEntryList.getSelectedValue()));
        JButton removeEntry = button("REMOVER ITEM");
        removeEntry.addActionListener(event -> removeLootEntry());
        entryControls.add(addEntry);
        entryControls.add(editEntry);
        entryControls.add(removeEntry);
        entries.add(entryControls, BorderLayout.SOUTH);
        panel.add(entries, BorderLayout.CENTER);

        lootTableList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                refreshLootEntries();
                updateLootTableDetails();
            }
        });
        lootEntryList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                editEntry.setEnabled(lootEntryList.getSelectedValue() != null);
                removeEntry.setEnabled(lootEntryList.getSelectedValue() != null);
            }
        });
        return panel;
    }

    private void addLootTable() {
        String name = JOptionPane.showInputDialog(this,
                "Nome da nova tabela de loot:", "Nova tabela", JOptionPane.PLAIN_MESSAGE);
        if (name == null) return;
        name = name.trim();
        if (name.isEmpty() || name.length() > 80) {
            showError("Informe um nome com até 80 caracteres.");
            return;
        }
        int suffix = 1;
        String id;
        do {
            id = "custom_loot_" + suffix++;
        } while (layout.lootTables.containsKey(id));
        MapLayout.LootTable table = new MapLayout.LootTable(id, name);
        layout.lootTables.put(id, table);
        refreshLootEditors(table);
        lootTableList.setSelectedValue(table, true);
        statusLabel.setText("Tabela criada. Adicione itens e configure custos, teste e limite de usos.");
    }

    private void removeLootTable() {
        MapLayout.LootTable table = lootTableList.getSelectedValue();
        if (table == null) return;
        if (!table.id.startsWith("custom_loot_")) {
            showError("As tabelas das caixas originais são protegidas; você pode editar seus itens e regras.");
            return;
        }
        for (MapLayout.Room room : layout.rooms) {
            for (MapLayout.RoomButton button : room.buttons) {
                if (button.action == MapLayout.ButtonAction.LOOT
                        && table.id.equals(button.lootTableId)) {
                    showError("Esta tabela está sendo usada pelo botão \"" + button.label
                            + "\" da sala #" + room.id + ". Reatribua o botão antes de removê-la.");
                    return;
                }
            }
        }
        layout.lootTables.remove(table.id);
        refreshLootEditors(null);
        statusLabel.setText("Tabela de loot removida.");
    }

    private void editLootTableSettings() {
        MapLayout.LootTable table = lootTableList.getSelectedValue();
        if (table == null) {
            showError("Selecione uma tabela de loot primeiro.");
            return;
        }
        JTextField name = new JTextField(table.name);
        JSpinner energy = new JSpinner(new SpinnerNumberModel(table.energyCost, 0, 999, 1));
        JSpinner repeatEnergy = new JSpinner(
                new SpinnerNumberModel(table.repeatEnergyCost, 0, 999, 1));
        JSpinner alternateEnergy = new JSpinner(
                new SpinnerNumberModel(table.alternateEnergyCost, 0, 999, 1));
        JSpinner maxUses = new JSpinner(new SpinnerNumberModel(table.maxUses, 0, 999, 1));
        JSpinner maxItems = new JSpinner(new SpinnerNumberModel(table.maxItems, 1, 20, 1));
        JSpinner draws = new JSpinner(new SpinnerNumberModel(table.drawsPerUse, 1, 20, 1));
        JSpinner difficulty = new JSpinner(new SpinnerNumberModel(table.testDifficulty, 0, 40, 1));
        JSpinner alternateDifficulty =
                new JSpinner(new SpinnerNumberModel(table.alternateTestDifficulty, 0, 40, 1));
        JComboBox<String> testSkill = new JComboBox<>();
        testSkill.addItem("Nenhuma");
        for (String skill : MapLayout.SKILLS) testSkill.addItem(skill);
        testSkill.setSelectedItem(table.testSkillName.isEmpty() ? "Nenhuma" : table.testSkillName);
        JCheckBox duplicates = new JCheckBox("Permitir repetir o mesmo item", table.allowDuplicates);
        JPanel fields = new JPanel(new GridLayout(0, 2, 5, 5));
        fields.add(new JLabel("Nome"));
        fields.add(name);
        fields.add(new JLabel("Custo de energia"));
        fields.add(energy);
        fields.add(new JLabel("Custo nas buscas seguintes"));
        fields.add(repeatEnergy);
        fields.add(new JLabel("Custo alternativo (ex.: lockpick)"));
        fields.add(alternateEnergy);
        fields.add(new JLabel("Usos máximos (0 = ilimitado)"));
        fields.add(maxUses);
        fields.add(new JLabel("Máximo de tipos por busca"));
        fields.add(maxItems);
        fields.add(new JLabel("Itens sorteados por botão"));
        fields.add(draws);
        fields.add(new JLabel("Perícia do teste (Nenhuma = sem teste)"));
        fields.add(testSkill);
        fields.add(new JLabel("Dificuldade principal"));
        fields.add(difficulty);
        fields.add(new JLabel("Dificuldade alternativa"));
        fields.add(alternateDifficulty);
        fields.add(new JLabel("Itens duplicados"));
        fields.add(duplicates);

        String[] tierLabels = {"Incomum", "Raro", "Muito raro", "Lendário"};
        int[] minimumScores = {table.uncommonMinScore, table.rareMinScore,
                table.veryRareMinScore, table.legendaryMinScore};
        int[] chances = {table.uncommonChance, table.rareChance,
                table.veryRareChance, table.legendaryChance};
        JSpinner[] scoreFields = new JSpinner[tierLabels.length];
        JSpinner[] chanceFields = new JSpinner[tierLabels.length];
        for (int index = 0; index < tierLabels.length; index++) {
            scoreFields[index] = new JSpinner(
                    new SpinnerNumberModel(minimumScores[index], 0, 100, 1));
            chanceFields[index] = new JSpinner(
                    new SpinnerNumberModel(chances[index], 0, 100, 1));
            fields.add(new JLabel(tierLabels[index] + " a partir da pontuação"));
            fields.add(scoreFields[index]);
            fields.add(new JLabel("Chance " + tierLabels[index] + " (%)"));
            fields.add(chanceFields[index]);
        }
        JScrollPane scroll = new JScrollPane(fields);
        scroll.setPreferredSize(new Dimension(380, 420));
        if (JOptionPane.showConfirmDialog(this, scroll, "Configurar tabela de loot",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        String editedName = name.getText().trim();
        if (editedName.isEmpty() || editedName.length() > 80) {
            showError("O nome precisa ter entre 1 e 80 caracteres.");
            return;
        }
        String editedSkill = "Nenhuma".equals(testSkill.getSelectedItem())
                ? "" : (String) testSkill.getSelectedItem();
        int editedDifficulty = ((Number) difficulty.getValue()).intValue();
        if (!editedSkill.isEmpty() && editedDifficulty == 0) {
            showError("Um teste com perícia precisa ter dificuldade entre 1 e 40.");
            return;
        }
        table.name = editedName;
        table.energyCost = ((Number) energy.getValue()).intValue();
        table.repeatEnergyCost = ((Number) repeatEnergy.getValue()).intValue();
        table.alternateEnergyCost = ((Number) alternateEnergy.getValue()).intValue();
        table.maxUses = ((Number) maxUses.getValue()).intValue();
        table.maxItems = ((Number) maxItems.getValue()).intValue();
        table.drawsPerUse = ((Number) draws.getValue()).intValue();
        table.testSkillName = editedSkill;
        table.testDifficulty = editedDifficulty;
        table.alternateTestDifficulty =
                ((Number) alternateDifficulty.getValue()).intValue();
        table.allowDuplicates = duplicates.isSelected();
        table.uncommonMinScore = ((Number) scoreFields[0].getValue()).intValue();
        table.rareMinScore = ((Number) scoreFields[1].getValue()).intValue();
        table.veryRareMinScore = ((Number) scoreFields[2].getValue()).intValue();
        table.legendaryMinScore = ((Number) scoreFields[3].getValue()).intValue();
        table.uncommonChance = ((Number) chanceFields[0].getValue()).intValue();
        table.rareChance = ((Number) chanceFields[1].getValue()).intValue();
        table.veryRareChance = ((Number) chanceFields[2].getValue()).intValue();
        table.legendaryChance = ((Number) chanceFields[3].getValue()).intValue();
        lootTableList.repaint();
        updateLootTableDetails();
        statusLabel.setText("Configuração da tabela atualizada.");
    }

    private void editLootEntry(MapLayout.LootEntry existing) {
        MapLayout.LootTable table = lootTableList.getSelectedValue();
        if (table == null) {
            showError("Selecione uma tabela de loot primeiro.");
            return;
        }
        JTextField itemName = new JTextField(existing == null ? "" : existing.itemName);
        JComboBox<MapLayout.LootRarity> rarity =
                new JComboBox<>(MapLayout.LootRarity.values());
        rarity.setSelectedItem(existing == null
                ? MapLayout.LootRarity.COMMON : existing.rarity);
        JSpinner weight = new JSpinner(new SpinnerNumberModel(
                existing == null ? 1 : existing.weight, 1, 100, 1));
        JSpinner minAmount = new JSpinner(new SpinnerNumberModel(
                existing == null ? 1 : existing.minAmount, 1, 999999, 1));
        JSpinner maxAmount = new JSpinner(new SpinnerNumberModel(
                existing == null ? 1 : existing.maxAmount, 1, 999999, 1));
        JPanel fields = new JPanel(new GridLayout(0, 2, 5, 5));
        fields.add(new JLabel("Nome do item"));
        fields.add(itemName);
        fields.add(new JLabel("Raridade"));
        fields.add(rarity);
        fields.add(new JLabel("Peso relativo"));
        fields.add(weight);
        fields.add(new JLabel("Quantidade mínima"));
        fields.add(minAmount);
        fields.add(new JLabel("Quantidade máxima"));
        fields.add(maxAmount);
        if (JOptionPane.showConfirmDialog(this, fields, "Item da tabela de loot",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        String name = itemName.getText().trim();
        int minimum = ((Number) minAmount.getValue()).intValue();
        int maximum = ((Number) maxAmount.getValue()).intValue();
        if (name.isEmpty() || name.length() > 80 || maximum < minimum) {
            showError("Informe um nome de item válido e uma quantidade máxima maior ou igual à mínima.");
            return;
        }
        if (existing == null) {
            existing = new MapLayout.LootEntry(name,
                    (MapLayout.LootRarity) rarity.getSelectedItem(),
                    ((Number) weight.getValue()).intValue(), minimum, maximum);
            table.entries.add(existing);
        } else {
            existing.itemName = name;
            existing.rarity = (MapLayout.LootRarity) rarity.getSelectedItem();
            existing.weight = ((Number) weight.getValue()).intValue();
            existing.minAmount = minimum;
            existing.maxAmount = maximum;
        }
        refreshLootEntries(existing);
        statusLabel.setText("Item de loot atualizado.");
    }

    private void removeLootEntry() {
        MapLayout.LootTable table = lootTableList.getSelectedValue();
        MapLayout.LootEntry entry = lootEntryList.getSelectedValue();
        if (table == null || entry == null) return;
        table.entries.remove(entry);
        refreshLootEntries(null);
        statusLabel.setText("Item removido da tabela de loot.");
    }

    private void refreshLootEditors(MapLayout.LootTable selected) {
        String selectedId = selected == null ? null : selected.id;
        updatingFields = true;
        lootTableModel.clear();
        buttonLootTable.removeAllItems();
        for (MapLayout.LootTable table : layout.lootTables.values()) {
            lootTableModel.addElement(table);
            buttonLootTable.addItem(table);
        }
        selected = selectedId == null ? null : layout.lootTable(selectedId);
        lootTableList.setSelectedValue(selected, true);
        if (selected == null && !lootTableModel.isEmpty()) {
            lootTableList.setSelectedIndex(0);
        }
        refreshLootEntries();
        updateLootTableDetails();
        updatingFields = false;
        refreshButtonActionFields();
    }

    private void refreshLootEntries() {
        refreshLootEntries(lootEntryList.getSelectedValue());
    }

    private void refreshLootEntries(MapLayout.LootEntry selected) {
        lootEntryModel.clear();
        MapLayout.LootTable table = lootTableList.getSelectedValue();
        if (table != null) {
            for (MapLayout.LootEntry entry : table.entries) {
                lootEntryModel.addElement(entry);
            }
        }
        lootEntryList.setSelectedValue(selected, true);
    }

    private void updateLootTableDetails() {
        MapLayout.LootTable table = lootTableList.getSelectedValue();
        if (table == null) {
            lootTableDetails.setText("Selecione uma tabela de loot.");
            return;
        }
        lootTableDetails.setText(table.entries.size() + " item(ns)  ·  "
                + table.energyCost + " energia  ·  "
                + (table.maxUses == 0 ? "usos ilimitados" : table.maxUses + " uso(s)"));
    }

    private void applyCatalogItemToButton() {
        ItemInfo selected = itemCatalogList.getSelectedValue();
        if (selected == null) {
            statusLabel.setText("Selecione um item do catálogo primeiro.");
            return;
        }
        if (selectedButton() == null) {
            statusLabel.setText("Selecione um botão da sala na aba Botões primeiro.");
            return;
        }
        updatingFields = true;
        buttonActionCombo.setSelectedItem(MapLayout.ButtonAction.INVENTORY);
        buttonItemName.setSelectedItem(selected.name);
        updatingFields = false;
        updateSelectedButtonFields();
        statusLabel.setText(selected.name + " selecionado para o botão de inventário.");
    }

    private DocumentListener buttonFieldListener() {
        return new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { updateSelectedButtonFields(); }
            @Override public void removeUpdate(DocumentEvent event) { updateSelectedButtonFields(); }
            @Override public void changedUpdate(DocumentEvent event) { updateSelectedButtonFields(); }
        };
    }

    private JPanel createFooter() {
        JPanel footer = new JPanel(new GridLayout(0, 1, 2, 2));
        footer.setOpaque(false);
        statusLabel.setForeground(GREEN);
        pathLabel.setForeground(DIM_GREEN);
        footer.add(statusLabel);
        footer.add(pathLabel);
        return footer;
    }

    private JButton button(String text) {
        JButton button = new JButton(text);
        button.setForeground(GREEN);
        button.setBackground(PANEL);
        button.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(7, 11, 7, 11)));
        button.setMargin(new java.awt.Insets(6, 10, 6, 10));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent event) {
                if (button.isEnabled()) button.setBackground(new Color(38, 57, 43));
            }
            @Override public void mouseExited(MouseEvent event) {
                button.setBackground(PANEL);
            }
        });
        return button;
    }

    private void applyEditorTheme(Component component) {
        if (component instanceof JComponent) {
            JComponent swingComponent = (JComponent) component;
            Font currentFont = swingComponent.getFont();
            int fontStyle = currentFont == null ? Font.PLAIN : currentFont.getStyle();
            swingComponent.setFont(new Font(Font.SANS_SERIF, fontStyle, 12));
            if (component instanceof JTextComponent) {
                JTextComponent text = (JTextComponent) component;
                text.setBackground(FIELD);
                text.setForeground(TEXT);
                text.setCaretColor(GREEN);
                text.setSelectionColor(new Color(42, 83, 54));
                text.setSelectedTextColor(Color.WHITE);
                text.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(BORDER),
                        BorderFactory.createEmptyBorder(5, 7, 5, 7)));
            } else if (component instanceof JComboBox) {
                component.setBackground(FIELD);
                component.setForeground(TEXT);
            } else if (component instanceof JCheckBox) {
                component.setForeground(TEXT);
                component.setBackground(PANEL);
                ((JCheckBox) component).setFocusPainted(false);
            } else if (component instanceof JTabbedPane) {
                component.setBackground(PANEL);
                component.setForeground(TEXT);
                ((JTabbedPane) component).setFocusable(false);
            } else if (component instanceof JScrollPane) {
                JScrollPane scroll = (JScrollPane) component;
                scroll.setBackground(PANEL);
                scroll.setBorder(BorderFactory.createLineBorder(BORDER));
                scroll.getViewport().setBackground(FIELD);
            } else if (component instanceof JSpinner) {
                component.setBackground(FIELD);
                component.setForeground(TEXT);
            } else if (component instanceof JLabel) {
                component.setForeground(TEXT);
            } else if (component instanceof JButton) {
                component.setForeground(GREEN);
            } else if (component instanceof JList) {
                component.setBackground(FIELD);
                component.setForeground(TEXT);
                ((JList<?>) component).setSelectionBackground(new Color(42, 83, 54));
                ((JList<?>) component).setSelectionForeground(GREEN);
            }
            if (component instanceof JLabel) {
                JLabel label = (JLabel) component;
                label.setForeground(label.getFont().isBold() ? GREEN : TEXT);
            }
        }
        if (component instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) component).getComponents()) {
                applyEditorTheme(child);
            }
        }
    }

    private void installFieldListeners() {
        titleField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { updateRoomFields(); }
            @Override public void removeUpdate(DocumentEvent event) { updateRoomFields(); }
            @Override public void changedUpdate(DocumentEvent event) { updateRoomFields(); }
        });
        textArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { updateRoomFields(); }
            @Override public void removeUpdate(DocumentEvent event) { updateRoomFields(); }
            @Override public void changedUpdate(DocumentEvent event) { updateRoomFields(); }
        });
        shapeCombo.addActionListener(event -> updateRoomGeometry());
        ChangeListener geometryListener = new ChangeListener() {
            @Override public void stateChanged(ChangeEvent event) { updateRoomGeometry(); }
        };
        widthSpinner.addChangeListener(geometryListener);
        heightSpinner.addChangeListener(geometryListener);
        visibleCheck.addActionListener(event -> {
            MapLayout.Room room = layout.room(selectedId);
            if (!updatingFields && room != null) {
                room.visible = visibleCheck.isSelected();
                canvas.repaint();
            }
        });
    }

    private void updateSelectedConnectionFields() {
        if (updatingFields) return;
        MapLayout.Connection selected = connectionList.getSelectedValue();
        updatingFields = true;
        corridorWidthSpinner.setEnabled(selected != null);
        if (selected != null) corridorWidthSpinner.setValue(selected.corridorWidth);
        updatingFields = false;
    }

    private void updateConnectionWidth() {
        if (updatingFields) return;
        MapLayout.Connection selected = connectionList.getSelectedValue();
        if (selected == null) return;
        selected.corridorWidth = ((Number) corridorWidthSpinner.getValue()).doubleValue();
        connectionList.repaint();
        canvas.repaint();
        statusLabel.setText("Grossura aplicada à conexão selecionada.");
    }

    private void updateSelectedButtonFields() {
        if (updatingFields) return;
        MapLayout.RoomButton button = selectedButton();
        if (button == null) return;
        button.label = buttonLabelField.getText();
        button.action = (MapLayout.ButtonAction) buttonActionCombo.getSelectedItem();
        MapLayout.LootTable selectedLootTable =
                (MapLayout.LootTable) buttonLootTable.getSelectedItem();
        button.lootTableId = selectedLootTable == null ? "" : selectedLootTable.id;
        button.text = buttonTextArea.getText();
        MapLayout.Room target = (MapLayout.Room) buttonTargetRoom.getSelectedItem();
        button.targetRoomId = target == null ? 0 : target.id;
        Object itemSelection = buttonItemName.getEditor().getItem();
        button.itemName = itemSelection == null ? "" : itemSelection.toString();
        button.itemQuantity = ((Number) buttonItemQuantity.getValue()).intValue();
        button.inventoryOperation =
                (MapLayout.InventoryOperation) buttonInventoryOperation.getSelectedItem();
        button.enemyType = (MapLayout.EnemyType) buttonEnemyCombo.getSelectedItem();
        button.skillName = (String) buttonSkillCombo.getSelectedItem();
        button.difficulty = ((Number) buttonDifficultySpinner.getValue()).intValue();
        button.chancePercent = ((Number) buttonChanceSpinner.getValue()).intValue();
        button.failureText = buttonFailureTextArea.getText();
        button.maxUses = ((Number) buttonMaxUses.getValue()).intValue();
        button.energyCost = ((Number) buttonEnergyCost.getValue()).intValue();
        Object requiredItem = buttonRequiredItemName.getEditor().getItem();
        button.requiredItemName = requiredItem == null ? "" : requiredItem.toString();
        button.requiredItemQuantity =
                ((Number) buttonRequiredItemQuantity.getValue()).intValue();
        String requiredSkill = (String) buttonRequiredSkillCombo.getSelectedItem();
        button.requiredSkillName = "Nenhuma".equals(requiredSkill) ? "" : requiredSkill;
        button.requiredSkillValue = button.requiredSkillName.isEmpty() ? 0
                : ((Number) buttonRequiredSkillValue.getValue()).intValue();
        button.requiredProgress =
                (MapLayout.CampaignProgressRequirement) buttonRequiredProgress.getSelectedItem();
        button.hpEffect = ((Number) buttonHpEffect.getValue()).intValue();
        button.energyEffect = ((Number) buttonEnergyEffect.getValue()).intValue();
        button.infectionEffect = ((Number) buttonInfectionEffect.getValue()).intValue();
        button.daysEffect = ((Number) buttonDaysEffect.getValue()).intValue();
        refreshButtonActionFields();
        buttonList.repaint();
    }

    private MapLayout.RoomButton selectedButton() {
        MapLayout.Room room = layout.room(selectedId);
        if (room == null) return null;
        for (MapLayout.RoomButton button : room.buttons) {
            if (button.id == selectedButtonId) return button;
        }
        return null;
    }

    private void loadSelectedButtonFields() {
        if (updatingFields) return;
        MapLayout.RoomButton selected = buttonList.getSelectedValue();
        selectedButtonId = selected == null ? -1 : selected.id;
        updatingFields = true;
        buttonLabelField.setText(selected == null ? "" : selected.label);
        buttonActionCombo.setSelectedItem(selected == null
                ? MapLayout.ButtonAction.MESSAGE : selected.action);
        buttonLootTable.setSelectedItem(selected == null
                ? null : layout.lootTable(selected.lootTableId));
        buttonTextArea.setText(selected == null ? "" : selected.text);
        buttonFailureTextArea.setText(selected == null ? "" : selected.failureText);
        buttonTargetRoom.setSelectedItem(selected == null
                ? null : layout.room(selected.targetRoomId));
        buttonItemName.setSelectedItem(selected == null ? "" : selected.itemName);
        buttonItemQuantity.setValue(selected == null ? 1 : selected.itemQuantity);
        buttonInventoryOperation.setSelectedItem(selected == null
                ? MapLayout.InventoryOperation.ADD : selected.inventoryOperation);
        buttonEnemyCombo.setSelectedItem(selected == null
                ? MapLayout.EnemyType.WHITE_GOO : selected.enemyType);
        buttonSkillCombo.setSelectedItem(selected == null ? "Percepção" : selected.skillName);
        buttonDifficultySpinner.setValue(selected == null ? 10 : selected.difficulty);
        buttonChanceSpinner.setValue(selected == null ? 50 : selected.chancePercent);
        buttonMaxUses.setValue(selected == null ? 0 : selected.maxUses);
        buttonEnergyCost.setValue(selected == null ? 0 : selected.energyCost);
        buttonRequiredItemName.setSelectedItem(
                selected == null ? "" : selected.requiredItemName);
        buttonRequiredItemQuantity.setValue(
                selected == null ? 1 : selected.requiredItemQuantity);
        buttonRequiredSkillCombo.setSelectedItem(
                selected == null || selected.requiredSkillName.isBlank()
                        ? "Nenhuma" : selected.requiredSkillName);
        buttonRequiredSkillValue.setValue(
                selected == null || selected.requiredSkillValue < 1
                        ? 1 : selected.requiredSkillValue);
        buttonRequiredProgress.setSelectedItem(selected == null
                ? MapLayout.CampaignProgressRequirement.NONE : selected.requiredProgress);
        buttonHpEffect.setValue(selected == null ? 0 : selected.hpEffect);
        buttonEnergyEffect.setValue(selected == null ? 0 : selected.energyEffect);
        buttonInfectionEffect.setValue(selected == null ? 0 : selected.infectionEffect);
        buttonDaysEffect.setValue(selected == null ? 0 : selected.daysEffect);
        boolean enabled = selected != null;
        buttonLabelField.setEnabled(enabled);
        buttonActionCombo.setEnabled(enabled);
        buttonLootTable.setEnabled(enabled);
        buttonTextArea.setEnabled(enabled);
        buttonTargetRoom.setEnabled(enabled);
        buttonItemName.setEnabled(enabled);
        buttonItemQuantity.setEnabled(enabled);
        buttonInventoryOperation.setEnabled(enabled);
        buttonEnemyCombo.setEnabled(enabled);
        buttonSkillCombo.setEnabled(enabled);
        buttonDifficultySpinner.setEnabled(enabled);
        buttonChanceSpinner.setEnabled(enabled);
        buttonMaxUses.setEnabled(enabled);
        buttonFailureTextArea.setEnabled(enabled);
        buttonEnergyCost.setEnabled(enabled);
        buttonRequiredItemName.setEnabled(enabled);
        buttonRequiredItemQuantity.setEnabled(enabled);
        buttonRequiredSkillCombo.setEnabled(enabled);
        buttonRequiredSkillValue.setEnabled(enabled);
        buttonRequiredProgress.setEnabled(enabled);
        buttonHpEffect.setEnabled(enabled);
        buttonEnergyEffect.setEnabled(enabled);
        buttonInfectionEffect.setEnabled(enabled);
        buttonDaysEffect.setEnabled(enabled);
        refreshButtonActionFields();
        updatingFields = false;
    }

    private void refreshButtonActionFields() {
        MapLayout.ButtonAction action = (MapLayout.ButtonAction) buttonActionCombo.getSelectedItem();
        MapLayout.RoomButton button = selectedButton();
        boolean selected = button != null;
        buttonTargetRoom.setEnabled(selected && action == MapLayout.ButtonAction.MOVE);
        buttonLootTable.setEnabled(selected && action == MapLayout.ButtonAction.LOOT);
        buttonItemName.setEnabled(selected && action == MapLayout.ButtonAction.INVENTORY);
        buttonItemQuantity.setEnabled(selected && action == MapLayout.ButtonAction.INVENTORY);
        buttonInventoryOperation.setEnabled(selected && action == MapLayout.ButtonAction.INVENTORY);
        buttonEnemyCombo.setEnabled(selected && action == MapLayout.ButtonAction.COMBAT);
        buttonSkillCombo.setEnabled(selected && action == MapLayout.ButtonAction.SKILL_CHECK);
        buttonDifficultySpinner.setEnabled(selected && action == MapLayout.ButtonAction.SKILL_CHECK);
        buttonChanceSpinner.setEnabled(selected && action == MapLayout.ButtonAction.CHANCE_CHECK);
        buttonFailureTextArea.setEnabled(selected
                && (action == MapLayout.ButtonAction.SKILL_CHECK
                        || action == MapLayout.ButtonAction.CHANCE_CHECK
                        || action == MapLayout.ButtonAction.LOOT
                        || !button.requiredItemName.isBlank()));
        Object requiredItem = buttonRequiredItemName.getEditor().getItem();
        buttonRequiredItemQuantity.setEnabled(selected
                && requiredItem != null && !requiredItem.toString().isBlank());
        buttonRequiredSkillValue.setEnabled(selected
                && !"Nenhuma".equals(buttonRequiredSkillCombo.getSelectedItem()));
    }

    private void updateRoomGeometry() {
        if (updatingFields) return;
        MapLayout.Room room = layout.room(selectedId);
        if (room == null) return;
        room.shape = (MapLayout.Shape) shapeCombo.getSelectedItem();
        room.width = ((Number) widthSpinner.getValue()).doubleValue();
        room.height = ((Number) heightSpinner.getValue()).doubleValue();
        room.snapToGrid();
        statusLabel.setText("Formato aplicado; paredes alinhadas à grade de 1 metro.");
        canvas.revalidate();
        canvas.repaint();
    }

    private void updateRoomFields() {
        if (updatingFields) return;
        MapLayout.Room room = layout.room(selectedId);
        if (room == null) return;
        room.title = titleField.getText();
        room.text = textArea.getText();
        selectedLabel.setText("Sala #" + room.id);
        updatingFields = true;
        refreshRoomChoices();
        refreshButtonRoomChoices();
        updatingFields = false;
        canvas.repaint();
    }

    private void refreshAll() {
        layout.rooms.sort(Comparator.comparingInt(room -> room.id));
        if (layout.room(selectedId) == null) selectedId = layout.rooms.isEmpty() ? -1 : layout.rooms.get(0).id;
        updatingFields = true;
        MapLayout.Room selected = layout.room(selectedId);
        titleField.setText(selected == null ? "" : selected.title);
        textArea.setText(selected == null ? "" : selected.text);
        shapeCombo.setSelectedItem(selected == null ? MapLayout.Shape.RECTANGLE : selected.shape);
        widthSpinner.setValue(selected == null ? 12.0 : selected.width);
        heightSpinner.setValue(selected == null ? 10.0 : selected.height);
        visibleCheck.setSelected(selected != null && selected.visible);
        titleField.setEnabled(selected != null);
        textArea.setEnabled(selected != null);
        shapeCombo.setEnabled(selected != null);
        widthSpinner.setEnabled(selected != null);
        heightSpinner.setEnabled(selected != null);
        visibleCheck.setEnabled(selected != null);
        selectedLabel.setText(selected == null
                ? "Nenhuma sala selecionada" : "Sala #" + selected.id);
        int selectedConnectionFrom = connectionList.getSelectedValue() == null
                ? -1 : connectionList.getSelectedValue().fromId;
        int selectedConnectionTo = connectionList.getSelectedValue() == null
                ? -1 : connectionList.getSelectedValue().toId;
        updatingFields = true;
        refreshRoomChoices();
        refreshButtonRoomChoices();
        connectionModel.clear();
        for (MapLayout.Connection connection : layout.connections) {
            connectionModel.addElement(connection);
            if (connection.fromId == selectedConnectionFrom
                    && connection.toId == selectedConnectionTo) {
                connectionList.setSelectedValue(connection, true);
            }
        }
        updatingFields = false;
        updateSelectedConnectionFields();
        refreshLootEditors(lootTableList.getSelectedValue());
        refreshButtonList();
        refreshCampaignButtons();
        pathLabel.setText("Arquivo aberto: " + currentFile);
        canvas.revalidate();
        canvas.repaint();
    }

    private void refreshRoomChoices() {
        Object fromSelection = fromRoom.getSelectedItem();
        Object toSelection = toRoom.getSelectedItem();
        fromRoom.removeAllItems();
        toRoom.removeAllItems();
        for (MapLayout.Room room : layout.rooms) {
            fromRoom.addItem(room);
            toRoom.addItem(room);
        }
        selectRoomChoice(fromRoom, fromSelection);
        selectRoomChoice(toRoom, toSelection);
        fromRoom.repaint();
        toRoom.repaint();
    }

    private void refreshButtonRoomChoices() {
        Object previous = buttonTargetRoom.getSelectedItem();
        buttonTargetRoom.removeAllItems();
        for (MapLayout.Room room : layout.rooms) buttonTargetRoom.addItem(room);
        selectRoomChoice(buttonTargetRoom, previous);
    }

    private void refreshButtonList() {
        buttonModel.clear();
        MapLayout.Room room = layout.room(selectedId);
        MapLayout.RoomButton selectedButton = null;
        if (room != null) {
            for (MapLayout.RoomButton button : room.buttons) {
                buttonModel.addElement(button);
                if (button.id == selectedButtonId) selectedButton = button;
            }
        }
        if (selectedButton == null) selectedButtonId = -1;
        buttonList.setSelectedValue(selectedButton, true);
        loadSelectedButtonFields();
    }

    private void refreshCampaignButtons() {
        String selectedId = selectedCampaignButtonId;
        updatingFields = true;
        campaignButtonModel.clear();
        for (MapLayout.CampaignButtonDefinition button
                : MapLayout.campaignButtonsForRoom(selectedId())) {
            campaignButtonModel.addElement(button);
        }
        MapLayout.CampaignButtonDefinition selected = null;
        for (int index = 0; index < campaignButtonModel.size(); index++) {
            MapLayout.CampaignButtonDefinition button = campaignButtonModel.get(index);
            if (button.id.equals(selectedId)) selected = button;
        }
        campaignButtonList.setSelectedValue(selected, true);
        updatingFields = false;
        loadSelectedCampaignButtonFields();
    }

    private int selectedId() {
        return layout.room(selectedId) == null ? -1 : selectedId;
    }

    private void loadSelectedCampaignButtonFields() {
        if (updatingFields) return;
        MapLayout.CampaignButtonDefinition selected = campaignButtonList.getSelectedValue();
        selectedCampaignButtonId = selected == null ? null : selected.id;
        updatingFields = true;
        MapLayout.Room room = layout.room(selectedId);
        MapLayout.CampaignButtonOverride override = selected == null || room == null
                ? null : room.campaignButtonOverrides.get(selected.id);
        campaignButtonLabelField.setText(selected == null ? ""
                : override == null || override.label.isBlank()
                        ? selected.defaultLabel : override.label);
        campaignButtonVisibleCheck.setSelected(selected == null
                || override == null || override.visible);
        campaignButtonDescriptionArea.setText(
                selected == null ? ""
                        : override == null || override.storyOverride.isBlank()
                                ? selected.defaultDescription : override.storyOverride);
        campaignButtonLabelField.setEnabled(selected != null);
        campaignButtonVisibleCheck.setEnabled(selected != null);
        campaignButtonDescriptionArea.setEnabled(selected != null);
        updatingFields = false;
    }

    private void updateCampaignButtonFields() {
        if (updatingFields) return;
        MapLayout.CampaignButtonDefinition selected = campaignButtonList.getSelectedValue();
        MapLayout.Room room = layout.room(selectedId);
        if (selected == null || room == null) return;
        MapLayout.CampaignButtonOverride override =
                room.campaignButtonOverrides.computeIfAbsent(selected.id,
                        ignored -> new MapLayout.CampaignButtonOverride("", true));
        String label = campaignButtonLabelField.getText();
        override.label = label.equals(selected.defaultLabel) ? "" : label;
        override.visible = campaignButtonVisibleCheck.isSelected();
        String description = campaignButtonDescriptionArea.getText();
        override.storyOverride = description.equals(selected.defaultDescription) ? "" : description;
        campaignButtonList.repaint();
        statusLabel.setText("Narrativa atualizada; efeitos e resultados da campanha preservados.");
    }

    private void selectRoomChoice(JComboBox<MapLayout.Room> combo, Object previous) {
        if (previous instanceof MapLayout.Room) {
            MapLayout.Room match = layout.room(((MapLayout.Room) previous).id);
            if (match != null) combo.setSelectedItem(match);
        }
    }

    private void selectRoom(int id) {
        if (layout.room(id) == null) return;
        if (selectedId != id) selectedButtonId = -1;
        selectedId = id;
        refreshAll();
    }

    private void addRoom() {
        if (layout.rooms.size() >= 200) {
            showError("O editor aceita até 200 salas.");
            return;
        }
        if (layout.nextId == Integer.MAX_VALUE) {
            showError("Não há mais IDs disponíveis para criar uma sala.");
            return;
        }
        int id = layout.nextId++;
        int offset = Math.max(0, id - 7);
        double x = 32 + (offset % 4) * 14;
        double y = 18 + (offset / 4) * 14;
        MapLayout.Room selected = layout.room(selectedId);
        if (selected != null && layout.rooms.size() <= 6) {
            x = Math.max(-80, Math.min(80, selected.x + 16));
            y = selected.y;
        }
        layout.rooms.add(new MapLayout.Room(id, "Nova sala " + id, "", x, y, true,
                MapLayout.Shape.RECTANGLE, 12, 10));
        selectedId = id;
        selectedButtonId = -1;
        refreshAll();
        statusLabel.setText("Sala criada. Arraste-a no mapa para escolher a posição.");
    }

    private void addRoomButton() {
        MapLayout.Room room = layout.room(selectedId);
        if (room == null) {
            showError("Selecione uma sala antes de criar um botão.");
            return;
        }
        if (room.buttons.size() >= 50) {
            showError("Cada sala aceita até 50 botões.");
            return;
        }
        if (layout.nextButtonId == Integer.MAX_VALUE) {
            showError("Não há mais IDs disponíveis para criar um botão.");
            return;
        }
        MapLayout.RoomButton created =
                new MapLayout.RoomButton(layout.nextButtonId++, "Novo botão");
        room.buttons.add(created);
        selectedButtonId = created.id;
        refreshAll();
        buttonList.setSelectedValue(created, true);
        statusLabel.setText("Botão criado. Configure a ação e o limite de usos.");
    }

    private void removeRoomButton() {
        MapLayout.Room room = layout.room(selectedId);
        MapLayout.RoomButton selected = selectedButton();
        if (room == null || selected == null) return;
        room.buttons.remove(selected);
        selectedButtonId = -1;
        refreshAll();
        statusLabel.setText("Botão removido.");
    }

    private void deleteSelectedRoom() {
        MapLayout.Room room = layout.room(selectedId);
        if (room == null) return;
        int id = room.id;
        layout.rooms.remove(room);
        layout.connections.removeIf(connection -> connection.fromId == id || connection.toId == id);
        for (MapLayout.Room remaining : layout.rooms) {
            remaining.buttons.removeIf(button -> button.action == MapLayout.ButtonAction.MOVE
                    && button.targetRoomId == id);
        }
        selectedId = layout.rooms.isEmpty() ? -1 : layout.rooms.get(0).id;
        selectedButtonId = -1;
        refreshAll();
        statusLabel.setText("Sala #" + id + " e suas conexões foram removidas.");
    }

    private void addConnection() {
        MapLayout.Room from = (MapLayout.Room) fromRoom.getSelectedItem();
        MapLayout.Room to = (MapLayout.Room) toRoom.getSelectedItem();
        if (from == null || to == null || from.id == to.id) {
            showError("Selecione duas salas diferentes para criar uma conexão.");
            return;
        }
        if (!layout.connections.add(new MapLayout.Connection(from.id, to.id))) {
            statusLabel.setText("Essa conexão já existe.");
            return;
        }
        refreshAll();
        statusLabel.setText("Conexão de navegação criada. Ajuste sua grossura se necessário.");
    }

    private void removeConnection() {
        MapLayout.Connection selected = connectionList.getSelectedValue();
        if (selected == null) return;
        layout.connections.remove(selected);
        int removedMoveButtons = 0;
        for (MapLayout.Room room : layout.rooms) {
            int before = room.buttons.size();
            int targetId = room.id == selected.fromId ? selected.toId
                    : room.id == selected.toId ? selected.fromId : -1;
            if (targetId > 0) {
                room.buttons.removeIf(button -> button.action == MapLayout.ButtonAction.MOVE
                        && button.targetRoomId == targetId);
            }
            removedMoveButtons += before - room.buttons.size();
        }
        refreshAll();
        statusLabel.setText(removedMoveButtons == 0 ? "Conexão removida."
                : "Conexão e " + removedMoveButtons + " botão(ões) de movimento dependente(s) removidos.");
    }

    private void openMap() {
        JFileChooser chooser = jsonChooser();
        chooser.setDialogTitle("Abrir mapa");
        if (Files.isRegularFile(currentFile)) chooser.setSelectedFile(currentFile.toFile());
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path selected = chooser.getSelectedFile().toPath();
        try {
            MapLayout opened = MapLayout.read(selected);
            layout = opened;
            currentFile = selected.toAbsolutePath().normalize();
            selectedId = -1;
            selectedButtonId = -1;
            refreshAll();
            statusLabel.setText("Mapa aberto. Use SALVAR NO JOGO para aplicá-lo à campanha.");
        } catch (IOException | IllegalArgumentException exception) {
            showError("Não foi possível abrir o mapa:\n" + exception.getMessage());
        }
    }

    private void saveAs() {
        JFileChooser chooser = jsonChooser();
        chooser.setDialogTitle("Salvar cópia do mapa");
        chooser.setSelectedFile(currentFile.toFile());
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path selected = withJsonExtension(chooser.getSelectedFile().toPath());
        if (Files.exists(selected)) {
            int answer = JOptionPane.showConfirmDialog(this,
                    "O arquivo já existe. Deseja substituí-lo?", "Confirmar substituição",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.YES_OPTION) return;
        }
        try {
            layout.write(selected);
            currentFile = selected.toAbsolutePath().normalize();
            refreshAll();
            statusLabel.setText("Mapa salvo em " + currentFile);
        } catch (IOException | IllegalArgumentException exception) {
            showError("Não foi possível salvar o mapa:\n" + exception.getMessage());
        }
    }

    private void saveToGame() {
        try {
            layout.write(gameMapFile);
            statusLabel.setText("Mapa aplicado ao jogo. Reinicie o RPG para carregá-lo.");
            pathLabel.setText("Destino do jogo: " + gameMapFile);
        } catch (IOException | IllegalArgumentException exception) {
            showError("Não foi possível salvar o mapa para o jogo:\n" + exception.getMessage());
        }
    }

    private void chooseGameFolder() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Escolha a pasta que contém RPG.jar ou RPG.exe");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setAcceptAllFileFilterUsed(false);
        if (Files.isDirectory(gameMapFile.getParent())) {
            chooser.setCurrentDirectory(gameMapFile.getParent().toFile());
        }
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path directory = chooser.getSelectedFile().toPath().toAbsolutePath().normalize();
        if (!Files.isRegularFile(directory.resolve("RPG.jar"))
                && !Files.isRegularFile(directory.resolve("RPG.exe"))) {
            showError("Essa pasta não contém RPG.jar nem RPG.exe.");
            return;
        }
        gameMapFile = directory.resolve("save").resolve(MapLayout.FILE_NAME);
        pathLabel.setText("Destino do jogo: " + gameMapFile);
        statusLabel.setText("Pasta do RPG selecionada. Clique em SALVAR NO JOGO para aplicar.");
    }

    private JFileChooser jsonChooser() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Mapa Changed RPG (*.json)", "json"));
        chooser.setAcceptAllFileFilterUsed(false);
        return chooser;
    }

    private Path withJsonExtension(Path path) {
        return path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".json")
                ? path : Paths.get(path.toString() + ".json");
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Editor de mapa", JOptionPane.ERROR_MESSAGE);
        statusLabel.setText("A operação não foi concluída.");
    }

    private final class MapCanvas extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final double SCALE = 5.0;
        private static final int MARGIN = 70;
        private static final int MAX_CANVAS_SIZE = 8000;
        private int dragRoomId = -1;

        MapCanvas() {
            setBackground(BACKGROUND);
            setOpaque(true);
            setPreferredSize(new Dimension(780, 460));
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent event) {
                    MapLayout.Room room = roomAt(event.getPoint());
                    if (room != null) {
                        selectRoom(room.id);
                        dragRoomId = room.id;
                    } else {
                        dragRoomId = -1;
                    }
                }

                @Override public void mouseReleased(MouseEvent event) {
                    dragRoomId = -1;
                    revalidate();
                }
            });
            addMouseMotionListener(new MouseAdapter() {
                @Override public void mouseDragged(MouseEvent event) {
                    MapLayout.Room room = layout.room(dragRoomId);
                    if (room == null) return;
                    Point origin = worldOrigin();
                    room.x = snapCenterToGrid(clamp(
                            (event.getX() - origin.x) / SCALE, -1000, 1000), room.width);
                    room.y = snapCenterToGrid(clamp(
                            (event.getY() - origin.y) / SCALE, -1000, 1000), room.height);
                    statusLabel.setText("Sala #" + room.id + " - posição " + format(room.x)
                            + ", " + format(room.y) + ". Arraste para ajustar.");
                    repaint();
                }
            });
        }

        @Override public Dimension getPreferredSize() {
            double maxX = 0, maxY = 0;
            for (MapLayout.Room room : layout.rooms) {
                maxX = Math.max(maxX, Math.abs(room.x) + room.width / 2);
                maxY = Math.max(maxY, Math.abs(room.y) + room.height / 2);
            }
            int width = (int) Math.min(MAX_CANVAS_SIZE,
                    Math.max(780, Math.ceil(maxX * SCALE * 2 + MARGIN * 2)));
            int height = (int) Math.min(MAX_CANVAS_SIZE,
                    Math.max(460, Math.ceil(maxY * SCALE * 2 + MARGIN * 2)));
            return new Dimension(width, height);
        }

        private Point worldOrigin() {
            return new Point(getWidth() / 2, getHeight() / 2);
        }

        private double clamp(double value, double min, double max) {
            return Math.max(min, Math.min(max, value));
        }

        private double snapCenterToGrid(double center, double size) {
            return Math.round(center - size / 2) + size / 2;
        }

        private String format(double value) {
            return String.format(java.util.Locale.ROOT, "%.1f", value);
        }

        private MapLayout.Room roomAt(Point point) {
            Point origin = worldOrigin();
            List<MapLayout.Room> reversed = new ArrayList<>(layout.rooms);
            for (int index = reversed.size() - 1; index >= 0; index--) {
                MapLayout.Room room = reversed.get(index);
                int x = (int) Math.round(origin.x + (room.x - room.width / 2) * SCALE);
                int y = (int) Math.round(origin.y + (room.y - room.height / 2) * SCALE);
                int width = (int) Math.round(room.width * SCALE);
                int height = (int) Math.round(room.height * SCALE);
                if (point.x >= x && point.x <= x + width && point.y >= y && point.y <= y + height) {
                    return room;
                }
            }
            return null;
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Point origin = worldOrigin();
            g.setColor(GRID);
            int grid = (int) SCALE;
            for (int x = origin.x % grid; x < getWidth(); x += grid) g.drawLine(x, 0, x, getHeight());
            for (int y = origin.y % grid; y < getHeight(); y += grid) g.drawLine(0, y, getWidth(), y);

            for (MapLayout.Connection connection : layout.connections) {
                MapLayout.Room from = layout.room(connection.fromId);
                MapLayout.Room to = layout.room(connection.toId);
                if (from == null || to == null) continue;
                g.setColor(DIM_GREEN);
                g.setStroke(new BasicStroke((float) (connection.corridorWidth * SCALE),
                        BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                drawConnection(g, origin, from, to);
            }
            for (MapLayout.Room room : layout.rooms) {
                int x = (int) Math.round(origin.x + (room.x - room.width / 2) * SCALE);
                int y = (int) Math.round(origin.y + (room.y - room.height / 2) * SCALE);
                int width = (int) Math.round(room.width * SCALE);
                int height = (int) Math.round(room.height * SCALE);
                boolean selected = room.id == selectedId;
                java.awt.Shape roomShape;
                if (room.shape == MapLayout.Shape.OCTAGON) {
                    Path2D octagon = new Path2D.Double();
                    int cutX = Math.max(1, width / 5), cutY = Math.max(1, height / 5);
                    int[][] points = {{x + cutX, y}, {x + width - cutX, y},
                        {x + width, y + cutY}, {x + width, y + height - cutY},
                        {x + width - cutX, y + height}, {x + cutX, y + height},
                        {x, y + height - cutY}, {x, y + cutY}};
                    for (int index = 0; index < points.length; index++) {
                        if (index == 0) octagon.moveTo(points[index][0], points[index][1]);
                        else octagon.lineTo(points[index][0], points[index][1]);
                    }
                    octagon.closePath();
                    roomShape = octagon;
                } else {
                    roomShape = new Rectangle2D.Double(x, y, width, height);
                }
                g.setColor(room.visible ? new Color(34, 86, 51) : new Color(50, 53, 50));
                g.fill(roomShape);
                g.setColor(selected ? GREEN : room.visible ? DIM_GREEN : Color.GRAY);
                g.setStroke(new BasicStroke(selected ? 2.5f : 1.5f));
                g.draw(roomShape);
                String label = room.title == null ? "" : room.title;
                g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 10));
                FontMetrics metrics = g.getFontMetrics();
                while (label.length() > 2 && metrics.stringWidth(label) > width - 8) {
                    label = label.substring(0, label.length() - 1);
                }
                if (!label.equals(room.title) && label.length() > 3) {
                    label = label.substring(0, label.length() - 3) + "...";
                }
                g.setColor(room.visible ? GREEN : Color.LIGHT_GRAY);
                g.drawString(label, x + Math.max(4, (width - metrics.stringWidth(label)) / 2),
                        y + height / 2 + metrics.getAscent() / 2);
                g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 9));
                g.drawString("#" + room.id, x + 3, y + height - 4);
            }
            g.dispose();
        }

        private void drawConnection(Graphics2D g, Point origin,
                MapLayout.Room from, MapLayout.Room to) {
            double dx = to.x - from.x, dy = to.y - from.y;
            if (Math.hypot(dx, dy) < 0.001) return;
            double startX = from.x, startY = from.y, endX = to.x, endY = to.y;
            double elbowX, elbowY;
            if (Math.abs(dx) >= Math.abs(dy)) {
                double direction = Math.signum(dx);
                startX += direction * from.width / 2;
                endX -= direction * to.width / 2;
                elbowX = endX;
                elbowY = startY;
            } else {
                double direction = Math.signum(dy);
                startY += direction * from.height / 2;
                endY -= direction * to.height / 2;
                elbowX = startX;
                elbowY = endY;
            }
            int sx = (int) Math.round(origin.x + startX * SCALE);
            int sy = (int) Math.round(origin.y + startY * SCALE);
            int ex = (int) Math.round(origin.x + endX * SCALE);
            int ey = (int) Math.round(origin.y + endY * SCALE);
            int mx = (int) Math.round(origin.x + elbowX * SCALE);
            int my = (int) Math.round(origin.y + elbowY * SCALE);
            g.drawLine(sx, sy, mx, my);
            g.drawLine(mx, my, ex, ey);
        }
    }
}
