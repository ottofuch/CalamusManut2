package calamusmanut2;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.sql.Connection;
import java.sql.SQLException;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

/**
 * Botão 2 — Definir Parâmetros Variáveis (DefinirParametrosGui).
 * Swing 100% em código Java puro (sem .form), DISPOSE_ON_CLOSE, atalhos F4 / ESC e F8.
 *
 * Regras aplicadas via ParametrosVarService:
 * - Data Inicial (8 colunas, máx. 8 dígitos) e Data Final (8 colunas, máx. 8 dígitos):
 *   aceita digitação em aaaammdd (8 dígitos) ou ddmmaa (6 dígitos), normalizando e exibindo
 *   sempre em aaaammdd (entre 20000101 e 20991231) ao sair do campo (focusLost) ou gravar (F8).
 * - Data Final deve ser estritamente posterior à Data Inicial.
 * - Máscara (20 colunas, máx. 20 caracteres): apenas letra 'X' (maiúscula; 'x' convertido
 *   automaticamente para 'X') e ponto (.), iniciando com um único 'X' (ex.: X.XX.XX.XXX).
 * - Bloqueio da Máscara apenas quando PlanoDeContas contiver ao menos 1 registro.
 * - Bloqueio de recuo da Data Final quando Lancamentos possuir registros posteriores à nova data final.
 */
public class DefinirParametrosGui extends JDialog {

    private static final int TAMANHO_DATA = 8;
    private static final int TAMANHO_MASCARA = 20;

    private static final Color COR_EDITAVEL = Color.WHITE;
    private static final Color COR_BLOQUEADO = new Color(230, 230, 230);
    private static final Color COR_OK = new Color(18, 120, 48);
    private static final Color COR_ERRO = new Color(180, 35, 35);
    private static final Color COR_AVISO = new Color(165, 95, 0);

    private final JTextField txtDataInicial = new JTextField(TAMANHO_DATA);
    private final JTextField txtDataFinal = new JTextField(TAMANHO_DATA);
    private final JTextField txtMascara = new JTextField(TAMANHO_MASCARA);

    private final JLabel lblPreviewDataInicial = new JLabel(" ");
    private final JLabel lblPreviewDataFinal = new JLabel(" ");
    private final JLabel lblPreviewMascara = new JLabel(" ");
    private final JLabel lblStatusTravaMascara = new JLabel(" ");
    private final JLabel lblInfoLancamentos = new JLabel(" ");

    private final JButton btnGravar = new JButton("Gravar  (F8)");
    private final JButton btnRestaurar = new JButton("Restaurar");
    private final JButton btnVoltar = new JButton("Voltar  (F4 / ESC)");

    private boolean mascaraBloqueada = false;
    private int qtdPlanoDeContas = 0;
    private boolean atualizacaoInterna = false;

    public DefinirParametrosGui(Frame owner) {
        super(owner, "CalamusManut2 — Definir Parâmetros Variáveis", true);
        inicializarInterface();
        configurarFiltrosDeDocumento();
        configurarEventosEAtalhos();
        carregarDadosDoBanco();
    }

    private void inicializarInterface() {
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        // ==================== Cabeçalho ====================
        JPanel topo = new JPanel(new BorderLayout(0, 4));
        topo.setBackground(new Color(28, 56, 92));
        topo.setBorder(new EmptyBorder(12, 16, 12, 16));

        JLabel lblTitulo = new JLabel("Definir Parâmetros Variáveis");
        lblTitulo.setFont(new Font("Dialog", Font.BOLD, 17));
        lblTitulo.setForeground(Color.WHITE);

        JLabel lblSub = new JLabel(
                "Datas aceitam aaaammdd (8 dígitos) ou ddmmaa (6 dígitos) e são exibidas/gravadas como aaaammdd (20000101 a 20991231).");
        lblSub.setFont(new Font("Dialog", Font.PLAIN, 11));
        lblSub.setForeground(new Color(210, 226, 245));

        topo.add(lblTitulo, BorderLayout.NORTH);
        topo.add(lblSub, BorderLayout.SOUTH);
        add(topo, BorderLayout.NORTH);

        // ==================== Formulário ====================
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new CompoundBorder(
                new EmptyBorder(8, 14, 4, 14),
                new CompoundBorder(
                        new TitledBorder(" Configuração do Exercício e da Máscara Contábil "),
                        new EmptyBorder(12, 14, 12, 14)
                )
        ));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 3, 6);
        gbc.anchor = GridBagConstraints.WEST;

        Font fonteLabel = new Font("Dialog", Font.BOLD, 12);
        Font fonteCampo = new Font(Font.MONOSPACED, Font.PLAIN, 14);
        Font fonteDica = new Font("Dialog", Font.ITALIC, 11);

        configurarCampoTexto(txtDataInicial, TAMANHO_DATA, fonteCampo,
                "Digite aaaammdd (ex.: 20251231) ou ddmmaa (ex.: 311225). Máximo 8 dígitos.");
        configurarCampoTexto(txtDataFinal, TAMANHO_DATA, fonteCampo,
                "Digite aaaammdd (ex.: 20261231) ou ddmmaa (ex.: 311226). Máximo 8 dígitos.");
        configurarCampoTexto(txtMascara, TAMANHO_MASCARA, fonteCampo,
                "Apenas letra 'X' (x convertido para X) e ponto (.), ex.: X.XX.XX.XXX. Máximo 20 caracteres.");

        // Linha 0: Data Inicial
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 1;
        gbc.weightx = 0.0;
        gbc.fill = GridBagConstraints.NONE;
        JLabel lIni = new JLabel("Data Inicial do Exercício *:");
        lIni.setFont(fonteLabel);
        form.add(lIni, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.0;
        gbc.fill = GridBagConstraints.NONE;
        form.add(txtDataInicial, gbc);

        gbc.gridx = 2;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        lblPreviewDataInicial.setFont(fonteDica);
        form.add(lblPreviewDataInicial, gbc);

        // Linha 1: Dica Data Inicial
        gbc.gridx = 1;
        gbc.gridy = 1;
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 6, 10, 6);
        JLabel dicaIni = new JLabel(
                "<html>Final do exercício anterior (saldos iniciais). Digite <b>ddmmaa</b> (ex.: 311225) ou <b>aaaammdd</b> (ex.: 20251231).</html>");
        dicaIni.setFont(fonteDica);
        dicaIni.setForeground(Color.DARK_GRAY);
        form.add(dicaIni, gbc);

        // Linha 2: Data Final
        gbc.gridwidth = 1;
        gbc.insets = new Insets(6, 6, 3, 6);
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.weightx = 0.0;
        gbc.fill = GridBagConstraints.NONE;
        JLabel lFim = new JLabel("Data Final do Exercício *:");
        lFim.setFont(fonteLabel);
        form.add(lFim, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.0;
        gbc.fill = GridBagConstraints.NONE;
        form.add(txtDataFinal, gbc);

        gbc.gridx = 2;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        lblPreviewDataFinal.setFont(fonteDica);
        form.add(lblPreviewDataFinal, gbc);

        // Linha 3: Dica Data Final
        gbc.gridx = 1;
        gbc.gridy = 3;
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 6, 10, 6);
        JLabel dicaFim = new JLabel(
                "<html>Posterior à Data Inicial (ex.: 311226 → 20261231). Pode ser estendida para o ano seguinte;<br>"
                + "o recuo é bloqueado se houver lançamentos com data posterior à nova Data Final.</html>");
        dicaFim.setFont(fonteDica);
        dicaFim.setForeground(Color.DARK_GRAY);
        form.add(dicaFim, gbc);

        // Linha 4: Máscara
        gbc.gridwidth = 1;
        gbc.insets = new Insets(6, 6, 3, 6);
        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.weightx = 0.0;
        gbc.fill = GridBagConstraints.NONE;
        JLabel lMasc = new JLabel("Máscara do Plano de Contas *:");
        lMasc.setFont(fonteLabel);
        form.add(lMasc, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.0;
        gbc.fill = GridBagConstraints.NONE;
        form.add(txtMascara, gbc);

        gbc.gridx = 2;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        lblPreviewMascara.setFont(new Font("Dialog", Font.BOLD, 11));
        form.add(lblPreviewMascara, gbc);

        // Linha 5: Dica Máscara
        gbc.gridx = 1;
        gbc.gridy = 5;
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 6, 8, 6);
        JLabel dicaMasc = new JLabel(
                "<html>Máx. 20 caracteres, apenas <b>X</b> e ponto (.), iniciando com um único <b>X</b> (ex.: <b>X.XX.XX.XXX</b> → R.TT.TT.AAA).</html>");
        dicaMasc.setFont(fonteDica);
        dicaMasc.setForeground(Color.DARK_GRAY);
        form.add(dicaMasc, gbc);

        // Linha 6: Status de trava da Máscara e Lançamentos
        gbc.gridx = 0;
        gbc.gridy = 6;
        gbc.gridwidth = 3;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(10, 6, 4, 6);
        JPanel painelAvisos = new JPanel(new BorderLayout(4, 4));
        painelAvisos.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(195, 205, 215)),
                new EmptyBorder(8, 10, 8, 10)
        ));
        painelAvisos.setBackground(new Color(246, 248, 250));
        lblStatusTravaMascara.setFont(new Font("Dialog", Font.BOLD, 12));
        lblInfoLancamentos.setFont(new Font("Dialog", Font.PLAIN, 11));
        painelAvisos.add(lblStatusTravaMascara, BorderLayout.NORTH);
        painelAvisos.add(lblInfoLancamentos, BorderLayout.SOUTH);
        form.add(painelAvisos, gbc);

        add(form, BorderLayout.CENTER);

        // ==================== Barra de Botões ====================
        JPanel rodape = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        rodape.setBorder(new EmptyBorder(0, 12, 6, 12));

        btnGravar.setFont(new Font("Dialog", Font.BOLD, 12));
        btnRestaurar.setFocusable(false);
        btnVoltar.setFocusable(false);

        rodape.add(btnGravar);
        rodape.add(btnRestaurar);
        rodape.add(btnVoltar);
        add(rodape, BorderLayout.SOUTH);

        // Calcula o tamanho real dos componentes com pack() e garante folga confortável
        pack();
        int larguraFinal = Math.max(getWidth() + 40, 760);
        int alturaFinal = Math.max(getHeight() + 16, 460);
        setSize(larguraFinal, alturaFinal);
        setMinimumSize(new Dimension(larguraFinal, alturaFinal));
        setLocationRelativeTo(getOwner());
    }

    /**
     * Garante largura visível exata em colunas, margens internas confortáveis,
     * editabilidade e minimumSize == preferredSize para impedir que o GridBagLayout
     * comprima o JTextField para "[]".
     */
    private void configurarCampoTexto(JTextField campo, int colunas, Font fonte, String tooltip) {
        campo.setColumns(colunas);
        campo.setFont(fonte);
        campo.setMargin(new Insets(3, 6, 3, 6));
        campo.setEditable(true);
        campo.setEnabled(true);
        campo.setBackground(COR_EDITAVEL);
        campo.setToolTipText(tooltip);

        Dimension pref = campo.getPreferredSize();
        campo.setMinimumSize(new Dimension(pref.width, Math.max(pref.height, 28)));
    }

    private void configurarFiltrosDeDocumento() {
        aplicarFiltro(txtDataInicial, TAMANHO_DATA, ModoFiltro.APENAS_DIGITOS);
        aplicarFiltro(txtDataFinal, TAMANHO_DATA, ModoFiltro.APENAS_DIGITOS);
        aplicarFiltro(txtMascara, TAMANHO_MASCARA, ModoFiltro.MASCARA_X_PONTO);
    }

    private enum ModoFiltro {
        APENAS_DIGITOS,
        MASCARA_X_PONTO
    }

    private void aplicarFiltro(JTextField campo, int maxCaracteres, ModoFiltro modo) {
        ((AbstractDocument) campo.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr)
                    throws BadLocationException {
                if (text == null) {
                    return;
                }
                if (atualizacaoInterna) {
                    super.insertString(fb, offset, text, attr);
                    return;
                }
                String filtrado = filtrarEntrada(text, modo);
                int disponivel = maxCaracteres - fb.getDocument().getLength();
                if (disponivel <= 0 || filtrado.isEmpty()) {
                    return;
                }
                if (filtrado.length() > disponivel) {
                    filtrado = filtrado.substring(0, disponivel);
                }
                super.insertString(fb, offset, filtrado, attr);
            }

            @Override
            public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                    throws BadLocationException {
                if (text == null) {
                    super.replace(fb, offset, length, null, attrs);
                    return;
                }
                if (atualizacaoInterna) {
                    super.replace(fb, offset, length, text, attrs);
                    return;
                }
                String filtrado = filtrarEntrada(text, modo);
                int tamanhoAposRemocao = fb.getDocument().getLength() - length;
                int disponivel = maxCaracteres - tamanhoAposRemocao;
                if (disponivel <= 0) {
                    if (length > 0 && filtrado.isEmpty()) {
                        super.replace(fb, offset, length, "", attrs);
                    }
                    return;
                }
                if (filtrado.length() > disponivel) {
                    filtrado = filtrado.substring(0, disponivel);
                }
                super.replace(fb, offset, length, filtrado, attrs);
            }
        });
    }

    private static String filtrarEntrada(String texto, ModoFiltro modo) {
        StringBuilder sb = new StringBuilder(texto.length());
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (modo == ModoFiltro.APENAS_DIGITOS) {
                if (c >= '0' && c <= '9') {
                    sb.append(c);
                }
            } else {
                if (c == 'X' || c == 'x') {
                    sb.append('X');
                } else if (c == '.') {
                    sb.append('.');
                }
            }
        }
        return sb.toString();
    }

    private void definirTextoInterno(JTextField campo, String valor) {
        atualizacaoInterna = true;
        try {
            campo.setText(valor == null ? "" : valor);
        } finally {
            atualizacaoInterna = false;
        }
    }

    private void configurarEventosEAtalhos() {
        btnGravar.addActionListener(e -> acaoGravar());
        btnRestaurar.addActionListener(e -> carregarDadosDoBanco());
        btnVoltar.addActionListener(e -> dispose());

        // Normalização de datas ao sair do campo: transforma ddmmaa -> aaaammdd e mantém aaaammdd
        txtDataInicial.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                normalizarCampoDataNaTela(txtDataInicial, lblPreviewDataInicial);
            }
        });
        txtDataFinal.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                normalizarCampoDataNaTela(txtDataFinal, lblPreviewDataFinal);
            }
        });
        txtMascara.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                if (!mascaraBloqueada) {
                    String norm = ValidadorMascara.normalizarMascara(txtMascara.getText());
                    if (!norm.equals(txtMascara.getText())) {
                        definirTextoInterno(txtMascara, norm);
                    }
                    atualizarPreviewMascara();
                }
            }
        });

        // Pré-visualização em tempo real da estrutura da máscara (ex.: R.TT.TT.AAA)
        txtMascara.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                atualizarPreviewMascara();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                atualizarPreviewMascara();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                atualizarPreviewMascara();
            }
        });

        // Atalhos globais: F4, ESC e F8
        registrarAtalho(KeyEvent.VK_F4, "voltarF4", this::dispose);
        registrarAtalho(KeyEvent.VK_ESCAPE, "voltarEsc", this::dispose);
        registrarAtalho(KeyEvent.VK_F8, "gravarF8", this::acaoGravar);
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

    /**
     * Normaliza a data digitada (aaaammdd ou ddmmaa) e exibe sempre como aaaammdd no campo.
     * Exemplo: "251226" -> "20261225"; "20261225" permanece "20261225".
     */
    private void normalizarCampoDataNaTela(JTextField campo, JLabel lblPreview) {
        String texto = campo.getText().trim();
        if (texto.isEmpty()) {
            lblPreview.setText(" ");
            return;
        }
        String norm = ValidadorData.paraAAAAMMDD(texto);
        if (norm != null) {
            if (!norm.equals(texto)) {
                definirTextoInterno(campo, norm);
            }
            lblPreview.setForeground(COR_OK);
            lblPreview.setText("Válida (aaaammdd): " + norm);
        } else {
            lblPreview.setForeground(COR_ERRO);
            lblPreview.setText("Data inválida (use aaaammdd ou ddmmaa)");
        }
    }

    private void atualizarPreviewMascara() {
        if (mascaraBloqueada) {
            lblPreviewMascara.setForeground(COR_AVISO);
            lblPreviewMascara.setText("Bloqueada (PlanoDeContas não vazio)");
            return;
        }
        String texto = txtMascara.getText().trim();
        if (texto.isEmpty()) {
            lblPreviewMascara.setText(" ");
            return;
        }
        String erro = ValidadorMascara.validarMascara(texto);
        if (erro == null) {
            String estrutura = ValidadorMascara.gerarEstruturaSimbolica(texto);
            int graus = texto.split("\\.", -1).length;
            lblPreviewMascara.setForeground(COR_OK);
            lblPreviewMascara.setText("Estrutura: " + estrutura + " (" + graus + " graus)");
        } else {
            lblPreviewMascara.setForeground(COR_ERRO);
            lblPreviewMascara.setText("Formato inválido");
        }
    }

    private void carregarDadosDoBanco() {
        try (Connection conn = SelectApp.connectExistente()) {
            ParametrosVarService.ParamVarRegistro reg = ParametrosVarService.buscarAtual(conn);
            qtdPlanoDeContas = ParametrosVarService.contarPlanoDeContas(conn);
            mascaraBloqueada = qtdPlanoDeContas > 0;
            int qtdLanc = SelectApp.contarRegistros(conn, "lancamentos");

            if (reg != null) {
                definirTextoInterno(txtDataInicial, normalizarSeValida(reg.periodoInicio()));
                definirTextoInterno(txtDataFinal, normalizarSeValida(reg.periodoFim()));
                definirTextoInterno(txtMascara, reg.mascara());
            } else {
                definirTextoInterno(txtDataInicial, "");
                definirTextoInterno(txtDataFinal, "");
                definirTextoInterno(txtMascara, "");
            }

            txtDataInicial.setEditable(true);
            txtDataInicial.setEnabled(true);
            txtDataFinal.setEditable(true);
            txtDataFinal.setEnabled(true);

            txtMascara.setEnabled(true);
            txtMascara.setEditable(!mascaraBloqueada);
            txtMascara.setBackground(mascaraBloqueada ? COR_BLOQUEADO : COR_EDITAVEL);

            if (mascaraBloqueada) {
                lblStatusTravaMascara.setForeground(COR_AVISO);
                lblStatusTravaMascara.setText(
                        "Máscara BLOQUEADA: PlanoDeContas já possui " + qtdPlanoDeContas
                        + " registro(s). Só é possível alterar com PlanoDeContas vazia.");
            } else {
                lblStatusTravaMascara.setForeground(COR_OK);
                lblStatusTravaMascara.setText(
                        "Máscara LIBERADA: tabela PlanoDeContas está vazia (0 registros).");
            }

            if (qtdLanc > 0) {
                ParametrosVarService.InfoLancamentosPosteriores infoTodas =
                        ParametrosVarService.buscarLancamentosPosteriores(conn, "00000000");
                lblInfoLancamentos.setText(
                        "Tabela Lancamentos: " + qtdLanc + " registro(s) | Última data lançada: "
                        + infoTodas.maiorDataAAAAMMDD());
            } else {
                lblInfoLancamentos.setText("Tabela Lancamentos: vazia (0 registros).");
            }

            normalizarCampoDataNaTela(txtDataInicial, lblPreviewDataInicial);
            normalizarCampoDataNaTela(txtDataFinal, lblPreviewDataFinal);
            atualizarPreviewMascara();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro ao carregar Parâmetros Variáveis do H2:\n" + ex.getMessage(),
                    "Erro de Leitura",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private static String normalizarSeValida(String dataBanco) {
        if (dataBanco == null || dataBanco.isBlank()) {
            return "";
        }
        String norm = ValidadorData.paraAAAAMMDD(dataBanco);
        return norm != null ? norm : dataBanco.trim();
    }

    private void acaoGravar() {
        // Normaliza os campos de data e máscara na tela antes da validação/gravação
        normalizarCampoDataNaTela(txtDataInicial, lblPreviewDataInicial);
        normalizarCampoDataNaTela(txtDataFinal, lblPreviewDataFinal);
        if (!mascaraBloqueada) {
            definirTextoInterno(txtMascara, ValidadorMascara.normalizarMascara(txtMascara.getText()));
        }

        try {
            ParametrosVarService.ParamVarRegistro salvo = ParametrosVarService.salvarParametrosVariaveis(
                    txtMascara.getText(),
                    txtDataInicial.getText(),
                    txtDataFinal.getText()
            );

            definirTextoInterno(txtDataInicial, salvo.periodoInicio());
            definirTextoInterno(txtDataFinal, salvo.periodoFim());
            definirTextoInterno(txtMascara, salvo.mascara());
            normalizarCampoDataNaTela(txtDataInicial, lblPreviewDataInicial);
            normalizarCampoDataNaTela(txtDataFinal, lblPreviewDataFinal);
            atualizarPreviewMascara();

            JOptionPane.showMessageDialog(
                    this,
                    "Parâmetros Variáveis gravados com sucesso!\n\n"
                    + "Data Inicial: " + salvo.periodoInicio() + "\n"
                    + "Data Final:   " + salvo.periodoFim() + "\n"
                    + "Máscara:      " + salvo.mascara(),
                    "Gravação Concluída",
                    JOptionPane.INFORMATION_MESSAGE
            );
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "Validação de Parâmetros Variáveis",
                    JOptionPane.WARNING_MESSAGE
            );
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro ao gravar Parâmetros Variáveis no H2:\n" + ex.getMessage(),
                    "Erro de Banco de Dados",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }
}
