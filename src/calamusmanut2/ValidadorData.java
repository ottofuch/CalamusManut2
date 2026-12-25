package calamusmanut2;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/**
 * Validação, normalização e formatação estrita de datas brasileiras para o CalamusManut2 (CM2).
 *
 * Regras:
 * - Aceita digitação em aaaammdd (8 dígitos) ou ddmmaa (6 dígitos -> 20aammdd),
 *   além de ddmmaaaa / dd/MM/aaaa / dd-MM-aaaa / aaaa-MM-dd para compatibilidade.
 * - Intervalo obrigatório: 20000101 (01/01/2000) a 20991231 (31/12/2099).
 * - Armazenamento no banco H2: sempre VARCHAR(8) no formato 20aammdd (AAAAMMDD).
 */
public final class ValidadorData {

    public static final int ANO_MINIMO = 2000;
    public static final int ANO_MAXIMO = 2099;

    public static final LocalDate DATA_MINIMA = LocalDate.of(ANO_MINIMO, 1, 1);
    public static final LocalDate DATA_MAXIMA = LocalDate.of(ANO_MAXIMO, 12, 31);

    public static final DateTimeFormatter FORMATO_BANCO =
            DateTimeFormatter.ofPattern("uuuuMMdd").withResolverStyle(ResolverStyle.STRICT);

    public static final DateTimeFormatter FORMATO_EXIBICAO =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private static final DateTimeFormatter FORMATO_DDMMAAAA =
            DateTimeFormatter.ofPattern("ddMMuuuu").withResolverStyle(ResolverStyle.STRICT);

    private static final DateTimeFormatter FORMATO_DD_HIFEN_MM_AAAA =
            DateTimeFormatter.ofPattern("dd-MM-uuuu").withResolverStyle(ResolverStyle.STRICT);

    private static final DateTimeFormatter FORMATO_ISO =
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

    private ValidadorData() {
    }

    /**
     * Converte entrada do usuário ou valor do banco para {@link LocalDate} usando
     * validação estrita de calendário ({@link ResolverStyle#STRICT}) no intervalo 20000101..20991231.
     */
    public static LocalDate parseParaLocalDate(String dataInput) {
        if (dataInput == null || dataInput.isBlank()) {
            throw new DateTimeParseException("Data em branco.", "", 0);
        }

        String texto = dataInput.trim();

        // 1. 6 dígitos: ddmmaa -> 20aammdd (ex.: 311225 -> 20251231)
        if (texto.matches("\\d{6}")) {
            String expandida = texto.substring(0, 4) + "20" + texto.substring(4, 6);
            LocalDate data = LocalDate.parse(expandida, FORMATO_DDMMAAAA);
            validarIntervalo(data, texto);
            return data;
        }

        // 2. 8 dígitos: aceita aaaammdd (prioritário) ou ddmmaaaa, ambos restritos a 2000..2099
        if (texto.matches("\\d{8}")) {
            LocalDate comoAaaaMmDd = tentarParseEstrito(texto, FORMATO_BANCO);
            if (comoAaaaMmDd != null) {
                return comoAaaaMmDd;
            }
            LocalDate comoDdMmAaaa = tentarParseEstrito(texto, FORMATO_DDMMAAAA);
            if (comoDdMmAaaa != null) {
                return comoDdMmAaaa;
            }
            throw new DateTimeParseException(
                    "Data inexistente ou fora do intervalo 20000101 a 20991231: '" + texto + "'.", texto, 0);
        }

        // 3. Formatos com separadores (exibição/edição na tela)
        if (texto.matches("\\d{2}/\\d{2}/\\d{4}")) {
            LocalDate data = LocalDate.parse(texto, FORMATO_EXIBICAO);
            validarIntervalo(data, texto);
            return data;
        }
        if (texto.matches("\\d{2}-\\d{2}-\\d{4}")) {
            LocalDate data = LocalDate.parse(texto, FORMATO_DD_HIFEN_MM_AAAA);
            validarIntervalo(data, texto);
            return data;
        }
        if (texto.matches("\\d{4}-\\d{2}-\\d{2}")) {
            LocalDate data = LocalDate.parse(texto, FORMATO_ISO);
            validarIntervalo(data, texto);
            return data;
        }

        throw new DateTimeParseException(
                "Formato de data inválido: '" + texto + "'. Utilize aaaammdd, ddmmaa ou dd/MM/aaaa.",
                texto, 0);
    }

    private static LocalDate tentarParseEstrito(String texto, DateTimeFormatter formatter) {
        try {
            LocalDate data = LocalDate.parse(texto, formatter);
            if (!data.isBefore(DATA_MINIMA) && !data.isAfter(DATA_MAXIMA)) {
                return data;
            }
        } catch (DateTimeParseException ignored) {
            // tenta o próximo formato
        }
        return null;
    }

    private static void validarIntervalo(LocalDate data, String original) {
        if (data.isBefore(DATA_MINIMA) || data.isAfter(DATA_MAXIMA)) {
            throw new DateTimeParseException(
                    "Data fora do intervalo permitido (01/01/2000 a 31/12/2099): '" + original + "'.",
                    original, 0);
        }
    }

    /**
     * Normaliza a data digitada para o padrão interno/H2 VARCHAR(8) 20aammdd (entre 20000101 e 20991231).
     * Retorna null se inválida.
     */
    public static String paraAAAAMMDD(String dataInput) {
        try {
            return parseParaLocalDate(dataInput).format(FORMATO_BANCO);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * Converte data no padrão 20aammdd (ou outro formato aceito) para exibição brasileira dd/MM/aaaa.
     */
    public static String formatarParaExibicao(String dataInput) {
        if (dataInput == null || dataInput.isBlank()) {
            return "";
        }
        try {
            return parseParaLocalDate(dataInput).format(FORMATO_EXIBICAO);
        } catch (DateTimeParseException e) {
            return dataInput.trim();
        }
    }

    /**
     * Retorna mensagem de erro clara em português, ou null se a data for válida.
     */
    public static String obterMensagemErroData(String dataInput, String nomeCampo) {
        String campo = (nomeCampo == null || nomeCampo.isBlank()) ? "Data" : nomeCampo.trim();
        if (dataInput == null || dataInput.isBlank()) {
            return campo + " é obrigatória. Informe no formato aaaammdd (8 dígitos) ou ddmmaa (6 dígitos), entre 20000101 e 20991231.";
        }
        try {
            parseParaLocalDate(dataInput);
            return null;
        } catch (DateTimeParseException e) {
            return campo + " inválida ('" + dataInput.trim() + "').\n"
                    + "Use o formato aaaammdd (8 dígitos) ou ddmmaa (6 dígitos), com data existente no calendário\n"
                    + "e compreendida entre 20000101 e 20991231.";
        }
    }

    /**
     * Verifica se dataFinal é estritamente posterior a dataInicial (dataFinal > dataInicial).
     */
    public static boolean isDataPosterior(String dataInicial, String dataFinal) {
        try {
            LocalDate ini = parseParaLocalDate(dataInicial);
            LocalDate fim = parseParaLocalDate(dataFinal);
            return fim.isAfter(ini);
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    /**
     * Verifica se dataA é estritamente anterior a dataB (dataA < dataB).
     */
    public static boolean isDataAnterior(String dataA, String dataB) {
        try {
            LocalDate a = parseParaLocalDate(dataA);
            LocalDate b = parseParaLocalDate(dataB);
            return a.isBefore(b);
        } catch (DateTimeParseException e) {
            return false;
        }
    }
}
