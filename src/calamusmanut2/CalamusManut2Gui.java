package calamusmanut2;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;

/**
 * Módulo Raiz do CalamusManut2 (CM2) — Utilitário de Manutenção do Banco H2 do Calamus 2.
 * Interface 100% em Java Swing puro (sem .form), Java 17 LTS + H2 Database.
 */
public class CalamusManut2Gui extends JFrame {

    private final JButton btnCriarBanco = new JButton("1. Criar Banco de Dados  (F2)");
    private final JButton btnDefinirParametros = new JButton("2. Definir Parâmetros Variáveis  (F3)");
    private final JButton btnEditorTabelas = new JButton("3. Editor de Tabelas  (F5)");
    private final JButton btnEsvaziarLancamentos =
            new JButton("4. Esvaziar Lançamentos (Backup em LancamAux)  (F6)");
    private final JButton btnAtualizarStatus = new JButton("Atualizar Status");
    private final JButton btnSair = new JButton("Sair  (F4 / ESC)");

    private final JLabel lblStatusBanco = new JLabel();
    private final JLabel lblCaminhoBanco = new JLabel();
    private final JLabel lblDataInicial = new JLabel();
    private final JLabel lblDataFinal = new JLabel();
    private final JLabel lblMascara = new JLabel();
    private final JLabel lblContagens = new JLabel();

    public CalamusManut2Gui() {
        super("CalamusManut2 (CM2) — Manutenção do Banco H2");
        inicializarInterface();
        configurarAtalhos();
        atualizarPainelStatus();
    }

    private void inicializarInterface() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(820, 520);
        setMinimumSize(new Dimension(780, 480));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // ==================== Cabeçalho ====================
        JPanel painelTopo = new JPanel(new BorderLayout(4, 4));
        painelTopo.setBackground(new Color(28, 56, 92));
        painelTopo.setBorder(new EmptyBorder(14, 18, 14, 18));

        JLabel lblTitulo = new JLabel("CalamusManut2 (CM2)");
        lblTitulo.setFont(new Font("Dialog", Font.BOLD, 22));
        lblTitulo.setForeground(Color.WHITE);

        JLabel lblSubtitulo = new JLabel(
                "Utilitário de Manutenção do Banco de Dados H2 — Compatível com JavaCalamus2 (Java 17 LTS)");
        lblSubtitulo.setFont(new Font("Dialog", Font.PLAIN, 12));
        lblSubtitulo.setForeground(new Color(210, 226, 245));

        painelTopo.add(lblTitulo, BorderLayout.NORTH);
        painelTopo.add(lblSubtitulo, BorderLayout.SOUTH);
        add(painelTopo, BorderLayout.NORTH);

        // ==================== Centro: Menu + Status ====================
        JPanel painelCentro = new JPanel(new GridBagLayout());
        painelCentro.setBorder(new EmptyBorder(8, 14, 4, 14));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.insets = new Insets(4, 4, 4, 4);

        // Painel de Operações (4 botões principais)
        JPanel painelOperacoes = new JPanel(new GridLayout(4, 1, 10, 10));
        painelOperacoes.setBorder(new CompoundBorder(
                new TitledBorder(" Operações Principais "),
                new EmptyBorder(12, 12, 12, 12)
        ));

        estilizarBotaoPrincipal(btnCriarBanco,
                "Cria ./bd/Calamus.mv.db com todas as 6 tabelas oficiais do Calamus 2 vazias.");
        estilizarBotaoPrincipal(btnDefinirParametros,
                "Define Data Inicial, Data Final e Máscara do Plano de Contas em ParametrosVariaveis.");
        estilizarBotaoPrincipal(btnEditorTabelas,
                "Consulta e edita registros diretamente nas tabelas do banco H2 com travas de integridade.");
        estilizarBotaoPrincipal(btnEsvaziarLancamentos,
                "Copia todo o conteúdo de lancamentos para Lancamaux (backup) e esvazia lancamentos em transação única.");

        btnCriarBanco.addActionListener(e -> acaoCriarBanco());
        btnDefinirParametros.addActionListener(e -> acaoAbrirDefinirParametros());
        btnEditorTabelas.addActionListener(e -> acaoAbrirEditorTabelas());
        btnEsvaziarLancamentos.addActionListener(e -> acaoEsvaziarLancamentosComBackup());

        painelOperacoes.add(btnCriarBanco);
        painelOperacoes.add(btnDefinirParametros);
        painelOperacoes.add(btnEditorTabelas);
        painelOperacoes.add(btnEsvaziarLancamentos);

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0.55;
        gbc.weighty = 1.0;
        painelCentro.add(painelOperacoes, gbc);

        // Painel de Status do Banco Local
        JPanel painelStatus = new JPanel(new GridBagLayout());
        painelStatus.setBorder(new CompoundBorder(
                new TitledBorder(" Estado Atual do Banco Local (./bd/Calamus.mv.db) "),
                new EmptyBorder(10, 12, 10, 12)
        ));

        GridBagConstraints gs = new GridBagConstraints();
        gs.anchor = GridBagConstraints.WEST;
        gs.fill = GridBagConstraints.HORIZONTAL;
        gs.weightx = 1.0;
        gs.insets = new Insets(4, 2, 4, 2);

        lblStatusBanco.setFont(new Font("Dialog", Font.BOLD, 13));
        lblCaminhoBanco.setFont(new Font("Dialog", Font.PLAIN, 11));
        lblCaminhoBanco.setForeground(new Color(80, 80, 80));

        Font fonteInfo = new Font("Dialog", Font.PLAIN, 12);
        lblDataInicial.setFont(fonteInfo);
        lblDataFinal.setFont(fonteInfo);
        lblMascara.setFont(fonteInfo);
        lblContagens.setFont(new Font("Dialog", Font.PLAIN, 11));

        gs.gridy = 0;
        painelStatus.add(lblStatusBanco, gs);
        gs.gridy = 1;
        painelStatus.add(lblCaminhoBanco, gs);
        gs.gridy = 2;
        gs.insets = new Insets(10, 2, 4, 2);
        painelStatus.add(lblDataInicial, gs);
        gs.gridy = 3;
        gs.insets = new Insets(4, 2, 4, 2);
        painelStatus.add(lblDataFinal, gs);
        gs.gridy = 4;
        painelStatus.add(lblMascara, gs);
        gs.gridy = 5;
        gs.insets = new Insets(10, 2, 4, 2);
        gs.weighty = 1.0;
        gs.anchor = GridBagConstraints.NORTHWEST;
        painelStatus.add(lblContagens, gs);

        gbc.gridx = 1;
        gbc.gridy = 0;
        gbc.weightx = 0.45;
        gbc.weighty = 1.0;
        painelCentro.add(painelStatus, gbc);

        add(painelCentro, BorderLayout.CENTER);

        // ==================== Rodapé ====================
        JPanel painelRodape = new JPanel(new BorderLayout());
        painelRodape.setBorder(new EmptyBorder(4, 18, 12, 18));

        JLabel lblAtalhos = new JLabel(
                "Atalhos: F2 Criar Banco | F3 Parâmetros | F5 Editor | F6 Esvaziar Lançamentos | F4 / ESC Sair");
        lblAtalhos.setFont(new Font("Dialog", Font.ITALIC, 11));
        lblAtalhos.setForeground(Color.DARK_GRAY);

        JPanel botoesRodape = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnAtualizarStatus.setFocusable(false);
        btnAtualizarStatus.addActionListener(e -> atualizarPainelStatus());

        btnSair.setFocusable(false);
        btnSair.addActionListener(e -> acaoSair());

        botoesRodape.add(btnAtualizarStatus);
        botoesRodape.add(btnSair);

        painelRodape.add(lblAtalhos, BorderLayout.WEST);
        painelRodape.add(botoesRodape, BorderLayout.EAST);
        add(painelRodape, BorderLayout.SOUTH);
    }

    private void estilizarBotaoPrincipal(JButton botao, String tooltip) {
        botao.setFont(new Font("Dialog", Font.BOLD, 14));
        botao.setHorizontalAlignment(SwingConstants.LEFT);
        botao.setMargin(new Insets(12, 16, 12, 16));
        botao.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        botao.setToolTipText(tooltip);
    }

    private void configurarAtalhos() {
        registrarAtalho(KeyEvent.VK_F2, "criarBancoF2", this::acaoCriarBanco);
        registrarAtalho(KeyEvent.VK_F3, "definirParamF3", this::acaoAbrirDefinirParametros);
        registrarAtalho(KeyEvent.VK_F5, "editorTabelasF5", this::acaoAbrirEditorTabelas);
        registrarAtalho(KeyEvent.VK_F6, "esvaziarLancF6", this::acaoEsvaziarLancamentosComBackup);
        registrarAtalho(KeyEvent.VK_F4, "sairF4", this::acaoSair);
        registrarAtalho(KeyEvent.VK_ESCAPE, "sairEsc", this::acaoSair);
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

    // ==================== Ação 1: Criar Banco de Dados ====================

    private void acaoCriarBanco() {
        if (SelectApp.bancoExiste()) {
            int opcao = JOptionPane.showConfirmDialog(
                    this,
                    "O arquivo '" + SelectApp.DB_FILE.toAbsolutePath().normalize() + "' já existe!\n\n"
                    + "Se continuar, o banco atual será EXCLUÍDO e recriado completamente VAZIO.\n"
                    + "Todos os dados existentes neste arquivo serão perdidos permanentemente.\n\n"
                    + "Deseja realmente recriar e sobrescrever o banco de dados?",
                    "Confirmar Recriação do Banco de Dados",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );
            if (opcao != JOptionPane.YES_OPTION) {
                return;
            }
        }

        try {
            SelectApp.ResultadoCriacaoBanco resultado = SelectApp.criarBancoVazio();
            atualizarPainelStatus();
            exibirResumoCriacaoBanco(resultado);
        } catch (IOException | SQLException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro ao criar o banco de dados H2:\n" + ex.getMessage(),
                    "Erro na Criação do Banco",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void exibirResumoCriacaoBanco(SelectApp.ResultadoCriacaoBanco resultado) {
        StringBuilder sb = new StringBuilder();
        sb.append("Banco de dados H2 criado com sucesso (todas as tabelas vazias)!\n\n");
        sb.append("Arquivo gerado:\n  ").append(resultado.arquivoBanco()).append("\n\n");
        sb.append("Tabelas criadas (").append(resultado.tabelas().size()).append("):\n");
        for (SelectApp.ResumoTabelaCriada tab : resultado.tabelas()) {
            sb.append(String.format("  - %-22s | %2d colunas | PK: %s | 0 registros%n",
                    tab.nomeTabela(), tab.quantidadeColunas(), tab.chavePrimaria()));
        }
        sb.append("\nInstruções para substituir o banco no JavaCalamus2:\n");
        sb.append("  1. Feche completamente o aplicativo JavaCalamus2 (se estiver aberto).\n");
        sb.append("  2. (Opcional) Defina os Parâmetros Variáveis no Botão 2 antes de copiar.\n");
        sb.append("  3. Faça uma cópia de segurança do arquivo atual em JavaCalamus2\\bd\\Calamus.mv.db (se existir).\n");
        sb.append("  4. Copie o arquivo gerado acima (bd\\Calamus.mv.db) para a pasta JavaCalamus2\\bd\\,\n");
        sb.append("     substituindo o banco sem tabelas ou anterior.\n");
        sb.append("  5. Abra o JavaCalamus2 normalmente — o sistema reconhecerá o banco imediatamente.");

        JTextArea area = new JTextArea(sb.toString(), 18, 68);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        area.setCaretPosition(0);

        JScrollPane scroll = new JScrollPane(area);
        JOptionPane.showMessageDialog(
                this,
                scroll,
                "Banco de Dados Criado com Sucesso",
                JOptionPane.INFORMATION_MESSAGE
        );
    }

    // ==================== Ação 2: Definir Parâmetros Variáveis ====================

    private void acaoAbrirDefinirParametros() {
        if (!verificarBancoExistenteParaModulo("Definir Parâmetros Variáveis")) {
            return;
        }
        DefinirParametrosGui dialog = new DefinirParametrosGui(this);
        dialog.setVisible(true);
        atualizarPainelStatus();
    }

    // ==================== Ação 3: Editor de Tabelas ====================

    private void acaoAbrirEditorTabelas() {
        if (!verificarBancoExistenteParaModulo("Editor de Tabelas")) {
            return;
        }
        EditorTabelasGui editor = new EditorTabelasGui();
        editor.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                atualizarPainelStatus();
            }
        });
        editor.setVisible(true);
    }

    // ==================== Ação 4: Esvaziar Lançamentos (Backup em LancamAux) ====================

    private void acaoEsvaziarLancamentosComBackup() {
        if (!verificarBancoExistenteParaModulo("Esvaziar Lançamentos (Backup em LancamAux)")) {
            return;
        }

        int qtdLancamentos;
        int qtdLancamAux;
        try (Connection conn = SelectApp.connectExistente()) {
            qtdLancamentos = SelectApp.contarRegistros(conn, "lancamentos");
            qtdLancamAux = SelectApp.contarRegistros(conn, "Lancamaux");
        } catch (SQLException ex) {
            exibirErroEsvaziamentoSql("consultar a contagem atual de registros", ex);
            return;
        }

        if (qtdLancamentos == 0) {
            JOptionPane.showMessageDialog(
                    this,
                    "A tabela 'lancamentos' já está vazia (0 registros).\n\n"
                    + "Nenhuma alteração foi executada e o conteúdo atual de 'lancamaux' ("
                    + qtdLancamAux + " registro(s)) foi preservado.",
                    "Tabela Lançamentos Vazia",
                    JOptionPane.INFORMATION_MESSAGE
            );
            atualizarPainelStatus();
            return;
        }

        String mensagemConfirmacao =
                "Quantidade atual de registros em 'lancamentos': " + qtdLancamentos + "\n"
                + "Quantidade atual de registros em 'lancamaux': " + qtdLancamAux + "\n\n"
                + "Ao confirmar esta operação:\n"
                + "  1. Todo o conteúdo atual de 'lancamentos' (" + qtdLancamentos + " registro(s)) será copiado para 'lancamaux',\n"
                + "     SUBSTITUINDO completamente o conteúdo anterior de 'lancamaux'.\n"
                + "  2. Somente após validar a cópia exata, a tabela 'lancamentos' será esvaziada.\n"
                + "  3. O Plano de Contas, os Históricos e os Parâmetros permanecerão intactos.\n\n"
                + "Deseja realmente fazer o backup em 'lancamaux' e esvaziar 'lancamentos'?";

        Object[] opcoes = {"Sim", "Não"};
        int escolha = JOptionPane.showOptionDialog(
                this,
                mensagemConfirmacao,
                "Confirmar Esvaziamento de Lançamentos (Backup em LancamAux)",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                opcoes,
                opcoes[1] // opção padrão: "Não"
        );
        if (escolha != JOptionPane.YES_OPTION) {
            return;
        }

        btnEsvaziarLancamentos.setEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            SelectApp.ResultadoEsvaziamentoLancamentos res =
                    SelectApp.esvaziarLancamentosComBackupEmLancamAux();
            atualizarPainelStatus();

            JOptionPane.showMessageDialog(
                    this,
                    "Operação concluída com sucesso em transação única (commit + CHECKPOINT SYNC)!\n\n"
                    + "• Backup copiado para 'lancamaux': " + res.registrosCopiadosParaAux() + " registro(s)\n"
                    + "• Registros removidos de 'lancamentos': " + res.registrosRemovidosLancamentos() + " registro(s)\n"
                    + "• Estado atual: 'lancamentos' vazia (0 registros) | Plano de Contas e Históricos preservados.",
                    "Lançamentos Esvaziados com Backup",
                    JOptionPane.INFORMATION_MESSAGE
            );
        } catch (SQLException ex) {
            atualizarPainelStatus();
            exibirErroEsvaziamentoSql("esvaziar 'lancamentos' com backup em 'lancamaux'", ex);
        } catch (RuntimeException ex) {
            atualizarPainelStatus();
            String detalhe = ex.getClass().getName() + ": " + ex.getMessage();
            System.err.println("Erro inesperado ao esvaziar lancamentos (rollback executado): " + detalhe);
            JOptionPane.showMessageDialog(
                    this,
                    "Erro inesperado ao esvaziar 'lancamentos'.\n"
                    + "O rollback foi executado e a tabela 'lancamentos' foi mantida intacta.\n\n"
                    + "Motivo técnico:\n" + detalhe,
                    "Erro no Esvaziamento de Lançamentos",
                    JOptionPane.ERROR_MESSAGE
            );
        } finally {
            setCursor(Cursor.getDefaultCursor());
            btnEsvaziarLancamentos.setEnabled(true);
        }
    }

    private void exibirErroEsvaziamentoSql(String operacao, SQLException ex) {
        String detalhe = "Mensagem: " + ex.getMessage()
                + "\nSQLState: " + ex.getSQLState()
                + "\nErrorCode: " + ex.getErrorCode();
        System.err.println("Erro SQL ao " + operacao + " (rollback executado): " + detalhe.replace("\n", " | "));
        JOptionPane.showMessageDialog(
                this,
                "Erro ao " + operacao + " no banco H2.\n"
                + "O rollback foi executado e a tabela 'lancamentos' foi mantida intacta.\n\n"
                + "Detalhes técnicos:\n" + detalhe,
                "Erro SQL no Banco H2",
                JOptionPane.ERROR_MESSAGE
        );
    }

    private boolean verificarBancoExistenteParaModulo(String nomeModulo) {
        if (!SelectApp.bancoExiste()) {
            JOptionPane.showMessageDialog(
                    this,
                    "O banco de dados './bd/Calamus.mv.db' ainda não existe nesta pasta.\n\n"
                    + "Para usar o módulo '" + nomeModulo + "', execute primeiro o botão\n"
                    + "'1. Criar Banco de Dados' ou copie um arquivo Calamus.mv.db existente para a pasta 'bd/'.",
                    "Banco de Dados Não Encontrado",
                    JOptionPane.WARNING_MESSAGE
            );
            return false;
        }
        return true;
    }

    // ==================== Atualização do Painel de Status ====================

    public void atualizarPainelStatus() {
        lblCaminhoBanco.setText("<html>Caminho: " + SelectApp.DB_FILE.toAbsolutePath().normalize() + "</html>");

        if (!SelectApp.bancoExiste()) {
            lblStatusBanco.setText("Status: Banco NÃO encontrado");
            lblStatusBanco.setForeground(new Color(180, 40, 40));
            lblDataInicial.setText("Data Inicial: (banco ausente)");
            lblDataFinal.setText("Data Final: (banco ausente)");
            lblMascara.setText("Máscara: (banco ausente)");
            lblContagens.setText("<html><i>Use o Botão 1 para gerar ./bd/Calamus.mv.db vazio<br>"
                    + "ou copie um banco existente para a pasta bd/.</i></html>");
            return;
        }

        try (Connection conn = SelectApp.connectExistente()) {
            lblStatusBanco.setText("Status: Banco H2 pronto e acessível");
            lblStatusBanco.setForeground(new Color(18, 120, 48));

            ParametrosVarService.ParamVarRegistro pv = ParametrosVarService.buscarAtual(conn);
            if (pv == null) {
                lblDataInicial.setText("Data Inicial: (não definida)");
                lblDataFinal.setText("Data Final: (não definida)");
                lblMascara.setText("Máscara: (não definida)");
            } else {
                String ini = pv.periodoInicio().isEmpty()
                        ? "(em branco)"
                        : ValidadorData.formatarParaExibicao(pv.periodoInicio());
                String fim = pv.periodoFim().isEmpty()
                        ? "(em branco)"
                        : ValidadorData.formatarParaExibicao(pv.periodoFim());
                String masc = pv.mascara().isEmpty() ? "(em branco)" : pv.mascara();
                lblDataInicial.setText("Data Inicial: " + ini);
                lblDataFinal.setText("Data Final: " + fim);
                lblMascara.setText("Máscara: " + masc);
            }

            int qtdPlano = SelectApp.contarRegistros(conn, "planodecontas");
            int qtdHist = SelectApp.contarRegistros(conn, "historicos");
            int qtdLanc = SelectApp.contarRegistros(conn, "lancamentos");
            int qtdAux = SelectApp.contarRegistros(conn, "Lancamaux");
            int qtdFix = SelectApp.contarRegistros(conn, "parametrosfixos");
            int qtdVar = SelectApp.contarRegistros(conn, "parametrosvariaveis");

            String estadoMasc = (qtdPlano > 0)
                    ? "<b>Máscara bloqueada</b> (PlanoDeContas não vazio)"
                    : "Máscara liberada para alteração";

            lblContagens.setText("<html>"
                    + "Registros nas tabelas:<br>"
                    + "• ParametrosFixos: " + qtdFix + " &nbsp;|&nbsp; ParametrosVariaveis: " + qtdVar + "<br>"
                    + "• PlanoDeContas: " + qtdPlano + " &nbsp;|&nbsp; Historicos: " + qtdHist + "<br>"
                    + "• Lancamentos: " + qtdLanc + " &nbsp;|&nbsp; Lancamaux: " + qtdAux + "<br><br>"
                    + estadoMasc
                    + "</html>");
        } catch (SQLException ex) {
            lblStatusBanco.setText("Status: Erro ao ler banco H2");
            lblStatusBanco.setForeground(new Color(180, 40, 40));
            lblDataInicial.setText("Data Inicial: —");
            lblDataFinal.setText("Data Final: —");
            lblMascara.setText("Máscara: —");
            lblContagens.setText("<html><font color='#990000'>Detalhe: " + ex.getMessage() + "</font></html>");
        }
    }

    private void acaoSair() {
        dispose();
        System.exit(0);
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // mantém Look & Feel padrão da JVM
        }
        SwingUtilities.invokeLater(() -> {
            CalamusManut2Gui app = new CalamusManut2Gui();
            app.setVisible(true);
        });
    }
}
