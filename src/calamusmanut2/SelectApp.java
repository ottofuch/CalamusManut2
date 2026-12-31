package calamusmanut2;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Classe centralizada de acesso e criação do banco de dados H2 embutido (./bd/Calamus)
 * para o CalamusManut2 (CM2), reproduzindo fielmente o esquema oficial do JavaCalamus2.
 */
public final class SelectApp {

    public static final Path DB_DIR = Path.of("bd");
    public static final Path DB_FILE = DB_DIR.resolve("Calamus.mv.db");
    public static final Path DB_TRACE_FILE = DB_DIR.resolve("Calamus.trace.db");

    public static final String DB_URL = "jdbc:h2:./bd/Calamus";
    public static final String DB_URL_EXISTENTE =
            "jdbc:h2:./bd/Calamus;IFEXISTS=TRUE;AUTO_COMPACT_FILL_RATE=0;WRITE_DELAY=0";
    public static final String DB_USER = "sa";
    public static final String DB_PASSWORD = "";

    /**
     * DDL exato das 6 tabelas oficiais do Calamus 2 (extraído de JavaCalamus2/bd/Calamus.mv.db
     * e compatível com SelectApp.java do JavaCalamus2).
     */
    public static final List<String> DDL_TABELAS = List.of(
        """
        CREATE TABLE IF NOT EXISTS Lancamaux (
            clave INTEGER PRIMARY KEY NOT NULL,
            datalancam VARCHAR(8) NOT NULL,
            debitoreduzido INTEGER NOT NULL,
            debitolongo VARCHAR(20) NOT NULL,
            creditoreduzido INTEGER NOT NULL,
            creditolongo VARCHAR(20) NOT NULL,
            valordebito DECIMAL(15,2) NOT NULL,
            valorcredito DECIMAL(15,2) NOT NULL,
            codigohistorico INTEGER NOT NULL,
            complemento VARCHAR(70),
            naoprimeiraformula INTEGER NOT NULL,
            nomecontadebito VARCHAR(40) NOT NULL,
            nomecontacredito VARCHAR(40) NOT NULL,
            textocodigohistorio VARCHAR(60),
            valorpartida VARCHAR(20)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS historicos (
            codigohistorico INTEGER PRIMARY KEY NOT NULL,
            textohistorico VARCHAR(40)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS lancamentos (
            clave INTEGER PRIMARY KEY NOT NULL,
            datalancam VARCHAR(8) NOT NULL,
            debitoreduzido INTEGER NOT NULL,
            debitolongo VARCHAR(20) NOT NULL,
            creditoreduzido INTEGER NOT NULL,
            creditolongo VARCHAR(20) NOT NULL,
            valordebito DECIMAL(15,2) NOT NULL,
            valorcredito DECIMAL(15,2) NOT NULL,
            codigohistorico INTEGER NOT NULL,
            complemento VARCHAR(70),
            naoprimeiraformula INTEGER NOT NULL,
            nomecontadebito VARCHAR(40) NOT NULL,
            nomecontacredito VARCHAR(40) NOT NULL,
            textocodigohistorio VARCHAR(60),
            valorpartida VARCHAR(20)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS parametrosfixos (
            nomeempresa VARCHAR(40),
            endereco VARCHAR(40),
            cep VARCHAR(10),
            cidade VARCHAR(30),
            Estado VARCHAR(2),
            CGC VARCHAR(20),
            inscricaoestadual VARCHAR(20),
            inscricaomunicipal VARCHAR(20),
            juntacomercial VARCHAR(30)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS parametrosvariaveis (
            mascara VARCHAR(20) NOT NULL,
            ultimaconta INTEGER,
            ultimohistorico INTEGER,
            ultimaclave INTEGER,
            periodocontabilinicio VARCHAR(8),
            periodocontabilfim VARCHAR(8)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS planodecontas (
            codigoreduzido INTEGER PRIMARY KEY NOT NULL,
            TIPODECONTA VARCHAR(2) NOT NULL,
            CODIGODECLASSIFICACAO VARCHAR(20),
            NOMEDACONTA VARCHAR(40),
            SALDOINICIACAO INTEGER,
            GRAU INTEGER,
            DATAINIC VARCHAR(8),
            DATAFIN VARCHAR(8),
            SALDINICDEB DECIMAL(15,2),
            SALDINICCRED DECIMAL(15,2),
            MOVDEB DECIMAL(15,2),
            MOVCRED DECIMAL(15,2),
            SALDFINDEB DECIMAL(15,2),
            SALDFINCRED DECIMAL(15,2)
        )
        """
    );

    public record ResumoTabelaCriada(String nomeTabela, int quantidadeColunas, String chavePrimaria) {
    }

    public record ResultadoCriacaoBanco(Path arquivoBanco, List<ResumoTabelaCriada> tabelas) {
    }

    public record ResultadoEsvaziamentoLancamentos(
            int registrosOriginais,
            int registrosCopiadosParaAux,
            int registrosRemovidosLancamentos,
            int registrosAuxAntes) {
    }

    private SelectApp() {
    }

    /**
     * Verifica se o arquivo ./bd/Calamus.mv.db já existe no diretório de trabalho atual.
     */
    public static boolean bancoExiste() {
        return Files.exists(DB_FILE);
    }

    /**
     * Abre conexão JDBC com o banco H2 existente (não cria banco automaticamente).
     */
    public static Connection connectExistente() throws SQLException {
        return DriverManager.getConnection(DB_URL_EXISTENTE, DB_USER, DB_PASSWORD);
    }

    /**
     * Cria (ou recria, após confirmação do usuário) a pasta ./bd e o banco ./bd/Calamus.mv.db
     * contendo todas as 6 tabelas oficiais do Calamus 2 criadas e vazias.
     */
    public static ResultadoCriacaoBanco criarBancoVazio() throws IOException, SQLException {
        Files.createDirectories(DB_DIR);

        if (Files.exists(DB_FILE)) {
            try {
                Files.delete(DB_FILE);
            } catch (IOException e) {
                throw new IOException(
                        "Não foi possível remover o arquivo existente '" + DB_FILE.toAbsolutePath() + "'.\n"
                        + "Verifique se o banco não está aberto em outra instância do Calamus 2 ou CalamusManut2.", e);
            }
        }
        Files.deleteIfExists(DB_TRACE_FILE);

        List<ResumoTabelaCriada> resumo = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD)) {
            try (Statement stmt = conn.createStatement()) {
                for (String ddl : DDL_TABELAS) {
                    stmt.execute(ddl);
                }
            }

            List<String> tabelas = listarTabelasUsuario(conn);
            DatabaseMetaData meta = conn.getMetaData();
            for (String tabela : tabelas) {
                int cols = contarColunas(meta, tabela);
                String pk = obterChavesPrimarias(meta, tabela);
                resumo.add(new ResumoTabelaCriada(tabela, cols, pk));
            }
        }

        return new ResultadoCriacaoBanco(DB_FILE.toAbsolutePath().normalize(), resumo);
    }

    /**
     * Lista todas as tabelas de usuário do schema PUBLIC no banco H2.
     */
    public static List<String> listarTabelasUsuario(Connection conn) throws SQLException {
        List<String> tabelas = new ArrayList<>();
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getTables(null, "PUBLIC", "%", new String[]{"TABLE"})) {
            while (rs.next()) {
                String nome = rs.getString("TABLE_NAME");
                if (nome != null && !nome.isBlank()) {
                    tabelas.add(nome.trim());
                }
            }
        }
        if (tabelas.isEmpty()) {
            String sqlMeta = """
                    SELECT TABLE_NAME
                    FROM INFORMATION_SCHEMA.TABLES
                    WHERE TABLE_SCHEMA = 'PUBLIC'
                      AND TABLE_TYPE IN ('BASE TABLE', 'TABLE')
                    ORDER BY TABLE_NAME
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sqlMeta);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String nome = rs.getString(1);
                    if (nome != null && !nome.isBlank()) {
                        tabelas.add(nome.trim());
                    }
                }
            }
        }
        Collections.sort(tabelas, String.CASE_INSENSITIVE_ORDER);
        return tabelas;
    }

    /**
     * Conta registros de uma das 6 tabelas oficiais do Calamus 2.
     */
    public static int contarRegistros(Connection conn, String tabela) throws SQLException {
        String tabelaValidada = switch (tabela.toLowerCase()) {
            case "lancamaux" -> "Lancamaux";
            case "historicos" -> "historicos";
            case "lancamentos" -> "lancamentos";
            case "parametrosfixos" -> "parametrosfixos";
            case "parametrosvariaveis" -> "parametrosvariaveis";
            case "planodecontas" -> "planodecontas";
            default -> throw new IllegalArgumentException("Tabela não permitida: " + tabela);
        };
        String sql = "SELECT COUNT(*) FROM " + tabelaValidada;
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    /**
     * Esvazia a tabela lancamentos de forma segura dentro de uma única transação JDBC,
     * copiando previamente todo o conteúdo para Lancamaux (substituindo o conteúdo anterior
     * de Lancamaux), validando a igualdade exata de registros antes de apagar lancamentos,
     * executando commit explícito e CHECKPOINT SYNC no H2.
     *
     * Plano de Contas, Históricos e Parâmetros não são tocados.
     * Em caso de erro SQL ou de runtime, executa rollback seguro mantendo lancamentos intacta.
     */
    public static ResultadoEsvaziamentoLancamentos esvaziarLancamentosComBackupEmLancamAux()
            throws SQLException {

        String sqlLimparAux = "DELETE FROM Lancamaux";
        String sqlCopiarParaAux = """
                INSERT INTO Lancamaux (
                    clave, datalancam, debitoreduzido, debitolongo, creditoreduzido, creditolongo,
                    valordebito, valorcredito, codigohistorico, complemento, naoprimeiraformula,
                    nomecontadebito, nomecontacredito, textocodigohistorio, valorpartida
                )
                SELECT
                    clave, datalancam, debitoreduzido, debitolongo, creditoreduzido, creditolongo,
                    valordebito, valorcredito, codigohistorico, complemento, naoprimeiraformula,
                    nomecontadebito, nomecontacredito, textocodigohistorio, valorpartida
                FROM lancamentos
                """;
        String sqlLimparLancamentos = "DELETE FROM lancamentos";

        try (Connection conn = connectExistente()) {
            boolean autoCommitAnterior = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                int qtdLancamentos = contarRegistros(conn, "lancamentos");
                int qtdAuxAntes = contarRegistros(conn, "Lancamaux");

                if (qtdLancamentos == 0) {
                    if (!conn.getAutoCommit()) {
                        conn.rollback();
                    }
                    return new ResultadoEsvaziamentoLancamentos(0, 0, 0, qtdAuxAntes);
                }

                // a) Esvaziar Lancamaux
                try (PreparedStatement psDelAux = conn.prepareStatement(sqlLimparAux)) {
                    psDelAux.executeUpdate();
                }

                // b) Copiar todos os registros de lancamentos para Lancamaux (colunas explícitas)
                int qtdCopiados;
                try (PreparedStatement psCopiar = conn.prepareStatement(sqlCopiarParaAux)) {
                    qtdCopiados = psCopiar.executeUpdate();
                }

                // c) Validar contagem exata em Lancamaux antes de apagar lancamentos
                int qtdAuxAposCopia = contarRegistros(conn, "Lancamaux");
                if (qtdCopiados != qtdLancamentos || qtdAuxAposCopia != qtdLancamentos) {
                    throw new SQLException(
                            "Divergência na conferência do backup em Lancamaux: esperado=" + qtdLancamentos
                            + ", inseridos=" + qtdCopiados
                            + ", encontrados em Lancamaux=" + qtdAuxAposCopia
                            + ". A tabela lancamentos foi preservada intacta (rollback executado).",
                            "22000",
                            0
                    );
                }

                // d) Somente após confirmar a cópia, esvaziar lancamentos
                int qtdRemovidos;
                try (PreparedStatement psDelLanc = conn.prepareStatement(sqlLimparLancamentos)) {
                    qtdRemovidos = psDelLanc.executeUpdate();
                }
                if (qtdRemovidos != qtdLancamentos) {
                    throw new SQLException(
                            "Divergência ao esvaziar lancamentos: esperado remover " + qtdLancamentos
                            + ", removidos=" + qtdRemovidos
                            + ". Transação revertida (rollback executado).",
                            "22000",
                            0
                    );
                }

                // e) Commit explícito e CHECKPOINT SYNC garantindo persistência em disco no H2
                if (!conn.getAutoCommit()) {
                    conn.commit();
                }
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("CHECKPOINT SYNC");
                }

                return new ResultadoEsvaziamentoLancamentos(
                        qtdLancamentos, qtdCopiados, qtdRemovidos, qtdAuxAntes);
            } catch (SQLException | RuntimeException ex) {
                try {
                    if (!conn.isClosed() && !conn.getAutoCommit()) {
                        conn.rollback();
                    }
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            } finally {
                try {
                    if (!conn.isClosed() && conn.getAutoCommit() != autoCommitAnterior) {
                        conn.setAutoCommit(autoCommitAnterior);
                    }
                } catch (SQLException ignored) {
                    // conexão será fechada pelo try-with-resources
                }
            }
        }
    }

    private static int contarColunas(DatabaseMetaData meta, String tabela) throws SQLException {
        int count = 0;
        try (ResultSet rs = meta.getColumns(null, "PUBLIC", tabela, "%")) {
            while (rs.next()) {
                count++;
            }
        }
        return count;
    }

    private static String obterChavesPrimarias(DatabaseMetaData meta, String tabela) throws SQLException {
        List<String> pks = new ArrayList<>();
        try (ResultSet rs = meta.getPrimaryKeys(null, "PUBLIC", tabela)) {
            while (rs.next()) {
                String col = rs.getString("COLUMN_NAME");
                if (col != null && !col.isBlank()) {
                    pks.add(col.trim());
                }
            }
        }
        return pks.isEmpty() ? "(sem PK)" : String.join(", ", pks);
    }
}
