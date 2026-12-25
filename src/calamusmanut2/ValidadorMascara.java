package calamusmanut2;

/**
 * Validação da Máscara do Plano de Contas e de códigos contábeis segundo o padrão do JavaCalamus2 / CM2:
 * - Definida exclusivamente pela letra 'X' (maiúscula) e ponto (.) separando grupos, no máximo 20 caracteres
 *   (ex.: X.XX.XX.XXX). Qualquer 'x' minúsculo é convertido automaticamente para 'X' maiúsculo.
 * - O primeiro grupo (Raiz R) deve ter um único 'X' (1 caractere), seguido de ponto '.' quando houver mais grupos.
 * - Grupos intermediários (Título T) e final (Analítica A) compostos apenas por 'X', separados por um único ponto (.),
 *   sem pontos consecutivos e sem começar ou terminar com ponto.
 * - Não aceita dígitos (0-9) nem outros símbolos na definição da máscara.
 * - No batimento de códigos contábeis contra a máscara (ex.: X.XX.XX.XXX -> estrutura R.TT.TT.AAA),
 *   cada 'X' representa um dígito (o primeiro de 1 a 9 e os demais de 0 a 9), aceitando 2, 4.02, 3.05.24, 1.09.14.256
 *   e rejeitando 1.001.22.55 ou 0.01.01.222.
 */
public final class ValidadorMascara {

    public static final int TAMANHO_MAXIMO = 20;

    private ValidadorMascara() {
    }

    /**
     * Normaliza a máscara removendo espaços nas pontas e convertendo 'x' minúsculo em 'X' maiúsculo
     * (ex.: "x.xx.xx.xxx" ou "X.XX.Xx.XXX" -> "X.XX.XX.XXX").
     */
    public static String normalizarMascara(String mascara) {
        if (mascara == null) {
            return "";
        }
        return mascara.trim().replace('x', 'X');
    }

    /**
     * Valida a máscara do Plano de Contas (convertendo 'x' minúsculo para 'X' antes da verificação).
     *
     * @param mascara texto informado pelo usuário
     * @return mensagem de erro em português, ou null se válida
     */
    public static String validarMascara(String mascara) {
        String m = normalizarMascara(mascara);
        if (m.isEmpty()) {
            return "A Máscara do Plano de Contas é obrigatória.";
        }
        if (m.length() > TAMANHO_MAXIMO) {
            return "A Máscara não pode exceder " + TAMANHO_MAXIMO + " caracteres (atual: " + m.length() + ").";
        }
        if (m.startsWith(".")) {
            return "A Máscara não pode começar com ponto (.). Deve iniciar com um único 'X' (grupo Raiz R).";
        }
        if (m.endsWith(".")) {
            return "A Máscara não pode terminar com ponto (.). Deve terminar em 'X' (grupo Analítica A).";
        }
        if (m.contains("..")) {
            return "A Máscara não pode conter pontos consecutivos (..). Separe os grupos com apenas um ponto (.).";
        }
        if (!m.matches("[X.]+")) {
            return "A Máscara deve conter apenas a letra 'X' (maiúscula) e ponto (.) separando os grupos (ex.: X.XX.XX.XXX). "
                    + "Dígitos ou outros símbolos não são permitidos na definição da máscara.";
        }

        String[] grupos = m.split("\\.", -1);

        if (!"X".equals(grupos[0])) {
            return "O primeiro grupo da Máscara (Raiz R) deve ter um único 'X' (ex.: X.XX.XX.XXX).";
        }

        for (int i = 1; i < grupos.length; i++) {
            if (grupos[i].isEmpty() || !grupos[i].matches("X+")) {
                return "Todos os grupos da Máscara devem ser compostos apenas por 'X' separados por um único ponto (.).";
            }
        }

        return null;
    }

    /**
     * Gera a representação simbólica da máscara (ex.: "X.XX.XX.XXX" -> "R.TT.TT.AAA").
     * Retorna string vazia caso a máscara seja inválida.
     */
    public static String gerarEstruturaSimbolica(String mascara) {
        if (validarMascara(mascara) != null) {
            return "";
        }
        String m = normalizarMascara(mascara);
        String[] grupos = m.split("\\.", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < grupos.length; i++) {
            if (i > 0) {
                sb.append('.');
            }
            char simbolo;
            if (i == 0) {
                simbolo = 'R';
            } else if (i == grupos.length - 1) {
                simbolo = 'A';
            } else {
                simbolo = 'T';
            }
            sb.append(String.valueOf(simbolo).repeat(grupos[i].length()));
        }
        return sb.toString();
    }

    /**
     * Valida um código de classificação contábil real contra uma máscara válida no padrão X.XX.XX.XXX,
     * onde cada 'X' representa um dígito (o primeiro de 1 a 9 e os demais de 0 a 9).
     * Ex.: máscara "X.XX.XX.XXX" aceita "2", "4.02", "3.05.24", "1.09.14.256"
     * e rejeita "1.001.22.55" ou "0.01.01.222".
     *
     * @return mensagem de erro em português, ou null se conforme a máscara
     */
    public static String validarCodigoContraMascara(String codigo, String mascara) {
        String mascNorm = normalizarMascara(mascara);
        String erroMasc = validarMascara(mascNorm);
        if (erroMasc != null) {
            return "Máscara de referência inválida: " + erroMasc;
        }
        if (codigo == null || codigo.isBlank()) {
            return "O código contábil não pode ficar em branco.";
        }

        String cod = codigo.trim();
        if (cod.length() > TAMANHO_MAXIMO) {
            return "O código contábil excede " + TAMANHO_MAXIMO + " caracteres.";
        }
        if (cod.startsWith(".") || cod.endsWith(".") || cod.contains("..") || !cod.matches("[0-9.]+")) {
            return "Código contábil inválido ('" + cod + "'): use apenas dígitos (0-9) e pontos simples.";
        }

        String[] gruposCod = cod.split("\\.", -1);
        String[] gruposMasc = mascNorm.split("\\.", -1);

        if (gruposCod[0].length() != 1 || gruposCod[0].charAt(0) < '1' || gruposCod[0].charAt(0) > '9') {
            return "O grupo Raiz (R) do código '" + cod + "' deve ser um único dígito de 1 a 9.";
        }
        if (gruposCod.length > gruposMasc.length) {
            return "O código '" + cod + "' possui mais grupos do que a máscara '" + mascNorm + "'.";
        }
        for (int i = 0; i < gruposCod.length; i++) {
            if (gruposCod[i].length() != gruposMasc[i].length()) {
                return "O código '" + cod + "' não corresponde à estrutura " + gerarEstruturaSimbolica(mascNorm)
                        + " da máscara '" + mascNorm + "'.";
            }
        }
        return null;
    }
}
