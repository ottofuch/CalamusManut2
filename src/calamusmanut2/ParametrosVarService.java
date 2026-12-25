package calamusmanut2;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Regras de negócio e persistência da tabela parametrosvariaveis no banco H2.
 * Compartilhada entre DefinirParametrosGui (Botão 2) e EditorTabelasGui (Botão 3)
 * para garantir que todas as travas de integridade sejam aplicadas de forma idêntica.
 */
public final class ParametrosVarService {

    public record ParamVarRegistro(
            String mascara,
            int ultimaConta,
            int ultimoHistorico,
            int ultimoClave,
            String periodoInicio,
            String periodoFim) {
    }

    public record InfoLancamentosPosteriores(int quantidade, String maiorDataAAAAMMDD) {
    }

    private ParametrosVarService() {
    }

    /**
     * Busca o registro atual de parametrosvariaveis (ou null se a tabela estiver vazia).
     */
    public static ParamVarRegistro buscarAtual() throws SQLException {
        try (Connection conn = SelectApp.connectExistente()) {
            return buscarAtual(conn);
        }
    }

    public static ParamVarRegistro buscarAtual(Connection conn) throws SQLException {
        String sql = """
                SELECT mascara, ultimaconta, ultimohistorico, ultimaclave,
                       periodocontabilinicio, periodocontabilfim
                FROM parametrosvariaveis
                FETCH FIRST 1 ROW ONLY
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return new ParamVarRegistro(
                        limpar(rs.getString("mascara")),
                        rs.getInt("ultimaconta"),
                        rs.getInt("ultimohistorico"),
                        rs.getInt("ultimaclave"),
                        limpar(rs.getString("periodocontabilinicio")),
                        limpar(rs.getString("periodocontabilfim"))
                );
            }
        }
        return null;
    }

    /**
     * Retorna a quantidade de registros em planodecontas.
     */
    public static int contarPlanoDeContas() throws SQLException {
        try (Connection conn = SelectApp.connectExistente()) {
            return contarPlanoDeContas(conn);
        }
    }

    public static int contarPlanoDeContas(Connection conn) throws SQLException {
        return SelectApp.contarRegistros(conn, "planodecontas");
    }

    /**
     * A alteração da máscara é bloqueada sempre que PlanoDeContas contiver ao menos 1 registro.
     */
    public static boolean isMascaraBloqueada(Connection conn) throws SQLException {
        return contarPlanoDeContas(conn) > 0;
    }

    /**
     * Verifica se existem registros em lancamentos com datalancam posterior à data informada (AAAAMMDD).
     */
    public static InfoLancamentosPosteriores buscarLancamentosPosteriores(
            Connection conn, String dataLimiteAAAAMMDD) throws SQLException {
        String sql = "SELECT COUNT(*), MAX(datalancam) FROM lancamentos WHERE datalancam > ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dataLimiteAAAAMMDD);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new InfoLancamentosPosteriores(rs.getInt(1), limpar(rs.getString(2)));
                }
            }
        }
        return new InfoLancamentosPosteriores(0, "");
    }

    /**
     * Valida todas as regras de negócio de Parâmetros Variáveis:
     * 1. Bloqueio da máscara se PlanoDeContas não estiver completamente vazia.
     * 2. Formato estrito da máscara quando permitida a definição/alteração.
     * 3. Datas válidas entre 20000101 e 20991231, com Data Final estritamente posterior à Data Inicial.
     * 4. Impedimento de recuo da Data Final caso existam lançamentos com data posterior à nova Data Final.
     *
     * @return lista de erros encontrados (vazia se tudo estiver válido)
     */
    public static List<String> validarAlteracao(
            Connection conn,
            String mascaraNova,
            String dataInicioInput,
            String dataFimInput) throws SQLException {

        List<String> erros = new ArrayList<>();

        ParamVarRegistro existente = buscarAtual(conn);
        int qtdPlanoContas = contarPlanoDeContas(conn);
        String mascNovaLimpa = limpar(mascaraNova);
        String mascAtualLimpa = (existente == null) ? "" : limpar(existente.mascara());

        // 1. Trava de máscara quando PlanoDeContas possui >= 1 registro
        if (qtdPlanoContas > 0) {
            if (existente == null || !mascNovaLimpa.equals(mascAtualLimpa)) {
                erros.add("Alteração da Máscara bloqueada: a tabela PlanoDeContas já possui "
                        + qtdPlanoContas + " registro(s).\n"
                        + "A máscara só pode ser alterada quando PlanoDeContas estiver completamente vazia.");
            }
        } else {
            // 2. Normalização (x -> X) e validação estrita da máscara (apenas quando PlanoDeContas está vazia)
            String mascNormalizada = ValidadorMascara.normalizarMascara(mascNovaLimpa);
            String erroMasc = ValidadorMascara.validarMascara(mascNormalizada);
            if (erroMasc != null) {
                erros.add(erroMasc);
            }
        }

        // 3. Validação e normalização das datas (20000101..20991231)
        String erroInicio = ValidadorData.obterMensagemErroData(dataInicioInput, "Data Inicial do Exercício");
        if (erroInicio != null) {
            erros.add(erroInicio);
        }

        String erroFim = ValidadorData.obterMensagemErroData(dataFimInput, "Data Final do Exercício");
        if (erroFim != null) {
            erros.add(erroFim);
        }

        if (erroInicio == null && erroFim == null) {
            String inicioNorm = ValidadorData.paraAAAAMMDD(dataInicioInput);
            String fimNorm = ValidadorData.paraAAAAMMDD(dataFimInput);

            if (!ValidadorData.isDataPosterior(inicioNorm, fimNorm)) {
                erros.add("A Data Final do Exercício (" + ValidadorData.formatarParaExibicao(fimNorm)
                        + ") deve ser estritamente posterior à Data Inicial do Exercício ("
                        + ValidadorData.formatarParaExibicao(inicioNorm) + ").");
            }

            // 4. Trava de recuo da Data Final quando houver lançamentos posteriores
            InfoLancamentosPosteriores posteriores = buscarLancamentosPosteriores(conn, fimNorm);
            if (posteriores.quantidade() > 0) {
                String dataMaxBr = ValidadorData.formatarParaExibicao(posteriores.maiorDataAAAAMMDD());
                String novaFimBr = ValidadorData.formatarParaExibicao(fimNorm);
                erros.add("Não é possível recuar/definir a Data Final do Exercício para " + novaFimBr + ":\n"
                        + "existem " + posteriores.quantidade() + " registro(s) na tabela Lancamentos com data posterior "
                        + "(data mais recente encontrada: " + dataMaxBr + ").\n"
                        + "Para recuar a data final, exporte e exclua esses lançamentos antes no JavaCalamus2 em:\n"
                        + "Ferramentas -> Excluir Registros de um Período.");
            }
        }

        return erros;
    }

    /**
     * Valida e grava (INSERT ou UPDATE) os Parâmetros Variáveis no banco H2.
     *
     * @throws IllegalArgumentException se alguma regra de integridade/validação for violada
     */
    public static ParamVarRegistro salvarParametrosVariaveis(
            String mascaraNova,
            String dataInicioInput,
            String dataFimInput) throws SQLException {

        try (Connection conn = SelectApp.connectExistente()) {
            List<String> erros = validarAlteracao(conn, mascaraNova, dataInicioInput, dataFimInput);
            if (!erros.isEmpty()) {
                throw new IllegalArgumentException(String.join("\n\n", erros));
            }

            String inicioNorm = ValidadorData.paraAAAAMMDD(dataInicioInput);
            String fimNorm = ValidadorData.paraAAAAMMDD(dataFimInput);
            ParamVarRegistro existente = buscarAtual(conn);
            boolean mascaraBloqueada = isMascaraBloqueada(conn);
            String mascGravar = mascaraBloqueada
                    ? limpar(mascaraNova)
                    : ValidadorMascara.normalizarMascara(mascaraNova);

            if (existente == null) {
                String sqlInsert = """
                        INSERT INTO parametrosvariaveis (
                            mascara, ultimaconta, ultimohistorico, ultimaclave,
                            periodocontabilinicio, periodocontabilfim
                        ) VALUES (?, 0, 0, 0, ?, ?)
                        """;
                try (PreparedStatement ps = conn.prepareStatement(sqlInsert)) {
                    ps.setString(1, mascGravar);
                    ps.setString(2, inicioNorm);
                    ps.setString(3, fimNorm);
                    ps.executeUpdate();
                }
            } else if (mascaraBloqueada) {
                String sqlUpdateSemMascara = """
                        UPDATE parametrosvariaveis
                        SET periodocontabilinicio = ?, periodocontabilfim = ?
                        """;
                try (PreparedStatement ps = conn.prepareStatement(sqlUpdateSemMascara)) {
                    ps.setString(1, inicioNorm);
                    ps.setString(2, fimNorm);
                    ps.executeUpdate();
                }
            } else {
                String sqlUpdateCompleto = """
                        UPDATE parametrosvariaveis
                        SET mascara = ?, periodocontabilinicio = ?, periodocontabilfim = ?
                        """;
                try (PreparedStatement ps = conn.prepareStatement(sqlUpdateCompleto)) {
                    ps.setString(1, mascGravar);
                    ps.setString(2, inicioNorm);
                    ps.setString(3, fimNorm);
                    ps.executeUpdate();
                }
            }

            return buscarAtual(conn);
        }
    }

    private static String limpar(String s) {
        return s == null ? "" : s.trim();
    }
}
