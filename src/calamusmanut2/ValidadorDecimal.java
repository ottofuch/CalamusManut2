package calamusmanut2;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Utilitário para conversão e validação de números decimais (vírgula para ponto) com BigDecimal.
 */
public final class ValidadorDecimal {

    private static final BigDecimal LIMITE_DECIMAL_15_2 = new BigDecimal("9999999999999.99");

    private ValidadorDecimal() {
    }

    /**
     * Converte texto decimal (aceitando vírgula ou ponto como separador decimal, sem separador de milhares)
     * para {@link BigDecimal} com escala fixa de 2 casas decimais.
     *
     * @throws IllegalArgumentException se o formato for inválido ou exceder DECIMAL(15,2)
     */
    public static BigDecimal parseDecimal(String texto, int escala) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("Valor decimal em branco.");
        }
        String limpo = texto.trim();
        if (limpo.contains(",") && limpo.contains(".")) {
            throw new IllegalArgumentException(
                    "Valor decimal inválido ('" + limpo + "'): não misture ponto e vírgula (evite separador de milhares).");
        }
        String normalizado = limpo.replace(',', '.');
        if (!normalizado.matches("[-+]?\\d+(\\.\\d+)?")) {
            throw new IllegalArgumentException(
                    "Valor decimal inválido ('" + limpo + "'). Utilize apenas dígitos e vírgula ou ponto decimal.");
        }
        BigDecimal bd = new BigDecimal(normalizado);
        if (escala >= 0) {
            bd = bd.setScale(escala, RoundingMode.HALF_UP);
        }
        if (bd.abs().compareTo(LIMITE_DECIMAL_15_2) > 0) {
            throw new IllegalArgumentException(
                    "Valor decimal excede o limite suportado pelo banco (DECIMAL(15,2)): " + limpo);
        }
        return bd;
    }

    /**
     * Formata BigDecimal no padrão brasileiro sem separador de milhares (ex.: "1500,50").
     */
    public static String formatarComVirgula(BigDecimal valor) {
        if (valor == null) {
            return "";
        }
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /**
     * Formata BigDecimal como moeda brasileira com separador de milhares (ex.: "1.500,50").
     */
    public static String formatarMoedaBR(BigDecimal valor) {
        DecimalFormatSymbols simbolos = new DecimalFormatSymbols(Locale.forLanguageTag("pt-BR"));
        simbolos.setDecimalSeparator(',');
        simbolos.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,##0.00", simbolos);
        return df.format(valor == null ? BigDecimal.ZERO : valor);
    }
}
