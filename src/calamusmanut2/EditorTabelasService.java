package calamusmanut2;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Camada de metadados, consulta e edição direta de tabelas H2 para o módulo EditorTabelasGui.
 * Utiliza PreparedStatement, try-with-resources e aplica as mesmas travas de integridade de
 * ParametrosVarService ao salvar alterações em PARAMETROSVARIAVEIS.
 */
public final class EditorTabelasService {

    private static final Set<String> COLUNAS_DATA = Set.of(
            "DATALANCAM", "PERIODOCONTABILINICIO", "PERIODOCONTABILFIM", "DATAINIC", "DATAFIN"
    );

    private static final Set<String> COLUNAS_DATA_OPCIONAL = Set.of("DATAINIC", "DATAFIN");

    private static final Set<String> PALAVRAS_PROIBIDAS_SELECT = Set.of(
            "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "TRUNCATE",
            "CREATE", "MERGE", "GRANT", "REVOKE", "CALL", "SCRIPT",
            "RUNSCRIPT", "EXECUTE", "EXEC", "SHUTDOWN", "BACKUP", "CSVWRITE", "FILE_WRITE"
    );

    private static final Pattern PADRAO_IDENTIFICADOR = Pattern.compile("\\b([A-Z_][A-Z0-9_]*)\\b");
    private static final Pattern PADRAO_INICIO_SELECT = Pattern.compile("^SELECT\\b");
    private static final Pattern PADRAO_INICIO_WITH   = Pattern.compile("^WITH\\b");
    private static final Pattern PADRAO_CONTEM_SELECT = Pattern.compile("\\bSELECT\\b");

    public record ColunaMeta(
            String nome,
            int sqlType,
            String tipoNome,
            int tamanho,
            int escala,
            boolean nullable,
            boolean chavePrimaria) {

        public boolean isDecimal() {
            return sqlType == Types.DECIMAL || sqlType == Types.NUMERIC
                    || sqlType == Types.DOUBLE || sqlType == Types.FLOAT || sqlType == Types.REAL;
        }

        public boolean isInteiro() {
            return sqlType == Types.INTEGER || sqlType == Types.BIGINT
                    || sqlType == Types.SMALLINT || sqlType == Types.TINYINT;
        }

        public boolean isColunaData() {
            return COLUNAS_DATA.contains(nome.toUpperCase(Locale.ROOT));
        }

        public String descricaoTipo() {
            if (isDecimal()) {
                return tipoNome + "(" + tamanho + "," + escala + ")";
            }
            if (tamanho > 0 && !isInteiro()) {
                return tipoNome + "(" + tamanho + ")";
            }
            return tipoNome;
        }
    }

    public record TabelaCarregada(
            String nomeTabela,
            List<ColunaMeta> colunas,
            List<Long> rowIds,
            List<String[]> linhas,
            boolean editavel,
            boolean mascaraBloqueada) {
    }

    private EditorTabelasService() {
    }

    /**
     * Lista dinamicamente todas as tabelas de usuário do schema PUBLIC no banco H2.
     */
    public static List<String> listarTabelas() throws SQLException {
        try (Connection conn = SelectApp.connectExistente()) {
            return SelectApp.listarTabelasUsuario(conn);
        }
    }

    /**
     * Carrega todos os registros e metadados de uma tabela do schema PUBLIC em modo editável
     * utilizando a pseudo-coluna _ROWID_ do H2 para identificar cada linha com precisão.
     */
    public static TabelaCarregada carregarTabelaEditavel(String nomeTabela) throws SQLException {
        try (Connection conn = SelectApp.connectExistente()) {
            String tabelaOficial = validarNomeTabela(conn, nomeTabela);
            List<ColunaMeta> colunas = lerMetadadosColunas(conn, tabelaOficial);

            List<Long> rowIds = new ArrayList<>();
            List<String[]> linhas = new ArrayList<>();

            StringBuilder sql = new StringBuilder("SELECT _ROWID_");
            for (ColunaMeta col : colunas) {
                sql.append(", ").append(citarIdentificador(col.nome()));
            }
            sql.append(" FROM ").append(citarIdentificador(tabelaOficial));

            try (PreparedStatement ps = conn.prepareStatement(sql.toString());
                 ResultSet rs = ps.executeQuery()) {
                int qtdCols = colunas.size();
                while (rs.next()) {
                    rowIds.add(rs.getLong(1));
                    String[] linha = new String[qtdCols];
                    for (int i = 0; i < qtdCols; i++) {
                        Object val = rs.getObject(i + 2);
                        linha[i] = formatarCelulaParaGrade(val, colunas.get(i));
                    }
                    linhas.add(linha);
                }
            }

            boolean mascaraBloqueada = tabelaOficial.equalsIgnoreCase("PARAMETROSVARIAVEIS")
                    && ParametrosVarService.isMascaraBloqueada(conn);

            return new TabelaCarregada(tabelaOficial, colunas, rowIds, linhas, true, mascaraBloqueada);
        }
    }

    /**
     * Executa uma consulta SELECT personalizada em modo estritamente somente leitura.
     */
    public static TabelaCarregada executarSelectPersonalizado(String sqlOriginal) throws SQLException {
        String erro = validarSqlSomenteLeitura(sqlOriginal);
        if (erro != null) {
            throw new SecurityException(erro);
        }

        List<ColunaMeta> colunas = new ArrayList<>();
        List<String[]> linhas = new ArrayList<>();

        try (Connection conn = SelectApp.connectExistente()) {
            conn.setReadOnly(true);
            try (Statement stmt = conn.createStatement(
                    ResultSet.TYPE_FORWARD_ONLY,
                    ResultSet.CONCUR_READ_ONLY);
                 ResultSet rs = stmt.executeQuery(sqlOriginal.trim())) {

                ResultSetMetaData meta = rs.getMetaData();
                int qtdCols = meta.getColumnCount();
                for (int i = 1; i <= qtdCols; i++) {
                    String nome = meta.getColumnLabel(i);
                    if (nome == null || nome.isBlank()) {
                        nome = meta.getColumnName(i);
                    }
                    colunas.add(new ColunaMeta(
                            nome,
                            meta.getColumnType(i),
                            meta.getColumnTypeName(i),
                            meta.getPrecision(i),
                            meta.getScale(i),
                            meta.isNullable(i) != ResultSetMetaData.columnNoNulls,
                            false
                    ));
                }

                while (rs.next()) {
                    String[] linha = new String[qtdCols];
                    for (int i = 0; i < qtdCols; i++) {
                        Object val = rs.getObject(i + 1);
                        linha[i] = formatarCelulaParaGrade(val, colunas.get(i));
                    }
                    linhas.add(linha);
                }
            }
        }

        return new TabelaCarregada("(Consulta SELECT)", colunas, List.of(), linhas, false, false);
    }

    /**
     * Persiste as linhas modificadas da grade em uma única transação H2 usando PreparedStatement.
     * Para PARAMETROSVARIAVEIS, aplica obrigatoriamente as mesmas travas de integridade do Botão 2:
     * - Impede alterar MASCARA se PLANODECONTAS não estiver vazia.
     * - Impede recuar PERIODOCONTABILFIM se houver lançamentos posteriores.
     * - Valida formato da máscara e datas (20000101..20991231, fim > início).
     *
     * @return número de registros efetivamente atualizados
     */
    public static int salvarAlteracoes(
            TabelaCarregada tabela,
            Map<Integer, String[]> linhasModificadas) throws SQLException {

        if (!tabela.editavel()) {
            throw new IllegalStateException("Esta visualização está em modo somente leitura.");
        }
        if (linhasModificadas == null || linhasModificadas.isEmpty()) {
            return 0;
        }

        try (Connection conn = SelectApp.connectExistente()) {
            String tabelaOficial = validarNomeTabela(conn, tabela.nomeTabela());
            List<ColunaMeta> colunas = tabela.colunas();

            // 1. Converte e valida todos os valores de todas as linhas antes de gravar
            List<PreparedUpdateRow> operacoes = new ArrayList<>();
            for (Map.Entry<Integer, String[]> entry : linhasModificadas.entrySet()) {
                int indiceLinha = entry.getKey();
                if (indiceLinha < 0 || indiceLinha >= tabela.rowIds().size()) {
                    throw new IllegalArgumentException("Índice de linha inválido: " + indiceLinha);
                }
                long rowId = tabela.rowIds().get(indiceLinha);
                String[] valoresTexto = entry.getValue();
                Object[] valoresConvertidos = converterEValidarLinha(
                        tabelaOficial, indiceLinha + 1, colunas, valoresTexto);

                // Travas específicas de integridade de PARAMETROSVARIAVEIS
                if (tabelaOficial.equalsIgnoreCase("PARAMETROSVARIAVEIS")) {
                    validarTravasParametrosVariaveis(conn, colunas, valoresConvertidos);
                }

                operacoes.add(new PreparedUpdateRow(rowId, valoresConvertidos));
            }

            // 2. Monta SQL parametrizado seguro (UPDATE "<TABELA>" SET "COL1"=?, ... WHERE _ROWID_=?)
            StringBuilder sql = new StringBuilder("UPDATE ")
                    .append(citarIdentificador(tabelaOficial))
                    .append(" SET ");
            for (int i = 0; i < colunas.size(); i++) {
                if (i > 0) {
                    sql.append(", ");
                }
                sql.append(citarIdentificador(colunas.get(i).nome())).append(" = ?");
            }
            sql.append(" WHERE _ROWID_ = ?");

            // 3. Executa em transação atômica com PreparedStatement e try-with-resources
            boolean autoCommitAnterior = conn.getAutoCommit();
            conn.setAutoCommit(false);
            int totalAtualizado = 0;
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (PreparedUpdateRow op : operacoes) {
                    for (int i = 0; i < colunas.size(); i++) {
                        definirParametro(ps, i + 1, colunas.get(i), op.valores()[i]);
                    }
                    ps.setLong(colunas.size() + 1, op.rowId());
                    totalAtualizado += ps.executeUpdate();
                }
                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {
                    // mantém exceção principal
                }
                throw ex;
            } finally {
                try {
                    conn.setAutoCommit(autoCommitAnterior);
                } catch (SQLException ignored) {
                    // conexão será fechada pelo try-with-resources
                }
            }

            return totalAtualizado;
        }
    }

    private record PreparedUpdateRow(long rowId, Object[] valores) {
    }

    private static void validarTravasParametrosVariaveis(
            Connection conn,
            List<ColunaMeta> colunas,
            Object[] valoresConvertidos) throws SQLException {

        int idxMascara = -1;
        String mascara = "";
        String dataInicio = "";
        String dataFim = "";

        for (int i = 0; i < colunas.size(); i++) {
            String nomeUpper = colunas.get(i).nome().toUpperCase(Locale.ROOT);
            Object v = valoresConvertidos[i];
            String texto = (v == null) ? "" : v.toString();
            switch (nomeUpper) {
                case "MASCARA" -> {
                    idxMascara = i;
                    mascara = texto;
                }
                case "PERIODOCONTABILINICIO" -> dataInicio = texto;
                case "PERIODOCONTABILFIM" -> dataFim = texto;
                default -> { }
            }
        }

        boolean mascaraBloqueada = ParametrosVarService.isMascaraBloqueada(conn);
        if (!mascaraBloqueada && idxMascara >= 0) {
            mascara = ValidadorMascara.normalizarMascara(mascara);
            valoresConvertidos[idxMascara] = mascara;
        }

        List<String> erros = ParametrosVarService.validarAlteracao(conn, mascara, dataInicio, dataFim);
        if (!erros.isEmpty()) {
            throw new IllegalArgumentException(String.join("\n\n", erros));
        }
    }

    private static Object[] converterEValidarLinha(
            String nomeTabela,
            int numeroLinhaVisual,
            List<ColunaMeta> colunas,
            String[] valoresTexto) {

        Object[] convertidos = new Object[colunas.size()];
        for (int i = 0; i < colunas.size(); i++) {
            ColunaMeta col = colunas.get(i);
            String bruto = (i < valoresTexto.length && valoresTexto[i] != null)
                    ? valoresTexto[i].trim()
                    : "";

            if (bruto.isEmpty()) {
                if (!col.nullable()) {
                    if (col.isInteiro() || col.isDecimal()) {
                        throw new IllegalArgumentException(
                                "Linha " + numeroLinhaVisual + ", coluna " + col.nome()
                                + ": campo numérico obrigatório (NOT NULL).");
                    }
                    if (col.isColunaData()) {
                        throw new IllegalArgumentException(
                                "Linha " + numeroLinhaVisual + ", coluna " + col.nome()
                                + ": data obrigatória (NOT NULL).");
                    }
                    // Em colunas texto NOT NULL, preserva string vazia apenas se não for MASCARA
                    if (col.nome().equalsIgnoreCase("MASCARA")) {
                        throw new IllegalArgumentException(
                                "Linha " + numeroLinhaVisual + ", coluna MASCARA: campo obrigatório.");
                    }
                    convertidos[i] = "";
                } else {
                    convertidos[i] = (col.isInteiro() || col.isDecimal()) ? null : "";
                }
                continue;
            }

            if (col.isInteiro()) {
                try {
                    convertidos[i] = Integer.parseInt(bruto);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(
                            "Linha " + numeroLinhaVisual + ", coluna " + col.nome()
                            + ": valor inteiro inválido ('" + bruto + "').");
                }
            } else if (col.isDecimal()) {
                try {
                    int escala = col.escala() > 0 ? col.escala() : 2;
                    convertidos[i] = ValidadorDecimal.parseDecimal(bruto, escala);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException(
                            "Linha " + numeroLinhaVisual + ", coluna " + col.nome() + ": " + e.getMessage());
                }
            } else if (col.isColunaData()) {
                String upper = col.nome().toUpperCase(Locale.ROOT);
                if (COLUNAS_DATA_OPCIONAL.contains(upper) && bruto.isEmpty()) {
                    convertidos[i] = "";
                } else {
                    String norm = ValidadorData.paraAAAAMMDD(bruto);
                    if (norm == null) {
                        throw new IllegalArgumentException(
                                "Linha " + numeroLinhaVisual + ", coluna " + col.nome() + ": "
                                + ValidadorData.obterMensagemErroData(bruto, col.nome()));
                    }
                    convertidos[i] = norm;
                }
            } else {
                if (col.tamanho() > 0 && bruto.length() > col.tamanho()) {
                    throw new IllegalArgumentException(
                            "Linha " + numeroLinhaVisual + ", coluna " + col.nome()
                            + ": texto excede o limite de " + col.tamanho()
                            + " caracteres (atual: " + bruto.length() + ").");
                }
                convertidos[i] = bruto;
            }
        }
        return convertidos;
    }

    private static void definirParametro(
            PreparedStatement ps, int indice, ColunaMeta col, Object valor) throws SQLException {
        if (valor == null) {
            ps.setNull(indice, col.sqlType());
        } else if (valor instanceof Integer iv) {
            ps.setInt(indice, iv);
        } else if (valor instanceof BigDecimal bd) {
            ps.setBigDecimal(indice, bd);
        } else {
            ps.setString(indice, valor.toString());
        }
    }

    private static String formatarCelulaParaGrade(Object val, ColunaMeta col) {
        if (val == null) {
            return "";
        }
        if (val instanceof BigDecimal bd) {
            return ValidadorDecimal.formatarComVirgula(bd);
        }
        String texto = val.toString().trim();
        if (col.isColunaData() && !texto.isEmpty()) {
            String formatada = ValidadorData.formatarParaExibicao(texto);
            return formatada.isEmpty() ? texto : formatada;
        }
        return texto;
    }

    private static List<ColunaMeta> lerMetadadosColunas(Connection conn, String tabelaOficial)
            throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();

        Set<String> pks = new HashSet<>();
        try (ResultSet rsPk = meta.getPrimaryKeys(null, "PUBLIC", tabelaOficial)) {
            while (rsPk.next()) {
                String col = rsPk.getString("COLUMN_NAME");
                if (col != null) {
                    pks.add(col.toUpperCase(Locale.ROOT));
                }
            }
        }

        List<ColunaMeta> colunas = new ArrayList<>();
        try (ResultSet rsCols = meta.getColumns(null, "PUBLIC", tabelaOficial, "%")) {
            while (rsCols.next()) {
                String nome = rsCols.getString("COLUMN_NAME");
                int sqlType = rsCols.getInt("DATA_TYPE");
                String tipoNome = rsCols.getString("TYPE_NAME");
                int tamanho = rsCols.getInt("COLUMN_SIZE");
                int escala = rsCols.getInt("DECIMAL_DIGITS");
                boolean nullable = rsCols.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls;
                boolean isPk = pks.contains(nome.toUpperCase(Locale.ROOT));
                colunas.add(new ColunaMeta(nome, sqlType, tipoNome, tamanho, escala, nullable, isPk));
            }
        }
        return colunas;
    }

    private static String validarNomeTabela(Connection conn, String nomeTabela) throws SQLException {
        List<String> existentes = SelectApp.listarTabelasUsuario(conn);
        for (String t : existentes) {
            if (t.equalsIgnoreCase(nomeTabela)) {
                return t;
            }
        }
        throw new IllegalArgumentException("Tabela não encontrada no banco H2: '" + nomeTabela + "'.");
    }

    private static String citarIdentificador(String id) {
        return "\"" + id.replace("\"", "\"\"") + "\"";
    }

    /**
     * Valida SQL personalizado garantindo execução estritamente somente leitura (SELECT / WITH ... SELECT).
     */
    public static String validarSqlSomenteLeitura(String sqlOriginal) {
        if (sqlOriginal == null || sqlOriginal.isBlank()) {
            return "Informe uma consulta SELECT para executar.";
        }
        String sql = sqlOriginal.trim();
        if (sql.contains(";")) {
            return "O caractere ';' não é permitido na consulta SQL personalizada.";
        }
        if (sql.contains("--") || sql.contains("/*") || sql.contains("*/")) {
            return "Comentários SQL ('--', '/*', '*/') não são permitidos.";
        }
        String semLiterais = removerLiteraisTexto(sql);
        if (semLiterais == null) {
            return "Consulta SQL inválida: aspas simples sem fechamento.";
        }
        String upper = semLiterais.trim().toUpperCase(Locale.ROOT);
        boolean iniciaSelect = PADRAO_INICIO_SELECT.matcher(upper).find();
        boolean iniciaWith = PADRAO_INICIO_WITH.matcher(upper).find();
        if (!iniciaSelect && !(iniciaWith && PADRAO_CONTEM_SELECT.matcher(upper).find())) {
            return "Na área de consulta personalizada, apenas comandos SELECT (ou WITH ... SELECT) são permitidos.\n"
                    + "Para editar registros, selecione a tabela no seletor acima e clique em 'Salvar Alterações (F8)'.";
        }
        Matcher m = PADRAO_IDENTIFICADOR.matcher(upper);
        while (m.find()) {
            String token = m.group(1);
            if (PALAVRAS_PROIBIDAS_SELECT.contains(token)) {
                return "Comando não permitido na consulta personalizada: " + token + ".";
            }
        }
        return null;
    }

    private static String removerLiteraisTexto(String sql) {
        StringBuilder sb = new StringBuilder(sql.length());
        boolean emAspas = false;
        int len = sql.length();
        for (int i = 0; i < len; i++) {
            char c = sql.charAt(i);
            if (emAspas) {
                if (c == '\'') {
                    if (i + 1 < len && sql.charAt(i + 1) == '\'') {
                        i++;
                    } else {
                        emAspas = false;
                        sb.append(' ');
                    }
                }
            } else {
                if (c == '\'') {
                    emAspas = true;
                    sb.append(' ');
                } else {
                    sb.append(c);
                }
            }
        }
        return emAspas ? null : sb.toString();
    }
}
