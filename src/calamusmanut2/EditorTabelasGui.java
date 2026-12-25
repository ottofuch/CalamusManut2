package calamusmanut2;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumn;

/**
 * Botão 3 — Editor de Tabelas (EditorTabelasGui).
 * Semelhante ao Consultar Geral (P1014SwingTable.java) do JavaCalamus2, mas permitindo
 * edição direta dos registros das tabelas H2 via PreparedStatement com aviso de segurança
 * e travas de integridade para PARAMETROSVARIAVEIS.
 */
public class EditorTabelasGui extends JFrame {

    private static final Color COR_AVISO_FUNDO = new Color(255, 243, 205);
    private static final Color COR_AVISO_BORDA = new Color(217, 160, 0);
    private static final Color COR_AVISO_TEXTO = new Color(115, 70, 0);
    private static final Color COR_CELULA_EDITADA = new Color(255, 250, 175);
    private static final Color COR_CELULA_BLOQUEADA = new Color(232, 232, 232);

    private final JComboBox<String> comboTabelas = new JComboBox<>();
    private final JButton btnSalvar = new JButton("Salvar Alterações  (F8)");
    private final JButton btnRecarregar = new JButton("Recarregar  (F5)");
    private final JButton btnExecutarSql = new JButton("Executar SELECT");
    private final JButton btnVoltar = new JButton("Voltar  (F4 / ESC)");

    private final JTextField hostField = new JTextField(SelectApp.DB_URL);
    private final JTextArea queryField = new JTextArea(3, 60);

    private final EditableTableModel tableModel = new EditableTableModel();
    private final JTable jTable = new JTable(tableModel);

    private final JLabel lblStatusModo = new JLabel(" ");
    private final JLabel lblStatusAlteracoes = new JLabel(" ");

    private boolean carregandoCombo = false;
    private String tabelaSelecionadaAtual = null;

    public EditorTabelasGui() {
        super("CalamusManut2 — Editor de Tabelas H2");
        inicializarInterface();
        configurarAtalhos();
        carregarListaDeTabelas();
    }

    private void inicializarInterface() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                acaoVoltar();
            }
        });

        getContentPane().setLayout(new BorderLayout());

        // ==================== Painel Superior ====================
        JPanel painelNorte = new JPanel(new BorderLayout());

        // Faixa de Aviso de Segurança
        JPanel painelAviso = new JPanel(new BorderLayout());
        painelAviso.setBackground(COR_AVISO_FUNDO);
        painelAviso.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 2, 0, COR_AVISO_BORDA),
                new EmptyBorder(8, 12, 8, 12)
        ));
        JLabel lblAviso = new JLabel(
                "AVISO DE SEGURANÇA: Editar tabelas diretamente pressupõe conhecimento do esquema do Calamus 2. "
                + "Alterações incorretas podem comprometer a integridade contábil.");
        lblAviso.setFont(new Font("Dialog", Font.BOLD, 12));
        lblAviso.setForeground(COR_AVISO_TEXTO);
        painelAviso.add(lblAviso, BorderLayout.CENTER);
        painelNorte.add(painelAviso, BorderLayout.NORTH);

        // Barra de Controles + URL + Área SQL
        JPanel painelControles = new JPanel(new GridBagLayout());
        painelControles.setBackground(new Color(224, 236, 246));
        painelControles.setBorder(new EmptyBorder(6, 8, 6, 8));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 5, 4, 5);
        gbc.anchor = GridBagConstraints.WEST;

        // Linha 0: Seletor de Tabelas + Botões
        JLabel lblTabelas = new JLabel("Tabela:");
        lblTabelas.setFont(new Font("Dialog", Font.BOLD, 12));
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0.0;
        gbc.fill = GridBagConstraints.NONE;
        painelControles.add(lblTabelas, gbc);

        comboTabelas.setPreferredSize(new Dimension(240, 26));
        comboTabelas.addActionListener(e -> aoSelecionarTabelaCombo());
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        painelControles.add(comboTabelas, gbc);

        btnSalvar.setFont(new Font("Dialog", Font.BOLD, 12));
        btnSalvar.addActionListener(e -> acaoSalvarAlteracoes());
        gbc.gridx = 2;
        gbc.weightx = 0.0;
        gbc.fill = GridBagConstraints.NONE;
        painelControles.add(btnSalvar, gbc);

        btnRecarregar.addActionListener(e -> acaoRecarregar());
        gbc.gridx = 3;
        painelControles.add(btnRecarregar, gbc);

        btnExecutarSql.setToolTipText("Executa a consulta SELECT abaixo em modo somente leitura");
        btnExecutarSql.addActionListener(e -> acaoExecutarSelectPersonalizado());
        gbc.gridx = 4;
        painelControles.add(btnExecutarSql, gbc);

        btnVoltar.addActionListener(e -> acaoVoltar());
        gbc.gridx = 5;
        painelControles.add(btnVoltar, gbc);

        // Linha 1: hostField (somente leitura)
        hostField.setEditable(false);
        hostField.setBackground(new Color(240, 240, 240));
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.gridwidth = 6;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        painelControles.add(hostField, gbc);

        // Linha 2: queryField (JTextArea monoespaçado em JScrollPane)
        queryField.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        queryField.setLineWrap(true);
        queryField.setWrapStyleWord(true);
        JScrollPane queryScroll = new JScrollPane(
                queryField,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER
        );
        queryScroll.setPreferredSize(new Dimension(800, 72));

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 6;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        painelControles.add(queryScroll, gbc);

        painelNorte.add(painelControles, BorderLayout.CENTER);
        getContentPane().add(painelNorte, BorderLayout.NORTH);

        // ==================== Grade Central (JTable Editável) ====================
        jTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        jTable.setFillsViewportHeight(true);
        jTable.setRowHeight(24);
        jTable.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        jTable.setDefaultRenderer(Object.class, new EditorCellRenderer());

        tableModel.addTableModelListener(e -> atualizarBarraStatus());

        JScrollPane tableScroll = new JScrollPane(
                jTable,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED
        );
        getContentPane().add(tableScroll, BorderLayout.CENTER);

        // ==================== Barra de Status Inferior ====================
        JPanel barraStatus = new JPanel(new BorderLayout(10, 0));
        barraStatus.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Color.LIGHT_GRAY),
                new EmptyBorder(6, 12, 6, 12)
        ));
        lblStatusModo.setFont(new Font("Dialog", Font.BOLD, 12));
        lblStatusAlteracoes.setFont(new Font("Dialog", Font.PLAIN, 12));

        barraStatus.add(lblStatusModo, BorderLayout.WEST);
        barraStatus.add(lblStatusAlteracoes, BorderLayout.EAST);
        getContentPane().add(barraStatus, BorderLayout.SOUTH);

        setSize(1080, 720);
        setLocationRelativeTo(null);
        SwingUtilities.invokeLater(() -> setExtendedState(JFrame.MAXIMIZED_BOTH));
    }

    private void configurarAtalhos() {
        registrarAtalho(KeyEvent.VK_F4, "voltarF4", this::acaoVoltar);
        registrarAtalho(KeyEvent.VK_ESCAPE, "voltarEsc", this::acaoVoltar);
        registrarAtalho(KeyEvent.VK_F5, "recarregarF5", this::acaoRecarregar);
        registrarAtalho(KeyEvent.VK_F8, "salvarF8", this::acaoSalvarAlteracoes);
    }

    private void registrarAtalho(int keyCode, String nome, Runnable acao) {
        JComponent root = getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(keyCode, 0), nome);
        root.getActionMap().put(nome, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                acao.run();
            }
        });
    }

    private void carregarListaDeTabelas() {
        try {
            List<String> tabelas = EditorTabelasService.listarTabelas();
            carregandoCombo = true;
            try {
                DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
                for (String t : tabelas) {
                    model.addElement(t);
                }
                comboTabelas.setModel(model);
                if (!tabelas.isEmpty()) {
                    comboTabelas.setSelectedIndex(0);
                }
            } finally {
                carregandoCombo = false;
            }

            if (!tabelas.isEmpty()) {
                carregarTabelaPorNome(tabelas.get(0));
            } else {
                lblStatusModo.setText("Nenhuma tabela encontrada no schema PUBLIC.");
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro ao listar tabelas do banco H2:\n" + ex.getMessage(),
                    "Erro de Conexão",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void aoSelecionarTabelaCombo() {
        if (carregandoCombo) {
            return;
        }
        Object item = comboTabelas.getSelectedItem();
        if (item == null) {
            return;
        }
        String novaTabela = item.toString();
        if (novaTabela.equals(tabelaSelecionadaAtual) && tableModel.isEditavel()) {
            return;
        }
        if (!confirmarDescarteSeHouverAlteracoes("trocar de tabela")) {
            carregandoCombo = true;
            try {
                if (tabelaSelecionadaAtual != null) {
                    comboTabelas.setSelectedItem(tabelaSelecionadaAtual);
                }
            } finally {
                carregandoCombo = false;
            }
            return;
        }
        carregarTabelaPorNome(novaTabela);
    }

    private void carregarTabelaPorNome(String nomeTabela) {
        encerrarEdicaoCelulaAtiva();
        try {
            EditorTabelasService.TabelaCarregada dados = EditorTabelasService.carregarTabelaEditavel(nomeTabela);
            tabelaSelecionadaAtual = dados.nomeTabela();
            queryField.setText("SELECT * FROM " + dados.nomeTabela());
            tableModel.carregar(dados);
            ajustarLarguraColunas();
            atualizarBarraStatus();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro ao carregar a tabela '" + nomeTabela + "':\n" + ex.getMessage(),
                    "Erro SQL",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void acaoRecarregar() {
        if (!confirmarDescarteSeHouverAlteracoes("recarregar a tabela")) {
            return;
        }
        Object item = comboTabelas.getSelectedItem();
        if (item != null) {
            carregarTabelaPorNome(item.toString());
        } else {
            carregarListaDeTabelas();
        }
    }

    private void acaoExecutarSelectPersonalizado() {
        if (!confirmarDescarteSeHouverAlteracoes("executar uma consulta SELECT personalizada")) {
            return;
        }
        encerrarEdicaoCelulaAtiva();
        String sql = queryField.getText();
        try {
            EditorTabelasService.TabelaCarregada resultado =
                    EditorTabelasService.executarSelectPersonalizado(sql);
            tableModel.carregar(resultado);
            ajustarLarguraColunas();
            atualizarBarraStatus();
        } catch (SecurityException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "Consulta Não Permitida",
                    JOptionPane.WARNING_MESSAGE
            );
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro ao executar consulta SELECT:\n" + ex.getMessage(),
                    "Erro SQL",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void acaoSalvarAlteracoes() {
        encerrarEdicaoCelulaAtiva();

        if (!tableModel.isEditavel()) {
            JOptionPane.showMessageDialog(
                    this,
                    "A visualização atual é resultado de uma consulta SELECT personalizada (somente leitura).\n"
                    + "Selecione uma tabela na caixa 'Tabela:' (ou clique em Recarregar) para editar e salvar registros.",
                    "Modo Somente Leitura",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        Map<Integer, String[]> modificadas = tableModel.obterLinhasModificadas();
        if (modificadas.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Não há alterações pendentes para salvar.",
                    "Sem Alterações",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        try {
            int atualizados = EditorTabelasService.salvarAlteracoes(
                    tableModel.getTabelaCarregada(), modificadas);

            JOptionPane.showMessageDialog(
                    this,
                    atualizados + " registro(s) atualizado(s) com sucesso na tabela "
                    + tableModel.getTabelaCarregada().nomeTabela() + ".",
                    "Alterações Salvas",
                    JOptionPane.INFORMATION_MESSAGE
            );
            carregarTabelaPorNome(tableModel.getTabelaCarregada().nomeTabela());
        } catch (IllegalArgumentException | IllegalStateException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "Alteração Bloqueada por Validação / Integridade",
                    JOptionPane.WARNING_MESSAGE
            );
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro ao salvar alterações no banco H2 (transação revertida):\n" + ex.getMessage(),
                    "Erro ao Salvar",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void acaoVoltar() {
        if (!confirmarDescarteSeHouverAlteracoes("fechar o Editor de Tabelas")) {
            return;
        }
        dispose();
    }

    private boolean confirmarDescarteSeHouverAlteracoes(String acaoDescricao) {
        encerrarEdicaoCelulaAtiva();
        int qtd = tableModel.contarLinhasModificadas();
        if (qtd == 0) {
            return true;
        }
        int resp = JOptionPane.showConfirmDialog(
                this,
                "Existem " + qtd + " linha(s) com alterações não salvas.\n"
                + "Deseja descartar as alterações e " + acaoDescricao + "?",
                "Alterações Não Salvas",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        return resp == JOptionPane.YES_OPTION;
    }

    private void encerrarEdicaoCelulaAtiva() {
        if (jTable.isEditing() && jTable.getCellEditor() != null) {
            jTable.getCellEditor().stopCellEditing();
        }
    }

    private void ajustarLarguraColunas() {
        EditorTabelasService.TabelaCarregada tab = tableModel.getTabelaCarregada();
        if (tab == null) {
            return;
        }
        for (int c = 0; c < tab.colunas().size(); c++) {
            EditorTabelasService.ColunaMeta col = tab.colunas().get(c);
            TableColumn tc = jTable.getColumnModel().getColumn(c);
            int largura = Math.max(110, Math.min(260, col.nome().length() * 10 + 35));
            if (col.tamanho() >= 35 && !col.isDecimal() && !col.isInteiro()) {
                largura = Math.max(largura, 200);
            }
            tc.setPreferredWidth(largura);
        }
    }

    private void atualizarBarraStatus() {
        EditorTabelasService.TabelaCarregada tab = tableModel.getTabelaCarregada();
        if (tab == null) {
            lblStatusModo.setText("Sem tabela carregada");
            lblStatusAlteracoes.setText(" ");
            btnSalvar.setEnabled(false);
            return;
        }

        if (tab.editavel()) {
            String extraTrava = tab.mascaraBloqueada()
                    ? "  |  [TRAVA ATIVA: coluna MASCARA bloqueada pois PlanoDeContas não está vazia]"
                    : "";
            lblStatusModo.setForeground(new Color(18, 105, 45));
            lblStatusModo.setText("MODO EDIÇÃO DIRETA: " + tab.nomeTabela()
                    + " (" + tab.linhas().size() + " registro(s))" + extraTrava);
            int mod = tableModel.contarLinhasModificadas();
            lblStatusAlteracoes.setForeground(mod > 0 ? new Color(180, 90, 0) : Color.DARK_GRAY);
            lblStatusAlteracoes.setText(mod > 0
                    ? "Alterações pendentes: " + mod + " linha(s) — pressione F8 para salvar"
                    : "Nenhuma alteração pendente");
            btnSalvar.setEnabled(true);
        } else {
            lblStatusModo.setForeground(new Color(120, 75, 0));
            lblStatusModo.setText("MODO SOMENTE LEITURA (Consulta SELECT personalizada — "
                    + tab.linhas().size() + " registro(s))");
            lblStatusAlteracoes.setForeground(Color.DARK_GRAY);
            lblStatusAlteracoes.setText("Selecione uma tabela acima para voltar ao modo de edição");
            btnSalvar.setEnabled(false);
        }
    }

    // ==================== TableModel Editável com Controle de Alterações ====================

    private static final class EditableTableModel extends AbstractTableModel {

        private EditorTabelasService.TabelaCarregada tabela;
        private final List<String[]> dadosOriginais = new ArrayList<>();
        private final List<String[]> dadosAtuais = new ArrayList<>();
        private final Set<String> celulasAlteradas = new HashSet<>();

        public void carregar(EditorTabelasService.TabelaCarregada novaTabela) {
            this.tabela = novaTabela;
            dadosOriginais.clear();
            dadosAtuais.clear();
            celulasAlteradas.clear();
            for (String[] linha : novaTabela.linhas()) {
                dadosOriginais.add(Arrays.copyOf(linha, linha.length));
                dadosAtuais.add(Arrays.copyOf(linha, linha.length));
            }
            fireTableStructureChanged();
        }

        public EditorTabelasService.TabelaCarregada getTabelaCarregada() {
            return tabela;
        }

        public boolean isEditavel() {
            return tabela != null && tabela.editavel();
        }

        public boolean isCelulaAlterada(int row, int col) {
            return celulasAlteradas.contains(row + ":" + col);
        }

        public boolean isColunaBloqueada(int col) {
            if (tabela == null || !tabela.editavel()) {
                return true;
            }
            EditorTabelasService.ColunaMeta meta = tabela.colunas().get(col);
            return tabela.mascaraBloqueada() && meta.nome().equalsIgnoreCase("MASCARA");
        }

        @Override
        public int getRowCount() {
            return dadosAtuais.size();
        }

        @Override
        public int getColumnCount() {
            return tabela == null ? 0 : tabela.colunas().size();
        }

        @Override
        public String getColumnName(int column) {
            EditorTabelasService.ColunaMeta col = tabela.colunas().get(column);
            return col.chavePrimaria() ? col.nome() + " [PK]" : col.nome();
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            return dadosAtuais.get(rowIndex)[columnIndex];
        }

        @Override
        public boolean isCellEditable(int rowIndex, int columnIndex) {
            return !isColunaBloqueada(columnIndex);
        }

        @Override
        public void setValueAt(Object aValue, int rowIndex, int columnIndex) {
            if (!isCellEditable(rowIndex, columnIndex)) {
                return;
            }
            String novoValor = (aValue == null) ? "" : aValue.toString();
            String valorOriginal = dadosOriginais.get(rowIndex)[columnIndex];
            dadosAtuais.get(rowIndex)[columnIndex] = novoValor;

            String chave = rowIndex + ":" + columnIndex;
            if (Objects.equals(novoValor, valorOriginal)) {
                celulasAlteradas.remove(chave);
            } else {
                celulasAlteradas.add(chave);
            }
            fireTableCellUpdated(rowIndex, columnIndex);
        }

        public Map<Integer, String[]> obterLinhasModificadas() {
            Map<Integer, String[]> resultado = new HashMap<>();
            for (int r = 0; r < dadosAtuais.size(); r++) {
                if (!Arrays.equals(dadosOriginais.get(r), dadosAtuais.get(r))) {
                    resultado.put(r, Arrays.copyOf(dadosAtuais.get(r), dadosAtuais.get(r).length));
                }
            }
            return resultado;
        }

        public int contarLinhasModificadas() {
            return obterLinhasModificadas().size();
        }
    }

    // ==================== Renderer Visual (Destaque de Edições / Bloqueios) ====================

    private final class EditorCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            int modelRow = table.convertRowIndexToModel(row);
            int modelCol = table.convertColumnIndexToModel(column);

            if (!isSelected) {
                if (tableModel.isCelulaAlterada(modelRow, modelCol)) {
                    c.setBackground(COR_CELULA_EDITADA);
                    c.setForeground(Color.BLACK);
                } else if (tableModel.isColunaBloqueada(modelCol)) {
                    c.setBackground(COR_CELULA_BLOQUEADA);
                    c.setForeground(Color.DARK_GRAY);
                } else {
                    c.setBackground(row % 2 == 0 ? Color.WHITE : new Color(245, 250, 255));
                    c.setForeground(Color.BLACK);
                }
            }
            return c;
        }
    }
}
